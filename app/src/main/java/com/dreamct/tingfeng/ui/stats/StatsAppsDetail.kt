@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.animation.AnimatedCountText
import com.dreamct.tingfeng.ui.animation.StaggeredReveal
import com.dreamct.tingfeng.ui.components.TingAppIcon
import com.dreamct.tingfeng.ui.components.TingChevronEnter
import com.dreamct.tingfeng.ui.components.TingDivider
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingTokens
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * 应用排行详情：从「应用排行」卡片共享扩展而来。
 *
 * 结构：hero（共享元素，含应用数/总量、Top 4 堆叠占比、Top 4 预览）
 * → 完整排行（名次、图标、条数、占比、7 日 sparkline、较上期趋势）。
 */
@Composable
internal fun StatsAppsDetail(
    model: StatsUiModel,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    onOpenApp: (StatsAppItem) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val tokens = LocalTingTokens.current
    val heroModifier = sharedTransitionScope.statsSharedBounds(
        key = "stats:apps",
        animatedVisibilityScope = animatedVisibilityScope
    )
    val topApps = model.apps.take(4)
    val first = model.apps.firstOrNull()

    StatsDetailScaffold(
        title = "应用排行",
        subtitle = "近 ${model.windowDays} 天 · ${model.apps.size} 个应用",
        statusBarTopPx = statusBarTopPx,
        onBack = onBack
    ) {
        // ---- Hero：与列表卡片共享同一节点 ----
        StatsPanel(modifier = heroModifier) {
            StaggeredReveal(index = 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "排行概览",
                            style = tokens.overlineStyle,
                            color = tokens.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "共 ${model.total} 条",
                            style = tokens.metaStyle,
                            color = tokens.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        AnimatedCountText(
                            value = model.apps.size,
                            style = tokens.heroStyle.copy(fontSize = 44.sp, lineHeight = 50.sp),
                            color = tokens.onSurface,
                            delayMillis = 220
                        )
                        Text(
                            text = "个应用",
                            style = tokens.bodyStyle,
                            color = tokens.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, bottom = 7.dp)
                        )
                    }
                    Text(
                        text = first?.let { "最多：${it.appName} · ${it.count} 条" } ?: "—",
                        style = tokens.bodyStyle,
                        color = tokens.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    ShareStrip(
                        apps = model.apps,
                        total = model.total,
                        tokens = tokens,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    if (topApps.isNotEmpty()) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            topApps.forEachIndexed { index, app ->
                                if (index > 0) TingDivider(startIndentDp = 0f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = tokens.metaStyle,
                                        color = tokens.primary,
                                        modifier = Modifier.width(20.dp)
                                    )
                                    TingAppIcon(
                                        packageName = app.packageName,
                                        appName = app.appName,
                                        size = 28.dp,
                                        corner = 8.dp
                                    )
                                    Text(
                                        text = app.appName,
                                        style = tokens.rowTitleStyle,
                                        color = tokens.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 10.dp)
                                    )
                                    Text(
                                        text = "${app.count} 条",
                                        style = tokens.metaStyle,
                                        color = tokens.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- 完整排行 ----
        // 不包在 StaggeredReveal 里：每一行都是「应用消息」详情的共享元素源，
        // 从二级详情返回时必须在场。
        StatsPanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "完整排行",
                    style = tokens.sectionTitleStyle,
                    color = tokens.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "按条数排序",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant
                )
            }
            val maxCount = first?.count?.coerceAtLeast(1) ?: 1
            model.apps.forEachIndexed { index, app ->
                if (index > 0) TingDivider(startIndentDp = 50f)
                val appShared = sharedTransitionScope.statsSharedBounds(
                    key = "stats:app:${app.packageName}",
                    animatedVisibilityScope = animatedVisibilityScope
                )
                AppRankDetailRow(
                    rank = index + 1,
                    item = app,
                    maxCount = maxCount,
                    total = model.total,
                    animateDelayMillis = 260 + min(index, 8) * 40,
                    tokens = tokens,
                    modifier = Modifier
                        .then(appShared)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenApp(app) }
                )
            }
        }
    }
}

/**
 * 堆叠占比条：Top 4 + 其他，宽度随动画进度从 0 长到真实占比。
 * 用主色的不同 alpha 区分层级，避免引入额外色相。
 */
@Composable
private fun ShareStrip(
    apps: List<StatsAppItem>,
    total: Int,
    tokens: TingTokens,
    modifier: Modifier = Modifier
) {
    val segments = remember(apps, total) {
        val top = apps.take(4).map { it.appName to it.count }
        val otherCount = apps.drop(4).sumOf { it.count }
        if (otherCount > 0) top + ("其他" to otherCount) else top
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(total) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 620,
                delayMillis = 220,
                easing = FastOutSlowInEasing
            )
        )
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(tokens.outlineVariant.copy(alpha = 0.35f))
        ) {
            segments.forEachIndexed { index, (_, count) ->
                val weight = (count.toFloat() / total * progress.value)
                    .coerceAtLeast(0.0001f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(segmentColor(index, tokens))
                )
            }
        }
        Text(
            text = segments.take(3).joinToString("   ") { (name, count) ->
                "$name ${formatPercent(count, total)}"
            },
            style = tokens.metaStyle,
            color = tokens.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

private fun segmentColor(index: Int, tokens: TingTokens): Color = when (index) {
    0 -> tokens.primary.copy(alpha = 0.92f)
    1 -> tokens.primary.copy(alpha = 0.7f)
    2 -> tokens.primary.copy(alpha = 0.5f)
    3 -> tokens.primary.copy(alpha = 0.34f)
    else -> tokens.primary.copy(alpha = 0.2f)
}

@Composable
private fun AppRankDetailRow(
    rank: Int,
    item: StatsAppItem,
    maxCount: Int,
    total: Int,
    animateDelayMillis: Int,
    tokens: TingTokens,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(item.packageName, item.count) {
        progress.snapTo(0f)
        delay(animateDelayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
    }
    val trend = trendLabel(item.count, item.previousCount)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rank.toString().padStart(2, '0'),
            style = tokens.metaStyle.copy(fontSize = 11.sp),
            color = if (rank <= 3) tokens.primary else tokens.onSurfaceVariant,
            modifier = Modifier.width(26.dp)
        )
        TingAppIcon(
            packageName = item.packageName,
            appName = item.appName,
            size = 38.dp,
            corner = 10.dp
        )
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
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${item.count} 条",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(
                                (item.count.toFloat() / maxCount).coerceIn(0f, 1f) *
                                        progress.value
                            )
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(tokens.primary.copy(alpha = 0.72f))
                    )
                }
                Text(
                    text = formatPercent(item.count, total),
                    style = tokens.metaStyle,
                    color = tokens.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(46.dp)
                )
            }
            Text(
                text = trend,
                style = tokens.metaStyle.copy(fontSize = 10.sp),
                color = if (trend.startsWith("↓")) tokens.onSurfaceVariant else tokens.primary,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Sparkline(
            values = item.dailyCounts,
            progress = progress.value,
            tokens = tokens,
            modifier = Modifier
                .padding(start = 6.dp)
                .width(42.dp)
        )
        Spacer(modifier = Modifier.width(2.dp))
        TingChevronEnter(tint = tokens.onSurfaceVariant.copy(alpha = 0.5f))
    }
}

/** 应用 7 日分布火花线：柱子高度随 [progress] 一起生长。 */
@Composable
private fun Sparkline(
    values: List<Int>,
    progress: Float,
    tokens: TingTokens,
    modifier: Modifier = Modifier
) {
    val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1
    Row(
        modifier = modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { value ->
            val height = (22f * value / max * progress).dp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height.coerceAtLeast(if (value > 0 && progress > 0f) 2.dp else 0.dp))
                    .clip(RoundedCornerShape(1.dp))
                    .background(tokens.primary.copy(alpha = 0.5f))
            )
        }
    }
}
