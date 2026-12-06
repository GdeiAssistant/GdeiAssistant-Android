package cn.gdeiassistant.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserPreferencesRepositoryTest {
    @Test
    fun fontScaleValues_hasCorrectMapping() {
        val values = UserPreferencesRepository.FONT_SCALE_VALUES
        assertEquals(4, values.size)
        assertEquals(0.85f, values[0])
        assertEquals(1.0f, values[1])
        assertEquals(1.15f, values[2])
        assertEquals(1.3f, values[3])
    }

    @Test
    fun themeConstants_areCorrect() {
        assertEquals("system", UserPreferencesRepository.THEME_SYSTEM)
        assertEquals("light", UserPreferencesRepository.THEME_LIGHT)
        assertEquals("dark", UserPreferencesRepository.THEME_DARK)
    }

    @Test
    fun removeLegacyCampusAccent_clearsOnlyTheAccent() {
        val accent = stringPreferencesKey("campus_accent")
        val theme = stringPreferencesKey("theme_mode")
        val prefs = mutablePreferencesOf(accent to "kapok", theme to "dark")
        prefs.removeLegacyCampusAccent()
        assertNull(prefs[accent])
        assertEquals("dark", prefs[theme])
        prefs.removeLegacyCampusAccent()
        assertNull(prefs[accent])
    }
}
