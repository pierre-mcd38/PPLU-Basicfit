package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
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
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class PpluStreakWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val summary = withContext(Dispatchers.IO) {
            val app = context.applicationContext as PpluApplication
            val snapshot = app.container.repository.getSnapshot()
            val deload = app.container.preferencesStore.deloadConfig.first()
            WorkoutAnalyticsEngine.computeWidgetSummary(
                snapshot = snapshot,
                nowMs = System.currentTimeMillis(),
                deload = deload
            )
        }

        provideContent {
            PpluStreakWidgetContent(
                context = context,
                summary = summary
            )
        }
    }
}

@Composable
private fun PpluStreakWidgetContent(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val flameRes = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> R.drawable.ic_widget_flame_active
        StreakStatus.AT_RISK -> R.drawable.ic_widget_flame_risk
        StreakStatus.INACTIVE -> R.drawable.ic_widget_flame_off
    }

    val streakHeadline = when {
        summary.streakWeeks > 0 -> "${summary.streakWeeks} sem."
        else -> "0 sem."
    }

    val streakAccent = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> Color(0xFFFFB703)
        StreakStatus.AT_RISK -> Color(0xFFFCD34D)
        StreakStatus.INACTIVE -> Color(0xFF94A3B8)
    }

    val statusText = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> "Série sécurisée !"
        StreakStatus.AT_RISK -> "À faire cette semaine"
        StreakStatus.INACTIVE -> "Lance ta série !"
    }

    val statusColor = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> Color(0xFF6EE7B7)
        StreakStatus.AT_RISK -> Color(0xFFFCD34D)
        StreakStatus.INACTIVE -> Color(0xFF94A3B8)
    }

    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)
    val ctaLabel = if (summary.isSessionInProgress) {
        "Reprendre ${summary.nextWorkoutShortTab} • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    } else {
        "Prochaine : ${summary.nextWorkoutShortTab} →"
    }
    val ctaBg = if (summary.isSessionInProgress) {
        R.drawable.widget_cta_active
    } else {
        R.drawable.widget_cta_primary
    }
    val ctaTextColor = if (summary.isSessionInProgress) {
        Color(0xFF6EE7B7)
    } else {
        Color.White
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
            // En-tête Streak style Duolingo
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(flameRes),
                    contentDescription = "Streak",
                    modifier = GlanceModifier.size(28.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = streakHeadline,
                        style = TextStyle(
                            color = ColorProvider(streakAccent),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = ColorProvider(statusColor),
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
                        text = "${summary.sessionsThisWeek}/4",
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

            // 4 pastilles hebdomadaires PUSH / PULL / LEGS / UPPER
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                PpluProgram.workouts.forEachIndexed { idx, workout ->
                    val isDone = idx in summary.completedWorkoutIndicesThisWeek
                    val isNext = idx == summary.nextWorkoutIdx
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
                    val openTabIntent = MainActivity.createOpenWorkoutIntent(context, idx)
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(ImageProvider(pillBg))
                            .clickable(actionStartActivity(openTabIntent))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = workout.shortTab,
                            style = TextStyle(
                                color = ColorProvider(pillColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    if (idx < PpluProgram.workouts.lastIndex) {
                        Spacer(modifier = GlanceModifier.width(5.dp))
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            // Bouton d'action directe vers la prochaine séance ou la séance en cours
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(ctaBg))
                    .clickable(actionStartActivity(ctaIntent))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ctaLabel,
                    style = TextStyle(
                        color = ColorProvider(ctaTextColor),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
