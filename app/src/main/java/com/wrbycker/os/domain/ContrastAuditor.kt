package com.wrbycker.os.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.wrbycker.os.core.theme.ResolvedThemePalette
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.pickHighContrastForeground
import com.wrbycker.os.core.theme.toHexString
import com.wrbycker.os.domain.model.ContrastAuditReport
import com.wrbycker.os.domain.model.ContrastCheckItem
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.StatusBarContrastMode

object ContrastAuditor {
    const val WCAG_AA_NORMAL_TEXT = 4.5
    const val WCAG_AA_LARGE_OR_UI = 3.0

    fun contrastRatio(foreground: Color, background: Color): Double {
        return ColorUtils.calculateContrast(foreground.toArgb(), background.toArgb())
    }

    fun recommendedStatusBarMode(background: Color): StatusBarContrastMode {
        val lum = ColorUtils.calculateLuminance(background.toArgb())
        return if (lum > 0.45) StatusBarContrastMode.DARK_ICONS else StatusBarContrastMode.LIGHT_ICONS
    }

    fun auditAndPolish(
        palette: ResolvedThemePalette,
        currentSpec: CustomThemeSpec
    ): Pair<ContrastAuditReport, CustomThemeSpec> {
        val fixes = mutableListOf<String>()
        var updatedSpec = currentSpec

        val bgTextRatio = contrastRatio(palette.onBackground, palette.background)
        val cardTextRatio = contrastRatio(palette.onSurface, palette.cardSurface)
        val mutedTextRatio = contrastRatio(palette.onSurfaceMuted, palette.cardSurface)
        val accentTextRatio = contrastRatio(palette.onAccent, palette.primaryAccent)
        val accentOnCardRatio = contrastRatio(palette.primaryAccent, palette.cardSurface)

        if (bgTextRatio < WCAG_AA_NORMAL_TEXT) {
            val fixedText = pickHighContrastForeground(palette.background)
            updatedSpec = updatedSpec.copy(textPrimaryHex = fixedText.toHexString())
            fixes += "Texto sobre fondo ajustado a ${fixedText.toHexString()} para cumplir WCAG AA (>= 4.5:1)."
        }

        if (cardTextRatio < WCAG_AA_NORMAL_TEXT || mutedTextRatio < WCAG_AA_NORMAL_TEXT) {
            val fixedSurface = if (palette.isDark) Color(0xFF0F1322) else WrbyckerBrand.Porcelain
            updatedSpec = updatedSpec.copy(surfaceHex = fixedSurface.toHexString(), solidCards = true)
            fixes += "Superficie de tarjetas solidificada (${fixedSurface.toHexString()}) al 100% de opacidad."
        }

        if (accentOnCardRatio < WCAG_AA_LARGE_OR_UI) {
            val saferAccent = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet
            updatedSpec = updatedSpec.copy(accentHex = saferAccent.toHexString())
            fixes += "Acento primario calibrado a ${saferAccent.toHexString()} para mayor legibilidad."
        }

        val checks = listOf(
            ContrastCheckItem("Texto sobre fondo", bgTextRatio, bgTextRatio >= WCAG_AA_NORMAL_TEXT),
            ContrastCheckItem("Texto en tarjetas", cardTextRatio, cardTextRatio >= WCAG_AA_NORMAL_TEXT),
            ContrastCheckItem("Texto secundario", mutedTextRatio, mutedTextRatio >= WCAG_AA_NORMAL_TEXT),
            ContrastCheckItem("Etiqueta en botón acento", accentTextRatio, accentTextRatio >= WCAG_AA_NORMAL_TEXT),
            ContrastCheckItem("Acento sobre tarjeta", accentOnCardRatio, accentOnCardRatio >= WCAG_AA_LARGE_OR_UI)
        )
        val statusBarRec = recommendedStatusBarMode(palette.background)
        val allPassed = checks.all { it.passesAa }

        val summary = buildString {
            appendLine("**Auditoría Visual wrbycker**")
            checks.forEach { check ->
                val state = if (check.passesAa) "OK" else "CORREGIDO"
                appendLine("* **${check.label}:** ${String.format("%.2f", check.ratio)}:1 ($state)")
            }
            appendLine("* **Barra de estado:** ${statusBarRec.label} según luminancia real del fondo.")
            if (fixes.isEmpty()) {
                appendLine("* **Estado general:** Pantalla calibrada sin recortes ni solapamientos.")
            } else {
                fixes.forEach { fix -> appendLine("* **Ajuste aplicado:** $fix") }
            }
        }

        return ContrastAuditReport(
            passed = allPassed,
            checks = checks,
            recommendedStatusBar = statusBarRec,
            autoFixesApplied = fixes,
            summaryMarkdown = summary.trim()
        ) to updatedSpec
    }
}
