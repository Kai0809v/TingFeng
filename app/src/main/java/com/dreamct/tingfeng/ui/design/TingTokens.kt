package com.dreamct.tingfeng.ui.design

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.dreamct.tingfeng.ui.components.TingGlassBlur
import com.dreamct.tingfeng.ui.components.TingGlassOpacity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR

/**
 * Compose 侧设计 token：由 [TingStyleSpec] + 当前主题 attr + 亮暗模式解析。
 * View 侧使用 [TingStyleSpec] 与 [resolveThemeColor] 自行换算，保证两边同源。
 */
@Immutable
data class TingTokens(
    val spec: TingStyleSpec,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val tertiaryContainer: Color,
    val outlineVariant: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val heroStyle: TextStyle,
    val pageTitleStyle: TextStyle,
    val sectionTitleStyle: TextStyle,
    val rowTitleStyle: TextStyle,
    val bodyStyle: TextStyle,
    val cardBodyStyle: TextStyle,
    val metaStyle: TextStyle,
    val overlineStyle: TextStyle
) {
    companion object
}

val LocalTingTokens = staticCompositionLocalOf<TingTokens> {
    error("TingTokens 未提供：请在 Compose 入口使用 TingStyleProvider(context)")
}

/**
 * Compose 页面统一入口：解析当前界面风格与主题配色，
 * 同时提供 [LocalTingTokens] 与 Material3 配色（开关/滑杆/单选等控件随主题变化）。
 *
 * [specOverride] 仅用于 Preview / 单元测试强制指定风格，运行时传 null。
 */
@Composable
fun TingStyleProvider(
    specOverride: TingStyleSpec? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    TingGlassOpacity.load(context)
    TingGlassBlur.load(context)
    val tokens = remember(specOverride) {
        TingTokens.resolve(context).let { resolved ->
            if (specOverride == null) resolved else resolved.copy(spec = specOverride)
        }
    }
    val colorScheme = remember(tokens, context) { tokens.toColorScheme(context) }
    CompositionLocalProvider(LocalTingTokens provides tokens) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

/**
 * 把应用主题 attr 解析出的 token 映射为 Material3 配色。
 *
 * 除显式 token 外，其余槽位也全部从当前主题 attr 解析（容器色、反色、次级色等），
 * 否则 Material 控件会落回 M3 默认的淡紫色板 —— 例如未选中开关的轨道用
 * [ColorScheme.surfaceContainerHighest]、弹窗/菜单用 surfaceContainer*、
 * 海拔着色用 surfaceTint。
 */
private fun TingTokens.toColorScheme(context: Context): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    fun themed(attrRes: Int, fallback: Color): Color =
        resolveThemeColor(context, attrRes, fallback.toArgb())
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = themed(MaterialR.attr.colorPrimaryInverse, primaryContainer),
        secondary = themed(MaterialR.attr.colorSecondary, primary),
        onSecondary = themed(MaterialR.attr.colorOnSecondary, onPrimary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = themed(MaterialR.attr.colorOnSecondaryContainer, onSurface),
        tertiary = themed(MaterialR.attr.colorTertiary, primary),
        onTertiary = themed(MaterialR.attr.colorOnTertiary, onPrimary),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = themed(MaterialR.attr.colorOnTertiaryContainer, onSurface),
        error = themed(AppCompatR.attr.colorError, base.error),
        onError = themed(MaterialR.attr.colorOnError, base.onError),
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = background,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceContainer,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = themed(MaterialR.attr.colorSurfaceInverse, onSurface),
        inverseOnSurface = themed(MaterialR.attr.colorOnSurfaceInverse, surface),
        outline = onSurfaceVariant.copy(alpha = 0.6f),
        outlineVariant = outlineVariant,
        surfaceDim = themed(MaterialR.attr.colorSurfaceDim, surfaceContainer),
        surfaceBright = themed(MaterialR.attr.colorSurfaceBright, surface),
        surfaceContainerLowest = themed(MaterialR.attr.colorSurfaceContainerLowest, surface),
        surfaceContainerLow = themed(MaterialR.attr.colorSurfaceContainerLow, surfaceContainer),
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = themed(MaterialR.attr.colorSurfaceContainerHigh, surfaceContainer),
        surfaceContainerHighest = themed(
            MaterialR.attr.colorSurfaceContainerHighest,
            surfaceContainer
        )
    )
}

/** 解析主题 attr（支持字面量与资源引用），失败返回 fallback。 */
fun resolveThemeColor(context: Context, attr: Int, fallback: Int): Color {
    val tv = TypedValue()
    if (!context.theme.resolveAttribute(attr, tv, true)) return Color(fallback)
    return if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
        Color(tv.data)
    } else {
        runCatching { Color(androidx.core.content.ContextCompat.getColor(context, tv.resourceId)) }
            .getOrDefault(Color(fallback))
    }
}

fun TingTokens.Companion.resolve(context: Context): TingTokens {
    val spec = TingStyleSpec.current(context)
    val dark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun color(attr: Int, fallback: Int): Color = resolveThemeColor(context, attr, fallback)
    val lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )
    val numberFamily = if (spec.monoNumbers) FontFamily.Monospace else FontFamily.SansSerif

    return TingTokens(
        spec = spec,
        isDark = dark,
        background = color(
            android.R.attr.colorBackground,
            if (dark) 0xFF101317.toInt() else 0xFFF4F5F7.toInt()
        ),
        surface = color(
            MaterialR.attr.colorSurface,
            if (dark) 0xFF1A1F24.toInt() else 0xFFFFFFFF.toInt()
        ),
        surfaceContainer = color(
            MaterialR.attr.colorSurfaceContainer,
            if (dark) 0xFF20262C.toInt() else 0xFFF1F3F6.toInt()
        ),
        onSurface = color(
            MaterialR.attr.colorOnSurface,
            if (dark) 0xFFE6E9EE.toInt() else 0xFF1B1B1F.toInt()
        ),
        onSurfaceVariant = color(
            MaterialR.attr.colorOnSurfaceVariant,
            if (dark) 0xFFB6BDC7.toInt() else 0xFF5A6068.toInt()
        ),
        primary = color(AppCompatR.attr.colorPrimary, 0xFF33618D.toInt()),
        onPrimary = color(MaterialR.attr.colorOnPrimary, 0xFFFFFFFF.toInt()),
        primaryContainer = color(
            MaterialR.attr.colorPrimaryContainer,
            if (dark) 0xFF2A3B4D.toInt() else 0xFFDCE6F2.toInt()
        ),
        onPrimaryContainer = color(
            MaterialR.attr.colorOnPrimaryContainer,
            if (dark) 0xFFE1ECF9.toInt() else 0xFF14263A.toInt()
        ),
        secondaryContainer = color(MaterialR.attr.colorSecondaryContainer, 0xFFD8E7EA.toInt()),
        tertiaryContainer = color(MaterialR.attr.colorTertiaryContainer, 0xFFE7DDED.toInt()),
        outlineVariant = color(
            MaterialR.attr.colorOutlineVariant,
            if (dark) 0xFF3B444E.toInt() else 0xFFD4D8DE.toInt()
        ),
        errorContainer = color(
            MaterialR.attr.colorErrorContainer,
            if (dark) 0xFF5B1F22.toInt() else 0xFFFFDAD6.toInt()
        ),
        onErrorContainer = color(
            MaterialR.attr.colorOnErrorContainer,
            if (dark) 0xFFFFDAD6.toInt() else 0xFF410002.toInt()
        ),
        heroStyle = TextStyle(
            fontFamily = if (spec.serifDisplay) FontFamily.Serif else FontFamily.SansSerif,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = if (spec.serifDisplay) FontWeight.Normal else FontWeight.SemiBold,
            letterSpacing = if (spec.serifDisplay) 0.2.sp else 0.sp
        ),
        pageTitleStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold
        ),
        sectionTitleStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold
        ),
        rowTitleStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium
        ),
        bodyStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            lineHeightStyle = lineHeightStyle
        ),
        cardBodyStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            lineHeightStyle = lineHeightStyle
        ),
        metaStyle = TextStyle(
            fontFamily = numberFamily,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontFeatureSettings = "tnum"
        ),
        overlineStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.Medium
        )
    )
}
