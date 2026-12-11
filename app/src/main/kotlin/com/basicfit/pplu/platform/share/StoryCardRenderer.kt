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
import androidx.annotation.ColorInt
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Génère des fiches Story HD 9:16 (1080×1920) natives via Android Canvas
 * dans l'esthétique moderne Obsidian Kinetic et les partage via FileProvider.
 */
object StoryCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    @ColorInt
    private const val COLOR_BG = 0xFF090B10.toInt()
    @ColorInt
    private const val COLOR_GLOW_PRIMARY_SOFT = 0x2A7C6CF6
    @ColorInt
    private const val COLOR_GLOW_PRIMARY = 0x2E7C6CF6
    @ColorInt
    private const val COLOR_GLOW_EMERALD = 0x2422C58B
    @ColorInt
    private const val COLOR_PRIMARY = 0xFF7C6CF6.toInt()
    @ColorInt
    private const val COLOR_EMERALD = 0xFF22C58B.toInt()
    @ColorInt
    private const val COLOR_TEXT_PRIMARY = 0xFFF1F5F9.toInt()
    @ColorInt
    private const val COLOR_TEXT_SECONDARY = 0xFF94A3B8.toInt()
    @ColorInt
    private const val COLOR_CARD_BG = 0xFF121620.toInt()
    @ColorInt
    private const val COLOR_CARD_BORDER = 0xFF263044.toInt()
    @ColorInt
    private const val COLOR_PRIMARY_LIGHT = 0xFFB5ADFF.toInt()
    @ColorInt
    private const val COLOR_INFO_LIGHT = 0xFF38BDF8.toInt()
    @ColorInt
    private const val COLOR_WARNING = 0xFFF59E0B.toInt()
    @ColorInt
    private const val COLOR_TEXT_MUTED = 0xFF64748B.toInt()
    @ColorInt
    private const val COLOR_TEXT_BODY = 0xFFCBD5E1.toInt()
    @ColorInt
    private const val COLOR_WARNING_BG = 0xFF2D2312.toInt()
    @ColorInt
    private const val COLOR_WARNING_TEXT = 0xFFFCD34D.toInt()
    @ColorInt
    private const val COLOR_PRIMARY_CONTAINER = 0xFF242048.toInt()
    @ColorInt
    private const val COLOR_TEXT_CHIP = 0xFFE2E8F0.toInt()
    @ColorInt
    private const val COLOR_SURFACE_ALT = 0xFF1A202E.toInt()
    @ColorInt
    private const val COLOR_EMERALD_LIGHT = 0xFF6EE7B7.toInt()
    @ColorInt
    private const val COLOR_EMERALD_BG = 0xFF102B24.toInt()
    @ColorInt
    private const val COLOR_BAR_TRACK = 0xFF232B3D.toInt()

    private data class RecapKpiCardSpec(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val label: String,
        val value: String,
        @ColorInt val accentColor: Int
    )

    fun renderWorkoutBitmap(snapshot: BackupSnapshot, workoutIdx: Int): Bitmap {
        val safeIdx = workoutIdx.coerceIn(PpluProgram.workouts.indices)
        val workout = PpluProgram.workouts[safeIdx]
        val order = snapshot.exerciseOrder[safeIdx.toString()] ?: PpluProgram.defaultOrder(safeIdx)

        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)

        // Fond Obsidian profond + halo Indigo subtil en haut
        val bgPaint = Paint().apply {
            color = COLOR_BG
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        val glowPaint = Paint().apply {
            shader = RadialGradient(
                WIDTH * 0.85f,
                140f,
                680f,
                COLOR_GLOW_PRIMARY_SOFT,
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
                COLOR_PRIMARY,
                COLOR_EMERALD,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 10f, topBarPaint)

        // En-tête séance
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(workout.title, 44f, 68f, titlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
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
            color = COLOR_CARD_BG
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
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
                color = COLOR_TEXT_PRIMARY
                textSize = titleSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_PRIMARY_LIGHT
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
                color = COLOR_PRIMARY_LIGHT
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
                color = COLOR_INFO_LIGHT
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
                perfColor = COLOR_EMERALD
            } else if (lastPerf.isNotEmpty()) {
                val ratioNote = if (isPulley && curRatio != lastRatio) " • ${lastRatio}:1→${curRatio}:1" else ""
                perfLine = "Dernière (${rec.lastDate ?: "Archivée"}$ratioNote) : $lastPerf"
                perfColor = COLOR_WARNING
            } else {
                perfLine = "Perf : Aucune série enregistrée"
                perfColor = COLOR_TEXT_MUTED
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
                color = COLOR_TEXT_BODY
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

    fun renderPostSessionRecapBitmap(log: WorkoutSessionLog, streakWeeks: Int = 0): Bitmap {
        val safeIdx = log.workoutIdx.coerceIn(PpluProgram.workouts.indices)
        val workout = PpluProgram.workouts[safeIdx]

        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)

        // Fond Obsidian profond + halos Indigo & Emerald
        val bgPaint = Paint().apply {
            color = COLOR_BG
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        val topGlowPaint = Paint().apply {
            shader = RadialGradient(
                WIDTH * 0.88f,
                160f,
                740f,
                COLOR_GLOW_PRIMARY,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 1000f, topGlowPaint)

        val bottomGlowPaint = Paint().apply {
            shader = RadialGradient(
                WIDTH * 0.14f,
                HEIGHT - 220f,
                680f,
                COLOR_GLOW_EMERALD,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, HEIGHT - 960f, WIDTH.toFloat(), HEIGHT.toFloat(), bottomGlowPaint)

        // Barre supérieure Indigo -> Emerald
        val topBarPaint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                WIDTH.toFloat(),
                0f,
                COLOR_PRIMARY,
                COLOR_EMERALD,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 12f, topBarPaint)

        // Eyebrow + badges
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 24f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PPLU • BASIC-FIT", 64f, 118f, eyebrowPaint)

        var rightBadgeX = WIDTH - 64f
        if (log.isDeload) {
            rightBadgeX = drawPillBadge(
                canvas = canvas,
                label = "DELOAD",
                rightX = rightBadgeX,
                centerY = 108f,
                bgColor = COLOR_WARNING_BG,
                borderColor = COLOR_WARNING,
                textColor = COLOR_WARNING_TEXT
            ) - 14f
        }
        drawPillBadge(
            canvas = canvas,
            label = "RECAP SÉANCE",
            rightX = rightBadgeX,
            centerY = 108f,
            bgColor = COLOR_PRIMARY_CONTAINER,
            borderColor = COLOR_PRIMARY,
            textColor = COLOR_PRIMARY_LIGHT
        )

        // Grand titre séance
        val heroTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 96f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(workout.shortTab, 64f, 240f, heroTitlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 26f
        }
        drawEllipsizedText(canvas, workout.subtitle, 64f, 294f, WIDTH - 128f, subtitlePaint)

        // Chip date
        val dateText = log.dateLabel.ifBlank { "Séance archivée" }
        val dateTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_CHIP
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePadX = 24f
        val dateChipW = dateTextPaint.measureText(dateText) + datePadX * 2f
        val dateChipRect = RectF(64f, 336f, 64f + dateChipW, 396f)
        val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SURFACE_ALT
            style = Paint.Style.FILL
        }
        val chipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(dateChipRect, 999f, 999f, chipBgPaint)
        canvas.drawRoundRect(dateChipRect, 999f, 999f, chipBorderPaint)
        canvas.drawText(dateText, 64f + datePadX, 375f, dateTextPaint)

        // Grille 2x2 KPI
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BG
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        val gridTop = 448f
        val gridGap = 24f
        val cardW = (WIDTH - 128f - gridGap) / 2f
        val cardH = 224f

        val durationValue = log.durationMin?.takeIf { it > 0 }?.let { "$it min" } ?: "—"
        val tonnageValue = formatTonnage(log.totalVolumeKg)
        val setsValue = "${log.completedSets} / ${log.totalSets}"
        val prValue = "${log.prCount}"

        drawRecapKpiCard(
            canvas = canvas,
            spec = RecapKpiCardSpec(
                left = 64f,
                top = gridTop,
                width = cardW,
                height = cardH,
                label = "DURÉE",
                value = durationValue,
                accentColor = COLOR_INFO_LIGHT
            ),
            cardFillPaint = cardFillPaint,
            cardBorderPaint = cardBorderPaint
        )
        drawRecapKpiCard(
            canvas = canvas,
            spec = RecapKpiCardSpec(
                left = 64f + cardW + gridGap,
                top = gridTop,
                width = cardW,
                height = cardH,
                label = "TONNAGE",
                value = tonnageValue,
                accentColor = COLOR_WARNING
            ),
            cardFillPaint = cardFillPaint,
            cardBorderPaint = cardBorderPaint
        )
        drawRecapKpiCard(
            canvas = canvas,
            spec = RecapKpiCardSpec(
                left = 64f,
                top = gridTop + cardH + gridGap,
                width = cardW,
                height = cardH,
                label = "SÉRIES",
                value = setsValue,
                accentColor = COLOR_PRIMARY
            ),
            cardFillPaint = cardFillPaint,
            cardBorderPaint = cardBorderPaint
        )
        drawRecapKpiCard(
            canvas = canvas,
            spec = RecapKpiCardSpec(
                left = 64f + cardW + gridGap,
                top = gridTop + cardH + gridGap,
                width = cardW,
                height = cardH,
                label = "PR DU JOUR",
                value = prValue,
                accentColor = if (log.prCount > 0) COLOR_EMERALD else COLOR_TEXT_SECONDARY
            ),
            cardFillPaint = cardFillPaint,
            cardBorderPaint = cardBorderPaint
        )

        // Carte Highlights / PR du jour
        val highlightTop = gridTop + (cardH * 2f) + gridGap + 34f
        val highlightBottom = HEIGHT - 230f
        val highlightRect = RectF(64f, highlightTop, WIDTH - 64f, highlightBottom)
        canvas.drawRoundRect(highlightRect, 28f, 28f, cardFillPaint)
        canvas.drawRoundRect(highlightRect, 28f, 28f, cardBorderPaint)

        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (log.prCount > 0) COLOR_EMERALD_LIGHT else COLOR_PRIMARY_LIGHT
            textSize = 24f
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitle = if (log.prCount > 0) "RECORDS PERSONNELS (PR)" else "BILAN DE SÉANCE"
        canvas.drawText(sectionTitle, 102f, highlightTop + 56f, sectionHeaderPaint)

        val dividerPaint = Paint().apply {
            color = COLOR_CARD_BORDER
            strokeWidth = 2f
        }
        canvas.drawLine(102f, highlightTop + 82f, WIDTH - 102f, highlightTop + 82f, dividerPaint)

        when {
            log.prHighlights.isNotEmpty() -> {
                val maxVisible = 5
                val visible = log.prHighlights.take(maxVisible)
                val rowStartY = highlightTop + 144f
                val rowStep = 104f
                val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_PRIMARY
                    textSize = 28f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val perfPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_EMERALD_LIGHT
                    textSize = 25f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val rowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_SURFACE_ALT
                    style = Paint.Style.FILL
                }
                val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_EMERALD_BG
                    style = Paint.Style.FILL
                }
                val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_EMERALD
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }

                visible.forEachIndexed { idx, pr ->
                    val cy = rowStartY + idx * rowStep
                    val rowRect = RectF(98f, cy - 44f, WIDTH - 98f, cy + 40f)
                    canvas.drawRoundRect(rowRect, 18f, 18f, rowBgPaint)

                    val badgeText = pr.bestSetLabel
                    val badgeW = perfPaint.measureText(badgeText) + 36f
                    val badgeRect = RectF(WIDTH - 116f - badgeW, cy - 28f, WIDTH - 116f, cy + 24f)
                    canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBgPaint)
                    canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBorderPaint)
                    canvas.drawText(badgeText, badgeRect.left + 18f, cy + 7f, perfPaint)

                    val maxNameW = (badgeRect.left - 24f) - 124f
                    drawEllipsizedText(canvas, pr.exerciseName, 124f, cy + 8f, maxNameW, namePaint)
                }

                if (log.prHighlights.size > maxVisible) {
                    val morePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_TEXT_SECONDARY
                        textSize = 24f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val remaining = log.prHighlights.size - maxVisible
                    canvas.drawText(
                        "+$remaining autre(s) record(s) battu(s)",
                        102f,
                        highlightBottom - 36f,
                        morePaint
                    )
                }
            }
            log.prCount > 0 -> {
                val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_PRIMARY
                    textSize = 36f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(
                    "${log.prCount} record(s) personnel(s) battu(s)",
                    102f,
                    highlightTop + 172f,
                    msgPaint
                )
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_SECONDARY
                    textSize = 26f
                }
                canvas.drawText(
                    "${log.exercisesCount} exercice(s) validé(s) sur cette séance",
                    102f,
                    highlightTop + 224f,
                    subPaint
                )
            }
            else -> {
                val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_PRIMARY
                    textSize = 36f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(
                    "${log.exercisesCount} exercice(s) validé(s)",
                    102f,
                    highlightTop + 166f,
                    msgPaint
                )
                val ratio = if (log.totalSets > 0) {
                    (log.completedSets.toFloat() / log.totalSets.toFloat()).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val pct = (ratio * 100f).roundToInt()
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_SECONDARY
                    textSize = 26f
                }
                canvas.drawText(
                    "Complétion : $pct % (${log.completedSets}/${log.totalSets} séries)",
                    102f,
                    highlightTop + 216f,
                    subPaint
                )
                val barBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BAR_TRACK
                    style = Paint.Style.FILL
                }
                val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        102f, 0f, WIDTH - 102f, 0f,
                        COLOR_PRIMARY,
                        COLOR_EMERALD,
                        Shader.TileMode.CLAMP
                    )
                }
                val barRect = RectF(102f, highlightTop + 258f, WIDTH - 102f, highlightTop + 286f)
                canvas.drawRoundRect(barRect, 14f, 14f, barBg)
                val fillW = (barRect.width() * ratio).coerceAtLeast(28f)
                val fillRect = RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom)
                canvas.drawRoundRect(fillRect, 14f, 14f, barFill)
            }
        }

        // Footer streak + signature
        if (streakWeeks > 0) {
            val streakLabel = "🔥 $streakWeeks sem. de régularité"
            val streakTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WARNING_TEXT
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val streakW = streakTextPaint.measureText(streakLabel) + 52f
            val streakLeft = (WIDTH - streakW) / 2f
            val streakRect = RectF(streakLeft, HEIGHT - 186f, streakLeft + streakW, HEIGHT - 122f)
            val streakBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WARNING_BG
                style = Paint.Style.FILL
            }
            val streakBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WARNING
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(streakRect, 999f, 999f, streakBg)
            canvas.drawRoundRect(streakRect, 999f, 999f, streakBorder)
            canvas.drawText(streakLabel, streakLeft + 26f, HEIGHT - 144f, streakTextPaint)
        }

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerText = "PPLU Native • 100% Hors-ligne"
        val footerW = footerPaint.measureText(footerText)
        canvas.drawText(footerText, (WIDTH - footerW) / 2f, HEIGHT - 66f, footerPaint)

        return bitmap
    }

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

    fun buildPostSessionRecapShareIntent(
        context: Context,
        log: WorkoutSessionLog,
        streakWeeks: Int = 0
    ): Intent {
        val safeIdx = log.workoutIdx.coerceIn(PpluProgram.workouts.indices)
        val workout = PpluProgram.workouts[safeIdx]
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
        val stripeRect = RectF(spec.left + 28f, spec.top + 28f, spec.left + 76f, spec.top + 36f)
        canvas.drawRoundRect(stripeRect, 4f, 4f, stripePaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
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

    private fun drawPillBadge(
        canvas: Canvas,
        label: String,
        rightX: Float,
        centerY: Float,
        bgColor: Int,
        borderColor: Int,
        textColor: Int
    ): Float {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 20f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val padX = 20f
        val width = textPaint.measureText(label) + padX * 2f
        val leftX = rightX - width
        val rect = RectF(leftX, centerY - 22f, rightX, centerY + 22f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, 999f, 999f, bgPaint)
        canvas.drawRoundRect(rect, 999f, 999f, borderPaint)
        canvas.drawText(label, leftX + padX, centerY + 7f, textPaint)
        return leftX
    }

    private fun formatTonnage(volumeKg: Double): String {
        if (volumeKg <= 0.0) return "0 kg"
        return if (volumeKg >= 1000.0) {
            String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
        } else {
            "${volumeKg.roundToInt()} kg"
        }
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
