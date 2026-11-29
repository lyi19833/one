package com.coinkeeper.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.PrefsManager
import com.coinkeeper.app.ui.components.SectionHeader
import com.coinkeeper.app.ui.components.StatusPill
import com.coinkeeper.app.ui.components.WarmCard
import com.coinkeeper.app.ui.dialogs.MuteRulesManageDialog
import com.coinkeeper.app.ui.theme.CoinColors
import com.coinkeeper.app.util.RomPermissionHelper

@Composable
fun SettingsTab(onOpenAddApp: () -> Unit) {
    val context = LocalContext.current
    val dao = CoinKeeperApp.instance.database.appDao()
    val prefs = remember { PrefsManager(context) }

    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var baseUrl by remember { mutableStateOf(prefs.apiBaseUrl) }
    var visionModel by remember { mutableStateOf(prefs.visionModelName) }
    var showApiKey by remember { mutableStateOf(false) }
    var expandApiConfig by remember { mutableStateOf(prefs.apiKey.isBlank()) }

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
    val readyCount = listOf(notifOk, usageOk, overlayOk, accOk, true).count { it }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 权限体检置顶（状态一目了然）
        item {
            WarmCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = "小米 / OPPO 权限体检", modifier = Modifier.weight(1f))
                        StatusPill(
                            text = "$readyCount / 5 已就绪",
                            containerColor = if (readyCount == 5) CoinColors.JadeSoft else CoinColors.GoldContainer,
                            contentColor = if (readyCount == 5) CoinColors.JadeSuccess else CoinColors.OnGoldContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PermissionRow("通知使用权", "收纳推送与点词学习", notifOk) {
                        RomPermissionHelper.openNotificationSettings(context)
                    }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    PermissionRow("使用情况访问", "自动统计时长任务分钟数", usageOk) {
                        RomPermissionHelper.openUsageStatsSettings(context)
                    }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    PermissionRow("悬浮窗权限", "福利页悬浮球记账与一键静音", overlayOk) {
                        RomPermissionHelper.openOverlaySettings(context)
                    }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    PermissionRow("无障碍服务", "识别福利页与广告自动静音", accOk) {
                        RomPermissionHelper.openAccessibilitySettings(context)
                    }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    PermissionRow("自启动与后台保活", "建议开启防止后台被系统清理", true) {
                        RomPermissionHelper.openAutoStartSettings(context)
                    }
                }
            }
        }

        // 2. 广告静音与接管策略
        item {
            WarmCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = "广告静音与接管策略")
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "广告自动静音",
                        subtitle = "优先点击学过的静音图标，未命中时自动降媒体音量",
                        checked = adAutoMute
                    ) { adAutoMute = it; prefs.adAutoMuteEnabled = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "自动学习静音图标",
                        subtitle = "广告页手动点一次小喇叭即记住控件指纹",
                        checked = adLearnMute
                    ) { adLearnMute = it; prefs.adLearnMuteIconEnabled = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "通知栏一键全回收",
                        subtitle = "跳过常驻与微信/电话白名单，其余收入今日收纳",
                        checked = fullTakeover
                    ) { fullTakeover = it; prefs.fullTakeoverEnabled = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "启用悬浮球",
                        subtitle = "单击静默截屏记账 · 双击一键静音/恢复",
                        checked = floatingEnabled
                    ) { floatingEnabled = it; prefs.floatingEnabled = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "仅福利/提现/广告页显示悬浮球",
                        subtitle = "日常使用其他页面时自动隐藏不遮挡视线",
                        checked = onlyWelfare
                    ) { onlyWelfare = it; prefs.onlyShowOnWelfarePage = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "进福利页自动记账（每日 1 次）",
                        subtitle = "停留 3 秒后自动触发一次余额识别",
                        checked = autoCaptureDaily
                    ) { autoCaptureDaily = it; prefs.autoCaptureOnceDaily = it }
                    HorizontalDivider(color = CoinColors.CreamDivider)
                    SettingSwitchRow(
                        title = "签到自动点底部标签",
                        subtitle = "启动目标 App 后自动点击配置的福利标签",
                        checked = autoClickTab
                    ) { autoClickTab = it; prefs.autoClickTabEnabled = it }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenAddApp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("添加软件", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { showMuteRulesDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CoinColors.GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Outlined.VolumeOff,
                                contentDescription = null,
                                tint = CoinColors.GoldDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("静音库 (${muteRules.size})", fontSize = 12.sp, color = CoinColors.GoldDeep)
                        }
                    }
                }
            }
        }

        // 3. DeepSeek 视觉接口（可折叠 + Key 脱敏）
        item {
            WarmCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandApiConfig = !expandApiConfig }
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader(title = "DeepSeek 视觉接口")
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (apiKey.isBlank()) "未填写 API Key · 展开配置以启用 AI 识图记账"
                                else "已配置 · 模型 $visionModel",
                                fontSize = 11.sp,
                                color = if (apiKey.isBlank()) CoinColors.AmberWarn else CoinColors.InkMuted
                            )
                        }
                        Icon(
                            imageVector = if (expandApiConfig) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "展开或收起",
                            tint = CoinColors.InkSecondary
                        )
                    }

                    if (expandApiConfig) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it; prefs.apiKey = it },
                            label = { Text("API Key (sk-...)") },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "显示或隐藏 Key",
                                        tint = CoinColors.InkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it; prefs.apiBaseUrl = it },
                            label = { Text("Base URL") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = visionModel,
                            onValueChange = { visionModel = it; prefs.visionModelName = it },
                            label = { Text("视觉模型名") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
        }
    }

    if (showMuteRulesDialog) {
        MuteRulesManageDialog(rules = muteRules, onDismiss = { showMuteRulesDialog = false })
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoinColors.InkPrimary)
            Text(subtitle, fontSize = 11.sp, color = CoinColors.InkMuted)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
                text = if (granted) "已开启" else "去开启",
                containerColor = if (granted) CoinColors.JadeSoft else CoinColors.CoralSoft,
                contentColor = if (granted) CoinColors.JadeSuccess else CoinColors.CoralDanger
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = CoinColors.InkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoinColors.InkPrimary)
            Text(subtitle, fontSize = 11.sp, color = CoinColors.InkMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CoinColors.GoldPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = CoinColors.CreamBorder,
                uncheckedBorderColor = CoinColors.CreamBorder
            )
        )
    }
}
