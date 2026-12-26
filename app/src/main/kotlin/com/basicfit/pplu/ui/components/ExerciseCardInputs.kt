package com.basicfit.pplu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
    state: SetInputRowState,
    actions: SetInputRowActions
) {
    val identityKey = state.identityKey
    var localKg by remember(identityKey) { mutableStateOf(state.kg.value) }
    var localReps by remember(identityKey) { mutableStateOf(state.reps.value) }
    var pendingStepKg by remember(identityKey) { mutableStateOf<String?>(null) }
    var pendingStepReps by remember(identityKey) { mutableStateOf<String?>(null) }
    var kgFocused by remember(identityKey) { mutableStateOf(false) }
    var repsFocused by remember(identityKey) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state.kg.value, kgFocused) {
        if (!kgFocused) {
            if (pendingStepKg != null) {
                if (state.kg.value == pendingStepKg) pendingStepKg = null
            } else if (state.kg.value != localKg) {
                localKg = state.kg.value
            }
        }
    }
    LaunchedEffect(pendingStepKg) {
        if (pendingStepKg != null) {
            delay(600L)
            pendingStepKg = null
        }
    }

    LaunchedEffect(state.reps.value, repsFocused) {
        if (!repsFocused) {
            if (pendingStepReps != null) {
                if (state.reps.value == pendingStepReps) pendingStepReps = null
            } else if (state.reps.value != localReps) {
                localReps = state.reps.value
            }
        }
    }
    LaunchedEffect(pendingStepReps) {
        if (pendingStepReps != null) {
            delay(600L)
            pendingStepReps = null
        }
    }

    val feedback = remember(localKg, localReps, state.progAdvice, state.prSummary, state.lastSetReps) {
        evaluateSetInlineFeedback(
            kgRaw = localKg,
            repsRaw = localReps,
            progAdvice = state.progAdvice,
            prSummary = state.prSummary,
            lastSetReps = state.lastSetReps
        )
    }

    var isHighlighted by remember(identityKey) { mutableStateOf(false) }
    LaunchedEffect(state.highlightNonce) {
        if (state.highlightNonce > 0 && !state.isDone) {
            isHighlighted = true
            delay(650L)
            isHighlighted = false
        }
    }

    val checkScale = remember(identityKey) { Animatable(1f) }
    var wasDone by remember(identityKey) { mutableStateOf(state.isDone) }
    LaunchedEffect(state.isDone) {
        if (state.isDone && !wasDone) {
            checkScale.animateTo(1.16f, tween(90))
            checkScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        wasDone = state.isDone
    }

    val isActivePending = state.isActiveSet && !state.isDone
    val rowBg by animateColorAsState(
        targetValue = when {
            isHighlighted -> ObsidianColors.PrimaryContainer.copy(alpha = 0.72f)
            state.isDone -> ObsidianColors.SuccessContainer.copy(alpha = 0.45f)
            isActivePending -> ObsidianColors.PrimaryContainer.copy(alpha = 0.28f)
            else -> ObsidianColors.SurfaceVariant.copy(alpha = 0.45f)
        },
        label = "setRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = when {
            feedback == SetInlineFeedback.INVALID -> ObsidianColors.Danger.copy(alpha = 0.7f)
            isHighlighted -> ObsidianColors.Primary
            state.isDone -> ObsidianColors.Success.copy(alpha = 0.5f)
            isActivePending -> ObsidianColors.Primary.copy(alpha = 0.65f)
            else -> ObsidianColors.OutlineSubtle
        },
        label = "setRowBorder"
    )
    val checkBg by animateColorAsState(
        targetValue = when {
            state.isDone -> ObsidianColors.Success
            isActivePending -> ObsidianColors.Primary
            else -> ObsidianColors.SurfaceHighest
        },
        label = "checkBg"
    )

    fun stepKg(delta: Double) {
        val next = SetValidationEngine.stepWeightValue(localKg, state.kg.placeholder, delta)
        localKg = next
        pendingStepKg = next
        focusManager.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        actions.onStepKg(next)
    }

    fun stepReps(delta: Int) {
        val next = SetValidationEngine.stepRepsValue(localReps, state.reps.placeholder, delta)
        localReps = next
        pendingStepReps = next
        focusManager.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        actions.onStepReps(next)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "S${state.setNumber}",
                        style = TabularNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                state.isDone -> ObsidianColors.SuccessLight
                                isActivePending -> ObsidianColors.PrimaryLight
                                else -> ObsidianColors.TextPrimary
                            }
                        )
                    )
                    AnimatedVisibility(
                        visible = feedback != SetInlineFeedback.NONE,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        val (badgeLabel, badgeTextColor, badgeBg) = when (feedback) {
                            SetInlineFeedback.INVALID -> Triple("À corriger", ObsidianColors.Danger, ObsidianColors.DangerContainer)
                            SetInlineFeedback.PR_HIT -> Triple("PR", ObsidianColors.SuccessLight, ObsidianColors.SuccessContainer)
                            SetInlineFeedback.TARGET_HIT -> Triple("Cible", ObsidianColors.PrimaryLight, ObsidianColors.PrimaryContainer)
                            SetInlineFeedback.NONE -> Triple("", ObsidianColors.TextMuted, ObsidianColors.SurfaceVariant)
                        }
                        if (badgeLabel.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = badgeTextColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
                state.lastHint?.let { hint ->
                    Text(
                        text = "Dern. $hint",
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
                    placeholder = state.kg.placeholder,
                    unitLabel = "kg",
                    fieldDescription = "Charge série ${state.setNumber} en kilogrammes",
                    keyboardType = KeyboardType.Decimal,
                    maxLength = 7,
                    buttonWidth = 38.dp,
                    highlightIncrement = isActivePending,
                    onValueChange = { next ->
                        pendingStepKg = null
                        localKg = next
                        actions.onKgChange(next)
                    },
                    onFocusChanged = { kgFocused = it },
                    onDecrement = { stepKg(-1.0) },
                    onIncrement = { stepKg(1.0) },
                    modifier = Modifier.weight(1.22f)
                )

                StepperNumericInput(
                    value = localReps,
                    placeholder = state.reps.placeholder,
                    unitLabel = "reps",
                    fieldDescription = "Répétitions série ${state.setNumber}",
                    keyboardType = KeyboardType.Number,
                    maxLength = 4,
                    buttonWidth = 36.dp,
                    highlightIncrement = isActivePending,
                    onValueChange = { next ->
                        pendingStepReps = null
                        localReps = next
                        actions.onRepsChange(next)
                    },
                    onFocusChanged = { repsFocused = it },
                    onDecrement = { stepReps(-1) },
                    onIncrement = { stepReps(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val checkInteraction = remember(identityKey) { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = checkScale.value
                    scaleY = checkScale.value
                }
                .pressScale(checkInteraction, pressedScale = 0.94f)
                .clip(CircleShape)
                .background(checkBg)
                .border(
                    width = if (isActivePending) 1.5.dp else 1.dp,
                    color = when {
                        state.isDone -> ObsidianColors.Success
                        isActivePending -> ObsidianColors.PrimaryLight
                        else -> ObsidianColors.OutlineSubtle
                    },
                    shape = CircleShape
                )
                .semantics { role = Role.Checkbox }
                .clickable(
                    interactionSource = checkInteraction,
                    indication = LocalIndication.current
                ) {
                    focusManager.clearFocus()
                    actions.onToggleDone()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = if (state.isDone) {
                    "Annuler validation série S${state.setNumber}"
                } else {
                    "Valider série S${state.setNumber}"
                },
                tint = when {
                    state.isDone -> ObsidianColors.Background
                    isActivePending -> ObsidianColors.OnAccent
                    else -> ObsidianColors.TextSecondary
                },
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
    fieldDescription: String,
    keyboardType: KeyboardType,
    maxLength: Int,
    buttonWidth: androidx.compose.ui.unit.Dp,
    highlightIncrement: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianColors.Background.copy(alpha = 0.75f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val decInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .width(buttonWidth)
                .fillMaxHeight()
                .pressScale(decInteraction, pressedScale = 0.94f)
                .semantics { role = Role.Button }
                .clickable(
                    interactionSource = decInteraction,
                    indication = LocalIndication.current,
                    onClick = onDecrement
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Diminuer $unitLabel",
                tint = ObsidianColors.TextSecondary,
                modifier = Modifier.size(16.dp)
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
                fontSize = 14.sp,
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
                .semantics { contentDescription = fieldDescription }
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
                                    fontSize = 14.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 12.sp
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

        val incInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .width(buttonWidth)
                .fillMaxHeight()
                .pressScale(incInteraction, pressedScale = 0.94f)
                .semantics { role = Role.Button }
                .clickable(
                    interactionSource = incInteraction,
                    indication = LocalIndication.current,
                    onClick = onIncrement
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Augmenter $unitLabel",
                tint = if (highlightIncrement) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
