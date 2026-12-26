package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PasteJsonDialog(
    pasteText: String,
    onPasteTextChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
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
                        focusedBorderColor = ObsidianColors.Primary,
                        unfocusedBorderColor = ObsidianColors.OutlineSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAnalyze) {
                Text("Analyser", color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.Bold)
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
internal fun ProgramSwitchConfirmationDialog(
    currentProgram: TrainingProgram,
    targetProgram: TrainingProgram,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Passer en ${targetProgram.displayName} ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${targetProgram.sessionsSummary} (${targetProgram.balanceSummary}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextPrimary
                )
                Text(
                    text = "Aucune donnée, progression, record ni flamme n'est perdue. Les exercices communs conservent leurs charges et historiques, et tu peux revenir vers ${currentProgram.displayName} librement à tout moment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    "Activer ${targetProgram.displayName}",
                    color = ObsidianColors.PrimaryLight,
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
internal fun DeleteSessionLogDialog(
    targetLog: WorkoutSessionLog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val workoutLabel = PpluProgram.workoutAt(targetLog.workoutIdx)?.shortTab ?: "Séance"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Supprimer du journal ?") },
        text = {
            Text("Retirer la séance $workoutLabel du ${targetLog.dateLabel} du journal d'activité ? L'historique par exercice reste conservé.")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Supprimer", color = ObsidianColors.Danger, fontWeight = FontWeight.Bold)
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
internal fun ResetExportStepDialog(
    exportedBeforeReset: Boolean,
    onExportClick: () -> Unit,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Réinitialiser l'application ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cette action effacera toutes vos données locales d'entraînement (séries, historique, journal, notes, variantes et ordre personnalisé) ainsi que les réglages de séance (Deload, écran allumé, poids de barres).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
                Text(
                    text = "Votre dossier d'auto-sauvegarde et vos réglages Health Connect seront conservés.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.InfoLight
                )
                if (exportedBeforeReset) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianColors.SuccessContainer,
                        border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ObsidianColors.SuccessLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Sauvegarde .JSON exportée avec succès.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.SuccessLight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                SystemActionButton(
                    icon = Icons.Rounded.SaveAs,
                    label = "Exporter en .JSON d'abord",
                    containerColor = ObsidianColors.InfoContainer,
                    contentColor = ObsidianColors.InfoLight,
                    onClick = onExportClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text("Continuer", color = ObsidianColors.Danger, fontWeight = FontWeight.Bold)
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
internal fun ResetFinalConfirmDialog(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onConfirmReset: () -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Confirmation définitive", color = ObsidianColors.Danger) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Opération irréversible : aucune donnée supprimée ne pourra être récupérée sans un fichier de sauvegarde .JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianColors.DangerContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ObsidianColors.Danger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCheckedChange(!checked) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = onCheckedChange,
                            colors = CheckboxDefaults.colors(
                                checkedColor = ObsidianColors.Danger,
                                uncheckedColor = ObsidianColors.TextSecondary,
                                checkmarkColor = ObsidianColors.Background
                            )
                        )
                        Text(
                            text = "Je comprends que mes données locales seront définitivement effacées.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.TextPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmReset,
                enabled = checked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.Danger,
                    contentColor = ObsidianColors.Background,
                    disabledContainerColor = ObsidianColors.DangerContainer.copy(alpha = 0.4f),
                    disabledContentColor = ObsidianColors.TextMuted
                )
            ) {
                Text("Tout réinitialiser", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onBack) {
                Text("Retour", color = ObsidianColors.TextSecondary)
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
        if (preview.updatedAt > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(preview.updatedAt))
        } else {
            "Non horodatée"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Aperçu de la sauvegarde") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (preview.migratedFromV5) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianColors.WarningContainer,
                        border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Sauvegarde v${preview.sourceVersion} détectée : migration automatique v${preview.sourceVersion} → v${BackupSnapshot.CURRENT_SCHEMA_VERSION} appliquée.",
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
                        Text("Programme : ${preview.activeProgram.displayName}", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.SemiBold)
                        Text("Variantes actives : ${preview.activeRecordsCount} (${preview.recordCount} fiches)", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
                        Text("Séances archivées (historique) : ${preview.totalHistoryEntries}", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
                        if (preview.sessionLogsCount > 0) {
                            Text("Séances dans le journal : ${preview.sessionLogsCount}", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
                        }
                        Text("Séances en cours : ${preview.activeSessionsCount}", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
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
                    containerColor = ObsidianColors.Success,
                    contentColor = ObsidianColors.Background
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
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
