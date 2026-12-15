package com.dreamct.tingfeng.ui.home

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import com.dreamct.tingfeng.ui.components.TingLiquidGlassStyle
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingHeaderVariant
import com.dreamct.tingfeng.ui.navigation.DockMetrics
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 主页（全 Compose）：通知面板 + 沉浸顶栏 + 内嵌搜索 + 悬浮操作按钮。
 *
 * 状态与业务动作全部由 [HomeFragment] 持有并通过参数/回调传入；
 * 本页只负责布局、滚动进度映射与材质（风格差异收敛在组件内部）。
 */
@Composable
fun HomePage(
    notifications: List<NotificationLog>,
    dataReady: Boolean,
    searchActive: Boolean,
    searchQuery: String,
    scrollToTopRequest: Int,
    styleVersion: Int,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    unreadCount: Int,
    serviceRunning: Boolean,
    notificationAccess: Boolean,
    statusBarTopPx: Int,
    entranceTick: Int,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onEmptyAction: () -> Unit,
    onOpenNotification: (NotificationLog) -> Unit,
    onEnterSelection: (NotificationLog) -> Unit,
    onToggleSelection: (NotificationLog) -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onScrollToTop: () -> Unit,
    onListScroll: (frontPosition: Int, offsetPx: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    val density = LocalDensity.current
    val context = LocalContext.current
    // 页面容器底部可能比屏幕底部更低（状态栏导致的溢出），悬浮按钮需按屏幕底部校准
    var boxBottomPx by remember { mutableIntStateOf(0) }

    // 面板玻璃共享层：顶栏 / FAB 采样「背景 + 滚动卡片」的实时内容
    val backdrop = remember { mutableStateOf<LayerBackdrop?>(null) }
    val backdropOrigin = remember { mutableStateOf(Offset.Zero) }

    var scrollOffset by remember { mutableFloatStateOf(0f) }
    val collapseRangePx = with(density) {
        (tokens.spec.headerExpandedDp - tokens.spec.headerCollapsedDp).dp.toPx()
    }.coerceAtLeast(1f)
    val topInsetPx = statusBarTopPx + with(density) {
        (tokens.spec.headerExpandedDp.dp + 8.dp).toPx().toInt()
    }
    val scrolledThresholdPx = with(density) { 8.dp.toPx() }

    val progress = (scrollOffset / collapseRangePx).coerceIn(0f, 1f)
    val scrolled = scrollOffset > scrolledThresholdPx
    val allSelected = notifications.isNotEmpty() && notifications.all { it.id in selectedIds }

    val emptyState = when {
        notifications.isNotEmpty() -> HomeEmptyState.NONE
        !dataReady -> HomeEmptyState.NONE
        searchActive && searchQuery.isNotBlank() -> HomeEmptyState.NO_RESULTS
        else -> HomeEmptyState.NO_DATA
    }

    Box(modifier.fillMaxSize().onGloballyPositioned {
        boxBottomPx = it.boundsInWindow().bottom.roundToInt()
    }) {
        ComposeNotificationPanel(
            notifications = notifications,
            scrollToTopRequest = scrollToTopRequest,
            styleVersion = styleVersion,
            // 首查完成且非搜索态时，新增记录播放「从顶部冒出 + 向下挤」的入场动画
            animateNewCards = dataReady && !searchActive,
            // ComposeView 已对齐窗口顶部：面板不再需要二次上移
            topInsetPx = topInsetPx,
            windowTopOffsetPx = 0,
            windowHeightPx = context.resources.displayMetrics.heightPixels,
            topClipDp = HFConfig.topClipDp,
            headerBackdropState = backdrop,
            headerOriginState = backdropOrigin,
            emptyState = emptyState,
            emptyActionLabel = if (notificationAccess) "去设置开启服务" else "开启通知使用权",
            onEmptyAction = onEmptyAction,
            selectionMode = selectionMode,
            selectedIds = selectedIds,
            onEnterSelection = onEnterSelection,
            onToggleSelection = onToggleSelection,
            onOpen = onOpenNotification,
            onScroll = { front, offset ->
                scrollOffset = offset
                onListScroll(front, offset)
            }
        )

        HomeTopBar(
            statusBarTopPx = statusBarTopPx,
            totalCount = notifications.size,
            loading = !dataReady,
            serviceRunning = serviceRunning,
            progress = progress,
            searchActive = searchActive,
            searchQuery = searchQuery,
            entranceTick = entranceTick,
            backdrop = backdrop.value,
            backdropOrigin = backdropOrigin.value,
            onQueryChange = onSearchQueryChange,
            onToggleSearch = onToggleSearch,
            onOpenSettings = onOpenSettings
        )

        HomeFloatingActions(
            visible = scrolled || selectionMode,
            selecting = selectionMode,
            scrolled = scrolled,
            allSelected = allSelected,
            hasSelection = selectedIds.isNotEmpty(),
            unreadCount = unreadCount,
            extraBottomPx = (boxBottomPx - context.resources.displayMetrics.heightPixels)
                .coerceAtLeast(0),
            backdrop = backdrop.value,
            backdropOrigin = backdropOrigin.value,
            onUp = onScrollToTop,
            onSelectAll = onSelectAll,
            onDelete = onDeleteSelected
        )
    }
}

/**
 * 沉浸顶栏：随列表滚动压缩高度与字号，风笺静止透明、滚动渐显；
 * 流光在 API 31+ 用实时玻璃采样，否则回退半透明表面；
 * 搜索态复用同一行位置显示输入框（原地过滤，无页面导航）。
 */
@Composable
private fun HomeTopBar(
    statusBarTopPx: Int,
    totalCount: Int,
    loading: Boolean,
    serviceRunning: Boolean,
    progress: Float,
    searchActive: Boolean,
    searchQuery: String,
    entranceTick: Int,
    backdrop: LayerBackdrop?,
    backdropOrigin: Offset,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tokens = LocalTingTokens.current
    val spec = tokens.spec
    val variant = spec.header
    val density = LocalDensity.current
    val statusBarDp = with(density) { statusBarTopPx.toDp() }

    // 状态栏图标外观由宿主按 surface 刷新；这里只负责材质/内容
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()

    val contentHeightDp = (spec.headerExpandedDp +
            (spec.headerCollapsedDp - spec.headerExpandedDp) * progress).dp
    val barHeightDp = statusBarDp + contentHeightDp

    // 风笺：静止完全透明，前 18% 滚动内快速铺上 surface（壁纸开启时保留半透明底）
    val chromeAlpha = if (variant == TingHeaderVariant.EDITORIAL) {
        val base = if (wallpaper != null) 0.72f else 0f
        base + (1f - base) * (progress / 0.18f).coerceIn(0f, 1f)
    } else 1f

    val realGlass = variant == TingHeaderVariant.GLASS &&
            spec.glassChrome && Build.VERSION.SDK_INT >= 31 && backdrop != null
    val glassAlpha = TingGlassOpacity.chrome(tokens.isDark)
    val glassFactor = TingGlassOpacity.chromeFactor(tokens.isDark)
    val glassShape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomStart = 26.dp,
        bottomEnd = 26.dp
    )
    val fallbackGlassShape = RoundedCornerShape(26.dp)

    // 切页入场：整条顶栏（含状态栏区域）从屏幕外滑回
    val offsetY = remember { Animatable(0f) }
    var handledEntrance by remember { mutableIntStateOf(0) }
    LaunchedEffect(entranceTick) {
        if (entranceTick <= handledEntrance) return@LaunchedEffect
        handledEntrance = entranceTick
        val start = -(statusBarTopPx + with(density) { spec.headerExpandedDp.dp.toPx() })
        offsetY.snapTo(start)
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 240, easing = LinearOutSlowInEasing)
        )
    }

    val date = remember { SimpleDateFormat("M月d日", Locale.CHINA).format(Date()) }
    val weekday = remember { SimpleDateFormat("E", Locale.CHINA).format(Date()) }
    val overlineAlpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
    // overline 在 progress≈0.45 时已完全淡出；折叠后段同步收起它的占位高度，
    // 否则不可见的 overline 仍占据顶部空间，把摘要行/状态胶囊压向顶栏下边缘
    val overlineSpaceFactor = 1f - ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val overlineHeightDp = with(density) { tokens.overlineStyle.lineHeight.toDp() }
    val weekdayAlpha = 1f - progress
    val titleExpandedSp = when (variant) {
        TingHeaderVariant.EDITORIAL -> 34f
        TingHeaderVariant.GLASS -> 26f
        TingHeaderVariant.COMPACT -> 22f
    }
    val titleCollapsedSp = when (variant) {
        TingHeaderVariant.EDITORIAL -> 20f
        TingHeaderVariant.GLASS -> 18f
        TingHeaderVariant.COMPACT -> 22f
    }
    val titleSp = (titleExpandedSp + (titleCollapsedSp - titleExpandedSp) * progress).sp
    val subtitleSp = (13f + (12f - 13f) * progress).sp
    val titleFamily = if (variant == TingHeaderVariant.EDITORIAL && spec.serifDisplay) {
        FontFamily.Serif
    } else {
        FontFamily.SansSerif
    }
    val titleWeight = when (variant) {
        TingHeaderVariant.EDITORIAL -> FontWeight.Normal
        TingHeaderVariant.GLASS -> FontWeight.Bold
        TingHeaderVariant.COMPACT -> FontWeight.SemiBold
    }
    val subtitle = when {
        loading -> "正在载入记录…"
        variant == TingHeaderVariant.EDITORIAL -> "今天 · $totalCount 条记录"
        variant == TingHeaderVariant.GLASS -> "$date · $weekday · $totalCount 条"
        else -> "今天 · $totalCount 条"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
    ) {
        when {
            realGlass -> Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeightDp)
                    .alignedGlass(
                        layer = backdrop,
                        layerOrigin = backdropOrigin,
                        shape = glassShape,
                        tint = tokens.surface.copy(alpha = glassAlpha),
                        isDark = tokens.isDark
                    )
            )

            variant == TingHeaderVariant.GLASS -> Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(barHeightDp)
                    .shadow(5.dp, fallbackGlassShape)
                    .background(
                        tokens.surface.copy(alpha = (0.85f * glassFactor).coerceIn(0f, 1f)),
                        fallbackGlassShape
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), fallbackGlassShape)
            )

            variant == TingHeaderVariant.EDITORIAL -> Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeightDp)
                    .background(tokens.surface.copy(alpha = chromeAlpha), RectangleShape)
                    .border(
                        width = 1.dp,
                        color = tokens.outlineVariant.copy(alpha = chromeAlpha * 0.55f),
                        shape = RectangleShape
                    )
            )

            else -> Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeightDp)
                    .background(tokens.surface, RectangleShape)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp)
                .padding(top = statusBarDp)
        ) {
            if (searchActive) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 16.dp, end = 64.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    SearchField(
                        query = searchQuery,
                        onQueryChange = onQueryChange
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 20.dp, end = 64.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    if (variant != TingHeaderVariant.COMPACT) {
                        Text(
                            text = if (variant == TingHeaderVariant.EDITORIAL) {
                                "听风 · 通知档案"
                            } else {
                                "听风"
                            },
                            color = tokens.primary,
                            style = tokens.overlineStyle.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .alpha(overlineAlpha)
                                .height(overlineHeightDp * overlineSpaceFactor),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp * overlineSpaceFactor))
                    }
                    if (variant == TingHeaderVariant.EDITORIAL) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = date,
                                color = tokens.onSurface,
                                style = TextStyle(
                                    fontFamily = titleFamily,
                                    fontSize = titleSp,
                                    fontWeight = titleWeight
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = weekday,
                                color = tokens.onSurfaceVariant,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .padding(start = 8.dp, bottom = 5.dp)
                                    .alpha(weekdayAlpha),
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = "通知档案",
                            color = tokens.onSurface,
                            style = TextStyle(
                                fontFamily = titleFamily,
                                fontSize = titleSp,
                                fontWeight = titleWeight
                            ),
                            modifier = Modifier.padding(top = 2.dp),
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = subtitle,
                            color = tokens.onSurfaceVariant,
                            fontSize = subtitleSp,
                            maxLines = 1
                        )
                        ServiceStatusBadge(
                            running = serviceRunning,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            // 搜索按钮：固定右上角，不随顶栏压缩（search ↔ close 互切）
            Icon(
                painter = painterResource(
                    if (searchActive) R.drawable.close else R.drawable.search
                ),
                contentDescription = if (searchActive) "退出搜索" else "搜索通知",
                tint = tokens.onSurface,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 10.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSearch)
                    .padding(8.dp)
            )
        }
    }
}

/** 服务运行状态胶囊：未运行时点击进入设置页，把徽标变成可操作入口。 */
@Composable
private fun ServiceStatusBadge(
    running: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    val color = when {
        running && tokens.isDark -> Color(0xFF7ADFA0)
        running -> Color(0xFF1B7F3B)
        tokens.isDark -> Color(0xFFFFB4AB)
        else -> Color(0xFFBA1A1A)
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.24f), shape)
            .then(
                if (!running) Modifier.clickable(onClick = onOpenSettings) else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = if (running) "运行中" else "未运行 · 去开启",
            color = color,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

/** 顶栏内嵌搜索框：复用同一行位置，进入即聚焦并弹出键盘。 */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val tokens = LocalTingTokens.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        withFrameNanos { }
        keyboard?.show()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(tokens.surfaceContainer)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = null,
            tint = tokens.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .focusRequester(focusRequester),
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 16.sp,
                color = tokens.onSurface
            ),
            cursorBrush = SolidColor(tokens.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索通知...",
                            color = tokens.onSurfaceVariant,
                            fontSize = 16.sp,
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
            }
        )
        if (query.isNotEmpty()) {
            Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = "清空搜索",
                tint = tokens.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
            )
        }
    }
}

/**
 * 悬浮操作按钮容器：回顶（含未读数字）/ 全选 / 删除。
 * 容器高度随按钮增减做尺寸动画，替代旧版 ValueAnimator；
 * 液态玻璃下采样通知面板内容层，背后卡片滚动时实时模糊。
 */
@Composable
private fun BoxScope.HomeFloatingActions(
    visible: Boolean,
    selecting: Boolean,
    scrolled: Boolean,
    allSelected: Boolean,
    hasSelection: Boolean,
    unreadCount: Int,
    /** 页面容器底部超出屏幕底部的像素数，用于把容器底端对齐到屏幕坐标系 */
    extraBottomPx: Int,
    backdrop: LayerBackdrop?,
    backdropOrigin: Offset,
    onUp: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalTingTokens.current
    val density = LocalDensity.current
    // Dock 顶部到窗口底部的距离（由应用外壳发布）
    val dockTopOffset = DockMetrics.topOffsetDp
    val extraBottom = with(density) { extraBottomPx.toDp() }
    val glass = tokens.spec.glassChrome && Build.VERSION.SDK_INT >= 31 && backdrop != null
    val shape = if (glass) RoundedCornerShape(50) else RoundedCornerShape(36.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 160)),
        exit = fadeOut(animationSpec = tween(durationMillis = 160)),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            // 容器底端固定：Dock 顶部上方 2dp
            // 这样按钮增减、容器高度变化时，底端始终停在导航栏上方 2dp，不会进入导航栏区域
            .padding(end = 16.dp, bottom = (dockTopOffset + 2f).dp + extraBottom)
    ) {
        val material = if (glass) {
            Modifier
                .shadow(3.dp, shape, clip = false)
                .alignedGlass(
                    layer = backdrop,
                    layerOrigin = backdropOrigin,
                    shape = shape,
                    tint = if (tokens.isDark) {
                        Color(0xFF1B1F24).copy(
                            alpha = (0.4f * TingGlassOpacity.chromeFactor(true)).coerceIn(0f, 1f)
                        )
                    } else {
                        Color.White.copy(
                            alpha = (0.45f * TingGlassOpacity.chromeFactor(false)).coerceIn(0f, 1f)
                        )
                    },
                    isDark = tokens.isDark
                )
        } else {
            Modifier
                .shadow(3.dp, shape)
                .clip(shape)
                .background(tokens.primaryContainer)
        }
        Column(
            modifier = material
                .animateContentSize(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (selecting) {
                FabIconButton(
                    iconRes = R.drawable.ic_select_all,
                    description = if (allSelected) "全不选" else "全选",
                    tint = tokens.primary,
                    enabled = true,
                    onClick = onSelectAll
                )
                FabIconButton(
                    iconRes = R.drawable.ic_delete,
                    description = "删除选中",
                    tint = MaterialTheme.colorScheme.error,
                    enabled = hasSelection,
                    onClick = onDelete
                )
            }
            if (!selecting || scrolled) {
                FabUpButton(
                    unreadCount = unreadCount,
                    tint = tokens.primary,
                    onClick = onUp
                )
            }
        }
    }
}

@Composable
private fun FabIconButton(
    @DrawableRes iconRes: Int,
    description: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun FabUpButton(
    unreadCount: Int,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "回到顶部" }
            .padding(horizontal = if (unreadCount > 0) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.up1),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        if (unreadCount > 0) {
            Spacer(Modifier.width(2.dp))
            Text(
                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * 液态玻璃修饰：以 [layer]（通知面板记录的「背景 + 滚动卡片」层）为采样源，
 * 按层原点与当前节点窗口坐标平移，保证玻璃读到的内容与背后真实像素对齐。
 *
 * 玻璃参数集中在 TingLiquidGlass.kt；调参文档：
 * https://github.com/Kyant0/AndroidLiquidGlass（可运行 demo 实时对比不同参数）
 */
@Composable
private fun Modifier.alignedGlass(
    layer: LayerBackdrop?,
    layerOrigin: Offset,
    shape: Shape,
    tint: Color,
    isDark: Boolean
): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val glassBackdrop = rememberCanvasBackdrop {
        val source = layer
        if (source != null) {
            withTransform({
                translate(layerOrigin.x - origin.x, layerOrigin.y - origin.y)
            }) {
                drawLayer(source.graphicsLayer)
            }
        }
    }
    return this
        .onGloballyPositioned { origin = it.positionInWindow() }
        .clip(shape)
        .tingLiquidGlass(
            backdrop = glassBackdrop,
            shape = shape,
            isDark = isDark,
            tint = tint,
            blurRadius = TingGlassBlur.chrome().dp
        )
}
