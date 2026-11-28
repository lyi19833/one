package com.coinkeeper.app.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.BalanceSnapshot
import com.coinkeeper.app.data.PrefsManager
import com.coinkeeper.app.network.DeepSeekClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FloatingCaptureService : AccessibilityService() {
    private var windowManager: WindowManager? = null
    private var floatingView: TextView? = null
    private var currentForegroundPkg: String = ""
    private var currentAppName: String = ""
    private val scope = CoroutineScope(Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastScanTime = 0L

    private val welfareKeywords = listOf("福利中心", "金币收益", "现金收益", "日常福利", "去提现", "我的金币", "可微信提现")

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val prefs = PrefsManager(this)

        // 1. 窗口切换时：处理可选的“自动点底部标签”
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            currentForegroundPkg = pkg
            if (prefs.autoClickTabEnabled) {
                val tabToClick = PendingAutoClickManager.consumeIfMatch(pkg)
                if (tabToClick != null) {
                    mainHandler.postDelayed({ performSingleBottomTabClick(tabToClick) }, 2200L)
                }
            }
        }

        // 2. 控制悬浮球显示（节流 600ms，避免频繁遍历节点）
        val now = System.currentTimeMillis()
        if (now - lastScanTime < 600L) return
        lastScanTime = now

        if (!prefs.floatingEnabled || !Settings.canDrawOverlays(this)) {
            hideFloatingBall()
            return
        }

        scope.launch(Dispatchers.IO) {
            val managed = CoinKeeperApp.instance.database.appDao()
                .getAllManagedAppsSync().find { it.packageName == currentForegroundPkg }

            if (managed == null) {
                mainHandler.post { hideFloatingBall() }
                return@launch
            }

            currentAppName = managed.appName
            if (!prefs.onlyShowOnWelfarePage) {
                mainHandler.post { showFloatingBall(managed.appName) }
            } else {
                val isWelfare = isCurrentlyOnWelfarePage()
                mainHandler.post {
                    if (isWelfare) showFloatingBall(managed.appName) else hideFloatingBall()
                }
            }
        }
    }

    private fun isCurrentlyOnWelfarePage(): Boolean {
        val root = rootInActiveWindow ?: return false
        return try {
            for (kw in welfareKeywords) {
                val nodes = root.findAccessibilityNodeInfosByText(kw)
                if (!nodes.isNullOrEmpty()) return true
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun performSingleBottomTabClick(tabText: String) {
        val root = rootInActiveWindow ?: return
        val screenHeight = resources.displayMetrics.heightPixels
        try {
            val nodes = root.findAccessibilityNodeInfosByText(tabText)
            if (nodes.isNullOrEmpty()) return
            // 优先点击位于屏幕底部 25% 区域的标签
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

    override fun onInterrupt() = hideFloatingBall()
    override fun onDestroy() {
        super.onDestroy()
        hideFloatingBall()
    }

    private fun showFloatingBall(appName: String) {
        if (floatingView != null) return
        val wm = windowManager ?: return

        val tv = TextView(this).apply {
            text = "记账"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0D9488"))
            }
            setPadding(24, 24, 24, 24)
        }

        val params = WindowManager.LayoutParams(
            130, 130,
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

        tv.setOnTouchListener { _, event ->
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
                    wm.updateViewLayout(tv, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isClick) triggerScreenshotAndAnalyze(currentAppName.ifBlank { appName })
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(tv, params)
            floatingView = tv
        } catch (_: Exception) {}
    }

    private fun hideFloatingBall() {
        floatingView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        floatingView = null
    }

    private fun triggerScreenshotAndAnalyze(appName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(this, "静默截屏需要 Android 11 及以上系统", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "正在识别 $appName 余额...", Toast.LENGTH_SHORT).show()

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
                    val pkg = currentForegroundPkg
                    scope.launch {
                        val res = DeepSeekClient.analyzeBalanceScreenshot(
                            swBitmap, prefs.apiKey, prefs.apiBaseUrl, prefs.visionModelName
                        )
                        swBitmap.recycle()

                        res.onSuccess { v ->
                            val dao = CoinKeeperApp.instance.database.appDao()
                            val app = dao.getAllManagedAppsSync().find { it.packageName == pkg }
                            val rate = app?.exchangeRate ?: 33000
                            val totalRmb = v.cash + (v.coins.toDouble() / rate)
                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                            dao.insertSnapshot(
                                BalanceSnapshot(
                                    date = today,
                                    packageName = pkg,
                                    appName = app?.appName ?: appName,
                                    coins = v.coins,
                                    cash = v.cash,
                                    totalRmb = totalRmb
                                )
                            )
                            Toast.makeText(
                                this@FloatingCaptureService,
                                "已记录 $appName: ${v.coins}金币 / ${v.cash}元",
                                Toast.LENGTH_LONG
                            ).show()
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
