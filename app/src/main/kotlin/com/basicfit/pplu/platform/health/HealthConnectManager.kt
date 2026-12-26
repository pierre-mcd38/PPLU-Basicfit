package com.basicfit.pplu.platform.health

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val hasWritePermission: Boolean = false
)

class HealthConnectManager(
    private val context: Context,
    private val preferencesStore: UserPreferencesStore,
    private val sdkStatusProvider: (Context) -> Int = { HealthConnectClient.getSdkStatus(it) },
    private val grantedPermissionsProvider: suspend (Context) -> Set<String> = { ctx ->
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
    },
    private val insertRecordAction: suspend (Context, ExerciseSessionRecord) -> Unit = { ctx, record ->
        HealthConnectClient.getOrCreate(ctx).insertRecords(listOf(record))
    }
) {

    fun getAvailability(): HealthConnectAvailability {
        val sdkStatus = runCatching {
            sdkStatusProvider(context)
        }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

        return when (sdkStatus) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    suspend fun getStatus(): HealthConnectStatus {
        val availability = getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectStatus(availability = availability, hasWritePermission = false)
        }
        val granted = runCatching {
            grantedPermissionsProvider(context)
        }.getOrDefault(emptySet())

        return HealthConnectStatus(
            availability = availability,
            hasWritePermission = REQUIRED_PERMISSIONS.all { it in granted }
        )
    }

    suspend fun exportSession(
        log: WorkoutSessionLog,
        onlyIfAutoEnabled: Boolean
    ): Result<Unit> {
        if (onlyIfAutoEnabled) {
            val settings = preferencesStore.healthConnectSettings.first()
            if (!settings.autoExportEnabled) {
                return Result.success(Unit)
            }
        }

        val status = getStatus()
        if (status.availability != HealthConnectAvailability.AVAILABLE) {
            val msg = when (status.availability) {
                HealthConnectAvailability.UPDATE_REQUIRED -> "Mise à jour de Health Connect requise"
                else -> "Health Connect indisponible sur cet appareil"
            }
            preferencesStore.recordHealthConnectExportError(msg)
            return Result.failure(IllegalStateException(msg))
        }

        if (!status.hasWritePermission) {
            val msg = "Permission d'écriture Health Connect manquante"
            preferencesStore.recordHealthConnectExportError(msg)
            return Result.failure(SecurityException(msg))
        }

        return runCatching {
            val record = buildExerciseSessionRecord(log)
            insertRecordAction(context, record)
            val resolvedId = log.id.ifBlank { "${log.workoutIdx}_${log.completedAtMs}" }
            preferencesStore.recordHealthConnectExportSuccess(
                timestampMs = System.currentTimeMillis(),
                logId = resolvedId
            )
        }.onFailure { err ->
            preferencesStore.recordHealthConnectExportError(
                err.message ?: "Erreur lors de l'export Health Connect"
            )
        }
    }

    companion object {
        const val DEFAULT_DURATION_MIN = 45
        private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getWritePermission(ExerciseSessionRecord::class)
        )

        fun buildExerciseSessionRecord(
            log: WorkoutSessionLog,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): ExerciseSessionRecord {
            val workout = PpluProgram.workoutAt(log.workoutIdx)
            val workoutShort = workout?.shortTab ?: "MUSCULATION"
            val programPrefix = PpluProgram.programForWorkoutIdx(log.workoutIdx).exportTag
            val endInstant = Instant.ofEpochMilli(log.completedAtMs.coerceAtLeast(1L))
            val durationMin = (log.durationMin ?: DEFAULT_DURATION_MIN).coerceIn(1, 720).toLong()
            val startInstant = endInstant.minusSeconds(durationMin * 60L)
            val startZoneOffset = zoneId.rules.getOffset(startInstant)
            val endZoneOffset = zoneId.rules.getOffset(endInstant)

            val tonnageText = if (log.totalVolumeKg >= 1000.0) {
                String.format(Locale.FRANCE, "%.1f t", log.totalVolumeKg / 1000.0)
            } else {
                "${log.totalVolumeKg.roundToInt()} kg"
            }
            val notesParts = buildList {
                add("${log.exercisesCount} exercice(s)")
                add("${log.completedSets}/${log.totalSets} séries")
                if (log.totalVolumeKg > 0.0) add("Tonnage : $tonnageText")
                if (log.prCount > 0) add("${log.prCount} PR")
                if (log.isDeload) add("Semaine Deload")
            }
            val resolvedId = log.id.ifBlank { "${log.workoutIdx}_${log.completedAtMs}" }

            return ExerciseSessionRecord(
                startTime = startInstant,
                startZoneOffset = startZoneOffset,
                endTime = endInstant,
                endZoneOffset = endZoneOffset,
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                title = "$programPrefix — $workoutShort",
                notes = notesParts.joinToString(" • "),
                metadata = Metadata.manualEntry(clientRecordId = "pplu_session_$resolvedId")
            )
        }

        fun openHealthConnectSettingsOrInstall(context: Context) {
            val availability = runCatching {
                HealthConnectClient.getSdkStatus(context)
            }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

            if (availability == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
                val marketIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = "market://details?id=$HEALTH_CONNECT_PACKAGE".toUri()
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val webIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE".toUri()
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(marketIntent) }
                    .onFailure { runCatching { context.startActivity(webIntent) } }
                return
            }

            val settingsIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(settingsIntent) }
        }
    }
}
