package com.dreamct.tingfeng.ui.stats

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.dreamct.tingfeng.ui.components.WindLineArt
import com.dreamct.tingfeng.ui.design.TingTokens
import com.dreamct.tingfeng.ui.design.resolve

data class StatsAppItem(
    val appName: String,
    val packageName: String,
    val count: Int,
    val perDay: Double
)

data class StatsUiModel(
    val total: Int,
    val dailyCounts: List<Int>,
    val dayLabels: List<String>,
    val apps: List<StatsAppItem>,
    val windowDays: Int
)

/**
 * 统计页内容：近 7 天概览 + 每日节奏柱状图 + 应用排行。
 * 放在 ViewPager 的 NestedScrollView 内，自身不滚动，高度由内容决定。
 */
@Composable
fun StatsScreen(
    model: StatsUiModel?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = remember(model) { TingTokens.resolve(context) }
    val panelShape = RoundedCornerShape(tokens.spec.panelCornerDp.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (model == null || model.total == 0) {
            Panel(tokens, panelShape) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    WindLineArt(
                        color = tokens.primary.copy(alpha = 0.42f),
                        modifier = Modifier.size(width = 160.dp, height = 86.dp)
                    )
                    Text(
                        text = "还没有统计数据",
                        style = tokens.heroStyle.copy(fontSize = 22.sp, lineHeight = 28.sp),
                        color = tokens.onSurface,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    Text(
                        text = "记录到通知后，这里会显示近 7 天的频率与应用排行。",
                        style = tokens.bodyStyle.copy(textAlign = TextAlign.Center),
                        color = tokens.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            return@Column
        }

        // ---- 概览 ----
        Panel(tokens, panelShape) {
            Text(
                text = "近 ${model.windowDays} 天",
                style = tokens.overlineStyle,
                color = tokens.primary
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = model.total.toString(),
                    style = tokens.heroStyle.copy(fontSize = 44.sp, lineHeight = 50.sp),
                    color = tokens.onSurface
                )
                Text(
                    text = "条通知",
                    style = tokens.bodyStyle,
                    color = tokens.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 7.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("日均", style = tokens.metaStyle, color = tokens.onSurfaceVariant)
                    Text(
                        text = formatPerDay(model.total.toDouble() / model.windowDays),
                        style = tokens.rowTitleStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.onSurface,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Box(
                    Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(tokens.outlineVariant.copy(alpha = 0.7f))
                )
                Column(Modifier.weight(1.4f).padding(start = 16.dp)) {
                    Text("最吵应用", style = tokens.metaStyle, color = tokens.onSurfaceVariant)
                    Text(
                        text = model.apps.firstOrNull()?.appName ?: "—",
                        style = tokens.rowTitleStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        // ---- 每日节奏 ----
        Panel(tokens, panelShape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "每日节奏",
                    style = tokens.sectionTitleStyle,
                    color = tokens.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "共 ${model.total} 条",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant
                )
            }
            WeekBarChart(
                values = model.dailyCounts,
                labels = model.dayLabels,
                tokens = tokens,
                modifier = Modifier.padding(top = 14.dp)
            )
        }

        // ---- 应用排行 ----
        Panel(tokens, panelShape) {
            Text(
                text = "应用排行",
                style = tokens.sectionTitleStyle,
                color = tokens.onSurface
            )
            val maxCount = model.apps.firstOrNull()?.count?.coerceAtLeast(1) ?: 1
            model.apps.take(5).forEachIndexed { index, item ->
                if (index > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 44.dp)
                            .height(1.dp)
                            .background(tokens.outlineVariant.copy(alpha = 0.55f))
                    )
                }
                AppRankRow(item, maxCount, tokens)
            }
            val other = model.apps.drop(5)
            if (other.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 44.dp)
                        .height(1.dp)
                        .background(tokens.outlineVariant.copy(alpha = 0.55f))
                )
                Text(
                    text = "其他 ${other.size} 个应用 · ${other.sumOf { it.count }} 条",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant,
                    modifier = Modifier.padding(start = 44.dp, top = 12.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Panel(
    tokens: TingTokens,
    shape: RoundedCornerShape,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.surface.copy(alpha = 0.94f))
            .border(1.dp, tokens.outlineVariant.copy(alpha = 0.6f), shape)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            content()
        }
    }
}

@Composable
private fun AppRankRow(item: StatsAppItem, maxCount: Int, tokens: TingTokens) {
    val context = LocalContext.current
    val icon = remember(item.packageName) { loadIcon(context, item.packageName) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = item.appName,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tokens.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.appName.take(1).ifBlank { "通" },
                    color = tokens.onPrimaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.appName,
                    style = tokens.rowTitleStyle,
                    color = tokens.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${item.count} 条",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.outlineVariant.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((item.count.toFloat() / maxCount).coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.primary.copy(alpha = 0.72f))
                )
            }
        }
        Text(
            text = formatPerDay(item.perDay),
            style = tokens.metaStyle,
            color = tokens.primary,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

private fun formatPerDay(value: Double): String {
    val rounded = (value * 10).toInt() / 10.0
    return "$rounded 条/天"
}

private fun loadIcon(
    context: android.content.Context,
    packageName: String
): ImageBitmap? = runCatching {
    context.packageManager.getApplicationIcon(packageName)
        .toBitmap(96, 96)
        .asImageBitmap()
}.getOrNull()
