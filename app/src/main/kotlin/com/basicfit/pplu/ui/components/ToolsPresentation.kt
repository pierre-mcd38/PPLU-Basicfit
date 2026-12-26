package com.basicfit.pplu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.PlateColors
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class SparklineMetric {
    MAX_WEIGHT,
    ESTIMATED_1RM
}

internal data class HistoryPrBannerUiModel(
    val visible: Boolean,
    val recordLabel: String,
    val secondaryLabel: String,
    val showSparkline: Boolean,
    val showMetricToggle: Boolean
)

internal data class HistoryEntryPresentation(
    val originShortTab: String?,
    val pulleyRatioLabel: String?,
    val setsSummary: String
)

internal data class PlateVisualStyle(
    val color: Color,
    val textColor: Color,
    val width: Dp,
    val height: Dp,
    val fontSizeSp: Float
)

internal fun buildHistoryPrBannerUiModel(
    prSummary: PrSummary,
    pointsCount: Int
): HistoryPrBannerUiModel {
    val visible = prSummary.bestWeightKg > 0.0 || (prSummary.isBodyweightMode && prSummary.bestReps > 0)
    val recordLabel = if (prSummary.isBodyweightMode) {
        "Record max : PDC × ${prSummary.bestReps} reps"
    } else {
        "Record max : ${PulleyCalculator.formatWeight(prSummary.bestWeightKg)} kg"
    }
    val secondaryLabel = if (prSummary.isBodyweightMode) {
        "Poids de corps"
    } else {
        "1RM est. ~${prSummary.bestEstimated1Rm.roundToInt()} kg"
    }
    val showSparkline = visible && pointsCount >= 2
    return HistoryPrBannerUiModel(
        visible = visible,
        recordLabel = recordLabel,
        secondaryLabel = secondaryLabel,
        showSparkline = showSparkline,
        showMetricToggle = showSparkline && !prSummary.isBodyweightMode
    )
}

internal fun extractSparklineValues(
    points: List<HistoryPoint>,
    isBodyweightMode: Boolean,
    metric: SparklineMetric
): List<Double> = points.map { point ->
    when {
        isBodyweightMode -> point.maxReps.toDouble()
        metric == SparklineMetric.ESTIMATED_1RM -> point.bestEstimated1Rm
        else -> point.maxKgNormalized
    }
}

internal fun formatSparklinePointLabel(
    point: HistoryPoint,
    isBodyweightMode: Boolean,
    metric: SparklineMetric
): String = when {
    isBodyweightMode -> "${point.dateLabel} • ${point.maxReps} reps"
    metric == SparklineMetric.ESTIMATED_1RM -> "${point.dateLabel} • ~${point.bestEstimated1Rm.roundToInt()} kg 1RM"
    else -> "${point.dateLabel} • ${PulleyCalculator.formatWeight(point.maxKgNormalized)} kg"
}

internal fun formatHistoryDeleteMessage(dateLabel: String?): String =
    if (dateLabel != null) {
        "Supprimer définitivement la séance archivée du $dateLabel ?"
    } else {
        "Supprimer définitivement cette séance archivée ?"
    }

internal fun buildHistoryEntryPresentation(
    entry: HistoryEntry,
    isPulley: Boolean
): HistoryEntryPresentation {
    val originShortTab = entry.workoutIdx?.let { PpluProgram.workoutAt(it)?.shortTab }
    val pulleyRatioLabel = if (isPulley) "${PulleyCalculator.normalizeRatio(entry.pulleyRatio)}:1" else null
    val setsSummary = PulleyCalculator.formatSetsSummary(entry.sets)
    return HistoryEntryPresentation(
        originShortTab = originShortTab,
        pulleyRatioLabel = pulleyRatioLabel,
        setsSummary = setsSummary
    )
}

internal fun resolvePlateVisualStyle(plateKg: Double): PlateVisualStyle = when {
    plateKg >= 24.5 -> PlateVisualStyle(PlateColors.Plate25, PlateColors.OnDarkPlate, 28.dp, 62.dp, 10f)
    plateKg >= 19.5 -> PlateVisualStyle(PlateColors.Plate20, PlateColors.OnDarkPlate, 26.dp, 58.dp, 10f)
    plateKg >= 14.5 -> PlateVisualStyle(PlateColors.Plate15, PlateColors.OnLightPlate, 24.dp, 52.dp, 10f)
    plateKg >= 9.5 -> PlateVisualStyle(PlateColors.Plate10, PlateColors.OnDarkPlate, 22.dp, 46.dp, 10f)
    plateKg >= 4.5 -> PlateVisualStyle(PlateColors.Plate5, PlateColors.OnLightPlate, 20.dp, 38.dp, 8.5f)
    plateKg >= 2.0 -> PlateVisualStyle(PlateColors.Plate2_5, PlateColors.OnDarkPlate, 22.dp, 32.dp, 8.5f)
    else -> PlateVisualStyle(PlateColors.Plate1_25, PlateColors.OnLightPlate, 24.dp, 26.dp, 8.5f)
}

internal fun stepPlateTargetWeight(currentText: String, deltaKg: Double): String {
    val base = MetricFormatters.parseDecimalInput(currentText) ?: 0.0
    val next = (base + deltaKg).coerceAtLeast(0.0)
    return PlateCalculator.formatPreciseWeight(next)
}

internal fun clampPlateBarWeight(nextKg: Double): Double = nextKg.coerceIn(0.0, 100.0)

internal fun isBarPresetSelected(barWeightKg: Double, presetKg: Double): Boolean =
    abs(barWeightKg - presetKg) < 0.05

internal fun formatPlateRemainderWarning(remainderTotalKg: Double): String? =
    if (remainderTotalKg >= 0.01) {
        "Charge exacte non atteignable • manque ${PlateCalculator.formatPreciseWeight(remainderTotalKg)} kg au total (plus petit disque : 1,25 kg/côté)"
    } else {
        null
    }
