package com.basicfit.pplu.platform

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.share.StoryCardRenderer
import com.basicfit.pplu.platform.timer.NotificationPermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlatformHelpersTest {

    @Test
    fun notificationPermissionsStatusAndSettingsFallbackWork() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val status = NotificationPermissions.getStatus(ctx)
        assertEquals(35, status.sdkInt)

        val shadowApp = shadowOf(ctx as Application)
        val pm = shadowOf(ctx.packageManager)
        val comp = ComponentName(ctx.packageName, "com.test.NotifSettingsActivity")
        pm.addActivityIfNotPresent(comp)
        pm.addIntentFilterForActivity(
            comp,
            IntentFilter(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
        )

        NotificationPermissions.openPromotedOrNotificationSettings(ctx)
        val started = shadowApp.nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started.action)
    }

    @Test
    fun notificationPermissionsFallsBackToAppDetailsWhenNoNotifActivity() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val shadowApp = shadowOf(ctx as Application)
        NotificationPermissions.openPromotedOrNotificationSettings(ctx)
        val started = shadowApp.nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
    }

    @Test
    fun androidFileTransferClipboardReadWriteAndPurgeWork() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val filename = AndroidFileTransfer.defaultJsonFilename()
        assertTrue(filename.startsWith("pplu-performances-") && filename.endsWith(".json"))

        AndroidFileTransfer.copyToClipboard(ctx, "test", "{\"ok\":true}")
        assertEquals("{\"ok\":true}", AndroidFileTransfer.readFromClipboard(ctx))

        val tempFile = File(ctx.cacheDir, "roundtrip_test.json")
        val uri = Uri.fromFile(tempFile)
        assertTrue(AndroidFileTransfer.writeTextToUri(ctx, uri, "bonjour").isSuccess)
        assertEquals("bonjour", AndroidFileTransfer.readTextFromUri(ctx, uri).getOrNull())
        tempFile.delete()

        val purgeDir = File(ctx.cacheDir, "purge_test").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val protectedFile = File(purgeDir, "protected.json").apply {
            writeText("keep")
            setLastModified(now - 100_000_000L)
        }
        val oldFile = File(purgeDir, "old.json").apply {
            writeText("old")
            setLastModified(now - 100_000_000L)
        }
        val recentFiles = (1..6).map { idx ->
            File(purgeDir, "recent_$idx.json").apply {
                writeText("r$idx")
                setLastModified(now - idx * 1000L)
            }
        }
        AndroidFileTransfer.purgeStaleCacheFiles(
            dir = purgeDir,
            protectFile = protectedFile,
            maxAgeMs = 10_000_000L,
            keepNewestCount = 3,
            nowMs = now
        )
        assertTrue(protectedFile.exists())
        assertFalse(oldFile.exists())
        assertTrue(recentFiles[0].exists())
        assertTrue(recentFiles[1].exists())
        assertTrue(recentFiles[2].exists())
        assertFalse(recentFiles[5].exists())
        purgeDir.deleteRecursively()
    }

    @Test
    fun storyCardRendererMetadataHandlesPplUUlUlAndInvalidIndex() {
        assertNull(StoryCardRenderer.singleWorkoutShareMetadata(99))

        val pushMeta = requireNotNull(StoryCardRenderer.singleWorkoutShareMetadata(0))
        assertTrue(pushMeta.fileName.endsWith("_story.png"))
        assertTrue(pushMeta.subject.contains("PPL + U"))

        val (ululFiles, ululMeta) = StoryCardRenderer.allWorkoutStoriesShareMetadata(TrainingProgram.UL_UL)
        assertEquals(4, ululFiles.size)
        assertTrue(ululMeta.subject.contains("UL + UL"))
        assertTrue(ululMeta.chooserTitle.contains("4 fiches"))

        val log = WorkoutSessionLog(
            id = "4/bad:id",
            workoutIdx = 4,
            completedAtMs = 1_000L,
            dateLabel = "10/12/26",
            durationMin = 45,
            completedSets = 21,
            totalSets = 21,
            exercisesCount = 7,
            totalVolumeKg = 4000.0
        )
        val recapMeta = StoryCardRenderer.postSessionRecapShareMetadata(log)
        assertFalse(recapMeta.fileName.contains("/"))
        assertFalse(recapMeta.fileName.contains(":"))
        assertTrue(recapMeta.subject.contains("UPPER A"))

        val blankIdMeta = StoryCardRenderer.postSessionRecapShareMetadata(log.copy(id = ""))
        assertTrue(blankIdMeta.fileName.contains("4_1000"))

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val snap = BackupMigrator.createEmptySnapshot()
        assertNull(StoryCardRenderer.buildSingleWorkoutShareIntent(ctx, snap, 99))
    }
}
