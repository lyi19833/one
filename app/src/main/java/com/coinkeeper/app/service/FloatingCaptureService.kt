package com.coinkeeper.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.BalanceSnapshot
import com.coinkeeper.app.data.ManagedApp
import com.coinkeeper.app.data.MuteIconRule
import com.coinkeeper.app.data.PrefsManager
import com.coinkeeper.app.data.WithdrawRecord
import com.coinkeeper.app.network.DeepSeekClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FloatingCaptureService : AccessibilityService() {
    private var windowManager: WindowManager? = null
    private var floatingView: View? = null
    private var currentForegroundPkg: String = ""
    private var currentActivityName: String = ""
    private var isWelfareScreenNow: Boolean = false
    private var isWithdrawScreenNow: Boolean = false
    private var isAdScreenNow: Boolean = false

    // 音频自动兜底与双击手动静音状态
    private var savedMediaVolume: Int? = null
    private var isManualMuted: Boolean = false
    private var lastAutoMuteAttemptTime: Long = 0L

    private val scope = CoroutineScope(Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastScanTime = 0L
    private var lastAutoTriggerPkgDate: String = ""

    // 单击 vs 双击悬浮球判定
    private var pendingSingleTapRunnable: Runnable? = null
    private var lastBallTapTime: Long = 0L

    private val welfareKeywords = listOf(
        "福利中心", "金币收益", "现金收益", "日常福利", "去提现", "我的金币",
        "可微信提现", "领现金", "日常任务", "签到领", "看视频赚", "金币明细",
        "赚钱任务", "新人福利", "开宝箱得金币", "逛街赚金币"
    )

    private val withdrawKeywords = listOf(
        "提现成功", "提现申请已提交", "预计到账", "立即提现", "微信零钱", "支付宝提现", "已发起提现"
    )

    private val adScreenKeywords = listOf(
        "秒后可领", "秒后获得奖励", "已获得奖励", "关闭广告", "跳过广告",
        "广告 ·", "精选推荐", "下载体验", "点击下载", "免费获取", "残忍离开"
    )

    private val adActivityHints = listOf(
        "Reward", "Splash", "Interstitial", "FullScreenVideo", "AdActivity", "TTReward", "KsReward"
    )

    private val builtInMuteIdHints = listOf(
        "mute", "sound", "voice", "volume", "silent", "audio"
    )

    private val builtInMuteDescHints = listOf(
        "静音", "关闭声音", "关闭音量", "开启静音", "mute"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val prefs = PrefsManager(this)

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            currentForegroundPkg = pkg
            val cls = event.className?.toString().orEmpty()
            if (cls.isNotBlank() && !cls.startsWith("android.widget") && !cls.startsWith("android.view")) {
                currentActivityName = cls
            }
            if (prefs.autoClickTabEnabled) {
                val tabToClick = PendingAutoClickManager.consumeIfMatch(pkg)
                if (tabToClick != null) {
                    mainHandler.postDelayed({ performSingleBottomTabClick(tabToClick) }, 2200L)
                }
            }
        }

        // 学习用户手动点击的广告静音图标
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && prefs.adLearnMuteIconEnabled) {
            handleUserClickForMuteLearning(event, pkg)
        }

        val now = System.currentTimeMillis()
        if (now - lastScanTime < 500L) return
        lastScanTime = now

        scope.launch(Dispatchers.IO) {
            val scanResult = scanCurrentScreenType()
            isWelfareScreenNow = scanResult.isWelfare
            isWithdrawScreenNow = scanResult.isWithdraw
            isAdScreenNow = scanResult.isAd

            // 1. 广告自动静音引擎（优先点学过的静音图标，点不到则系统音量兜底，离开广告自动恢复）
            if (prefs.adAutoMuteEnabled) {
                if (scanResult.isAd) {
                    handleAdAutoMute(pkg)
                } else {
                    restoreVolumeAfterAdIfNeeded()
                }
            }

            // 2. 悬浮球显示控制（福利/提现页、广告页或手动静音态均保持可见）
            if (!prefs.floatingEnabled || !Settings.canDrawOverlays(this@FloatingCaptureService)) {
                mainHandler.post { hideFloatingBall() }
                return@launch
            }

            if (!prefs.onlyShowOnWelfarePage) {
                mainHandler.post { showFloatingBall() }
            } else {
                val shouldShow = scanResult.isWelfare || scanResult.isWithdraw || scanResult.isAd || isManualMuted
                mainHandler.post {
                    if (shouldShow) showFloatingBall() else hideFloatingBall()
                }
                if (scanResult.isWelfare && prefs.autoCaptureOnceDaily && prefs.apiKey.isNotBlank()) {
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    val key = "$currentForegroundPkg-$today"
                    if (lastAutoTriggerPkgDate != key) {
                        val existing = CoinKeeperApp.instance.database.appDao()
                            .getSnapshotForAppOnDate(currentForegroundPkg, today)
                        if (existing == null) {
                            lastAutoTriggerPkgDate = key
                            mainHandler.postDelayed({
                                if (currentForegroundPkg == pkg) {
                                    triggerScreenshotAndAnalyze()
                                }
                            }, 3000L)
                        }
                    }
                }
            }
        }
    }

    /**
     * 学习用户点击的静音小喇叭：
     * 当处于广告页且用户点击了屏幕顶部/边角的小图标（或含静音语义的节点）时，记录指纹与相对坐标
     */
    private fun handleUserClickForMuteLearning(event: AccessibilityEvent, pkg: String) {
        val source = event.source ?: return
        val rect = Rect()
        source.getBoundsInScreen(rect)
        val sw = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val sh = resources.displayMetrics.heightPixels.coerceAtLeast(1)
        val xRatio = rect.centerX().toFloat() / sw
        val yRatio = rect.centerY().toFloat() / sh

        val viewId = source.viewIdResourceName.orEmpty()
        val desc = source.contentDescription?.toString().orEmpty()
        val text = source.text?.toString().orEmpty()
        val combined = "$viewId $desc $text".lowercase()

        val hasMuteKeyword = builtInMuteIdHints.any { combined.contains(it) } ||
            builtInMuteDescHints.any { combined.contains(it) }

        // 限制条件：要么明确包含静音关键词，要么在已确认的广告页点击了顶部 25% 区域的小按钮
        val isTopCornerSmallButton = isAdScreenNow && yRatio in 0.02f..0.25f &&
            rect.width() in 16..(sw / 4) && rect.height() in 16..(sh / 6)

        if (!hasMuteKeyword && !isTopCornerSmallButton) return

        val actName = currentActivityName
        scope.launch(Dispatchers.IO) {
            val dao = CoinKeeperApp.instance.database.appDao()
            val existingRules = dao.getMuteRulesForPackageSync(pkg)
            val matched = existingRules.firstOrNull { r ->
                (viewId.isNotBlank() && r.viewIdResName == viewId) ||
                    (desc.isNotBlank() && r.contentDesc == desc) ||
                    (kotlin.math.abs(r.xRatio - xRatio) < 0.05f && kotlin.math.abs(r.yRatio - yRatio) < 0.04f)
            }
            val resolvedName = resolveAppName(pkg)
            if (matched != null) {
                dao.upsertMuteIconRule(
                    matched.copy(
                        learnCount = matched.learnCount + 1,
                        xRatio = xRatio,
                        yRatio = yRatio,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                dao.upsertMuteIconRule(
                    MuteIconRule(
                        packageName = pkg,
                        appName = resolvedName,
                        activityName = actName,
                        viewIdResName = viewId,
                        contentDesc = desc,
                        xRatio = xRatio,
                        yRatio = yRatio,
                        learnCount = 1
                    )
                )
            }
            mainHandler.post {
                Toast.makeText(this@FloatingCaptureService, "已学习 $resolvedName 广告静音图标", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 广告自动静音策略：
     * 1) 优先匹配并点击已学习的静音图标指纹或内置 SDK 静音按钮
     * 2) 若找不到或未静音，自动保存当前媒体音量并将音量设为 0，广告结束后自动恢复
     */
    private suspend fun handleAdAutoMute(pkg: String) {
        val now = System.currentTimeMillis()
        if (now - lastAutoMuteAttemptTime < 1800L) return
        lastAutoMuteAttemptTime = now

        val dao = CoinKeeperApp.instance.database.appDao()
        val learnedRules = dao.getMuteRulesForPackageSync(pkg)
        val clickedIcon = tryClickAdMuteIcon(learnedRules)

        // 若未找到可点击的静音控件，启用系统媒体音量自动兜底
        if (!clickedIcon && savedMediaVolume == null) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (cur > 0) {
                savedMediaVolume = cur
                am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            }
        }
    }

    private fun restoreVolumeAfterAdIfNeeded() {
        val prev = savedMediaVolume ?: return
        if (isManualMuted) return
        savedMediaVolume = null
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0)
        } catch (_: Exception) {}
    }

    private fun tryClickAdMuteIcon(learnedRules: List<MuteIconRule>): Boolean {
        val root = rootInActiveWindow ?: return false

        // A. 先按已学习的 viewId 或 contentDescription 寻找
        for (rule in learnedRules) {
            if (rule.viewIdResName.isNotBlank()) {
                val byId = try { root.findAccessibilityNodeInfosByViewId(rule.viewIdResName) } catch (_: Exception) { null }
                val target = byId?.firstOrNull()
                if (target != null && performClickOnNodeOrParent(target)) return true
            }
            if (rule.contentDesc.isNotBlank()) {
                val hit = findNodeByDescRecursive(root, rule.contentDesc, 0)
                if (hit != null && performClickOnNodeOrParent(hit)) return true
            }
        }

        // B. 再按内置常见 SDK 静音控件特征寻找（位于屏幕上半部分）
        val builtInHit = findBuiltInMuteNodeRecursive(root, 0)
        if (builtInHit != null && performClickOnNodeOrParent(builtInHit)) return true

        // C. 若有学习过的坐标比例，执行轻触手势
        val coordRule = learnedRules.firstOrNull { it.xRatio > 0f && it.yRatio > 0f }
        if (coordRule != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val x = coordRule.xRatio * resources.displayMetrics.widthPixels
            val y = coordRule.yRatio * resources.displayMetrics.heightPixels
            mainHandler.post { dispatchTapGesture(x, y) }
            return true
        }

        return false
    }

    private fun findNodeByDescRecursive(node: AccessibilityNodeInfo?, targetDesc: String, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 18) return null
        val d = node.contentDescription?.toString().orEmpty()
        if (d.contains(targetDesc)) return node
        for (i in 0 until node.childCount) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            val found = findNodeByDescRecursive(child, targetDesc, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun findBuiltInMuteNodeRecursive(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 18) return null
        val vid = node.viewIdResourceName.orEmpty().lowercase()
        val desc = node.contentDescription?.toString().orEmpty().lowercase()
        if (vid.isNotEmpty() || desc.isNotEmpty()) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val isTopHalf = rect.top < resources.displayMetrics.heightPixels * 0.45f
            if (isTopHalf && (builtInMuteIdHints.any { vid.contains(it) } || builtInMuteDescHints.any { desc.contains(it) })) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            val found = findBuiltInMuteNodeRecursive(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun performClickOnNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var steps = 0
        while (cur != null && steps < 5) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            cur = cur.parent
            steps++
        }
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            mainHandler.post { dispatchTapGesture(rect.centerX().toFloat(), rect.centerY().toFloat()) }
            return true
        }
        return false
    }

    private fun dispatchTapGesture(x: Float, y: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    /**
     * 双击悬浮球一键静音 / 恢复音量
     */
    private fun toggleManualMute() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (!isManualMuted) {
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (savedMediaVolume == null) {
                savedMediaVolume = if (cur > 0) cur else 5
            }
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            isManualMuted = true
            floatingView?.invalidate()
            Toast.makeText(this, "已一键静音 (双击悬浮球恢复)", Toast.LENGTH_SHORT).show()
        } else {
            val restoreTo = savedMediaVolume ?: 5
            savedMediaVolume = null
            isManualMuted = false
            am.setStreamVolume(AudioManager.STREAM_MUSIC, restoreTo, 0)
            floatingView?.invalidate()
            Toast.makeText(this, "已恢复媒体音量", Toast.LENGTH_SHORT).show()
        }
    }

    private data class ScreenScanResult(val isWelfare: Boolean, val isWithdraw: Boolean, val isAd: Boolean)

    private fun scanCurrentScreenType(): ScreenScanResult {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { roots.add(it) }
        try {
            windows?.forEach { win ->
                win.root?.let { if (!roots.contains(it)) roots.add(it) }
            }
        } catch (_: Exception) {}

        var foundWelfare = false
        var foundWithdraw = false
        var foundAd = adActivityHints.any { currentActivityName.contains(it, ignoreCase = true) }

        for (root in roots) {
            val res = scanNodeRecursive(root, 0)
            if (res.isWelfare) foundWelfare = true
            if (res.isWithdraw) foundWithdraw = true
            if (res.isAd) foundAd = true
        }
        return ScreenScanResult(foundWelfare, foundWithdraw, foundAd)
    }

    private fun scanNodeRecursive(node: AccessibilityNodeInfo?, depth: Int): ScreenScanResult {
        if (node == null || depth > 22) return ScreenScanResult(false, false, false)
        var welfare = false
        var withdraw = false
        var ad = false
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (text.isNotEmpty() || desc.isNotEmpty()) {
            for (kw in welfareKeywords) {
                if (text.contains(kw) || desc.contains(kw)) {
                    welfare = true
                    break
                }
            }
            for (kw in withdrawKeywords) {
                if (text.contains(kw) || desc.contains(kw)) {
                    withdraw = true
                    break
                }
            }
            for (kw in adScreenKeywords) {
                if (text.contains(kw) || desc.contains(kw)) {
                    ad = true
                    break
                }
            }
        }

        val count = node.childCount
        for (i in 0 until count) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            val sub = scanNodeRecursive(child, depth + 1)
            if (sub.isWelfare) welfare = true
            if (sub.isWithdraw) withdraw = true
            if (sub.isAd) ad = true
        }
        return ScreenScanResult(welfare, withdraw, ad)
    }

    private fun performSingleBottomTabClick(tabText: String) {
        val root = rootInActiveWindow ?: return
        val screenHeight = resources.displayMetrics.heightPixels
        try {
            val nodes = root.findAccessibilityNodeInfosByText(tabText)
            if (nodes.isNullOrEmpty()) return
            val bottomNode = nodes.firstOrNull { node ->
                val rect = Rect()
                node.getBoundsInScreen(rect)
                rect.top > screenHeight * 0.75
            } ?: nodes.first()

            var clickable: AccessibilityNodeInfo? = bottomNode
            while (clickable != null && !clickable.isClickable) {
                clickable = clickable.parent
            }
            clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } catch (_: Exception) {}
    }

    override fun onInterrupt() {
        restoreVolumeAfterAdIfNeeded()
        hideFloatingBall()
    }

    override fun onDestroy() {
        super.onDestroy()
        restoreVolumeAfterAdIfNeeded()
        hideFloatingBall()
    }

    /**
     * 纯 2px 矢量悬浮球：
     * - 正常态：深青绿圆形底 + 白色扫描取景框 SVG（单击截屏记账）
     * - 静音态：琥珀色圆形底 + 白色静音喇叭斜杠 SVG（双击切换一键静音）
     */
    private fun showFloatingBall() {
        if (floatingView != null) {
            floatingView?.invalidate()
            return
        }
        val wm = windowManager ?: return

        val scanIconView = object : View(this) {
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 5.5f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            private val normalBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6F59E0B"))
                setStroke(3, Color.parseColor("#CCFFFDF5"))
            }
            private val mutedBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6DC2626"))
                setStroke(3, Color.parseColor("#CCFFFDF5"))
            }

            override fun onDraw(canvas: Canvas) {
                background = if (isManualMuted) mutedBg else normalBg
                super.onDraw(canvas)
                val w = width.toFloat()
                val h = height.toFloat()

                if (isManualMuted) {
                    // 绘制 2px 线性静音喇叭 + 斜杠图标
                    val cx = w * 0.44f
                    val cy = h * 0.5f
                    val speakerPath = Path().apply {
                        moveTo(cx - 16f, cy - 9f)
                        lineTo(cx - 6f, cy - 9f)
                        lineTo(cx + 8f, cy - 20f)
                        lineTo(cx + 8f, cy + 20f)
                        lineTo(cx - 6f, cy + 9f)
                        lineTo(cx - 16f, cy + 9f)
                        close()
                    }
                    canvas.drawPath(speakerPath, strokePaint)
                    canvas.drawLine(w * 0.26f, h * 0.26f, w * 0.74f, h * 0.74f, strokePaint)
                } else {
                    // 绘制 2px 线性扫描取景框图标
                    val pad = w * 0.28f
                    val corner = w * 0.14f
                    canvas.drawLine(pad, pad + corner, pad, pad, strokePaint)
                    canvas.drawLine(pad, pad, pad + corner, pad, strokePaint)

                    canvas.drawLine(w - pad - corner, pad, w - pad, pad, strokePaint)
                    canvas.drawLine(w - pad, pad, w - pad, pad + corner, strokePaint)

                    canvas.drawLine(pad, h - pad - corner, pad, h - pad, strokePaint)
                    canvas.drawLine(pad, h - pad, pad + corner, h - pad, strokePaint)

                    canvas.drawLine(w - pad - corner, h - pad, w - pad, h - pad, strokePaint)
                    canvas.drawLine(w - pad, h - pad, w - pad, h - pad - corner, strokePaint)

                    canvas.drawLine(pad + 6f, h / 2f, w - pad - 6f, h / 2f, strokePaint)
                }
            }
        }

        val params = WindowManager.LayoutParams(
            124, 124,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 24
            y = 0
        }

        var initialY = 0
        var initialTouchY = 0f
        var isClick = true

        scanIconView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    isClick = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dy) > 10) isClick = false
                    params.y = initialY + dy
                    wm.updateViewLayout(scanIconView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isClick) {
                        val now = System.currentTimeMillis()
                        if (now - lastBallTapTime < 280L) {
                            // 双击 -> 切换一键静音
                            pendingSingleTapRunnable?.let { mainHandler.removeCallbacks(it) }
                            lastBallTapTime = 0L
                            toggleManualMute()
                        } else {
                            // 单击 -> 延迟280ms执行静默截屏识别（给双击留判定窗口）
                            lastBallTapTime = now
                            val runnable = Runnable { triggerScreenshotAndAnalyze() }
                            pendingSingleTapRunnable = runnable
                            mainHandler.postDelayed(runnable, 280L)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(scanIconView, params)
            floatingView = scanIconView
        } catch (_: Exception) {}
    }

    private fun hideFloatingBall() {
        floatingView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        floatingView = null
    }

    private fun resolveAppName(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private fun triggerScreenshotAndAnalyze() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(this, "静默截屏需要 Android 11 及以上系统", Toast.LENGTH_SHORT).show()
            return
        }
        val pkg = currentForegroundPkg.ifBlank { return }
        val resolvedName = resolveAppName(pkg)
        Toast.makeText(this, "正在静默识别 $resolvedName...", Toast.LENGTH_SHORT).show()

        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hwBitmap = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                    val swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                    screenshot.hardwareBuffer.close()
                    hwBitmap?.recycle()

                    if (swBitmap == null) {
                        Toast.makeText(this@FloatingCaptureService, "截屏失败", Toast.LENGTH_SHORT).show()
                        return
                    }

                    val prefs = PrefsManager(this@FloatingCaptureService)
                    val withdrawHint = isWithdrawScreenNow
                    scope.launch {
                        val res = DeepSeekClient.analyzeScreenshot(
                            bitmap = swBitmap,
                            isWithdrawPage = withdrawHint,
                            apiKey = prefs.apiKey,
                            baseUrl = prefs.apiBaseUrl,
                            model = prefs.visionModelName
                        )
                        swBitmap.recycle()

                        res.onSuccess { v ->
                            val dao = CoinKeeperApp.instance.database.appDao()
                            var managed = dao.getManagedAppByPkg(pkg)
                            if (managed == null) {
                                managed = ManagedApp(packageName = pkg, appName = resolvedName)
                                dao.insertApp(managed)
                            }

                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                            if (v.type == "withdraw" && v.withdrawAmount > 0) {
                                dao.insertWithdrawRecord(
                                    WithdrawRecord(
                                        date = today,
                                        packageName = pkg,
                                        appName = managed.appName,
                                        amount = v.withdrawAmount
                                    )
                                )
                                Toast.makeText(
                                    this@FloatingCaptureService,
                                    "已记提现 ${managed.appName}: ¥${String.format(Locale.getDefault(), "%.2f", v.withdrawAmount)}",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                val rate = managed.exchangeRate.coerceAtLeast(1)
                                val totalRmb = v.cash + (v.coins.toDouble() / rate)
                                dao.insertSnapshot(
                                    BalanceSnapshot(
                                        date = today,
                                        packageName = pkg,
                                        appName = managed.appName,
                                        coins = v.coins,
                                        cash = v.cash,
                                        totalRmb = totalRmb
                                    )
                                )
                                Toast.makeText(
                                    this@FloatingCaptureService,
                                    "已记录 ${managed.appName}: ${v.coins}金币 / ¥${v.cash}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }.onFailure { err ->
                            Toast.makeText(
                                this@FloatingCaptureService,
                                "识别失败: ${err.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Toast.makeText(this@FloatingCaptureService, "截屏失败(错误码:$errorCode)", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
