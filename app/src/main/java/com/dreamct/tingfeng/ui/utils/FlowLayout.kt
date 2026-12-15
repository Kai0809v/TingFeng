package com.dreamct.tingfeng.ui.utils

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import kotlin.math.max

/**
 * 简易流式布局：子 View 从左到右排列，一行放不下时自动换到下一行。
 *
 * - 支持子 View 的 [ViewGroup.MarginLayoutParams] 外边距；
 * - 子 View 的可用宽度不会超过容器内容宽度，超长内容由子 View 自行收缩/省略，
 *   保证每一行的项目都不会超出组件边界。
 */
class FlowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val horizontalPadding = paddingLeft + paddingRight
        val available = if (widthMode == MeasureSpec.UNSPECIFIED) {
            Int.MAX_VALUE
        } else {
            (widthSize - horizontalPadding).coerceAtLeast(0)
        }

        var lineWidth = 0
        var lineHeight = 0
        var contentHeight = 0
        var contentWidth = 0

        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.visibility == GONE) continue
            val lp = child.layoutParams as MarginLayoutParams
            val childAvailable =
                (available - lp.leftMargin - lp.rightMargin).coerceAtLeast(0)
            child.measure(
                MeasureSpec.makeMeasureSpec(childAvailable, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )

            val childWidth = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val childHeight = child.measuredHeight + lp.topMargin + lp.bottomMargin
            if (lineWidth > 0 && lineWidth + childWidth > available) {
                // 当前行装不下：换行
                contentHeight += lineHeight
                contentWidth = max(contentWidth, lineWidth)
                lineWidth = 0
                lineHeight = 0
            }
            lineWidth += childWidth
            lineHeight = max(lineHeight, childHeight)
        }
        contentHeight += lineHeight
        contentWidth = max(contentWidth, lineWidth)

        setMeasuredDimension(
            resolveSize(contentWidth + horizontalPadding, widthMeasureSpec),
            resolveSize(
                contentHeight + paddingTop + paddingBottom,
                heightMeasureSpec
            )
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val available = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        var x = paddingLeft
        var y = paddingTop
        var lineHeight = 0

        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.visibility == GONE) continue
            val lp = child.layoutParams as MarginLayoutParams
            val childWidth = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val childHeight = child.measuredHeight + lp.topMargin + lp.bottomMargin
            if (x > paddingLeft && x - paddingLeft + childWidth > available) {
                x = paddingLeft
                y += lineHeight
                lineHeight = 0
            }
            val left = x + lp.leftMargin
            val top = y + lp.topMargin
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            x += childWidth
            lineHeight = max(lineHeight, childHeight)
        }
    }

    override fun generateDefaultLayoutParams(): LayoutParams =
        MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)

    override fun generateLayoutParams(attrs: AttributeSet?): LayoutParams =
        MarginLayoutParams(context, attrs)

    override fun generateLayoutParams(p: LayoutParams?): LayoutParams =
        MarginLayoutParams(p ?: generateDefaultLayoutParams())

    override fun checkLayoutParams(p: LayoutParams?): Boolean = p is MarginLayoutParams
}
