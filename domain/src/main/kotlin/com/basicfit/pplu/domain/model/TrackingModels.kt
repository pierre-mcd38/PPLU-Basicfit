package com.basicfit.pplu.domain.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Désérialise de façon tolérante une valeur JSON (String, Number ou null) en String
 * tout en sérialisant systématiquement en String JSON v6 standard.
 */
object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> ""
            is JsonPrimitive -> element.contentOrNull ?: ""
            else -> ""
        }
    }

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }
}

/**
 * Série en cours de saisie dans la séance active.
 */
@Serializable
data class CurrentSetEntry(
    @Serializable(with = FlexibleStringSerializer::class)
    val kg: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val reps: String = "",
    val done: Boolean = false
)

/**
 * Série archivée (dernière séance ou historique).
 */
@Serializable
data class ArchivedSetEntry(
    @Serializable(with = FlexibleStringSerializer::class)
    val kg: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val reps: String = ""
)

/**
 * Ressenti RIR / RPE rapide sur un exercice.
 */
@Serializable
enum class EffortFeeling {
    EASY,
    TARGET,
    FAILURE;

    companion object {
        fun fromStorage(raw: String?): EffortFeeling? =
            raw?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}

/**
 * Entrée chronologique d'historique pour une variante d'exercice.
 */
@Serializable
data class HistoryEntry(
    val date: String = "",
    val sets: List<ArchivedSetEntry> = emptyList(),
    val pulleyRatio: Int? = null,
    val feeling: EffortFeeling? = null,
    val isDeload: Boolean = false
)

/**
 * État complet persisté pour une variante précise `"<wIdx>_<origIdx>_<vIdx>"`.
 */
@Serializable
data class ExerciseRecord(
    val currentSets: List<CurrentSetEntry> = emptyList(),
    val lastSets: List<ArchivedSetEntry> = emptyList(),
    val lastDate: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val note: String = "",
    val pulleyRatio: Int? = null,
    val lastPulleyRatio: Int? = null,
    val currentFeeling: EffortFeeling? = null,
    val lastFeeling: EffortFeeling? = null,
    val history: List<HistoryEntry> = emptyList()
)

/**
 * Clé structurée d'un enregistrement d'exercice.
 */
data class RecordKey(
    val workoutIdx: Int,
    val exerciseOrigIdx: Int,
    val variantIdx: Int
) {
    fun toStorageKey(): String = "${workoutIdx}_${exerciseOrigIdx}_${variantIdx}"

    companion object {
        fun parse(rawKey: String): RecordKey? {
            val parts = rawKey.split("_")
            if (parts.size != 3) return null
            val w = parts[0].toIntOrNull() ?: return null
            val e = parts[1].toIntOrNull() ?: return null
            val v = parts[2].toIntOrNull() ?: return null
            return RecordKey(w, e, v)
        }
    }
}

/**
 * Record personnel (PR) réalisé pendant une séance archivée.
 */
@Serializable
data class SessionPrHighlight(
    val exerciseName: String = "",
    val bestSetLabel: String = ""
)

/**
 * Journal horodaté d'une séance archivée pour le suivi d'activité, durée, tonnage et volume réel.
 */
@Serializable
data class WorkoutSessionLog(
    val id: String = "",
    val workoutIdx: Int = 0,
    val completedAtMs: Long = 0L,
    val dateLabel: String = "",
    val durationMin: Int? = null,
    val completedSets: Int = 0,
    val totalSets: Int = 0,
    val exercisesCount: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val prCount: Int = 0,
    val setsByVolumeGroup: Map<Int, Int> = emptyMap(),
    val isDeload: Boolean = false,
    val prHighlights: List<SessionPrHighlight> = emptyList()
)

/**
 * Modèle racine strictement compatible avec le format JSON v8 (et migrations v5/v6/v7) de PPLU Basic-Fit.
 */
@Serializable
data class BackupSnapshot(
    val version: Int = CURRENT_SCHEMA_VERSION,
    val updatedAt: Long = 0L,
    val selectedVariants: Map<String, Int> = emptyMap(),
    val sessionStartTimes: Map<String, Long> = emptyMap(),
    val exerciseOrder: Map<String, List<Int>> = emptyMap(),
    val records: Map<String, ExerciseRecord> = emptyMap(),
    val sessionLogs: List<WorkoutSessionLog> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 8
    }
}

/**
 * Mode d'application lors de l'importation d'une sauvegarde.
 */
enum class ImportMode {
    REPLACE,
    SAFE_MERGE
}

/**
 * Résumé affiché à l'utilisateur avant confirmation d'import.
 */
data class ImportPreview(
    val sourceVersion: Int,
    val migratedFromV5: Boolean,
    val updatedAt: Long,
    val recordCount: Int,
    val activeRecordsCount: Int,
    val totalHistoryEntries: Int,
    val activeSessionsCount: Int,
    val selectedVariantsCount: Int,
    val sessionLogsCount: Int = 0
)

/**
 * Résultat validé d'un parsing + migration/normalisation prêt pour prévisualisation et import Room.
 */
data class PreparedImport(
    val snapshot: BackupSnapshot,
    val preview: ImportPreview
)
