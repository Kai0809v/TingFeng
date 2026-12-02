package com.dreamct.tingfeng.ui.design

import android.content.Context

/** 内置背景类型（自定义壁纸开启时由壁纸覆盖）。 */
enum class TingBackgroundKind { PAPER, AURORA, GRID }

/** 顶栏材质变体。 */
enum class TingHeaderVariant { EDITORIAL, GLASS, COMPACT }

/** 底部 Dock 变体（LIQUID = Backdrop 实时模糊/折射玻璃，需 API 31+）。 */
enum class TingDockVariant { PAPER, AURORA, INSTRUMENT, LIQUID }

/** 展示字体族：风笺用衬线，风眼用等宽数字。 */
enum class TingDisplayFont { SERIF, SANS, MONO }

/**
 * 界面风格的纯数据 token（不依赖 Compose / View，可被两边共同读取）。
 *
 * 数值单位：dp / sp。页面只允许在「顶栏、背景、Dock、面板材质、密度」
 * 五处读取这些 token，禁止在业务代码里散落 `if (style == ...)`。
 */
data class TingStyleSpec(
    val style: UiStyle,
    val background: TingBackgroundKind,
    val header: TingHeaderVariant,
    val dock: TingDockVariant,
    val displayFont: TingDisplayFont,
    val cardHeightDp: Float,
    val cardGapDp: Float,
    val cardCornerDp: Float,
    val panelCornerDp: Float,
    val rowHeightDp: Float,
    val headerExpandedDp: Float,
    val headerCollapsedDp: Float,
    val horizontalPaddingDp: Float,
    val sectionSpacingDp: Float,
    /** 顶栏/面板是否使用半透明玻璃材质（仅视觉近似，不启用实时模糊） */
    val glassChrome: Boolean,
    /** 是否用衬线字体显示大日期 / 大数字 */
    val serifDisplay: Boolean,
    /** 时间/统计数字是否用等宽字体 */
    val monoNumbers: Boolean
) {

    companion object {

        fun of(style: UiStyle): TingStyleSpec = when (style) {
            UiStyle.WIND_NOTE -> TingStyleSpec(
                style = style,
                background = TingBackgroundKind.PAPER,
                header = TingHeaderVariant.EDITORIAL,
                dock = TingDockVariant.PAPER,
                displayFont = TingDisplayFont.SERIF,
                cardHeightDp = 120f,
                cardGapDp = 8f,
                cardCornerDp = 22f,
                panelCornerDp = 22f,
                rowHeightDp = 64f,
                headerExpandedDp = 136f,
                // 76dp：给「日期 + 摘要 + 状态胶囊」留足高度，并在压缩态多留 4dp 下边距
                headerCollapsedDp = 76f,
                horizontalPaddingDp = 16f,
                sectionSpacingDp = 24f,
                glassChrome = false,
                serifDisplay = true,
                monoNumbers = false
            )

            // 液态玻璃：顶栏改为圆角玻璃材质，Dock 使用 Backdrop 实时模糊/折射；
            // 背景与卡片密度沿用风笺，避免布局回归。系统 API 不足时 Dock 自动回退。
            UiStyle.LIQUID_GLASS -> TingStyleSpec(
                style = style,
                background = TingBackgroundKind.PAPER,
                header = TingHeaderVariant.GLASS,
                dock = TingDockVariant.LIQUID,
                displayFont = TingDisplayFont.SANS,
                cardHeightDp = 120f,
                cardGapDp = 8f,
                cardCornerDp = 22f,
                panelCornerDp = 22f,
                rowHeightDp = 64f,
                headerExpandedDp = 136f,
                headerCollapsedDp = 76f,
                horizontalPaddingDp = 16f,
                sectionSpacingDp = 24f,
                glassChrome = true,
                serifDisplay = false,
                monoNumbers = false
            )
        }

        @JvmStatic
        fun current(context: Context): TingStyleSpec =
            of(UiStyle.current(context))
    }
}
