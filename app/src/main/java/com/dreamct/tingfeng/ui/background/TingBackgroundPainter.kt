package com.dreamct.tingfeng.ui.background

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import com.dreamct.tingfeng.ui.design.TingBackgroundKind
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.TingView
import kotlin.math.max
import kotlin.random.Random

/**
 * 内置「风」背景的统一绘制器：View 根背景与主页 Compose backdrop 共用，
 * 保证玻璃卡片采样到的底色与设置/统计页完全一致。
 *
 * 只做静态绘制：纸感噪点用 96×96 平铺 shader，极光用 3 个径向渐变，
 * 网格用细线；不逐帧动画、不分配大对象。
 */
object TingBackgroundPainter {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wallpaperPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private var noiseShader: BitmapShader? = null

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        context: Context,
        wallpaper: Bitmap?,
        wallpaperAlpha: Float
    ) {
        if (width <= 0 || height <= 0) return
        val spec = TingStyleSpec.current(context)
        val dark = TingView.isDark(context)
        val background = TingView.color(
            context, android.R.attr.colorBackground,
            if (dark) 0xFF101317.toInt() else 0xFFF4F5F7.toInt()
        )
        val primary = TingView.primary(context)
        val secondary = TingView.color(
            context, com.google.android.material.R.attr.colorSecondaryContainer, 0xFFD8E7EA.toInt()
        )
        val tertiary = TingView.color(
            context, com.google.android.material.R.attr.colorTertiaryContainer, 0xFFE7DDED.toInt()
        )
        val surface = TingView.surface(context)
        val outline = TingView.outlineVariant(context)

        // 主题为极简白灰时 primary 饱和度极低，直接拿来做背景会变成一片灰。
        // 此时给「流光/风眼」使用一组低饱和的签名冷色，保证三套风格可区分；
        // 主题本身有色彩时仍使用主题色，避免和用户选的配色打架。
        val hsv = FloatArray(3)
        Color.colorToHSV(primary, hsv)
        val monochromeTheme = hsv[1] < 0.12f
        val auraPrimary = if (monochromeTheme) 0xFF6F8CFF.toInt() else primary
        val auraSecondary = if (monochromeTheme) 0xFF5FD3C4.toInt() else secondary
        val auraTertiary = if (monochromeTheme) 0xFFC08CFF.toInt() else tertiary
        val paperBase = if (monochromeTheme) {
            blend(background, if (dark) 0xFF171A1D.toInt() else 0xFFF7F2E9.toInt(), 0.55f)
        } else {
            background
        }

        canvas.drawColor(if (spec.background == TingBackgroundKind.PAPER) paperBase else background)

        when (spec.background) {
            TingBackgroundKind.PAPER ->
                drawPaper(context, canvas, width, height, primary, secondary, tertiary, outline, dark)
            TingBackgroundKind.AURORA ->
                drawAurora(canvas, width, height, auraPrimary, auraSecondary, auraTertiary, dark)
            TingBackgroundKind.GRID ->
                drawGrid(context, canvas, width, height, auraPrimary, outline, dark)
        }

        if (wallpaper != null && wallpaperAlpha > 0.001f) {
            // 壁纸使用独立 Paint：与纸感/渐变共用 paint 时，
            // 残留的 shader/alpha 状态会让 drawBitmap 输出异常（整屏发白）。
            wallpaperPaint.alpha = (wallpaperAlpha.coerceIn(0f, 1f) * 255f).toInt()
            canvas.drawBitmap(
                wallpaper,
                null,
                Rect(0, 0, width, height),
                wallpaperPaint
            )
            // 壁纸遮罩：压低对比度，保证正文与顶栏可读。
            // 必须先 setColor 再 setAlpha——setColor 会把 alpha 重置为不透明，
            // 顺序颠倒会让遮罩变成整屏纯色，把壁纸完全盖住。
            paint.shader = null
            paint.color = surface
            paint.alpha = if (dark) 92 else 46
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.alpha = 255
        }

        // 顶部/底部暗角：顶栏标题、状态栏与 Dock 区域始终有底。
        // 壁纸开启时提高暗角强度，保证透明顶栏上的文字仍然可读。
        drawScrims(context, canvas, width, height, background, wallpaper != null)
    }

    private fun drawPaper(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        primary: Int,
        secondary: Int,
        tertiary: Int,
        outline: Int,
        dark: Boolean
    ) {
        paint.alpha = 255
        paint.shader = RadialGradient(
            width * 0.12f, height * 0.06f,
            max(width, height) * 0.82f,
            withAlpha(primary, if (dark) 0.14f else 0.11f),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = RadialGradient(
            width * 0.92f, height * 0.78f,
            max(width, height) * 0.66f,
            withAlpha(if (dark) secondary else tertiary, if (dark) 0.10f else 0.07f),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // 细噪点：纸质颗粒，平铺 shader 一次生成
        noiseShader?.let {
            paint.shader = it
            paint.alpha = if (dark) 20 else 14
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
            paint.alpha = 255
        }

        // 风线：从左上扫向右下的低对比曲线
        stroke.strokeWidth = TingView.dp(context, 1f).toFloat().coerceAtLeast(1f)
        stroke.color = withAlpha(primary, if (dark) 0.20f else 0.17f)
        val path = Path()
        val h = height.toFloat()
        val w = width.toFloat()
        path.moveTo(-w * 0.08f, h * 0.20f)
        path.cubicTo(w * 0.22f, h * 0.12f, w * 0.46f, h * 0.30f, w * 1.06f, h * 0.16f)
        canvas.drawPath(path, stroke)
        path.reset()
        path.moveTo(-w * 0.10f, h * 0.56f)
        path.cubicTo(w * 0.30f, h * 0.46f, w * 0.62f, h * 0.68f, w * 1.08f, h * 0.50f)
        canvas.drawPath(path, stroke)
        stroke.color = withAlpha(outline, if (dark) 0.28f else 0.42f)
        path.reset()
        path.moveTo(-w * 0.12f, h * 0.82f)
        path.cubicTo(w * 0.34f, h * 0.70f, w * 0.58f, h * 0.94f, w * 1.10f, h * 0.76f)
        canvas.drawPath(path, stroke)
    }

    private fun drawAurora(
        canvas: Canvas,
        width: Int,
        height: Int,
        primary: Int,
        secondary: Int,
        tertiary: Int,
        dark: Boolean
    ) {
        paint.alpha = 255
        val a = if (dark) 0.42f else 0.34f
        paint.shader = RadialGradient(
            width * 0.10f, height * 0.02f, max(width, height) * 0.72f,
            withAlpha(primary, a), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = RadialGradient(
            width * 0.92f, height * 0.24f, max(width, height) * 0.66f,
            withAlpha(secondary, a + 0.04f), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = RadialGradient(
            width * 0.46f, height * 0.96f, max(width, height) * 0.74f,
            withAlpha(tertiary, a + 0.02f), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    private fun drawGrid(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        primary: Int,
        outline: Int,
        dark: Boolean
    ) {
        paint.shader = null
        paint.alpha = 255
        paint.color = withAlpha(primary, if (dark) 0.16f else 0.12f)
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.34f, paint)

        paint.color = withAlpha(outline, if (dark) 0.26f else 0.38f)
        paint.strokeWidth = 1f
        val step = TingView.dp(context, 24f).toFloat().coerceAtLeast(8f)
        var x = 0f
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), paint)
            x += step
        }
        var y = 0f
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
            y += step
        }
    }

    private fun drawScrims(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        background: Int,
        wallpaperActive: Boolean
    ) {
        val dark = TingView.isDark(context)
        val topHeight = TingView.dp(context, 150f).toFloat().coerceAtLeast(1f)
        val topAlpha = when {
            wallpaperActive -> 0.90f
            dark -> 0.86f
            else -> 0.78f
        }
        paint.shader = LinearGradient(
            0f, 0f, 0f, topHeight,
            withAlpha(background, topAlpha),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawRect(0f, 0f, width.toFloat(), topHeight, paint)

        val bottomHeight = TingView.dp(context, 140f).toFloat().coerceAtLeast(1f)
        val bottomAlpha = when {
            // 壁纸开启时底部暗角保持克制：过强会把 Dock 后方与导航栏区域的壁纸
            // 压成一条灰白带，看起来像壁纸没有覆盖到手势条。
            wallpaperActive -> 0.42f
            dark -> 0.70f
            else -> 0.60f
        }
        paint.shader = LinearGradient(
            0f, height - bottomHeight, 0f, height.toFloat(),
            Color.TRANSPARENT,
            withAlpha(background, bottomAlpha),
            Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawRect(0f, height - bottomHeight, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    private fun ensureNoiseShader() {
        if (noiseShader != null) return
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val random = Random(7)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val v = random.nextInt(0, 256)
            pixels[i] = Color.argb(if (v > 210) 70 else 0, v, v, v)
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        noiseShader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    init {
        ensureNoiseShader()
    }

    private fun withAlpha(color: Int, alpha: Float): Int = Color.argb(
        (alpha.coerceIn(0f, 1f) * 255f).toInt(),
        Color.red(color), Color.green(color), Color.blue(color)
    )

    private fun blend(base: Int, overlay: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        return Color.argb(
            255,
            (Color.red(base) * (1 - t) + Color.red(overlay) * t).toInt(),
            (Color.green(base) * (1 - t) + Color.green(overlay) * t).toInt(),
            (Color.blue(base) * (1 - t) + Color.blue(overlay) * t).toInt()
        )
    }
}
