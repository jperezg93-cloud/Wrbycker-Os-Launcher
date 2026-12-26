package com.wrbycker.os.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.wrbycker.os.core.theme.CuratedWrbyckerSwatches
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.SystemBarsLuminanceEffect
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.core.theme.basePaletteForPreset
import com.wrbycker.os.core.theme.parseHexColorOrNull
import com.wrbycker.os.core.theme.pickHighContrastForeground
import com.wrbycker.os.core.theme.toHexString
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.PoledShieldPolicy
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBlueprint
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.DockStyle
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.IconStyleConfig
import com.wrbycker.os.domain.model.PoledConfig
import com.wrbycker.os.domain.model.StatusBarContrastMode
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.TypographyMode

private val StudioTabs = listOf("Temas", "AI Studio", "Diseño", "Acerca de")

@Composable
fun WrbyckerStudioScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onSelectTheme: (ThemePresetId) -> Unit,
    onRestoreBackup: () -> Unit,
    onUpdateCustomTheme: (CustomThemeSpec) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onSetTypography: (TypographyMode) -> Unit,
    onSetStatusBarMode: (StatusBarContrastMode) -> Unit,
    onSetPulseEnabled: (Boolean) -> Unit,
    onSetGridCols: (Int) -> Unit,
    onSetGridRows: (Int) -> Unit,
    onSetDockStyle: (DockStyle) -> Unit,
    onSetDockSlotCount: (Int) -> Unit,
    onSetShowSearchBar: (Boolean) -> Unit,
    onSetShowSwipeIndicators: (Boolean) -> Unit,
    onAddDesktopPage: () -> Unit,
    onRemoveDesktopPage: () -> Unit,
    onUpdateIconStyle: ((IconStyleConfig) -> IconStyleConfig) -> Unit,
    onRefreshIconPacks: () -> Unit,
    onPickAppToCustomizeIcon: () -> Unit,
    onUpdatePoled: (PoledConfig) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onSelectAiProvider: (AiProvider) -> Unit,
    onUpdateAiModelId: (String) -> Unit,
    onOpenAiKeyPage: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestAiConnection: () -> Unit,
    onGenerateThemeWithAi: (String) -> Unit,
    onApplyHistoryBlueprint: (AiThemeBlueprint) -> Unit,
    onPickScreenshotForPalette: () -> Unit,
    onRunVisualAudit: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    isDefaultLauncher: Boolean = false,
    onOpenDefaultLauncherSettings: () -> Unit = {},
    onOpenAppPermissionsSettings: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit
) {
    BackHandler { onClose() }

    val palette = LocalWrbyckerPalette.current
    var selectedTab by remember { mutableIntStateOf(0) }

    SystemBarsLuminanceEffect(
        visibleBackgroundColor = palette.background,
        contrastMode = state.config.statusBarMode
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            )
            .navigationBarsPadding()
            .imePadding()
            .testTag("wrbycker_studio_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.studio_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onBackground
                )
                Text(
                    text = "wrbycker OS · Control Total",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceMuted
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenWidgetPicker) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = "Añadir widgets",
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar Studio",
                        tint = palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Pill tabs with safe horizontal margins (zero truncation)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            items(StudioTabs.indices.toList()) { idx ->
                val active = selectedTab == idx
                Surface(
                    onClick = { selectedTab = idx },
                    shape = RoundedCornerShape(50),
                    color = if (active) palette.primaryAccent else palette.cardSurface,
                    modifier = Modifier.testTag("studio_tab_$idx")
                ) {
                    Text(
                        text = StudioTabs[idx],
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) palette.onAccent else palette.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item(key = "themes_section") {
                        ThemesAndHexSection(
                            state = state,
                            onSelectTheme = onSelectTheme,
                            onRestoreBackup = onRestoreBackup,
                            onUpdateCustomTheme = onUpdateCustomTheme,
                            onPickCustomWallpaper = onPickCustomWallpaper,
                            onSetTypography = onSetTypography
                        )
                    }
                }

                1 -> {
                    item(key = "ai_studio_section") {
                        AiStudioSection(
                            state = state,
                            onSelectProvider = onSelectAiProvider,
                            onUpdateModelId = onUpdateAiModelId,
                            onOpenAiStudioKeyPage = onOpenAiKeyPage,
                            onSaveApiKey = onSaveApiKey,
                            onClearApiKey = onClearApiKey,
                            onTestConnection = onTestAiConnection,
                            onGenerateThemeWithAi = onGenerateThemeWithAi,
                            onApplyHistoryBlueprint = onApplyHistoryBlueprint,
                            onRevertToPreviousTheme = onRestoreBackup,
                            onPickScreenshotForPalette = onPickScreenshotForPalette,
                            onRunVisualAudit = onRunVisualAudit
                        )
                    }
                }

                2 -> {
                    item(key = "layout_design_section") {
                        DesignAndIconsSection(
                            state = state,
                            onSetStatusBarMode = onSetStatusBarMode,
                            onSetPulseEnabled = onSetPulseEnabled,
                            onSetGridCols = onSetGridCols,
                            onSetGridRows = onSetGridRows,
                            onSetDockStyle = onSetDockStyle,
                            onSetDockSlotCount = onSetDockSlotCount,
                            onSetShowSearchBar = onSetShowSearchBar,
                            onSetShowSwipeIndicators = onSetShowSwipeIndicators,
                            onAddDesktopPage = onAddDesktopPage,
                            onRemoveDesktopPage = onRemoveDesktopPage,
                            onUpdateIconStyle = onUpdateIconStyle,
                            onRefreshIconPacks = onRefreshIconPacks,
                            onPickAppToCustomizeIcon = onPickAppToCustomizeIcon
                        )
                    }
                }

                3 -> {
                    item(key = "play_store_compliance") {
                        PlayStoreComplianceSection(
                            isDefaultLauncher = isDefaultLauncher,
                            hasCalendarPermission = state.hasCalendarPermission,
                            onOpenDefaultLauncherSettings = onOpenDefaultLauncherSettings,
                            onOpenAppPermissionsSettings = onOpenAppPermissionsSettings,
                            onOpenExternalUrl = onOpenExternalUrl
                        )
                    }
                    item(key = "system_poled_backup") {
                        PoledAndBackupSection(
                            state = state,
                            onUpdatePoled = onUpdatePoled,
                            onExportJson = onExportJson,
                            onImportJson = onImportJson
                        )
                    }
                    item(key = "wrbycker_signature_about") {
                        WrbyckerOfficialSignatureCard(onOpenExternalUrl = onOpenExternalUrl)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemesAndHexSection(
    state: LauncherUiState,
    onSelectTheme: (ThemePresetId) -> Unit,
    onRestoreBackup: () -> Unit,
    onUpdateCustomTheme: (CustomThemeSpec) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onSetTypography: (TypographyMode) -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    var bgHex by remember(state.palette.background) { mutableStateOf(state.palette.background.toHexString()) }
    var cardHex by remember(state.palette.cardSurface) { mutableStateOf(state.palette.cardSurface.toHexString()) }
    var accentHex by remember(state.palette.primaryAccent) { mutableStateOf(state.palette.primaryAccent.toHexString()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val outlinedContentColor = if (palette.isDark) WrbyckerBrand.Porcelain else palette.onSurface
        val outlinedIconTint = if (palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent
        val outlinedBorder = BorderStroke(
            1.dp,
            if (palette.isDark) WrbyckerBrand.Mint.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.50f)
        )

        if (state.hasPreThemeBackup) {
            OutlinedButton(
                onClick = onRestoreBackup,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                border = outlinedBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("restore_backup_button")
            ) {
                Icon(
                    Icons.Default.Restore,
                    contentDescription = null,
                    tint = outlinedIconTint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Restaurar respaldo previo al último cambio")
            }
        }

        // 6 Signature Themes
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("6 TEMAS FIRMA (1 TOQUE)", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                ThemePresetId.entries.forEach { preset ->
                    val preview = remember(preset) { basePaletteForPreset(preset) }
                    val selected = state.config.activeThemeId == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(preview.background)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) preview.primaryAccent else preview.borderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectTheme(preset) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("theme_preset_${preset.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = preview.onBackground
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = preview.onBackground.copy(alpha = 0.75f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(preview.primaryAccent))
                            Box(Modifier.size(16.dp).clip(CircleShape).background(preview.secondaryAccent))
                        }
                    }
                }

                OutlinedButton(
                    onClick = onPickCustomWallpaper,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                    border = outlinedBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pick_custom_wallpaper_button")
                ) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = null,
                        tint = outlinedIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Elegir foto propia como Wallpaper")
                }
            }
        }

        // Color Editor: Curated + HEX #RRGGBB
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("EDITOR DE COLOR (#RRGGBB)", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("curated_swatches_grid")
                ) {
                    CuratedWrbyckerSwatches.chunked(2).forEach { rowSwatches ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSwatches.forEach { swatch ->
                                val bg = parseHexColorOrNull(swatch.backgroundHex) ?: WrbyckerBrand.PoledDeep
                                val acc = parseHexColorOrNull(swatch.accentHex) ?: WrbyckerBrand.Violet
                                val labelColor = pickHighContrastForeground(bg)
                                val chipTag = "swatch_chip_${swatch.name.lowercase().replace(" ", "_")}"
                                Surface(
                                    onClick = {
                                        bgHex = swatch.backgroundHex
                                        cardHex = swatch.surfaceHex
                                        accentHex = swatch.accentHex
                                        onUpdateCustomTheme(
                                            state.config.customTheme.copy(
                                                backgroundHex = swatch.backgroundHex,
                                                surfaceHex = swatch.surfaceHex,
                                                accentHex = swatch.accentHex,
                                                secondaryAccentHex = swatch.secondaryHex
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = bg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag(chipTag)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, acc, RoundedCornerShape(16.dp))
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(Modifier.size(12.dp).clip(CircleShape).background(acc))
                                        Text(
                                            text = swatch.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = labelColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowSwatches.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bgHex,
                        onValueChange = { bgHex = it },
                        label = { Text("Fondo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cardHex,
                        onValueChange = { cardHex = it },
                        label = { Text("Tarjeta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = accentHex,
                        onValueChange = { accentHex = it },
                        label = { Text("Acento") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        onUpdateCustomTheme(
                            state.config.customTheme.copy(
                                backgroundHex = parseHexColorOrNull(bgHex)?.toHexString(),
                                surfaceHex = parseHexColorOrNull(cardHex)?.toHexString(),
                                accentHex = parseHexColorOrNull(accentHex)?.toHexString()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aplicar colores HEX")
                }
            }
        }

        // Local Typography
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("TIPOGRAFÍA LOCAL (OFFLINE)", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TypographyMode.entries.forEach { mode ->
                        val active = state.config.typographyMode == mode
                        Surface(
                            onClick = { onSetTypography(mode) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) palette.onAccent else palette.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignAndIconsSection(
    state: LauncherUiState,
    onSetStatusBarMode: (StatusBarContrastMode) -> Unit,
    onSetPulseEnabled: (Boolean) -> Unit,
    onSetGridCols: (Int) -> Unit,
    onSetGridRows: (Int) -> Unit,
    onSetDockStyle: (DockStyle) -> Unit,
    onSetDockSlotCount: (Int) -> Unit,
    onSetShowSearchBar: (Boolean) -> Unit,
    onSetShowSwipeIndicators: (Boolean) -> Unit,
    onAddDesktopPage: () -> Unit,
    onRemoveDesktopPage: () -> Unit,
    onUpdateIconStyle: ((IconStyleConfig) -> IconStyleConfig) -> Unit,
    onRefreshIconPacks: () -> Unit,
    onPickAppToCustomizeIcon: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val outlinedContentColor = if (palette.isDark) WrbyckerBrand.Porcelain else palette.onSurface
    val outlinedBorder = BorderStroke(
        1.dp,
        if (palette.isDark) WrbyckerBrand.Mint.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.50f)
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("studio_design_section")
    ) {
        // Desktop Grid Dimensions (4/5 columns x 5/6/7 rows)
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("CUADRÍCULA DEL ESCRITORIO", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)

                Text(
                    text = "Columnas (${state.config.gridCols})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 5).forEach { cols ->
                        val active = state.config.gridCols == cols
                        Surface(
                            onClick = { onSetGridCols(cols) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("grid_cols_$cols")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$cols columnas",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) palette.onAccent else palette.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Filas (${state.config.gridRows})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 6, 7).forEach { rows ->
                        val active = state.config.gridRows == rows
                        Surface(
                            onClick = { onSetGridRows(rows) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("grid_rows_$rows")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$rows filas",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) palette.onAccent else palette.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Icon Engine: Style (Color / Monocromo AMOLED / Contorno), Shape (Círculo / Squircle / Cuadrado redondeado), Size, Show Labels
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ESTILO Y FORMA DE ÍCONOS", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)

                val isOutline = state.config.iconStyle.outlineWhiteMode
                val isMono = !isOutline && state.config.iconStyle.monochromeMode
                val isColor = !isOutline && !isMono

                Text("Estilo de ícono", style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                val styleOptions = listOf(
                    Triple("Color", isColor, "icon_style_color") to {
                        onUpdateIconStyle { it.copy(monochromeMode = false, outlineWhiteMode = false) }
                    },
                    Triple("Monocromo AMOLED", isMono, "icon_style_monochrome") to {
                        onUpdateIconStyle { it.copy(monochromeMode = true, outlineWhiteMode = false) }
                    },
                    Triple("Contorno", isOutline, "icon_style_outline") to {
                        onUpdateIconStyle { it.copy(monochromeMode = false, outlineWhiteMode = true) }
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(styleOptions[0], styleOptions[2]).forEach { (meta, onClick) ->
                            val (label, active, tag) = meta
                            Surface(
                                onClick = onClick,
                                shape = RoundedCornerShape(50),
                                color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(tag)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) palette.onAccent else palette.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    val (monoLabel, monoActive, monoTag) = styleOptions[1].first
                    Surface(
                        onClick = styleOptions[1].second,
                        shape = RoundedCornerShape(50),
                        color = if (monoActive) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(monoTag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = monoLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (monoActive) palette.onAccent else palette.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text("Forma de ícono", style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                val topRowShapes = listOf(
                    IconShapeType.CIRCLE,
                    IconShapeType.SQUIRCLE,
                    IconShapeType.HEXAGON
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        topRowShapes.forEach { shape ->
                            val active = state.config.iconStyle.shape == shape
                            Surface(
                                onClick = { onUpdateIconStyle { it.copy(shape = shape) } },
                                shape = RoundedCornerShape(50),
                                color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("icon_shape_${shape.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = shape.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) palette.onAccent else palette.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    val roundedSquareActive = state.config.iconStyle.shape == IconShapeType.ROUNDED_SQUARE
                    Surface(
                        onClick = { onUpdateIconStyle { it.copy(shape = IconShapeType.ROUNDED_SQUARE) } },
                        shape = RoundedCornerShape(50),
                        color = if (roundedSquareActive) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("icon_shape_rounded_square")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = IconShapeType.ROUNDED_SQUARE.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (roundedSquareActive) palette.onAccent else palette.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = "Tamaño de íconos: ${(state.config.iconStyle.iconScale * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
                Slider(
                    value = state.config.iconStyle.iconScale,
                    onValueChange = { scale -> onUpdateIconStyle { it.copy(iconScale = scale) } },
                    valueRange = 0.75f..1.25f,
                    modifier = Modifier.testTag("icon_scale_slider")
                )

                StudioToggleRow(
                    title = "Mostrar nombres de apps",
                    subtitle = "Muestra u oculta las etiquetas debajo de los íconos",
                    checked = state.config.iconStyle.showLabels,
                    onCheckedChange = { checked -> onUpdateIconStyle { it.copy(showLabels = checked) } },
                    testTag = "toggle_show_app_labels"
                )

                HorizontalDivider(color = palette.borderColor)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ICON PACKS EXTERNOS (ADW / NOVA / TESLACOIL)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRefreshIconPacks,
                        modifier = Modifier.testTag("refresh_icon_packs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Buscar Icon Packs instalados",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("external_icon_packs_row")
                ) {
                    item(key = "pack_system") {
                        val active = state.config.iconStyle.iconPackPackage == null
                        Surface(
                            onClick = { onUpdateIconStyle { it.copy(iconPackPackage = null) } },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("icon_pack_system")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = "Sistema",
                                    color = if (active) palette.onAccent else palette.onSurface
                                )
                            }
                        }
                    }
                    items(state.iconPacks, key = { it.packageName }) { pack ->
                        val active = state.config.iconStyle.iconPackPackage == pack.packageName
                        Surface(
                            onClick = { onUpdateIconStyle { it.copy(iconPackPackage = pack.packageName) } },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = pack.label,
                                    color = if (active) palette.onAccent else palette.onSurface
                                )
                            }
                        }
                    }
                }

                if (state.iconPacks.isEmpty()) {
                    Text(
                        text = "Instala cualquier Icon Pack compatible (ADW, Nova o Teslacoil) y toca actualizar para aplicarlo automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted
                    )
                }

                OutlinedButton(
                    onClick = onPickAppToCustomizeIcon,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                    border = outlinedBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("design_customize_app_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = if (palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Foto o ícono propio por app (Photo Picker)")
                }
            }
        }

        // Dock Customization, Search Bar & Swipe Indicators
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("DOCK, BÚSQUEDA Y GESTOS", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                Text("Apps en Dock", style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 5).forEach { count ->
                        val active = state.config.dockConfig.slotCount == count
                        Surface(
                            onClick = { onSetDockSlotCount(count) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dock_slots_$count")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$count apps",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) palette.onAccent else palette.onSurface
                                )
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DockStyle.entries) { style ->
                        val active = state.config.dockConfig.style == style
                        Surface(
                            onClick = { onSetDockStyle(style) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = style.label,
                                    color = if (active) palette.onAccent else palette.onSurface
                                )
                            }
                        }
                    }
                }

                StudioToggleRow(
                    title = "Mostrar barra de búsqueda",
                    subtitle = "Barra inferior al alcance del pulgar con búsqueda rápida y calculadora",
                    checked = state.config.dockConfig.showSearchBar,
                    onCheckedChange = onSetShowSearchBar,
                    testTag = "toggle_show_search_bar"
                )
                StudioToggleRow(
                    title = "Indicadores de gesto swipe",
                    subtitle = "Línea sutil bajo cada ícono del dock con app secundaria al deslizar arriba",
                    checked = state.config.dockConfig.showSwipeIndicators,
                    onCheckedChange = onSetShowSwipeIndicators,
                    testTag = "toggle_show_swipe_indicators"
                )
            }
        }

        // Pages Manager, Pulse -1 & Status Bar Polarity
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PÁGINAS, PULSE (-1) Y BARRA DE ESTADO", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Páginas de inicio: ${state.config.desktopPages.size}",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                        modifier = Modifier.testTag("desktop_pages_count_label")
                    )
                    Text(
                        text = "1–8 páginas",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRemoveDesktopPage,
                        enabled = state.config.desktopPages.size > 1,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("remove_desktop_page_button")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quitar página", maxLines = 1)
                    }
                    Button(
                        onClick = onAddDesktopPage,
                        enabled = state.config.desktopPages.size < 8,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_desktop_page_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Añadir página", maxLines = 1)
                    }
                }

                StudioToggleRow(
                    title = "wrbycker pulse (-1)",
                    subtitle = "Panel lateral izquierdo con telemetría real, titulares RSS y nota rápida",
                    checked = state.config.pulseEnabled,
                    onCheckedChange = onSetPulseEnabled,
                    testTag = "toggle_pulse_panel"
                )

                Text("Polaridad de barra de estado", style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBarContrastMode.entries.forEach { mode ->
                        val active = state.config.statusBarMode == mode
                        Surface(
                            onClick = { onSetStatusBarMode(mode) },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.primaryAccent else palette.background.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) palette.onAccent else palette.onSurface,
                                    textAlign = TextAlign.Center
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
private fun PoledAndBackupSection(
    state: LauncherUiState,
    onUpdatePoled: (PoledConfig) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val poled = state.config.poledConfig
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PANTALLAS pOLED Y CURVAS", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                StudioToggleRow(
                    title = "Protección Anti-Burn-In pOLED",
                    subtitle = "Micro-desplazamiento imperceptible de elementos estáticos",
                    checked = poled.antiBurnInEnabled,
                    onCheckedChange = { onUpdatePoled(poled.copy(antiBurnInEnabled = it)) },
                    testTag = "toggle_poled_burnin"
                )
                val safeMarginDp = PoledShieldPolicy.safeCurvedEdgeMarginDp(poled.curvedEdgeMarginDp)
                Text(
                    text = "Margen curvo lateral: $safeMarginDp dp (0–${PoledShieldPolicy.MAX_CURVED_EDGE_MARGIN_DP} dp · 0 dp para pantallas planas)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
                Slider(
                    value = safeMarginDp.toFloat(),
                    onValueChange = {
                        onUpdatePoled(
                            poled.copy(curvedEdgeMarginDp = PoledShieldPolicy.safeCurvedEdgeMarginDp(it.toInt()))
                        )
                    },
                    valueRange = 0f..PoledShieldPolicy.MAX_CURVED_EDGE_MARGIN_DP.toFloat()
                )
            }
        }

        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("RESPALDO COMPLETO (.JSON)", style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceMuted)
                Text(
                    text = "Exporta o importa tus temas, layout Klotski, dock y categorías. Tu API Key nunca sale del Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportJson,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_button")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar .json")
                    }
                    val importContentColor = if (palette.isDark) WrbyckerBrand.Porcelain else palette.onSurface
                    val importIconTint = if (palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent
                    OutlinedButton(
                        onClick = onImportJson,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = importContentColor),
                        border = BorderStroke(
                            1.dp,
                            if (palette.isDark) WrbyckerBrand.Mint.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.50f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_json_button")
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = null,
                            tint = importIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Importar .json")
                    }
                }
            }
        }
    }
}

@Composable
private fun WrbyckerOfficialSignatureCard(
    onOpenExternalUrl: (String) -> Unit
) {
    // Official WrBycker Author Signature: pure #090909 surface, unmodified wb logo with >=12% clear margin, zero glass/blur/shadow/gradient over logo
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(WrbyckerBrand.SignatureBlack)
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(24.dp))
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("wrbycker_signature_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Logo wb cleanly separated with >= 12% free clear space on solid black
        Box(
            modifier = Modifier
                .size(116.dp)
                .background(Color.Black)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.wrbycker_brand_logo),
                contentDescription = "Logotipo oficial wrbycker",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.brand_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = WrbyckerBrand.Porcelain
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.brand_descriptor),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.6.sp,
            color = Color(0xFFB7BCCB)
        )

        Spacer(Modifier.height(14.dp))

        // Short horizontal pleca line in #9B75EF
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(2.5.dp)
                .background(WrbyckerBrand.Pleca)
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.brand_philosophy),
            style = MaterialTheme.typography.bodyLarge,
            color = WrbyckerBrand.Porcelain,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.brand_author),
            style = MaterialTheme.typography.labelMedium,
            color = WrbyckerBrand.Mint
        )

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = Color(0x22FFFFFF))
        Spacer(Modifier.height(14.dp))

        Text(
            text = "ECOSISTEMA wrbycker",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD6DCED)
        )
        Spacer(Modifier.height(10.dp))

        val topRowLinks = listOf(
            Triple("La Puerta", "https://sites.google.com/view/wrbycker", "ecosystem_link_la_puerta"),
            Triple("Universe", "https://jperezg93-cloud.github.io/wrbycker-universe/", "ecosystem_link_universe")
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                topRowLinks.forEach { (title, url, tag) ->
                    EcosystemLinkPill(
                        title = title,
                        onClick = { onOpenExternalUrl(url) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag)
                    )
                }
            }
            EcosystemLinkPill(
                title = "Control Center",
                onClick = {
                    onOpenExternalUrl("https://jperezg93-cloud.github.io/Grupo-de-trabajo-Wrbycker/app/")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ecosystem_link_control_center")
            )
        }
    }
}

@Composable
private fun EcosystemLinkPill(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF141720))
            .border(1.dp, Color(0x269B75EF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = WrbyckerBrand.Porcelain,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "↗",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = WrbyckerBrand.Pleca
        )
    }
}

@Composable
private fun StudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val palette = LocalWrbyckerPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = palette.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
