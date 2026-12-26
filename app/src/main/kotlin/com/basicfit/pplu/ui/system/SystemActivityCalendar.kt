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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.TouchTargetBox
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun ActivityCalendarBlock(
    analytics: AnalyticsDashboard,
    selectedEpochDay: Long?,
    onSelectDay: (Long) -> Unit,
    onOpenSessionDetail: (WorkoutSessionLog) -> Unit,
    onShareRecapClick: (WorkoutSessionLog) -> Unit,
    onClearSelection: () -> Unit
) {
    val selectedDayLogs = selectedEpochDay?.let { analytics.logsByEpochDay[it] }.orEmpty()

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
                        onClick = if (trained) ({ onSelectDay(day.epochDay) }) else null,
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
                onClearSelection = onClearSelection
            )
        }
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

    val interactiveModifier = if (trained && onClick != null) {
        Modifier
            .semantics {
                role = Role.Button
                selected = isSelected
                contentDescription = "Jour ${day.dayOfMonth}, ${day.workoutIndices.size} séance(s)"
            }
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(borderWidth, borderColor, RoundedCornerShape(8.dp))
            .then(interactiveModifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${day.dayOfMonth}",
            style = TabularNumericStyle.copy(
                fontSize = 11.5.sp,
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
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fermer le détail du jour",
                        tint = ObsidianColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            logs.forEach { log ->
                val workoutLabel = PpluProgram.workoutAt(log.workoutIdx)?.shortTab ?: "SÉANCE"
                val metaParts = buildList {
                    add("${log.completedSets}/${log.totalSets} séries")
                    log.durationMin?.takeIf { it > 0 }?.let { add("$it min") }
                    if (log.totalVolumeKg > 0.0) add(MetricFormatters.formatTonnage(log.totalVolumeKg))
                }.joinToString(" • ")

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp)
                        .heightIn(min = 48.dp)
                        .clickable { onOpenSessionDetail(log) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            SessionMetaBadgeRow(
                                workoutLabel = workoutLabel,
                                dateLabel = null,
                                isDeload = log.isDeload,
                                prCount = log.prCount
                            )
                            Text(
                                text = metaParts,
                                style = TabularNumericStyle.copy(
                                    fontSize = 11.5.sp,
                                    color = ObsidianColors.TextSecondary
                                )
                            )
                        }

                        TouchTargetBox(
                            contentDescription = "Partager le recap Story",
                            onClick = { onShareRecapClick(log) }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianColors.PrimaryContainer,
                                border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = ObsidianColors.PrimaryLight,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Story",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.PrimaryLight,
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
}

@Composable
internal fun SessionLogRow(
    log: WorkoutSessionLog,
    onOpenDetailClick: () -> Unit,
    onShareRecapClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val workoutLabel = PpluProgram.workoutAt(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val metaParts = buildList {
        add("${log.completedSets}/${log.totalSets} séries")
        log.durationMin?.let { add("$it min") }
        if (log.totalVolumeKg > 0.0) add(MetricFormatters.formatTonnage(log.totalVolumeKg))
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onOpenDetailClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SessionMetaBadgeRow(
                    workoutLabel = workoutLabel,
                    dateLabel = log.dateLabel,
                    isDeload = log.isDeload,
                    prCount = log.prCount
                )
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
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Partager le recap Story",
                    tint = ObsidianColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(48.dp)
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

@Composable
private fun SessionMetaBadgeRow(
    workoutLabel: String,
    dateLabel: String?,
    isDeload: Boolean,
    prCount: Int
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
        if (dateLabel != null) {
            Text(
                text = dateLabel,
                style = TabularNumericStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.TextPrimary
                )
            )
        }
        if (isDeload) {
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
        if (prCount > 0) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianColors.SuccessContainer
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
                        text = "+$prCount PR",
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
}
