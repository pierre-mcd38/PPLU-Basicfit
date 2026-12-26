package com.basicfit.pplu.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.rounded.Collections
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.share.StoryCardRenderer
import com.basicfit.pplu.ui.theme.ObsidianColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryPreviewBottomSheet(
    snapshot: BackupSnapshot,
    initialWorkoutIdx: Int,
    activeProgram: TrainingProgram = PpluProgram.programForWorkoutIdx(initialWorkoutIdx),
    streakWeeks: Int = 0,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val programIndices = remember(activeProgram) { PpluProgram.workoutIndicesFor(activeProgram) }
    var selectedWorkoutIdx by remember(activeProgram, initialWorkoutIdx) {
        mutableIntStateOf(
            if (initialWorkoutIdx in programIndices) initialWorkoutIdx else programIndices.first()
        )
    }
    var isRecapMode by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val uiModel = remember(snapshot, activeProgram, selectedWorkoutIdx, isRecapMode, isSharing) {
        buildStoryPreviewUiModel(
            snapshot = snapshot,
            activeProgram = activeProgram,
            selectedWorkoutIdx = selectedWorkoutIdx,
            isRecapMode = isRecapMode,
            isSharing = isSharing
        )
    }
    val latestLogForWorkout = uiModel.latestLogForWorkout

    val previewBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        snapshot,
        selectedWorkoutIdx,
        isRecapMode,
        latestLogForWorkout,
        streakWeeks
    ) {
        value = withContext(Dispatchers.Default) {
            if (isRecapMode) {
                latestLogForWorkout?.let {
                    StoryCardRenderer.renderPostSessionRecapBitmap(it, streakWeeks).asImageBitmap()
                }
            } else {
                StoryCardRenderer.renderWorkoutBitmap(snapshot, selectedWorkoutIdx).asImageBitmap()
            }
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = uiModel.sheetTitle,
                style = MaterialTheme.typography.titleMedium,
                color = ObsidianColors.TextPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianColors.SurfaceVariant)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Fiche séance", true to "Recap dernière").forEach { (recap, label) ->
                    val active = isRecapMode == recap
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) ObsidianColors.SurfaceHighest else Color.Transparent)
                            .semantics {
                                role = Role.Tab
                                selected = active
                            }
                            .clickable { isRecapMode = recap }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) ObsidianColors.TextPrimary else ObsidianColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val tabsScrollModifier = if (uiModel.useScrollableTabs) {
                Modifier.horizontalScroll(rememberScrollState())
            } else {
                Modifier
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianColors.SurfaceVariant)
                    .then(tabsScrollModifier)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                programIndices.forEach { globalIdx ->
                    val w = PpluProgram.workoutAt(globalIdx) ?: return@forEach
                    val active = globalIdx == selectedWorkoutIdx
                    Box(
                        modifier = Modifier
                            .then(if (programIndices.size <= 4) Modifier.weight(1f) else Modifier)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) ObsidianColors.SurfaceHighest else Color.Transparent)
                            .semantics {
                                role = Role.Tab
                                selected = active
                            }
                            .clickable { selectedWorkoutIdx = globalIdx }
                            .then(if (programIndices.size > 4) Modifier.padding(horizontal = 12.dp, vertical = 8.dp) else Modifier.padding(vertical = 8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = w.shortTab,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) ObsidianColors.TextPrimary else ObsidianColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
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
                            contentDescription = "Aperçu fiche Story 9:16",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else if (isRecapMode && latestLogForWorkout == null) {
                        Text(
                            text = uiModel.emptyRecapMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted,
                            modifier = Modifier.padding(36.dp)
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
                                text = "Génération de l'aperçu...",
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
                Button(
                    onClick = {
                        if (!isSharing) {
                            isSharing = true
                            scope.launch {
                                try {
                                    val intent = withContext(Dispatchers.IO) {
                                        if (isRecapMode) {
                                            latestLogForWorkout?.let {
                                                StoryCardRenderer.buildPostSessionRecapShareIntent(
                                                    context = context,
                                                    log = it,
                                                    streakWeeks = streakWeeks
                                                )
                                            }
                                        } else {
                                            StoryCardRenderer.buildSingleWorkoutShareIntent(
                                                context,
                                                snapshot,
                                                selectedWorkoutIdx
                                            )
                                        }
                                    }
                                    if (intent != null) context.startActivity(intent)
                                } finally {
                                    isSharing = false
                                }
                            }
                        }
                    },
                    enabled = uiModel.canSharePrimary,
                    modifier = Modifier.weight(1f).height(48.dp),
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
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            "Préparation...",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            uiModel.primaryShareLabel,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (!isSharing) {
                            isSharing = true
                            scope.launch {
                                try {
                                    val intent = withContext(Dispatchers.IO) {
                                        StoryCardRenderer.buildAllWorkoutStoriesShareIntent(
                                            context = context,
                                            snapshot = snapshot,
                                            activeProgram = activeProgram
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
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            "Préparation...",
                            color = ObsidianColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = ObsidianColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            uiModel.packShareLabel,
                            color = ObsidianColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
