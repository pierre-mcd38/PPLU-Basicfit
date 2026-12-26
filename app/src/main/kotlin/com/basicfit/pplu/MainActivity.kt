package com.basicfit.pplu

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.shortcut.AppShortcutUpdater
import com.basicfit.pplu.ui.components.FloatingTimerBar
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet
import com.basicfit.pplu.ui.story.StoryPreviewBottomSheet
import com.basicfit.pplu.ui.system.SystemScreen
import com.basicfit.pplu.ui.system.SystemViewModel
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.PpluTheme
import com.basicfit.pplu.ui.workout.WorkoutScreen
import com.basicfit.pplu.ui.workout.WorkoutViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private val deepLinkWorkoutFlow = MutableStateFlow<Pair<Long, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        appContainer = (application as PpluApplication).container
        extractWorkoutIdx(intent)?.let { idx ->
            AppShortcutUpdater.reportShortcutUsed(this, idx)
            deepLinkWorkoutFlow.value = System.nanoTime() to idx
        }

        setContent {
            PpluTheme {
                PpluRootScreen(
                    container = appContainer,
                    deepLinkWorkoutFlow = deepLinkWorkoutFlow,
                    onApplyKeepScreenOn = { enabled ->
                        if (enabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWorkoutIdx(intent)?.let { idx ->
            AppShortcutUpdater.reportShortcutUsed(this, idx)
            deepLinkWorkoutFlow.value = System.nanoTime() to idx
        }
    }

    override fun onResume() {
        super.onResume()
        if (::appContainer.isInitialized) {
            appContainer.restTimerController.syncClock()
            appContainer.refreshWidgets()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::appContainer.isInitialized) {
            appContainer.refreshWidgets()
        }
    }

    companion object {
        const val ACTION_OPEN_WORKOUT = "com.basicfit.pplu.ACTION_OPEN_WORKOUT"
        const val EXTRA_WORKOUT_IDX = "extra_workout_idx"

        fun createOpenWorkoutIntent(context: Context, workoutIdx: Int): Intent {
            val safeIdx = workoutIdx.coerceIn(0, PpluProgram.allWorkouts.lastIndex)
            return Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_WORKOUT
                putExtra(EXTRA_WORKOUT_IDX, safeIdx)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        }

        private fun extractWorkoutIdx(intent: Intent?): Int? {
            if (intent == null) return null
            if (intent.action != ACTION_OPEN_WORKOUT && !intent.hasExtra(EXTRA_WORKOUT_IDX)) return null
            val rawInt = intent.getIntExtra(EXTRA_WORKOUT_IDX, -1)
            if (rawInt in PpluProgram.allWorkouts.indices) return rawInt
            val rawStr = intent.getStringExtra(EXTRA_WORKOUT_IDX)?.trim()?.toIntOrNull()
            return rawStr?.takeIf { it in PpluProgram.allWorkouts.indices }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PpluRootScreen(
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
    var lastFinishedTimerId by remember { mutableLongStateOf(0L) }
    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }

    val safeWorkoutTabIdx = activeWorkoutTabIdx.coerceIn(0, programIndices.lastIndex.coerceAtLeast(0))
    val currentWorkoutIdx = programIndices[safeWorkoutTabIdx]

    LaunchedEffect(deepLinkTarget) {
        val target = deepLinkTarget ?: return@LaunchedEffect
        if (target.first != handledDeepLinkId) {
            handledDeepLinkId = target.first
            initializedTab = true
            isSystemTabSelected = false
            val latestIndices = PpluProgram.workoutIndicesFor(
                container.preferencesStore.activeProgram.first()
            )
            val mappedPos = latestIndices.indexOf(target.second).takeIf { it >= 0 }
                ?: target.second.coerceIn(0, latestIndices.lastIndex)
            val resolvedGlobalIdx = latestIndices[mappedPos]
            activeWorkoutTabIdx = mappedPos
            workoutVm.selectWorkout(resolvedGlobalIdx)
            workoutVm.persistSelectedTab(mappedPos)
        }
    }

    LaunchedEffect(Unit) {
        if (!initializedTab && deepLinkTarget == null) {
            val initialTab = workoutVm.resolveInitialTab()
            val latestProgramIndices = PpluProgram.workoutIndicesFor(workoutVm.uiState.value.activeProgram)
            if (initialTab >= latestProgramIndices.size) {
                isSystemTabSelected = true
            } else {
                isSystemTabSelected = false
                activeWorkoutTabIdx = initialTab.coerceIn(0, latestProgramIndices.lastIndex)
                workoutVm.selectWorkout(latestProgramIndices[activeWorkoutTabIdx])
            }
            initializedTab = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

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

    LaunchedEffect(workoutState.timerState.finishedEventId) {
        val id = workoutState.timerState.finishedEventId
        if (id > 0L && id != lastFinishedTimerId) {
            lastFinishedTimerId = id
            snackbarHostState.showSnackbar("Temps de repos terminé")
        }
    }

    LaunchedEffect(workoutVm) {
        workoutVm.messages.collectLatest { msg ->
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

    LaunchedEffect(systemVm) {
        systemVm.messages.collectLatest { msg ->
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
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = ObsidianColors.Background,
                    titleContentColor = ObsidianColors.TextPrimary
                ),
                title = {
                    val title = if (!isSystemTabSelected) {
                        programWorkouts[safeWorkoutTabIdx].shortTab
                    } else {
                        "SYSTÈME"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                },
                navigationIcon = {
                    if (!isSystemTabSelected) {
                        IconButton(onClick = { workoutVm.toggleKeepScreenOn() }) {
                            Icon(
                                imageVector = if (workoutState.keepScreenOn) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Maintien écran",
                                tint = if (workoutState.keepScreenOn) ObsidianColors.SuccessLight else ObsidianColors.TextSecondary
                            )
                        }
                    }
                },
                actions = {
                    if (!isSystemTabSelected) {
                        IconButton(onClick = { workoutVm.toggleScreenMode() }) {
                            Icon(
                                imageVector = if (workoutState.isScreenMode) Icons.Rounded.ViewAgenda else Icons.Rounded.AutoAwesomeMotion,
                                contentDescription = "Mode Screen",
                                tint = if (workoutState.isScreenMode) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { showStorySheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = "Fiche Story 9:16",
                                tint = ObsidianColors.InfoLight
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    FloatingTimerBar(
                        timerState = workoutState.timerState,
                        onStartPreset = { secs -> workoutVm.startRestTimer(secs) },
                        onTogglePlayPause = { workoutVm.toggleTimerPlayPause() },
                        onAdjust = { delta -> workoutVm.adjustRestTimer(delta) },
                        onStop = { workoutVm.stopRestTimer() }
                    )
                }

                ProgramBottomNavigationBar(
                    programWorkouts = programWorkouts,
                    selectedWorkoutTabIdx = safeWorkoutTabIdx,
                    isSystemTabSelected = isSystemTabSelected,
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
}

@Composable
private fun ProgramBottomNavigationBar(
    programWorkouts: List<WorkoutPlan>,
    selectedWorkoutTabIdx: Int,
    isSystemTabSelected: Boolean,
    onSelectWorkoutTab: (Int) -> Unit,
    onSelectSystemTab: () -> Unit
) {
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
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ObsidianColors.PrimaryLight,
                            selectedTextColor = ObsidianColors.PrimaryLight,
                            indicatorColor = ObsidianColors.PrimaryContainer,
                            unselectedIconColor = ObsidianColors.TextMuted,
                            unselectedTextColor = ObsidianColors.TextMuted
                        )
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
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianColors.InfoLight,
                        selectedTextColor = ObsidianColors.InfoLight,
                        indicatorColor = ObsidianColors.InfoContainer,
                        unselectedIconColor = ObsidianColors.TextMuted,
                        unselectedTextColor = ObsidianColors.TextMuted
                    )
                )
            }
        } else {
            // Barre adaptative pour les programmes à 5 séances ou plus : défilement horizontal + Système épinglé
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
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
                            isSystem = false,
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
                    isSystem = true,
                    onClick = onSelectSystemTab
                )
            }
        }
    }
}

@Composable
private fun ScrollableNavTabItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    isSystem: Boolean,
    onClick: () -> Unit
) {
    val activeColor = if (isSystem) ObsidianColors.InfoLight else ObsidianColors.PrimaryLight
    val activeBg = if (isSystem) ObsidianColors.InfoContainer else ObsidianColors.PrimaryContainer
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) activeBg else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) activeColor else ObsidianColors.TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) activeColor else ObsidianColors.TextMuted,
            maxLines = 1,
            softWrap = false
        )
    }
}
