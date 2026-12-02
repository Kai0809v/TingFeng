package com.dreamct.tingfeng.ui.components

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * 液态玻璃统一视觉参数。
 *
 * 参考 iOS Liquid Glass 的常见参数：blur(16px)、半透明白色内衬
 * rgba(255,255,255,0.72)、高光边框 rgba(255,255,255,0.5)、内发光倒角。
 */
object TingLiquidGlassStyle {
    val blurRadius = 16.dp
    val refractionHeight = 18.dp
    val refractionAmount = 36.dp

    /** 卡片液态玻璃：更宽的折射带 + 更大的边缘位移，强化玻璃边缘质感。 */
    val cardRefractionHeight = 26.dp
    val cardRefractionAmount = 64.dp

    const val LIGHT_TINT_ALPHA = 0.72f
    const val DARK_TINT_ALPHA = 0.52f
    const val BORDER_ALPHA = 0.5f
}

/**
 * 通用液态玻璃表面修饰（可叠在任意圆角形状上）：
 *  1. Backdrop 实时采样：vibrancy + blur(16dp) + API 33+ lens 折射；
 *  2. 半透明白色内衬 + 左上受光 + 底部内阴影倒角；
 *  3. 1dp 白色渐变高光边框。
 *
 * 宿主需自行保证 [backdrop] 的采样源位于玻璃层之下（layerBackdrop /
 * CanvasBackdrop），且玻璃不能反过来被自己的采样源捕获。
 */
fun Modifier.tingLiquidGlass(
    backdrop: Backdrop,
    shape: Shape,
    isDark: Boolean,
    tint: Color? = null,
    blurRadius: Dp = TingLiquidGlassStyle.blurRadius,
    refractionHeight: Dp = TingLiquidGlassStyle.refractionHeight,
    refractionAmount: Dp = TingLiquidGlassStyle.refractionAmount,
    enableVibrancy: Boolean = true,
    enableLens: Boolean = true,
    /** 折射的立体纵深：让边缘透镜更厚、更有玻璃体积感 */
    lensDepthEffect: Boolean = false,
    /** 色散：边缘折射带拆出 R/G/B 三通道偏移，呈现棱镜色边 */
    lensDispersion: Boolean = false,
    enableBorder: Boolean = true
): Modifier {
    val surfaceTint = tint ?: if (isDark) {
        Color(0xFF1B1F24).copy(alpha = TingLiquidGlassStyle.DARK_TINT_ALPHA)
    } else {
        Color.White.copy(alpha = TingLiquidGlassStyle.LIGHT_TINT_ALPHA)
    }
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (enableVibrancy) vibrancy()
                blur(blurRadius.toPx())
                if (enableLens && Build.VERSION.SDK_INT >= 33) {
                    lens(
                        refractionHeight.toPx(),
                        refractionAmount.toPx(),
                        lensDepthEffect,
                        lensDispersion
                    )
                }
            },
            onDrawSurface = {
                // 半透明内衬
                drawRect(surfaceTint)
                // 左上受光：玻璃的镜面高光
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.14f else 0.36f),
                            Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height * 0.92f)
                    )
                )
                // 底部内阴影：形成内发光立体倒角
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = if (isDark) 0.16f else 0.05f)
                        ),
                        startY = size.height * 0.55f,
                        endY = size.height
                    )
                )
            }
        )
        .then(
            if (enableBorder) {
                Modifier.border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.45f else 0.78f),
                            Color.White.copy(alpha = TingLiquidGlassStyle.BORDER_ALPHA * 0.3f),
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.42f)
                        )
                    ),
                    shape = shape
                )
            } else {
                Modifier
            }
        )
}

/**
 * 以「应用背景 + 应用内壁纸」为采样源的液态玻璃背景。
 *
 * 用于没有独立 backdrop 宿主的组件（如三页顶栏）：在自身节点上记录
 * 窗口坐标，绘制时平移到窗口坐标系后调用统一背景绘制器。
 * 需要采样页面内容时，宿主应改用 [Modifier.tingLiquidGlass] 并传入
 * 包含页面内容的 layerBackdrop。
 */
@Composable
fun TingLiquidGlassBackground(
    shape: Shape,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    isDark: Boolean = TingView.isDark(LocalContext.current),
    blurRadius: Dp = TingLiquidGlassStyle.blurRadius
) {
    val context = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val backdrop = rememberCanvasBackdrop {
        if (origin != Offset.Zero) {
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.translate(-origin.x, -origin.y)
                TingBackgroundPainter.draw(
                    canvas = native,
                    width = windowSize.width,
                    height = windowSize.height,
                    context = context,
                    wallpaper = wallpaper,
                    wallpaperAlpha = TingConfig.wallpaperAlpha(context)
                )
                native.restore()
            }
        }
    }
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() }
            .clip(shape)
            .tingLiquidGlass(
                backdrop = backdrop,
                shape = shape,
                isDark = isDark,
                tint = tint,
                blurRadius = blurRadius
            )
            .fillMaxSize()
    )
}
