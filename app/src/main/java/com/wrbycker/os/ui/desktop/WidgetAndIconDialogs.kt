package com.wrbycker.os.ui.desktop

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.domain.model.IconOverride
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.WeatherSnapshot

@Composable
fun WidgetPickerDialog(
    androidProviders: List<AppWidgetProviderInfo>,
    onAddNativeWidget: (NativeWidgetType) -> Unit,
    onSelectAndroidProvider: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir widget al lienzo") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("wrbycker", "Apps Android").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.cardSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_tab_$idx")
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onAccent else palette.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedTab == 0) {
                        items(NativeWidgetType.entries) { widget ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.cardSurface)
                                    .border(1.dp, palette.borderColor, RoundedCornerShape(16.dp))
                                    .clickable { onAddNativeWidget(widget) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(widget.label, color = palette.onSurface)
                                    Text(
                                        text = "Base ${widget.defaultCols}X${widget.defaultRows} (redimensionable Klotski)",
                                        color = palette.onSurfaceMuted
                                    )
                                }
                            }
                        }
                    } else {
                        if (androidProviders.isEmpty()) {
                            item {
                                Text(
                                    text = "No se detectaron widgets externos instalados en este dispositivo.",
                                    color = palette.onSurfaceMuted
                                )
                            }
                        } else {
                            items(androidProviders, key = { it.provider.flattenToShortString() }) { provider ->
                                val label = remember(provider) {
                                    provider.loadLabel(context.packageManager) ?: provider.provider.shortClassName
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.cardSurface)
                                        .border(1.dp, palette.borderColor, RoundedCornerShape(16.dp))
                                        .clickable { onSelectAndroidProvider(provider) }
                                        .padding(14.dp)
                                ) {
                                    Column {
                                        Text(label, color = palette.onSurface)
                                        Text(provider.provider.packageName, color = palette.onSurfaceMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun IconCustomizationDialog(
    packageName: String,
    defaultLabel: String,
    currentOverride: IconOverride?,
    onPickCustomPhoto: () -> Unit,
    onSave: (IconOverride) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    var label by remember(packageName) { mutableStateOf(currentOverride?.customLabel ?: defaultLabel) }
    var shape by remember(packageName) { mutableStateOf(currentOverride?.shape) }
    var scale by remember(packageName) { mutableFloatStateOf(currentOverride?.innerScale ?: 1f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editor individual de ícono") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    label = { Text("Nombre personalizado") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Forma del ícono", color = palette.onSurfaceMuted)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(IconShapeType.entries) { option ->
                        val active = shape == option
                        Surface(
                            onClick = { shape = option },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.cardSurface
                        ) {
                            Text(
                                text = option.label,
                                color = if (active) palette.onAccent else palette.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Text("Escala interna: ${(scale * 100).toInt()}%", color = palette.onSurfaceMuted)
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.65f..1.25f
                )

                OutlinedButton(
                    onClick = onPickCustomPhoto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (currentOverride?.customPhotoUri.isNullOrBlank()) "Elegir foto propia"
                        else "Cambiar foto propia"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        IconOverride(
                            packageName = packageName,
                            customLabel = label.trim().takeIf { it.isNotBlank() && it != defaultLabel },
                            shape = shape,
                            innerScale = scale,
                            customPhotoUri = currentOverride?.customPhotoUri
                        )
                    )
                }
            ) { Text("Aplicar") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("Restablecer") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}

@Composable
fun WeatherEditorDialog(
    current: WeatherSnapshot,
    onSave: (WeatherSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    var city by remember { mutableStateOf(current.city) }
    var temp by remember { mutableStateOf(current.tempCelsius.toString()) }
    var condition by remember { mutableStateOf(current.condition) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clima en At a Glance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ciudad") }, singleLine = true)
                OutlinedTextField(value = temp, onValueChange = { temp = it }, label = { Text("Temperatura °C") }, singleLine = true)
                OutlinedTextField(value = condition, onValueChange = { condition = it }, label = { Text("Condición") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        WeatherSnapshot(
                            city = city.trim().ifBlank { current.city },
                            tempCelsius = temp.trim().toIntOrNull() ?: current.tempCelsius,
                            condition = condition.trim().ifBlank { current.condition }
                        )
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
