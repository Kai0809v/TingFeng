package com.dreamct.tingfeng.utilities

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors

/**
 * 状态栏图标外观按指定视图当前实际背景色自适应（主页/搜索页顶栏覆盖状态栏区域）：
 *  - 背景亮度 > 0.5（浅色，如亮色主题的 colorSurface）→ 深色图标；
 *  - 背景亮度 <= 0.5（深色，如暗色主题的 colorSurface）→ 浅色图标。
 *
 * 顶栏颜色来自主题 colorSurface（随亮/暗主题自动切换），因此无需感知当前
 * 主题模式，读一次主题解析值即可在两种模式下都得到可读的状态栏图标。
 * 读取基于 context 主题解析、不依赖布局完成，onViewCreated 即可调用。
 */
fun applyStatusBarIconAppearance(window: Window, decorView: View, backgroundView: View) {
    applyStatusBarIconAppearance(
        window,
        decorView,
        MaterialColors.getColor(backgroundView, MaterialR.attr.colorSurface)
    )
}

/** Compose 页面入口：顶栏背景为 Compose 绘制，直接按解析出的 ARGB 自适应图标颜色。 */
fun applyStatusBarIconAppearance(window: Window, decorView: View, backgroundColor: Int) {
    WindowCompat.getInsetsController(window, decorView).isAppearanceLightStatusBars =
        Color.luminance(backgroundColor) > 0.5f
}

/**
 * 视图创建首帧即需要的状态栏高度。
 *
 * 主题切换 recreate 后，ViewPager2 内的页面会在窗口首轮布局中创建，
 * 此时根窗口 insets 可能尚未分发/尚未就绪（监听器稍后才回调），
 * 页面若等到回调再设置几何，首帧会表现为顶栏不越界（与状态栏割裂）
 * 且页面高度少一个状态栏（卡片折叠区上抬）。这里在创建视图前同步解析：
 * 优先读窗口根 insets，拿不到（或为 0）时回退到系统资源值。
 */
fun resolveStatusBarTop(activity: Activity): Int {
    val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
    val top = insets?.getInsets(WindowInsetsCompat.Type.systemBars())?.top ?: 0
    if (top > 0) return top
    val resId = activity.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resId > 0) activity.resources.getDimensionPixelSize(resId) else 0
}
