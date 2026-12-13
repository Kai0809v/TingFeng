package com.dreamct.tingfeng.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.data.NotifyDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(private val notifyDao: NotifyDao) : ViewModel() {

    // 1. 用于接收和保存搜索查询词的私有 StateFlow
    private val _searchQuery = MutableStateFlow("")

    // 2. 从数据库获取原始的、完整的通知列表 Flow。
    //    手动收集到 MutableStateFlow：既能在多个观察者之间共享，又能用 null
    //    区分「数据库首查尚未返回」与「确实没有记录」，避免冷启动闪现空态。
    //    null 与首批数据由同一个状态发布，保证「就绪」与「首批列表」原子到达界面，
    //    界面不会把冷启动已有记录误判成新增而播放入场动画。
    private val _allNotifications = MutableStateFlow<List<NotificationLog>?>(null)
    private val allNotifications: StateFlow<List<NotificationLog>?> = _allNotifications.asStateFlow()

    init {
        viewModelScope.launch {
            notifyDao.getAllLogs().collect { list ->
                _allNotifications.value = list
            }
        }
    }

    // 3. (核心) 结合搜索词和完整列表，生成过滤后的列表 StateFlow（首查前为 null）
    val filteredNotifications: StateFlow<List<NotificationLog>?> =
        _searchQuery.combine(allNotifications) { query, notifications ->
            when {
                notifications == null -> null // 首查尚未返回
                query.isBlank() -> notifications // 如果搜索词为空，返回完整列表
                else -> notifications.filter { notification ->
                    // 如果搜索词不为空，执行过滤逻辑
                    // 这里会检查 appName, title, content 是否包含关键词（忽略大小写）
                    notification.appName.contains(query, ignoreCase = true) ||
                            notification.title.contains(query, ignoreCase = true) ||
                            notification.content.contains(query, ignoreCase = true)
                }
            }
        }.stateIn( // 将最终结果也转换为 StateFlow
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    /**
     * 4. 由 Fragment 调用，用于更新搜索关键词
     */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }


    // --- ⬇️  ⬇️ ---

    fun deleteNotification(log: NotificationLog) {
        viewModelScope.launch {
            notifyDao.deleteById(log.id)
        }
    }

    /** 多选删除：一次性删除选中的通知 */
    fun deleteNotifications(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notifyDao.deleteByIds(ids.toList())
        }
    }

    fun insertTestNotification(log: NotificationLog) {
        viewModelScope.launch {
            notifyDao.insert(log)
        }
    }
}