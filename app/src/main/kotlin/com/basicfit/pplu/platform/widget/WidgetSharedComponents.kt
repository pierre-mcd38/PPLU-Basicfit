package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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

@Composable
internal fun WidgetWeekdaysStrip(summary: WidgetDashboardSummary) {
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
                val labelColor = if (isToday) ObsidianColors.TextPrimary else ObsidianColors.TextMuted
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
                                color = ColorProvider(ObsidianColors.Background),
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
                isDone -> ObsidianColors.SuccessLight
                isNext -> ObsidianColors.PrimaryLight
                else -> ObsidianColors.TextMuted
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
