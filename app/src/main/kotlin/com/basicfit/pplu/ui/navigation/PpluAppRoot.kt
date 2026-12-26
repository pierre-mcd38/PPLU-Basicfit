package com.basicfit.pplu.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.basicfit.pplu.AppContainer
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.FloatingTimerBar
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet
import com.basicfit.pplu.ui.story.StoryPreviewBottomSheet
import com.basicfit.pplu.ui.system.SystemScreen
import com.basicfit.pplu.ui.system.SystemViewModel
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.workout.WorkoutScreen
import com.basicfit.pplu.ui.workout.WorkoutViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun PpluAppRoot(
    container: AppContainer,
    deepLinkWorkoutFlow: StateFlow<Pair<Long, Int>?>,
    onApplyKeepScreenOn: (Boolean) -> Unit
) {
    val workoutVm: WorkoutViewModel = viewModel(
        factory = WorkoutViewModel.Factory(
            repository = container.repository,
            preferencesStore = container.preferencesStore,
            timerController = container.restTimerController,
            autoBackupManager = container.autoBackupManager,
            healthConnectManager = container.healthConnectManager,
            onWidgetRefresh = { container.refreshWidgets() }
        )
    )
    val systemVm: SystemViewModel = viewModel(
        factory = SystemViewModel.Factory(
            repository = container.repository,
            preferencesStore = container.preferencesStore,
            autoBackupManager = container.autoBackupManager,
            healthConnectManager = container.healthConnectManager,
            timerController = container.restTimerController,
            onWidgetRefresh = { container.refreshWidgets() },
            onShortcutsSync = { program -> container.syncAppShortcuts(program) }
        )
    )

    val workoutState by workoutVm.uiState.collectAsStateWithLifecycle()
    val systemState by systemVm.uiState.collectAsStateWithLifecycle()
    val deepLinkTarget by deepLinkWorkoutFlow.collectAsStateWithLifecycle()

    val activeProgram = workoutState.activeProgram
    val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
    val programWorkouts = PpluProgram.workoutsFor(activeProgram)

    var isSystemTabSelected by rememberSaveable { mutableStateOf(false) }
    var activeWorkoutTabIdx by rememberSaveable { mutableIntStateOf(0) }
    var initializedTab by rememberSaveable { mutableStateOf(false) }
    var handledDeepLinkId by rememberSaveable { mutableLongStateOf(0L) }
    var showStorySheet by remember { mutableStateOf(false) }
    var pendingRecapLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }
    var showOnboarding by rememberSaveable { mutableStateOf(false) }
    var onboardingChecked by rememberSaveable { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()

    val safeWorkoutTabIdx = activeWorkoutTabIdx.coerceIn(0, programIndices.lastIndex.coerceAtLeast(0))
    val currentWorkoutIdx = programIndices[safeWorkoutTabIdx]

    LaunchedEffect(deepLinkTarget) {
        val target = deepLinkTarget ?: return@LaunchedEffect
        if (target.first != handledDeepLinkId) {
            handledDeepLinkId = target.first
            initializedTab = true
            val latestIndices = PpluProgram.workoutIndicesFor(
                container.preferencesStore.activeProgram.first()
            )
            val resolved = resolveDeepLinkTab(target.second, latestIndices)
            isSystemTabSelected = resolved.isSystemTab
            activeWorkoutTabIdx = resolved.workoutTabIdx
            workoutVm.selectWorkout(resolved.globalWorkoutIdx)
            workoutVm.persistSelectedTab(resolved.workoutTabIdx)
        }
    }

    LaunchedEffect(Unit) {
        if (!onboardingChecked) {
            val completed = container.preferencesStore.onboardingCompleted.first()
            val snap = container.repository.getSnapshot()
            if (shouldShowFirstLaunchOnboarding(completed, snap) && deepLinkTarget == null) {
                showOnboarding = true
            } else if (!completed) {
                container.preferencesStore.setOnboardingCompleted(true)
            }
            onboardingChecked = true
        }
        if (!initializedTab && deepLinkTarget == null) {
            val initialTab = workoutVm.resolveInitialTab()
            val latestProgramIndices = PpluProgram.workoutIndicesFor(workoutVm.uiState.value.activeProgram)
            val resolved = resolveInitialNavigationTab(initialTab, latestProgramIndices)
            isSystemTabSelected = resolved.isSystemTab
            if (!resolved.isSystemTab) {
                activeWorkoutTabIdx = resolved.workoutTabIdx
                workoutVm.selectWorkout(resolved.globalWorkoutIdx)
            }
            initializedTab = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        systemVm.refreshNotificationStatus(context)
        if (!granted) {
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    fun requestNotifPermissionIfNeeded(forcePrompt: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted && (forcePrompt || !askedNotifOnce)) {
            askedNotifOnce = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(activeProgram, safeWorkoutTabIdx, isSystemTabSelected) {
        if (!isSystemTabSelected) {
            workoutVm.selectWorkout(currentWorkoutIdx)
        }
    }

    LaunchedEffect(workoutState.keepScreenOn) {
        onApplyKeepScreenOn(workoutState.keepScreenOn)
    }

    CollectSnackbarMessages(workoutVm.messages, snackbarHostState)
    CollectSnackbarMessages(systemVm.messages, snackbarHostState)

    LaunchedEffect(workoutVm) {
        workoutVm.requestNotificationPermission.collectLatest {
            requestNotifPermissionIfNeeded(forcePrompt = false)
        }
    }

    LaunchedEffect(workoutVm) {
        workoutVm.archivedSessionRecap.collectLatest { log ->
            pendingRecapLog = log
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = ObsidianColors.Background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianColors.SurfaceHighest,
                    contentColor = ObsidianColors.TextPrimary,
                    actionColor = ObsidianColors.PrimaryLight
                )
            }
        },
        topBar = {
            PpluTopAppBar(
                title = resolveTopBarTitle(isSystemTabSelected, programWorkouts, safeWorkoutTabIdx),
                isSystemTabSelected = isSystemTabSelected,
                keepScreenOn = workoutState.keepScreenOn,
                isScreenMode = workoutState.isScreenMode,
                onToggleKeepScreenOn = { workoutVm.toggleKeepScreenOn() },
                onToggleScreenMode = { workoutVm.toggleScreenMode() },
                onOpenStorySheet = { showStorySheet = true }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FloatingTimerBarHost(
                    workoutVm = workoutVm,
                    snackbarHostState = snackbarHostState
                )
                ProgramBottomNavigationBar(
                    programWorkouts = programWorkouts,
                    selectedWorkoutTabIdx = safeWorkoutTabIdx,
                    isSystemTabSelected = isSystemTabSelected,
                    recommendedWorkoutTabIdx = workoutState.recommendedWorkoutTabIdx,
                    onSelectWorkoutTab = { posIdx ->
                        isSystemTabSelected = false
                        activeWorkoutTabIdx = posIdx
                        workoutVm.selectWorkout(programIndices[posIdx])
                        workoutVm.persistSelectedTab(posIdx)
                    },
                    onSelectSystemTab = {
                        isSystemTabSelected = true
                        workoutVm.persistSelectedTab(programIndices.size)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            if (!isSystemTabSelected) {
                WorkoutScreen(
                    state = workoutState,
                    viewModel = workoutVm,
                    bottomInsetPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                )
            } else {
                SystemScreen(
                    state = systemState,
                    viewModel = systemVm,
                    onRequestNotificationPermission = { requestNotifPermissionIfNeeded(forcePrompt = true) },
                    bottomInsetPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }
    }

    if (showStorySheet) {
        StoryPreviewBottomSheet(
            snapshot = workoutState.snapshot,
            activeProgram = activeProgram,
            initialWorkoutIdx = currentWorkoutIdx,
            streakWeeks = systemState.analytics.streakWeeks,
            onDismiss = { showStorySheet = false }
        )
    }

    pendingRecapLog?.let { recapLog ->
        RecapStoryBottomSheet(
            log = recapLog,
            streakWeeks = systemState.analytics.streakWeeks,
            isJustArchived = true,
            onDismiss = { pendingRecapLog = null }
        )
    }

    if (showOnboarding) {
        FirstLaunchOnboardingOverlay(
            initialProgram = activeProgram,
            initialTimerAlerts = workoutState.timerAlerts,
            onRequestNotificationPermission = { requestNotifPermissionIfNeeded(forcePrompt = true) },
            onFinish = { chosenProgram, soundEnabled, vibrationEnabled ->
                appScope.launch {
                    container.preferencesStore.setActiveProgram(chosenProgram)
                    container.preferencesStore.setTimerSoundEnabled(soundEnabled)
                    container.preferencesStore.setTimerVibrationEnabled(vibrationEnabled)
                    container.preferencesStore.setOnboardingCompleted(true)
                    container.syncAppShortcuts(chosenProgram)
                    container.refreshWidgets()
                    val targetIdx = PpluProgram.workoutIndicesFor(chosenProgram).first()
                    isSystemTabSelected = false
                    activeWorkoutTabIdx = 0
                    workoutVm.selectWorkout(targetIdx)
                    workoutVm.persistSelectedTab(0)
                    showOnboarding = false
                }
            }
        )
    }
}

@Composable
private fun FloatingTimerBarHost(
    workoutVm: WorkoutViewModel,
    snackbarHostState: SnackbarHostState
) {
    val timerState by workoutVm.timerState.collectAsStateWithLifecycle()
    var lastFinishedTimerId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(timerState.finishedEventId) {
        val id = timerState.finishedEventId
        if (shouldEmitTimerFinishedSnackbar(id, lastFinishedTimerId)) {
            lastFinishedTimerId = id
            snackbarHostState.showSnackbar("Temps de repos terminé")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        FloatingTimerBar(
            timerState = timerState,
            onStartPreset = { secs -> workoutVm.startRestTimer(secs) },
            onTogglePlayPause = { workoutVm.toggleTimerPlayPause() },
            onAdjust = { delta -> workoutVm.adjustRestTimer(delta) },
            onStop = { workoutVm.stopRestTimer() }
        )
    }
}

@Composable
private fun CollectSnackbarMessages(
    messages: SharedFlow<UiSnackbarMessage>,
    snackbarHostState: SnackbarHostState
) {
    LaunchedEffect(messages) {
        messages.collectLatest { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = msg.message,
                actionLabel = msg.actionLabel,
                duration = if (msg.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                msg.onAction?.invoke()
            }
        }
    }
}
