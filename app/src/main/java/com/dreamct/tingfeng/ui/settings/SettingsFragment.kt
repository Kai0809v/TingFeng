package com.dreamct.tingfeng.ui.settings

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.transition.TransitionManager
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.data.UserListActivity
import com.dreamct.tingfeng.databinding.FragmentSettingsBinding
import com.dreamct.tingfeng.service.Ting
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.Author
import com.dreamct.tingfeng.ui.animation.ThemeRevealAnimator
import com.dreamct.tingfeng.ui.components.TingLiquidGlassDialog
import com.dreamct.tingfeng.ui.components.TingLiquidGlassPageInstaller
import com.dreamct.tingfeng.ui.components.TingLiquidGlassTopBar
import com.dreamct.tingfeng.ui.design.TingHeaderVariant
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.UiStyle
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.home.CardStyleEngine
import com.dreamct.tingfeng.ui.home.ComposeNotificationPanel
import com.dreamct.tingfeng.ui.home.NotificationCardView
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.ui.theme.TingTheme
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.hasNotificationAccessPermission
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.R as MaterialR
import androidx.appcompat.R as AppCompatR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment(), TopBarAnimatable {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val tag = "SettingsFragment"
    private var isSettingServiceSwitch = false // 防止程序设置触发监听器

    /** 使用提示对话框展示的文案（由 SettingsViewModel 提供） */
    private var tipsMessage: String = ""

    // 状态栏高度（systemBars.top，含挖孔）：顶栏负 margin 越界延伸进状态栏区域
    private var statusBarTop = 0
    private lateinit var styleSpec: TingStyleSpec

    /** 液态玻璃下折叠面板的高度动画；按 View 记录，连续点击时取消上一段动画 */
    private val collapsibleAnimators = mutableMapOf<View, ValueAnimator>()
    private val collapsibleTokens = mutableMapOf<View, Int>()

    // 顶栏玻璃共享采样层（页面内容 + 背景）
    private val liquidBackdrop = mutableStateOf<LayerBackdrop?>(null)
    private val liquidOrigin = mutableStateOf(Offset.Zero)

    private val appWallpaperPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || !isAdded) return@registerForActivityResult
        val canPersist = runCatching {
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.isSuccess
        if (!canPersist) {
            Toast.makeText(requireContext(), "无法保留图片访问权限，请重新选择图片", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        TingConfig.setAppWallpaperUri(requireContext(), uri.toString())
        TingConfig.setAppWallpaperEnabled(requireContext(), true)
        _binding?.let { currentBinding ->
            currentBinding.appWallpaperSwitch.isChecked = true
            AppWallpaperApplier.loadPreview(requireActivity(), uri, currentBinding.appWallpaperPreview)
            currentBinding.appWallpaperStatus.text = "已选择图片，点击可更换"
        }
        updateWallpaperSourceControls(animate = true)
        AppWallpaperApplier.applyConfigured(requireActivity(), Runnable {
            refreshWallpaperSettingsFromConfig()
            refreshStylePreview()
        })
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // ViewModel 仅提供运行提示文案
        val settingsViewModel = ViewModelProvider(this)[SettingsViewModel::class.java]

        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        styleSpec = TingStyleSpec.current(requireContext())

        // 液态玻璃：页面滚动内容包进 layerBackdrop，供顶栏玻璃实时采样
        if (styleSpec.glassChrome && Build.VERSION.SDK_INT >= 31) {
            TingLiquidGlassPageInstaller.install(
                binding.root,
                binding.settingsScroll,
                liquidBackdrop,
                liquidOrigin
            )
        }

        // 顶栏：按界面风格选择透明/玻璃/实心材质，保留越界与入场动画
        setupTopBar()
        applyCardSurfaces()

        // 状态栏图标颜色按顶栏背景自适应（暗色主题顶栏为深色 → 浅色图标）
        applyStatusBarIconAppearance(
            requireActivity().window,
            requireActivity().window.decorView,
            binding.settingsTopBar
        )

        // ******************************* 组件方法 ******************************************
        // 使用提示：对话框展示运行提示文案（原页面末尾文字移入弹窗）
        binding.btnTips.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("使用提示")
                .setMessage(tipsMessage)
                .setPositiveButton("知道了", null)
                .show()
        }

        // 关于：跳转作者信息页
        binding.btnInfo.setOnClickListener {
            startActivity(Intent(requireActivity(), Author::class.java))
        }

        // 版本号：运行时从包信息读取，不在布局里写死
        binding.aboutVersion.text = runCatching {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0).versionName
        }.getOrNull().orEmpty()

        // 主题设置：底部面板选择应用全局配色；入口摘要实时显示当前主题名
        binding.themeSelection.text = TingTheme.current(requireContext()).displayName
        binding.themeSetting.setOnClickListener { showThemeBottomSheet() }

        // 界面风格：风笺 / 液态玻璃（液态玻璃需 Android 12+ 的实时模糊）
        setupUiStyleSection()

        // ------------------------- 壁纸背景（应用内壁纸） -------------------------
        // 选取图片作为应用背景；「壁纸不透明度」滑块仅在启用时展开显示。
        val appWallpaperEnabled = TingConfig.appWallpaperEnabled(requireContext()) &&
                !TingConfig.appWallpaperUri(requireContext()).isNullOrBlank()
        binding.appWallpaperSwitch.isChecked = appWallpaperEnabled
        val appWallpaperUri = TingConfig.appWallpaperUri(requireContext())
        if (appWallpaperUri.isNullOrBlank()) {
            binding.appWallpaperStatus.text = "尚未选择图片"
        } else {
            binding.appWallpaperStatus.text = "已选择图片，点击可更换"
            runCatching {
                AppWallpaperApplier.loadPreview(
                    requireActivity(),
                    android.net.Uri.parse(appWallpaperUri),
                    binding.appWallpaperPreview
                )
            }
        }
        updateWallpaperSourceControls()

        binding.appWallpaperSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && TingConfig.appWallpaperUri(requireContext()).isNullOrBlank()) {
                binding.appWallpaperSwitch.isChecked = false
                appWallpaperPicker.launch(arrayOf("image/*"))
                return@setOnCheckedChangeListener
            }
            TingConfig.setAppWallpaperEnabled(requireContext(), isChecked)
            updateWallpaperSourceControls(animate = true)
            AppWallpaperApplier.applyConfigured(requireActivity(), Runnable {
                refreshWallpaperSettingsFromConfig()
            })
        }
        binding.appWallpaperSelect.setOnClickListener {
            appWallpaperPicker.launch(arrayOf("image/*"))
        }

        // 初始化透明度滑杆（0~1 连续，无刻度点）；系统壁纸与应用内壁纸共用
        binding.wallpaperAlphaSlider.value = TingConfig.wallpaperAlpha(requireContext())
        updateAlphaText(binding.wallpaperAlphaSlider.value)
        binding.wallpaperAlphaSlider.addOnChangeListener { _, value, fromUser ->
            updateAlphaText(value)
            if (fromUser) {
                TingConfig.setWallpaperAlpha(requireContext(), value)
                AppWallpaperApplier.applyConfigured(requireActivity())
            }
        }

        // ------------------------- 卡片样式（通知卡片个性化） -------------------------
        setupCardStyleSection()

        // ------------------------- 通知过滤（高级设置入口） -------------------------
        setupFilterEntry()

        // ------------------------- 卡片详情样式（抽屉 / 对话框） -------------------------
        setupDetailStyleSection()

        // ------------------------- 服务监控（由 Home 顶栏迁移） -------------------------
        // 注册监听器前先武装防护标志：导航返回时系统会在 onResume 之前恢复视图状态
        // （开关被重设为离开时的值并触发监听器），若不屏蔽会被误判为用户操作，
        // 导致重复执行绑定流程并弹出"服务已启动" Toast。
        // 标志由 onResume 中的 refreshServiceSwitchState() 解除。
        isSettingServiceSwitch = true
        binding.serviceSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isSettingServiceSwitch) {
                return@setOnCheckedChangeListener
            }
            handleServiceSwitchChange(isChecked)
        }

        // ------------------------- 高级设置（由原 DevSettings 迁移） -------------------------
        // 通知设置：功能后续实现
        binding.notificationSwitch.setOnCheckedChangeListener { _, isChecked ->
            // TODO: 实现应用内通知开关
        }

        // 自动重启开关
        binding.configSwitch.isChecked = TingConfig.shouldRestart(requireContext())
        binding.configSwitch.setOnCheckedChangeListener { _, isChecked ->
            TingConfig.setShouldRestart(requireContext(), isChecked)
            Log.d(tag, "重启开关状态：$isChecked")
        }

        // 自动更新：功能后续实现
        binding.autoUpdateSwitch.setOnCheckedChangeListener { _, isChecked ->
            // TODO: 实现自动更新检查
        }

        // 清除记录：确认后异步删除所有通知记录
        binding.notificationData.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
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
        }

        // 数据使用：跳转用户列表
        binding.dataUsage.setOnClickListener {
            startActivity(Intent(requireActivity(), UserListActivity::class.java))
        }

        // 权限管理：跳转系统通知访问权限设置
        binding.permission.setOnClickListener {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        }

        // 运行提示文案
        settingsViewModel.text.observe(viewLifecycleOwner) { tipsMessage = it }

        // 注意：本页顶栏负 margin 越界延伸进状态栏，禁止整树 alpha 淡入
        // （alpha<1 时整树离屏合成透出底层壁纸，状态栏区域闪壁纸色），
        // 原 180ms 整树淡入已随顶栏加入而移除。

        // Dock 切页触发的顶栏入场动画：视图创建晚于切页回调时在此领取待播动画
        if (consumePendingTopBarEntranceFromActivity()) playTopBarEntrance()

        return binding.root
    }

    // ------------------------- 顶栏（统计页/主页同款圆角卡片） -------------------------

    /**
     * 顶栏：悬浮圆角卡片，负 margin 越界延伸到状态栏后面（与统计页一致）。
     * 依赖从 fragment 根向上逐层关闭父容器裁剪（doOnAttach 中执行，覆盖
     * ViewPager2 横竖屏旋转等视图重建场景）；滚动内容经 settingsScroll 的
     * clipToPadding=false 滑到顶栏背后被遮住（顶栏在 FrameLayout 中后添加在上层）。
     */
    private fun setupTopBar() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            statusBarTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            applyTopBarGeometry()
            insets
        }
        binding.root.doOnAttach { v ->
            var parent = v.parent as? ViewGroup
            while (parent != null) {
                parent.clipChildren = false
                parent.clipToPadding = false
                parent = parent.parent as? ViewGroup
            }
            // ViewPager2 下视图 attach 可能错过首次 WindowInsets 分发（主页同类坑）：
            // 强制重分发一次（listener 会设置 statusBarTop 并重算几何）
            ViewCompat.requestApplyInsets(v)
            // 液态玻璃外壳把 pager 放进 Compose AndroidView 后，懒加载页面的
            // 首次分发可能仍被错过：attach 后下一帧主动补读一次根 insets
            v.post {
                ViewCompat.getRootWindowInsets(v)?.let { insets ->
                    statusBarTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
                    applyTopBarGeometry()
                }
            }
        }
        binding.root.doOnLayout { applyTopBarGeometry() }
    }

    /** 顶栏负 margin 越界 + 滚动内容顶部避让（insets 与布局就绪后都会重算） */
    private fun applyTopBarGeometry() {
        if (statusBarTop <= 0) return
        val lp = binding.settingsTopBar.layoutParams as FrameLayout.LayoutParams
        lp.topMargin = -statusBarTop
        val inset = if (styleSpec.header == TingHeaderVariant.GLASS && !styleSpec.glassChrome) {
            dp(12f)
        } else {
            0
        }
        lp.leftMargin = inset
        lp.rightMargin = inset
        binding.settingsTopBar.layoutParams = lp
        // 越界 padding 设在内部内容视图（CardView 的 setPadding 不可靠）
        val verticalPad = if (styleSpec.header == TingHeaderVariant.COMPACT) 10f else 14f
        binding.settingsTopBarContent.setPadding(
            dp(20f), statusBarTop + dp(verticalPad), dp(20f), dp(verticalPad)
        )
        val content = binding.settingsTopBarContent
        content.getChildAt(0)?.visibility =
            if (styleSpec.header == TingHeaderVariant.COMPACT) View.GONE else View.VISIBLE
        (content.getChildAt(1) as? TextView)?.apply {
            typeface = TingView.displayTypeface(requireContext())
            setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                when (styleSpec.header) {
                    TingHeaderVariant.EDITORIAL -> 30f
                    TingHeaderVariant.GLASS -> 26f
                    TingHeaderVariant.COMPACT -> 22f
                }
            )
        }
        applyTopBarChrome()
        binding.settingsTopBar.doOnLayout { bar ->
            // 顶栏顶边被负 margin 移出滚动容器上沿，按它在父坐标中的实际底边
            // 计算避让高度，避免多留出一个状态栏的空白
            binding.settingsScroll.setPadding(
                binding.settingsScroll.paddingLeft,
                bar.bottom - binding.settingsScroll.top + dp(8f),
                binding.settingsScroll.paddingRight,
                binding.settingsScroll.paddingBottom
            )
        }
    }

    /** 顶栏材质：风笺近乎实心融入背景，流光玻璃，风眼实心紧凑。 */
    private fun applyTopBarChrome() {
        val bar = binding.settingsTopBar
        val ctx = requireContext()
        val surface = TingView.surface(ctx)
        when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> {
                bar.setCardBackgroundColor(
                    Color.argb(0xF2, Color.red(surface), Color.green(surface), Color.blue(surface))
                )
                bar.strokeWidth = 0
                bar.radius = 0f
                bar.cardElevation = 0f
            }

            TingHeaderVariant.GLASS -> {
                if (styleSpec.glassChrome && Build.VERSION.SDK_INT >= 31) {
                    // 液态玻璃：整块顶栏改为 Compose 玻璃背景（真实模糊/折射）
                    bar.setCardBackgroundColor(Color.TRANSPARENT)
                    bar.strokeWidth = 0
                    bar.radius = 0f
                    bar.cardElevation = 0f
                    TingLiquidGlassTopBar.install(
                        bar, 26f, binding.settingsTopBarContent,
                        liquidBackdrop, liquidOrigin,
                        fullWidth = true
                    )
                } else {
                    bar.setCardBackgroundColor(
                        Color.argb(0xD9, Color.red(surface), Color.green(surface), Color.blue(surface))
                    )
                    bar.strokeWidth = dp(1f)
                    bar.strokeColor = Color.argb(0x59, 255, 255, 255)
                    bar.radius = dp(26f).toFloat()
                    bar.cardElevation = dp(5f).toFloat()
                }
            }

            TingHeaderVariant.COMPACT -> {
                bar.setCardBackgroundColor(surface)
                bar.strokeWidth = 0
                bar.radius = 0f
                bar.cardElevation = 0f
            }
        }
    }

    /** 统一设置页分组卡片：风格圆角 + 94% surface + 1dp 描边，去掉 Material 默认阴影。 */
    private fun applyCardSurfaces() {
        val content = binding.settingsScroll.getChildAt(0) as? ViewGroup ?: return
        val ctx = requireContext()
        val surface = TingView.surface(ctx)
        val outline = TingView.outlineVariant(ctx)
        for (index in 0 until content.childCount) {
            val child = content.getChildAt(index)
            if (child is MaterialCardView) {
                child.radius = dp(styleSpec.panelCornerDp).toFloat()
                child.cardElevation = 0f
                child.setCardBackgroundColor(
                    Color.argb(0xF2, Color.red(surface), Color.green(surface), Color.blue(surface))
                )
                child.strokeWidth = dp(1f)
                child.strokeColor = outline
            }
        }
    }

    /**
     * Dock 切页入场：顶栏从屏幕外（含越界的状态栏部分）滑回原位。
     * 只做 translationY 位移——卡片背景不透明，位移不会透出壁纸。
     */
    override fun playTopBarEntrance() {
        val bar = binding.settingsTopBar
        // 切页瞬间 fragment 视图可能仍 detach（holder 在缓存中），不能用
        // doOnLayout（布局分支跳过时回调永不触发、动画静默丢失）；
        // preDraw 每帧绘制前必触发，切页后首帧瞬移即生效（无闪烁）
        bar.doOnPreDraw {
            if (_binding == null) return@doOnPreDraw
            // 先瞬移到屏幕外（首帧绘制前生效），下一帧再滑回原位
            bar.translationY = -(bar.height + statusBarTop).toFloat()
            bar.post {
                if (_binding == null) return@post
                bar.animate().translationY(0f).setDuration(240L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
        }
    }

    /** 从 MainActivity 领取待播的顶栏入场动画（切页回调先于本页视图创建时） */
    private fun consumePendingTopBarEntranceFromActivity(): Boolean {
        val main = activity as? MainActivity ?: return false
        return main.consumePendingTopBarEntrance()
    }

    private fun dp(v: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    ).toInt()

    /**
     * 折叠面板的展开 / 收起动画。
     *
     * 风笺：沿用 TransitionManager（ChangeBounds + Fade）驱动整页重排。
     * 液态玻璃：设置页内容被包进 ComposeView 的 AndroidView，
     * ChangeBounds 无法跨 AndroidView 驱动布局动画（只剩 Fade 生效，
     * 面板会瞬间撑开），因此改为直接对目标 View 的高度做 ValueAnimator 动画。
     */
    private fun animateCollapsible(view: View, expand: Boolean) {
        if (!styleSpec.glassChrome) {
            TransitionManager.beginDelayedTransition(binding.root)
            view.visibility = if (expand) View.VISIBLE else View.GONE
            return
        }
        collapsibleAnimators.remove(view)?.cancel()
        val token = (collapsibleTokens[view] ?: 0) + 1
        collapsibleTokens[view] = token

        if (expand) {
            if (view.visibility == View.VISIBLE &&
                view.height > 0 &&
                view.layoutParams.height == ViewGroup.LayoutParams.WRAP_CONTENT
            ) {
                view.alpha = 1f
                return
            }
            view.visibility = View.VISIBLE
            view.alpha = 0f
            view.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            view.requestLayout()
            // 先完成一次布局拿到展开后的完整高度，再从 0 高度平滑展开
            view.post {
                if (_binding == null || collapsibleTokens[view] != token) return@post
                val targetHeight = view.height.coerceAtLeast(0)
                view.layoutParams.height = 0
                view.requestLayout()
                val animator = ValueAnimator.ofInt(0, targetHeight).apply {
                    duration = 220L
                    interpolator = DecelerateInterpolator(1.6f)
                    addUpdateListener { anim ->
                        view.layoutParams.height = anim.animatedValue as Int
                        view.alpha = anim.animatedFraction.coerceIn(0f, 1f)
                        view.requestLayout()
                    }
                    doOnEnd {
                        if (collapsibleTokens[view] != token) return@doOnEnd
                        view.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        view.alpha = 1f
                        view.requestLayout()
                        collapsibleAnimators.remove(view)
                    }
                }
                collapsibleAnimators[view] = animator
                animator.start()
            }
        } else {
            if (view.visibility != View.VISIBLE) return
            val startHeight = view.height.coerceAtLeast(0)
            val animator = ValueAnimator.ofInt(startHeight, 0).apply {
                duration = 180L
                interpolator = AccelerateInterpolator()
                addUpdateListener { anim ->
                    view.layoutParams.height = anim.animatedValue as Int
                    view.alpha = 1f - anim.animatedFraction
                    view.requestLayout()
                }
                doOnEnd {
                    if (collapsibleTokens[view] != token) return@doOnEnd
                    view.visibility = View.GONE
                    view.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    view.alpha = 1f
                    view.requestLayout()
                    collapsibleAnimators.remove(view)
                }
            }
            collapsibleAnimators[view] = animator
            animator.start()
        }
    }

    /** 更新透明度百分比显示 */
    private fun updateAlphaText(value: Float) {
        binding.wallpaperAlphaText.text = "${(value.coerceIn(0f, 1f) * 100f).toInt()}%"
    }

    /**
     * 展开/折叠「壁纸不透明度」滑块区。
     * @param animate 用户手势入口传 true 播放过渡；异步回调/初始化路径必须保持 false——
     * 动画播放中再次 beginDelayedTransition 会 cancel 前一个动画并把兄弟视图位置
     * 冻结在半途（实测「卡片样式」区块与滑块重叠且滚动不纠正）。
     * 可见性无变化时直接跳过，同样避免重复 begin 过渡。
     */
    private fun updateWallpaperSourceControls(animate: Boolean = false) {
        if (_binding == null) return
        val hasAppWallpaper = !TingConfig.appWallpaperUri(requireContext()).isNullOrBlank()
        val appActive = TingConfig.appWallpaperEnabled(requireContext()) && hasAppWallpaper
        val section = binding.wallpaperAlphaSection
        val target = if (appActive) View.VISIBLE else View.GONE
        if (section.visibility == target) return
        if (animate) {
            // 必须在 visibility 变更前调用：begin 时捕获起始状态，下一帧布局后捕获终态
            TransitionManager.beginDelayedTransition(binding.root)
        }
        section.visibility = target
    }

    private fun refreshWallpaperSettingsFromConfig() {
        val currentBinding = _binding ?: return
        val uri = TingConfig.appWallpaperUri(requireContext())
        // 与配置同值的 isChecked 赋值不会触发监听器，无回声
        currentBinding.appWallpaperSwitch.isChecked =
            TingConfig.appWallpaperEnabled(requireContext()) && !uri.isNullOrBlank()
        if (uri.isNullOrBlank()) {
            currentBinding.appWallpaperStatus.text = "尚未选择图片"
        }
        updateWallpaperSourceControls()
    }

    // ------------------------- 卡片样式（通知卡片个性化） -------------------------

    /** "卡片样式"面板是否展开 */
    private var cardStyleExpanded = false

    /** 卡片样式实时预览卡（复用 [NotificationCardView]，样式变化即时应用） */
    private var stylePreviewCard: NotificationCardView? = null
    private var stylePreviewCompose: ComposeView? = null
    private val stylePreviewVersion = mutableIntStateOf(0)

    /**
     * 折叠式"卡片样式"面板：单选样式类型（动态颜色 / 渐变配色 / 液态玻璃 /
     * 毛玻璃 / 自定义图片·开发中）；渐变配色选中时再展开预设色卡列表，
     * 色卡由扇形色板（[GradientSwatchView]）+ 配色名称组成，点击即选用。
     * 配置持久化到 [TingConfig]，由 [CardStyleEngine] 应用到通知卡片；
     * 每次配置变化都会经 [refreshHomeCards] 实时刷新主页卡片。
     */
    private fun setupCardStyleSection() {
        val context = requireContext()

        // 初始化单选状态、渐变色卡列表可见性与摘要文案
        val type = TingConfig.cardStyleType(context)
        binding.rbCardStyleDynamic.isChecked = type == CardStyleEngine.TYPE_DYNAMIC
        binding.rbCardStyleGradient.isChecked = type == CardStyleEngine.TYPE_GRADIENT
        binding.rbCardStyleLiquid.isChecked = type == CardStyleEngine.TYPE_LIQUID
        binding.rbCardStyleGlass.isChecked = type == CardStyleEngine.TYPE_GLASS
        binding.rbCardStyleCustom.isChecked = type == CardStyleEngine.TYPE_CUSTOM
        // 自定义图片样式尚未开发，选项禁用
        binding.rbCardStyleCustom.isEnabled = false
        binding.gradientList.visibility =
            if (type == CardStyleEngine.TYPE_GRADIENT) View.VISIBLE else View.GONE
        updateCardStyleSummary(type)

        // 展开 / 折叠（过渡动画 + 箭头旋转指示）
        binding.cardStyleHeader.setOnClickListener {
            cardStyleExpanded = !cardStyleExpanded
            animateCollapsible(binding.cardStylePanel, cardStyleExpanded)
            binding.cardStyleChevron.animate()
                .rotation(if (cardStyleExpanded) 180f else 0f)
                .setDuration(200L)
                .start()
        }

        // 单选保存
        binding.cardStyleGroup.setOnCheckedChangeListener { _, checkedId ->
            val newType = when (checkedId) {
                R.id.rb_card_style_gradient -> CardStyleEngine.TYPE_GRADIENT
                R.id.rb_card_style_liquid -> CardStyleEngine.TYPE_LIQUID
                R.id.rb_card_style_glass -> CardStyleEngine.TYPE_GLASS
                R.id.rb_card_style_custom -> CardStyleEngine.TYPE_CUSTOM
                else -> CardStyleEngine.TYPE_DYNAMIC
            }
            TingConfig.setCardStyleType(context, newType)
            // 渐变色卡列表在"渐变配色"选项正下方展开 / 折叠（过渡动画）
            animateCollapsible(
                binding.gradientList,
                newType == CardStyleEngine.TYPE_GRADIENT
            )
            updateCardStyleSummary(newType)
            refreshStylePreview()
            refreshHomeCards()
        }

        buildGradientCards()
        setupStylePreviewCard()
    }

    /**
     * 卡片样式配置变化后刷新主页已常驻的卡片：
     * ViewPager2 架构下主页视图不随切页销毁重建，样式改动必须主动重应用。
     */
    private fun refreshHomeCards() {
        (activity as? MainActivity)?.refreshHomeCards()
    }

    /** 构建实时预览卡：一张真实 [NotificationCardView]（构造时经 CardStyleEngine 应用当前样式） */
    private fun setupStylePreviewCard() {
        val container = binding.cardStylePreviewContainer
        container.removeAllViews()
        if (Build.VERSION.SDK_INT >= 31) {
            val context = requireContext()
            val host = ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            }
            container.addView(host, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            stylePreviewCompose = host
            stylePreviewCard = null
            host.setContent {
                ComposeNotificationPanel(
                    notifications = listOf(NotificationLog(
                        id = -1L,
                        time = System.currentTimeMillis(),
                        title = "通知标题预览",
                        content = "切换样式或壁纸，卡片效果即时更新。",
                        appName = "听风",
                        packageName = context.packageName
                    )),
                    scrollToTopRequest = 0,
                    styleVersion = stylePreviewVersion.intValue,
                    // 预览卡没有悬浮顶栏，关闭顶部裁剪线，避免圆角被削平
                    topClipDp = 0f,
                    // 卡片上方留出与下方对称的呼吸空间（面板高 = 卡片 108 + 12 × 2）
                    topInsetPx = (12f * context.resources.displayMetrics.density).toInt(),
                    onOpen = {}, onScroll = { _, _ -> },
                    modifier = Modifier
                        .height(132.dp)
                        // 预览底板跟着卡片一起收圆角，避免外方内圆
                        .clip(RoundedCornerShape(16.dp))
                )
            }
            return
        }
        stylePreviewCompose = null
        val card = NotificationCardView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            appIcon.setImageResource(R.mipmap.ic_launcher)
            titleText.text = "通知标题预览"
            timeText.text = "现在"
            contentText.text = "切换样式或壁纸，卡片效果即时更新。"
            isClickable = false
            isFocusable = false
        }
        container.addView(card)
        stylePreviewCard = card
    }

    /** 重新应用当前样式到预览卡（滑块拖动/样式切换/壁纸变化时调用） */
    private fun refreshStylePreview() {
        if (stylePreviewCompose != null) {
            stylePreviewVersion.intValue++
            return
        }
        stylePreviewCard?.let { CardStyleEngine.applyStyle(it) }
    }

    /** 构建渐变配色预设色卡：扇形色板 + 配色名称，点击选用并高亮 */
    private fun buildGradientCards() {
        val context = requireContext()
        val density = resources.displayMetrics.density
        val row = binding.gradientRow
        row.removeAllViews()

        CardStyleEngine.GRADIENT_PRESETS.forEach { preset ->
            val card = MaterialCardView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (96 * density).toInt(), (108 * density).toInt()
                ).apply { marginEnd = (12 * density).toInt() }
                radius = 14 * density
                cardElevation = 0f
                isClickable = true
                isFocusable = true
                tag = preset.id
            }

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            val swatch = GradientSwatchView(context).apply {
                colors = preset.colors
                layoutParams = LinearLayout.LayoutParams(
                    (48 * density).toInt(), (48 * density).toInt()
                )
            }
            val name = TextView(context).apply {
                text = preset.name
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(CardStyleEngine.themeColor(
                    context, androidx.appcompat.R.attr.colorPrimary, 0xFF415F91.toInt()
                ))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (8 * density).toInt() }
            }
            content.addView(swatch)
            content.addView(name)
            card.addView(content)

            card.setOnClickListener {
                TingConfig.setCardGradientId(context, preset.id)
                refreshGradientSelection()
                updateCardStyleSummary(CardStyleEngine.TYPE_GRADIENT)
                refreshStylePreview()
                refreshHomeCards()
            }
            row.addView(card)
        }
        refreshGradientSelection()
    }

    /** 按持久化配置刷新色卡选中态描边 */
    private fun refreshGradientSelection() {
        val context = requireContext()
        val selected = TingConfig.cardGradientId(context)
        val primary = CardStyleEngine.themeColor(
            context, androidx.appcompat.R.attr.colorPrimary, 0xFF415F91.toInt()
        )
        val density = resources.displayMetrics.density
        val row = binding.gradientRow
        for (i in 0 until row.childCount) {
            val card = row.getChildAt(i) as MaterialCardView
            val isSelected = card.tag == selected
            card.strokeWidth = ((if (isSelected) 2f else 1f) * density).toInt()
            card.strokeColor = if (isSelected) primary else 0x1F000000
        }
    }

    /** 摘要文案显示当前样式（渐变配色附带配色名称） */
    private fun updateCardStyleSummary(type: String) {
        val name = when (type) {
            CardStyleEngine.TYPE_GRADIENT ->
                "渐变 · ${CardStyleEngine.findPreset(TingConfig.cardGradientId(requireContext())).name}"
            CardStyleEngine.TYPE_LIQUID -> "液态玻璃"
            CardStyleEngine.TYPE_GLASS -> "毛玻璃"
            CardStyleEngine.TYPE_CUSTOM -> "自定义"
            else -> "动态颜色"
        }
        binding.cardStyleSummary.text = "当前：$name"
    }

    // ------------------------- 卡片详情样式（抽屉 / 对话框） -------------------------

    private fun setupDetailStyleSection() {
        updateDetailStyleSummary()
        binding.detailStyleEntry.setOnClickListener { showDetailStyleDialog() }
    }

    private fun updateDetailStyleSummary() {
        binding.detailStyleSummary.text =
            if (TingConfig.detailStyle(requireContext()) == TingConfig.DETAIL_STYLE_DIALOG) {
                "对话框型（屏幕居中弹出）"
            } else {
                "抽屉型（底部滑出）"
            }
    }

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
                updateDetailStyleSummary()
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // ------------------------- 通知过滤（屏蔽应用 / 关键词） -------------------------

    /** 高级设置中的"通知过滤"入口：点击弹出过滤配置面板 */
    private fun setupFilterEntry() {
        binding.filterEntry.setOnClickListener { showFilterBottomSheet() }
        updateFilterSummary()
    }

    /** 高级设置入口的摘要：展示当前已屏蔽的应用数 / 关键词数 */
    private fun updateFilterSummary() {
        val apps = TingConfig.blockedPackages(requireContext()).size
        val keywords = TingConfig.blockedKeywords(requireContext()).size
        binding.filterSummary.text = when {
            apps == 0 && keywords == 0 -> "屏蔽指定应用与关键词，命中即不记录"
            else -> "已屏蔽 $apps 个应用、$keywords 个关键词"
        }
    }

    /**
     * 主题选择面板（BottomSheetDialog，与通知过滤面板同款抽屉把手视觉）：
     * 按 [TingTheme] 枚举生成选项行——三色板预览（亮色调色板
     * primary/tertiary/secondary）+ 名称与说明 + 选中态圆点。
     * 点击选项保存配置并 recreate Activity 应用新配色：主题覆盖样式
     * （theme.applyStyle）只做加法不可撤销，必须重建 Activity 让主题
     * 从 manifest 重新解析后再叠加新主题的覆盖样式（见 [TingTheme.applyTo]）。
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
        // 面板顶部预览条：当前主题的三段色相渐变（与 Dock/顶栏同源）
        sheet.findViewById<View>(R.id.theme_gradient_preview)!!.background =
            TingTheme.hueGradient(ctx, dp(3f).toFloat(), horizontal = true)
        val current = TingTheme.current(ctx)

        // 选项行点击态：主题属性引用的 ripple drawable（resolveAttribute 转资源 id）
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

            // 三色板预览：相邻圆片重叠成扇形（与其他项目主题选择器同款样式）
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

            // 名称 + 说明（占满剩余宽度）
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
                    CardStyleEngine.themeColor(
                        ctx, MaterialR.attr.colorOnSurface, 0xFF1C1917.toInt()
                    )
                )
            }
            val hintView = TextView(ctx).apply {
                text = theme.hint
                textSize = 12f
                setTextColor(
                    CardStyleEngine.themeColor(
                        ctx, MaterialR.attr.colorOnSurfaceVariant, 0xFF575361.toInt()
                    )
                )
            }
            textCol.addView(nameView)
            textCol.addView(hintView)
            row.addView(textCol)

            // 选中态圆点：选中 = colorPrimary 实心；未选 = colorOutline 描边空心
            val dot = View(ctx)
            dot.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                if (theme == current) {
                    setColor(
                        CardStyleEngine.themeColor(
                            ctx, AppCompatR.attr.colorPrimary, 0xFF6B4EFF.toInt()
                        )
                    )
                } else {
                    setColor(android.graphics.Color.TRANSPARENT)
                    setStroke(
                        dp(2f),
                        CardStyleEngine.themeColor(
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
                // 记录被点击行的屏幕中心坐标：recreate 后新首帧以此为圆心
                // 做圆形揭示动画（见 ThemeRevealAnimator）
                val loc = IntArray(2)
                row.getLocationOnScreen(loc)
                ThemeRevealAnimator.arm(
                    ctx, loc[0] + row.width / 2, loc[1] + row.height / 2
                )
                dialog.dismiss()
                requireActivity().recreate()
            }
            list.addView(row)
        }

        TingLiquidGlassDialog.applyGlass(dialog)
        dialog.show()
    }

    // ------------------------- 界面风格（全局材质） -------------------------

    /** 「界面风格」入口：点击弹出单选对话框，选择后 recreate 应用新规格 */
    private fun setupUiStyleSection() {
        updateUiStyleSummary()
        binding.uiStyleSetting.setOnClickListener { showUiStyleDialog() }
    }

    /** 入口摘要：液态玻璃附带 API 门槛提示，低版本明确标注回退 */
    private fun updateUiStyleSummary() {
        val style = UiStyle.current(requireContext())
        binding.uiStyleSummary.text = when {
            style != UiStyle.LIQUID_GLASS -> style.displayName
            Build.VERSION.SDK_INT >= 31 -> "液态玻璃 · Android 12+"
            else -> "液态玻璃 · 半透明回退"
        }
    }

    /**
     * 界面风格选择对话框：
     *  - 风笺：现有纸感背景 + 透明顶栏 + 纯色 Dock；
     *  - 液态玻璃：圆角玻璃顶栏 + Backdrop 实时模糊/折射 Dock（API 31+，
     *    折射需 API 33+），低版本回退为半透明 Dock。
     * 选择后写入 TingConfig 并 recreate：规格在 Fragment 创建时读取，
     * 必须重建 Activity 才能让三页与 Dock 同时生效。
     */
    private fun showUiStyleDialog() {
        val context = requireContext()
        val current = UiStyle.current(context)
        val styles = UiStyle.entries
        val density = resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density).toInt()
        var checked = styles.indexOf(current).coerceAtLeast(0)

        // 自定义单选视图：MaterialAlertDialog 同时设置 message 与 singleChoiceItems
        // 时列表会被消息区吞掉，这里用 RadioGroup + 说明文字显式组合。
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
        group.setOnCheckedChangeListener { _, id ->
            checked = (group.findViewById<RadioButton>(id)?.tag as? Int) ?: checked
        }
        content.addView(group)
        content.addView(TextView(context).apply {
            text = "液态玻璃使用 Backdrop 实时模糊与折射：需要 Android 12（API 31）及以上，" +
                "折射效果需要 Android 13（API 33）及以上，低版本自动回退为半透明玻璃 Dock。" +
                "卡片样式仍由「卡片样式」入口独立控制。"
            textSize = 12f
            setTextColor(
                CardStyleEngine.themeColor(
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
            .show()
    }

    /**
     * 通知过滤配置面板（BottomSheetDialog，复用原主页入口的布局）：
     *  - 屏蔽指定应用：多选已安装可启动应用，选中的包名在服务记录通知时直接忽略；
     *  - 关键词屏蔽：标题或内容命中任一关键词（不区分大小写）即不记录。
     * 配置持久化到 [TingConfig]，[Ting] 服务每次收到通知时实时读取，改动即时生效。
     */
    private fun showFilterBottomSheet() {
        val ctx = requireContext()
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val sheet = layoutInflater.inflate(R.layout.bottom_sheet_settings, null)
        dialog.setContentView(sheet)
        dialog.behavior.state =
            com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED

        // getStringSet 返回值不可直接修改，必须复制
        val blocked = TingConfig.blockedPackages(ctx).toMutableSet()
        val keywords = TingConfig.blockedKeywords(ctx).toMutableSet()

        val blockedList = sheet.findViewById<LinearLayout>(R.id.layout_blocked_list)!!
        val emptyBlocked = sheet.findViewById<TextView>(R.id.txt_empty_blocked_apps)!!
        val contentBlocked = sheet.findViewById<View>(R.id.content_blocked_apps)!!
        val iconBlocked = sheet.findViewById<ImageView>(R.id.icon_blocked_apps)!!

        val keywordsList = sheet.findViewById<LinearLayout>(R.id.layout_keywords_list)!!
        val emptyKeywords = sheet.findViewById<TextView>(R.id.txt_empty_keywords)!!
        val contentKeywords = sheet.findViewById<View>(R.id.content_keywords)!!
        val iconKeywords = sheet.findViewById<ImageView>(R.id.icon_keywords)!!
        val input = sheet.findViewById<com.google.android.material.textfield.TextInputEditText>(
            R.id.et_keyword
        )!!

        val pad = (12f * resources.displayMetrics.density).toInt()

        /** sheet 布局变化的统一过渡：作用域必须取 dialog 窗口 decorView（sheet.rootView）。
         *  若只作用于 sheet 根，卡片高度动画期间 sheet 自身高度（wrap_content）在
         *  首次 layout 就瞬间跳到终值，外层 BottomSheetDialogFrameLayout 跟随瞬跳，
         *  内容还在动画而 sheet 底边先跳位；提升到窗口层后 sheet 容器的高度变化
         *  同样被 ChangeBounds 捕获，整体平滑。 */
        fun beginSheetTransition() {
            val scope = (sheet.rootView as? ViewGroup) ?: (sheet as ViewGroup)
            val transition = androidx.transition.AutoTransition().apply { duration = 220 }
            TransitionManager.beginDelayedTransition(scope, transition)
        }

        /** 展开行/收起行的通用切换（高度 + 淡入淡出过渡，箭头同步旋转）。
         *  注意：应用区/关键词区是两张独立 MaterialCardView，过渡作用域见
         *  beginSheetTransition——低于窗口层的场景捕获不到卡片高度收缩与
         *  相邻卡片位移，只剩 content 内部一瞬 Fade，等于没有动画。 */
        fun toggleSection(content: View, icon: ImageView) {
            val expand = content.visibility == View.GONE
            beginSheetTransition()
            content.visibility = if (expand) View.VISIBLE else View.GONE
            icon.animate().rotation(if (expand) 180f else 0f).setDuration(220L).start()
        }

        /** 渲染已屏蔽应用动态行：应用名 + 移除按钮 */
        fun refreshBlockedRows() {
            beginSheetTransition()
            blockedList.removeAllViews()
            if (blocked.isEmpty()) {
                emptyBlocked.visibility = View.VISIBLE
                blockedList.visibility = View.GONE
                return
            }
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
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, pad, pad, pad)
                }
                val nameView = TextView(ctx).apply {
                    text = appName
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val remove = ImageView(ctx).apply {
                    setImageResource(R.drawable.close)
                    setColorFilter(0x8A000000.toInt(), android.graphics.PorterDuff.Mode.SRC_IN)
                    setOnClickListener {
                        blocked.remove(pkg)
                        TingConfig.setBlockedPackages(ctx, blocked)
                        refreshBlockedRows()
                        updateFilterSummary()
                    }
                }
                row.addView(nameView)
                row.addView(remove, ViewGroup.LayoutParams(
                    (24f * resources.displayMetrics.density).toInt(),
                    (24f * resources.displayMetrics.density).toInt()
                ))
                blockedList.addView(row)
            }
        }

        /** 渲染已屏蔽关键词动态行：关键词 + 移除按钮 */
        fun refreshKeywordRows() {
            beginSheetTransition()
            keywordsList.removeAllViews()
            if (keywords.isEmpty()) {
                emptyKeywords.visibility = View.VISIBLE
                keywordsList.visibility = View.GONE
                return
            }
            emptyKeywords.visibility = View.GONE
            keywordsList.visibility = View.VISIBLE
            for (kw in keywords.sorted()) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, pad, pad, pad)
                }
                val kwView = TextView(ctx).apply {
                    text = kw
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val remove = ImageView(ctx).apply {
                    setImageResource(R.drawable.close)
                    setColorFilter(0x8A000000.toInt(), android.graphics.PorterDuff.Mode.SRC_IN)
                    setOnClickListener {
                        keywords.remove(kw)
                        TingConfig.setBlockedKeywords(ctx, keywords)
                        refreshKeywordRows()
                        updateFilterSummary()
                    }
                }
                row.addView(kwView)
                row.addView(remove, ViewGroup.LayoutParams(
                    (24f * resources.displayMetrics.density).toInt(),
                    (24f * resources.displayMetrics.density).toInt()
                ))
                keywordsList.addView(row)
            }
        }

        // 展开收起
        sheet.findViewById<View>(R.id.header_blocked_apps).setOnClickListener {
            toggleSection(contentBlocked, iconBlocked)
        }
        sheet.findViewById<View>(R.id.header_keywords).setOnClickListener {
            toggleSection(contentKeywords, iconKeywords)
        }

        // 选择应用：数据源为记录过的通知里的不同应用（免应用列表可见性声明，
        // 代价是应用需先发过一条通知）；已屏蔽项始终列出，保证可取消屏蔽
        sheet.findViewById<View>(R.id.btn_block_app).setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val known = runCatching {
                    AppDatabase.getInstance(ctx).notifyDao().getKnownApps()
                }.getOrDefault(emptyList())
                // pkg -> name：已屏蔽包先占位（卸载或清空记录后仍能取消屏蔽），
                // 记录里的应用直接用记录时的应用名（不受系统包可见性限制）
                val merged = LinkedHashMap<String, String>()
                blocked.forEach { pkg -> merged[pkg] = pkg }
                known.forEach { row -> merged[row.pkg] = row.name }
                val items = merged.entries
                    .sortedBy { it.value.lowercase() }
                    .map { it.key to it.value }
                if (items.isEmpty()) {
                    Toast.makeText(
                        ctx,
                        "暂无可选应用（应用发出通知后会出现在这里）",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }
                val names = items.map { it.second }.toTypedArray()
                val checked = items.map { it.first in blocked }.toBooleanArray()
                MaterialAlertDialogBuilder(ctx)
                    .setTitle("选择要屏蔽的应用")
                    .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                        if (isChecked) blocked.add(items[which].second)
                        else blocked.remove(items[which].second)
                    }
                    .setPositiveButton("确定") { _, _ ->
                        TingConfig.setBlockedPackages(ctx, blocked)
                        refreshBlockedRows()
                        updateFilterSummary()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }

        // 添加关键词（trim / 非空 / 去重，忽略大小写重复）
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
                    refreshKeywordRows()
                    updateFilterSummary()
                }
            }
        }

        refreshBlockedRows()
        refreshKeywordRows()
        TingLiquidGlassDialog.applyGlass(dialog)
        dialog.show()
    }

    // ------------------------- 服务监控逻辑（由 HomeFragment 迁移） -------------------------

    /** onResume 时刷新开关真实状态（权限 + 服务连接 + 手动暂停标志）。 */
    private fun refreshServiceSwitchState() {
        val connected = isNotificationServiceEnabled() && Ting.isConnected &&
                !TingConfig.servicePaused(requireContext())
        isSettingServiceSwitch = true
        binding.serviceSwitch.isChecked = connected
        isSettingServiceSwitch = false
    }

    /**
     * 处理用户手动切换开关的操作（含异步状态检查和失败自动回滚）
     */
    private fun handleServiceSwitchChange(isChecked: Boolean) {
        if (isChecked) {
            // 用户尝试打开：解除持久化的暂停标志
            TingConfig.setServicePaused(requireContext(), false)
            if (!isNotificationServiceEnabled()) {
                // 没有权限，回弹开关
                setServiceSwitchProgrammatically(false)
                showPermissionDialog()
            } else {
                // 有权限，执行绑定流程（包含重试机制）
                lifecycleScope.launch {
                    val success = performBindWithRetry()
                    if (success) {
                        Toast.makeText(requireContext(), "服务已启动", Toast.LENGTH_SHORT).show()
                    } else {
                        // 绑定失败，回滚开关状态
                        setServiceSwitchProgrammatically(false)
                        Toast.makeText(
                            requireContext(),
                            "服务启动失败，请尝试重启应用或重新授权",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        } else {
            // 用户手动关闭：持久化暂停（不记录新通知、不自动重连，重启应用后仍生效），
            // NotificationListenerService 本身难以真正"停止"
            TingConfig.setServicePaused(requireContext(), true)
            Toast.makeText(requireContext(), "服务监控已暂停", Toast.LENGTH_SHORT).show()
        }
    }

    /** 程序化设置开关状态，不触发监听器 */
    private fun setServiceSwitchProgrammatically(checked: Boolean) {
        isSettingServiceSwitch = true
        binding.serviceSwitch.isChecked = checked
        isSettingServiceSwitch = false
    }

    /** 执行绑定逻辑，带重试和强力重连机制 */
    private suspend fun performBindWithRetry(): Boolean {
        return withContext(Dispatchers.Main) {
            // 1. 第一次尝试：普通重连
            Ting.bindNotificationService(requireContext())
            if (waitForConnection(2000)) return@withContext true

            // 2. 第二次尝试：强力重连（切换组件状态）
            try {
                Ting.toggleNotificationListenerService(requireContext())
            } catch (e: Exception) {
                Log.e(tag, "强力重连异常", e)
            }
            if (waitForConnection(3000)) return@withContext true

            false
        }
    }

    /** 轮询检查连接状态 */
    private suspend fun waitForConnection(timeoutMs: Long): Boolean {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (Ting.isConnected) {
                return true
            }
            delay(200)
        }
        return false
    }

    private fun isNotificationServiceEnabled(): Boolean {
        return hasNotificationAccessPermission(requireContext())
    }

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
        if (_binding != null) {
            applyStatusBarIconAppearance(
                requireActivity().window,
                requireActivity().window.decorView,
                binding.settingsTopBar
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        collapsibleAnimators.values.forEach { it.cancel() }
        collapsibleAnimators.clear()
        collapsibleTokens.clear()
        stylePreviewCard = null
        stylePreviewCompose = null
        _binding = null
    }
}
