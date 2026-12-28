package com.github.krfr.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** 应用内明暗模式：跟随系统 / 浅色 / 深色 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/** 应用内配色风格：纸感墨绿（默认）/ 海蓝 / 暖橙 / 玫红 */
enum class ThemeStyle(val labelKey: String) {
    PAPER_GREEN("style_paper_green"),
    OCEAN_BLUE("style_ocean_blue"),
    SUNSET_ORANGE("style_sunset_orange"),
    ROSE_PINK("style_rose_pink")
}

private fun buildLightScheme(style: ThemeStyle) = when (style) {
    ThemeStyle.PAPER_GREEN -> lightColorScheme(
        primary = KrfrPrimary,
        onPrimary = KrfrOnPrimary,
        primaryContainer = KrfrPrimaryContainer,
        onPrimaryContainer = KrfrOnPrimaryContainer,
        secondary = KrfrSecondary,
        onSecondary = KrfrOnSecondary,
        secondaryContainer = KrfrSecondaryContainer,
        onSecondaryContainer = KrfrOnSecondaryContainer,
        tertiary = KrfrCodeAccent,
        onTertiary = Color.White,
        tertiaryContainer = KrfrVioletSoft,
        onTertiaryContainer = KrfrCodeAccent,
        background = KrfrBackground,
        onBackground = KrfrOnSurface,
        surface = KrfrSurface2,
        onSurface = KrfrOnSurface,
        surfaceVariant = KrfrSurfaceVariant,
        onSurfaceVariant = KrfrOnSurfaceVariant,
        outline = KrfrOutline,
        outlineVariant = KrfrOutlineVariant,
        error = KrfrError,
        errorContainer = KrfrErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.OCEAN_BLUE -> lightColorScheme(
        primary = OceanLink,
        onPrimary = Color.White,
        primaryContainer = OceanLinkSoft,
        onPrimaryContainer = OceanInk,
        secondary = OceanMute,
        onSecondary = Color.White,
        secondaryContainer = OceanSurfaceVariant,
        onSecondaryContainer = OceanInk,
        tertiary = OceanAccent,
        onTertiary = Color.White,
        tertiaryContainer = OceanSurfaceVariant,
        onTertiaryContainer = OceanInk,
        background = OceanBg,
        onBackground = OceanInk,
        surface = OceanSurface,
        onSurface = OceanInk,
        surfaceVariant = OceanSurfaceVariant,
        onSurfaceVariant = OceanMute,
        outline = Color(0xFFD8E2EC),
        outlineVariant = Color(0xFFD8E2EC),
        error = KrfrError,
        errorContainer = KrfrErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.SUNSET_ORANGE -> lightColorScheme(
        primary = SunsetLink,
        onPrimary = Color.White,
        primaryContainer = SunsetLinkSoft,
        onPrimaryContainer = SunsetInk,
        secondary = SunsetMute,
        onSecondary = Color.White,
        secondaryContainer = SunsetSurfaceVariant,
        onSecondaryContainer = SunsetInk,
        tertiary = SunsetAccent,
        onTertiary = Color.White,
        tertiaryContainer = SunsetSurfaceVariant,
        onTertiaryContainer = SunsetInk,
        background = SunsetBg,
        onBackground = SunsetInk,
        surface = SunsetSurface,
        onSurface = SunsetInk,
        surfaceVariant = SunsetSurfaceVariant,
        onSurfaceVariant = SunsetMute,
        outline = Color(0xFFE5D5C8),
        outlineVariant = Color(0xFFE5D5C8),
        error = KrfrError,
        errorContainer = KrfrErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.ROSE_PINK -> lightColorScheme(
        primary = RoseLink,
        onPrimary = Color.White,
        primaryContainer = RoseLinkSoft,
        onPrimaryContainer = RoseInk,
        secondary = RoseMute,
        onSecondary = Color.White,
        secondaryContainer = RoseSurfaceVariant,
        onSecondaryContainer = RoseInk,
        tertiary = RoseAccent,
        onTertiary = Color.White,
        tertiaryContainer = RoseSurfaceVariant,
        onTertiaryContainer = RoseInk,
        background = RoseBg,
        onBackground = RoseInk,
        surface = RoseSurface,
        onSurface = RoseInk,
        surfaceVariant = RoseSurfaceVariant,
        onSurfaceVariant = RoseMute,
        outline = Color(0xFFE8D5DC),
        outlineVariant = Color(0xFFE8D5DC),
        error = KrfrError,
        errorContainer = KrfrErrorContainer,
        surfaceTint = Color.Transparent
    )
}

private fun buildDarkScheme(style: ThemeStyle) = when (style) {
    ThemeStyle.PAPER_GREEN -> darkColorScheme(
        primary = DarkPrimary,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = DarkOnSurfaceVariant,
        onSecondary = DarkBackground,
        secondaryContainer = DarkSurfaceVariant,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkLink,
        onTertiary = DarkBackground,
        tertiaryContainer = Color(0xFF1E3A40),
        onTertiaryContainer = Color(0xFF9FD8DE),
        background = DarkBackground,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = DarkOutline,
        outlineVariant = DarkOutline,
        error = DarkError,
        errorContainer = DarkErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.OCEAN_BLUE -> darkColorScheme(
        primary = OceanDarkLink,
        onPrimary = OceanDarkOnPrimary,
        primaryContainer = OceanDarkPrimaryContainer,
        onPrimaryContainer = OceanDarkOnPrimaryContainer,
        secondary = OceanDarkOnSurfaceVariant,
        onSecondary = OceanDarkBg,
        secondaryContainer = OceanDarkSurfaceVariant,
        onSecondaryContainer = OceanDarkOnSurface,
        tertiary = OceanDarkLink,
        onTertiary = OceanDarkBg,
        tertiaryContainer = OceanDarkPrimaryContainer,
        onTertiaryContainer = OceanDarkOnPrimaryContainer,
        background = OceanDarkBg,
        onBackground = OceanDarkOnSurface,
        surface = OceanDarkSurface,
        onSurface = OceanDarkOnSurface,
        surfaceVariant = OceanDarkSurfaceVariant,
        onSurfaceVariant = OceanDarkOnSurfaceVariant,
        outline = OceanDarkOutline,
        outlineVariant = OceanDarkOutline,
        error = DarkError,
        errorContainer = DarkErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.SUNSET_ORANGE -> darkColorScheme(
        primary = SunsetDarkLink,
        onPrimary = SunsetDarkOnPrimary,
        primaryContainer = SunsetDarkPrimaryContainer,
        onPrimaryContainer = SunsetDarkOnPrimaryContainer,
        secondary = SunsetDarkOnSurfaceVariant,
        onSecondary = SunsetDarkBg,
        secondaryContainer = SunsetDarkSurfaceVariant,
        onSecondaryContainer = SunsetDarkOnSurface,
        tertiary = SunsetDarkLink,
        onTertiary = SunsetDarkBg,
        tertiaryContainer = SunsetDarkPrimaryContainer,
        onTertiaryContainer = SunsetDarkOnPrimaryContainer,
        background = SunsetDarkBg,
        onBackground = SunsetDarkOnSurface,
        surface = SunsetDarkSurface,
        onSurface = SunsetDarkOnSurface,
        surfaceVariant = SunsetDarkSurfaceVariant,
        onSurfaceVariant = SunsetDarkOnSurfaceVariant,
        outline = SunsetDarkOutline,
        outlineVariant = SunsetDarkOutline,
        error = DarkError,
        errorContainer = DarkErrorContainer,
        surfaceTint = Color.Transparent
    )
    ThemeStyle.ROSE_PINK -> darkColorScheme(
        primary = RoseDarkLink,
        onPrimary = RoseDarkOnPrimary,
        primaryContainer = RoseDarkPrimaryContainer,
        onPrimaryContainer = RoseDarkOnPrimaryContainer,
        secondary = RoseDarkOnSurfaceVariant,
        onSecondary = RoseDarkBg,
        secondaryContainer = RoseDarkSurfaceVariant,
        onSecondaryContainer = RoseDarkOnSurface,
        tertiary = RoseDarkLink,
        onTertiary = RoseDarkBg,
        tertiaryContainer = RoseDarkPrimaryContainer,
        onTertiaryContainer = RoseDarkOnPrimaryContainer,
        background = RoseDarkBg,
        onBackground = RoseDarkOnSurface,
        surface = RoseDarkSurface,
        onSurface = RoseDarkOnSurface,
        surfaceVariant = RoseDarkSurfaceVariant,
        onSurfaceVariant = RoseDarkOnSurfaceVariant,
        outline = RoseDarkOutline,
        outlineVariant = RoseDarkOutline,
        error = DarkError,
        errorContainer = DarkErrorContainer,
        surfaceTint = Color.Transparent
    )
}

@Composable
fun KrfrTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themeStyle: ThemeStyle = ThemeStyle.PAPER_GREEN,
    uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val baseScheme = if (darkTheme) buildDarkScheme(themeStyle) else buildLightScheme(themeStyle)
    // 液态玻璃：表面半透明，让底层光斑透出；原生风格：标准不透明配色
    val colorScheme = if (uiStyle == UiStyle.LIQUID_GLASS) {
        baseScheme.copy(
            background = Color.Transparent,
            surface = baseScheme.surface.copy(alpha = if (darkTheme) 0.58f else 0.64f),
            surfaceVariant = baseScheme.surfaceVariant.copy(alpha = if (darkTheme) 0.26f else 0.30f),
            outline = if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.78f),
            outlineVariant = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.62f)
        )
    } else if (uiStyle == UiStyle.MIUI) {
        // MIUI 风格：中性灰底 + 纯白卡片，强调色沿用主题蓝
        baseScheme.copy(
            background = if (darkTheme) Color(0xFF0F1013) else Color(0xFFF2F3F5),
            surface = if (darkTheme) Color(0xFF1B1D21) else Color.White,
            surfaceVariant = if (darkTheme) Color(0xFF23262B) else Color(0xFFF5F6F8),
            onSurface = if (darkTheme) Color(0xFFEDEEF0) else Color(0xFF14171C),
            onSurfaceVariant = if (darkTheme) Color(0xFFA9ADB5) else Color(0xFF626976),
            outline = if (darkTheme) Color(0xFF3A3E45) else Color(0xFFE6E8EC),
            outlineVariant = if (darkTheme) Color(0xFF2C3036) else Color(0xFFEEF0F3)
        )
    } else {
        baseScheme.copy(
            background = baseScheme.background,
            surface = baseScheme.surface,
            surfaceVariant = baseScheme.surfaceVariant,
            outline = if (darkTheme) baseScheme.outline else Color(0xFFCBD8E8),
            outlineVariant = if (darkTheme) baseScheme.outlineVariant else Color(0xFFDCE5F0)
        )
    }
    CompositionLocalProvider(LocalUiStyle provides uiStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KrfrTypography,
            shapes = KrfrShapes,
            content = {
                if (!com.github.krfr.BuildConfig.OSS) com.github.krfr.ui.components.MiuiThemeScope(content)
                else content()
            }
        )
    }
}
