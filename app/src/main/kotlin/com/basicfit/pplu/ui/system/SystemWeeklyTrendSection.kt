package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.ui.components.pressScale
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun SystemWeeklyTrendSection(
    weeklyTrend: List<WeeklyTrendBucket>
) {
    var selectedMetric by remember { mutableStateOf(WeeklyTrendMetric.SESSIONS) }
    val uiModel = remember(weeklyTrend, selectedMetric) {
        buildWeeklyTrendUiModel(weeklyTrend, selectedMetric)
    }

    SystemSectionCard(
        title = "Tendance 8 semaines",
        badge = uiModel.badge,
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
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
                    val tabInteraction = remember { MutableInteractionSource() }
                    val haptics = LocalHapticFeedback.current
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (isSelected) ObsidianColors.PrimaryContainer else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(tabInteraction)
                            .semantics {
                                role = Role.Tab
                                this.selected = isSelected
                            }
                            .clickable(
                                interactionSource = tabInteraction,
                                indication = LocalIndication.current
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedMetric = metric
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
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

        if (!uiModel.hasAnyActivity) {
            Text(
                text = "Archive tes premières séances pour suivre l'évolution hebdomadaire de ta régularité et de ton tonnage.",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextMuted
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiModel.avgLabel,
                    style = TabularNumericStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.TextPrimary
                    )
                )
                Text(
                    text = uiModel.totalLabel,
                    style = TabularNumericStyle.copy(
                        fontSize = 12.sp,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                uiModel.bars.forEach { bar ->
                    val barColor = when {
                        bar.isZero -> ObsidianColors.SurfaceHighest
                        bar.isCurrentWeek -> ObsidianColors.TextPrimary
                        else -> ObsidianColors.TextMuted.copy(alpha = 0.45f)
                    }
                    val valueColor = when {
                        bar.isZero -> ObsidianColors.TextMuted.copy(alpha = 0.6f)
                        bar.isCurrentWeek -> ObsidianColors.TextPrimary
                        else -> ObsidianColors.TextSecondary
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = bar.valueText,
                            style = TabularNumericStyle.copy(
                                fontSize = 11.sp,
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
                                    .height(bar.heightDp.dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = bar.weekLabel,
                            style = TabularNumericStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = if (bar.isCurrentWeek) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (bar.isCurrentWeek) ObsidianColors.TextPrimary else ObsidianColors.TextMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
