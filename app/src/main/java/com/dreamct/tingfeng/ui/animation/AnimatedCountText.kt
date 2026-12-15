package com.dreamct.tingfeng.ui.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 数字滚动文本：首次进入从 0 滚到 [value]，之后 [value] 变化时从当前值滚到新值。
 *
 * 细节：
 *  - 使用等宽数字（tnum），滚动过程中文本宽度不抖动；
 *  - [delayMillis] 只作用于首次播放，便于和共享元素展开、错峰入场对齐；
 *  - 通过 [formatter] 可复用为「百分比」「条数」等带单位的展示。
 *
 * 接入方式：
 * ```
 * AnimatedCountText(
 *     value = model.total,
 *     style = tokens.heroStyle.copy(fontSize = 44.sp),
 *     color = tokens.onSurface,
 *     delayMillis = 220
 * )
 * AnimatedCountText(value = 62, style = tokens.sectionTitleStyle, color = tokens.primary) {
 *     "$it%"
 * }
 * ```
 */
@Composable
fun AnimatedCountText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMillis: Int = 720,
    delayMillis: Int = 160,
    formatter: (Int) -> String = { it.toString() }
) {
    val anim = remember { Animatable(0f) }
    var firstPlay by remember { mutableStateOf(true) }

    LaunchedEffect(value) {
        if (firstPlay) {
            firstPlay = false
            if (delayMillis > 0) delay(delayMillis.toLong())
        }
        anim.animateTo(
            targetValue = value.toFloat(),
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = FastOutSlowInEasing
            )
        )
    }

    Text(
        text = formatter(anim.value.roundToInt()),
        // 等宽数字：避免 1→8 的字宽变化导致整行左右跳动
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        modifier = modifier
    )
}
