package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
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
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import java.util.Locale
import kotlin.math.roundToInt

open class PpluStreakWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_EXPRESS, SIZE_SQUARE, SIZE_STANDARD, SIZE_LARGE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val fallbackLoadedAtMs = System.currentTimeMillis()
        val fallbackSummary = WidgetSummaryLoader.load(context, fallbackLoadedAtMs)

        provideContent {
            val prefs = currentState<Preferences>()
            val stateUpdatedAtMs = prefs[WidgetStateKeys.UPDATED_AT_MS] ?: 0L
            val stateJson = prefs[WidgetStateKeys.SUMMARY_JSON]
            val summary = remember(stateUpdatedAtMs, stateJson) {
                selectLatestSummary(
                    stateSummaryJson = stateJson,
                    stateUpdatedAtMs = stateUpdatedAtMs,
                    fallbackSummary = fallbackSummary,
                    fallbackLoadedAtMs = fallbackLoadedAtMs
                )
            }
            val size = LocalSize.current
            when {
                size.height < 105.dp -> ExpressBarLayout(context = context, summary = summary)
                size.width < 205.dp -> SquareFlameLayout(context = context, summary = summary)
                size.height < 195.dp -> StandardCardLayout(context = context, summary = summary)
                else -> LargeDashboardLayout(context = context, summary = summary)
            }
        }
    }

    companion object {
        private val SIZE_EXPRESS = DpSize(240.dp, 56.dp)
        private val SIZE_SQUARE = DpSize(140.dp, 140.dp)
        private val SIZE_STANDARD = DpSize(240.dp, 130.dp)
        private val SIZE_LARGE = DpSize(240.dp, 210.dp)
    }
}

private data class WidgetVisualTokens(
    val flameRes: Int,
    val streakAccent: Color,
    val statusColor: Color,
    val statusShort: String,
    val statusLong: String,
    val ctaBg: Int,
    val ctaTextColor: Color,
    val ctaCompact: String,
    val ctaStandard: String
)

private fun resolveVisualTokens(summary: WidgetDashboardSummary): WidgetVisualTokens {
    val flameRes = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> R.drawable.ic_widget_flame_active
        StreakStatus.AT_RISK -> R.drawable.ic_widget_flame_risk
        StreakStatus.INACTIVE -> R.drawable.ic_widget_flame_off
    }
    val streakAccent = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> Color(0xFFFFB703)
        StreakStatus.AT_RISK -> Color(0xFFFCD34D)
        StreakStatus.INACTIVE -> Color(0xFF94A3B8)
    }
    val statusColor = when (summary.streakStatus) {
        StreakStatus.SECURED_THIS_WEEK -> Color(0xFF6EE7B7)
        StreakStatus.AT_RISK -> Color(0xFFFBBF24)
        StreakStatus.INACTIVE -> Color(0xFF94A3B8)
    }
    val statusShort = when {
        summary.isSessionInProgress -> "Séance active"
        summary.streakStatus == StreakStatus.SECURED_THIS_WEEK -> "Série en feu !"
        summary.streakStatus == StreakStatus.AT_RISK -> "Flamme en jeu !"
        else -> "Lance ta série !"
    }
    val statusLong = when {
        summary.isSessionInProgress ->
            "${summary.nextWorkoutShortTab} en cours • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
        summary.streakStatus == StreakStatus.SECURED_THIS_WEEK -> "Série sécurisée cette semaine"
        summary.streakStatus == StreakStatus.AT_RISK -> "1 séance pour garder ta flamme"
        else -> "Démarre ta 1re séance"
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
    val ctaCompact = if (summary.isSessionInProgress) {
        "${summary.nextWorkoutShortTab} ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    } else {
        "${summary.nextWorkoutShortTab} →"
    }
    val ctaStandard = if (summary.isSessionInProgress) {
        "Reprendre ${summary.nextWorkoutShortTab} • ${summary.inProgressDoneSets}/${summary.inProgressTotalSets}"
    } else {
        "Prochaine : ${summary.nextWorkoutShortTab} →"
    }
    return WidgetVisualTokens(
        flameRes = flameRes,
        streakAccent = streakAccent,
        statusColor = statusColor,
        statusShort = statusShort,
        statusLong = statusLong,
        ctaBg = ctaBg,
        ctaTextColor = ctaTextColor,
        ctaCompact = ctaCompact,
        ctaStandard = ctaStandard
    )
}

/**
 * Format C (4x1) — Barre Express compacte sur une ligne.
 */
@Composable
private fun ExpressBarLayout(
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
                    text = "${summary.sessionsThisWeek}/4 sem.",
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
                val letters = listOf("P", "P", "L", "U")
                letters.forEachIndexed { idx, letter ->
                    val isDone = idx in summary.completedWorkoutIndicesThisWeek
                    val isNext = idx == summary.nextWorkoutIdx
                    val pillBg = when {
                        isDone -> R.drawable.widget_pill_done
                        isNext -> R.drawable.widget_pill_next
                        else -> R.drawable.widget_pill_idle
                    }
                    val pillColor = when {
                        isDone -> Color(0xFF6EE7B7)
                        isNext -> Color(0xFFC4B5FD)
                        else -> Color(0xFF64748B)
                    }
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(ImageProvider(pillBg))
                            .clickable(actionStartActivity(MainActivity.createOpenWorkoutIntent(context, idx)))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            style = TextStyle(
                                color = ColorProvider(pillColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    if (idx < letters.lastIndex) {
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
private fun SquareFlameLayout(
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
                Text(
                    text = "PPLU",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF94A3B8)),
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
                        text = "${summary.sessionsThisWeek}/4",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFE2E8F0)),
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

/**
 * Format D (4x2) — Standard « Streak & Rotation ».
 */
@Composable
private fun StandardCardLayout(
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
private fun LargeDashboardLayout(
    context: Context,
    summary: WidgetDashboardSummary
) {
    val tokens = resolveVisualTokens(summary)
    val ctaIntent = MainActivity.createOpenWorkoutIntent(context, summary.nextWorkoutIdx)
    val tonnageLabel = formatWidgetTonnage(summary.volume7DaysKg)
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
            // En-tête Flamme + Tonnage 7J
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

            // Bandeau 7 jours L -> D façon Duolingo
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

            // 4 pastilles PUSH / PULL / LEGS / UPPER
            WorkoutPillsRow(context = context, summary = summary)

            Spacer(modifier = GlanceModifier.height(10.dp))

            // Carte CTA prochaine séance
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
private fun WorkoutPillsRow(
    context: Context,
    summary: WidgetDashboardSummary
) {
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
            val pillText = if (isDone) "✓ ${workout.shortTab}" else workout.shortTab
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(ImageProvider(pillBg))
                    .clickable(actionStartActivity(MainActivity.createOpenWorkoutIntent(context, idx)))
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pillText,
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
}

private fun formatWidgetTonnage(volumeKg: Double): String {
    if (volumeKg <= 0.0) return "0 kg"
    return if (volumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", volumeKg / 1000.0)
    } else {
        "${volumeKg.roundToInt()} kg"
    }
}
