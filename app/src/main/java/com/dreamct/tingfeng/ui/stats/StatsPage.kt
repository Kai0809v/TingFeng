@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.ui.components.TingPageScaffold

/**
 * 统计页（全 Compose）：顶栏 + 可滚动内容。
 * 数据聚合仍由 [StatsFragment] 在 IO 线程完成后通过 [model] 传入。
 *
 * 列表、一级详情、消息明细在同一棵 Compose 树内切换：
 *  - [SharedTransitionLayout] 负责卡片 / 行 / 详情 hero 的共享元素扩展与收回；
 *  - [AnimatedContent] 负责页面级淡入淡出（详情带 12dp 左右的上浮）；
 *  - 列表滚动状态提升到这里，详情返回后仍停留在原位置。
 */
@Composable
fun StatsPage(
    model: StatsUiModel?,
    subtitle: String,
    statusBarTopPx: Int,
    entranceTick: Int,
    detail: StatsDetailTarget?,
    messages: StatsMessagesState,
    onNavigate: (StatsDetailTarget?) -> Unit,
    onOpenLog: (NotificationLog) -> Unit,
    modifier: Modifier = Modifier
) {
    // 数据被清空时自动收起详情，避免详情页展示空模型
    val activeDetail = detail?.takeIf { model != null && model.total > 0 }
    val listScroll = rememberScrollState()

    LaunchedEffect(detail, activeDetail, model?.total) {
        if (detail != null && activeDetail == null) onNavigate(null)
    }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = activeDetail,
            transitionSpec = {
                if (targetState != null) {
                    // 进入详情：无关元素先退场，目标页轻微上浮，共享元素继续扩展
                    (fadeIn(tween(durationMillis = 220, delayMillis = 40)) +
                            slideInVertically(tween(durationMillis = 260)) { it / 48 })
                        .togetherWith(fadeOut(tween(durationMillis = 180)))
                        .using(SizeTransform(clip = false))
                } else {
                    // 回到列表：详情快速淡出，列表恢复
                    (fadeIn(tween(durationMillis = 240)) togetherWith
                            fadeOut(tween(durationMillis = 160)))
                        .using(SizeTransform(clip = false))
                }
            },
            contentKey = { it?.token ?: "list" },
            label = "statsDetail"
        ) { target ->
            if (target == null) {
                TingPageScaffold(
                    title = "通知风向",
                    overline = "统计",
                    subtitle = subtitle,
                    statusBarTopPx = statusBarTopPx,
                    entranceTick = entranceTick
                ) { contentPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(listScroll)
                            .padding(contentPadding)
                    ) {
                        StatsScreen(
                            model = model,
                            onOpenDetail = onNavigate,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@AnimatedContent
                        )
                    }
                }
            } else {
                val currentModel = model ?: return@AnimatedContent
                val backToParent = { onNavigate(target.parent) }
                when (target) {
                    StatsDetailTarget.Rhythm -> StatsRhythmDetail(
                        model = currentModel,
                        statusBarTopPx = statusBarTopPx,
                        onBack = backToParent,
                        onOpenDay = { day ->
                            onNavigate(StatsDetailTarget.DayMessages(day.startTime))
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )

                    StatsDetailTarget.Apps -> StatsAppsDetail(
                        model = currentModel,
                        statusBarTopPx = statusBarTopPx,
                        onBack = backToParent,
                        onOpenApp = { app ->
                            onNavigate(
                                StatsDetailTarget.AppMessages(
                                    packageName = app.packageName,
                                    appName = app.appName
                                )
                            )
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )

                    is StatsDetailTarget.DayMessages -> StatsDayMessagesPage(
                        model = currentModel,
                        day = currentModel.dayPointOrEmpty(target.dayStart),
                        messages = messages,
                        statusBarTopPx = statusBarTopPx,
                        onBack = backToParent,
                        onOpenLog = onOpenLog,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )

                    is StatsDetailTarget.AppMessages -> StatsAppMessagesPage(
                        model = currentModel,
                        target = target,
                        app = currentModel.apps.firstOrNull {
                            it.packageName == target.packageName
                        },
                        messages = messages,
                        statusBarTopPx = statusBarTopPx,
                        onBack = backToParent,
                        onOpenLog = onOpenLog,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )
                }
            }
        }
    }
}
