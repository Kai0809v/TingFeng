@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.components.TingAppIcon
import com.dreamct.tingfeng.ui.components.TingBarChart
import com.dreamct.tingfeng.ui.components.TingChevronEnter
import com.dreamct.tingfeng.ui.components.WindLineArt
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingTokens

/**
 * 统计页内容：近 7 天概览 + 每日节奏柱状图 + 应用排行。
 * 放在 ViewPager 的 NestedScrollView 内，自身不滚动，高度由内容决定。
 *
 * 两张卡片可点击下钻详情：卡片节点与详情 hero 通过 [SharedTransitionScope]
 * 共享同一个 key（见 [StatsDetailScaffold] 的 statsSharedBounds）。
 */
@Composable
fun StatsScreen(
    model: StatsUiModel?,
    onOpenDetail: (StatsDetailTarget) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    val panelShape = RoundedCornerShape(tokens.spec.panelCornerDp.dp)
    val haptic = LocalHapticFeedback.current
    val rhythmShared = sharedTransitionScope.statsSharedBounds(
        key = "stats:rhythm",
        animatedVisibilityScope = animatedVisibilityScope
    )
    val appsShared = sharedTransitionScope.statsSharedBounds(
        key = "stats:apps",
        animatedVisibilityScope = animatedVisibilityScope
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (model == null || model.total == 0) {
            StatsPanel {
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
        StatsPanel {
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

        // ---- 每日节奏（可下钻） ----
        StatsPanel(
            modifier = rhythmShared.statsCardClick(
                shape = panelShape,
                onClickLabel = "查看每日节奏详情"
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenDetail(StatsDetailTarget.Rhythm)
            }
        ) {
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
                Spacer(Modifier.width(2.dp))
                TingChevronEnter(tint = tokens.onSurfaceVariant.copy(alpha = 0.6f))
            }
            TingBarChart(
                values = model.dailyCounts,
                labels = model.dayLabels,
                modifier = Modifier.padding(top = 14.dp)
            )
        }

        // ---- 应用排行（可下钻） ----
        StatsPanel(
            modifier = appsShared.statsCardClick(
                shape = panelShape,
                onClickLabel = "查看应用排行详情"
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenDetail(StatsDetailTarget.Apps)
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "应用排行",
                    style = tokens.sectionTitleStyle,
                    color = tokens.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${model.apps.size} 个应用",
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant
                )
                Spacer(Modifier.width(2.dp))
                TingChevronEnter(tint = tokens.onSurfaceVariant.copy(alpha = 0.6f))
            }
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

/**
 * 卡片点击反馈：按下轻微缩放 + 主题 ripple，点击区域被 [shape] 裁切。
 *
 * 必须在 `statsSharedBounds` 之后、在 TingCard 的背景之前应用，
 * 这样共享元素记录的是卡片最终尺寸，而 ripple 仍被圆角限制。
 */
@Composable
private fun Modifier.statsCardClick(
    shape: RoundedCornerShape,
    onClickLabel: String,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "statsCardPress"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
}

@Composable
private fun AppRankRow(item: StatsAppItem, maxCount: Int, tokens: TingTokens) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TingAppIcon(
            packageName = item.packageName,
            appName = item.appName,
            size = 32.dp,
            corner = 9.dp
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
