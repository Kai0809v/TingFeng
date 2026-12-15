package com.dreamct.tingfeng.ui.stats

import com.dreamct.tingfeng.data.NotificationLog

/**
 * 统计页的数据模型（列表卡片与多级详情页共用）。
 *
 * 数据由 [StatsFragment] 在 IO 线程聚合；消息明细按需查询，避免把整段正文常驻在内存。
 */

/** 统计窗口内一天的固定长度（与 Fragment 聚合口径一致）。 */
internal const val STATS_DAY_MS = 24L * 60 * 60 * 1000

/** 单日数据点：一天的总条数 + 24 小时分布。 */
data class StatsDayPoint(
    /** 星期缩写，如「周一」 */
    val label: String,
    /** 日期，如「12/09」 */
    val date: String,
    val count: Int,
    /** 长度固定 24，下标 = 小时 */
    val hourly: List<Int>,
    /** 当天 00:00 的时间戳，用于消息查询与详情路由 */
    val startTime: Long
)

/** 单个应用在统计窗口内的汇总。 */
data class StatsAppItem(
    val appName: String,
    val packageName: String,
    val count: Int,
    val perDay: Double,
    /** 窗口内每天的条数（与 dailyCounts 同序），用于排行详情的 sparkline */
    val dailyCounts: List<Int>,
    /** 前一个同长度窗口的条数，用于趋势对比 */
    val previousCount: Int
)

/** 统计页整页数据：概览 + 每日节奏 + 应用排行。 */
data class StatsUiModel(
    val total: Int,
    val dailyCounts: List<Int>,
    val dayLabels: List<String>,
    val apps: List<StatsAppItem>,
    val windowDays: Int,
    /** 统计窗口第一天 00:00 的时间戳 */
    val windowStart: Long,
    /** 每日节奏详情使用：逐日总数与小时分布 */
    val days: List<StatsDayPoint>,
    /** 24 小时总分布，用于「最活跃时段」等洞察 */
    val hourlyTotal: List<Int>,
    /** 前一个同长度窗口的总条数，用于趋势对比 */
    val previousTotal: Int
)

/**
 * 统计页可下钻的详情页。
 *
 * [token] 用于 AnimatedContent 的 contentKey，避免数据刷新时误触发页面级转场；
 * [parent] 决定返回键回到哪一级：日/应用明细回到对应的一级详情，一级详情回到列表。
 */
sealed interface StatsDetailTarget {

    val token: String
    val parent: StatsDetailTarget?

    data object Rhythm : StatsDetailTarget {
        override val token: String = "rhythm"
        override val parent: StatsDetailTarget? = null
    }

    data object Apps : StatsDetailTarget {
        override val token: String = "apps"
        override val parent: StatsDetailTarget? = null
    }

    /** 某一天的消息明细（dayStart = 当天 00:00）。 */
    data class DayMessages(val dayStart: Long) : StatsDetailTarget {
        override val token: String get() = "day:$dayStart"
        override val parent: StatsDetailTarget get() = Rhythm
    }

    /** 某个应用在近 7 天内的消息明细。 */
    data class AppMessages(
        val packageName: String,
        val appName: String
    ) : StatsDetailTarget {
        override val token: String get() = "app:$packageName"
        override val parent: StatsDetailTarget get() = Apps
    }
}

/** 消息明细的加载状态（日详情 / 应用详情共用）。 */
sealed interface StatsMessagesState {
    data object Idle : StatsMessagesState
    data object Loading : StatsMessagesState
    data class Loaded(val logs: List<NotificationLog>) : StatsMessagesState
}
