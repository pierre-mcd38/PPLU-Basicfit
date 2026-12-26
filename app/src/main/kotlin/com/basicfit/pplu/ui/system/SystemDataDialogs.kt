package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.ui.theme.ObsidianColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PasteJsonDialog(
    pasteText: String,
    onPasteTextChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
    val validation by produceState<PasteJsonValidationState>(
        initialValue = PasteJsonValidationState.Empty,
        pasteText
    ) {
        value = withContext(Dispatchers.Default) {
            validatePastedBackupText(pasteText)
        }
    }
    val borderColor = when (validation) {
        is PasteJsonValidationState.Valid -> ObsidianColors.Success
        is PasteJsonValidationState.Invalid -> ObsidianColors.Danger
        PasteJsonValidationState.Empty -> ObsidianColors.OutlineSubtle
    }
    val isValid = validation is PasteJsonValidationState.Valid

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Importer depuis le presse-papiers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Colle ton JSON v5 à v9 (ou l'ancien HTML auto-porteur).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = onPasteTextChange,
                    placeholder = { Text("{\"version\":9, ...}") },
                    minLines = 5,
                    maxLines = 8,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (validation is PasteJsonValidationState.Empty) {
                            ObsidianColors.Primary
                        } else {
                            borderColor
                        },
                        unfocusedBorderColor = borderColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                when (val current = validation) {
                    is PasteJsonValidationState.Valid -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianColors.SuccessContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = ObsidianColors.SuccessLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (current.migratedFromLegacy) {
                                        "Valide (migration auto) • ${current.summaryText}"
                                    } else {
                                        "Valide • ${current.summaryText}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.SuccessLight,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    is PasteJsonValidationState.Invalid -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianColors.DangerContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Danger.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = ObsidianColors.Danger,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = current.errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.Danger,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    PasteJsonValidationState.Empty -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAnalyze, enabled = isValid) {
                Text(
                    "Analyser",
                    color = if (isValid) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = ObsidianColors.TextSecondary)
            }
        }
    )
}

@Composable
internal fun ImportConfirmationDialog(
    prepared: PreparedImport,
    onConfirm: (ImportMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember(prepared) { mutableStateOf(ImportMode.REPLACE) }
    val preview = prepared.preview
    val dateStr = remember(preview.updatedAt) {
        formatImportPreviewDate(preview.updatedAt)
    }
    val migrationBanner = remember(preview) {
        formatImportMigrationBanner(preview, BackupSnapshot.CURRENT_SCHEMA_VERSION)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Aperçu de la sauvegarde") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                migrationBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianColors.WarningContainer,
                        border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.WarningLight,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianColors.SurfaceVariant
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Date : $dateStr", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextPrimary)
                        Text(
                            "Programme : ${preview.activeProgram.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.PrimaryLight,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Variantes actives : ${preview.activeRecordsCount} (${preview.recordCount} fiches)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                        Text(
                            "Séances archivées (historique) : ${preview.totalHistoryEntries}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                        if (preview.sessionLogsCount > 0) {
                            Text(
                                "Séances dans le journal : ${preview.sessionLogsCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianColors.TextSecondary
                            )
                        }
                        Text(
                            "Séances en cours : ${preview.activeSessionsCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ImportModeOptionRow(
                        selected = selectedMode == ImportMode.REPLACE,
                        title = "Remplacer toute la base (recommandé)",
                        subtitle = "Restaure exactement le contenu du fichier dans Room.",
                        onClick = { selectedMode = ImportMode.REPLACE }
                    )
                    ImportModeOptionRow(
                        selected = selectedMode == ImportMode.SAFE_MERGE,
                        title = "Fusion sécurisée",
                        subtitle = "Conserve les données locales absentes du fichier et déduplique l'historique.",
                        onClick = { selectedMode = ImportMode.SAFE_MERGE }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.Primary,
                    contentColor = ObsidianColors.OnAccent
                )
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Confirmer l'import", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = ObsidianColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun ImportModeOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ObsidianColors.PrimaryContainer else ObsidianColors.SurfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (selected) ObsidianColors.Primary else ObsidianColors.OutlineSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = ObsidianColors.PrimaryLight)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = ObsidianColors.TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = ObsidianColors.TextSecondary)
            }
        }
    }
}
