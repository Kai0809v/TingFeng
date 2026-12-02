package com.dreamct.tingfeng.ui.components

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 页面内容采样层（设置 / 统计等 View 内容页）：
 *
 * ```
 * Box(layerBackdrop)          // 采样源：应用背景 + 页面滚动内容
 *  ├─ Canvas(背景 + 壁纸)
 *  └─ AndroidView(滚动内容)
 * ```
 *
 * 顶栏玻璃读取同一 [LayerBackdrop] 与页面原点，从而实时模糊滑到顶栏下方的内容。
 * 页面本身仍由 Activity 外壳统一承载，Dock 会采样整页内容。
 */
@Composable
fun TingLiquidGlassContentLayer(
    content: View,
    backdropState: MutableState<LayerBackdrop?>,
    originState: MutableState<Offset>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val backdrop = rememberLayerBackdrop()
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    val windowSize = LocalWindowInfo.current.containerSize

    LaunchedEffect(backdrop) {
        backdropState.value = backdrop
    }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { originState.value = it.positionInWindow() }
    ) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    val origin = originState.value
                    val native = canvas.nativeCanvas
                    native.save()
                    if (origin != Offset.Zero) {
                        native.translate(-origin.x, -origin.y)
                    }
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
            AndroidView(
                factory = { content },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** 把页面滚动内容替换为液态玻璃采样层（保留原 View 与其所有 padding/滚动行为）。 */
object TingLiquidGlassPageInstaller {
    @JvmStatic
    fun install(
        root: ViewGroup,
        content: View,
        backdropState: MutableState<LayerBackdrop?>,
        originState: MutableState<Offset>
    ) {
        val index = root.indexOfChild(content)
        if (index < 0) return
        root.removeView(content)
        val host = ComposeView(root.context).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                TingLiquidGlassContentLayer(content, backdropState, originState)
            }
        }
        root.addView(
            host,
            index,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }
}
