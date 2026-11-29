package com.coinkeeper.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.coinkeeper.app.ui.theme.CoinColors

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
    CoinColors.GoldPrimary
}

/**
 * 优先读取手机已安装 App 的真实图标，未安装时优雅回退至暖色矢量分类徽章。
 */
@Composable
fun AppIconBadge(
    packageName: String,
    category: String,
    accent: Color,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    dimmed: Boolean = false
) {
    val context = LocalContext.current
    val appBitmap: ImageBitmap? = remember(packageName) {
        if (packageName.isBlank()) null
        else try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 128, height = 128).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    if (appBitmap != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(1.dp, CoinColors.CreamBorder, shape)
                .alpha(if (dimmed) 0.5f else 1f)
        ) {
            Image(
                bitmap = appBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val bg = if (dimmed) CoinColors.CreamSurface else accent.copy(alpha = 0.14f)
        val fg = if (dimmed) CoinColors.InkMuted else accent
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(bg)
                .border(1.dp, if (dimmed) CoinColors.CreamBorder else accent.copy(alpha = 0.22f), shape)
        ) {
            Icon(
                imageVector = categoryToVector(category),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

/**
 * 奶白圆角质感卡片：带细腻暖灰描边，彻底告别白底融进背景的发飘感。
 */
@Composable
fun WarmCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = CoinColors.CreamCard,
    borderColor: Color = CoinColors.CreamBorder,
    elevation: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = elevation,
        modifier = modifier,
        content = content
    )
}

/**
 * 顶部暖金分段胶囊切换条，替代生硬的默认 FilterChip 排布。
 */
@Composable
fun SegmentedPillTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CoinColors.CreamSurface,
        border = BorderStroke(1.dp, CoinColors.CreamBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) CoinColors.CreamCard else Color.Transparent)
                        .then(
                            if (selected) Modifier.border(
                                1.dp,
                                CoinColors.GoldBright.copy(alpha = 0.32f),
                                RoundedCornerShape(10.dp)
                            ) else Modifier
                        )
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) CoinColors.GoldDeep else CoinColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 区块标题（带暖金小竖条强调）。
 */
@Composable
fun SectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(CoinColors.GoldPrimary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = CoinColors.InkPrimary
            )
        }
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                fontSize = 11.sp,
                color = CoinColors.InkMuted
            )
        }
    }
}

/**
 * 状态胶囊标签。
 */
@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}

/**
 * 温润空状态卡片。
 */
@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize().padding(vertical = 24.dp)
    ) {
        WarmCard(
            cornerRadius = 20.dp,
            containerColor = CoinColors.CreamCard,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(CoinColors.GoldSoft)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CoinColors.GoldPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoinColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = CoinColors.InkMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
