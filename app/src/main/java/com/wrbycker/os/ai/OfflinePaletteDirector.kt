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
import com.wrbycker.os.domain.model.AiFontChoice
import com.wrbycker.os.domain.model.AiIconStyleMode
import com.wrbycker.os.domain.model.AiThemeBlueprint
import com.wrbycker.os.domain.model.CustomBackdropPattern
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.ThemePresetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class OfflinePaletteDirector(private val context: Context) {

    suspend fun clonePaletteFromImageUri(uri: Uri): Result<AiThemeBlueprint> = withContext(Dispatchers.IO) {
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

            AiThemeBlueprint(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                themeName = "Paleta Local",
                basePreset = ThemePresetId.DYNAMIC_WALLPAPER,
                backgroundHex = bgColor.toHexString(),
                surfaceHex = Color(surfaceInt).toHexString(),
                accentHex = Color(vibrantInt).toHexString(),
                secondaryAccentHex = Color(secondaryInt).toHexString(),
                fontFamily = AiFontChoice.SPACE_GROTESK,
                backdropPattern = CustomBackdropPattern.SUBTLE_GRADIENT,
                cardCornerRadiusDp = 22,
                cardBorderWidthDp = 1f,
                iconStyleMode = if (isDark) AiIconStyleMode.MONOCHROME else AiIconStyleMode.COLOR,
                iconShape = if (isDark) IconShapeType.SQUIRCLE else IconShapeType.CIRCLE,
                createdAtEpochMs = System.currentTimeMillis()
            )
        }
    }
}
