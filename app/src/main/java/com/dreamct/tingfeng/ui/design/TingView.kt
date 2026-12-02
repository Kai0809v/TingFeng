package com.dreamct.tingfeng.ui.design

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import androidx.annotation.AttrRes
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR

/** View 体系的设计 token 工具：与 Compose 侧 [TingTokens] 同源。 */
object TingView {

    fun dp(context: Context, value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics
    ).toInt()

    fun sp(context: Context, value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, context.resources.displayMetrics
    )

    @JvmStatic
    fun color(context: Context, @AttrRes attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attr, tv, true)) return fallback
        return if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            tv.data
        } else {
            runCatching { androidx.core.content.ContextCompat.getColor(context, tv.resourceId) }
                .getOrDefault(fallback)
        }
    }

    fun surface(context: Context): Int =
        color(context, MaterialR.attr.colorSurface, 0xFFFFFFFF.toInt())

    fun onSurface(context: Context): Int =
        color(context, MaterialR.attr.colorOnSurface, 0xFF1B1B1F.toInt())

    fun onSurfaceVariant(context: Context): Int =
        color(context, MaterialR.attr.colorOnSurfaceVariant, 0xFF5A6068.toInt())

    fun primary(context: Context): Int =
        color(context, AppCompatR.attr.colorPrimary, 0xFF33618D.toInt())

    fun outlineVariant(context: Context): Int =
        color(context, MaterialR.attr.colorOutlineVariant, 0xFFD4D8DE.toInt())

    fun isDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

    fun displayTypeface(context: Context): Typeface =
        Typeface.create(if (TingStyleSpec.current(context).serifDisplay) "serif" else "sans-serif", Typeface.NORMAL)

    fun numberTypeface(context: Context): Typeface = Typeface.create(
        if (TingStyleSpec.current(context).monoNumbers) "monospace" else "sans-serif",
        Typeface.NORMAL
    )

    /** 圆角面板背景：surface 以 [alpha] 叠在透明底上 + 1dp 描边。 */
    fun panelBackground(
        context: Context,
        cornerDp: Float,
        alpha: Float = 1f,
        stroke: Boolean = true
    ): GradientDrawable {
        val surface = surface(context)
        val fill = if (alpha >= 1f) surface else Color.argb(
            (alpha.coerceIn(0f, 1f) * 255).toInt(),
            Color.red(surface), Color.green(surface), Color.blue(surface)
        )
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, cornerDp).toFloat()
            setColor(fill)
            if (stroke) {
                setStroke(
                    context.resources.displayMetrics.density.toInt().coerceAtLeast(1),
                    outlineVariant(context)
                )
            }
        }
    }

    /** 把 View 的点击波纹保留为无边界样式（用于图标按钮）。 */
    fun applyBorderlessRipple(view: View) {
        val tv = TypedValue()
        if (view.context.theme.resolveAttribute(
                android.R.attr.selectableItemBackgroundBorderless, tv, true
            )
        ) {
            view.setBackgroundResource(tv.resourceId)
        }
    }
}
