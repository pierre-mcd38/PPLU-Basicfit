package com.basicfit.pplu.domain.model

import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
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
    val isDeload: Boolean = false,
    val workoutIdx: Int? = null
)

/**
 * Performances durables partagées par identifiant canonique d'exercice/variante,
 * indépendamment de la séance qui utilise cet exercice.
 */
@Serializable
data class ExercisePerformance(
    val lastSets: List<ArchivedSetEntry> = emptyList(),
    val lastDate: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val note: String = "",
    val pulleyRatio: Int? = null,
    val lastPulleyRatio: Int? = null,
    val lastFeeling: EffortFeeling? = null,
    val history: List<HistoryEntry> = emptyList()
)

/**
 * Brouillon de séance propre à un emplacement précis `"<wIdx>_<origIdx>_<vIdx>"`.
 */
@Serializable
data class WorkoutSlotDraft(
    val currentSets: List<CurrentSetEntry> = emptyList(),
    val currentFeeling: EffortFeeling? = null
)

/**
 * Vue composite d'un exercice dans une séance, combinant le brouillon local
 * ([WorkoutSlotDraft]) et les performances durables partagées ([ExercisePerformance]).
 * Utilisée aussi pour décoder les sauvegardes historiques v5 à v8 (`records`).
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
) {
    fun toPerformance(): ExercisePerformance = ExercisePerformance(
        lastSets = lastSets,
        lastDate = lastDate,
        note = note,
        pulleyRatio = pulleyRatio,
        lastPulleyRatio = lastPulleyRatio,
        lastFeeling = lastFeeling,
        history = history
    )

    fun toSlotDraft(): WorkoutSlotDraft = WorkoutSlotDraft(
        currentSets = currentSets,
        currentFeeling = currentFeeling
    )

    companion object {
        fun compose(
            performance: ExercisePerformance?,
            draft: WorkoutSlotDraft?
        ): ExerciseRecord = ExerciseRecord(
            currentSets = draft?.currentSets.orEmpty(),
            lastSets = performance?.lastSets.orEmpty(),
            lastDate = performance?.lastDate,
            note = performance?.note.orEmpty(),
            pulleyRatio = performance?.pulleyRatio,
            lastPulleyRatio = performance?.lastPulleyRatio,
            currentFeeling = draft?.currentFeeling,
            lastFeeling = performance?.lastFeeling,
            history = performance?.history.orEmpty()
        )
    }
}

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
 * Modèle racine au format JSON v9 (performances découplées par identifiant canonique d'exercice
 * + brouillons propres aux emplacements de séance), 100 % rétrocompatible avec v5/v6/v7/v8.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupSnapshot(
    val version: Int = CURRENT_SCHEMA_VERSION,
    val updatedAt: Long = 0L,
    val selectedVariants: Map<String, Int> = emptyMap(),
    val sessionStartTimes: Map<String, Long> = emptyMap(),
    val exerciseOrder: Map<String, List<Int>> = emptyMap(),
    val exercisePerformances: Map<String, ExercisePerformance> = emptyMap(),
    val sessionDrafts: Map<String, WorkoutSlotDraft> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val records: Map<String, ExerciseRecord> = emptyMap(),
    val sessionLogs: List<WorkoutSessionLog> = emptyList(),
    val activeProgram: String = TrainingProgram.PPL_U.id
) {
    fun resolvedActiveProgram(): TrainingProgram = TrainingProgram.fromId(activeProgram)

    fun performanceFor(exerciseId: String): ExercisePerformance? =
        exercisePerformances[exerciseId]

    fun draftFor(key: RecordKey): WorkoutSlotDraft? =
        sessionDrafts[key.toStorageKey()]

    fun recordFor(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseRecord {
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val slotKey = key.toStorageKey()
        val canonicalId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val perf = exercisePerformances[canonicalId]
        val draft = sessionDrafts[slotKey]
        return if (perf != null || draft != null) {
            ExerciseRecord.compose(perf, draft)
        } else {
            records[slotKey] ?: ExerciseRecord()
        }
    }

    fun recordFor(key: RecordKey): ExerciseRecord =
        recordFor(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)

    companion object {
        const val CURRENT_SCHEMA_VERSION = 9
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
    val sessionLogsCount: Int = 0,
    val activeProgram: TrainingProgram = TrainingProgram.PPL_U
)

/**
 * Résultat validé d'un parsing + migration/normalisation prêt pour prévisualisation et import Room.
 */
data class PreparedImport(
    val snapshot: BackupSnapshot,
    val preview: ImportPreview
)
