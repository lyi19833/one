package com.coinkeeper.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.coinkeeper.app.data.*
import com.coinkeeper.app.service.CoinRewardPool
import com.coinkeeper.app.service.PendingAutoClickManager
import com.coinkeeper.app.util.RomPermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private var pendingCheckinTaskId: Long? = null
    private var pendingCheckinStartTime: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0D9488))) {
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
                            Toast.makeText(this, "未安装该应用 (${task.packageName})", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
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
            Toast.makeText(this, "检测到已返回，自动标记为「已签到」", Toast.LENGTH_SHORT).show()
        }
        pendingCheckinTaskId = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onLaunchTask: (DailyTask, ManagedApp?) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("今日任务", "金币池", "资产报表", "设置")
    val icons = listOf(Icons.Default.CheckCircle, Icons.Default.Notifications, Icons.Default.AccountBalanceWallet, Icons.Default.Settings)

    Scaffold(
        topBar = { TopAppBar(title = { Text("金币管家 v1.1 · ${tabs[selectedTab]}") }) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { idx, title ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icons[idx], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> TodayTasksTab(onLaunchTask)
                1 -> CoinPoolTab()
                2 -> AssetReportTab()
                3 -> SettingsTab()
            }
        }
    }
}

@Composable
fun TodayTasksTab(onLaunchTask: (DailyTask, ManagedApp?) -> Unit) {
    val context = LocalContext.current
    val dao = CoinKeeperApp.instance.database.appDao()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val tasks by dao.getAllTasks().collectAsState(initial = emptyList())
    val apps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val appMap = apps.associateBy { it.packageName }
    val logs by dao.getTaskLogsByDate(today).collectAsState(initial = emptyList())
    val logMap = logs.associateBy { it.taskId }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tasks) { task ->
            val log = logMap[task.id]
            val usedMinutes = if (task.type == "DURATION") RomPermissionHelper.getTodayUsageMinutes(context, task.packageName) else 0
            val isDone = if (task.type == "DURATION") usedMinutes >= task.targetMinutes else (log?.completed == true)

            Card(
                modifier = Modifier.fillMaxWidth().clickable { onLaunchTask(task, appMap[task.packageName]) },
                colors = CardDefaults.cardColors(containerColor = if (isDone) Color(0xFFE6F4F1) else MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(task.taskName, fontWeight = FontWeight.Bold)
                        Text(if (isDone) "已完成" else "去完成 >", color = if (isDone) Color(0xFF0D9488) else Color.Gray)
                    }
                    if (task.type == "DURATION") {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (usedMinutes.toFloat() / task.targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("今日已用 $usedMinutes / ${task.targetMinutes} 分钟", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun CoinPoolTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rewards by CoinRewardPool.rewards.collectAsState()
    val dao = CoinKeeperApp.instance.database.appDao()
    val archived by dao.getArchivedNotifications().collectAsState(initial = emptyList())
    val sampleCount by dao.getSampleCount().collectAsState(initial = 0)
    var showArchived by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !showArchived, onClick = { showArchived = false }, label = { Text("待领金币 (${rewards.size})") })
            FilterChip(selected = showArchived, onClick = { showArchived = true }, label = { Text("已收纳垃圾 (${archived.size})") })
            Spacer(modifier = Modifier.weight(1f))
            Text("已学习 $sampleCount 条", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (!showArchived) {
            if (rewards.isEmpty()) {
                Text("暂无待领金币推送，收到后会第一时间汇总在这里。", color = Color.Gray)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rewards) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().clickable {
                                    try {
                                        item.pendingIntent?.send()
                                        CoinRewardPool.remove(item.key)
                                    } catch (_: Exception) {}
                                }) {
                                    Text("${item.appName} · ${item.title}", fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                                    Text(item.content, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = {
                                        CoinRewardPool.remove(item.key)
                                        scope.launch(Dispatchers.IO) {
                                            dao.insertArchivedNotification(
                                                ArchivedNotification(
                                                    packageName = item.packageName,
                                                    appName = item.appName,
                                                    title = item.title,
                                                    content = item.content,
                                                    timestamp = item.timestamp
                                                )
                                            )
                                            dao.insertSample(
                                                NotificationSample(
                                                    packageName = item.packageName,
                                                    appName = item.appName,
                                                    title = item.title,
                                                    content = item.content,
                                                    isUseful = false
                                                )
                                            )
                                        }
                                        Toast.makeText(context, "已标为垃圾，系统已记住", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Text("标为垃圾", color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(archived) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${item.appName} · ${item.title}", fontWeight = FontWeight.Medium)
                            Text(item.content, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        dao.insertSample(
                                            NotificationSample(
                                                packageName = item.packageName,
                                                appName = item.appName,
                                                title = item.title,
                                                content = item.content,
                                                isUseful = true
                                            )
                                        )
                                        dao.deleteArchivedNotification(item)
                                    }
                                    Toast.makeText(context, "已标为有用，下次类似推送将自动放行", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("标为有用（学习放行）", color = Color(0xFF0D9488))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssetReportTab() {
    val dao = CoinKeeperApp.instance.database.appDao()
    val snapshots by dao.getAllSnapshots().collectAsState(initial = emptyList())
    val latestPerApp = snapshots.groupBy { it.packageName }.mapValues { it.value.first() }
    val totalRmb = latestPerApp.values.sumOf { it.totalRmb }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0D9488))) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("各平台折算总资产", color = Color.White.copy(alpha = 0.85f))
                Text(String.format(Locale.getDefault(), "¥ %.2f", totalRmb), style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text("进入福利页后点击悬浮球「记账」即可自动更新", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(latestPerApp.values.toList()) { snap ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(snap.appName, fontWeight = FontWeight.Bold)
                            Text("${snap.coins} 金币 + ${snap.cash} 元", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        Text(String.format(Locale.getDefault(), "≈ ¥%.2f", snap.totalRmb), fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTab() {
    val context = LocalContext.current
    val prefs = remember { PrefsManager(context) }
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var visionModel by remember { mutableStateOf(prefs.visionModelName) }
    var floatingEnabled by remember { mutableStateOf(prefs.floatingEnabled) }
    var onlyWelfare by remember { mutableStateOf(prefs.onlyShowOnWelfarePage) }
    var aiFilter by remember { mutableStateOf(prefs.aiFilterEnabled) }
    var autoClickTab by remember { mutableStateOf(prefs.autoClickTabEnabled) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("DeepSeek API 配置", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it; prefs.apiKey = it },
                label = { Text("DeepSeek API Key (sk-...)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = visionModel,
                onValueChange = { visionModel = it; prefs.visionModelName = it },
                label = { Text("视觉模型 (默认 deepseek-flash)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        item {
            HorizontalDivider()
            Spacer(modifier = Modifier.height(6.dp))
            Text("智能功能开关 (v1.1)", fontWeight = FontWeight.Bold)
            SettingSwitchRow("开启悬浮球一键截图记账", floatingEnabled) { floatingEnabled = it; prefs.floatingEnabled = it }
            SettingSwitchRow("仅在进入福利页时自动弹出悬浮球", onlyWelfare) { onlyWelfare = it; prefs.onlyShowOnWelfarePage = it }
            SettingSwitchRow("开启 DeepSeek 通知语义自学习", aiFilter) { aiFilter = it; prefs.aiFilterEnabled = it }
            SettingSwitchRow("签到跳转后自动点底部标签（可选）", autoClickTab) { autoClickTab = it; prefs.autoClickTabEnabled = it }
            Text(
                "预设标签：番茄畅听(领现金)、番茄小说/红果/汽水(福利)、抖音极速版(来赚钱)、快手极速版(去赚钱)。",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }

        item {
            HorizontalDivider()
            Spacer(modifier = Modifier.height(6.dp))
            Text("权限体检（小米 / OPPO 必开）", fontWeight = FontWeight.Bold)
            Text("提示：Android 13+ 侧载安装若无法开启无障碍，请先到「应用详情 -> 右上角三点 -> 允许受限设置」。", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { RomPermissionHelper.openNotificationSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("1. 开启通知使用权（拦截垃圾+捕获金币）")
            }
            Button(onClick = { RomPermissionHelper.openUsageStatsSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("2. 开启使用情况访问（统计看剧时长）")
            }
            Button(onClick = { RomPermissionHelper.openOverlaySettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("3. 开启悬浮窗权限（显示记账悬浮球）")
            }
            Button(onClick = { RomPermissionHelper.openAccessibilitySettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("4. 开启无障碍服务（福利页感知与截屏）")
            }
            OutlinedButton(onClick = { RomPermissionHelper.openAutoStartSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("5. 小米/OPPO 自启动与防杀后台设置")
            }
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
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
