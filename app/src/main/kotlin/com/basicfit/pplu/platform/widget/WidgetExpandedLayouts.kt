package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram

/**
 * Format D (4x2) — Standard « Streak & Rotation ».
 */
@Composable
internal fun StandardCardLayout(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val tokens = resolveVisualTokens(summary)
    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)
    val weekLabel = if (summary.streakWeeks > 1) {
        "${summary.streakWeeks} semaines"
    } else {
        "${summary.streakWeeks} semaine"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_obsidian))
            .clickable(actionStartActivity(ctaIntent))
            .padding(12.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(tokens.flameRes),
                    contentDescription = "Streak",
                    modifier = GlanceModifier.size(30.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = weekLabel,
                        style = TextStyle(
                            color = ColorProvider(tokens.streakAccent),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = tokens.statusLong,
                        style = TextStyle(
                            color = ColorProvider(tokens.statusColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_card_surface))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${summary.sessionsThisWeek}/${summary.weeklySessionsTarget.coerceAtLeast(1)}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFF1F5F9)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            WorkoutPillsRow(context = context, summary = summary)

            Spacer(modifier = GlanceModifier.height(10.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(tokens.ctaBg))
                    .clickable(actionStartActivity(ctaIntent))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tokens.ctaStandard,
                    style = TextStyle(
                        color = ColorProvider(tokens.ctaTextColor),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Format E (4x3) — Grand « QG Semaine & Streak » façon Duolingo.
 */
@Composable
internal fun LargeDashboardLayout(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val tokens = resolveVisualTokens(summary)
    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)
    val tonnageLabel = MetricFormatters.formatTonnage(summary.volume7DaysKg)
    val ctaEyebrow = if (summary.isSessionInProgress) "Séance en cours" else "Prochaine séance"
    val ctaDetail = if (summary.isSessionInProgress) {
        "${summary.nextWorkoutShortTab} • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets} séries"
    } else if (summary.nextWorkoutSubTab.isNotBlank()) {
        "${summary.nextWorkoutShortTab} • ${summary.nextWorkoutSubTab}"
    } else {
        summary.nextWorkoutShortTab
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_obsidian))
            .clickable(actionStartActivity(ctaIntent))
            .padding(14.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(tokens.flameRes),
                    contentDescription = "Streak",
                    modifier = GlanceModifier.size(34.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "${summary.streakWeeks} sem. de série",
                        style = TextStyle(
                            color = ColorProvider(tokens.streakAccent),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = tokens.statusLong,
                        style = TextStyle(
                            color = ColorProvider(tokens.statusColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_card_surface))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.Horizontal.End) {
                        Text(
                            text = "7J",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF94A3B8)),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = tonnageLabel,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFF59E0B)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(R.drawable.widget_card_surface))
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dayLabels = listOf("L", "M", "M", "J", "V", "S", "D")
                    dayLabels.forEachIndexed { idx, dayLbl ->
                        val dayIso = idx + 1
                        val trained = dayIso in summary.trainedWeekdaysThisWeek
                        val isToday = dayIso == summary.todayDayOfWeekIso
                        val circleBg = when {
                            trained -> R.drawable.widget_day_done
                            isToday -> R.drawable.widget_day_today
                            else -> R.drawable.widget_day_idle
                        }
                        val labelColor = if (isToday) Color(0xFFE2E8F0) else Color(0xFF64748B)
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                        ) {
                            Text(
                                text = dayLbl,
                                style = TextStyle(
                                    color = ColorProvider(labelColor),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            Box(
                                modifier = GlanceModifier
                                    .size(26.dp)
                                    .background(ImageProvider(circleBg)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (trained) "✓" else "",
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xFF090B10)),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            WorkoutPillsRow(context = context, summary = summary)

            Spacer(modifier = GlanceModifier.height(10.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(tokens.ctaBg))
                    .clickable(actionStartActivity(ctaIntent))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = ctaEyebrow,
                            style = TextStyle(
                                color = ColorProvider(tokens.ctaTextColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = ctaDetail,
                            style = TextStyle(
                                color = ColorProvider(tokens.ctaTextColor),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "→",
                        style = TextStyle(
                            color = ColorProvider(tokens.ctaTextColor),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun WorkoutPillsRow(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val activeProgram = TrainingProgram.fromId(summary.activeProgramId)
    val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        programIndices.forEachIndexed { pos, globalIdx ->
            val workout = PpluProgram.workoutAt(globalIdx) ?: return@forEachIndexed
            val isDone = globalIdx in summary.completedWorkoutIndicesThisWeek
            val isNext = globalIdx == summary.nextWorkoutIdx
            val pillBg = when {
                isDone -> R.drawable.widget_pill_done
                isNext -> R.drawable.widget_pill_next
                else -> R.drawable.widget_pill_idle
            }
            val pillColor = when {
                isDone -> Color(0xFF6EE7B7)
                isNext -> Color(0xFFB5ADFF)
                else -> Color(0xFF64748B)
            }
            val pillLabel = workout.displayWidgetLabel()
            val pillText = if (isDone) "✓ $pillLabel" else pillLabel
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(ImageProvider(pillBg))
                    .clickable(actionStartActivity(MainActivity.createOpenWorkoutIntent(context, globalIdx)))
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pillText,
                    style = TextStyle(
                        color = ColorProvider(pillColor),
                        fontSize = if (programIndices.size >= 5) 9.sp else 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            if (pos < programIndices.lastIndex) {
                Spacer(modifier = GlanceModifier.width(5.dp))
            }
        }
    }
}
