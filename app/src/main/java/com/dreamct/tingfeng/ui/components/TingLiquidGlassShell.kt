package com.dreamct.tingfeng.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager2.widget.ViewPager2
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 液态玻璃应用外壳（仅 LiquidGlass + API 31+ 使用）：
 *
 * ```
 * Box
 *  ├─ Box(layerBackdrop)          // 采样源：应用背景 + ViewPager2 全部内容
 *  │   ├─ Canvas(背景/壁纸)
 *  │   └─ AndroidView(ViewPager2)
 *  └─ Dock(drawBackdrop)          // 位于采样层之外，读取滚动中的真实内容
 * ```
 *
 * Dock 能实时采样列表、顶栏与页面滚动的变化，而不是静态背景；
 * Dock 自身不在 layer 内，避免「玻璃采样自己」的循环捕获。
 */
@Composable
fun TingLiquidGlassShell(
    pager: ViewPager2,
    dock: @Composable (Backdrop) -> Unit
) {
    val context = LocalContext.current
    val backdrop = rememberLayerBackdrop()
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    val windowSize = LocalWindowInfo.current.containerSize

    // Dock 在应用外壳内不再是独立 ConstraintLayout 子 View，需要显式贴底
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    TingBackgroundPainter.draw(
                        canvas = canvas.nativeCanvas,
                        width = windowSize.width,
                        height = windowSize.height,
                        context = context,
                        wallpaper = wallpaper,
                        wallpaperAlpha = TingConfig.wallpaperAlpha(context)
                    )
                }
            }
            // pager 由 Activity 在组合前从原父容器摘下，避免一个 View 两个 parent
            AndroidView(
                factory = { pager },
                modifier = Modifier.fillMaxSize()
            )
        }
        dock(backdrop)
    }
}
