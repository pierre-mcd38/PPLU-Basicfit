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

    internal data class StoryShareMetadata(
        val fileName: String,
        val subject: String,
        val text: String,
        val chooserTitle: String
    )

    internal fun singleWorkoutShareMetadata(workoutIdx: Int): StoryShareMetadata? {
        val workout = PpluProgram.workoutAt(workoutIdx) ?: return null
        val program = PpluProgram.programForWorkoutIdx(workoutIdx)
        return StoryShareMetadata(
            fileName = "${program.exportTag}_${workout.id}_story.png",
            subject = "${program.displayName} — ${workout.title}",
            text = "Fiche séance ${workout.shortTab} (${program.displayName} • 1080×1920)",
            chooserTitle = "Partager la fiche ${workout.shortTab}"
        )
    }

    internal fun allWorkoutStoriesShareMetadata(activeProgram: TrainingProgram): Pair<List<Pair<Int, String>>, StoryShareMetadata> {
        val indices = PpluProgram.workoutIndicesFor(activeProgram)
        val files = mutableListOf<Pair<Int, String>>()
        val names = mutableListOf<String>()
        indices.forEach { wIdx ->
            val w = PpluProgram.workoutAt(wIdx) ?: return@forEach
            files.add(wIdx to "${activeProgram.exportTag}_${w.id}_story.png")
            names.add(w.shortTab)
        }
        val count = files.size
        val meta = StoryShareMetadata(
            fileName = "",
            subject = "Pack $count Fiches ${activeProgram.displayName} (9:16)",
            text = "$count Fiches HD 1080×1920 (${names.joinToString(", ")})",
            chooserTitle = "Partager les $count fiches PNG"
        )
        return files to meta
    }

    internal fun postSessionRecapShareMetadata(log: WorkoutSessionLog): StoryShareMetadata {
        val safeIdx = log.workoutIdx.coerceIn(PpluProgram.allWorkouts.indices)
        val workout = PpluProgram.workoutAt(safeIdx) ?: PpluProgram.allWorkouts.first()
        val program = PpluProgram.programForWorkoutIdx(safeIdx)
        val safeId = log.id.ifBlank { "${safeIdx}_${log.completedAtMs}" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return StoryShareMetadata(
            fileName = "${program.exportTag}_${workout.id}_recap_$safeId.png",
            subject = "Recap ${program.displayName} — ${workout.shortTab} (${log.dateLabel})",
            text = "Séance ${workout.shortTab} (${program.displayName}) terminée — ${log.completedSets}/${log.totalSets} séries",
            chooserTitle = "Partager le recap ${workout.shortTab}"
        )
    }

    fun buildSingleWorkoutShareIntent(context: Context, snapshot: BackupSnapshot, workoutIdx: Int): Intent? {
        val meta = singleWorkoutShareMetadata(workoutIdx) ?: return null
        val bmp = renderWorkoutBitmap(snapshot, workoutIdx)
        val uri = writeBitmapToCacheUri(context, bmp, meta.fileName)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, meta.subject)
            putExtra(Intent.EXTRA_TEXT, meta.text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, meta.chooserTitle)
    }

    fun buildAllWorkoutStoriesShareIntent(
        context: Context,
        snapshot: BackupSnapshot,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): Intent {
        val (files, meta) = allWorkoutStoriesShareMetadata(activeProgram)
        val uris = ArrayList<Uri>(files.size)
        files.forEach { (wIdx, fileName) ->
            val bmp = renderWorkoutBitmap(snapshot, wIdx)
            uris.add(writeBitmapToCacheUri(context, bmp, fileName))
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/png"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, meta.subject)
            putExtra(Intent.EXTRA_TEXT, meta.text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, meta.chooserTitle)
    }

    fun buildPostSessionRecapShareIntent(
        context: Context,
        log: WorkoutSessionLog,
        streakWeeks: Int = 0
    ): Intent {
        val meta = postSessionRecapShareMetadata(log)
        val bmp = renderPostSessionRecapBitmap(log, streakWeeks)
        val uri = writeBitmapToCacheUri(context, bmp, meta.fileName)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, meta.subject)
            putExtra(Intent.EXTRA_TEXT, meta.text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, meta.chooserTitle)
    }
}
