package com.dreamct.tingfeng.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * 页面级 Compose 骨架：顶栏 + 背景 + 玻璃采样层 + 切页入场动画。
 *
 * 统一提供 [contentPadding]（顶栏高度 + Dock 避让），页面自行决定滚动方式。
 * 液态玻璃（API 31+）下背景与内容一起录制进 layerBackdrop，
 * 顶栏玻璃据此实时模糊采样；其他风格下内容直接绘制、页面透明。
 */
@Composable
fun TingPageScaffold(
    title: String,
    statusBarTopPx: Int,
    entranceTick: Int,
    modifier: Modifier = Modifier,
    overline: String? = null,
    subtitle: String? = null,
    extraBottomPadding: Dp = 0.dp,
    /** 二级页面（独立 Activity）传入返回回调，在标题左侧显示返回按钮 */
    onBack: (() -> Unit)? = null,
    /** 是否预留浮动 Dock 的高度；独立 Activity 页面无 Dock，应传 false */
    includeDockInset: Boolean = true,
    content: @Composable (contentPadding: PaddingValues) -> Unit
) {
    val tokens = LocalTingTokens.current
    val density = LocalDensity.current
    val eyebrow = overline

    val realGlassLayer = tokens.spec.glassChrome && Build.VERSION.SDK_INT >= 31
    val backdrop = rememberLayerBackdrop()
    val layerOrigin = remember { mutableStateOf(Offset.Zero) }

    var barHeightPx by remember { mutableIntStateOf(0) }
    val barOffset = remember { Animatable(0f) }
    var handledEntrance by remember { mutableIntStateOf(0) }
    val latestBarHeight = rememberUpdatedState(barHeightPx)
    val latestStatusBarTop = rememberUpdatedState(statusBarTopPx)

    // 切页入场：只在信号变化时启动一次；首次触发时等待顶栏测量完成
    LaunchedEffect(entranceTick) {
        if (entranceTick <= handledEntrance) return@LaunchedEffect
        handledEntrance = entranceTick
        if (latestBarHeight.value <= 0) {
            snapshotFlow { barHeightPx }.first { it > 0 }
        }
        barOffset.snapTo(-(latestBarHeight.value + latestStatusBarTop.value).toFloat())
        barOffset.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 240, easing = LinearOutSlowInEasing)
        )
    }

    val dockInset = dimensionResource(R.dimen.floating_dock_content_inset)
    val contentPadding = PaddingValues(
        // 水平内边距由页面内容自行控制（统计/设置分组均为 16dp）
        top = with(density) { barHeightPx.toDp() } + 8.dp,
        bottom = (if (includeDockInset) dockInset else 0.dp) +
                extraBottomPadding + with(density) { statusBarTopPx.toDp() }
    )

    Box(modifier.fillMaxSize()) {
        if (realGlassLayer) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { layerOrigin.value = it.positionInWindow() }
                    .layerBackdrop(backdrop)
            ) {
                TingPageBackground(layerOrigin.value)
                content(contentPadding)
            }
        } else {
            content(contentPadding)
        }

        TingTopBar(
            title = title,
            overline = eyebrow,
            subtitle = subtitle,
            statusBarTopPx = statusBarTopPx,
            backdrop = if (realGlassLayer) backdrop else null,
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, barOffset.value.roundToInt()) },
            onHeightChanged = { barHeightPx = it }
        )
    }
}

/** 页面背景（液态玻璃采样层内的底图）：内置背景 + 应用内壁纸 + 暗角。 */
@Composable
private fun TingPageBackground(origin: Offset) {
    val context = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            if (origin != Offset.Zero) native.translate(-origin.x, -origin.y)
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
