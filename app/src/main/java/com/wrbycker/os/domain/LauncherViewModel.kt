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
import com.wrbycker.os.core.theme.ResolvedThemePalette
import com.wrbycker.os.core.theme.resolveThemePalette
import com.wrbycker.os.data.LauncherPreferencesStore
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBundle
import com.wrbycker.os.domain.model.AppCategory
import com.wrbycker.os.domain.model.CalendarEventInfo
import com.wrbycker.os.domain.model.CheckableNote
import com.wrbycker.os.domain.model.ContrastAuditReport
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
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
import com.wrbycker.os.engine.ActiveMediaSnapshot
import com.wrbycker.os.engine.AppCatalogEngine
import com.wrbycker.os.engine.AppWidgetHostBridge
import com.wrbycker.os.engine.DefaultMediaNotificationsBridge
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.engine.MediaNotificationsBridge
import com.wrbycker.os.engine.OpenMeteoWeatherClient
import com.wrbycker.os.engine.RssFeedEngine
import com.wrbycker.os.engine.SystemTelemetryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

data class LauncherUiState(
    val config: LauncherConfig = LauncherConfig(),
    val palette: ResolvedThemePalette = resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, CustomThemeSpec()),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val iconPacks: List<IconPackInfo> = emptyList(),
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val nextCalendarEvent: CalendarEventInfo? = null,
    val hasCalendarPermission: Boolean = false,
    val isTorchOn: Boolean = false,
    val isMusicActive: Boolean = false,
    val activeMedia: ActiveMediaSnapshot = ActiveMediaSnapshot(),
    val badgeCounts: Map<String, Int> = emptyMap(),
    val isNotificationAccessGranted: Boolean = false,
    val rssHeadlines: List<RssHeadline> = emptyList(),
    val isRefreshingRss: Boolean = false,
    val isDrawerOpen: Boolean = false,
    val isStudioOpen: Boolean = false,
    val isWidgetPickerOpen: Boolean = false,
    val isWeatherEditorOpen: Boolean = false,
    val activeFolderId: String? = null,
    val editingItemId: String? = null,
    val editingIconPackage: String? = null,
    val hasPreThemeBackup: Boolean = false,
    val hasStoredApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val aiStatusMessage: String? = null,
    val isAiBusy: Boolean = false,
    val lastAiBundle: AiThemeBundle? = null,
    val lastAuditReport: ContrastAuditReport? = null,
    val snackbarMessage: String? = null,
    val homeResetToken: Int = 0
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

    private var hasUserMutatedConfig = false

    private fun observePreferences() {
        viewModelScope.launch {
            val saved = preferencesStore.configFlow.first()
            if (!hasUserMutatedConfig) {
                val resolved = resolveThemePalette(saved.activeThemeId, saved.customTheme)
                _uiState.update { state ->
                    state.copy(config = saved, palette = resolved)
                }
            }
        }
        viewModelScope.launch {
            preferencesStore.hasPreThemeBackupFlow.collect { hasBackup ->
                _uiState.update { it.copy(hasPreThemeBackup = hasBackup) }
            }
        }
    }

    private fun observeMediaAndNotifications() {
        mediaBridge.refreshAccessState(getApplication())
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
        viewModelScope.launch {
            mediaBridge.isListenerGranted.collect { granted ->
                _uiState.update { it.copy(isNotificationAccessGranted = granted) }
            }
        }
    }

    private fun startTelemetryTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(20_000L)
                refreshTelemetryAndCalendar()
            }
        }
    }

    fun onStartLauncher() {
        appWidgetBridge.startListening()
    }

    fun onResumeLauncher() {
        mediaBridge.refreshAccessState(getApplication())
        refreshTelemetryAndCalendar()
    }

    fun onStopLauncher() {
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

    fun openNotificationAccessSettings() {
        mediaBridge.openNotificationAccessSettings(getApplication())
    }

    fun refreshAppsAndPacks() {
        viewModelScope.launch {
            val apps = appCatalog.loadInstalledApps()
            val packs = appCatalog.loadInstalledIconPacks()
            _uiState.update { it.copy(installedApps = apps, iconPacks = packs) }

            val current = _uiState.value.config
            var updated = current
            if (current.dockConfig.slots.isEmpty() && apps.isNotEmpty()) {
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
        val resolved = resolveThemePalette(newConfig.activeThemeId, newConfig.customTheme)
        _uiState.update { it.copy(config = newConfig, palette = resolved) }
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
                editingItemId = null
            )
        }
    }

    fun openStudio(open: Boolean) {
        _uiState.update {
            it.copy(
                isStudioOpen = open,
                isDrawerOpen = if (open) false else it.isDrawerOpen,
                editingItemId = null
            )
        }
    }

    fun openWidgetPicker(open: Boolean) {
        _uiState.update { it.copy(isWidgetPickerOpen = open, editingItemId = null) }
    }

    fun openWeatherEditor(open: Boolean) {
        _uiState.update { it.copy(isWeatherEditorOpen = open) }
    }

    fun openFolder(folderId: String?) {
        _uiState.update { it.copy(activeFolderId = folderId) }
    }

    fun setEditingItem(itemId: String?) {
        _uiState.update { it.copy(editingItemId = itemId) }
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
                iconPipeline.clearCache()
                _uiState.update { it.copy(snackbarMessage = "Respaldo anterior restaurado.") }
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
        persistConfig(_uiState.value.config.copy(typographyMode = mode))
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

    fun setDockStyle(style: DockStyle) {
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(dockConfig = cfg.dockConfig.copy(style = style)))
    }

    fun setDockSlotCount(count: Int) {
        val clamped = count.coerceIn(4, 5)
        val cfg = _uiState.value.config
        val apps = _uiState.value.installedApps
        val currentSlots = cfg.dockConfig.slots.toMutableList()
        while (currentSlots.size < clamped && apps.isNotEmpty()) {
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

    fun clearIconOverride(packageName: String) {
        updateIconStyle { style ->
            style.copy(overrides = style.overrides - packageName)
        }
        _uiState.update { it.copy(editingIconPackage = null) }
    }

    fun resizeDesktopItem(pageIndex: Int, itemId: String, edge: ResizeEdge, delta: Int) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = KlotskiLayoutEngine.resizeItem(page.items, itemId, edge, delta)
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(_uiState.value.config.copy(desktopPages = pages))
        }
    }

    fun moveDesktopItem(pageIndex: Int, itemId: String, col: Int, row: Int) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return
        val updatedItems = KlotskiLayoutEngine.moveItem(page.items, itemId, col, row)
        if (updatedItems != page.items) {
            pages[pageIndex] = page.copy(items = updatedItems)
            persistConfig(_uiState.value.config.copy(desktopPages = pages))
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
        _uiState.update { it.copy(editingItemId = null) }
    }

    fun addAppToDesktop(app: InstalledAppInfo, preferredPageIndex: Int = 0) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val targetIdx = preferredPageIndex.coerceIn(0, pages.lastIndex)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[targetIdx].items, 1, 1)
        var pageToUse = targetIdx
        if (spot == null) {
            for (i in pages.indices) {
                val found = KlotskiLayoutEngine.findFirstAvailableSpot(pages[i].items, 1, 1)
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
        persistConfig(_uiState.value.config.copy(desktopPages = pages))
        _uiState.update { it.copy(isDrawerOpen = false, snackbarMessage = "${app.label} añadida al escritorio.") }
    }

    fun addNativeWidget(type: NativeWidgetType, pageIndex: Int = 0) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.lastIndex)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, type.defaultCols, type.defaultRows)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 1)
        var targetPage = idx
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            targetPage = pages.lastIndex
            spot = GridRect(0, 0, type.defaultCols, type.defaultRows)
        }
        val item = DesktopItemRecord(
            id = "w_${UUID.randomUUID().toString().take(8)}",
            kind = DesktopItemKind.NATIVE_WIDGET,
            rect = spot,
            label = type.label,
            widgetType = type
        )
        pages[targetPage] = pages[targetPage].copy(items = pages[targetPage].items + item)
        persistConfig(_uiState.value.config.copy(desktopPages = pages))
        _uiState.update { it.copy(isWidgetPickerOpen = false, snackbarMessage = "Widget ${type.label} añadido.") }
    }

    fun addAndroidWidget(appWidgetId: Int, label: String, pageIndex: Int = 0) {
        val pages = _uiState.value.config.desktopPages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.lastIndex)
        var spot = KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 4, 2)
            ?: KlotskiLayoutEngine.findFirstAvailableSpot(pages[idx].items, 2, 2)
        var targetPage = idx
        if (spot == null) {
            pages += com.wrbycker.os.domain.model.DesktopPage(id = "page_${pages.size + 1}")
            targetPage = pages.lastIndex
            spot = GridRect(0, 0, 4, 2)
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
        persistConfig(_uiState.value.config.copy(desktopPages = pages))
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
        val handledBySession = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> mediaBridge.playPause()
            KeyEvent.KEYCODE_MEDIA_NEXT -> mediaBridge.skipNext()
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> mediaBridge.skipPrevious()
            else -> false
        }
        if (!handledBySession) {
            telemetryEngine.dispatchMediaControl(keyCode)
        }
        viewModelScope.launch {
            delay(250L)
            mediaBridge.refreshAccessState(getApplication())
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
        val trimmed = modelId.trim()
        if (trimmed.isBlank()) return
        val cfg = _uiState.value.config
        persistConfig(cfg.copy(aiConfig = cfg.aiConfig.copy(modelId = trimmed)))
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
                onSuccess = { bundle ->
                    applyAiThemeBundle(bundle, referenceImageUri?.toString())
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            lastAiBundle = bundle,
                            aiStatusMessage = "Tema '${bundle.themeName}' generado y auditado."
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
                onSuccess = { bundle ->
                    applyAiThemeBundle(bundle, uri.toString())
                    _uiState.update {
                        it.copy(
                            isAiBusy = false,
                            lastAiBundle = bundle,
                            aiStatusMessage = "Paleta clonada en modo sin API y auditada."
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

    private suspend fun applyAiThemeBundle(bundle: AiThemeBundle, wallpaperUri: String?) {
        val current = _uiState.value.config
        preferencesStore.savePreThemeBackup(current)
        val rawSpec = CustomThemeSpec(
            backgroundHex = bundle.backgroundHex,
            surfaceHex = bundle.surfaceHex,
            accentHex = bundle.accentHex,
            secondaryAccentHex = bundle.secondaryAccentHex,
            customWallpaperUri = wallpaperUri,
            useSystemWallpaper = false
        )
        val resolved = resolveThemePalette(bundle.basePreset, rawSpec)
        val (audit, polishedSpec) = ContrastAuditor.auditAndPolish(resolved, rawSpec)
        val updated = current.copy(
            activeThemeId = bundle.basePreset,
            customTheme = polishedSpec,
            iconStyle = current.iconStyle.copy(
                shape = bundle.iconShape,
                monochromeMode = bundle.monochromeIcons
            )
        )
        iconPipeline.clearCache()
        persistConfig(updated)
        _uiState.update { it.copy(lastAuditReport = audit) }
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
