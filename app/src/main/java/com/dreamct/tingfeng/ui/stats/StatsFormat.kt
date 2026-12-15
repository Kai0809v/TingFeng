package com.dreamct.tingfeng.ui.stats

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 统计页文案格式化（卡片与详情页共用）。
 * 统一放在这里，避免两处对「条/天」「占比」「趋势」出现不一致的写法。
 */

/** 日均：保留一位小数，与统计页原有文案一致。 */
internal fun formatPerDay(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return "$rounded 条/天"
}

/** 占比：≥10% 取整，<10% 保留一位小数。 */
internal fun formatPercent(part: Int, total: Int): String {
    if (total <= 0) return "0%"
    val pct = part * 100f / total
    return if (pct >= 10f) {
        "${pct.roundToInt()}%"
    } else {
        String.format(Locale.CHINA, "%.1f%%", pct)
    }
}

/** 与上一窗口对比的百分比；上一窗口没有数据时返回 null。 */
internal fun signedPercent(current: Int, previous: Int): String? {
    if (previous <= 0) return null
    val pct = (current - previous) * 100f / previous
    val sign = if (pct >= 0f) "+" else ""
    return if (abs(pct) >= 10f) {
        "$sign${pct.roundToInt()}%"
    } else {
        "$sign${String.format(Locale.CHINA, "%.1f", pct)}%"
    }
}

/** 排行行内趋势标签：↑12% / ↓8% / 新增。 */
internal fun trendLabel(current: Int, previous: Int): String {
    if (previous <= 0) return if (current > 0) "新增" else "—"
    val pct = (current - previous) * 100f / previous
    val arrow = if (pct >= 0f) "↑" else "↓"
    val value = if (abs(pct) >= 10f) {
        "${abs(pct).roundToInt()}%"
    } else {
        String.format(Locale.CHINA, "%.1f%%", abs(pct))
    }
    return "$arrow$value"
}

/** 24 小时分布中最活跃的连续 [windowHours] 小时区间；全为 0 时返回 null。 */
internal fun peakHourRange(hourly: List<Int>, windowHours: Int = 2): IntRange? {
    if (hourly.isEmpty() || hourly.all { it == 0 }) return null
    val span = windowHours.coerceIn(1, hourly.size)
    var bestStart = 0
    var bestSum = -1
    for (start in 0..(hourly.size - span)) {
        var sum = 0
        for (offset in 0 until span) sum += hourly[start + offset]
        if (sum > bestSum) {
            bestSum = sum
            bestStart = start
        }
    }
    return bestStart until (bestStart + span)
}

/** 小时区间格式化为 20:00–22:00。 */
internal fun formatHourRange(range: IntRange): String =
    String.format(Locale.CHINA, "%02d:00–%02d:00", range.first, range.last + 1)

/** 区间内的条数。 */
internal fun countInRange(hourly: List<Int>, range: IntRange): Int =
    range.sumOf { hourly.getOrElse(it) { 0 } }

/** 消息时间：HH:mm（统计明细使用绝对时间，而不是主页的相对时间）。 */
internal fun formatClockTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(timestamp))

/** 近 N 天的日期范围：12/09–12/15。 */
internal fun formatDateRange(days: List<StatsDayPoint>): String {
    if (days.isEmpty()) return "—"
    return "${days.first().date}–${days.last().date}"
}

/**
 * 按 dayStart 取当天数据；跨零点后窗口滚动导致该天不在模型里时，
 * 用日期占位（0 条），保证详情页仍能正常渲染。
 */
internal fun StatsUiModel.dayPointOrEmpty(dayStart: Long): StatsDayPoint =
    days.firstOrNull { it.startTime == dayStart } ?: StatsDayPoint(
        label = SimpleDateFormat("E", Locale.CHINA).format(Date(dayStart)),
        date = SimpleDateFormat("M/d", Locale.CHINA).format(Date(dayStart)),
        count = 0,
        hourly = List(24) { 0 },
        startTime = dayStart
    )
