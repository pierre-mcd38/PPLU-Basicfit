package com.basicfit.pplu.platform.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.annotation.ColorInt
import androidx.core.graphics.createBitmap
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import kotlin.math.roundToInt

internal object PostSessionRecapRenderer {

    private data class RecapKpiCardSpec(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val label: String,
        val value: String,
        @param:ColorInt val accentColor: Int
    )

    fun render(log: WorkoutSessionLog, streakWeeks: Int): Bitmap {
        val safeIdx = log.workoutIdx.coerceIn(PpluProgram.allWorkouts.indices)
        val workout = PpluProgram.workoutAt(safeIdx) ?: PpluProgram.allWorkouts.first()

        val bitmap = createBitmap(StoryCanvasColors.WIDTH, StoryCanvasColors.HEIGHT)
        val canvas = Canvas(bitmap)

        drawStoryBackdrop(
            canvas = canvas,
            topGlowColor = StoryCanvasColors.GLOW_PRIMARY,
            topGlowCenterX = StoryCanvasColors.WIDTH * 0.88f,
            topGlowCenterY = 160f,
            topGlowRadius = 740f,
            topGlowBottom = 1000f,
            bottomGlowColor = StoryCanvasColors.GLOW_EMERALD
        )
        drawTopAccentBar(canvas, 12f)
        drawRecapHeader(canvas, workout, log)

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.CARD_BG
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        val highlightTop = drawKpiGrid(canvas, log, cardFillPaint, cardBorderPaint)
        drawHighlightsCard(canvas, log, highlightTop, cardFillPaint, cardBorderPaint)
        drawRecapFooter(canvas, streakWeeks)

        return bitmap
    }

    private fun drawRecapHeader(canvas: Canvas, workout: WorkoutPlan, log: WorkoutSessionLog) {
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 24f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val programBadge = PpluProgram.programForWorkoutIdx(log.workoutIdx).displayName
        canvas.drawText("$programBadge • BASIC-FIT", 64f, 118f, eyebrowPaint)

        var rightBadgeX = StoryCanvasColors.WIDTH - 64f
        if (log.isDeload) {
            rightBadgeX = drawPillBadge(
                canvas = canvas,
                label = "DELOAD",
                rightX = rightBadgeX,
                centerY = 108f,
                bgColor = StoryCanvasColors.WARNING_BG,
                borderColor = StoryCanvasColors.WARNING,
                textColor = StoryCanvasColors.WARNING_TEXT
            ) - 14f
        }
        drawPillBadge(
            canvas = canvas,
            label = "RECAP SÉANCE",
            rightX = rightBadgeX,
            centerY = 108f,
            bgColor = StoryCanvasColors.PRIMARY_CONTAINER,
            borderColor = StoryCanvasColors.PRIMARY,
            textColor = StoryCanvasColors.PRIMARY_LIGHT
        )

        val heroTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = 96f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawEllipsizedText(canvas, workout.shortTab, 64f, 240f, StoryCanvasColors.WIDTH - 128f, heroTitlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 26f
        }
        drawEllipsizedText(canvas, workout.subtitle, 64f, 294f, StoryCanvasColors.WIDTH - 128f, subtitlePaint)

        val dateText = log.dateLabel.ifBlank { "Séance archivée" }
        val dateTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_CHIP
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePadX = 24f
        val dateChipW = dateTextPaint.measureText(dateText) + datePadX * 2f
        val dateChipRect = RectF(64f, 336f, 64f + dateChipW, 396f)
        val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.SURFACE_ALT
            style = Paint.Style.FILL
        }
        val chipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(dateChipRect, 999f, 999f, chipBgPaint)
        canvas.drawRoundRect(dateChipRect, 999f, 999f, chipBorderPaint)
        canvas.drawText(dateText, 64f + datePadX, 375f, dateTextPaint)
    }

    private fun drawKpiGrid(
        canvas: Canvas,
        log: WorkoutSessionLog,
        cardFillPaint: Paint,
        cardBorderPaint: Paint
    ): Float {
        val gridTop = 448f
        val gridGap = 24f
        val cardW = (StoryCanvasColors.WIDTH - 128f - gridGap) / 2f
        val cardH = 224f
        val col2X = 64f + cardW + gridGap
        val row2Y = gridTop + cardH + gridGap

        val specs = listOf(
            RecapKpiCardSpec(64f, gridTop, cardW, cardH, "DURÉE", log.durationMin?.takeIf { it > 0 }?.let { "$it min" } ?: "—", StoryCanvasColors.INFO_LIGHT),
            RecapKpiCardSpec(col2X, gridTop, cardW, cardH, "TONNAGE", MetricFormatters.formatTonnage(log.totalVolumeKg), StoryCanvasColors.WARNING),
            RecapKpiCardSpec(64f, row2Y, cardW, cardH, "SÉRIES", "${log.completedSets} / ${log.totalSets}", StoryCanvasColors.PRIMARY),
            RecapKpiCardSpec(col2X, row2Y, cardW, cardH, "PR DU JOUR", "${log.prCount}", if (log.prCount > 0) StoryCanvasColors.EMERALD else StoryCanvasColors.TEXT_SECONDARY)
        )
        specs.forEach { spec ->
            drawRecapKpiCard(canvas, spec, cardFillPaint, cardBorderPaint)
        }
        return gridTop + (cardH * 2f) + gridGap + 34f
    }

    private fun drawRecapKpiCard(
        canvas: Canvas,
        spec: RecapKpiCardSpec,
        cardFillPaint: Paint,
        cardBorderPaint: Paint
    ) {
        val rect = RectF(spec.left, spec.top, spec.left + spec.width, spec.top + spec.height)
        canvas.drawRoundRect(rect, 28f, 28f, cardFillPaint)
        canvas.drawRoundRect(rect, 28f, 28f, cardBorderPaint)

        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(spec.left + 28f, spec.top + 28f, spec.left + 76f, spec.top + 36f), 4f, 4f, stripePaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 23f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.label, spec.left + 28f, spec.top + 84f, labelPaint)

        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            textSize = 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawEllipsizedText(canvas, spec.value, spec.left + 28f, spec.top + 164f, spec.width - 56f, valuePaint)
    }

    private fun drawHighlightsCard(
        canvas: Canvas,
        log: WorkoutSessionLog,
        highlightTop: Float,
        cardFillPaint: Paint,
        cardBorderPaint: Paint
    ) {
        val highlightBottom = StoryCanvasColors.HEIGHT - 230f
        val highlightRect = RectF(64f, highlightTop, StoryCanvasColors.WIDTH - 64f, highlightBottom)
        canvas.drawRoundRect(highlightRect, 28f, 28f, cardFillPaint)
        canvas.drawRoundRect(highlightRect, 28f, 28f, cardBorderPaint)

        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (log.prCount > 0) StoryCanvasColors.EMERALD_LIGHT else StoryCanvasColors.PRIMARY_LIGHT
            textSize = 24f
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitle = if (log.prCount > 0) "RECORDS PERSONNELS (PR)" else "BILAN DE SÉANCE"
        canvas.drawText(sectionTitle, 102f, highlightTop + 56f, sectionHeaderPaint)

        val dividerPaint = Paint().apply {
            color = StoryCanvasColors.CARD_BORDER
            strokeWidth = 2f
        }
        canvas.drawLine(102f, highlightTop + 82f, StoryCanvasColors.WIDTH - 102f, highlightTop + 82f, dividerPaint)

        when {
            log.prHighlights.isNotEmpty() -> drawPrRows(canvas, log, highlightTop, highlightBottom)
            log.prCount > 0 -> drawPrCountSummary(canvas, log, highlightTop)
            else -> drawCompletionFallback(canvas, log, highlightTop)
        }
    }

    private fun drawPrRows(
        canvas: Canvas,
        log: WorkoutSessionLog,
        highlightTop: Float,
        highlightBottom: Float
    ) {
        val maxVisible = 5
        val visible = log.prHighlights.take(maxVisible)
        val rowStartY = highlightTop + 144f
        val rowStep = 104f
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val perfPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.EMERALD_LIGHT
            textSize = 25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.SURFACE_ALT
            style = Paint.Style.FILL
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.EMERALD_BG
            style = Paint.Style.FILL
        }
        val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.EMERALD
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        visible.forEachIndexed { idx, pr ->
            val cy = rowStartY + idx * rowStep
            canvas.drawRoundRect(RectF(98f, cy - 44f, StoryCanvasColors.WIDTH - 98f, cy + 40f), 18f, 18f, rowBgPaint)

            val badgeText = pr.bestSetLabel
            val badgeW = perfPaint.measureText(badgeText) + 36f
            val badgeRect = RectF(StoryCanvasColors.WIDTH - 116f - badgeW, cy - 28f, StoryCanvasColors.WIDTH - 116f, cy + 24f)
            canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBgPaint)
            canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBorderPaint)
            canvas.drawText(badgeText, badgeRect.left + 18f, cy + 7f, perfPaint)

            drawEllipsizedText(canvas, pr.exerciseName, 124f, cy + 8f, (badgeRect.left - 24f) - 124f, namePaint)
        }

        if (log.prHighlights.size > maxVisible) {
            val morePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = StoryCanvasColors.TEXT_SECONDARY
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val remaining = log.prHighlights.size - maxVisible
            canvas.drawText("+$remaining autre(s) record(s) battu(s)", 102f, highlightBottom - 36f, morePaint)
        }
    }

    private fun drawPrCountSummary(canvas: Canvas, log: WorkoutSessionLog, highlightTop: Float) {
        val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${log.prCount} record(s) personnel(s) battu(s)", 102f, highlightTop + 172f, msgPaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 26f
        }
        canvas.drawText("${log.exercisesCount} exercice(s) validé(s) sur cette séance", 102f, highlightTop + 224f, subPaint)
    }

    private fun drawCompletionFallback(canvas: Canvas, log: WorkoutSessionLog, highlightTop: Float) {
        val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_PRIMARY
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${log.exercisesCount} exercice(s) validé(s)", 102f, highlightTop + 166f, msgPaint)

        val ratio = if (log.totalSets > 0) {
            (log.completedSets.toFloat() / log.totalSets.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val pct = (ratio * 100f).roundToInt()
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_SECONDARY
            textSize = 26f
        }
        canvas.drawText(
            "Complétion : $pct % (${log.completedSets}/${log.totalSets} séries)",
            102f,
            highlightTop + 216f,
            subPaint
        )
        val barBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.BAR_TRACK
            style = Paint.Style.FILL
        }
        val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                102f,
                0f,
                StoryCanvasColors.WIDTH - 102f,
                0f,
                StoryCanvasColors.PRIMARY,
                StoryCanvasColors.EMERALD,
                Shader.TileMode.CLAMP
            )
        }
        val barRect = RectF(102f, highlightTop + 258f, StoryCanvasColors.WIDTH - 102f, highlightTop + 286f)
        canvas.drawRoundRect(barRect, 14f, 14f, barBg)
        val fillW = (barRect.width() * ratio).coerceAtLeast(28f)
        canvas.drawRoundRect(RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom), 14f, 14f, barFill)
    }

    private fun drawRecapFooter(canvas: Canvas, streakWeeks: Int) {
        if (streakWeeks > 0) {
            val streakLabel = "🔥 $streakWeeks sem. de régularité"
            val streakTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = StoryCanvasColors.WARNING_TEXT
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val streakW = streakTextPaint.measureText(streakLabel) + 52f
            val streakLeft = (StoryCanvasColors.WIDTH - streakW) / 2f
            val streakRect = RectF(
                streakLeft,
                StoryCanvasColors.HEIGHT - 186f,
                streakLeft + streakW,
                StoryCanvasColors.HEIGHT - 122f
            )
            val streakBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = StoryCanvasColors.WARNING_BG
                style = Paint.Style.FILL
            }
            val streakBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = StoryCanvasColors.WARNING
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(streakRect, 999f, 999f, streakBg)
            canvas.drawRoundRect(streakRect, 999f, 999f, streakBorder)
            canvas.drawText(streakLabel, streakLeft + 26f, StoryCanvasColors.HEIGHT - 144f, streakTextPaint)
        }

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = StoryCanvasColors.TEXT_MUTED
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerText = "PPLU Native • 100% Hors-ligne"
        val footerW = footerPaint.measureText(footerText)
        canvas.drawText(
            footerText,
            (StoryCanvasColors.WIDTH - footerW) / 2f,
            StoryCanvasColors.HEIGHT - 66f,
            footerPaint
        )
    }
}
