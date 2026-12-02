package com.dreamct.tingfeng.ui.home

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.View
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR
import androidx.core.content.ContextCompat
import com.dreamct.tingfeng.service.TingConfig

/**
 * 通知卡片样式引擎：实现 [HFConfig.NotificationCardStyle] 预留的样式钩子，
 * 把设置页"卡片样式"中保存的配置（[TingConfig]）应用到旧版 View 卡片回退。
 * API 31+ 的主页卡片由 [ComposeNotificationPanel] 读取同一份配置并绘制。
 *
 * 样式类型（与设置页单选项一一对应）：
 *  - [TYPE_DYNAMIC]  动态颜色：跟随系统主题的三段色相柔和渐变 + 左上高光；
 *  - [TYPE_GRADIENT] 渐变配色：[GRADIENT_PRESETS] 中的预设（设置页以扇形色卡展示）；
 *  - [TYPE_LIQUID]   液态玻璃：Compose Backdrop 的折射 + 受光高光，View 版本回退为清透冷白玻璃表面；
 *  - [TYPE_GLASS]    毛玻璃：Compose Backdrop 负责实时采样与模糊，View 版本回退为半透明玻璃表面；
 *  - [TYPE_CUSTOM]   用户自定义图片（上传指定规格图片）——占位，功能后续开发，
 *                    当前回退为动态颜色。
 *
 * 用法：HomeFragment 中 `HFConfig.cardStyle = CardStyleEngine`，
 * 卡片创建时（[onCardCreated]）自动应用当前配置；设置页更改样式/滑块后
 * 由 [refreshAttachedCards] 实时刷新主页已常驻的卡片（ViewPager2 下主页
 * 视图不随切页重建，必须主动重应用）。
 */
object CardStyleEngine : HFConfig.NotificationCardStyle {

    // ---- 样式类型常量（与 TingConfig 存储值一致） ----
    const val TYPE_DYNAMIC = "dynamic"
    const val TYPE_GRADIENT = "gradient"
    const val TYPE_LIQUID = "liquid"
    const val TYPE_GLASS = "glass"
    const val TYPE_CUSTOM = "custom"

    /** 平均亮度低于该值（≈132/255）判为深底 → 使用浅色文字 */
    private const val LIGHT_TEXT_LUMINANCE = 132_000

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

    override fun onCardCreated(card: NotificationCardView) {
        applyStyle(card)
    }

    /**
     * 数据绑定时重新应用样式：RecyclerView 回收缓存中的卡片在样式切换时
     * 不在视图树上（refreshAttachedCards 遍历不到），之后从缓存复用时
     * 不一定重新走 onCreate，绑定阶段兜底保证样式始终是当前配置。
     */
    override fun onCardBound(card: NotificationCardView, log: com.dreamct.tingfeng.data.NotificationLog) {
        applyStyle(card)
    }

    /** 按当前持久化配置应用卡片样式 */
    fun applyStyle(card: NotificationCardView) {
        when (TingConfig.cardStyleType(card.context)) {
            TYPE_LIQUID -> applyLiquidGlass(card)
            TYPE_GLASS -> applyGlass(card)
            TYPE_GRADIENT ->
                applyGradientColors(card, findPreset(TingConfig.cardGradientId(card.context)).colors)
            // TODO(TYPE_CUSTOM): 用户自定义图片背景（上传指定规格图片），功能后续开发
            else -> applyDynamic(card)
        }
    }

    /**
     * 动态颜色：跟随系统主题的三段色相柔和渐变。
     * 取 colorPrimary / colorSecondary / colorTertiary 与 colorSurface 大面积
     * 混合形成极淡的色相流动而非整卡单色；再叠一层左上高光斜带，模拟受光面
     * 的明暗层次。亮/暗模式用不同的混合比——亮色更淡（避免中灰发闷），暗色
     * 稍浓（保持卡片与深色页底的对比）。文字颜色按渐变平均亮度选择。
     */
    private fun applyDynamic(card: NotificationCardView) {
        val ctx = card.context
        val surface = themeColor(ctx, MaterialR.attr.colorSurface, 0xFFFFFFFF.toInt())
        val primary = themeColor(ctx, AppCompatR.attr.colorPrimary, 0xFF415F91.toInt())
        val secondary = themeColor(ctx, MaterialR.attr.colorSecondary, primary)
        val tertiary = themeColor(ctx, MaterialR.attr.colorTertiary, secondary)
        val dark = isNightMode(ctx)
        val colors = intArrayOf(
            blend(primary, surface, if (dark) 0.70f else 0.86f),
            blend(secondary, surface, if (dark) 0.50f else 0.70f),
            blend(tertiary, surface, if (dark) 0.68f else 0.84f)
        )
        val light = averageLuminance(colors) < LIGHT_TEXT_LUMINANCE
        card.setCardBackgroundColor(Color.TRANSPARENT)
        applyLayeredFill(
            card, colors,
            sheenAlpha = if (light) 0x1E else 0x55, // 深底用弱高光，避免雾面发灰
            edgeAlpha = 0
        )
        setTextColors(card, light = light)
    }

    /** View-host fallback surface. Compose cards provide the actual backdrop blur. */
    private fun applyGlass(card: NotificationCardView) {
        val dark = isNightMode(card.context)
        // Keep this layer translucent so the Compose backdrop sampled underneath remains visible.
        val colors = if (dark) intArrayOf(
            0xB8262A2F.toInt(),
            0xB821252A.toInt(),
            0xB81B1F24.toInt()
        ) else intArrayOf(
            0xB8FFFFFF.toInt(),
            0xB8F7FAFD.toInt(),
            0xB8EDF3F8.toInt()
        )
        card.setCardBackgroundColor(Color.TRANSPARENT)
        applyLayeredFill(
            card, colors,
            sheenAlpha = if (dark) 0x1C else 0x48, // 受光面高光（玻璃质感的关键）
            edgeAlpha = if (dark) 0x38 else 0x8C  // 白色亮边勾勒玻璃边缘
        )
        setTextColors(card, light = dark)
    }

    /** 渐变背景（渐变色整体与 colorSurface 混 32% 淡化：顶栏已淡化为极浅
     *  色相流动，卡片渐变同步降饱和避免喧宾夺主）。文字颜色按渐变特性选择：
     *  有色渐变（淡化后仍保色相）用浅色文字；无彩灰阶渐变（极简白灰主题的
     *  动态配色混白后接近中灰）白字对比不足，自动切深色文字保证可见性。 */
    private fun applyGradientColors(card: NotificationCardView, colors: List<Int>) {
        val surface = themeColor(card.context, MaterialR.attr.colorSurface, 0xFFFFFFFF.toInt())
        val blended = colors.map { blend(it, surface, 0.32f) }
        card.setCardBackgroundColor(Color.TRANSPARENT)
        card.styleContainer.background = buildDrawable(card, blended.toIntArray(), strokeColor = 0)
        // 取渐变最亮端的通道极差作灰度判据（最浅处决定浅色文字的可读性）：
        // 通道差 > 12 视为有色相（浅色文字），否则视为灰阶（深色文字）
        val brightest = blended.maxBy { luminance(it) }
        val grayness = maxOf(Color.red(brightest), Color.green(brightest), Color.blue(brightest)) -
            minOf(Color.red(brightest), Color.green(brightest), Color.blue(brightest))
        setTextColors(card, light = grayness > 12, shadow = false)
    }

    /**
     * 液态玻璃（View 回退实现）：真实折射/模糊由 API 31+ 的 Compose 卡片提供，
     * 这里用低不透明度冷白渐变 + 强受光高光 + 白色亮边近似清透的玻璃质感。
     */
    private fun applyLiquidGlass(card: NotificationCardView) {
        val dark = isNightMode(card.context)
        val colors = if (dark) intArrayOf(
            0x5A262C34,
            0x4821262C,
            0x3620252B
        ) else intArrayOf(
            0x66FFFFFF,
            0x52FDFEFF,
            0x3DF2F7FC
        )
        card.setCardBackgroundColor(Color.TRANSPARENT)
        applyLayeredFill(
            card, colors,
            sheenAlpha = if (dark) 0x26 else 0x5A, // 液态玻璃的受光面对比更明显
            edgeAlpha = if (dark) 0x4A else 0xA0   // 白色亮边勾勒玻璃边缘
        )
        setTextColors(card, light = dark)
    }

    /** 把当前样式重新应用到视图树中所有已附加的通知卡片（样式配置变更后调用）。 */
    @JvmStatic
    fun refreshAttachedCards(root: View) {
        if (root is NotificationCardView) applyStyle(root)
        if (root is android.view.ViewGroup) {
            for (index in 0 until root.childCount) refreshAttachedCards(root.getChildAt(index))
        }
    }

    /** 构建圆角渐变背景（圆角与卡片一致；strokeColor 传 0 表示不描边） */
    private fun buildDrawable(view: View, colors: IntArray, strokeColor: Int): GradientDrawable {
        val drawable = GradientDrawable(GradientDrawable.Orientation.TL_BR, colors)
        drawable.cornerRadius = view.dp(HFConfig.cardCornerRadiusDp)
        if (strokeColor != 0) {
            drawable.setStroke(view.dp(1f).toInt(), strokeColor)
        }
        return drawable
    }

    /**
     * 多层柔和背景：三段渐变底色 +（可选）左上高光斜带 +（可选）白色亮边。
     * 全部是普通 Drawable 图层（不含 RenderNode），软件画布截图场景安全。
     * [sheenAlpha] / [edgeAlpha] 传 0 表示不叠加该层。
     */
    private fun applyLayeredFill(
        card: NotificationCardView,
        colors: IntArray,
        sheenAlpha: Int,
        edgeAlpha: Int
    ) {
        val radius = card.dp(HFConfig.cardCornerRadiusDp)
        val layers = ArrayList<Drawable>(3)
        layers += GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            cornerRadius = radius
        }
        if (sheenAlpha > 0) {
            // 左上受光 → 右下渐隐：模拟玻璃/釉面的一束反射光
            layers += GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(setAlpha(0xFFFFFF, sheenAlpha), setAlpha(0xFFFFFF, 0))
            ).apply { cornerRadius = radius }
        }
        if (edgeAlpha > 0) {
            layers += GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = radius
                setStroke(card.dp(1f).toInt().coerceAtLeast(1), setAlpha(0xFFFFFF, edgeAlpha))
            }
        }
        card.styleContainer.background =
            if (layers.size == 1) layers[0] else LayerDrawable(layers.toTypedArray())
    }

    /** 当前是否暗色模式（玻璃、文字配色等的明暗判据） */
    private fun isNightMode(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    /** 颜色数组的平均感知亮度（0~255×1000，仅用于明暗判定） */
    private fun averageLuminance(colors: IntArray): Int =
        if (colors.isEmpty()) 0 else colors.sumOf { luminance(it) } / colors.size

    /** 按背景明暗调整卡片文字颜色（浅色文字可选投影） */
    private fun setTextColors(card: NotificationCardView, light: Boolean, shadow: Boolean = false) {
        if (light) {
            card.titleText.setTextColor(Color.WHITE)
            card.contentText.setTextColor(0xF0FFFFFF.toInt())
            card.metaText.setTextColor(0xB3FFFFFF.toInt())
            card.timeText.setTextColor(0xB3FFFFFF.toInt())
            if (shadow) {
                card.titleText.setShadowLayer(2f, 0f, 1f, 0x66000000.toInt())
            } else {
                card.titleText.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            }
        } else {
            card.titleText.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            card.titleText.setTextColor(0xDE1B1B1F.toInt())
            card.contentText.setTextColor(0xE61B1B1F.toInt())
            card.metaText.setTextColor(0x611B1B1F.toInt())
            card.timeText.setTextColor(0x611B1B1F.toInt())
        }
    }

    /** 颜色插值：ratio = 0 返回 [color]，1 返回 [other] */
    private fun blend(color: Int, other: Int, ratio: Float): Int = Color.argb(
        255,
        lerp(Color.red(color), Color.red(other), ratio),
        lerp(Color.green(color), Color.green(other), ratio),
        lerp(Color.blue(color), Color.blue(other), ratio)
    )

    private fun lerp(a: Int, b: Int, ratio: Float): Int =
        (a * (1f - ratio) + b * ratio).toInt().coerceIn(0, 255)

    /** 感知亮度加权值（0~255×1000，仅用于相对比较） */
    private fun luminance(color: Int): Int =
        Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114

    /** 保留颜色 RGB，替换 alpha（0~255） */
    private fun setAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    /**
     * 解析主题属性颜色（属性值可能是字面量或资源引用），
     * 解析失败返回 [fallback]。避免直接引用 material R（IDE 索引问题）。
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

    private fun View.dp(v: Float): Float = v * resources.displayMetrics.density
}
