package com.wrbycker.os.ui.drawer

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.SystemBarsLuminanceEffect
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.model.AppCategory
import com.wrbycker.os.domain.model.DrawerViewMode
import com.wrbycker.os.domain.model.InstalledAppInfo
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.ui.components.WrbyckerAppIcon
import com.wrbycker.os.ui.components.WrbyckerTextButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HybridAppDrawer(
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onClose: () -> Unit,
    onChangeViewMode: (DrawerViewMode) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onAddToDesktop: (InstalledAppInfo) -> Unit,
    onEditIcon: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onRenameCategory: (String, String) -> Unit,
    onCreateCategory: (String) -> Unit
) {
    BackHandler { onClose() }

    val palette = LocalWrbyckerPalette.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    SystemBarsLuminanceEffect(
        visibleBackgroundColor = palette.background,
        contrastMode = state.config.statusBarMode
    )

    var filterText by remember { mutableStateOf("") }
    var selectedAppForMenu by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var editingCategory by remember { mutableStateOf<AppCategory?>(null) }
    var showCreateCategory by remember { mutableStateOf(false) }

    val filteredApps = remember(filterText, state.installedApps) {
        if (filterText.isBlank()) state.installedApps
        else state.installedApps.filter {
            it.label.contains(filterText.trim(), ignoreCase = true)
        }
    }

    val appsByPackage = remember(state.installedApps) {
        // Reversed so the first activity of a package wins, as in the visible list
        state.installedApps.asReversed().associateBy { it.packageName }
    }

    val azGridState = rememberLazyGridState()
    val alphabet = remember { ('A'..'Z').map { it.toString() } }
    var activeLetter by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            )
            .navigationBarsPadding()
            .imePadding()
            .testTag("hybrid_app_drawer")
    ) {
        // Header + 1-tap mode switcher (Agrupado vs A-Z)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.background)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DrawerModePill(
                    label = "Agrupado",
                    icon = Icons.Default.ViewAgenda,
                    selected = state.config.drawerViewMode == DrawerViewMode.GROUPED,
                    onClick = { onChangeViewMode(DrawerViewMode.GROUPED) },
                    modifier = Modifier.testTag("drawer_mode_grouped")
                )
                DrawerModePill(
                    label = "A–Z",
                    icon = Icons.Default.GridView,
                    selected = state.config.drawerViewMode == DrawerViewMode.AZ_GRID,
                    onClick = { onChangeViewMode(DrawerViewMode.AZ_GRID) },
                    modifier = Modifier.testTag("drawer_mode_az")
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.config.drawerViewMode == DrawerViewMode.GROUPED) {
                    IconButton(onClick = { showCreateCategory = true }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Nueva categoría",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar cajón",
                        tint = palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Filter search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.cardSurface)
                .border(1.dp, palette.borderColor, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = filterText,
                onValueChange = { filterText = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onSurface),
                cursorBrush = SolidColor(palette.primaryAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (filterText.isEmpty()) {
                        Text(
                            text = "Filtrar ${state.installedApps.size} aplicaciones",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceMuted
                        )
                    }
                    inner()
                }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (state.config.drawerViewMode == DrawerViewMode.GROUPED && filterText.isBlank()) {
            val categories = state.config.drawerCategories
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(categories, key = { it.id }) { cat ->
                    val appsInCat = remember(cat, appsByPackage) { cat.packageNames.mapNotNull(appsByPackage::get) }
                    WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cat.name} (${appsInCat.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface
                                )
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Renombrar categoría",
                                        tint = palette.onSurfaceMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            val drawerCols = state.config.gridCols.coerceIn(4, 5)
                            if (appsInCat.isEmpty()) {
                                Text(
                                    text = "Categoría vacía",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceMuted
                                )
                            } else {
                                appsInCat.chunked(drawerCols).forEach { rowApps ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        rowApps.forEach { app ->
                                            DrawerAppCell(
                                                app = app,
                                                state = state,
                                                iconPipeline = iconPipeline,
                                                onClick = { onLaunchApp(app) },
                                                onLongClick = { selectedAppForMenu = app },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(drawerCols - rowApps.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // A-Z Grid + Haptic Alphabet Bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val drawerCols = state.config.gridCols.coerceIn(4, 5)
                LazyVerticalGrid(
                    state = azGridState,
                    columns = GridCells.Fixed(drawerCols),
                    contentPadding = PaddingValues(start = 14.dp, end = 44.dp, top = 8.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredApps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                        DrawerAppCell(
                            app = app,
                            state = state,
                            iconPipeline = iconPipeline,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { selectedAppForMenu = app }
                        )
                    }
                }

                // Vertical haptic alphabet rail (unified tap + vertical drag, adaptive to available height)
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 4.dp, top = 4.dp, bottom = 8.dp)
                        .width(36.dp)
                        .testTag("drawer_alphabet_rail")
                ) {
                    val visibleLetters = remember(maxHeight) {
                        if (maxHeight < 300.dp) alphabet.filterIndexed { index, _ -> index % 2 == 0 || index == alphabet.lastIndex }
                        else alphabet
                    }
                    fun jumpToLetterAtY(yPx: Float, totalHeightPx: Int) {
                        val ratio = (yPx / totalHeightPx.coerceAtLeast(1)).coerceIn(0f, 0.999f)
                        val letterIdx = (ratio * visibleLetters.size).toInt().coerceIn(0, visibleLetters.lastIndex)
                        val letter = visibleLetters[letterIdx]
                        if (letter != activeLetter) {
                            activeLetter = letter
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val targetIdx = filteredApps.indexOfFirst {
                                it.label.uppercase().startsWith(letter)
                            }
                            if (targetIdx >= 0) {
                                scope.launch { azGridState.scrollToItem(targetIdx) }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(filteredApps, visibleLetters) {
                                detectTapGestures { offset ->
                                    jumpToLetterAtY(offset.y, size.height)
                                    activeLetter = null
                                }
                            }
                            .pointerInput(filteredApps, visibleLetters) {
                                detectVerticalDragGestures(
                                    onDragEnd = { activeLetter = null },
                                    onDragCancel = { activeLetter = null },
                                    onVerticalDrag = { change, _ ->
                                        jumpToLetterAtY(change.position.y, size.height)
                                    }
                                )
                            },
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        visibleLetters.forEach { letter ->
                            val isCurrent = activeLetter == letter
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                                    lineHeight = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                                ),
                                color = if (isCurrent) palette.primaryAccentText else palette.onBackground.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAppForMenu?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedAppForMenu = null },
            title = { Text(app.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawerActionRow(Icons.Default.PushPin, "Añadir al escritorio") {
                        selectedAppForMenu = null
                        onAddToDesktop(app)
                    }
                    DrawerActionRow(Icons.Default.Edit, "Personalizar ícono y forma") {
                        selectedAppForMenu = null
                        onEditIcon(app.packageName)
                    }
                    DrawerActionRow(Icons.Default.Info, "Información de aplicación") {
                        selectedAppForMenu = null
                        onOpenAppInfo(app.packageName)
                    }
                    DrawerActionRow(Icons.Default.DeleteOutline, "Desinstalar") {
                        selectedAppForMenu = null
                        onUninstallApp(app.packageName)
                    }
                }
            },
            confirmButton = {
                WrbyckerTextButton(onClick = { selectedAppForMenu = null }) { Text("Cerrar") }
            }
        )
    }

    editingCategory?.let { cat ->
        var name by remember(cat.id) { mutableStateOf(cat.name) }
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text("Renombrar categoría") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Nombre") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                )
            },
            confirmButton = {
                WrbyckerTextButton(onClick = {
                    onRenameCategory(cat.id, name)
                    editingCategory = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                WrbyckerTextButton(onClick = { editingCategory = null }) { Text("Cancelar") }
            }
        )
    }

    if (showCreateCategory) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCategory = false },
            title = { Text("Nueva categoría") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Nombre de categoría") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                )
            },
            confirmButton = {
                WrbyckerTextButton(onClick = {
                    onCreateCategory(newName)
                    showCreateCategory = false
                }) { Text("Crear") }
            },
            dismissButton = {
                WrbyckerTextButton(onClick = { showCreateCategory = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun DrawerModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) palette.primaryAccent else palette.cardSurface,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) palette.onAccent else palette.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.onAccent else palette.onSurface
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppCell(
    app: InstalledAppInfo,
    state: LauncherUiState,
    iconPipeline: IconPipelineEngine,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    val displayLabel = state.config.iconStyle.overrides[app.packageName]?.customLabel ?: app.label
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        WrbyckerAppIcon(
            packageName = app.packageName,
            fallbackLabel = displayLabel,
            iconPipeline = iconPipeline,
            iconStyle = state.config.iconStyle,
            size = (46.dp * state.config.iconStyle.iconScale).coerceIn(36.dp, 58.dp),
            badgeCount = state.badgeCounts[app.packageName] ?: 0
        )
        if (state.config.iconStyle.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 1.dp)
            )
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
