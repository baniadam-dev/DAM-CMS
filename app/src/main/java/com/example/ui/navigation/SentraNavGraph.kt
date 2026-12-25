package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.CameraEntity
import com.example.data.model.StreamStatus
import com.example.ui.components.AddEditCameraSheet
import com.example.ui.components.ThemePickerBottomSheet
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CameraDetailScreen
import com.example.ui.screens.CamerasScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.RecordingPlayerScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RecordCrimson
import com.example.ui.viewmodel.CmsViewModel

private data class TopLevelNavItem<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun SentraAppShell(
    viewModel: CmsViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val cameras by viewModel.cameras.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val gridMode by viewModel.gridMode.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val selectedZone by viewModel.selectedZone.collectAsStateWithLifecycle()
    val selectedCameraId by viewModel.selectedCameraId.collectAsStateWithLifecycle()
    val streamStatuses by viewModel.streamStatuses.collectAsStateWithLifecycle()
    val activeRecordings by viewModel.activeRecordings.collectAsStateWithLifecycle()
    val reconnectNonces by viewModel.reconnectNonces.collectAsStateWithLifecycle()
    val storageUsedBytes by viewModel.storageUsedBytes.collectAsStateWithLifecycle()

    var showCameraSheet by remember { mutableStateOf(false) }
    var editingCamera by remember { mutableStateOf<CameraEntity?>(null) }
    var showThemeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navItems = remember {
        listOf(
            TopLevelNavItem(
                route = MonitorRoute,
                label = "Monitor",
                selectedIcon = Icons.Filled.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                testTag = "nav_monitor"
            ),
            TopLevelNavItem(
                route = RecordingsRoute,
                label = "Rekaman",
                selectedIcon = Icons.Filled.VideoLibrary,
                unselectedIcon = Icons.Outlined.VideoLibrary,
                testTag = "nav_recordings"
            ),
            TopLevelNavItem(
                route = CamerasRoute,
                label = "Kamera",
                selectedIcon = Icons.Filled.Videocam,
                unselectedIcon = Icons.Outlined.Videocam,
                testTag = "nav_cameras"
            ),
            TopLevelNavItem(
                route = SettingsRoute,
                label = "Setelan",
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute(MonitorRoute::class) ||
            dest.hasRoute(RecordingsRoute::class) ||
            dest.hasRoute(CamerasRoute::class) ||
            dest.hasRoute(SettingsRoute::class)
    } ?: true

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail && isTopLevel) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    val badgeCount = when (item.route) {
                                        MonitorRoute -> activeRecordings.size
                                        RecordingsRoute -> recordings.size
                                        else -> 0
                                    }
                                    NavIconWithOptionalBadge(
                                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                        label = item.label,
                                        badgeCount = badgeCount,
                                        isRecordBadge = item.route == MonitorRoute
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    val badgeCount = when (item.route) {
                                        MonitorRoute -> activeRecordings.size
                                        RecordingsRoute -> recordings.size
                                        else -> 0
                                    }
                                    NavIconWithOptionalBadge(
                                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                        label = item.label,
                                        badgeCount = badgeCount,
                                        isRecordBadge = item.route == MonitorRoute
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = MonitorRoute,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<MonitorRoute> {
                            MonitorScreen(
                                cameras = cameras,
                                gridMode = gridMode,
                                currentPage = currentPage,
                                selectedZone = selectedZone,
                                selectedCameraId = selectedCameraId,
                                streamStatuses = streamStatuses,
                                activeRecordings = activeRecordings,
                                reconnectNonces = reconnectNonces,
                                autoReconnect = settings.autoReconnect,
                                defaultStreamQuality = settings.defaultStreamQuality,
                                isScreenActive = currentDestination?.hasRoute(MonitorRoute::class) == true,
                                onGridModeChange = viewModel::setGridMode,
                                onPageChange = viewModel::setPage,
                                onSelectZone = viewModel::selectZone,
                                onSelectCamera = viewModel::selectCamera,
                                onOpenDetail = { camId ->
                                    navController.navigate(CameraDetailRoute(camId))
                                },
                                onToggleRecord = viewModel::toggleRecording,
                                onRecordAllVisible = viewModel::recordAllVisible,
                                onStopAllRecordings = viewModel::stopAllRecordings,
                                onSnapshot = viewModel::captureSnapshot,
                                onToggleMute = viewModel::toggleMute,
                                onToggleCameraQuality = viewModel::toggleCameraStreamQuality,
                                onApplyQualityAll = viewModel::applyStreamQualityToAll,
                                onReconnectCamera = viewModel::reconnectCamera,
                                onReconnectAll = viewModel::reconnectAll,
                                onStatusChanged = viewModel::updateStreamStatus,
                                onRegisterTextureView = viewModel::registerTextureView,
                                onUnregisterTextureView = viewModel::unregisterTextureView,
                                onAddCameraClick = {
                                    editingCamera = null
                                    showCameraSheet = true
                                },
                                onLoadDemoPresets = viewModel::loadPublicDemoPresets,
                                onOpenThemePicker = { showThemeSheet = true }
                            )
                        }

                        composable<RecordingsRoute> {
                            RecordingsScreen(
                                recordings = recordings,
                                storageUsedBytes = storageUsedBytes,
                                onPlayRecording = { rec ->
                                    navController.navigate(RecordingPlayerRoute(rec.id))
                                },
                                onExportRecording = viewModel::exportRecordingToGallery,
                                onDeleteRecording = viewModel::deleteRecording
                            )
                        }

                        composable<CamerasRoute> {
                            CamerasScreen(
                                cameras = cameras,
                                streamStatuses = streamStatuses,
                                onAddCamera = {
                                    editingCamera = null
                                    showCameraSheet = true
                                },
                                onEditCamera = { cam ->
                                    editingCamera = cam
                                    showCameraSheet = true
                                },
                                onDuplicateCamera = viewModel::duplicateCamera,
                                onDeleteCamera = viewModel::deleteCamera,
                                onPreviewCamera = { camId ->
                                    navController.navigate(CameraDetailRoute(camId))
                                },
                                onLoadDemoPresets = viewModel::loadPublicDemoPresets
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                settings = settings,
                                storageUsedBytes = storageUsedBytes,
                                recordingCount = recordings.size,
                                onDefaultGridModeChange = viewModel::updateDefaultGridMode,
                                onAutoReconnectChange = viewModel::updateAutoReconnect,
                                onDefaultRtspTcpChange = viewModel::updateDefaultRtspTcp,
                                onBurnTimestampHudChange = viewModel::updateBurnTimestampHud,
                                onRecordingQualityChange = viewModel::updateRecordingQuality,
                                onDefaultStreamQualityChange = viewModel::applyStreamQualityToAll,
                                onMuteInMultiViewChange = viewModel::updateMuteInMultiView,
                                onAppearanceModeChange = viewModel::updateAppearanceMode,
                                onThemeAccentChange = viewModel::updateThemeAccent,
                                onUseDynamicColorChange = viewModel::updateUseDynamicColor,
                                onClearAllRecordings = viewModel::clearAllRecordings,
                                onOpenAbout = { navController.navigate(AboutRoute) }
                            )
                        }

                        composable<AboutRoute> {
                            AboutScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<CameraDetailRoute> { entry ->
                            val args = entry.toRoute<CameraDetailRoute>()
                            val camera = cameras.firstOrNull { it.id == args.cameraId }
                            if (camera == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                CameraDetailScreen(
                                    camera = camera,
                                    allCameras = cameras,
                                    cameraRecordings = recordings.filter { it.cameraId == camera.id },
                                    status = streamStatuses[camera.id] ?: StreamStatus.CONNECTING,
                                    recordingState = activeRecordings[camera.id],
                                    reconnectNonce = reconnectNonces[camera.id] ?: 0,
                                    autoReconnect = settings.autoReconnect,
                                    onBack = { navController.popBackStack() },
                                    onSwitchCamera = { targetId ->
                                        navController.navigate(CameraDetailRoute(targetId)) {
                                            popUpTo(CameraDetailRoute(args.cameraId)) { inclusive = true }
                                        }
                                    },
                                    onEditCamera = { cam ->
                                        editingCamera = cam
                                        showCameraSheet = true
                                    },
                                    onToggleRecord = { viewModel.toggleRecording(camera) },
                                    onSnapshot = { viewModel.captureSnapshot(camera) },
                                    onToggleMute = { viewModel.toggleMute(camera) },
                                    onStreamQualityChange = { q -> viewModel.setCameraStreamQuality(camera, q) },
                                    onReconnect = { viewModel.reconnectCamera(camera.id) },
                                    onSendPtz = { dir -> viewModel.sendPtzCommand(camera, dir) },
                                    onOpenRecording = { recId ->
                                        navController.navigate(RecordingPlayerRoute(recId))
                                    },
                                    onStatusChanged = { st -> viewModel.updateStreamStatus(camera.id, st) },
                                    onRegisterTextureView = { tv -> viewModel.registerTextureView(camera.id, tv) },
                                    onUnregisterTextureView = { tv -> viewModel.unregisterTextureView(camera.id, tv) }
                                )
                            }
                        }

                        composable<RecordingPlayerRoute> { entry ->
                            val args = entry.toRoute<RecordingPlayerRoute>()
                            val recording = recordings.firstOrNull { it.id == args.recordingId }
                            if (recording == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                RecordingPlayerScreen(
                                    recording = recording,
                                    onBack = { navController.popBackStack() },
                                    onExport = { viewModel.exportRecordingToGallery(recording) },
                                    onDelete = { viewModel.deleteRecording(recording) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCameraSheet) {
        AddEditCameraSheet(
            initialCamera = editingCamera,
            defaultRtspTcp = settings.defaultRtspTcp,
            defaultMuted = settings.muteInMultiView,
            defaultStreamQuality = settings.defaultStreamQuality,
            onDismiss = { showCameraSheet = false },
            onSave = { cam ->
                viewModel.saveCamera(cam)
                showCameraSheet = false
            }
        )
    }

    if (showThemeSheet) {
        ThemePickerBottomSheet(
            appearanceMode = settings.appearanceMode,
            themeAccent = settings.themeAccent,
            useDynamicColor = settings.useDynamicColor,
            onAppearanceModeChange = viewModel::updateAppearanceMode,
            onThemeAccentChange = viewModel::updateThemeAccent,
            onDynamicColorChange = viewModel::updateUseDynamicColor,
            onDismiss = { showThemeSheet = false }
        )
    }
}

@Composable
private fun NavIconWithOptionalBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int,
    isRecordBadge: Boolean
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = if (isRecordBadge) RecordCrimson else MaterialTheme.colorScheme.primary
                ) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
