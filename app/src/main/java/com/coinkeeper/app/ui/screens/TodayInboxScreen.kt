package com.coinkeeper.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.ArchivedNotification
import com.coinkeeper.app.data.KeywordRule
import com.coinkeeper.app.service.CoinRewardPool
import com.coinkeeper.app.ui.components.*
import com.coinkeeper.app.ui.theme.CoinColors
import com.coinkeeper.app.util.PhraseExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TodayInboxTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = CoinKeeperApp.instance.database.appDao()
    val startOfDay = remember { CoinRewardPool.getStartOfTodayMillis() }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val rewards by CoinRewardPool.rewards.collectAsState()
    val todayRewards = rewards.filter { it.timestamp >= startOfDay }
    val todayArchived by dao.getTodayArchivedNotifications(startOfDay).collectAsState(initial = emptyList())
    val apps by dao.getAllManagedApps().collectAsState(initial = emptyList())
    val appMap = apps.associateBy { it.packageName }
    val rules by dao.getAllKeywordRules().collectAsState(initial = emptyList())

    var selectedSubTab by remember { mutableIntStateOf(0) }
    var releaseTarget by remember { mutableStateOf<ArchivedNotification?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(4.dp))
        SegmentedPillTabs(
            items = listOf(
                "已收纳 (${todayArchived.size})",
                "金币池 (${todayRewards.size})",
                "规则 (${rules.count { !it.isBlocked && it.hitCount >= 3 }})"
            ),
            selectedIndex = selectedSubTab,
            onSelect = { selectedSubTab = it }
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedSubTab) {
            0 -> {
                if (todayArchived.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.Inbox,
                        title = "通知栏清爽干净",
                        subtitle = "今日暂无收纳通知，系统会自动拦截非白名单杂乱推送"
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(todayArchived, key = { it.id }) { item ->
                            val app = appMap[item.packageName]
                            val accent = parseHexSafe(app?.accentColorHex ?: "#D97706")
                            val fullText = "${item.title} ${item.content}"
                            val matchingRule = rules.firstOrNull {
                                it.packageName == item.packageName && !it.isBlocked && fullText.contains(it.keyword)
                            }
                            WarmCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconBadge(
                                        packageName = item.packageName,
                                        category = app?.iconCategory ?: "COIN",
                                        accent = accent,
                                        size = 40.dp,
                                        cornerRadius = 11.dp
                                    )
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
                                            Text(
                                                text = item.appName,
                                                fontSize = 11.sp,
                                                color = CoinColors.GoldDeep,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = timeFmt.format(Date(item.timestamp)),
                                                fontSize = 10.sp,
                                                color = CoinColors.InkMuted
                                            )
                                            if (matchingRule != null && matchingRule.hitCount < 3) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                StatusPill(
                                                    text = "学习中 ${matchingRule.hitCount}/3",
                                                    containerColor = CoinColors.GoldContainer,
                                                    contentColor = CoinColors.OnGoldContainer
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.title.ifBlank { item.content },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = CoinColors.InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.title.isNotBlank() && item.content.isNotBlank()) {
                                            Text(
                                                text = item.content,
                                                fontSize = 11.sp,
                                                color = CoinColors.InkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(CoinColors.GoldSoft)
                                            .clickable { releaseTarget = item }
                                    ) {
                                        Icon(
                                            Icons.Outlined.CheckCircleOutline,
                                            contentDescription = "放行并学习",
                                            tint = CoinColors.GoldPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(CoinColors.CreamSurface)
                                            .clickable {
                                                scope.launch(Dispatchers.IO) { dao.deleteArchivedNotification(item) }
                                            }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "清除",
                                            tint = CoinColors.InkMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (todayRewards.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.Redeem,
                        title = "金币池暂无待领奖励",
                        subtitle = "命中金币/红包/宝箱关键词的推送会自动汇聚在这里"
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(todayRewards, key = { it.key }) { item ->
                            val app = appMap[item.packageName]
                            val accent = parseHexSafe(app?.accentColorHex ?: "#D97706")
                            WarmCard(
                                cornerRadius = 16.dp,
                                borderColor = CoinColors.GoldBright.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconBadge(
                                        packageName = item.packageName,
                                        category = app?.iconCategory ?: "COIN",
                                        accent = accent,
                                        size = 40.dp,
                                        cornerRadius = 11.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f).clickable {
                                            try {
                                                item.pendingIntent?.send()
                                                CoinRewardPool.remove(item.key)
                                            } catch (_: Exception) {}
                                        }
                                    ) {
                                        Text(
                                            text = item.title.ifBlank { item.appName },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = CoinColors.InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.content,
                                            fontSize = 12.sp,
                                            color = CoinColors.InkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = CoinColors.GoldPrimary,
                                        modifier = Modifier.clickable {
                                            try {
                                                item.pendingIntent?.send()
                                                CoinRewardPool.remove(item.key)
                                            } catch (_: Exception) {}
                                        }
                                    ) {
                                        Text(
                                            text = "领取",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(CoinColors.CreamSurface)
                                            .clickable {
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
                                            }
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "标为垃圾",
                                            tint = CoinColors.InkMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (rules.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "还没有自学习规则",
                        subtitle = "在「已收纳」中点击勾选图标选词放行，满 3 次即自动生效"
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(rules, key = { it.id }) { rule ->
                            val (statusText, bgColor, fgColor) = when {
                                rule.isBlocked -> Triple("已拉黑", CoinColors.CoralSoft, CoinColors.CoralDanger)
                                rule.hitCount >= 3 -> if (rule.actionType == "KEEP_IN_SYSTEM")
                                    Triple("放行至系统栏", CoinColors.JadeSoft, CoinColors.JadeSuccess)
                                else
                                    Triple("收入金币池", CoinColors.GoldContainer, CoinColors.OnGoldContainer)
                                else -> Triple("学习中 ${rule.hitCount}/3", CoinColors.AmberWarnSoft, CoinColors.AmberWarn)
                            }
                            WarmCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = rule.appName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = CoinColors.InkPrimary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            StatusPill(text = statusText, containerColor = bgColor, contentColor = fgColor)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("关键词：", fontSize = 12.sp, color = CoinColors.InkMuted)
                                            StatusPill(
                                                text = rule.keyword,
                                                containerColor = CoinColors.CreamSurface,
                                                contentColor = CoinColors.InkPrimary
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) { dao.deleteKeywordRule(rule) }
                                    }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除规则",
                                            tint = CoinColors.InkMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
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
        containerColor = CoinColors.CreamCard,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "点词放行学习 · ${item.appName}",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = CoinColors.InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("选择 3~4 字连续关键词（满 3 次自动生效）：", fontSize = 12.sp, color = CoinColors.InkSecondary)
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
                    shape = RoundedCornerShape(12.dp),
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
                    Text("直接永久放行 (跳过 3 次学习)", fontSize = 12.sp, color = CoinColors.InkPrimary)
                    Switch(checked = instantPromote, onCheckedChange = { instantPromote = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kw = selectedPhrase.trim()
                    if (kw.isBlank()) return@Button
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
                },
                shape = RoundedCornerShape(12.dp)
            ) { Text("确认放行") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = CoinColors.InkSecondary) }
        }
    )
}
