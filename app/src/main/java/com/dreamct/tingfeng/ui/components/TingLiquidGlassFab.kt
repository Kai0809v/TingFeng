package com.dreamct.tingfeng.ui.components

import android.graphics.Color
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.dreamct.tingfeng.ui.design.TingView
import com.google.android.material.card.MaterialCardView
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/**
 * 液态玻璃圆形悬浮按钮（主页「回到顶部」）。
 *
 * 在 MaterialCardView 内插入 Compose 玻璃层，采样通知面板的内容层
 * （背景 + 滚动中的卡片）：按钮背后的内容变化时玻璃实时模糊，而不是
 * 静态的半透明底色。宿主尺寸按卡片实测尺寸回填（含 contentPadding），
 * 保证玻璃圆面完整覆盖圆形按钮。
 */
object TingLiquidGlassFab {
    private const val TAG = "TingLiquidGlassFab"
    private const val TAG_HOST = "TingLiquidGlassFabHost"

    /**
     * 卡片按 wrap_content 测量前调用：把玻璃宿主的高度临时压成 0。
     * 宿主此前被回填成卡片旧高度，若不清零，会把 wrap_content 的卡片
     * 一直撑在旧尺寸上（多选按钮增减后容器无法收缩）。
     * 测量完成后由布局监听重新回填为卡片最新尺寸。
     */
    @JvmStatic
    fun prepareForMeasure(card: MaterialCardView) {
        if (card.tag != TAG) return
        val host = card.findViewWithTag<ComposeView>(TAG_HOST)
            ?: card.getChildAt(0) as? ComposeView
            ?: return
        val params = host.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.width != 0 || params.height != 0) {
            params.width = 0
            params.height = 0
            host.layoutParams = params
        }
    }

    @JvmStatic
    fun install(
        card: MaterialCardView,
        backdropState: State<LayerBackdrop?>?,
        layerOriginState: State<Offset>?
    ) {
        if (card.tag == TAG) return
        card.tag = TAG
        card.setCardBackgroundColor(Color.TRANSPARENT)
        card.strokeWidth = 0
        // 保留轻微悬浮阴影：白色背景下玻璃靠阴影与内阴影倒角体现层次
        card.cardElevation = 3f * card.resources.displayMetrics.density
        card.clipChildren = false
        card.clipToPadding = false
        card.clipToOutline = false

        val host = ComposeView(card.context).apply {
            tag = TAG_HOST
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val layer = backdropState?.value
                val layerOrigin = layerOriginState?.value ?: Offset.Zero
                val originState = remember { mutableStateOf(Offset.Zero) }
                val isDark = TingView.isDark(LocalContext.current)
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { originState.value = it.positionInWindow() }
                ) {
                    if (layer != null) {
                        // 采样层按窗口原点平移对齐；按钮位置固定，绘制指令中的
                        // 平移量不变，而 layer 内容每帧更新，因此采样保持实时。
                        val glassBackdrop = rememberCanvasBackdrop {
                            val topOrigin = originState.value
                            withTransform({
                                translate(
                                    layerOrigin.x - topOrigin.x,
                                    layerOrigin.y - topOrigin.y
                                )
                            }) {
                                drawLayer(layer.graphicsLayer)
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .tingLiquidGlass(
                                    backdrop = glassBackdrop,
                                    shape = CircleShape,
                                    isDark = isDark,
                                    // 按钮尺寸小，内衬更透：让背后卡片的模糊轮廓明显透出
                                    tint = if (isDark) {
                                        androidx.compose.ui.graphics.Color(0xFF1B1F24)
                                            .copy(alpha = 0.4f)
                                    } else {
                                        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f)
                                    }
                                )
                        )
                    }
                }
            }
        }

        // 卡片不再设置 contentPadding（留白移到内容里），宿主与内容同尺寸测量：
        // 回填后的宿主尺寸等于内容尺寸，不会形成「每轮布局 + 一个 padding」的
        // 测量正反馈，按钮不会再越长越大。
        card.addView(host, 0, FrameLayout.LayoutParams(0, 0))

        val applySize = {
            val w = card.width
            val h = card.height
            if (w > 0 && h > 0) {
                val params = host.layoutParams as FrameLayout.LayoutParams
                if (params.width != w || params.height != h) {
                    params.width = w
                    params.height = h
                    host.layoutParams = params
                }
            }
        }
        card.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applySize() }
        card.post { applySize() }
    }
}
