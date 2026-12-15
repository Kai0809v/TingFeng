@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.ui.animation.AnimatedCountText
import com.dreamct.tingfeng.ui.components.TingAppIcon
import com.dreamct.tingfeng.ui.components.TingBarChart
import com.dreamct.tingfeng.ui.components.TingNotificationTile
import com.dreamct.tingfeng.ui.components.TingTimeline
import com.dreamct.tingfeng.ui.design.LocalTingTokens

/** 应用详情中按天分组后的一组消息。 */
private data class AppDayGroup(
    val day: StatsDayPoint,
    val logs: List<NotificationLog>
)

/** 应用详情的扁平时间线项：日期节点 + 消息节点。 */
private sealed interface AppTimelineItem {
    data class Day(val group: AppDayGroup) : AppTimelineItem
    data class Message(val log: NotificationLog, val day: StatsDayPoint) : AppTimelineItem
}

/**
 * 应用详情：从「应用排行」的某一行共享扩展而来。
 *
 * 上方是应用信息卡（图标 / 包名 / 总量 / 日均 / 峰值 / 7 天迷你图），
 * 下方用「细绳 + 结」的时间线串起同一应用的消息：结旁是时间，卡片不再重复应用身份。
 * 滚过头部后，顶部浮动胶囊显示当前可见日期与条数。
 */
@Composable
internal fun StatsAppMessagesPage(
    model: StatsUiModel,
    target: StatsDetailTarget.AppMessages,
    app: StatsAppItem?,
    messages: StatsMessagesState,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    onOpenLog: (NotificationLog) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val tokens = LocalTingTokens.current
    val listState = rememberLazyListState()
    val appName = app?.appName ?: target.appName
    val totalCount = app?.count ?: 0
    val dailyCounts = app?.dailyCounts ?: List(model.windowDays) { 0 }
    val heroModifier = sharedTransitionScope.statsSharedBounds(
        key = "stats:app:${target.packageName}",
        animatedVisibilityScope = animatedVisibilityScope
    )
    val peakIndex = remember(dailyCounts) {
        dailyCounts.indices.maxByOrNull { dailyCounts[it] } ?: -1
    }
    val peakText = if (peakIndex >= 0 && dailyCounts[peakIndex] > 0) {
        "${model.dayLabels.getOrElse(peakIndex) { "" }} ${dailyCounts[peakIndex]} 条"
    } else {
        "—"
    }
    val trend = signedPercent(totalCount, app?.previousCount ?: 0) ?: "—"

    val groups = remember(messages, model.days) {
        val loaded = messages as? StatsMessagesState.Loaded
        if (loaded == null) {
            emptyList()
        } else {
            model.days.mapNotNull { day ->
                val dayLogs = loaded.logs.filter {
                    it.time >= day.startTime && it.time < day.startTime + STATS_DAY_MS
                }
                if (dayLogs.isEmpty()) null else AppDayGroup(day, dayLogs)
            }.reversed()
        }
    }
    val timelineItems = remember(groups) {
        groups.flatMap { group ->
            listOf(AppTimelineItem.Day(group)) +
                    group.logs.map { AppTimelineItem.Message(it, group.day) }
        }
    }
    val itemDays = remember(timelineItems) {
        listOf<StatsDayPoint?>(null, null) + timelineItems.map { item ->
            when (item) {
                is AppTimelineItem.Day -> item.group.day
                is AppTimelineItem.Message -> item.day
            }
        }
    }
    val activeDay by remember(itemDays) {
        derivedStateOf { itemDays.getOrNull(listState.firstVisibleItemIndex) }
    }
    val activeDayCount = remember(activeDay, groups) {
        activeDay?.let { day ->
            groups.firstOrNull { it.day.startTime == day.startTime }?.logs?.size ?: 0
        } ?: 0
    }

    // 绳子入场：只在首次拿到非空消息时自上而下画一次，删除/刷新不重播。
    val rope = remember { Animatable(0f) }
    var ropePlayed by remember(target.packageName) { mutableStateOf(false) }
    LaunchedEffect(messages) {
        val loaded = messages as? StatsMessagesState.Loaded ?: return@LaunchedEffect
        if (!ropePlayed && loaded.logs.isNotEmpty()) {
            ropePlayed = true
            rope.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520)
            )
        }
    }

    StatsDetailChrome(
        title = appName,
        subtitle = "近 ${model.windowDays} 天 · ${totalCount} 条",
        statusBarTopPx = statusBarTopPx,
        onBack = onBack
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = contentPadding
            ) {
                item(key = "app-hero") {
                    StatsPanel(modifier = heroModifier) {
                        // 共享元素自身负责展开/淡入，这里不再套 StaggeredReveal，
                        // 避免 LazyColumn 回收头部后滚回来时重播入场。
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TingAppIcon(
                                    packageName = target.packageName,
                                    appName = appName,
                                    size = 46.dp,
                                    corner = 13.dp
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp)
                                ) {
                                    Text(
                                        text = appName,
                                        style = tokens.sectionTitleStyle,
                                        color = tokens.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = target.packageName,
                                        style = tokens.metaStyle,
                                        color = tokens.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                AnimatedCountText(
                                    value = totalCount,
                                    style = tokens.heroStyle.copy(
                                        fontSize = 44.sp,
                                        lineHeight = 50.sp
                                    ),
                                    color = tokens.onSurface,
                                    delayMillis = 220
                                )
                                Text(
                                    text = "条",
                                    style = tokens.bodyStyle,
                                    color = tokens.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 6.dp, bottom = 7.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatsHeroStat(
                                    label = "日均",
                                    value = formatPerDay(
                                        totalCount.toDouble() / model.windowDays
                                    ),
                                    tokens = tokens,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsHeroDivider(tokens)
                                StatsHeroStat(
                                    label = "峰值日",
                                    value = peakText,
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
                                    valueColor = if (trend == "—") {
                                        tokens.onSurface
                                    } else {
                                        tokens.primary
                                    },
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .padding(start = 14.dp)
                                )
                            }
                            TingBarChart(
                                values = dailyCounts,
                                labels = model.dayLabels,
                                modifier = Modifier.padding(top = 14.dp),
                                barHeight = 54.dp,
                                barWidth = 12.dp,
                                showValues = false,
                                highlightPeak = true
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "近 ${model.windowDays} 天",
                                    style = tokens.metaStyle,
                                    color = tokens.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatDateRange(model.days),
                                    style = tokens.metaStyle,
                                    color = tokens.primary
                                )
                            }
                        }
                    }
                }

                item(key = "timeline-title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "消息时间线",
                            style = tokens.sectionTitleStyle,
                            color = tokens.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (messages is StatsMessagesState.Loaded) {
                                "${messages.logs.size} 条"
                            } else {
                                "载入中…"
                            },
                            style = tokens.metaStyle,
                            color = tokens.onSurfaceVariant
                        )
                    }
                }

                when (messages) {
                    is StatsMessagesState.Loaded -> {
                        if (messages.logs.isEmpty()) {
                            item(key = "empty") {
                                StatsEmptyMessages(
                                    text = "这 ${model.windowDays} 天没有该应用的消息记录"
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = timelineItems,
                                key = { _, item -> timelineItemKey(item) }
                            ) { index, item ->
                                when (item) {
                                    is AppTimelineItem.Day -> TingTimeline(
                                        label = "",
                                        isFirst = index == 0,
                                        isLast = index == timelineItems.lastIndex,
                                        emphasized = true,
                                        showConnector = false,
                                        progress = { rope.value }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${item.group.day.label} ${item.group.day.date}",
                                                style = tokens.rowTitleStyle,
                                                color = tokens.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${item.group.logs.size} 条",
                                                style = tokens.metaStyle,
                                                color = tokens.onSurfaceVariant
                                            )
                                        }
                                    }

                                    is AppTimelineItem.Message -> TingTimeline(
                                        label = formatClockTime(item.log.time),
                                        isFirst = index == 0,
                                        isLast = index == timelineItems.lastIndex,
                                        progress = { rope.value }
                                    ) {
                                        TingNotificationTile(
                                            log = item.log,
                                            showApp = false,
                                            showTime = false,
                                            onClick = { onOpenLog(item.log) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        items(count = 3) {
                            StatsMessageSkeleton()
                        }
                    }
                }
            }

            val showCapsule = timelineItems.isNotEmpty() &&
                    listState.firstVisibleItemIndex >= 2 &&
                    activeDay != null
            AnimatedVisibility(
                visible = showCapsule,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = contentPadding.calculateTopPadding() + 8.dp),
                enter = fadeIn(tween(durationMillis = 180)) +
                        slideInVertically(tween(durationMillis = 200)) { -it / 2 },
                exit = fadeOut(tween(durationMillis = 140)) +
                        slideOutVertically(tween(durationMillis = 160)) { -it / 2 }
            ) {
                DayCapsule(day = activeDay, count = activeDayCount)
            }
        }
    }
}

private fun timelineItemKey(item: AppTimelineItem): String = when (item) {
    is AppTimelineItem.Day -> "day:${item.group.day.startTime}"
    is AppTimelineItem.Message -> "log:${item.log.id}"
}

/** 顶部浮动的当前日期胶囊：显示正在浏览的那一天与条数。 */
@Composable
private fun DayCapsule(day: StatsDayPoint?, count: Int) {
    val tokens = LocalTingTokens.current
    val shape = RoundedCornerShape(999.dp)
    val text = day?.let { "${it.label} ${it.date} · $count 条" } ?: ""
    Row(
        modifier = Modifier
            .shadow(elevation = 6.dp, shape = shape)
            .clip(shape)
            .background(tokens.surface.copy(alpha = 0.94f))
            .border(1.dp, tokens.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(tokens.primary)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                fadeIn(tween(durationMillis = 160)) togetherWith
                        fadeOut(tween(durationMillis = 120))
            },
            label = "dayCapsuleText"
        ) { value ->
            Text(
                text = value,
                style = tokens.metaStyle,
                color = tokens.onSurface,
                maxLines = 1
            )
        }
    }
}
