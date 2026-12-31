package com.wrbycker.os.domain

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wrbycker.os.ai.AiArtDirectorClient
import com.wrbycker.os.ai.KeyReadResult
import com.wrbycker.os.ai.KeystoreSecretVault
import com.wrbycker.os.ai.OfflinePaletteDirector
import com.wrbycker.os.core.theme.AdaptiveWallpaperInk
import com.wrbycker.os.core.theme.ResolvedThemePalette
import com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer
import com.wrbycker.os.core.theme.resolveThemePalette
import com.wrbycker.os.data.LauncherPreferencesStore
import com.wrbycker.os.domain.model.AiFontChoice
import com.wrbycker.os.domain.model.AiIconStyleMode
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBlueprint
import com.wrbycker.os.domain.model.AppCategory
import com.wrbycker.os.domain.model.CalendarEventInfo
import com.wrbycker.os.domain.model.CheckableNote
import com.wrbycker.os.domain.model.ContrastAuditReport
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
import com.wrbycker.os.domain.model.DockConfig
import com.wrbycker.os.domain.model.DockSlot
import com.wrbycker.os.domain.model.DockStyle
import com.wrbycker.os.domain.model.DrawerViewMode
import com.wrbycker.os.domain.model.GridRect
import com.wrbycker.os.domain.model.IconOverride
import com.wrbycker.os.domain.model.IconPackInfo
import com.wrbycker.os.domain.model.IconStyleConfig
import com.wrbycker.os.domain.model.InstalledAppInfo
import com.wrbycker.os.domain.model.LauncherConfig
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.PoledConfig
import com.wrbycker.os.domain.model.RssHeadline
import com.wrbycker.os.domain.model.StatusBarContrastMode
import com.wrbycker.os.domain.model.SystemTelemetry
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.TypographyMode
import com.wrbycker.os.domain.model.WeatherSnapshot
import com.wrbycker.os.domain.model.WidgetShapeType
import com.wrbycker.os.engine.ActiveMediaSnapshot
import com.wrbycker.os.engine.AppCatalogEngine
import com.wrbycker.os.engine.AppWidgetHostBridge
import com.wrbycker.os.engine.DefaultMediaNotificationsBridge
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.engine.MediaNotificationsBridge
import com.wrbycker.os.engine.OpenMeteoWeatherClient
import com.wrbycker.os.engine.RssFeedEngine
import com.wrbycker.os.engine.SystemTelemetryEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class FolderEditorRequest(
    val pageIndex: Int,
    val folderId: String? = null,
    val initialName: String = "Carpeta",
    val initialPackages: List<String> = emptyList(),
    val sourceAppItemId: String? = null
)

data class LauncherUiState(
    val config: LauncherConfig = LauncherConfig(),
    val palette: ResolvedThemePalette = resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, CustomThemeSpec()),
    val adaptiveInk: AdaptiveWallpaperInk = WallpaperLuminanceAnalyzer.fromPalette(
        resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, CustomThemeSpec())
    ),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val iconPacks: List<IconPackInfo> = emptyList(),
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val nextCalendarEvent: CalendarEventInfo? = null,
    val hasCalendarPermission: Boolean = false,
    val isTorchOn: Boolean = false,
    val isMusicActive: Boolean = false,
    val activeMedia: ActiveMediaSnapshot = ActiveMediaSnapshot(),
    val badgeCounts: Map<String, Int> = emptyMap(),
    val rssHeadlines: List<RssHeadline> = emptyList(),
    val isRefreshingRss: Boolean = false,
    val isDrawerOpen: Boolean = false,
    val isStudioOpen: Boolean = false,
    val isWidgetPickerOpen: Boolean = false,
    val isWeatherEditorOpen: Boolean = false,
    val isDesktopEditMode: Boolean = false,
    val desktopMenuPageIndex: Int? = null,
    val pendingDeletePageIndex: Int? = null,
    val appPickerTargetPageIndex: Int? = null,
    val folderEditorTarget: FolderEditorRequest? = null,
    val stackEditorTarget: Pair<Int, String>? = null,
    val activeFolderId: String? = null,
    val editingItemId: String? = null,
    val editingIconPackage: String? = null,
    val hasPreThemeBackup: Boolean = false,
    val hasStoredApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val aiStatusMessage: String? = null,
    val isAiBusy: Boolean = false,
    val lastAiBlueprint: AiThemeBlueprint? = null,
    val lastAuditReport: ContrastAuditReport? = null,
    val snackbarMessage: String? = null,
    val homeResetToken: Int = 0,
    val pageJumpRequest: Pair<Int, Int>? = null
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val preferencesStore = LauncherPreferencesStore(application)
    val appCatalog = AppCatalogEngine(application)
    val iconPipeline = IconPipelineEngine(application)
    val telemetryEngine = SystemTelemetryEngine(application)
    val appWidgetBridge = AppWidgetHostBridge(application)
    val mediaBridge: MediaNotificationsBridge = DefaultMediaNotificationsBridge
    private val keyVault = KeystoreSecretVault(application)
    private val aiClient = AiArtDirectorClient()
    private val offlinePalette = OfflinePaletteDirector(application)
    private val rssEngine = RssFeedEngine(preferencesStore)
    private val weatherClient = OpenMeteoWeatherClient(cacheStore = preferencesStore)

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    // Declared before init: its coroutines start eagerly on Main.immediate and already use these
    private var hasUserMutatedConfig = false
    private val savedConfigLoaded = CompletableDeferred<Unit>()
    private val isLauncherVisible = MutableStateFlow(false)
    private var adaptiveInkJob: Job? = null

    init {
        appWidgetBridge.startListening()
        observePreferences()
        observeMediaAndNotifications()
        refreshAppsAndPacks()
        refreshTelemetryAndCalendar()
        refreshWeatherLive()
        refreshRss(forceRefresh = false)
        startTelemetryTicker()
        refreshVaultStatus()
    }

    override fun onCleared() {
        super.onCleared()
        appWidgetBridge.stopListening()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            val saved = preferencesStore.configFlow.first()
            if (!hasUserMutatedConfig) {
                val resolved = resolveThemePalette(saved.activeThemeId, saved.customTheme)
                _uiState.update { state ->
                    state.copy(
                        config = saved,
                        palette = resolved,
                        adaptiveInk = WallpaperLuminanceAnalyzer.fromPalette(resolved),
                        lastAiBlueprint = state.lastAiBlueprint ?: saved.aiThemeHistory.firstOrNull()
                    )
                }
                refreshAdaptiveWallpaperInk(saved, resolved)
            }
            savedConfigLoaded.complete(Unit)
        }
        viewModelScope.launch {
            preferencesStore.hasPreThemeBackupFlow.collect { hasBackup ->
                _uiState.update { it.copy(hasPreThemeBackup = hasBackup) }
            }
        }
    }

    private fun observeMediaAndNotifications() {
        mediaBridge.refreshPlaybackState(getApplication())
        viewModelScope.launch {
            mediaBridge.activeMedia.collect { snap ->
                _uiState.update {
                    it.copy(
                        activeMedia = snap,
                        isMusicActive = snap.isPlaying || telemetryEngine.isMusicPlaying()
                    )
                }
            }
        }
        viewModelScope.launch {
            mediaBridge.badgeCounts.collect { counts ->
                _uiState.update { it.copy(badgeCounts = counts) }
            }
        }
    }

    private fun startTelemetryTicker() {
        viewModelScope.launch {
            // Paused while another app is in front; onResumeLauncher() refreshes on return
            isLauncherVisible.collectLatest { visible ->
                while (visible) {
                    delay(20_000L)
                    refreshTelemetryAndCalendar()
                }
            }
        }
    }

    fun onStartLauncher() {
        isLauncherVisible.value = true
        appWidgetBridge.startListening()
    }

    fun onResumeLauncher() {
        mediaBridge.refreshPlaybackState(getApplication())
        refreshTelemetryAndCalendar()
        val state = _uiState.value
        refreshAdaptiveWallpaperInk(state.config, state.palette)
    }

    private fun refreshAdaptiveWallpaperInk(config: LauncherConfig, palette: ResolvedThemePalette) {
        adaptiveInkJob?.cancel()
        adaptiveInkJob = viewModelScope.launch {
            val ink = WallpaperLuminanceAnalyzer.resolveForCurrentBackdrop(
                context = getApplication(),
                palette = palette,
                customWallpaperUri = config.customTheme.customWallpaperUri,
                useSystemWallpaper = config.customTheme.useSystemWallpaper
            )
            _uiState.update { it.copy(adaptiveInk = ink) }
        }
    }

    fun onStopLauncher() {
        isLauncherVisible.value = false
        appWidgetBridge.stopListening()
    }

    fun onCalendarPermissionResult(granted: Boolean) {
        refreshTelemetryAndCalendar()
        if (!granted) {
            _uiState.update {
                it.copy(snackbarMessage = "Calendario sin permiso: At a Glance muestra clima local.")
            }
        }
    }

    fun onAndroidWidgetBindCancelled(appWidgetId: Int) {
        if (appWidgetId >= 0) {
            appWidgetBridge.deleteWidgetId(appWidgetId)
        }
        _uiState.update {
            it.copy(snackbarMessage = "Vinculación de widget cancelada sin fugas de ID.")
        }
    }

    fun refreshAppsAndPacks() {
        viewModelScope.launch {
            val apps = appCatalog.loadInstalledApps()
            val packs = appCatalog.loadInstalledIconPacks()
            _uiState.update { it.copy(installedApps = apps, iconPacks = packs) }

            // Seeding before the saved layout is read would overwrite it with defaults
            savedConfigLoaded.await()
            val current = _uiState.value.config
            var updated = current
            if (!current.dockConfig.customized && current.dockConfig.slots.isEmpty() && apps.isNotEmpty()) {
                val seededSlots = apps.take(current.dockConfig.slotCount).mapIndexed { index, app ->
                    val swipeApp = apps.getOrNull(index + current.dockConfig.slotCount)?.packageName
                    DockSlot(index = index, primaryPackage = app.packageName, swipeUpPackage = swipeApp)
                }
                updated = updated.copy(dockConfig = current.dockConfig.copy(slots = seededSlots))
            }
            if (current.drawerCategories.isEmpty() && apps.isNotEmpty()) {
                updated = updated.copy(drawerCategories = appCatalog.buildDefaultCategories(apps))
            }
            if (updated != current) {
                persistConfig(updated)
            }
        }
    }

    fun refreshTelemetryAndCalendar() {
        viewModelScope.launch {
            val telemetry = telemetryEngine.readTelemetry()
            val hasCal = telemetryEngine.hasCalendarPermission()
            val nextEvent = if (hasCal) telemetryEngine.loadNextCalendarEvent() else null
            val music = _uiState.value.activeMedia.isPlaying || telemetryEngine.isMusicPlaying()
            _uiState.update {
                it.copy(
                    telemetry = telemetry,
                    hasCalendarPermission = hasCal,
                    nextCalendarEvent = nextEvent,
                    isMusicActive = music,
                    isTorchOn = telemetryEngine.isTorchEnabled()
                )
            }
        }
    }

    fun refreshWeatherLive(cityOverride: String? = null, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            savedConfigLoaded.await()
            val city = cityOverride?.takeIf { it.isNotBlank() } ?: _uiState.value.config.manualWeather.city
            val fetched = weatherClient.fetchForCity(city, forceRefresh = forceRefresh) ?: return@launch
            val cfg = _uiState.value.config
            if (fetched != cfg.manualWeather) {
                persistConfig(cfg.copy(manualWeather = fetched))
            }
        }
    }

    fun refreshRss(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingRss = true) }
            val list = rssEngine.loadHeadlines(forceRefresh = forceRefresh)
            _uiState.update { it.copy(rssHeadlines = list, isRefreshingRss = false) }
        }
    }

    private fun refreshVaultStatus() {
        when (val read = keyVault.readApiKeySafe()) {
            is KeyReadResult.Present -> {
                _uiState.update {
                    it.copy(hasStoredApiKey = true, maskedApiKey = keyVault.maskedKeyPreview())
                }
            }
            KeyReadResult.Empty -> {
                _uiState.update { it.copy(hasStoredApiKey = false, maskedApiKey = "") }
            }
            is KeyReadResult.Invalidated -> {
                _uiState.update {
                    it.copy(
                        hasStoredApiKey = false,
                        maskedApiKey = "",
                        aiStatusMessage = read.reason
                    )
                }
            }
        }
    }

    private fun persistConfig(newConfig: LauncherConfig) {
        hasUserMutatedConfig = true
        val previous = _uiState.value.config
        val themeChanged = previous.activeThemeId != newConfig.activeThemeId ||
            previous.customTheme != newConfig.customTheme
        if (themeChanged) {
            val resolved = resolveThemePalette(newConfig.activeThemeId, newConfig.customTheme)
            _uiState.update {
                it.copy(
                    config = newConfig,
                    palette = resolved,
                    adaptiveInk = WallpaperLuminanceAnalyzer.fromPalette(resolved)
                )
            }
            refreshAdaptiveWallpaperInk(newConfig, resolved)
        } else {
            // Launching an app or typing a note must not decode and re-analyze the wallpaper
            _uiState.update { it.copy(config = newConfig) }
        }
        viewModelScope.launch {
            preferencesStore.saveConfig(newConfig)
        }
    }

    fun onHomePressed() {
        _uiState.update {
            it.copy(
                isDrawerOpen = false,
                isStudioOpen = false,
                isWidgetPickerOpen = false,
                isWeatherEditorOpen = false,
                isDesktopEditMode = false,
                desktopMenuPageIndex = null,
                pendingDeletePageIndex = null,
                appPickerTargetPageIndex = null,
                folderEditorTarget = null,
                stackEditorTarget = null,
                activeFolderId = null,
                editingItemId = null,
                editingIconPackage = null,
                homeResetToken = it.homeResetToken + 1
            )
        }
    }

    fun openDrawer(open: Boolean) {
        _uiState.update {
            it.copy(
                isDrawerOpen = open,
                isStudioOpen = if (open) false else it.isStudioOpen,
                isDesktopEditMode = if (open) false else it.isDesktopEditMode,
                desktopMenuPageIndex = null,
                editingItemId = null
            )
        }
    }

    fun openStudio(open: Boolean) {
        _uiState.update {
            it.copy(
                isStudioOpen = open,
                isDrawerOpen = if (open) false else it.isDrawerOpen,
                isDesktopEditMode = if (open) false else it.isDesktopEditMode,
                desktopMenuPageIndex = null,
                editingItemId = null
            )
        }
    }

    fun openWidgetPicker(open: Boolean) {
        _uiState.update {
            it.copy(
                isWidgetPickerOpen = open,
                desktopMenuPageIndex = null,
                editingItemId = null
            )
        }
    }

    fun openWeatherEditor(open: Boolean) {
        _uiState.update { it.copy(isWeatherEditorOpen = open) }
    }

    fun setDesktopEditMode(enabled: Boolean) {
        _uiState.update {
            it.copy(
                isDesktopEditMode = enabled,
                desktopMenuPageIndex = null,
                editingItemId = if (!enabled) null else it.editingItemId
            )
        }
    }

    fun openDesktopMenu(pageIndex: Int?) {
        _uiState.update {
            it.copy(
                desktopMenuPageIndex = pageIndex,
                editingItemId = if (pageIndex != null) null else it.editingItemId
            )
        }
    }

    fun openAppPickerForPage(pageIndex: Int?) {
        _uiState.update {
            it.copy(
                appPickerTargetPageIndex = pageIndex,
                desktopMenuPageIndex = null
            )
        }
    }

    fun openCreateFolder(
        pageIndex: Int,
        initialPackages: List<String> = emptyList(),
        sourceAppItemId: String? = null
    ) {
        _uiState.update {
            it.copy(
                folderEditorTarget = FolderEditorRequest(
                    pageIndex = pageIndex,
                    folderId = null,
                    initialName = "Carpeta",
                    initialPackages = initialPackages,
                    sourceAppItemId = sourceAppItemId
                ),
                desktopMenuPageIndex = null,
                activeFolderId = null
            )
        }
    }

    fun openEditFolder(pageIndex: Int, folderId: String) {
        val folder = _uiState.value.config.desktopPages.getOrNull(pageIndex)?.items?.find { it.id == folderId }
            ?: return
        _uiState.update {
            it.copy(
                folderEditorTarget = FolderEditorRequest(
                    pageIndex = pageIndex,
                    folderId = folder.id,
                    initialName = folder.label.ifBlank { "Carpeta" },
                    initialPackages = folder.folderPackages
                ),
                activeFolderId = null
            )
        }
    }

    fun closeFolderEditor() {
        _uiState.update { it.copy(folderEditorTarget = null) }
    }

    fun openStackEditor(pageIndex: Int, itemId: String) {
        _uiState.update { it.copy(stackEditorTarget = pageIndex to itemId) }
    }

    fun closeStackEditor() {
        _uiState.update { it.copy(stackEditorTarget = null) }
    }

    fun openFolder(folderId: String?) {
        _uiState.update { it.copy(activeFolderId = folderId) }
    }

    fun setEditingItem(itemId: String?) {
        _uiState.update {
            it.copy(
                editingItemId = itemId,
                isDesktopEditMode = if (itemId != null) true else it.isDesktopEditMode
            )
        }
    }

    fun setEditingIconPackage(packageName: String?) {
        _uiState.update { it.copy(editingIconPackage = packageName) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun launchApp(packageName: String, activityName: String? = null) {
        val launched = appCatalog.launchApp(packageName, activityName)
        if (launched) {
            val currentFreq = _uiState.value.config.frequentPackages.toMutableList()
            currentFreq.remove(packageName)
            currentFreq.add(0, packageName)
            persistConfig(_uiState.value.config.copy(frequentPackages = currentFreq.take(8)))
            _uiState.update { it.copy(isDrawerOpen = false, activeFolderId = null) }
        }
    }

    fun selectThemePreset(presetId: ThemePresetId) {
        viewModelScope.launch {
            val current = _uiState.value.config
            preferencesStore.savePreThemeBackup(current)
            val basePalette = resolveThemePalette(presetId, CustomThemeSpec())
            val nextIconStyle = current.iconStyle.copy(
                shape = basePalette.defaultIconShape,
                outlineWhiteMode = basePalette.defaultOutlineWhiteIcons
            )
            val candidateSpec = CustomThemeSpec(
                useSystemWallpaper = presetId == ThemePresetId.DYNAMIC_WALLPAPER,
                customWallpaperUri = current.customTheme.customWallpaperUri
            )
            val (audit, polishedSpec) = ContrastAuditor.auditAndPolish(basePalette, candidateSpec)
            val updated = current.copy(
                activeThemeId = presetId,
                customTheme = polishedSpec,
                iconStyle = nextIconStyle
            )
            iconPipeline.clearCache()
            persistConfig(updated)
            _uiState.update {
                it.copy(
                    lastAuditReport = audit,
                    snackbarMessage = "Tema ${presetId.displayName} aplicado con respaldo previo."
                )
            }
        }
    }

    fun restorePreThemeBackup() {
        viewModelScope.launch {
            val restored = preferencesStore.restorePreThemeBackup()
            if (restored != null) {
                hasUserMutatedConfig = true
                iconPipeline.clearCache()
                val resolved = resolveThemePalette(restored.activeThemeId, restored.customTheme)
                _uiState.update {
                    it.copy(
                        config = restored,
                        palette = resolved,
                        adaptiveInk = WallpaperLuminanceAnalyzer.fromPalette(resolved),
                        lastAiBlueprint = restored.aiThemeHistory.firstOrNull(),
                        snackbarMessage = "Tema anterior restaurado."
                    )
                }
                refreshAdaptiveWallpaperInk(restored, resolved)
            }
        }
    }

    fun updateCustomTheme(spec: CustomThemeSpec) {
        persistConfig(_uiState.value.config.copy(customTheme = spec))
    }

    fun setCustomWallpaperUri(uri: String?) {
        val current = _uiState.value.config
        persistConfig(
            current.copy(
                activeThemeId = ThemePresetId.DYNAMIC_WALLPAPER,
                customTheme = current.customTheme.copy(
                    customWallpaperUri = uri,
                    useSystemWallpaper = uri.isNullOrBlank()
                )
            )
        )
    }

    fun setTypographyMode(mode: TypographyMode) {
        val cfg = _uiState.value.config
        persistConfig(
            cfg.copy(
                typographyMode = mode,
                customTheme = cfg.customTheme.copy(fontFamilyOverride = null)
            )
        )
    }

    fun setStatusBarMode(mode: StatusBarContrastMode) {
        persistConfig(_uiState.value.config.copy(statusBarMode = mode))
    }

    fun setPulseEnabled(enabled: Boolean) {
        persistConfig(_uiState.value.config.copy(pulseEnabled = enabled))
    }

    fun updatePoledConfig(poled: PoledConfig) {
        val safePoled = poled.copy(
            curvedEdgeMarginDp = PoledShieldPolicy.safeCurvedEdgeMarginDp(poled.curvedEdgeMarginDp)
        )
        persistConfig(_uiState.value.config.copy(poledConfig = safePoled))
    }

    fun setGridDimensions(cols: Int, rows: Int) {
        val safeCols = cols.coerceIn(4, 5)
        val safeRows = rows.coerceIn(5, 7)
        val cfg = _uiState.value.config
        if (cfg.gridCols == safeCols && cfg.gridRows == safeRows) return
        val adjustedPages = cfg.desktopPages.map { page ->
            page.copy(items = KlotskiLayoutEngine.clampItemsToGrid(page.items, safeCols, safeRows))
        }
        persistConfig(cfg.copy(gridCols = safeCols, gridRows = safeRows, desktopPages = adjustedPages))
    }

    fun setGridCols(cols: Int) {
        setGridDimensions(cols, _uiState.value.config.gridRows)
    }

    fun setGridRows(rows: Int) {
        setGridDimensions(_uiState.value.config.gridCols, rows)
    }

    fun setShowSearchBar(show: Boolean) {
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(dockConfig = cfg.dockConfig.copy(showSearchBar = show)))
    }

    fun setShowSwipeIndicators(show: Boolean) {
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(dockConfig = cfg.dockConfig.copy(showSwipeIndicators = show)))
    }

    fun addDesktopPage(navigateToNew: Boolean = false) {
        val cfg = _uiState.value.config
        if (cfg.desktopPages.size >= 8) {
            _uiState.update { it.copy(snackbarMessage = "Máximo 8 pantallas de inicio.") }
            return
        }
        val newPage = com.wrbycker.os.domain.model.DesktopPage(
            id = "page_${UUID.randomUUID().toString().take(6)}"
        )
        val updated = cfg.desktopPages + newPage
        persistConfig(cfg.copy(desktopPages = updated))
        _uiState.update { state ->
            val nextToken = (state.pageJumpRequest?.first ?: 0) + 1
            state.copy(
                desktopMenuPageIndex = null,
                pageJumpRequest = if (navigateToNew) nextToken to updated.lastIndex else state.pageJumpRequest,
                snackbarMessage = "Página ${updated.size} añadida."
            )
        }
    }

    fun removeLastDesktopPage() {
        val cfg = _uiState.value.config
        if (cfg.desktopPages.size <= 1) return
        confirmRemoveDesktopPage(cfg.desktopPages.lastIndex)
    }

    fun requestRemoveDesktopPage(pageIndex: Int) {
        val cfg = _uiState.value.config
        if (cfg.desktopPages.size <= 1) {
            _uiState.update {
                it.copy(
                    desktopMenuPageIndex = null,
                    snackbarMessage = "Debe existir al menos 1 pantalla de inicio."
                )
            }
            return
        }
        val safeIdx = pageIndex.coerceIn(0, cfg.desktopPages.lastIndex)
        val page = cfg.desktopPages[safeIdx]
        if (page.items.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    desktopMenuPageIndex = null,
                    pendingDeletePageIndex = safeIdx
                )
            }
        } else {
            confirmRemoveDesktopPage(safeIdx)
        }
    }

    fun confirmRemoveDesktopPage(pageIndex: Int) {
        val cfg = _uiState.value.config
        if (cfg.desktopPages.size <= 1) {
            _uiState.update { it.copy(pendingDeletePageIndex = null, desktopMenuPageIndex = null) }
            return
        }
        val safeIdx = pageIndex.coerceIn(0, cfg.desktopPages.lastIndex)
        val removedPage = cfg.desktopPages[safeIdx]
        removedPage.items.forEach { item ->
            if (item.kind == DesktopItemKind.ANDROID_WIDGET && item.androidWidgetId >= 0) {
                appWidgetBridge.deleteWidgetId(item.androidWidgetId)
            }
        }
        val updated = cfg.desktopPages.filterIndexed { idx, _ -> idx != safeIdx }
        persistConfig(cfg.copy(desktopPages = updated))
        val targetIdx = safeIdx.coerceAtMost(updated.lastIndex)
        _uiState.update { state ->
            val nextToken = (state.pageJumpRequest?.first ?: 0) + 1
            state.copy(
                pendingDeletePageIndex = null,
                desktopMenuPageIndex = null,
                editingItemId = null,
                activeFolderId = null,
                pageJumpRequest = nextToken to targetIdx,
                snackbarMessage = "Página eliminada (${updated.size} restantes)."
            )
        }
    }

    fun dismissDeletePageConfirmation() {
        _uiState.update { it.copy(pendingDeletePageIndex = null) }
    }

    fun setDockStyle(style: DockStyle) {
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(dockConfig = cfg.dockConfig.copy(style = style)))
    }

    fun editDock(transform: (DockConfig) -> DockConfig) {
        val cfg = _uiState.value.config
        val updated = transform(cfg.dockConfig)
        if (updated != cfg.dockConfig) persistConfig(cfg.copy(dockConfig = updated))
    }

    fun setDockSlotCount(count: Int) {
        val clamped = count.coerceIn(4, 5)
        val cfg = _uiState.value.config
        val apps = _uiState.value.installedApps
        val currentSlots = cfg.dockConfig.slots.toMutableList()
        while (!cfg.dockConfig.customized && currentSlots.size < clamped && apps.isNotEmpty()) {
            val pkg = apps[currentSlots.size % apps.size].packageName
            currentSlots += DockSlot(currentSlots.size, pkg, apps[(currentSlots.size + 4) % apps.size].packageName)
        }
        persistConfig(
            cfg.copy(
                dockConfig = cfg.dockConfig.copy(
                    slotCount = clamped,
                    slots = currentSlots.take(clamped)
                )
            )
        )
    }

    fun updateIconStyle(transform: (IconStyleConfig) -> IconStyleConfig) {
        val cfg = _uiState.value.config
        iconPipeline.clearCache()
        persistConfig(cfg.copy(iconStyle = transform(cfg.iconStyle)))
    }

    fun saveIconOverride(override: IconOverride) {
        updateIconStyle { style ->
            style.copy(overrides = style.overrides + (override.packageName to override))
        }
        _uiState.update { it.copy(editingIconPackage = null, snackbarMessage = "Ícono actualizado.") }
    }

    fun saveCustomIconPhotoFromUri(packageName: String, sourceUri: Uri) {
        viewModelScope.launch {
            val persistedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val rawBmp = app.contentResolver.openInputStream(sourceUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: return@runCatching sourceUri.toString()
                    val scaled = Bitmap.createScaledBitmap(rawBmp, 192, 192, true)
                    val dir = File(app.filesDir, "custom_icons").apply { mkdirs() }
                    val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val outFile = File(dir, "$safeName.png")
                    FileOutputStream(outFile).use { fos ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
                    }
                    Uri.fromFile(outFile).toString()
                }.getOrDefault(sourceUri.toString())
            }
            val existing = _uiState.value.config.iconStyle.overrides[packageName] ?: IconOverride(packageName)
            saveIconOverride(existing.copy(customPhotoUri = persistedPath))
        }
    }

    fun clearIconOverride(packageName: String) {
        updateIconStyle { style ->
            style.copy(overrides = style.overrides - packageName)
        }
        _uiState.update { it.copy(editingIconPackage = null) }
    }

    fun resizeDesktopItem(pageIndex: Int, itemId: String, edge: ResizeEdge, delta: Int) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = KlotskiLayoutEngine.resizeItem(
            items = page.items,
            itemId = itemId,
            edge = edge,
            cellDelta = delta,
            gridCols = cfg.gridCols,
            gridRows = cfg.gridRows
        )
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(cfg.copy(desktopPages = pages))
        }
    }

    fun moveDesktopItem(pageIndex: Int, itemId: String, col: Int, row: Int) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = KlotskiLayoutEngine.moveItem(
            items = page.items,
            itemId = itemId,
            targetCol = col,
            targetRow = row,
            gridCols = cfg.gridCols,
            gridRows = cfg.gridRows
        )
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(cfg.copy(desktopPages = pages))
        }
    }

    fun setDesktopItemShape(pageIndex: Int, itemId: String, shape: WidgetShapeType) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = page.items.map { item ->
            if (item.id == itemId && (
                    item.kind == DesktopItemKind.NATIVE_WIDGET ||
                    item.kind == DesktopItemKind.WIDGET_STACK ||
                    item.kind == DesktopItemKind.ANDROID_WIDGET
                )
            ) {
                item.copy(widgetShape = shape)
            } else {
                item
            }
        }
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(cfg.copy(desktopPages = pages))
        }
    }

    fun cycleDesktopItemShape(pageIndex: Int, itemId: String) {
        val page = _uiState.value.config.desktopPages.getOrNull(pageIndex) ?: return
        val item = page.items.find { it.id == itemId } ?: return
        val allShapes = WidgetShapeType.entries
        val nextIndex = (allShapes.indexOf(item.widgetShape) + 1) % allShapes.size
        setDesktopItemShape(pageIndex, itemId, allShapes[nextIndex])
    }

    fun moveDesktopItemToPage(fromPageIndex: Int, itemId: String, targetPageIndex: Int) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        if (fromPageIndex !in pages.indices || targetPageIndex !in pages.indices || fromPageIndex == targetPageIndex) {
            return
        }
        val sourcePage = pages[fromPageIndex]
        val item = sourcePage.items.find { it.id == itemId } ?: return
        val targetPage = pages[targetPageIndex]
        val fitCols = item.rect.colSpan.coerceIn(1, cfg.gridCols)
        val fitRows = item.rect.rowSpan.coerceIn(1, cfg.gridRows)
        val spot = KlotskiLayoutEngine.findFirstAvailableSpot(
            targetPage.items, fitCols, fitRows, cfg.gridCols, cfg.gridRows
        ) ?: KlotskiLayoutEngine.findFirstAvailableSpot(
            targetPage.items, 1, 1, cfg.gridCols, cfg.gridRows
        )
        if (spot == null) {
            _uiState.update {
                it.copy(snackbarMessage = "La página ${targetPageIndex + 1} no tiene espacio libre.")
            }
            return
        }
        val movedItem = item.copy(rect = spot)
        pages[fromPageIndex] = sourcePage.copy(items = sourcePage.items.filterNot { it.id == itemId })
        pages[targetPageIndex] = targetPage.copy(items = targetPage.items + movedItem)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update { state ->
            val nextToken = (state.pageJumpRequest?.first ?: 0) + 1
            state.copy(
                pageJumpRequest = nextToken to targetPageIndex,
                snackbarMessage = "Movido a página ${targetPageIndex + 1}."
            )
        }
    }

    fun removeDesktopItem(pageIndex: Int, itemId: String) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val removed = page.items.find { it.id == itemId }
        if (removed?.kind == DesktopItemKind.ANDROID_WIDGET && removed.androidWidgetId >= 0) {
            appWidgetBridge.deleteWidgetId(removed.androidWidgetId)
        }
        pages[pageIndex] = page.copy(items = page.items.filterNot { it.id == itemId })
        persistConfig(_uiState.value.config.copy(desktopPages = pages))
        _uiState.update {
            it.copy(
                editingItemId = null,
                stackEditorTarget = null,
                activeFolderId = if (it.activeFolderId == itemId) null else it.activeFolderId
            )
        }
    }

    fun addAppToDesktop(app: InstalledAppInfo, preferredPageIndex: Int = 0) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val targetIdx = preferredPageIndex.coerceIn(0, pages.lastIndex)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(
            pages[targetIdx].items, 1, 1, cfg.gridCols, cfg.gridRows
        )
        var pageToUse = targetIdx
        if (spot == null) {
            for (i in pages.indices) {
                val found = KlotskiLayoutEngine.findFirstAvailableSpot(
                    pages[i].items, 1, 1, cfg.gridCols, cfg.gridRows
                )
                if (found != null) {
                    spot = found
                    pageToUse = i
                    break
                }
            }
        }
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            pageToUse = pages.lastIndex
            spot = GridRect(0, 0, 1, 1)
        }
        val newItem = DesktopItemRecord(
            id = "app_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.APP,
            rect = spot,
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label
        )
        pages[pageToUse] = pages[pageToUse].copy(items = pages[pageToUse].items + newItem)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update {
            it.copy(
                isDrawerOpen = false,
                appPickerTargetPageIndex = null,
                snackbarMessage = "${app.label} añadida al escritorio."
            )
        }
    }

    fun createOrUpdateFolder(
        request: FolderEditorRequest,
        name: String,
        packageNames: List<String>
    ) {
        val cleanName = name.trim().ifBlank { "Carpeta" }
        val cleanPackages = packageNames.distinct()
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val targetIdx = request.pageIndex.coerceIn(0, pages.lastIndex)

        if (request.folderId != null) {
            val page = pages[targetIdx]
            val nextItems = page.items.map { item ->
                if (item.id == request.folderId) {
                    item.copy(label = cleanName, folderPackages = cleanPackages)
                } else item
            }
            pages[targetIdx] = page.copy(items = nextItems)
            persistConfig(cfg.copy(desktopPages = pages))
            _uiState.update {
                it.copy(
                    folderEditorTarget = null,
                    snackbarMessage = "Carpeta \"$cleanName\" actualizada."
                )
            }
            return
        }

        // Convert an existing app tile into a folder in place if sourceAppItemId was provided
        val sourceApp = request.sourceAppItemId?.let { srcId ->
            pages[targetIdx].items.find { it.id == srcId }
        }
        if (sourceApp != null) {
            val converted = DesktopItemRecord(
                id = "folder_${UUID.randomUUID().toString().take(8)}",
                kind = DesktopItemKind.FOLDER,
                rect = sourceApp.rect,
                label = cleanName,
                folderPackages = cleanPackages
            )
            pages[targetIdx] = pages[targetIdx].copy(
                items = pages[targetIdx].items.map { if (it.id == sourceApp.id) converted else it }
            )
            persistConfig(cfg.copy(desktopPages = pages))
            _uiState.update {
                it.copy(
                    folderEditorTarget = null,
                    editingItemId = null,
                    snackbarMessage = "Carpeta \"$cleanName\" creada."
                )
            }
            return
        }

        // Create a brand new folder on target page (or first page with room)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(
            pages[targetIdx].items, 1, 1, cfg.gridCols, cfg.gridRows
        )
        var pageToUse = targetIdx
        if (spot == null) {
            for (i in pages.indices) {
                val found = KlotskiLayoutEngine.findFirstAvailableSpot(
                    pages[i].items, 1, 1, cfg.gridCols, cfg.gridRows
                )
                if (found != null) {
                    spot = found
                    pageToUse = i
                    break
                }
            }
        }
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            pageToUse = pages.lastIndex
            spot = GridRect(0, 0, 1, 1)
        }
        val folderItem = DesktopItemRecord(
            id = "folder_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.FOLDER,
            rect = spot,
            label = cleanName,
            folderPackages = cleanPackages
        )
        pages[pageToUse] = pages[pageToUse].copy(items = pages[pageToUse].items + folderItem)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update {
            it.copy(
                folderEditorTarget = null,
                snackbarMessage = "Carpeta \"$cleanName\" creada."
            )
        }
    }

    fun addNativeWidget(type: NativeWidgetType, pageIndex: Int = 0) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.lastIndex)
        val fitCols = type.defaultCols.coerceAtMost(cfg.gridCols)
        val fitRows = type.defaultRows.coerceAtMost(cfg.gridRows)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, fitCols, fitRows, cfg.gridCols, cfg.gridRows)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 1, cfg.gridCols, cfg.gridRows)
        var targetPage = idx
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            targetPage = pages.lastIndex
            spot = GridRect(0, 0, fitCols, fitRows)
        }
        val item = DesktopItemRecord(
            id = "w_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.NATIVE_WIDGET,
            rect = spot,
            label = type.label,
            widgetType = type
        )
        pages[targetPage] = pages[targetPage].copy(items = pages[targetPage].items + item)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update { it.copy(isWidgetPickerOpen = false, snackbarMessage = "Widget ${type.label} añadido.") }
    }

    fun addWidgetStack(widgets: List<NativeWidgetType>, pageIndex: Int = 0) {
        val unique = widgets.distinct()
        if (unique.size < 2) {
            unique.firstOrNull()?.let { addNativeWidget(it, pageIndex) }
            return
        }
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.lastIndex)
        val desiredCols = unique.maxOf { it.defaultCols }.coerceIn(2, cfg.gridCols)
        val desiredRows = unique.maxOf { it.defaultRows }.coerceIn(1, 2).coerceAtMost(cfg.gridRows)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, desiredCols, desiredRows, cfg.gridCols, cfg.gridRows)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 2, cfg.gridCols, cfg.gridRows)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 1, cfg.gridCols, cfg.gridRows)
        var targetPage = idx
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            targetPage = pages.lastIndex
            spot = GridRect(0, 0, desiredCols, desiredRows)
        }
        val item = DesktopItemRecord(
            id = "ws_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.WIDGET_STACK,
            rect = spot,
            label = "Stack (${unique.size})",
            stackWidgets = unique,
            stackActiveIndex = 0
        )
        pages[targetPage] = pages[targetPage].copy(items = pages[targetPage].items + item)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update {
            it.copy(
                isWidgetPickerOpen = false,
                snackbarMessage = "Stack de ${unique.size} widgets añadido."
            )
        }
    }

    fun addWidgetToStack(pageIndex: Int, itemId: String, widgetType: NativeWidgetType) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = page.items.map { item ->
            if (item.id != itemId) return@map item
            val existingList = when (item.kind) {
                DesktopItemKind.WIDGET_STACK -> item.stackWidgets
                DesktopItemKind.NATIVE_WIDGET -> listOfNotNull(item.widgetType)
                else -> return@map item
            }
            if (widgetType in existingList) return@map item
            val nextList = existingList + widgetType
            item.copy(
                kind = DesktopItemKind.WIDGET_STACK,
                widgetType = null,
                stackWidgets = nextList,
                stackActiveIndex = nextList.lastIndex,
                label = "Stack (${nextList.size})"
            )
        }
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(cfg.copy(desktopPages = pages))
            _uiState.update { it.copy(snackbarMessage = "${widgetType.label} apilado en el bloque.") }
        }
    }

    fun removeWidgetFromStack(pageIndex: Int, itemId: String, stackIndex: Int) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = page.items.map { item ->
            if (item.id != itemId || item.kind != DesktopItemKind.WIDGET_STACK) return@map item
            if (stackIndex !in item.stackWidgets.indices || item.stackWidgets.size <= 1) return@map item
            val nextList = item.stackWidgets.filterIndexed { idx, _ -> idx != stackIndex }
            if (nextList.size == 1) {
                val solo = nextList.first()
                item.copy(
                    kind = DesktopItemKind.NATIVE_WIDGET,
                    widgetType = solo,
                    stackWidgets = emptyList(),
                    stackActiveIndex = 0,
                    label = solo.label
                )
            } else {
                item.copy(
                    stackWidgets = nextList,
                    stackActiveIndex = item.stackActiveIndex.coerceIn(0, nextList.lastIndex),
                    label = "Stack (${nextList.size})"
                )
            }
        }
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(cfg.copy(desktopPages = pages))
        }
    }

    fun addAndroidWidget(appWidgetId: Int, label: String, pageIndex: Int = 0) {
        val cfg = _uiState.value.config
        val pages = cfg.desktopPages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.lastIndex)
        val fitCols = 4.coerceAtMost(cfg.gridCols)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, fitCols, 2, cfg.gridCols, cfg.gridRows)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 2, cfg.gridCols, cfg.gridRows)
        var targetPage = idx
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            targetPage = pages.lastIndex
            spot = GridRect(0, 0, fitCols, 2)
        }
        val item = DesktopItemRecord(
            id = "aw_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.ANDROID_WIDGET,
            rect = spot,
            label = label,
            androidWidgetId = appWidgetId,
            androidWidgetLabel = label
        )
        pages[targetPage] = pages[targetPage].copy(items = pages[targetPage].items + item)
        persistConfig(cfg.copy(desktopPages = pages))
        _uiState.update { it.copy(isWidgetPickerOpen = false, snackbarMessage = "Widget Android añadido.") }
    }

    fun cycleWidgetStack(pageIndex: Int, itemId: String, step: Int = 1) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val nextItems = page.items.map { item ->
            if (item.id == itemId && item.stackWidgets.isNotEmpty()) {
                val nextIdx = (item.stackActiveIndex + step + item.stackWidgets.size) % item.stackWidgets.size
                item.copy(stackActiveIndex = nextIdx)
            } else item
        }
        pages[pageIndex] = page.copy(items = nextItems)
        persistConfig(_uiState.value.config.copy(desktopPages = pages))
    }

    fun toggleDeepFocus() {
        val cfg = _uiState.value.config
        val next = !cfg.deepFocusActive
        persistConfig(cfg.copy(deepFocusActive = next))
        _uiState.update {
            it.copy(snackbarMessage = if (next) "DEEP FOCUS activado." else "DEEP FOCUS finalizado.")
        }
    }

    fun toggleTorch() {
        val state = telemetryEngine.toggleFlashlight()
        _uiState.update { it.copy(isTorchOn = state) }
    }

    fun dispatchMediaKey(keyCode: Int) {
        val ctx = getApplication<Application>()
        val handled = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> mediaBridge.playPause(ctx)
            KeyEvent.KEYCODE_MEDIA_NEXT -> mediaBridge.skipNext(ctx)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> mediaBridge.skipPrevious(ctx)
            else -> false
        }
        if (!handled) {
            telemetryEngine.dispatchMediaControl(keyCode)
        }
        viewModelScope.launch {
            delay(250L)
            mediaBridge.refreshPlaybackState(ctx)
            _uiState.update {
                it.copy(isMusicActive = it.activeMedia.isPlaying || telemetryEngine.isMusicPlaying())
            }
        }
    }

    fun addQuickNote(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val cfg = _uiState.value.config
        val note = CheckableNote("n_${UUID.randomUUID().toString().take(6)}", trimmed, false)
        persistConfig(cfg.copy(quickNotes = listOf(note) + cfg.quickNotes.take(12)))
    }

    fun toggleQuickNote(noteId: String) {
        val cfg = _uiState.value.config
        val updated = cfg.quickNotes.map { if (it.id == noteId) it.copy(done = !it.done) else it }
        persistConfig(cfg.copy(quickNotes = updated))
    }

    fun deleteQuickNote(noteId: String) {
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(quickNotes = cfg.quickNotes.filterNot { it.id == noteId }))
    }

    fun updatePulseQuickNote(text: String) {
        persistConfig(_uiState.value.config.copy(pulseQuickNote = text))
    }

    fun updateManualWeather(weather: WeatherSnapshot) {
        persistConfig(_uiState.value.config.copy(manualWeather = weather))
        _uiState.update { it.copy(isWeatherEditorOpen = false) }
        refreshWeatherLive(weather.city)
    }

    fun setDrawerViewMode(mode: DrawerViewMode) {
        persistConfig(_uiState.value.config.copy(drawerViewMode = mode))
    }

    fun renameDrawerCategory(categoryId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        val cfg = _uiState.value.config
        val updated = cfg.drawerCategories.map {
            if (it.id == categoryId) it.copy(name = trimmed) else it
        }
        persistConfig(cfg.copy(drawerCategories = updated))
    }

    fun createDrawerCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val cfg = _uiState.value.config
        val cat = AppCategory("cat_${UUID.randomUUID().toString().take(6)}", trimmed, emptyList())
        persistConfig(cfg.copy(drawerCategories = cfg.drawerCategories + cat))
    }

    fun setAiProvider(provider: AiProvider) {
        val cfg = _uiState.value.config
        persistConfig(
            cfg.copy(aiConfig = cfg.aiConfig.copy(provider = provider, modelId = provider.defaultModel))
        )
    }

    fun setAiModelId(modelId: String) {
        val cfg = _uiState.value.config
        val normalized = when (cfg.aiConfig.provider) {
            AiProvider.GEMINI -> AiArtDirectorClient.normalizeGeminiModelId(modelId)
            AiProvider.OPENROUTER -> AiArtDirectorClient.normalizeOpenRouterModelId(modelId)
        }
        persistConfig(cfg.copy(aiConfig = cfg.aiConfig.copy(modelId = normalized)))
    }

    fun saveApiKey(rawKey: String) {
        val ok = keyVault.saveApiKey(rawKey)
        refreshVaultStatus()
        _uiState.update {
            it.copy(
                aiStatusMessage = if (ok) "API Key cifrada en Android Keystore." else "Error al cifrar la API Key."
            )
        }
    }

    fun clearApiKey() {
        keyVault.clearApiKey()
        refreshVaultStatus()
        _uiState.update { it.copy(aiStatusMessage = "API Key eliminada. Modo offline activo.") }
    }

    fun testAiConnection() {
        viewModelScope.launch {
            val read = keyVault.readApiKeySafe()
            val key = when (read) {
                is KeyReadResult.Present -> read.apiKey
                KeyReadResult.Empty -> {
                    _uiState.update { it.copy(aiStatusMessage = "Pega tu API Key antes de probar conexión.") }
                    return@launch
                }
                is KeyReadResult.Invalidated -> {
                    refreshVaultStatus()
                    _uiState.update { it.copy(aiStatusMessage = read.reason) }
                    return@launch
                }
            }
            val aiCfg = _uiState.value.config.aiConfig
            _uiState.update { it.copy(isAiBusy = true, aiStatusMessage = "Probando conexión HTTPS...") }
            val result = aiClient.testConnection(aiCfg.provider, aiCfg.modelId, key)
            _uiState.update {
                it.copy(
                    isAiBusy = false,
                    aiStatusMessage = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "Error de conexión." }
                    )
                )
            }
        }
    }

    fun generateThemeWithAi(brief: String, referenceImageUri: Uri? = null) {
        viewModelScope.launch {
            val read = keyVault.readApiKeySafe()
            if (read is KeyReadResult.Invalidated) {
                refreshVaultStatus()
                _uiState.update { it.copy(aiStatusMessage = read.reason) }
                return@launch
            }
            val key = (read as? KeyReadResult.Present)?.apiKey
            if (key.isNullOrBlank()) {
                if (referenceImageUri != null) {
                    clonePaletteOfflineFromPhoto(referenceImageUri)
                } else {
                    _uiState.update {
                        it.copy(aiStatusMessage = "Sin API Key: selecciona una captura para clonar paleta localmente con Palette.")
                    }
                }
                return@launch
            }
            val aiCfg = _uiState.value.config.aiConfig
            _uiState.update { it.copy(isAiBusy = true, aiStatusMessage = "Director de Arte componiendo tema total...") }
            val base64Img = referenceImageUri?.let { encodeImageToBase64(it) }
            val res = aiClient.generateTotalTheme(aiCfg.provider, aiCfg.modelId, key, brief, base64Img)
            res.fold(
                onSuccess = { blueprint ->
                    applyAiThemeBlueprint(blueprint, referenceImageUri?.toString(), recordInHistory = true)
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            lastAiBlueprint = blueprint,
                            aiStatusMessage = "Tema '${blueprint.themeName}' aplicado y guardado en historial."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            aiStatusMessage = err.message ?: "No se pudo generar el tema."
                        )
                    }
                }
            )
        }
    }

    fun clonePaletteOfflineFromPhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiBusy = true, aiStatusMessage = "Analizando paleta local con Palette...") }
            val res = offlinePalette.clonePaletteFromImageUri(uri)
            res.fold(
                onSuccess = { blueprint ->
                    applyAiThemeBlueprint(blueprint, uri.toString(), recordInHistory = true)
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            lastAiBlueprint = blueprint,
                            aiStatusMessage = "Paleta clonada localmente y auditada."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            aiStatusMessage = err.message ?: "Error leyendo imagen."
                        )
                    }
                }
            )
        }
    }

    fun applyHistoryBlueprint(blueprint: AiThemeBlueprint) {
        viewModelScope.launch {
            applyAiThemeBlueprint(blueprint, wallpaperUri = null, recordInHistory = false)
            _uiState.update {
                it.copy(
                    lastAiBlueprint = blueprint,
                    snackbarMessage = "Tema '${blueprint.themeName}' aplicado desde historial."
                )
            }
        }
    }

    internal suspend fun applyAiThemeBlueprint(
        blueprint: AiThemeBlueprint,
        wallpaperUri: String?,
        recordInHistory: Boolean = true
    ) {
        val current = _uiState.value.config
        preferencesStore.savePreThemeBackup(current)
        val (updated, audit) = buildAppliedBlueprintState(
            current = current,
            blueprint = blueprint,
            wallpaperUri = wallpaperUri,
            recordInHistory = recordInHistory
        )
        iconPipeline.clearCache()
        persistConfig(updated)
        _uiState.update { it.copy(lastAiBlueprint = blueprint, lastAuditReport = audit) }
    }

    companion object {
        fun buildAppliedBlueprintState(
            current: LauncherConfig,
            blueprint: AiThemeBlueprint,
            wallpaperUri: String? = null,
            recordInHistory: Boolean = true
        ): Pair<LauncherConfig, ContrastAuditReport> {
            val rawSpec = CustomThemeSpec(
                backgroundHex = blueprint.backgroundHex,
                surfaceHex = blueprint.surfaceHex,
                accentHex = blueprint.accentHex,
                secondaryAccentHex = blueprint.secondaryAccentHex,
                fontFamilyOverride = blueprint.fontFamily,
                backdropPatternOverride = blueprint.backdropPattern,
                cardCornerRadiusDp = blueprint.cardCornerRadiusDp.coerceIn(0, 28),
                cardBorderWidthDp = blueprint.cardBorderWidthDp.coerceIn(0f, 3f),
                customWallpaperUri = wallpaperUri,
                useSystemWallpaper = false
            )
            val resolved = resolveThemePalette(blueprint.basePreset, rawSpec)
            val (audit, polishedSpec) = ContrastAuditor.auditAndPolish(resolved, rawSpec)
            val mappedTypography = when (blueprint.fontFamily) {
                AiFontChoice.SILKSCREEN -> TypographyMode.DOT_MATRIX
                AiFontChoice.JETBRAINS_MONO -> TypographyMode.MONO_TECH
                AiFontChoice.SPACE_GROTESK, AiFontChoice.PLUS_JAKARTA -> TypographyMode.GEOMETRIC
            }
            val nextIconStyle = when (blueprint.iconStyleMode) {
                AiIconStyleMode.COLOR -> current.iconStyle.copy(
                    shape = blueprint.iconShape,
                    monochromeMode = false,
                    outlineWhiteMode = false
                )
                AiIconStyleMode.MONOCHROME -> current.iconStyle.copy(
                    shape = blueprint.iconShape,
                    monochromeMode = true,
                    outlineWhiteMode = false
                )
                AiIconStyleMode.OUTLINE -> current.iconStyle.copy(
                    shape = blueprint.iconShape,
                    monochromeMode = false,
                    outlineWhiteMode = true
                )
            }
            val nextHistory = if (recordInHistory) {
                (listOf(blueprint) + current.aiThemeHistory.filterNot { it.id == blueprint.id }).take(5)
            } else {
                current.aiThemeHistory
            }
            val updated = current.copy(
                activeThemeId = blueprint.basePreset,
                typographyMode = mappedTypography,
                customTheme = polishedSpec,
                iconStyle = nextIconStyle,
                aiThemeHistory = nextHistory
            )
            return updated to audit
        }
    }

    fun runVisualAuditAndPolish() {
        val state = _uiState.value
        val (report, polishedSpec) = ContrastAuditor.auditAndPolish(state.palette, state.config.customTheme)
        val updated = state.config.copy(
            customTheme = polishedSpec,
            statusBarMode = if (state.config.statusBarMode == StatusBarContrastMode.AUTO) {
                StatusBarContrastMode.AUTO
            } else {
                report.recommendedStatusBar
            }
        )
        persistConfig(updated)
        _uiState.update {
            it.copy(
                lastAuditReport = report,
                snackbarMessage = if (report.autoFixesApplied.isEmpty()) {
                    "Auditoría WCAG AA superada (>= 4.5:1)."
                } else {
                    "Pantalla pulida: ${report.autoFixesApplied.size} ajustes aplicados."
                }
            )
        }
    }

    fun exportBackupJson(): String = preferencesStore.exportJson(_uiState.value.config)

    fun importBackupJson(json: String) {
        val result = preferencesStore.parseImportJson(json)
        result.fold(
            onSuccess = { snapshot ->
                iconPipeline.clearCache()
                persistConfig(snapshot.config)
                _uiState.update { it.copy(snackbarMessage = "Respaldo .json importado correctamente.") }
            },
            onFailure = { err ->
                _uiState.update { it.copy(snackbarMessage = err.message ?: "JSON inválido.") }
            }
        )
    }

    private suspend fun encodeImageToBase64(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(bmp, 512, 512, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }
}
