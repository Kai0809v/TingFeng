package com.dreamct.tingfeng.ui.components

import android.content.Context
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
 * 液态玻璃视觉参数集中定义（调参优先改这里）。
 *
 * 参考 iOS Liquid Glass 的常见参数：blur(16px)、半透明白色内衬
 * rgba(255,255,255,0.72)、高光边框 rgba(255,255,255,0.5)、内发光倒角。
 *
 * 调参文档：https://github.com/Kyant0/AndroidLiquidGlass
 * 需要对比不同参数的实际效果时，可克隆该仓库运行其中的 demo，实时查看
 * blur（模糊）/ refraction（折射带）/ lens（透镜）/ dispersion（色散）等效果，
 * 再回到本文件修改基准值。
 *
 * 各玻璃表面在哪使用（可单独覆盖本文件默认值）：
 * - 顶栏：TingTopBar.kt
 * - 液态玻璃导航栏（Dock / 选中胶囊 / 长按玻璃板）：LiquidDock.kt
 * - 普通 Dock：FloatingDock.kt
 * - 主页悬浮操作容器：HomePage.kt（alignedGlass）
 * - 通知卡片：ComposeNotificationPanel.kt
 *
 * 模糊半径由设置页滑块控制（见 [TingGlassBlur]），其余参数固定。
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

    /** 液态玻璃卡片的默认内衬 alpha（约 45%，保留背景透出与折射） */
    const val CARD_LIQUID_TINT_ALPHA = 0.45f
}

/**
 * 液态玻璃内衬不透明度（固定视觉基准；设置页已改为模糊半径滑块，不再提供此项调节）。
 *
 * - [chrome]：顶栏 / Dock / 悬浮操作等外壳玻璃的内衬 alpha；
 * - [card]：液态玻璃通知卡片的内衬 alpha。
 *
 * null 表示使用主题默认值；持久化仍由 [TingConfig] 负责（兼容历史设置）。
 */
object TingGlassOpacity {

    var chromeAlpha by mutableStateOf<Float?>(null)
        private set

    var cardAlpha by mutableStateOf<Float?>(null)
        private set

    private var loaded = false

    /** 首次进入 Compose 页面时载入持久化配置（幂等） */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        chromeAlpha = TingConfig.glassChromeAlpha(context)
        cardAlpha = TingConfig.glassCardAlpha(context)
    }

    fun defaultChrome(isDark: Boolean): Float =
        if (isDark) TingLiquidGlassStyle.DARK_TINT_ALPHA else TingLiquidGlassStyle.LIGHT_TINT_ALPHA

    /** 外壳玻璃内衬 alpha */
    fun chrome(isDark: Boolean): Float = chromeAlpha ?: defaultChrome(isDark)

    /** 相对默认值的倍率：用于按比例换算其他玻璃表面的 alpha */
    fun chromeFactor(isDark: Boolean): Float {
        val base = defaultChrome(isDark)
        return if (base <= 0f) 1f else chrome(isDark) / base
    }

    /** 液态玻璃卡片内衬 alpha */
    fun card(): Float = cardAlpha ?: TingLiquidGlassStyle.CARD_LIQUID_TINT_ALPHA

    fun setChrome(context: Context, value: Float) {
        chromeAlpha = value.coerceIn(0f, 1f)
        TingConfig.setGlassChromeAlpha(context, chromeAlpha)
    }

    fun setCard(context: Context, value: Float) {
        cardAlpha = value.coerceIn(0f, 1f)
        TingConfig.setGlassCardAlpha(context, cardAlpha)
    }

    /** 取消编辑时恢复原值（null = 回到主题默认） */
    fun restoreChrome(context: Context, value: Float?) {
        chromeAlpha = value
        TingConfig.setGlassChromeAlpha(context, value)
    }
}

/**
 * 液态玻璃模糊半径设置（Compose 状态承载，设置页滑块拖动时即时生效）。
 *
 * - [chrome]：顶栏 / Dock / 悬浮操作等外壳玻璃的模糊半径；
 * - [card]：液态玻璃通知卡片的模糊半径。
 *
 * null 表示使用主题默认值；持久化仍由 [TingConfig] 负责。
 */
object TingGlassBlur {

    /** 滑块上限（dp）：模糊过强会明显增加 RenderEffect 开销 */
    const val MAX_DP = 40f

    /** 外壳玻璃默认模糊半径 */
    const val DEFAULT_CHROME_DP = 16f

    /** 液态玻璃卡片默认模糊半径 */
    const val DEFAULT_CARD_DP = 16f

    var chromeDp by mutableStateOf<Float?>(null)
        private set

    var cardDp by mutableStateOf<Float?>(null)
        private set

    private var loaded = false

    /** 首次进入 Compose 页面时载入持久化配置（幂等） */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        chromeDp = TingConfig.glassChromeBlur(context)
        cardDp = TingConfig.glassCardBlur(context)
    }

    /** 外壳玻璃模糊半径（dp） */
    fun chrome(): Float = chromeDp ?: DEFAULT_CHROME_DP

    /** 液态玻璃卡片模糊半径（dp） */
    fun card(): Float = cardDp ?: DEFAULT_CARD_DP

    /** 导航栏玻璃：设计基准 10dp，随外壳模糊半径等比缩放 */
    fun dock(): Float = chrome() * 0.625f

    /** 导航栏选中胶囊：设计基准 24dp，随外壳模糊半径等比缩放 */
    fun capsule(): Float = chrome() * 1.5f

    fun setChrome(context: Context, valueDp: Float) {
        chromeDp = valueDp.coerceIn(0f, MAX_DP)
        TingConfig.setGlassChromeBlur(context, chromeDp)
    }

    fun setCard(context: Context, valueDp: Float) {
        cardDp = valueDp.coerceIn(0f, MAX_DP)
        TingConfig.setGlassCardBlur(context, cardDp)
    }

    /** 取消编辑时恢复原值（null = 回到主题默认） */
    fun restoreChrome(context: Context, valueDp: Float?) {
        chromeDp = valueDp
        TingConfig.setGlassChromeBlur(context, valueDp)
    }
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
