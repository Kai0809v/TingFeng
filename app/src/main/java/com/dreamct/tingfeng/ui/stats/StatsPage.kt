package com.dreamct.tingfeng.ui.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dreamct.tingfeng.ui.components.TingPageScaffold

/**
 * 统计页（全 Compose）：顶栏 + 可滚动内容。
 * 数据聚合仍由 [StatsFragment] 在 IO 线程完成后通过 [model] 传入。
 */
@Composable
fun StatsPage(
    model: StatsUiModel?,
    subtitle: String,
    statusBarTopPx: Int,
    entranceTick: Int,
    modifier: Modifier = Modifier
) {
    TingPageScaffold(
        title = "通知风向",
        overline = "统计",
        subtitle = subtitle,
        statusBarTopPx = statusBarTopPx,
        entranceTick = entranceTick,
        modifier = modifier
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
        ) {
            StatsScreen(model = model)
        }
    }
}
