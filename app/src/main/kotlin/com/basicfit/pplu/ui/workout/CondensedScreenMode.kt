package com.basicfit.pplu.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
fun CondensedScreenMode(
    snapshot: BackupSnapshot,
    workoutIdx: Int,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    deloadConfig: DeloadConfig = DeloadConfig()
) {
    val workout = PpluProgram.workouts[workoutIdx]
    val order = snapshot.exerciseOrder[workoutIdx.toString()] ?: PpluProgram.defaultOrder(workoutIdx)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "condensed-header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ObsidianColors.PrimaryLight
                )
                Text(
                    text = workout.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
                if (deloadConfig.enabled) {
                    val modeTxt = if (deloadConfig.mode == DeloadMode.LOAD_MINUS_15) "-15 % charge" else "-1 série"
                    Text(
                        text = "Semaine Deload active ($modeTxt)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.WarningLight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        itemsIndexed(
            items = order,
            key = { _, origIdx -> "condensed-$workoutIdx-$origIdx" }
        ) { posIdx, origIdx ->
            val ex = workout.exercises[origIdx]
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val variant = ex.variants.getOrNull(vIdx) ?: ex.variants.first()
            val key = RecordKey(workoutIdx, origIdx, vIdx).toStorageKey()
            val rec = SetValidationEngine.normalizeRecord(snapshot.records[key], ex.numSets)

            val isPulley = PulleyCalculator.isPulleyVariant(variant)
            val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else 1
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.lastPulleyRatio) else 1

            val curStr = PulleyCalculator.formatCurrentSetsSummary(rec.currentSets)
            val lastStr = PulleyCalculator.formatSetsSummary(rec.lastSets)
            val perfText: String
            val perfColor = when {
                curStr.isNotEmpty() -> {
                    perfText = "Aujourd'hui : $curStr"
                    ObsidianColors.SuccessLight
                }
                lastStr.isNotEmpty() -> {
                    if (isPulley && curRatio != lastRatio) {
                        val conv = PulleyCalculator.formatConvertedSetsSummary(rec.lastSets, lastRatio, curRatio)
                        perfText = "Équiv. $curRatio:1 ($lastRatio:1→$curRatio:1) : $conv"
                    } else {
                        val ratioTag = if (isPulley) " • $lastRatio:1" else ""
                        perfText = "Dernière (${rec.lastDate ?: "Arch."}$ratioTag) : $lastStr"
                    }
                    ObsidianColors.WarningLight
                }
                else -> {
                    perfText = "Aucune série enregistrée"
                    ObsidianColors.TextMuted
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianColors.Surface,
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianColors.PrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${posIdx + 1}",
                                style = TabularNumericStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianColors.PrimaryLight
                                )
                            )
                        }
                        Text(
                            text = variant.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = ObsidianColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val activeSets = SetValidationEngine.effectiveNumSets(ex, deloadConfig)
                        val setsTxt = if (deloadConfig.enabled && deloadConfig.mode == DeloadMode.SETS_MINUS_1 && activeSets < ex.numSets) {
                            "${activeSets}×${ex.repMin}-${ex.repMax}"
                        } else {
                            ex.sets
                        }
                        Text(
                            text = "$setsTxt • ${ex.effectiveRest(variant)}",
                            style = TabularNumericStyle.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianColors.PrimaryLight
                            )
                        )
                    }

                    Text(
                        text = "Prise : ${variant.grip}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.InfoLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = perfText,
                        style = TabularNumericStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = perfColor
                        )
                    )

                    if (rec.note.isNotBlank()) {
                        Text(
                            text = "Réglage : ${rec.note.trim()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
