package com.coinkeeper.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.DailyTask
import com.coinkeeper.app.data.ManagedApp
import com.coinkeeper.app.ui.components.*
import com.coinkeeper.app.ui.dialogs.EditTaskAppDialog
import com.coinkeeper.app.ui.theme.CoinColors
import com.coinkeeper.app.util.RomPermissionHelper
import java.text.SimpleDateFormat
import java.util.*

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
    val progress = if (checkinTasks.isEmpty()) 0f else (completedCount.toFloat() / checkinTasks.size).coerceIn(0f, 1f)
    val percent = (progress * 100).toInt()

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 暖金活力打卡进度头卡
        item(span = { GridItemSpan(4) }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(CoinColors.HeroGoldBrush)
            ) {
                // 装饰性柔光金环
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 26.dp, y = (-26).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = (-14).dp, y = 24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                )

                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "今日金币打卡",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$completedCount",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = " / ${checkinTasks.size} 项",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (percent == 100 && checkinTasks.isNotEmpty())
                                        Icons.Outlined.EmojiEvents else Icons.Outlined.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (percent == 100 && checkinTasks.isNotEmpty()) "全部达成" else "$percent%",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.26f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "单击直接启动 · 停留满 5 秒自动打卡 · 长按编辑配置",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }
        }

        // 网格区块小标题
        item(span = { GridItemSpan(4) }) {
            SectionHeader(
                title = "每日签到",
                trailing = "长按图标可编辑或删除",
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // 4×4 奶白应用卡片
        items(checkinTasks) { task ->
            val app = appMap[task.packageName]
            val isDone = logMap[task.id]?.completed == true
            val accent = parseHexSafe(app?.accentColorHex ?: "#D97706")

            WarmCard(
                cornerRadius = 16.dp,
                containerColor = if (isDone) CoinColors.CreamSurface.copy(alpha = 0.65f) else CoinColors.CreamCard,
                borderColor = if (isDone) CoinColors.JadeSuccess.copy(alpha = 0.28f) else CoinColors.CreamBorder,
                modifier = Modifier
                    .aspectRatio(0.86f)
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
                        AppIconBadge(
                            packageName = task.packageName,
                            category = app?.iconCategory ?: "COIN",
                            accent = accent,
                            size = 44.dp,
                            cornerRadius = 13.dp,
                            dimmed = isDone
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = app?.appName ?: task.taskName,
                            fontSize = 11.sp,
                            fontWeight = if (isDone) FontWeight.Normal else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isDone) CoinColors.InkMuted else CoinColors.InkPrimary
                        )
                    }

                    if (isDone) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(CoinColors.JadeSuccess)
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

        // 添加按钮卡
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CoinColors.GoldSoft.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, CoinColors.GoldPrimary.copy(alpha = 0.30f)),
                modifier = Modifier
                    .aspectRatio(0.86f)
                    .clickable { onOpenAdd() }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(CoinColors.GoldContainer)
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "添加",
                            tint = CoinColors.GoldDeep,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "添加软件",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoinColors.GoldDeep
                    )
                }
            }
        }

        // 时长追踪任务区
        if (durationTasks.isNotEmpty()) {
            item(span = { GridItemSpan(4) }) {
                SectionHeader(
                    title = "时长任务",
                    trailing = "自动读取今日使用时长",
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(durationTasks, span = { GridItemSpan(4) }) { dTask ->
                val used = RomPermissionHelper.getTodayUsageMinutes(context, dTask.packageName)
                val target = dTask.targetMinutes.coerceAtLeast(1)
                val ratio = (used.toFloat() / target).coerceIn(0f, 1f)
                val reached = used >= target
                val app = appMap[dTask.packageName]
                val accent = parseHexSafe(app?.accentColorHex ?: "#D97706")

                WarmCard(
                    cornerRadius = 16.dp,
                    borderColor = if (reached) CoinColors.JadeSuccess.copy(alpha = 0.32f) else CoinColors.CreamBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onLaunchTask(dTask, app) },
                            onLongClick = { editingPair = Pair(dTask, app) }
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        AppIconBadge(
                            packageName = dTask.packageName,
                            category = app?.iconCategory ?: "VIDEO",
                            accent = accent,
                            size = 42.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app?.appName ?: dTask.taskName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoinColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = if (reached) "已达标 · ${used}m" else "$used / ${target}m",
                                    containerColor = if (reached) CoinColors.JadeSoft else CoinColors.GoldContainer,
                                    contentColor = if (reached) CoinColors.JadeSuccess else CoinColors.OnGoldContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (reached) CoinColors.JadeSuccess else CoinColors.GoldPrimary,
                                trackColor = CoinColors.CreamSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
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
