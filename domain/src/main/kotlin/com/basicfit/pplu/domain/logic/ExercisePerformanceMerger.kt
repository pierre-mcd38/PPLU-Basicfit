package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField

/**
 * Fusion sans perte des performances durables d'un même exercice canonique
 * et déduplication chronologique de son historique.
 */
object ExercisePerformanceMerger {

    private val shortDateFormatter: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("dd/MM/")
        .appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
        .toFormatter()

    private val fullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseDateEpochDay(raw: String?): Long? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val formatters = listOf(shortDateFormatter, fullDateFormatter, isoDateFormatter)
        for (formatter in formatters) {
            val parsed = runCatching { LocalDate.parse(cleaned, formatter) }.getOrNull()
            if (parsed != null) return parsed.toEpochDay()
        }
        return null
    }

    fun hasMeaningfulPerformance(perf: ExercisePerformance): Boolean =
        ProgressionEngine.hasAnyArchivedSetData(perf.lastSets) ||
            !perf.lastDate.isNullOrBlank() ||
            perf.note.isNotBlank() ||
            perf.pulleyRatio != null ||
            perf.lastPulleyRatio != null ||
            perf.lastFeeling != null ||
            perf.history.isNotEmpty()

    fun hasMeaningfulDraft(draft: WorkoutSlotDraft): Boolean =
        SetValidationEngine.hasAnyCurrentSetData(draft.currentSets) ||
            draft.currentFeeling != null

    /**
     * Fusionne et déduplique deux listes d'historique, puis les trie par date décroissante
     * (entrée la plus récente à l'index 0), en préservant l'ordre relatif à date égale.
     */
    fun mergeHistoryLists(
        primary: List<HistoryEntry>,
        secondary: List<HistoryEntry>
    ): List<HistoryEntry> {
        if (primary.isEmpty() && secondary.isEmpty()) return emptyList()

        val dedupedBuckets = LinkedHashMap<String, MutableList<HistoryEntry>>()
        (primary + secondary).forEach { entry ->
            val bucket = dedupedBuckets.getOrPut(historySignature(entry)) { mutableListOf() }
            addOrMergeHistoryEntry(bucket, entry)
        }

        return dedupedBuckets.values
            .flatten()
            .mapIndexed { index, entry -> Triple(index, parseDateEpochDay(entry.date), entry) }
            .sortedWith(
                compareByDescending<Triple<Int, Long?, HistoryEntry>> { it.second != null }
                    .thenByDescending { it.second ?: Long.MIN_VALUE }
                    .thenBy { it.first }
            )
            .map { it.third }
    }

    private fun addOrMergeHistoryEntry(
        bucket: MutableList<HistoryEntry>,
        entry: HistoryEntry
    ) {
        val exactIdx = bucket.indexOfFirst { it.workoutIdx == entry.workoutIdx }
        if (exactIdx >= 0) return

        if (entry.workoutIdx == null) {
            if (bucket.any { it.workoutIdx != null }) return
            bucket.add(entry)
            return
        }

        val nullIdx = bucket.indexOfFirst { it.workoutIdx == null }
        if (nullIdx >= 0) {
            bucket[nullIdx] = entry
        } else {
            bucket.add(entry)
        }
    }

    /**
     * Fusionne deux fiches de performances durables d'un même identifiant canonique.
     * Conserve les dernières séries, date, ratio et ressenti de la source la plus récente,
     * fusionne les notes sans perte et combine les historiques sans doublon.
     */
    fun mergePerformances(
        existing: ExercisePerformance,
        incoming: ExercisePerformance,
        preferIncomingOnTie: Boolean = true
    ): ExercisePerformance {
        val pickIncoming = shouldPickIncoming(existing, incoming, preferIncomingOnTie)
        val newer = if (pickIncoming) incoming else existing
        val older = if (pickIncoming) existing else incoming

        val chosen = if (ProgressionEngine.hasAnyArchivedSetData(newer.lastSets) || !ProgressionEngine.hasAnyArchivedSetData(older.lastSets)) {
            newer to older
        } else {
            older to newer
        }

        return ExercisePerformance(
            lastSets = chosen.first.lastSets,
            lastDate = chosen.first.lastDate ?: chosen.second.lastDate,
            note = mergeNotes(newer.note, older.note),
            pulleyRatio = newer.pulleyRatio ?: older.pulleyRatio,
            lastPulleyRatio = chosen.first.lastPulleyRatio ?: chosen.second.lastPulleyRatio,
            lastFeeling = chosen.first.lastFeeling ?: chosen.second.lastFeeling,
            history = mergeHistoryLists(newer.history, older.history)
        )
    }

    private fun shouldPickIncoming(
        existing: ExercisePerformance,
        incoming: ExercisePerformance,
        preferIncomingOnTie: Boolean
    ): Boolean {
        val existingHasLast = ProgressionEngine.hasAnyArchivedSetData(existing.lastSets)
        val incomingHasLast = ProgressionEngine.hasAnyArchivedSetData(incoming.lastSets)
        if (incomingHasLast != existingHasLast) return incomingHasLast

        val existingDay = latestEpochDay(existing)
        val incomingDay = latestEpochDay(incoming)
        return when {
            existingDay != null && incomingDay != null && incomingDay != existingDay ->
                incomingDay > existingDay
            existingDay == null && incomingDay != null -> true
            existingDay != null && incomingDay == null -> false
            else -> preferIncomingOnTie
        }
    }

    private fun latestEpochDay(perf: ExercisePerformance): Long? {
        val lastDay = parseDateEpochDay(perf.lastDate)
        val maxHistoryDay = perf.history.mapNotNull { parseDateEpochDay(it.date) }.maxOrNull()
        return when {
            lastDay != null && maxHistoryDay != null -> maxOf(lastDay, maxHistoryDay)
            else -> lastDay ?: maxHistoryDay
        }
    }

    private fun mergeNotes(newerNote: String, olderNote: String): String {
        val n = newerNote.trim()
        val o = olderNote.trim()
        return when {
            n.isEmpty() -> o
            o.isEmpty() -> n
            n.equals(o, ignoreCase = true) -> n
            n.contains(o, ignoreCase = true) -> n
            o.contains(n, ignoreCase = true) -> o
            else -> "$n • $o"
        }
    }

    internal fun historySignature(entry: HistoryEntry): String = buildString {
        append(entry.date.trim())
        append('|')
        append(entry.pulleyRatio ?: -1)
        append('|')
        append(entry.feeling?.name ?: "")
        append('|')
        append(if (entry.isDeload) '1' else '0')
        entry.sets.forEach { s ->
            append('|').append(s.kg.trim()).append('x').append(s.reps.trim())
        }
    }
}
