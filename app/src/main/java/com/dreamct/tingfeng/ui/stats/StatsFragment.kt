package com.dreamct.tingfeng.ui.stats

import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.ui.components.TingLiquidGlassPageInstaller
import com.dreamct.tingfeng.ui.components.TingLiquidGlassTopBar
import com.dreamct.tingfeng.ui.design.TingHeaderVariant
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.google.android.material.card.MaterialCardView
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 统计页（tab 0）：近 7 天概览、每日节奏柱状图与应用排行。
 *
 * 顶栏保留 View 实现（负 margin 越界 + 入场动画），内容区使用 Compose
 * 以便低成本绘制图表；数据在 IO 线程聚合后一次性提交。
 */
class StatsFragment : Fragment(), TopBarAnimatable {

    private companion object {
        private const val WINDOW_DAYS = 7
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }

    private var statusBarTop = 0
    private lateinit var styleSpec: TingStyleSpec
    private lateinit var topBar: MaterialCardView
    private lateinit var barContent: LinearLayout
    private lateinit var barSubtitle: TextView
    private lateinit var listScroll: NestedScrollView
    private val statsState = mutableStateOf<StatsUiModel?>(null)

    // 顶栏玻璃共享采样层（页面内容 + 背景）
    private val liquidBackdrop = mutableStateOf<LayerBackdrop?>(null)
    private val liquidOrigin = mutableStateOf(Offset.Zero)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        styleSpec = TingStyleSpec.current(ctx)
        val root = FrameLayout(ctx).apply {
            clipChildren = false
            clipToPadding = false
        }

        // ---- 内容区：Compose（概览 / 柱状图 / 排行），外层 NestedScrollView 滚动 ----
        listScroll = NestedScrollView(ctx).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        val statsCompose = ComposeView(ctx).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent { StatsScreen(model = statsState.value) }
        }
        listScroll.addView(statsCompose, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(listScroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // ---- 顶栏：按界面风格着色，保留越界/入场动画 ----
        topBar = MaterialCardView(ctx).apply {
            radius = 0f
            cardElevation = 0f
            clipChildren = false
            clipToPadding = false
            setCardBackgroundColor(TingView.surface(ctx))
        }
        barContent = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        barContent.addView(TextView(ctx).apply {
            text = "统计"
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(TingView.primary(ctx))
        })
        barContent.addView(TextView(ctx).apply {
            text = "通知风向"
            textSize = if (styleSpec.serifDisplay) 26f else 22f
            typeface = Typeface.create(
                if (styleSpec.serifDisplay) "serif" else "sans-serif",
                if (styleSpec.serifDisplay) Typeface.NORMAL else Typeface.BOLD
            )
            setTextColor(TingView.onSurface(ctx))
            setPadding(0, dp(2f), 0, 0)
        })
        barSubtitle = TextView(ctx).apply {
            text = "近 $WINDOW_DAYS 天 · 加载中…"
            textSize = 13f
            setTextColor(TingView.onSurfaceVariant(ctx))
            setPadding(0, dp(2f), 0, 0)
        }
        barContent.addView(barSubtitle)
        topBar.addView(barContent)
        applyTopBarChrome()
        root.addView(topBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        // 液态玻璃：滚动内容包进 layerBackdrop，供顶栏玻璃实时采样
        if (styleSpec.glassChrome && Build.VERSION.SDK_INT >= 31) {
            TingLiquidGlassPageInstaller.install(
                root,
                listScroll,
                liquidBackdrop,
                liquidOrigin
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            statusBarTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            applyTopBarGeometry()
            insets
        }
        ViewCompat.requestApplyInsets(root)

        root.doOnAttach { v ->
            var parent = v.parent as? ViewGroup
            while (parent != null) {
                parent.clipChildren = false
                parent.clipToPadding = false
                parent = parent.parent as? ViewGroup
            }
            ViewCompat.requestApplyInsets(v)
            // 液态玻璃外壳下懒加载页首次 insets 分发可能被错过，attach 后补读一次
            v.post {
                ViewCompat.getRootWindowInsets(v)?.let { insets ->
                    statusBarTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
                    applyTopBarGeometry()
                }
            }
        }
        root.doOnLayout { applyTopBarGeometry() }

        val main = activity as? MainActivity
        if (main?.consumePendingTopBarEntrance() == true) playTopBarEntrance()

        return root
    }

    private fun applyTopBarChrome() {
        val ctx = requireContext()
        when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> {
                val surface = TingView.surface(ctx)
                topBar.setCardBackgroundColor(
                    Color.argb(0xF2, Color.red(surface), Color.green(surface), Color.blue(surface))
                )
                topBar.strokeWidth = 0
                topBar.radius = 0f
            }

            TingHeaderVariant.GLASS -> {
                if (styleSpec.glassChrome && Build.VERSION.SDK_INT >= 31) {
                    // 液态玻璃：整块顶栏改为 Compose 玻璃背景（真实模糊/折射）
                    topBar.setCardBackgroundColor(Color.TRANSPARENT)
                    topBar.strokeWidth = 0
                    topBar.radius = 0f
                    topBar.cardElevation = 0f
                    TingLiquidGlassTopBar.install(
                        topBar, 26f, barContent,
                        liquidBackdrop, liquidOrigin,
                        fullWidth = true
                    )
                } else {
                    val surface = TingView.surface(ctx)
                    topBar.setCardBackgroundColor(
                        Color.argb(0xD9, Color.red(surface), Color.green(surface), Color.blue(surface))
                    )
                    topBar.strokeWidth = dp(1f)
                    topBar.strokeColor = Color.argb(0x59, 255, 255, 255)
                    topBar.radius = dp(26f).toFloat()
                    topBar.cardElevation = dp(5f).toFloat()
                }
            }

            TingHeaderVariant.COMPACT -> {
                topBar.setCardBackgroundColor(TingView.surface(ctx))
                topBar.strokeWidth = 0
                topBar.radius = 0f
            }
        }
    }

    override fun playTopBarEntrance() {
        topBar.doOnPreDraw { bar ->
            bar.translationY = -(bar.height + statusBarTop).toFloat()
            bar.post {
                bar.animate().translationY(0f).setDuration(240L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
        }
    }

    private fun applyTopBarGeometry() {
        if (statusBarTop <= 0) return
        val lp = topBar.layoutParams as FrameLayout.LayoutParams
        lp.topMargin = -statusBarTop
        val horizontalInset = if (styleSpec.header == TingHeaderVariant.GLASS && !styleSpec.glassChrome) {
            dp(12f)
        } else {
            0
        }
        lp.leftMargin = horizontalInset
        lp.rightMargin = horizontalInset
        barContent.setPadding(
            dp(20f),
            statusBarTop + dp(14f),
            dp(20f),
            dp(14f)
        )
        topBar.layoutParams = lp
        topBar.doOnLayout { bar ->
            val dockInset = resources.getDimensionPixelSize(
                com.dreamct.tingfeng.R.dimen.floating_dock_content_inset
            )
            // 顶栏顶边被负 margin 移出滚动容器上沿，按它在父坐标中的实际底边
            // 计算避让高度：bar.bottom - listScroll.top，而不是直接用 bar.height
            listScroll.setPadding(
                0,
                bar.bottom - listScroll.top + dp(8f),
                0,
                dockInset
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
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
            barSubtitle.text = "近 $WINDOW_DAYS 天 · 共 ${result.total} 条"
        }
    }

    private fun dp(v: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    ).toInt()
}
