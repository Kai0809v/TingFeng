package com.dreamct.tingfeng.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 页面外壳（Dock）共享的二级页状态。
 *
 * 统计详情页位于 pager 内部，Dock 在外壳层，两者不在同一棵子树；
 * 用这个轻量状态让外壳在详情打开时淡出 Dock，返回后淡入。
 */
internal object PageChromeState {

    /** 统计详情页打开时为 true。 */
    var detailOverlayOpen by mutableStateOf(false)
}
