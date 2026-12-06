package cn.gdeiassistant.ui.theme

import cn.gdeiassistant.data.UserPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolutionTest {
    @Test
    fun resolveDarkTheme_followsStoredModeAndSystem() {
        assertFalse(resolveDarkTheme(UserPreferencesRepository.THEME_LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(UserPreferencesRepository.THEME_DARK, systemDark = false))
        assertTrue(resolveDarkTheme(UserPreferencesRepository.THEME_SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(UserPreferencesRepository.THEME_SYSTEM, systemDark = false))
        assertTrue(resolveDarkTheme("unexpected", systemDark = true))
    }

    @Test
    fun colorSchemes_useLingnanPalette() {
        val light = buildLightColorScheme()
        assertEquals(GeneratedDesignTokens.Light.primary, light.primary)
        assertEquals(GeneratedDesignTokens.Light.bg, light.background)
        assertEquals(GeneratedDesignTokens.Light.surface, light.surface)

        val dark = buildDarkColorScheme()
        assertEquals(GeneratedDesignTokens.Dark.primary, dark.primary)
        assertEquals(GeneratedDesignTokens.Dark.bg, dark.background)
        assertEquals(GeneratedDesignTokens.Dark.surface, dark.surface)
    }

    @Test
    fun extendedColors_mapIllustrationAndKapok() {
        assertEquals(GeneratedDesignTokens.Light.illustration, BrandLightIllustration)
        assertEquals(GeneratedDesignTokens.Light.kapok, BrandLightWarmAccent)
        assertEquals(GeneratedDesignTokens.Dark.illustration, BrandDarkIllustration)
        assertEquals(GeneratedDesignTokens.Dark.kapok, BrandDarkWarmAccent)
    }
}
