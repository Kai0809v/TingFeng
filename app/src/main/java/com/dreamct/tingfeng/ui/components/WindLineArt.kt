package com.dreamct.tingfeng.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 空态「风线」插画：三条不等距的细曲线，纯 Canvas 绘制，不引入图片资源。
 * 颜色由调用方传入（通常为 primary / onSurfaceVariant 的低透明度）。
 */
@Composable
fun WindLineArt(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = 1.5.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        val paths = listOf(
            listOf(
                0.02f to 0.28f, 0.30f to 0.12f, 0.62f to 0.40f, 0.98f to 0.20f
            ),
            listOf(
                0.00f to 0.56f, 0.26f to 0.44f, 0.58f to 0.70f, 1.00f to 0.48f
            ),
            listOf(
                0.08f to 0.82f, 0.38f to 0.68f, 0.70f to 0.90f, 0.96f to 0.76f
            )
        )
        paths.forEachIndexed { index, points ->
            val path = Path().apply {
                moveTo(points[0].first * w, points[0].second * h)
                cubicTo(
                    points[1].first * w, points[1].second * h,
                    points[2].first * w, points[2].second * h,
                    points[3].first * w, points[3].second * h
                )
            }
            drawPath(
                path = path,
                color = color.copy(alpha = color.alpha * (0.95f - index * 0.22f)),
                style = stroke
            )
        }
        // 一个很小的风眼，让插画有落点
        drawCircle(
            color = color.copy(alpha = color.alpha * 0.9f),
            radius = 2.2.dp.toPx(),
            center = Offset(w * 0.78f, h * 0.50f)
        )
    }
}
