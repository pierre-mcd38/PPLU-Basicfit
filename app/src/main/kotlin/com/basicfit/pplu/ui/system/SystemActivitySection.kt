package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.ui.components.pressScale
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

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

    SystemSectionCard(
        title = "Activité & Régularité",
        badge = "${analytics.recentLogs.size} archivée(s)",
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    accent = ObsidianColors.StreakAccent,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnalyticsKpiTile(
                    label = "Durée moy.",
                    value = analytics.averageDurationMin?.let { "$it min" } ?: "—",
                    accent = ObsidianColors.InfoLight,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsKpiTile(
                    label = "Tonnage (7j)",
                    value = MetricFormatters.formatTonnage(analytics.volume7DaysKg),
                    accent = ObsidianColors.SuccessLight,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Accès à la synthèse des Records Personnels (PR)
        val prInteraction = remember { MutableInteractionSource() }
        val haptics = LocalHapticFeedback.current
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .pressScale(prInteraction)
                .semantics { role = Role.Button }
                .clickable(
                    interactionSource = prInteraction,
                    indication = LocalIndication.current
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenPersonalRecords()
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = ObsidianColors.StreakAccent,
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
                    color = ObsidianColors.WarningContainer
                ) {
                    Text(
                        text = "$personalRecordsCount",
                        style = TabularNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianColors.WarningLight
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

        ActivityCalendarBlock(
            analytics = analytics,
            selectedEpochDay = selectedEpochDay,
            onSelectDay = { day ->
                selectedEpochDay = toggleSelectedEpochDay(selectedEpochDay, day)
            },
            onOpenSessionDetail = onOpenSessionDetail,
            onShareRecapClick = onShareRecapClick,
            onClearSelection = { selectedEpochDay = null }
        )

        if (analytics.recentLogs.isEmpty()) {
            Text(
                text = "Aucune séance archivée dans le journal pour l'instant. Valide & archive ta prochaine séance pour suivre ta régularité et ton volume réel.",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextMuted
            )
        } else {
            val displayedLogs = selectDisplayedSessionLogs(analytics.recentLogs, showAllSessionLogs)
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
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 48.dp)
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
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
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
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            ),
            maxLines = 1
        )
    }
}
