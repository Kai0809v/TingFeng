package com.dreamct.tingfeng.ui.navigation

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager2.widget.ViewPager2
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.design.TingDockVariant
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 应用外壳：单一 Compose 树承载 ViewPager2、背景与底部 Dock。
 *
 * ```
 * Box
 *  ├─ Box(layerBackdrop，仅液态玻璃)   // 采样源：应用背景 + Pager 全部内容
 *  │   ├─ Canvas(背景/壁纸)
 *  │   └─ AndroidView(ViewPager2)      // 三 tab 页面仍为常驻 Fragment
 *  └─ FloatingDock                     // 位于采样层之外，读取滚动中的真实内容
 * ```
 *
 * 低版本 / 风笺风格不创建采样层与背景 Canvas：页面与窗口背景直接透出，
 * Dock 也不启用实时玻璃，仅保留同一套 Compose 结构，不再维护第二条外壳分支。
 */
@Composable
fun TingAppShell(pager: ViewPager2) {
    val context = LocalContext.current
    val spec = remember { TingStyleSpec.current(context) }
    val realGlass = spec.glassChrome && Build.VERSION.SDK_INT >= 31
    val backdrop = rememberLayerBackdrop()
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current

    // Dock 顶部到窗口底部的距离，供页面内悬浮按钮对齐 Dock 顶部
    // = 系统导航条 + Dock 外层 8dp 边距 + Dock 高度（液态玻璃 70dp / 其余 74dp）
    val liquidDock = realGlass && spec.dock == TingDockVariant.LIQUID
    val navBarBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    SideEffect {
        DockMetrics.topOffsetDp =
            navBarBottom.value + 8f + if (liquidDock) 70f else 74f
    }

    // Dock 选中态跟随 pager 当前页（含 recreate 后按保存状态恢复）
    var selectedDestination by remember(pager) {
        mutableIntStateOf(pager.currentItem)
    }
    DisposableEffect(pager) {
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                selectedDestination = position
            }
        }
        pager.registerOnPageChangeCallback(callback)
        // 主动对齐一次：起点页在 Activity.onCreate 中设置，早于本组合
        selectedDestination = pager.currentItem
        onDispose { pager.unregisterOnPageChangeCallback(callback) }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (realGlass) Modifier.layerBackdrop(backdrop) else Modifier)
        ) {
            // 液态玻璃外壳需要完整底图作为采样源（页面为透明 Compose 内容）；
            // 非玻璃下窗口背景已由 AppWallpaperApplier 提供，无需重复绘制。
            if (realGlass) {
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
            }
            // pager 由 Activity 在组合前从原父容器摘下，避免一个 View 两个 parent
            AndroidView(
                factory = { pager },
                modifier = Modifier.fillMaxSize()
            )
        }
        // 统计详情打开时 Dock 一起退场，保证二级页的沉浸感；
        // 返回后从下方淡入，和详情页的共享元素收回同步。
        AnimatedVisibility(
            visible = !PageChromeState.detailOverlayOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(durationMillis = 200)) +
                    slideInVertically(tween(durationMillis = 220)) { it / 2 },
            exit = fadeOut(tween(durationMillis = 140)) +
                    slideOutVertically(tween(durationMillis = 160)) { it / 2 }
        ) {
            FloatingDockContent(
                selectedDestination = selectedDestination,
                onSelect = { pager.setCurrentItem(it, false) },
                glassBackdrop = if (realGlass) backdrop else null
            )
        }
    }
}

/** Java 侧入口：把 Activity 的外壳 ComposeView 与 pager 装进统一 Compose 树。 */
object AppShellInstaller {
    @JvmStatic
    fun install(composeView: ComposeView, pager: ViewPager2) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            TingStyleProvider {
                TingAppShell(pager)
            }
        }
    }
}
