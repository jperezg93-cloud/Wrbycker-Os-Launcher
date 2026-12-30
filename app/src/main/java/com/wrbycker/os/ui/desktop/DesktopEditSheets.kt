package com.wrbycker.os.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToPhotos
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.domain.FolderEditorRequest
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
import com.wrbycker.os.domain.model.InstalledAppInfo
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.WidgetShapeType
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon
import com.wrbycker.os.ui.components.WrbyckerTextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopActionsBottomSheet(
    pageIndex: Int,
    pageCount: Int,
    isEditMode: Boolean,
    onAddApp: () -> Unit,
    onAddWidget: () -> Unit,
    onCreateFolder: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardSurface,
        contentColor = palette.onSurface,
        modifier = Modifier.testTag("desktop_actions_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Escritorio · Página ${pageIndex + 1} de $pageCount",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Personaliza bloques, widgets, carpetas y pantallas de inicio",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))

            DesktopSheetActionRow(
                icon = Icons.Default.Apps,
                title = "Añadir app",
                subtitle = "Coloca una aplicación instalada en esta página",
                tag = "desktop_sheet_add_app",
                onClick = onAddApp
            )
            DesktopSheetActionRow(
                icon = Icons.Default.Widgets,
                title = "Añadir widget",
                subtitle = "Widgets wrbycker, stacks o widgets de Android",
                tag = "desktop_sheet_add_widget",
                onClick = onAddWidget
            )
            DesktopSheetActionRow(
                icon = Icons.Default.CreateNewFolder,
                title = "Crear carpeta",
                subtitle = "Agrupa varias apps en una carpeta del escritorio",
                tag = "desktop_sheet_create_folder",
                onClick = onCreateFolder
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = palette.borderColor
            )

            DesktopSheetActionRow(
                icon = Icons.Default.AddToPhotos,
                title = "Añadir pantalla",
                subtitle = "Crea una nueva página de escritorio ($pageCount/8)",
                enabled = pageCount < 8,
                tag = "desktop_sheet_add_page",
                onClick = onAddPage
            )
            DesktopSheetActionRow(
                icon = Icons.Default.DeleteOutline,
                title = "Eliminar pantalla actual",
                subtitle = if (pageCount <= 1) "Debe quedar al menos 1 pantalla" else "Quita la página ${pageIndex + 1} actual",
                enabled = pageCount > 1,
                destructive = true,
                tag = "desktop_sheet_remove_page",
                onClick = onRemoveCurrentPage
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = palette.borderColor
            )

            DesktopSheetActionRow(
                icon = Icons.Default.GridView,
                title = if (isEditMode) "Salir de edición" else "Editar escritorio",
                subtitle = "Mover, redimensionar o apilar widgets",
                tag = "desktop_sheet_edit_mode",
                onClick = onToggleEditMode
            )
            DesktopSheetActionRow(
                icon = Icons.Default.Tune,
                title = "wrbycker studio",
                subtitle = "Temas, diseño, íconos, Pulse y respaldo JSON",
                tag = "desktop_sheet_open_studio",
                onClick = onOpenStudio
            )
        }
    }
}

@Composable
private fun DesktopSheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val tint = when {
        !enabled -> palette.onSurfaceMuted
        destructive -> MaterialTheme.colorScheme.error
        else -> palette.primaryAccent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive && enabled) MaterialTheme.colorScheme.error else palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DesktopEditToolbar(
    pageIndex: Int,
    pageCount: Int,
    selectedItem: DesktopItemRecord?,
    onMoveToPrevPage: () -> Unit,
    onMoveToNextPage: () -> Unit,
    onSelectWidgetShape: (WidgetShapeType) -> Unit,
    onManageStack: () -> Unit,
    onEditFolder: () -> Unit,
    onGroupAppIntoFolder: () -> Unit,
    onEditIcon: () -> Unit,
    onRemoveSelected: () -> Unit,
    onAddApp: () -> Unit,
    onAddWidget: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.cardSurface.copy(alpha = 0.96f),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("desktop_edit_toolbar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedItem?.let {
                            "${it.label.ifBlank { "Bloque" }} · ${it.rect.sizeTag}"
                        } ?: "Editando escritorio · Pág. ${pageIndex + 1}/$pageCount",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedItem != null) {
                            "Arrastra para mover a otra celda, redimensiona desde el borde o cambia la forma"
                        } else {
                            "Mantén pulsado para mover o toca un bloque para redimensionar y cambiar forma"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onDone,
                    shape = RoundedCornerShape(50),
                    color = palette.primaryAccent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("desktop_edit_done_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Finalizar edición",
                            tint = palette.onAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Listo",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onAccent
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                if (selectedItem != null) {
                    if (pageCount > 1) {
                        item(key = "move_prev") {
                            EditActionChip(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "Pág. ant.",
                                enabled = pageIndex > 0,
                                tag = "edit_move_prev_page",
                                onClick = onMoveToPrevPage
                            )
                        }
                        item(key = "move_next") {
                            EditActionChip(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                label = "Pág. sig.",
                                enabled = pageIndex < pageCount - 1,
                                tag = "edit_move_next_page",
                                onClick = onMoveToNextPage
                            )
                        }
                    }

                    if (selectedItem.kind == DesktopItemKind.NATIVE_WIDGET || selectedItem.kind == DesktopItemKind.WIDGET_STACK) {
                        item(key = "stack") {
                            EditActionChip(
                                icon = Icons.Default.Layers,
                                label = if (selectedItem.kind == DesktopItemKind.WIDGET_STACK) {
                                    "Stack (${selectedItem.stackWidgets.size})"
                                } else {
                                    "Apilar widget"
                                },
                                tag = "edit_manage_stack",
                                onClick = onManageStack
                            )
                        }
                    }

                    if (selectedItem.kind == DesktopItemKind.FOLDER) {
                        item(key = "edit_folder") {
                            EditActionChip(
                                icon = Icons.Default.Edit,
                                label = "Editar carpeta",
                                tag = "edit_folder_button",
                                onClick = onEditFolder
                            )
                        }
                    }

                    if (selectedItem.kind == DesktopItemKind.APP) {
                        item(key = "group_folder") {
                            EditActionChip(
                                icon = Icons.Default.CreateNewFolder,
                                label = "Crear carpeta",
                                tag = "edit_group_folder_button",
                                onClick = onGroupAppIntoFolder
                            )
                        }
                        item(key = "edit_icon") {
                            EditActionChip(
                                icon = Icons.Default.Palette,
                                label = "Ícono",
                                tag = "edit_icon_button",
                                onClick = onEditIcon
                            )
                        }
                    }

                    item(key = "remove") {
                        EditActionChip(
                            icon = Icons.Default.DeleteOutline,
                            label = "Eliminar",
                            destructive = true,
                            tag = "edit_remove_item_button",
                            onClick = onRemoveSelected
                        )
                    }
                } else {
                    item(key = "quick_add_app") {
                        EditActionChip(
                            icon = Icons.Default.Apps,
                            label = "Añadir app",
                            tag = "edit_quick_add_app",
                            onClick = onAddApp
                        )
                    }
                    item(key = "quick_add_widget") {
                        EditActionChip(
                            icon = Icons.Default.Widgets,
                            label = "Añadir widget",
                            tag = "edit_quick_add_widget",
                            onClick = onAddWidget
                        )
                    }
                }
            }

            if (selectedItem != null &&
                (selectedItem.kind == DesktopItemKind.NATIVE_WIDGET ||
                    selectedItem.kind == DesktopItemKind.WIDGET_STACK ||
                    selectedItem.kind == DesktopItemKind.ANDROID_WIDGET)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("edit_widget_shape_row")
                ) {
                    items(WidgetShapeType.entries, key = { it.name }) { shapeOption ->
                        val isSelected = selectedItem.widgetShape == shapeOption
                        Surface(
                            onClick = { onSelectWidgetShape(shapeOption) },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) palette.primaryAccent else palette.background.copy(alpha = 0.65f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) palette.primaryAccent else palette.borderColor,
                                    shape = RoundedCornerShape(50)
                                )
                                .testTag("edit_widget_shape_${shapeOption.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Forma activa",
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = shapeOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) palette.onAccent else palette.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditActionChip(
    icon: ImageVector,
    label: String,
    tag: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val fg = when {
        !enabled -> palette.onSurfaceMuted
        destructive -> MaterialTheme.colorScheme.error
        else -> palette.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (destructive && enabled) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
        } else {
            palette.background.copy(alpha = 0.65f)
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DesktopAppPickerDialog(
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onSelectApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Añadir app al escritorio"
) {
    val palette = LocalWrbyckerPalette.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(search, state.installedApps) {
        val q = search.trim()
        if (q.isBlank()) state.installedApps
        else state.installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar app") },
                    placeholder = { Text("Buscar aplicación...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("desktop_app_picker_search")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "No se encontraron aplicaciones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceMuted
                            )
                        }
                    } else {
                        items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardSurface)
                                    .clickable { onSelectApp(app) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                WrbyckerAppIcon(
                                    packageName = app.packageName,
                                    fallbackLabel = app.label,
                                    iconPipeline = iconPipeline,
                                    iconStyle = state.config.iconStyle,
                                    size = 36.dp
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun FolderEditorDialog(
    request: FolderEditorRequest,
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onSave: (String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    var folderName by remember(request) { mutableStateOf(request.initialName) }
    var selectedPackages by remember(request) { mutableStateOf(request.initialPackages.toSet()) }
    var search by remember { mutableStateOf("") }

    val filteredApps = remember(search, state.installedApps) {
        val q = search.trim()
        if (q.isBlank()) state.installedApps
        else state.installedApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (request.folderId != null) "Editar carpeta" else "Nueva carpeta")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    label = { Text("Nombre de carpeta") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_name_input")
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Filtrar apps") },
                    placeholder = { Text("Filtrar apps (${selectedPackages.size} elegidas)") },
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredApps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                        val checked = app.packageName in selectedPackages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (checked) palette.primaryAccent.copy(alpha = 0.14f)
                                    else palette.cardSurface
                                )
                                .clickable {
                                    selectedPackages = if (checked) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WrbyckerAppIcon(
                                packageName = app.packageName,
                                fallbackLabel = app.label,
                                iconPipeline = iconPipeline,
                                iconStyle = state.config.iconStyle,
                                size = 34.dp
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (checked) "Seleccionada" else "No seleccionada",
                                tint = if (checked) palette.primaryAccent else palette.onSurfaceMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(folderName, selectedPackages.toList()) },
                modifier = Modifier.testTag("folder_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun FolderOpenDialog(
    folderItem: DesktopItemRecord,
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onLaunchApp: (String, String?) -> Unit,
    onEditFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folderItem.label.ifBlank { "Carpeta" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEditFolder,
                    modifier = Modifier.testTag("folder_open_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar carpeta",
                        tint = palette.primaryAccent
                    )
                }
            }
        },
        text = {
            if (folderItem.folderPackages.isEmpty()) {
                Text(
                    text = "Carpeta vacía. Toca el ícono de lápiz para añadir aplicaciones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(folderItem.folderPackages, key = { it }) { pkg ->
                        val app = state.installedApps.find { it.packageName == pkg }
                        val label = state.config.iconStyle.overrides[pkg]?.customLabel
                            ?: app?.label
                            ?: pkg.substringAfterLast('.')
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onLaunchApp(pkg, app?.activityName) }
                                .padding(6.dp)
                        ) {
                            WrbyckerAppIcon(
                                packageName = pkg,
                                fallbackLabel = label,
                                iconPipeline = iconPipeline,
                                iconStyle = state.config.iconStyle,
                                size = (48.dp * state.config.iconStyle.iconScale).coerceIn(38.dp, 58.dp),
                                badgeCount = state.badgeCounts[pkg] ?: 0
                            )
                            if (state.config.iconStyle.showLabels) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun StackManagerDialog(
    item: DesktopItemRecord,
    onAddWidgetToStack: (NativeWidgetType) -> Unit,
    onRemoveWidgetFromStack: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val currentWidgets = when (item.kind) {
        DesktopItemKind.WIDGET_STACK -> item.stackWidgets
        DesktopItemKind.NATIVE_WIDGET -> listOfNotNull(item.widgetType)
        else -> emptyList()
    }
    val availableToAdd = NativeWidgetType.entries.filterNot { it in currentWidgets }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stack de widgets (${currentWidgets.size})") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "Widgets en esta celda (desliza horizontalmente para alternar):",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted
                    )
                }
                itemsIndexed(currentWidgets) { idx, widget ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.12f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${idx + 1}. ${widget.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (currentWidgets.size > 1) {
                            IconButton(
                                onClick = { onRemoveWidgetFromStack(idx) },
                                modifier = Modifier.testTag("stack_remove_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Quitar del stack",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (availableToAdd.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Apilar otro widget:",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface
                        )
                    }
                    items(availableToAdd, key = { it.name }) { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurface)
                                .border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .clickable { onAddWidgetToStack(candidate) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("stack_add_${candidate.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = candidate.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Apilar ${candidate.label}",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Listo") }
        }
    )
}

@Composable
fun ConfirmDeletePageDialog(
    pageIndex: Int,
    itemCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar pantalla ${pageIndex + 1}") },
        text = {
            Text(
                text = "Esta pantalla tiene $itemCount elemento${if (itemCount == 1) "" else "s"}. " +
                    "Si la eliminas, se quitarán del escritorio y se desvincularán los widgets de Android que contenga."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_page_button")
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            WrbyckerTextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
