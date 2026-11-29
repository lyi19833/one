package com.coinkeeper.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.coinkeeper.app.data.DailyTask
import com.coinkeeper.app.data.ManagedApp
import com.coinkeeper.app.data.PrefsManager
import com.coinkeeper.app.data.TaskLog
import com.coinkeeper.app.service.CoinRewardPool
import com.coinkeeper.app.service.PendingAutoClickManager
import com.coinkeeper.app.ui.dialogs.AddManagedAppDialog
import com.coinkeeper.app.ui.screens.AssetReportTab
import com.coinkeeper.app.ui.screens.SettingsTab
import com.coinkeeper.app.ui.screens.TodayGridTab
import com.coinkeeper.app.ui.screens.TodayInboxTab
import com.coinkeeper.app.ui.theme.CoinColors
import com.coinkeeper.app.ui.theme.CoinKeeperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private var pendingCheckinTaskId: Long? = null
    private var pendingCheckinStartTime: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        CoinRewardPool.pruneOld()
        lifecycleScope.launch(Dispatchers.IO) {
            CoinKeeperApp.instance.database.appDao()
                .pruneOldArchivedNotifications(CoinRewardPool.getStartOfTodayMillis())
        }
        setContent {
            CoinKeeperTheme {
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

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onLaunchTask: (DailyTask, ManagedApp?) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddAppSheet by remember { mutableStateOf(false) }

    val navItems = listOf(
        NavTab("任务", Icons.Filled.GridView, Icons.Outlined.GridView),
        NavTab("收纳", Icons.Filled.Inbox, Icons.Outlined.Inbox),
        NavTab("资产", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        NavTab("设置", Icons.Filled.Tune, Icons.Outlined.Tune)
    )

    Scaffold(
        containerColor = CoinColors.CreamCanvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CoinColors.CreamCanvas,
                    titleContentColor = CoinColors.InkPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(CoinColors.BrandBadgeBrush)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MonetizationOn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = when (selectedTab) {
                                0 -> "今日任务"
                                1 -> "今日收纳"
                                2 -> "金币资产"
                                else -> "规则与权限"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CoinColors.InkPrimary
                        )
                    }
                },
                actions = {
                    if (selectedTab == 0 || selectedTab == 3) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CoinColors.GoldContainer,
                            onClick = { showAddAppSheet = true },
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "添加软件",
                                    tint = CoinColors.GoldDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "添加",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoinColors.GoldDeep
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = CoinColors.CreamBorder)
                NavigationBar(
                    containerColor = CoinColors.CreamCard,
                    tonalElevation = 0.dp
                ) {
                    navItems.forEachIndexed { idx, item ->
                        val selected = selectedTab == idx
                        NavigationBarItem(
                            selected = selected,
                            onClick = { selectedTab = idx },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CoinColors.GoldDeep,
                                selectedTextColor = CoinColors.GoldDeep,
                                unselectedIconColor = CoinColors.InkMuted,
                                unselectedTextColor = CoinColors.InkMuted,
                                indicatorColor = CoinColors.GoldContainer
                            )
                        )
                    }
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
