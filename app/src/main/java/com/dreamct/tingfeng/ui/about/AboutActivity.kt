package com.dreamct.tingfeng.ui.about

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingView
import com.dreamct.tingfeng.ui.theme.TingTheme
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.dreamct.tingfeng.utilities.applyStatusBarIconAppearance
import com.dreamct.tingfeng.utilities.resolveStatusBarTop

/**
 * 关于页宿主（独立 Activity）：整页由 Compose 绘制，
 * 背景、顶栏材质与设置页共用同一套主题 / 风格 token。
 */
class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        TingTheme.applyTo(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        // 与主界面一致：首帧就按解析出的状态栏高度给顶栏留出材质区域
        val statusBarTop = resolveStatusBarTop(this)
        val content = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                TingStyleProvider {
                    AboutScreen(
                        statusBarTopPx = statusBarTop,
                        onBack = { onBackPressedDispatcher.onBackPressed() }
                    )
                }
            }
        }
        setContentView(content)

        // 背景与应用主界面同源：内置背景 / 应用内壁纸
        AppWallpaperApplier.applyConfigured(this)
        applyStatusBarIconAppearance(window, window.decorView, TingView.surface(this))
    }

    override fun onStart() {
        super.onStart()
        AppWallpaperApplier.applyConfigured(this)
    }
}
