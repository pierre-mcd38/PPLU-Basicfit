package com.basicfit.pplu.platform

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.platform.health.HealthConnectManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthConnectManagerTest {

    private lateinit var context: Context
    private lateinit var preferencesStore: UserPreferencesStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferencesStore = UserPreferencesStore(context)
        runBlocking {
            (context.applicationContext as? PpluApplication)?.awaitStartupSyncForTest()
            preferencesStore.clearAllForTest()
        }
    }

    private fun sampleLog(
        id: String = "0_1765450000000",
        workoutIdx: Int = 0,
        durationMin: Int? = 50,
        totalVolumeKg: Double = 6400.0,
        prCount: Int = 2,
        isDeload: Boolean = false
    ) = WorkoutSessionLog(
        id = id,
        workoutIdx = workoutIdx,
        completedAtMs = 1765450000000L,
        dateLabel = "11/12/26",
        durationMin = durationMin,
        completedSets = 18,
        totalSets = 18,
        exercisesCount = 6,
        totalVolumeKg = totalVolumeKg,
        prCount = prCount,
        isDeload = isDeload
    )

    @Test
    fun getAvailabilityAndStatusMapAllSdkStatesAndPermissions() = runTest {
        val unavailable = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_UNAVAILABLE }
        )
        assertEquals(HealthConnectAvailability.UNAVAILABLE, unavailable.getAvailability())
        assertFalse(unavailable.getStatus().hasWritePermission)

        val updateRequired = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED }
        )
        assertEquals(HealthConnectAvailability.UPDATE_REQUIRED, updateRequired.getAvailability())
        assertEquals(HealthConnectAvailability.UPDATE_REQUIRED, updateRequired.getStatus().availability)

        val noPermission = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { emptySet() }
        )
        assertEquals(HealthConnectAvailability.AVAILABLE, noPermission.getStatus().availability)
        assertFalse(noPermission.getStatus().hasWritePermission)

        val ready = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { HealthConnectManager.REQUIRED_PERMISSIONS }
        )
        assertEquals(HealthConnectAvailability.AVAILABLE, ready.getStatus().availability)
        assertTrue(ready.getStatus().hasWritePermission)
    }

    @Test
    fun exportSessionSkipsWhenAutoDisabledAndHandlesErrorBranches() = runTest {
        var insertCalled = false
        val readyManager = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { HealthConnectManager.REQUIRED_PERMISSIONS },
            insertRecordAction = { _, _ -> insertCalled = true }
        )

        // onlyIfAutoEnabled=true skips when disabled
        val skipped = readyManager.exportSession(sampleLog(), onlyIfAutoEnabled = true)
        assertTrue(skipped.isSuccess)
        assertFalse(insertCalled)

        // Unavailable persists error
        val unavailable = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_UNAVAILABLE }
        )
        val unavailRes = unavailable.exportSession(sampleLog(), onlyIfAutoEnabled = false)
        assertTrue(unavailRes.isFailure)
        assertTrue(preferencesStore.healthConnectSettings.first().lastError.orEmpty().contains("indisponible"))

        // Missing permission returns SecurityException
        val missingPerm = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { emptySet() }
        )
        val permRes = missingPerm.exportSession(sampleLog(), onlyIfAutoEnabled = false)
        assertTrue(permRes.exceptionOrNull() is SecurityException)
        assertTrue(preferencesStore.healthConnectSettings.first().lastError.orEmpty().contains("Permission"))

        // Insert failure persists error
        val failingInsert = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { HealthConnectManager.REQUIRED_PERMISSIONS },
            insertRecordAction = { _, _ -> error("Service Health Connect indisponible") }
        )
        val failRes = failingInsert.exportSession(sampleLog(), onlyIfAutoEnabled = false)
        assertTrue(failRes.isFailure)
        assertEquals("Service Health Connect indisponible", preferencesStore.healthConnectSettings.first().lastError)
    }

    @Test
    fun exportSessionSuccessInsertsRecordAndPersistsExportMetadata() = runTest {
        val inserted = mutableListOf<ExerciseSessionRecord>()
        val manager = HealthConnectManager(
            context = context,
            preferencesStore = preferencesStore,
            sdkStatusProvider = { HealthConnectClient.SDK_AVAILABLE },
            grantedPermissionsProvider = { HealthConnectManager.REQUIRED_PERMISSIONS },
            insertRecordAction = { _, rec -> inserted.add(rec) }
        )

        preferencesStore.setHealthConnectAutoExportEnabled(true)
        val log = sampleLog(id = "2_1765450000000", workoutIdx = 2, durationMin = 65, totalVolumeKg = 9250.0, prCount = 1)
        val res = manager.exportSession(log, onlyIfAutoEnabled = true)

        assertTrue(res.isSuccess)
        assertEquals(1, inserted.size)
        assertEquals("PPLU — LEGS", inserted.single().title)
        assertEquals("pplu_session_2_1765450000000", inserted.single().metadata.clientRecordId)

        val ululLog = sampleLog(id = "4_1765450000001", workoutIdx = 4, durationMin = 60, totalVolumeKg = 8100.0, prCount = 0)
        val ululRes = manager.exportSession(ululLog, onlyIfAutoEnabled = true)
        assertTrue(ululRes.isSuccess)
        assertEquals(2, inserted.size)
        assertEquals("ULUL — UPPER A", inserted.last().title)
        assertEquals("pplu_session_4_1765450000001", inserted.last().metadata.clientRecordId)

        val settings = preferencesStore.healthConnectSettings.first()
        assertNull(settings.lastError)
        assertEquals("4_1765450000001", settings.lastExportedLogId)
        assertTrue(settings.lastExportAtMs > 0L)
    }

    @Test
    fun buildExerciseSessionRecordFormatsDeloadFallbackIdAndEdgeDurations() {
        val log = sampleLog(
            id = "",
            workoutIdx = 99,
            durationMin = 9999,
            totalVolumeKg = 850.0,
            prCount = 0,
            isDeload = true
        )
        val record = HealthConnectManager.buildExerciseSessionRecord(log, ZoneOffset.UTC)
        assertEquals("PPLU — MUSCULATION", record.title)
        assertEquals("pplu_session_99_1765450000000", record.metadata.clientRecordId)
        assertEquals(Instant.ofEpochMilli(log.completedAtMs).minusSeconds(720L * 60L), record.startTime)
        val notes = record.notes.orEmpty()
        assertTrue(notes.contains("850 kg"))
        assertTrue(notes.contains("Semaine Deload"))
        assertFalse(notes.contains("PR"))
    }
}
