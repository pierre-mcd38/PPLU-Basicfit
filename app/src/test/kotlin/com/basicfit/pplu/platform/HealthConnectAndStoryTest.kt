package com.basicfit.pplu.platform

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.basicfit.pplu.domain.model.SessionPrHighlight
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
