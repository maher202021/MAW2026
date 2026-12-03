package com.serviseyem.ui.theme

import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.utils.BuiltInThemeRegistry
import com.serviseyem.utils.colorsPresetsList
import com.serviseyem.utils.resolveThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteResolutionTest {

    @Test
    fun allBuiltInThemesResolveWithoutFallback() {
        assertEquals(BuiltInThemeRegistry.size, colorsPresetsList.size)
        BuiltInThemeRegistry.forEach { spec ->
            val palette = resolveThemePalette(AdminSettingsEntity(activeThemeId = spec.id), "AUTO")
            assertEquals("Expected mode match for ${spec.id}", spec.mode == "dark", palette.isDark)
            assertNotEquals("Text and background must contrast for ${spec.id}", palette.textPrimary, palette.background)
            assertNotEquals("Banner text and start must contrast for ${spec.id}", palette.bannerText, palette.bannerStart)
            assertNotEquals("Orders text and bg must contrast for ${spec.id}", palette.ordersText, palette.ordersBg)
        }
    }

    @Test
    fun screenshotThemesResolveWithExpected3DFinishesAndArtwork() {
        val cases = listOf(
            "royal_navy_gold" to Icon3DFinish.ROYAL_GOLD,
            "sage_olive" to Icon3DFinish.SAGE_MATTE,
            "desert_sand_gold" to Icon3DFinish.DESERT_AMBER,
            "sky_cyan_ice" to Icon3DFinish.SKY_ICE,
            "plum_orchid" to Icon3DFinish.PLUM_ORCHID,
            "peach_coral_teal" to Icon3DFinish.PEACH_TEAL,
            "mint_breeze" to Icon3DFinish.FROST_MINT
        )
        cases.forEach { (themeId, expectedFinish) ->
            val palette = resolveThemePalette(AdminSettingsEntity(), themeId)
            assertTrue("Expected $themeId activeId match", palette.activeId.equals(themeId, ignoreCase = true))
            assertEquals("Expected 3D finish for $themeId", expectedFinish, resolveIcon3DFinish(palette))
        }

        val sage = resolveThemePalette(AdminSettingsEntity(), "sage_olive")
        assertFalse(sage.isDark)
        assertEquals("LEAVES", sage.bannerArtStyle)

        val desert = resolveThemePalette(AdminSettingsEntity(), "desert_sand_gold")
        assertFalse(desert.isDark)
        assertEquals("DESERT_PALACE", desert.bannerArtStyle)

        val sky = resolveThemePalette(AdminSettingsEntity(), "sky_cyan_ice")
        assertFalse(sky.isDark)
        assertEquals("WAVES", sky.bannerArtStyle)

        val plum = resolveThemePalette(AdminSettingsEntity(), "plum_orchid")
        assertTrue(plum.isDark)
        assertEquals("SKYLINE", plum.bannerArtStyle)

        val peach = resolveThemePalette(AdminSettingsEntity(), "peach_coral_teal")
        assertFalse(peach.isDark)
        assertEquals("SKYLINE", peach.bannerArtStyle)
    }

    @Test
    fun specialModesResolveCleanly() {
        val amoled = resolveThemePalette(AdminSettingsEntity(), "AMOLED_BLACK")
        assertTrue(amoled.isDark)
        val sepia = resolveThemePalette(AdminSettingsEntity(), "SEPIA_HERITAGE")
        assertFalse(sepia.isDark)
        val daylight = resolveThemePalette(AdminSettingsEntity(), "LIGHT_DAYLIGHT")
        assertFalse(daylight.isDark)
    }
}
