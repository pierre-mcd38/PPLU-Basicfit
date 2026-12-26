package com.basicfit.pplu.platform

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.share.StoryCardRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthConnectAndStoryTest {

    @Test
    fun buildExerciseSessionRecordUsesStrengthTrainingIdempotentIdAndFallbackDuration() {
        val completedMs = 1765450000000L
        val logWithDuration = WorkoutSessionLog(
            id = "0_$completedMs",
            workoutIdx = 0,
            completedAtMs = completedMs,
            dateLabel = "11/12/26",
            durationMin = 52,
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 6400.0,
            prCount = 2
        )

        val record = HealthConnectManager.buildExerciseSessionRecord(logWithDuration, ZoneOffset.UTC)
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, record.exerciseType)
        assertEquals("PPLU — PUSH", record.title)
        assertEquals(Instant.ofEpochMilli(completedMs), record.endTime)
        assertEquals(Instant.ofEpochMilli(completedMs).minusSeconds(52L * 60L), record.startTime)
        assertEquals("pplu_session_0_$completedMs", record.metadata.clientRecordId)
        assertTrue(record.notes.orEmpty().contains("6 exercice(s)"))
        assertTrue(record.notes.orEmpty().contains("2 PR"))

        val logWithoutDuration = logWithDuration.copy(id = "1_$completedMs", workoutIdx = 1, durationMin = null)
        val fallbackRecord = HealthConnectManager.buildExerciseSessionRecord(logWithoutDuration, ZoneOffset.UTC)
        assertEquals(
            Instant.ofEpochMilli(completedMs).minusSeconds(HealthConnectManager.DEFAULT_DURATION_MIN * 60L),
            fallbackRecord.startTime
        )
        assertEquals("PPLU — PULL", fallbackRecord.title)

        val ululUpperA = logWithDuration.copy(id = "4_$completedMs", workoutIdx = 4)
        val ululUpperARecord = HealthConnectManager.buildExerciseSessionRecord(ululUpperA, ZoneOffset.UTC)
        assertEquals("ULUL — UPPER A", ululUpperARecord.title)
        assertEquals("pplu_session_4_$completedMs", ululUpperARecord.metadata.clientRecordId)

        val ululLowerB = logWithDuration.copy(id = "7_$completedMs", workoutIdx = 7)
        val ululLowerBRecord = HealthConnectManager.buildExerciseSessionRecord(ululLowerB, ZoneOffset.UTC)
        assertEquals("ULUL — LOWER B", ululLowerBRecord.title)
    }

    @Test
    fun renderPostSessionRecapBitmapProducesHd916WithAndWithoutPrHighlights() {
        val logWithPrs = WorkoutSessionLog(
            id = "0_1765450000000",
            workoutIdx = 0,
            completedAtMs = 1765450000000L,
            dateLabel = "11/12/26",
            durationMin = 48,
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 8420.0,
            prCount = 2,
            isDeload = false,
            prHighlights = listOf(
                SessionPrHighlight("Chest Press convergente / assise", "90 kg × 8"),
                SessionPrHighlight("Élévations latérales poulie basse", "15 kg × 12 (2:1)")
            )
        )

        val bmpPr = StoryCardRenderer.renderPostSessionRecapBitmap(logWithPrs, streakWeeks = 4)
        assertEquals(1080, bmpPr.width)
        assertEquals(1920, bmpPr.height)

        val logNoPr = logWithPrs.copy(prCount = 0, prHighlights = emptyList(), isDeload = true, durationMin = null)
        val bmpNoPr = StoryCardRenderer.renderPostSessionRecapBitmap(logNoPr, streakWeeks = 0)
        assertEquals(1080, bmpNoPr.width)
        assertEquals(1920, bmpNoPr.height)

        val ululLog = logWithPrs.copy(id = "4_1765450000000", workoutIdx = 4)
        val bmpUlul = StoryCardRenderer.renderPostSessionRecapBitmap(ululLog, streakWeeks = 5)
        assertEquals(1080, bmpUlul.width)
        assertEquals(1920, bmpUlul.height)
    }

    @Test
    fun workoutStoriesAndShareMetadataPreserveOriginalProgramHeadersAndTitles() {
        val emptySnapshot = BackupMigrator.createEmptySnapshot()

        val ppluBmp = StoryCardRenderer.renderWorkoutBitmap(emptySnapshot, workoutIdx = 0)
        val ululUpperABmp = StoryCardRenderer.renderWorkoutBitmap(emptySnapshot, workoutIdx = 4)
        val ululLowerABmp = StoryCardRenderer.renderWorkoutBitmap(emptySnapshot, workoutIdx = 5)
        assertEquals(1080, ppluBmp.width)
        assertEquals(1920, ppluBmp.height)
        assertEquals(1080, ululUpperABmp.width)
        assertEquals(1920, ululUpperABmp.height)
        assertEquals(1080, ululLowerABmp.width)
        assertEquals(1920, ululLowerABmp.height)

        val singlePplu = requireNotNull(StoryCardRenderer.singleWorkoutShareMetadata(0))
        assertEquals("PPLU_push_story.png", singlePplu.fileName)
        assertEquals("PPL + U — SÉANCE 1 : PUSH", singlePplu.subject)
        assertTrue(singlePplu.text.contains("PPL + U"))

        val singleUlul = requireNotNull(StoryCardRenderer.singleWorkoutShareMetadata(5))
        assertEquals("ULUL_lower_a_story.png", singleUlul.fileName)
        assertEquals("UL + UL — SÉANCE 2 : LOWER A (DOMINANTE QUADS)", singleUlul.subject)
        assertTrue(singleUlul.text.contains("UL + UL"))

        val (ppluFiles, packPplu) = StoryCardRenderer.allWorkoutStoriesShareMetadata(TrainingProgram.PPL_U)
        assertEquals(4, ppluFiles.size)
        assertEquals("Pack 4 Fiches PPL + U (9:16)", packPplu.subject)
        assertTrue(ppluFiles.all { it.second.startsWith("PPLU_") })

        val (ululFiles, packUlul) = StoryCardRenderer.allWorkoutStoriesShareMetadata(TrainingProgram.UL_UL)
        assertEquals(4, ululFiles.size)
        assertEquals("Pack 4 Fiches UL + UL (9:16)", packUlul.subject)
        assertTrue(ululFiles.all { it.second.startsWith("ULUL_") })
        assertTrue(packUlul.text.contains("UPPER A"))

        // Old PPL+U log keeps its true PPL+U title/subject even when user switched to UL+UL
        val oldPpluLog = WorkoutSessionLog(
            id = "0_1765450000000",
            workoutIdx = 0,
            completedAtMs = 1765450000000L,
            dateLabel = "11/12/26",
            completedSets = 18,
            totalSets = 18
        )
        val oldPpluRecap = StoryCardRenderer.postSessionRecapShareMetadata(oldPpluLog)
        assertEquals("PPLU_push_recap_0_1765450000000.png", oldPpluRecap.fileName)
        assertEquals("Recap PPL + U — PUSH (11/12/26)", oldPpluRecap.subject)
        assertTrue(oldPpluRecap.text.contains("PPL + U"))

        val ululLog = oldPpluLog.copy(id = "4_1765450000000", workoutIdx = 4)
        val ululRecap = StoryCardRenderer.postSessionRecapShareMetadata(ululLog)
        assertEquals("ULUL_upper_a_recap_4_1765450000000.png", ululRecap.fileName)
        assertEquals("Recap UL + UL — UPPER A (11/12/26)", ululRecap.subject)
        assertTrue(ululRecap.text.contains("UL + UL"))
    }

    @Test
    fun purgeStaleCacheFilesDeletesExpiredAndExcessFilesWhileKeepingProtected() {
        val tempDir = Files.createTempDirectory("pplu-cache-test").toFile()
        try {
            val nowMs = 10_000_000_000L
            val maxAgeMs = 24L * 60L * 60L * 1000L
            val created = (0 until 7).map { idx ->
                File(tempDir, "item_$idx.tmp").apply {
                    writeText("data-$idx")
                    setLastModified(nowMs - idx * 60_000L)
                }
            }
            val expiredProtected = File(tempDir, "protected.tmp").apply {
                writeText("keep")
                setLastModified(nowMs - maxAgeMs - 5_000L)
            }
            val expiredOther = File(tempDir, "expired.tmp").apply {
                writeText("drop")
                setLastModified(nowMs - maxAgeMs - 1_000L)
            }

            AndroidFileTransfer.purgeStaleCacheFiles(
                dir = tempDir,
                protectFile = expiredProtected,
                maxAgeMs = maxAgeMs,
                keepNewestCount = 5,
                nowMs = nowMs
            )

            assertTrue(expiredProtected.exists())
            assertFalse(expiredOther.exists())
            // Protected file was sorted last (index 7 >= 5) and skipped, while items 0..4 (top 5) remain
            for (idx in 0..4) {
                assertTrue("item_$idx should be kept", created[idx].exists())
            }
            assertFalse(created[5].exists())
            assertFalse(created[6].exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
