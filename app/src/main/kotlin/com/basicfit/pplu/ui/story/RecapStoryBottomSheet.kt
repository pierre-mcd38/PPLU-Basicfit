package com.basicfit.pplu.ui.story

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.share.StoryCardRenderer
import com.basicfit.pplu.ui.theme.ObsidianColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecapStoryBottomSheet(
    log: WorkoutSessionLog,
    streakWeeks: Int,
    isJustArchived: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSharing by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val workoutShortTab = PpluProgram.workoutAt(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val logProgram = PpluProgram.programForWorkoutIdx(log.workoutIdx)

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, log, streakWeeks) {
        value = withContext(Dispatchers.Default) {
            StoryCardRenderer.renderPostSessionRecapBitmap(log, streakWeeks).asImageBitmap()
        }
    }

    val summarySubtitle = remember(log, logProgram) {
        val parts = buildList {
            add(logProgram.shortBadge)
            log.durationMin?.takeIf { it > 0 }?.let { add("$it min") }
            if (log.totalVolumeKg > 0.0) {
                val vol = if (log.totalVolumeKg >= 1000.0) {
                    String.format(Locale.FRANCE, "%.1f t", log.totalVolumeKg / 1000.0)
                } else {
                    "${log.totalVolumeKg.roundToInt()} kg"
                }
                add(vol)
            }
            add("${log.completedSets}/${log.totalSets} séries")
            if (log.prCount > 0) add("${log.prCount} PR")
        }
        parts.joinToString(" • ")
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isJustArchived) "Séance $workoutShortTab archivée !" else "Recap $workoutShortTab • ${log.dateLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = ObsidianColors.TextPrimary
                )
                Text(
                    text = summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp),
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
                        Text(
                            text = "Génération du recap...",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted,
                            modifier = Modifier.padding(48.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.75f).height(46.dp),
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
                    modifier = Modifier.weight(1.25f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianColors.Success,
                        contentColor = ObsidianColors.Background
                    )
                ) {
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
