package com.dreamct.tingfeng.ui.home

/**
 * 主页堆叠卡片参数。
 *
 * 集中管理堆叠卡片栈的密度与折叠表现；界面风格的差异化数值
 * （卡片高度/间距/圆角）统一来自 TingStyleSpec，不在这里重复定义。
 */
object HFConfig {

    /** Card-to-card reveal strip height in the folded stack, in dp. */
    var stackPeekDp: Float = 28f

    /**
     * 底部 Dock 占位高度（dp）：展开区最后一张卡片允许压到 Dock 后面，
     * 折叠堆叠从 Dock 后方才开始露出。
     */
    var stackDockReserveDp: Float = 88f

    /** Number of staggered layers shown before deeper cards are fully covered. */
    var stackVisibleLayerCount: Int = 2

    /** 每深入一层的宽度缩放量（0.04 = 每层窄 4%）。 */
    var stackScaleStep: Float = 0.04f

    /** 后层卡片的最小缩放比例。 */
    var stackMinScale: Float = 0.72f

    /**
     * 顶部裁剪线（相对面板顶边的距离，单位 dp）：
     * 卡片滑出时超过该线的部分不再绘制，由顶栏覆盖。
     */
    var topClipDp: Float = 8f

    /** 卡片水平外边距，单位 dp。 */
    var cardMarginHorizontalDp: Int = 14
}
