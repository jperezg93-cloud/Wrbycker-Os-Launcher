package com.wrbycker.os.core.theme

import android.app.Activity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.example.R
import com.wrbycker.os.domain.model.AiFontChoice
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.StatusBarContrastMode
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.TypographyMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val SpaceGroteskFontFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val PlusJakartaFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val JetBrainsMonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val SilkscreenDotFontFamily = FontFamily(Font(R.font.silkscreen, FontWeight.Normal))

val HexagonShape: Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = min(size.width, size.height) / 2f
    for (i in 0 until 6) {
        val angle = (60.0 * i - 30.0) * PI / 180.0
        val x = cx + (radius * cos(angle)).toFloat()
        val y = cy + (radius * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun shapeForIconType(type: IconShapeType): Shape = when (type) {
    IconShapeType.SQUIRCLE -> RoundedCornerShape(16.dp)
    IconShapeType.CIRCLE -> CircleShape
    IconShapeType.ROUNDED_SQUARE -> RoundedCornerShape(10.dp)
    IconShapeType.HEXAGON -> HexagonShape
    IconShapeType.PILL -> RoundedCornerShape(percent = 50)
}

fun buildWrbyckerTypography(
    mode: TypographyMode,
    fontOverride: AiFontChoice? = null
): Typography {
    val displayFont = when (fontOverride) {
        AiFontChoice.SPACE_GROTESK -> SpaceGroteskFontFamily
        AiFontChoice.PLUS_JAKARTA -> PlusJakartaFontFamily
        AiFontChoice.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        AiFontChoice.SILKSCREEN -> SilkscreenDotFontFamily
        null -> when (mode) {
            TypographyMode.GEOMETRIC -> SpaceGroteskFontFamily
            TypographyMode.MONO_TECH -> JetBrainsMonoFontFamily
            TypographyMode.DOT_MATRIX -> SilkscreenDotFontFamily
        }
    }
    val bodyFont = when (fontOverride) {
        AiFontChoice.SPACE_GROTESK -> SpaceGroteskFontFamily
        AiFontChoice.PLUS_JAKARTA -> PlusJakartaFontFamily
        AiFontChoice.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        AiFontChoice.SILKSCREEN -> SilkscreenDotFontFamily
        null -> when (mode) {
            TypographyMode.GEOMETRIC -> PlusJakartaFontFamily
            TypographyMode.MONO_TECH -> JetBrainsMonoFontFamily
            TypographyMode.DOT_MATRIX -> PlusJakartaFontFamily
        }
    }
    val labelFont = when (fontOverride) {
        AiFontChoice.SILKSCREEN -> SilkscreenDotFontFamily
        AiFontChoice.SPACE_GROTESK -> SpaceGroteskFontFamily
        AiFontChoice.PLUS_JAKARTA -> PlusJakartaFontFamily
        AiFontChoice.JETBRAINS_MONO, null -> JetBrainsMonoFontFamily
    }
    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 28.sp
        ),
        titleMedium = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        ),
        titleSmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 19.sp
        ),
        labelLarge = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelMedium = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 15.sp
        ),
        labelSmall = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    )
}

val WrbyckerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

val LocalWrbyckerPalette = staticCompositionLocalOf {
    basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
}

@Composable
fun SystemBarsLuminanceEffect(
    visibleBackgroundColor: Color,
    contrastMode: StatusBarContrastMode
) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val useDarkIcons = when (contrastMode) {
        StatusBarContrastMode.LIGHT_ICONS -> false
        StatusBarContrastMode.DARK_ICONS -> true
        StatusBarContrastMode.AUTO -> ColorUtils.calculateLuminance(visibleBackgroundColor.toArgb()) > 0.45
    }
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = useDarkIcons
        controller.isAppearanceLightNavigationBars = useDarkIcons
    }
}

@Composable
fun WrbyckerTheme(
    palette: ResolvedThemePalette,
    typographyMode: TypographyMode,
    fontOverride: AiFontChoice? = null,
    content: @Composable () -> Unit
) {
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryAccent,
            onSecondary = pickHighContrastForeground(palette.secondaryAccent),
            tertiary = WrbyckerBrand.Mint,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.cardSurface,
            onSurface = palette.onSurface,
            surfaceVariant = palette.glassSurface,
            onSurfaceVariant = palette.onSurfaceMuted,
            outline = palette.borderColor,
            error = WrbyckerBrand.Violet
        )
    } else {
        lightColorScheme(
            primary = palette.primaryAccent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryAccent,
            onSecondary = pickHighContrastForeground(palette.secondaryAccent),
            tertiary = WrbyckerBrand.Mint,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.cardSurface,
            onSurface = palette.onSurface,
            surfaceVariant = palette.glassSurface,
            onSurfaceVariant = palette.onSurfaceMuted,
            outline = palette.borderColor,
            error = WrbyckerBrand.Violet
        )
    }

    val radius = palette.cardCornerRadiusDp.coerceIn(0, 28)
    val dynamicShapes = Shapes(
        small = RoundedCornerShape((radius * 0.6f).toInt().dp),
        medium = RoundedCornerShape(radius.dp),
        large = RoundedCornerShape((radius + 6).coerceAtMost(28).dp)
    )

    CompositionLocalProvider(LocalWrbyckerPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildWrbyckerTypography(typographyMode, fontOverride),
            shapes = dynamicShapes,
            content = content
        )
    }
}
