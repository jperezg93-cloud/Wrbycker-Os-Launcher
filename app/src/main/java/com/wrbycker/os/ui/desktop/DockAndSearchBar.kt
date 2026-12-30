package com.wrbycker.os.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.wrbycker.os.core.theme.LocalAdaptiveWallpaperInk
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.domain.DockGesturePolicy
import com.wrbycker.os.domain.DockSwipeAction
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.QuickMathEvaluator
import com.wrbycker.os.domain.model.DockStyle
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DockAndThumbSearchArea(
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onLaunchApp: (String, String?) -> Unit,
    onEditIcon: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onWebSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    var query by remember { mutableStateOf("") }

    val mathResult = remember(query) { QuickMathEvaluator.evaluateOrNull(query) }
    val matchingApps = remember(query, state.installedApps) {
        if (query.isBlank()) emptyList()
        else state.installedApps.filter {
            it.label.contains(query.trim(), ignoreCase = true) ||
                it.packageName.contains(query.trim(), ignoreCase = true)
        }.take(6)
    }

    val dockStyle = state.config.dockConfig.style
    val dockSlots = state.config.dockConfig.slots.take(state.config.dockConfig.slotCount)
    val dockIconStyle = remember(state.config.iconStyle, dockStyle) {
        if (dockStyle == DockStyle.HEXAGONAL) {
            state.config.iconStyle.copy(shape = IconShapeType.HEXAGON)
        } else {
            state.config.iconStyle
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Instant search results / calculator strip
        AnimatedVisibility(visible = state.config.dockConfig.showSearchBar && query.isNotBlank()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (mathResult != null) {
                    item(key = "math_result") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.primaryAccent)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("search_math_result"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "Resultado",
                                tint = palette.onAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "= $mathResult",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onAccent
                            )
                        }
                    }
                }
                items(matchingApps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.cardSurface.copy(alpha = 0.98f))
                            .border(1.dp, palette.borderColor, RoundedCornerShape(50))
                            .clickable {
                                query = ""
                                onLaunchApp(app.packageName, app.activityName)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WrbyckerAppIcon(
                            packageName = app.packageName,
                            fallbackLabel = app.label,
                            iconPipeline = iconPipeline,
                            iconStyle = state.config.iconStyle,
                            size = 24.dp
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface,
                            maxLines = 1
                        )
                    }
                }
                item(key = "web_jump") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.cardSurface.copy(alpha = 0.96f))
                            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .clickable {
                                val q = query.trim()
                                query = ""
                                onWebSearch(q)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("search_web_jump"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = "Buscar en web",
                            tint = palette.secondaryAccentIcon,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Web: ${query.trim().take(18)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface
                        )
                    }
                }
            }
        }

        // Customizable Dock (4 or 5 slots + swipe-up second app)
        if (dockSlots.isNotEmpty()) {
            val isTransparentDock = dockStyle == DockStyle.CRYSTAL || dockStyle == DockStyle.FLOATING
            val dockBg = when (dockStyle) {
                DockStyle.SOLID -> palette.cardSurface.copy(alpha = 1f)
                DockStyle.CRYSTAL -> adaptiveInk.dockScrimColor
                DockStyle.HEXAGONAL -> palette.cardSurface.copy(alpha = 0.94f)
                DockStyle.FLOATING -> if (palette.solidCardOpacityEnforced) {
                    palette.cardSurface.copy(alpha = 0.96f)
                } else {
                    adaptiveInk.dockScrimColor.copy(alpha = (adaptiveInk.dockScrimColor.alpha + 0.14f).coerceAtMost(0.92f))
                }
            }
            val dockBorder = if (palette.cardBorderWidthDp <= 0f) {
                Color.Transparent
            } else if (isTransparentDock && !palette.solidCardOpacityEnforced) {
                adaptiveInk.dockBorderColor
            } else {
                palette.borderColor
            }
            val dockShape = when (dockStyle) {
                DockStyle.FLOATING -> RoundedCornerShape(50)
                DockStyle.HEXAGONAL -> RoundedCornerShape(20.dp)
                else -> RoundedCornerShape(26.dp)
            }
            var dockDx by remember { mutableFloatStateOf(0f) }
            var dockDy by remember { mutableFloatStateOf(0f) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (dockStyle == DockStyle.FLOATING) 20.dp else 14.dp)
                    .clip(dockShape)
                    .background(dockBg, dockShape)
                    .border(1.dp, dockBorder, dockShape)
                    .pointerInput(density) {
                        detectDragGestures(
                            onDragStart = {
                                dockDx = 0f
                                dockDy = 0f
                            },
                            onDragCancel = {
                                dockDx = 0f
                                dockDy = 0f
                            },
                            onDragEnd = {
                                if (DockGesturePolicy.shouldOpenDrawerFromSearchBar(dockDx, dockDy, density)) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onOpenDrawer()
                                }
                                dockDx = 0f
                                dockDy = 0f
                            },
                            onDrag = { _, dragAmount ->
                                dockDx += dragAmount.x
                                dockDy += dragAmount.y
                            }
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("launcher_dock"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                dockSlots.forEach { slot ->
                    val appInfo = state.installedApps.find { it.packageName == slot.primaryPackage }
                    val label = state.config.iconStyle.overrides[slot.primaryPackage]?.customLabel
                        ?: appInfo?.label
                        ?: slot.primaryPackage.substringAfterLast('.')
                    var dragDx by remember(slot.index) { mutableFloatStateOf(0f) }
                    var dragDy by remember(slot.index) { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .pointerInput(slot.primaryPackage, slot.swipeUpPackage, density) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragDx = 0f
                                        dragDy = 0f
                                    },
                                    onDragEnd = {
                                        when (
                                            DockGesturePolicy.classifyDockSlotSwipe(
                                                totalDxPx = dragDx,
                                                totalDyPx = dragDy,
                                                density = density,
                                                hasSwipeUpApp = !slot.swipeUpPackage.isNullOrBlank()
                                            )
                                        ) {
                                            DockSwipeAction.LAUNCH_SECONDARY -> {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                slot.swipeUpPackage?.let { onLaunchApp(it, null) }
                                            }
                                            DockSwipeAction.OPEN_DRAWER -> {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                onOpenDrawer()
                                            }
                                            DockSwipeAction.NONE -> Unit
                                        }
                                        dragDx = 0f
                                        dragDy = 0f
                                    },
                                    onDragCancel = {
                                        dragDx = 0f
                                        dragDy = 0f
                                    },
                                    onDrag = { _, dragAmount ->
                                        dragDx += dragAmount.x
                                        dragDy += dragAmount.y
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = { onLaunchApp(slot.primaryPackage, appInfo?.activityName) },
                                onLongClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    onEditIcon(slot.primaryPackage)
                                }
                            )
                            .testTag("dock_slot_${slot.index}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val dockIconSize = (46.dp * state.config.iconStyle.iconScale).coerceIn(36.dp, 56.dp)
                            WrbyckerAppIcon(
                                packageName = slot.primaryPackage,
                                fallbackLabel = label,
                                iconPipeline = iconPipeline,
                                iconStyle = dockIconStyle,
                                size = dockIconSize,
                                badgeCount = state.badgeCounts[slot.primaryPackage] ?: 0
                            )
                            if (state.config.dockConfig.showSwipeIndicators && !slot.swipeUpPackage.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(width = 14.dp, height = 2.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isTransparentDock) adaptiveInk.dockInk.copy(alpha = 0.72f)
                                            else palette.secondaryAccent.copy(alpha = 0.75f)
                                        )
                                        .testTag("dock_swipe_indicator_${slot.index}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Thumb-reachable bottom search bar + upward swipe-to-drawer gesture + drawer button
        if (state.config.dockConfig.showSearchBar) {
        var barDx by remember { mutableFloatStateOf(0f) }
        var barDy by remember { mutableFloatStateOf(0f) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.cardSurface.copy(alpha = if (palette.solidCardOpacityEnforced) 1f else 0.94f))
                .border(
                    1.dp,
                    when {
                        palette.cardBorderWidthDp <= 0f -> Color.Transparent
                        palette.solidCardOpacityEnforced -> palette.borderColor
                        else -> adaptiveInk.dockBorderColor
                    },
                    RoundedCornerShape(50)
                )
                .pointerInput(density) {
                    detectDragGestures(
                        onDragStart = {
                            barDx = 0f
                            barDy = 0f
                        },
                        onDragCancel = {
                            barDx = 0f
                            barDy = 0f
                        },
                        onDragEnd = {
                            if (DockGesturePolicy.shouldOpenDrawerFromSearchBar(barDx, barDy, density)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onOpenDrawer()
                            }
                            barDx = 0f
                            barDy = 0f
                        },
                        onDrag = { _, dragAmount ->
                            barDx += dragAmount.x
                            barDy += dragAmount.y
                        }
                    )
                }
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                .testTag("thumb_search_bar"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = palette.primaryAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onSurface),
                cursorBrush = SolidColor(palette.primaryAccent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val trimmed = query.trim()
                        if (trimmed.isNotBlank()) {
                            val exact = matchingApps.firstOrNull()
                            query = ""
                            if (exact != null) onLaunchApp(exact.packageName, exact.activityName)
                            else onWebSearch(trimmed)
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("thumb_search_input"),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurface.copy(alpha = 0.84f),
                            maxLines = 1
                        )
                    }
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = palette.onSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.testTag("open_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = "Abrir cajón de aplicaciones",
                    tint = palette.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        }
    }
}
