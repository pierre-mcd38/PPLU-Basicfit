package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SystemActivitySection(
    analytics: AnalyticsDashboard,
    personalRecordsCount: Int,
    showAllSessionLogs: Boolean,
    onToggleShowAllLogs: () -> Unit,
    onOpenPersonalRecords: () -> Unit,
    onOpenSessionDetail: (WorkoutSessionLog) -> Unit,
    onShareRecapClick: (WorkoutSessionLog) -> Unit,
    onDeleteLogClick: (WorkoutSessionLog) -> Unit
) {
    var selectedEpochDay by remember { mutableStateOf<Long?>(null) }
    val selectedDayLogs = selectedEpochDay?.let { analytics.logsByEpochDay[it] }.orEmpty()

    SystemSectionCard(
        title = "Activité & Régularité",
        badge = "${analytics.recentLogs.size} archivée(s)",
        badgeColor = ObsidianColors.PrimaryLight,
        badgeBg = ObsidianColors.PrimaryContainer
    ) {
        // Grille 2x2 KPIs
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsKpiTile(
                    label = "Séances (sem.)",
                    value = "${analytics.sessionsThisWeek}",
                    accent = ObsidianColors.PrimaryLight,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsKpiTile(
                    label = "Streak",
                    value = "${analytics.streakWeeks} sem.",
                    accent = if (analytics.streakWeeks > 0) ObsidianColors.SuccessLight else ObsidianColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsKpiTile(
                    label = "Durée moy.",
                    value = analytics.averageDurationMin?.let { "$it min" } ?: "—",
                    accent = ObsidianColors.InfoLight,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsKpiTile(
                    label = "Tonnage (7j)",
                    value = formatTonnageLabel(analytics.volume7DaysKg),
                    accent = ObsidianColors.WarningLight,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Accès discret à la synthèse des Records Personnels (PR)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPersonalRecords)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = ObsidianColors.SuccessLight,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Records Personnels (PR)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ObsidianColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ObsidianColors.SuccessContainer
                ) {
                    Text(
                        text = "$personalRecordsCount",
                        style = TabularNumericStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianColors.SuccessLight
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = ObsidianColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Calendrier des 28 derniers jours (4 semaines L -> D)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "28 derniers jours",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextSecondary,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("L", "M", "M", "J", "V", "S", "D").forEach { dayLbl ->
                    Text(
                        text = dayLbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            analytics.calendarDays.chunked(7).forEach { weekDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekDays.forEach { day ->
                        val trained = day.workoutIndices.isNotEmpty()
                        val isSelected = selectedEpochDay == day.epochDay && trained
                        ActivityCalendarCell(
                            day = day,
                            isSelected = isSelected,
                            onClick = if (trained) {
                                {
                                    selectedEpochDay = if (selectedEpochDay == day.epochDay) {
                                        null
                                    } else {
                                        day.epochDay
                                    }
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedDayLogs.isNotEmpty()) {
                SelectedCalendarDayCard(
                    logs = selectedDayLogs,
                    onOpenSessionDetail = onOpenSessionDetail,
                    onShareRecapClick = onShareRecapClick,
                    onClearSelection = { selectedEpochDay = null }
                )
            }
        }

        // Liste chronologique des dernières séances archivées
        if (analytics.recentLogs.isEmpty()) {
            Text(
                text = "Aucune séance archivée dans le journal pour l'instant. Valide & archive ta prochaine séance pour suivre ta régularité et ton volume réel.",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextMuted
            )
        } else {
            val displayedLogs = if (showAllSessionLogs) {
                analytics.recentLogs
            } else {
                analytics.recentLogs.take(8)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayedLogs.forEach { log ->
                    SessionLogRow(
                        log = log,
                        onOpenDetailClick = { onOpenSessionDetail(log) },
                        onShareRecapClick = { onShareRecapClick(log) },
                        onDeleteClick = { onDeleteLogClick(log) }
                    )
                }
                if (analytics.recentLogs.size > 8) {
                    TextButton(
                        onClick = onToggleShowAllLogs,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = if (showAllSessionLogs) "Réduire le journal" else "Voir tout (${analytics.recentLogs.size})",
                            color = ObsidianColors.PrimaryLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.7f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianColors.TextSecondary
        )
        Text(
            text = value,
            style = TabularNumericStyle.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ActivityCalendarCell(
    day: CalendarDayStatus,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val trained = day.workoutIndices.isNotEmpty()
    val bgColor = when {
        isSelected -> ObsidianColors.PrimaryContainer
        trained -> ObsidianColors.SuccessContainer
        day.isFuture -> ObsidianColors.SurfaceVariant.copy(alpha = 0.25f)
        else -> ObsidianColors.Background.copy(alpha = 0.6f)
    }
    val borderColor = when {
        isSelected -> ObsidianColors.PrimaryLight
        day.isToday -> ObsidianColors.PrimaryLight
        trained -> ObsidianColors.Success.copy(alpha = 0.55f)
        else -> ObsidianColors.OutlineSubtle.copy(alpha = if (day.isFuture) 0.3f else 0.7f)
    }
    val textColor = when {
        isSelected -> ObsidianColors.TextPrimary
        trained -> ObsidianColors.SuccessLight
        day.isToday -> ObsidianColors.PrimaryLight
        day.isFuture -> ObsidianColors.TextMuted.copy(alpha = 0.4f)
        else -> ObsidianColors.TextMuted
    }
    val borderWidth = if (isSelected) 2.dp else if (day.isToday) 1.5.dp else 1.dp

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(borderWidth, borderColor, RoundedCornerShape(8.dp))
            .then(if (trained && onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${day.dayOfMonth}",
            style = TabularNumericStyle.copy(
                fontSize = 11.sp,
                fontWeight = if (trained || day.isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                color = textColor
            )
        )
    }
}

@Composable
private fun SelectedCalendarDayCard(
    logs: List<WorkoutSessionLog>,
    onOpenSessionDetail: (WorkoutSessionLog) -> Unit,
    onShareRecapClick: (WorkoutSessionLog) -> Unit,
    onClearSelection: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.Background.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Séance(s) du ${logs.first().dateLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ObsidianColors.PrimaryLight,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fermer le détail du jour",
                        tint = ObsidianColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            logs.forEach { log ->
                val workoutLabel = PpluProgram.workouts.getOrNull(log.workoutIdx)?.shortTab ?: "SÉANCE"
                val metaParts = buildList {
                    add("${log.completedSets}/${log.totalSets} séries")
                    log.durationMin?.takeIf { it > 0 }?.let { add("$it min") }
                    if (log.totalVolumeKg > 0.0) add(formatTonnageLabel(log.totalVolumeKg))
                }.joinToString(" • ")

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSessionDetail(log) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ObsidianColors.PrimaryContainer
                                ) {
                                    Text(
                                        text = workoutLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.PrimaryLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (log.isDeload) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = ObsidianColors.WarningContainer
                                    ) {
                                        Text(
                                            text = "Deload",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianColors.WarningLight,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (log.prCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = ObsidianColors.SuccessContainer
                                    ) {
                                        Text(
                                            text = "+${log.prCount} PR",
                                            style = TabularNumericStyle.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ObsidianColors.SuccessLight
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = metaParts,
                                style = TabularNumericStyle.copy(
                                    fontSize = 11.5.sp,
                                    color = ObsidianColors.TextSecondary
                                )
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianColors.InfoContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Info.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable { onShareRecapClick(log) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Partager le recap Story",
                                    tint = ObsidianColors.InfoLight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Story",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.InfoLight,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionLogRow(
    log: WorkoutSessionLog,
    onOpenDetailClick: () -> Unit,
    onShareRecapClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val workoutLabel = PpluProgram.workouts.getOrNull(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val durationTxt = log.durationMin?.let { "$it min" }
    val volumeTxt = if (log.totalVolumeKg > 0.0) formatTonnageLabel(log.totalVolumeKg) else null
    val metaParts = buildList {
        add("${log.completedSets}/${log.totalSets} séries")
        if (durationTxt != null) add(durationTxt)
        if (volumeTxt != null) add(volumeTxt)
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
        modifier = Modifier.clickable(onClick = onOpenDetailClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ObsidianColors.PrimaryContainer
                    ) {
                        Text(
                            text = workoutLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.PrimaryLight,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = log.dateLabel,
                        style = TabularNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.TextPrimary
                        )
                    )
                    if (log.isDeload) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.WarningContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Deload",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.WarningLight,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (log.prCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.SuccessContainer,
                            border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = ObsidianColors.SuccessLight,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "+${log.prCount} PR",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ObsidianColors.SuccessLight
                                    )
                                )
                            }
                        }
                    }
                }
                Text(
                    text = metaParts,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.5.sp,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }

            IconButton(
                onClick = onShareRecapClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Partager le recap Story",
                    tint = ObsidianColors.InfoLight,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Supprimer cette séance du journal",
                    tint = ObsidianColors.Danger,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun formatTonnageLabel(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}

private enum class WeeklyTrendMetric {
    SESSIONS,
    VOLUME
}

@Composable
internal fun SystemWeeklyTrendSection(
    weeklyTrend: List<WeeklyTrendBucket>
) {
    var selectedMetric by remember { mutableStateOf(WeeklyTrendMetric.SESSIONS) }
    val hasAnyActivity = weeklyTrend.any { it.sessionsCount > 0 || it.totalVolumeKg > 0.0 }

    SystemSectionCard(
        title = "Tendance 8 semaines",
        badge = if (selectedMetric == WeeklyTrendMetric.SESSIONS) "Séances / sem." else "Tonnage / sem.",
        badgeColor = ObsidianColors.PrimaryLight,
        badgeBg = ObsidianColors.PrimaryContainer
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ObsidianColors.Background.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    WeeklyTrendMetric.SESSIONS to "Séances",
                    WeeklyTrendMetric.VOLUME to "Tonnage"
                ).forEach { (metric, label) ->
                    val isSelected = selectedMetric == metric
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (isSelected) ObsidianColors.PrimaryContainer else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedMetric = metric }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted
                            )
                        }
                    }
                }
            }
        }

        if (!hasAnyActivity) {
            Text(
                text = "Archive tes premières séances pour suivre l'évolution hebdomadaire de ta régularité et de ton tonnage.",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextMuted
            )
        } else {
            val values = weeklyTrend.map { bucket ->
                if (selectedMetric == WeeklyTrendMetric.SESSIONS) {
                    bucket.sessionsCount.toDouble()
                } else {
                    bucket.totalVolumeKg
                }
            }
            val avg = values.average()
            val avgLabel = if (selectedMetric == WeeklyTrendMetric.SESSIONS) {
                String.format(Locale.FRANCE, "Moy. %.1f séances/sem.", avg)
            } else {
                "Moy. ${formatTonnageLabel(avg)}/sem."
            }
            val totalLabel = if (selectedMetric == WeeklyTrendMetric.SESSIONS) {
                "${weeklyTrend.sumOf { it.sessionsCount }} séances sur 8 sem."
            } else {
                formatTonnageLabel(weeklyTrend.sumOf { it.totalVolumeKg }) + " total"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = avgLabel,
                    style = TabularNumericStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.TextPrimary
                    )
                )
                Text(
                    text = totalLabel,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.5.sp,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }

            val maxVal = values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                weeklyTrend.forEachIndexed { idx, bucket ->
                    val rawValue = values[idx]
                    val ratio = (rawValue / maxVal).toFloat().coerceIn(0f, 1f)
                    val valueText = when {
                        rawValue <= 0.0 -> "0"
                        selectedMetric == WeeklyTrendMetric.SESSIONS -> "${bucket.sessionsCount}"
                        rawValue >= 1000.0 -> String.format(Locale.FRANCE, "%.1ft", rawValue / 1000.0)
                        else -> "${rawValue.roundToInt()}"
                    }
                    val barHeightDp = if (rawValue <= 0.0) 4.dp else (10f + 54f * ratio).dp
                    val barColor = when {
                        rawValue <= 0.0 -> ObsidianColors.SurfaceHighest
                        bucket.isCurrentWeek -> ObsidianColors.Success
                        else -> ObsidianColors.Primary
                    }
                    val valueColor = when {
                        rawValue <= 0.0 -> ObsidianColors.TextMuted.copy(alpha = 0.6f)
                        bucket.isCurrentWeek -> ObsidianColors.SuccessLight
                        else -> ObsidianColors.PrimaryLight
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = valueText,
                            style = TabularNumericStyle.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = valueColor
                            ),
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(barHeightDp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = bucket.weekLabel,
                            style = TabularNumericStyle.copy(
                                fontSize = 9.5.sp,
                                fontWeight = if (bucket.isCurrentWeek) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (bucket.isCurrentWeek) ObsidianColors.SuccessLight else ObsidianColors.TextMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
