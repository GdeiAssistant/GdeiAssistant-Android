package cn.gdeiassistant.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import cn.gdeiassistant.data.UserPreferencesRepository

/** Builds the light Material 3 color scheme. */
fun buildLightColorScheme(): ColorScheme {
    return lightColorScheme(
        primary = BrandLightPrimary,
        onPrimary = BrandLightOnPrimary,
        primaryContainer = BrandLightPrimaryContainer,
        onPrimaryContainer = BrandLightOnPrimaryContainer,
        inversePrimary = BrandDarkPrimary,
        secondary = BrandLightPrimary,
        onSecondary = BrandLightOnPrimary,
        secondaryContainer = BrandLightPrimaryContainer,
        onSecondaryContainer = BrandLightOnPrimaryContainer,
        tertiary = BrandLightOnSurfaceVariant,
        onTertiary = BrandLightOnPrimary,
        tertiaryContainer = BrandLightSurfaceVariant,
        onTertiaryContainer = BrandLightOnSurface,
        background = BrandLightBackground,
        onBackground = BrandLightOnSurface,
        surface = BrandLightSurface,
        onSurface = BrandLightOnSurface,
        surfaceVariant = BrandLightSurfaceVariant,
        onSurfaceVariant = BrandLightOnSurfaceVariant,
        surfaceTint = BrandLightPrimary,
        inverseSurface = BrandLightOnSurface,
        inverseOnSurface = BrandLightBackground,
        error = BrandLightError,
        onError = Color.White,
        errorContainer = BrandLightErrorContainer,
        onErrorContainer = BrandLightOnErrorContainer,
        outline = BrandLightOutline,
        outlineVariant = BrandLightOutlineVariant,
        scrim = Color(0xFF000000),
        surfaceBright = GeneratedDesignTokens.Light.surfaceElevated,
        surfaceDim = GeneratedDesignTokens.Light.border,
        surfaceContainerLowest = GeneratedDesignTokens.Light.surfaceElevated,
        surfaceContainerLow = GeneratedDesignTokens.Light.surfaceElevated,
        surfaceContainer = BrandLightSurfaceVariant,
        surfaceContainerHigh = GeneratedDesignTokens.Light.border,
        surfaceContainerHighest = GeneratedDesignTokens.Light.border,
    )
}

/** Builds the dark Material 3 color scheme. */
fun buildDarkColorScheme(): ColorScheme {
    return darkColorScheme(
        primary = BrandDarkPrimary,
        onPrimary = BrandDarkOnPrimary,
        primaryContainer = BrandDarkPrimaryContainer,
        onPrimaryContainer = BrandDarkOnPrimaryContainer,
        inversePrimary = BrandLightPrimary,
        secondary = BrandDarkPrimary,
        onSecondary = BrandDarkOnPrimary,
        secondaryContainer = BrandDarkPrimaryContainer,
        onSecondaryContainer = BrandDarkOnPrimaryContainer,
        tertiary = BrandDarkOnSurfaceVariant,
        onTertiary = BrandDarkBackground,
        tertiaryContainer = BrandDarkSurfaceVariant,
        onTertiaryContainer = BrandDarkOnSurface,
        background = BrandDarkBackground,
        onBackground = BrandDarkOnSurface,
        surface = BrandDarkSurface,
        onSurface = BrandDarkOnSurface,
        surfaceVariant = BrandDarkSurfaceVariant,
        onSurfaceVariant = BrandDarkOnSurfaceVariant,
        surfaceTint = BrandDarkPrimary,
        inverseSurface = BrandDarkOnSurface,
        inverseOnSurface = BrandDarkSurface,
        error = BrandDarkError,
        onError = BrandDarkBackground,
        errorContainer = BrandDarkErrorContainer,
        onErrorContainer = BrandDarkOnErrorContainer,
        outline = BrandDarkOutline,
        outlineVariant = BrandDarkOutlineVariant,
        scrim = Color(0xFF000000),
        surfaceBright = GeneratedDesignTokens.Dark.surfaceElevated,
        surfaceDim = BrandDarkBackground,
        surfaceContainerLowest = GeneratedDesignTokens.Dark.surfaceSunken,
        surfaceContainerLow = GeneratedDesignTokens.Dark.surfaceSunken,
        surfaceContainer = BrandDarkSurfaceVariant,
        surfaceContainerHigh = GeneratedDesignTokens.Dark.surfaceElevated,
        surfaceContainerHighest = GeneratedDesignTokens.Dark.border,
    )
}

@Immutable
data class ExtendedColors(
    val warning: Color,
    val warningContainer: Color,
    val isDark: Boolean,
    val warmAccent: Color = BrandLightWarmAccent,
    val band: Color = BrandLightBand,
    val onBand: Color = BrandLightOnBand,
    val onBandMuted: Color = BrandLightOnBandMuted,
)

private val LightExtendedColors = ExtendedColors(
    warning = BrandLightWarning,
    warningContainer = BrandLightWarningContainer,
    isDark = false,
    warmAccent = BrandLightWarmAccent,
    band = BrandLightBand,
    onBand = BrandLightOnBand,
    onBandMuted = BrandLightOnBandMuted,
)

private val DarkExtendedColors = ExtendedColors(
    warning = BrandDarkWarning,
    warningContainer = BrandDarkWarningContainer,
    isDark = true,
    warmAccent = BrandDarkWarmAccent,
    band = BrandDarkBand,
    onBand = BrandDarkOnBand,
    onBandMuted = BrandDarkOnBandMuted,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current

/** Resolves the stored theme mode to dark/light; any value other than light or dark follows the system. */
fun resolveDarkTheme(themeMode: String, systemDark: Boolean): Boolean = when (themeMode) {
    UserPreferencesRepository.THEME_LIGHT -> false
    UserPreferencesRepository.THEME_DARK -> true
    else -> systemDark
}

@Composable
fun GdeiAssistantTheme(
    themeMode: String = UserPreferencesRepository.THEME_SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = resolveDarkTheme(themeMode, isSystemInDarkTheme())
    val colorScheme = remember(darkTheme) {
        if (darkTheme) buildDarkColorScheme() else buildLightColorScheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppMaterialShapes,
            content = content
        )
    }
}
