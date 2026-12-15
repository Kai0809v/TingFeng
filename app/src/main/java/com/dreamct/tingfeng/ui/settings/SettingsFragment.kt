package com.dreamct.tingfeng.ui.settings

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnNextLayout
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.data.UserListActivity
import com.dreamct.tingfeng.service.Ting
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.about.AboutActivity
import com.dreamct.tingfeng.ui.animation.ThemeRevealAnimator
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingLiquidGlassDialog
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.design.UiStyle
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.ui.theme.TingTheme
import com.dreamct.tingfeng.ui.utils.FlowLayout
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.resolveStatusBarTop
import com.dreamct.tingfeng.utilities.hasNotificationAccessPermission
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.R as MaterialR
import androidx.appcompat.R as AppCompatR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 设置页宿主：整页 UI 已迁移到 Compose（[SettingsScreen]）。
 *
 * 本类只保留必须依赖 Fragment/Activity 上下文的部分：
 *  - 壁纸图片选择（ActivityResult）、主题/过滤/风格/详情等对话框与底部面板；
 *  - 通知监听服务的绑定、暂停与权限引导；
 *  - 页面顶栏所需的窗口 insets 与切页入场信号。
 */
class SettingsFragment : Fragment(), TopBarAnimatable {

    private val tag = "SettingsFragment"

    private var composeView: ComposeView? = null

    /** 状态栏高度：ComposeView 上下越界一个状态栏高度，顶栏背景才能覆盖状态栏 */
    private val statusBarTop = mutableIntStateOf(0)

    /** Dock 切页入场动画信号（自增触发 Compose 顶栏滑入） */
    private val entranceTick = mutableIntStateOf(0)

    /** 服务监控真实状态（权限 + 服务连接 + 未暂停） */
    private val serviceConnected = mutableStateOf(false)

    /** 外部配置变化版本：壁纸选择、过滤面板关闭后自增，驱动 Compose 重新读取配置 */
    private val configVersion = mutableIntStateOf(0)

    private var tipsMessage: String = ""

    private val appWallpaperPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null || !isAdded) return@registerForActivityResult
            val canPersist = runCatching {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.isSuccess
            if (!canPersist) {
                Toast.makeText(requireContext(), "无法保留图片访问权限，请重新选择图片", Toast.LENGTH_SHORT)
                    .show()
                return@registerForActivityResult
            }
            TingConfig.setAppWallpaperUri(requireContext(), uri.toString())
            TingConfig.setAppWallpaperEnabled(requireContext(), true)
            configVersion.intValue++
            AppWallpaperApplier.applyConfigured(requireActivity(), Runnable {
                configVersion.intValue++
            })
        }

    /** Compose 页面回调：只保留需要 Fragment/Activity 上下文的动作 */
    private val actions = SettingsActions(
        onPickWallpaper = { appWallpaperPicker.launch(arrayOf("image/*")) },
        onThemeClick = { showThemeBottomSheet() },
        onUiStyleClick = { showUiStyleDialog() },
        onFilterClick = { showFilterBottomSheet() },
        onDetailStyleClick = { showDetailStyleDialog() },
        onOpenAuthor = { startActivity(Intent(requireActivity(), AboutActivity::class.java)) },
        onOpenUserList = {
            startActivity(Intent(requireActivity(), UserListActivity::class.java))
        },
        onOpenPermission = {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        },
        onClearRecords = { confirmClearRecords() },
        onShowTips = { showTipsDialog() },
        onServiceToggle = { handleServiceSwitchChange(it) }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val settingsViewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        settingsViewModel.text.observe(viewLifecycleOwner) { tipsMessage = it }

        val root = FrameLayout(requireContext()).apply {
            clipChildren = false
            clipToPadding = false
        }

        // 主题切换 recreate 的首帧可能拿不到 insets 分发：先同步解析状态栏高度，
        // 让顶栏第一帧就延伸到状态栏后面（否则要重新进页才恢复）
        statusBarTop.intValue = resolveStatusBarTop(requireActivity())

        val compose = ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                TingStyleProvider {
                    SettingsScreen(
                        statusBarTopPx = statusBarTop.intValue,
                        entranceTick = entranceTick.intValue,
                        serviceConnected = serviceConnected.value,
                        configVersion = configVersion.intValue,
                        actions = actions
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
            // 顶栏背景要延伸进状态栏区域：关闭父链裁剪
            var parent = v.parent as? ViewGroup
            while (parent != null) {
                parent.clipChildren = false
                parent.clipToPadding = false
                parent = parent.parent as? ViewGroup
            }
            // ViewPager2 懒加载首帧可能错过 insets 分发：attach 后补读一次
            ViewCompat.requestApplyInsets(v)
            v.post {
                ViewCompat.getRootWindowInsets(v)?.let { insets ->
                    val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
                    if (top > 0) statusBarTop.intValue = top
                    applyComposeGeometry()
                }
            }
        }

        // Dock 切页触发的顶栏入场动画：视图创建晚于切页回调时在此领取
        if (consumePendingTopBarEntranceFromActivity()) playTopBarEntrance()

        return root
    }

    /**
     * ComposeView 上下各越界一个状态栏高度：顶栏背景从窗口最顶端开始绘制，
     * 内容底部通过 Compose 内边距补偿，视觉上与旧 View 布局一致。
     */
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // 冷启动时监听服务连接晚于首屏：连接状态变化时同步开关真实状态
        viewLifecycleOwner.lifecycleScope.launch {
            Ting.connectionState.collect { refreshServiceSwitchState() }
        }
    }

    override fun playTopBarEntrance() {
        entranceTick.intValue++
    }

    private fun consumePendingTopBarEntranceFromActivity(): Boolean {
        val main = activity as? MainActivity ?: return false
        return main.consumePendingTopBarEntrance()
    }

    // ------------------------- 关于 / 数据 -------------------------

    private fun showTipsDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("使用提示")
            .setMessage(tipsMessage)
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun confirmClearRecords() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除通知记录")
            .setMessage("确定删除所有通知记录吗？")
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AppDatabase.getInstance(requireContext()).notifyDao().deleteAll()
                    }
                    Toast.makeText(requireContext(), "通知记录已删除", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
        // 创建好按钮之后把这个按钮设置为红色
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            .setTextColor(
                TingView.color(
                    requireContext(),
                    AppCompatR.attr.colorError,
                    0xFFBA1A1A.toInt()
                )
            )
    }

    // ------------------------- 卡片详情样式 -------------------------

    /** 选择点击卡片时的详情展示方式：抽屉型（BottomSheet）/ 对话框型 */
    private fun showDetailStyleDialog() {
        val context = requireContext()
        val styleIds = arrayOf(TingConfig.DETAIL_STYLE_SHEET, TingConfig.DETAIL_STYLE_DIALOG)
        val labels = arrayOf("抽屉型（底部滑出）", "对话框型（屏幕居中弹出）")
        val checked = styleIds.indexOf(TingConfig.detailStyle(context)).coerceAtLeast(0)
        MaterialAlertDialogBuilder(context)
            .setTitle("卡片详情样式")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                TingConfig.setDetailStyle(context, styleIds[which])
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .setOnDismissListener { configVersion.intValue++ }
            .show()
    }

    // ------------------------- 主题选择面板 -------------------------

    /**
     * 主题选择面板（BottomSheetDialog，与通知过滤面板同款抽屉把手视觉）。
     * 点击选项保存配置并 recreate Activity 应用新配色。
     */
    private fun showThemeBottomSheet() {
        val ctx = requireContext()
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val sheet = layoutInflater.inflate(R.layout.bottom_sheet_theme, null)
        dialog.setContentView(sheet)
        dialog.behavior.state =
            com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED

        val list = sheet.findViewById<LinearLayout>(R.id.theme_options_list)!!
        val density = resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density).toInt()
        sheet.findViewById<View>(R.id.theme_gradient_preview)!!.background =
            TingTheme.hueGradient(ctx, dp(3f).toFloat(), horizontal = true)
        val current = TingTheme.current(ctx)

        val rippleValue = TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, rippleValue, true)

        for (theme in TingTheme.entries) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8f), dp(12f), dp(8f), dp(12f))
                if (rippleValue.resourceId != 0) setBackgroundResource(rippleValue.resourceId)
                isClickable = true
                isFocusable = true
            }

            val swatches = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            theme.swatches.forEachIndexed { index, color ->
                val swatch = View(ctx)
                swatch.background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(color)
                }
                swatches.addView(
                    swatch,
                    LinearLayout.LayoutParams(dp(22f), dp(22f)).apply {
                        if (index > 0) marginStart = -dp(7f)
                    }
                )
            }
            row.addView(swatches)

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(12f) }
            }
            val nameView = TextView(ctx).apply {
                text = theme.displayName
                textSize = 16f
                setTextColor(
                    com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                        ctx, MaterialR.attr.colorOnSurface, 0xFF1C1917.toInt()
                    )
                )
            }
            val hintView = TextView(ctx).apply {
                text = theme.hint
                textSize = 12f
                setTextColor(
                    com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                        ctx, MaterialR.attr.colorOnSurfaceVariant, 0xFF575361.toInt()
                    )
                )
            }
            textCol.addView(nameView)
            textCol.addView(hintView)
            row.addView(textCol)

            val dot = View(ctx)
            dot.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                if (theme == current) {
                    setColor(
                        com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                            ctx, AppCompatR.attr.colorPrimary, 0xFF6B4EFF.toInt()
                        )
                    )
                } else {
                    setColor(android.graphics.Color.TRANSPARENT)
                    setStroke(
                        dp(2f),
                        com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                            ctx, MaterialR.attr.colorOutline, 0xFFC7C4D4.toInt()
                        )
                    )
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(20f), dp(20f)))

            row.setOnClickListener {
                if (theme == current) {
                    dialog.dismiss()
                    return@setOnClickListener
                }
                TingConfig.setAppTheme(ctx, theme.id)
                // 记录被点击行的屏幕中心坐标：recreate 后新首帧以此为圆心做圆形揭示
                val loc = IntArray(2)
                row.getLocationOnScreen(loc)
                ThemeRevealAnimator.arm(ctx, loc[0] + row.width / 2, loc[1] + row.height / 2)
                dialog.dismiss()
                requireActivity().recreate()
            }
            list.addView(row)
        }

        TingLiquidGlassDialog.applyGlass(dialog)
        dialog.show()
    }

    // ------------------------- 界面风格 -------------------------

    /**
     * 界面风格选择对话框：风笺 / 液态玻璃。
     * 选择后写入 TingConfig 并 recreate（规格在页面创建时读取）。
     */
    private fun showUiStyleDialog() {
        val context = requireContext()
        val current = UiStyle.current(context)
        val styles = UiStyle.entries
        val density = resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density).toInt()
        var checked = styles.indexOf(current).coerceAtLeast(0)

        TingGlassBlur.load(context)
        // 取消 / 点击外部关闭时回滚模糊半径（滑块本身就是即时预览）
        val originalBlur = TingGlassBlur.chromeDp
        var applied = false

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24f), dp(4f), dp(24f), 0)
        }
        val group = RadioGroup(context).apply {
            orientation = RadioGroup.VERTICAL
        }
        styles.forEachIndexed { index, style ->
            val fallback = style == UiStyle.LIQUID_GLASS && Build.VERSION.SDK_INT < 31
            group.addView(RadioButton(context).apply {
                id = View.generateViewId()
                tag = index
                text = if (fallback) {
                    "${style.displayName}（当前系统将回退半透明）"
                } else {
                    style.displayName
                }
                isChecked = index == checked
            })
        }
        content.addView(group)

        // 液态玻璃模糊半径：仅在选中液态玻璃时展开，切换选项带进入/退出动画
        val blurLabel = TextView(context).apply {
            text = "玻璃模糊半径 ${TingGlassBlur.chrome().roundToInt()}dp"
            textSize = 13f
            setTextColor(
                com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                    context, MaterialR.attr.colorOnSurface, 0xFF1B1C1D.toInt()
                )
            )
            setPadding(0, dp(10f), 0, 0)
        }
        val blurSlider = Slider(context).apply {
            valueFrom = 0f
            valueTo = TingGlassBlur.MAX_DP
            stepSize = 1f
            value = TingGlassBlur.chrome().coerceIn(0f, TingGlassBlur.MAX_DP)
            addOnChangeListener { _, value, _ ->
                blurLabel.text = "玻璃模糊半径 ${value.roundToInt()}dp"
                TingGlassBlur.setChrome(context, value)
            }
        }
        val blurHint = TextView(context).apply {
            text = "拖动即时生效：数值越大，背景模糊越强（0dp 为不模糊）；" +
                "初始值 ${TingGlassBlur.DEFAULT_CHROME_DP.roundToInt()}dp。"
            textSize = 12f
            setTextColor(
                com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                    context, MaterialR.attr.colorOnSurfaceVariant, 0xFF5A6068.toInt()
                )
            )
        }
        val blurBlock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(blurLabel)
            addView(blurSlider)
            addView(blurHint)
            // 「恢复默认」按钮暂不提供，需要时取消下面注释即可
            // addView(com.google.android.material.button.MaterialButton(context).apply {
            //     text = "恢复默认（${TingGlassBlur.DEFAULT_CHROME_DP.roundToInt()}dp）"
            //     setOnClickListener {
            //         blurSlider.value = TingGlassBlur.DEFAULT_CHROME_DP
            //         blurLabel.text =
            //             "玻璃模糊半径 ${TingGlassBlur.DEFAULT_CHROME_DP.roundToInt()}dp"
            //         TingGlassBlur.setChrome(context, TingGlassBlur.DEFAULT_CHROME_DP)
            //     }
            // })
            visibility = if (current == UiStyle.LIQUID_GLASS) View.VISIBLE else View.GONE
        }
        content.addView(blurBlock)

        group.setOnCheckedChangeListener { _, id ->
            checked = (group.findViewById<RadioButton>(id)?.tag as? Int) ?: checked
            val show = styles.getOrNull(checked) == UiStyle.LIQUID_GLASS
            val target = if (show) View.VISIBLE else View.GONE
            if (blurBlock.visibility != target) {
                TransitionManager.beginDelayedTransition(
                    content,
                    AutoTransition().setDuration(180)
                )
                blurBlock.visibility = target
            }
        }
        content.addView(TextView(context).apply {
            text = "液态玻璃使用 Backdrop 实时模糊与折射：需要 Android 12（API 31）及以上，" +
                "折射效果需要 Android 13（API 33）及以上，低版本自动回退为半透明玻璃 Dock。" +
                "卡片样式仍由「卡片样式」入口独立控制。"
            textSize = 12f
            setTextColor(
                com.dreamct.tingfeng.ui.home.CardStyleEngine.themeColor(
                    context, MaterialR.attr.colorOnSurfaceVariant, 0xFF5A6068.toInt()
                )
            )
            setPadding(0, dp(4f), 0, 0)
        })

        MaterialAlertDialogBuilder(context)
            .setTitle("界面风格")
            .setView(content)
            .setNegativeButton("取消", null)
            .setPositiveButton("应用") { _, _ ->
                applied = true
                val selected = styles.getOrNull(checked) ?: return@setPositiveButton
                if (selected == current) return@setPositiveButton
                TingConfig.setUiStyle(context, selected.id)
                if (selected == UiStyle.LIQUID_GLASS && Build.VERSION.SDK_INT < 31) {
                    Toast.makeText(
                        context,
                        "当前系统低于 Android 12，液态玻璃将回退为半透明样式",
                        Toast.LENGTH_LONG
                    ).show()
                }
                requireActivity().recreate()
            }
            .setOnDismissListener {
                if (!applied) TingGlassBlur.restoreChrome(context, originalBlur)
            }
            .show()
    }

    // ------------------------- 通知过滤面板 -------------------------

    /**
     * 通知过滤配置面板：屏蔽指定应用 / 关键词屏蔽。
     * 配置持久化到 [TingConfig]，服务每次收到通知时实时读取，改动即时生效。
     */
    private fun showFilterBottomSheet() {
        val ctx = requireContext()
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val sheet = layoutInflater.inflate(R.layout.bottom_sheet_settings, null)
        dialog.setContentView(sheet)
        dialog.behavior.state =
            com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED

        val blocked = TingConfig.blockedPackages(ctx).toMutableSet()
        // 兼容历史数据：旧版本误把应用名（如 "Shell"）写入包名列表，
        // 包名必然包含 '.'，这里清掉这些无效项，避免列表出现重复应用
        val invalidEntries = blocked.filterNot { it.contains('.') }
        if (invalidEntries.isNotEmpty()) {
            blocked.removeAll(invalidEntries.toSet())
            TingConfig.setBlockedPackages(ctx, blocked)
        }
        val keywords = TingConfig.blockedKeywords(ctx).toMutableSet()

        val blockedList = sheet.findViewById<FlowLayout>(R.id.layout_blocked_list)!!
        val emptyBlocked = sheet.findViewById<TextView>(R.id.txt_empty_blocked_apps)!!
        val contentBlocked = sheet.findViewById<View>(R.id.content_blocked_apps)!!
        val iconBlocked = sheet.findViewById<ImageView>(R.id.icon_blocked_apps)!!

        val keywordsList = sheet.findViewById<FlowLayout>(R.id.layout_keywords_list)!!
        val emptyKeywords = sheet.findViewById<TextView>(R.id.txt_empty_keywords)!!
        val contentKeywords = sheet.findViewById<View>(R.id.content_keywords)!!
        val iconKeywords = sheet.findViewById<ImageView>(R.id.icon_keywords)!!
        val input = sheet.findViewById<com.google.android.material.textfield.TextInputEditText>(
            R.id.et_keyword
        )!!

        fun beginSheetTransition() {
            val scope = (sheet.rootView as? ViewGroup) ?: (sheet as ViewGroup)
            val transition = androidx.transition.AutoTransition().apply { duration = 220 }
            TransitionManager.beginDelayedTransition(scope, transition)
        }

        // 标签列表使用局部布局动画：增删只影响对应标签，不再整块面板淡出淡入。
        // 关闭父级层级动画：否则会把面板祖先一起纳入布局动画，
        // 与 BottomSheetBehavior 的贴底定位冲突，导致整个面板跳到屏幕顶部。
        fun createChipTransition(): android.animation.LayoutTransition =
            android.animation.LayoutTransition().apply {
                setDuration(android.animation.LayoutTransition.APPEARING, 180L)
                setDuration(android.animation.LayoutTransition.DISAPPEARING, 140L)
                setDuration(android.animation.LayoutTransition.CHANGING, 180L)
                setAnimateParentHierarchy(false)
            }

        blockedList.layoutTransition = createChipTransition()
        keywordsList.layoutTransition = createChipTransition()

        fun toggleSection(content: View, icon: ImageView) {
            val expand = content.visibility == View.GONE
            beginSheetTransition()
            content.visibility = if (expand) View.VISIBLE else View.GONE
            icon.animate().rotation(if (expand) 180f else 0f).setDuration(220L).start()
        }

        /** 批量重建标签（选择应用后）：关闭局部动画，避免所有标签一起闪烁 */
        fun refreshBlockedRows() {
            val transition = blockedList.layoutTransition
            blockedList.layoutTransition = null
            blockedList.removeAllViews()
            if (blocked.isEmpty()) {
                emptyBlocked.visibility = View.VISIBLE
                blockedList.visibility = View.GONE
            } else {
                emptyBlocked.visibility = View.GONE
                blockedList.visibility = View.VISIBLE
                for (pkg in blocked.sorted()) {
                    val appName = try {
                        ctx.packageManager.getApplicationLabel(
                            ctx.packageManager.getApplicationInfo(pkg, 0)
                        ).toString()
                    } catch (e: Exception) {
                        pkg
                    }
                    blockedList.addView(createFilterChip(ctx, appName) { chip ->
                        blocked.remove(pkg)
                        TingConfig.setBlockedPackages(ctx, blocked)
                        // 只移除当前标签：局部消失动画，不影响其他标签
                        blockedList.removeView(chip)
                        if (blocked.isEmpty()) {
                            emptyBlocked.visibility = View.VISIBLE
                            blockedList.visibility = View.GONE
                        }
                    })
                }
            }
            blockedList.layoutTransition = transition
        }

        /** 批量重建标签（初始化）：关闭局部动画 */
        fun refreshKeywordRows() {
            val transition = keywordsList.layoutTransition
            keywordsList.layoutTransition = null
            keywordsList.removeAllViews()
            if (keywords.isEmpty()) {
                emptyKeywords.visibility = View.VISIBLE
                keywordsList.visibility = View.GONE
            } else {
                emptyKeywords.visibility = View.GONE
                keywordsList.visibility = View.VISIBLE
                for (kw in keywords.sorted()) {
                    keywordsList.addView(createFilterChip(ctx, kw) { chip ->
                        keywords.remove(kw)
                        TingConfig.setBlockedKeywords(ctx, keywords)
                        keywordsList.removeView(chip)
                        if (keywords.isEmpty()) {
                            emptyKeywords.visibility = View.VISIBLE
                            keywordsList.visibility = View.GONE
                        }
                    })
                }
            }
            keywordsList.layoutTransition = transition
        }

        sheet.findViewById<View>(R.id.header_blocked_apps).setOnClickListener {
            toggleSection(contentBlocked, iconBlocked)
        }
        sheet.findViewById<View>(R.id.header_keywords).setOnClickListener {
            toggleSection(contentKeywords, iconKeywords)
        }

        sheet.findViewById<View>(R.id.btn_block_app).setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val known = runCatching {
                    AppDatabase.getInstance(ctx).notifyDao().getKnownApps()
                }.getOrDefault(emptyList())
                val merged = LinkedHashMap<String, String>()
                blocked.forEach { pkg -> merged[pkg] = pkg }
                known.forEach { row -> merged[row.pkg] = row.name }
                val items = merged.entries
                    .sortedBy { it.value.lowercase() }
                    .map { it.key to it.value }
                if (items.isEmpty()) {
                    Toast.makeText(
                        ctx,
                        "暂无可选应用（应用发出通知后会出现在这里，不需要额外权限）",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }
                val names = items.map { it.second }.toTypedArray()
                val checked = items.map { it.first in blocked }.toBooleanArray()
                MaterialAlertDialogBuilder(ctx)
                    .setTitle("选择要屏蔽的应用")
                    .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                        // 屏蔽名单存的是包名（items[which].first），不是展示用的应用名
                        if (isChecked) blocked.add(items[which].first)
                        else blocked.remove(items[which].first)
                    }
                    .setPositiveButton("确定") { _, _ ->
                        TingConfig.setBlockedPackages(ctx, blocked)
                        refreshBlockedRows()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }

        sheet.findViewById<View>(R.id.btn_add_keyword).setOnClickListener {
            val kw = input.text?.toString()?.trim().orEmpty()
            when {
                kw.isEmpty() -> Toast.makeText(ctx, "请输入关键词", Toast.LENGTH_SHORT).show()
                keywords.any { it.equals(kw, ignoreCase = true) } ->
                    Toast.makeText(ctx, "关键词已存在", Toast.LENGTH_SHORT).show()
                else -> {
                    keywords.add(kw)
                    TingConfig.setBlockedKeywords(ctx, keywords)
                    input.setText("")
                    // 只追加新标签：局部出现动画，其他标签保持不动
                    emptyKeywords.visibility = View.GONE
                    keywordsList.visibility = View.VISIBLE
                    val chip = createFilterChip(ctx, kw) { removed ->
                        keywords.remove(kw)
                        TingConfig.setBlockedKeywords(ctx, keywords)
                        keywordsList.removeView(removed)
                        if (keywords.isEmpty()) {
                            emptyKeywords.visibility = View.VISIBLE
                            keywordsList.visibility = View.GONE
                        }
                    }
                    // 按排序插入，保持标签顺序稳定
                    val sortedIndex = keywords.sorted().indexOf(kw)
                    keywordsList.addView(
                        chip,
                        sortedIndex.coerceIn(0, keywordsList.childCount)
                    )
                }
            }
        }

        refreshBlockedRows()
        refreshKeywordRows()
        // 面板内的屏蔽/关键词改动在关闭后同步回设置页摘要
        dialog.setOnDismissListener { configVersion.intValue++ }

        // 键盘弹出时把面板内容区垫高到键盘上方，并滚动到关键词输入框：
        // Material 的 BottomSheetDialog 只处理系统栏 insets，不处理 IME，
        // 面板高度不收缩时底部的关键词输入框会被键盘整块遮住。
        val scroll = sheet as NestedScrollView
        dialog.setOnShowListener {
            val decor = dialog.window?.decorView ?: return@setOnShowListener
            ViewCompat.setOnApplyWindowInsetsListener(decor) { _, insets ->
                val ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                if (scroll.paddingBottom != ime) {
                    scroll.setPadding(0, 0, 0, ime)
                    if (ime > 0) {
                        scroll.doOnNextLayout {
                            input.requestRectangleOnScreen(
                                Rect(0, 0, input.width, input.height),
                                true
                            )
                        }
                    }
                }
                insets
            }
        }

        TingLiquidGlassDialog.applyGlass(dialog)
        dialog.show()
    }

    /**
     * 通知过滤面板中的可删除标签：文字 + 警告色叉号，按钮样式描边。
     *
     * 宽度随内容自适应；叉号颜色取主题 colorError（警告色），
     * 主题中不存在时回退为红色。超长内容由 TextView 省略，
     * 外层 FlowLayout 负责在一行装不下时换行。
     */
    private fun createFilterChip(
        context: android.content.Context,
        text: String,
        onRemove: (View) -> Unit
    ): View {
        val density = resources.displayMetrics.density
        fun dp(value: Float): Int = (value * density).toInt()

        val outlineColor =
            TingView.color(context, MaterialR.attr.colorOutline, 0xFFC7C4D4.toInt())
        val errorColor =
            TingView.color(context, AppCompatR.attr.colorError, 0xFFFF0000.toInt())
        val textColor =
            TingView.color(context, MaterialR.attr.colorOnSurface, 0xFF1C1917.toInt())

        val chip = com.google.android.material.card.MaterialCardView(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8f)
                bottomMargin = dp(8f)
            }
            cardElevation = 0f
            radius = dp(16f).toFloat()
            strokeWidth = dp(1f)
            setStrokeColor(ColorStateList.valueOf(outlineColor))
            setCardBackgroundColor(Color.TRANSPARENT)
            // 只有右侧叉号可点击，标签本身不响应点击
            isClickable = false
            isFocusable = false
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(6f), dp(6f), dp(6f))
        }

        val label = TextView(context).apply {
            this.text = text
            textSize = 14f
            setTextColor(textColor)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            // 预留面板内边距 + 叉号宽度，保证超长内容先省略、叉号始终可见且不越界
            maxWidth = (resources.displayMetrics.widthPixels -
                    dp(16f) * 4 - dp(8f) - dp(18f) - dp(26f))
                .coerceAtLeast(dp(96f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val ripple = TypedValue()
        context.theme.resolveAttribute(
            android.R.attr.selectableItemBackgroundBorderless,
            ripple,
            true
        )
        val close = ImageView(context).apply {
            setImageResource(R.drawable.close)
            setColorFilter(errorColor, android.graphics.PorterDuff.Mode.SRC_IN)
            contentDescription = "移除 $text"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            if (ripple.resourceId != 0) setBackgroundResource(ripple.resourceId)
            layoutParams = LinearLayout.LayoutParams(dp(24f), dp(24f)).apply {
                marginStart = dp(2f)
            }
            setOnClickListener { onRemove(chip) }
        }

        content.addView(label)
        content.addView(close)
        chip.addView(content)
        return chip
    }

    // ------------------------- 服务监控 -------------------------

    /** onResume 时刷新开关真实状态（权限 + 服务连接 + 手动暂停标志）。 */
    private fun refreshServiceSwitchState() {
        serviceConnected.value = isNotificationServiceEnabled() && Ting.isConnected &&
                !TingConfig.servicePaused(requireContext())
    }

    /** 处理用户手动切换开关的操作（含异步状态检查和失败自动回滚） */
    private fun handleServiceSwitchChange(isChecked: Boolean) {
        if (isChecked) {
            // 用户尝试打开：解除持久化的暂停标志
            TingConfig.setServicePaused(requireContext(), false)
            if (!isNotificationServiceEnabled()) {
                serviceConnected.value = false
                showPermissionDialog()
            } else {
                lifecycleScope.launch {
                    val success = performBindWithRetry()
                    if (success) {
                        serviceConnected.value = true
                        Toast.makeText(requireContext(), "服务已启动", Toast.LENGTH_SHORT).show()
                    } else {
                        serviceConnected.value = false
                        Toast.makeText(
                            requireContext(),
                            "服务启动失败，请尝试重启应用或重新授权",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        } else {
            TingConfig.setServicePaused(requireContext(), true)
            serviceConnected.value = false
            Toast.makeText(requireContext(), "服务监控已暂停", Toast.LENGTH_SHORT).show()
        }
    }

    /** 执行绑定逻辑，带重试和强力重连机制 */
    private suspend fun performBindWithRetry(): Boolean {
        return withContext(Dispatchers.Main) {
            Ting.bindNotificationService(requireContext())
            if (waitForConnection(2000)) return@withContext true

            try {
                Ting.toggleNotificationListenerService(requireContext())
            } catch (e: Exception) {
                Log.e(tag, "强力重连异常", e)
            }
            if (waitForConnection(3000)) return@withContext true

            false
        }
    }

    private suspend fun waitForConnection(timeoutMs: Long): Boolean {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (Ting.isConnected) return true
            delay(200)
        }
        return false
    }

    private fun isNotificationServiceEnabled(): Boolean =
        hasNotificationAccessPermission(requireContext())

    private fun showPermissionDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("需要通知访问权限")
            .setMessage("此功能需要访问通知的权限。请点击确定前往设置页面开启权限。")
            .setPositiveButton("确定") { _, _ ->
                startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            }
            .setNegativeButton("取消") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        refreshServiceSwitchState()
        // 恢复状态栏图标外观（按顶栏色自适应，覆盖其他页面对窗口的临时改动）
        applyStatusBarIconAppearance(
            requireActivity().window,
            requireActivity().window.decorView,
            TingView.surface(requireContext())
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        composeView = null
    }
}
