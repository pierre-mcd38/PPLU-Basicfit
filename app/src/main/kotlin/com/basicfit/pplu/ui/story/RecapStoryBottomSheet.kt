package com.basicfit.pplu.ui.story

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.share.StoryCardRenderer
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecapStoryBottomSheet(
    log: WorkoutSessionLog,
    streakWeeks: Int,
    isJustArchived: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isSharing by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uiModel = remember(log, isJustArchived) {
        buildRecapSheetUiModel(log, isJustArchived)
    }
    val victoryUi = remember(log, streakWeeks, isJustArchived) {
        buildRecapVictoryUiModel(log, streakWeeks, isJustArchived)
    }

    val badgeScale = remember(log.id) { Animatable(if (victoryUi.showCelebration) 0.85f else 1f) }
    LaunchedEffect(log.id, victoryUi.showCelebration) {
        if (victoryUi.showCelebration) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            badgeScale.animateTo(1.05f, tween(160))
            badgeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, log, streakWeeks) {
        value = withContext(Dispatchers.Default) {
            StoryCardRenderer.renderPostSessionRecapBitmap(log, streakWeeks).asImageBitmap()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianColors.Surface,
        contentColor = ObsidianColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val hasPr = log.prCount > 0
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (hasPr) ObsidianColors.SuccessContainer else ObsidianColors.PrimaryContainer,
                border = BorderStroke(
                    1.dp,
                    if (hasPr) ObsidianColors.Success.copy(alpha = 0.55f) else ObsidianColors.Primary.copy(alpha = 0.45f)
                ),
                modifier = Modifier.graphicsLayer {
                    scaleX = badgeScale.value
                    scaleY = badgeScale.value
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (hasPr) Icons.Rounded.EmojiEvents else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (hasPr) ObsidianColors.SuccessLight else ObsidianColors.PrimaryLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = victoryUi.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasPr) ObsidianColors.SuccessLight else ObsidianColors.PrimaryLight
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = victoryUi.headline,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = ObsidianColors.TextPrimary
                )
                Text(
                    text = uiModel.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                victoryUi.stats.forEach { stat ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianColors.SurfaceVariant,
                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stat.value,
                                style = TabularNumericStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ObsidianColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (victoryUi.prHighlights.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianColors.SuccessContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = ObsidianColors.SuccessLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Records du jour",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = ObsidianColors.SuccessLight
                            )
                        }
                        victoryUi.prHighlights.take(4).forEach { pr ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pr.exerciseName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = pr.bestSetLabel,
                                    style = TabularNumericStyle.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.SuccessLight
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                shape = RoundedCornerShape(16.dp),
                color = ObsidianColors.Background,
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Aperçu Story Recap 9:16",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(44.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = ObsidianColors.PrimaryLight
                            )
                            Text(
                                text = "Génération du recap...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianColors.TextMuted
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.75f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                ) {
                    Text("Fermer", color = ObsidianColors.TextSecondary, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        if (!isSharing) {
                            isSharing = true
                            scope.launch {
                                try {
                                    val intent = withContext(Dispatchers.IO) {
                                        StoryCardRenderer.buildPostSessionRecapShareIntent(
                                            context = context,
                                            log = log,
                                            streakWeeks = streakWeeks
                                        )
                                    }
                                    context.startActivity(intent)
                                } finally {
                                    isSharing = false
                                }
                            }
                        }
                    },
                    enabled = !isSharing,
                    modifier = Modifier.weight(1.25f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianColors.Primary,
                        contentColor = ObsidianColors.OnAccent
                    )
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianColors.OnAccent
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Préparation...", fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Partager en Story", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
