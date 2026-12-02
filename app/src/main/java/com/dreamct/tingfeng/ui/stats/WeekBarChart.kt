package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.design.TingTokens

/**
 * 近 7 天柱状图：用 Compose 布局绘制（数据量只有 7 根），
 * 高度按最大值归一化，首次进入 240ms 生长。最高值用主色强调。
 */
@Composable
fun WeekBarChart(
    values: List<Int>,
    labels: List<String>,
    tokens: TingTokens,
    modifier: Modifier = Modifier
) {
    val maxValue = values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(240))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { index, value ->
            val isPeak = value == values.maxOrNull() && value > 0
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.height(104.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        if (value > 0) {
                            Text(
                                text = value.toString(),
                                color = tokens.onSurfaceVariant.copy(alpha = 0.8f),
                                style = tokens.metaStyle,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        val fraction = (value.toFloat() / maxValue) * progress.value
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height((76 * fraction.coerceIn(0f, 1f)).dp)
                                .background(
                                    color = if (isPeak) {
                                        tokens.primary.copy(alpha = 0.88f)
                                    } else {
                                        tokens.primary.copy(alpha = 0.26f)
                                    },
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                )
                        )
                    }
                }
                Text(
                    text = labels.getOrElse(index) { "" },
                    color = if (isPeak) tokens.primary else tokens.onSurfaceVariant,
                    style = tokens.metaStyle.copy(fontSize = 10.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}
