package com.dreamct.tingfeng.ui.design

import android.content.Context

/**
 * 界面风格：当前只保留「风笺」一套。
 *
 * 页面的尺寸、材质与字体仍统一走 [TingStyleSpec]，
 * 保留枚举是为了让业务代码不必关心具体风格值。
 */
enum class UiStyle(
    val id: String,
    val displayName: String
) {
    WIND_NOTE(
        "wind_note",
        "风笺"
    );

    companion object {
        const val DEFAULT_ID = "wind_note"

        /** 当前界面风格（固定风笺） */
        @JvmStatic
        fun current(@Suppress("UNUSED_PARAMETER") context: Context): UiStyle = WIND_NOTE
    }
}
