package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors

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
                    color = ObsidianColors.TextSecondary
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
                    containerColor = ObsidianColors.PrimaryContainer,
                    contentColor = ObsidianColors.PrimaryLight,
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
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Checkbox }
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
