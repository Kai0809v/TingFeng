package com.dreamct.tingfeng.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.TingView
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/** Dock 外壳尺寸（与普通 Dock 完全一致：212dp 内容 + 左右 8dp 内边距）。 */
private const val DOCK_WIDTH_DP = 228f
private const val DOCK_HEIGHT_DP = 70f

/** 图标 item：宽度 68dp、步进 72dp，内容区从 8dp 内边距开始，中心依次为 42/114/186。 */
private const val ITEM_CENTER_STEP_DP = 72f
private const val FIRST_ITEM_CENTER_DP = 42f

/** 图标内容区的水平内边距：胶囊画在该内边距层内，定位时需扣除。 */
private const val DOCK_PAD_H_DP = 8f

/** 静止选中胶囊尺寸（与原选中背景一致）。 */
private const val CAPSULE_WIDTH_DP = 68f
private const val CAPSULE_HEIGHT_DP = 58f

/** Dock 放大程度：长按选择时明显，点击切页时更克制。 */
private const val DRAG_GROW = 0.7f
private const val CLICK_GROW = 0.25f

/** Dock 高度缩放系数（与 Dock graphicsLayer 的 scaleY 保持一致）。 */
private const val DOCK_GROW_SCALE_Y = 0.05f

/**
 * 长按选择玻璃板：上下边框各比（放大后的）导航栏高 1dp，
 * 宽度按原「胶囊 + 3dp」的比例等比放大。
 */
private const val DRAG_SLAB_HEIGHT_DP =
    DOCK_HEIGHT_DP * (1f + DOCK_GROW_SCALE_Y * DRAG_GROW) + 2f
private const val DRAG_SLAB_WIDTH_DP =
    DRAG_SLAB_HEIGHT_DP * (CAPSULE_WIDTH_DP + 3f) / (CAPSULE_HEIGHT_DP + 3f)

/** 点击切页玻璃板：与长按板同比例（71:61）、更小，高度对齐导航栏。 */
private const val CLICK_SLAB_HEIGHT_DP = DOCK_HEIGHT_DP
private const val CLICK_SLAB_WIDTH_DP =
    CLICK_SLAB_HEIGHT_DP * (CAPSULE_WIDTH_DP + 3f) / (CAPSULE_HEIGHT_DP + 3f)

/** 采样层尺寸：向 Dock 四周扩展，玻璃板越出 Dock 时仍能采到页面内容。 */
private const val SAMPLE_WIDTH_DP = 320f
private const val SAMPLE_HEIGHT_DP = 104f

private val DockShape = RoundedCornerShape(34.dp)
private val ItemShape = RoundedCornerShape(26.dp)

/** 玻璃板：比例圆角即胶囊形，宽高变化时保持两端半圆。 */
private val SlabShape = RoundedCornerShape(percent = 50)

private fun itemCenterDp(index: Int): Float =
    FIRST_ITEM_CENTER_DP + ITEM_CENTER_STEP_DP * index

/**
 * 液态玻璃导航栏（API 31+）。
 *
 * 结构：
 * ```
 * Box(228×72)
 *  ├─ Box(320×104, layerBackdrop)     // 采样层：Dock 玻璃 + 图标 + 选中胶囊
 *  │   └─ Dock 玻璃（可缩放/随板偏移）
 *  ├─ 手势层（点击切页 / 长按或拖动进入滑动选择）
 *  └─ 玻璃板（采样「页面 + Dock」合成源，绘制在最上层）
 * ```
 *
 * 交互：
 *  - 选中页变化：原胶囊放大成玻璃板 → 平移 → 到达后恢复为选中胶囊；
 *    玻璃板为单图标宽、与导航栏等高，Dock 仅轻微放大且不随板平移。
 *  - 长按 / 拖动：胶囊变为「选中胶囊外扩 3dp」的可拖动玻璃板，进入图标范围
 *    即显示选中态，松手后再切换页面；板随速度做「宽扁 / 窄高」形变，
 *    Dock 放大幅度更大并随之轻微偏移。
 */
@Composable
internal fun LiquidDock(
    selectedDestination: Int,
    onSelect: (Int) -> Unit,
    glassBackdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dark = remember { TingView.isDark(context) }
    val surface = remember { Color(TingView.surface(context)) }
    val onSurface = remember { Color(TingView.onSurface(context)) }

    val selectedIndex = dockDestinations.indexOfFirst { it.position == selectedDestination }
        .coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    // Dock 内容采样层：玻璃板据此拿到含图标与 Dock 玻璃的实时画面
    val dockLayer = rememberLayerBackdrop()
    // 玻璃板采样源 = 页面 + Dock 内容（超出 Dock 的部分显示页面）
    val slabBackdrop = rememberCombinedBackdrop(glassBackdrop, dockLayer)

    // ---- 动画状态 ----------------------------------------------------------
    var initialized by remember { mutableStateOf(false) }
    /** 拖动开始时自增，用于取消进行中的切页动画 */
    var animationEpoch by remember { mutableIntStateOf(0) }
    /** 当前落定的页（胶囊所在位置），切页动画到达后才更新 */
    var activeIndex by remember { mutableIntStateOf(selectedIndex) }
    /** 切页动画的目标图标（提前高亮） */
    var pendingMask by remember { mutableIntStateOf(0) }
    /** 玻璃板覆盖到的图标 */
    var dragMask by remember { mutableIntStateOf(0) }
    var dragActive by remember { mutableStateOf(false) }
    var platePresent by remember { mutableStateOf(false) }

    /** 玻璃板中心（Dock 内容坐标，dp） */
    val slabX = remember { Animatable(itemCenterDp(selectedIndex)) }
    /** 玻璃板透明度：0 = 收纳为胶囊 */
    val plate = remember { Animatable(0f) }
    /** 胶囊 → 玻璃板的放大进度 */
    val morph = remember { Animatable(0f) }
    /** 静止选中胶囊透明度（与玻璃板交叉淡入淡出） */
    val capsule = remember { Animatable(1f) }
    /** 切页时 Dock 的轻微放大 */
    val grow = remember { Animatable(0f) }
    /** 玻璃板基准尺寸：长按与点击两套目标之间平滑切换（拖动过程中保持恒定） */
    val slabBaseWidth = remember { Animatable(DRAG_SLAB_WIDTH_DP) }
    val slabBaseHeight = remember { Animatable(DRAG_SLAB_HEIGHT_DP) }
    /** 仅长按时 Dock 跟随玻璃板的轻微平移；点击切页保持不动 */
    val dockFollow = remember { Animatable(0f) }

    var dragTargetX by remember { mutableFloatStateOf(itemCenterDp(selectedIndex)) }
    /** Dock 偏移基准：玻璃板离开基准点多少，Dock 就同向轻移 */
    var shiftBaseDp by remember { mutableFloatStateOf(itemCenterDp(selectedIndex)) }

    fun slabDrawnWidthDp(): Float =
        CAPSULE_WIDTH_DP + (slabBaseWidth.value - CAPSULE_WIDTH_DP) * morph.value
    fun slabDrawnHeightDp(): Float =
        CAPSULE_HEIGHT_DP + (slabBaseHeight.value - CAPSULE_HEIGHT_DP) * morph.value

    fun nearestIndex(centerDp: Float): Int =
        ((centerDp - FIRST_ITEM_CENTER_DP) / ITEM_CENTER_STEP_DP)
            .roundToInt()
            .coerceIn(0, dockDestinations.lastIndex)

    fun maskFor(centerDp: Float, widthDp: Float): Int {
        val half = widthDp / 2f - 4f
        var mask = 0
        dockDestinations.indices.forEach { index ->
            if (abs(itemCenterDp(index) - centerDp) <= half) {
                mask = mask or (1 shl index)
            }
        }
        return mask
    }

    fun startDrag(xPx: Float) {
        val xDp = with(density) { xPx.toDp().value }
        dragActive = true
        // 打断进行中的切页动画，由拖动接管玻璃板
        animationEpoch++
        pendingMask = 0
        dragTargetX = xDp.coerceIn(
            FIRST_ITEM_CENTER_DP,
            itemCenterDp(dockDestinations.lastIndex)
        )
        dragMask = maskFor(dragTargetX, DRAG_SLAB_WIDTH_DP)
        shiftBaseDp = slabX.value
        platePresent = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { plate.animateTo(1f, tween(durationMillis = 100)) }
        scope.launch { morph.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 560f)) }
        scope.launch { capsule.animateTo(0f, tween(durationMillis = 90)) }
        scope.launch { grow.animateTo(DRAG_GROW, spring(dampingRatio = 0.7f, stiffness = 700f)) }
        // 玻璃板切到「选中胶囊 + 3dp」，Dock 开始跟随玻璃板位移
        scope.launch { slabBaseWidth.animateTo(DRAG_SLAB_WIDTH_DP, tween(90)) }
        scope.launch { slabBaseHeight.animateTo(DRAG_SLAB_HEIGHT_DP, tween(90)) }
        scope.launch { dockFollow.animateTo(1f, tween(120)) }
        // 入场时从原胶囊平滑滑到手指位置（之后由拖动直接 snapTo 跟手）
        scope.launch { slabX.animateTo(dragTargetX, tween(durationMillis = 120)) }
    }

    /**
     * 拖动跟手：玻璃板位置直接跟随手指（snapTo）。
     * 速度→形变（宽扁/窄高）会逐帧改变玻璃板尺寸，触发重测量与玻璃层重建，
     * 真机上造成明显卡顿，已降级为恒定尺寸。
     */
    fun updateDrag(xPx: Float) {
        val xDp = with(density) { xPx.toDp().value }
        dragTargetX = xDp.coerceIn(
            FIRST_ITEM_CENTER_DP,
            itemCenterDp(dockDestinations.lastIndex)
        )
        val mask = maskFor(dragTargetX, DRAG_SLAB_WIDTH_DP)
        if (mask != dragMask) {
            dragMask = mask
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun finishDrag() {
        if (!dragActive) return
        dragActive = false
        val targetIndex = nearestIndex(dragTargetX)
        val targetDp = itemCenterDp(targetIndex)
        dragMask = 0
        // 吸附途中目标图标提前高亮
        pendingMask = 1 shl targetIndex
        // 松手立即切页，不再等吸附 / 收拢动画结束
        activeIndex = targetIndex
        val position = dockDestinations[targetIndex].position
        if (position != currentSelectedIndex) {
            currentOnSelect(position)
        }
        scope.launch {
            // 松手后 Dock 不再跟随玻璃板，并恢复原尺寸
            launch { dockFollow.animateTo(0f, tween(durationMillis = 140)) }
            launch { grow.animateTo(0f, tween(durationMillis = 120)) }
            // 吸附到最近的图标（独立协程：即使被打断也不影响后续收拢，避免卡在板状态）
            launch {
                slabX.animateTo(
                    targetValue = targetDp,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 1300f)
                )
            }
            delay(130)
            // 期间若又开始了新的拖动，收拢交给新的拖动流程
            if (!dragActive) {
                pendingMask = 0
                // 玻璃板快速收拢为选中胶囊
                coroutineScope {
                    launch { capsule.animateTo(1f, tween(durationMillis = 110)) }
                    launch { morph.animateTo(0f, tween(durationMillis = 110)) }
                    launch { plate.animateTo(0f, tween(durationMillis = 110)) }
                }
                if (!dragActive) platePresent = false
            }
        }
    }

    // ---- 选中页变化：胶囊放大为玻璃板 → 平移 → 落回胶囊 ----------------------
    LaunchedEffect(selectedIndex, animationEpoch) {
        val target = itemCenterDp(selectedIndex)
        if (!initialized) {
            initialized = true
            activeIndex = selectedIndex
            slabX.snapTo(target)
            shiftBaseDp = target
            return@LaunchedEffect
        }
        if (dragActive || selectedIndex == activeIndex) return@LaunchedEffect

        shiftBaseDp = slabX.value
        pendingMask = 1 shl selectedIndex
        platePresent = true
        // 胶囊放大成玻璃板与玻璃板平移同时进行，避免动画拖沓
        coroutineScope {
            // 板与深色胶囊交叉淡入淡出：两端都有过渡帧，不会出现硬切
            launch { plate.animateTo(1f, tween(durationMillis = 90)) }
            launch { capsule.animateTo(0f, tween(durationMillis = 90)) }
            launch { morph.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 720f)) }
            // 点击切页：玻璃板为长按板的同比例缩小版，Dock 放大比长按时更小
            launch { grow.animateTo(CLICK_GROW, tween(durationMillis = 120)) }
            launch { slabBaseWidth.animateTo(CLICK_SLAB_WIDTH_DP, tween(90)) }
            launch { slabBaseHeight.animateTo(CLICK_SLAB_HEIGHT_DP, tween(90)) }
            launch {
                slabX.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
        }
        // 停止运动后 Dock 恢复原尺寸
        grow.animateTo(0f, tween(durationMillis = 110))
        activeIndex = selectedIndex
        pendingMask = 0
        // 玻璃板更快地衔接为新的选中胶囊（与板淡出并行交叉过渡）
        coroutineScope {
            launch { capsule.animateTo(1f, tween(durationMillis = 110)) }
            launch { morph.animateTo(0f, tween(durationMillis = 100)) }
            launch { plate.animateTo(0f, tween(durationMillis = 100)) }
        }
        platePresent = false
    }

    // ---- 拖动跟随：玻璃板位置直接贴住手指，避免弹簧延迟与逐帧尺寸变化 ----------
    LaunchedEffect(dragActive) {
        if (!dragActive) return@LaunchedEffect
        // 跳过初始值，入场滑动交给 startDrag 的短动画；后续每次移动直接吸附
        snapshotFlow { dragTargetX }.drop(1).collect { target ->
            // 松手瞬间可能还有一次挂起的移动事件，忽略它，避免打断吸附动画
            if (dragActive) slabX.snapTo(target)
        }
    }

    val highlightMask = dragMask or (1 shl activeIndex) or pendingMask

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.requiredSize(DOCK_WIDTH_DP.dp, DOCK_HEIGHT_DP.dp)) {
            // 采样层：比 Dock 大一圈，玻璃板越界时也能采到页面内容
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredSize(SAMPLE_WIDTH_DP.dp, SAMPLE_HEIGHT_DP.dp)
                    .then(if (platePresent) Modifier.layerBackdrop(dockLayer) else Modifier)
            ) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .requiredSize(DOCK_WIDTH_DP.dp, DOCK_HEIGHT_DP.dp)
                        .graphicsLayer {
                            // 切页/长按时放大；仅长按期间随玻璃板位置轻微平移
                            val g = grow.value
                            scaleX = 1f + 0.035f * g
                            scaleY = 1f + DOCK_GROW_SCALE_Y * g
                            val follow = plate.value * dockFollow.value
                            if (follow > 0f) {
                                val shift = ((slabX.value - shiftBaseDp) * 0.06f * follow)
                                    .coerceIn(-6f, 6f)
                                translationX = shift.dp.toPx()
                            }
                        }
                        .clip(DockShape)
                        // 玻璃参数集中在 TingLiquidGlass.kt，调参文档：
                        // https://github.com/Kyant0/AndroidLiquidGlass（可运行 demo 实时对比）
                        .tingLiquidGlass(
                            backdrop = glassBackdrop,
                            shape = DockShape,
                            isDark = dark,
                            tint = surface.copy(alpha = TingGlassOpacity.chrome(dark)),
                            // 比顶栏更轻的模糊，导航栏不再发糊；随外壳模糊半径等比缩放
                            blurRadius = TingGlassBlur.dock().dp
                        )
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        // 静止选中胶囊：更高模糊 + 更深的底色
                        // 完全透明时（长按拖动期间）直接不参与绘制，省掉一层玻璃效果
                        if (capsule.value > 0.001f) {
                            Box(
                                Modifier
                                    .graphicsLayer {
                                        // 内容区有 8dp 内边距，itemCenterDp 是 Dock 坐标，需一并扣除
                                        translationX =
                                            (itemCenterDp(activeIndex) - DOCK_PAD_H_DP).dp.toPx() -
                                                    CAPSULE_WIDTH_DP.dp.toPx() / 2f
                                        alpha = capsule.value
                                    }
                                    .requiredSize(CAPSULE_WIDTH_DP.dp, CAPSULE_HEIGHT_DP.dp)
                                    .clip(ItemShape)
                                    .tingLiquidGlass(
                                        backdrop = glassBackdrop,
                                        shape = ItemShape,
                                        isDark = dark,
                                        tint = Color.Black.copy(
                                            alpha = if (dark) 0.34f else 0.16f
                                        ),
                                        blurRadius = TingGlassBlur.capsule().dp,
                                        refractionHeight = 12.dp,
                                        refractionAmount = 18.dp
                                    )
                            )
                        }
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dockDestinations.forEachIndexed { index, destination ->
                                DockItem(
                                    destination = destination,
                                    selected = highlightMask and (1 shl index) != 0,
                                    onColor = onSurface,
                                    instrument = false,
                                    // 点击与长按由下方手势层统一处理；
                                    // clickable=false 时 DockItem 只保留无障碍点击动作
                                    clickable = false,
                                    onClick = {
                                        if (destination.position != currentSelectedIndex) {
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove
                                            )
                                            currentOnSelect(destination.position)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 手势层：覆盖 Dock，点击切页 / 长按或拖动进入滑动选择
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x

                            // 拖动超过触摸阈值、或按住超过长按时长，都进入滑动选择
                            val slop = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                    change.consume()
                                }
                            }
                            val stillDown = currentEvent.changes.any {
                                it.id == down.id && it.pressed
                            }

                            if (slop == null && !stillDown) {
                                // 普通点击：切到最近图标对应的页面
                                val index = nearestIndex(
                                    with(density) { startX.toDp().value }
                                )
                                if (index != activeIndex) {
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                    currentOnSelect(
                                        dockDestinations[index].position
                                    )
                                }
                                return@awaitEachGesture
                            }

                            startDrag(startX)
                            drag(down.id) { change ->
                                change.consume()
                                updateDrag(change.position.x)
                            }
                            finishDrag()
                        }
                    }
            )

            // 玻璃板：绘制在 Dock 之上，采样「页面 + Dock」合成画面
            if (platePresent) {
                LiquidSlab(
                    backdrop = slabBackdrop,
                    isDark = dark,
                    centerXDp = { slabX.value },
                    widthDp = { slabDrawnWidthDp() },
                    heightDp = { slabDrawnHeightDp() },
                    alpha = { plate.value }
                )
            }
        }
    }
}

/**
 * 运动中的玻璃板。
 *
 * 宽高在测量阶段读取并按真实尺寸绘制：位置/尺寸/透明度都在布局与绘制阶段取值，
 * 拖动时不触发重组。采样层为「页面 + Dock」合成 Backdrop，玻璃板与 Dock 内容
 * 保持 1:1 对齐（不做整体缩放），因此透过玻璃看到的图标位置与常态一致。
 */
@Composable
private fun LiquidSlab(
    backdrop: Backdrop,
    isDark: Boolean,
    centerXDp: () -> Float,
    widthDp: () -> Float,
    heightDp: () -> Float,
    alpha: () -> Float
) {
    // 与 Dock 等大的居中容器：板比 Dock 高时也不会偏心，中心恒为容器中心
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .offset {
                    // 水平按玻璃板中心定位；垂直偏移固定为 0，由外层容器居中
                    IntOffset(
                        (centerXDp().dp.toPx() - DOCK_WIDTH_DP.dp.toPx() / 2f).roundToInt(),
                        0
                    )
                }
                .layout { measurable, constraints ->
                    // 尺寸在测量阶段读取：玻璃板按真实尺寸绘制（不再缩放）
                    // 采样到的 Dock 内容与真实内容一一对齐，图标不会因缩放而偏移
                    val w = widthDp().dp.roundToPx().coerceAtLeast(1)
                    val h = heightDp().dp.roundToPx().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(0, 0) }
                }
                .graphicsLayer { this.alpha = alpha() }
                .clip(SlabShape)
                .tingLiquidGlass(
                    backdrop = backdrop,
                    shape = SlabShape,
                    isDark = isDark,
                    tint = Color.White.copy(alpha = if (isDark) 0.05f else 0.08f),
                    // 板中心保持通透（不额外模糊），只在边缘折射/色散，形成「透明玻璃板」
                    blurRadius = 0.dp,
                    // 板变小后按比例收窄折射带，避免图标被边缘透镜拉变形
                    refractionHeight = 10.dp,
                    refractionAmount = 16.dp,
                    enableVibrancy = false,
                    lensDepthEffect = true,
                    lensDispersion = true
                )
        )
    }
}
