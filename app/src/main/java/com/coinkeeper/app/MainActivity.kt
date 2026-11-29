package com.coinkeeper.app

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.coinkeeper.app.data.*
import com.coinkeeper.app.service.CoinRewardPool
import com.coinkeeper.app.service.PendingAutoClickManager
import com.coinkeeper.app.util.PhraseExtractor
import com.coinkeeper.app.util.RomPermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

val TealPrimary = Color(0xFF0D9488)
val SlateMuted = Color(0xFF94A3B8)
val SurfaceBg = Color(0xFFF8FAFC)
val AmberAccent = Color(0xFFF59E0B)

class MainActivity : ComponentActivity() {
    private var pendingCheckinTaskId: Long? = null
    private var pendingCheckinStartTime: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CoinRewardPool.pruneOld()
        lifecycleScope.launch(Dispatchers.IO) {
            CoinKeeperApp.instance.database.appDao()
                .pruneOldArchivedNotifications(CoinRewardPool.getStartOfTodayMillis())
        }
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = TealPrimary,
                    background = SurfaceBg,
                    surface = Color.White
                )
            ) {
                MainScreen(
                    onLaunchTask = { task, managedApp ->
                        val intent = packageManager.getLaunchIntentForPackage(task.packageName)
                        if (intent != null) {
                            if (task.type == "CHECKIN") {
                                pendingCheckinTaskId = task.id
                                pendingCheckinStartTime = System.currentTimeMillis()
                                val prefs = PrefsManager(this)
                                if (prefs.autoClickTabEnabled && managedApp != null) {
                                    PendingAutoClickManager.schedule(task.packageName, managedApp.welfareTabText)
                                }
                            }
                            startActivity(intent)
                        } else {
                            Toast.makeText(this, "未安装 (${task.packageName})", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CoinRewardPool.pruneOld()
        val taskId = pendingCheckinTaskId
        if (taskId != null && System.currentTimeMillis() - pendingCheckinStartTime >= 5000L) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            lifecycleScope.launch(Dispatchers.IO) {
                val dao = CoinKeeperApp.instance.database.appDao()
                val existing = dao.getTaskLog(today, taskId)
                dao.upsertTaskLog(
                    existing?.copy(completed = true, completedAt = System.currentTimeMillis())
                        ?: TaskLog(date = today, taskId = taskId, completed = true, completedAt = System.currentTimeMillis())
                )
            }
            Toast.makeText(this, "已自动标记完成", Toast.LENGTH_SHORT).show()
        }
        pendingCheckinTaskId = null
    }
}

fun categoryToVector(category: String): ImageVector = when (category) {
    "BOOK" -> Icons.Outlined.MenuBook
    "AUDIO" -> Icons.Outlined.Headphones
    "VIDEO" -> Icons.Outlined.PlayCircle
    "MUSIC" -> Icons.Outlined.MusicNote
    "NEWS" -> Icons.Outlined.Article
    "BROWSER" -> Icons.Outlined.Language
    else -> Icons.Outlined.MonetizationOn
}

fun parseHexSafe(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    TealPrimary
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onLaunchTask: (DailyTask, ManagedApp?) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddAppSheet by remember { mutableStateOf(false) }

    val navItems = listOf(
        Pair("任务", Icons.Outlined.GridView),
        Pair("收纳", Icons.Outlined.Inbox),
        Pair("资产", Icons.Outlined.AccountBalanceWallet),
        Pair("设置", Icons.Outlined.Tune)
    )

    Scaffold(
        containerColor = SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceBg),
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "今日任务"
                            1 -> "今日收纳"
                            2 -> "金币资产"
                            else -> "规则与权限"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    if (selectedTab == 0 || selectedTab == 3) {
                        IconButton(onClick = { showAddAppSheet = true }) {
                            Icon(Icons.Outlined.AddCircleOutline, contentDescription = "添加软件", tint = TealPrimary)
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 2.dp) {
                navItems.forEachIndexed { idx, item ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(item.second, contentDescription = item.first) },
                        label = { Text(item.first, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = TealPrimary,
                            selectedTextColor = TealPrimary,
                            unselectedIconColor = SlateMuted,
                            unselectedTextColor = SlateMuted,
                            indicatorColor = TealPrimary.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> TodayGridTab(onLaunchTask = onLaunchTask, onOpenAdd = { showAddAppSheet = true })
                1 -> TodayInboxTab()
                2 -> AssetReportTab()
                3 -> SettingsTab(onOpenAddApp = { showAddAppSheet = true })
            }
        }

        if (showAddAppSheet) {
            AddManagedAppDialog(onDismiss = { showAddAppSheet = false })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayGridTab(onLaunchTask: (DailyTask, ManagedApp?) -> Unit, onOpenAdd: () -> Unit) {
    val context = LocalContext.current
    val dao = CoinKeeperApp.instance.database.appDao()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val tasks by dao.getAllTasks().collectAsState(initial = emptyList())
    val apps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val appMap = apps.associateBy { it.packageName }
    val logs by dao.getTaskLogsByDate(today).collectAsState(initial = emptyList())
    val logMap = logs.associateBy { it.taskId }

    var editingPair by remember { mutableStateOf<Pair<DailyTask, ManagedApp?>?>(null) }

    val checkinTasks = tasks.filter { it.type == "CHECKIN" }
    val durationTasks = tasks.filter { it.type == "DURATION" }
    val completedCount = checkinTasks.count { logMap[it.id]?.completed == true }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("打卡进度 · 长按图标可编辑或删除", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "$completedCount / ${checkinTasks.size}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TealPrimary
                    )
                }
                CircularProgressIndicator(
                    progress = {
                        if (checkinTasks.isEmpty()) 0f
                        else (completedCount.toFloat() / checkinTasks.size).coerceIn(0f, 1f)
                    },
                    color = TealPrimary,
                    trackColor = TealPrimary.copy(alpha = 0.14f),
                    strokeWidth = 5.dp,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(checkinTasks) { task ->
                val app = appMap[task.packageName]
                val isDone = logMap[task.id]?.completed == true
                val accent = parseHexSafe(app?.accentColorHex ?: "#0D9488")

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier
                        .aspectRatio(0.88f)
                        .combinedClickable(
                            onClick = { onLaunchTask(task, app) },
                            onLongClick = { editingPair = Pair(task, app) }
                        )
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDone) SlateMuted.copy(alpha = 0.12f) else accent.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = categoryToVector(app?.iconCategory ?: "COIN"),
                                    contentDescription = task.taskName,
                                    tint = if (isDone) SlateMuted else accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app?.appName ?: task.taskName,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isDone) SlateMuted else Color(0xFF1E293B)
                            )
                        }

                        if (isDone) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(TealPrimary)
                            ) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = "已签",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .aspectRatio(0.88f)
                        .border(1.dp, SlateMuted.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable { onOpenAdd() }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "添加", tint = SlateMuted, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("添加", fontSize = 11.sp, color = SlateMuted)
                    }
                }
            }
        }

        if (durationTasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            durationTasks.forEach { dTask ->
                val used = RomPermissionHelper.getTodayUsageMinutes(context, dTask.packageName)
                val app = appMap[dTask.packageName]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .combinedClickable(
                            onClick = { onLaunchTask(dTask, app) },
                            onLongClick = { editingPair = Pair(dTask, app) }
                        )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Timer, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(app?.appName ?: dTask.taskName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            Text("$used / ${dTask.targetMinutes}m", fontSize = 12.sp, color = TealPrimary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (used.toFloat() / dTask.targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = TealPrimary,
                            trackColor = TealPrimary.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                        )
                    }
                }
            }
        }
    }

    editingPair?.let { (task, app) ->
        EditTaskAppDialog(
            task = task,
            managedApp = app,
            onDismiss = { editingPair = null }
        )
    }
}

@Composable
fun EditTaskAppDialog(task: DailyTask, managedApp: ManagedApp?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()

    var appName by remember { mutableStateOf(managedApp?.appName ?: task.taskName) }
    var rateText by remember { mutableStateOf((managedApp?.exchangeRate ?: 33000).toString()) }
    var tabText by remember { mutableStateOf(managedApp?.welfareTabText ?: "领现金") }
    var isDuration by remember { mutableStateOf(task.type == "DURATION") }
    var targetMinText by remember { mutableStateOf((task.targetMinutes.takeIf { it > 0 } ?: 50).toString()) }
    var iconCat by remember { mutableStateOf(managedApp?.iconCategory ?: "COIN") }

    val categories = listOf("COIN", "BOOK", "AUDIO", "VIDEO", "MUSIC", "NEWS", "BROWSER")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("编辑软件配置", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                IconButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        managedApp?.let { dao.deleteApp(it) }
                        dao.deleteTasksByPackage(task.packageName)
                    }
                    onDismiss()
                }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = Color(0xFFEF4444))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter { c -> c.isDigit() } },
                    label = { Text("金币汇率 (多少金币=1元)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tabText,
                    onValueChange = { tabText = it },
                    label = { Text("福利页底部标签") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("设为时长追踪任务", fontSize = 13.sp)
                    Switch(checked = isDuration, onCheckedChange = { isDuration = it })
                }
                if (isDuration) {
                    OutlinedTextField(
                        value = targetMinText,
                        onValueChange = { targetMinText = it.filter { c -> c.isDigit() } },
                        label = { Text("每日目标分钟") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("矢量图标风格", fontSize = 12.sp, color = SlateMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        val sel = iconCat == cat
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) TealPrimary.copy(alpha = 0.16f) else SurfaceBg)
                                .border(1.dp, if (sel) TealPrimary else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { iconCat = cat }
                        ) {
                            Icon(categoryToVector(cat), contentDescription = cat, tint = if (sel) TealPrimary else SlateMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch(Dispatchers.IO) {
                    val newRate = rateText.toIntOrNull()?.coerceAtLeast(1) ?: 33000
                    val updatedApp = (managedApp ?: ManagedApp(packageName = task.packageName, appName = appName)).copy(
                        appName = appName.ifBlank { task.taskName },
                        exchangeRate = newRate,
                        welfareTabText = tabText.ifBlank { "领现金" },
                        iconCategory = iconCat
                    )
                    dao.insertApp(updatedApp)
                    dao.updateTask(
                        task.copy(
                            taskName = updatedApp.appName,
                            type = if (isDuration) "DURATION" else "CHECKIN",
                            targetMinutes = if (isDuration) (targetMinText.toIntOrNull() ?: 50) else 0
                        )
                    )
                }
                onDismiss()
            }) { Text("保存", color = TealPrimary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = SlateMuted) }
        }
    )
}

@Composable
fun TodayInboxTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()
    val startOfDay = remember { CoinRewardPool.getStartOfTodayMillis() }

    val rewards by CoinRewardPool.rewards.collectAsState()
    val todayRewards = rewards.filter { it.timestamp >= startOfDay }
    val todayArchived by dao.getTodayArchivedNotifications(startOfDay).collectAsState(initial = emptyList())
    val apps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val appMap = apps.associateBy { it.packageName }
    val rules by dao.getAllKeywordRules().collectAsState(initial = emptyList())

    var selectedSubTab by remember { mutableIntStateOf(0) }
    var releaseTarget by remember { mutableStateOf<ArchivedNotification?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                label = { Text("已收纳 (${todayArchived.size})") }
            )
            FilterChip(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                label = { Text("金币池 (${todayRewards.size})") }
            )
            FilterChip(
                selected = selectedSubTab == 2,
                onClick = { selectedSubTab = 2 },
                label = { Text("规则 (${rules.count { !it.isBlocked && it.hitCount >= 3 }})") }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedSubTab) {
            0 -> {
                if (todayArchived.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("今日暂无已收纳通知", color = SlateMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(todayArchived) { item ->
                            val app = appMap[item.packageName]
                            val accent = parseHexSafe(app?.accentColorHex ?: "#64748B")
                            val fullText = "${item.title} ${item.content}"
                            val matchingRule = rules.firstOrNull {
                                it.packageName == item.packageName && !it.isBlocked && fullText.contains(it.keyword)
                            }
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                    ) {
                                        Icon(categoryToVector(app?.iconCategory ?: "COIN"), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f).clickable {
                                            val pi = CoinRewardPool.getArchivedIntent(item.notifKey)
                                            if (pi != null) {
                                                try { pi.send() } catch (_: Exception) {}
                                            } else {
                                                context.packageManager.getLaunchIntentForPackage(item.packageName)
                                                    ?.let { context.startActivity(it) }
                                            }
                                        }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.appName, fontSize = 11.sp, color = TealPrimary, fontWeight = FontWeight.Medium)
                                            if (matchingRule != null && matchingRule.hitCount < 3) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    "学习中 ${matchingRule.hitCount}/3",
                                                    fontSize = 10.sp,
                                                    color = AmberAccent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(item.title.ifBlank { item.content }, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (item.title.isNotBlank() && item.content.isNotBlank()) {
                                            Text(item.content, fontSize = 11.sp, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick = { releaseTarget = item }) {
                                        Icon(Icons.Outlined.CheckCircleOutline, contentDescription = "放行并学习", tint = TealPrimary, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) { dao.deleteArchivedNotification(item) }
                                    }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清除", tint = SlateMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (todayRewards.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("今日暂无待领金币通知", color = SlateMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(todayRewards) { item ->
                            val app = appMap[item.packageName]
                            val accent = parseHexSafe(app?.accentColorHex ?: "#0D9488")
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f))
                                    ) {
                                        Icon(categoryToVector(app?.iconCategory ?: "COIN"), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f).clickable {
                                            try {
                                                item.pendingIntent?.send()
                                                CoinRewardPool.remove(item.key)
                                            } catch (_: Exception) {}
                                        }
                                    ) {
                                        Text(item.title.ifBlank { item.appName }, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.content, fontSize = 12.sp, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = {
                                        try {
                                            item.pendingIntent?.send()
                                            CoinRewardPool.remove(item.key)
                                        } catch (_: Exception) {}
                                    }) {
                                        Icon(Icons.Outlined.ArrowOutward, contentDescription = "领取", tint = TealPrimary, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = {
                                        CoinRewardPool.remove(item.key)
                                        scope.launch(Dispatchers.IO) {
                                            val phrases = PhraseExtractor.extractCandidatePhrases(item.title, item.content)
                                            val blockKw = phrases.firstOrNull() ?: item.title.take(4)
                                            if (blockKw.isNotBlank()) {
                                                dao.upsertKeywordRule(
                                                    KeywordRule(
                                                        packageName = item.packageName,
                                                        appName = item.appName,
                                                        channelId = item.channelId,
                                                        keyword = blockKw,
                                                        hitCount = 0,
                                                        isBlocked = true
                                                    )
                                                )
                                            }
                                        }
                                        Toast.makeText(context, "已拉黑此类推送", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "标为垃圾", tint = SlateMuted, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (rules.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("在「已收纳」点勾选图标即可点词学习规则", color = SlateMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rules) { rule ->
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(rule.appName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            val statusText = when {
                                                rule.isBlocked -> "已拉黑"
                                                rule.hitCount >= 3 -> if (rule.actionType == "KEEP_IN_SYSTEM") "放行至系统栏" else "收入金币池"
                                                else -> "学习中 ${rule.hitCount}/3"
                                            }
                                            Text(
                                                statusText,
                                                fontSize = 11.sp,
                                                color = if (rule.isBlocked) Color(0xFFEF4444) else if (rule.hitCount >= 3) TealPrimary else AmberAccent
                                            )
                                        }
                                        Text("关键词：${rule.keyword}", fontSize = 12.sp, color = SlateMuted)
                                    }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) { dao.deleteKeywordRule(rule) }
                                    }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除规则", tint = SlateMuted, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    releaseTarget?.let { target ->
        PhraseLearnReleaseDialog(
            item = target,
            onDismiss = { releaseTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhraseLearnReleaseDialog(item: ArchivedNotification, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()

    val candidates = remember(item) { PhraseExtractor.extractCandidatePhrases(item.title, item.content) }
    var selectedPhrase by remember { mutableStateOf(candidates.firstOrNull().orEmpty()) }
    var actionType by remember { mutableStateOf("KEEP_IN_SYSTEM") }
    var instantPromote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("点词放行学习 (${item.appName})", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("选择 3~4 字连续关键词（满 3 次自动生效）：", fontSize = 12.sp, color = SlateMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidates.forEach { phrase ->
                        FilterChip(
                            selected = selectedPhrase == phrase,
                            onClick = { selectedPhrase = phrase },
                            label = { Text(phrase, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = selectedPhrase,
                    onValueChange = { selectedPhrase = it },
                    label = { Text("当前学习词组") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = actionType == "KEEP_IN_SYSTEM",
                        onClick = { actionType = "KEEP_IN_SYSTEM" },
                        label = { Text("留系统栏", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = actionType == "COIN_POOL",
                        onClick = { actionType = "COIN_POOL" },
                        label = { Text("进金币池", fontSize = 12.sp) }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("直接永久放行 (跳过3次学习)", fontSize = 12.sp)
                    Switch(checked = instantPromote, onCheckedChange = { instantPromote = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kw = selectedPhrase.trim()
                if (kw.isBlank()) return@TextButton
                scope.launch(Dispatchers.IO) {
                    val existing = dao.findRuleSync(item.packageName, kw)
                    val newCount = if (instantPromote) 3 else ((existing?.hitCount ?: 0) + 1)
                    dao.upsertKeywordRule(
                        KeywordRule(
                            id = existing?.id ?: 0,
                            packageName = item.packageName,
                            appName = item.appName,
                            channelId = item.channelId,
                            keyword = kw,
                            actionType = actionType,
                            hitCount = newCount,
                            isBlocked = false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    dao.deleteArchivedNotification(item)
                }
                val msg = if (instantPromote) "已永久放行 [$kw]" else "已记录学习 [$kw]"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text("确认放行", color = TealPrimary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = SlateMuted) }
        }
    )
}

@Composable
fun AssetReportTab() {
    val dao = CoinKeeperApp.instance.database.appDao()
    val snapshots by dao.getAllSnapshots().collectAsState(initial = emptyList())
    val withdraws by dao.getAllWithdrawRecords().collectAsState(initial = emptyList())
    val apps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val appMap = apps.associateBy { it.packageName }

    val latestPerApp = snapshots.groupBy { it.packageName }.mapValues { it.value.first() }
    val totalRmb = latestPerApp.values.sumOf { it.totalRmb }
    val totalWithdrawn = withdraws.sumOf { it.amount }
    var showWithdraws by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Surface(shape = RoundedCornerShape(18.dp), color = TealPrimary, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("当前折算总余额", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(String.format(Locale.getDefault(), "¥ %.2f", totalRmb), fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("累计已提现", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(String.format(Locale.getDefault(), "¥ %.2f", totalWithdrawn), fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("单击悬浮球记账 · 双击悬浮球一键静音", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showWithdraws, onClick = { showWithdraws = false }, label = { Text("平台余额 (${latestPerApp.size})") })
            FilterChip(selected = showWithdraws, onClick = { showWithdraws = true }, label = { Text("提现记录 (${withdraws.size})") })
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!showWithdraws) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(latestPerApp.values.toList()) { snap ->
                    val app = appMap[snap.packageName]
                    val accent = parseHexSafe(app?.accentColorHex ?: "#0D9488")
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f))
                            ) {
                                Icon(categoryToVector(app?.iconCategory ?: "COIN"), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.appName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${snap.coins} 金币 · ¥${snap.cash}", fontSize = 12.sp, color = SlateMuted)
                            }
                            Text(String.format(Locale.getDefault(), "¥%.2f", snap.totalRmb), fontWeight = FontWeight.Bold, color = TealPrimary)
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(withdraws) { rec ->
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(TealPrimary.copy(alpha = 0.14f))
                            ) {
                                Icon(Icons.Outlined.Payments, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.appName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(rec.date, fontSize = 12.sp, color = SlateMuted)
                            }
                            Text(String.format(Locale.getDefault(), "+¥%.2f", rec.amount), fontWeight = FontWeight.Bold, color = TealPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTab(onOpenAddApp: () -> Unit) {
    val context = LocalContext.current
    val dao = CoinKeeperApp.instance.database.appDao()
    val prefs = remember { PrefsManager(context) }

    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var baseUrl by remember { mutableStateOf(prefs.apiBaseUrl) }
    var visionModel by remember { mutableStateOf(prefs.visionModelName) }

    var fullTakeover by remember { mutableStateOf(prefs.fullTakeoverEnabled) }
    var adAutoMute by remember { mutableStateOf(prefs.adAutoMuteEnabled) }
    var adLearnMute by remember { mutableStateOf(prefs.adLearnMuteIconEnabled) }
    var floatingEnabled by remember { mutableStateOf(prefs.floatingEnabled) }
    var onlyWelfare by remember { mutableStateOf(prefs.onlyShowOnWelfarePage) }
    var autoCaptureDaily by remember { mutableStateOf(prefs.autoCaptureOnceDaily) }
    var autoClickTab by remember { mutableStateOf(prefs.autoClickTabEnabled) }

    val muteRules by dao.getAllMuteIconRules().collectAsState(initial = emptyList())
    var showMuteRulesDialog by remember { mutableStateOf(false) }

    val notifOk = RomPermissionHelper.isNotificationGranted(context)
    val usageOk = RomPermissionHelper.isUsageStatsGranted(context)
    val overlayOk = RomPermissionHelper.isOverlayGranted(context)
    val accOk = RomPermissionHelper.isAccessibilityGranted(context)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DeepSeek 视觉接口", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it; prefs.apiKey = it },
                        label = { Text("API Key (sk-...)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it; prefs.apiBaseUrl = it },
                        label = { Text("Base URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = visionModel,
                        onValueChange = { visionModel = it; prefs.visionModelName = it },
                        label = { Text("视觉模型名") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("广告静音与接管策略", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    SettingSwitchRow("广告自动静音 (学图标+音量兜底)", adAutoMute) { adAutoMute = it; prefs.adAutoMuteEnabled = it }
                    SettingSwitchRow("自动学习点击过的广告静音图标", adLearnMute) { adLearnMute = it; prefs.adLearnMuteIconEnabled = it }
                    SettingSwitchRow("通知栏默认一键全回收", fullTakeover) { fullTakeover = it; prefs.fullTakeoverEnabled = it }
                    SettingSwitchRow("悬浮球 (单击记账 · 双击一键静音)", floatingEnabled) { floatingEnabled = it; prefs.floatingEnabled = it }
                    SettingSwitchRow("仅福利/提现/广告页弹出悬浮球", onlyWelfare) { onlyWelfare = it; prefs.onlyShowOnWelfarePage = it }
                    SettingSwitchRow("进福利页自动记账(每日1次)", autoCaptureDaily) { autoCaptureDaily = it; prefs.autoCaptureOnceDaily = it }
                    SettingSwitchRow("签到自动点底部标签", autoClickTab) { autoClickTab = it; prefs.autoClickTabEnabled = it }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenAddApp, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("添加软件", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { showMuteRulesDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("静音图标库 (${muteRules.size})", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("小米 / OPPO 权限体检", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    PermissionRow("通知使用权", notifOk) { RomPermissionHelper.openNotificationSettings(context) }
                    PermissionRow("使用情况访问", usageOk) { RomPermissionHelper.openUsageStatsSettings(context) }
                    PermissionRow("悬浮窗权限", overlayOk) { RomPermissionHelper.openOverlaySettings(context) }
                    PermissionRow("无障碍服务 (关闭系统快捷方式)", accOk) { RomPermissionHelper.openAccessibilitySettings(context) }
                    PermissionRow("自启动与后台保活", true) { RomPermissionHelper.openAutoStartSettings(context) }
                }
            }
        }
    }

    if (showMuteRulesDialog) {
        MuteRulesManageDialog(rules = muteRules, onDismiss = { showMuteRulesDialog = false })
    }
}

@Composable
fun MuteRulesManageDialog(rules: List<MuteIconRule>, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("已学习的广告静音图标 (${rules.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            if (rules.isEmpty()) {
                Text("在广告页手动点一次小喇叭，系统会自动记住它的控件指纹和位置。", fontSize = 13.sp, color = SlateMuted)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rules) { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${r.appName} (学习 ${r.learnCount} 次)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val detail = r.viewIdResName.substringAfterLast('/').ifBlank {
                                    r.contentDesc.ifBlank {
                                        String.format(Locale.getDefault(), "坐标 (%.0f%%, %.0f%%)", r.xRatio * 100, r.yRatio * 100)
                                    }
                                }
                                Text("指纹：$detail", fontSize = 11.sp, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) { dao.deleteMuteIconRule(r) }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = SlateMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭", color = TealPrimary) }
        }
    )
}

@Composable
fun PermissionRow(title: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp)
    ) {
        Text(title, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = if (granted) TealPrimary else AmberAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun SettingSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    ) {
        Text(title, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AddManagedAppDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()
    val managedApps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val managedPkgs = managedApps.map { it.packageName }.toSet()

    var query by remember { mutableStateOf("") }
    var customTabText by remember { mutableStateOf("领现金") }

    val installedApps = remember {
        val pm = context.packageManager
        pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
            .map { Pair(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.second }
    }

    val filtered = installedApps.filter {
        query.isBlank() || it.second.contains(query, ignoreCase = true) || it.first.contains(query, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加金币软件", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索已安装应用") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customTabText,
                    onValueChange = { customTabText = it },
                    label = { Text("默认福利页底部标签") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered.take(40)) { (pkg, label) ->
                        val added = managedPkgs.contains(pkg)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pkg, fontSize = 10.sp, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Switch(
                                checked = added,
                                onCheckedChange = { checked ->
                                    scope.launch(Dispatchers.IO) {
                                        if (checked) {
                                            dao.insertApp(ManagedApp(packageName = pkg, appName = label, welfareTabText = customTabText))
                                            dao.insertTask(DailyTask(packageName = pkg, taskName = label, type = "CHECKIN"))
                                        } else {
                                            managedApps.find { it.packageName == pkg }?.let { dao.deleteApp(it) }
                                            dao.deleteTasksByPackage(pkg)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成", color = TealPrimary) }
        }
    )
}
