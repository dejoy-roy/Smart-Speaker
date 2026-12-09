package com.example.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.credentials.CredentialManager
import com.example.firebase.signOutWithCleanup
import com.example.model.AppLanguage
import com.example.model.VisualizerStyle
import com.example.service.AutoEqForegroundService
import com.example.ui.components.AutoAppliedProfileBanner
import com.example.ui.components.DockedBottomVisualizerStrip
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.CleanerTesterScreen
import com.example.ui.screens.ControllerScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.expressiveBreath
import com.example.ui.theme.expressivePressScale

const val ROUTE_CONTROLLER = "controller"
const val ROUTE_EQUALIZER = "equalizer"
const val ROUTE_CLEANER = "cleaner"

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: SpeakerViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val language by viewModel.language.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val audioFxState by viewModel.audioFxState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val testerCleanerState by viewModel.testerCleanerState.collectAsStateWithLifecycle()
    val visualizerState by viewModel.visualizerState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()

    val strings = stringsFor(language)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CONTROLLER
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onBluetoothPermissionUpdated()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onAudioPermissionUpdated()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshBluetoothStatus()
    }

    val requestBluetoothPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.onBluetoothPermissionUpdated()
        }
    }

    val requestAudioPermission = {
        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val openBluetoothSettings = {
        runCatching {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
        Unit
    }

    val enableBluetooth = {
        runCatching {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }.onFailure {
            openBluetoothSettings()
        }
        Unit
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !bluetoothState.hasBluetoothPermission) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    LaunchedEffect(audioFxState.backgroundAutoEqEnabled, bluetoothState.hasBluetoothPermission) {
        if (audioFxState.backgroundAutoEqEnabled) {
            AutoEqForegroundService.start(context)
        } else {
            AutoEqForegroundService.stop(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshBluetoothStatus()
                    viewModel.onAudioPermissionUpdated()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navTabs = listOf(
        NavTabItem(
            route = ROUTE_CONTROLLER,
            label = strings.navController,
            selectedIcon = Icons.Rounded.Speaker,
            unselectedIcon = Icons.Outlined.Speaker,
            testTag = "nav_tab_controller"
        ),
        NavTabItem(
            route = ROUTE_EQUALIZER,
            label = strings.navEqualizer,
            selectedIcon = Icons.Rounded.Equalizer,
            unselectedIcon = Icons.Outlined.Equalizer,
            testTag = "nav_tab_equalizer"
        ),
        NavTabItem(
            route = ROUTE_CLEANER,
            label = strings.navCleaner,
            selectedIcon = Icons.Rounded.WaterDrop,
            unselectedIcon = Icons.Outlined.WaterDrop,
            testTag = "nav_tab_cleaner"
        )
    )

    val navigateToTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val isActive = bluetoothState.isConnected ||
                                mediaState.isMusicActive ||
                                mediaState.isSoundcheckPlaying
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .size(34.dp)
                                    .expressiveBreath(
                                        active = isActive,
                                        minScale = 0.94f,
                                        maxScale = 1.08f,
                                        durationMillis = 1200
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speaker,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        val langInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .minimumInteractiveComponentSize()
                                .expressivePressScale(langInteraction, pressedScale = 0.91f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = langInteraction,
                                    indication = ripple(color = MaterialTheme.colorScheme.primary)
                                ) { viewModel.toggleLanguage() }
                                .testTag("language_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = "Switch language",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                AnimatedContent(
                                    targetState = language,
                                    transitionSpec = {
                                        ContentTransform(
                                            targetContentEnter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
                                            initialContentExit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f),
                                            sizeTransform = null
                                        )
                                    },
                                    label = "languageLabelMorph"
                                ) { lang ->
                                    Text(
                                        text = if (lang == AppLanguage.BENGALI) "EN" else "বাংলা",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showAccountSheet = true },
                            modifier = Modifier.testTag("topbar_cloud_account_button")
                        ) {
                            val syncIcon = when (cloudSyncState) {
                                is CloudSyncUiState.Syncing -> Icons.Rounded.CloudSync
                                is CloudSyncUiState.Synced -> Icons.Rounded.CloudDone
                                is CloudSyncUiState.Error -> Icons.Rounded.CloudOff
                            }
                            val syncTint = when (cloudSyncState) {
                                is CloudSyncUiState.Syncing -> MaterialTheme.colorScheme.primary
                                is CloudSyncUiState.Synced -> MaterialTheme.colorScheme.tertiary
                                is CloudSyncUiState.Error -> MaterialTheme.colorScheme.error
                            }
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = strings.cloudAccountTitle,
                                tint = syncTint
                            )
                        }

                        IconButton(
                            onClick = openBluetoothSettings,
                            modifier = Modifier
                                .expressiveBreath(
                                    active = bluetoothState.isConnected,
                                    minScale = 0.95f,
                                    maxScale = 1.10f,
                                    durationMillis = 1350
                                )
                                .testTag("topbar_bt_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = strings.openBtSettings,
                                tint = if (bluetoothState.isConnected) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.14f else 1.0f,
                                animationSpec = ExpressiveMotion.SpatialFast,
                                label = "navIconScale"
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.14f else 1.0f,
                                animationSpec = ExpressiveMotion.SpatialFast,
                                label = "railIconScale"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        AnimatedVisibility(
                            visible = audioFxState.autoAppliedBanner != null,
                            enter = fadeIn(tween(220)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
                            exit = fadeOut(tween(180)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
                        ) {
                            audioFxState.autoAppliedBanner?.let { banner ->
                                AutoAppliedProfileBanner(
                                    banner = banner,
                                    strings = strings,
                                    onDismiss = viewModel::dismissAutoAppliedBanner
                                )
                            }
                        }

                        val routeOrder = mapOf(
                            ROUTE_CONTROLLER to 0,
                            ROUTE_EQUALIZER to 1,
                            ROUTE_CLEANER to 2
                        )
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_CONTROLLER,
                            enterTransition = {
                                val fromIdx = routeOrder[initialState.destination.route] ?: 0
                                val toIdx = routeOrder[targetState.destination.route] ?: 0
                                val dir = if (toIdx >= fromIdx) 1 else -1
                                slideInHorizontally(
                                    animationSpec = ExpressiveMotion.OffsetSpatialSpec,
                                    initialOffsetX = { fullW -> dir * (fullW / 6) }
                                ) + fadeIn(tween(240, easing = ExpressiveMotion.EmphasizedEasing)) + scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = ExpressiveMotion.SpatialDefault
                                )
                            },
                            exitTransition = {
                                val fromIdx = routeOrder[initialState.destination.route] ?: 0
                                val toIdx = routeOrder[targetState.destination.route] ?: 0
                                val dir = if (toIdx >= fromIdx) -1 else 1
                                slideOutHorizontally(
                                    animationSpec = tween(220, easing = ExpressiveMotion.EmphasizedEasing),
                                    targetOffsetX = { fullW -> dir * (fullW / 8) }
                                ) + fadeOut(tween(180)) + scaleOut(
                                    targetScale = 0.97f,
                                    animationSpec = tween(180)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(ROUTE_CONTROLLER) {
                                ControllerScreen(
                                    bluetoothState = bluetoothState,
                                    audioFxState = audioFxState,
                                    mediaState = mediaState,
                                    visualizerState = visualizerState,
                                    strings = strings,
                                    onRequestPermission = requestBluetoothPermission,
                                    onRequestAudioPermission = requestAudioPermission,
                                    onEnableBluetooth = enableBluetooth,
                                    onOpenBluetoothSettings = openBluetoothSettings,
                                    onVolumeChange = viewModel::setMasterVolume,
                                    onVolumeStep = viewModel::adjustVolume,
                                    onToggleMute = viewModel::toggleMute,
                                    onLoudnessToggle = viewModel::setLoudnessEnabled,
                                    onLoudnessGainChange = viewModel::setLoudnessGain,
                                    onLimiterToggle = viewModel::setLimiterEnabled,
                                    onLimiterThresholdChange = viewModel::setLimiterThreshold,
                                    onSelectVisualizerStyle = viewModel::setVisualizerStyle,
                                    onMediaPrevious = viewModel::sendMediaPrevious,
                                    onMediaPlayPause = viewModel::sendMediaPlayPause,
                                    onMediaNext = viewModel::sendMediaNext,
                                    onToggleSoundcheck = viewModel::toggleSoundcheckGroove,
                                    onOpenCleanerTab = { navigateToTab(ROUTE_CLEANER) }
                                )
                            }

                            composable(ROUTE_EQUALIZER) {
                                EqualizerScreen(
                                    audioFxState = audioFxState,
                                    mediaState = mediaState,
                                    strings = strings,
                                    onEqEnabledChange = viewModel::setEqualizerEnabled,
                                    onSelectPreset = viewModel::selectPreset,
                                    onBassToggle = viewModel::setBassBoostEnabled,
                                    onBassStrengthChange = viewModel::setBassStrength,
                                    onTrebleChange = viewModel::setTreble,
                                    onBandLevelChange = viewModel::setBandLevel,
                                    onLimiterToggle = viewModel::setLimiterEnabled,
                                    onLimiterThresholdChange = viewModel::setLimiterThreshold,
                                    onToggleSoundcheck = viewModel::toggleSoundcheckGroove,
                                    onApplySavedProfile = viewModel::applySavedProfile,
                                    onDeleteSavedProfile = viewModel::deleteSavedProfile
                                )
                            }

                            composable(ROUTE_CLEANER) {
                                CleanerTesterScreen(
                                    state = testerCleanerState,
                                    currentVolumePercent = audioFxState.volumePercent,
                                    strings = strings,
                                    onOptimizeVolume = viewModel::optimizeVolumeForCleaner,
                                    onSelectCleanerMode = viewModel::selectCleanerMode,
                                    onToggleCleaner = viewModel::toggleCleaner,
                                    onStartStereoTest = viewModel::startStereoTest,
                                    onStopAll = viewModel::stopAcousticJobs
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = visualizerState.style != VisualizerStyle.OFF,
                            enter = fadeIn(tween(220)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
                            exit = fadeOut(tween(180)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
                        ) {
                            DockedBottomVisualizerStrip(
                                state = visualizerState,
                                strings = strings,
                                onCycleStyle = viewModel::cycleVisualizerStyle
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.cloudAccountTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = viewModel.displayName.ifBlank { strings.signedInAsLabel },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        viewModel.userEmail?.takeIf { it.isNotBlank() && it != viewModel.displayName }?.let { email ->
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = when (cloudSyncState) {
                        is CloudSyncUiState.Syncing -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        is CloudSyncUiState.Synced -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        is CloudSyncUiState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when (cloudSyncState) {
                            is CloudSyncUiState.Syncing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            is CloudSyncUiState.Synced -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.40f)
                            is CloudSyncUiState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (val sync = cloudSyncState) {
                            is CloudSyncUiState.Syncing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.cloudSyncing,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            is CloudSyncUiState.Synced -> {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${strings.cloudSyncActive} (${sync.profileCount})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            is CloudSyncUiState.Error -> {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${strings.cloudSyncErrorPrefix} ${sync.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.syncNow() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cloud_sync_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = strings.cloudSyncNow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            showAccountSheet = false
                            signOutWithCleanup(
                                credentialManager = credentialManager,
                                scope = coroutineScope,
                                onBeforeSignOut = { viewModel.prepareForSignOut() }
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = strings.signOutLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
