package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun testLegacyThemeMigrationAndSavedResolution() {
        assertEquals(AppThemeMode.LIGHT, resolveThemeMode(null, legacyDarkTheme = false))
        assertEquals(AppThemeMode.GLASS_HUD, resolveThemeMode(null, legacyDarkTheme = true))
        assertEquals(AppThemeMode.SOFT_DARK, resolveThemeMode("soft_dark", legacyDarkTheme = false))
        assertEquals(AppThemeMode.LIGHT, resolveThemeMode("unknown_key", legacyDarkTheme = true))
    }
}
