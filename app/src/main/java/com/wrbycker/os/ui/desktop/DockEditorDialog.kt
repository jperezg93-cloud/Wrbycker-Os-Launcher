package com.wrbycker.os.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.domain.DockEditPolicy
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon
import com.wrbycker.os.ui.components.WrbyckerTextButton

private data class DockPickTarget(val position: Int, val forSwipeUp: Boolean)

/** Choose, replace, remove and reorder the dock apps, including the one opened by swiping up. */
@Composable
fun DockEditorDialog(
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onSetApp: (Int, String) -> Unit,
    onSetSwipeUpApp: (Int, String?) -> Unit,
    onRemoveApp: (Int) -> Unit,
    onMoveEarlier: (Int) -> Unit,
    onEditIcon: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val dock = state.config.dockConfig
    val slots = DockEditPolicy.visibleSlots(dock)
    var pickTarget by remember { mutableStateOf<DockPickTarget?>(null) }

    fun labelFor(pkg: String): String =
        state.config.iconStyle.overrides[pkg]?.customLabel
            ?: state.installedApps.find { it.packageName == pkg }?.label
            ?: pkg.substringAfterLast('.')

    pickTarget?.let { target ->
        DesktopAppPickerDialog(
            state = state,
            iconPipeline = iconPipeline,
            title = if (target.forSwipeUp) "App al deslizar arriba" else "Elegir app del dock",
            onSelectApp = { app ->
                pickTarget = null
                if (target.forSwipeUp) onSetSwipeUpApp(target.position, app.packageName)
                else onSetApp(target.position, app.packageName)
            },
            onDismiss = { pickTarget = null }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps del dock (${slots.size}/${dock.slotCount})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Toca el nombre para cambiar la app, o el ícono para editar su aspecto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .testTag("dock_editor_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(slots) { position, slot ->
                        val label = labelFor(slot.primaryPackage)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurface)
                                .border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .padding(start = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable(onClickLabel = "Editar ícono") { onEditIcon(slot.primaryPackage) }
                                        .testTag("dock_edit_icon_$position")
                                ) {
                                    WrbyckerAppIcon(
                                        packageName = slot.primaryPackage,
                                        fallbackLabel = label,
                                        iconPipeline = iconPipeline,
                                        iconStyle = state.config.iconStyle,
                                        size = 34.dp
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable(onClickLabel = "Cambiar app") {
                                            pickTarget = DockPickTarget(position, forSwipeUp = false)
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("dock_change_app_$position")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (position > 0) {
                                    IconButton(
                                        onClick = { onMoveEarlier(position) },
                                        modifier = Modifier.testTag("dock_move_app_$position")
                                    ) {
                                        Icon(
                                            Icons.Default.KeyboardArrowUp,
                                            contentDescription = "Mover $label antes",
                                            tint = palette.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveApp(position) },
                                    modifier = Modifier.testTag("dock_remove_app_$position")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Quitar $label del dock",
                                        tint = palette.onSurface
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable(onClickLabel = "Cambiar app al deslizar") {
                                            pickTarget = DockPickTarget(position, forSwipeUp = true)
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("dock_change_swipe_$position")
                                ) {
                                    Text(
                                        text = "Al deslizar arriba: " +
                                            (slot.swipeUpPackage?.takeIf { it.isNotBlank() }?.let { labelFor(it) } ?: "ninguna"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onSurfaceMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!slot.swipeUpPackage.isNullOrBlank()) {
                                    IconButton(
                                        onClick = { onSetSwipeUpApp(position, null) },
                                        modifier = Modifier.testTag("dock_clear_swipe_$position")
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Quitar app al deslizar en $label",
                                            tint = palette.onSurfaceMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (slots.size < dock.slotCount) {
                    Button(
                        onClick = { pickTarget = DockPickTarget(slots.size, forSwipeUp = false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dock_add_app_button")
                    ) {
                        Text("Añadir app")
                    }
                }
            }
        },
        confirmButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Listo") }
        }
    )
}
