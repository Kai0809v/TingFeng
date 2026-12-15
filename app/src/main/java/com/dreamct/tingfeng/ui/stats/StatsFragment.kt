package com.dreamct.tingfeng.ui.stats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.home.NotificationDetailSheet
import com.dreamct.tingfeng.ui.navigation.PageChromeState
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.resolveStatusBarTop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 统计页宿主：页面 UI 已迁移到 Compose（[StatsPage]）。
 * 本类负责窗口 insets、切页入场信号、近 7 天数据聚合，以及多级详情的路由与消息查询。
 *
 * 详情状态也由本类持有（与主页「状态在 Fragment、Compose 只渲染」的约定一致），
 * 以便返回键、消息加载任务与页面生命周期同步；打开详情时通过 [PageChromeState]
 * 让外壳淡出 Dock。
 */
class StatsFragment : Fragment(), TopBarAnimatable {

    private companion object {
        private const val WINDOW_DAYS = 7
    }

    private var composeView: ComposeView? = null

    private val statsState = mutableStateOf<StatsUiModel?>(null)
    private val subtitle = mutableStateOf("近 $WINDOW_DAYS 天 · 加载中…")
    private val statusBarTop = mutableIntStateOf(0)
    private val entranceTick = mutableIntStateOf(0)
    private val detailState = mutableStateOf<StatsDetailTarget?>(null)
    private val messagesState = mutableStateOf<StatsMessagesState>(StatsMessagesState.Idle)

    private var detailBackCallback: OnBackPressedCallback? = null
    private var messagesJob: Job? = null
    /** 当前消息状态对应的路由 token：同路由刷新时保留旧列表，避免骨架闪烁 */
    private var messagesToken: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = FrameLayout(ctx).apply {
            clipChildren = false
            clipToPadding = false
        }

        // 主题切换 recreate 的首帧可能拿不到 insets 分发：先同步解析状态栏高度，
        // 让顶栏第一帧就延伸到状态栏后面（否则要重新进页才恢复）
        statusBarTop.intValue = resolveStatusBarTop(requireActivity())

        val compose = ComposeView(ctx).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                TingStyleProvider {
                    StatsPage(
                        model = statsState.value,
                        subtitle = subtitle.value,
                        statusBarTopPx = statusBarTop.intValue,
                        entranceTick = entranceTick.intValue,
                        detail = detailState.value,
                        messages = messagesState.value,
                        onNavigate = { navigate(it) },
                        onOpenLog = { openNotification(it) }
                    )
                }
            }
        }
        composeView = compose
        // 首帧即按同步解析出的状态栏高度越界：上下各负一个状态栏高度
        val initialTop = statusBarTop.intValue
        root.addView(
            compose,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply {
                topMargin = -initialTop
                bottomMargin = -initialTop
            }
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            // 首帧可能先收到一次 0 值分发：忽略非正值，保留创建时同步解析的高度
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            if (top > 0) statusBarTop.intValue = top
            applyComposeGeometry()
            insets
        }
        root.doOnAttach { v ->
            var parent = v.parent as? ViewGroup
            while (parent != null) {
                parent.clipChildren = false
                parent.clipToPadding = false
                parent = parent.parent as? ViewGroup
            }
            ViewCompat.requestApplyInsets(v)
            // ViewPager2 懒加载首帧可能错过 insets 分发：attach 后补读一次
            v.post {
                ViewCompat.getRootWindowInsets(v)?.let { insets ->
                    val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
                    if (top > 0) statusBarTop.intValue = top
                    applyComposeGeometry()
                }
            }
        }

        val main = activity as? MainActivity
        if (main?.consumePendingTopBarEntrance() == true) playTopBarEntrance()

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // 返回键优先关闭当前详情层级；回调随 viewLifecycleOwner 自动移除。
        // 后注册的 callback 优先级更高，因此会先于 Activity 的「回主页」逻辑处理。
        val callback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                navigateDetailBack()
            }
        }
        detailBackCallback = callback
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)
    }

    /** ComposeView 上下各越界一个状态栏高度，顶栏背景才能覆盖状态栏区域。 */
    private fun applyComposeGeometry() {
        val compose = composeView ?: return
        val top = statusBarTop.intValue
        if (top <= 0) return
        val lp = compose.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.topMargin == -top && lp.bottomMargin == -top) return
        lp.topMargin = -top
        lp.bottomMargin = -top
        compose.layoutParams = lp
    }

    override fun playTopBarEntrance() {
        entranceTick.intValue++
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
        detailBackCallback?.isEnabled = detailState.value != null
        // 顶栏由 Compose 绘制：按 surface 亮度自适应状态栏图标颜色
        applyStatusBarIconAppearance(
            requireActivity().window,
            requireActivity().window.decorView,
            TingView.surface(requireContext())
        )
    }

    override fun onPause() {
        super.onPause()
        // 不在当前 tab 时不拦截返回键
        detailBackCallback?.isEnabled = false
    }

    /**
     * 详情路由唯一入口：同步 Compose、返回键、Dock 显隐，并按需加载消息。
     * 支持列表 → 一级详情 → 消息明细的多级导航。
     */
    private fun navigate(target: StatsDetailTarget?) {
        if (detailState.value == target) return
        detailState.value = target
        detailBackCallback?.isEnabled = target != null
        PageChromeState.detailOverlayOpen = target != null
        when (target) {
            is StatsDetailTarget.DayMessages,
            is StatsDetailTarget.AppMessages -> loadMessages(target)

            else -> cancelMessages()
        }
    }

    /** 返回上一级：日/应用明细回到对应一级详情，一级详情回到列表。 */
    private fun navigateDetailBack() {
        val current = detailState.value ?: return
        navigate(current.parent)
    }

    /** 按日 / 按应用查询消息明细；离开页面时取消，避免旧结果覆盖新页面。 */
    private fun loadMessages(target: StatsDetailTarget) {
        val ctx = requireContext()
        messagesJob?.cancel()
        if (messagesToken != target.token) {
            messagesToken = target.token
            messagesState.value = StatsMessagesState.Loading
        }
        messagesJob = viewLifecycleOwner.lifecycleScope.launch {
            val logs: List<NotificationLog> = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(ctx).notifyDao()
                when (target) {
                    is StatsDetailTarget.DayMessages -> dao.getLogsByTimeRange(
                        target.dayStart,
                        target.dayStart + STATS_DAY_MS - 1
                    ).first()

                    is StatsDetailTarget.AppMessages -> {
                        val windowStart = statsState.value?.windowStart
                            ?: (startOfToday() - (WINDOW_DAYS - 1) * STATS_DAY_MS)
                        dao.getLogsByPackageAndTime(
                            target.packageName,
                            windowStart,
                            System.currentTimeMillis()
                        ).first()
                    }

                    else -> emptyList()
                }
            }
            if (detailState.value?.token == target.token) {
                messagesState.value = StatsMessagesState.Loaded(logs)
            }
        }
    }

    private fun cancelMessages() {
        messagesJob?.cancel()
        messagesJob = null
        messagesToken = null
        if (messagesState.value != StatsMessagesState.Idle) {
            messagesState.value = StatsMessagesState.Idle
        }
    }

    /** 复用主页同款通知详情弹层；删除后刷新统计与当前消息列表。 */
    private fun openNotification(log: NotificationLog) {
        NotificationDetailSheet.show(requireContext(), log) { deleted ->
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    AppDatabase.getInstance(requireContext()).notifyDao().deleteById(deleted.id)
                }
                refreshStats()
            }
        }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /**
     * IO 线程查询近 14 天记录（本期 7 天 + 上期 7 天），一次性聚合为
     * 概览、每日节奏（逐日 + 24 小时分布）与应用排行（逐日 + 趋势）。
     * 结束后如果正停留在消息明细页，顺带刷新该页消息。
     */
    private fun refreshStats() {
        if (!isAdded) return
        val ctx = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(ctx).notifyDao()
                val now = System.currentTimeMillis()

                val windowStart = startOfToday() - (WINDOW_DAYS - 1) * STATS_DAY_MS
                val previousStart = windowStart - WINDOW_DAYS * STATS_DAY_MS

                val logs = dao.getLogsByTimeRange(previousStart, now).first()
                val currentLogs = logs.filter { it.time >= windowStart }
                val previousLogs = logs.filter { it.time < windowStart }

                val calendar = Calendar.getInstance()
                fun hourOf(time: Long): Int {
                    calendar.timeInMillis = time
                    return calendar.get(Calendar.HOUR_OF_DAY)
                }

                fun dayIndexOf(time: Long): Int =
                    ((time - windowStart) / STATS_DAY_MS).toInt()

                val daily = IntArray(WINDOW_DAYS)
                val hourlyByDay = Array(WINDOW_DAYS) { IntArray(24) }
                currentLogs.forEach { log ->
                    val index = dayIndexOf(log.time)
                    if (index in 0 until WINDOW_DAYS) {
                        daily[index]++
                        hourlyByDay[index][hourOf(log.time)]++
                    }
                }

                val dayFormat = SimpleDateFormat("E", Locale.CHINA)
                val dateFormat = SimpleDateFormat("M/d", Locale.CHINA)
                val days = (0 until WINDOW_DAYS).map { index ->
                    val time = windowStart + index * STATS_DAY_MS
                    StatsDayPoint(
                        label = dayFormat.format(Date(time)),
                        date = dateFormat.format(Date(time)),
                        count = daily[index],
                        hourly = hourlyByDay[index].toList(),
                        startTime = time
                    )
                }
                val hourlyTotal = (0 until 24).map { hour ->
                    days.sumOf { it.hourly[hour] }
                }

                val previousCounts = previousLogs.groupingBy { it.packageName }.eachCount()
                val pm = ctx.packageManager
                val apps = currentLogs.groupBy { it.packageName }.map { (pkg, list) ->
                    val appName = list.firstOrNull()?.appName?.takeIf { it.isNotBlank() }
                        ?: runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                        }.getOrDefault(pkg)
                    val perDayCounts = IntArray(WINDOW_DAYS)
                    list.forEach { log ->
                        val index = dayIndexOf(log.time)
                        if (index in 0 until WINDOW_DAYS) perDayCounts[index]++
                    }
                    StatsAppItem(
                        appName = appName,
                        packageName = pkg,
                        count = list.size,
                        perDay = list.size.toDouble() / WINDOW_DAYS,
                        dailyCounts = perDayCounts.toList(),
                        previousCount = previousCounts[pkg] ?: 0
                    )
                }.sortedByDescending { it.count }

                StatsUiModel(
                    total = currentLogs.size,
                    dailyCounts = daily.toList(),
                    dayLabels = days.map { it.label },
                    apps = apps,
                    windowDays = WINDOW_DAYS,
                    windowStart = windowStart,
                    days = days,
                    hourlyTotal = hourlyTotal,
                    previousTotal = previousLogs.size
                )
            }
            if (!isAdded) return@launch
            statsState.value = result
            if (result.total == 0) {
                navigate(null)
            }
            subtitle.value = "近 $WINDOW_DAYS 天 · 共 ${result.total} 条"

            val current = detailState.value
            if (current is StatsDetailTarget.DayMessages ||
                current is StatsDetailTarget.AppMessages
            ) {
                loadMessages(current)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        composeView = null
        messagesJob?.cancel()
        messagesJob = null
        messagesToken = null
        messagesState.value = StatsMessagesState.Idle
        detailBackCallback = null
        detailState.value = null
        PageChromeState.detailOverlayOpen = false
    }
}
