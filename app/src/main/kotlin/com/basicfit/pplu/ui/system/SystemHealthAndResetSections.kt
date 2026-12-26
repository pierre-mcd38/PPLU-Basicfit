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
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.ui.theme.ObsidianColors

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
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        checkedThumbColor = ObsidianColors.OnAccent,
                        checkedTrackColor = ObsidianColors.Primary
                    )
                )
            }
        }

        if (hcSettings.lastExportAtMs > 0L) {
            val lastExportLabel = remember(hcSettings.lastExportAtMs) {
                MetricFormatters.formatDateTime(hcSettings.lastExportAtMs)
            }
            Text(
                text = "Dernier export Health Connect : $lastExportLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextSecondary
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
                    containerColor = ObsidianColors.PrimaryContainer,
                    contentColor = ObsidianColors.PrimaryLight,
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
                        containerColor = ObsidianColors.PrimaryContainer,
                        contentColor = ObsidianColors.PrimaryLight,
                        onClick = onExportLatestClick,
                        modifier = Modifier.weight(1f)
                    )
                    SystemActionButton(
                        icon = Icons.Rounded.Settings,
                        label = "Réglages",
                        containerColor = ObsidianColors.SurfaceVariant,
                        contentColor = ObsidianColors.TextPrimary,
                        onClick = onOpenSettingsOrInstall,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
            isUpdateRequired -> {
                SystemActionButton(
                    icon = Icons.Rounded.HealthAndSafety,
                    label = "Installer / Mettre à jour Health Connect",
                    containerColor = ObsidianColors.PrimaryContainer,
                    contentColor = ObsidianColors.PrimaryLight,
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
