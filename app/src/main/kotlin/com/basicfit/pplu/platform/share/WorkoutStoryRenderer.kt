package com.basicfit.pplu.platform.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.program.PpluProgram

internal object WorkoutStoryRenderer {

    private data class ExerciseCardDrawSpec(
        val y: Float,
        val posIdx: Int,
        val vIdx: Int,
        val exercise: ExerciseDefinition,
        val record: ExerciseRecord
    )

    private data class CardMetrics(
        val isCompact: Boolean,
        val cardH: Float,
        val titleSize: Float,
        val metaSize: Float,
        val gripSize: Float,
        val perfSize: Float,
        val bioSize: Float,
        val bioLineH: Float
    )

    private class WorkoutCardPaints(metrics: CardMetrics) {
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.CARD_BG
            style = Paint.Style.FILL
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.PRIMARY
            style = Paint.Style.FILL
        }
        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = metrics.titleSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tag = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.PRIMARY_LIGHT
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val meta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.PRIMARY_LIGHT
            textSize = metrics.metaSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val grip = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.INFO_LIGHT
            textSize = metrics.gripSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bio = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_BODY
            textSize = metrics.bioSize
        }
    }

    fun render(snapshot: BackupSnapshot, workoutIdx: Int): Bitmap {
        val safeIdx = workoutIdx.coerceIn(PpluProgram.allWorkouts.indices)
        val workout = PpluProgram.workoutAt(safeIdx) ?: PpluProgram.allWorkouts.first()
        val order = snapshot.exerciseOrder[safeIdx.toString()] ?: PpluProgram.defaultOrder(safeIdx)

        val bitmap = createBitmap(StoryCanvasColors.WIDTH, StoryCanvasColors.HEIGHT)
        val canvas = Canvas(bitmap)

        drawStoryBackdrop(
            canvas = canvas,
            topGlowColor = StoryCanvasColors.GLOW_PRIMARY_SOFT,
            topGlowCenterX = StoryCanvasColors.WIDTH * 0.85f,
            topGlowCenterY = 140f,
            topGlowRadius = 680f,
            topGlowBottom = 900f
        )
        drawTopAccentBar(canvas, 10f)
        drawWorkoutHeader(canvas, workout, PpluProgram.programForWorkoutIdx(safeIdx))

        val count = order.size.coerceAtLeast(1)
        val startY = 128f
        val slotH = (StoryCanvasColors.HEIGHT - startY - 26f) / count
        val metrics = buildCardMetrics(isCompact = count >= 7, cardH = minOf(310f, slotH - 12f))
        val paints = WorkoutCardPaints(metrics)

        order.forEachIndexed { posIdx, origIdx ->
            val ex = workout.exercises.getOrNull(origIdx) ?: return@forEachIndexed
            val vIdx = snapshot.selectedVariants["${safeIdx}_$origIdx"] ?: 0
            val rec = SetValidationEngine.normalizeRecord(snapshot.recordFor(safeIdx, origIdx, vIdx), ex.numSets)
            drawExerciseCard(
                canvas = canvas,
                spec = ExerciseCardDrawSpec(
                    y = startY + posIdx * slotH,
                    posIdx = posIdx,
                    vIdx = vIdx,
                    exercise = ex,
                    record = rec
                ),
                metrics = metrics,
                paints = paints
            )
        }

        return bitmap
    }

    private fun drawWorkoutHeader(canvas: Canvas, workout: WorkoutPlan, program: TrainingProgram) {
        val badgeLeftX = drawPillBadge(
            canvas = canvas,
            label = program.displayName,
            rightX = 1044f,
            centerY = 54f,
            bgColor = StoryCanvasColors.PRIMARY_CONTAINER,
            borderColor = StoryCanvasColors.PRIMARY,
            textColor = StoryCanvasColors.PRIMARY_LIGHT
        )
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawEllipsizedText(canvas, workout.title, 44f, 68f, (badgeLeftX - 60f).coerceAtLeast(100f), titlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        drawEllipsizedText(canvas, workout.subtitle, 44f, 100f, 992f, subtitlePaint)
    }

    private fun buildCardMetrics(isCompact: Boolean, cardH: Float): CardMetrics = CardMetrics(
        isCompact = isCompact,
        cardH = cardH,
        titleSize = if (isCompact) 24f else 26f,
        metaSize = if (isCompact) 19f else 20f,
        gripSize = if (isCompact) 19f else 20f,
        perfSize = if (isCompact) 18f else 19f,
        bioSize = if (isCompact) 16f else 18f,
        bioLineH = if (isCompact) 20f else 23f
    )

    private fun drawExerciseCard(
        canvas: Canvas,
        spec: ExerciseCardDrawSpec,
        metrics: CardMetrics,
        paints: WorkoutCardPaints
    ) {
        val y = spec.y
        val exercise = spec.exercise
        val record = spec.record
        val vIdx = spec.vIdx
        val variant = exercise.variants.getOrNull(vIdx) ?: exercise.variants.first()
        val rect = RectF(36f, y, 1044f, y + metrics.cardH)
        canvas.drawRoundRect(rect, 22f, 22f, paints.cardBg)
        canvas.drawRoundRect(rect, 22f, 22f, paints.cardBorder)
        canvas.drawRoundRect(RectF(36f, y + 12f, 44f, y + metrics.cardH - 12f), 4f, 4f, paints.stripe)

        val yTitle = y + (if (metrics.isCompact) 34f else 38f)
        val yMeta = y + (if (metrics.isCompact) 64f else 70f)
        val yGrip = y + (if (metrics.isCompact) 92f else 101f)
        val yPerf = y + (if (metrics.isCompact) 121f else 133f)
        val yBio = y + (if (metrics.isCompact) 149f else 165f)

        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val pulleyTag = if (isPulley) " [${curRatio}:1]" else ""
        val vTag = (if (vIdx == 0) "PRINCIPAL" else "VARIANTE V$vIdx") + pulleyTag
        val tagWidth = paints.tag.measureText(vTag)
        canvas.drawText(vTag, 1020f - tagWidth, yTitle - 2f, paints.tag)

        drawEllipsizedText(canvas, "${spec.posIdx + 1}. ${variant.name}", 62f, yTitle, 1020f - tagWidth - 78f, paints.title)
        drawEllipsizedText(canvas, "${exercise.sets}  •  ${exercise.rir}  •  Repos ${exercise.effectiveRest(variant)}  •  ${exercise.muscle}", 62f, yMeta, 956f, paints.meta)
        drawEllipsizedText(canvas, "Prise : ${variant.grip}", 62f, yGrip, 956f, paints.grip)

        val (perfLine, perfColor) = resolvePerfLine(record, isPulley, curRatio)
        val perfPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = perfColor
            textSize = metrics.perfSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawEllipsizedText(canvas, perfLine, 62f, yPerf, 956f, perfPaint)

        drawWrappedText(
            canvas = canvas,
            text = variant.bio.ifBlank { exercise.bio },
            box = WrappedTextBox(
                startX = 62f,
                startY = yBio,
                maxWidth = 955f,
                maxBottomY = y + metrics.cardH - 8f,
                lineHeight = metrics.bioLineH
            ),
            paint = paints.bio
        )
    }

    private fun resolvePerfLine(
        record: ExerciseRecord,
        isPulley: Boolean,
        curRatio: Int
    ): Pair<String, Int> {
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
        val curPerf = PulleyCalculator.formatCurrentSetsSummary(record.currentSets)
        val lastPerf = if (isPulley && curRatio != lastRatio) {
            PulleyCalculator.formatConvertedSetsSummary(record.lastSets, lastRatio, curRatio)
        } else {
            PulleyCalculator.formatSetsSummary(record.lastSets)
        }

        val baseColor: Int
        var line = when {
            curPerf.isNotEmpty() -> {
                baseColor = StoryCanvasColors.EMERALD
                "Aujourd'hui : $curPerf"
            }
            lastPerf.isNotEmpty() -> {
                baseColor = StoryCanvasColors.WARNING
                val ratioNote = if (isPulley && curRatio != lastRatio) " • ${lastRatio}:1→${curRatio}:1" else ""
                "Dernière (${record.lastDate ?: "Archivée"}$ratioNote) : $lastPerf"
            }
            else -> {
                baseColor = StoryCanvasColors.TEXT_MUTED
                "Perf : Aucune série enregistrée"
            }
        }
        if (record.note.isNotBlank()) {
            line += "  |  Note : ${record.note.trim()}"
        }
        return line to baseColor
    }
}
