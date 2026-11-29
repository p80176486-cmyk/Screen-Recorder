package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AudioSourceOption
import com.example.data.BitrateOption
import com.example.data.CountdownOption
import com.example.data.FrameRateOption
import com.example.data.RecorderServiceState
import com.example.data.RecordingItem
import com.example.data.ResolutionPreset
import com.example.ads.AdManager
import com.example.ads.findActivity
import com.example.recorder.FloatingTimerOverlay
import com.example.ui.MainViewModel
import com.example.ui.components.AdBannerSlot
import com.example.ui.components.InAppFloatingTimerOverlay
import com.example.ui.screens.DeleteConfirmDialog
import com.example.ui.screens.ExportMp4BottomSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RenameRecordingDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.TrimVideoDialog
import com.example.ui.screens.VideoPlayerDialog
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.FrameFlowTheme
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCanvas
import com.example.ui.theme.StudioSurface

const val ROUTE_STUDIO = "studio"
const val ROUTE_LIBRARY = "library"
const val ROUTE_SETTINGS = "settings"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    NavDestinationItem(
        route = ROUTE_STUDIO,
        label = "Studio",
        selectedIcon = Icons.Filled.FiberManualRecord,
        unselectedIcon = Icons.Outlined.FiberManualRecord,
        testTag = "nav_studio",
    ),
    NavDestinationItem(
        route = ROUTE_LIBRARY,
        label = "Gallery",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_library",
    ),
    NavDestinationItem(
        route = ROUTE_SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb(),
            ),
            navigationBarStyle = SystemBarStyle.light(
                StudioSurface.toArgb(),
                StudioSurface.toArgb(),
            ),
        )
        setContent {
            FrameFlowTheme {
                FrameFlowApp(
                    onMinimizeApp = { moveTaskToBack(true) },
                )
            }
        }
    }
}

@Composable
private fun FrameFlowApp(
    onMinimizeApp: () -> Unit,
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val serviceState by viewModel.serviceState.collectAsStateWithLifecycle()
    val countdownSecondsLeft by viewModel.countdownSecondsLeft.collectAsStateWithLifecycle()
    val recordings by viewModel.filteredRecordings.collectAsStateWithLifecycle()
    val isLoadingLibrary by viewModel.isLoadingLibrary.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val pendingDeleteSender by viewModel.pendingDeleteSender.collectAsStateWithLifecycle()
    val isProBoostUnlocked by viewModel.isProBoostUnlocked.collectAsStateWithLifecycle()

    val adManager = remember(context) { AdManager(context) }
    val isAdsInitialized by adManager.isInitialized.collectAsStateWithLifecycle()
    val isRewardedReady by adManager.isRewardedReady.collectAsStateWithLifecycle()
    val isRewardedLoading by adManager.isRewardedLoading.collectAsStateWithLifecycle()

    LaunchedEffect(adManager) {
        adManager.initializeAndPreload()
    }

    var playingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var trimmingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var exportingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var renamingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var deletingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var pendingExportTrimRange by remember { mutableStateOf<Pair<Long?, Long?>>(null to null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasOverlayPermission by remember {
        mutableStateOf(FloatingTimerOverlay.canDrawOverlay(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = FloatingTimerOverlay.canDrawOverlay(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestOverlayPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            runCatching { context.startActivity(intent) }
        }
    }

    val projectionManager = remember {
        context.getSystemService(MediaProjectionManager::class.java)
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.onProjectionPermissionGranted(result.resultCode, data)
            if (settings.minimizeOnStart && settings.countdown.seconds == 0) {
                onMinimizeApp()
            }
        } else {
            viewModel.notifyMessage("Screen capture permission was cancelled.")
        }
    }

    val runtimePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val needsMic = settings.audioSource.needsMicPermission
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        if (needsMic && !micGranted) {
            viewModel.setAudioSource(AudioSourceOption.NONE)
            viewModel.notifyMessage("Microphone denied — continuing with Muted capture.")
        }
        viewModel.requestStartRecording()
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { destUri ->
        val target = exportingItem
        if (destUri != null && target != null) {
            viewModel.exportToCustomUri(
                item = target,
                destUri = destUri,
                trimStartMs = pendingExportTrimRange.first,
                trimEndMs = pendingExportTrimRange.second,
            )
            exportingItem = null
        }
    }

    val deleteConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.consumePendingDeleteSender()
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.refreshLibrary()
            viewModel.notifyMessage("Recording deleted")
        }
    }

    LaunchedEffect(pendingDeleteSender) {
        val sender = pendingDeleteSender ?: return@LaunchedEffect
        deleteConfirmLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.exportCompletedEvents.collect {
            val activity = context.findActivity()
            if (activity != null) {
                adManager.showInterstitialAfterAction(
                    activity = activity,
                    bypassIfBoostActive = isProBoostUnlocked,
                    onComplete = {},
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.projectionLaunchTrigger.collect {
            val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                projectionManager.createScreenCaptureIntent(
                    MediaProjectionConfig.createConfigForDefaultDisplay()
                )
            } else {
                projectionManager.createScreenCaptureIntent()
            }
            projectionLauncher.launch(captureIntent)
        }
    }

    // Minimize once countdown completes and service starts
    LaunchedEffect(serviceState) {
        if (serviceState is RecorderServiceState.Recording && settings.minimizeOnStart) {
            onMinimizeApp()
        }
    }

    val startRecordingWithPermissions = {
        val missingPermissions = buildList {
            if (settings.audioSource.needsMicPermission &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (missingPermissions.isNotEmpty()) {
            runtimePermissionsLauncher.launch(missingPermissions.toTypedArray())
        } else {
            viewModel.requestStartRecording()
        }
    }

    val shareItem: (RecordingItem) -> Unit = { item ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, item.uri)
            putExtra(Intent.EXTRA_TITLE, item.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share HD MP4 Recording"))
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        if (route == ROUTE_LIBRARY) {
            viewModel.refreshLibrary()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        AdBannerSlot(isAdsInitialized = isAdsInitialized)
                        NavigationBar(
                            containerColor = StudioSurface,
                            tonalElevation = 0.dp,
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = OnCobaltContainer,
                                        selectedTextColor = CobaltPrimary,
                                        indicatorColor = CobaltContainer,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f),
                ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = StudioSurface,
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        TopDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = OnCobaltContainer,
                                    selectedTextColor = CobaltPrimary,
                                    indicatorColor = CobaltContainer,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_STUDIO) {
                        StudioScreen(
                            settings = settings,
                            serviceState = serviceState,
                            countdownSecondsLeft = countdownSecondsLeft,
                            storageStats = storageStats,
                            recentRecordings = recordings,
                            isProBoostUnlocked = isProBoostUnlocked,
                            isRewardedReady = isRewardedReady,
                            isRewardedLoading = isRewardedLoading,
                            hasOverlayPermission = hasOverlayPermission,
                            loadThumbnail = viewModel::loadThumbnail,
                            onStartRecording = startRecordingWithPermissions,
                            onCancelCountdown = viewModel::cancelCountdown,
                            onPauseRecording = viewModel::pauseRecording,
                            onResumeRecording = viewModel::resumeRecording,
                            onStopRecording = viewModel::stopRecording,
                            onWatchRewardedAd = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    adManager.showRewardedAd(
                                        activity = activity,
                                        onRewardEarned = { viewModel.unlockProBoost() },
                                        onFailed = {
                                            viewModel.notifyMessage("Rewarded ad unavailable right now. Please try again.")
                                        },
                                        onDismissedWithoutReward = {
                                            viewModel.notifyMessage("Watch the full ad to unlock 20 Mbps Studio HD.")
                                        },
                                    )
                                }
                            },
                            onRequestOverlayPermission = requestOverlayPermission,
                            onSelectAudioSource = viewModel::setAudioSource,
                            onCycleResolution = {
                                val list = ResolutionPreset.entries
                                val next = list[(list.indexOf(settings.resolution) + 1) % list.size]
                                viewModel.setResolution(next)
                            },
                            onCycleFrameRate = {
                                val list = FrameRateOption.entries
                                val next = list[(list.indexOf(settings.frameRate) + 1) % list.size]
                                viewModel.setFrameRate(next)
                            },
                            onCycleBitrate = {
                                val list = BitrateOption.entries
                                val next = list[(list.indexOf(settings.bitrate) + 1) % list.size]
                                viewModel.setBitrate(next)
                            },
                            onCycleCountdown = {
                                val list = CountdownOption.entries
                                val next = list[(list.indexOf(settings.countdown) + 1) % list.size]
                                viewModel.setCountdown(next)
                            },
                            onOpenSettings = { navigateTab(ROUTE_SETTINGS) },
                            onOpenLibrary = { navigateTab(ROUTE_LIBRARY) },
                            onPlayRecording = { playingItem = it },
                            onTrimRecording = { trimmingItem = it },
                            onExportRecording = { exportingItem = it },
                            onShareRecording = shareItem,
                            onRenameRecording = { renamingItem = it },
                            onDeleteRecording = { deletingItem = it },
                        )
                    }

                    composable(ROUTE_LIBRARY) {
                        LibraryScreen(
                            recordings = recordings,
                            isLoading = isLoadingLibrary,
                            searchQuery = searchQuery,
                            sortOrder = sortOrder,
                            loadThumbnail = viewModel::loadThumbnail,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSortOrderChange = viewModel::updateSortOrder,
                            onRefresh = viewModel::refreshLibrary,
                            onStartRecordingClick = { navigateTab(ROUTE_STUDIO) },
                            onPlayRecording = { playingItem = it },
                            onTrimRecording = { trimmingItem = it },
                            onExportRecording = { exportingItem = it },
                            onShareRecording = shareItem,
                            onRenameRecording = { renamingItem = it },
                            onDeleteRecording = { deletingItem = it },
                            onDeleteMultiple = { items -> viewModel.deleteMultipleRecordings(items) },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            storageStats = storageStats,
                            isRecordingActive = serviceState != RecorderServiceState.Idle || countdownSecondsLeft != null,
                            hasOverlayPermission = hasOverlayPermission,
                            onSelectResolution = viewModel::setResolution,
                            onSelectFrameRate = viewModel::setFrameRate,
                            onSelectBitrate = viewModel::setBitrate,
                            onSelectAudioSource = viewModel::setAudioSource,
                            onSelectCountdown = viewModel::setCountdown,
                            onSelectOrientation = viewModel::setOrientation,
                            onToggleMinimizeOnStart = viewModel::setMinimizeOnStart,
                            onToggleFloatingTimer = viewModel::setFloatingTimerEnabled,
                            onRequestOverlayPermission = requestOverlayPermission,
                        )
                    }
                }
                }
                if (useNavRail) {
                    AdBannerSlot(isAdsInitialized = isAdsInitialized)
                }
            }
        }

        InAppFloatingTimerOverlay(
            serviceState = serviceState,
            countdownSecondsLeft = countdownSecondsLeft,
            floatingTimerEnabled = settings.floatingTimerEnabled,
            hasOverlayPermission = hasOverlayPermission,
            onPauseClick = viewModel::pauseRecording,
            onResumeClick = viewModel::resumeRecording,
            onStopClick = viewModel::stopRecording,
            onRequestOverlayPermission = requestOverlayPermission,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 16.dp),
        )
    }

    playingItem?.let { item ->
        VideoPlayerDialog(
            item = item,
            onDismiss = {
                playingItem = null
                val activity = context.findActivity()
                if (activity != null) {
                    adManager.showInterstitialAfterAction(
                        activity = activity,
                        bypassIfBoostActive = isProBoostUnlocked,
                        onComplete = {},
                    )
                }
            },
            onTrim = {
                playingItem = null
                trimmingItem = item
            },
            onShare = { shareItem(item) },
            onExport = {
                playingItem = null
                exportingItem = item
            },
        )
    }

    trimmingItem?.let { item ->
        TrimVideoDialog(
            item = item,
            isSaving = isExporting,
            loadTimelineFrames = viewModel::loadTimelineFrames,
            onDismiss = { trimmingItem = null },
            onSaveToLibrary = { fileName, startMs, endMs ->
                viewModel.saveTrimmedToLibrary(item, fileName, startMs, endMs)
                trimmingItem = null
            },
            onExportToDownloads = { startMs, endMs ->
                viewModel.exportToDownloads(item, startMs, endMs)
                trimmingItem = null
            },
        )
    }

    exportingItem?.let { item ->
        ExportMp4BottomSheet(
            item = item,
            isExporting = isExporting,
            loadTimelineFrames = viewModel::loadTimelineFrames,
            onDismiss = { if (!isExporting) exportingItem = null },
            onQuickExportDownloads = { startMs, endMs ->
                viewModel.exportToDownloads(item, startMs, endMs)
                exportingItem = null
            },
            onPickCustomFolder = { startMs, endMs ->
                pendingExportTrimRange = startMs to endMs
                val suggestedName = "${item.displayName.removeSuffix(".mp4")}_HD.mp4"
                createDocumentLauncher.launch(suggestedName)
            },
        )
    }

    renamingItem?.let { item ->
        RenameRecordingDialog(
            item = item,
            onDismiss = { renamingItem = null },
            onConfirm = { newTitle ->
                viewModel.renameRecording(item, newTitle)
                renamingItem = null
            },
        )
    }

    deletingItem?.let { item ->
        DeleteConfirmDialog(
            item = item,
            onDismiss = { deletingItem = null },
            onConfirm = {
                viewModel.deleteRecording(item)
                deletingItem = null
            },
        )
    }
}
