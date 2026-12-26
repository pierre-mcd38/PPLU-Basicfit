package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.PlateCalculationResult
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.PlateColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlateResultCard(result: PlateCalculationResult) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianColors.SurfaceVariant,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (result.isBarOnly) {
                Text(
                    text = "Barre à vide — aucun disque à ajouter",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.TextSecondary
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${PlateCalculator.formatPreciseWeight(result.loadPerSideKg)} kg / côté",
                        style = TabularNumericStyle.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianColors.PrimaryLight
                        )
                    )
                    Text(
                        text = "Total : ${PlateCalculator.formatPreciseWeight(result.achievableTotalKg)} kg",
                        style = TabularNumericStyle.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianColors.TextSecondary
                        )
                    )
                }

                // Schéma visuel d'un manchon de barre
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianColors.Background.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ObsidianColors.TextMuted.copy(alpha = 0.7f))
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ObsidianColors.TextSecondary)
                    )

                    result.platesPerSide.forEach { stack ->
                        val style = plateVisualStyle(stack.plateKg)
                        repeat(stack.countPerSide) {
                            Box(
                                modifier = Modifier
                                    .width(style.width)
                                    .height(style.height)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(style.color)
                                    .border(
                                        1.dp,
                                        ObsidianColors.OnAccent.copy(alpha = 0.25f),
                                        RoundedCornerShape(5.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = PlateCalculator.formatPreciseWeight(stack.plateKg),
                                    style = TabularNumericStyle.copy(
                                        fontSize = if (stack.plateKg >= 10.0) 10.sp else 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = style.textColor
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ObsidianColors.TextMuted.copy(alpha = 0.55f))
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result.platesPerSide.forEach { stack ->
                        val style = plateVisualStyle(stack.plateKg)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.Background.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(style.color)
                                )
                                Text(
                                    text = "${stack.countPerSide} × ${PlateCalculator.formatPreciseWeight(stack.plateKg)} kg",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                if (result.remainderTotalKg >= 0.01) {
                    Text(
                        text = "Charge exacte non atteignable • manque ${PlateCalculator.formatPreciseWeight(result.remainderTotalKg)} kg au total (plus petit disque : 1,25 kg/côté)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.WarningLight
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlateAdjustButton(
    label: String,
    contentDescription: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (accent) ObsidianColors.PrimaryContainer else ObsidianColors.Background.copy(alpha = 0.7f),
        border = BorderStroke(
            1.dp,
            if (accent) ObsidianColors.Primary.copy(alpha = 0.5f) else ObsidianColors.OutlineSubtle
        ),
        modifier = Modifier
            .height(48.dp)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TabularNumericStyle.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (accent) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary
                )
            )
        }
    }
}

private data class PlateVisualStyle(
    val color: Color,
    val textColor: Color,
    val width: Dp,
    val height: Dp
)

private fun plateVisualStyle(plateKg: Double): PlateVisualStyle = when {
    plateKg >= 24.5 -> PlateVisualStyle(PlateColors.Plate25, PlateColors.OnDarkPlate, 28.dp, 62.dp)
    plateKg >= 19.5 -> PlateVisualStyle(PlateColors.Plate20, PlateColors.OnDarkPlate, 26.dp, 58.dp)
    plateKg >= 14.5 -> PlateVisualStyle(PlateColors.Plate15, PlateColors.OnLightPlate, 24.dp, 52.dp)
    plateKg >= 9.5 -> PlateVisualStyle(PlateColors.Plate10, PlateColors.OnDarkPlate, 22.dp, 46.dp)
    plateKg >= 4.5 -> PlateVisualStyle(PlateColors.Plate5, PlateColors.OnLightPlate, 20.dp, 38.dp)
    plateKg >= 2.0 -> PlateVisualStyle(PlateColors.Plate2_5, PlateColors.OnDarkPlate, 22.dp, 32.dp)
    else -> PlateVisualStyle(PlateColors.Plate1_25, PlateColors.OnLightPlate, 24.dp, 26.dp)
}
