package com.dreamct.tingfeng.ui.home

import android.content.Context
import android.util.TypedValue
import androidx.core.content.ContextCompat

/**
 * 通知卡片样式定义：类型常量、渐变预设与主题色解析。
 *
 * 卡片绘制由 [ComposeNotificationPanel] 读取同一份配置完成；
 * 设置页复用这里的常量、预设列表与主题色工具。
 */
object CardStyleEngine {

    // ---- 样式类型常量（与 TingConfig 存储值一致） ----
    const val TYPE_DYNAMIC = "dynamic"
    const val TYPE_GRADIENT = "gradient"
    const val TYPE_LIQUID = "liquid"
    const val TYPE_GLASS = "glass"
    const val TYPE_CUSTOM = "custom"

    /** 渐变配色预设：[id] 持久化到 TingConfig，[name] 展示在设置页色卡下方 */
    data class GradientPreset(val id: String, val name: String, val colors: List<Int>)

    /** 渐变配色预设列表（设置页卡片式展示，扇形色板取 [colors]） */
    val GRADIENT_PRESETS = listOf(
        GradientPreset("dawn", "晨曦", listOf(0xFFFF9A8B, 0xFFFF6A88, 0xFFFF99AC).map { it.toInt() }),
        GradientPreset("sakura", "樱粉", listOf(0xFFF78CA0, 0xFFF9748F).map { it.toInt() }),
        GradientPreset("ocean", "海风", listOf(0xFF4FACFE, 0xFF00F2FE).map { it.toInt() }),
        GradientPreset("lime", "青柠", listOf(0xFF43E97B, 0xFF38F9D7).map { it.toInt() }),
        GradientPreset("dusk", "暮色", listOf(0xFFA18CD1, 0xFFFBC2EB).map { it.toInt() }),
        GradientPreset("amber", "琥珀", listOf(0xFFF6D365, 0xFFFDA085).map { it.toInt() })
    )

    /** 按预设 id 查找渐变预设，找不到回退第一个 */
    fun findPreset(id: String): GradientPreset =
        GRADIENT_PRESETS.firstOrNull { it.id == id } ?: GRADIENT_PRESETS.first()

    /**
     * 解析主题属性颜色（属性值可能是字面量或资源引用），
     * 解析失败返回 [fallback]。
     */
    fun themeColor(context: Context, attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attr, tv, true)) return fallback
        return if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            tv.data
        } else {
            try {
                ContextCompat.getColor(context, tv.resourceId)
            } catch (e: Exception) {
                fallback
            }
        }
    }
}
