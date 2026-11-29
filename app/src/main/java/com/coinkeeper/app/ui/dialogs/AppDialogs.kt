package com.coinkeeper.app.ui.dialogs

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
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
import com.coinkeeper.app.data.MuteIconRule
import com.coinkeeper.app.ui.components.AppIconBadge
import com.coinkeeper.app.ui.components.categoryToVector
import com.coinkeeper.app.ui.theme.CoinColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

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
        containerColor = CoinColors.CreamCard,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("编辑软件配置", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = CoinColors.InkPrimary)
                IconButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        managedApp?.let { dao.deleteApp(it) }
                        dao.deleteTasksByPackage(task.packageName)
                    }
                    onDismiss()
                }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = CoinColors.CoralDanger)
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter { c -> c.isDigit() } },
                    label = { Text("金币汇率 (多少金币=1元)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tabText,
                    onValueChange = { tabText = it },
                    label = { Text("福利页底部标签") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("设为时长追踪任务", fontSize = 13.sp, color = CoinColors.InkPrimary)
                    Switch(checked = isDuration, onCheckedChange = { isDuration = it })
                }
                if (isDuration) {
                    OutlinedTextField(
                        value = targetMinText,
                        onValueChange = { targetMinText = it.filter { c -> c.isDigit() } },
                        label = { Text("每日目标分钟") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("未安装时的备用矢量图标", fontSize = 12.sp, color = CoinColors.InkSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        val sel = iconCat == cat
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) CoinColors.GoldContainer else CoinColors.CreamSurface)
                                .border(
                                    1.dp,
                                    if (sel) CoinColors.GoldPrimary else CoinColors.CreamBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { iconCat = cat }
                        ) {
                            Icon(
                                categoryToVector(cat),
                                contentDescription = cat,
                                tint = if (sel) CoinColors.GoldDeep else CoinColors.InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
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
                },
                shape = RoundedCornerShape(12.dp)
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = CoinColors.InkSecondary) }
        }
    )
}

@Composable
fun MuteRulesManageDialog(rules: List<MuteIconRule>, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoinColors.CreamCard,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "已学习的广告静音图标 (${rules.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = CoinColors.InkPrimary
            )
        },
        text = {
            if (rules.isEmpty()) {
                Text(
                    text = "在广告页手动点一次小喇叭，系统会自动记住它的控件指纹和位置。",
                    fontSize = 13.sp,
                    color = CoinColors.InkSecondary
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rules, key = { it.id }) { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${r.appName} (学习 ${r.learnCount} 次)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = CoinColors.InkPrimary
                                )
                                val detail = r.viewIdResName.substringAfterLast('/').ifBlank {
                                    r.contentDesc.ifBlank {
                                        String.format(Locale.getDefault(), "坐标 (%.0f%%, %.0f%%)", r.xRatio * 100, r.yRatio * 100)
                                    }
                                }
                                Text(
                                    text = "指纹：$detail",
                                    fontSize = 11.sp,
                                    color = CoinColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) { dao.deleteMuteIconRule(r) }
                            }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "删除",
                                    tint = CoinColors.InkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) { Text("关闭") }
        }
    )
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
        containerColor = CoinColors.CreamCard,
        shape = RoundedCornerShape(24.dp),
        title = { Text("添加金币软件", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = CoinColors.InkPrimary) },
        text = {
            Column(modifier = Modifier.heightIn(max = 400.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索已安装应用") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = CoinColors.GoldPrimary) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customTabText,
                    onValueChange = { customTabText = it },
                    label = { Text("默认福利页底部标签") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered.take(40), key = { it.first }) { (pkg, label) ->
                        val added = managedPkgs.contains(pkg)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            AppIconBadge(
                                packageName = pkg,
                                category = "COIN",
                                accent = CoinColors.GoldPrimary,
                                size = 34.dp,
                                cornerRadius = 9.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CoinColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pkg,
                                    fontSize = 10.sp,
                                    color = CoinColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CoinColors.GoldPrimary
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) { Text("完成") }
        }
    )
}
