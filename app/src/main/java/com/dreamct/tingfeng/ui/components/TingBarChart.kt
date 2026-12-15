package com.dreamct.tingfeng.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.design.LocalTingTokens

/**
 * 通用竖向柱状图（7 天节奏、排行对比等场景直接复用）。
 *
 * 默认表现与统计页原有「每日节奏」一致：高度按最大值归一化、峰值高亮、
 * 首次进入 420ms 生长；额外支持选中态与逐根错峰，供详情页放大使用。
 *
 * 用法：
 * ```
 * // 列表卡片：只读展示
 * TingBarChart(values = model.dailyCounts, labels = model.dayLabels)
 *
 * // 详情页：放大 + 点选
 * TingBarChart(
 *     values = model.dailyCounts,
 *     labels = model.dayLabels,
 *     barHeight = 132.dp,
 *     barWidth = 26.dp,
 *     selectedIndex = selectedDay,
 *     onSelect = { selectedDay = it },
 *     staggerMillis = 22
 * )
 * ```
 *
 * @param barHeight 柱子最大高度（不含数值文字）
 * @param barWidth 单根柱子宽度
 * @param showValues 是否在柱顶显示数值
 * @param highlightPeak 是否高亮最大值
 * @param selectedIndex 选中项；非空时未选中的柱子会淡出，点击可切换
 * @param onSelect 非空时整根柱子可点击
 * @param staggerMillis 相邻柱子的启动间隔，0 = 同时生长
 */
@Composable
fun TingBarChart(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 76.dp,
    barWidth: Dp = 18.dp,
    barGap: Dp = 8.dp,
    showValues: Boolean = true,
    highlightPeak: Boolean = true,
    selectedIndex: Int? = null,
    onSelect: ((Int) -> Unit)? = null,
    animateOnEnter: Boolean = true,
    durationMillis: Int = 420,
    staggerMillis: Int = 0
) {
    val tokens = LocalTingTokens.current
    val peakValue = values.maxOrNull() ?: 0
    val maxValue = peakValue.coerceAtLeast(1)
    val totalDuration = durationMillis +
            values.lastIndex.coerceAtLeast(0) * staggerMillis
    val progress = remember { Animatable(if (animateOnEnter) 0f else 1f) }

    LaunchedEffect(values, animateOnEnter) {
        if (!animateOnEnter) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = totalDuration.coerceAtLeast(1),
                easing = LinearEasing
            )
        )
    }

    val containerHeight = barHeight + if (showValues) 26.dp else 10.dp

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(barGap),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { index, value ->
            val isPeak = value > 0 && value == peakValue
            val isSelected = selectedIndex == index
            val hasSelection = selectedIndex != null
            val barColor by animateColorAsState(
                targetValue = when {
                    hasSelection && !isSelected -> tokens.primary.copy(alpha = 0.16f)
                    isSelected -> tokens.primary.copy(alpha = 0.95f)
                    isPeak && highlightPeak -> tokens.primary.copy(alpha = 0.88f)
                    else -> tokens.primary.copy(alpha = 0.26f)
                },
                animationSpec = tween(durationMillis = 220),
                label = "statsBarColor"
            )
            val labelColor = when {
                isSelected || (isPeak && highlightPeak) -> tokens.primary
                else -> tokens.onSurfaceVariant
            }
            val local = if (durationMillis <= 0) {
                1f
            } else {
                ((progress.value * totalDuration - index * staggerMillis) / durationMillis)
                    .coerceIn(0f, 1f)
            }
            val fraction = FastOutSlowInEasing.transform(local)
            val valueLabel = labels.getOrElse(index) { "" }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (onSelect != null) {
                            Modifier.clickable { onSelect(index) }
                        } else {
                            Modifier
                        }
                    )
                    .semantics {
                        contentDescription = "$valueLabel $value 条"
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.height(containerHeight),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        if (showValues && value > 0) {
                            Text(
                                text = value.toString(),
                                color = tokens.onSurfaceVariant.copy(alpha = 0.8f),
                                style = tokens.metaStyle,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(barWidth)
                                .height(barHeight * fraction)
                                .background(
                                    color = barColor,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                )
                        )
                    }
                }
                Text(
                    text = valueLabel,
                    color = labelColor,
                    style = tokens.metaStyle.copy(
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
                // 选中指示点：所有列都保留占位，避免选中列比其他列高、柱子底部错位
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(barWidth.coerceAtMost(18.dp))
                        .height(2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) tokens.primary else Color.Transparent)
                )
            }
        }
    }
}
