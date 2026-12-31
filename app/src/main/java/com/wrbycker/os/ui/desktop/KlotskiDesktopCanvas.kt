package com.wrbycker.os.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.wrbycker.os.core.theme.LocalAdaptiveWallpaperInk
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.core.theme.shapeForWidgetType
import com.wrbycker.os.domain.DockGesturePolicy
import com.wrbycker.os.domain.KlotskiLayoutEngine
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.ResizeEdge
import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
import com.wrbycker.os.domain.model.DesktopPage
import com.wrbycker.os.engine.AppWidgetHostBridge
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KlotskiDesktopCanvas(
    pageIndex: Int,
    page: DesktopPage,
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    appWidgetBridge: AppWidgetHostBridge,
    onOpenDesktopMenu: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenDrawer: () -> Unit,
    onActiveResizeChanged: (Boolean) -> Unit,
    onSelectEditingItem: (String?) -> Unit,
    onResizeItem: (String, ResizeEdge, Int) -> Unit,
    onMoveItem: (String, Int, Int) -> Unit,
    onCycleItemShape: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onLaunchApp: (String, String?) -> Unit,
    onOpenFolder: (String) -> Unit,
    onCycleStack: (String, Int) -> Unit,
    onEditWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleDeepFocus: () -> Unit,
    onDispatchMediaKey: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val view = LocalView.current
    val density = LocalDensity.current.density

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(state.editingItemId, state.isDesktopEditMode) {
                detectTapGestures(
                    onLongPress = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onOpenDesktopMenu()
                    },
                    onTap = {
                        if (state.editingItemId != null) onSelectEditingItem(null)
                    }
                )
            }
            .pointerInput(state.editingItemId) {
                if (state.editingItemId != null) return@pointerInput
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom < 0.84f) {
                        onOpenStudio()
                    }
                }
            }
            .pointerInput(state.editingItemId, state.isDesktopEditMode, density) {
                if (state.editingItemId != null || state.isDesktopEditMode) return@pointerInput
                var totalDx = 0f
                var totalDy = 0f
                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                    },
                    onDragCancel = {
                        totalDx = 0f
                        totalDy = 0f
                    },
                    onDragEnd = {
                        if (DockGesturePolicy.shouldOpenDrawerFromCanvas(totalDx, totalDy, density, isEditingKlotski = false)) {
                            onOpenDrawer()
                        }
                        totalDx = 0f
                        totalDy = 0f
                    },
                    onDrag = { _, dragAmount ->
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                    }
                )
            }
            .testTag("desktop_canvas_page_$pageIndex")
    ) {
        val gap = 8.dp
        val gridCols = state.config.gridCols.coerceIn(4, 5)
        val gridRows = state.config.gridRows.coerceIn(5, 7)
        val cellWidth = (maxWidth - gap * (gridCols - 1)) / gridCols
        val cellHeight = (maxHeight - gap * (gridRows - 1)) / gridRows
        val densityObj = LocalDensity.current
        val cellStepXPx = with(densityObj) { (cellWidth + gap).toPx() }.coerceAtLeast(1f)
        val cellStepYPx = with(densityObj) { (cellHeight + gap).toPx() }.coerceAtLeast(1f)
        val cellWidthPx = with(densityObj) { cellWidth.toPx() }
        val cellHeightPx = with(densityObj) { cellHeight.toPx() }

        var draggingItemId by remember(page.id) { mutableStateOf<String?>(null) }
        var dragOffsetXPx by remember(page.id) { mutableFloatStateOf(0f) }
        var dragOffsetYPx by remember(page.id) { mutableFloatStateOf(0f) }

        // Live drop target ghost outline while dragging an item across cells
        val draggedRecord = draggingItemId?.let { id -> page.items.find { it.id == id } }
        if (draggedRecord != null) {
            val safeColSpan = draggedRecord.rect.colSpan.coerceIn(1, gridCols)
            val safeRowSpan = draggedRecord.rect.rowSpan.coerceIn(1, gridRows)
            // derivedStateOf: recompose when the target cell changes, not on every touch sample
            val previewCol by remember(draggedRecord, gridCols, cellStepXPx) {
                derivedStateOf {
                    (draggedRecord.rect.col + (dragOffsetXPx / cellStepXPx).roundToInt())
                        .coerceIn(0, (gridCols - safeColSpan).coerceAtLeast(0))
                }
            }
            val previewRow by remember(draggedRecord, gridRows, cellStepYPx) {
                derivedStateOf {
                    (draggedRecord.rect.row + (dragOffsetYPx / cellStepYPx).roundToInt())
                        .coerceIn(0, (gridRows - safeRowSpan).coerceAtLeast(0))
                }
            }
            val previewRect = draggedRecord.rect.copy(col = previewCol, row = previewRow)
            val canDrop = KlotskiLayoutEngine.canPlace(
                candidate = previewRect,
                items = page.items,
                ignoreItemId = draggedRecord.id,
                gridCols = gridCols,
                gridRows = gridRows
            )
            val previewShape = if (draggedRecord.kind == DesktopItemKind.NATIVE_WIDGET ||
                draggedRecord.kind == DesktopItemKind.WIDGET_STACK ||
                draggedRecord.kind == DesktopItemKind.ANDROID_WIDGET
            ) {
                shapeForWidgetType(draggedRecord.widgetShape, palette.cardCornerRadiusDp)
            } else {
                RoundedCornerShape(22.dp)
            }
            Box(
                modifier = Modifier
                    .offset(x = (cellWidth + gap) * previewCol, y = (cellHeight + gap) * previewRow)
                    .size(
                        width = cellWidth * safeColSpan + gap * (safeColSpan - 1),
                        height = cellHeight * safeRowSpan + gap * (safeRowSpan - 1)
                    )
                    .clip(previewShape)
                    .background(
                        (if (canDrop) palette.secondaryAccent else MaterialTheme.colorScheme.error).copy(alpha = 0.16f)
                    )
                    .border(
                        width = 2.dp,
                        color = if (canDrop) palette.secondaryAccent else MaterialTheme.colorScheme.error,
                        shape = previewShape
                    )
                    .testTag("klotski_drop_preview")
            )
        }

        page.items.forEach { item ->
            val isEditing = state.editingItemId == item.id
            val isDraggingThis = draggingItemId == item.id
            val safeColSpan = item.rect.colSpan.coerceIn(1, gridCols)
            val safeRowSpan = item.rect.rowSpan.coerceIn(1, gridRows)
            val safeCol = item.rect.col.coerceIn(0, gridCols - safeColSpan)
            val safeRow = item.rect.row.coerceIn(0, gridRows - safeRowSpan)
            val itemWidth = cellWidth * safeColSpan + gap * (safeColSpan - 1)
            val itemHeight = cellHeight * safeRowSpan + gap * (safeRowSpan - 1)
            val xOffset = (cellWidth + gap) * safeCol
            val yOffset = (cellHeight + gap) * safeRow
            val isWidgetKind = item.kind == DesktopItemKind.NATIVE_WIDGET ||
                item.kind == DesktopItemKind.WIDGET_STACK ||
                item.kind == DesktopItemKind.ANDROID_WIDGET
            val widgetShape = if (isWidgetKind) {
                shapeForWidgetType(item.widgetShape, palette.cardCornerRadiusDp)
            } else {
                RoundedCornerShape(22.dp)
            }

            Box(
                modifier = Modifier
                    .zIndex(if (isDraggingThis) 10f else if (isEditing) 5f else 1f)
                    .offset(x = xOffset, y = yOffset)
                    .graphicsLayer {
                        if (isDraggingThis) {
                            translationX = dragOffsetXPx
                            translationY = dragOffsetYPx
                            scaleX = 1.03f
                            scaleY = 1.03f
                            alpha = 0.92f
                        }
                    }
                    .size(width = itemWidth, height = itemHeight)
                    .then(
                        if (state.isDesktopEditMode && !isEditing) {
                            Modifier.border(
                                1.dp,
                                palette.primaryAccent.copy(alpha = 0.45f),
                                widgetShape
                            )
                        } else Modifier
                    )
                    .pointerInput(item.id, item.rect, gridCols, gridRows, cellStepXPx, cellStepYPx) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onSelectEditingItem(item.id)
                                draggingItemId = item.id
                                dragOffsetXPx = 0f
                                dragOffsetYPx = 0f
                                onActiveResizeChanged(true)
                            },
                            onDragEnd = {
                                val deltaCols = (dragOffsetXPx / cellStepXPx).roundToInt()
                                val deltaRows = (dragOffsetYPx / cellStepYPx).roundToInt()
                                if (deltaCols != 0 || deltaRows != 0) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onMoveItem(item.id, item.rect.col + deltaCols, item.rect.row + deltaRows)
                                }
                                draggingItemId = null
                                dragOffsetXPx = 0f
                                dragOffsetYPx = 0f
                                onActiveResizeChanged(false)
                            },
                            onDragCancel = {
                                draggingItemId = null
                                dragOffsetXPx = 0f
                                dragOffsetYPx = 0f
                                onActiveResizeChanged(false)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetXPx += dragAmount.x
                                dragOffsetYPx += dragAmount.y
                            }
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            if (state.isDesktopEditMode) {
                                onSelectEditingItem(if (isEditing) null else item.id)
                                return@combinedClickable
                            }
                            if (isEditing) return@combinedClickable
                            when (item.kind) {
                                DesktopItemKind.APP -> {
                                    item.packageName?.let { onLaunchApp(it, item.activityName) }
                                }
                                DesktopItemKind.FOLDER -> onOpenFolder(item.id)
                                else -> Unit
                            }
                        },
                        onLongClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onSelectEditingItem(if (isEditing) null else item.id)
                        }
                    )
                    .testTag("klotski_item_${item.id}")
            ) {
                DesktopItemContent(
                    item = item,
                    itemWidth = itemWidth,
                    itemHeight = itemHeight,
                    widgetShape = widgetShape,
                    state = state,
                    iconPipeline = iconPipeline,
                    appWidgetBridge = appWidgetBridge,
                    onOpenStudio = onOpenStudio,
                    onOpenWidgets = onOpenWidgets,
                    onCycleStack = { step -> onCycleStack(item.id, step) },
                    onEditWeather = onEditWeather,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onToggleDeepFocus = onToggleDeepFocus,
                    onDispatchMediaKey = onDispatchMediaKey,
                    onToggleTorch = onToggleTorch,
                    onAddNote = onAddNote,
                    onToggleNote = onToggleNote,
                    onDeleteNote = onDeleteNote
                )

                if (isEditing) {
                    KlotskiResizeOverlay(
                        item = item,
                        overlayShape = widgetShape,
                        showShapeToggle = isWidgetKind,
                        cellWidthPx = cellWidthPx,
                        cellHeightPx = cellHeightPx,
                        onActiveResizeChanged = onActiveResizeChanged,
                        onDragBodyStart = {
                            draggingItemId = item.id
                            dragOffsetXPx = 0f
                            dragOffsetYPx = 0f
                            onActiveResizeChanged(true)
                        },
                        onDragBodyDelta = { dx, dy ->
                            dragOffsetXPx += dx
                            dragOffsetYPx += dy
                        },
                        onDragBodyEnd = {
                            val deltaCols = (dragOffsetXPx / cellStepXPx).roundToInt()
                            val deltaRows = (dragOffsetYPx / cellStepYPx).roundToInt()
                            if (deltaCols != 0 || deltaRows != 0) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onMoveItem(item.id, item.rect.col + deltaCols, item.rect.row + deltaRows)
                            }
                            draggingItemId = null
                            dragOffsetXPx = 0f
                            dragOffsetYPx = 0f
                            onActiveResizeChanged(false)
                        },
                        onResize = { edge, delta ->
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onResizeItem(item.id, edge, delta)
                        },
                        onMove = { dCol, dRow ->
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onMoveItem(item.id, item.rect.col + dCol, item.rect.row + dRow)
                        },
                        onCycleShape = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onCycleItemShape(item.id)
                        },
                        onRemove = {
                            onActiveResizeChanged(false)
                            onRemoveItem(item.id)
                        },
                        onDone = {
                            onActiveResizeChanged(false)
                            onSelectEditingItem(null)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopItemContent(
    item: DesktopItemRecord,
    itemWidth: androidx.compose.ui.unit.Dp,
    itemHeight: androidx.compose.ui.unit.Dp,
    widgetShape: Shape,
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    appWidgetBridge: AppWidgetHostBridge,
    onOpenStudio: () -> Unit,
    onOpenWidgets: () -> Unit,
    onCycleStack: (Int) -> Unit,
    onEditWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleDeepFocus: () -> Unit,
    onDispatchMediaKey: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    val iconScale = state.config.iconStyle.iconScale.coerceIn(0.75f, 1.25f)
    when (item.kind) {
        DesktopItemKind.APP -> {
            val pkg = item.packageName.orEmpty()
            val overrideLabel = state.config.iconStyle.overrides[pkg]?.customLabel
            val displayLabel = overrideLabel ?: item.label
            val isExpanded = item.rect.colSpan > 1 || item.rect.rowSpan > 1
            val showLabels = state.config.iconStyle.showLabels
            if (isExpanded) {
                WrbyckerCardContainer(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (showLabels) Arrangement.spacedBy(10.dp) else Arrangement.Center
                    ) {
                        val baseSize = if (item.rect.rowSpan >= 2) 56.dp else 44.dp
                        WrbyckerAppIcon(
                            packageName = pkg,
                            fallbackLabel = displayLabel,
                            iconPipeline = iconPipeline,
                            iconStyle = state.config.iconStyle,
                            size = (baseSize * iconScale).coerceIn(36.dp, 68.dp),
                            badgeCount = state.badgeCounts[pkg] ?: 0
                        )
                        if (showLabels) {
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.onSurface,
                                maxLines = 2
                            )
                        }
                    }
                }
            } else {
                val maxIconSpace = minOf(
                    itemWidth - 6.dp,
                    itemHeight - (if (showLabels) 20.dp else 6.dp)
                ).coerceAtLeast(32.dp)
                val targetIconSize = (48.dp * iconScale).coerceIn(32.dp, maxIconSpace)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    WrbyckerAppIcon(
                        packageName = pkg,
                        fallbackLabel = displayLabel,
                        iconPipeline = iconPipeline,
                        iconStyle = state.config.iconStyle,
                        size = targetIconSize,
                        badgeCount = state.badgeCounts[pkg] ?: 0
                    )
                    if (showLabels) {
                        // The canvas covers roughly the top 75% of the screen; the analyzer's top band is 28%
                        val screenFraction = (item.rect.row + 0.5f) / state.config.gridRows.coerceAtLeast(1) * 0.75f
                        val labelInk = if (screenFraction < 0.28f) adaptiveInk.headerInk else adaptiveInk.clockInk
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = labelInk,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        DesktopItemKind.FOLDER -> {
            val previewPkgs = item.folderPackages.take(4)
            val showLabels = state.config.iconStyle.showLabels
            WrbyckerCardContainer(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (previewPkgs.isEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = item.label.ifBlank { "Carpeta" },
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        val miniSize = if (item.rect.colSpan > 1 || item.rect.rowSpan > 1) 24.dp else 18.dp
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            previewPkgs.chunked(2).forEach { rowPkgs ->
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    rowPkgs.forEach { pkg ->
                                        val app = state.installedApps.find { it.packageName == pkg }
                                        WrbyckerAppIcon(
                                            packageName = pkg,
                                            fallbackLabel = app?.label ?: pkg,
                                            iconPipeline = iconPipeline,
                                            iconStyle = state.config.iconStyle,
                                            size = miniSize
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (showLabels) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label.ifBlank { "Carpeta" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        DesktopItemKind.NATIVE_WIDGET -> {
            val type = item.widgetType ?: return
            NativeWidgetRenderer(
                widgetType = type,
                state = state,
                onEditWeather = onEditWeather,
                onRequestCalendarPermission = onRequestCalendarPermission,
                onToggleDeepFocus = onToggleDeepFocus,
                onDispatchMediaKey = onDispatchMediaKey,
                onToggleTorch = onToggleTorch,
                onOpenWidgets = onOpenWidgets,
                onOpenStudio = onOpenStudio,
                onAddNote = onAddNote,
                onToggleNote = onToggleNote,
                onDeleteNote = onDeleteNote,
                widgetShape = widgetShape,
                modifier = Modifier.fillMaxSize()
            )
        }

        DesktopItemKind.WIDGET_STACK -> {
            WidgetStackRenderer(
                widgets = item.stackWidgets,
                activeIndex = item.stackActiveIndex,
                state = state,
                editingActive = state.editingItemId != null,
                onCycleStack = onCycleStack,
                onEditWeather = onEditWeather,
                onRequestCalendarPermission = onRequestCalendarPermission,
                onToggleDeepFocus = onToggleDeepFocus,
                onDispatchMediaKey = onDispatchMediaKey,
                onToggleTorch = onToggleTorch,
                onOpenWidgets = onOpenWidgets,
                onOpenStudio = onOpenStudio,
                onAddNote = onAddNote,
                onToggleNote = onToggleNote,
                onDeleteNote = onDeleteNote,
                widgetShape = widgetShape,
                modifier = Modifier.fillMaxSize()
            )
        }

        DesktopItemKind.ANDROID_WIDGET -> {
            AndroidAppWidgetHostCell(
                appWidgetId = item.androidWidgetId,
                bridge = appWidgetBridge,
                fallbackLabel = item.androidWidgetLabel ?: item.label,
                widgetShape = widgetShape,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun KlotskiResizeOverlay(
    item: DesktopItemRecord,
    overlayShape: Shape,
    showShapeToggle: Boolean,
    cellWidthPx: Float,
    cellHeightPx: Float,
    onActiveResizeChanged: (Boolean) -> Unit,
    onDragBodyStart: () -> Unit,
    onDragBodyDelta: (Float, Float) -> Unit,
    onDragBodyEnd: () -> Unit,
    onResize: (ResizeEdge, Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onCycleShape: () -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val safeW = cellWidthPx.coerceAtLeast(48f)
    val safeH = cellHeightPx.coerceAtLeast(48f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(2.dp, palette.secondaryAccent, overlayShape)
            .background(palette.background.copy(alpha = 0.22f), overlayShape)
            .pointerInput(item.id) {
                detectDragGestures(
                    onDragStart = { onDragBodyStart() },
                    onDragEnd = { onDragBodyEnd() },
                    onDragCancel = { onDragBodyEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragBodyDelta(dragAmount.x, dragAmount.y)
                    }
                )
            }
            .testTag("klotski_resize_overlay_${item.id}")
    ) {
        // Live compact size pill (e.g. "2X2") + quick shape toggle for widgets
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.primaryAccent)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("klotski_size_badge")
            ) {
                Text(
                    text = item.rect.sizeTag,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onAccent
                )
            }
            if (showShapeToggle) {
                IconButton(
                    onClick = onCycleShape,
                    modifier = Modifier.testTag("klotski_cycle_shape_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(palette.cardSurface.copy(alpha = 0.94f))
                            .border(1.dp, palette.secondaryAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = "Cambiar forma: ${item.widgetShape.label}",
                            tint = palette.secondaryAccentIcon,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Remove & Done buttons
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
        ) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("klotski_remove_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar elemento",
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            IconButton(
                onClick = onDone,
                modifier = Modifier.testTag("klotski_done_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.secondaryAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Finalizar edición",
                        tint = palette.background,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Quick cell move controls in center
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(50))
                .background(palette.cardSurface.copy(alpha = 0.92f))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onMove(-1, 0) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mover izquierda", tint = palette.onSurface, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onMove(0, -1) }) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Mover arriba", tint = palette.onSurface, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onMove(0, 1) }) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Mover abajo", tint = palette.onSurface, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onMove(1, 0) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mover derecha", tint = palette.onSurface, modifier = Modifier.size(18.dp))
            }
        }

        // 4 Resize Handles (Top, Bottom, Left, Right)
        ResizeHandlePill(
            edge = ResizeEdge.LEFT,
            stepPx = safeW,
            onDraggingChanged = onActiveResizeChanged,
            onStep = { delta -> onResize(ResizeEdge.LEFT, delta) },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(-8, 0) }
        )
        ResizeHandlePill(
            edge = ResizeEdge.RIGHT,
            stepPx = safeW,
            onDraggingChanged = onActiveResizeChanged,
            onStep = { delta -> onResize(ResizeEdge.RIGHT, delta) },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset { IntOffset(8, 0) }
        )
        ResizeHandlePill(
            edge = ResizeEdge.TOP,
            stepPx = safeH,
            onDraggingChanged = onActiveResizeChanged,
            onStep = { delta -> onResize(ResizeEdge.TOP, delta) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, -8) }
        )
        ResizeHandlePill(
            edge = ResizeEdge.BOTTOM,
            stepPx = safeH,
            onDraggingChanged = onActiveResizeChanged,
            onStep = { delta -> onResize(ResizeEdge.BOTTOM, delta) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, 8) }
        )
    }
}

@Composable
private fun ResizeHandlePill(
    edge: ResizeEdge,
    stepPx: Float,
    onDraggingChanged: (Boolean) -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    var accum by remember(edge) { mutableFloatStateOf(0f) }
    val horizontal = edge == ResizeEdge.LEFT || edge == ResizeEdge.RIGHT

    Box(
        modifier = modifier
            .size(48.dp)
            .pointerInput(edge, stepPx) {
                detectDragGestures(
                    onDragStart = {
                        accum = 0f
                        onDraggingChanged(true)
                    },
                    onDragEnd = {
                        accum = 0f
                        onDraggingChanged(false)
                    },
                    onDragCancel = {
                        accum = 0f
                        onDraggingChanged(false)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accum += if (horizontal) dragAmount.x else dragAmount.y
                        val threshold = stepPx * 0.65f
                        if (accum >= threshold) {
                            val steps = (accum / threshold).roundToInt().coerceAtLeast(1)
                            accum = 0f
                            onStep(steps)
                        } else if (accum <= -threshold) {
                            val steps = (accum / threshold).roundToInt().coerceAtMost(-1)
                            accum = 0f
                            onStep(steps)
                        }
                    }
                )
            }
            .testTag("resize_handle_${edge.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = if (horizontal) 10.dp else 28.dp, height = if (horizontal) 28.dp else 10.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.secondaryAccent)
                .border(1.5.dp, palette.background, RoundedCornerShape(50))
        )
    }
}
