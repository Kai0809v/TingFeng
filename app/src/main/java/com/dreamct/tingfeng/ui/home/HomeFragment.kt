package com.dreamct.tingfeng.ui.home

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.data.AppDatabase
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.service.Ting
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.hasNotificationAccessPermission
import com.dreamct.tingfeng.utilities.resolveStatusBarTop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 主页宿主：页面 UI 已迁移到 Compose（[HomePage]）。
 *
 * 本类只保留必须依赖 Fragment/Activity 上下文的部分：
 *  - HomeViewModel 数据流（搜索过滤、未读增量、多选剔除）；
 *  - 搜索 / 多选的返回键处理、卡片详情弹层、删除 Toast；
 *  - 通知权限与服务运行状态、insets、切页入场信号；
 *  - 设置页修改卡片样式后经 [refreshCardStyles] 触发 Compose 重绘。
 */
class HomeFragment : Fragment(), TopBarAnimatable {

    private var composeView: ComposeView? = null
    private lateinit var viewModel: HomeViewModel

    /** 过滤后的通知列表（搜索态原地过滤） */
    private val notifications = mutableStateOf<List<NotificationLog>>(emptyList())

    /** 数据库首查是否已返回：false 时顶栏/空态显示载入态 */
    private val dataReady = mutableStateOf(false)

    /** 状态栏高度：ComposeView 上下各越界一个状态栏高度，顶栏背景延伸到窗口顶端 */
    private val statusBarTop = mutableIntStateOf(0)

    /** Dock 切页入场动画信号（自增触发 Compose 顶栏滑入） */
    private val entranceTick = mutableIntStateOf(0)

    /** 卡片样式版本：设置页修改样式后自增，驱动卡片重新读取配置 */
    private val styleVersion = mutableIntStateOf(0)

    /** 回到顶部请求（自增触发面板滚动动画） */
    private val scrollToTopRequest = mutableIntStateOf(0)

    /** 内嵌搜索态：顶栏切换为搜索框，同一列表原地过滤 */
    private val searchActive = mutableStateOf(false)
    private val searchQuery = mutableStateOf("")

    /** 多选模式：卡片列表与悬浮操作按钮共用同一份选择状态 */
    private val selectionMode = mutableStateOf(false)
    private val selectedIds = mutableStateOf<Set<Long>>(emptySet())

    /** 未读数：列表不在顶部时新数据插入累加，回顶/进入顶部清零 */
    private val unreadCount = mutableIntStateOf(0)

    /** 服务运行状态（权限 + 连接 + 未手动暂停），onResume 刷新 */
    private val serviceRunning = mutableStateOf(false)

    /** 通知使用权是否已开启（决定空态按钮文案与跳转目标） */
    private val notificationAccess = mutableStateOf(false)

    private lateinit var searchBackCallback: OnBackPressedCallback
    private lateinit var selectionBackCallback: OnBackPressedCallback

    /** 当前列表前端卡片位置（堆叠布局：0 = 顶部） */
    private var frontPosition = 0
    private var lastTopPosition = 0

    /** 退出搜索态后的首个全量列表恢复并非数据库新增，不计入未读增量 */
    private var justExitedSearch = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val dao = AppDatabase.getInstance(requireContext()).notifyDao()
        viewModel = ViewModelProvider(this, HomeViewModelFactory(dao))[HomeViewModel::class.java]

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
                    HomePage(
                        notifications = notifications.value,
                        dataReady = dataReady.value,
                        searchActive = searchActive.value,
                        searchQuery = searchQuery.value,
                        scrollToTopRequest = scrollToTopRequest.intValue,
                        styleVersion = styleVersion.intValue,
                        selectionMode = selectionMode.value,
                        selectedIds = selectedIds.value,
                        unreadCount = unreadCount.intValue,
                        serviceRunning = serviceRunning.value,
                        notificationAccess = notificationAccess.value,
                        statusBarTopPx = statusBarTop.intValue,
                        entranceTick = entranceTick.intValue,
                        onSearchQueryChange = { query ->
                            searchQuery.value = query
                            viewModel.setSearchQuery(query)
                        },
                        onToggleSearch = {
                            if (searchActive.value) exitSearchMode() else enterSearchMode()
                        },
                        onOpenSettings = {
                            (activity as? MainActivity)?.openSettingsTab()
                        },
                        onEmptyAction = ::handleEmptyAction,
                        onOpenNotification = ::showNotificationDetail,
                        onEnterSelection = ::enterSelectionMode,
                        onToggleSelection = { toggleSelection(it.id) },
                        onSelectAll = ::toggleSelectAll,
                        onDeleteSelected = ::deleteSelectedNotifications,
                        onScrollToTop = {
                            scrollToTopRequest.intValue++
                            resetUnreadCount()
                        },
                        onListScroll = ::onNotificationListScrolled
                    )
                }
            }
        }
        composeView = compose
        // 首帧即按同步解析出的状态栏高度越界：上下各负一个状态栏高度，
        // 后续 insets 变化由 applyComposeGeometry 校正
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

        // Dock 切页触发的顶栏入场动画：视图创建晚于切页回调时在此领取
        val main = activity as? MainActivity
        if (main?.consumePendingTopBarEntrance() == true) playTopBarEntrance()

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupBackHandlers()

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.filteredNotifications
                .flowWithLifecycle(viewLifecycleOwner.lifecycle, Lifecycle.State.STARTED)
                .collectLatest(::onNotificationsChanged)
        }

        // 冷启动首屏 resume 早于通知监听服务连接：订阅连接状态变化，
        // 服务就绪后立即把顶栏徽标从「未运行」刷新为「运行中」，无需切页。
        viewLifecycleOwner.lifecycleScope.launch {
            Ting.connectionState.collect { refreshServiceState() }
        }
    }

    /** 服务监控真实状态（权限 + 服务连接 + 未手动暂停），与设置页开关同源 */
    private fun refreshServiceState() {
        val ctx = requireContext()
        notificationAccess.value = hasNotificationAccessPermission(ctx)
        serviceRunning.value = notificationAccess.value && Ting.isConnected &&
                !TingConfig.servicePaused(ctx)
    }

    /** ComposeView 上下各越界一个状态栏高度：顶栏从窗口最顶端开始绘制。 */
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

    /** 设置页修改卡片样式后由 MainActivity 调用：自增版本触发 Compose 重绘。 */
    fun refreshCardStyles() {
        styleVersion.intValue++
    }

    // ------------------------- 数据 -------------------------

    private fun onNotificationsChanged(list: List<NotificationLog>?) {
        // null = 首查尚未返回：保持载入态，等首批数据与「就绪」一起到达
        if (list == null) return
        dataReady.value = true

        // 列表不在顶部时，新增记录计入未读数（退出搜索后的全量恢复不算新增）
        if (!justExitedSearch && frontPosition > 0 && list.isNotEmpty()) {
            val added = list.size - notifications.value.size
            if (added > 0) updateUnreadCount(unreadCount.intValue + added)
        }
        justExitedSearch = false

        notifications.value = list

        // 多选模式下数据变化（删除 / 搜索过滤）：剔除已不存在的选中项
        if (selectionMode.value) {
            val existing = list.mapTo(HashSet()) { it.id }
            val kept = selectedIds.value.filterTo(HashSet()) { it in existing }
            if (kept.size != selectedIds.value.size) {
                selectedIds.value = kept
            }
            if (list.isEmpty()) exitSelectionMode()
        }
    }

    private fun onNotificationListScrolled(firstPosition: Int, offsetPx: Float) {
        if (firstPosition == 0) {
            resetUnreadCount()
        } else if (unreadCount.intValue > 0 && firstPosition < lastTopPosition) {
            updateUnreadCount(unreadCount.intValue - (lastTopPosition - firstPosition))
        }
        lastTopPosition = firstPosition
        frontPosition = firstPosition
    }

    private fun updateUnreadCount(newCount: Int) {
        unreadCount.intValue = newCount.coerceAtLeast(0)
    }

    private fun resetUnreadCount() {
        if (unreadCount.intValue != 0) unreadCount.intValue = 0
    }

    // ------------------------- 搜索 -------------------------

    private fun setupBackHandlers() {
        // 先添加多选、后添加搜索：返回键分发为后进先出，
        // 搜索态优先退出；进入搜索时已主动退出多选，两者不会同时启用。
        selectionBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = exitSelectionMode()
        }
        searchBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = exitSearchMode()
        }
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner, selectionBackCallback
        )
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner, searchBackCallback
        )
    }

    private fun enterSearchMode() {
        exitSelectionMode()
        searchActive.value = true
        searchBackCallback.isEnabled = true
    }

    private fun exitSearchMode() {
        if (!searchActive.value) return
        searchActive.value = false
        searchBackCallback.isEnabled = false
        justExitedSearch = true
        searchQuery.value = ""
        viewModel.setSearchQuery("")
    }

    // ------------------------- 多选 -------------------------

    private fun enterSelectionMode(log: NotificationLog) {
        selectionMode.value = true
        selectedIds.value = setOf(log.id)
        selectionBackCallback.isEnabled = true
    }

    private fun toggleSelection(id: Long) {
        val current = selectedIds.value
        selectedIds.value = if (id in current) current - id else current + id
    }

    private fun exitSelectionMode() {
        if (!selectionMode.value) return
        selectionMode.value = false
        selectedIds.value = emptySet()
        selectionBackCallback.isEnabled = false
    }

    /** 全选按钮：第一次全选，选中全部后再次点击则全不选 */
    private fun toggleSelectAll() {
        val all = notifications.value
        if (all.isEmpty()) return
        val selected = selectedIds.value
        selectedIds.value = if (all.all { it.id in selected }) {
            emptySet()
        } else {
            all.mapTo(HashSet()) { it.id }
        }
    }

    private fun deleteSelectedNotifications() {
        val ids = selectedIds.value
        if (ids.isEmpty()) return
        viewModel.deleteNotifications(ids)
        Toast.makeText(requireContext(), "已删除 ${ids.size} 条通知", Toast.LENGTH_SHORT).show()
        exitSelectionMode()
    }

    // ------------------------- 详情 / 空态 -------------------------

    private fun showNotificationDetail(log: NotificationLog) {
        NotificationDetailSheet.show(requireContext(), log) {
            viewModel.deleteNotification(it)
        }
    }

    private fun handleEmptyAction() {
        if (!hasNotificationAccessPermission(requireContext())) {
            runCatching {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        } else {
            (activity as? MainActivity)?.openSettingsTab()
        }
    }

    // ------------------------- 生命周期 -------------------------

    override fun onResume() {
        super.onResume()
        val ctx = requireContext()
        refreshServiceState()
        if (composeView != null) {
            // 从设置页返回：卡片样式 / 壁纸可能已变化，触发重绘
            AppWallpaperApplier.applyConfigured(requireActivity(), Runnable {
                styleVersion.intValue++
            })
            // 顶栏由 Compose 绘制：按 surface 亮度自适应状态栏图标颜色
            applyStatusBarIconAppearance(
                requireActivity().window,
                requireActivity().window.decorView,
                TingView.surface(ctx)
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        composeView = null
        // 视图销毁后返回键回调随 viewLifecycleOwner 失效：重置交互态
        selectionMode.value = false
        selectedIds.value = emptySet()
        searchActive.value = false
        searchQuery.value = ""
        viewModel.setSearchQuery("")
    }
}
