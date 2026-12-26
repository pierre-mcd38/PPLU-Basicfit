package com.basicfit.pplu.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.ui.theme.ObsidianColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PpluTopAppBar(
    title: String,
    isSystemTabSelected: Boolean,
    keepScreenOn: Boolean,
    isScreenMode: Boolean,
    onToggleKeepScreenOn: () -> Unit,
    onToggleScreenMode: () -> Unit,
    onOpenStorySheet: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    CenterAlignedTopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = ObsidianColors.Background,
            titleContentColor = ObsidianColors.TextPrimary
        ),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            if (!isSystemTabSelected) {
                TopBarIconWithTooltip(
                    tooltipText = if (keepScreenOn) "Écran maintenu allumé" else "Écran auto-extinction"
                ) {
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleKeepScreenOn()
                    }) {
                        Icon(
                            imageVector = if (keepScreenOn) Icons.Rounded.LightMode else Icons.Rounded.Bedtime,
                            contentDescription = resolveKeepScreenOnDescription(keepScreenOn),
                            tint = if (keepScreenOn) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
                        )
                    }
                }
            }
        },
        actions = {
            if (!isSystemTabSelected) {
                TopBarIconWithTooltip(
                    tooltipText = if (isScreenMode) "Vue détaillée" else "Vue condensée 1 écran"
                ) {
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleScreenMode()
                    }) {
                        Icon(
                            imageVector = if (isScreenMode) Icons.Rounded.ViewAgenda else Icons.Rounded.AutoAwesomeMotion,
                            contentDescription = resolveScreenModeDescription(isScreenMode),
                            tint = if (isScreenMode) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
                        )
                    }
                }
                TopBarIconWithTooltip(tooltipText = "Fiche Story 9:16") {
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenStorySheet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = "Ouvrir la fiche Story 9:16",
                            tint = ObsidianColors.TextSecondary
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBarIconWithTooltip(
    tooltipText: String,
    content: @Composable () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = ObsidianColors.SurfaceHighest,
                contentColor = ObsidianColors.TextPrimary
            ) {
                Text(tooltipText, style = MaterialTheme.typography.labelSmall)
            }
        },
        state = rememberTooltipState(),
        content = content
    )
}

@Composable
internal fun ProgramBottomNavigationBar(
    programWorkouts: List<WorkoutPlan>,
    selectedWorkoutTabIdx: Int,
    isSystemTabSelected: Boolean,
    recommendedWorkoutTabIdx: Int? = null,
    onSelectWorkoutTab: (Int) -> Unit,
    onSelectSystemTab: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = ObsidianColors.PrimaryLight,
        selectedTextColor = ObsidianColors.PrimaryLight,
        indicatorColor = ObsidianColors.PrimaryContainer,
        unselectedIconColor = ObsidianColors.TextMuted,
        unselectedTextColor = ObsidianColors.TextMuted
    )

    Surface(
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        if (resolveNavigationLayoutMode(programWorkouts.size) == NavigationLayoutMode.STANDARD) {
            NavigationBar(
                containerColor = ObsidianColors.Surface,
                tonalElevation = 0.dp
            ) {
                programWorkouts.forEachIndexed { idx, w ->
                    NavigationBarItem(
                        selected = !isSystemTabSelected && selectedWorkoutTabIdx == idx,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectWorkoutTab(idx)
                        },
                        icon = {
                            NavWorkoutIconWithBadge(
                                contentDescription = w.shortTab,
                                isRecommended = idx == recommendedWorkoutTabIdx
                            )
                        },
                        label = {
                            Text(
                                text = w.shortTab,
                                fontSize = resolveNavTabFontSizeSp(w.shortTab).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = navItemColors
                    )
                }
                NavigationBarItem(
                    selected = isSystemTabSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSystemTab()
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Système",
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "SYSTÈME",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navItemColors
                )
            }
        } else {
            // Barre adaptative pour les programmes à 5 séances ou plus : défilement horizontal + Système épinglé
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    programWorkouts.forEachIndexed { idx, w ->
                        ScrollableNavTabItem(
                            icon = Icons.Rounded.FitnessCenter,
                            label = w.shortTab,
                            selected = !isSystemTabSelected && selectedWorkoutTabIdx == idx,
                            isRecommended = idx == recommendedWorkoutTabIdx,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectWorkoutTab(idx)
                            }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(ObsidianColors.OutlineSubtle)
                )
                ScrollableNavTabItem(
                    icon = Icons.Rounded.Settings,
                    label = "SYSTÈME",
                    selected = isSystemTabSelected,
                    isRecommended = false,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSystemTab()
                    }
                )
            }
        }
    }
}

@Composable
private fun NavWorkoutIconWithBadge(
    contentDescription: String,
    isRecommended: Boolean
) {
    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.FitnessCenter,
            contentDescription = contentDescription,
            modifier = Modifier.size(19.dp)
        )
        if (isRecommended) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 5.dp, y = (-3).dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(ObsidianColors.PrimaryLight)
            )
        }
    }
}

@Composable
private fun ScrollableNavTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    isRecommended: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ObsidianColors.PrimaryContainer else Color.Transparent)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            if (isRecommended) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-3).dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ObsidianColors.PrimaryLight)
                )
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
