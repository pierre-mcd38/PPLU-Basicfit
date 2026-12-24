package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import kotlin.math.floor

/**
 * Calculs et conversions liés aux poulies Simple (1:1) et Double (2:1).
 */
object PulleyCalculator {

    private val machineRegex = Regex("\\bmachine\\b", RegexOption.IGNORE_CASE)
    private val pulleyRegex = Regex("poulie|tirage vertical|câble", RegexOption.IGNORE_CASE)

    fun isPulleyVariant(variant: ExerciseVariant?): Boolean {
        if (variant == null) return false
        val text = "${variant.name} ${variant.grip}"
        if (machineRegex.containsMatchIn(text)) return false
        return pulleyRegex.containsMatchIn(text)
    }

    fun normalizeRatio(ratio: Int?): Int = if (ratio == 2) 2 else 1

    fun convertPulleyWeight(kgStr: String?, fromRatio: Int, toRatio: Int): String {
        val raw = kgStr?.trim().orEmpty()
        if (raw.isEmpty() || fromRatio == toRatio) return raw
        val normalizedFrom = normalizeRatio(fromRatio)
        val normalizedTo = normalizeRatio(toRatio)
        if (normalizedFrom == normalizedTo) return raw

        val parsed = raw.replace(',', '.').toDoubleOrNull()
        if (parsed == null || parsed <= 0.0 || parsed.isNaN()) return raw

        val converted = (parsed * normalizedTo) / normalizedFrom
        val rounded = floor(converted * 2.0 + 0.5) / 2.0
        return formatWeight(rounded)
    }

    fun formatWeight(value: Double): String {
        val rounded = floor(value * 2.0 + 0.5) / 2.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun isBodyweightSet(kg: String, reps: String): Boolean {
        val trimmedKg = kg.trim()
        val kgNum = trimmedKg.replace(',', '.').toDoubleOrNull()
        val repsNum = reps.trim().toIntOrNull() ?: 0
        return (trimmedKg.isEmpty() || (kgNum != null && kgNum == 0.0)) && repsNum > 0
    }

    fun formatSetsSummary(sets: List<ArchivedSetEntry>): String {
        if (sets.isEmpty()) return ""
        return sets.mapIndexedNotNull { idx, s ->
            val kg = s.kg.trim()
            val reps = s.reps.trim()
            when {
                isBodyweightSet(kg, reps) -> "S${idx + 1}: PDC×$reps"
                kg.isNotEmpty() || reps.isNotEmpty() -> "S${idx + 1}: ${kg.ifEmpty { "0" }}kg×${reps.ifEmpty { "0" }}"
                else -> null
            }
        }.joinToString(" • ")
    }

    fun formatCurrentSetsSummary(sets: List<CurrentSetEntry>): String =
        formatSetsSummary(sets.map { ArchivedSetEntry(kg = it.kg, reps = it.reps) })

    fun formatConvertedSetsSummary(
        sets: List<ArchivedSetEntry>,
        fromRatio: Int,
        toRatio: Int
    ): String {
        if (sets.isEmpty()) return ""
        if (normalizeRatio(fromRatio) == normalizeRatio(toRatio)) {
            return formatSetsSummary(sets)
        }
        val mapped = sets.map {
            ArchivedSetEntry(
                kg = convertPulleyWeight(it.kg, fromRatio, toRatio),
                reps = it.reps
            )
        }
        return formatSetsSummary(mapped)
    }

    /**
     * Met à jour le ratio poulie courant et convertit les charges déjà saisies dans currentSets.
     */
    fun applyPulleyRatioChange(
        record: ExerciseRecord,
        newRatio: Int
    ): Pair<ExerciseRecord, Int> {
        val prevRatio = normalizeRatio(record.pulleyRatio)
        val normalized = normalizeRatio(newRatio)
        if (prevRatio == normalized) return record to 0

        var convertedCount = 0
        val updatedSets = record.currentSets.map { s ->
            val rawKg = s.kg.trim()
            if (rawKg.isNotEmpty()) {
                val nextKg = convertPulleyWeight(rawKg, prevRatio, normalized)
                if (nextKg != rawKg) convertedCount++
                s.copy(kg = nextKg)
            } else {
                s
            }
        }
        return record.copy(
            pulleyRatio = normalized,
            currentSets = updatedSets
        ) to convertedCount
    }
}
