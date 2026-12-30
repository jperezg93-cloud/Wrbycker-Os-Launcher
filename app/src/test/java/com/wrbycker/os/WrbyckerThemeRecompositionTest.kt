package com.wrbycker.os

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer
import com.wrbycker.os.core.theme.WrbyckerTheme
import com.wrbycker.os.core.theme.basePaletteForPreset
import com.wrbycker.os.core.theme.buildWrbyckerColorScheme
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.TypographyMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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

    /** Recomposes a parent five times, as a swipe does, and returns how often theme readers re-ran. */
    private fun extraReadsWhileRecomposing(
        theme: @Composable (content: @Composable () -> Unit) -> Unit
    ): Int {
        val frame = mutableIntStateOf(0)
        var contentPasses = 0
        themeReads = 0
        composeRule.setContent {
            val current = frame.intValue
            theme {
                // Capturing the frame gives the theme a new content lambda, like the launcher root does
                SideEffect { if (current >= 0) contentPasses++ }
                ThemeReader()
            }
        }
        composeRule.waitForIdle()
        val initialReads = themeReads
        repeat(5) {
            composeRule.runOnIdle { frame.intValue++ }
            composeRule.waitForIdle()
        }
        assertEquals("The content must really recompose", 6, contentPasses)
        return themeReads - initialReads
    }

    @Test
    fun `recomposing the launcher theme with the same palette does not invalidate its readers`() {
        val palette = basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
        val ink = WallpaperLuminanceAnalyzer.fromPalette(palette)
        val extra = extraReadsWhileRecomposing { content ->
            WrbyckerTheme(palette, TypographyMode.GEOMETRIC, adaptiveInk = ink, content = content)
        }
        assertEquals(0, extra)
    }

    @Test
    fun `control - a color scheme rebuilt per recomposition invalidates every reader`() {
        val palette = basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
        val extra = extraReadsWhileRecomposing { content ->
            MaterialTheme(colorScheme = buildWrbyckerColorScheme(palette), content = content)
        }
        // One assertion per line: CI logs only report the failing line
        assertNotEquals(0, extra)
        assertTrue(extra >= 5)
        assertTrue(extra <= 5)
        val a = buildWrbyckerColorScheme(palette)
        assertNotEquals(a, buildWrbyckerColorScheme(palette))
    }
}
