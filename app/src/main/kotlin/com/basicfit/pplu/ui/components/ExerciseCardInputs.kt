package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlinx.coroutines.delay

@Composable
internal fun SetInputRow(
    identityKey: String,
    setNumber: Int,
    lastHint: String?,
    kgValue: String,
    repsValue: String,
    kgPlaceholder: String,
    repsPlaceholder: String,
    weightStepKg: Double,
    isDone: Boolean,
    onKgChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onStepKg: (String) -> Unit,
    onStepReps: (String) -> Unit,
    onToggleDone: () -> Unit
) {
    var localKg by remember(identityKey) { mutableStateOf(kgValue) }
    var localReps by remember(identityKey) { mutableStateOf(repsValue) }
    var pendingStepKg by remember(identityKey) { mutableStateOf<String?>(null) }
    var pendingStepReps by remember(identityKey) { mutableStateOf<String?>(null) }
    var kgFocused by remember(identityKey) { mutableStateOf(false) }
    var repsFocused by remember(identityKey) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(kgValue, kgFocused) {
        if (!kgFocused) {
            if (pendingStepKg != null) {
                if (kgValue == pendingStepKg) {
                    pendingStepKg = null
                }
            } else if (kgValue != localKg) {
                localKg = kgValue
            }
        }
    }
    LaunchedEffect(pendingStepKg) {
        if (pendingStepKg != null) {
            delay(600L)
            pendingStepKg = null
        }
    }

    LaunchedEffect(repsValue, repsFocused) {
        if (!repsFocused) {
            if (pendingStepReps != null) {
                if (repsValue == pendingStepReps) {
                    pendingStepReps = null
                }
            } else if (repsValue != localReps) {
                localReps = repsValue
            }
        }
    }
    LaunchedEffect(pendingStepReps) {
        if (pendingStepReps != null) {
            delay(600L)
            pendingStepReps = null
        }
    }

    val rowBg by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.SuccessContainer.copy(alpha = 0.45f) else ObsidianColors.SurfaceVariant.copy(alpha = 0.6f),
        label = "setRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.Success.copy(alpha = 0.5f) else ObsidianColors.OutlineSubtle,
        label = "setRowBorder"
    )
    val checkBg by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.Success else ObsidianColors.SurfaceHighest,
        label = "checkBg"
    )

    fun stepKg(delta: Double) {
        val next = SetValidationEngine.stepWeightValue(localKg, kgPlaceholder, delta)
        localKg = next
        pendingStepKg = next
        focusManager.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onStepKg(next)
    }

    fun stepReps(delta: Int) {
        val next = SetValidationEngine.stepRepsValue(localReps, repsPlaceholder, delta)
        localReps = next
        pendingStepReps = next
        focusManager.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onStepReps(next)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "S$setNumber",
                    style = TabularNumericStyle.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDone) ObsidianColors.SuccessLight else ObsidianColors.TextPrimary
                    )
                )
                if (lastHint != null) {
                    Text(
                        text = "Dern. $lastHint",
                        style = TabularNumericStyle.copy(
                            fontSize = 11.sp,
                            color = ObsidianColors.TextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StepperNumericInput(
                    value = localKg,
                    placeholder = kgPlaceholder,
                    unitLabel = "kg",
                    keyboardType = KeyboardType.Decimal,
                    maxLength = 7,
                    onValueChange = { next ->
                        pendingStepKg = null
                        localKg = next
                        onKgChange(next)
                    },
                    onFocusChanged = { kgFocused = it },
                    onDecrement = { stepKg(-weightStepKg) },
                    onIncrement = { stepKg(weightStepKg) },
                    modifier = Modifier.weight(1.22f)
                )

                StepperNumericInput(
                    value = localReps,
                    placeholder = repsPlaceholder,
                    unitLabel = "reps",
                    keyboardType = KeyboardType.Number,
                    maxLength = 4,
                    onValueChange = { next ->
                        pendingStepReps = null
                        localReps = next
                        onRepsChange(next)
                    },
                    onFocusChanged = { repsFocused = it },
                    onDecrement = { stepReps(-1) },
                    onIncrement = { stepReps(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(checkBg)
                .border(
                    width = 1.dp,
                    color = if (isDone) ObsidianColors.Success else ObsidianColors.OutlineSubtle,
                    shape = CircleShape
                )
                .clickable {
                    focusManager.clearFocus()
                    onToggleDone()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Valider série S$setNumber",
                tint = if (isDone) ObsidianColors.Background else ObsidianColors.TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun StepperNumericInput(
    value: String,
    placeholder: String,
    unitLabel: String,
    keyboardType: KeyboardType,
    maxLength: Int,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianColors.Background.copy(alpha = 0.75f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .clickable(onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Diminuer $unitLabel",
                tint = ObsidianColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(ObsidianColors.OutlineSubtle.copy(alpha = 0.6f))
        )

        BasicTextField(
            value = value,
            onValueChange = { raw ->
                val sanitized = MetricFormatters.normalizeDecimalSeparator(raw)
                if (sanitized.length <= maxLength) {
                    onValueChange(sanitized)
                }
            },
            singleLine = true,
            textStyle = TabularNumericStyle.copy(
                color = ObsidianColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(ObsidianColors.Primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onFocusChanged { onFocusChanged(it.isFocused) }
                .padding(horizontal = 2.dp),
            decorationBox = { innerTextField ->
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = TabularNumericStyle.copy(
                                    color = ObsidianColors.TextMuted,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                ),
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 10.sp
                        ),
                        color = ObsidianColors.TextMuted,
                        maxLines = 1
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(ObsidianColors.OutlineSubtle.copy(alpha = 0.6f))
        )

        Box(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Augmenter $unitLabel",
                tint = ObsidianColors.PrimaryLight,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
internal fun NoteInputBar(
    identityKey: String,
    noteValue: String,
    onNoteChange: (String) -> Unit
) {
    var localNote by remember(identityKey) { mutableStateOf(noteValue) }
    var isFocused by remember(identityKey) { mutableStateOf(false) }
    LaunchedEffect(noteValue, isFocused) {
        if (!isFocused && noteValue != localNote) {
            localNote = noteValue
        }
    }

    BasicTextField(
        value = localNote,
        onValueChange = { next ->
            localNote = next
            onNoteChange(next)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall.copy(
            color = ObsidianColors.TextPrimary,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(ObsidianColors.Primary),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = ObsidianColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (localNote.isEmpty()) {
                        Text(
                            text = "Réglages machine (siège cran, hauteur poulie...)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        }
    )
}

@Composable
internal fun SpecTagChip(
    text: String,
    color: Color,
    containerColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = TabularNumericStyle.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
internal fun QuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
