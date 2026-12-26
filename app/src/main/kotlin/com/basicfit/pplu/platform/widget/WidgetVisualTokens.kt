package com.basicfit.pplu.platform.widget

import androidx.compose.ui.graphics.Color
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import java.util.Locale
import kotlin.math.roundToInt

internal data class WidgetVisualTokens(
    val flameRes: Int,
    val streakAccent: Color,
    val statusColor: Color,
    val statusShort: String,
    val statusLong: String,
    val ctaBg: Int,
    val ctaTextColor: Color,
    val ctaCompact: String,
    val ctaStandard: String
)

private data class StreakPalette(
    val flameRes: Int,
    val streakAccent: Color,
    val statusColor: Color
)

internal fun resolveVisualTokens(summary: WidgetDashboardSummary): WidgetVisualTokens {
    val palette = resolveStreakPalette(summary.streakStatus)
    val (statusShort, statusLong) = resolveStatusLabels(summary)
    val ctaBg = if (summary.isSessionInProgress) R.drawable.widget_cta_active else R.drawable.widget_cta_primary
    val ctaTextColor = if (summary.isSessionInProgress) Color(0xFF6EE7B7) else Color.White
    val compactNextLabel = PpluProgram.workoutAt(summary.nextWorkoutIdx)
        ?.displayWidgetLabel()
        ?: summary.nextWorkoutShortTab
    val ctaCompact = if (summary.isSessionInProgress) {
        "$compactNextLabel ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    } else {
        "$compactNextLabel →"
    }
    val ctaStandard = if (summary.isSessionInProgress) {
        "Reprendre ${summary.nextWorkoutShortTab} • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    } else {
        "Prochaine : ${summary.nextWorkoutShortTab} →"
    }
    return WidgetVisualTokens(
        flameRes = palette.flameRes,
        streakAccent = palette.streakAccent,
        statusColor = palette.statusColor,
        statusShort = statusShort,
        statusLong = statusLong,
        ctaBg = ctaBg,
        ctaTextColor = ctaTextColor,
        ctaCompact = ctaCompact,
        ctaStandard = ctaStandard
    )
}

private fun resolveStreakPalette(status: StreakStatus): StreakPalette = when (status) {
    StreakStatus.SECURED_THIS_WEEK -> StreakPalette(
        flameRes = R.drawable.ic_widget_flame_active,
        streakAccent = Color(0xFFFFB703),
        statusColor = Color(0xFF6EE7B7)
    )
    StreakStatus.AT_RISK -> StreakPalette(
        flameRes = R.drawable.ic_widget_flame_risk,
        streakAccent = Color(0xFFFCD34D),
        statusColor = Color(0xFFFBBF24)
    )
    StreakStatus.INACTIVE -> StreakPalette(
        flameRes = R.drawable.ic_widget_flame_off,
        streakAccent = Color(0xFF94A3B8),
        statusColor = Color(0xFF94A3B8)
    )
}

private fun resolveStatusLabels(summary: WidgetDashboardSummary): Pair<String, String> = when {
    summary.isSessionInProgress -> "Séance active" to
        "${summary.nextWorkoutShortTab} en cours • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    summary.streakStatus == StreakStatus.SECURED_THIS_WEEK ->
        "Série en feu !" to "Série sécurisée cette semaine"
    summary.streakStatus == StreakStatus.AT_RISK ->
        "Flamme en jeu !" to "1 séance pour garder ta flamme"
    else ->
        "Lance ta série !" to "Démarre ta 1re séance"
}

internal fun formatWidgetTonnage(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}
