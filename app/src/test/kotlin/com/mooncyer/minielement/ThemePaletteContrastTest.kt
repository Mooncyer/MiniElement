package com.mooncyer.minielement

import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.ui.ThemePalette
import com.mooncyer.minielement.ui.adaptiveColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemePaletteContrastTest {
    private fun channel(value: Int): Double {
        val s = value / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int): Double {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun contrast(fg: Int, bg: Int): Double {
        val l1 = luminance(fg)
        val l2 = luminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun categoryTilesMeetWcagAAContrastInBothThemes() {
        for (isLight in listOf(false, true)) {
            for (cat in ElementCategory.entries) {
                val style = ThemePalette.categoryStyle(cat, isLight)
                val ratio = contrast(style.text, style.fill)
                assertTrue(
                    "Contrast too low for $cat (light=$isLight): $ratio",
                    ratio >= 4.5,
                )
            }
            for (code in listOf("S", "SS", "I", "D", "N")) {
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                val ratio = contrast(fg, bg)
                assertTrue(
                    "Solubility contrast too low for $code (light=$isLight): $ratio",
                    ratio >= 4.5,
                )
            }
            val (orgBg, orgFg) = ThemePalette.organicBadgeColors(isLight)
            assertTrue("Organic badge contrast too low (light=$isLight)", contrast(orgFg, orgBg) >= 4.5)
            for (isCation in listOf(true, false)) {
                val (ionBg, ionFg) = ThemePalette.ionBadgeColors(isCation, isLight)
                assertTrue("Ion badge contrast too low (cation=$isCation, light=$isLight)", contrast(ionFg, ionBg) >= 4.5)
            }
            val tokens = ThemePalette.tokens(isLight)
            for (tier in listOf("strong", "active", "ref", "other")) {
                val (rBg, rFg) = ThemePalette.reactivityBadgeColors(tier, tokens)
                assertTrue("Reactivity badge contrast too low (tier=$tier, light=$isLight)", contrast(rFg, rBg) >= 4.5)
            }
        }
    }

    @Test
    fun adaptiveColumnsRespectWatchPhoneTabletCarBreakpoints() {
        assertEquals(1, adaptiveColumns(144f, 1.0f, isRound = true))
        assertEquals(1, adaptiveColumns(200f, 1.0f, isRound = true))
        assertEquals(1, adaptiveColumns(160f, 1.0f, isRound = false))
        assertEquals(1, adaptiveColumns(189f, 1.0f, isRound = false))
        assertEquals(1, adaptiveColumns(200f, 1.0f, isRound = false))
        assertEquals(1, adaptiveColumns(259f, 1.0f, isRound = false))
        assertEquals(2, adaptiveColumns(260f, 1.0f, isRound = false))
        assertEquals(1, adaptiveColumns(260f, 1.5f, isRound = false))
        assertEquals(2, adaptiveColumns(380f, 1.0f, isRound = false))
        assertEquals(3, adaptiveColumns(640f, 1.0f, isRound = false))
        assertEquals(4, adaptiveColumns(900f, 1.0f, isRound = false))
    }
}
