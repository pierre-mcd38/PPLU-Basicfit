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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun SetInputRow(
    identityKey: String,
    setNumber: Int,
    lastHint: String?,
    kgValue: String,
    repsValue: String,
    kgPlaceholder: String,
    repsPlaceholder: String,
    isDone: Boolean,
    onKgChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onToggleDone: () -> Unit
) {
    var localKg by remember(identityKey) { mutableStateOf(kgValue) }
    var localReps by remember(identityKey) { mutableStateOf(repsValue) }
    var kgFocused by remember(identityKey) { mutableStateOf(false) }
    var repsFocused by remember(identityKey) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(kgValue, kgFocused) {
        if (!kgFocused && kgValue != localKg) {
            localKg = kgValue
        }
    }
    LaunchedEffect(repsValue, repsFocused) {
        if (!repsFocused && repsValue != localReps) {
            localReps = repsValue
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
            modifier = Modifier.width(56.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "S$setNumber",
                style = TabularNumericStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDone) ObsidianColors.SuccessLight else ObsidianColors.TextPrimary
                )
            )
            if (lastHint != null) {
                Text(
                    text = lastHint,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.sp,
                        color = ObsidianColors.TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        CompactDecimalInput(
            value = localKg,
            placeholder = kgPlaceholder,
            unitSuffix = "kg",
            onValueChange = { next ->
                localKg = next
                onKgChange(next)
            },
            onFocusChanged = { kgFocused = it },
            modifier = Modifier.weight(1f)
        )

        Text(
            text = "×",
            style = MaterialTheme.typography.titleSmall,
            color = ObsidianColors.TextMuted
        )

        CompactDecimalInput(
            value = localReps,
            placeholder = repsPlaceholder,
            unitSuffix = "reps",
            onValueChange = { next ->
                localReps = next
                onRepsChange(next)
            },
            onFocusChanged = { repsFocused = it },
            modifier = Modifier.weight(0.85f)
        )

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
private fun CompactDecimalInput(
    value: String,
    placeholder: String,
    unitSuffix: String,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val sanitized = raw.replace(',', '.')
            if (sanitized.length <= 7) {
                onValueChange(sanitized)
            }
        },
        singleLine = true,
        textStyle = TabularNumericStyle.copy(
            color = ObsidianColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        ),
        cursorBrush = SolidColor(ObsidianColors.Primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        modifier = modifier
            .height(44.dp)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianColors.Background.copy(alpha = 0.7f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TabularNumericStyle.copy(
                                color = ObsidianColors.TextMuted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unitSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextMuted
                )
            }
        }
    )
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
