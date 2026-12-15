package com.dreamct.tingfeng.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.key
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.animation.CardEntranceAnimator
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import com.dreamct.tingfeng.ui.components.TingLiquidGlassStyle
import com.dreamct.tingfeng.ui.components.WindLineArt
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.TingTokens
import com.dreamct.tingfeng.ui.design.resolve
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.google.android.material.R as MaterialR
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

enum class HomeEmptyState { NONE, NO_DATA, NO_RESULTS }

/** Compose-hosted notification cards. The native RecyclerView remains as the pre-31 fallback. */
@Composable
fun ComposeNotificationPanel(
    notifications: List<NotificationLog>,
    scrollToTopRequest: Int,
    styleVersion: Int,
    /** 新增记录是否播放入场动画（首查完成且非搜索态；预览等场景关闭） */
    animateNewCards: Boolean = false,
    topInsetPx: Int = 0,
    /** 面板顶部相对窗口顶部的偏移（状态栏高度）：背景按窗口坐标系绘制，避免接缝 */
    windowTopOffsetPx: Int = 0,
    /** 窗口总高度：背景暗角与根背景使用同一高度，保证上下渐变连续 */
    windowHeightPx: Int = 0,
    topClipDp: Float = HFConfig.topClipDp,
    /**
     * 顶栏玻璃共享采样层：面板把「背景 + 卡片」录制到 layer 后写入该 State，
     * 顶栏玻璃读取同一 GraphicsLayer，实时模糊滚动到顶栏下方的卡片。
     * headerOriginState 记录面板在窗口中的原点，供顶栏对齐采样坐标。
     */
    headerBackdropState: MutableState<LayerBackdrop?>? = null,
    headerOriginState: MutableState<Offset>? = null,
    emptyState: HomeEmptyState = HomeEmptyState.NONE,
    emptyActionLabel: String = "去设置开启服务",
    onEmptyAction: () -> Unit = {},
    /** 多选模式：长按卡片进入，卡片右侧让出复选框位置 */
    selectionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
    onEnterSelection: (NotificationLog) -> Unit = {},
    onToggleSelection: (NotificationLog) -> Unit = {},
    onOpen: (NotificationLog) -> Unit,
    onScroll: (frontPosition: Int, offsetPx: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val backdrop = rememberLayerBackdrop()
    val headerBackdrop = rememberLayerBackdrop()
    LaunchedEffect(headerBackdrop) {
        headerBackdropState?.value = headerBackdrop
    }
    val themeSurface = remember(styleVersion) {
        Color(CardStyleEngine.themeColor(context, MaterialR.attr.colorSurface, 0xFFF7F7F7.toInt()))
    }
    val primary = remember(styleVersion) {
        Color(CardStyleEngine.themeColor(context, MaterialR.attr.colorPrimaryContainer, 0xFFD4E3FF.toInt()))
    }
    val secondary = remember(styleVersion) {
        Color(CardStyleEngine.themeColor(context, MaterialR.attr.colorSecondaryContainer, 0xFFB8EAFF.toInt()))
    }
    val wallpaperAlpha = remember(styleVersion) { TingConfig.wallpaperAlpha(context) }
    // 壁纸异步解码：用 StateFlow 订阅，解码完成后 backdrop 立即重绘
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    val tokens = remember(styleVersion) { TingTokens.resolve(context) }

    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxWidth()
            // 面板本身位于状态栏之下（windowTopOffsetPx = 状态栏高度）。
            // 向上越界一个状态栏高度并补足窗口总高，使卡片/背景/采样层都从
            // 屏幕最顶端开始绘制，卡片可以像设置页一样延伸到状态栏后面，
            // 由顶栏玻璃实时采样（父链已关闭裁剪）。
            .offset { IntOffset(0, -windowTopOffsetPx) }
            .then(
                if (windowHeightPx > 0) {
                    Modifier.height(with(density) { windowHeightPx.toDp() })
                } else {
                    Modifier.fillMaxSize()
                }
            )
            .onGloballyPositioned { headerOriginState?.value = it.positionInWindow() }
    ) {
        // 顶栏采样层：包含背景与滚动中的卡片，供顶栏玻璃读取；
        // 卡片自身仍只采样背景层（backdrop），避免卡与卡之间出现硬边。
        Box(Modifier.fillMaxSize().layerBackdrop(headerBackdrop)) {
            // 卡片 backdrop 源：与根内容视图同源的「风」背景（内置背景 + 壁纸 + 暗角）
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        // 面板已上移到窗口顶部：这里直接按窗口坐标系绘制整窗背景，
                        // 与根背景共用同一原点与总高度，顶部暗角不会重新开始，消除接缝。
                        TingBackgroundPainter.draw(
                            canvas = canvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = if (windowHeightPx > 0) windowHeightPx else size.height.toInt(),
                            context = context,
                            wallpaper = wallpaper,
                            wallpaperAlpha = wallpaperAlpha
                        )
                    }
                }
            }
            ComposeCardStack(
                notifications = notifications,
                backdrop = backdrop,
                tokens = tokens,
                surface = themeSurface,
                primary = primary,
                secondary = secondary,
                scrollToTopRequest = scrollToTopRequest,
                styleVersion = styleVersion,
                animateNewCards = animateNewCards,
                topInsetPx = topInsetPx.coerceAtLeast(0),
                topClipDp = topClipDp,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                onEnterSelection = onEnterSelection,
                onToggleSelection = onToggleSelection,
                onOpen = onOpen,
                onScroll = onScroll,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (notifications.isEmpty() && emptyState != HomeEmptyState.NONE) {
            val topInsetDp = with(LocalDensity.current) { topInsetPx.toDp() }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInsetDp)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                WindLineArt(
                    color = tokens.primary.copy(alpha = 0.45f),
                    modifier = Modifier.size(width = 180.dp, height = 96.dp)
                )
                Text(
                    text = if (emptyState == HomeEmptyState.NO_RESULTS) "没有找到相关通知" else "风平浪静",
                    style = tokens.heroStyle.copy(
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontFamily = if (tokens.spec.serifDisplay) FontFamily.Serif else FontFamily.SansSerif
                    ),
                    color = tokens.onSurface,
                    modifier = Modifier.padding(top = 18.dp)
                )
                Text(
                    text = if (emptyState == HomeEmptyState.NO_RESULTS) {
                        "换个关键词试试"
                    } else {
                        "还没有记录到通知。开启通知使用权后，新的通知会在这里留下痕迹。"
                    },
                    style = tokens.bodyStyle.copy(textAlign = TextAlign.Center),
                    color = tokens.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .widthIn(max = 280.dp)
                )
                if (emptyState == HomeEmptyState.NO_DATA) {
                    Box(
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(tokens.primaryContainer)
                            .clickable(onClick = onEmptyAction)
                            .padding(horizontal = 22.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = emptyActionLabel,
                            style = tokens.rowTitleStyle,
                            color = tokens.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposeCardStack(
    notifications: List<NotificationLog>,
    backdrop: LayerBackdrop,
    tokens: TingTokens,
    surface: Color,
    primary: Color,
    secondary: Color,
    scrollToTopRequest: Int,
    styleVersion: Int,
    animateNewCards: Boolean,
    topInsetPx: Int,
    topClipDp: Float,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    onEnterSelection: (NotificationLog) -> Unit,
    onToggleSelection: (NotificationLog) -> Unit,
    onOpen: (NotificationLog) -> Unit,
    onScroll: (Int, Float) -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    var scrollOffset by remember { mutableFloatStateOf(0f) }
    val density = context.resources.displayMetrics.density
    val cardHeightPx = (tokens.spec.cardHeightDp * density).toInt().coerceAtLeast(1)
    // 所有样式统一按「卡片高度 + 风格 token 间距」排列：玻璃样式不再为了采样下层卡片
    // 而刻意重叠 20dp（那会让列表看起来比其它样式拥挤）。
    val stepPx = (cardHeightPx + tokens.spec.cardGapDp * density).toInt().coerceAtLeast(1)
    val topClipPx = (topClipDp * density).toInt().coerceAtLeast(0)
    val latestOnScroll by rememberUpdatedState(onScroll)
    // 惯性滑动与回顶动画共用一个 Job：新手势 / 新的回顶请求到来时先取消旧动画
    val scrollAnim = remember { ScrollAnimHolder() }
    val scrollScope = rememberCoroutineScope()
    // 惯性使用与 RecyclerView / LazyColumn 同源的 spline 衰减：
    // 速度越快滑得越远、尾段越自然；旧的固定 420ms tween 在高速滑动时
    // 像被恒定力度拽住，产生明显的阻尼感。
    val flingDecay = rememberSplineBasedDecay<Float>()

    // 新增卡片入场：组合期登记新增项，动画各自跑在独立协程里，
    // 后到的记录只追加自己的动画，不会打断 / 重启先前的动画。
    val entranceAnimator = remember { CardEntranceAnimator() }
    val entranceScope = rememberCoroutineScope()
    val idCache = remember { NotificationIdCache() }
    val ids = idCache.idsOf(notifications)
    entranceAnimator.sync(ids, animateNewCards)
    SideEffect { entranceAnimator.startPending(entranceScope) }

    // 回到顶部：沿用旧 View 版的策略——距离太远（超过 20 条）时先跳过中间卡片，
    // 只保留最后一小段位移动画，既能看到回顶动效又不用等太久。
    LaunchedEffect(scrollToTopRequest) {
        if (scrollOffset <= 0f) return@LaunchedEffect
        scrollAnim.job?.cancel()
        val step = stepPx.toFloat()
        val jumpThreshold = 20
        val start = if (scrollOffset > jumpThreshold * step) jumpThreshold * step else scrollOffset
        scrollOffset = start
        scrollAnim.job = launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            ) { value, _ -> scrollOffset = value }
        }
    }

    // 单一协程 + snapshotFlow：旧写法把 scrollOffset 作为 LaunchedEffect 的 key，
    // 拖动时每帧都会取消/重启协程并回调 View 层（顶栏几何），放大滚动开销。
    LaunchedEffect(notifications.size) {
        snapshotFlow {
            val count = notifications.size
            val front = if (count == 0) 0 else
                (scrollOffset / stepPx).toInt().coerceIn(0, count - 1)
            front to scrollOffset
        }.distinctUntilChanged().collect { (front, offset) -> latestOnScroll(front, offset) }
    }

    val stackModifier = modifier
        .drawWithContent {
            // Kotlin 2.4 起禁止跨接收者隐式调用：clipRect 的 lambda 接收者是 DrawScope，
            // 这里显式保存外层的 ContentDrawScope 再调用 drawContent()
            val contentDrawScope = this
            clipRect(top = topClipPx.toFloat()) { contentDrawScope.drawContent() }
        }
        .pointerInput(notifications.size, scrollToTopRequest) {
            val velocityTracker = VelocityTracker()
            fun maxOffsetNow(): Int = maxScroll(
                notifications.size,
                (size.height - topInsetPx).coerceAtLeast(0),
                stepPx,
                (HFConfig.stackDockReserveDp * density).toInt()
            )
            detectVerticalDragGestures(
                onDragStart = {
                    // 按住即停住惯性 / 回顶动画
                    scrollAnim.job?.cancel()
                    velocityTracker.resetTracking()
                },
                onDragEnd = {
                    val velocity = velocityTracker.calculateVelocity().y
                    val maxOffset = maxOffsetNow()
                    // 手指抬起后按速度做惯性滑动：沿用平台 spline 衰减曲线，
                    // 速度越高惯性越长、越远（不再用固定时长的缓出动画）。
                    if (maxOffset > 0 && kotlin.math.abs(velocity) > 120f) {
                        scrollAnim.job = scrollScope.launch {
                            AnimationState(
                                initialValue = scrollOffset,
                                initialVelocity = -velocity
                            ).animateDecay(flingDecay) {
                                val clamped = value.coerceIn(0f, maxOffset.toFloat())
                                scrollOffset = clamped
                                // 触顶 / 触底后立即终止，避免动画空转
                                if (clamped != value) cancelAnimation()
                            }
                        }
                    }
                },
                onDragCancel = { },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    scrollOffset = (scrollOffset - dragAmount).coerceIn(0f, maxOffsetNow().toFloat())
                }
            )
        }

    val densityScope = LocalDensity.current
    BoxWithConstraints(stackModifier) {
        val heightPx = with(densityScope) { maxHeight.roundToPx() }
        val widthPx = with(densityScope) { maxWidth.roundToPx() }
        val viewportHeight = (heightPx - topInsetPx).coerceAtLeast(0)
        val cardWidth = (maxWidth - HFConfig.cardMarginHorizontalDp.dp * 2).coerceAtLeast(1.dp)
        val placements = stackPlacements(
            itemCount = notifications.size,
            offset = scrollOffset,
            contentTop = topInsetPx,
            viewportHeight = viewportHeight,
            cardHeight = cardHeightPx,
            step = stepPx,
            density = density
        )
        val drawOrder = placements.sortedByDescending { it.position }

        val cardLeftPx = (widthPx - with(densityScope) { cardWidth.roundToPx() }) / 2
        drawOrder.forEach { placement ->
            val log = notifications[placement.position]
            val folded = placement.folded
            // 身后卡片：position 更大 = Z 轴更靠后（先绘制）。
            // 玻璃卡把这些卡片的轮廓画进自己的采样层，形成真实堆叠感。
            val behind = drawOrder.filter { it.position > placement.position }
            val visualScale = placement.scale
            val entrance = entranceAnimator.entry(log.id)
            key(log.id) {
                ComposeNotificationCard(
                    log = log,
                    backdrop = backdrop,
                    behindPlacements = behind,
                    cardLeftPx = cardLeftPx,
                    placementTopPx = placement.top,
                    tokens = tokens,
                    surface = surface,
                    primary = primary,
                    secondary = secondary,
                    styleVersion = styleVersion,
                    folded = folded,
                    selectionMode = selectionMode,
                    selected = log.id in selectedIds,
                    onOpen = { onOpen(log) },
                    onLongPress = { onEnterSelection(log) },
                    onToggleSelection = { onToggleSelection(log) },
                    modifier = Modifier
                        .offset { IntOffset(cardLeftPx, placement.top) }
                        .zIndex((notifications.size - placement.position).toFloat())
                        .graphicsLayer {
                            // 入场进度在绘制阶段读取：graphicsLayer 的快照读取只更新图层，
                            // 不重组也不重新布局。放到布局阶段（offset lambda）读取时，
                            // 动画最后一帧的进度不会触发重新布局，列表会停在半路——
                            // 表现为新卡片卡在顶栏后面、卡片间距异常，直到下次滚动才恢复。
                            if (folded) {
                                // 折叠区随新卡片入场一起「被压下去」：从上一层的位置/缩放
                                // 连续滑入当前层，避免换层瞬间产生间距和层数突变。
                                val foldProgress = entranceAnimator.foldProgress()
                                translationY =
                                    (placement.compressFromTop - placement.top) * (1f - foldProgress)
                                val foldScale = placement.compressFromScale +
                                    (placement.scale - placement.compressFromScale) * foldProgress
                                scaleX = foldScale
                                scaleY = foldScale
                                alpha = 1f
                            } else {
                                translationY = entranceAnimator.pendingOffsetPx(
                                    ids,
                                    placement.position,
                                    stepPx
                                ).toFloat()
                                val entranceScale = entrance?.scale ?: 1f
                                scaleX = visualScale * entranceScale
                                scaleY = visualScale * entranceScale
                                alpha = entrance?.alpha ?: 1f
                            }
                        }
                        .size(cardWidth, 108.dp)
                )
            }
        }
    }
}

private data class CardPlacement(
    val position: Int,
    val top: Int,
    val scale: Float,
    val folded: Boolean,
    /** 折叠层级：0=展开区，1 起为折叠堆叠层深 */
    val depth: Int = 0,
    /** 折叠压缩动画的起点（上一层的位置/缩放）：新卡片入场时从这里滑入当前层 */
    val compressFromTop: Int = top,
    val compressFromScale: Float = scale
)

/** 滚动动画持有者：不触发重组，仅用于手势 / 回顶时取消正在进行的动画 */
private class ScrollAnimHolder {
    var job: Job? = null
}

private fun maxScroll(itemCount: Int, height: Int, step: Int, dockReserve: Int): Int {
    if (itemCount <= 0) return 0
    // 滚动上限按「完整露出在 Dock 上方」的卡片数计算（不含 stackPlacements 里
    // 允许压到 Dock 后面的那一张），否则滑到底部时最后一条通知会被 Dock 挡住。
    val expanded = ((height - dockReserve).coerceAtLeast(0) / step)
        .coerceAtLeast(1).coerceAtMost(itemCount)
    return (itemCount - expanded).coerceAtLeast(0) * step
}

/**
 * 堆叠布局（坐标系为整个 Compose 面板）：
 *  - [contentTop] 是固定列表起点（展开态顶栏底部 + 呼吸间距），滚动时不再变化；
 *  - 卡片从 [contentTop] 上方滑出时由 drawWithContent 的 [HFConfig.topClipDp] 裁剪线截断，
 *    不会被“顶栏变矮”带着整体上移。
 */
private fun stackPlacements(
    itemCount: Int,
    offset: Float,
    contentTop: Int,
    viewportHeight: Int,
    cardHeight: Int,
    step: Int,
    density: Float
): List<CardPlacement> {
    if (itemCount <= 0 || viewportHeight <= 0) return emptyList()
    // 只给 Dock 预留空间（不再预留 1.1 张卡高的折叠区）：展开卡片一直接续到 Dock 上沿，
    // 折叠堆叠的 peek 条带落在 Dock 顶部附近，下半截被浮层 Dock 盖住（Z 轴遮挡）。
    // 旧算法会在屏幕约 70% 处就开始折叠，Dock 上方留出一大段空白。
    val dockReserve = (HFConfig.stackDockReserveDp * density).toInt().coerceAtLeast(0)
    val upperHeight = (viewportHeight - dockReserve).coerceAtLeast(0)
    val expandedCount = min(itemCount, upperHeight / step).coerceAtLeast(1)
    // Align the front of the stack directly below the expanded top bar. The old
    // bottom-anchored calculation left a large empty band above the first card.
    val expandedTop = contentTop
    val unit = (offset / step).toInt().coerceIn(0, itemCount - 1)
    val fraction = (offset % step) / step
    val expandedEnd = min(unit + expandedCount, itemCount)
    val lastExpandedTop = expandedTop + (expandedCount - 1) * step
    val topClipPx = (HFConfig.topClipDp * density).toInt()
    val viewportBottom = contentTop + viewportHeight
    val output = mutableListOf<CardPlacement>()
    for (position in unit - 1 downTo 0) {
        val top = (expandedTop - ((unit - position) + fraction) * step).toInt()
        if (top + cardHeight <= topClipPx) break
        output += CardPlacement(position, top, 1f, folded = false)
    }
    for (position in unit until expandedEnd) {
        val top = expandedTop + (position - unit) * step - (fraction * step).toInt()
        if (top < viewportBottom && top + cardHeight > topClipPx) {
            output += CardPlacement(position, top, 1f, folded = false)
        }
    }
    val peek = (HFConfig.stackPeekDp * density).toInt().coerceAtLeast(1)
    val visibleLayers = HFConfig.stackVisibleLayerCount.coerceAtLeast(1)
    val stackEnd = min(itemCount, expandedEnd + visibleLayers + 1)
    for (position in expandedEnd until stackEnd) {
        val depth = position - expandedEnd + 1
        val reveal = (peek / (1 shl (depth - 1).coerceIn(0, 20))).coerceAtLeast(1)
        val visibleDepth = min(depth, visibleLayers)
        var stackOffset = 0
        for (layer in 1..visibleDepth) {
            stackOffset += (peek / (1 shl (layer - 1).coerceIn(0, 20))).coerceAtLeast(1)
        }
        val top = if (depth <= visibleLayers) lastExpandedTop + stackOffset - (fraction * reveal).toInt()
        else lastExpandedTop + stackOffset
        if (top < viewportBottom && top + cardHeight > 0) {
            val scale = (1f - (depth - fraction) * HFConfig.stackScaleStep).coerceAtLeast(HFConfig.stackMinScale)
            // 压缩动画起点 = 上一层的位置与缩放：depth=1 时是展开区最后一格，
            // depth>=2 时是上一层的 peek 位置。新卡片入场时按入场进度从这里滑入当前层，
            // 让折叠区像被上面的卡片逐渐压下去，而不是瞬间换层。
            val prevReveal = if (depth >= 2) {
                (peek / (1 shl (depth - 2).coerceIn(0, 20))).coerceAtLeast(1)
            } else {
                reveal
            }
            val prevTop = if (depth == 1) {
                lastExpandedTop
            } else {
                lastExpandedTop + (stackOffset - reveal) - (fraction * prevReveal).toInt()
            }
            val prevScale = (1f - (depth - 1 - fraction) * HFConfig.stackScaleStep)
                .coerceAtLeast(HFConfig.stackMinScale)
            output += CardPlacement(
                position = position,
                top = top,
                scale = scale,
                folded = true,
                depth = depth,
                compressFromTop = prevTop,
                compressFromScale = prevScale
            )
        }
    }
    return output
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComposeNotificationCard(
    log: NotificationLog,
    backdrop: LayerBackdrop,
    /** 当前卡片身后（Z 轴更靠后）的卡片位置，用于玻璃采样堆叠层次 */
    behindPlacements: List<CardPlacement>,
    cardLeftPx: Int,
    placementTopPx: Int,
    tokens: TingTokens,
    surface: Color,
    primary: Color,
    secondary: Color,
    styleVersion: Int,
    folded: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggleSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val style = remember(styleVersion) { TingConfig.cardStyleType(context) }
    val dark = remember(styleVersion) {
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    val shape = RoundedCornerShape(tokens.spec.cardCornerDp.dp)
    val preset = remember(styleVersion) { CardStyleEngine.findPreset(TingConfig.cardGradientId(context)) }
    val presetColors = remember(styleVersion) { preset.colors.map { Color(it) } }
    val liquid = style == CardStyleEngine.TYPE_LIQUID
    // 毛玻璃：blur + 75% 表面，保证正文可读；
    // 液态玻璃：内衬沿用默认 alpha（45%），模糊半径由设置页「卡片模糊半径」滑块控制，
    // 保留足够的背景透出与折射，突出玻璃质感。
    val glassSurface = if (dark) Color(0xC021262D) else Color(0xC0F7FAFD)
    val foldedGlassSurface = if (dark) Color(0xFF23272C) else Color(0xFFF2F5F9)
    val liquidSurface = (if (dark) Color(0xFF222A33) else Color(0xFFFFFFFF))
        .copy(alpha = TingGlassOpacity.card())
    val foldedLiquidSurface = if (dark) Color(0xFF252B33) else Color(0xFFF4F7FB)
    val expandedSurface = if (liquid) liquidSurface else glassSurface
    val foldedSurface = if (liquid) foldedLiquidSurface else foldedGlassSurface
    val glassAmount by animateFloatAsState(
        targetValue = if (folded) 0f else 1f,
        animationSpec = tween(durationMillis = 240),
        label = "glassAmount"
    )
    // 每张卡自己的采样源：背景层（按卡片当前位置平移）+ 身后卡片轮廓。
    // 这里用 layerBackdrop 每帧录制，而不是 CanvasBackdrop：后者的平移是
    // 录制期固化的绘制指令，卡片滚动后绘制节点命中缓存，仍会截取旧位置的
    // 壁纸，表现为玻璃内容不随滚动变化。layerBackdrop 的内容每帧重录，
    // 坐标在绘制阶段读取最新值，采样因此实时跟随卡片位置。
    val cardSource = rememberLayerBackdrop()
    val latestCardLeft = rememberUpdatedState(cardLeftPx)
    val latestPlacementTop = rememberUpdatedState(placementTopPx)
    val latestBehind = rememberUpdatedState(behindPlacements)
    val latestFoldedSurface = rememberUpdatedState(foldedSurface)
    val latestExpandedSurface = rememberUpdatedState(expandedSurface)
    // RenderEffect（Backdrop 实时模糊/折射）门槛：API 31 以下用半透明渐变近似玻璃质感，
    // 与旧 View 卡片的回退配色保持一致，保证同一套 Compose UI 全版本可用。
    val glassSupported = Build.VERSION.SDK_INT >= 31
    val glassFallbackColors = if (liquid) {
        if (dark) {
            listOf(Color(0x5A262C34), Color(0x4821262C), Color(0x3620252B))
        } else {
            listOf(Color(0x66FFFFFF), Color(0x52FDFEFF), Color(0x3DF2F7FC))
        }
    } else {
        if (dark) {
            listOf(Color(0xB8262A2F), Color(0xB821252A), Color(0xB81B1F24))
        } else {
            listOf(Color(0xB8FFFFFF), Color(0xB8F7FAFD), Color(0xB8EDF3F8))
        }
    }
    val cardModifier = when (style) {
        CardStyleEngine.TYPE_GLASS, CardStyleEngine.TYPE_LIQUID -> {
            if (!glassSupported) {
                Modifier.background(Brush.linearGradient(glassFallbackColors), shape)
            } else {
                val surfaceColor = lerp(foldedSurface, expandedSurface, glassAmount)
                // 折叠 peek 也使用玻璃材质；保留一定不透明度，保证细条仍可读
                val tintColor = if (folded && glassAmount <= 0.5f) {
                    foldedSurface.copy(alpha = 0.64f)
                } else {
                    surfaceColor
                }
                Modifier.tingLiquidGlass(
                    backdrop = cardSource,
                    shape = shape,
                    isDark = dark,
                    tint = tintColor,
                    // 模糊半径跟随设置页滑块；其余玻璃参数见 TingLiquidGlass.kt
                    // （调参文档：https://github.com/Kyant0/AndroidLiquidGlass）
                    blurRadius = TingGlassBlur.card().dp,
                    // 液态玻璃卡片：更宽的折射带 + 更强位移 + 纵深 + 色散
                    refractionHeight = if (liquid) {
                        TingLiquidGlassStyle.cardRefractionHeight
                    } else {
                        TingLiquidGlassStyle.refractionHeight
                    },
                    refractionAmount = if (liquid) {
                        TingLiquidGlassStyle.cardRefractionAmount
                    } else {
                        TingLiquidGlassStyle.refractionAmount
                    },
                    enableVibrancy = liquid,
                    enableLens = liquid && !folded,
                    lensDepthEffect = liquid,
                    lensDispersion = liquid
                )
            }
        }
        CardStyleEngine.TYPE_GRADIENT -> Modifier.background(Brush.linearGradient(presetColors), shape)
        else -> Modifier.background(
            Brush.linearGradient(listOf(surface, primary, secondary)), shape
        )
    }
    val foreground = when (style) {
        CardStyleEngine.TYPE_GLASS, CardStyleEngine.TYPE_LIQUID, CardStyleEngine.TYPE_DYNAMIC ->
            tokens.onSurface
        else -> Color.White
    }
    val icon = remember(log.packageName) { loadIcon(context, log.packageName) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(120),
        label = "cardPress"
    )
    // 多选模式下卡片内容收窄，给右侧复选框留出空间（带过渡动画）
    val showSelection = selectionMode && !folded
    val selectionInset by animateDpAsState(
        targetValue = if (showSelection) 40.dp else 0.dp,
        animationSpec = tween(durationMillis = 220),
        label = "selectionInset"
    )
    val checkboxAlpha by animateFloatAsState(
        targetValue = if (showSelection) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "checkboxAlpha"
    )

    Box(
        modifier
            .clip(shape)
    ) {
        // 玻璃采样源（位于最底层，绘制在玻璃之前）：
        // 背景按卡片当前位置截取，再叠加身后卡片轮廓，形成堆叠层次。
        // 滚动时每帧重录，玻璃读到的始终是卡片当前所在位置的壁纸。
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(cardSource)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val left = latestCardLeft.value
                val top = latestPlacementTop.value
                withTransform({
                    translate(-left.toFloat(), -top.toFloat())
                }) {
                    drawLayer(backdrop.graphicsLayer)
                }
                val cornerPx = tokens.spec.cardCornerDp.dp.toPx()
                latestBehind.value.forEach { behind ->
                    val relTop = (behind.top - top).toFloat()
                    val behindColor =
                        if (behind.folded) latestFoldedSurface.value else latestExpandedSurface.value
                    withTransform({
                        scale(
                            behind.scale,
                            behind.scale,
                            pivot = Offset(size.width / 2f, relTop + size.height / 2f)
                        )
                    }) {
                        drawRoundRect(
                            // 轮廓只提供「后面有一张卡」的层次，不把前卡压成不透明
                            color = behindColor.copy(alpha = 0.45f),
                            topLeft = Offset(0f, relTop),
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                        )
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .then(cardModifier)
                .then(
                    when {
                        // 玻璃类样式的高光边框已由 tingLiquidGlass 绘制
                        style == CardStyleEngine.TYPE_GLASS ||
                                style == CardStyleEngine.TYPE_LIQUID ->
                            if (glassSupported) {
                                Modifier
                            } else {
                                // 低版本玻璃回退：补一条白色亮边勾勒玻璃边缘
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), shape)
                            }

                        else -> Modifier.border(1.dp, tokens.outlineVariant.copy(alpha = 0.35f), shape)
                    }
                )
                .then(
                    // 选中态描边
                    if (selected) {
                        Modifier.border(2.dp, tokens.primary.copy(alpha = 0.9f), shape)
                    } else {
                        Modifier
                    }
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onLongClick = {
                        if (selectionMode) onToggleSelection() else onLongPress()
                    },
                    onClick = {
                        if (selectionMode) onToggleSelection() else onOpen()
                    }
                )
                .padding(start = 14.dp, end = 14.dp + selectionInset, top = 12.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (icon != null) {
                    androidx.compose.foundation.Image(
                        bitmap = icon,
                        contentDescription = log.appName,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = log.appName.trim().take(1).ifBlank { "通" },
                            color = tokens.onPrimaryContainer,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = log.appName.trim().ifBlank { "通知" },
                            style = tokens.metaStyle,
                            color = foreground.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRelativeTime(log.time),
                            style = tokens.metaStyle,
                            color = foreground.copy(alpha = 0.52f),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Text(
                        text = log.title,
                        style = tokens.rowTitleStyle,
                        color = foreground,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = log.content,
                        style = tokens.cardBodyStyle,
                        color = foreground.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        // 多选复选框：从右侧淡入并轻微放大，与内容收窄动画同步
        if (checkboxAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .graphicsLayer {
                        alpha = checkboxAlpha
                        val s = 0.72f + 0.28f * checkboxAlpha
                        scaleX = s
                        scaleY = s
                    }
            ) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = tokens.primary,
                        checkmarkColor = tokens.onPrimary,
                        uncheckedColor = tokens.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                )
            }
        }
    }
}

/** 通知 id 缓存：列表引用未变时复用，避免滚动重组时每帧重复分配。 */
private class NotificationIdCache {
    private var source: List<NotificationLog>? = null
    private var ids: List<Long> = emptyList()

    fun idsOf(notifications: List<NotificationLog>): List<Long> {
        if (source !== notifications) {
            source = notifications
            ids = notifications.map { it.id }
        }
        return ids
    }
}

private fun loadIcon(context: android.content.Context, packageName: String): androidx.compose.ui.graphics.ImageBitmap? =
    runCatching {
        val drawable: Drawable = context.packageManager.getApplicationIcon(packageName)
        val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()

private fun formatRelativeTime(timestamp: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val yesterday = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    return when {
        sameDay -> time
        yesterday -> "昨天 $time"
        else -> SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}
