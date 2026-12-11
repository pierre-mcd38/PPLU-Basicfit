package com.basicfit.pplu.ui.system

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.ui.theme.ObsidianColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SystemBackupSection(
    state: SystemUiState,
    onExportJsonClick: () -> Unit,
    onShareJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    onCopyJsonClick: () -> Unit,
    onOpenPasteDialogClick: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onSelectAutoBackupFolderClick: () -> Unit,
    onTriggerAutoBackupClick: () -> Unit
) {
    SystemSectionCard(
        title = "Sauvegarde Room & JSON",
        badge = "100% Hors-ligne",
        badgeColor = ObsidianColors.SuccessLight,
        badgeBg = ObsidianColors.SuccessContainer
    ) {
        val updatedLabel = remember(state.lastUpdatedAt) {
            if (state.lastUpdatedAt > 0L) {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(state.lastUpdatedAt))
            } else {
                "Aucune modification enregistrée"
            }
        }
        Text(
            text = "Base SQLite locale (${state.totalRecords} variante(s) • ${state.totalHistoryEntries} séance(s) archivée(s)). Dernière mise à jour : $updatedLabel.",
            style = MaterialTheme.typography.bodySmall,
            color = ObsidianColors.TextSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SystemActionButton(
                icon = Icons.Rounded.SaveAs,
                label = "Enregistrer .JSON",
                containerColor = ObsidianColors.InfoContainer,
                contentColor = ObsidianColors.InfoLight,
                onClick = onExportJsonClick,
                modifier = Modifier.weight(1f)
            )
            SystemActionButton(
                icon = Icons.Rounded.Share,
                label = "Partager .JSON",
                containerColor = ObsidianColors.PrimaryContainer,
                contentColor = ObsidianColors.PrimaryLight,
                onClick = onShareJsonClick,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SystemActionButton(
                icon = Icons.Rounded.FileDownload,
                label = "Importer .JSON",
                containerColor = ObsidianColors.SuccessContainer,
                contentColor = ObsidianColors.SuccessLight,
                onClick = onImportJsonClick,
                modifier = Modifier.weight(1f)
            )
            SystemActionButton(
                icon = Icons.Rounded.ContentCopy,
                label = "Copier JSON",
                containerColor = ObsidianColors.SurfaceVariant,
                contentColor = ObsidianColors.TextPrimary,
                onClick = onCopyJsonClick,
                modifier = Modifier.weight(1f)
            )
        }

        SystemActionButton(
            icon = Icons.Rounded.ContentPaste,
            label = "Coller un code JSON (ou ancien .HTML)",
            containerColor = ObsidianColors.SurfaceVariant,
            contentColor = ObsidianColors.WarningLight,
            onClick = onOpenPasteDialogClick,
            modifier = Modifier.fillMaxWidth()
        )

        // Bloc Auto-sauvegarde silencieuse SAF
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Auto-sauvegarde après chaque séance",
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = "Met à jour ${AutoBackupManager.AUTO_BACKUP_FILENAME} automatiquement après archivage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
                Switch(
                    checked = state.autoBackup.enabled,
                    enabled = !state.autoBackup.treeUri.isNullOrBlank(),
                    onCheckedChange = onSetAutoBackupEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ObsidianColors.Success
                    )
                )
            }

            val folderLabel = state.autoBackup.folderLabel
            if (!folderLabel.isNullOrBlank()) {
                val lastAutoLabel = remember(state.autoBackup.lastSuccessAtMs) {
                    if (state.autoBackup.lastSuccessAtMs > 0L) {
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                            .format(Date(state.autoBackup.lastSuccessAtMs))
                    } else {
                        "En attente d'archivage"
                    }
                }
                Text(
                    text = "Dossier : $folderLabel • Dernière auto : $lastAutoLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.InfoLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "Aucun dossier sélectionné (ex. Documents/PPLU ou dossier synchronisé).",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextMuted
                )
            }

            state.autoBackup.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.Danger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SystemActionButton(
                    icon = Icons.Rounded.FolderOpen,
                    label = if (folderLabel.isNullOrBlank()) "Choisir dossier" else "Changer dossier",
                    containerColor = ObsidianColors.InfoContainer,
                    contentColor = ObsidianColors.InfoLight,
                    onClick = onSelectAutoBackupFolderClick,
                    modifier = Modifier.weight(1f)
                )
                if (!state.autoBackup.treeUri.isNullOrBlank()) {
                    SystemActionButton(
                        icon = Icons.Rounded.Backup,
                        label = if (state.isAutoBackupRunning) "En cours..." else "Tester",
                        containerColor = ObsidianColors.SuccessContainer,
                        contentColor = ObsidianColors.SuccessLight,
                        onClick = onTriggerAutoBackupClick,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemHealthConnectSection(
    state: SystemUiState,
    onSetAutoExportEnabled: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onExportLatestClick: () -> Unit,
    onOpenSettingsOrInstall: () -> Unit
) {
    val hcStatus = state.healthConnectStatus
    val hcSettings = state.healthConnectSettings
    val isAvailable = hcStatus.availability == HealthConnectAvailability.AVAILABLE
    val isUpdateRequired = hcStatus.availability == HealthConnectAvailability.UPDATE_REQUIRED

    SystemSectionCard(
        title = "Health Connect",
        badge = "Samsung Health / Fit",
        badgeColor = ObsidianColors.SuccessLight,
        badgeBg = ObsidianColors.SuccessContainer
    ) {
        Text(
            text = "Synchronisation 100 % locale de tes séances archivées (musculation, durée, tonnage, PR) avec Samsung Health et Google Fit.",
            style = MaterialTheme.typography.bodySmall,
            color = ObsidianColors.TextSecondary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusBadge(
                text = when (hcStatus.availability) {
                    HealthConnectAvailability.AVAILABLE -> "Health Connect disponible"
                    HealthConnectAvailability.UPDATE_REQUIRED -> "Installation / MàJ requise"
                    HealthConnectAvailability.UNAVAILABLE -> "Indisponible sur cet appareil"
                },
                ok = isAvailable
            )
            if (isAvailable) {
                StatusBadge(
                    text = if (hcStatus.hasWritePermission) "Écriture autorisée" else "Permission requise",
                    ok = hcStatus.hasWritePermission
                )
            }
        }

        if (isAvailable && hcStatus.hasWritePermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                    .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Export auto après archivage",
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = "Envoie chaque séance archivée automatiquement vers Health Connect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
                Switch(
                    checked = hcSettings.autoExportEnabled,
                    onCheckedChange = onSetAutoExportEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ObsidianColors.Success
                    )
                )
            }
        }

        if (hcSettings.lastExportAtMs > 0L) {
            val lastExportLabel = remember(hcSettings.lastExportAtMs) {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                    .format(Date(hcSettings.lastExportAtMs))
            }
            Text(
                text = "Dernier export Health Connect : $lastExportLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.InfoLight
            )
        }

        hcSettings.lastError?.takeIf { it.isNotBlank() }?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.Danger
            )
        }

        when {
            isAvailable && !hcStatus.hasWritePermission -> {
                SystemActionButton(
                    icon = Icons.Rounded.HealthAndSafety,
                    label = "Connecter Health Connect",
                    containerColor = ObsidianColors.SuccessContainer,
                    contentColor = ObsidianColors.SuccessLight,
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            isAvailable && hcStatus.hasWritePermission -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemActionButton(
                        icon = Icons.Rounded.Sync,
                        label = if (state.isHealthConnectExporting) "Export..." else "Exporter dernière",
                        containerColor = ObsidianColors.SuccessContainer,
                        contentColor = ObsidianColors.SuccessLight,
                        onClick = onExportLatestClick,
                        modifier = Modifier.weight(1f)
                    )
                    SystemActionButton(
                        icon = Icons.Rounded.Settings,
                        label = "Réglages",
                        containerColor = ObsidianColors.InfoContainer,
                        contentColor = ObsidianColors.InfoLight,
                        onClick = onOpenSettingsOrInstall,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
            isUpdateRequired -> {
                SystemActionButton(
                    icon = Icons.Rounded.HealthAndSafety,
                    label = "Installer / Mettre à jour Health Connect",
                    containerColor = ObsidianColors.InfoContainer,
                    contentColor = ObsidianColors.InfoLight,
                    onClick = onOpenSettingsOrInstall,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun SystemResetSection(
    onRequestResetClick: () -> Unit
) {
    SystemSectionCard(
        title = "Réinitialisation",
        badge = "Zone sensible",
        badgeColor = ObsidianColors.Danger,
        badgeBg = ObsidianColors.DangerContainer
    ) {
        Text(
            text = "Efface vos données d'entraînement (historique, charges, notes, journal, variantes et ordre personnalisé) et rétablit les réglages de séance par défaut. Le dossier d'auto-sauvegarde et Health Connect restent conservés.",
            style = MaterialTheme.typography.bodySmall,
            color = ObsidianColors.TextSecondary
        )
        SystemActionButton(
            icon = Icons.Rounded.RestartAlt,
            label = "Réinitialiser les données",
            containerColor = ObsidianColors.DangerContainer,
            contentColor = ObsidianColors.Danger,
            onClick = onRequestResetClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
