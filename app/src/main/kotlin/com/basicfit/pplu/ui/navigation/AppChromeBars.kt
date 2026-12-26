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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    CenterAlignedTopAppBar(
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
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
                IconButton(onClick = onToggleKeepScreenOn) {
                    Icon(
                        imageVector = if (keepScreenOn) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = if (keepScreenOn) {
                            "Désactiver le maintien d'écran"
                        } else {
                            "Activer le maintien d'écran"
                        },
                        tint = if (keepScreenOn) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
                    )
                }
            }
        },
        actions = {
            if (!isSystemTabSelected) {
                IconButton(onClick = onToggleScreenMode) {
                    Icon(
                        imageVector = if (isScreenMode) Icons.Rounded.ViewAgenda else Icons.Rounded.AutoAwesomeMotion,
                        contentDescription = if (isScreenMode) {
                            "Quitter le mode Screen"
                        } else {
                            "Activer le mode Screen"
                        },
                        tint = if (isScreenMode) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
                    )
                }
                IconButton(onClick = onOpenStorySheet) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = "Ouvrir la fiche Story 9:16",
                        tint = ObsidianColors.TextSecondary
                    )
                }
            }
        }
    )
}

@Composable
internal fun ProgramBottomNavigationBar(
    programWorkouts: List<WorkoutPlan>,
    selectedWorkoutTabIdx: Int,
    isSystemTabSelected: Boolean,
    onSelectWorkoutTab: (Int) -> Unit,
    onSelectSystemTab: () -> Unit
) {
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
        if (programWorkouts.size <= 4) {
            NavigationBar(
                containerColor = ObsidianColors.Surface,
                tonalElevation = 0.dp
            ) {
                programWorkouts.forEachIndexed { idx, w ->
                    NavigationBarItem(
                        selected = !isSystemTabSelected && selectedWorkoutTabIdx == idx,
                        onClick = { onSelectWorkoutTab(idx) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = w.shortTab,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        label = {
                            Text(
                                text = w.shortTab,
                                fontSize = if (w.shortTab.length > 6) 9.5.sp else 10.5.sp,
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
                    onClick = onSelectSystemTab,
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
                            onClick = { onSelectWorkoutTab(idx) }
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
                    onClick = onSelectSystemTab
                )
            }
        }
    }
}

@Composable
private fun ScrollableNavTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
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
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
            modifier = Modifier.size(18.dp)
        )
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
