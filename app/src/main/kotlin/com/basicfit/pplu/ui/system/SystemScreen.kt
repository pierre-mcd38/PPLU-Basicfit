package com.basicfit.pplu.ui.system

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.health.connect.client.PermissionController
import com.basicfit.pplu.BuildConfig
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
    var showAllSessionLogs by remember { mutableStateOf(false) }
    var pendingDeleteLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var recapShareLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var resetStep by remember { mutableIntStateOf(0) }
    var pendingExportForReset by remember { mutableStateOf(false) }
    var exportedBeforeReset by remember { mutableStateOf(false) }
    var resetAckChecked by remember { mutableStateOf(false) }

    val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onHealthConnectPermissionsResult(granted)
    }

    DisposableEffect(lifecycleOwner, context) {
        viewModel.refreshNotificationStatus(context)
        viewModel.refreshHealthConnectStatus()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationStatus(context)
                viewModel.refreshHealthConnectStatus()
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
        val fromReset = pendingExportForReset
        pendingExportForReset = false
        if (uri != null) {
            viewModel.exportJsonToUri(context, uri) {
                if (fromReset) {
                    exportedBeforeReset = true
                }
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareImportFromUri(context, uri)
        }
    }

    val openBackupTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onAutoBackupFolderSelected(context, uri)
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
        // 1. Carte Sauvegarde Room & Import/Export JSON v5/v6/v7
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
                            onCheckedChange = { viewModel.setAutoBackupEnabled(it) },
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
                            onClick = { openBackupTreeLauncher.launch(null) },
                            modifier = Modifier.weight(1f)
                        )
                        if (!state.autoBackup.treeUri.isNullOrBlank()) {
                            SystemActionButton(
                                icon = Icons.Rounded.Backup,
                                label = if (state.isAutoBackupRunning) "En cours..." else "Tester",
                                containerColor = ObsidianColors.SuccessContainer,
                                contentColor = ObsidianColors.SuccessLight,
                                onClick = {
                                    if (!state.isAutoBackupRunning) {
                                        viewModel.triggerAutoBackupNow()
                                    }
                                },
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Carte Activité & Régularité (Journal + Calendrier 28 jours)
        item(key = "sys-activity") {
            val analytics = state.analytics
            SystemSectionCard(
                title = "Activité & Régularité",
                badge = "${analytics.recentLogs.size} archivée(s)",
                badgeColor = ObsidianColors.PrimaryLight,
                badgeBg = ObsidianColors.PrimaryContainer
            ) {
                // Grille 2x2 KPIs
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsKpiTile(
                            label = "Séances (sem.)",
                            value = "${analytics.sessionsThisWeek}",
                            accent = ObsidianColors.PrimaryLight,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsKpiTile(
                            label = "Streak",
                            value = "${analytics.streakWeeks} sem.",
                            accent = if (analytics.streakWeeks > 0) ObsidianColors.SuccessLight else ObsidianColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsKpiTile(
                            label = "Durée moy.",
                            value = analytics.averageDurationMin?.let { "$it min" } ?: "—",
                            accent = ObsidianColors.InfoLight,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsKpiTile(
                            label = "Tonnage (7j)",
                            value = formatTonnageLabel(analytics.volume7DaysKg),
                            accent = ObsidianColors.WarningLight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendrier des 28 derniers jours (4 semaines L -> D)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "28 derniers jours",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("L", "M", "M", "J", "V", "S", "D").forEach { dayLbl ->
                            Text(
                                text = dayLbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    analytics.calendarDays.chunked(7).forEach { weekDays ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            weekDays.forEach { day ->
                                ActivityCalendarCell(
                                    day = day,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Liste chronologique des dernières séances archivées
                if (analytics.recentLogs.isEmpty()) {
                    Text(
                        text = "Aucune séance archivée dans le journal pour l'instant. Valide & archive ta prochaine séance pour suivre ta régularité et ton volume réel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextMuted
                    )
                } else {
                    val displayedLogs = if (showAllSessionLogs) {
                        analytics.recentLogs
                    } else {
                        analytics.recentLogs.take(8)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        displayedLogs.forEach { log ->
                            SessionLogRow(
                                log = log,
                                onShareRecapClick = { recapShareLog = log },
                                onDeleteClick = { pendingDeleteLog = log }
                            )
                        }
                        if (analytics.recentLogs.size > 8) {
                            TextButton(
                                onClick = { showAllSessionLogs = !showAllSessionLogs },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = if (showAllSessionLogs) "Réduire le journal" else "Voir tout (${analytics.recentLogs.size})",
                                    color = ObsidianColors.PrimaryLight,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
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

                // Mode Semaine Deload
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Semaine Deload temporaire",
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianColors.TextPrimary
                            )
                            Text(
                                text = "Allège la séance tout en conservant vos charges de référence.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = state.deloadConfig.enabled,
                            onCheckedChange = { viewModel.setDeloadConfig(it, state.deloadConfig.mode) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ObsidianColors.Warning
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            DeloadMode.LOAD_MINUS_15 to "-15 % charge",
                            DeloadMode.SETS_MINUS_1 to "-1 série"
                        ).forEach { (mode, label) ->
                            val selected = state.deloadConfig.mode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) ObsidianColors.WarningContainer else ObsidianColors.Background.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ObsidianColors.Warning else ObsidianColors.OutlineSubtle
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        viewModel.setDeloadConfig(state.deloadConfig.enabled, mode)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) ObsidianColors.WarningLight else ObsidianColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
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

        // 3. Carte Health Connect (Samsung Health / Google Fit)
        item(key = "sys-health-connect") {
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
                            onCheckedChange = { viewModel.setHealthConnectAutoExportEnabled(it) },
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
                            onClick = {
                                healthConnectPermissionLauncher.launch(HealthConnectManager.REQUIRED_PERMISSIONS)
                            },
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
                                onClick = {
                                    if (!state.isHealthConnectExporting) {
                                        viewModel.exportLatestSessionToHealthConnect()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SystemActionButton(
                                icon = Icons.Rounded.Settings,
                                label = "Réglages",
                                containerColor = ObsidianColors.InfoContainer,
                                contentColor = ObsidianColors.InfoLight,
                                onClick = { HealthConnectManager.openHealthConnectSettingsOrInstall(context) },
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
                            onClick = { HealthConnectManager.openHealthConnectSettingsOrInstall(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 4. Volume Hebdomadaire Scientifique (Réel 7j vs Cible)
        item(key = "sys-volume") {
            SystemSectionCard(
                title = "Volume Hebdomadaire Scientifique",
                badge = "7 derniers jours",
                badgeColor = ObsidianColors.InfoLight,
                badgeBg = ObsidianColors.InfoContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.analytics.weeklyVolume.forEach { vol ->
                        val ratio = (vol.actualSets.toFloat() / vol.targetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val barColor = when {
                            vol.actualSets >= vol.targetSets -> ObsidianColors.Success
                            vol.actualSets > 0 -> ObsidianColors.Primary
                            else -> ObsidianColors.TextMuted.copy(alpha = 0.45f)
                        }
                        val countColor = when {
                            vol.actualSets >= vol.targetSets -> ObsidianColors.SuccessLight
                            vol.actualSets > 0 -> ObsidianColors.PrimaryLight
                            else -> ObsidianColors.TextSecondary
                        }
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
                                    text = "${vol.actualSets} / ${vol.targetSets} séries",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = countColor
                                    )
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = barColor,
                                trackColor = ObsidianColors.SurfaceHighest,
                                strokeCap = StrokeCap.Round
                            )
                            Text(
                                text = vol.targetLabel,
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

        // 5. Zone sensible : Réinitialisation propre
        item(key = "sys-reset") {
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
                    onClick = {
                        exportedBeforeReset = false
                        resetAckChecked = false
                        resetStep = 1
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 6. Infos build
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

    // Confirmation suppression entrée du journal de séances
    pendingDeleteLog?.let { targetLog ->
        val workoutLabel = PpluProgram.workouts.getOrNull(targetLog.workoutIdx)?.shortTab ?: "Séance"
        AlertDialog(
            onDismissRequest = { pendingDeleteLog = null },
            containerColor = ObsidianColors.Surface,
            title = { Text("Supprimer du journal ?") },
            text = {
                Text("Retirer la séance $workoutLabel du ${targetLog.dateLabel} du journal d'activité ? L'historique par exercice reste conservé.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSessionLog(targetLog)
                        pendingDeleteLog = null
                    }
                ) {
                    Text("Supprimer", color = ObsidianColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLog = null }) {
                    Text("Annuler", color = ObsidianColors.TextSecondary)
                }
            }
        )
    }

    recapShareLog?.let { recapLog ->
        RecapStoryBottomSheet(
            log = recapLog,
            streakWeeks = state.analytics.streakWeeks,
            isJustArchived = false,
            onDismiss = { recapShareLog = null }
        )
    }

    if (resetStep == 1) {
        ResetExportStepDialog(
            exportedBeforeReset = exportedBeforeReset,
            onExportClick = {
                pendingExportForReset = true
                createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename())
            },
            onContinue = {
                resetAckChecked = false
                resetStep = 2
            },
            onDismiss = { resetStep = 0 }
        )
    } else if (resetStep == 2) {
        ResetFinalConfirmDialog(
            checked = resetAckChecked,
            onCheckedChange = { resetAckChecked = it },
            onConfirmReset = {
                resetStep = 0
                resetAckChecked = false
                viewModel.resetAllWorkoutData()
            },
            onBack = { resetStep = 1 },
            onDismiss = {
                resetStep = 0
                resetAckChecked = false
            }
        )
    }
}

@Composable
private fun ResetExportStepDialog(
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
private fun ResetFinalConfirmDialog(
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

@Composable
private fun AnalyticsKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.7f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianColors.TextSecondary
        )
        Text(
            text = value,
            style = TabularNumericStyle.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ActivityCalendarCell(
    day: CalendarDayStatus,
    modifier: Modifier = Modifier
) {
    val trained = day.workoutIndices.isNotEmpty()
    val bgColor = when {
        trained -> ObsidianColors.SuccessContainer
        day.isFuture -> ObsidianColors.SurfaceVariant.copy(alpha = 0.25f)
        else -> ObsidianColors.Background.copy(alpha = 0.6f)
    }
    val borderColor = when {
        day.isToday -> ObsidianColors.PrimaryLight
        trained -> ObsidianColors.Success.copy(alpha = 0.55f)
        else -> ObsidianColors.OutlineSubtle.copy(alpha = if (day.isFuture) 0.3f else 0.7f)
    }
    val textColor = when {
        trained -> ObsidianColors.SuccessLight
        day.isToday -> ObsidianColors.PrimaryLight
        day.isFuture -> ObsidianColors.TextMuted.copy(alpha = 0.4f)
        else -> ObsidianColors.TextMuted
    }

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(if (day.isToday) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${day.dayOfMonth}",
            style = TabularNumericStyle.copy(
                fontSize = 11.sp,
                fontWeight = if (trained || day.isToday) FontWeight.ExtraBold else FontWeight.Medium,
                color = textColor
            )
        )
    }
}

@Composable
private fun SessionLogRow(
    log: WorkoutSessionLog,
    onShareRecapClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val workoutLabel = PpluProgram.workouts.getOrNull(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val durationTxt = log.durationMin?.let { "$it min" }
    val volumeTxt = if (log.totalVolumeKg > 0.0) formatTonnageLabel(log.totalVolumeKg) else null
    val metaParts = buildList {
        add("${log.completedSets}/${log.totalSets} séries")
        if (durationTxt != null) add(durationTxt)
        if (volumeTxt != null) add(volumeTxt)
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ObsidianColors.PrimaryContainer
                    ) {
                        Text(
                            text = workoutLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.PrimaryLight,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = log.dateLabel,
                        style = TabularNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.TextPrimary
                        )
                    )
                    if (log.isDeload) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.WarningContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Deload",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.WarningLight,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (log.prCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.SuccessContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = ObsidianColors.SuccessLight,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "+${log.prCount} PR",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ObsidianColors.SuccessLight
                                    )
                                )
                            }
                        }
                    }
                }
                Text(
                    text = metaParts,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.5.sp,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }

            IconButton(
                onClick = onShareRecapClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Partager le recap Story",
                    tint = ObsidianColors.InfoLight,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Supprimer cette séance du journal",
                    tint = ObsidianColors.Danger,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun formatTonnageLabel(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}
