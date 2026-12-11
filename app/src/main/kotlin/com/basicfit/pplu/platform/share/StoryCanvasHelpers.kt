package com.basicfit.pplu.platform.share

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.annotation.ColorInt
import java.util.Locale
import kotlin.math.roundToInt

internal object StoryCanvasColors {
    const val WIDTH = 1080
    const val HEIGHT = 1920

    @ColorInt const val BG = 0xFF090B10.toInt()
    @ColorInt const val GLOW_PRIMARY_SOFT = 0x2A7C6CF6
    @ColorInt const val GLOW_PRIMARY = 0x2E7C6CF6
    @ColorInt const val GLOW_EMERALD = 0x2422C58B
    @ColorInt const val PRIMARY = 0xFF7C6CF6.toInt()
    @ColorInt const val EMERALD = 0xFF22C58B.toInt()
    @ColorInt const val TEXT_PRIMARY = 0xFFF1F5F9.toInt()
    @ColorInt const val TEXT_SECONDARY = 0xFF94A3B8.toInt()
    @ColorInt const val CARD_BG = 0xFF121620.toInt()
    @ColorInt const val CARD_BORDER = 0xFF263044.toInt()
    @ColorInt const val PRIMARY_LIGHT = 0xFFB5ADFF.toInt()
    @ColorInt const val INFO_LIGHT = 0xFF38BDF8.toInt()
    @ColorInt const val WARNING = 0xFFF59E0B.toInt()
    @ColorInt const val TEXT_MUTED = 0xFF64748B.toInt()
    @ColorInt const val TEXT_BODY = 0xFFCBD5E1.toInt()
    @ColorInt const val WARNING_BG = 0xFF2D2312.toInt()
    @ColorInt const val WARNING_TEXT = 0xFFFCD34D.toInt()
    @ColorInt const val PRIMARY_CONTAINER = 0xFF242048.toInt()
    @ColorInt const val TEXT_CHIP = 0xFFE2E8F0.toInt()
    @ColorInt const val SURFACE_ALT = 0xFF1A202E.toInt()
    @ColorInt const val EMERALD_LIGHT = 0xFF6EE7B7.toInt()
    @ColorInt const val EMERALD_BG = 0xFF102B24.toInt()
    @ColorInt const val BAR_TRACK = 0xFF232B3D.toInt()
}

internal fun drawStoryBackdrop(
    canvas: Canvas,
    topGlowColor: Int,
    topGlowCenterX: Float,
    topGlowCenterY: Float,
    topGlowRadius: Float,
    topGlowBottom: Float,
    bottomGlowColor: Int? = null
) {
    val bgPaint = Paint().apply {
        color = StoryCanvasColors.BG
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, StoryCanvasColors.WIDTH.toFloat(), StoryCanvasColors.HEIGHT.toFloat(), bgPaint)

    val topGlowPaint = Paint().apply {
        shader = RadialGradient(
            topGlowCenterX,
            topGlowCenterY,
            topGlowRadius,
            topGlowColor,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, StoryCanvasColors.WIDTH.toFloat(), topGlowBottom, topGlowPaint)

    if (bottomGlowColor != null) {
        val bottomGlowPaint = Paint().apply {
            shader = RadialGradient(
                StoryCanvasColors.WIDTH * 0.14f,
                StoryCanvasColors.HEIGHT - 220f,
                680f,
                bottomGlowColor,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(
            0f,
            StoryCanvasColors.HEIGHT - 960f,
            StoryCanvasColors.WIDTH.toFloat(),
            StoryCanvasColors.HEIGHT.toFloat(),
            bottomGlowPaint
        )
    }
}

internal fun drawTopAccentBar(canvas: Canvas, height: Float) {
    val topBarPaint = Paint().apply {
        shader = LinearGradient(
            0f,
            0f,
            StoryCanvasColors.WIDTH.toFloat(),
            0f,
            StoryCanvasColors.PRIMARY,
            StoryCanvasColors.EMERALD,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, StoryCanvasColors.WIDTH.toFloat(), height, topBarPaint)
}

internal fun drawPillBadge(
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

internal fun drawEllipsizedText(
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

internal data class WrappedTextBox(
    val startX: Float,
    val startY: Float,
    val maxWidth: Float,
    val maxBottomY: Float,
    val lineHeight: Float
)

internal fun drawWrappedText(
    canvas: Canvas,
    text: String,
    box: WrappedTextBox,
    paint: TextPaint
) {
    var curY = box.startY
    var line = ""
    for (word in text.split(" ")) {
        val candidate = if (line.isEmpty()) word else "$line $word"
        if (paint.measureText(candidate) > box.maxWidth) {
            if (curY <= box.maxBottomY - 2f) {
                canvas.drawText(line, box.startX, curY, paint)
            }
            line = word
            curY += box.lineHeight
        } else {
            line = candidate
        }
    }
    if (line.isNotEmpty() && curY <= box.maxBottomY) {
        canvas.drawText(line, box.startX, curY, paint)
    }
}

internal fun formatStoryTonnage(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}
