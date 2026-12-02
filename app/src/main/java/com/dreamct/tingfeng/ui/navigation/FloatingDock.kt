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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.viewpager2.widget.ViewPager2
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.components.TingLiquidGlassShell
import com.dreamct.tingfeng.ui.components.TingLiquidGlassStyle
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.TingDockVariant
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.google.android.material.R as MaterialR
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/** Installs the Compose dock in the existing Activity pager shell. */
object FloatingDockInstaller {
    @JvmStatic
    fun install(composeView: ComposeView, pager: ViewPager2) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            FloatingDockContent(pager)
        }
    }

    /**
     * 液态玻璃外壳：把 ViewPager2 放进 layerBackdrop，Dock 作为其兄弟节点
     * 用 drawBackdrop 采样滚动中的真实内容。调用前必须先把 pager 从原父容器
     * 摘下（一个 View 只能有一个 parent）。
     */
    @JvmStatic
    fun installLiquidShell(composeView: ComposeView, pager: ViewPager2) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            TingLiquidGlassShell(pager) { backdrop ->
                FloatingDockContent(pager, glassBackdrop = backdrop)
            }
        }
    }
}

private data class DockDestination(
    /** 对应 [MainPagerAdapter] 的页位置 */
    val position: Int,
    val labelRes: Int,
    val iconRes: Int,
    val selectedIconRes: Int
)

private val dockDestinations = listOf(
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

@Composable
private fun FloatingDockContent(
    pager: ViewPager2,
    /** Activity 外壳提供的整页采样源；为空时回退为只采样应用背景 */
    glassBackdrop: Backdrop? = null
) {
    // 选中态跟随 pager 当前页（含 setCurrentItem 程序切换）
    var selectedDestination by remember(pager) {
        mutableIntStateOf(pager.currentItem)
    }

    // 主题化配色：从 Activity 主题 attr 解析三容器色（三段色相渐变）与
    // onPrimaryContainer（图标/文字）。主题切换 = recreate Activity，
    // ComposeView 重建时自然拿到新主题，无需额外监听。
    val context = LocalContext.current
    val spec = remember { TingStyleSpec.current(context) }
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

    DisposableEffect(pager) {
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                selectedDestination = position
            }
        }
        pager.registerOnPageChangeCallback(callback)
        // 主动对齐一次：recreate（切主题）/旋转时起点页由 MainActivity.onCreate
        // 按保存状态 setCurrentItem（发生在 Dock 组合之前，回调收不到），
        // 组合后读 currentItem 对齐选中态，保证 Dock 与页面一致
        selectedDestination = pager.currentItem
        onDispose {
            pager.unregisterOnPageChangeCallback(callback)
        }
    }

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

        // 液态玻璃：与顶栏共用统一材质（blur 16dp + vibrancy + API33+ lens +
        // 白色内衬/高光边框/内发光倒角），采样 Activity 外壳的整页内容。
        TingDockVariant.LIQUID -> if (liquid) Modifier
            .clip(dockShape)
            .tingLiquidGlass(
                backdrop = backdrop,
                shape = dockShape,
                isDark = dark,
                tint = surface.copy(
                    alpha = if (dark) {
                        TingLiquidGlassStyle.DARK_TINT_ALPHA
                    } else {
                        TingLiquidGlassStyle.LIGHT_TINT_ALPHA
                    }
                ),
                blurRadius = TingLiquidGlassStyle.blurRadius
            )
        else auroraModifier
    }

    Box(
        modifier = Modifier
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
                            pager.setCurrentItem(destination.position, false)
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
private fun DockItem(
    destination: DockDestination,
    selected: Boolean,
    onColor: Color,
    instrument: Boolean,
    onClick: () -> Unit
) {
    val label = stringResource(destination.labelRes)

    Column(
        modifier = Modifier
            .width(68.dp)
            .height(58.dp)
            // 先裁圆角再挂点击：按压水波纹被限制在胶囊内，不再出现方形灰块
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 5.dp),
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
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = onColor.copy(alpha = if (selected) 1f else 0.68f),
            fontSize = if (instrument) 9.sp else 10.sp,
            fontFamily = if (instrument) FontFamily.Monospace else FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
