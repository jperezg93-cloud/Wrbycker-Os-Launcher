package com.wrbycker.os.ui.desktop

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.wrbycker.os.core.theme.JetBrainsMonoFontFamily
import com.wrbycker.os.core.theme.LocalAdaptiveWallpaperInk
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.SilkscreenDotFontFamily
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.core.theme.inkOverCard
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.engine.AppWidgetHostBridge
import com.wrbycker.os.ui.components.rememberWallClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NativeWidgetRenderer(
    widgetType: NativeWidgetType,
    state: LauncherUiState,
    onEditWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleDeepFocus: () -> Unit,
    onDispatchMediaKey: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenStudio: () -> Unit,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    when (widgetType) {
        NativeWidgetType.AT_A_GLANCE -> AtAGlanceWidget(
            state = state,
            onEditWeather = onEditWeather,
            onRequestCalendarPermission = onRequestCalendarPermission,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.NEURAL_CORE -> NeuralCoreWidget(
            deepFocusActive = state.config.deepFocusActive,
            onToggleDeepFocus = onToggleDeepFocus,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.MUSIC_EXPRESSIVE -> MusicExpressiveWidget(
            state = state,
            onDispatchMediaKey = onDispatchMediaKey,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.CLOCK_MATRIX -> ClockMatrixWidget(
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.WEATHER_CARD -> WeatherCardWidget(
            state = state,
            onEditWeather = onEditWeather,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.TELEMETRY_HUD -> TelemetryHudWidget(
            state = state,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.CHECKLIST_NOTES -> ChecklistNotesWidget(
            state = state,
            onAddNote = onAddNote,
            onToggleNote = onToggleNote,
            onDeleteNote = onDeleteNote,
            widgetShape = widgetShape,
            modifier = modifier
        )

        NativeWidgetType.QUICK_CONTROLS -> QuickControlsWidget(
            isTorchOn = state.isTorchOn,
            onToggleTorch = onToggleTorch,
            onOpenWidgets = onOpenWidgets,
            onOpenStudio = onOpenStudio,
            widgetShape = widgetShape,
            modifier = modifier
        )
    }
}

@Composable
fun WidgetStackRenderer(
    widgets: List<NativeWidgetType>,
    activeIndex: Int,
    state: LauncherUiState,
    editingActive: Boolean = false,
    onCycleStack: (Int) -> Unit,
    onEditWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleDeepFocus: () -> Unit,
    onDispatchMediaKey: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenStudio: () -> Unit,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val safeList = widgets.ifEmpty { listOf(NativeWidgetType.MUSIC_EXPRESSIVE) }
    val safeIdx = activeIndex.coerceIn(0, safeList.lastIndex)
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(safeList, safeIdx, editingActive) {
                if (editingActive) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccum < -45f) onCycleStack(1)
                        else if (dragAccum > 45f) onCycleStack(-1)
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount }
                )
            }
    ) {
        NativeWidgetRenderer(
            widgetType = safeList[safeIdx],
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

        if (safeList.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.background.copy(alpha = 0.55f))
                    .clickable { onCycleStack(1) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeList.indices.forEach { idx ->
                    Box(
                        modifier = Modifier
                            .size(if (idx == safeIdx) 6.dp else 4.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx == safeIdx) palette.primaryAccent
                                else palette.onSurfaceMuted.copy(alpha = 0.5f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun AtAGlanceWidget(
    state: LauncherUiState,
    onEditWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    val primaryInk = inkOverCard(palette, adaptiveInk.isLightBackdrop)
    val nowMs by rememberWallClock(periodMs = 60_000L)
    val dateFormat = remember { SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("es-MX")) }
    val dateLabel = dateFormat.format(Date(nowMs)).replaceFirstChar { it.uppercase() }
    val weather = state.config.manualWeather

    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_at_a_glance")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryAccent.copy(alpha = 0.14f))
                            .clickable(onClick = onEditWeather)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = "Editar clima",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${weather.tempCelsius}°C",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryInk
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (state.telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                            contentDescription = "Batería",
                            tint = palette.secondaryAccentIcon,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${state.telemetry.batteryPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryInk
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.hasCalendarPermission, onClick = onRequestCalendarPermission),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = "Calendario",
                    tint = palette.secondaryAccentIcon,
                    modifier = Modifier.size(14.dp)
                )
                val eventText = when {
                    state.nextCalendarEvent != null -> "${state.nextCalendarEvent.formattedTime} · ${state.nextCalendarEvent.title}"
                    state.hasCalendarPermission -> "${weather.city} · ${weather.condition}"
                    else -> "Toca para mostrar tu próximo evento"
                }
                Text(
                    text = eventText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = primaryInk.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NeuralCoreWidget(
    deepFocusActive: Boolean,
    onToggleDeepFocus: () -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    WrbyckerCardContainer(
        shape = widgetShape,
        accentBorder = deepFocusActive,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_neural_core")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxHeight < 148.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = if (isCompact) 10.dp else 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (deepFocusActive) palette.secondaryAccent else palette.primaryAccent)
                        )
                        Text(
                            text = "NEURAL CORE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (deepFocusActive) "ON" else "120HZ",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (deepFocusActive) palette.secondaryAccentText else palette.onSurfaceMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.background.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (deepFocusActive) "Enfoque Activo" else "Control Humano",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCompact) {
                        Text(
                            text = if (deepFocusActive) "Interfaz limpia para trabajo profundo." else "Claridad y utilidad sin ruido.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onToggleDeepFocus,
                    shape = RoundedCornerShape(16.dp),
                    color = if (deepFocusActive) palette.secondaryAccent else palette.primaryAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("deep_focus_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Deep Focus",
                            tint = if (deepFocusActive) palette.background else palette.onAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (deepFocusActive) "SALIR FOCUS" else "DEEP FOCUS",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (deepFocusActive) palette.background else palette.onAccent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicExpressiveWidget(
    state: LauncherUiState,
    onDispatchMediaKey: (Int) -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val media = state.activeMedia
    val isPlaying = media.isPlaying || state.isMusicActive
    val titleText = media.title.ifBlank { "Música Expressive" }
    val subtitleText = when {
        media.artist.isNotBlank() -> media.artist
        isPlaying -> "Reproduciendo audio"
        else -> "Sin reproducción activa"
    }

    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_music_expressive")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val artBmp = remember(media.albumArt) { media.albumArt?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artBmp != null) {
                            Image(
                                bitmap = artBmp,
                                contentDescription = titleText,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Audio",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                        modifier = Modifier.testTag("media_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Anterior",
                            tint = palette.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                        modifier = Modifier.testTag("media_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Reproducir o pausar",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                        modifier = Modifier.testTag("media_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Siguiente",
                            tint = palette.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (media.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { media.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = palette.secondaryAccent,
                    trackColor = palette.onSurfaceMuted.copy(alpha = 0.22f)
                )
            }
        }
    }
}

@Composable
private fun ClockMatrixWidget(
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    val clockPrimaryInk = inkOverCard(palette, adaptiveInk.isLightBackdrop)
    val clockMutedInk = palette.onSurfaceMuted
    val nowMs by rememberWallClock(periodMs = 1_000L)
    val hourMinFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val secondsFormat = remember { SimpleDateFormat("ss", Locale.getDefault()) }
    val dayFormat = remember { SimpleDateFormat("dd · MM", Locale.getDefault()) }
    val date = Date(nowMs)
    val hourMin = hourMinFormat.format(date)
    val secs = secondsFormat.format(date)
    val dayStr = dayFormat.format(date)

    WrbyckerCardContainer(
        shape = widgetShape ?: RoundedCornerShape(28.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_clock_matrix")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxHeight < 130.dp || maxWidth < 120.dp
            val timeFontSize = when {
                maxHeight >= 156.dp && maxWidth >= 136.dp -> 32.sp
                maxHeight >= 118.dp -> 26.sp
                else -> 21.sp
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "wrbycker · clock",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = clockPrimaryInk.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = hourMin,
                    fontFamily = SilkscreenDotFontFamily,
                    fontSize = timeFontSize,
                    color = clockPrimaryInk,
                    maxLines = 1
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dayStr,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = clockMutedInk
                    )
                    Text(
                        text = ":${secs}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) palette.secondaryAccentText else palette.primaryAccentText
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistNotesWidget(
    state: LauncherUiState,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    var draft by remember { mutableStateOf("") }

    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_checklist_notes")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "NOTAS TACHABLES",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.background.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                        cursorBrush = SolidColor(palette.primaryAccent),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Nueva tarea...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceMuted
                                )
                            }
                            inner()
                        }
                    )
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onAddNote(draft)
                                draft = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Añadir nota",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(state.config.quickNotes, key = { it.id }) { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleNote(note.id) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (note.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Marcar nota",
                            tint = if (note.done) palette.secondaryAccentIcon else palette.onSurfaceMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (note.done) palette.onSurfaceMuted else palette.onSurface,
                            textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar nota",
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val QuickControlLabels = listOf("Linterna", "Widgets", "Studio")

@Composable
private fun QuickControlsWidget(
    isTorchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenStudio: () -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_quick_controls")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            // Labels show only when the longest one fits whole in the current font and font scale
            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val rowLabelStyle = MaterialTheme.typography.labelMedium
            val columnLabelStyle = MaterialTheme.typography.labelSmall
            fun longestLabel(style: TextStyle): Dp = with(density) {
                QuickControlLabels.maxOf { textMeasurer.measure(it, style, maxLines = 1).size.width }.toDp()
            }
            val rowLabelWidth = remember(rowLabelStyle, density) { longestLabel(rowLabelStyle) }
            val columnLabelWidth = remember(columnLabelStyle, density) { longestLabel(columnLabelStyle) }
            val hasLabelHeight = maxHeight >= 66.dp
            val isWide = hasLabelHeight && (maxWidth - 24.dp) / 3 >= 40.dp + 8.dp + 20.dp + rowLabelWidth
            val rowGap = if (isWide) 12.dp else 6.dp
            val tileWidth = (maxWidth - rowGap * 2) / 3
            val showLabels = isWide || (hasLabelHeight && tileWidth >= columnLabelWidth + 8.dp)
            // Keeps the badge round: a narrow tile used to squash it into an oval
            val badgeSize = if (isWide) 40.dp else (tileWidth - 4.dp).coerceIn(24.dp, if (showLabels) 36.dp else 44.dp)
            val iconSize = if (isWide || !showLabels) 20.dp else 18.dp

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(rowGap, Alignment.CenterHorizontally)
            ) {
                QuickControlTile(
                    icon = if (isTorchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    label = QuickControlLabels[0],
                    contentDescription = "Linterna",
                    iconTint = if (isTorchOn) palette.onAccent else palette.onSurface,
                    badgeColor = if (isTorchOn) palette.primaryAccent else palette.background.copy(alpha = 0.55f),
                    badgeSize = badgeSize,
                    iconSize = iconSize,
                    showLabel = showLabels,
                    isWide = isWide,
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("torch_toggle_button")
                )

                QuickControlTile(
                    icon = Icons.Default.Widgets,
                    label = QuickControlLabels[1],
                    contentDescription = "Añadir widgets",
                    iconTint = palette.onSurface,
                    badgeColor = palette.background.copy(alpha = 0.55f),
                    badgeSize = badgeSize,
                    iconSize = iconSize,
                    showLabel = showLabels,
                    isWide = isWide,
                    onClick = onOpenWidgets,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_widgets_quick_button")
                )

                QuickControlTile(
                    icon = Icons.Default.Tune,
                    label = QuickControlLabels[2],
                    contentDescription = "wrbycker studio",
                    iconTint = palette.secondaryAccentIcon,
                    badgeColor = palette.background.copy(alpha = 0.55f),
                    badgeSize = badgeSize,
                    iconSize = iconSize,
                    showLabel = showLabels,
                    isWide = isWide,
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_studio_quick_button")
                )
            }
        }
    }
}

@Composable
private fun QuickControlTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    iconTint: androidx.compose.ui.graphics.Color,
    badgeColor: androidx.compose.ui.graphics.Color,
    badgeSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    showLabel: Boolean,
    isWide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = palette.onSurface.copy(alpha = 0.06f),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        if (isWide && showLabel) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = iconTint,
                        modifier = Modifier.size(iconSize)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = iconTint,
                        modifier = Modifier.size(iconSize)
                    )
                }
                if (showLabel) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherCardWidget(
    state: LauncherUiState,
    onEditWeather: () -> Unit,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val weather = state.config.manualWeather
    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onEditWeather)
            .testTag("widget_weather_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CLIMA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurfaceMuted
                )
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = "Clima actual",
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "${weather.tempCelsius}°C",
                    fontFamily = SilkscreenDotFontFamily,
                    fontSize = 26.sp,
                    color = palette.onSurface,
                    maxLines = 1
                )
                Text(
                    text = weather.condition,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryAccentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = weather.city,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelemetryHudWidget(
    state: LauncherUiState,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val t = state.telemetry
    val ramProgress = if (t.totalRamMb > 0L) {
        (t.usedRamMb.toFloat() / t.totalRamMb.toFloat()).coerceIn(0f, 1f)
    } else 0f

    WrbyckerCardContainer(
        shape = widgetShape,
        modifier = modifier
            .fillMaxSize()
            .testTag("widget_telemetry_hud")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TELEMETRÍA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurfaceMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (t.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Batería",
                        tint = palette.secondaryAccentIcon,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${t.batteryPercent}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = "Memoria RAM",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceMuted
                        )
                    }
                    Text(
                        text = "${t.usedRamMb}/${t.totalRamMb} MB",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LinearProgressIndicator(
                    progress = { ramProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = palette.primaryAccent,
                    trackColor = palette.onSurfaceMuted.copy(alpha = 0.2f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeviceThermostat,
                        contentDescription = "Temperatura",
                        tint = palette.secondaryAccentIcon,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", t.batteryTempCelsius)}°C",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = "Almacenamiento libre",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", t.freeStorageGb)} GB",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AndroidAppWidgetHostCell(
    appWidgetId: Int,
    bridge: AppWidgetHostBridge,
    fallbackLabel: String,
    widgetShape: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val hostView = remember(appWidgetId) { bridge.createHostView(appWidgetId) }
    WrbyckerCardContainer(shape = widgetShape, modifier = modifier.fillMaxSize()) {
        if (hostView != null) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val widthDp = maxWidth.value.toInt().coerceAtLeast(48)
                val heightDp = maxHeight.value.toInt().coerceAtLeast(48)
                LaunchedEffect(hostView, widthDp, heightDp) {
                    bridge.updateWidgetSize(hostView, widthDp, heightDp)
                }
                AndroidView(
                    factory = { hostView },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = fallbackLabel.ifBlank { "Widget Android" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
            }
        }
    }
}

@Composable
fun WrbyckerContextualPill(
    state: LauncherUiState,
    onToggleDeepFocus: () -> Unit,
    onToggleTorch: () -> Unit,
    onMediaPlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    val useAdaptivePill = !palette.solidCardOpacityEnforced
    val pillBg = if (useAdaptivePill) adaptiveInk.dockScrimColor else palette.cardSurface.copy(alpha = 0.96f)
    val pillFg = if (useAdaptivePill) adaptiveInk.dockInk else palette.onSurface
    val activeLabel: String? = when {
        state.config.deepFocusActive -> "DEEP FOCUS ACTIVO"
        state.isTorchOn -> "LINTERNA ENCENDIDA"
        state.activeMedia.isPlaying && state.activeMedia.title.isNotBlank() -> "▶ ${state.activeMedia.title}"
        state.isMusicActive -> "AUDIO ACTIVO"
        state.nextCalendarEvent != null -> "${state.nextCalendarEvent.formattedTime} · ${state.nextCalendarEvent.title}"
        else -> null
    }

    AnimatedVisibility(
        visible = activeLabel != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val label = activeLabel ?: return@AnimatedVisibility
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(pillBg)
                .border(1.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable {
                    when {
                        state.config.deepFocusActive -> onToggleDeepFocus()
                        state.isTorchOn -> onToggleTorch()
                        state.isMusicActive -> onMediaPlayPause()
                    }
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("wrbycker_contextual_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryAccent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = pillFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
