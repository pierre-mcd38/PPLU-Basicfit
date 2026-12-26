package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.WarmupPlan
import com.basicfit.pplu.domain.model.WarmupStep
import kotlin.math.floor
import kotlin.math.max

/**
 * Calculateur d'échauffement sans fatigue :
 * - Muscle froid (1er exo séance, 1er exo ischios en LEGS, 1er exo dos en UPPER) : 2 paliers (50% + 80%)
 * - Muscle déjà chaud : 1 micro-série optionnelle de calibrage (70%)
 */
object WarmupCalculator {

    fun roundGymWeight(value: Double, isDoublePulley: Boolean = false): Double {
        if (value.isNaN() || value <= 0.0) return 0.0
        if (value < 20.0) return max(1.0, floor(value + 0.5))
        val step = if (isDoublePulley) 5.0 else 2.5
        return floor((value / step) + 0.5) * step
    }

    fun formatGymWeight(value: Double, isDoublePulley: Boolean = false): String {
        val rounded = roundGymWeight(value, isDoublePulley)
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun isColdMuscle(workoutIdx: Int, exerciseOrigIdx: Int, positionIdx: Int): Boolean {
        return positionIdx == 0 ||
            ((workoutIdx == 2 || workoutIdx == 5 || workoutIdx == 7) && exerciseOrigIdx == 1) ||
            ((workoutIdx == 3 || workoutIdx == 4 || workoutIdx == 6) && (exerciseOrigIdx == 0 || exerciseOrigIdx == 1))
    }

    private data class WarmupReference(
        val refKg: Double,
        val isDoublePulley: Boolean,
        val isDeloadFromLast: Boolean
    )

    private fun resolveWarmupReference(
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        deloadConfig: DeloadConfig
    ): WarmupReference {
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
        val isDoublePulley = isPulley && curRatio == 2

        val curKgStr = record.currentSets.firstOrNull()?.kg?.replace(',', '.')?.trim().orEmpty()
        val rawLastKg = record.lastSets.firstOrNull()?.kg?.trim().orEmpty()
        val convertedLastKg = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(rawLastKg, lastRatio, curRatio)
        } else {
            rawLastKg
        }
        val curKg = curKgStr.toDoubleOrNull()?.takeIf { it > 0.0 }
        val lastKg = convertedLastKg.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val isDeloadFromLast = curKg == null &&
            lastKg != null &&
            deloadConfig.enabled &&
            deloadConfig.mode == DeloadMode.LOAD_MINUS_15
        val refKg = when {
            curKg != null -> curKg
            isDeloadFromLast -> roundGymWeight(lastKg!! * 0.85, isDoublePulley)
            lastKg != null -> lastKg
            else -> 0.0
        }
        return WarmupReference(refKg, isDoublePulley, isDeloadFromLast)
    }

    fun computeWarmupPlan(
        workoutIdx: Int,
        exerciseOrigIdx: Int,
        positionIdx: Int,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        deloadConfig: DeloadConfig = DeloadConfig()
    ): WarmupPlan {
        val (refKg, isDoublePulley, isDeloadFromLast) = resolveWarmupReference(variant, record, deloadConfig)
        val refKgDisplay = if (refKg > 0.0) PulleyCalculator.formatWeight(refKg) else ""

        if (isColdMuscle(workoutIdx, exerciseOrigIdx, positionIdx)) {
            val w50 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.5, isDoublePulley)} kg" else "50 % charge"
            val w80 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.8, isDoublePulley)} kg" else "80 % charge"
            val coldSubtitle = when {
                refKg > 0.0 && isDeloadFromLast -> "Calculé sur ta charge Deload (-15 %) de $refKgDisplay kg :"
                refKg > 0.0 -> "Calculé sur ta charge de travail de $refKgDisplay kg :"
                else -> "Saisis ta charge en S1 pour le calcul exact en kg :"
            }
            return WarmupPlan(
                isCold = true,
                title = "Protocole Chauffe à Froid (2 paliers • Zéro fatigue)",
                subtitle = coldSubtitle,
                steps = listOf(
                    WarmupStep(
                        badge = "Chauffe 1 (50%)",
                        load = "$w50 × 6-8 reps",
                        desc = "Synovie articulaire & vascularisation",
                        restLabel = "Repos 45s",
                        restSec = 45
                    ),
                    WarmupStep(
                        badge = "Chauffe 2 (80%)",
                        load = "$w80 × 2-3 reps MAX",
                        desc = "Réveil nerveux & tendineux (zéro acide lactique)",
                        restLabel = "Repos 1m30",
                        restSec = 90
                    )
                )
            )
        }

        val w70 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.7, isDoublePulley)} kg" else "70 % charge"
        return WarmupPlan(
            isCold = false,
            title = "Muscle déjà chaud (Calibrage optionnel)",
            subtitle = "Tes tendons et ton système nerveux sont déjà chauds. Ne te fatigue pas :",
            steps = listOf(
                WarmupStep(
                    badge = "Calibrage (70%)",
                    load = "$w70 × 3-4 reps",
                    desc = "Optionnel : juste pour sentir la trajectoire et valider le réglage",
                    restLabel = "Repos 1m00",
                    restSec = 60
                )
            )
        )
    }
}
