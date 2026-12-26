package com.basicfit.pplu.platform.widget

import androidx.compose.ui.graphics.Color
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors

internal enum class WidgetSizeBucket {
    EXPRESS,
    SQUARE,
    STANDARD,
    LARGE
}

internal enum class WidgetPillStatus {
    DONE,
    NEXT,
    IDLE
}

internal data class WidgetWorkoutPillUiModel(
    val globalIdx: Int,
    val compactCode: String,
    val standardText: String,
    val status: WidgetPillStatus,
    val bgRes: Int,
    val textColor: Color,
    val compactFontSp: Float,
    val standardFontSp: Float
)

internal data class WidgetWeekdayUiModel(
    val label: String,
    val dayIso: Int,
    val trained: Boolean,
    val isToday: Boolean,
    val circleBgRes: Int,
    val labelColor: Color,
    val checkMark: String
)

internal data class WidgetTextsUiModel(
    val programBadge: String,
    val streakCompact: String,
    val streakStandard: String,
    val streakLarge: String,
    val weeklyRatio: String,
    val weeklyRatioCompact: String,
    val tonnage7d: String,
    val largeCtaEyebrow: String,
    val largeCtaDetail: String
)

private val WEEKDAY_LABELS = listOf("L", "M", "M", "J", "V", "S", "D")

internal fun resolveWidgetSizeBucket(widthDp: Float, heightDp: Float): WidgetSizeBucket = when {
    heightDp < 105f -> WidgetSizeBucket.EXPRESS
    widthDp < 205f -> WidgetSizeBucket.SQUARE
    heightDp < 195f -> WidgetSizeBucket.STANDARD
    else -> WidgetSizeBucket.LARGE
}

internal fun buildWidgetWorkoutPills(summary: WidgetDashboardSummary): List<WidgetWorkoutPillUiModel> {
    val activeProgram = TrainingProgram.fromId(summary.activeProgramId)
    val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
    val standardFontSp = if (programIndices.size >= 5) 9f else 10f

    return programIndices.mapNotNull { globalIdx ->
        val workout = PpluProgram.workoutAt(globalIdx) ?: return@mapNotNull null
        val isDone = globalIdx in summary.completedWorkoutIndicesThisWeek
        val isNext = globalIdx == summary.nextWorkoutIdx
        val status = when {
            isDone -> WidgetPillStatus.DONE
            isNext -> WidgetPillStatus.NEXT
            else -> WidgetPillStatus.IDLE
        }
        val bgRes = when (status) {
            WidgetPillStatus.DONE -> R.drawable.widget_pill_done
            WidgetPillStatus.NEXT -> R.drawable.widget_pill_next
            WidgetPillStatus.IDLE -> R.drawable.widget_pill_idle
        }
        val textColor = when (status) {
            WidgetPillStatus.DONE -> ObsidianColors.SuccessLight
            WidgetPillStatus.NEXT -> ObsidianColors.PrimaryLight
            WidgetPillStatus.IDLE -> ObsidianColors.TextMuted
        }
        val code = workout.compactCode.ifBlank { workout.shortTab.take(2) }
        val pillLabel = workout.displayWidgetLabel()
        WidgetWorkoutPillUiModel(
            globalIdx = globalIdx,
            compactCode = code,
            standardText = if (isDone) "✓ $pillLabel" else pillLabel,
            status = status,
            bgRes = bgRes,
            textColor = textColor,
            compactFontSp = if (code.length > 1) 9f else 10f,
            standardFontSp = standardFontSp
        )
    }
}

internal fun buildWidgetWeekdays(summary: WidgetDashboardSummary): List<WidgetWeekdayUiModel> =
    WEEKDAY_LABELS.mapIndexed { idx, label ->
        val dayIso = idx + 1
        val trained = dayIso in summary.trainedWeekdaysThisWeek
        val isToday = dayIso == summary.todayDayOfWeekIso
        val circleBgRes = when {
            trained -> R.drawable.widget_day_done
            isToday -> R.drawable.widget_day_today
            else -> R.drawable.widget_day_idle
        }
        WidgetWeekdayUiModel(
            label = label,
            dayIso = dayIso,
            trained = trained,
            isToday = isToday,
            circleBgRes = circleBgRes,
            labelColor = if (isToday) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
            checkMark = if (trained) "✓" else ""
        )
    }

internal fun buildWidgetTexts(summary: WidgetDashboardSummary): WidgetTextsUiModel {
    val activeProgram = TrainingProgram.fromId(summary.activeProgramId)
    val safeTarget = summary.weeklySessionsTarget.coerceAtLeast(1)
    val weeklyRatio = "${summary.sessionsThisWeek}/$safeTarget"
    val streakStandard = if (summary.streakWeeks > 1) {
        "${summary.streakWeeks} semaines"
    } else {
        "${summary.streakWeeks} semaine"
    }
    val largeCtaDetail = when {
        summary.isSessionInProgress ->
            "${summary.nextWorkoutShortTab} • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets} séries"
        summary.nextWorkoutSubTab.isNotBlank() ->
            "${summary.nextWorkoutShortTab} • ${summary.nextWorkoutSubTab}"
        else -> summary.nextWorkoutShortTab
    }
    return WidgetTextsUiModel(
        programBadge = activeProgram.shortBadge,
        streakCompact = "${summary.streakWeeks} sem.",
        streakStandard = streakStandard,
        streakLarge = "${summary.streakWeeks} sem. de série",
        weeklyRatio = weeklyRatio,
        weeklyRatioCompact = "$weeklyRatio sem.",
        tonnage7d = MetricFormatters.formatTonnage(summary.volume7DaysKg),
        largeCtaEyebrow = if (summary.isSessionInProgress) "Séance en cours" else "Prochaine séance",
        largeCtaDetail = largeCtaDetail
    )
}
