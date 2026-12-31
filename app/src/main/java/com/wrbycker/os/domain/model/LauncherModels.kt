package com.wrbycker.os.domain.model

import com.squareup.moshi.JsonClass

enum class ThemePresetId(val displayName: String, val subtitle: String) {
    PORCELAIN_GLASS("Porcelain Glass", "Firma Día · Porcelana #FDFDFD y acento violeta"),
    WRBYCKER_AMOLED("wrbycker AMOLED", "Firma Noche · Negro pOLED con retícula micro-dot"),
    LIQUID_STUDIO_HEX("Liquid Studio Hex", "Negro profundo acanalado con acentos hexagonales"),
    SPATIAL_CARBON("Spatial Carbon", "pOLED industrial, acento menta e íconos en contorno"),
    GLASS_PASTEL("Glass Pastel", "Porcelana luminosa con tarjetas sólidas menta y violeta"),
    DYNAMIC_WALLPAPER("Wallpaper Dinámico", "Adaptado al fondo del sistema o foto propia")
}

enum class TypographyMode(val label: String) {
    GEOMETRIC("Geométrica"),
    MONO_TECH("Monospace"),
    DOT_MATRIX("Dot-Matrix")
}

enum class AiFontChoice(val label: String) {
    SPACE_GROTESK("Space Grotesk"),
    PLUS_JAKARTA("Plus Jakarta"),
    JETBRAINS_MONO("JetBrains Mono"),
    SILKSCREEN("Silkscreen Pixel")
}

enum class CustomBackdropPattern(val label: String) {
    SOLID_POLED("pOLED Sólido"),
    MICRO_DOT("Micro-Dot"),
    PIXEL_GRID("Pixel Grid"),
    SUBTLE_GRADIENT("Gradiente sutil")
}

enum class AiIconStyleMode(val label: String) {
    COLOR("Color"),
    MONOCHROME("Monocromo"),
    OUTLINE("Contorno")
}

enum class StatusBarContrastMode(val label: String) {
    AUTO("Automático"),
    LIGHT_ICONS("Blancos"),
    DARK_ICONS("Oscuros")
}

enum class IconShapeType(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Círculo"),
    ROUNDED_SQUARE("Redondeado"),
    HEXAGON("Hexágono"),
    PILL("Píldora")
}

enum class WidgetShapeType(val label: String) {
    ROUNDED("Redondeado"),
    SQUIRCLE("Squircle"),
    PILL("Píldora"),
    CIRCLE("Círculo"),
    SCALLOP("Festón")
}

enum class DockStyle(val label: String) {
    CRYSTAL("Cristal"),
    SOLID("Sólido"),
    HEXAGONAL("Hexagonal"),
    FLOATING("Flotante")
}

enum class DrawerViewMode(val label: String) {
    GROUPED("Agrupado"),
    AZ_GRID("A–Z")
}

enum class AiProvider(
    val label: String,
    val defaultModel: String,
    /** One-tap model choices offered in Studio; any other id can still be typed. */
    val quickModels: List<String> = emptyList(),
    /** Former defaults that providers no longer serve; saved configs move to [defaultModel]. */
    val retiredDefaults: Set<String> = emptySet()
) {
    GEMINI(
        label = "Gemini API",
        defaultModel = "gemini-4-hydrogen",
        quickModels = listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
        retiredDefaults = setOf("gemini-2.5-flash")
    ),
    OPENROUTER(
        label = "OpenRouter",
        defaultModel = "google/gemini-4-hydrogen",
        retiredDefaults = setOf("google/gemini-2.5-flash")
    )
}

enum class NativeWidgetType(val label: String, val defaultCols: Int, val defaultRows: Int) {
    AT_A_GLANCE("At a Glance", 5, 1),
    CLOCK_MATRIX("Reloj Matrix", 2, 2),
    WEATHER_CARD("Clima", 2, 2),
    CHECKLIST_NOTES("Notas / Checklist", 3, 2),
    NEURAL_CORE("Enfoque (Deep Focus)", 3, 2),
    TELEMETRY_HUD("Telemetría", 3, 2),
    QUICK_CONTROLS("Linterna y Controles", 2, 1),
    MUSIC_EXPRESSIVE("Música Expressive", 5, 1)
}

enum class DesktopItemKind {
    APP,
    FOLDER,
    NATIVE_WIDGET,
    WIDGET_STACK,
    ANDROID_WIDGET
}

@JsonClass(generateAdapter = true)
data class GridRect(
    val col: Int,
    val row: Int,
    val colSpan: Int = 1,
    val rowSpan: Int = 1
) {
    val endCol: Int get() = col + colSpan
    val endRow: Int get() = row + rowSpan
    val sizeTag: String get() = "${colSpan}X${rowSpan}"
}

@JsonClass(generateAdapter = true)
data class DesktopItemRecord(
    val id: String,
    val kind: DesktopItemKind,
    val rect: GridRect,
    val packageName: String? = null,
    val activityName: String? = null,
    val label: String = "",
    val folderPackages: List<String> = emptyList(),
    val widgetType: NativeWidgetType? = null,
    val stackWidgets: List<NativeWidgetType> = emptyList(),
    val stackActiveIndex: Int = 0,
    val androidWidgetId: Int = -1,
    val androidWidgetLabel: String? = null,
    val widgetShape: WidgetShapeType = WidgetShapeType.ROUNDED
)

@JsonClass(generateAdapter = true)
data class DesktopPage(
    val id: String,
    val items: List<DesktopItemRecord> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DockSlot(
    val index: Int,
    val primaryPackage: String,
    val swipeUpPackage: String? = null
)

@JsonClass(generateAdapter = true)
data class DockConfig(
    val slotCount: Int = 5,
    val style: DockStyle = DockStyle.CRYSTAL,
    val slots: List<DockSlot> = emptyList(),
    val showSearchBar: Boolean = true,
    val showSwipeIndicators: Boolean = true,
    /** True once the person picks the dock apps: an empty or shorter dock is then their choice. */
    val customized: Boolean = false
)

@JsonClass(generateAdapter = true)
data class IconOverride(
    val packageName: String,
    val customLabel: String? = null,
    val shape: IconShapeType? = null,
    val innerScale: Float = 1f,
    val customPhotoUri: String? = null
)

@JsonClass(generateAdapter = true)
data class IconStyleConfig(
    val shape: IconShapeType = IconShapeType.SQUIRCLE,
    val monochromeMode: Boolean = false,
    val outlineWhiteMode: Boolean = false,
    val iconScale: Float = 1f,
    val showLabels: Boolean = true,
    val iconPackPackage: String? = null,
    val overrides: Map<String, IconOverride> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class PoledConfig(
    val antiBurnInEnabled: Boolean = false,
    val curvedEdgeMarginDp: Int = 0
)

@JsonClass(generateAdapter = true)
data class CustomThemeSpec(
    val backgroundHex: String? = null,
    val surfaceHex: String? = null,
    val accentHex: String? = null,
    val secondaryAccentHex: String? = null,
    val textPrimaryHex: String? = null,
    val customWallpaperUri: String? = null,
    val useSystemWallpaper: Boolean = false,
    val solidCards: Boolean? = null,
    val fontFamilyOverride: AiFontChoice? = null,
    val backdropPatternOverride: CustomBackdropPattern? = null,
    val cardCornerRadiusDp: Int? = null,
    val cardBorderWidthDp: Float? = null
)

@JsonClass(generateAdapter = true)
data class CheckableNote(
    val id: String,
    val text: String,
    val done: Boolean = false
)

@JsonClass(generateAdapter = true)
data class WeatherSnapshot(
    val city: String = "Ciudad de México",
    val tempCelsius: Int = 22,
    val condition: String = "Despejado"
)

@JsonClass(generateAdapter = true)
data class AppCategory(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AiProviderConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val modelId: String = AiProvider.GEMINI.defaultModel
) {
    fun withoutRetiredDefault(): AiProviderConfig =
        if (modelId in provider.retiredDefaults) copy(modelId = provider.defaultModel) else this
}

@JsonClass(generateAdapter = true)
data class LauncherConfig(
    val activeThemeId: ThemePresetId = ThemePresetId.WRBYCKER_AMOLED,
    val customTheme: CustomThemeSpec = CustomThemeSpec(),
    val typographyMode: TypographyMode = TypographyMode.GEOMETRIC,
    val statusBarMode: StatusBarContrastMode = StatusBarContrastMode.AUTO,
    val dockConfig: DockConfig = DockConfig(),
    val gridCols: Int = 5,
    val gridRows: Int = 5,
    val desktopPages: List<DesktopPage> = defaultDesktopPages(),
    val iconStyle: IconStyleConfig = IconStyleConfig(),
    val pulseEnabled: Boolean = true,
    val poledConfig: PoledConfig = PoledConfig(),
    val drawerViewMode: DrawerViewMode = DrawerViewMode.GROUPED,
    val drawerCategories: List<AppCategory> = emptyList(),
    val aiConfig: AiProviderConfig = AiProviderConfig(),
    val deepFocusActive: Boolean = false,
    val quickNotes: List<CheckableNote> = listOf(
        CheckableNote("n1", "Revisar agenda del día", false),
        CheckableNote("n2", "Activar Deep Focus 45 min", false)
    ),
    val pulseQuickNote: String = "",
    val manualWeather: WeatherSnapshot = WeatherSnapshot(),
    val frequentPackages: List<String> = emptyList(),
    val aiThemeHistory: List<AiThemeBlueprint> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val note: String = "wrbycker OS backup",
    val config: LauncherConfig
)

@JsonClass(generateAdapter = true)
data class RssHeadline(
    val title: String,
    val source: String,
    val link: String,
    val publishedLabel: String = ""
)

@JsonClass(generateAdapter = true)
data class RssCachePayload(
    val fetchedAtEpochMs: Long,
    val headlines: List<RssHeadline>
)

@JsonClass(generateAdapter = true)
data class WeatherCachePayload(
    val fetchedAtEpochMs: Long,
    val snapshot: WeatherSnapshot
)

data class ContrastCheckItem(
    val label: String,
    val ratio: Double,
    val passesAa: Boolean
)

data class ContrastAuditReport(
    val passed: Boolean,
    val checks: List<ContrastCheckItem>,
    val recommendedStatusBar: StatusBarContrastMode,
    val autoFixesApplied: List<String>,
    val summaryMarkdown: String
)

@JsonClass(generateAdapter = true)
data class AiThemeBlueprint(
    val id: String = "theme_1",
    val themeName: String,
    val basePreset: ThemePresetId = ThemePresetId.WRBYCKER_AMOLED,
    val backgroundHex: String,
    val surfaceHex: String,
    val accentHex: String,
    val secondaryAccentHex: String,
    val fontFamily: AiFontChoice = AiFontChoice.SPACE_GROTESK,
    val backdropPattern: CustomBackdropPattern = CustomBackdropPattern.MICRO_DOT,
    val cardCornerRadiusDp: Int = 22,
    val cardBorderWidthDp: Float = 1f,
    val iconStyleMode: AiIconStyleMode = AiIconStyleMode.COLOR,
    val iconShape: IconShapeType = IconShapeType.SQUIRCLE,
    val createdAtEpochMs: Long = 0L
)

data class SystemTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempCelsius: Float = 28.0f,
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 0f
)

data class CalendarEventInfo(
    val title: String,
    val startTimeMillis: Long,
    val formattedTime: String
)

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val categoryHint: String
)

data class IconPackInfo(
    val packageName: String,
    val label: String
)

fun defaultDesktopPages(): List<DesktopPage> = listOf(
    DesktopPage(
        id = "page_1",
        items = listOf(
            DesktopItemRecord(
                id = "w_glance",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(col = 0, row = 0, colSpan = 5, rowSpan = 1),
                label = "At a Glance",
                widgetType = NativeWidgetType.AT_A_GLANCE
            ),
            DesktopItemRecord(
                id = "w_neural",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(col = 0, row = 1, colSpan = 3, rowSpan = 2),
                label = "Neural Core",
                widgetType = NativeWidgetType.NEURAL_CORE
            ),
            DesktopItemRecord(
                id = "w_clock",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(col = 3, row = 1, colSpan = 2, rowSpan = 2),
                label = "Reloj Matrix",
                widgetType = NativeWidgetType.CLOCK_MATRIX
            ),
            DesktopItemRecord(
                id = "w_stack",
                kind = DesktopItemKind.WIDGET_STACK,
                rect = GridRect(col = 0, row = 3, colSpan = 5, rowSpan = 1),
                label = "Widget Stack",
                stackWidgets = listOf(
                    NativeWidgetType.MUSIC_EXPRESSIVE,
                    NativeWidgetType.QUICK_CONTROLS
                ),
                stackActiveIndex = 0
            )
        )
    ),
    DesktopPage(
        id = "page_2",
        items = listOf(
            DesktopItemRecord(
                id = "w_notes",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(col = 0, row = 0, colSpan = 5, rowSpan = 2),
                label = "Notas Rápidas",
                widgetType = NativeWidgetType.CHECKLIST_NOTES
            ),
            DesktopItemRecord(
                id = "w_controls",
                kind = DesktopItemKind.NATIVE_WIDGET,
                rect = GridRect(col = 0, row = 2, colSpan = 3, rowSpan = 1),
                label = "Controles",
                widgetType = NativeWidgetType.QUICK_CONTROLS
            )
        )
    )
)
