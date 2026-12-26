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
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors

/**
 * Format C (4x1) — Barre Express compacte sur une ligne.
 */
@Composable
internal fun ExpressBarLayout(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val tokens = resolveVisualTokens(summary)
    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_obsidian))
            .clickable(actionStartActivity(ctaIntent))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(tokens.flameRes),
                contentDescription = "Streak",
                modifier = GlanceModifier.size(26.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Column {
                Text(
                    text = "${summary.streakWeeks} sem.",
                    style = TextStyle(
                        color = ColorProvider(tokens.streakAccent),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = "${summary.sessionsThisWeek}/${summary.weeklySessionsTarget.coerceAtLeast(1)} sem.",
                    style = TextStyle(
                        color = ColorProvider(tokens.statusColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeProgram = TrainingProgram.fromId(summary.activeProgramId)
                val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
                programIndices.forEachIndexed { pos, globalIdx ->
                    val workout = PpluProgram.workoutAt(globalIdx) ?: return@forEachIndexed
                    val code = workout.compactCode.ifBlank { workout.shortTab.take(2) }
                    val isDone = globalIdx in summary.completedWorkoutIndicesThisWeek
                    val isNext = globalIdx == summary.nextWorkoutIdx
                    val pillBg = when {
                        isDone -> R.drawable.widget_pill_done
                        isNext -> R.drawable.widget_pill_next
                        else -> R.drawable.widget_pill_idle
                    }
                    val pillColor = when {
                        isDone -> ObsidianColors.SuccessLight
                        isNext -> ObsidianColors.PrimaryLight
                        else -> ObsidianColors.TextMuted
                    }
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(ImageProvider(pillBg))
                            .clickable(actionStartActivity(MainActivity.createOpenWorkoutIntent(context, globalIdx)))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = code,
                            style = TextStyle(
                                color = ColorProvider(pillColor),
                                fontSize = if (code.length > 1) 9.sp else 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    if (pos < programIndices.lastIndex) {
                        Spacer(modifier = GlanceModifier.width(4.dp))
                    }
                }
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(tokens.ctaBg))
                    .clickable(actionStartActivity(ctaIntent))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tokens.ctaCompact,
                    style = TextStyle(
                        color = ColorProvider(tokens.ctaTextColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Format A (2x2) — Carré « Flamme Streak » style Duolingo.
 */
@Composable
internal fun SquareFlameLayout(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val tokens = resolveVisualTokens(summary)
    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)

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
                val activeProgram = TrainingProgram.fromId(summary.activeProgramId)
                Text(
                    text = activeProgram.shortBadge,
                    style = TextStyle(
                        color = ColorProvider(ObsidianColors.TextSecondary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                    maxLines = 1
                )
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_card_surface))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${summary.sessionsThisWeek}/${summary.weeklySessionsTarget.coerceAtLeast(1)}",
                        style = TextStyle(
                            color = ColorProvider(ObsidianColors.TextPrimary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Column(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                ) {
                    Image(
                        provider = ImageProvider(tokens.flameRes),
                        contentDescription = "Streak",
                        modifier = GlanceModifier.size(34.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "${summary.streakWeeks}",
                        style = TextStyle(
                            color = ColorProvider(tokens.streakAccent),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Text(
                    text = tokens.statusShort,
                    style = TextStyle(
                        color = ColorProvider(tokens.statusColor),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(tokens.ctaBg))
                    .clickable(actionStartActivity(ctaIntent))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tokens.ctaCompact,
                    style = TextStyle(
                        color = ColorProvider(tokens.ctaTextColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
