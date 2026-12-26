package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.ui.theme.ObsidianColors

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
                            color = ColorProvider(ObsidianColors.TextPrimary),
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
                                color = ColorProvider(ObsidianColors.TextSecondary),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = tonnageLabel,
                            style = TextStyle(
                                color = ColorProvider(ObsidianColors.PrimaryLight),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            WidgetWeekdaysStrip(summary = summary)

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
