package com.wrbycker.os

import com.wrbycker.os.ai.AiArtDirectorClient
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
import com.wrbycker.os.domain.model.DockConfig
import com.wrbycker.os.domain.model.GridRect
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.IconStyleConfig
import com.wrbycker.os.domain.model.LauncherConfig
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.defaultDesktopPages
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
    fun `klotski clamps wide widgets cleanly when grid shrinks to 4 columns`() {
        val wideWidget = DesktopItemRecord(
            id = "w_wide",
            kind = DesktopItemKind.NATIVE_WIDGET,
            rect = GridRect(0, 0, 5, 1),
            widgetType = NativeWidgetType.AT_A_GLANCE
        )
        val edgeApp = DesktopItemRecord(
            id = "app_edge",
            kind = DesktopItemKind.APP,
            rect = GridRect(4, 2, 1, 1),
            label = "Edge"
        )
        val clamped = KlotskiLayoutEngine.clampItemsToGrid(listOf(wideWidget, edgeApp), gridCols = 4, gridRows = 5)
        val newWide = clamped.first { it.id == "w_wide" }.rect
        val newEdge = clamped.first { it.id == "app_edge" }.rect
        assertTrue(newWide.endCol <= 4)
        assertEquals(4, newWide.colSpan)
        assertTrue(newEdge.endCol <= 4)
        assertTrue(newEdge.endRow <= 5)
    }

    @Test
    fun `gemini model id normalization strips models prefix and builds safe v1beta route`() {
        assertEquals("gemini-2.5-flash", AiArtDirectorClient.normalizeGeminiModelId("models/gemini-2.5-flash"))
        assertEquals("gemini-2.5-flash", AiArtDirectorClient.normalizeGeminiModelId("/models/gemini-2.5-flash:generateContent"))
        assertEquals("gemini-4-hydrogen", AiArtDirectorClient.normalizeGeminiModelId("   "))
        assertEquals(
            "/v1beta/models/gemini-2.5-flash:generateContent",
            AiArtDirectorClient.buildGeminiSafeRoute("models/gemini-2.5-flash")
        )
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
    fun `json backup codec round trips config and design fields without leaking secrets`() {
        val codec = JsonBackupCodec()
        val original = LauncherConfig(
            activeThemeId = ThemePresetId.PORCELAIN_GLASS,
            pulseEnabled = false,
            deepFocusActive = true,
            gridCols = 4,
            gridRows = 6,
            iconStyle = IconStyleConfig(
                shape = IconShapeType.ROUNDED_SQUARE,
                monochromeMode = true,
                showLabels = false
            ),
            dockConfig = DockConfig(
                slotCount = 4,
                showSearchBar = false,
                showSwipeIndicators = false
            )
        )
        val exported = codec.exportBackupJson(original)
        assertFalse(exported.contains("apiKey", ignoreCase = true))

        val imported = codec.importBackupJson(exported).getOrThrow()
        assertEquals(ThemePresetId.PORCELAIN_GLASS, imported.config.activeThemeId)
        assertEquals(false, imported.config.pulseEnabled)
        assertEquals(true, imported.config.deepFocusActive)
        assertEquals(4, imported.config.gridCols)
        assertEquals(6, imported.config.gridRows)
        assertEquals(IconShapeType.ROUNDED_SQUARE, imported.config.iconStyle.shape)
        assertEquals(false, imported.config.iconStyle.showLabels)
        assertEquals(false, imported.config.dockConfig.showSearchBar)
        assertEquals(false, imported.config.dockConfig.showSwipeIndicators)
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

    @Test
    fun `ai art director normalizes gemini modelId and builds exact safe route`() {
        assertEquals("gemini-2.5-flash", AiArtDirectorClient.normalizeGeminiModelId("models/gemini-2.5-flash"))
        assertEquals("gemini-2.5-flash", AiArtDirectorClient.normalizeGeminiModelId("  /models/gemini-2.5-flash:generateContent  "))
        assertEquals("gemini-4-hydrogen", AiArtDirectorClient.normalizeGeminiModelId("   "))
        assertEquals("gemini-2.5-pro", AiArtDirectorClient.normalizeGeminiModelId("models/gemini-2.5-pro"))
        assertEquals(
            "/v1beta/models/gemini-2.5-flash:generateContent",
            AiArtDirectorClient.buildGeminiSafeRoute("models/gemini-2.5-flash")
        )
        assertFalse(AiArtDirectorClient.buildGeminiSafeRoute("gemini-2.5-flash").contains("key="))
    }

    @Test
    fun `klotski clamps items cleanly when switching grid columns and rows`() {
        val defaultItems = defaultDesktopPages().first().items
        val clamped4x6 = KlotskiLayoutEngine.clampItemsToGrid(defaultItems, gridCols = 4, gridRows = 6)
        assertEquals(defaultItems.size, clamped4x6.size)
        clamped4x6.forEach { item ->
            assertTrue(
                "Item ${item.id} must fit inside 4x6 grid (${item.rect})",
                KlotskiLayoutEngine.isInsideGrid(item.rect, gridCols = 4, gridRows = 6)
            )
        }
    }

    @Test
    fun `json backup codec persists all studio design controls`() {
        val codec = JsonBackupCodec()
        val cfg = LauncherConfig(
            gridCols = 4,
            gridRows = 7,
            pulseEnabled = false,
            dockConfig = DockConfig(slotCount = 4, showSearchBar = false, showSwipeIndicators = false),
            iconStyle = IconStyleConfig(
                shape = IconShapeType.ROUNDED_SQUARE,
                monochromeMode = true,
                outlineWhiteMode = false,
                iconScale = 1.15f,
                showLabels = false
            )
        )
        val decoded = codec.decodeConfig(codec.encodeConfig(cfg))!!
        assertEquals(4, decoded.gridCols)
        assertEquals(7, decoded.gridRows)
        assertFalse(decoded.pulseEnabled)
        assertEquals(4, decoded.dockConfig.slotCount)
        assertFalse(decoded.dockConfig.showSearchBar)
        assertFalse(decoded.dockConfig.showSwipeIndicators)
        assertEquals(IconShapeType.ROUNDED_SQUARE, decoded.iconStyle.shape)
        assertTrue(decoded.iconStyle.monochromeMode)
        assertFalse(decoded.iconStyle.showLabels)
        assertEquals(1.15f, decoded.iconStyle.iconScale, 0.001f)
    }

    @Test
    fun `json backup codec preserves weather telemetry widgets stacks and desktop folders`() {
        val codec = JsonBackupCodec()
        val page = com.wrbycker.os.domain.model.DesktopPage(
            id = "p_custom",
            items = listOf(
                DesktopItemRecord(
                    id = "w_weather",
                    kind = DesktopItemKind.NATIVE_WIDGET,
                    rect = GridRect(0, 0, 2, 2),
                    label = NativeWidgetType.WEATHER_CARD.label,
                    widgetType = NativeWidgetType.WEATHER_CARD
                ),
                DesktopItemRecord(
                    id = "w_telemetry",
                    kind = DesktopItemKind.NATIVE_WIDGET,
                    rect = GridRect(2, 0, 3, 2),
                    label = NativeWidgetType.TELEMETRY_HUD.label,
                    widgetType = NativeWidgetType.TELEMETRY_HUD
                ),
                DesktopItemRecord(
                    id = "ws_1",
                    kind = DesktopItemKind.WIDGET_STACK,
                    rect = GridRect(0, 2, 3, 2),
                    label = "Stack (3)",
                    stackWidgets = listOf(
                        NativeWidgetType.CLOCK_MATRIX,
                        NativeWidgetType.NEURAL_CORE,
                        NativeWidgetType.QUICK_CONTROLS
                    ),
                    stackActiveIndex = 1
                ),
                DesktopItemRecord(
                    id = "f_work",
                    kind = DesktopItemKind.FOLDER,
                    rect = GridRect(3, 2, 1, 1),
                    label = "Trabajo",
                    folderPackages = listOf("com.example.a", "com.example.b")
                )
            )
        )
        val cfg = LauncherConfig(desktopPages = listOf(page))
        val decoded = codec.decodeConfig(codec.encodeConfig(cfg))!!
        val items = decoded.desktopPages.first().items
        assertEquals(NativeWidgetType.WEATHER_CARD, items.first { it.id == "w_weather" }.widgetType)
        assertEquals(NativeWidgetType.TELEMETRY_HUD, items.first { it.id == "w_telemetry" }.widgetType)
        val stack = items.first { it.id == "ws_1" }
        assertEquals(3, stack.stackWidgets.size)
        assertEquals(1, stack.stackActiveIndex)
        val folder = items.first { it.id == "f_work" }
        assertEquals("Trabajo", folder.label)
        assertEquals(listOf("com.example.a", "com.example.b"), folder.folderPackages)
    }

    @Test
    fun `json backup codec round trips ai theme blueprints history and custom theme overrides`() {
        val codec = JsonBackupCodec()
        val blueprint = com.wrbycker.os.domain.model.AiThemeBlueprint(
            id = "bp_pixel",
            themeName = "Pixel Matrix",
            basePreset = ThemePresetId.WRBYCKER_AMOLED,
            backgroundHex = "#080B12",
            surfaceHex = "#101624",
            accentHex = "#75EBCB",
            secondaryAccentHex = "#9B75EF",
            fontFamily = com.wrbycker.os.domain.model.AiFontChoice.SILKSCREEN,
            backdropPattern = com.wrbycker.os.domain.model.CustomBackdropPattern.PIXEL_GRID,
            cardCornerRadiusDp = 2,
            cardBorderWidthDp = 2f,
            iconStyleMode = com.wrbycker.os.domain.model.AiIconStyleMode.OUTLINE,
            iconShape = IconShapeType.ROUNDED_SQUARE
        )
        val cfg = LauncherConfig(
            customTheme = com.wrbycker.os.domain.model.CustomThemeSpec(
                backgroundHex = blueprint.backgroundHex,
                surfaceHex = blueprint.surfaceHex,
                accentHex = blueprint.accentHex,
                fontFamilyOverride = blueprint.fontFamily,
                backdropPatternOverride = blueprint.backdropPattern,
                cardCornerRadiusDp = 2,
                cardBorderWidthDp = 2f
            ),
            aiThemeHistory = listOf(blueprint)
        )
        val decoded = codec.decodeConfig(codec.encodeConfig(cfg))!!
        assertEquals(com.wrbycker.os.domain.model.AiFontChoice.SILKSCREEN, decoded.customTheme.fontFamilyOverride)
        assertEquals(com.wrbycker.os.domain.model.CustomBackdropPattern.PIXEL_GRID, decoded.customTheme.backdropPatternOverride)
        assertEquals(2, decoded.customTheme.cardCornerRadiusDp)
        assertEquals(1, decoded.aiThemeHistory.size)
        assertEquals("Pixel Matrix", decoded.aiThemeHistory.first().themeName)
    }

    @Test
    fun `native widgets support 4-column move resize and all five widget shapes persisted in json`() {
        val codec = JsonBackupCodec()
        val initial = listOf(
            DesktopItemRecord(
                id = "w_clock",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(0, 0, 2, 1),
                label = NativeWidgetType.CLOCK_MATRIX.label,
                widgetType = NativeWidgetType.CLOCK_MATRIX,
                widgetShape = com.wrbycker.os.domain.model.WidgetShapeType.ROUNDED
            )
        )
        // Move to col 1, row 1 on a 4-column grid, then expand to 3x2 and apply SCALLOP shape
        val moved = KlotskiLayoutEngine.moveItem(initial, "w_clock", targetCol = 1, targetRow = 1, gridCols = 4, gridRows = 6)
        assertEquals(1, moved.first().rect.col)
        assertEquals(1, moved.first().rect.row)

        val resizedRight = KlotskiLayoutEngine.resizeItem(moved, "w_clock", ResizeEdge.RIGHT, 1, gridCols = 4, gridRows = 6)
        val resizedDown = KlotskiLayoutEngine.resizeItem(resizedRight, "w_clock", ResizeEdge.BOTTOM, 1, gridCols = 4, gridRows = 6)
        assertEquals(3, resizedDown.first().rect.colSpan)
        assertEquals(2, resizedDown.first().rect.rowSpan)

        com.wrbycker.os.domain.model.WidgetShapeType.entries.forEach { shape ->
            val shapedPage = com.wrbycker.os.domain.model.DesktopPage(
                id = "p_shapes",
                items = listOf(resizedDown.first().copy(widgetShape = shape))
            )
            val encoded = codec.encodeConfig(LauncherConfig(gridCols = 4, desktopPages = listOf(shapedPage)))
            val decoded = codec.decodeConfig(encoded)!!
            assertEquals(shape, decoded.desktopPages.first().items.first().widgetShape)
        }
    }
}
