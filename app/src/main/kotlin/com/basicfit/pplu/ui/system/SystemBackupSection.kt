package com.basicfit.pplu.ui.system

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.ui.theme.ObsidianColors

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
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
    ) {
        val updatedLabel = remember(state.lastUpdatedAt) {
            if (state.lastUpdatedAt > 0L) {
                MetricFormatters.formatDateTime(state.lastUpdatedAt)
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
                containerColor = ObsidianColors.PrimaryContainer,
                contentColor = ObsidianColors.PrimaryLight,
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
                containerColor = ObsidianColors.SurfaceVariant,
                contentColor = ObsidianColors.TextPrimary,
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
            contentColor = ObsidianColors.TextPrimary,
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
                        checkedThumbColor = ObsidianColors.OnAccent,
                        checkedTrackColor = ObsidianColors.Primary
                    )
                )
            }

            val folderLabel = state.autoBackup.folderLabel
            if (!folderLabel.isNullOrBlank()) {
                val lastAutoLabel = remember(state.autoBackup.lastSuccessAtMs) {
                    if (state.autoBackup.lastSuccessAtMs > 0L) {
                        MetricFormatters.formatDateTime(state.autoBackup.lastSuccessAtMs)
                    } else {
                        "En attente d'archivage"
                    }
                }
                Text(
                    text = "Dossier : $folderLabel • Dernière auto : $lastAutoLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextSecondary,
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
                    containerColor = ObsidianColors.PrimaryContainer,
                    contentColor = ObsidianColors.PrimaryLight,
                    onClick = onSelectAutoBackupFolderClick,
                    modifier = Modifier.weight(1f)
                )
                if (!state.autoBackup.treeUri.isNullOrBlank()) {
                    SystemActionButton(
                        icon = Icons.Rounded.Backup,
                        label = if (state.isAutoBackupRunning) "En cours..." else "Tester",
                        containerColor = ObsidianColors.SurfaceVariant,
                        contentColor = ObsidianColors.TextPrimary,
                        onClick = onTriggerAutoBackupClick,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }
    }
}
