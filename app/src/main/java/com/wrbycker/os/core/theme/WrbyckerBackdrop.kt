package com.wrbycker.os.core.theme

import android.graphics.RuntimeShader
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FLUTED_PARALLAX_AGSL = """
uniform float2 uSize;
uniform float uParallax;
uniform float4 uColorA;
uniform float4 uColorB;
uniform float4 uAccent;
uniform float uFluteDensity;

half4 main(float2 fragCoord) {
    float2 uv = clamp(fragCoord / max(uSize, float2(1.0, 1.0)), 0.0, 1.0);
    float shiftedX = clamp(uv.x + uParallax * 0.08, 0.0, 1.0);
    float flute = sin(shiftedX * uFluteDensity * 6.283185) * 0.5 + 0.5;
    float grad = clamp(uv.y * 0.72 + shiftedX * 0.28, 0.0, 1.0);
    float4 base = mix(uColorA, uColorB, grad);
    float glow = exp(-distance(uv, float2(clamp(0.78 - uParallax * 0.15, 0.15, 0.85), 0.24)) * 3.4);
    float4 tinted = mix(base, uAccent, glow * 0.22);
    float rib = (flute - 0.5) * 0.055;
    return half4(clamp(tinted.rgb + rib, 0.0, 1.0), 1.0);
}
"""

@Composable
fun WrbyckerBackdrop(
    palette: ResolvedThemePalette,
    customWallpaperUri: String?,
    useSystemWallpaper: Boolean,
    parallaxProgress: () -> Float = { 0f },
    modifier: Modifier = Modifier
) {
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        if (palette.pattern == BackdropPattern.DYNAMIC_WALLPAPER && useSystemWallpaper && customWallpaperUri.isNullOrBlank()) {
            // Adaptive protective scrim over Android live/system wallpaper (windowShowWallpaper=true)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                adaptiveInk.protectiveTopScrim,
                                Color.Transparent,
                                adaptiveInk.protectiveBottomScrim
                            )
                        )
                    )
            )
            return
        }

        if (!customWallpaperUri.isNullOrBlank()) {
            AsyncImage(
                model = Uri.parse(customWallpaperUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                adaptiveInk.protectiveTopScrim,
                                palette.background.copy(alpha = 0.14f),
                                adaptiveInk.protectiveBottomScrim
                            )
                        )
                    )
            )
            return
        }

        val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (palette.pattern == BackdropPattern.FLUTED_DAY ||
                palette.pattern == BackdropPattern.FLUTED_HEX_NIGHT ||
                palette.pattern == BackdropPattern.GLASS_PASTEL)

        if (useAgsl) {
            val shader = remember { RuntimeShader(FLUTED_PARALLAX_AGSL) }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                val safeParallax = parallaxProgress().coerceIn(-1f, 1f)
                val cA = palette.background.toArgb()
                val cB = palette.backgroundSecondary.toArgb()
                val acc = palette.primaryAccent.toArgb()
                shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                shader.setFloatUniform("uParallax", safeParallax)
                shader.setFloatUniform(
                    "uColorA",
                    android.graphics.Color.red(cA) / 255f,
                    android.graphics.Color.green(cA) / 255f,
                    android.graphics.Color.blue(cA) / 255f,
                    1f
                )
                shader.setFloatUniform(
                    "uColorB",
                    android.graphics.Color.red(cB) / 255f,
                    android.graphics.Color.green(cB) / 255f,
                    android.graphics.Color.blue(cB) / 255f,
                    1f
                )
                shader.setFloatUniform(
                    "uAccent",
                    android.graphics.Color.red(acc) / 255f,
                    android.graphics.Color.green(acc) / 255f,
                    android.graphics.Color.blue(acc) / 255f,
                    1f
                )
                shader.setFloatUniform(
                    "uFluteDensity",
                    when (palette.pattern) {
                        BackdropPattern.FLUTED_DAY -> 22f
                        BackdropPattern.FLUTED_HEX_NIGHT -> 18f
                        else -> 12f
                    }
                )
                drawRect(brush = ShaderBrush(shader))
                if (palette.pattern == BackdropPattern.FLUTED_HEX_NIGHT) {
                    drawHexAccentGrid(palette.secondaryAccent.copy(alpha = 0.14f), safeParallax)
                }
            }
        } else {
            val dotGrid = remember { DotGridCache() }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                // Read in the draw phase so paging only redraws this layer, never recomposes
                val safeParallax = parallaxProgress().coerceIn(-1f, 1f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.background, palette.backgroundSecondary)
                    )
                )
                when (palette.pattern) {
                    BackdropPattern.MICRO_DOT_POLED -> {
                        val step = 28.dp.toPx()
                        val dotColor = palette.onBackground.copy(alpha = 0.08f)
                        drawPoints(
                            points = dotGrid.pointsFor(size, step),
                            pointMode = PointMode.Points,
                            color = dotColor,
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // On a pure black pOLED backdrop the glow would keep a third of the panel lit
                        if (!palette.isPureBlackBackdrop) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        palette.primaryAccent.copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * (0.8f - safeParallax * 0.1f), size.height * 0.22f),
                                    radius = size.width * 0.65f
                                )
                            )
                        }
                    }

                    BackdropPattern.FLUTED_DAY, BackdropPattern.GLASS_PASTEL -> {
                        val bands = 20
                        val bandW = size.width / bands
                        for (i in 0 until bands) {
                            val alpha = if (i % 2 == 0) 0.05f else 0.015f
                            drawRect(
                                color = palette.onBackground.copy(alpha = alpha),
                                topLeft = Offset(i * bandW, 0f),
                                size = androidx.compose.ui.geometry.Size(bandW * 0.5f, size.height)
                            )
                        }
                    }

                    BackdropPattern.FLUTED_HEX_NIGHT -> {
                        drawHexAccentGrid(palette.secondaryAccent.copy(alpha = 0.16f), safeParallax)
                    }

                    BackdropPattern.CARBON_INDUSTRIAL -> {
                        val step = 18.dp.toPx()
                        val weave = Color.White.copy(alpha = 0.035f)
                        var y = 0f
                        while (y < size.height) {
                            drawLine(weave, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += step
                        }
                        drawRect(
                            color = palette.primaryAccent.copy(alpha = 0.12f),
                            topLeft = Offset(size.width - 6.dp.toPx(), size.height * 0.14f),
                            size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height * 0.22f)
                        )
                    }

                    BackdropPattern.SOLID_POLED -> {
                        drawRect(color = palette.background)
                    }

                    BackdropPattern.PIXEL_GRID -> {
                        drawRect(color = palette.background)
                        val step = 16.dp.toPx()
                        val gridColor = palette.primaryAccent.copy(alpha = 0.14f)
                        var x = 0f
                        while (x < size.width) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += step
                        }
                        // Crisp pixel accent blocks in upper corners
                        val pxBlock = step
                        drawRect(
                            color = palette.secondaryAccent.copy(alpha = 0.22f),
                            topLeft = Offset(step * 2f, step * 3f),
                            size = androidx.compose.ui.geometry.Size(pxBlock, pxBlock)
                        )
                        drawRect(
                            color = palette.primaryAccent.copy(alpha = 0.22f),
                            topLeft = Offset(size.width - step * 3f, step * 5f),
                            size = androidx.compose.ui.geometry.Size(pxBlock, pxBlock)
                        )
                    }

                    BackdropPattern.SUBTLE_GRADIENT -> {
                        // drawRect, not drawCircle: a default circle clips the glow into a visible disc
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.primaryAccent.copy(alpha = 0.20f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * (0.76f - safeParallax * 0.10f), size.height * 0.20f),
                                radius = size.width * 0.72f
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.secondaryAccent.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * (0.22f + safeParallax * 0.08f), size.height * 0.78f),
                                radius = size.width * 0.62f
                            )
                        )
                    }

                    BackdropPattern.DYNAMIC_WALLPAPER -> {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.primaryAccent.copy(alpha = 0.26f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.25f, size.height * 0.2f),
                                radius = size.width * 0.7f
                            )
                        )
                    }
                }
            }
        }
    }
}

/** Dot positions only change with the canvas size, so they are computed once and drawn in one call. */
private class DotGridCache {
    private var cachedSize = Size.Unspecified
    private var cachedStep = 0f
    private var points: List<Offset> = emptyList()

    fun pointsFor(size: Size, step: Float): List<Offset> {
        if (size != cachedSize || step != cachedStep) {
            points = buildList {
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        add(Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            cachedSize = size
            cachedStep = step
        }
        return points
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHexAccentGrid(
    color: Color,
    parallax: Float
) {
    val radius = 44.dp.toPx()
    val shiftX = parallax * 16.dp.toPx()
    val centers = listOf(
        Offset(size.width * 0.82f + shiftX, size.height * 0.18f),
        Offset(size.width * 0.72f + shiftX, size.height * 0.27f),
        Offset(size.width * 0.18f + shiftX, size.height * 0.72f)
    )
    centers.forEach { center ->
        val path = Path()
        for (i in 0 until 6) {
            val angle = (60.0 * i - 30.0) * PI / 180.0
            val x = center.x + (radius * cos(angle)).toFloat()
            val y = center.y + (radius * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = color, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
fun WrbyckerCardContainer(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    forceSolid: Boolean = false,
    accentBorder: Boolean = false,
    cornerBorderWidth: Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val resolvedShape = shape ?: RoundedCornerShape(palette.cardCornerRadiusDp.dp)
    val resolvedBorderWidth = cornerBorderWidth ?: palette.cardBorderWidthDp.dp
    val effectiveAlpha = if (forceSolid || palette.solidCardOpacityEnforced) 1f else palette.cardAlpha
    val bgColor = palette.cardSurface.copy(alpha = effectiveAlpha)
    val border = if (accentBorder) palette.primaryAccent.copy(alpha = 0.72f) else palette.borderColor

    Box(
        modifier = modifier
            .clip(resolvedShape)
            .background(bgColor, resolvedShape)
            // border(0.dp) still draws a 1px hairline, so a borderless theme must skip it
            .then(
                if (resolvedBorderWidth > 0.dp) Modifier.border(resolvedBorderWidth, border, resolvedShape)
                else Modifier
            ),
        content = content
    )
}
