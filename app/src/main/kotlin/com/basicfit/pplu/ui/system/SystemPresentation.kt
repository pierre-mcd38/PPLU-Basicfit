package com.basicfit.pplu.ui.system

import com.basicfit.pplu.data.prefs.HealthConnectSettings
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.ImportPreview
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.domain.model.WorkoutPersonalRecordsGroup
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.platform.health.HealthConnectStatus
import com.basicfit.pplu.platform.timer.NotificationPermissionStatus
import java.util.Locale
import kotlin.math.roundToInt

internal enum class WeeklyTrendMetric {
    SESSIONS,
    VOLUME
}

internal data class WeeklyTrendBarUiModel(
    val weekLabel: String,
    val valueText: String,
    val heightDp: Float,
    val isZero: Boolean,
    val isCurrentWeek: Boolean
)

internal data class WeeklyTrendUiModel(
    val badge: String,
    val hasAnyActivity: Boolean,
    val avgLabel: String,
    val totalLabel: String,
    val bars: List<WeeklyTrendBarUiModel>
)

internal enum class VolumeProgressTier {
    REACHED,
    PARTIAL,
    EMPTY
}

internal data class WeeklyVolumeItemUiModel(
    val muscle: String,
    val countLabel: String,
    val targetLabel: String,
    val ratio: Float,
    val tier: VolumeProgressTier
)

internal data class TimerAlertPresentation(
    val summaryHint: String?,
    val notifBadgeText: String,
    val notifBadgeOk: Boolean,
    val liveBadgeText: String,
    val liveBadgeOk: Boolean,
    val showNotifPermissionCta: Boolean
)

internal data class BackupStatusPresentation(
    val updatedLabel: String,
    val dbSummaryText: String,
    val autoBackupStatusText: String,
    val folderButtonLabel: String,
    val showTestButton: Boolean,
    val canToggleAutoBackup: Boolean
)

internal enum class HealthConnectActionMode {
    CONNECT,
    EXPORT_AND_SETTINGS,
    INSTALL_OR_UPDATE,
    NONE
}

internal data class HealthConnectPresentation(
    val availabilityText: String,
    val availabilityOk: Boolean,
    val showWriteBadge: Boolean,
    val writeBadgeText: String,
    val writeBadgeOk: Boolean,
    val showAutoExportToggle: Boolean,
    val lastExportLabel: String?,
    val actionMode: HealthConnectActionMode
)

internal data class PersonalRecordCardUiModel(
    val primaryRecord: String,
    val secondaryRecord: String,
    val metaLine: String,
    val variantBadge: String?,
    val pulleyBadge: String?
)

internal fun buildWeeklyTrendUiModel(
    weeklyTrend: List<WeeklyTrendBucket>,
    metric: WeeklyTrendMetric
): WeeklyTrendUiModel {
    val badge = if (metric == WeeklyTrendMetric.SESSIONS) "Séances / sem." else "Tonnage / sem."
    val hasAnyActivity = weeklyTrend.any { it.sessionsCount > 0 || it.totalVolumeKg > 0.0 }
    if (!hasAnyActivity) {
        return WeeklyTrendUiModel(
            badge = badge,
            hasAnyActivity = false,
            avgLabel = "",
            totalLabel = "",
            bars = emptyList()
        )
    }

    val values = weeklyTrend.map { bucket ->
        if (metric == WeeklyTrendMetric.SESSIONS) bucket.sessionsCount.toDouble() else bucket.totalVolumeKg
    }
    val avg = values.average()
    val avgLabel = if (metric == WeeklyTrendMetric.SESSIONS) {
        String.format(Locale.FRANCE, "Moy. %.1f séances/sem.", avg)
    } else {
        "Moy. ${MetricFormatters.formatTonnage(avg)}/sem."
    }
    val totalLabel = if (metric == WeeklyTrendMetric.SESSIONS) {
        "${weeklyTrend.sumOf { it.sessionsCount }} séances sur ${weeklyTrend.size} sem."
    } else {
        "${MetricFormatters.formatTonnage(weeklyTrend.sumOf { it.totalVolumeKg })} total"
    }
    val maxVal = values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val bars = weeklyTrend.mapIndexed { idx, bucket ->
        val rawValue = values[idx]
        val ratio = (rawValue / maxVal).toFloat().coerceIn(0f, 1f)
        val valueText = when {
            rawValue <= 0.0 -> "0"
            metric == WeeklyTrendMetric.SESSIONS -> "${bucket.sessionsCount}"
            rawValue >= 1000.0 -> String.format(Locale.FRANCE, "%.1ft", rawValue / 1000.0)
            else -> "${rawValue.roundToInt()}"
        }
        WeeklyTrendBarUiModel(
            weekLabel = bucket.weekLabel,
            valueText = valueText,
            heightDp = if (rawValue <= 0.0) 4f else 10f + 54f * ratio,
            isZero = rawValue <= 0.0,
            isCurrentWeek = bucket.isCurrentWeek
        )
    }

    return WeeklyTrendUiModel(
        badge = badge,
        hasAnyActivity = true,
        avgLabel = avgLabel,
        totalLabel = totalLabel,
        bars = bars
    )
}

internal fun buildWeeklyVolumeItems(
    weeklyVolume: List<WeeklyMuscleVolume>
): List<WeeklyVolumeItemUiModel> = weeklyVolume.map { vol ->
    val ratio = (vol.actualSets.toFloat() / vol.targetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val tier = when {
        vol.actualSets >= vol.targetSets -> VolumeProgressTier.REACHED
        vol.actualSets > 0 -> VolumeProgressTier.PARTIAL
        else -> VolumeProgressTier.EMPTY
    }
    WeeklyVolumeItemUiModel(
        muscle = vol.muscle,
        countLabel = "${vol.actualSets} / ${vol.targetSets} séries",
        targetLabel = vol.targetLabel,
        ratio = ratio,
        tier = tier
    )
}

internal fun resolveWorkoutShortLabel(workoutIdx: Int): String =
    PpluProgram.workoutAt(workoutIdx)?.shortTab ?: "SÉANCE"

internal fun formatSessionLogMeta(
    log: WorkoutSessionLog,
    ignoreNonPositiveDuration: Boolean = false
): String = buildList {
    add("${log.completedSets}/${log.totalSets} séries")
    val duration = if (ignoreNonPositiveDuration) log.durationMin?.takeIf { it > 0 } else log.durationMin
    duration?.let { add("$it min") }
    if (log.totalVolumeKg > 0.0) add(MetricFormatters.formatTonnage(log.totalVolumeKg))
}.joinToString(" • ")

internal fun selectDisplayedSessionLogs(
    logs: List<WorkoutSessionLog>,
    showAll: Boolean,
    limit: Int = 8
): List<WorkoutSessionLog> = if (showAll) logs else logs.take(limit)

internal fun toggleSelectedEpochDay(current: Long?, clicked: Long): Long? =
    if (current == clicked) null else clicked

internal fun buildTimerAlertPresentation(
    alerts: TimerAlertSettings,
    notifStatus: NotificationPermissionStatus
): TimerAlertPresentation {
    val noSoundOrVib = !alerts.soundEnabled && !alerts.vibrationEnabled
    val summaryHint = when {
        noSoundOrVib && !alerts.doneNotificationEnabled ->
            "Aucune alerte en fin de repos (chrono dans l'app uniquement)"
        noSoundOrVib && alerts.doneNotificationEnabled ->
            "Mode silencieux (notification visuelle seule)"
        !alerts.doneNotificationEnabled && !alerts.liveNotificationEnabled ->
            "Notifications coupées (son et/ou vibration conservés)"
        !alerts.liveNotificationEnabled ->
            "Chrono en direct masqué (écran verrouillé / Now Bar)"
        !alerts.doneNotificationEnabled ->
            "Notification « Temps de repos terminé » masquée"
        else -> null
    }
    val notifOk = notifStatus.notificationsEnabled
    val (liveBadgeText, liveBadgeOk) = when {
        !alerts.liveNotificationEnabled -> "Chrono en direct coupé dans l'app" to false
        notifStatus.sdkInt >= 36 && notifStatus.canPostPromoted -> "Now Bar / Live Updates actif" to true
        notifStatus.sdkInt >= 36 -> "Now Bar à activer (Samsung)" to false
        else -> "Notification écran verrouillé active" to true
    }
    return TimerAlertPresentation(
        summaryHint = summaryHint,
        notifBadgeText = if (notifOk) "Notifications autorisées" else "Notifications désactivées",
        notifBadgeOk = notifOk,
        liveBadgeText = liveBadgeText,
        liveBadgeOk = liveBadgeOk,
        showNotifPermissionCta = !notifOk
    )
}

internal fun buildBackupStatusPresentation(state: SystemUiState): BackupStatusPresentation {
    val updatedLabel = if (state.lastUpdatedAt > 0L) {
        MetricFormatters.formatDateTime(state.lastUpdatedAt)
    } else {
        "Aucune modification enregistrée"
    }
    val dbSummaryText = "Base SQLite locale (${state.totalRecords} variante(s) • " +
        "${state.totalHistoryEntries} séance(s) archivée(s)). Dernière mise à jour : $updatedLabel."
    val folderLabel = state.autoBackup.folderLabel
    val autoBackupStatusText = if (!folderLabel.isNullOrBlank()) {
        val lastAutoLabel = if (state.autoBackup.lastSuccessAtMs > 0L) {
            MetricFormatters.formatDateTime(state.autoBackup.lastSuccessAtMs)
        } else {
            "En attente d'archivage"
        }
        "Dossier : $folderLabel • Dernière auto : $lastAutoLabel"
    } else {
        "Aucun dossier sélectionné (ex. Documents/PPLU ou dossier synchronisé)."
    }
    return BackupStatusPresentation(
        updatedLabel = updatedLabel,
        dbSummaryText = dbSummaryText,
        autoBackupStatusText = autoBackupStatusText,
        folderButtonLabel = if (folderLabel.isNullOrBlank()) "Choisir dossier" else "Changer dossier",
        showTestButton = !state.autoBackup.treeUri.isNullOrBlank(),
        canToggleAutoBackup = !state.autoBackup.treeUri.isNullOrBlank()
    )
}

internal fun buildHealthConnectPresentation(
    status: HealthConnectStatus,
    settings: HealthConnectSettings
): HealthConnectPresentation {
    val isAvailable = status.availability == HealthConnectAvailability.AVAILABLE
    val isUpdateRequired = status.availability == HealthConnectAvailability.UPDATE_REQUIRED
    val availabilityText = when (status.availability) {
        HealthConnectAvailability.AVAILABLE -> "Health Connect disponible"
        HealthConnectAvailability.UPDATE_REQUIRED -> "Installation / MàJ requise"
        HealthConnectAvailability.UNAVAILABLE -> "Indisponible sur cet appareil"
    }
    val lastExportLabel = if (settings.lastExportAtMs > 0L) {
        "Dernier export Health Connect : ${MetricFormatters.formatDateTime(settings.lastExportAtMs)}"
    } else {
        null
    }
    val actionMode = when {
        isAvailable && !status.hasWritePermission -> HealthConnectActionMode.CONNECT
        isAvailable && status.hasWritePermission -> HealthConnectActionMode.EXPORT_AND_SETTINGS
        isUpdateRequired -> HealthConnectActionMode.INSTALL_OR_UPDATE
        else -> HealthConnectActionMode.NONE
    }
    return HealthConnectPresentation(
        availabilityText = availabilityText,
        availabilityOk = isAvailable,
        showWriteBadge = isAvailable,
        writeBadgeText = if (status.hasWritePermission) "Écriture autorisée" else "Permission requise",
        writeBadgeOk = status.hasWritePermission,
        showAutoExportToggle = isAvailable && status.hasWritePermission,
        lastExportLabel = lastExportLabel,
        actionMode = actionMode
    )
}

internal fun buildPersonalRecordCardUiModel(
    record: VariantPersonalRecord
): PersonalRecordCardUiModel {
    val primaryRecord = if (record.isBodyweightMode) {
        "PDC × ${record.bestReps} reps"
    } else {
        "${PulleyCalculator.formatWeight(record.bestWeightKg)} kg"
    }
    val secondaryRecord = if (record.isBodyweightMode) {
        "Poids de corps"
    } else {
        "1RM ~${record.bestEstimated1Rm.roundToInt()} kg"
    }
    val metaLine = buildString {
        append("${record.sessionsCount} séance(s)")
        record.bestWeightDate?.takeIf { it.isNotBlank() }?.let { append(" • PR le $it") }
    }
    val variantBadge = if (record.variantIdx > 0) "V${record.variantIdx}" else null
    val pulleyBadge = if (record.isPulley && record.pulleyRatio != null) "${record.pulleyRatio}:1" else null
    return PersonalRecordCardUiModel(
        primaryRecord = primaryRecord,
        secondaryRecord = secondaryRecord,
        metaLine = metaLine,
        variantBadge = variantBadge,
        pulleyBadge = pulleyBadge
    )
}

internal fun resolveFilteredPrGroups(
    summary: PersonalRecordsSummary,
    selectedWorkoutIdx: Int?
): Pair<Int?, List<WorkoutPersonalRecordsGroup>> {
    val effectiveIdx = selectedWorkoutIdx?.takeIf { idx ->
        summary.groups.any { it.workoutIdx == idx }
    }
    val displayed = if (effectiveIdx == null) {
        summary.groups
    } else {
        summary.groups.filter { it.workoutIdx == effectiveIdx }
    }
    return effectiveIdx to displayed
}

internal fun formatProgramDaysBadge(workoutsCount: Int, isSelected: Boolean): String =
    if (isSelected) "Actif • $workoutsCount j" else "$workoutsCount jours"

internal fun formatImportPreviewDate(updatedAt: Long): String =
    if (updatedAt > 0L) MetricFormatters.formatDateTime(updatedAt) else "Non horodatée"

internal fun formatImportMigrationBanner(preview: ImportPreview, targetSchemaVersion: Int): String? =
    if (preview.migratedFromV5) {
        "Sauvegarde v${preview.sourceVersion} détectée : migration automatique v${preview.sourceVersion} → v$targetSchemaVersion appliquée."
    } else {
        null
    }

internal sealed interface PasteJsonValidationState {
    data object Empty : PasteJsonValidationState
    data class Valid(val summaryText: String, val migratedFromLegacy: Boolean) : PasteJsonValidationState
    data class Invalid(val errorMessage: String) : PasteJsonValidationState
}

internal fun validatePastedBackupText(rawText: String): PasteJsonValidationState {
    if (rawText.isBlank()) return PasteJsonValidationState.Empty
    return BackupMigrator.parseAndPrepareImport(rawText).fold(
        onSuccess = { prepared ->
            val p = prepared.preview
            val summary = "v${p.sourceVersion} • ${p.activeProgram.displayName} • " +
                "${p.sessionLogsCount} séance(s), ${p.activeRecordsCount} exo(s)"
            PasteJsonValidationState.Valid(
                summaryText = summary,
                migratedFromLegacy = p.migratedFromV5
            )
        },
        onFailure = { error ->
            PasteJsonValidationState.Invalid(
                errorMessage = error.message?.takeIf { it.isNotBlank() } ?: "Format de sauvegarde invalide"
            )
        }
    )
}
