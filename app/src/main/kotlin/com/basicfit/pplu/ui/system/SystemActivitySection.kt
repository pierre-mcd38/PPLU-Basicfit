package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SystemActivitySection(
    analytics: AnalyticsDashboard,
    showAllSessionLogs: Boolean,
    onToggleShowAllLogs: () -> Unit,
    onShareRecapClick: (WorkoutSessionLog) -> Unit,
    onDeleteLogClick: (WorkoutSessionLog) -> Unit
) {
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
                        ActivityCalendarCell(
                            day = day,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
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
    modifier: Modifier = Modifier
) {
    val trained = day.workoutIndices.isNotEmpty()
    val bgColor = when {
        trained -> ObsidianColors.SuccessContainer
        day.isFuture -> ObsidianColors.SurfaceVariant.copy(alpha = 0.25f)
        else -> ObsidianColors.Background.copy(alpha = 0.6f)
    }
    val borderColor = when {
        day.isToday -> ObsidianColors.PrimaryLight
        trained -> ObsidianColors.Success.copy(alpha = 0.55f)
        else -> ObsidianColors.OutlineSubtle.copy(alpha = if (day.isFuture) 0.3f else 0.7f)
    }
    val textColor = when {
        trained -> ObsidianColors.SuccessLight
        day.isToday -> ObsidianColors.PrimaryLight
        day.isFuture -> ObsidianColors.TextMuted.copy(alpha = 0.4f)
        else -> ObsidianColors.TextMuted
    }

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(if (day.isToday) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${day.dayOfMonth}",
            style = TabularNumericStyle.copy(
                fontSize = 11.sp,
                fontWeight = if (trained || day.isToday) FontWeight.ExtraBold else FontWeight.Medium,
                color = textColor
            )
        )
    }
}

@Composable
private fun SessionLogRow(
    log: WorkoutSessionLog,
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
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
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

private fun formatTonnageLabel(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}
