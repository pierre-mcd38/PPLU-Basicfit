package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun TouchTargetBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    role: Role = Role.Button,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                this.role = role
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        content()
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
    var isExpanded by remember(identityKey) { mutableStateOf(noteValue.isNotBlank()) }
    var pendingAutoFocus by remember(identityKey) { mutableStateOf(false) }
    val focusRequester = remember(identityKey) { FocusRequester() }

    LaunchedEffect(noteValue, isFocused) {
        if (!isFocused && noteValue != localNote) {
            localNote = noteValue
        }
        if (noteValue.isNotBlank()) {
            isExpanded = true
        }
    }

    LaunchedEffect(isExpanded, pendingAutoFocus) {
        if (isExpanded && pendingAutoFocus) {
            pendingAutoFocus = false
            focusRequester.requestFocus()
        }
    }

    if (!isExpanded && localNote.isBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.4f))
                .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
                .semantics {
                    role = Role.Button
                    contentDescription = "Ajouter une note ou un réglage machine"
                }
                .clickable {
                    pendingAutoFocus = true
                    isExpanded = true
                }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = ObsidianColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "+ Note machine",
                style = MaterialTheme.typography.labelMedium,
                color = ObsidianColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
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
            .heightIn(min = 48.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
            .semantics { contentDescription = "Note et réglages machine" }
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
internal fun QuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    borderColor: Color = ObsidianColors.OutlineSubtle
) {
    TouchTargetBox(
        onClick = onClick,
        contentDescription = label
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
