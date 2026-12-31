package com.wrbycker.os.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.shapeForIconType
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.IconStyleConfig
import com.wrbycker.os.engine.IconPipelineEngine

@Composable
fun WrbyckerAppIcon(
    packageName: String,
    fallbackLabel: String,
    iconPipeline: IconPipelineEngine,
    iconStyle: IconStyleConfig,
    size: Dp = 50.dp,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val override = iconStyle.overrides[packageName]
    val resolvedShapeType = override?.shape ?: iconStyle.shape
    val resolvedShape = shapeForIconType(resolvedShapeType)
    val resolvedScale = (override?.innerScale ?: 1f).coerceIn(0.65f, 1.3f)

    // Already-processed icons are drawn on the first frame instead of flashing their initials
    val cached = remember(packageName, iconStyle, palette.isDark) {
        iconPipeline.peekAppIcon(packageName, iconStyle, palette.isDark)
    }
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cached,
        key1 = packageName,
        key2 = iconStyle,
        key3 = palette.isDark
    ) {
        value = cached ?: iconPipeline.loadAppIcon(
            packageName = packageName,
            style = iconStyle,
            onDarkSurface = palette.isDark
        )
    }

    val containerBg = when {
        iconStyle.outlineWhiteMode -> palette.cardSurface.copy(alpha = 1f)
        iconStyle.monochromeMode -> palette.cardSurface.copy(alpha = 1f)
        palette.isDark -> palette.cardSurface.copy(alpha = 0.96f)
        else -> palette.cardSurface.copy(alpha = 0.96f)
    }
    val borderColor = when {
        iconStyle.outlineWhiteMode -> palette.onSurface.copy(alpha = 0.82f)
        resolvedShapeType == IconShapeType.HEXAGON -> palette.secondaryAccent.copy(alpha = 0.72f)
        palette.cardBorderWidthDp <= 0f -> Color.Transparent
        else -> palette.borderColor
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(resolvedShape)
                .background(containerBg, resolvedShape)
                .border(
                    width = if (iconStyle.outlineWhiteMode || resolvedShapeType == IconShapeType.HEXAGON) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = resolvedShape
                ),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded,
                    contentDescription = fallbackLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (iconStyle.monochromeMode || iconStyle.outlineWhiteMode || palette.isDark) 5.dp else 3.dp)
                        .scale(resolvedScale)
                )
            } else {
                val initials = fallbackLabel.trim().take(2).uppercase().ifBlank { "wb" }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(palette.primaryAccent)
                    .border(1.5.dp, palette.background, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onAccent
                )
            }
        }
    }
}
