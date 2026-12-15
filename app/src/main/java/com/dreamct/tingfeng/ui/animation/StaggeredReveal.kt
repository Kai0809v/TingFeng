package com.dreamct.tingfeng.ui.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 详情页分区的错峰入场：淡入 + 上浮（可选轻微缩放）。
 *
 * 视觉规则：
 *  - 每个调用方传入自己的 [index]，启动时间 = [startDelayMillis] + index × [staggerMillis]，
 *    形成从上到下依次出现的节奏；
 *  - 动画只改变透明度与位移，不改变布局占位，因此不会引起内容跳动；
 *  - 每次进入组合都会播放一次（详情页重新打开即重新入场），
 *    数据刷新不会重播。
 *
 * 接入方式：
 * ```
 * Column {
 *     StaggeredReveal(index = 0) { HeroSection() }
 *     StaggeredReveal(index = 1) { SectionPanel() }
 * }
 * ```
 */
@Composable
fun StaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    startDelayMillis: Int = 160,
    staggerMillis: Int = 55,
    durationMillis: Int = 360,
    offsetYDp: Dp = 14.dp,
    fromScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    val offsetPx = with(density) { offsetYDp.toPx() }

    LaunchedEffect(Unit) {
        val delayMillis = startDelayMillis + index.coerceAtLeast(0) * staggerMillis
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = LinearOutSlowInEasing
            )
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * offsetPx
            if (fromScale != 1f) {
                val scale = fromScale + (1f - fromScale) * p
                scaleX = scale
                scaleY = scale
            }
        }
    ) {
        content()
    }
}
