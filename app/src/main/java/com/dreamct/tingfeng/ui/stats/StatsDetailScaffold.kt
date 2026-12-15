@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dreamct.tingfeng.ui.stats

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.ui.components.TingCard
import com.dreamct.tingfeng.ui.components.TingPageScaffold
import com.dreamct.tingfeng.ui.components.WindLineArt
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingTokens

/**
 * 统计详情页外壳：只负责 [TingPageScaffold] 的顶栏 / 背景 / 返回按钮，
 * 内容区自行决定用 Column 还是 LazyColumn。
 *
 * 详情页不预留 Dock 高度（打开详情时外壳会淡出 Dock），
 * 底部用 24dp 额外留白 + 骨架自带的状态栏安全区兜底。
 */
@Composable
internal fun StatsDetailChrome(
    title: String,
    subtitle: String,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    TingPageScaffold(
        title = title,
        overline = "统计",
        subtitle = subtitle,
        statusBarTopPx = statusBarTopPx,
        entranceTick = 0,
        onBack = onBack,
        includeDockInset = false,
        extraBottomPadding = 24.dp
    ) { contentPadding -> content(contentPadding) }
}

/**
 * 普通详情页骨架：16dp 边距 + 可滚动 Column。
 * 消息明细页改用 [StatsDetailChrome] + LazyColumn。
 */
@Composable
internal fun StatsDetailScaffold(
    title: String,
    subtitle: String,
    statusBarTopPx: Int,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    StatsDetailChrome(
        title = title,
        subtitle = subtitle,
        statusBarTopPx = statusBarTopPx,
        onBack = onBack
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

/**
 * 统计面板：列表卡片与详情页 hero 使用同一材质，保证共享元素扩展时
 * 表面（surface + 描边 + 圆角）完全连续，不会出现材质跳变。
 */
@Composable
internal fun StatsPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    TingCard(modifier = modifier) {
        Column(modifier = Modifier.padding(20.dp), content = content)
    }
}

/** hero 三列指标中的一列（日均 / 峰值 / 趋势等）。 */
@Composable
internal fun StatsHeroStat(
    label: String,
    value: String,
    tokens: TingTokens,
    modifier: Modifier = Modifier,
    valueColor: Color = tokens.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = tokens.metaStyle,
            color = tokens.onSurfaceVariant
        )
        Text(
            text = value,
            style = tokens.rowTitleStyle.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** hero 指标之间的细竖线。 */
@Composable
internal fun StatsHeroDivider(tokens: TingTokens) {
    Box(
        modifier = Modifier
            .height(26.dp)
            .width(1.dp)
            .background(tokens.outlineVariant.copy(alpha = 0.7f))
    )
}

/** 消息明细加载中的占位卡（与通知卡同圆角，避免列表高度跳变）。 */
@Composable
internal fun StatsMessageSkeleton(modifier: Modifier = Modifier) {
    val tokens = LocalTingTokens.current
    val shape = RoundedCornerShape(tokens.spec.cardCornerDp.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(shape)
            .background(tokens.surface.copy(alpha = 0.55f))
            .border(1.dp, tokens.outlineVariant.copy(alpha = 0.35f), shape)
    )
}

/** 消息明细空态（日详情 / 应用详情共用）。 */
@Composable
internal fun StatsEmptyMessages(
    text: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    StatsPanel(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WindLineArt(
                color = tokens.primary.copy(alpha = 0.35f),
                modifier = Modifier.size(width = 140.dp, height = 72.dp)
            )
            Text(
                text = text,
                style = tokens.bodyStyle,
                color = tokens.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

/**
 * 统计卡片 ↔ 详情 hero 的共享元素 modifier。
 *
 * 列表卡片与详情 hero 必须使用同一个 [key]；展开/收回由 [SharedTransitionScope]
 * 自动插值，时长统一 420ms。用法：
 * ```
 * val modifier = sharedTransitionScope.statsSharedBounds("stats:rhythm", animatedVisibilityScope)
 * StatsPanel(modifier = modifier) { ... }
 * ```
 */
@Composable
internal fun SharedTransitionScope.statsSharedBounds(
    key: String,
    animatedVisibilityScope: AnimatedVisibilityScope
): Modifier = Modifier.sharedBounds(
    sharedContentState = rememberSharedContentState(key),
    animatedVisibilityScope = animatedVisibilityScope,
    boundsTransform = { _, _ ->
        tween(durationMillis = 420, easing = FastOutSlowInEasing)
    }
)
