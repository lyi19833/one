package com.coinkeeper.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.ui.components.*
import com.coinkeeper.app.ui.theme.CoinColors
import java.text.NumberFormat
import java.util.*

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
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    var selectedSubTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(4.dp))

        // 暖金质感资产总览头卡
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CoinColors.AssetGoldBrush)
        ) {
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-34).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
            )
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = (-22).dp, y = 30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )

            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "当前折算总余额",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = "${latestPerApp.size} 个平台已记账",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = String.format(Locale.getDefault(), "¥ %.2f", totalRmb),
                    fontSize = 34.sp,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Savings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "累计已提现",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Text(
                            text = String.format(Locale.getDefault(), "¥ %.2f", totalWithdrawn),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "单击悬浮球静默记账 · 双击悬浮球一键静音",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SegmentedPillTabs(
            items = listOf(
                "平台余额 (${latestPerApp.size})",
                "提现记录 (${withdraws.size})"
            ),
            selectedIndex = selectedSubTab,
            onSelect = { selectedSubTab = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedSubTab == 0) {
            if (latestPerApp.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "暂无平台余额快照",
                    subtitle = "进入任意福利页单击悬浮球，AI 会自动识别金币与现金余额"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(latestPerApp.values.sortedByDescending { it.totalRmb }, key = { it.packageName }) { snap ->
                        val app = appMap[snap.packageName]
                        val accent = parseHexSafe(app?.accentColorHex ?: "#D97706")
                        WarmCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconBadge(
                                    packageName = snap.packageName,
                                    category = app?.iconCategory ?: "COIN",
                                    accent = accent,
                                    size = 42.dp,
                                    cornerRadius = 12.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snap.appName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = CoinColors.InkPrimary
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${numberFmt.format(snap.coins)} 金币 · 现金 ¥${String.format(Locale.getDefault(), "%.2f", snap.cash)}",
                                        fontSize = 12.sp,
                                        color = CoinColors.InkSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = String.format(Locale.getDefault(), "¥%.2f", snap.totalRmb),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = CoinColors.GoldDeep
                                    )
                                    Text(
                                        text = snap.date,
                                        fontSize = 10.sp,
                                        color = CoinColors.InkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (withdraws.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Payments,
                    title = "暂无提现记录",
                    subtitle = "在提现页单击悬浮球即可自动识别并记录到账金额"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(withdraws, key = { it.id }) { rec ->
                        WarmCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CoinColors.JadeSoft)
                                ) {
                                    Icon(
                                        Icons.Outlined.Payments,
                                        contentDescription = null,
                                        tint = CoinColors.JadeSuccess,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.appName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = CoinColors.InkPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = rec.date,
                                        fontSize = 12.sp,
                                        color = CoinColors.InkMuted
                                    )
                                }
                                Text(
                                    text = String.format(Locale.getDefault(), "+¥%.2f", rec.amount),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = CoinColors.JadeSuccess
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
