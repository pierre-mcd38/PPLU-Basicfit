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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.ui.theme.ObsidianColors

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
    val alerts = state.timerAlerts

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
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    checkedThumbColor = ObsidianColors.OnAccent,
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        checkedThumbColor = ObsidianColors.OnAccent,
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
                    val isSelected = state.deloadConfig.mode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) ObsidianColors.WarningContainer else ObsidianColors.Background.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ObsidianColors.Warning else ObsidianColors.OutlineSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable { onSetDeloadConfig(state.deloadConfig.enabled, mode) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) ObsidianColors.WarningLight else ObsidianColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Alertes & notifications du chrono unifiées en violet phare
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
                    icon = if (alerts.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    title = "Son",
                    statusLabel = if (alerts.soundEnabled) "Activé" else "Coupé",
                    active = alerts.soundEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerSoundEnabled(!alerts.soundEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )

                TimerAlertToggleButton(
                    icon = Icons.Rounded.Vibration,
                    title = "Vibration",
                    statusLabel = if (alerts.vibrationEnabled) "Activée" else "Coupée",
                    active = alerts.vibrationEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerVibrationEnabled(!alerts.vibrationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimerAlertToggleButton(
                    icon = if (alerts.doneNotificationEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    title = "Notif. fin",
                    statusLabel = if (alerts.doneNotificationEnabled) "Activée" else "Coupée",
                    active = alerts.doneNotificationEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerDoneNotificationEnabled(!alerts.doneNotificationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )

                TimerAlertToggleButton(
                    icon = if (alerts.liveNotificationEnabled) Icons.Rounded.Timer else Icons.Rounded.TimerOff,
                    title = "Chrono direct",
                    statusLabel = if (alerts.liveNotificationEnabled) "Activé" else "Coupé",
                    active = alerts.liveNotificationEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTimerLiveNotificationEnabled(!alerts.liveNotificationEnabled)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    checked = alerts.preAlertEnabled,
                    onCheckedChange = onSetTimerPreAlertEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianColors.OnAccent,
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
            if (!alerts.liveNotificationEnabled) {
                StatusBadge(text = "Chrono en direct coupé dans l'app", ok = false)
            } else if (state.notifStatus.sdkInt >= 36) {
                val promotedOk = state.notifStatus.canPostPromoted
                StatusBadge(
                    text = if (promotedOk) "Now Bar / Live Updates actif" else "Now Bar à activer (Samsung)",
                    ok = promotedOk
                )
            } else {
                StatusBadge(text = "Notification écran verrouillé active", ok = true)
            }
        }

        if (!state.notifStatus.notificationsEnabled) {
            SystemActionButton(
                icon = Icons.Rounded.NotificationsActive,
                label = "Autoriser les Notifications",
                containerColor = ObsidianColors.PrimaryContainer,
                contentColor = ObsidianColors.PrimaryLight,
                onClick = onRequestNotificationPermission,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SystemActionButton(
            icon = Icons.Rounded.Settings,
            label = "Réglages Now Bar / Live Updates",
            containerColor = ObsidianColors.SurfaceVariant,
            contentColor = ObsidianColors.TextPrimary,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) ObsidianColors.PrimaryContainer else ObsidianColors.Background.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (active) ObsidianColors.Primary.copy(alpha = 0.6f) else ObsidianColors.OutlineSubtle
        ),
        modifier = modifier
            .heightIn(min = 52.dp)
            .semantics {
                role = Role.Switch
                selected = active
            }
            .clickable(onClick = onClick)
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
                tint = if (active) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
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
                    color = if (active) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
