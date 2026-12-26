package com.basicfit.pplu.platform.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import java.io.File
import java.io.FileOutputStream

/**
 * Génère des fiches Story HD 9:16 (1080×1920) natives via Android Canvas
 * dans l'esthétique moderne Obsidian Kinetic et les partage via FileProvider.
 */
object StoryCardRenderer {

    fun renderWorkoutBitmap(snapshot: BackupSnapshot, workoutIdx: Int): Bitmap =
        WorkoutStoryRenderer.render(snapshot, workoutIdx)

    fun renderPostSessionRecapBitmap(log: WorkoutSessionLog, streakWeeks: Int = 0): Bitmap =
        PostSessionRecapRenderer.render(log, streakWeeks)

    fun writeBitmapToCacheUri(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val dir = File(context.cacheDir, "stories").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        AndroidFileTransfer.purgeStaleCacheFiles(dir, protectFile = file)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildSingleWorkoutShareIntent(context: Context, snapshot: BackupSnapshot, workoutIdx: Int): Intent? {
        val workout = PpluProgram.workoutAt(workoutIdx) ?: return null
        val bmp = renderWorkoutBitmap(snapshot, workoutIdx)
        val uri = writeBitmapToCacheUri(context, bmp, "PPLU_${workout.id}_story.png")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, workout.title)
            putExtra(Intent.EXTRA_TEXT, "Fiche séance ${workout.shortTab} (1080×1920)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Partager la fiche ${workout.shortTab}")
    }

    fun buildAllWorkoutStoriesShareIntent(
        context: Context,
        snapshot: BackupSnapshot,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): Intent {
        val indices = PpluProgram.workoutIndicesFor(activeProgram)
        val uris = ArrayList<Uri>(indices.size)
        val names = mutableListOf<String>()
        indices.forEach { wIdx ->
            val w = PpluProgram.workoutAt(wIdx) ?: return@forEach
            val bmp = renderWorkoutBitmap(snapshot, wIdx)
            uris.add(writeBitmapToCacheUri(context, bmp, "PPLU_${w.id}_story.png"))
            names.add(w.shortTab)
        }
        val count = uris.size
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/png"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, "Pack $count Fiches ${activeProgram.displayName} (9:16)")
            putExtra(Intent.EXTRA_TEXT, "$count Fiches HD 1080×1920 (${names.joinToString(", ")})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Partager les $count fiches PNG")
    }

    fun buildPostSessionRecapShareIntent(
        context: Context,
        log: WorkoutSessionLog,
        streakWeeks: Int = 0
    ): Intent {
        val safeIdx = log.workoutIdx.coerceIn(PpluProgram.allWorkouts.indices)
        val workout = PpluProgram.workoutAt(safeIdx) ?: PpluProgram.allWorkouts.first()
        val bmp = renderPostSessionRecapBitmap(log, streakWeeks)
        val safeId = log.id.ifBlank { "${safeIdx}_${log.completedAtMs}" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val uri = writeBitmapToCacheUri(context, bmp, "PPLU_${workout.id}_recap_$safeId.png")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Recap ${workout.shortTab} (${log.dateLabel})")
            putExtra(Intent.EXTRA_TEXT, "Séance ${workout.shortTab} terminée — ${log.completedSets}/${log.totalSets} séries")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Partager le recap ${workout.shortTab}")
    }
}
