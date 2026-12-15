package com.dreamct.tingfeng.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.design.LocalTingTokens

/**
 * 24 小时分布柱状图（每日节奏详情、日详情共用）。
 *
 * 单 Animatable + 每根柱子各自的进度窗口，避免创建 24 个动画对象；
 * 峰值小时用主色强调。用法：
 * ```
 * TingHourBarChart(hourly = day.hourly)
 * TingHourBarChart(hourly = day.hourly, barHeight = 44.dp, showAxis = false)
 * ```
 */
@Composable
fun TingHourBarChart(
    hourly: List<Int>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 68.dp,
    showAxis: Boolean = true,
    animateOnEnter: Boolean = true
) {
    val tokens = LocalTingTokens.current
    val peak = hourly.maxOrNull() ?: 0
    val max = peak.coerceAtLeast(1)
    val progress = remember { Animatable(if (animateOnEnter) 0f else 1f) }

    LaunchedEffect(hourly, animateOnEnter) {
        if (!animateOnEnter) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight + 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            hourly.forEachIndexed { index, value ->
                val local = ((progress.value - index * 0.006f) / 0.85f).coerceIn(0f, 1f)
                val fraction = FastOutSlowInEasing.transform(local)
                val itemHeight = (barHeight.value * value / max * fraction).dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(itemHeight.coerceAtLeast(if (value > 0) 2.dp else 0.dp))
                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                        .background(
                            if (value == peak && value > 0) {
                                tokens.primary.copy(alpha = 0.9f)
                            } else {
                                tokens.primary.copy(alpha = 0.28f)
                            }
                        )
                )
            }
        }
        if (showAxis) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("0", "6", "12", "18", "23").forEach { hour ->
                    Text(
                        text = "$hour 时",
                        style = tokens.metaStyle.copy(fontSize = 9.sp),
                        color = tokens.onSurfaceVariant
                    )
                }
            }
        }
    }
}
