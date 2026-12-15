package com.dreamct.tingfeng.ui.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 列表新增卡片的入场动画（与页面、数据模型解耦，可直接复用到其他列表项目）。
 *
 * 视觉规则：
 *  - 新卡片从「最终槽位上方一个步进」处冒出：缩放由小变大、快速淡入，
 *    同时把下方卡片按进度平滑地向下挤开，而不是瞬间插队；
 *  - 同一批新增卡片按列表顺序错峰启动，形成堆叠展开的视觉效果；
 *  - 每个新增项各自持有一个 [Animatable]，后到的记录只会新建自己的动画，
 *    不会取消或重启正在进行的动画，因此先前的卡片总能回到目标尺寸；
 *    也不会等待前面的动画结束再补播，所有动画都从出现时刻开始计时。
 *
 * 接入方式：
 * ```
 * val animator = remember { CardEntranceAnimator() }
 * // 组合期登记新增项（幂等，只登记不启动）
 * animator.sync(ids, enabled = 允许播放动画)
 * // 组合提交后启动所有尚未开始的动画
 * SideEffect { animator.startPending(scope) }
 * // 卡片位置 = 布局位置 + animator.pendingOffsetPx(ids, position, stepPx)
 * // 卡片变换 = animator.entry(id)?.scale / alpha
 * ```
 */
@Stable
class CardEntranceAnimator(
    /** 单张卡片的入场时长（ms），须远小于 1 秒 */
    private val durationMillis: Int = 400,
    /** 同批新增卡片之间的启动间隔（ms） */
    private val staggerMillis: Int = 60,
    /** 错峰的最大档位：超出后与最后一档同时启动，避免大批量新增时等待过久 */
    private val maxStaggerSteps: Int = 4,
    /** 卡片的起始缩放（落位时为 1f） */
    private val fromScale: Float = 0.64f,
    /** 淡入占整段动画的比例 */
    private val fadeInFraction: Float = 0.4f
) {

    /**
     * 单个新增卡片的入场状态。
     * [progress] 同时驱动位移、缩放与透明度，0 = 刚从顶部冒出，1 = 完全落位。
     */
    class Entry internal constructor(
        val id: Long,
        val delayMillis: Int,
        private val anim: Animatable<Float, AnimationVector1D>,
        private val fromScale: Float,
        private val fadeInFraction: Float
    ) {
        internal var started: Boolean = false

        /** 从当前进度播放到落位；由 [CardEntranceAnimator.startPending] 调用 */
        internal suspend fun play(durationMillis: Int) {
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis,
                    delayMillis = delayMillis,
                    easing = FastOutSlowInEasing
                )
            )
        }

        val progress: Float get() = anim.value

        /** 当前缩放：从小卡片长到原始大小 */
        val scale: Float get() = fromScale + (1f - fromScale) * progress

        /** 当前不透明度：入场前段完成淡入 */
        val alpha: Float get() = (progress / fadeInFraction).coerceIn(0f, 1f)
    }

    private val entries = LinkedHashMap<Long, Entry>()
    private val seenIds = HashSet<Long>()
    private var lastIds: List<Long>? = null
    private var lastEnabled: Boolean? = null
    private var baselineDone = false

    /** 查询卡片对应的入场状态；null 表示已落位或不是新增卡片。 */
    fun entry(id: Long): Entry? = entries[id]

    /**
     * 组合期调用：与上一次列表比对并登记新增项（只登记，不启动动画）。
     *
     * [enabled] 为 false（搜索中 / 首屏未加载完）时只记录已出现过的 id，
     * 之后再恢复列表时，这些旧记录不会被误判成新增。
     */
    fun sync(ids: List<Long>, enabled: Boolean) {
        if (ids === lastIds && enabled == lastEnabled) return
        lastIds = ids
        lastEnabled = enabled
        if (entries.isNotEmpty()) {
            // 已删除的记录不再占用「未落位高度」
            entries.keys.retainAll(ids.toHashSet())
        }
        if (!enabled) {
            seenIds.addAll(ids)
            return
        }
        if (!baselineDone) {
            // 首次完成加载的列表作为基线：冷启动已有记录不播入场动画
            baselineDone = true
            seenIds.addAll(ids)
            return
        }
        var freshIndex = 0
        ids.forEach { id ->
            if (seenIds.add(id)) {
                entries[id] = Entry(
                    id = id,
                    delayMillis = freshIndex.coerceAtMost(maxStaggerSteps) * staggerMillis,
                    anim = Animatable(0f),
                    fromScale = fromScale,
                    fadeInFraction = fadeInFraction
                )
                freshIndex++
            }
        }
    }

    /**
     * 启动所有已登记但尚未开始的动画。
     * 每个新增项在独立协程里播放（不使用可被列表更新取消的 LaunchedEffect），
     * 因此后到的记录不会打断先前的动画；重复调用安全。
     */
    fun startPending(scope: CoroutineScope) {
        if (entries.isEmpty()) return
        entries.values.toList().forEach { entry ->
            if (entry.started) return@forEach
            entry.started = true
            scope.launch {
                entry.play(durationMillis)
                // 落位后注销：后续布局不再把它的剩余高度计入下挤量
                if (entries[entry.id] === entry) {
                    entries.remove(entry.id)
                }
            }
        }
    }

    /**
     * 计算卡片相对最终布局的偏移：累加它上方（含自身）尚未落位的新增卡片高度，
     * 按剩余进度折算成负值 —— 卡片先停在最终位置上方，随着入场进度向下落位。
     * [position] 是卡片在当前列表中的下标。
     */
    /**
     * 折叠堆叠的压缩进度：新增卡片整体落位的比例。
     * 0 = 完全保持旧布局（折叠区还没被压下去），1 = 全部落位（无入场动画）。
     * 折叠区按这个进度从「上一层」连续滑入当前层，避免换层瞬间跳变。
     */
    fun foldProgress(): Float {
        if (entries.isEmpty()) return 1f
        var sum = 0f
        entries.values.forEach { sum += it.progress }
        return sum / entries.size
    }

    fun pendingOffsetPx(ids: List<Long>, position: Int, stepPx: Int): Int {
        if (entries.isEmpty() || position < 0) return 0
        var remaining = 0f
        val end = position.coerceAtMost(ids.lastIndex)
        for (index in 0..end) {
            val item = entries[ids[index]] ?: continue
            remaining += 1f - item.progress
        }
        return -(remaining * stepPx).roundToInt()
    }
}
