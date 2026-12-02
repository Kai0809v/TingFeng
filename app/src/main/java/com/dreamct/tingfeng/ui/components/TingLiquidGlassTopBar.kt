package com.dreamct.tingfeng.ui.components

import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.ui.design.TingView
import com.google.android.material.card.MaterialCardView
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/**
 * 顶栏液态玻璃宿主：在三页顶栏的 MaterialCardView 内插入一层 Compose 玻璃背景。
 *
 * - 玻璃层位于内容之下（index 0），文字/按钮不受影响；
 * - 顶栏卡片背景透明、无描边、无阴影，圆角、模糊与高光由 [tingLiquidGlass] 绘制；
 * - 提供页面内容 layer 时直接采样「背景 + 滚动卡片」；未提供时回退为应用背景采样。
 */
object TingLiquidGlassTopBar {

    private const val TAG = "TingLiquidGlassTopBar"

    @JvmStatic
    fun install(
        card: MaterialCardView,
        cornerRadiusDp: Float,
        content: View,
        /** 页面内容 layer（背景 + 滚动卡片）；为空时回退为应用背景采样 */
        backdropState: State<LayerBackdrop?>? = null,
        /** 页面 layer 在窗口中的原点：用于把 layer 对齐到顶栏局部坐标 */
        layerOriginState: State<Offset>? = null,
        /** true = 与屏幕齐宽，仅底部圆角；false = 左右留白 + 四角圆角 */
        fullWidth: Boolean = false
    ) {
        // RenderEffect 门槛：低版本由调用方保留原有半透明顶栏
        if (Build.VERSION.SDK_INT < 31) return
        if (card.tag == TAG) return
        card.tag = TAG

        val context = card.context
        val dark = TingView.isDark(context)
        val surface = ComposeColor(TingView.surface(context))
        val tint = surface.copy(
            alpha = if (dark) {
                TingLiquidGlassStyle.DARK_TINT_ALPHA
            } else {
                TingLiquidGlassStyle.LIGHT_TINT_ALPHA
            }
        )

        card.setCardBackgroundColor(Color.TRANSPARENT)
        card.strokeWidth = 0
        card.cardElevation = 0f

        val host = ComposeView(context).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setContent {
                val shape = if (fullWidth) {
                    RoundedCornerShape(
                        topStart = 0.dp,
                        topEnd = 0.dp,
                        bottomEnd = cornerRadiusDp.dp,
                        bottomStart = cornerRadiusDp.dp
                    )
                } else {
                    RoundedCornerShape(cornerRadiusDp.dp)
                }
                val layer = backdropState?.value
                val layerOrigin = layerOriginState?.value ?: Offset.Zero
                var topOrigin by remember { mutableStateOf(Offset.Zero) }

                // 直接绘制共享 GraphicsLayer：按两者窗口原点手算平移，
                // 顶栏玻璃即可采样到滑到其下方的卡片。
                // 注意：origin 为 0 是合法值（面板/顶栏已对齐窗口顶部），
                // 不能再用 != Offset.Zero 判断就绪，否则会退化为背景采样。
                val layerBackdrop = rememberCanvasBackdrop {
                    if (layer != null) {
                        withTransform({
                            translate(
                                layerOrigin.x - topOrigin.x,
                                layerOrigin.y - topOrigin.y
                            )
                        }) {
                            drawLayer(layer.graphicsLayer)
                        }
                    }
                }
                if (layer != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { topOrigin = it.positionInWindow() }
                            .clip(shape)
                            .tingLiquidGlass(
                                backdrop = layerBackdrop,
                                shape = shape,
                                isDark = dark,
                                tint = tint
                            )
                    )
                } else {
                    // 页面 layer 尚未就绪：回退背景采样
                    TingLiquidGlassBackground(
                        shape = shape,
                        modifier = Modifier.fillMaxSize(),
                        tint = tint,
                        isDark = dark
                    )
                }
            }
        }
        card.addView(
            host,
            0,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0
            )
        )

        // 顶栏卡片可能通过负 margin 越界到窗口顶部（设置/统计页），
        // 也可能仍位于状态栏之下（主页首帧或尚未越界）。
        // 玻璃宿主统一对齐窗口顶部：把宿主上移 card 的窗口 y 并补足高度，
        // 保证玻璃始终覆盖状态栏区域，页面内容延伸上来后被实时模糊。
        card.clipChildren = false
        card.clipToPadding = false
        card.clipToOutline = false
        val applyGeometry = {
            val loc = IntArray(2)
            card.getLocationInWindow(loc)
            val cardTop = loc.getOrNull(1)?.coerceAtLeast(0) ?: 0
            val height = content.bottom + cardTop
            val lp = host.layoutParams as? FrameLayout.LayoutParams
            if (height > 0 && lp != null &&
                (lp.height != height || lp.topMargin != -cardTop)
            ) {
                lp.height = height
                lp.topMargin = -cardTop
                host.layoutParams = lp
            }
        }
        content.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            host.post { applyGeometry() }
        }
        card.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            host.post { applyGeometry() }
        }
        content.post { applyGeometry() }
    }
}
