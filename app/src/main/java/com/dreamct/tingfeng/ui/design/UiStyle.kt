package com.dreamct.tingfeng.ui.design

import android.content.Context
import com.dreamct.tingfeng.service.TingConfig

/**
 * 界面风格：决定应用整体的材质、顶栏与 Dock 形态。
 *
 * 页面的尺寸、材质与字体仍统一走 [TingStyleSpec]，
 * 业务代码只读取规格，不直接判断具体风格值。
 */
enum class UiStyle(
    val id: String,
    val displayName: String
) {
    WIND_NOTE(
        "wind_note",
        "风笺"
    ),
    LIQUID_GLASS(
        "liquid_glass",
        "液态玻璃"
    );

    companion object {
        const val DEFAULT_ID = "wind_note"

        /** 按持久化 id 解析风格，未知值回退风笺 */
        @JvmStatic
        fun fromId(id: String?): UiStyle =
            entries.firstOrNull { it.id == id } ?: WIND_NOTE

        /** 当前界面风格（读取 TingConfig 持久化配置） */
        @JvmStatic
        fun current(context: Context): UiStyle =
            fromId(TingConfig.uiStyle(context))
    }
}
