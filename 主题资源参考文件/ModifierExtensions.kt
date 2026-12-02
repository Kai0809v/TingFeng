package kai.dreamct.habitcalendar.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 一个更自然的阴影效果，通过调整环境光(Ambient)和点光源(Spot)的颜色来实现
 */
fun Modifier.naturalShadow(
    elevation: Dp = 8.dp,
    shape: Shape,
    alpha: Float = 0.1f
): Modifier = this.shadow(
    elevation = elevation,
    shape = shape,
    ambientColor = Color.Black.copy(alpha = alpha),
    spotColor = Color.Black.copy(alpha = alpha * 2)
)

/**
 * 卡片/浮层统一描边：层次感的第二层线索（阴影之外）。
 * 浅色模式用半透明 outlineVariant，柔和勾勒边界；
 * 深色模式下阴影几乎不可见，改用不透明 outlineVariant 保证轮廓清晰。
 * 可通过 lightAlpha/darkAlpha 针对特定浮层（如导航 dock）加强边界。
 */
@Composable
fun layeredBorder(
    lightAlpha: Float = 0.55f,
    darkAlpha: Float = 1f
): BorderStroke {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    return BorderStroke(
        width = 1.dp,
        color = colorScheme.outlineVariant.let {
            if (isDark) it.copy(alpha = darkAlpha) else it.copy(alpha = lightAlpha)
        }
    )
}
