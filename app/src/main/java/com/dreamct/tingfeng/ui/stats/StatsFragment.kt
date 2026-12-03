package com.dreamct.tingfeng.ui.stats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.resolveStatusBarTop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 统计页宿主：页面 UI 已迁移到 Compose（[StatsPage]）。
 * 本类只负责窗口 insets、切页入场信号与近 7 天数据的 IO 聚合。
 */
class StatsFragment : Fragment(), TopBarAnimatable {

    private companion object {
        private const val WINDOW_DAYS = 7
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }

    private var composeView: ComposeView? = null

    private val statsState = mutableStateOf<StatsUiModel?>(null)
    private val subtitle = mutableStateOf("近 $WINDOW_DAYS 天 · 加载中…")
    private val statusBarTop = mutableIntStateOf(0)
    private val entranceTick = mutableIntStateOf(0)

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
                        entranceTick = entranceTick.intValue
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
        // 顶栏由 Compose 绘制：按 surface 亮度自适应状态栏图标颜色
        applyStatusBarIconAppearance(
            requireActivity().window,
            requireActivity().window.decorView,
            TingView.surface(requireContext())
        )
    }

    /** IO 线程查询近 7 天记录并聚合为概览 + 每日柱 + 应用排行。 */
    private fun refreshStats() {
        if (!isAdded) return
        val ctx = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(ctx).notifyDao()
                val now = System.currentTimeMillis()
                val logs = dao.getLogsByTimeRange(now - WINDOW_DAYS * DAY_MS, now).first()

                val startToday = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val windowStart = startToday - (WINDOW_DAYS - 1) * DAY_MS
                val daily = IntArray(WINDOW_DAYS)
                logs.forEach { log ->
                    val index = ((log.time - windowStart) / DAY_MS).toInt()
                    if (index in 0 until WINDOW_DAYS) daily[index]++
                }
                val dayFormat = SimpleDateFormat("E", Locale.CHINA)
                val labels = (0 until WINDOW_DAYS).map {
                    dayFormat.format(Date(windowStart + it * DAY_MS))
                }

                val pm = ctx.packageManager
                val apps = logs.groupBy { it.packageName }.map { (pkg, list) ->
                    val appName = list.firstOrNull()?.appName?.takeIf { it.isNotBlank() }
                        ?: runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                        }.getOrDefault(pkg)
                    StatsAppItem(
                        appName = appName,
                        packageName = pkg,
                        count = list.size,
                        perDay = list.size.toDouble() / WINDOW_DAYS
                    )
                }.sortedByDescending { it.count }

                StatsUiModel(
                    total = logs.size,
                    dailyCounts = daily.toList(),
                    dayLabels = labels,
                    apps = apps,
                    windowDays = WINDOW_DAYS
                )
            }
            if (!isAdded) return@launch
            statsState.value = result
            subtitle.value = "近 $WINDOW_DAYS 天 · 共 ${result.total} 条"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        composeView = null
    }
}
