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
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.ui.theme.ObsidianColors

@Composable
internal fun WidgetWeekdaysStrip(summary: WidgetDashboardSummary) {
    val weekdays = buildWidgetWeekdays(summary)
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
            weekdays.forEach { day ->
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                ) {
                    Text(
                        text = day.label,
                        style = TextStyle(
                            color = ColorProvider(day.labelColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .background(ImageProvider(day.circleBgRes)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.checkMark,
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
    val pills = buildWidgetWorkoutPills(summary)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        pills.forEachIndexed { pos, pill ->
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(ImageProvider(pill.bgRes))
                    .clickable(actionStartActivity(MainActivity.createOpenWorkoutIntent(context, pill.globalIdx)))
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pill.standardText,
                    style = TextStyle(
                        color = ColorProvider(pill.textColor),
                        fontSize = pill.standardFontSp.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            if (pos < pills.lastIndex) {
                Spacer(modifier = GlanceModifier.width(5.dp))
            }
        }
    }
}
