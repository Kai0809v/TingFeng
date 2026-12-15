package com.dreamct.tingfeng.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import com.dreamct.tingfeng.ui.components.tingLiquidGlass
import com.dreamct.tingfeng.ui.design.TingView
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Dock 外壳尺寸（与普通 Dock 完全一致：212dp 内容 + 左右 8dp 内边距）。 */
private const val DOCK_WIDTH_DP = 228f
private const val DOCK_HEIGHT_DP = 70f

/** 图标 item：宽度 68dp、步进 72dp，内容区从 8dp 内边距开始。 */
private const val ITEM_STEP_DP = 72f
private const val FIRST_ITEM_CENTER_DP = 42f

/** 图标内容区的水平内边距：拇指也画在这一层内，位移以内容区左边缘为原点。 */
private const val DOCK_PAD_H_DP = 8f

/** 拇指（选中指示器）静止尺寸。 */
private const val THUMB_WIDTH_DP = 68f
private const val THUMB_HEIGHT_DP = 58f

/** 按住时整条 Dock 放大比例：横向略小于纵向，保持扁椭圆观感。 */
private const val BAR_GROW_X = 0.030f
private const val BAR_GROW_Y = 0.045f

/** 按住时拇指鼓起比例。 */
private const val THUMB_GROW_X = 0.085f
private const val THUMB_GROW_Y = 0.120f

/** 拖动速度 → 形变：正值（向右）宽扁，负值（向左）窄高。 */
private const val SQUASH_X = 0.60f
private const val SQUASH_Y = 0.90f

/** 形变上限：横向受相邻图标间距（4dp）限制，只能很小。 */
private const val SQUASH_LIMIT_X = 0.06f
private const val SQUASH_LIMIT_Y = 0.15f

/** 整条 Dock 的跟手横移上限。 */
private const val PANEL_NUDGE_DP = 4f

private val DockShape = RoundedCornerShape(34.dp)
private val ItemShape = RoundedCornerShape(26.dp)

/**
 * 液态玻璃导航栏（API 31+）。
 *
 * 单元素实现：一块「拇指」玻璃同时充当选中指示器与按下时的透镜。
 *
 * ```
 * Box(228×70) ── graphicsLayer：整条跟手横移（≤4dp）
 *  └─ 玻璃 Dock（press 时整体放大）
 *      └─ 内容区（左右 8dp / 上下 6dp）
 *          ├─ 拇指（位置 = 连续索引，press/速度驱动缩放）
 *          └─ 图标行（拇指之上，保持清晰）
 * ```
 *
 * 动效全部落在 graphicsLayer（绘制阶段），不改布局、不重建玻璃层：
 *  - 位置 [value] 是连续索引，拖动时由弹簧阻尼跟随手指（不是 1:1 贴手），
 *    松手吸附到最近图标；点按则用同一套弹簧滑过去；
 *  - 按下进度 [press] 驱动拇指鼓起、整条 Dock 放大；
 *  - 拖动速度 [velocity] 驱动「宽扁 / 窄高」形变，松手后弹回；
 *  - [nudge] 让整条 Dock 随手指轻微横移，松手回弹。
 *
 * 玻璃参数集中在 TingLiquidGlass.kt，调参文档：
 * https://github.com/Kyant0/AndroidLiquidGlass（可运行 demo 实时对比）
 */
@Composable
internal fun LiquidDock(
    selectedDestination: Int,
    onSelect: (Int) -> Unit,
    glassBackdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dark = remember { TingView.isDark(context) }
    val surface = remember { Color(TingView.surface(context)) }
    val onSurface = remember { Color(TingView.onSurface(context)) }

    val destinationIndex = remember(selectedDestination) {
        dockDestinations.indexOfFirst { it.position == selectedDestination }.coerceAtLeast(0)
    }
    val currentSelected by rememberUpdatedState(destinationIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    // ---- 动画状态 ----------------------------------------------------------
    /** 拇指位置：连续索引（0..lastIndex），拖动中为小数 */
    val value = remember { Animatable(destinationIndex.toFloat()) }
    /** 按下进度：驱动拇指鼓起 + 整条 Dock 放大 */
    val press = remember { Animatable(0f) }
    /** 拖动速度（索引/秒，按索引跨度归一化）：驱动宽扁/窄高形变 */
    val velocity = remember { Animatable(0f) }
    /** 整条 Dock 的跟手位移（原始像素，绘制时折算为 ±4dp） */
    val nudge = remember { Animatable(0f) }

    /** 拇指当前覆盖的图标（只在取整变化时更新，避免图标行逐帧重组） */
    var highlightIndex by remember { mutableIntStateOf(destinationIndex) }
    var dragActive by remember { mutableStateOf(false) }
    /** 进行中的程序动画：新手势 / 新切页会取消它，保证互斥 */
    var animationJob by remember { mutableStateOf<Job?>(null) }

    val velocityTracker = remember { VelocityTracker() }

    val followSpec = remember { spring<Float>(dampingRatio = 1f, stiffness = 1000f) }
    val pressSpec = remember { spring<Float>(dampingRatio = 1f, stiffness = 1000f) }
    val velocitySpec = remember { spring<Float>(dampingRatio = 0.5f, stiffness = 300f) }
    val nudgeSpec = remember { spring<Float>(dampingRatio = 1f, stiffness = 300f) }

    fun nearestIndex(centerDp: Float): Int =
        ((centerDp - FIRST_ITEM_CENTER_DP) / ITEM_STEP_DP)
            .roundToInt()
            .coerceIn(0, dockDestinations.lastIndex)

    fun valueAt(xPx: Float, density: Float): Float {
        val xDp = xPx / density
        return ((xDp - FIRST_ITEM_CENTER_DP) / ITEM_STEP_DP)
            .coerceIn(0f, dockDestinations.lastIndex.toFloat())
    }

    fun selectIndex(index: Int) {
        val position = dockDestinations[index].position
        if (position != currentSelected) currentOnSelect(position)
    }

    /** 滑到指定图标：按下 → 位移 → 收回，中途被手势打断时外壳会取消本任务 */
    fun glideTo(index: Int) {
        if (dragActive) return
        animationJob?.cancel()
        animationJob = scope.launch {
            launch { press.animateTo(1f, pressSpec) }
            value.animateTo(index.toFloat(), followSpec)
            press.animateTo(0f, pressSpec)
        }
    }

    fun startDrag() {
        dragActive = true
        animationJob?.cancel()
        velocityTracker.resetTracking()
        scope.launch { press.animateTo(1f, pressSpec) }
    }

    /** 跟手：位置用弹簧追手指（阻尼感），速度喂给形变，横移按原始像素累加 */
    fun updateDrag(xPx: Float, deltaPx: Float, density: Float) {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value.value, 0f))
        if (deltaPx != 0f) {
            val from = nudge.value
            scope.launch { nudge.snapTo(from + deltaPx) }
        }
        scope.launch {
            val tracked = velocityTracker.calculateVelocity().x / dockDestinations.lastIndex
            velocity.animateTo(tracked, velocitySpec)
        }
        val target = valueAt(xPx, density)
        scope.launch { value.animateTo(target, followSpec) }
    }

    fun endDrag() {
        if (!dragActive) return
        dragActive = false
        val target = value.targetValue.roundToInt().coerceIn(0, dockDestinations.lastIndex)
        val targetValue = target.toFloat()
        // 松手立即切页，拇指继续滑到位
        selectIndex(target)
        animationJob = scope.launch {
            coroutineScope {
                launch { nudge.animateTo(0f, nudgeSpec) }
                launch { velocity.animateTo(0f, velocitySpec) }
                value.animateTo(targetValue, followSpec)
            }
            // 位置基本到位后再收回按下态，避免边滑边缩的突兀感
            press.animateTo(0f, pressSpec)
        }
    }

    // ---- 外部切页（点击其它入口 / 左右滑页）：拇指跟着滑过去 --------------
    LaunchedEffect(destinationIndex) {
        if (dragActive) return@LaunchedEffect
        if (value.targetValue.roundToInt() == destinationIndex) return@LaunchedEffect
        glideTo(destinationIndex)
    }

    // ---- 拇指覆盖的图标：只在取整变化时更新，拖动跨界时给一次触感反馈 ------
    LaunchedEffect(Unit) {
        snapshotFlow { value.value.roundToInt().coerceIn(0, dockDestinations.lastIndex) }
            .collect { index ->
                if (index != highlightIndex) {
                    highlightIndex = index
                    if (dragActive) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .requiredSize(DOCK_WIDTH_DP.dp, DOCK_HEIGHT_DP.dp)
                .graphicsLayer {
                    // 整条 Dock 随手指横移：越接近 ±1 比例越缓（EaseOut）
                    val fraction = (nudge.value / size.width).coerceIn(-1f, 1f)
                    translationX = PANEL_NUDGE_DP.dp.toPx() *
                            fraction.sign * EaseOut.transform(abs(fraction))
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // 按住时整条 Dock 轻微放大（旧实现的 grow，改为绘制期缩放）
                        scaleX = 1f + BAR_GROW_X * press.value
                        scaleY = 1f + BAR_GROW_Y * press.value
                    }
                    .clip(DockShape)
                    .tingLiquidGlass(
                        backdrop = glassBackdrop,
                        shape = DockShape,
                        isDark = dark,
                        tint = surface.copy(alpha = TingGlassOpacity.chrome(dark)),
                        // 比顶栏更轻的模糊，导航栏不再发糊；随外壳模糊半径等比缩放
                        blurRadius = TingGlassBlur.dock().dp
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downX = down.position.x

                            // 越过触摸阈值即进入拖动；未越过就抬手算点按
                            val slop = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                            }
                            val stillDown = currentEvent.changes.any {
                                it.id == down.id && it.pressed
                            }

                            if (slop == null) {
                                // 被其它手势接管（stillDown），直接放弃本次事件
                                if (stillDown) return@awaitEachGesture
                                val index = nearestIndex(downX.toDp().value)
                                if (index != highlightIndex) {
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                    selectIndex(index)
                                }
                                glideTo(index)
                                return@awaitEachGesture
                            }

                            val density = this.density
                            startDrag()
                            drag(down.id) { change ->
                                change.consume()
                                updateDrag(
                                    xPx = change.position.x,
                                    deltaPx = change.positionChange().x,
                                    density = density
                                )
                            }
                            endDrag()
                        }
                    }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = DOCK_PAD_H_DP.dp, vertical = 6.dp)
                ) {
                    // 拇指：选中指示器 + 按下时的透镜（采样页面，图标在其上层保持清晰）
                    Box(
                        Modifier
                            .graphicsLayer {
                                translationX = ITEM_STEP_DP.dp.toPx() * value.value
                                val v = velocity.value / 10f
                                val sx = 1f + THUMB_GROW_X * press.value
                                val sy = 1f + THUMB_GROW_Y * press.value
                                // 向右：宽扁；向左：窄高（与 iOS 液体的挤压方向一致）
                                scaleX = sx /
                                        (1f - (v * SQUASH_X).coerceIn(-SQUASH_LIMIT_X, SQUASH_LIMIT_X))
                                scaleY = sy *
                                        (1f - (v * SQUASH_Y).coerceIn(-SQUASH_LIMIT_Y, SQUASH_LIMIT_Y))
                            }
                            .requiredSize(THUMB_WIDTH_DP.dp, THUMB_HEIGHT_DP.dp)
                            .clip(ItemShape)
                            .tingLiquidGlass(
                                backdrop = glassBackdrop,
                                shape = ItemShape,
                                isDark = dark,
                                tint = Color.Black.copy(alpha = if (dark) 0.34f else 0.16f),
                                blurRadius = TingGlassBlur.capsule().dp,
                                refractionHeight = 12.dp,
                                refractionAmount = 18.dp
                            )
                    )
                    Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dockDestinations.forEachIndexed { index, destination ->
                            DockItem(
                                destination = destination,
                                selected = index == highlightIndex,
                                onColor = onSurface,
                                instrument = false,
                                // 点击与拖动由上层手势统一处理；
                                // clickable=false 时 DockItem 只保留无障碍点击动作
                                clickable = false,
                                onClick = {
                                    if (destination.position != currentSelected) {
                                        haptic.performHapticFeedback(
                                            HapticFeedbackType.TextHandleMove
                                        )
                                        currentOnSelect(destination.position)
                                    }
                                    glideTo(index)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
