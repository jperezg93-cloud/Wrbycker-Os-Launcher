package com.wrbycker.os.core.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Adaptive ink tokens computed from the real luminance of the active wallpaper
 * (custom photo, Android system WallpaperColors, or theme backdrop) so headers,
 * clocks, desktop labels, and transparent docks always preserve WCAG AA contrast.
 */
@Immutable
data class AdaptiveWallpaperInk(
    val overallLuminance: Float,
    val topLuminance: Float,
    val bottomLuminance: Float,
    val isLightBackdrop: Boolean,
    val isLightTopBackdrop: Boolean = isLightBackdrop,
    val headerInk: Color,
    val headerMutedInk: Color,
    val clockInk: Color,
    val clockSecondaryInk: Color,
    val dockInk: Color,
    val dockScrimColor: Color,
    val dockBorderColor: Color,
    val protectiveTopScrim: Color,
    val protectiveBottomScrim: Color
)

val LocalAdaptiveWallpaperInk = staticCompositionLocalOf {
    WallpaperLuminanceAnalyzer.fromLuminance(
        overallLuminance = 0.06f,
        topLuminance = 0.06f,
        bottomLuminance = 0.06f
    )
}

object WallpaperLuminanceAnalyzer {

    private const val LIGHT_THRESHOLD = 0.48f

    fun fromPalette(palette: ResolvedThemePalette): AdaptiveWallpaperInk {
        val lum = ColorUtils.calculateLuminance(palette.background.toArgb()).toFloat().coerceIn(0f, 1f)
        val secLum = ColorUtils.calculateLuminance(palette.backgroundSecondary.toArgb()).toFloat().coerceIn(0f, 1f)
        return fromLuminance(
            overallLuminance = (lum + secLum) * 0.5f,
            topLuminance = lum,
            bottomLuminance = secLum
        )
    }

    fun fromLuminance(
        overallLuminance: Float,
        topLuminance: Float = overallLuminance,
        bottomLuminance: Float = overallLuminance
    ): AdaptiveWallpaperInk {
        val clampedOverall = overallLuminance.coerceIn(0f, 1f)
        val clampedTop = topLuminance.coerceIn(0f, 1f)
        val clampedBottom = bottomLuminance.coerceIn(0f, 1f)

        val isLightOverall = clampedOverall >= LIGHT_THRESHOLD
        val isLightTop = clampedTop >= LIGHT_THRESHOLD
        val isLightBottom = clampedBottom >= LIGHT_THRESHOLD

        val headerInk = if (isLightTop) WrbyckerBrand.PoledDeep else WrbyckerBrand.Porcelain
        val headerMuted = if (isLightTop) Color(0xFF283044) else Color(0xFFD8DFEE)
        val clockInk = if (isLightOverall) WrbyckerBrand.PoledDeep else WrbyckerBrand.Porcelain
        val clockSecondary = if (isLightOverall) Color(0xFF2B3246) else Color(0xFFD6DCED)

        val dockInk = if (isLightBottom) WrbyckerBrand.PoledDeep else WrbyckerBrand.Porcelain
        val dockScrim = if (isLightBottom) {
            Color(0xD9F7F8FC)
        } else {
            Color(0xD4101422)
        }
        val dockBorder = if (isLightBottom) {
            WrbyckerBrand.PoledDeep.copy(alpha = 0.22f)
        } else {
            WrbyckerBrand.Porcelain.copy(alpha = 0.22f)
        }

        // Subtle protective edge scrims over photo/system wallpapers for contrast safety
        val topScrim = if (isLightTop) {
            WrbyckerBrand.Porcelain.copy(alpha = 0.20f)
        } else {
            Color.Black.copy(alpha = 0.28f)
        }
        val bottomScrim = if (isLightBottom) {
            WrbyckerBrand.Porcelain.copy(alpha = 0.26f)
        } else {
            Color.Black.copy(alpha = 0.36f)
        }

        return AdaptiveWallpaperInk(
            overallLuminance = clampedOverall,
            topLuminance = clampedTop,
            bottomLuminance = clampedBottom,
            isLightBackdrop = isLightOverall,
            isLightTopBackdrop = isLightTop,
            headerInk = headerInk,
            headerMutedInk = headerMuted,
            clockInk = clockInk,
            clockSecondaryInk = clockSecondary,
            dockInk = dockInk,
            dockScrimColor = dockScrim,
            dockBorderColor = dockBorder,
            protectiveTopScrim = topScrim,
            protectiveBottomScrim = bottomScrim
        )
    }

    /**
     * Samples a Bitmap in top, center, and bottom bands to derive accurate WCAG luminance
     * without allocating large buffers.
     */
    fun analyzeBitmap(bitmap: Bitmap): AdaptiveWallpaperInk {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)

        var topSum = 0.0
        var topCount = 0
        var midSum = 0.0
        var midCount = 0
        var bottomSum = 0.0
        var bottomCount = 0

        val topLimit = (h * 0.28f).toInt().coerceAtLeast(1)
        val bottomStart = (h * 0.72f).toInt().coerceAtMost(h - 1)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val lum = ColorUtils.calculateLuminance(bitmap.getPixel(x, y))
                when {
                    y < topLimit -> {
                        topSum += lum
                        topCount++
                    }
                    y >= bottomStart -> {
                        bottomSum += lum
                        bottomCount++
                    }
                    else -> {
                        midSum += lum
                        midCount++
                    }
                }
                x += stepX
            }
            y += stepY
        }

        val topLum = if (topCount > 0) (topSum / topCount).toFloat() else 0.15f
        val midLum = if (midCount > 0) (midSum / midCount).toFloat() else topLum
        val botLum = if (bottomCount > 0) (bottomSum / bottomCount).toFloat() else midLum
        val overall = (topLum * 0.25f + midLum * 0.50f + botLum * 0.25f)
        return fromLuminance(overallLuminance = overall, topLuminance = topLum, bottomLuminance = botLum)
    }

    /**
     * Resolves real wallpaper luminance without storage permissions:
     * 1. Custom wallpaper URI via ContentResolver downsampled decode.
     * 2. System WallpaperManager.getWallpaperColors(FLAG_SYSTEM) (zero-permission API on Android 8.1+/12+).
     * 3. Active ResolvedThemePalette fallback.
     */
    suspend fun resolveForCurrentBackdrop(
        context: Context,
        palette: ResolvedThemePalette,
        customWallpaperUri: String?,
        useSystemWallpaper: Boolean
    ): AdaptiveWallpaperInk = withContext(Dispatchers.IO) {
        if (!customWallpaperUri.isNullOrBlank()) {
            val sampled = decodeSampledWallpaper(context, Uri.parse(customWallpaperUri))
            if (sampled != null) {
                return@withContext try {
                    analyzeBitmap(sampled)
                } finally {
                    if (!sampled.isRecycled) sampled.recycle()
                }
            }
        }

        if (palette.pattern == BackdropPattern.DYNAMIC_WALLPAPER && useSystemWallpaper) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val colors = runCatching {
                wm?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
            if (colors != null) {
                val supportsDarkText = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                val primaryLum = ColorUtils.calculateLuminance(colors.primaryColor.toArgb()).toFloat()
                val secondaryLum = colors.secondaryColor?.toArgb()?.let {
                    ColorUtils.calculateLuminance(it).toFloat()
                } ?: primaryLum
                val blended = ((primaryLum * 0.65f) + (secondaryLum * 0.35f)).let { raw ->
                    if (supportsDarkText) raw.coerceAtLeast(0.62f) else raw
                }
                return@withContext fromLuminance(
                    overallLuminance = blended,
                    topLuminance = blended,
                    bottomLuminance = blended
                )
            }
        }

        fromPalette(palette)
    }

    private fun decodeSampledWallpaper(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sampleSize = (maxDim / 96).coerceAtLeast(1)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }
}
