package kai.dreamct.habitcalendar.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// ============================================================
// 应用主题调色板：定义 5 套 Material3 配色方案
// 包含默认的 Soft Focus（紫韵）以及暖色日落、清新薄荷、
// 深海蓝调、柔粉玫瑰四套扩展主题。每套主题均提供亮色与暗色模式。
// ============================================================

// ============================================================
// 默认主题：Soft Focus（默认紫韵）
// 颜色常量来自已有的 Color.kt，此处仅组装为 ColorScheme。
// ============================================================

private val softFocusLightColorScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val softFocusDarkColorScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

// ============================================================
// 主题：暖色日落 (WarmSunset)
// ============================================================

// --- 亮色模式 ---
val warmSunsetPrimaryLight = Color(0xFF8C5000)
val warmSunsetOnPrimaryLight = Color(0xFFFFFFFF)
val warmSunsetPrimaryContainerLight = Color(0xFFFFDCC2)
val warmSunsetOnPrimaryContainerLight = Color(0xFF2E1500)
val warmSunsetSecondaryLight = Color(0xFF9C4325)
val warmSunsetOnSecondaryLight = Color(0xFFFFFFFF)
val warmSunsetSecondaryContainerLight = Color(0xFFFFDBD0)
val warmSunsetOnSecondaryContainerLight = Color(0xFF3A0B00)
val warmSunsetTertiaryLight = Color(0xFF7A5900)
val warmSunsetOnTertiaryLight = Color(0xFFFFFFFF)
val warmSunsetTertiaryContainerLight = Color(0xFFFFDF98)
val warmSunsetOnTertiaryContainerLight = Color(0xFF261A00)
val warmSunsetErrorLight = Color(0xFFBA1A1A)
val warmSunsetOnErrorLight = Color(0xFFFFFFFF)
val warmSunsetErrorContainerLight = Color(0xFFFFDAD6)
val warmSunsetOnErrorContainerLight = Color(0xFF410002)
val warmSunsetBackgroundLight = Color(0xFFFFF8F5)
val warmSunsetOnBackgroundLight = Color(0xFF231A15)
val warmSunsetSurfaceLight = Color(0xFFFFF8F5)
val warmSunsetOnSurfaceLight = Color(0xFF231A15)
val warmSunsetSurfaceVariantLight = Color(0xFFF4DED3)
val warmSunsetOnSurfaceVariantLight = Color(0xFF53443D)
val warmSunsetOutlineLight = Color(0xFF85736B)
val warmSunsetOutlineVariantLight = Color(0xFFD7C2B8)
val warmSunsetScrimLight = Color(0xFF000000)
val warmSunsetInverseSurfaceLight = Color(0xFF382E29)
val warmSunsetInverseOnSurfaceLight = Color(0xFFFFEDE6)
val warmSunsetInversePrimaryLight = Color(0xFFFFB77C)
val warmSunsetSurfaceDimLight = Color(0xFFE8D6CD)
val warmSunsetSurfaceBrightLight = Color(0xFFFFF8F5)
val warmSunsetSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val warmSunsetSurfaceContainerLowLight = Color(0xFFFFF1EA)
val warmSunsetSurfaceContainerLight = Color(0xFFFDEBE2)
val warmSunsetSurfaceContainerHighLight = Color(0xFFF7E5DC)
val warmSunsetSurfaceContainerHighestLight = Color(0xFFF1DFD6)

private val warmSunsetLightColorScheme = lightColorScheme(
    primary = warmSunsetPrimaryLight,
    onPrimary = warmSunsetOnPrimaryLight,
    primaryContainer = warmSunsetPrimaryContainerLight,
    onPrimaryContainer = warmSunsetOnPrimaryContainerLight,
    secondary = warmSunsetSecondaryLight,
    onSecondary = warmSunsetOnSecondaryLight,
    secondaryContainer = warmSunsetSecondaryContainerLight,
    onSecondaryContainer = warmSunsetOnSecondaryContainerLight,
    tertiary = warmSunsetTertiaryLight,
    onTertiary = warmSunsetOnTertiaryLight,
    tertiaryContainer = warmSunsetTertiaryContainerLight,
    onTertiaryContainer = warmSunsetOnTertiaryContainerLight,
    error = warmSunsetErrorLight,
    onError = warmSunsetOnErrorLight,
    errorContainer = warmSunsetErrorContainerLight,
    onErrorContainer = warmSunsetOnErrorContainerLight,
    background = warmSunsetBackgroundLight,
    onBackground = warmSunsetOnBackgroundLight,
    surface = warmSunsetSurfaceLight,
    onSurface = warmSunsetOnSurfaceLight,
    surfaceVariant = warmSunsetSurfaceVariantLight,
    onSurfaceVariant = warmSunsetOnSurfaceVariantLight,
    outline = warmSunsetOutlineLight,
    outlineVariant = warmSunsetOutlineVariantLight,
    scrim = warmSunsetScrimLight,
    inverseSurface = warmSunsetInverseSurfaceLight,
    inverseOnSurface = warmSunsetInverseOnSurfaceLight,
    inversePrimary = warmSunsetInversePrimaryLight,
    surfaceDim = warmSunsetSurfaceDimLight,
    surfaceBright = warmSunsetSurfaceBrightLight,
    surfaceContainerLowest = warmSunsetSurfaceContainerLowestLight,
    surfaceContainerLow = warmSunsetSurfaceContainerLowLight,
    surfaceContainer = warmSunsetSurfaceContainerLight,
    surfaceContainerHigh = warmSunsetSurfaceContainerHighLight,
    surfaceContainerHighest = warmSunsetSurfaceContainerHighestLight,
)

// --- 暗色模式 ---
val warmSunsetPrimaryDark = Color(0xFFFFB77C)
val warmSunsetOnPrimaryDark = Color(0xFF4B2700)
val warmSunsetPrimaryContainerDark = Color(0xFF6B3B00)
val warmSunsetOnPrimaryContainerDark = Color(0xFFFFDCC2)
val warmSunsetSecondaryDark = Color(0xFFFFB59E)
val warmSunsetOnSecondaryDark = Color(0xFF5E1A05)
val warmSunsetSecondaryContainerDark = Color(0xFF7D2D17)
val warmSunsetOnSecondaryContainerDark = Color(0xFFFFDBD0)
val warmSunsetTertiaryDark = Color(0xFFF5C03A)
val warmSunsetOnTertiaryDark = Color(0xFF402D00)
val warmSunsetTertiaryContainerDark = Color(0xFF5C4200)
val warmSunsetOnTertiaryContainerDark = Color(0xFFFFDF98)
val warmSunsetErrorDark = Color(0xFFFFB4AB)
val warmSunsetOnErrorDark = Color(0xFF690005)
val warmSunsetErrorContainerDark = Color(0xFF93000A)
val warmSunsetOnErrorContainerDark = Color(0xFFFFDAD6)
val warmSunsetBackgroundDark = Color(0xFF1A120D)
val warmSunsetOnBackgroundDark = Color(0xFFF1DFD6)
val warmSunsetSurfaceDark = Color(0xFF1A120D)
val warmSunsetOnSurfaceDark = Color(0xFFF1DFD6)
val warmSunsetSurfaceVariantDark = Color(0xFF53443D)
val warmSunsetOnSurfaceVariantDark = Color(0xFFD7C2B8)
val warmSunsetOutlineDark = Color(0xFFA08D84)
val warmSunsetOutlineVariantDark = Color(0xFF53443D)
val warmSunsetScrimDark = Color(0xFF000000)
val warmSunsetInverseSurfaceDark = Color(0xFFF1DFD6)
val warmSunsetInverseOnSurfaceDark = Color(0xFF382E29)
val warmSunsetInversePrimaryDark = Color(0xFF8C5000)
val warmSunsetSurfaceDimDark = Color(0xFF1A120D)
val warmSunsetSurfaceBrightDark = Color(0xFF413731)
val warmSunsetSurfaceContainerLowestDark = Color(0xFF140D08)
val warmSunsetSurfaceContainerLowDark = Color(0xFF231A15)
val warmSunsetSurfaceContainerDark = Color(0xFF271E19)
val warmSunsetSurfaceContainerHighDark = Color(0xFF322823)
val warmSunsetSurfaceContainerHighestDark = Color(0xFF3D322C)

private val warmSunsetDarkColorScheme = darkColorScheme(
    primary = warmSunsetPrimaryDark,
    onPrimary = warmSunsetOnPrimaryDark,
    primaryContainer = warmSunsetPrimaryContainerDark,
    onPrimaryContainer = warmSunsetOnPrimaryContainerDark,
    secondary = warmSunsetSecondaryDark,
    onSecondary = warmSunsetOnSecondaryDark,
    secondaryContainer = warmSunsetSecondaryContainerDark,
    onSecondaryContainer = warmSunsetOnSecondaryContainerDark,
    tertiary = warmSunsetTertiaryDark,
    onTertiary = warmSunsetOnTertiaryDark,
    tertiaryContainer = warmSunsetTertiaryContainerDark,
    onTertiaryContainer = warmSunsetOnTertiaryContainerDark,
    error = warmSunsetErrorDark,
    onError = warmSunsetOnErrorDark,
    errorContainer = warmSunsetErrorContainerDark,
    onErrorContainer = warmSunsetOnErrorContainerDark,
    background = warmSunsetBackgroundDark,
    onBackground = warmSunsetOnBackgroundDark,
    surface = warmSunsetSurfaceDark,
    onSurface = warmSunsetOnSurfaceDark,
    surfaceVariant = warmSunsetSurfaceVariantDark,
    onSurfaceVariant = warmSunsetOnSurfaceVariantDark,
    outline = warmSunsetOutlineDark,
    outlineVariant = warmSunsetOutlineVariantDark,
    scrim = warmSunsetScrimDark,
    inverseSurface = warmSunsetInverseSurfaceDark,
    inverseOnSurface = warmSunsetInverseOnSurfaceDark,
    inversePrimary = warmSunsetInversePrimaryDark,
    surfaceDim = warmSunsetSurfaceDimDark,
    surfaceBright = warmSunsetSurfaceBrightDark,
    surfaceContainerLowest = warmSunsetSurfaceContainerLowestDark,
    surfaceContainerLow = warmSunsetSurfaceContainerLowDark,
    surfaceContainer = warmSunsetSurfaceContainerDark,
    surfaceContainerHigh = warmSunsetSurfaceContainerHighDark,
    surfaceContainerHighest = warmSunsetSurfaceContainerHighestDark,
)

// ============================================================
// 主题：清新薄荷 (FreshMint)
// ============================================================

// --- 亮色模式 ---
val freshMintPrimaryLight = Color(0xFF006C4C)
val freshMintOnPrimaryLight = Color(0xFFFFFFFF)
val freshMintPrimaryContainerLight = Color(0xFF6CFAC4)
val freshMintOnPrimaryContainerLight = Color(0xFF002114)
val freshMintSecondaryLight = Color(0xFF4A6357)
val freshMintOnSecondaryLight = Color(0xFFFFFFFF)
val freshMintSecondaryContainerLight = Color(0xFFCDE9DB)
val freshMintOnSecondaryContainerLight = Color(0xFF072019)
val freshMintTertiaryLight = Color(0xFF3F6374)
val freshMintOnTertiaryLight = Color(0xFFFFFFFF)
val freshMintTertiaryContainerLight = Color(0xFFC2E8FC)
val freshMintOnTertiaryContainerLight = Color(0xFF001F2A)
val freshMintErrorLight = Color(0xFFBA1A1A)
val freshMintOnErrorLight = Color(0xFFFFFFFF)
val freshMintErrorContainerLight = Color(0xFFFFDAD6)
val freshMintOnErrorContainerLight = Color(0xFF410002)
val freshMintBackgroundLight = Color(0xFFF5FBF6)
val freshMintOnBackgroundLight = Color(0xFF171D1A)
val freshMintSurfaceLight = Color(0xFFF5FBF6)
val freshMintOnSurfaceLight = Color(0xFF171D1A)
val freshMintSurfaceVariantLight = Color(0xFFDBE5DE)
val freshMintOnSurfaceVariantLight = Color(0xFF3F4944)
val freshMintOutlineLight = Color(0xFF6F7973)
val freshMintOutlineVariantLight = Color(0xFFBFC9C2)
val freshMintScrimLight = Color(0xFF000000)
val freshMintInverseSurfaceLight = Color(0xFF2C322E)
val freshMintInverseOnSurfaceLight = Color(0xFFEDF2ED)
val freshMintInversePrimaryLight = Color(0xFF4BDD9F)
val freshMintSurfaceDimLight = Color(0xFFD6DBD7)
val freshMintSurfaceBrightLight = Color(0xFFF5FBF6)
val freshMintSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val freshMintSurfaceContainerLowLight = Color(0xFFEFF5F0)
val freshMintSurfaceContainerLight = Color(0xFFE9EFEB)
val freshMintSurfaceContainerHighLight = Color(0xFFE3EAE5)
val freshMintSurfaceContainerHighestLight = Color(0xFFDEE4DF)

private val freshMintLightColorScheme = lightColorScheme(
    primary = freshMintPrimaryLight,
    onPrimary = freshMintOnPrimaryLight,
    primaryContainer = freshMintPrimaryContainerLight,
    onPrimaryContainer = freshMintOnPrimaryContainerLight,
    secondary = freshMintSecondaryLight,
    onSecondary = freshMintOnSecondaryLight,
    secondaryContainer = freshMintSecondaryContainerLight,
    onSecondaryContainer = freshMintOnSecondaryContainerLight,
    tertiary = freshMintTertiaryLight,
    onTertiary = freshMintOnTertiaryLight,
    tertiaryContainer = freshMintTertiaryContainerLight,
    onTertiaryContainer = freshMintOnTertiaryContainerLight,
    error = freshMintErrorLight,
    onError = freshMintOnErrorLight,
    errorContainer = freshMintErrorContainerLight,
    onErrorContainer = freshMintOnErrorContainerLight,
    background = freshMintBackgroundLight,
    onBackground = freshMintOnBackgroundLight,
    surface = freshMintSurfaceLight,
    onSurface = freshMintOnSurfaceLight,
    surfaceVariant = freshMintSurfaceVariantLight,
    onSurfaceVariant = freshMintOnSurfaceVariantLight,
    outline = freshMintOutlineLight,
    outlineVariant = freshMintOutlineVariantLight,
    scrim = freshMintScrimLight,
    inverseSurface = freshMintInverseSurfaceLight,
    inverseOnSurface = freshMintInverseOnSurfaceLight,
    inversePrimary = freshMintInversePrimaryLight,
    surfaceDim = freshMintSurfaceDimLight,
    surfaceBright = freshMintSurfaceBrightLight,
    surfaceContainerLowest = freshMintSurfaceContainerLowestLight,
    surfaceContainerLow = freshMintSurfaceContainerLowLight,
    surfaceContainer = freshMintSurfaceContainerLight,
    surfaceContainerHigh = freshMintSurfaceContainerHighLight,
    surfaceContainerHighest = freshMintSurfaceContainerHighestLight,
)

// --- 暗色模式 ---
val freshMintPrimaryDark = Color(0xFF4BDD9F)
val freshMintOnPrimaryDark = Color(0xFF003824)
val freshMintPrimaryContainerDark = Color(0xFF005238)
val freshMintOnPrimaryContainerDark = Color(0xFF6CFAC4)
val freshMintSecondaryDark = Color(0xFFB2CCBE)
val freshMintOnSecondaryDark = Color(0xFF1E352C)
val freshMintSecondaryContainerDark = Color(0xFF344B41)
val freshMintOnSecondaryContainerDark = Color(0xFFCDE9DB)
val freshMintTertiaryDark = Color(0xFFA6CCDF)
val freshMintOnTertiaryDark = Color(0xFF0A3545)
val freshMintTertiaryContainerDark = Color(0xFF274B5B)
val freshMintOnTertiaryContainerDark = Color(0xFFC2E8FC)
val freshMintErrorDark = Color(0xFFFFB4AB)
val freshMintOnErrorDark = Color(0xFF690005)
val freshMintErrorContainerDark = Color(0xFF93000A)
val freshMintOnErrorContainerDark = Color(0xFFFFDAD6)
val freshMintBackgroundDark = Color(0xFF0F1512)
val freshMintOnBackgroundDark = Color(0xFFDEE4DF)
val freshMintSurfaceDark = Color(0xFF0F1512)
val freshMintOnSurfaceDark = Color(0xFFDEE4DF)
val freshMintSurfaceVariantDark = Color(0xFF3F4944)
val freshMintOnSurfaceVariantDark = Color(0xFFBFC9C2)
val freshMintOutlineDark = Color(0xFF89938D)
val freshMintOutlineVariantDark = Color(0xFF3F4944)
val freshMintScrimDark = Color(0xFF000000)
val freshMintInverseSurfaceDark = Color(0xFFDEE4DF)
val freshMintInverseOnSurfaceDark = Color(0xFF2C322E)
val freshMintInversePrimaryDark = Color(0xFF006C4C)
val freshMintSurfaceDimDark = Color(0xFF0F1512)
val freshMintSurfaceBrightDark = Color(0xFF343A37)
val freshMintSurfaceContainerLowestDark = Color(0xFF0A0F0D)
val freshMintSurfaceContainerLowDark = Color(0xFF171D1A)
val freshMintSurfaceContainerDark = Color(0xFF1B211E)
val freshMintSurfaceContainerHighDark = Color(0xFF262B28)
val freshMintSurfaceContainerHighestDark = Color(0xFF303633)

private val freshMintDarkColorScheme = darkColorScheme(
    primary = freshMintPrimaryDark,
    onPrimary = freshMintOnPrimaryDark,
    primaryContainer = freshMintPrimaryContainerDark,
    onPrimaryContainer = freshMintOnPrimaryContainerDark,
    secondary = freshMintSecondaryDark,
    onSecondary = freshMintOnSecondaryDark,
    secondaryContainer = freshMintSecondaryContainerDark,
    onSecondaryContainer = freshMintOnSecondaryContainerDark,
    tertiary = freshMintTertiaryDark,
    onTertiary = freshMintOnTertiaryDark,
    tertiaryContainer = freshMintTertiaryContainerDark,
    onTertiaryContainer = freshMintOnTertiaryContainerDark,
    error = freshMintErrorDark,
    onError = freshMintOnErrorDark,
    errorContainer = freshMintErrorContainerDark,
    onErrorContainer = freshMintOnErrorContainerDark,
    background = freshMintBackgroundDark,
    onBackground = freshMintOnBackgroundDark,
    surface = freshMintSurfaceDark,
    onSurface = freshMintOnSurfaceDark,
    surfaceVariant = freshMintSurfaceVariantDark,
    onSurfaceVariant = freshMintOnSurfaceVariantDark,
    outline = freshMintOutlineDark,
    outlineVariant = freshMintOutlineVariantDark,
    scrim = freshMintScrimDark,
    inverseSurface = freshMintInverseSurfaceDark,
    inverseOnSurface = freshMintInverseOnSurfaceDark,
    inversePrimary = freshMintInversePrimaryDark,
    surfaceDim = freshMintSurfaceDimDark,
    surfaceBright = freshMintSurfaceBrightDark,
    surfaceContainerLowest = freshMintSurfaceContainerLowestDark,
    surfaceContainerLow = freshMintSurfaceContainerLowDark,
    surfaceContainer = freshMintSurfaceContainerDark,
    surfaceContainerHigh = freshMintSurfaceContainerHighDark,
    surfaceContainerHighest = freshMintSurfaceContainerHighestDark,
)

// ============================================================
// 主题：深海蓝调 (DeepOcean)
// ============================================================

// --- 亮色模式 ---
val deepOceanPrimaryLight = Color(0xFF005CB1)
val deepOceanOnPrimaryLight = Color(0xFFFFFFFF)
val deepOceanPrimaryContainerLight = Color(0xFFD4E3FF)
val deepOceanOnPrimaryContainerLight = Color(0xFF001C39)
val deepOceanSecondaryLight = Color(0xFF006780)
val deepOceanOnSecondaryLight = Color(0xFFFFFFFF)
val deepOceanSecondaryContainerLight = Color(0xFFB8EAFF)
val deepOceanOnSecondaryContainerLight = Color(0xFF001F28)
val deepOceanTertiaryLight = Color(0xFF006874)
val deepOceanOnTertiaryLight = Color(0xFFFFFFFF)
val deepOceanTertiaryContainerLight = Color(0xFF9EEFFD)
val deepOceanOnTertiaryContainerLight = Color(0xFF001F24)
val deepOceanErrorLight = Color(0xFFBA1A1A)
val deepOceanOnErrorLight = Color(0xFFFFFFFF)
val deepOceanErrorContainerLight = Color(0xFFFFDAD6)
val deepOceanOnErrorContainerLight = Color(0xFF410002)
val deepOceanBackgroundLight = Color(0xFFF8F9FF)
val deepOceanOnBackgroundLight = Color(0xFF191C20)
val deepOceanSurfaceLight = Color(0xFFF8F9FF)
val deepOceanOnSurfaceLight = Color(0xFF191C20)
val deepOceanSurfaceVariantLight = Color(0xFFDFE2EB)
val deepOceanOnSurfaceVariantLight = Color(0xFF43474E)
val deepOceanOutlineLight = Color(0xFF73777F)
val deepOceanOutlineVariantLight = Color(0xFFC3C6CF)
val deepOceanScrimLight = Color(0xFF000000)
val deepOceanInverseSurfaceLight = Color(0xFF2E3036)
val deepOceanInverseOnSurfaceLight = Color(0xFFEFF0F7)
val deepOceanInversePrimaryLight = Color(0xFFA6C8FF)
val deepOceanSurfaceDimLight = Color(0xFFD9DAE0)
val deepOceanSurfaceBrightLight = Color(0xFFF8F9FF)
val deepOceanSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val deepOceanSurfaceContainerLowLight = Color(0xFFF1F3FA)
val deepOceanSurfaceContainerLight = Color(0xFFECEEF4)
val deepOceanSurfaceContainerHighLight = Color(0xFFE6E8EE)
val deepOceanSurfaceContainerHighestLight = Color(0xFFE0E2E9)

private val deepOceanLightColorScheme = lightColorScheme(
    primary = deepOceanPrimaryLight,
    onPrimary = deepOceanOnPrimaryLight,
    primaryContainer = deepOceanPrimaryContainerLight,
    onPrimaryContainer = deepOceanOnPrimaryContainerLight,
    secondary = deepOceanSecondaryLight,
    onSecondary = deepOceanOnSecondaryLight,
    secondaryContainer = deepOceanSecondaryContainerLight,
    onSecondaryContainer = deepOceanOnSecondaryContainerLight,
    tertiary = deepOceanTertiaryLight,
    onTertiary = deepOceanOnTertiaryLight,
    tertiaryContainer = deepOceanTertiaryContainerLight,
    onTertiaryContainer = deepOceanOnTertiaryContainerLight,
    error = deepOceanErrorLight,
    onError = deepOceanOnErrorLight,
    errorContainer = deepOceanErrorContainerLight,
    onErrorContainer = deepOceanOnErrorContainerLight,
    background = deepOceanBackgroundLight,
    onBackground = deepOceanOnBackgroundLight,
    surface = deepOceanSurfaceLight,
    onSurface = deepOceanOnSurfaceLight,
    surfaceVariant = deepOceanSurfaceVariantLight,
    onSurfaceVariant = deepOceanOnSurfaceVariantLight,
    outline = deepOceanOutlineLight,
    outlineVariant = deepOceanOutlineVariantLight,
    scrim = deepOceanScrimLight,
    inverseSurface = deepOceanInverseSurfaceLight,
    inverseOnSurface = deepOceanInverseOnSurfaceLight,
    inversePrimary = deepOceanInversePrimaryLight,
    surfaceDim = deepOceanSurfaceDimLight,
    surfaceBright = deepOceanSurfaceBrightLight,
    surfaceContainerLowest = deepOceanSurfaceContainerLowestLight,
    surfaceContainerLow = deepOceanSurfaceContainerLowLight,
    surfaceContainer = deepOceanSurfaceContainerLight,
    surfaceContainerHigh = deepOceanSurfaceContainerHighLight,
    surfaceContainerHighest = deepOceanSurfaceContainerHighestLight,
)

// --- 暗色模式 ---
val deepOceanPrimaryDark = Color(0xFFA6C8FF)
val deepOceanOnPrimaryDark = Color(0xFF00315E)
val deepOceanPrimaryContainerDark = Color(0xFF004688)
val deepOceanOnPrimaryContainerDark = Color(0xFFD4E3FF)
val deepOceanSecondaryDark = Color(0xFF5CD5FA)
val deepOceanOnSecondaryDark = Color(0xFF003544)
val deepOceanSecondaryContainerDark = Color(0xFF004D61)
val deepOceanOnSecondaryContainerDark = Color(0xFFB8EAFF)
val deepOceanTertiaryDark = Color(0xFF82D3E0)
val deepOceanOnTertiaryDark = Color(0xFF00363D)
val deepOceanTertiaryContainerDark = Color(0xFF004F58)
val deepOceanOnTertiaryContainerDark = Color(0xFF9EEFFD)
val deepOceanErrorDark = Color(0xFFFFB4AB)
val deepOceanOnErrorDark = Color(0xFF690005)
val deepOceanErrorContainerDark = Color(0xFF93000A)
val deepOceanOnErrorContainerDark = Color(0xFFFFDAD6)
val deepOceanBackgroundDark = Color(0xFF111318)
val deepOceanOnBackgroundDark = Color(0xFFE0E2E9)
val deepOceanSurfaceDark = Color(0xFF111318)
val deepOceanOnSurfaceDark = Color(0xFFE0E2E9)
val deepOceanSurfaceVariantDark = Color(0xFF43474E)
val deepOceanOnSurfaceVariantDark = Color(0xFFC3C6CF)
val deepOceanOutlineDark = Color(0xFF8D9199)
val deepOceanOutlineVariantDark = Color(0xFF43474E)
val deepOceanScrimDark = Color(0xFF000000)
val deepOceanInverseSurfaceDark = Color(0xFFE0E2E9)
val deepOceanInverseOnSurfaceDark = Color(0xFF2E3036)
val deepOceanInversePrimaryDark = Color(0xFF005CB1)
val deepOceanSurfaceDimDark = Color(0xFF111318)
val deepOceanSurfaceBrightDark = Color(0xFF36393E)
val deepOceanSurfaceContainerLowestDark = Color(0xFF0C0E13)
val deepOceanSurfaceContainerLowDark = Color(0xFF191C20)
val deepOceanSurfaceContainerDark = Color(0xFF1D2025)
val deepOceanSurfaceContainerHighDark = Color(0xFF282A2F)
val deepOceanSurfaceContainerHighestDark = Color(0xFF32353A)

private val deepOceanDarkColorScheme = darkColorScheme(
    primary = deepOceanPrimaryDark,
    onPrimary = deepOceanOnPrimaryDark,
    primaryContainer = deepOceanPrimaryContainerDark,
    onPrimaryContainer = deepOceanOnPrimaryContainerDark,
    secondary = deepOceanSecondaryDark,
    onSecondary = deepOceanOnSecondaryDark,
    secondaryContainer = deepOceanSecondaryContainerDark,
    onSecondaryContainer = deepOceanOnSecondaryContainerDark,
    tertiary = deepOceanTertiaryDark,
    onTertiary = deepOceanOnTertiaryDark,
    tertiaryContainer = deepOceanTertiaryContainerDark,
    onTertiaryContainer = deepOceanOnTertiaryContainerDark,
    error = deepOceanErrorDark,
    onError = deepOceanOnErrorDark,
    errorContainer = deepOceanErrorContainerDark,
    onErrorContainer = deepOceanOnErrorContainerDark,
    background = deepOceanBackgroundDark,
    onBackground = deepOceanOnBackgroundDark,
    surface = deepOceanSurfaceDark,
    onSurface = deepOceanOnSurfaceDark,
    surfaceVariant = deepOceanSurfaceVariantDark,
    onSurfaceVariant = deepOceanOnSurfaceVariantDark,
    outline = deepOceanOutlineDark,
    outlineVariant = deepOceanOutlineVariantDark,
    scrim = deepOceanScrimDark,
    inverseSurface = deepOceanInverseSurfaceDark,
    inverseOnSurface = deepOceanInverseOnSurfaceDark,
    inversePrimary = deepOceanInversePrimaryDark,
    surfaceDim = deepOceanSurfaceDimDark,
    surfaceBright = deepOceanSurfaceBrightDark,
    surfaceContainerLowest = deepOceanSurfaceContainerLowestDark,
    surfaceContainerLow = deepOceanSurfaceContainerLowDark,
    surfaceContainer = deepOceanSurfaceContainerDark,
    surfaceContainerHigh = deepOceanSurfaceContainerHighDark,
    surfaceContainerHighest = deepOceanSurfaceContainerHighestDark,
)

// ============================================================
// 主题：柔粉玫瑰 (SoftRose)
// ============================================================

// --- 亮色模式 ---
val softRosePrimaryLight = Color(0xFF9C3B5E)
val softRoseOnPrimaryLight = Color(0xFFFFFFFF)
val softRosePrimaryContainerLight = Color(0xFFFFD9E2)
val softRoseOnPrimaryContainerLight = Color(0xFF3E001E)
val softRoseSecondaryLight = Color(0xFF8C4A5E)
val softRoseOnSecondaryLight = Color(0xFFFFFFFF)
val softRoseSecondaryContainerLight = Color(0xFFFFD9E2)
val softRoseOnSecondaryContainerLight = Color(0xFF390720)
val softRoseTertiaryLight = Color(0xFF8B4F28)
val softRoseOnTertiaryLight = Color(0xFFFFFFFF)
val softRoseTertiaryContainerLight = Color(0xFFFFDBC8)
val softRoseOnTertiaryContainerLight = Color(0xFF311300)
val softRoseErrorLight = Color(0xFFBA1A1A)
val softRoseOnErrorLight = Color(0xFFFFFFFF)
val softRoseErrorContainerLight = Color(0xFFFFDAD6)
val softRoseOnErrorContainerLight = Color(0xFF410002)
val softRoseBackgroundLight = Color(0xFFFFF8F8)
val softRoseOnBackgroundLight = Color(0xFF211A1C)
val softRoseSurfaceLight = Color(0xFFFFF8F8)
val softRoseOnSurfaceLight = Color(0xFF211A1C)
val softRoseSurfaceVariantLight = Color(0xFFF3DDE3)
val softRoseOnSurfaceVariantLight = Color(0xFF514347)
val softRoseOutlineLight = Color(0xFF837378)
val softRoseOutlineVariantLight = Color(0xFFD6C1C7)
val softRoseScrimLight = Color(0xFF000000)
val softRoseInverseSurfaceLight = Color(0xFF362F31)
val softRoseInverseOnSurfaceLight = Color(0xFFFDEDEF)
val softRoseInversePrimaryLight = Color(0xFFFFB1C8)
val softRoseSurfaceDimLight = Color(0xFFEAD6DB)
val softRoseSurfaceBrightLight = Color(0xFFFFF8F8)
val softRoseSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val softRoseSurfaceContainerLowLight = Color(0xFFFFF0F2)
val softRoseSurfaceContainerLight = Color(0xFFFCEAED)
val softRoseSurfaceContainerHighLight = Color(0xFFF6E4E7)
val softRoseSurfaceContainerHighestLight = Color(0xFFF0DEE2)

private val softRoseLightColorScheme = lightColorScheme(
    primary = softRosePrimaryLight,
    onPrimary = softRoseOnPrimaryLight,
    primaryContainer = softRosePrimaryContainerLight,
    onPrimaryContainer = softRoseOnPrimaryContainerLight,
    secondary = softRoseSecondaryLight,
    onSecondary = softRoseOnSecondaryLight,
    secondaryContainer = softRoseSecondaryContainerLight,
    onSecondaryContainer = softRoseOnSecondaryContainerLight,
    tertiary = softRoseTertiaryLight,
    onTertiary = softRoseOnTertiaryLight,
    tertiaryContainer = softRoseTertiaryContainerLight,
    onTertiaryContainer = softRoseOnTertiaryContainerLight,
    error = softRoseErrorLight,
    onError = softRoseOnErrorLight,
    errorContainer = softRoseErrorContainerLight,
    onErrorContainer = softRoseOnErrorContainerLight,
    background = softRoseBackgroundLight,
    onBackground = softRoseOnBackgroundLight,
    surface = softRoseSurfaceLight,
    onSurface = softRoseOnSurfaceLight,
    surfaceVariant = softRoseSurfaceVariantLight,
    onSurfaceVariant = softRoseOnSurfaceVariantLight,
    outline = softRoseOutlineLight,
    outlineVariant = softRoseOutlineVariantLight,
    scrim = softRoseScrimLight,
    inverseSurface = softRoseInverseSurfaceLight,
    inverseOnSurface = softRoseInverseOnSurfaceLight,
    inversePrimary = softRoseInversePrimaryLight,
    surfaceDim = softRoseSurfaceDimLight,
    surfaceBright = softRoseSurfaceBrightLight,
    surfaceContainerLowest = softRoseSurfaceContainerLowestLight,
    surfaceContainerLow = softRoseSurfaceContainerLowLight,
    surfaceContainer = softRoseSurfaceContainerLight,
    surfaceContainerHigh = softRoseSurfaceContainerHighLight,
    surfaceContainerHighest = softRoseSurfaceContainerHighestLight,
)

// --- 暗色模式 ---
val softRosePrimaryDark = Color(0xFFFFB1C8)
val softRoseOnPrimaryDark = Color(0xFF5E1133)
val softRosePrimaryContainerDark = Color(0xFF7B2447)
val softRoseOnPrimaryContainerDark = Color(0xFFFFD9E2)
val softRoseSecondaryDark = Color(0xFFFFB1C8)
val softRoseOnSecondaryDark = Color(0xFF541D32)
val softRoseSecondaryContainerDark = Color(0xFF703348)
val softRoseOnSecondaryContainerDark = Color(0xFFFFD9E2)
val softRoseTertiaryDark = Color(0xFFFFB68B)
val softRoseOnTertiaryDark = Color(0xFF522300)
val softRoseTertiaryContainerDark = Color(0xFF6E3812)
val softRoseOnTertiaryContainerDark = Color(0xFFFFDBC8)
val softRoseErrorDark = Color(0xFFFFB4AB)
val softRoseOnErrorDark = Color(0xFF690005)
val softRoseErrorContainerDark = Color(0xFF93000A)
val softRoseOnErrorContainerDark = Color(0xFFFFDAD6)
val softRoseBackgroundDark = Color(0xFF181213)
val softRoseOnBackgroundDark = Color(0xFFF0DEE2)
val softRoseSurfaceDark = Color(0xFF181213)
val softRoseOnSurfaceDark = Color(0xFFF0DEE2)
val softRoseSurfaceVariantDark = Color(0xFF514347)
val softRoseOnSurfaceVariantDark = Color(0xFFD6C1C7)
val softRoseOutlineDark = Color(0xFF9E8D92)
val softRoseOutlineVariantDark = Color(0xFF514347)
val softRoseScrimDark = Color(0xFF000000)
val softRoseInverseSurfaceDark = Color(0xFFF0DEE2)
val softRoseInverseOnSurfaceDark = Color(0xFF362F31)
val softRoseInversePrimaryDark = Color(0xFF9C3B5E)
val softRoseSurfaceDimDark = Color(0xFF181213)
val softRoseSurfaceBrightDark = Color(0xFF3F3739)
val softRoseSurfaceContainerLowestDark = Color(0xFF120C0E)
val softRoseSurfaceContainerLowDark = Color(0xFF211A1C)
val softRoseSurfaceContainerDark = Color(0xFF261E20)
val softRoseSurfaceContainerHighDark = Color(0xFF30282B)
val softRoseSurfaceContainerHighestDark = Color(0xFF3B3335)

private val softRoseDarkColorScheme = darkColorScheme(
    primary = softRosePrimaryDark,
    onPrimary = softRoseOnPrimaryDark,
    primaryContainer = softRosePrimaryContainerDark,
    onPrimaryContainer = softRoseOnPrimaryContainerDark,
    secondary = softRoseSecondaryDark,
    onSecondary = softRoseOnSecondaryDark,
    secondaryContainer = softRoseSecondaryContainerDark,
    onSecondaryContainer = softRoseOnSecondaryContainerDark,
    tertiary = softRoseTertiaryDark,
    onTertiary = softRoseOnTertiaryDark,
    tertiaryContainer = softRoseTertiaryContainerDark,
    onTertiaryContainer = softRoseOnTertiaryContainerDark,
    error = softRoseErrorDark,
    onError = softRoseOnErrorDark,
    errorContainer = softRoseErrorContainerDark,
    onErrorContainer = softRoseOnErrorContainerDark,
    background = softRoseBackgroundDark,
    onBackground = softRoseOnBackgroundDark,
    surface = softRoseSurfaceDark,
    onSurface = softRoseOnSurfaceDark,
    surfaceVariant = softRoseSurfaceVariantDark,
    onSurfaceVariant = softRoseOnSurfaceVariantDark,
    outline = softRoseOutlineDark,
    outlineVariant = softRoseOutlineVariantDark,
    scrim = softRoseScrimDark,
    inverseSurface = softRoseInverseSurfaceDark,
    inverseOnSurface = softRoseInverseOnSurfaceDark,
    inversePrimary = softRoseInversePrimaryDark,
    surfaceDim = softRoseSurfaceDimDark,
    surfaceBright = softRoseSurfaceBrightDark,
    surfaceContainerLowest = softRoseSurfaceContainerLowestDark,
    surfaceContainerLow = softRoseSurfaceContainerLowDark,
    surfaceContainer = softRoseSurfaceContainerDark,
    surfaceContainerHigh = softRoseSurfaceContainerHighDark,
    surfaceContainerHighest = softRoseSurfaceContainerHighestDark,
)

// ============================================================
// 主题枚举与入口
// ============================================================

enum class AppTheme(
    val displayName: String,
    val previewColors: List<Color>,
) {
    SOFT_FOCUS(
        displayName = "默认紫韵",
        previewColors = listOf(primaryLight, secondaryLight, tertiaryLight),
    ) {
        override fun lightColorScheme(): ColorScheme = softFocusLightColorScheme
        override fun darkColorScheme(): ColorScheme = softFocusDarkColorScheme
    },
    WARM_SUNSET(
        displayName = "暖色日落",
        previewColors = listOf(warmSunsetPrimaryLight, warmSunsetTertiaryLight, warmSunsetSecondaryLight),
    ) {
        override fun lightColorScheme(): ColorScheme = warmSunsetLightColorScheme
        override fun darkColorScheme(): ColorScheme = warmSunsetDarkColorScheme
    },
    FRESH_MINT(
        displayName = "清新薄荷",
        previewColors = listOf(freshMintPrimaryLight, freshMintSecondaryLight, freshMintTertiaryLight),
    ) {
        override fun lightColorScheme(): ColorScheme = freshMintLightColorScheme
        override fun darkColorScheme(): ColorScheme = freshMintDarkColorScheme
    },
    DEEP_OCEAN(
        displayName = "深海蓝调",
        previewColors = listOf(deepOceanPrimaryLight, deepOceanTertiaryLight, deepOceanSecondaryLight),
    ) {
        override fun lightColorScheme(): ColorScheme = deepOceanLightColorScheme
        override fun darkColorScheme(): ColorScheme = deepOceanDarkColorScheme
    },
    SOFT_ROSE(
        displayName = "柔粉玫瑰",
        previewColors = listOf(softRosePrimaryLight, softRoseTertiaryLight, softRoseSecondaryLight),
    ) {
        override fun lightColorScheme(): ColorScheme = softRoseLightColorScheme
        override fun darkColorScheme(): ColorScheme = softRoseDarkColorScheme
    };

    abstract fun lightColorScheme(): ColorScheme
    abstract fun darkColorScheme(): ColorScheme
}

// ============================================================
// 便捷函数
// ============================================================

/**
 * 根据当前是否为暗色模式返回指定主题的 [ColorScheme]。
 *
 * @param darkTheme 是否为暗色模式
 */
fun AppTheme.colorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) darkColorScheme() else lightColorScheme()
