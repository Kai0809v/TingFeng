package com.dreamct.tingfeng.ui.home

import android.content.Context
import android.content.Intent
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.mutableStateOf
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.os.Build
import android.widget.TextView
import android.widget.Toast
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.OnBackPressedCallback
import androidx.core.view.doOnAttach
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.databinding.FragmentHomeBinding
import com.dreamct.tingfeng.service.Ting
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.components.TingLiquidGlassFab
import com.dreamct.tingfeng.ui.components.TingLiquidGlassTopBar
import com.dreamct.tingfeng.ui.design.TingHeaderVariant
import androidx.compose.ui.geometry.Offset
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.hasNotificationAccessPermission
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment(), TopBarAnimatable {

    // ********************** ViewBinding **********************
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    // ********************** Component **********************
    private lateinit var titleBlock: View
    private lateinit var barOverline: TextView
    private lateinit var barTitle: TextView
    private lateinit var barWeekday: TextView
    private lateinit var barSubtitle: TextView
    private lateinit var serviceStatus: TextView
    private lateinit var btnTest: MaterialButton
    private lateinit var btnUp: MaterialButton
    private lateinit var recyclerView: RecyclerView
    private lateinit var floatingTopBar: MaterialCardView
    private lateinit var viewModel: HomeViewModel
    private lateinit var notificationAdapter: NotificationAdapter
    private lateinit var stackLayoutManager: StackedCardLayoutManager
    private var composeCardsEnabled = false
    private var composeCardHost: ComposeView? = null
    private val composeNotifications = mutableStateOf<List<NotificationLog>>(emptyList())
    private val composeStyleVersion = mutableIntStateOf(0)
    private val composeScrollToTop = mutableIntStateOf(0)
    private val composeListTopInsetPx = mutableIntStateOf(0)
    // 状态栏高度（窗口坐标系偏移）：Compose 背景按窗口坐标绘制，需要它抵消面板起点
    private val composeWindowTopPx = mutableIntStateOf(0)
    private var composeFrontPosition = 0
    private var composeScrollOffsetPx = 0f
    private lateinit var backCallback: OnBackPressedCallback

    // 内嵌搜索态：true = 顶栏显示搜索框、同一列表原地过滤（无页面导航）
    private var searchMode = false

    // 退出搜索态后的首个全量列表恢复并非数据库新增，不计入未读增量
    private var justExitedSearch = false

    // 顶栏沉浸进度缓存（-1 = 尚未初始化，强制首次应用）
    private var topBarProgress = -1f

    // 状态栏高度（systemBars.top，含挖孔），由 WindowInsets 监听器写入；
    // 顶栏融合时卡片需向上延伸这个高度覆盖状态栏区域
    private var statusBarTop = 0

    // 搜索态（供 Compose 空态区分「无数据」与「无搜索结果」）
    private val composeSearchActive = mutableStateOf(false)

    // 数据库首查是否已返回：false 时列表与顶栏显示载入态，避免闪现「风平浪静」
    private val dataReady = mutableStateOf(false)

    // 顶栏玻璃共享采样层：卡片面板组合后写入（背景 + 滚动卡片），
    // 顶栏玻璃读取同一 GraphicsLayer，实现「卡片滑到顶栏下方被实时模糊」。
    private val glassHeaderBackdrop = mutableStateOf<LayerBackdrop?>(null)
    private val glassHeaderOrigin = mutableStateOf(Offset.Zero)

    // 多选模式：Compose 卡片列表与悬浮操作按钮共用同一份选择状态
    private val composeSelectionMode = mutableStateOf(false)
    private val composeSelectedIds = mutableStateOf<Set<Long>>(emptySet())
    private var fabHeightAnimator: ValueAnimator? = null
    private lateinit var selectionBackCallback: OnBackPressedCallback



    // 当前界面风格 token（风笺/流光/风眼）：顶栏高度、字号、材质从这里取
    private lateinit var styleSpec: TingStyleSpec
    private var headerExpandedDp = 136f
    private var headerCollapsedDp = 64f
    private var titleExpandedSp = 34f
    private var titleCollapsedSp = 20f



    // 新增：未读消息计数器
    private var unreadCount = 0
    // 新增：记录上一次列表的最顶端位置，用于判断是否有新消息插入
    private var lastTopPosition = 0
    private val tag = "HomeFragment"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 页面架构：主界面三个 tab 页由 MainActivity 的 ViewPager2 常驻承载
        // （懒加载，切页不销毁视图树），无 Navigation 导航栈与 Fragment 转场；
        // 顶栏负 margin 越界延伸进状态栏区域，禁止做整树 alpha 淡入
        // （alpha<1 时整树离屏合成会透出底层壁纸，状态栏区域闪壁纸色）

        // 添加数据库实例获取
        val dao = AppDatabase.getInstance(requireContext()).notifyDao()

        // 使用ViewModelFactory初始化ViewModel（fragment 级：内嵌搜索态复用
        // 主页同一视图树与列表原地过滤，无跨页面共享需求）
        val factory = HomeViewModelFactory(dao)
        viewModel = ViewModelProvider(this, factory)[HomeViewModel::class.java]

        // ********************** ViewBinding *****************************************
        styleSpec = TingStyleSpec.current(requireContext())
        headerExpandedDp = styleSpec.headerExpandedDp
        headerCollapsedDp = styleSpec.headerCollapsedDp
        // 把风格密度回填到 HFConfig，pre-31 的 View 卡片与堆叠参数同源
        HFConfig.cardCornerRadiusDp = styleSpec.cardCornerDp
        HFConfig.expandedCardSpacingDp = styleSpec.cardGapDp
        // 两种界面风格统一列表底部预留：卡片折叠区都延伸到 Dock 上沿，
        // 液态玻璃下由 Dock 玻璃实时采样卡片，风笺保持同一折叠位置，
        // 避免两种风格的卡片列表在折叠区出现明显差异。
        HFConfig.stackDockReserveDp = 40f
        titleExpandedSp = when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> 34f
            TingHeaderVariant.GLASS -> 26f
            TingHeaderVariant.COMPACT -> 22f
        }
        titleCollapsedSp = when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> 20f
            TingHeaderVariant.GLASS -> 18f
            TingHeaderVariant.COMPACT -> 22f
        }

        titleBlock = binding.titleBlock
        barOverline = binding.barOverline
        barTitle = binding.barTitle
        barWeekday = binding.barWeekday
        barSubtitle = binding.barSubtitle
        serviceStatus = binding.serviceStatus
        recyclerView = binding.cardRecyclerView
        btnTest = binding.test
        btnUp = binding.goUpon
        floatingTopBar = binding.floatingTopBar

        // Backdrop relies on the platform RenderEffect support. Older Android versions
        // retain the existing RecyclerView + native card renderer below.
        if (Build.VERSION.SDK_INT >= 31) installComposeCardPanel()

        // 卡片样式引擎：把设置页"卡片样式"选择的样式应用到每个通知卡片
        HFConfig.cardStyle = CardStyleEngine


        // ****************************************************************************
        // 初始化卡片堆栈 LayoutManager（通知面板式 Z 轴遮挡堆叠）
        if (!composeCardsEnabled) {
            stackLayoutManager = StackedCardLayoutManager(requireContext())
            recyclerView.layoutManager = stackLayoutManager
            notificationAdapter = NotificationAdapter(onItemClick = { log -> handleCardClick(log) })
            recyclerView.adapter = notificationAdapter
            recyclerView.itemAnimator = null
        }

        // 顶栏材质由界面风格决定：风笺透明融入背景，流光半透明玻璃，风眼实心紧凑栏
        applyHeaderChrome()
        updateHeaderContent()

        // 顶栏沉浸：滚动时渐显背景并与状态栏融为一体
        setupTopBarImmersion()

        // 状态栏图标颜色按顶栏背景自适应（暗色主题顶栏为深色 → 浅色图标）
        applyStatusBarIconAppearance(
            requireActivity().window,
            requireActivity().window.decorView,
            floatingTopBar
        )

        // 多选模式：长按卡片进入，返回键退出；滑动手势已移除
        selectionBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = exitSelectionMode()
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, selectionBackCallback)
        binding.selectAll.setOnClickListener { toggleSelectAll() }
        binding.deleteSelected.setOnClickListener { deleteSelectedNotifications() }






        if (!composeCardsEnabled) recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val firstVisibleItemPosition = stackLayoutManager.frontCardPosition

                // 逻辑 A：如果用户手动滑回顶部，清除未读计数
                if (firstVisibleItemPosition == 0) {
                    resetUnreadCount()
                } else {
                    // 逻辑 B：如果用户正在向上滑动（dy < 0），且之前有未读数，尝试递减
                    // 这里做一个简单的估算：每次显示新的 Item 时，未读数 -1
                    // 实际上完全精确匹配比较难，这里用位置差来修正
                    if (unreadCount > 0 && firstVisibleItemPosition < lastTopPosition) {
                        val diff = lastTopPosition - firstVisibleItemPosition
                        updateUnreadCount(unreadCount - diff)
                    }
                }

                // 控制 btnUp 的显示/隐藏（可选，根据需求保留）
                // if (firstVisibleItemPosition > 0) btnUp.show() else btnUp.hide()

                lastTopPosition = firstVisibleItemPosition
                composeFrontPosition = firstVisibleItemPosition
            }
        })

        // 观察数据库变化
        lifecycleScope.launch {
            viewModel.filteredNotifications
                .flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
                .collectLatest { notifications ->
                    // 在提交数据前，判断是否在浏览旧数据
                    // （堆叠布局中 frontCardPosition 等价于原来的 firstVisibleItemPosition）
                    val firstVisiblePos = if (composeCardsEnabled) composeFrontPosition else stackLayoutManager.frontCardPosition

                    // 如果当前不在顶部（firstVisiblePos > 0），且新数据来了
                    // 注意：这里需要根据具体的 ListAdapter 差异比对逻辑。
                    // 简单做法：如果列表不在顶部，且新列表比旧列表长（或者只是判定为新数据），则增加计数
                    // 因为 submitList 是异步的，这里做一个假设：
                    // 只有当用户没有浏览最顶部时，才累加计数。

                    // 退出搜索态后的首个全量恢复并非数据库新增，跳过未读增量
                    if (!justExitedSearch && firstVisiblePos > 0 && notifications.isNotEmpty()) {
                        // 这是一个简化逻辑：假设每次 collect 都是因为插入了一条新数据
                        // 严谨的做法是在 Adapter 的 DataObserver 中做，但这里更简单
                        val previousCount = if (composeCardsEnabled) composeNotifications.value.size else notificationAdapter.itemCount
                        val newCount = notifications.size
                        if (newCount > previousCount) {
                            val addedCount = newCount - previousCount
                            updateUnreadCount(unreadCount + addedCount)
                        }
                    }
                    justExitedSearch = false

                    if (composeCardsEnabled) {
                        composeNotifications.value = notifications
                        // 多选模式下数据变化（删除 / 搜索过滤）：剔除已不存在的选中项
                        if (composeSelectionMode.value) {
                            val existingIds = notifications.mapTo(HashSet()) { it.id }
                            val kept = composeSelectedIds.value.filterTo(HashSet()) {
                                it in existingIds
                            }
                            if (kept.size != composeSelectedIds.value.size) {
                                composeSelectedIds.value = kept
                            }
                            if (notifications.isEmpty()) {
                                exitSelectionMode()
                            } else {
                                syncSelectionUi()
                            }
                        }
                    } else {
                        notificationAdapter.submitList(notifications) {
                            if (firstVisiblePos == 0) recyclerView.scrollToPosition(0)
                        }
                    }
                    updateHeaderContent()

                    // 搜索空态：有关键词但过滤结果为空
                    updateSearchEmptyState(notifications.isEmpty())
                }
        }

        // 数据库首查完成：刷新顶栏摘要（否则冷启动会先显示「0 条」）
        lifecycleScope.launch {
            viewModel.ready
                .flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
                .collect { ready ->
                    if (dataReady.value == ready) return@collect
                    dataReady.value = ready
                    updateHeaderContent()
                }
        }

        // 壁纸异步解码完成 / 开关变化：重算顶栏底色（壁纸开启时需保留半透明底）
        lifecycleScope.launch {
            AppWallpaperApplier.wallpaperState.collect {
                if (view != null && statusBarTop > 0) applyTopBarGeometry(topBarProgress)
            }
        }

        // 观察 ViewModel 中的开关状态（服务开关已迁移至设置页）

        // **********************Component methods *************************************
        btnTest.setOnClickListener {
            insertTestNotification()
        }

        // 智能智能回到顶部
        btnUp.setOnClickListener {
            if (composeCardsEnabled) {
                composeScrollToTop.intValue++
                resetUnreadCount()
                return@setOnClickListener
            }
            val firstVisiblePos = stackLayoutManager.frontCardPosition

            // 阈值：超过 20 条视为“太远”
            val jumpThreshold = 20

            if (firstVisiblePos > jumpThreshold) {
                // 策略：先瞬移到第 20 条，再平滑滚动到 0
                // 这样既能看到滚动的动画效果，又不会等太久
                recyclerView.scrollToPosition(jumpThreshold)
                recyclerView.post {
                    recyclerView.smoothScrollToPosition(0)
                }
            } else {
                // 距离近，直接平滑滚动
                recyclerView.smoothScrollToPosition(0)
            }

            // 点击后必然回到顶部，清除计数
            resetUnreadCount()
        }

        // 内嵌搜索态：返回键在搜索态下退出搜索（而非离开应用）
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = exitSearchMode()
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback)

        // 点击右上角搜索按钮：即时切换搜索态（标题 ↔ 搜索框，search ↔ close 图标互切），
        // 同一列表原地过滤，零导航、零新视图树
        binding.barSearchButton.setOnClickListener {
            if (searchMode) exitSearchMode() else enterSearchMode()
        }

        // 输入实时过滤（内存过滤，微秒级，无需防抖/分页）
        binding.searchEditText.doOnTextChanged { text, _, _, _ ->
            viewModel.setSearchQuery(text?.toString()?.trim().orEmpty())
        }

        // Dock 切页触发的顶栏入场动画：视图创建晚于切页回调时在此领取待播动画
        val main = activity as? MainActivity
        if (main?.consumePendingTopBarEntrance() == true) playTopBarEntrance()
    }

    // ------------------------- 内嵌搜索态 -------------------------

    /** 进入搜索态：顶栏标题切换为搜索框，聚焦弹键盘，返回键拦截启用 */
    private fun enterSearchMode() {
        exitSelectionMode()
        searchMode = true
        composeSearchActive.value = true
        titleBlock.visibility = View.GONE
        binding.searchInputLayout.visibility = View.VISIBLE
        binding.barSearchButton.setImageResource(R.drawable.close)
        backCallback.isEnabled = true
        // 视图刚从 GONE 变 VISIBLE，post 到完成布局后再弹软键盘
        binding.searchEditText.requestFocus()
        binding.searchEditText.post {
            if (_binding == null) return@post
            val imm = requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(binding.searchEditText, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    /** 退出搜索态：清空关键词恢复全量列表，顶栏切回标题 */
    private fun exitSearchMode() {
        searchMode = false
        composeSearchActive.value = false
        backCallback.isEnabled = false
        justExitedSearch = true
        viewModel.setSearchQuery("")
        binding.searchEditText.setText("")
        binding.searchEditText.clearFocus()
        binding.searchEmptyView.visibility = View.GONE
        binding.searchInputLayout.visibility = View.GONE
        titleBlock.visibility = View.VISIBLE
        binding.barSearchButton.setImageResource(R.drawable.search)
        val imm = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.searchEditText.windowToken, 0)
        // 搜索期间可能滚动过（顶栏被压缩且标题对齐未更新），恢复后按当前进度重算几何
        applyTopBarGeometry(topBarProgress.coerceIn(0f, 1f))
    }

    /** 搜索空态：搜索态且有关键词但过滤结果为空时显示提示 */
    private fun updateSearchEmptyState(resultEmpty: Boolean) {
        val b = _binding ?: return
        // Compose 路径由面板内统一绘制空态，避免 XML 提示叠在 Compose 空态上
        if (composeCardsEnabled) {
            b.searchEmptyView.visibility = View.GONE
            return
        }
        b.searchEmptyView.visibility =
            if (searchMode && !b.searchEditText.text.isNullOrBlank() && resultEmpty)
                View.VISIBLE else View.GONE
    }

    /** Installs the Compose card renderer on API 31+; RecyclerView remains the older API fallback. */
    private fun installComposeCardPanel() {
        val parent = recyclerView.parent as? ViewGroup ?: return
        composeCardsEnabled = true
        val host = ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            clipChildren = false
            clipToPadding = false
            setPadding(0, 0, 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        parent.addView(
            host,
            parent.indexOfChild(recyclerView),
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        composeCardHost = host
        // 列表起点固定为「展开态顶栏底部 + 8dp 呼吸」，不跟随顶栏压缩高度变化：
        // 旧实现监听顶栏 layout 实时回写 inset，滚动压缩时整个卡片列表会被带着上移。
        // 顶栏与 Compose 宿主同属 fragment 根布局，顶栏底边在父坐标中恒等于内容高度。
        // 液态玻璃面板已上移到窗口顶部，卡片起点需要补上状态栏高度，
        // 才能在视觉上仍位于展开态顶栏下方 + 8dp 呼吸处。
        composeListTopInsetPx.intValue =
            statusBarTop + dp(headerExpandedDp + 8f).toInt()
        recyclerView.visibility = View.GONE
        host.setContent {
            ComposeNotificationPanel(
                notifications = composeNotifications.value,
                scrollToTopRequest = composeScrollToTop.intValue,
                styleVersion = composeStyleVersion.intValue,
                topInsetPx = composeListTopInsetPx.intValue,
                windowTopOffsetPx = composeWindowTopPx.intValue,
                windowHeightPx = resources.displayMetrics.heightPixels,
                // 顶栏玻璃采样「背景 + 卡片」层；卡片可延伸到顶栏下方
                topClipDp = HFConfig.topClipDp,
                headerBackdropState = glassHeaderBackdrop,
                headerOriginState = glassHeaderOrigin,
                emptyState = when {
                    composeNotifications.value.isNotEmpty() -> HomeEmptyState.NONE
                    !dataReady.value -> HomeEmptyState.NONE
                    composeSearchActive.value &&
                            !binding.searchEditText.text.isNullOrBlank() -> HomeEmptyState.NO_RESULTS
                    else -> HomeEmptyState.NO_DATA
                },
                emptyActionLabel = if (hasNotificationAccessPermission(requireContext())) {
                    "去设置开启服务"
                } else {
                    "开启通知使用权"
                },
                onEmptyAction = {
                    if (!hasNotificationAccessPermission(requireContext())) {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    } else {
                        (activity as? MainActivity)?.openSettingsTab()
                    }
                },
                onOpen = ::handleCardClick,
                selectionMode = composeSelectionMode.value,
                selectedIds = composeSelectedIds.value,
                onEnterSelection = { log -> enterSelectionMode(log) },
                onToggleSelection = { log -> toggleSelection(log.id) },
                onScroll = { front, offset ->
                    composeFrontPosition = front
                    composeScrollOffsetPx = offset
                    onNotificationListScrolled(front, offset)
                    updateTopBarImmersive()
                }
            )
        }
    }

    private fun onNotificationListScrolled(firstPosition: Int, offsetPx: Float) {
        if (firstPosition == 0) {
            resetUnreadCount()
        } else if (unreadCount > 0 && firstPosition < lastTopPosition) {
            updateUnreadCount(unreadCount - (lastTopPosition - firstPosition))
        }
        lastTopPosition = firstPosition
        if (composeCardsEnabled) composeScrollOffsetPx = offsetPx
    }

    // ------------------------- 顶栏沉浸（滚动渐显 + 与状态栏融合） -------------------------

    /**
     * 沉浸式顶栏（全顶栏样式 + 滚动压缩）：
     *  - 顶栏常驻全宽矩形、从屏幕最顶端开始，状态栏背景即顶栏背景（负上边距
     *    越出 fragment 上边界，前提是整条父链关闭裁剪）；
     *  - 滚动时高度压缩（128dp → 64dp）、字号缩小、标题/副标题由居中转靠左，
     *    由滚动偏移直接驱动（约 96dp 滑动完成），可逆、无跳变；
     *  - 搜索按钮固定右上角，不参与压缩。
     */
    private fun setupTopBarImmersion() {
        // 状态栏高度就绪后记录（供几何插值使用），并同步列表顶部留白与顶栏几何
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            applyInsets(insets)
            insets
        }
        // fragment 视图在 onViewCreated 时还未 attach 到窗口，此刻请求重新
        // 分发是 no-op；而首次 insets 分发又发生在 attach 之前、已错过 →
        // 该竞态是否被其他分发"救回"因设备而异。双保险根治：
        // ① attach 后直接主动查询根 insets（不依赖任何事件分发的时序）；
        // ② 再请求一次完整分发，覆盖后续的主题/布局变化。
        binding.root.doOnAttach {
            ViewCompat.getRootWindowInsets(it)?.let(::applyInsets)
            ViewCompat.requestApplyInsets(it)
            // 液态玻璃外壳把 pager 放进 Compose 后，首次 insets 分发可能被错过：
            // attach 后下一帧补读一次，保证顶栏负 margin 仍能覆盖状态栏。
            it.post {
                ViewCompat.getRootWindowInsets(it)?.let(::applyInsets)
            }
        }
        if (!composeCardsEnabled) recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                updateTopBarImmersive()
            }
        })
        updateTopBarImmersive()
        // 顶栏卡片需越出 fragment 根布局的上边界延伸到状态栏区域：
        // 从 fragment 根向上逐层关闭父容器的裁剪（XML 静态声明在部分层级
        // 会被运行时覆盖或未生效，这里统一强制，覆盖到窗口内容视图为止）。
        // 放在 doOnAttach 里执行：ViewPager2 下 fragment 视图重建（如横竖屏
        // 旋转）时 onViewCreated 可能早于 addView（parent=null，循环空转），
        // attach 后父链（holder → pager 内部 RecyclerView → pager → 根容器）
        // 必然完整，且新 holder 均为默认裁剪开启的新实例，必须重新关闭。
        binding.root.doOnAttach { root ->
            var clipParent = root.parent as? ViewGroup
            while (clipParent != null) {
                clipParent.clipChildren = false
                clipParent.clipToPadding = false
                clipParent = clipParent.parent as? ViewGroup
            }
            val rootGroup = root as ViewGroup
            rootGroup.clipChildren = false
            rootGroup.clipToPadding = false
        }
        // 布局几何就绪后立即应用顶栏初始几何，避免首帧使用 XML 回退值
        binding.root.doOnLayout {
            applyTopBarGeometry(topBarProgress.coerceIn(0f, 1f))
        }
    }

    /** insets 就绪：记录状态栏高度，并同步列表顶部留白与顶栏几何 */
    private fun applyInsets(insets: WindowInsetsCompat) {
        statusBarTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
        // 面板全屏化后卡片坐标从窗口顶算起：起点补状态栏高度
        composeListTopInsetPx.intValue =
            statusBarTop + dp(headerExpandedDp + 8f).toInt()
        composeWindowTopPx.intValue = statusBarTop
        // 列表内容避开展开态顶栏（状态栏 + 16dp 间距 + 展开高度 + 8dp 呼吸）
        recyclerView.setPadding(
            recyclerView.paddingLeft,
            (statusBarTop + dp(headerExpandedDp) + dp(8f)).toInt(),
            recyclerView.paddingRight,
            recyclerView.paddingBottom
        )
        applyTopBarGeometry(topBarProgress.coerceIn(0f, 1f))
    }

    /**
     * 顶栏几何插值（全顶栏样式，progress: 0 = 展开态, 1 = 压缩态）：
     *  - 顶栏常驻全宽矩形、从屏幕最顶端开始（卡片上边距 = -状态栏高度，
     *    天然覆盖状态栏区域）；内容容器同步下移状态栏高度，内容行钉在状态栏之下；
     *  - 内容高度：128dp（展开，大字居中）→ 64dp（压缩，小字靠左），
     *    卡片（wrap_content）随之变矮；
     *  - 字号：标题 24sp → 16sp，副标题 15sp → 12sp；
     *  - 水平对齐：标题/副标题居中（平移量随进度归零）→ 靠左 16dp；
     *  - 下边缘线常显，始终贴住卡片底边。
     * 注意：负上边距要求整条父链关闭裁剪（fragment 根布局与 nav_host 的
     * clipChildren/clipToPadding 均为 false），否则延伸进状态栏的部分被裁掉。
     */
    private fun applyTopBarGeometry(progress: Float) {
        val lp = floatingTopBar.layoutParams as ViewGroup.MarginLayoutParams
        val inset = if (styleSpec.header == TingHeaderVariant.GLASS && !styleSpec.glassChrome) {
            dp(12f).toInt()
        } else {
            0
        }
        lp.leftMargin = inset
        lp.rightMargin = inset
        // 顶栏常驻覆盖状态栏：卡片顶边钉在屏幕最顶端（负边距越出 fragment 上边界）
        lp.topMargin = -statusBarTop
        floatingTopBar.layoutParams = lp

        // 搜索按钮钉在内容行顶部（相对内容行 12dp）：位置不随压缩变化，
        // 且始终在状态栏触摸区之外（落在状态栏区域内会被状态栏窗口拦截点击）。
        val btnLp = binding.barSearchButton.layoutParams as ViewGroup.MarginLayoutParams
        btnLp.topMargin = dp(12f).toInt()
        binding.barSearchButton.layoutParams = btnLp

        // 内容高度：展开 → 压缩；容器下移抵消卡片上移，内容行钉在状态栏之下
        val contentH = lerpDp(headerExpandedDp, headerCollapsedDp, progress)
        val containerLp = binding.topBarContainer.layoutParams as ViewGroup.MarginLayoutParams
        containerLp.topMargin = statusBarTop
        containerLp.height = contentH
        binding.topBarContainer.layoutParams = containerLp

        // 字号与透明度：展开态大字 + 完整 overline/日期，压缩态紧凑
        barTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, lerpSp(titleExpandedSp, titleCollapsedSp, progress))
        barSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, lerpSp(13f, 12f, progress))
        barOverline.alpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
        barWeekday.alpha = 1f - progress

        // 风笺顶栏：静止时完全透明融入背景；只要开始上滑就快速铺上 surface。
        // 前 22% 进度（约 16dp 滚动）内完成不透明度过渡，避免卡片从半透明标题
        // 下方穿过时与日期/摘要文字重叠。
        if (styleSpec.header == TingHeaderVariant.EDITORIAL) {
            val surface = TingView.surface(requireContext())
            // 壁纸开启时顶栏保留一层半透明底，避免日期/摘要压在复杂图片上不可读
            val base = if (AppWallpaperApplier.currentWallpaperBitmap() != null) 0.72f else 0f
            val chrome = base + (1f - base) * (progress / 0.18f).coerceIn(0f, 1f)
            // 滚动后完全不透明：列表会一直滑到顶栏背后，留 3% 透光仍会看到文字残影
            val alpha = (chrome * 255f).toInt()
            binding.floatingTopBar.setCardBackgroundColor(
                Color.argb(alpha, Color.red(surface), Color.green(surface), Color.blue(surface))
            )
            val outline = TingView.outlineVariant(requireContext())
            binding.floatingTopBar.strokeWidth = if (chrome > 0.02f) dp(1f).toInt() else 0
            binding.floatingTopBar.strokeColor = Color.argb(
                (chrome * 0.55f * 255f).toInt(),
                Color.red(outline), Color.green(outline), Color.blue(outline)
            )
        }
    }

    /** dp 线性插值 */
    private fun lerpDp(from: Float, to: Float, progress: Float): Int =
        (dp(from) + (dp(to) - dp(from)) * progress).toInt()

    /** sp 线性插值 */
    private fun lerpSp(from: Float, to: Float, progress: Float): Float =
        from + (to - from) * progress

    /** 按当前滚动偏移更新顶栏压缩进度（0 = 展开态，1 = 压缩态） */
    private fun updateTopBarImmersive() {
        val offset = if (composeCardsEnabled) composeScrollOffsetPx else recyclerView.computeVerticalScrollOffset().toFloat()
        // 回到顶部按钮只在离开列表顶部后出现，避免静止时遮挡内容
        updateFloatingToolbarVisibility(offset > dp(8f))
        val range = dp((headerExpandedDp - headerCollapsedDp).coerceAtLeast(1f))
        val progress = (offset / range).coerceIn(0f, 1f)
        if (progress == topBarProgress) return
        topBarProgress = progress
        // 顶栏压缩过渡（高度、字号、对齐）
        applyTopBarGeometry(progress)
    }

    /** 悬浮工具栏显隐：普通模式下离开列表顶部才出现；多选模式下常驻 */
    private fun updateFloatingToolbarVisibility(scrolled: Boolean) {
        val toolbar = binding.floatingToolbar
        val selection = composeSelectionMode.value
        val visible = scrolled || selection
        // 先同步按钮状态（多选常驻；回顶按钮仅滚动后出现），高度变化带动画
        applyFloatingButtonStates(selection, scrolled)
        val targetAlpha = if (visible) 1f else 0f
        if (visible) toolbar.visibility = View.VISIBLE
        if (toolbar.alpha == targetAlpha) {
            if (!visible) toolbar.visibility = View.GONE
            return
        }
        toolbar.animate().cancel()
        toolbar.animate()
            .alpha(targetAlpha)
            .setDuration(160L)
            .withEndAction {
                if (!visible) toolbar.visibility = View.GONE
            }
            .start()
    }

    /**
     * 多选模式下：全选 / 删除两个按钮常驻，回顶按钮仅在离开顶部时出现；
     * 容器高度随按钮增减做属性动画（底部对齐，向上生长）。
     */
    private fun applyFloatingButtonStates(selection: Boolean, scrolled: Boolean) {
        val selectAll = binding.selectAll
        val delete = binding.deleteSelected
        val up = binding.goUpon
        val actionVisibility = if (selection) View.VISIBLE else View.GONE
        val upVisibility = if (!selection || scrolled) View.VISIBLE else View.GONE

        val selectedIds = composeSelectedIds.value
        val all = composeNotifications.value
        val allSelected = all.isNotEmpty() && all.all { it.id in selectedIds }
        selectAll.contentDescription = if (allSelected) "全不选" else "全选"
        delete.isEnabled = selectedIds.isNotEmpty()
        delete.alpha = if (selectedIds.isNotEmpty()) 1f else 0.4f

        if (selectAll.visibility == actionVisibility &&
            delete.visibility == actionVisibility &&
            up.visibility == upVisibility
        ) {
            return
        }
        animateFloatingToolbarHeight {
            selectAll.visibility = actionVisibility
            delete.visibility = actionVisibility
            up.visibility = upVisibility
        }
    }

    /** 对悬浮工具栏高度做 ValueAnimator 动画，结束后恢复 wrap_content */
    private fun animateFloatingToolbarHeight(change: () -> Unit) {
        val card = binding.floatingToolbar
        val oldHeight = card.height
        change()
        if (oldHeight <= 0 || card.width <= 0) {
            fabHeightAnimator?.cancel()
            card.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            card.requestLayout()
            return
        }
        // 液态玻璃 FAB 的玻璃宿主会回填卡片旧高度，测 wrap_content 前先清零，
        // 否则容器只能变大、无法随按钮减少而收缩
        TingLiquidGlassFab.prepareForMeasure(card)
        card.measure(
            View.MeasureSpec.makeMeasureSpec(card.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val targetHeight = card.measuredHeight
        if (targetHeight == oldHeight) {
            card.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            card.requestLayout()
            return
        }
        fabHeightAnimator?.cancel()
        card.layoutParams.height = oldHeight
        card.requestLayout()
        // 液态玻璃 FAB 关闭了 clipChildren；高度动画期间临时打开，
        // 避免按钮在容器还没长高时溢出到胶囊外面
        val originalClipChildren = card.clipChildren
        card.clipChildren = true
        fabHeightAnimator = ValueAnimator.ofInt(oldHeight, targetHeight).apply {
            duration = 220L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                card.layoutParams.height = anim.animatedValue as Int
                card.requestLayout()
            }
            doOnEnd {
                card.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                card.clipChildren = originalClipChildren
                card.requestLayout()
            }
            start()
        }
    }

    // ------------------------- 多选模式 -------------------------

    private fun enterSelectionMode(log: NotificationLog) {
        composeSelectionMode.value = true
        composeSelectedIds.value = setOf(log.id)
        selectionBackCallback.isEnabled = true
        syncSelectionUi()
    }

    private fun toggleSelection(id: Long) {
        val current = composeSelectedIds.value
        composeSelectedIds.value = if (id in current) current - id else current + id
        syncSelectionUi()
    }

    private fun exitSelectionMode() {
        if (!composeSelectionMode.value) return
        composeSelectionMode.value = false
        composeSelectedIds.value = emptySet()
        selectionBackCallback.isEnabled = false
        syncSelectionUi()
    }

    /** 全选按钮：第一次全选，选中全部后再次点击则全不选 */
    private fun toggleSelectAll() {
        val all = composeNotifications.value
        if (all.isEmpty()) return
        val selected = composeSelectedIds.value
        composeSelectedIds.value = if (all.all { it.id in selected }) {
            emptySet()
        } else {
            all.mapTo(HashSet()) { it.id }
        }
        syncSelectionUi()
    }

    private fun deleteSelectedNotifications() {
        val ids = composeSelectedIds.value
        if (ids.isEmpty()) return
        viewModel.deleteNotifications(ids)
        Toast.makeText(requireContext(), "已删除 ${ids.size} 条通知", Toast.LENGTH_SHORT).show()
        exitSelectionMode()
    }

    private fun syncSelectionUi() {
        updateFloatingToolbarVisibility(composeScrollOffsetPx > dp(8f))
    }

    // ------------------------- 顶栏入场动画（Dock 切页过渡） -------------------------

    /**
     * Dock 切页入场：顶栏从屏幕外（含越界的状态栏部分）滑回原位。
     * 只做 translationY 位移——卡片背景不透明，位移不会透出壁纸；
     * 整卡 alpha<1 会离屏合成透出底层壁纸，禁止。
     */
    override fun playTopBarEntrance() {
        val bar = floatingTopBar
        // 切页瞬间 fragment 视图可能仍 detach（holder 在缓存中），不能用
        // doOnLayout：视图重新放置时若尺寸未变且无 FORCE_LAYOUT，View.layout
        // 会跳过 onLayoutChange，挂起的回调永不触发、动画静默丢失（实测二次
        // 切页复现）；preDraw 每帧绘制前必触发，切页后首帧瞬移即生效（无闪烁）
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

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    /** Clicking any notification card opens its full details. */
    /**
     * 卡片样式变更后刷新列表：已附加的卡片直接重应用；RecyclerView 回收
     * 缓存中的卡片不在视图树上、遍历不到，用 notifyItemRangeChanged 让它们
     * 失效并在复用时重新绑定（onCardBound 会应用最新样式），避免列表里
     * 部分卡片停留在旧样式。
     */
    fun refreshCardStyles() {
        if (composeCardsEnabled) {
            composeStyleVersion.intValue++
            return
        }
        val root = _binding?.root ?: return
        CardStyleEngine.refreshAttachedCards(root)
        if (notificationAdapter.itemCount > 0) {
            notificationAdapter.notifyItemRangeChanged(0, notificationAdapter.itemCount)
        }
    }

    private fun handleCardClick(log: NotificationLog) {
        showNotificationDetail(log)
    }

    private fun showNotificationDetail(log: NotificationLog) {
        NotificationDetailSheet.show(requireContext(), log) {
            viewModel.deleteNotification(it)
        }
    }

    override fun onResume() {
        super.onResume()
        // 从设置页返回时刷新服务状态与记录数（与设置页"服务监控"开关联动）
        updateHeaderContent()
        // 从设置页等页面返回时恢复状态栏图标外观（按顶栏色自适应，
        // 覆盖其他页面对窗口状态栏外观的临时改动）
        if (_binding != null) {
            AppWallpaperApplier.applyConfigured(requireActivity(), Runnable {
                if (composeCardsEnabled) {
                    composeStyleVersion.intValue++
                } else {
                    val contentRoot = requireActivity().findViewById<View>(android.R.id.content)
                    if (contentRoot != null) CardStyleEngine.refreshAttachedCards(contentRoot)
                }
            })
            applyStatusBarIconAppearance(
                requireActivity().window,
                requireActivity().window.decorView,
                floatingTopBar
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        fabHeightAnimator?.cancel()
        fabHeightAnimator = null
        composeSelectionMode.value = false
        composeSelectedIds.value = emptySet()
        composeCardHost = null
        _binding = null
    }

    /** 顶栏材质：风笺透明融入背景，流光半透明玻璃，风眼实心紧凑栏。 */
    private fun applyHeaderChrome() {
        val card = _binding?.floatingTopBar ?: return
        val context = requireContext()
        when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> {
                card.setCardBackgroundColor(Color.TRANSPARENT)
                card.strokeWidth = 0
                card.radius = 0f
                card.cardElevation = 0f
            }

            TingHeaderVariant.GLASS -> {
                if (styleSpec.glassChrome && Build.VERSION.SDK_INT >= 31) {
                    // 液态玻璃：整块顶栏改为 Compose 玻璃背景（真实模糊/折射）
                    card.setCardBackgroundColor(Color.TRANSPARENT)
                    // 液态玻璃顶栏与屏幕齐宽：卡片自身不裁圆角，由玻璃层画底部圆角
                    card.radius = 0f
                    card.strokeWidth = 0
                    card.cardElevation = 0f
                    TingLiquidGlassTopBar.install(
                        card, 26f, binding.topBarContainer,
                        glassHeaderBackdrop, glassHeaderOrigin,
                        fullWidth = true
                    )
                    // 回到顶部按钮同样改为液态玻璃：采样通知面板内容层，
                    // 滚动时按钮背后的卡片变化会被实时模糊/折射。
                    TingLiquidGlassFab.install(
                        binding.floatingToolbar,
                        glassHeaderBackdrop,
                        glassHeaderOrigin
                    )
                } else {
                    val surface = TingView.surface(context)
                    card.setCardBackgroundColor(
                        Color.argb(0xD9, Color.red(surface), Color.green(surface), Color.blue(surface))
                    )
                    card.radius = dp(26f)
                    card.strokeWidth = dp(1f).toInt()
                    card.strokeColor = Color.argb(0x59, 255, 255, 255)
                    card.cardElevation = dp(5f)
                }
            }

            TingHeaderVariant.COMPACT -> {
                card.setCardBackgroundColor(TingView.surface(context))
                card.strokeWidth = 0
                card.radius = 0f
                card.cardElevation = 0f
            }
        }
        card.setContentPadding(0, 0, 0, 0)
    }

    /** 按界面风格填充顶栏文案：风笺大日期、流光「通知档案」、风眼紧凑标题。 */
    private fun updateHeaderContent() {
        val b = _binding ?: return
        val context = requireContext()
        val now = Date()
        val date = SimpleDateFormat("M月d日", Locale.CHINA).format(now)
        val weekday = SimpleDateFormat("E", Locale.CHINA).format(now)
        val total = when {
            composeCardsEnabled -> composeNotifications.value.size
            ::notificationAdapter.isInitialized -> notificationAdapter.itemCount
            else -> 0
        }

        b.barOverline.text = when (styleSpec.header) {
            TingHeaderVariant.EDITORIAL -> "听风 · 通知档案"
            TingHeaderVariant.GLASS -> "听风"
            TingHeaderVariant.COMPACT -> ""
        }
        b.barOverline.visibility =
            if (styleSpec.header == TingHeaderVariant.COMPACT) View.GONE else View.VISIBLE
        b.barOverline.setTextColor(TingView.primary(context))
        b.barOverline.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val loading = !dataReady.value
        if (styleSpec.header == TingHeaderVariant.EDITORIAL) {
            b.barTitle.text = date
            b.barWeekday.text = weekday
            b.barWeekday.visibility = View.VISIBLE
            b.barSubtitle.text = if (loading) "正在载入记录…" else "今天 · $total 条记录"
            b.barTitle.typeface = Typeface.create("serif", Typeface.NORMAL)
        } else {
            b.barTitle.text = "通知档案"
            b.barWeekday.visibility = View.GONE
            b.barSubtitle.text = when {
                loading -> "正在载入记录…"
                styleSpec.header == TingHeaderVariant.GLASS -> "$date · $weekday · $total 条"
                else -> "今天 · $total 条"
            }
            b.barTitle.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        b.barSubtitle.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        updateServiceStatusBadge()
    }

    /**
     * 服务运行状态胶囊：判定与设置页「服务监控」一致（权限 + 连接 + 未手动暂停）。
     * 未运行时点击直接切到设置页，把被动徽标变成可操作入口。
     */
    private fun updateServiceStatusBadge() {
        val b = _binding ?: return
        val dark = TingView.isDark(requireContext())
        val running = hasNotificationAccessPermission(requireContext()) && Ting.isConnected &&
                !TingConfig.servicePaused(requireContext())
        val textColor = when {
            running && dark -> 0xFF7ADFA0.toInt()
            running -> 0xFF1B7F3B.toInt()
            dark -> 0xFFFFB4AB.toInt()
            else -> 0xFFBA1A1A.toInt()
        }
        val bg = GradientDrawable().apply {
            cornerRadius = dp(20f)
            setColor(Color.argb(0x24, Color.red(textColor), Color.green(textColor), Color.blue(textColor)))
            setStroke(
                dp(1f).toInt().coerceAtLeast(1),
                Color.argb(0x3D, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
            )
        }
        b.serviceStatus.text = if (running) "运行中" else "未运行 · 去开启"
        b.serviceStatus.setTextColor(textColor)
        b.serviceStatus.background = bg
        b.serviceStatus.setPadding(
            dp(8f).toInt(), dp(2f).toInt(), dp(8f).toInt(), dp(2f).toInt()
        )
        b.serviceStatus.isClickable = !running
        b.serviceStatus.setOnClickListener {
            if (!running) (activity as? MainActivity)?.openSettingsTab()
        }
    }

    private fun insertTestNotification() {
        val testLog = NotificationLog(
            time = System.currentTimeMillis(),
            title = "欢迎使用听风",
            content = "这是一条自动生成的测试通知内容",
            appName = "测试应用",
            packageName = "com.example.test",
        )
        viewModel.insertTestNotification(testLog)
    }

    private fun updateUnreadCount(newCount: Int) {
        unreadCount = if (newCount < 0) 0 else newCount
        updateUnreadUI()
    }

    private fun resetUnreadCount() {
        unreadCount = 0
        updateUnreadUI()
    }

    private fun updateUnreadUI() {
        if (unreadCount > 0) {
            // 有未读消息：显示数字，改变图标样式（可选）
            btnUp.text = if (unreadCount > 99) "99+" else unreadCount.toString()
            // 如果 btnUp 是 icon-only 模式，需要确保 text 可见
            // 建议在 layout xml 中设置 btnUp 为 iconGravity="textStart"
            btnUp.setIconResource(R.drawable.up1) // 保持向上箭头
            // 可以改变背景色提示用户，例如变成强调色
            // btnUp.setBackgroundColor(...)
        } else {
            // 无未读消息：清空文字，只显示图标
            btnUp.text = ""
            btnUp.setIconResource(R.drawable.up1)
        }
    }
}
