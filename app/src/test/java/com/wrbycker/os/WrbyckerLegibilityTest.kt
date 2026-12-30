package com.wrbycker.os

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.wrbycker.os.core.theme.MIN_ICON_CONTRAST
import com.wrbycker.os.core.theme.MIN_TEXT_CONTRAST
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.basePaletteForPreset
import com.wrbycker.os.core.theme.buildWrbyckerColorScheme
import com.wrbycker.os.core.theme.inkOverCard
import com.wrbycker.os.core.theme.resolveThemePalette
import com.wrbycker.os.domain.ContrastAuditor.contrastRatio
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.ThemePresetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WrbyckerLegibilityTest {

    private fun assertContrast(label: String, fg: Color, bg: Color, min: Double) {
        val ratio = contrastRatio(fg, bg)
        assertTrue("$label: %.2f < %.1f".format(ratio, min), ratio >= min)
    }

    @Test
    fun `accents used as text or icons meet WCAG on every preset card`() {
        ThemePresetId.entries.forEach { preset ->
            val p = basePaletteForPreset(preset)
            assertContrast("$preset primary text", p.primaryAccentText, p.cardSurface, MIN_TEXT_CONTRAST)
            assertContrast("$preset secondary text", p.secondaryAccentText, p.cardSurface, MIN_TEXT_CONTRAST)
            assertContrast("$preset secondary icon", p.secondaryAccentIcon, p.cardSurface, MIN_ICON_CONTRAST)
            val scheme = buildWrbyckerColorScheme(p)
            assertContrast("$preset destructive text", scheme.error, p.cardSurface, MIN_TEXT_CONTRAST)
            assertContrast("$preset destructive button", scheme.onError, scheme.error, MIN_TEXT_CONTRAST)
        }
    }

    @Test
    fun `legible accents stay inside the brand palette and keep accents that already pass`() {
        val amoled = basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
        assertEquals(WrbyckerBrand.Pleca, amoled.primaryAccentText)
        assertEquals(WrbyckerBrand.Mint, amoled.secondaryAccentText)
        val porcelain = basePaletteForPreset(ThemePresetId.PORCELAIN_GLASS)
        assertEquals(WrbyckerBrand.Violet, porcelain.primaryAccentText)
        assertEquals(WrbyckerBrand.Violet, porcelain.secondaryAccentIcon)
    }

    @Test
    fun `clock and glance ink stays readable on translucent cards over light and dark wallpapers`() {
        ThemePresetId.entries.forEach { preset ->
            val p = basePaletteForPreset(preset)
            listOf(true to Color.White, false to Color.Black).forEach { (isLight, wallpaper) ->
                val seen = p.cardSurface.copy(alpha = p.cardAlpha).compositeOver(wallpaper)
                assertContrast("$preset light=$isLight", inkOverCard(p, isLight), seen, MIN_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun `amoled theme backdrop is pure black top to bottom`() {
        assertTrue(basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED).isPureBlackBackdrop)
        val customized = CustomThemeSpec(backgroundHex = "#000000", accentHex = "#75EBCB")
        assertTrue(resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, customized).isPureBlackBackdrop)
        val recolored = CustomThemeSpec(backgroundHex = "#0B0E19")
        assertFalse(resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, recolored).isPureBlackBackdrop)
    }

    @Test
    fun `app sources never link to the retired Google Sites portal`() {
        val sources = File("src/main").walkTopDown().filter { it.extension in setOf("kt", "xml") }.toList()
        assertTrue("Sources must be reachable from the test", sources.isNotEmpty())
        assertEquals(emptyList<File>(), sources.filter { "sites.google.com" in it.readText() })
    }
}
