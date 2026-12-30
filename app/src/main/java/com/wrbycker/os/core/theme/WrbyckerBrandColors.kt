package com.wrbycker.os.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.wrbycker.os.domain.model.CustomBackdropPattern
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.ThemePresetId

object WrbyckerBrand {
    val Violet = Color(0xFF7239FC)
    val Pleca = Color(0xFF9B75EF)
    val Mint = Color(0xFF75EBCB)
    val Porcelain = Color(0xFFFDFDFD)
    val PoledDeep = Color(0xFF0B0E19)
    val SignatureBlack = Color(0xFF090909)
    val PureBlack = Color(0xFF000000)
    val CarbonGraphite = Color(0xFF10131C)
    val NightBlue = Color(0xFF0B0E19)
}

enum class BackdropPattern {
    FLUTED_DAY,
    MICRO_DOT_POLED,
    FLUTED_HEX_NIGHT,
    CARBON_INDUSTRIAL,
    GLASS_PASTEL,
    DYNAMIC_WALLPAPER,
    SOLID_POLED,
    PIXEL_GRID,
    SUBTLE_GRADIENT
}

@Immutable
data class ResolvedThemePalette(
    val presetId: ThemePresetId,
    val background: Color,
    val backgroundSecondary: Color,
    val cardSurface: Color,
    val cardAlpha: Float,
    val glassSurface: Color,
    val borderColor: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val onAccent: Color,
    val isDark: Boolean,
    val pattern: BackdropPattern,
    val defaultIconShape: IconShapeType,
    val defaultOutlineWhiteIcons: Boolean,
    val solidCardOpacityEnforced: Boolean,
    val cardCornerRadiusDp: Int = 22,
    val cardBorderWidthDp: Float = 1f
) {
    /** Accent variants that stay legible as text (4.5:1) or icons (3:1) over [cardSurface]. */
    val primaryAccentText: Color = legibleAccent(primaryAccent, cardSurface, MIN_TEXT_CONTRAST)
    val secondaryAccentText: Color = legibleAccent(secondaryAccent, cardSurface, MIN_TEXT_CONTRAST)
    val secondaryAccentIcon: Color = legibleAccent(secondaryAccent, cardSurface, MIN_ICON_CONTRAST)

    val isPureBlackBackdrop: Boolean
        get() = background == WrbyckerBrand.PureBlack && backgroundSecondary == WrbyckerBrand.PureBlack
}

const val MIN_TEXT_CONTRAST = 4.5
const val MIN_ICON_CONTRAST = 3.0

data class CuratedSwatch(
    val name: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val accentHex: String,
    val secondaryHex: String
)

val CuratedWrbyckerSwatches = listOf(
    CuratedSwatch("wrbycker firma", "#0B0E19", "#14192B", "#7239FC", "#75EBCB"),
    CuratedSwatch("porcelana violeta", "#FDFDFD", "#FFFFFF", "#7239FC", "#75EBCB"),
    CuratedSwatch("noche menta", "#0B0E19", "#141A2C", "#75EBCB", "#7239FC"),
    CuratedSwatch("obsidiana pOLED", "#000000", "#0B0E19", "#7239FC", "#75EBCB"),
    CuratedSwatch("porcelana grafito", "#FDFDFD", "#FFFFFF", "#0B0E19", "#7239FC"),
    CuratedSwatch("pOLED puro menta", "#000000", "#0E1220", "#75EBCB", "#FDFDFD")
)

fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val cleaned = hex.trim().removePrefix("#")
    if (cleaned.length != 6 && cleaned.length != 8) return null
    val parsed = cleaned.toLongOrNull(16) ?: return null
    return if (cleaned.length == 6) {
        Color((0xFF000000L or parsed).toInt())
    } else {
        Color(parsed.toInt())
    }
}

fun Color.toHexString(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

fun pickHighContrastForeground(background: Color): Color {
    val darkContrast = ColorUtils.calculateContrast(WrbyckerBrand.PoledDeep.toArgb(), background.toArgb())
    val lightContrast = ColorUtils.calculateContrast(WrbyckerBrand.Porcelain.toArgb(), background.toArgb())
    return if (lightContrast >= darkContrast) WrbyckerBrand.Porcelain else WrbyckerBrand.PoledDeep
}

/**
 * Keeps [accent] when it already meets [minContrast] over [surface]; otherwise returns the first
 * official brand color that does (violet, pleca, mint), and plain high-contrast ink as last resort.
 */
fun legibleAccent(accent: Color, surface: Color, minContrast: Double): Color {
    val opaqueSurface = surface.copy(alpha = 1f)
    return listOf(accent, WrbyckerBrand.Violet, WrbyckerBrand.Pleca, WrbyckerBrand.Mint)
        .firstOrNull { ColorUtils.calculateContrast(it.toArgb(), opaqueSurface.toArgb()) >= minContrast }
        ?: pickHighContrastForeground(opaqueSurface)
}

/** Ink for text drawn on a (possibly translucent) card, judged on the color the eye really sees. */
fun inkOverCard(palette: ResolvedThemePalette, isLightBackdrop: Boolean): Color {
    val alpha = if (palette.solidCardOpacityEnforced) 1f else palette.cardAlpha
    val backdrop = if (isLightBackdrop) Color.White else Color.Black
    return pickHighContrastForeground(palette.cardSurface.copy(alpha = alpha).compositeOver(backdrop))
}

fun basePaletteForPreset(presetId: ThemePresetId): ResolvedThemePalette = when (presetId) {
    ThemePresetId.PORCELAIN_GLASS -> ResolvedThemePalette(
        presetId = presetId,
        background = WrbyckerBrand.Porcelain,
        backgroundSecondary = Color(0xFFF2F3F8),
        cardSurface = Color(0xFFFFFFFF),
        cardAlpha = 1f,
        glassSurface = Color(0xEEFDFDFD),
        borderColor = Color(0x240B0E19),
        primaryAccent = WrbyckerBrand.Violet,
        secondaryAccent = WrbyckerBrand.Mint,
        onBackground = WrbyckerBrand.PoledDeep,
        onSurface = WrbyckerBrand.PoledDeep,
        onSurfaceMuted = Color(0xFF32394F),
        onAccent = WrbyckerBrand.Porcelain,
        isDark = false,
        pattern = BackdropPattern.FLUTED_DAY,
        defaultIconShape = IconShapeType.SQUIRCLE,
        defaultOutlineWhiteIcons = false,
        solidCardOpacityEnforced = true
    )

    ThemePresetId.WRBYCKER_AMOLED -> ResolvedThemePalette(
        presetId = presetId,
        // Pure #000000 end to end: on pOLED those pixels are off
        background = WrbyckerBrand.PureBlack,
        backgroundSecondary = WrbyckerBrand.PureBlack,
        cardSurface = Color(0xFF0F1322),
        cardAlpha = 1f,
        glassSurface = Color(0xE60E1220),
        borderColor = Color(0x387239FC),
        primaryAccent = WrbyckerBrand.Violet,
        secondaryAccent = WrbyckerBrand.Mint,
        onBackground = WrbyckerBrand.Porcelain,
        onSurface = WrbyckerBrand.Porcelain,
        onSurfaceMuted = Color(0xFFD6DCED),
        onAccent = WrbyckerBrand.Porcelain,
        isDark = true,
        pattern = BackdropPattern.MICRO_DOT_POLED,
        defaultIconShape = IconShapeType.SQUIRCLE,
        defaultOutlineWhiteIcons = false,
        solidCardOpacityEnforced = true
    )

    ThemePresetId.LIQUID_STUDIO_HEX -> ResolvedThemePalette(
        presetId = presetId,
        background = WrbyckerBrand.PoledDeep,
        backgroundSecondary = WrbyckerBrand.PureBlack,
        cardSurface = Color(0xFF141A2E),
        cardAlpha = 0.92f,
        glassSurface = Color(0xCC141A2E),
        borderColor = Color(0x4D75EBCB),
        primaryAccent = WrbyckerBrand.Mint,
        secondaryAccent = WrbyckerBrand.Violet,
        onBackground = WrbyckerBrand.Porcelain,
        onSurface = WrbyckerBrand.Porcelain,
        onSurfaceMuted = Color(0xFFD4DCF0),
        onAccent = WrbyckerBrand.PoledDeep,
        isDark = true,
        pattern = BackdropPattern.FLUTED_HEX_NIGHT,
        defaultIconShape = IconShapeType.HEXAGON,
        defaultOutlineWhiteIcons = false,
        solidCardOpacityEnforced = false
    )

    ThemePresetId.SPATIAL_CARBON -> ResolvedThemePalette(
        presetId = presetId,
        background = WrbyckerBrand.PureBlack,
        backgroundSecondary = WrbyckerBrand.PoledDeep,
        cardSurface = Color(0xFF141824),
        cardAlpha = 1f,
        glassSurface = Color(0xE6141824),
        borderColor = Color(0x3DFDFDFD),
        primaryAccent = WrbyckerBrand.Mint,
        secondaryAccent = WrbyckerBrand.Violet,
        onBackground = WrbyckerBrand.Porcelain,
        onSurface = WrbyckerBrand.Porcelain,
        onSurfaceMuted = Color(0xFFD6DCED),
        onAccent = WrbyckerBrand.PoledDeep,
        isDark = true,
        pattern = BackdropPattern.CARBON_INDUSTRIAL,
        defaultIconShape = IconShapeType.SQUIRCLE,
        defaultOutlineWhiteIcons = true,
        solidCardOpacityEnforced = true
    )

    ThemePresetId.GLASS_PASTEL -> ResolvedThemePalette(
        presetId = presetId,
        background = WrbyckerBrand.Porcelain,
        backgroundSecondary = Color(0xFFEDFBF7),
        cardSurface = Color(0xFFFFFFFF),
        cardAlpha = 1f,
        glassSurface = Color(0xE6FDFDFD),
        borderColor = Color(0x2B7239FC),
        primaryAccent = WrbyckerBrand.Violet,
        secondaryAccent = WrbyckerBrand.Mint,
        onBackground = WrbyckerBrand.PoledDeep,
        onSurface = WrbyckerBrand.PoledDeep,
        onSurfaceMuted = Color(0xFF32394F),
        onAccent = WrbyckerBrand.Porcelain,
        isDark = false,
        pattern = BackdropPattern.GLASS_PASTEL,
        defaultIconShape = IconShapeType.CIRCLE,
        defaultOutlineWhiteIcons = false,
        solidCardOpacityEnforced = true
    )

    ThemePresetId.DYNAMIC_WALLPAPER -> ResolvedThemePalette(
        presetId = presetId,
        background = WrbyckerBrand.PoledDeep,
        backgroundSecondary = WrbyckerBrand.PureBlack,
        cardSurface = Color(0xFF131829),
        cardAlpha = 0.90f,
        glassSurface = Color(0xCC131829),
        borderColor = Color(0x3DFDFDFD),
        primaryAccent = WrbyckerBrand.Violet,
        secondaryAccent = WrbyckerBrand.Mint,
        onBackground = WrbyckerBrand.Porcelain,
        onSurface = WrbyckerBrand.Porcelain,
        onSurfaceMuted = Color(0xFFD6DCED),
        onAccent = WrbyckerBrand.Porcelain,
        isDark = true,
        pattern = BackdropPattern.DYNAMIC_WALLPAPER,
        defaultIconShape = IconShapeType.SQUIRCLE,
        defaultOutlineWhiteIcons = false,
        solidCardOpacityEnforced = false
    )
}

fun resolveThemePalette(
    presetId: ThemePresetId,
    custom: CustomThemeSpec
): ResolvedThemePalette {
    val base = basePaletteForPreset(presetId)
    val bg = parseHexColorOrNull(custom.backgroundHex) ?: base.background
    val surface = parseHexColorOrNull(custom.surfaceHex) ?: base.cardSurface
    val accent = parseHexColorOrNull(custom.accentHex) ?: base.primaryAccent
    val secondary = parseHexColorOrNull(custom.secondaryAccentHex) ?: base.secondaryAccent
    val isDarkBg = ColorUtils.calculateLuminance(bg.toArgb()) < 0.45
    val onBg = parseHexColorOrNull(custom.textPrimaryHex) ?: pickHighContrastForeground(bg)
    val onSurf = pickHighContrastForeground(surface)
    val onAccent = pickHighContrastForeground(accent)
    val solidEnforced = custom.solidCards ?: base.solidCardOpacityEnforced
    val muted = if (ColorUtils.calculateLuminance(surface.toArgb()) < 0.45) {
        Color(0xFFD6DCED)
    } else {
        Color(0xFF32394F)
    }
    val resolvedPattern = when (custom.backdropPatternOverride) {
        CustomBackdropPattern.SOLID_POLED -> BackdropPattern.SOLID_POLED
        CustomBackdropPattern.MICRO_DOT -> BackdropPattern.MICRO_DOT_POLED
        CustomBackdropPattern.PIXEL_GRID -> BackdropPattern.PIXEL_GRID
        CustomBackdropPattern.SUBTLE_GRADIENT -> BackdropPattern.SUBTLE_GRADIENT
        null -> base.pattern
    }
    val resolvedBgSecondary = if (bg == WrbyckerBrand.PureBlack && base.backgroundSecondary == bg) {
        WrbyckerBrand.PureBlack
    } else if (custom.backgroundHex != null) {
        val blendTarget = if (isDarkBg) Color(0xFF14192B) else Color(0xFFE9ECF6)
        Color(ColorUtils.blendARGB(bg.toArgb(), blendTarget.toArgb(), 0.25f))
    } else {
        base.backgroundSecondary
    }
    val resolvedRadius = (custom.cardCornerRadiusDp ?: base.cardCornerRadiusDp).coerceIn(0, 28)
    val resolvedBorderWidth = (custom.cardBorderWidthDp ?: base.cardBorderWidthDp).coerceIn(0.5f, 3f)

    return base.copy(
        background = bg,
        backgroundSecondary = resolvedBgSecondary,
        cardSurface = surface,
        cardAlpha = if (solidEnforced) 1f else base.cardAlpha,
        glassSurface = surface.copy(alpha = if (solidEnforced) 0.96f else 0.84f),
        borderColor = onSurf.copy(alpha = if (isDarkBg) 0.24f else 0.16f),
        primaryAccent = accent,
        secondaryAccent = secondary,
        onBackground = onBg,
        onSurface = onSurf,
        onSurfaceMuted = muted,
        onAccent = onAccent,
        isDark = isDarkBg,
        pattern = resolvedPattern,
        solidCardOpacityEnforced = solidEnforced,
        cardCornerRadiusDp = resolvedRadius,
        cardBorderWidthDp = resolvedBorderWidth
    )
}
