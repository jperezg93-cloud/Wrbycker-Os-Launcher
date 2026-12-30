package com.wrbycker.os.ui

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wrbycker.os.core.theme.SystemBarsLuminanceEffect
import com.wrbycker.os.core.theme.WrbyckerBackdrop
import com.wrbycker.os.core.theme.WrbyckerTheme
import com.wrbycker.os.domain.DockEditPolicy
import com.wrbycker.os.domain.KlotskiLayoutEngine
import com.wrbycker.os.domain.LauncherViewModel
import com.wrbycker.os.domain.PoledShieldPolicy
import com.wrbycker.os.domain.model.IconOverride
import com.wrbycker.os.ui.components.WrbyckerTextButton
import com.wrbycker.os.ui.desktop.ConfirmDeletePageDialog
import com.wrbycker.os.ui.desktop.DesktopActionsBottomSheet
import com.wrbycker.os.ui.desktop.DesktopAppPickerDialog
import com.wrbycker.os.ui.desktop.DesktopEditToolbar
import com.wrbycker.os.ui.desktop.DockAndThumbSearchArea
import com.wrbycker.os.ui.desktop.DockEditorDialog
import com.wrbycker.os.ui.desktop.FolderEditorDialog
import com.wrbycker.os.ui.desktop.FolderOpenDialog
import com.wrbycker.os.ui.desktop.IconCustomizationDialog
import com.wrbycker.os.ui.desktop.KlotskiDesktopCanvas
import com.wrbycker.os.ui.desktop.StackManagerDialog
import com.wrbycker.os.ui.desktop.WeatherEditorDialog
import com.wrbycker.os.ui.desktop.WidgetPickerDialog
import com.wrbycker.os.ui.desktop.WrbyckerContextualPill
import com.wrbycker.os.ui.drawer.HybridAppDrawer
import com.wrbycker.os.ui.pulse.WrbyckerPulsePanel
import com.wrbycker.os.ui.studio.WrbyckerStudioScreen
import kotlinx.coroutines.delay

@Composable
fun WrbyckerOsApp(viewModel: LauncherViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showIconAppChooser by remember { mutableStateOf(false) }
    var showDockEditor by remember { mutableStateOf(false) }

    // Never allow Back button to exit the home launcher activity
    BackHandler(enabled = true) {
        when {
            showIconAppChooser -> showIconAppChooser = false
            state.pendingDeletePageIndex != null -> viewModel.dismissDeletePageConfirmation()
            state.desktopMenuPageIndex != null -> viewModel.openDesktopMenu(null)
            state.appPickerTargetPageIndex != null -> viewModel.openAppPickerForPage(null)
            state.folderEditorTarget != null -> viewModel.closeFolderEditor()
            state.stackEditorTarget != null -> viewModel.closeStackEditor()
            state.editingIconPackage != null -> viewModel.setEditingIconPackage(null)
            showDockEditor -> showDockEditor = false
            state.isWeatherEditorOpen -> viewModel.openWeatherEditor(false)
            state.isWidgetPickerOpen -> viewModel.openWidgetPicker(false)
            state.activeFolderId != null -> viewModel.openFolder(null)
            state.editingItemId != null -> viewModel.setEditingItem(null)
            state.isDesktopEditMode -> viewModel.setDesktopEditMode(false)
            state.isStudioOpen -> viewModel.openStudio(false)
            state.isDrawerOpen -> viewModel.openDrawer(false)
            else -> viewModel.onHomePressed()
        }
    }

    // Subtle pOLED anti-burn-in pixel shift when enabled
    var burnInPhase by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.config.poledConfig.antiBurnInEnabled) {
        if (!state.config.poledConfig.antiBurnInEnabled) {
            burnInPhase = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(45_000L)
            burnInPhase = (burnInPhase + 1) % 4
        }
    }
    val burnInOffset = PoledShieldPolicy.burnInShiftPx(
        enabled = state.config.poledConfig.antiBurnInEnabled,
        phase = burnInPhase
    ).let { (dx, dy) -> IntOffset(dx, dy) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCalendarPermissionResult(granted)
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setCustomWallpaperUri(uri.toString())
        }
    }

    val paletteScreenshotLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.clonePaletteOfflineFromPhoto(uri)
        }
    }

    var iconPhotoTargetPkg by remember { mutableStateOf<String?>(null) }
    val iconPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val pkg = iconPhotoTargetPkg
        if (uri != null && !pkg.isNullOrBlank()) {
            viewModel.saveCustomIconPhotoFromUri(pkg, uri)
        }
        iconPhotoTargetPkg = null
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = viewModel.exportBackupJson()
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                viewModel.importBackupJson(content)
            }
        }
    }

    var pendingBindWidgetId by remember { mutableIntStateOf(-1) }
    var pendingBindWidgetLabel by remember { mutableStateOf("") }
    var pendingBindProviderInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var pendingConfigWidgetId by remember { mutableIntStateOf(-1) }
    var pendingConfigWidgetLabel by remember { mutableStateOf("") }
    var pendingTargetDesktopPage by remember { mutableIntStateOf(0) }

    val configureWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val widgetId = pendingConfigWidgetId
        val label = pendingConfigWidgetLabel
        pendingConfigWidgetId = -1
        pendingConfigWidgetLabel = ""
        if (widgetId < 0) return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.addAndroidWidget(widgetId, label, pendingTargetDesktopPage)
        } else {
            viewModel.onAndroidWidgetBindCancelled(widgetId)
        }
    }

    fun finalizeOrConfigureBoundWidget(widgetId: Int, label: String, providerInfo: AppWidgetProviderInfo?) {
        val resolvedInfo = providerInfo ?: viewModel.appWidgetBridge.getProviderInfo(widgetId)
        val configureIntent = viewModel.appWidgetBridge.buildConfigureIntent(widgetId, resolvedInfo)
        if (configureIntent != null) {
            pendingConfigWidgetId = widgetId
            pendingConfigWidgetLabel = label
            val launched = runCatching {
                configureWidgetLauncher.launch(configureIntent)
                true
            }.getOrDefault(false)
            if (!launched) {
                pendingConfigWidgetId = -1
                pendingConfigWidgetLabel = ""
                viewModel.addAndroidWidget(widgetId, label, pendingTargetDesktopPage)
            }
        } else {
            viewModel.addAndroidWidget(widgetId, label, pendingTargetDesktopPage)
        }
    }

    val bindWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val widgetId = pendingBindWidgetId
        val label = pendingBindWidgetLabel
        val provider = pendingBindProviderInfo
        pendingBindWidgetId = -1
        pendingBindWidgetLabel = ""
        pendingBindProviderInfo = null
        if (res.resultCode == Activity.RESULT_OK && widgetId >= 0) {
            finalizeOrConfigureBoundWidget(widgetId, label, provider)
        } else if (widgetId >= 0) {
            viewModel.onAndroidWidgetBindCancelled(widgetId)
        }
    }

    val pulseEnabled = state.config.pulseEnabled
    val desktopPageCount = state.config.desktopPages.size.coerceAtLeast(1)
    val totalPagerPages = desktopPageCount + if (pulseEnabled) 1 else 0
    val initialHomePagerIndex = KlotskiLayoutEngine.pagerIndexForDesktopPage(0, pulseEnabled)
    val pagerState = rememberPagerState(
        initialPage = initialHomePagerIndex.coerceIn(0, (totalPagerPages - 1).coerceAtLeast(0)),
        pageCount = { totalPagerPages }
    )

    // Keep desktop page index consistent when Home is pressed or Pulse is toggled
    LaunchedEffect(state.homeResetToken, pulseEnabled) {
        val targetHome = KlotskiLayoutEngine.pagerIndexForDesktopPage(0, pulseEnabled)
            .coerceIn(0, (totalPagerPages - 1).coerceAtLeast(0))
        if (pagerState.currentPage != targetHome) {
            pagerState.animateScrollToPage(targetHome)
        }
    }

    LaunchedEffect(state.pageJumpRequest, pulseEnabled, totalPagerPages) {
        val req = state.pageJumpRequest ?: return@LaunchedEffect
        val targetPager = KlotskiLayoutEngine.pagerIndexForDesktopPage(req.second, pulseEnabled)
            .coerceIn(0, (totalPagerPages - 1).coerceAtLeast(0))
        if (pagerState.currentPage != targetPager) {
            pagerState.animateScrollToPage(targetPager)
        }
    }

    LaunchedEffect(totalPagerPages) {
        val maxIdx = (totalPagerPages - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxIdx) {
            pagerState.scrollToPage(maxIdx)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        if (state.snackbarMessage != null) {
            delay(3200L)
            viewModel.clearSnackbar()
        }
    }

    // Pager position is read lazily (callbacks / draw phase): reading it here would recompose the
    // whole launcher on every frame of a swipe.
    fun currentDesktopPageIdx(): Int? =
        KlotskiLayoutEngine.desktopPageIndexForPager(pagerState.currentPage, pulseEnabled)
    val parallaxProgress: () -> Float = remember(pagerState, totalPagerPages) {
        {
            if (totalPagerPages > 1) {
                ((pagerState.currentPage + pagerState.currentPageOffsetFraction) / (totalPagerPages - 1f)) * 2f - 1f
            } else 0f
        }
    }

    val curvedMargin = PoledShieldPolicy.safeCurvedEdgeMarginDp(state.config.poledConfig.curvedEdgeMarginDp).dp
    var isActivelyResizing by remember { mutableStateOf(false) }

    LaunchedEffect(state.editingItemId) {
        if (state.editingItemId == null) {
            isActivelyResizing = false
        }
    }

    WrbyckerTheme(
        palette = state.palette,
        typographyMode = state.config.typographyMode,
        fontOverride = state.config.customTheme.fontFamilyOverride,
        adaptiveInk = state.adaptiveInk
    ) {
        SystemBarsLuminanceEffect(
            visibleBackgroundColor = state.palette.background,
            contrastMode = state.config.statusBarMode,
            overrideIsLightBackdrop = state.adaptiveInk.isLightTopBackdrop
        )

        Box(modifier = Modifier.fillMaxSize()) {
            WrbyckerBackdrop(
                palette = state.palette,
                customWallpaperUri = state.config.customTheme.customWallpaperUri,
                useSystemWallpaper = state.config.customTheme.useSystemWallpaper,
                parallaxProgress = parallaxProgress
            )

            // Main HorizontalPager: userScrollEnabled is strictly locked during Klotski item resize/editing
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = state.editingItemId == null && !isActivelyResizing,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { burnInOffset }
                    .padding(horizontal = curvedMargin)
                    .testTag("launcher_horizontal_pager")
            ) { pagerIdx ->
                val desktopIdx = KlotskiLayoutEngine.desktopPageIndexForPager(pagerIdx, pulseEnabled)
                if (desktopIdx == null) {
                    WrbyckerPulsePanel(
                        state = state,
                        iconPipeline = viewModel.iconPipeline,
                        onWebSearch = { viewModel.appCatalog.openWebSearch(it) },
                        onOpenDiscover = { viewModel.appCatalog.openGoogleDiscover() },
                        onRefreshRss = { viewModel.refreshRss(forceRefresh = true) },
                        onOpenHeadline = { viewModel.appCatalog.openWebUrl(it) },
                        onUpdateQuickNote = { viewModel.updatePulseQuickNote(it) },
                        onLaunchApp = { pkg, act -> viewModel.launchApp(pkg, act) }
                    )
                } else {
                    val page = state.config.desktopPages.getOrElse(desktopIdx) { state.config.desktopPages.first() }
                    val selectedItem = state.editingItemId?.let { id -> page.items.find { it.id == id } }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                            )
                    ) {
                        AnimatedVisibility(
                            visible = state.isDesktopEditMode || selectedItem != null
                        ) {
                            DesktopEditToolbar(
                                pageIndex = desktopIdx,
                                pageCount = state.config.desktopPages.size,
                                selectedItem = selectedItem,
                                onMoveToPrevPage = {
                                    selectedItem?.let {
                                        viewModel.moveDesktopItemToPage(desktopIdx, it.id, desktopIdx - 1)
                                    }
                                },
                                onMoveToNextPage = {
                                    selectedItem?.let {
                                        viewModel.moveDesktopItemToPage(desktopIdx, it.id, desktopIdx + 1)
                                    }
                                },
                                onSelectWidgetShape = { shape ->
                                    selectedItem?.let {
                                        viewModel.setDesktopItemShape(desktopIdx, it.id, shape)
                                    }
                                },
                                onManageStack = {
                                    selectedItem?.let { viewModel.openStackEditor(desktopIdx, it.id) }
                                },
                                onEditFolder = {
                                    selectedItem?.let { viewModel.openEditFolder(desktopIdx, it.id) }
                                },
                                onGroupAppIntoFolder = {
                                    selectedItem?.let {
                                        viewModel.openCreateFolder(
                                            pageIndex = desktopIdx,
                                            initialPackages = listOfNotNull(it.packageName),
                                            sourceAppItemId = it.id
                                        )
                                    }
                                },
                                onEditIcon = {
                                    selectedItem?.packageName?.let { viewModel.setEditingIconPackage(it) }
                                },
                                onRemoveSelected = {
                                    selectedItem?.let { viewModel.removeDesktopItem(desktopIdx, it.id) }
                                },
                                onAddApp = { viewModel.openAppPickerForPage(desktopIdx) },
                                onAddWidget = {
                                    pendingTargetDesktopPage = desktopIdx
                                    viewModel.openWidgetPicker(true)
                                },
                                onDone = { viewModel.setDesktopEditMode(false) },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }

                        // Klotski Bento Desktop Canvas
                        KlotskiDesktopCanvas(
                            pageIndex = desktopIdx,
                            page = page,
                            state = state,
                            iconPipeline = viewModel.iconPipeline,
                            appWidgetBridge = viewModel.appWidgetBridge,
                            onOpenDesktopMenu = { viewModel.openDesktopMenu(desktopIdx) },
                            onOpenStudio = { viewModel.openStudio(true) },
                            onOpenWidgets = {
                                pendingTargetDesktopPage = desktopIdx
                                viewModel.openWidgetPicker(true)
                            },
                            onOpenDrawer = { viewModel.openDrawer(true) },
                            onActiveResizeChanged = { resizing -> isActivelyResizing = resizing },
                            onSelectEditingItem = { viewModel.setEditingItem(it) },
                            onResizeItem = { id, edge, delta -> viewModel.resizeDesktopItem(desktopIdx, id, edge, delta) },
                            onMoveItem = { id, col, row -> viewModel.moveDesktopItem(desktopIdx, id, col, row) },
                            onCycleItemShape = { id -> viewModel.cycleDesktopItemShape(desktopIdx, id) },
                            onRemoveItem = { id -> viewModel.removeDesktopItem(desktopIdx, id) },
                            onLaunchApp = { pkg, act -> viewModel.launchApp(pkg, act) },
                            onOpenFolder = { viewModel.openFolder(it) },
                            onCycleStack = { id, step -> viewModel.cycleWidgetStack(desktopIdx, id, step) },
                            onEditWeather = { viewModel.openWeatherEditor(true) },
                            onRequestCalendarPermission = {
                                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onToggleDeepFocus = { viewModel.toggleDeepFocus() },
                            onDispatchMediaKey = { viewModel.dispatchMediaKey(it) },
                            onToggleTorch = { viewModel.toggleTorch() },
                            onAddNote = { viewModel.addQuickNote(it) },
                            onToggleNote = { viewModel.toggleQuickNote(it) },
                            onDeleteNote = { viewModel.deleteQuickNote(it) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )

                        // Safe-margined page indicator + contextual Wrbycker Pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(totalPagerPages) { dotIdx ->
                                    val active = dotIdx == pagerState.currentPage
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (active) 18.dp else 6.dp, height = 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) state.palette.primaryAccent
                                                else state.adaptiveInk.headerInk.copy(alpha = 0.42f)
                                            )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            WrbyckerContextualPill(
                                state = state,
                                onToggleDeepFocus = { viewModel.toggleDeepFocus() },
                                onToggleTorch = { viewModel.toggleTorch() },
                                onMediaPlayPause = { viewModel.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
                            )
                        }

                        DockAndThumbSearchArea(
                            state = state,
                            iconPipeline = viewModel.iconPipeline,
                            onLaunchApp = { pkg, act -> viewModel.launchApp(pkg, act) },
                            onEditDock = { showDockEditor = true },
                            onOpenDrawer = { viewModel.openDrawer(true) },
                            onWebSearch = { viewModel.appCatalog.openWebSearch(it) }
                        )
                    }
                }
            }

            // Hybrid App Drawer Overlay
            AnimatedVisibility(
                visible = state.isDrawerOpen,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
            ) {
                HybridAppDrawer(
                    state = state,
                    iconPipeline = viewModel.iconPipeline,
                    onClose = { viewModel.openDrawer(false) },
                    onChangeViewMode = { viewModel.setDrawerViewMode(it) },
                    onLaunchApp = { viewModel.launchApp(it.packageName, it.activityName) },
                    onAddToDesktop = { app ->
                        viewModel.addAppToDesktop(app, currentDesktopPageIdx() ?: 0)
                    },
                    onEditIcon = { pkg -> viewModel.setEditingIconPackage(pkg) },
                    onOpenAppInfo = { pkg -> viewModel.appCatalog.openAppInfo(pkg) },
                    onUninstallApp = { pkg -> viewModel.appCatalog.requestUninstall(pkg) },
                    onRenameCategory = { id, name -> viewModel.renameDrawerCategory(id, name) },
                    onCreateCategory = { name -> viewModel.createDrawerCategory(name) }
                )
            }

            // Wrbycker Studio Overlay
            AnimatedVisibility(
                visible = state.isStudioOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                WrbyckerStudioScreen(
                    state = state,
                    onClose = { viewModel.openStudio(false) },
                    onSelectTheme = { viewModel.selectThemePreset(it) },
                    onRestoreBackup = { viewModel.restorePreThemeBackup() },
                    onUpdateCustomTheme = { viewModel.updateCustomTheme(it) },
                    onPickCustomWallpaper = {
                        wallpaperPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSetTypography = { viewModel.setTypographyMode(it) },
                    onSetStatusBarMode = { viewModel.setStatusBarMode(it) },
                    onSetPulseEnabled = { viewModel.setPulseEnabled(it) },
                    onSetGridCols = { viewModel.setGridCols(it) },
                    onSetGridRows = { viewModel.setGridRows(it) },
                    onAddDesktopPage = { viewModel.addDesktopPage() },
                    onRemoveDesktopPage = { viewModel.removeLastDesktopPage() },
                    onSetDockStyle = { viewModel.setDockStyle(it) },
                    onSetDockSlotCount = { viewModel.setDockSlotCount(it) },
                    onEditDockApps = { showDockEditor = true },
                    onSetShowSearchBar = { viewModel.setShowSearchBar(it) },
                    onSetShowSwipeIndicators = { viewModel.setShowSwipeIndicators(it) },
                    onUpdateIconStyle = { viewModel.updateIconStyle(it) },
                    onRefreshIconPacks = { viewModel.refreshAppsAndPacks() },
                    onPickAppToCustomizeIcon = { showIconAppChooser = true },
                    onUpdatePoled = { viewModel.updatePoledConfig(it) },
                    onOpenWidgetPicker = {
                        pendingTargetDesktopPage = currentDesktopPageIdx() ?: 0
                        viewModel.openStudio(false)
                        viewModel.openWidgetPicker(true)
                    },
                    onSelectAiProvider = { viewModel.setAiProvider(it) },
                    onUpdateAiModelId = { viewModel.setAiModelId(it) },
                    onOpenAiKeyPage = { viewModel.appCatalog.openWebUrl("https://aistudio.google.com/apikey") },
                    onSaveApiKey = { viewModel.saveApiKey(it) },
                    onClearApiKey = { viewModel.clearApiKey() },
                    onTestAiConnection = { viewModel.testAiConnection() },
                    onGenerateThemeWithAi = { brief -> viewModel.generateThemeWithAi(brief) },
                    onApplyHistoryBlueprint = { bp -> viewModel.applyHistoryBlueprint(bp) },
                    onPickScreenshotForPalette = {
                        paletteScreenshotLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRunVisualAudit = { viewModel.runVisualAuditAndPolish() },
                    onExportJson = { exportJsonLauncher.launch("wrbycker_os_backup.json") },
                    onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain")) },
                    isDefaultLauncher = remember(state.isStudioOpen, state.homeResetToken) {
                        viewModel.appCatalog.isDefaultHomeLauncher()
                    },
                    onOpenDefaultLauncherSettings = { viewModel.appCatalog.openDefaultLauncherSettings() },
                    onOpenAppPermissionsSettings = { viewModel.appCatalog.openOwnAppSettings() },
                    onOpenExternalUrl = { viewModel.appCatalog.openWebUrl(it) }
                )
            }

            // Desktop Long-Press Actions BottomSheet
            state.desktopMenuPageIndex?.let { menuPageIdx ->
                DesktopActionsBottomSheet(
                    pageIndex = menuPageIdx,
                    pageCount = state.config.desktopPages.size,
                    isEditMode = state.isDesktopEditMode,
                    onAddApp = { viewModel.openAppPickerForPage(menuPageIdx) },
                    onAddWidget = {
                        pendingTargetDesktopPage = menuPageIdx
                        viewModel.openWidgetPicker(true)
                    },
                    onCreateFolder = { viewModel.openCreateFolder(menuPageIdx) },
                    onAddPage = { viewModel.addDesktopPage(navigateToNew = true) },
                    onRemoveCurrentPage = { viewModel.requestRemoveDesktopPage(menuPageIdx) },
                    onToggleEditMode = { viewModel.setDesktopEditMode(!state.isDesktopEditMode) },
                    onOpenStudio = { viewModel.openStudio(true) },
                    onDismiss = { viewModel.openDesktopMenu(null) }
                )
            }

            // Confirm Deleting a Non-Empty Desktop Page
            state.pendingDeletePageIndex?.let { delIdx ->
                val pageItemsCount = state.config.desktopPages.getOrNull(delIdx)?.items?.size ?: 0
                ConfirmDeletePageDialog(
                    pageIndex = delIdx,
                    itemCount = pageItemsCount,
                    onConfirm = { viewModel.confirmRemoveDesktopPage(delIdx) },
                    onDismiss = { viewModel.dismissDeletePageConfirmation() }
                )
            }

            // Add App to Desktop Dialog
            state.appPickerTargetPageIndex?.let { targetPage ->
                DesktopAppPickerDialog(
                    state = state,
                    iconPipeline = viewModel.iconPipeline,
                    onSelectApp = { app -> viewModel.addAppToDesktop(app, targetPage) },
                    onDismiss = { viewModel.openAppPickerForPage(null) }
                )
            }

            // Create / Edit Folder Dialog
            state.folderEditorTarget?.let { req ->
                FolderEditorDialog(
                    request = req,
                    state = state,
                    iconPipeline = viewModel.iconPipeline,
                    onSave = { name, packages -> viewModel.createOrUpdateFolder(req, name, packages) },
                    onDismiss = { viewModel.closeFolderEditor() }
                )
            }

            // Widget Stack Manager Dialog
            state.stackEditorTarget?.let { (targetPageIdx, targetItemId) ->
                val targetItem = state.config.desktopPages.getOrNull(targetPageIdx)?.items?.find { it.id == targetItemId }
                if (targetItem != null) {
                    StackManagerDialog(
                        item = targetItem,
                        onAddWidgetToStack = { widgetType ->
                            viewModel.addWidgetToStack(targetPageIdx, targetItemId, widgetType)
                        },
                        onRemoveWidgetFromStack = { stackIdx ->
                            viewModel.removeWidgetFromStack(targetPageIdx, targetItemId, stackIdx)
                        },
                        onDismiss = { viewModel.closeStackEditor() }
                    )
                }
            }

            // Widget Picker Dialog (wrbycker, Stacks & Apps Android)
            if (state.isWidgetPickerOpen) {
                val providers = remember { viewModel.appWidgetBridge.installedProviders() }
                WidgetPickerDialog(
                    androidProviders = providers,
                    onAddNativeWidget = { type ->
                        viewModel.addNativeWidget(type, pendingTargetDesktopPage)
                    },
                    onAddWidgetStack = { widgets ->
                        viewModel.addWidgetStack(widgets, pendingTargetDesktopPage)
                    },
                    onSelectAndroidProvider = { providerInfo ->
                        val widgetId = viewModel.appWidgetBridge.allocateWidgetId()
                        if (widgetId < 0) {
                            viewModel.onAndroidWidgetBindCancelled(-1)
                            return@WidgetPickerDialog
                        }
                        val label = providerInfo.loadLabel(context.packageManager)
                            ?: providerInfo.provider.shortClassName
                        if (viewModel.appWidgetBridge.tryBindWidget(widgetId, providerInfo)) {
                            finalizeOrConfigureBoundWidget(widgetId, label, providerInfo)
                        } else {
                            pendingBindWidgetId = widgetId
                            pendingBindWidgetLabel = label
                            pendingBindProviderInfo = providerInfo
                            bindWidgetLauncher.launch(viewModel.appWidgetBridge.buildBindIntent(widgetId, providerInfo))
                        }
                    },
                    onDismiss = { viewModel.openWidgetPicker(false) }
                )
            }

            // App chooser for per-app icon/photo customization from Studio -> Diseño
            if (showIconAppChooser) {
                DesktopAppPickerDialog(
                    state = state,
                    iconPipeline = viewModel.iconPipeline,
                    title = "Elegir app para personalizar ícono",
                    onSelectApp = { app ->
                        showIconAppChooser = false
                        viewModel.setEditingIconPackage(app.packageName)
                    },
                    onDismiss = { showIconAppChooser = false }
                )
            }

            if (showDockEditor) {
                DockEditorDialog(
                    state = state,
                    iconPipeline = viewModel.iconPipeline,
                    onSetApp = { position, pkg -> viewModel.editDock { DockEditPolicy.setApp(it, position, pkg) } },
                    onSetSwipeUpApp = { position, pkg ->
                        viewModel.editDock { DockEditPolicy.setSwipeUpApp(it, position, pkg) }
                    },
                    onRemoveApp = { position -> viewModel.editDock { DockEditPolicy.removeApp(it, position) } },
                    onMoveEarlier = { position -> viewModel.editDock { DockEditPolicy.moveEarlier(it, position) } },
                    onEditIcon = { pkg -> viewModel.setEditingIconPackage(pkg) },
                    onDismiss = { showDockEditor = false }
                )
            }

            // Per-App Icon Customization Dialog
            state.editingIconPackage?.let { pkg ->
                val app = state.installedApps.find { it.packageName == pkg }
                IconCustomizationDialog(
                    packageName = pkg,
                    defaultLabel = app?.label ?: pkg.substringAfterLast('.'),
                    currentOverride = state.config.iconStyle.overrides[pkg],
                    onPickCustomPhoto = {
                        iconPhotoTargetPkg = pkg
                        iconPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSave = { viewModel.saveIconOverride(it) },
                    onReset = { viewModel.clearIconOverride(pkg) },
                    onDismiss = { viewModel.setEditingIconPackage(null) }
                )
            }

            // Weather Editor Dialog
            if (state.isWeatherEditorOpen) {
                WeatherEditorDialog(
                    current = state.config.manualWeather,
                    onSave = { viewModel.updateManualWeather(it) },
                    onDismiss = { viewModel.openWeatherEditor(false) }
                )
            }

            // Folder Popup Dialog
            state.activeFolderId?.let { folderId ->
                val folderPageEntry = state.config.desktopPages.withIndex().firstOrNull { (_, p) ->
                    p.items.any { it.id == folderId }
                }
                val folderItem = folderPageEntry?.value?.items?.find { it.id == folderId }
                if (folderPageEntry != null && folderItem != null) {
                    FolderOpenDialog(
                        folderItem = folderItem,
                        state = state,
                        iconPipeline = viewModel.iconPipeline,
                        onLaunchApp = { pkg, act -> viewModel.launchApp(pkg, act) },
                        onEditFolder = { viewModel.openEditFolder(folderPageEntry.index, folderItem.id) },
                        onDismiss = { viewModel.openFolder(null) }
                    )
                }
            }

            // Floating feedback snackbar (bottom-anchored so it never blocks Drawer/Studio header tabs)
            state.snackbarMessage?.let { msg ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 92.dp),
                    shape = RoundedCornerShape(18.dp),
                    containerColor = state.palette.cardSurface,
                    contentColor = state.palette.onSurface,
                    action = {
                        WrbyckerTextButton(onClick = { viewModel.clearSnackbar() }) {
                            Text("OK")
                        }
                    }
                ) {
                    Text(text = msg, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
