package com.wrbycker.os

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer
import com.wrbycker.os.core.theme.WrbyckerTheme
import com.wrbycker.os.core.theme.basePaletteForPreset
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.TypographyMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private var themeReads = 0

@Composable
private fun ThemeReader() {
    val colors = MaterialTheme.colorScheme
    SideEffect { if (colors.primary.alpha >= 0f) themeReads++ }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class WrbyckerThemeRecompositionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `recomposing the theme with the same palette does not invalidate its readers`() {
        val palette = basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
        val ink = WallpaperLuminanceAnalyzer.fromPalette(palette)
        val frame = mutableIntStateOf(0)
        var parentPasses = 0
        themeReads = 0

        composeRule.setContent {
            frame.intValue
            SideEffect { parentPasses++ }
            WrbyckerTheme(palette = palette, typographyMode = TypographyMode.GEOMETRIC, adaptiveInk = ink) {
                ThemeReader()
            }
        }
        composeRule.waitForIdle()
        val initialReads = themeReads

        repeat(5) {
            composeRule.runOnIdle { frame.intValue++ }
            composeRule.waitForIdle()
        }

        assertEquals("The parent must really recompose", 6, parentPasses)
        assertEquals("Readers of MaterialTheme must be skipped", initialReads, themeReads)
    }
}
