package com.basicfit.pplu.ui.navigation

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors

@Composable
internal fun FirstLaunchOnboardingOverlay(
    initialProgram: TrainingProgram,
    initialTimerAlerts: TimerAlertSettings,
    onRequestNotificationPermission: () -> Unit,
    onFinish: (selectedProgram: TrainingProgram, soundEnabled: Boolean, vibrationEnabled: Boolean) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedProgram by remember { mutableStateOf(initialProgram) }
    var soundEnabled by remember { mutableStateOf(initialTimerAlerts.soundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(initialTimerAlerts.vibrationEnabled) }

    val targetProgress = when (step) {
        0 -> 0.33f
        1 -> 0.72f
        else -> 1f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(350),
        label = "onboardingProgress"
    )
    val progressColor by animateColorAsState(
        targetValue = if (step == 2) ObsidianColors.Success else ObsidianColors.Primary,
        label = "onboardingProgressColor"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Étape ${step + 1} sur 3",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (step == 2) ObsidianColors.SuccessLight else ObsidianColors.PrimaryLight,
                        fontWeight = FontWeight.Bold
                    )
                    if (step < 2) {
                        TextButton(
                            onClick = { onFinish(selectedProgram, soundEnabled, vibrationEnabled) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Passer", color = ObsidianColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = progressColor,
                    trackColor = ObsidianColors.SurfaceHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState >= initialState
                    (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "onboardingStep"
            ) { currentStep ->
                when (currentStep) {
                    0 -> OnboardingProgramStep(
                        selectedProgram = selectedProgram,
                        onSelectProgram = { selectedProgram = it }
                    )
                    1 -> OnboardingTimerStep(
                        soundEnabled = soundEnabled,
                        vibrationEnabled = vibrationEnabled,
                        onSoundChange = { soundEnabled = it },
                        onVibrationChange = { vibrationEnabled = it },
                        onRequestNotificationPermission = onRequestNotificationPermission
                    )
                    else -> OnboardingReadyStep(selectedProgram = selectedProgram)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step > 0 && step < 2) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(0.7f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                    ) {
                        Text("Retour", color = ObsidianColors.TextSecondary, fontWeight = FontWeight.Bold)
                    }
                }
                val isLastStep = step == 2
                Button(
                    onClick = {
                        if (isLastStep) {
                            onFinish(selectedProgram, soundEnabled, vibrationEnabled)
                        } else {
                            step += 1
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLastStep) ObsidianColors.Success else ObsidianColors.Primary,
                        contentColor = if (isLastStep) ObsidianColors.Background else ObsidianColors.OnAccent
                    )
                ) {
                    Text(
                        text = if (isLastStep) "Démarrer ma 1ʳᵉ séance" else "Continuer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingProgramStep(
    selectedProgram: TrainingProgram,
    onSelectProgram: (TrainingProgram) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Choisis ton programme",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = ObsidianColors.TextPrimary
            )
            Text(
                text = "Tu pourras changer à tout moment sans perdre tes charges ni ta flamme.",
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianColors.TextSecondary
            )
        }

        TrainingProgram.entries.forEach { program ->
            val isSelected = program == selectedProgram
            val workouts = PpluProgram.workoutsFor(program)
            val totalSets = workouts.sumOf { w -> w.exercises.sumOf { it.numSets } }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) ObsidianColors.PrimaryContainer else ObsidianColors.Surface,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) ObsidianColors.Primary else ObsidianColors.OutlineSubtle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    }
                    .clickable { onSelectProgram(program) }
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = ObsidianColors.PrimaryLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = program.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary
                            )
                        }
                        if (program == TrainingProgram.PPL_U) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ObsidianColors.Primary.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "Recommandé",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.PrimaryLight,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${workouts.size} séances • $totalSets séries / cycle",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        workouts.forEach { w ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianColors.Background.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                            ) {
                                Text(
                                    text = w.shortTab,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingTimerStep(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onSoundChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Chrono de repos automatique",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = ObsidianColors.TextPrimary
            )
            Text(
                text = "Il démarre dès que tu valides une série. Choisis comment être alerté.",
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianColors.TextSecondary
            )
        }

        OnboardingToggleRow(
            icon = Icons.Rounded.VolumeUp,
            title = "Son en fin de repos",
            subtitle = "Alerte audio discrète à la fin du compte à rebours",
            checked = soundEnabled,
            onCheckedChange = onSoundChange
        )
        OnboardingToggleRow(
            icon = Icons.Rounded.Vibration,
            title = "Vibration en fin de repos",
            subtitle = "Pratique avec un casque ou en salle bruyante",
            checked = vibrationEnabled,
            onCheckedChange = onVibrationChange
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OutlinedButton(
                onClick = onRequestNotificationPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = ObsidianColors.PrimaryLight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Autoriser les notifications du chrono",
                    color = ObsidianColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OnboardingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianColors.OnAccent,
                    checkedTrackColor = ObsidianColors.Primary
                )
            )
        }
    }
}

@Composable
private fun OnboardingReadyStep(selectedProgram: TrainingProgram) {
    val firstWorkout = PpluProgram.workoutsFor(selectedProgram).firstOrNull()
    val scale = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1.06f, tween(180))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(CircleShape)
                .background(ObsidianColors.SuccessContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = ObsidianColors.SuccessLight,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Tout est prêt !",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = ObsidianColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Programme ${selectedProgram.displayName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ObsidianColors.SuccessLight,
            textAlign = TextAlign.Center
        )
        if (firstWorkout != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "1ʳᵉ séance : ${firstWorkout.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = ObsidianColors.Surface,
            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
        ) {
            Text(
                text = "100 % hors-ligne • Aucun compte requis",
                style = MaterialTheme.typography.labelMedium,
                color = ObsidianColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
