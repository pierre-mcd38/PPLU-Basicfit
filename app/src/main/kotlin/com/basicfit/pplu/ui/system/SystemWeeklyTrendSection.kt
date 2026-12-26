package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import java.util.Locale
import kotlin.math.roundToInt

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
                            .heightIn(min = 48.dp)
                            .semantics {
                                role = Role.Tab
                                this.selected = isSelected
                            }
                            .clickable { selectedMetric = metric }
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
                "Moy. ${MetricFormatters.formatTonnage(avg)}/sem."
            }
            val totalLabel = if (selectedMetric == WeeklyTrendMetric.SESSIONS) {
                "${weeklyTrend.sumOf { it.sessionsCount }} séances sur 8 sem."
            } else {
                MetricFormatters.formatTonnage(weeklyTrend.sumOf { it.totalVolumeKg }) + " total"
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
                        bucket.isCurrentWeek -> ObsidianColors.Primary
                        else -> ObsidianColors.Primary.copy(alpha = 0.55f)
                    }
                    val valueColor = when {
                        rawValue <= 0.0 -> ObsidianColors.TextMuted.copy(alpha = 0.6f)
                        bucket.isCurrentWeek -> ObsidianColors.PrimaryLight
                        else -> ObsidianColors.TextSecondary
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
                                color = if (bucket.isCurrentWeek) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
