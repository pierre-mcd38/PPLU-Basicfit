package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import kotlin.math.abs
import kotlin.math.round

/**
 * Catégories de barres / chariots pour mémoriser le poids à vide par type de matériel.
 */
enum class EquipmentBarCategory(val defaultBarKg: Double) {
    BARBELL(20.0),
    SMITH(15.0),
    EZ_BAR(10.0),
    PRESS_MACHINE(0.0)
}

/**
 * Empilement d'un même type de disque par côté.
 */
data class PlateStack(
    val plateKg: Double,
    val countPerSide: Int
)

/**
 * Résultat du calcul de répartition des disques par côté de barre/presse.
 */
data class PlateCalculationResult(
    val targetTotalKg: Double,
    val barWeightKg: Double,
    val achievableTotalKg: Double,
    val loadPerSideKg: Double,
    val platesPerSide: List<PlateStack>,
    val remainderTotalKg: Double,
    val isBarOnly: Boolean
)

/**
 * Calculateur de disques par côté (barres libres, Smith Matrix, presses à disques).
 */
object PlateCalculator {

    val STANDARD_PLATES_KG: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)

    val BAR_PRESETS_KG: List<Pair<Double, String>> = listOf(
        20.0 to "Olympique",
        15.0 to "Smith 15",
        10.0 to "Smith / EZ",
        0.0 to "Presse"
    )

    private val excludedVariantRegex = Regex("barre\\s+fixe|barres\\s+parall", RegexOption.IGNORE_CASE)
    private val compatibleVariantRegex = Regex(
        "cadre guidé|smith|barre\\s*ez|barre|presse|hack squat|squat à levier|t-bar|convergente|hip thrust",
        RegexOption.IGNORE_CASE
    )
    private val smithRegex = Regex("cadre guidé|smith", RegexOption.IGNORE_CASE)
    private val ezBarRegex = Regex("barre\\s*ez", RegexOption.IGNORE_CASE)
    private val pressMachineRegex = Regex("presse|hack squat|squat à levier|t-bar|convergente", RegexOption.IGNORE_CASE)

    fun isPlateCompatibleVariant(variant: ExerciseVariant?): Boolean {
        if (variant == null || PulleyCalculator.isPulleyVariant(variant)) return false
        val name = variant.name
        if (excludedVariantRegex.containsMatchIn(name)) return false
        return compatibleVariantRegex.containsMatchIn(name)
    }

    fun barCategoryFor(variant: ExerciseVariant?): EquipmentBarCategory {
        val name = variant?.name.orEmpty()
        return when {
            smithRegex.containsMatchIn(name) -> EquipmentBarCategory.SMITH
            ezBarRegex.containsMatchIn(name) -> EquipmentBarCategory.EZ_BAR
            pressMachineRegex.containsMatchIn(name) -> EquipmentBarCategory.PRESS_MACHINE
            else -> EquipmentBarCategory.BARBELL
        }
    }

    fun resolveWorkingWeightKg(record: ExerciseRecord, fallbackKg: Double = 60.0): Double {
        val fromCurrent = record.currentSets.asSequence()
            .mapNotNull { it.kg.replace(',', '.').trim().toDoubleOrNull()?.takeIf { kg -> kg > 0.0 } }
            .firstOrNull()
        if (fromCurrent != null) return fromCurrent

        val fromLast = record.lastSets.asSequence()
            .mapNotNull { it.kg.replace(',', '.').trim().toDoubleOrNull()?.takeIf { kg -> kg > 0.0 } }
            .firstOrNull()
        return fromLast ?: fallbackKg
    }

    fun calculatePlatesPerSide(
        targetTotalKg: Double,
        barWeightKg: Double,
        availablePlates: List<Double> = STANDARD_PLATES_KG
    ): PlateCalculationResult {
        val safeTarget = targetTotalKg.coerceAtLeast(0.0)
        val safeBar = barWeightKg.coerceAtLeast(0.0)

        if (safeTarget <= safeBar + 0.001) {
            return PlateCalculationResult(
                targetTotalKg = safeTarget,
                barWeightKg = safeBar,
                achievableTotalKg = safeBar,
                loadPerSideKg = 0.0,
                platesPerSide = emptyList(),
                remainderTotalKg = 0.0,
                isBarOnly = true
            )
        }

        val neededPerSide = (safeTarget - safeBar) / 2.0
        var remainingPerSideCenti = round(neededPerSide * 100.0).toLong()
        val stacks = mutableListOf<PlateStack>()

        for (plate in availablePlates.sortedDescending()) {
            val pCenti = if (plate > 0.0) round(plate * 100.0).toLong() else 0L
            if (pCenti > 0L) {
                val count = (remainingPerSideCenti / pCenti).toInt()
                if (count > 0) {
                    stacks.add(PlateStack(plateKg = plate, countPerSide = count))
                    remainingPerSideCenti -= count * pCenti
                }
            }
        }

        val loadPerSideKg = round(stacks.sumOf { it.plateKg * it.countPerSide } * 100.0) / 100.0
        val achievableTotalKg = round((safeBar + loadPerSideKg * 2.0) * 100.0) / 100.0
        val rawRem = round((safeTarget - achievableTotalKg) * 100.0) / 100.0
        val remainderTotalKg = if (abs(rawRem) < 0.01) 0.0 else rawRem

        return PlateCalculationResult(
            targetTotalKg = safeTarget,
            barWeightKg = safeBar,
            achievableTotalKg = achievableTotalKg,
            loadPerSideKg = loadPerSideKg,
            platesPerSide = stacks,
            remainderTotalKg = remainderTotalKg,
            isBarOnly = false
        )
    }

    fun formatPreciseWeight(value: Double): String {
        val rounded = round(value * 100.0) / 100.0
        if (rounded % 1.0 == 0.0) {
            return rounded.toLong().toString()
        }
        val text = rounded.toString()
        return if (text.contains('.')) text.trimEnd('0').trimEnd('.') else text
    }
}
