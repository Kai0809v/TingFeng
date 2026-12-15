@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.ui.animation.AnimatedCountText
import com.dreamct.tingfeng.ui.components.TingHourBarChart
import com.dreamct.tingfeng.ui.components.TingNotificationTile
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import kotlin.math.roundToInt

/**
 * 日详情：从「七天明细」的某一行共享扩展而来。
 *
 * 头部是当天的汇总（总数 / 占比 / 最活跃时段 / 24 小时分布），
 * 下方复用通知卡列表展示当天消息；点击卡片打开主页同款通知详情。
 */
@Composable
internal fun StatsDayMessagesPage(
    model: StatsUiModel,
    day: StatsDayPoint,
    messages: StatsMessagesState,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    onOpenLog: (NotificationLog) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val tokens = LocalTingTokens.current
    val heroModifier = sharedTransitionScope.statsSharedBounds(
        key = "stats:day:${day.startTime}",
        animatedVisibilityScope = animatedVisibilityScope
    )
    val peakRange = peakHourRange(day.hourly)
    val dailyAverage = (model.total.toDouble() / model.windowDays).roundToInt()
    val logs = (messages as? StatsMessagesState.Loaded)?.logs.orEmpty()

    StatsDetailChrome(
        title = "${day.label} · ${day.date}",
        subtitle = "共 ${day.count} 条",
        statusBarTopPx = statusBarTopPx,
        onBack = onBack
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "day-hero") {
                StatsPanel(modifier = heroModifier) {
                    // 共享元素自身负责展开/淡入，这里不再套 StaggeredReveal，
                    // 避免 LazyColumn 回收头部后滚回来时重播入场。
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "当天回顾",
                                style = tokens.overlineStyle,
                                color = tokens.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "占近 ${model.windowDays} 天 ${formatPercent(day.count, model.total)}",
                                style = tokens.metaStyle,
                                color = tokens.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            AnimatedCountText(
                                value = day.count,
                                style = tokens.heroStyle.copy(
                                    fontSize = 44.sp,
                                    lineHeight = 50.sp
                                ),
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
                                label = "最活跃",
                                value = peakRange?.let { formatHourRange(it) } ?: "—",
                                tokens = tokens,
                                modifier = Modifier.weight(1f)
                            )
                            StatsHeroDivider(tokens)
                            StatsHeroStat(
                                label = "峰值时段",
                                value = peakRange?.let {
                                    "${countInRange(day.hourly, it)} 条"
                                } ?: "—",
                                tokens = tokens,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 14.dp)
                            )
                            StatsHeroDivider(tokens)
                            StatsHeroStat(
                                label = "较日均",
                                value = signedPercent(day.count, dailyAverage) ?: "—",
                                tokens = tokens,
                                valueColor = tokens.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 14.dp)
                            )
                        }
                        TingHourBarChart(
                            hourly = day.hourly,
                            modifier = Modifier.padding(top = 14.dp),
                            barHeight = 48.dp
                        )
                    }
                }
            }

            item(key = "day-section") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "当天消息",
                        style = tokens.sectionTitleStyle,
                        color = tokens.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (messages is StatsMessagesState.Loaded) {
                            "${logs.size} 条"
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
                            StatsEmptyMessages(text = "这一天没有消息记录")
                        }
                    } else {
                        items(messages.logs, key = { it.id }) { log ->
                            TingNotificationTile(
                                log = log,
                                showApp = true,
                                showTime = true,
                                onClick = { onOpenLog(log) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                else -> {
                    items(count = 3) {
                        StatsMessageSkeleton()
                    }
                }
            }

            item(key = "bottom-space") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
