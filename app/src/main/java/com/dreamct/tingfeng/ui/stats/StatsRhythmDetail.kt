@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.ui.animation.AnimatedCountText
import com.dreamct.tingfeng.ui.animation.StaggeredReveal
import com.dreamct.tingfeng.ui.components.TingBarChart
import com.dreamct.tingfeng.ui.components.TingChevronEnter
import com.dreamct.tingfeng.ui.components.TingDivider
import com.dreamct.tingfeng.ui.components.TingHourBarChart
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingTokens

/**
 * 每日节奏详情：从「每日节奏」卡片共享扩展而来。
 *
 * 结构：hero（共享元素，含 7 天放大图 + 选中日摘要）→ 时段剖面（24 小时）
 * → 观察洞察 → 七天明细（可继续下钻到当天的消息）。
 * 内容按 [StaggeredReveal] 错峰入场；七天明细除外，它含有下一级共享元素源。
 */
@Composable
internal fun StatsRhythmDetail(
    model: StatsUiModel,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    onOpenDay: (StatsDayPoint) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val tokens = LocalTingTokens.current
    val peakIndex = remember(model.dailyCounts) {
        val peak = model.dailyCounts.maxOrNull() ?: 0
        model.dailyCounts.indexOfFirst { it == peak && peak > 0 }
            .takeIf { it >= 0 }
            ?: model.dailyCounts.lastIndex.coerceAtLeast(0)
    }
    var selectedDay by remember(model.dailyCounts) {
        mutableIntStateOf(peakIndex.coerceIn(0, model.days.lastIndex.coerceAtLeast(0)))
    }
    val selected = model.days.getOrElse(selectedDay) { model.days.last() }
    val heroModifier = sharedTransitionScope.statsSharedBounds(
        key = "stats:rhythm",
        animatedVisibilityScope = animatedVisibilityScope
    )
    val peakDay = model.days.maxByOrNull { it.count }
    val trend = signedPercent(model.total, model.previousTotal) ?: "—"

    StatsDetailScaffold(
        title = "每日节奏",
        subtitle = "近 ${model.windowDays} 天 · 共 ${model.total} 条",
        statusBarTopPx = statusBarTopPx,
        onBack = onBack
    ) {
        // ---- Hero：与列表卡片共享同一节点 ----
        StatsPanel(modifier = heroModifier) {
            StaggeredReveal(index = 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "节奏概览",
                            style = tokens.overlineStyle,
                            color = tokens.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "近 ${model.windowDays} 天",
                            style = tokens.metaStyle,
                            color = tokens.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        AnimatedCountText(
                            value = model.total,
                            style = tokens.heroStyle.copy(fontSize = 44.sp, lineHeight = 50.sp),
                            color = tokens.onSurface,
                            delayMillis = 220
                        )
                        Text(
                            text = "条通知",
                            style = tokens.bodyStyle,
                            color = tokens.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, bottom = 7.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatsHeroStat(
                            label = "日均",
                            value = formatPerDay(model.total.toDouble() / model.windowDays),
                            tokens = tokens,
                            modifier = Modifier.weight(1f)
                        )
                        StatsHeroDivider(tokens)
                        StatsHeroStat(
                            label = "峰值日",
                            value = peakDay?.let { "${it.label} ${it.count} 条" } ?: "—",
                            tokens = tokens,
                            modifier = Modifier
                                .weight(1.15f)
                                .padding(start = 14.dp)
                        )
                        StatsHeroDivider(tokens)
                        StatsHeroStat(
                            label = "较上期",
                            value = trend,
                            tokens = tokens,
                            valueColor = if (trend == "—") tokens.onSurface else tokens.primary,
                            modifier = Modifier
                                .weight(0.85f)
                                .padding(start = 14.dp)
                        )
                    }
                    TingBarChart(
                        values = model.dailyCounts,
                        labels = model.dayLabels,
                        modifier = Modifier.padding(top = 16.dp),
                        barHeight = 132.dp,
                        barWidth = 26.dp,
                        selectedIndex = selectedDay,
                        onSelect = { selectedDay = it },
                        staggerMillis = 22
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selected.label} · ${selected.date}",
                            style = tokens.rowTitleStyle,
                            color = tokens.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${selected.count} 条 · 占 ${formatPercent(selected.count, model.total)}",
                            style = tokens.metaStyle,
                            color = tokens.primary
                        )
                    }
                }
            }
        }

        // ---- 时段剖面 ----
        StaggeredReveal(index = 1) {
            StatsPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "时段剖面",
                        style = tokens.sectionTitleStyle,
                        color = tokens.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${selected.label} · ${selected.count} 条",
                        style = tokens.metaStyle,
                        color = tokens.onSurfaceVariant
                    )
                }
                Crossfade(
                    targetState = selectedDay,
                    animationSpec = tween(durationMillis = 220),
                    label = "hourlyProfile"
                ) { dayIndex ->
                    val hourly = model.days.getOrElse(dayIndex) { model.days.last() }.hourly
                    TingHourBarChart(
                        hourly = hourly,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
                val peakRange = peakHourRange(selected.hourly)
                Text(
                    text = if (peakRange != null) {
                        "最活跃 ${formatHourRange(peakRange)} · ${countInRange(selected.hourly, peakRange)} 条"
                    } else {
                        "这一天还没有记录"
                    },
                    style = tokens.metaStyle,
                    color = tokens.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        // ---- 观察 ----
        StaggeredReveal(index = 2) {
            StatsPanel {
                Text(
                    text = "这 ${model.windowDays} 天的观察",
                    style = tokens.sectionTitleStyle,
                    color = tokens.onSurface
                )
                val totalPeakRange = peakHourRange(model.hourlyTotal)
                InsightRow(
                    label = "最活跃时段",
                    value = if (totalPeakRange != null) {
                        "${formatHourRange(totalPeakRange)} · ${countInRange(model.hourlyTotal, totalPeakRange)} 条"
                    } else {
                        "—"
                    },
                    tokens = tokens
                )
                TingDivider(startIndentDp = 0f)
                val quietDay = model.days.minByOrNull { it.count }
                InsightRow(
                    label = "最安静的一天",
                    value = quietDay?.let { "${it.label} · ${it.count} 条" } ?: "—",
                    tokens = tokens
                )
                TingDivider(startIndentDp = 0f)
                InsightRow(
                    label = "较上 ${model.windowDays} 天",
                    value = if (model.previousTotal <= 0) {
                        "上一窗口没有记录"
                    } else {
                        "${signedPercent(model.total, model.previousTotal) ?: "0%"}（上期 ${model.previousTotal} 条）"
                    },
                    tokens = tokens
                )
            }
        }

        // ---- 七天明细 ----
        // 不包在 StaggeredReveal 里：每一行都是下一级「当天消息」的共享元素源，
        // 从日详情返回时必须在场，否则共享元素会从一个透明/位移中的行开始。
        StatsPanel {
            Text(
                text = "七天明细",
                style = tokens.sectionTitleStyle,
                color = tokens.onSurface
            )
            model.days.forEachIndexed { index, day ->
                if (index > 0) TingDivider(startIndentDp = 0f)
                val dayShared = sharedTransitionScope.statsSharedBounds(
                    key = "stats:day:${day.startTime}",
                    animatedVisibilityScope = animatedVisibilityScope
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(dayShared)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDay(day) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = day.label,
                        style = tokens.bodyStyle,
                        color = tokens.onSurfaceVariant,
                        modifier = Modifier.width(38.dp)
                    )
                    Text(
                        text = day.date,
                        style = tokens.metaStyle,
                        color = tokens.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${day.count} 条",
                        style = tokens.rowTitleStyle,
                        color = tokens.onSurface
                    )
                    Text(
                        text = formatPercent(day.count, model.total),
                        style = tokens.metaStyle,
                        color = tokens.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(52.dp)
                    )
                    TingChevronEnter(tint = tokens.onSurfaceVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
private fun InsightRow(
    label: String,
    value: String,
    tokens: TingTokens
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = tokens.bodyStyle,
            color = tokens.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = tokens.rowTitleStyle.copy(fontWeight = FontWeight.SemiBold),
            color = tokens.onSurface,
            maxLines = 1
        )
    }
}
