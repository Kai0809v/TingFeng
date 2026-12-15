package com.dreamct.tingfeng.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.design.LocalTingTokens

/**
 * 时间线行：左侧一条细绳 + 结（时间节点）+ 时间标签，右侧放内容。
 *
 * 视觉规则：
 *  - 绳贯穿整行；首行从结开始、末行到结结束，中间行连续；
 *  - 普通节点是小圆点，[emphasized] 节点是更大的环（用于日期分组）；
 *  - [showConnector] 为 true 时从结向内容画一条短横线，形成「结牵着卡片」；
 *  - [progress] 在绘制阶段读取，用于入场时绳子自上而下生长，不会触发重组。
 *
 * 用法：
 * ```
 * TingTimeline(
 *     label = "20:14",
 *     isFirst = index == 0,
 *     isLast = index == lastIndex,
 *     progress = { rope.value }
 * ) {
 *     TingNotificationTile(log = log, showApp = false, showTime = false)
 * }
 * ```
 */
@Composable
fun TingTimeline(
    label: String,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    showConnector: Boolean = true,
    progress: () -> Float = { 1f },
    content: @Composable () -> Unit
) {
    val tokens = LocalTingTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val p = progress().coerceIn(0f, 1f)
                if (p <= 0f) return@drawBehind
                val x = 18.dp.toPx()
                val knotY = 24.dp.toPx()
                val contentStart = 54.dp.toPx()
                val lineColor = tokens.primary.copy(alpha = if (emphasized) 0.30f else 0.20f)
                val top = if (isFirst) knotY else 0f
                // 结以下的部分随 progress 生长：入场时绳子自上而下延伸
                val bottom = if (isLast) {
                    knotY
                } else {
                    knotY + (size.height - knotY) * p
                }
                if (bottom > top) {
                    drawLine(
                        color = lineColor,
                        start = Offset(x, top),
                        end = Offset(x, bottom),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                val radius = (if (emphasized) 6.dp else 3.dp).toPx() * (0.4f + 0.6f * p)
                drawCircle(
                    color = tokens.primary.copy(
                        alpha = (if (emphasized) 0.75f else 0.55f) * p
                    ),
                    radius = radius,
                    center = Offset(x, knotY)
                )
                if (emphasized) {
                    drawCircle(
                        color = tokens.surface,
                        radius = radius * 0.45f,
                        center = Offset(x, knotY)
                    )
                }
                if (showConnector) {
                    drawLine(
                        color = tokens.primary.copy(alpha = 0.16f * p),
                        start = Offset(x + radius, knotY),
                        end = Offset(contentStart, knotY),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = tokens.metaStyle.copy(fontSize = 9.sp),
                color = tokens.onSurfaceVariant,
                modifier = Modifier.padding(start = 26.dp, top = 12.dp)
            )
        }
        Box(
            modifier = Modifier.padding(start = 54.dp, bottom = 10.dp)
        ) {
            content()
        }
    }
}
