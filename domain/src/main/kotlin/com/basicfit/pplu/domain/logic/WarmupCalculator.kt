package com.basicfit.pplu.domain.logic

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

    fun roundGymWeight(value: Double): Double {
        if (value.isNaN() || value <= 0.0) return 0.0
        if (value < 20.0) return max(1.0, floor(value + 0.5))
        return floor((value / 2.5) + 0.5) * 2.5
    }

    fun formatGymWeight(value: Double): String {
        val rounded = roundGymWeight(value)
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun isColdMuscle(workoutIdx: Int, exerciseOrigIdx: Int, positionIdx: Int): Boolean {
        return positionIdx == 0 ||
            (workoutIdx == 2 && exerciseOrigIdx == 1) ||
            (workoutIdx == 3 && (exerciseOrigIdx == 0 || exerciseOrigIdx == 1))
    }

    fun computeWarmupPlan(
        workoutIdx: Int,
        exerciseOrigIdx: Int,
        positionIdx: Int,
        variant: ExerciseVariant?,
        record: ExerciseRecord
    ): WarmupPlan {
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1

        val curKgStr = record.currentSets.firstOrNull()?.kg?.replace(',', '.')?.trim().orEmpty()
        val rawLastKg = record.lastSets.firstOrNull()?.kg?.trim().orEmpty()
        val convertedLastKg = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(rawLastKg, lastRatio, curRatio)
        } else {
            rawLastKg
        }
        val lastKgStr = convertedLastKg.replace(',', '.').trim()
        val refKg = curKgStr.toDoubleOrNull() ?: lastKgStr.toDoubleOrNull() ?: 0.0
        val refKgDisplay = if (refKg > 0.0) PulleyCalculator.formatWeight(refKg) else ""

        val isCold = isColdMuscle(workoutIdx, exerciseOrigIdx, positionIdx)
        if (isCold) {
            val w50 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.5)} kg" else "50 % charge"
            val w80 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.8)} kg" else "80 % charge"
            return WarmupPlan(
                isCold = true,
                title = "Protocole Chauffe à Froid (2 paliers • Zéro fatigue)",
                subtitle = if (refKg > 0.0) {
                    "Calculé sur ta charge de travail de $refKgDisplay kg :"
                } else {
                    "Saisis ta charge en S1 pour le calcul exact en kg :"
                },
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

        val w70 = if (refKg > 0.0) "${formatGymWeight(refKg * 0.7)} kg" else "70 % charge"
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
