package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.FloatingPillService
import com.example.ui.auth.signOut
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.FeaturesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RulesTabbedScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SnippetsScreen
import com.example.ui.screens.StyleScreen
import com.example.ui.theme.HotPink
import com.example.ui.theme.MutedMauve
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PlumLine
import com.example.ui.theme.StudioCard
import com.example.ui.theme.WarmWhiteInk

private enum class VoxaRoute(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home),
    FEATURES("features", "Features", Icons.Rounded.AutoGraph),
    HISTORY("history", "History", Icons.Rounded.History),
    STYLE("style", "Style", Icons.Rounded.AutoFixHigh),
    DICTIONARY("dictionary", "Dictionary", Icons.AutoMirrored.Rounded.MenuBook),
    SNIPPETS("snippets", "Snippets", Icons.Rounded.ContentPaste),
    RULES("rules", "Rules", Icons.AutoMirrored.Rounded.Rule),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoxaAppShell(
    viewModel: VoxaViewModel,
    userEmail: String?,
    userDisplayName: String?,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val config by viewModel.currentConfig.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val liveReadout by viewModel.liveReadout.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val waveformBars by viewModel.waveformBars.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val groqUsage by viewModel.groqUsage.collectAsStateWithLifecycle()
    val dictationsState by viewModel.dictationsState.collectAsStateWithLifecycle()
    val dictionaryState by viewModel.dictionaryState.collectAsStateWithLifecycle()
    val snippetsState by viewModel.snippetsState.collectAsStateWithLifecycle()
    val availableMics by viewModel.availableMics.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val mutationError by viewModel.mutationError.collectAsStateWithLifecycle()

    var permissionTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasMicPermission = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val hasOverlayPermission = remember(permissionTick) {
        Settings.canDrawOverlays(context)
    }
    val hasNotificationPermission = remember(permissionTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionTick++
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionTick++
    }

    val settingsResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        permissionTick++
    }

    val openOverlaySettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        settingsResultLauncher.launch(intent)
    }

    val openAccessibilitySettings: () -> Unit = {
        settingsResultLauncher.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    val toggleFloatingPill: (Boolean) -> Unit = { enable ->
        if (enable) {
            if (!hasOverlayPermission) {
                openOverlaySettings()
            } else {
                if (!hasMicPermission) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                viewModel.setFloatingPillEnabled(true)
                FloatingPillService.start(context)
            }
        } else {
            viewModel.setFloatingPillEnabled(false)
            FloatingPillService.stop(context)
        }
    }

    LaunchedEffect(localPrefs.floatingPillEnabled, hasOverlayPermission) {
        if (localPrefs.floatingPillEnabled && hasOverlayPermission) {
            FloatingPillService.start(context)
        } else if (!localPrefs.floatingPillEnabled) {
            FloatingPillService.stop(context)
        }
    }

    LaunchedEffect(mutationError) {
        val msg = mutationError
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissMutationError()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VoxaRoute.HOME.route

    val navigateTo: (VoxaRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        val isWideLayout = maxWidth >= 600.dp

        val wideRoutes = listOf(
            VoxaRoute.HOME,
            VoxaRoute.FEATURES,
            VoxaRoute.HISTORY,
            VoxaRoute.STYLE,
            VoxaRoute.DICTIONARY,
            VoxaRoute.SNIPPETS,
            VoxaRoute.SETTINGS,
        )
        val compactRoutes = listOf(
            VoxaRoute.HOME,
            VoxaRoute.HISTORY,
            VoxaRoute.STYLE,
            VoxaRoute.RULES,
            VoxaRoute.SETTINGS,
        )

        val engineReady = viewModel.coordinator.isEngineReady(config, localPrefs)
        val statusLabel = viewModel.coordinator.engineStatusLabel(config, localPrefs)

        Scaffold(
            containerColor = ObsidianCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianCanvas,
                        titleContentColor = WarmWhiteInk,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(HotPink),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.size(16.dp)) {
                                    val bars = listOf(0.28f, 0.62f, 0.92f, 0.56f, 0.32f)
                                    val barW = size.width / 9f
                                    val step = size.width / 5f
                                    bars.forEachIndexed { idx, frac ->
                                        val bh = size.height * frac
                                        val x = idx * step + (step - barW) / 2f
                                        val y = (size.height - bh) / 2f
                                        drawRoundRect(
                                            color = ObsidianCanvas,
                                            topLeft = Offset(x, y),
                                            size = Size(barW, bh),
                                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Voxa",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = CircleShape,
                                color = StudioCard,
                                modifier = Modifier.border(1.dp, PlumLine, CircleShape),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (engineReady) Color(0xFF4ADE80) else HotPink)
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmWhiteInk,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (!isWideLayout) {
                            IconButton(
                                onClick = { navigateTo(VoxaRoute.FEATURES) },
                                modifier = Modifier.testTag("top_features_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Features guide",
                                    tint = if (currentRoute == VoxaRoute.FEATURES.route) HotPink else MutedMauve,
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideLayout) {
                    NavigationBar(
                        containerColor = ObsidianCanvas,
                        contentColor = WarmWhiteInk,
                    ) {
                        compactRoutes.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = HotPink,
                                    selectedTextColor = HotPink,
                                    indicatorColor = HotPink.copy(alpha = 0.14f),
                                    unselectedIconColor = MutedMauve,
                                    unselectedTextColor = MutedMauve,
                                ),
                                modifier = Modifier.testTag("bottom_nav_${dest.route}"),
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
                if (isWideLayout) {
                    NavigationRail(
                        containerColor = ObsidianCanvas,
                        contentColor = WarmWhiteInk,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.size(8.dp))
                        wideRoutes.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = HotPink,
                                    selectedTextColor = HotPink,
                                    indicatorColor = HotPink.copy(alpha = 0.14f),
                                    unselectedIconColor = MutedMauve,
                                    unselectedTextColor = MutedMauve,
                                ),
                                modifier = Modifier.testTag("rail_nav_${dest.route}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = VoxaRoute.HOME.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 920.dp),
                    ) {
                        composable(VoxaRoute.HOME.route) {
                            HomeScreen(
                                config = config,
                                localPrefs = localPrefs,
                                phase = phase,
                                liveReadout = liveReadout,
                                bannerMessage = bannerMessage,
                                waveformBars = waveformBars,
                                stats = stats,
                                groqUsage = groqUsage,
                                dictationsState = dictationsState,
                                hasMicPermission = hasMicPermission,
                                hasOverlayPermission = hasOverlayPermission,
                                accessibilityConnected = accessibilityConnected,
                                isWideLayout = isWideLayout,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onToggleFloatingPill = toggleFloatingPill,
                                onStartRecording = { locked ->
                                    if (!hasMicPermission) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.coordinator.startRecording(
                                            fromOverlay = false,
                                            handsFreeLocked = locked,
                                        )
                                    }
                                },
                                onStopRecording = { viewModel.coordinator.stopRecordingAndProcess() },
                                onLockHandsFree = { viewModel.coordinator.setHandsFreeLocked(true) },
                                onCancelRecording = { viewModel.coordinator.cancelRecording() },
                                onSelectMode = { viewModel.setMode(it) },
                                onCopyText = { viewModel.coordinator.copyToClipboard(it) },
                                onDeleteDictation = { viewModel.deleteDictation(it) },
                                onOpenSettings = { navigateTo(VoxaRoute.SETTINGS) },
                                onDismissBanner = { viewModel.coordinator.clearError() },
                            )
                        }
                        composable(VoxaRoute.FEATURES.route) {
                            FeaturesScreen()
                        }
                        composable(VoxaRoute.HISTORY.route) {
                            HistoryScreen(
                                dictationsState = dictationsState,
                                onCopyText = { viewModel.coordinator.copyToClipboard(it) },
                                onDeleteEntry = { viewModel.deleteDictation(it) },
                            )
                        }
                        composable(VoxaRoute.STYLE.route) {
                            StyleScreen(
                                config = config,
                                onSelectMode = { viewModel.setMode(it) },
                                onSaveCustomInstructions = { viewModel.setCustomInstructions(it) },
                                onSaveWakeName = { viewModel.setWakeName(it) },
                            )
                        }
                        composable(VoxaRoute.DICTIONARY.route) {
                            DictionaryScreen(
                                dictionaryState = dictionaryState,
                                onAddTerm = { h, w -> viewModel.addDictionaryTerm(h, w) },
                                onUpdateTerm = { id, h, w -> viewModel.updateDictionaryTerm(id, h, w) },
                                onDeleteTerm = { viewModel.deleteDictionaryTerm(it) },
                            )
                        }
                        composable(VoxaRoute.SNIPPETS.route) {
                            SnippetsScreen(
                                snippetsState = snippetsState,
                                onAddSnippet = { t, e -> viewModel.addSnippet(t, e) },
                                onUpdateSnippet = { id, t, e -> viewModel.updateSnippet(id, t, e) },
                                onDeleteSnippet = { viewModel.deleteSnippet(it) },
                            )
                        }
                        composable(VoxaRoute.RULES.route) {
                            RulesTabbedScreen(
                                dictionaryState = dictionaryState,
                                snippetsState = snippetsState,
                                onAddTerm = { h, w -> viewModel.addDictionaryTerm(h, w) },
                                onUpdateTerm = { id, h, w -> viewModel.updateDictionaryTerm(id, h, w) },
                                onDeleteTerm = { viewModel.deleteDictionaryTerm(it) },
                                onAddSnippet = { t, e -> viewModel.addSnippet(t, e) },
                                onUpdateSnippet = { id, t, e -> viewModel.updateSnippet(id, t, e) },
                                onDeleteSnippet = { viewModel.deleteSnippet(it) },
                            )
                        }
                        composable(VoxaRoute.SETTINGS.route) {
                            SettingsScreen(
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                config = config,
                                localPrefs = localPrefs,
                                availableMics = availableMics,
                                stats = stats,
                                groqUsage = groqUsage,
                                diagnostics = diagnostics,
                                hasMicPermission = hasMicPermission,
                                hasOverlayPermission = hasOverlayPermission,
                                hasNotificationPermission = hasNotificationPermission,
                                accessibilityConnected = accessibilityConnected,
                                onSelectEngine = { viewModel.setEngine(it) },
                                onSaveGroqKey = { viewModel.setGroqApiKey(it) },
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onSelectMic = { viewModel.setPreferredMic(it) },
                                onRefreshMics = { viewModel.refreshMicrophones() },
                                onToggleHandsFree = { viewModel.setHandsFree(it) },
                                onToggleAutoPaste = { viewModel.setAutoPaste(it) },
                                onToggleAiClean = { viewModel.setAiClean(it) },
                                onToggleNotifyOnPaste = { viewModel.setNotifyOnPaste(it) },
                                onToggleFloatingPill = toggleFloatingPill,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onRequestOverlayPermission = openOverlaySettings,
                                onRequestAccessibilitySettings = openAccessibilitySettings,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onTestPaste = { viewModel.coordinator.testPasteInThreeSeconds() },
                                onSignOut = {
                                    viewModel.setFloatingPillEnabled(false)
                                    FloatingPillService.stop(context)
                                    signOut(credentialManager, scope)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
