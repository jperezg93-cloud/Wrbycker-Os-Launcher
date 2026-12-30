package com.wrbycker.os.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.wrbycker.os.core.theme.LocalWrbyckerPalette
import com.wrbycker.os.core.theme.WrbyckerBrand
import com.wrbycker.os.core.theme.WrbyckerCardContainer
import com.wrbycker.os.ui.components.WrbyckerTextButton

@Composable
fun PlayStoreComplianceSection(
    isDefaultLauncher: Boolean,
    hasCalendarPermission: Boolean,
    onOpenDefaultLauncherSettings: () -> Unit,
    onOpenAppPermissionsSettings: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val palette = LocalWrbyckerPalette.current
    val outlinedContentColor = if (palette.isDark) WrbyckerBrand.Porcelain else palette.onSurface
    val outlinedIconTint = if (palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent
    val outlinedBorder = BorderStroke(
        1.dp,
        if (palette.isDark) WrbyckerBrand.Mint.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.50f)
    )
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showMediaDisclosureDialog by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("play_store_compliance_section")
    ) {
        // Default Home Launcher & Release Version Card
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
                        text = stringResource(R.string.default_launcher_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceMuted
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet,
                        modifier = Modifier.testTag("app_version_badge")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.background.copy(alpha = 0.50f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = if (isDefaultLauncher && palette.isDark) WrbyckerBrand.Mint else palette.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDefaultLauncher) {
                                stringResource(R.string.default_launcher_active)
                            } else {
                                stringResource(R.string.default_launcher_inactive)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.onSurface
                        )
                        Text(
                            text = "Configura wrbycker OS como tu pantalla de inicio en Ajustes de Android.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceMuted
                        )
                    }
                }

                Button(
                    onClick = onOpenDefaultLauncherSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("set_default_launcher_button")
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.default_launcher_action))
                }
            }
        }

        // Privacy, Data Safety & Permissions Transparency Card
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
                        text = stringResource(R.string.privacy_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceMuted
                    )
                }

                Text(
                    text = "Sin anuncios, sin rastreadores y sin cuentas. Tus claves BYOK se cifran en Android Keystore y se excluyen de copias en la nube. Toda red usa HTTPS estricto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface
                )

                Text(
                    text = "Permiso de Calendario (opcional): ${if (hasCalendarPermission) "Activo" else "No concedido"} · Fotos: Android Photo Picker (sin permiso de almacenamiento).",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_privacy_policy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Policy,
                            contentDescription = null,
                            tint = outlinedIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.privacy_policy_button),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAppPermissionsSettings,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                        border = outlinedBorder,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("manage_app_permissions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = outlinedIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.manage_permissions_button),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Media & Local Notification Privacy Disclosure Card (zero-permission mode)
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
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (palette.isDark) WrbyckerBrand.Mint else WrbyckerBrand.Violet,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.media_disclosure_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceMuted
                    )
                }

                Text(
                    text = stringResource(R.string.media_disclosure_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface
                )

                OutlinedButton(
                    onClick = { showMediaDisclosureDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = outlinedContentColor),
                    border = outlinedBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_media_disclosure_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = outlinedIconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.media_disclosure_button), maxLines = 1)
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = palette.cardSurface,
            titleContentColor = palette.onSurface,
            textContentColor = palette.onSurface,
            title = {
                Text(
                    text = stringResource(R.string.privacy_policy_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.privacy_policy_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface
                    )
                }
            },
            dismissButton = {
                WrbyckerTextButton(
                    onClick = {
                        showPrivacyDialog = false
                        onOpenExternalUrl("https://jperezg93-cloud.github.io/Wrbycker/")
                    },
                    modifier = Modifier.testTag("privacy_portal_link_button")
                ) {
                    Text("Portal wrbycker")
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.testTag("close_privacy_dialog_button")
                ) {
                    Text("Entendido")
                }
            }
        )
    }

    if (showMediaDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showMediaDisclosureDialog = false },
            containerColor = palette.cardSurface,
            titleContentColor = palette.onSurface,
            textContentColor = palette.onSurface,
            title = {
                Text(
                    text = stringResource(R.string.media_disclosure_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.media_disclosure_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface
                    )
                }
            },
            dismissButton = {
                WrbyckerTextButton(
                    onClick = {
                        showMediaDisclosureDialog = false
                        onOpenAppPermissionsSettings()
                    },
                    modifier = Modifier.testTag("media_disclosure_permissions_button")
                ) {
                    Text(stringResource(R.string.manage_permissions_button))
                }
            },
            confirmButton = {
                Button(
                    onClick = { showMediaDisclosureDialog = false },
                    modifier = Modifier.testTag("close_media_disclosure_button")
                ) {
                    Text("Entendido")
                }
            }
        )
    }
}
