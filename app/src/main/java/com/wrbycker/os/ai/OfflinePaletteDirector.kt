package com.wrbycker.os.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.toHexString
import com.wrbycker.os.domain.model.AiThemeBundle
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.ThemePresetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OfflinePaletteDirector(private val context: Context) {

    suspend fun clonePaletteFromImageUri(uri: Uri): Result<AiThemeBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("No se pudo leer la imagen seleccionada.")

            val palette = Palette.from(bitmap).maximumColorCount(16).generate()
            val dominantInt = palette.getDarkMutedColor(
                palette.getDominantColor(WrbyckerBrand.PoledDeep.toArgb())
            )
            val vibrantInt = palette.getVibrantColor(
                palette.getLightVibrantColor(WrbyckerBrand.Violet.toArgb())
            )
            val secondaryInt = palette.getLightVibrantColor(
                palette.getMutedColor(WrbyckerBrand.Mint.toArgb())
            )

            val bgColor = Color(dominantInt)
            val isDark = ColorUtils.calculateLuminance(dominantInt) < 0.45
            val surfaceInt = if (isDark) {
                ColorUtils.blendARGB(dominantInt, android.graphics.Color.WHITE, 0.08f)
            } else {
                ColorUtils.blendARGB(dominantInt, android.graphics.Color.WHITE, 0.84f)
            }

            val bgHex = bgColor.toHexString()
            val surfaceHex = Color(surfaceInt).toHexString()
            val accentHex = Color(vibrantInt).toHexString()
            val secondaryHex = Color(secondaryInt).toHexString()

            val summary = buildString {
                appendLine("**Clonado Local con Palette (Sin API)**")
                appendLine("* **Fondo dominante:** $bgHex (${if (isDark) "oscuro" else "claro"})")
                appendLine("* **Superficie sólida:** $surfaceHex con lectura optimizada.")
                appendLine("* **Acentos extraídos:** $accentHex y $secondaryHex.")
                appendLine("* **Distribución sugerida:** At a Glance, Neural Core y Reloj Matrix.")
            }

            AiThemeBundle(
                themeName = "Paleta Clonada Local",
                basePreset = ThemePresetId.DYNAMIC_WALLPAPER,
                backgroundHex = bgHex,
                surfaceHex = surfaceHex,
                accentHex = accentHex,
                secondaryAccentHex = secondaryHex,
                iconShape = if (isDark) IconShapeType.SQUIRCLE else IconShapeType.CIRCLE,
                monochromeIcons = isDark,
                suggestedWidgets = listOf(
                    NativeWidgetType.AT_A_GLANCE,
                    NativeWidgetType.NEURAL_CORE,
                    NativeWidgetType.CLOCK_MATRIX
                ),
                artDirectionNotes = summary.trim()
            )
        }
    }
}
