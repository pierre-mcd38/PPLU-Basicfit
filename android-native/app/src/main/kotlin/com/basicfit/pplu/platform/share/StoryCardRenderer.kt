package com.basicfit.pplu.platform.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.program.PpluProgram
import java.io.File
import java.io.FileOutputStream

/**
 * Génère des fiches Story HD 9:16 (1080×1920) natives via Android Canvas
 * dans l'esthétique moderne Obsidian Kinetic et les partage via FileProvider.
 */
object StoryCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    fun renderWorkoutBitmap(snapshot: BackupSnapshot, workoutIdx: Int): Bitmap {
        val safeIdx = workoutIdx.coerceIn(PpluProgram.workouts.indices)
        val workout = PpluProgram.workouts[safeIdx]
        val order = snapshot.exerciseOrder[safeIdx.toString()] ?: PpluProgram.defaultOrder(safeIdx)

        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Fond Obsidian profond + halo Indigo subtil en haut
        val bgPaint = Paint().apply {
            color = Color.parseColor("#090B10")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        val glowPaint = Paint().apply {
            shader = RadialGradient(
                WIDTH * 0.85f,
                140f,
                680f,
                Color.parseColor("#2A7C6CF6"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 900f, glowPaint)

        // Barre supérieure Indigo -> Emerald
        val topBarPaint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                WIDTH.toFloat(),
                0f,
                Color.parseColor("#7C6CF6"),
                Color.parseColor("#22C58B"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 10f, topBarPaint)

        // En-tête séance
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(workout.title, 44f, 68f, titlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        drawEllipsizedText(canvas, workout.subtitle, 44f, 100f, 992f, subtitlePaint)

        val count = order.size.coerceAtLeast(1)
        val isCompact = count >= 7
        val startY = 128f
        val availH = HEIGHT - startY - 26f
        val slotH = availH / count
        val cardH = minOf(310f, slotH - 12f)

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#121620")
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#263044")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C6CF6")
            style = Paint.Style.FILL
        }

        order.forEachIndexed { posIdx, origIdx ->
            val ex = workout.exercises.getOrNull(origIdx) ?: return@forEachIndexed
            val vIdx = snapshot.selectedVariants["${safeIdx}_$origIdx"] ?: 0
            val variant = ex.variants.getOrNull(vIdx) ?: ex.variants.first()
            val key = RecordKey(safeIdx, origIdx, vIdx).toStorageKey()
            val rec = SetValidationEngine.normalizeRecord(snapshot.records[key], ex.numSets)

            val y = startY + posIdx * slotH
            val rect = RectF(36f, y, 1044f, y + cardH)
            canvas.drawRoundRect(rect, 22f, 22f, cardBgPaint)
            canvas.drawRoundRect(rect, 22f, 22f, cardBorderPaint)

            val stripeRect = RectF(36f, y + 12f, 44f, y + cardH - 12f)
            canvas.drawRoundRect(stripeRect, 4f, 4f, accentStripePaint)

            val titleSize = if (isCompact) 24f else 26f
            val metaSize = if (isCompact) 19f else 20f
            val gripSize = if (isCompact) 19f else 20f
            val perfSize = if (isCompact) 18f else 19f
            val bioSize = if (isCompact) 16f else 18f
            val bioLineH = if (isCompact) 20f else 23f

            val yTitle = y + (if (isCompact) 34f else 38f)
            val yMeta = y + (if (isCompact) 64f else 70f)
            val yGrip = y + (if (isCompact) 92f else 101f)
            val yPerf = y + (if (isCompact) 121f else 133f)
            var yBio = y + (if (isCompact) 149f else 165f)

            val exTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
                textSize = titleSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B5ADFF")
                textSize = 17f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val isPulley = PulleyCalculator.isPulleyVariant(variant)
            val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else 1
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.lastPulleyRatio) else 1
            val pulleyTag = if (isPulley) " [${curRatio}:1]" else ""
            val vTag = (if (vIdx == 0) "PRINCIPAL" else "VARIANTE V$vIdx") + pulleyTag
            val tagWidth = tagPaint.measureText(vTag)
            canvas.drawText(vTag, 1020f - tagWidth, yTitle - 2f, tagPaint)

            drawEllipsizedText(
                canvas,
                "${posIdx + 1}. ${variant.name}",
                62f,
                yTitle,
                1020f - tagWidth - 78f,
                exTitlePaint
            )

            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B5ADFF")
                textSize = metaSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawEllipsizedText(
                canvas,
                "${ex.sets}  •  ${ex.rir}  •  Repos ${ex.rest}  •  ${ex.muscle}",
                62f,
                yMeta,
                956f,
                metaPaint
            )

            val gripPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                textSize = gripSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawEllipsizedText(canvas, "Prise : ${variant.grip}", 62f, yGrip, 956f, gripPaint)

            val curPerf = PulleyCalculator.formatCurrentSetsSummary(rec.currentSets)
            val lastPerf = if (isPulley && curRatio != lastRatio) {
                PulleyCalculator.formatConvertedSetsSummary(rec.lastSets, lastRatio, curRatio)
            } else {
                PulleyCalculator.formatSetsSummary(rec.lastSets)
            }

            val perfColor: Int
            var perfLine: String
            if (curPerf.isNotEmpty()) {
                perfLine = "Aujourd'hui : $curPerf"
                perfColor = Color.parseColor("#22C58B")
            } else if (lastPerf.isNotEmpty()) {
                val ratioNote = if (isPulley && curRatio != lastRatio) " • ${lastRatio}:1→${curRatio}:1" else ""
                perfLine = "Dernière (${rec.lastDate ?: "Archivée"}$ratioNote) : $lastPerf"
                perfColor = Color.parseColor("#F59E0B")
            } else {
                perfLine = "Perf : Aucune série enregistrée"
                perfColor = Color.parseColor("#64748B")
            }
            if (rec.note.isNotBlank()) {
                perfLine += "  |  Note : ${rec.note.trim()}"
            }

            val perfPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = perfColor
                textSize = perfSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawEllipsizedText(canvas, perfLine, 62f, yPerf, 956f, perfPaint)

            val bioPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = bioSize
            }
            val bioText = variant.bio.ifBlank { ex.bio }
            val words = bioText.split(" ")
            var line = ""
            val maxW = 955f
            for (word in words) {
                val test = if (line.isEmpty()) word else "$line $word"
                if (bioPaint.measureText(test) > maxW) {
                    if (yBio <= y + cardH - 10f) {
                        canvas.drawText(line, 62f, yBio, bioPaint)
                    }
                    line = word
                    yBio += bioLineH
                } else {
                    line = test
                }
            }
            if (line.isNotEmpty() && yBio <= y + cardH - 8f) {
                canvas.drawText(line, 62f, yBio, bioPaint)
            }
        }

        return bitmap
    }

    fun writeBitmapToCacheUri(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val dir = File(context.cacheDir, "stories").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildSingleWorkoutShareIntent(context: Context, snapshot: BackupSnapshot, workoutIdx: Int): Intent? {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx) ?: return null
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

    fun buildAllWorkoutStoriesShareIntent(context: Context, snapshot: BackupSnapshot): Intent {
        val uris = ArrayList<Uri>(PpluProgram.workouts.size)
        PpluProgram.workouts.forEachIndexed { idx, w ->
            val bmp = renderWorkoutBitmap(snapshot, idx)
            uris.add(writeBitmapToCacheUri(context, bmp, "PPLU_${w.id}_story.png"))
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/png"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, "Pack 4 Fiches PPLU (9:16)")
            putExtra(Intent.EXTRA_TEXT, "4 Fiches HD 1080×1920 (Push, Pull, Legs, Upper)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Partager les 4 fiches PNG")
    }

    private fun drawEllipsizedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: TextPaint
    ) {
        if (paint.measureText(text) <= maxWidth) {
            canvas.drawText(text, x, y, paint)
            return
        }
        val ellipsis = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        canvas.drawText(text.substring(0, end) + ellipsis, x, y, paint)
    }
}
