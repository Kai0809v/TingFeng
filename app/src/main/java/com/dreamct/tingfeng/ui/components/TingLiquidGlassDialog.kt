package com.dreamct.tingfeng.ui.components

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.WindowManager
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.TingView
import com.google.android.material.bottomsheet.BottomSheetDialog

/**
 * 底部弹窗的液态玻璃适配（仅液态玻璃风格 + API 31+）：
 *
 * - 利用系统窗口背景模糊（Window.setBackgroundBlurRadius）实现实时毛玻璃；
 * - 弹层背景改为半透明白色内衬 + 1dp 高光描边 + 顶部圆角；
 * - 降低系统遮罩，让背后的页面内容仍可见。
 *
 * API 24–30 或风笺风格不做任何修改，保持原有不透明弹层。
 */
object TingLiquidGlassDialog {

    @JvmStatic
    fun applyGlass(dialog: BottomSheetDialog) {
        if (Build.VERSION.SDK_INT < 31) return
        val context = dialog.context
        if (!TingStyleSpec.current(context).glassChrome) return
        val density = context.resources.displayMetrics.density
        fun dp(value: Float): Int = (value * density).toInt()

        dialog.setOnShowListener {
            val sheet = dialog.findViewById<View>(
                com.google.android.material.R.id.design_bottom_sheet
            ) ?: return@setOnShowListener
            val dark = TingView.isDark(context)
            val surface = TingView.surface(context)
            // 系统窗口模糊在部分设备/模拟器上不可用；弹窗内衬用高不透明度，
            // 只保留轻微透光与高光边框，避免背后文字穿透影响阅读。
            val fill = if (dark) {
                Color.argb(0xF4, Color.red(surface), Color.green(surface), Color.blue(surface))
            } else {
                Color.argb(0xF2, 255, 255, 255)
            }
            val stroke = if (dark) 0x4DFFFFFF else 0x80FFFFFF.toInt()
            val radius = dp(28f).toFloat()
            sheet.background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
                setColor(fill)
                setStroke(dp(1f).coerceAtLeast(1), stroke)
            }
            dialog.window?.let { window ->
                // FLAG_BLUR_BEHIND 在部分 ROM 上仍是窗口模糊的触发条件；
                // API 31+ 再叠加背景模糊半径，二者兼容并存。
                @Suppress("DEPRECATION")
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(dp(16f))
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount(0.16f)
            }
        }
    }
}
