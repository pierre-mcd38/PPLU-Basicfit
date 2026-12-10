package com.basicfit.pplu.ui.system

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.basicfit.pplu.BuildConfig
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemScreen(
    state: SystemUiState,
    viewModel: SystemViewModel,
    onRequestNotificationPermission: () -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, context) {
        viewModel.refreshNotificationStatus(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportJsonToUri(context, uri)
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareImportFromUri(context, uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 8.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Carte Sauvegarde Room & Import/Export JSON v5/v6
        item(key = "sys-backup") {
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
                        onClick = {
                            createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename())
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SystemActionButton(
                        icon = Icons.Rounded.Share,
                        label = "Partager .JSON",
                        containerColor = ObsidianColors.PrimaryContainer,
                        contentColor = ObsidianColors.PrimaryLight,
                        onClick = { viewModel.shareJsonBackup(context) },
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
                        onClick = {
                            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "text/html", "*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SystemActionButton(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copier JSON",
                        containerColor = ObsidianColors.SurfaceVariant,
                        contentColor = ObsidianColors.TextPrimary,
                        onClick = { viewModel.copyJsonToClipboard(context) },
                        modifier = Modifier.weight(1f)
                    )
                }

                SystemActionButton(
                    icon = Icons.Rounded.ContentPaste,
                    label = "Coller un code JSON (ou ancien .HTML)",
                    containerColor = ObsidianColors.SurfaceVariant,
                    contentColor = ObsidianColors.WarningLight,
                    onClick = {
                        pasteText = AndroidFileTransfer.readFromClipboard(context).orEmpty()
                        showPasteDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 2. Carte Chrono, Écran & Samsung Now Bar
        item(key = "sys-timer-nowbar") {
            SystemSectionCard(
                title = "Chrono, Écran & Samsung Now Bar",
                badge = "Android ${Build.VERSION.SDK_INT}",
                badgeColor = ObsidianColors.PrimaryLight,
                badgeBg = ObsidianColors.PrimaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Garder l'écran allumé en séance",
                            style = MaterialTheme.typography.titleSmall,
                            color = ObsidianColors.TextPrimary
                        )
                        Text(
                            text = "Empêche la mise en veille automatique pendant l'entraînement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = state.keepScreenOn,
                        onCheckedChange = { viewModel.setKeepScreenOn(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ObsidianColors.Primary
                        )
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val notifOk = state.notifStatus.notificationsEnabled
                    StatusBadge(
                        text = if (notifOk) "Notifications autorisées" else "Notifications désactivées",
                        ok = notifOk
                    )

                    if (state.notifStatus.sdkInt >= 36) {
                        val promotedOk = state.notifStatus.canPostPromoted
                        StatusBadge(
                            text = if (promotedOk) "Now Bar / Live Updates actif" else "Now Bar à activer (Samsung)",
                            ok = promotedOk
                        )
                    } else {
                        StatusBadge(
                            text = "Notification écran verrouillé active",
                            ok = true
                        )
                    }
                }

                if (!state.notifStatus.notificationsEnabled) {
                    SystemActionButton(
                        icon = Icons.Rounded.NotificationsActive,
                        label = "Autoriser les Notifications",
                        containerColor = ObsidianColors.SuccessContainer,
                        contentColor = ObsidianColors.SuccessLight,
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SystemActionButton(
                    icon = Icons.Rounded.Settings,
                    label = "Réglages Now Bar / Live Updates",
                    containerColor = ObsidianColors.InfoContainer,
                    contentColor = ObsidianColors.InfoLight,
                    onClick = { NotificationPermissions.openPromotedOrNotificationSettings(context) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 3. Volume Hebdomadaire Scientifique
        item(key = "sys-volume") {
            SystemSectionCard(
                title = "Volume Hebdomadaire Scientifique",
                badge = "Zéro Junk Volume",
                badgeColor = ObsidianColors.InfoLight,
                badgeBg = ObsidianColors.InfoContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PpluProgram.volumeData.forEach { vol ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = vol.muscle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianColors.TextPrimary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${vol.sets} séries",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.PrimaryLight
                                    )
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (vol.sets / 16f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = ObsidianColors.Primary,
                                trackColor = ObsidianColors.SurfaceHighest,
                                strokeCap = StrokeCap.Round
                            )
                            Text(
                                text = vol.target,
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.TextMuted
                            )
                        }
                    }
                }
            }
        }

        // 4. Principes d'Hypertrophie & Exécution
        item(key = "sys-biomechanics") {
            SystemSectionCard(
                title = "Principes d'Hypertrophie",
                badge = "Science-Based",
                badgeColor = ObsidianColors.SuccessLight,
                badgeBg = ObsidianColors.SuccessContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PpluProgram.biomechanicsRules.forEach { rule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.6f))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = ObsidianColors.SuccessLight,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ObsidianColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = rule.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Infos build
        item(key = "sys-footer") {
            Text(
                text = "PPLU Native v${BuildConfig.VERSION_NAME} • ${BuildConfig.APPLICATION_ID} • Room SQLite",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    // Dialogue coller JSON
    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = ObsidianColors.Surface,
            title = { Text("Importer depuis le presse-papiers") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Colle ton JSON v5/v6/v7 (ou l'ancien HTML auto-porteur).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        placeholder = { Text("{\"version\":7, ...}") },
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
                TextButton(
                    onClick = {
                        showPasteDialog = false
                        viewModel.prepareImportFromRawText(pasteText)
                    }
                ) {
                    Text("Analyser", color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text("Annuler", color = ObsidianColors.TextSecondary)
                }
            }
        )
    }

    // Dialogue aperçu & confirmation avant écrasement / fusion
    state.pendingImport?.let { prepared ->
        ImportConfirmationDialog(
            prepared = prepared,
            onConfirm = { mode -> viewModel.confirmPendingImport(mode) },
            onDismiss = { viewModel.dismissPendingImport() }
        )
    }
}

@Composable
private fun ImportConfirmationDialog(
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
                            text = "Sauvegarde v${preview.sourceVersion} détectée : migration automatique v${preview.sourceVersion} → v7 appliquée.",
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
                        Text("Variantes actives : ${preview.activeRecordsCount} (${preview.recordCount} fiches)", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
                        Text("Séances archivées (historique) : ${preview.totalHistoryEntries}", style = MaterialTheme.typography.bodySmall, color = ObsidianColors.TextSecondary)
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

@Composable
private fun SystemSectionCard(
    title: String,
    badge: String,
    badgeColor: Color,
    badgeBg: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ObsidianColors.TextPrimary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SystemActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.3f)),
        contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusBadge(text: String, ok: Boolean) {
    val tint = if (ok) ObsidianColors.SuccessLight else ObsidianColors.WarningLight
    val bg = if (ok) ObsidianColors.SuccessContainer else ObsidianColors.WarningContainer
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
