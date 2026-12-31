package com.wrbycker.os.ui.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalAdaptiveWallpaperInk
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon
import com.wrbycker.os.ui.components.rememberWallClock
import java.util.Calendar

@Composable
fun WrbyckerPulsePanel(
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onWebSearch: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onRefreshRss: () -> Unit,
    onOpenHeadline: (String) -> Unit,
    onUpdateQuickNote: (String) -> Unit,
    onLaunchApp: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val adaptiveInk = LocalAdaptiveWallpaperInk.current
    var searchQuery by remember { mutableStateOf("") }
    val nowMs by rememberWallClock(periodMs = 60_000L)
    val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
    val greeting = remember(hour) {
        when {
            hour < 12 -> "Buenos días"
            hour < 19 -> "Buenas tardes"
            else -> "Buenas noches"
        }
    }
    val frequentApps = remember(state.config.frequentPackages, state.installedApps) {
        val ordered = state.config.frequentPackages.mapNotNull { pkg ->
            state.installedApps.find { it.packageName == pkg }
        }
        if (ordered.size >= 4) ordered.take(6)
        else (ordered + state.installedApps.filterNot { app -> ordered.any { it.packageName == app.packageName } }).take(6)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            )
            .navigationBarsPadding()
            .imePadding()
            .testTag("wrbycker_pulse_panel"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "pulse_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "wrbycker pulse",
                    style = MaterialTheme.typography.labelMedium,
                    color = adaptiveInk.headerMutedInk
                )
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.displayLarge,
                    color = adaptiveInk.headerInk
                )
            }
        }

        // Search + Google Discover shortcut
        item(key = "pulse_search_discover") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(palette.cardSurface)
                        .border(1.dp, palette.borderColor, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar en Pulse",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                        cursorBrush = SolidColor(palette.primaryAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (searchQuery.isNotBlank()) {
                                    val q = searchQuery.trim()
                                    searchQuery = ""
                                    onWebSearch(q)
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Buscar en la web...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceMuted
                                )
                            }
                            inner()
                        }
                    )
                }

                WrbyckerCardContainer(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clickable(onClick = onOpenDiscover)
                        .testTag("pulse_discover_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = "Abrir Google Discover",
                            tint = palette.secondaryAccentIcon,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Discover",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface
                        )
                    }
                }
            }
        }

        // Real Hardware Telemetry
        item(key = "pulse_telemetry") {
            val t = state.telemetry
            WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "TELEMETRÍA REAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryChip(
                            icon = Icons.Default.BatteryStd,
                            label = "Batería",
                            value = "${t.batteryPercent}%",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            icon = Icons.Default.Thermostat,
                            label = "Temp",
                            value = "${String.format("%.1f", t.batteryTempCelsius)}°C",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val ramText = if (t.totalRamMb > 0) "${t.usedRamMb}/${t.totalRamMb} MB" else "—"
                        val diskText = if (t.totalStorageGb > 0f) "${String.format("%.1f", t.freeStorageGb)} GB libres" else "—"
                        TelemetryChip(
                            icon = Icons.Default.Memory,
                            label = "RAM",
                            value = ramText,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            icon = Icons.Default.Storage,
                            label = "Disco",
                            value = diskText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Spanish Native RSS Headlines (Zero WebView)
        item(key = "pulse_rss") {
            WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TITULARES EN ESPAÑOL",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceMuted
                        )
                        if (state.isRefreshingRss) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.primaryAccent
                            )
                        } else {
                            IconButton(
                                onClick = onRefreshRss,
                                modifier = Modifier.testTag("pulse_rss_refresh")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Actualizar titulares",
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (state.rssHeadlines.isEmpty()) {
                        Text(
                            text = "Sin titulares en caché todavía. Toca actualizar con conexión para cargar noticias ligeras por RSS.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceMuted
                        )
                    } else {
                        state.rssHeadlines.forEach { headline ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.background.copy(alpha = 0.4f))
                                    .clickable { onOpenHeadline(headline.link) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = headline.source.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryAccentText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = headline.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Abrir noticia",
                                    tint = palette.onSurfaceMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Note + Compact Frequent Apps paired block
        item(key = "pulse_quick_note_and_frequent") {
            WrbyckerCardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pulse_note_frequent_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "NOTA RÁPIDA",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceMuted
                        )
                        BasicTextField(
                            value = state.config.pulseQuickNote,
                            onValueChange = onUpdateQuickNote,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onSurface),
                            cursorBrush = SolidColor(palette.primaryAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.background.copy(alpha = 0.42f))
                                .padding(12.dp)
                                .testTag("pulse_quick_note_input"),
                            decorationBox = { inner ->
                                if (state.config.pulseQuickNote.isEmpty()) {
                                    Text(
                                        text = "Captura una idea rápida aquí...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSurfaceMuted
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    if (frequentApps.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("pulse_frequent_apps_compact")
                        ) {
                            Text(
                                text = "APPS FRECUENTES",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceMuted
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                items(frequentApps, key = { it.packageName }) { app ->
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 52.dp, max = 64.dp)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.background.copy(alpha = 0.35f))
                                            .clickable { onLaunchApp(app.packageName, app.activityName) }
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        WrbyckerAppIcon(
                                            packageName = app.packageName,
                                            fallbackLabel = app.label,
                                            iconPipeline = iconPipeline,
                                            iconStyle = state.config.iconStyle,
                                            size = (40.dp * state.config.iconStyle.iconScale).coerceIn(34.dp, 48.dp),
                                            badgeCount = state.badgeCounts[app.packageName] ?: 0
                                        )
                                        if (state.config.iconStyle.showLabels) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.background.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.secondaryAccentIcon,
            modifier = Modifier.size(18.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onSurface,
                maxLines = 1
            )
        }
    }
}
