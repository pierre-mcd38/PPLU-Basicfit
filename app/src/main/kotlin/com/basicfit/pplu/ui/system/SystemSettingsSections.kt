package com.basicfit.pplu.ui.system

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemTrainingProgramSection(
    activeProgram: TrainingProgram,
    onSelectProgram: (TrainingProgram) -> Unit
) {
    SystemSectionCard(
        title = "Programme d'entraînement",
        badge = activeProgram.shortBadge,
        badgeColor = ObsidianColors.PrimaryLight,
        badgeBg = ObsidianColors.PrimaryContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainingProgram.entries.forEach { program ->
                val selected = program == activeProgram
                val workouts = PpluProgram.workoutsFor(program)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) ObsidianColors.PrimaryContainer else ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) ObsidianColors.Primary else ObsidianColors.OutlineSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!selected) onSelectProgram(program)
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Programme actif",
                                        tint = ObsidianColors.PrimaryLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = program.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) ObsidianColors.Primary.copy(alpha = 0.25f) else ObsidianColors.Background.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ObsidianColors.Primary.copy(alpha = 0.55f) else ObsidianColors.OutlineSubtle
                                )
                            ) {
                                Text(
                                    text = if (selected) "Actif • ${workouts.size} j" else "${workouts.size} jours",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            workouts.forEach { w ->
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (selected) ObsidianColors.Background.copy(alpha = 0.5f) else ObsidianColors.Background.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                                ) {
                                    Text(
                                        text = w.shortTab,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) ObsidianColors.TextPrimary else ObsidianColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = program.balanceSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ObsidianColors.TextPrimary.copy(alpha = 0.85f) else ObsidianColors.TextSecondary
                        )
                    }
                }
            }
            Text(
                text = "Les charges, historiques, notes et records sont partagés automatiquement sur les exercices communs.",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemTimerAndCoachingSection(
    state: SystemUiState,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetDeloadConfig: (Boolean, DeloadMode) -> Unit,
    onSetTimerSoundEnabled: (Boolean) -> Unit,
    onSetTimerVibrationEnabled: (Boolean) -> Unit,
    onSetTimerDoneNotificationEnabled: (Boolean) -> Unit,
    onSetTimerLiveNotificationEnabled: (Boolean) -> Unit,
    onSetTimerPreAlertEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNowBarSettings: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    SystemSectionCard(
        title = "Chrono, Écran & Samsung Now Bar",
        badge = "Android ${Build.VERSION.SDK_INT}",
        badgeColor = ObsidianColors.PrimaryLight,
        badgeBg = ObsidianColors.PrimaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Garder l'écran allumé en séance",
                    style = MaterialTheme.typography.titleSmall,
                    color = ObsidianColors.TextPrimary
                )
                Text(
                    text = "Empêche la mise en veille automatique pendant l'entraînement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
            }
            Switch(
                checked = state.keepScreenOn,
                onCheckedChange = onSetKeepScreenOn,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ObsidianColors.Primary
                )
            )
        }

        // Mode Semaine Deload
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Semaine Deload temporaire",
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = "Allège la séance tout en conservant vos charges de référence.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
                Switch(
                    checked = state.deloadConfig.enabled,
                    onCheckedChange = { onSetDeloadConfig(it, state.deloadConfig.mode) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ObsidianColors.Warning
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    DeloadMode.LOAD_MINUS_15 to "-15 % charge",
                    DeloadMode.SETS_MINUS_1 to "-1 série"
                ).forEach { (mode, label) ->
                    val selected = state.deloadConfig.mode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ObsidianColors.WarningContainer else ObsidianColors.Background.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) ObsidianColors.Warning else ObsidianColors.OutlineSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                onSetDeloadConfig(state.deloadConfig.enabled, mode)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) ObsidianColors.WarningLight else ObsidianColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Alertes & notifications du chrono (Son / Vibration / Notif. fin / Chrono direct + Pré-alerte -10 s)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Alertes & notifications du chrono",
                style = MaterialTheme.typography.titleSmall,
                color = ObsidianColors.TextPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimerAlertToggleButton(
                    icon = if (state.timerAlerts.soundEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    title = "Son",
                    statusLabel = if (state.timerAlerts.soundEnabled) "Activé" else "Coupé",
                    active = state.timerAlerts.soundEnabled,
                    activeAccent = ObsidianColors.PrimaryLight,
                    activeContainer = ObsidianColors.PrimaryContainer,
                    activeBorder = ObsidianColors.Primary,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerSoundEnabled(!state.timerAlerts.soundEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )

                TimerAlertToggleButton(
                    icon = Icons.Rounded.Vibration,
                    title = "Vibration",
                    statusLabel = if (state.timerAlerts.vibrationEnabled) "Activée" else "Coupée",
                    active = state.timerAlerts.vibrationEnabled,
                    activeAccent = ObsidianColors.SuccessLight,
                    activeContainer = ObsidianColors.SuccessContainer,
                    activeBorder = ObsidianColors.Success,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerVibrationEnabled(!state.timerAlerts.vibrationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimerAlertToggleButton(
                    icon = if (state.timerAlerts.doneNotificationEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsOff
                    },
                    title = "Notif. fin",
                    statusLabel = if (state.timerAlerts.doneNotificationEnabled) "Activée" else "Coupée",
                    active = state.timerAlerts.doneNotificationEnabled,
                    activeAccent = ObsidianColors.InfoLight,
                    activeContainer = ObsidianColors.InfoContainer,
                    activeBorder = ObsidianColors.Info,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerDoneNotificationEnabled(!state.timerAlerts.doneNotificationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )

                TimerAlertToggleButton(
                    icon = if (state.timerAlerts.liveNotificationEnabled) {
                        Icons.Rounded.Timer
                    } else {
                        Icons.Rounded.TimerOff
                    },
                    title = "Chrono direct",
                    statusLabel = if (state.timerAlerts.liveNotificationEnabled) "Activé" else "Coupé",
                    active = state.timerAlerts.liveNotificationEnabled,
                    activeAccent = ObsidianColors.WarningLight,
                    activeContainer = ObsidianColors.WarningContainer,
                    activeBorder = ObsidianColors.Warning,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerLiveNotificationEnabled(!state.timerAlerts.liveNotificationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            val alerts = state.timerAlerts
            val alertSummaryHint = when {
                !alerts.soundEnabled && !alerts.vibrationEnabled && !alerts.doneNotificationEnabled ->
                    "Aucune alerte en fin de repos (chrono dans l'app uniquement)"
                !alerts.soundEnabled && !alerts.vibrationEnabled && alerts.doneNotificationEnabled ->
                    "Mode silencieux (notification visuelle seule)"
                !alerts.doneNotificationEnabled && !alerts.liveNotificationEnabled ->
                    "Notifications coupées (son et/ou vibration conservés)"
                !alerts.liveNotificationEnabled ->
                    "Chrono en direct masqué (écran verrouillé / Now Bar)"
                !alerts.doneNotificationEnabled ->
                    "Notification « Temps de repos terminé » masquée"
                else -> null
            }
            if (alertSummaryHint != null) {
                Text(
                    text = alertSummaryHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextMuted
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianColors.Background.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Pré-alerte à -10 s",
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Court bip et/ou vibration 10 s avant la fin du repos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
                Switch(
                    checked = state.timerAlerts.preAlertEnabled,
                    onCheckedChange = onSetTimerPreAlertEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ObsidianColors.Primary
                    )
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val notifOk = state.notifStatus.notificationsEnabled
            StatusBadge(
                text = if (notifOk) "Notifications autorisées" else "Notifications désactivées",
                ok = notifOk
            )

            if (!state.timerAlerts.liveNotificationEnabled) {
                StatusBadge(
                    text = "Chrono en direct coupé dans l'app",
                    ok = false
                )
            } else if (state.notifStatus.sdkInt >= 36) {
                val promotedOk = state.notifStatus.canPostPromoted
                StatusBadge(
                    text = if (promotedOk) "Now Bar / Live Updates actif" else "Now Bar à activer (Samsung)",
                    ok = promotedOk
                )
            } else {
                StatusBadge(
                    text = "Notification écran verrouillé active",
                    ok = true
                )
            }
        }

        if (!state.notifStatus.notificationsEnabled) {
            SystemActionButton(
                icon = Icons.Rounded.NotificationsActive,
                label = "Autoriser les Notifications",
                containerColor = ObsidianColors.SuccessContainer,
                contentColor = ObsidianColors.SuccessLight,
                onClick = onRequestNotificationPermission,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SystemActionButton(
            icon = Icons.Rounded.Settings,
            label = "Réglages Now Bar / Live Updates",
            containerColor = ObsidianColors.InfoContainer,
            contentColor = ObsidianColors.InfoLight,
            onClick = onOpenNowBarSettings,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TimerAlertToggleButton(
    icon: ImageVector,
    title: String,
    statusLabel: String,
    active: Boolean,
    activeAccent: Color,
    activeContainer: Color,
    activeBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) activeContainer else ObsidianColors.Background.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (active) activeBorder.copy(alpha = 0.65f) else ObsidianColors.OutlineSubtle
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$title $statusLabel",
                tint = if (active) activeAccent else ObsidianColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) activeAccent else ObsidianColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun SystemWeeklyVolumeSection(
    weeklyVolume: List<WeeklyMuscleVolume>,
    activeProgram: TrainingProgram = TrainingProgram.PPL_U
) {
    SystemSectionCard(
        title = "Volume Hebdomadaire Scientifique",
        badge = "7j • ${activeProgram.shortBadge}",
        badgeColor = ObsidianColors.InfoLight,
        badgeBg = ObsidianColors.InfoContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            weeklyVolume.forEach { vol ->
                val ratio = (vol.actualSets.toFloat() / vol.targetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val barColor = when {
                    vol.actualSets >= vol.targetSets -> ObsidianColors.Success
                    vol.actualSets > 0 -> ObsidianColors.Primary
                    else -> ObsidianColors.TextMuted.copy(alpha = 0.45f)
                }
                val countColor = when {
                    vol.actualSets >= vol.targetSets -> ObsidianColors.SuccessLight
                    vol.actualSets > 0 -> ObsidianColors.PrimaryLight
                    else -> ObsidianColors.TextSecondary
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = vol.muscle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianColors.TextPrimary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = "${vol.actualSets} / ${vol.targetSets} séries",
                            style = TabularNumericStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = countColor
                            )
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = barColor,
                        trackColor = ObsidianColors.SurfaceHighest,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = vol.targetLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
internal fun SystemBiomechanicsSection() {
    SystemSectionCard(
        title = "Principes d'Hypertrophie",
        badge = "Science-Based",
        badgeColor = ObsidianColors.SuccessLight,
        badgeBg = ObsidianColors.SuccessContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PpluProgram.biomechanicsRules.forEach { rule ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.6f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = ObsidianColors.SuccessLight,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = rule.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = rule.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
