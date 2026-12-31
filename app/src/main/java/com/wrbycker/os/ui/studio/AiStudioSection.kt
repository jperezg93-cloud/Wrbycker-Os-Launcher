package com.wrbycker.os.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wrbycker.os.core.theme.JetBrainsMonoFontFamily
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.core.theme.parseHexColorOrNull
import com.wrbycker.os.domain.LauncherUiState
import com.wrbycker.os.domain.RichTextParser
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBlueprint

@Composable
fun AiStudioSection(
    state: LauncherUiState,
    onSelectProvider: (AiProvider) -> Unit,
    onUpdateModelId: (String) -> Unit,
    onOpenAiStudioKeyPage: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: () -> Unit,
    onGenerateThemeWithAi: (String) -> Unit,
    onApplyHistoryBlueprint: (AiThemeBlueprint) -> Unit,
    onRevertToPreviousTheme: () -> Unit,
    onPickScreenshotForPalette: () -> Unit,
    onRunVisualAudit: () -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val outlinedContentColor = if (palette.isDark) WrbyckerBrand.Porcelain else palette.onSurface
    val outlinedAccentColor = if (palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent
    val outlinedBorder = BorderStroke(
        1.dp,
        if (palette.isDark) WrbyckerBrand.Mint.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.50f)
    )
    var apiKeyDraft by remember { mutableStateOf("") }
    var modelDraft by remember(state.config.aiConfig.modelId) {
        mutableStateOf(state.config.aiConfig.modelId)
    }
    var artBrief by remember {
        mutableStateOf("Tema pixel retro oscuro con acento menta y bordes rectos")
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("ai_studio_section")
    ) {
        // Live BYOK status summary banner
        WrbyckerCardContainer(accentBorder = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "wrbycker ai studio · byok",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet
                    )
                    Text(
                        text = "${state.config.aiConfig.provider.label} · ${state.config.aiConfig.modelId}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (state.hasStoredApiKey) WrbyckerBrand.Mint else WrbyckerBrand.Violet
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.hasStoredApiKey) WrbyckerBrand.PoledDeep else WrbyckerBrand.Porcelain
                            )
                    )
                    Text(
                        text = if (state.hasStoredApiKey) "Keystore OK" else "Modo local",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.hasStoredApiKey) WrbyckerBrand.PoledDeep else WrbyckerBrand.Porcelain
                    )
                }
            }
        }

        // BYOK Controls card
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Configuración BYOK (Android Keystore)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
                        val selected = state.config.aiConfig.provider == provider
                        Surface(
                            onClick = { onSelectProvider(provider) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) palette.primaryAccent else palette.background.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.primaryAccent else palette.borderColor,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("ai_provider_${provider.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = provider.label,
                                    color = if (selected) palette.onAccent else palette.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        singleLine = true,
                        label = { Text("modelId (${state.config.aiConfig.provider.label})") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("byok_model_id_input")
                    )
                    OutlinedButton(
                        onClick = { onUpdateModelId(modelDraft) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("byok_save_model_button")
                    ) {
                        Text("Fijar")
                    }
                }

                if (state.config.aiConfig.provider.quickModels.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.config.aiConfig.provider.quickModels.forEach { model ->
                            val selected = state.config.aiConfig.modelId == model
                            Surface(
                                onClick = {
                                    modelDraft = model
                                    onUpdateModelId(model)
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.primaryAccent else palette.background.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryAccent else palette.borderColor
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_model_$model")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = model,
                                        color = if (selected) palette.onAccent else palette.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "JSON estricto directo por HTTPS con llave cifrada en Android Keystore (AES-GCM).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = {
                        Text(
                            if (state.hasStoredApiKey) "API Key cifrada: ${state.maskedApiKey}"
                            else "API Key (cifrada en Keystore)"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("byok_api_key_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (apiKeyDraft.isNotBlank()) {
                                onSaveApiKey(apiKeyDraft)
                                apiKeyDraft = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_api_key_button")
                    ) {
                        Text("Guardar cifrada", maxLines = 2, textAlign = TextAlign.Center)
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !state.isAiBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_ai_connection_button")
                    ) {
                        Text("Probar conexión", maxLines = 2, textAlign = TextAlign.Center)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onOpenAiStudioKeyPage,
                        colors = ButtonDefaults.textButtonColors(contentColor = outlinedAccentColor),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_aistudio_apikey_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Obtener API Key")
                    }

                    if (state.hasStoredApiKey) {
                        TextButton(
                            onClick = onClearApiKey,
                            colors = ButtonDefaults.textButtonColors(contentColor = outlinedContentColor),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Eliminar llave")
                        }
                    }
                }

                state.aiStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.background.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ai_status_message")
                    )
                }
            }
        }

        // Real AI Theme Blueprint Generator Card
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Generador de Temas IA (JSON real)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface
                    )
                }
                Text(
                    text = "Aplica paleta validada WCAG AA, tipografía real (Silkscreen para pixel), patrón de fondo, bordes e íconos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )

                OutlinedTextField(
                    value = artBrief,
                    onValueChange = { artBrief = it },
                    label = { Text("Describe el estilo del tema") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_theme_brief_input"),
                    minLines = 2,
                    maxLines = 3
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onGenerateThemeWithAi(artBrief) },
                        enabled = !state.isAiBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ai_generate_theme_button")
                    ) {
                        if (state.isAiBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generar tema", maxLines = 2, textAlign = TextAlign.Center)
                        }
                    }

                    OutlinedButton(
                        onClick = onPickScreenshotForPalette,
                        enabled = !state.isAiBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_palette_clone_button")
                    ) {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = null,
                            tint = outlinedAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Clonar foto", maxLines = 2, textAlign = TextAlign.Center)
                    }
                }

                if (state.hasPreThemeBackup) {
                    OutlinedButton(
                        onClick = onRevertToPreviousTheme,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_revert_previous_button")
                    ) {
                        Icon(
                            Icons.Default.Restore,
                            contentDescription = "Revertir al tema anterior",
                            tint = outlinedAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Revertir al anterior")
                    }
                }

                // Real Blueprint Result Card (zero invented filler text: actual HEX swatches + real properties)
                state.lastAiBlueprint?.let { bp ->
                    BlueprintSpecCard(
                        blueprint = bp,
                        modifier = Modifier.testTag("ai_blueprint_result_card")
                    )
                }
            }
        }

        // Last 5 generated themes history (persisted in DataStore)
        if (state.config.aiThemeHistory.isNotEmpty()) {
            WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .testTag("ai_theme_history_card"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = palette.secondaryAccentIcon,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Historial IA (últimos ${state.config.aiThemeHistory.size}/5)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onSurface
                        )
                    }

                    state.config.aiThemeHistory.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.background.copy(alpha = 0.50f))
                                .border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = entry.themeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        entry.backgroundHex,
                                        entry.surfaceHex,
                                        entry.accentHex,
                                        entry.secondaryAccentHex
                                    ).forEach { hex ->
                                        val swatchColor = parseHexColorOrNull(hex) ?: palette.primaryAccent
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, palette.onSurface.copy(alpha = 0.25f), CircleShape)
                                        )
                                    }
                                }
                                Text(
                                    text = "${entry.fontFamily.label} · ${entry.backdropPattern.label} · ${entry.iconStyleMode.label} (${entry.iconShape.label})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onSurfaceMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onApplyHistoryBlueprint(entry) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                                border = outlinedBorder,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_history_apply_$idx")
                            ) {
                                Text("Aplicar", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Auto-Review WCAG AA card
        WrbyckerCardContainer(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Auditoría Visual WCAG AA",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface
                    )
                }
                Text(
                    text = "Verifica contraste real >= 4.5:1 en textos primarios, secundarios y barra de estado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted
                )
                Button(
                    onClick = onRunVisualAudit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("audit_polish_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Revisar y pulir pantalla")
                }

                state.lastAuditReport?.let { report ->
                    val richSummary = remember(report.summaryMarkdown) {
                        RichTextParser.toAnnotatedString(report.summaryMarkdown)
                    }
                    Text(
                        text = richSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.background.copy(alpha = 0.50f))
                            .padding(12.dp)
                            .testTag("audit_report_summary")
                    )
                }
            }
        }
    }
}

@Composable
private fun BlueprintSpecCard(
    blueprint: AiThemeBlueprint,
    modifier: Modifier = Modifier
) {
    val palette = LocalWrbyckerPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.background.copy(alpha = 0.52f))
            .border(1.dp, palette.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = blueprint.themeName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Fondo" to blueprint.backgroundHex,
                "Tarjeta" to blueprint.surfaceHex,
                "Acento" to blueprint.accentHex,
                "Sec." to blueprint.secondaryAccentHex
            ).forEach { (label, hex) ->
                val color = parseHexColorOrNull(hex) ?: palette.primaryAccent
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardSurface.copy(alpha = 0.85f))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, palette.onSurface.copy(alpha = 0.25f), CircleShape)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted,
                        maxLines = 1
                    )
                    Text(
                        text = hex,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BlueprintMetaRow("Tipografía", blueprint.fontFamily.label)
            BlueprintMetaRow("Patrón fondo", blueprint.backdropPattern.label)
            BlueprintMetaRow("Tarjetas", "Radio ${blueprint.cardCornerRadiusDp}dp · ${if (blueprint.cardBorderWidthDp > 0f) "Borde ${blueprint.cardBorderWidthDp}dp" else "Sin borde"}")
            BlueprintMetaRow("Íconos", "${blueprint.iconStyleMode.label} · ${blueprint.iconShape.label}")
        }
    }
}

@Composable
private fun BlueprintMetaRow(label: String, value: String) {
    val palette = LocalWrbyckerPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.onSurfaceMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
