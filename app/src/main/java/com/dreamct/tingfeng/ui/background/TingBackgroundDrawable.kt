package com.dreamct.tingfeng.ui.background

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.utilities.AppWallpaperApplier

/** 根内容视图背景：内置「风」背景 + 当前壁纸 + 暗角，与主页 Compose 采样同源。 */
class TingBackgroundDrawable(private val context: Context) : Drawable() {

    override fun draw(canvas: Canvas) {
        TingBackgroundPainter.draw(
            canvas = canvas,
            width = bounds.width(),
            height = bounds.height(),
            context = context,
            wallpaper = AppWallpaperApplier.currentWallpaperBitmap(),
            wallpaperAlpha = TingConfig.wallpaperAlpha(context)
        )
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
