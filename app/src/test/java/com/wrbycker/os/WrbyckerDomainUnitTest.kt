package com.wrbycker.os

import com.wrbycker.os.data.JsonBackupCodec
import com.wrbycker.os.domain.DockGesturePolicy
import com.wrbycker.os.domain.DockSwipeAction
import com.wrbycker.os.domain.KlotskiLayoutEngine
import com.wrbycker.os.domain.PoledShieldPolicy
import com.wrbycker.os.domain.QuickMathEvaluator
import com.wrbycker.os.domain.ResizeEdge
import com.wrbycker.os.domain.RichTextParser
import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
import com.wrbycker.os.domain.model.GridRect
import com.wrbycker.os.domain.model.LauncherConfig
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.engine.OpenMeteoWeatherClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WrbyckerDomainUnitTest {

    @Test
    fun `klotski enforces app span 1x1 to 2x2 and prevents collisions`() {
        val appA = DesktopItemRecord(
            id = "a",
            kind = DesktopItemKind.APP,
            rect = GridRect(0, 0, 1, 1),
            label = "App A"
        )
        val blocker = DesktopItemRecord(
            id = "b",
            kind = DesktopItemKind.APP,
            rect = GridRect(2, 0, 1, 1),
            label = "App B"
        )
        val expanded = KlotskiLayoutEngine.resizeItem(listOf(appA, blocker), "a", ResizeEdge.RIGHT, 1)
        assertEquals(2, expanded.first { it.id == "a" }.rect.colSpan)

        // Attempting to exceed 2x2 for APP must stay clamped at 2
        val clamped = KlotskiLayoutEngine.resizeItem(expanded, "a", ResizeEdge.RIGHT, 2)
        assertEquals(2, clamped.first { it.id == "a" }.rect.colSpan)

        // Attempting to move onto occupied cell must be rejected
        val rejectedMove = KlotskiLayoutEngine.moveItem(listOf(appA, blocker), "a", 2, 0)
        assertEquals(0, rejectedMove.first { it.id == "a" }.rect.col)
    }

    @Test
    fun `klotski supports widget span up to 5x4 and pulse index mapping`() {
        val widget = DesktopItemRecord(
            id = "w1",
            kind = DesktopItemKind.NATIVE_WIDGET,
            rect = GridRect(0, 0, 2, 1),
            widgetType = NativeWidgetType.AT_A_GLANCE
        )
        val wider = KlotskiLayoutEngine.resizeItem(listOf(widget), "w1", ResizeEdge.RIGHT, 3)
        assertEquals(5, wider.first().rect.colSpan)
        val taller = KlotskiLayoutEngine.resizeItem(wider, "w1", ResizeEdge.BOTTOM, 4)
        assertEquals(4, taller.first().rect.rowSpan)

        assertEquals(1, KlotskiLayoutEngine.pagerIndexForDesktopPage(0, pulseEnabled = true))
        assertEquals(0, KlotskiLayoutEngine.pagerIndexForDesktopPage(0, pulseEnabled = false))
        assertNull(KlotskiLayoutEngine.desktopPageIndexForPager(0, pulseEnabled = true))
        assertEquals(0, KlotskiLayoutEngine.desktopPageIndexForPager(1, pulseEnabled = true))
    }

    @Test
    fun `quick math evaluator computes expressions safely`() {
        assertEquals("168", QuickMathEvaluator.evaluateOrNull("24*7"))
        assertEquals("50", QuickMathEvaluator.evaluateOrNull("(120 + 30) / 3"))
        assertEquals("7.5", QuickMathEvaluator.evaluateOrNull("15/2"))
        assertNull(QuickMathEvaluator.evaluateOrNull("10/0"))
        assertNull(QuickMathEvaluator.evaluateOrNull("whatsapp"))
    }

    @Test
    fun `rich text parser converts bold and bullets without leaking raw markdown`() {
        val annotated = RichTextParser.toAnnotatedString("* **Contraste:** 12.5:1\n- **Estado:** Listo")
        assertTrue(annotated.text.contains("• Contraste: 12.5:1"))
        assertTrue(annotated.text.contains("• Estado: Listo"))
        assertFalse(annotated.text.contains("**"))
        assertFalse(annotated.text.contains("* "))
        assertTrue(annotated.spanStyles.isNotEmpty())
    }

    @Test
    fun `json backup codec round trips config without leaking secrets`() {
        val codec = JsonBackupCodec()
        val original = LauncherConfig(
            activeThemeId = ThemePresetId.PORCELAIN_GLASS,
            pulseEnabled = false,
            deepFocusActive = true
        )
        val exported = codec.exportBackupJson(original)
        assertFalse(exported.contains("apiKey", ignoreCase = true))

        val imported = codec.importBackupJson(exported).getOrThrow()
        assertEquals(ThemePresetId.PORCELAIN_GLASS, imported.config.activeThemeId)
        assertEquals(false, imported.config.pulseEnabled)
        assertEquals(true, imported.config.deepFocusActive)
    }

    @Test
    fun `wmo weather codes map to spanish labels`() {
        assertEquals("Despejado", OpenMeteoWeatherClient.wmoCodeToSpanish(0))
        assertEquals("Parcialmente nublado", OpenMeteoWeatherClient.wmoCodeToSpanish(2))
        assertEquals("Lluvia", OpenMeteoWeatherClient.wmoCodeToSpanish(61))
        assertEquals("Tormenta", OpenMeteoWeatherClient.wmoCodeToSpanish(95))
    }

    @Test
    fun `dock gesture policy separates swipeUpPackage from drawer and ignores horizontal swipes`() {
        val density = 3f // xxhdpi (44dp = 132px, 56dp = 168px, 64dp = 192px)

        // Sub-threshold vertical swipe triggers nothing
        assertEquals(
            DockSwipeAction.NONE,
            DockGesturePolicy.classifyDockSlotSwipe(totalDxPx = 0f, totalDyPx = -90f, density = density, hasSwipeUpApp = true)
        )

        // Clean upward flick >= 44dp on slot with swipeUpPackage launches secondary app
        assertEquals(
            DockSwipeAction.LAUNCH_SECONDARY,
            DockGesturePolicy.classifyDockSlotSwipe(totalDxPx = 12f, totalDyPx = -140f, density = density, hasSwipeUpApp = true)
        )

        // Horizontal swipe must NOT trigger swipeUpPackage or Drawer
        assertEquals(
            DockSwipeAction.NONE,
            DockGesturePolicy.classifyDockSlotSwipe(totalDxPx = 180f, totalDyPx = -150f, density = density, hasSwipeUpApp = true)
        )

        // Upward flick >= 56dp on slot WITHOUT swipeUpPackage opens Hybrid App Drawer
        assertEquals(
            DockSwipeAction.OPEN_DRAWER,
            DockGesturePolicy.classifyDockSlotSwipe(totalDxPx = 10f, totalDyPx = -180f, density = density, hasSwipeUpApp = false)
        )

        // Search bar upward flick opens Drawer; canvas blocks Drawer while Klotski editing is active
        assertTrue(DockGesturePolicy.shouldOpenDrawerFromSearchBar(totalDxPx = 5f, totalDyPx = -180f, density = density))
        assertTrue(DockGesturePolicy.shouldOpenDrawerFromCanvas(totalDxPx = 10f, totalDyPx = -210f, density = density, isEditingKlotski = false))
        assertFalse(DockGesturePolicy.shouldOpenDrawerFromCanvas(totalDxPx = 10f, totalDyPx = -210f, density = density, isEditingKlotski = true))
    }

    @Test
    fun `poled shield policy clamps curved edge margin and bounds anti burn in shift`() {
        assertEquals(0, PoledShieldPolicy.safeCurvedEdgeMarginDp(-10))
        assertEquals(12, PoledShieldPolicy.safeCurvedEdgeMarginDp(12))
        assertEquals(PoledShieldPolicy.MAX_CURVED_EDGE_MARGIN_DP, PoledShieldPolicy.safeCurvedEdgeMarginDp(48))

        assertEquals(0 to 0, PoledShieldPolicy.burnInShiftPx(enabled = false, phase = 2))
        (0..7).forEach { phase ->
            val (sx, sy) = PoledShieldPolicy.burnInShiftPx(enabled = true, phase = phase)
            assertTrue("Shift X ($sx) must remain <= 2px", sx in 0..2)
            assertTrue("Shift Y ($sy) must remain <= 2px", sy in 0..2)
        }
    }
}
