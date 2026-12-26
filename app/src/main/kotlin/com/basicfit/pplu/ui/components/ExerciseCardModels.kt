package com.basicfit.pplu.ui.components

import androidx.compose.runtime.Immutable
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.StagnationStatus

@Immutable
data class ExerciseCardPosition(
    val workoutIdx: Int,
    val origIdx: Int,
    val posIdx: Int,
    val isOrderLocked: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean
)

@Immutable
data class ExerciseCardState(
    val position: ExerciseCardPosition,
    val exercise: ExerciseDefinition,
    val selectedVariantIdx: Int,
    val record: ExerciseRecord,
    val deloadConfig: DeloadConfig = DeloadConfig(),
    val variantHasHistory: List<Boolean> = emptyList()
)

@Immutable
data class ExerciseNavigationActions(
    val onSelectVariant: (Int) -> Unit,
    val onMoveOrder: (Int) -> Unit,
    val onStartRestTimer: (Int) -> Unit,
    val onOpenWarmup: () -> Unit,
    val onOpenPlateCalculator: () -> Unit,
    val onSetPulleyRatio: (Int) -> Unit
)

@Immutable
data class ExerciseCoachingActions(
    val onPrefillSets: () -> Unit,
    val onApplyProgressionTarget: () -> Unit,
    val onOpenHistory: () -> Unit,
    val onRequestClearSets: () -> Unit,
    val onEnableDeload: () -> Unit
)

@Immutable
data class ExerciseSetActions(
    val onUpdateSetMetric: (setIdx: Int, kg: String?, reps: String?) -> Unit,
    val onStepSetMetric: (setIdx: Int, kg: String?, reps: String?) -> Unit,
    val onToggleSetDone: (setIdx: Int) -> Unit,
    val onSelectFeeling: (EffortFeeling?) -> Unit,
    val onUpdateNote: (String) -> Unit
)

@Immutable
data class ExerciseCardActions(
    val navigation: ExerciseNavigationActions,
    val coaching: ExerciseCoachingActions,
    val sets: ExerciseSetActions
)

@Immutable
internal data class PulleyDisplayContext(
    val isPulley: Boolean,
    val curRatio: Int,
    val lastRatio: Int,
    val isConverted: Boolean
)

@Immutable
internal data class CoachingSignals(
    val hasCurData: Boolean,
    val deloadConfig: DeloadConfig,
    val stagnationStatus: StagnationStatus,
    val progAdvice: ProgressionAdvice?
)

@Immutable
internal data class ExerciseCoachingState(
    val normRecord: ExerciseRecord,
    val selectedVariantIdx: Int,
    val pulley: PulleyDisplayContext,
    val lastSummary: String,
    val convertedSummary: String,
    val signals: CoachingSignals
)

@Immutable
internal data class SetMetricField(
    val value: String,
    val placeholder: String
)

@Immutable
internal data class SetInputRowState(
    val identityKey: String,
    val setNumber: Int,
    val lastHint: String?,
    val kg: SetMetricField,
    val reps: SetMetricField,
    val isDone: Boolean,
    val progAdvice: ProgressionAdvice? = null,
    val prSummary: PrSummary = PrSummary(0.0, 0.0, false),
    val lastSetReps: Int? = null,
    val highlightNonce: Int = 0,
    val isActiveSet: Boolean = false
)

@Immutable
internal data class SetInputRowActions(
    val onKgChange: (String) -> Unit,
    val onRepsChange: (String) -> Unit,
    val onStepKg: (String) -> Unit,
    val onStepReps: (String) -> Unit,
    val onToggleDone: () -> Unit
)
