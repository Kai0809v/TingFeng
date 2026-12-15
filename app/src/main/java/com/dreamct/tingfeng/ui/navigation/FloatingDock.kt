package com.dreamct.tingfeng.ui.navigation

import android.os.Build
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.TingDockVariant
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.google.android.material.R as MaterialR
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

internal data class DockDestination(
    /** 对应 [MainPagerAdapter] 的页位置 */
    val position: Int,
    val labelRes: Int,
    val iconRes: Int,
    val selectedIconRes: Int
)

internal val dockDestinations = listOf(
    DockDestination(
        MainPagerAdapter.POSITION_UTILS,
        R.string.title_statistics,
        R.drawable.time0,
        R.drawable.time1),
    DockDestination(MainPagerAdapter.POSITION_HOME, R.string.title_home, R.drawable.list0, R.drawable.list1),
    DockDestination(
        MainPagerAdapter.POSITION_SETTINGS,
        R.string.settings,
        R.drawable.settings0,
        R.drawable.settings
    )
)

/**
 * Dock 顶部到窗口底部的距离（dp）。
 * Dock 位于应用外壳的 Compose 树中，页面内的悬浮按钮读不到它的位置，
 * 由外壳写入这里，页面据此把悬浮容器底端对齐到 Dock 顶部上方。
 */
internal object DockMetrics {
    var topOffsetDp by mutableFloatStateOf(0f)
}

@Composable
internal fun FloatingDockContent(
    selectedDestination: Int,
    onSelect: (Int) -> Unit,
    /** 应用外壳提供的整页采样源；为空时回退为只采样应用背景 */
    glassBackdrop: Backdrop? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spec = remember { TingStyleSpec.current(context) }
    // 液态玻璃导航栏使用独立实现：选中玻璃回弹 + 拖动选页 + Q 弹形变
    // （外壳未提供整页采样源时仍走下方旧实现）
    if (spec.dock == TingDockVariant.LIQUID && Build.VERSION.SDK_INT >= 31 &&
        glassBackdrop != null
    ) {
        LiquidDock(
            selectedDestination = selectedDestination,
            onSelect = onSelect,
            glassBackdrop = glassBackdrop,
            modifier = modifier
        )
        return
    }

    // 主题化配色：从 Activity 主题 attr 解析三容器色（三段色相渐变）与
    // onPrimaryContainer（图标/文字）。主题切换 = recreate Activity，
    // ComposeView 重建时自然拿到新主题，无需额外监听。
    val gradStart = remember { dockColor(context, MaterialR.attr.colorPrimaryContainer, 0xFFD4E3FF) }
    val gradMid = remember { dockColor(context, MaterialR.attr.colorSecondaryContainer, 0xFFB8EAFF) }
    val gradEnd = remember { dockColor(context, MaterialR.attr.colorTertiaryContainer, 0xFF9EEFFD) }
    val onContainer = remember { dockColor(context, MaterialR.attr.colorOnPrimaryContainer, 0xFF001C39) }
    val surface = remember { Color(TingView.surface(context)) }
    val onSurface = remember { Color(TingView.onSurface(context)) }
    val outline = remember { Color(TingView.outlineVariant(context)) }
    val primary = remember { Color(TingView.primary(context)) }
    val primaryContainer = remember {
        Color(TingView.color(context, MaterialR.attr.colorPrimaryContainer, 0xFFDCE6F2.toInt()))
    }
    val onPrimaryContainer = remember {
        Color(TingView.color(context, MaterialR.attr.colorOnPrimaryContainer, 0xFF14263A.toInt()))
    }
    val haptic = LocalHapticFeedback.current

    val selectedIndex = dockDestinations.indexOfFirst {
        it.position == selectedDestination
    }.coerceAtLeast(0)
    val itemStepDp = 72
    val indicatorOffset by animateDpAsState(
        targetValue = (itemStepDp * selectedIndex).dp,
        label = "dockIndicator"
    )
    val dark = remember { TingView.isDark(context) }
    // 液态玻璃：仅 API 31+ 启用 Backdrop（RenderEffect 门槛）；低版本显式回退渐变胶囊
    val liquid = spec.dock == TingDockVariant.LIQUID && Build.VERSION.SDK_INT >= 31
    val dockShape = RoundedCornerShape(if (spec.dock == TingDockVariant.INSTRUMENT) 24.dp else 34.dp)
    val itemShape = RoundedCornerShape(if (spec.dock == TingDockVariant.INSTRUMENT) 16.dp else 26.dp)
    val onColor = when (spec.dock) {
        TingDockVariant.PAPER -> onSurface
        TingDockVariant.INSTRUMENT -> primary
        TingDockVariant.AURORA -> onContainer
        TingDockVariant.LIQUID -> onSurface
    }
    val activeFill = when (spec.dock) {
        TingDockVariant.PAPER -> primaryContainer.copy(alpha = 0.55f)
        TingDockVariant.INSTRUMENT -> primary.copy(alpha = 0.14f)
        TingDockVariant.AURORA -> Color.White.copy(alpha = 0.20f)
        TingDockVariant.LIQUID -> Color.White.copy(alpha = if (dark) 0.16f else 0.42f)
    }

    // ---- 液态玻璃采样源：Dock 覆盖区域没有卡片（列表为 Dock 预留了空间），
    // 采样应用背景（内置背景 + 应用内壁纸）即可得到与真实底图一致的模糊/折射。
    // CanvasBackdrop 的绘制坐标是玻璃节点的局部坐标，用 positionInWindow
    // 平移回窗口坐标后调用统一背景绘制器。
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    val windowSize = LocalWindowInfo.current.containerSize
    var dockOrigin by remember { mutableStateOf(Offset.Zero) }
    val localBackdrop = rememberCanvasBackdrop {
        if (dockOrigin != Offset.Zero) {
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.translate(-dockOrigin.x, -dockOrigin.y)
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
    // 液态玻璃外壳下采样整页内容（滚动中的卡片/顶栏）；否则回退背景采样
    val backdrop = glassBackdrop ?: localBackdrop

    val auroraModifier = Modifier
        .shadow(elevation = 18.dp, shape = dockShape, clip = false)
        .clip(dockShape)
        .background(Brush.horizontalGradient(listOf(gradStart, gradMid, gradEnd)))
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(
                    onContainer.copy(alpha = 0.35f),
                    onContainer.copy(alpha = 0.10f)
                )
            ),
            shape = dockShape
        )
    val containerModifier = when (spec.dock) {
        TingDockVariant.PAPER -> Modifier
            .shadow(elevation = 10.dp, shape = dockShape, clip = false)
            .clip(dockShape)
            .background(surface.copy(alpha = 0.94f))
            .border(1.dp, outline.copy(alpha = 0.75f), dockShape)

        TingDockVariant.INSTRUMENT -> Modifier
            .shadow(elevation = 4.dp, shape = dockShape, clip = false)
            .clip(dockShape)
            .background(surface)
            .border(1.dp, outline.copy(alpha = 0.9f), dockShape)

        TingDockVariant.AURORA -> auroraModifier

        // 液态玻璃：与顶栏共用统一材质（blur + vibrancy + API33+ lens +
        // 白色内衬/高光边框/内发光倒角），采样 Activity 外壳的整页内容。
        // 参数集中在 TingLiquidGlass.kt；调参文档 https://github.com/Kyant0/AndroidLiquidGlass
        TingDockVariant.LIQUID -> if (liquid) Modifier
            .clip(dockShape)
            .tingLiquidGlass(
                backdrop = backdrop,
                shape = dockShape,
                isDark = dark,
                tint = surface.copy(alpha = TingGlassOpacity.chrome(dark)),
                blurRadius = TingGlassBlur.chrome().dp
            )
        else auroraModifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = containerModifier
                .onGloballyPositioned { dockOrigin = it.positionInWindow() }
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            // 滑动选中指示器：单一背景块随选中页移动，替代每个 item 各自变色
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(68.dp)
                    .height(58.dp)
                    .clip(itemShape)
                    .background(activeFill)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dockDestinations.forEach { destination ->
                    DockItem(
                        destination = destination,
                        selected = selectedDestination == destination.position,
                        onColor = onColor,
                        instrument = spec.dock == TingDockVariant.INSTRUMENT,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            // 瞬切（无平滑滑动）：页面切换保持即时响应
                            onSelect(destination.position)
                        }
                    )
                }
            }
        }
    }
}

/** 从主题 attr 解析颜色（字面量或资源引用均支持），失败返回 [fallback] */
private fun dockColor(context: android.content.Context, @AttrRes attr: Int, fallback: Long): Color {
    val tv = TypedValue()
    if (context.theme.resolveAttribute(attr, tv, true)) {
        if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return Color(tv.data)
        }
        try {
            return Color(androidx.core.content.ContextCompat.getColor(context, tv.resourceId))
        } catch (e: Exception) {
            return Color(fallback)
        }
    }
    return Color(fallback)
}

@Composable
internal fun DockItem(
    destination: DockDestination,
    selected: Boolean,
    onColor: Color,
    instrument: Boolean,
    clickable: Boolean = true,
    onClick: () -> Unit
) {
    val label = stringResource(destination.labelRes)

    Column(
        modifier = Modifier
            .width(68.dp)
            .height(58.dp)
            // 先裁圆角再挂点击：按压水波纹被限制在胶囊内，不再出现方形灰块
            .clip(RoundedCornerShape(26.dp))
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = label
                // 拖动选页模式下由手势统一处理点击，这里只保留无障碍动作
                if (!clickable) this.onClick(label) { onClick(); true }
            }
            // 上少下多：把内容整体上移半个字形留白差，使「图标到上边框」与「文字到下边框」视觉相等
            .padding(top = 4.5.dp, bottom = 5.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(
                if (selected) destination.selectedIconRes else destination.iconRes
            ),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                if (selected) onColor else onColor.copy(alpha = 0.62f)
            ),
            modifier = Modifier.size(if (instrument) 21.dp else 23.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            color = onColor.copy(alpha = if (selected) 1f else 0.68f),
            fontSize = if (instrument) 9.sp else 10.sp,
            fontFamily = if (instrument) FontFamily.Monospace else FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = TextStyle(
                // 去掉字形行高上的多余留白，让「图标到上边框」与「文字到下边框」的视觉间距一致
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeight = 12.sp,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None
                )
            )
        )
    }
}
