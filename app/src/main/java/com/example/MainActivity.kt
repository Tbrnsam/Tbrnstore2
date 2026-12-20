package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ThemePreference
import com.example.data.model.enumValueOrDefault
import com.example.ui.TNotFTab
import com.example.ui.TNotFViewModel
import androidx.compose.animation.AnimatedVisibility
import com.example.ui.components.FullScreenEdgeOverlayHost
import com.example.ui.screens.AppColorsScreen
import com.example.ui.screens.AppearanceStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LightingScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TNotFTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TNotFApp()
        }
    }
}

@Composable
fun TNotFApp(viewModel: TNotFViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshReadiness()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReadiness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val themePref = enumValueOrDefault(state.globalConfig.themePreference, ThemePreference.DARK)
    val useDarkTheme = when (themePref) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshReadiness()
        }
    }

    BackHandler(enabled = state.showAppearanceStudio || state.selectedTab != TNotFTab.HOME) {
        if (state.showAppearanceStudio) {
            viewModel.closeAppearanceStudio()
        } else {
            viewModel.selectTab(TNotFTab.HOME)
        }
    }

    val globalPreviewConfig = remember(state.globalConfig) {
        viewModel.resolveGlobalPreviewConfig()
    }

    TNotFTheme(darkTheme = useDarkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useNavRail) {
                            Column {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    TNotFTab.entries.forEach { tab ->
                                        val selected = state.selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, selected),
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = shortTabLabel(tab),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                indicatorColor = Color.Transparent,
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                TNotFTab.entries.forEach { tab ->
                                    val selected = state.selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = shortTabLabel(tab),
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = state.selectedTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "main_tab_transition",
                            modifier = Modifier.weight(1f),
                        ) { tab ->
                            when (tab) {
                                TNotFTab.HOME -> HomeScreen(
                                    state = state,
                                    previewConfig = globalPreviewConfig,
                                    onToggleMaster = viewModel::setEdgeLightingEnabled,
                                    onToggleTheme = {
                                        val next = if (useDarkTheme) ThemePreference.LIGHT else ThemePreference.DARK
                                        viewModel.setThemePreference(next)
                                    },
                                    onTestScreenOn = { viewModel.triggerScreenOnAlert() },
                                    onTestOverlay = { viewModel.triggerSystemOverlayTest() },
                                    onTestWakeScreen = { viewModel.triggerWakeScreenDemo() },
                                    onStartDelayedWakeTest = { viewModel.startDelayedScreenOffWakeTest(5) },
                                    onCancelDelayedWakeTest = viewModel::cancelDelayedWakeTest,
                                    onRecoverEngine = viewModel::recoverBackgroundEngine,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onNavigateTab = viewModel::selectTab,
                                    onOpenAppearanceStudio = viewModel::openAppearanceStudio,
                                    onClearHistory = viewModel::clearAlertHistory,
                                    onDismissBanner = viewModel::dismissBanner,
                                )

                                TNotFTab.LIGHTING -> LightingScreen(
                                    state = state,
                                    previewConfig = globalPreviewConfig,
                                    onSelectStyle = viewModel::setLightingStyle,
                                    onSelectColorMode = viewModel::setColorMode,
                                    onSelectSolidColor = viewModel::setSolidColor,
                                    onSelectGradientColors = viewModel::setGradientColors,
                                    onSetGradientColorCount = viewModel::setGradientColorCount,
                                    onSetGradientDirection = viewModel::setGradientDirection,
                                    onSetAnimationDirection = viewModel::setAnimationDirection,
                                    onSetLightingPosition = viewModel::setLightingPosition,
                                    onSetStackingBehavior = viewModel::setStackingBehavior,
                                    onSetSpeed = viewModel::setSpeedFactor,
                                    onSetDurationMs = viewModel::setDurationMs,
                                    onSetThicknessDp = viewModel::setThicknessDp,
                                    onSetGlowIntensity = viewModel::setGlowIntensity,
                                    onSetBrightness = viewModel::setBrightness,
                                    onSetTransparency = viewModel::setTransparency,
                                    onSetColorIntensity = viewModel::setColorIntensity,
                                    onSetScreenMarginDp = viewModel::setScreenMarginDp,
                                    onSetCornerRadiusDp = viewModel::setCornerRadiusDp,
                                    onSetCustomPulseRate = viewModel::setCustomPulseRate,
                                    onSetCustomDashRatio = viewModel::setCustomDashRatio,
                                    onSetCustomShimmerAmount = viewModel::setCustomShimmerAmount,
                                    onSetShowBriefPopup = viewModel::setShowBriefPopup,
                                    onTestScreenOn = { viewModel.triggerScreenOnAlert() },
                                )

                                TNotFTab.APPLICATIONS -> AppColorsScreen(
                                    state = state,
                                    resolveAppConfig = viewModel::resolveConfigForApp,
                                    resolveEntityConfig = viewModel::resolveConfigForEntity,
                                    onSaveAppConfig = viewModel::saveAppConfig,
                                    onDuplicateAppProfile = viewModel::duplicateAppProfile,
                                    onToggleAppEnabled = viewModel::toggleAppEnabled,
                                    onResetAppConfig = viewModel::resetAppConfig,
                                    onResetAllConfigs = viewModel::resetAllAppConfigs,
                                    onRefreshApps = viewModel::loadInstalledApps,
                                    onPreviewAppSound = viewModel::previewSound,
                                    onTestAppAlert = { app ->
                                        viewModel.triggerScreenOnAlert(
                                            packageName = app.packageName,
                                            title = app.appLabel,
                                            message = "Individual edge lighting profile preview",
                                        )
                                    },
                                    onOpenAppNotificationSettings = viewModel::openAppSystemNotificationSettings,
                                )

                                TNotFTab.PREVIEW -> PreviewScreen(
                                    state = state,
                                    previewConfig = globalPreviewConfig,
                                    onSetPreviewMode = viewModel::setPreviewMode,
                                    onSelectStyle = viewModel::setLightingStyle,
                                    onSelectSolidColor = viewModel::setSolidColor,
                                    onSelectGradientColors = viewModel::setGradientColors,
                                    onTestScreenOn = { viewModel.triggerScreenOnAlert() },
                                    onTestOverlay = { viewModel.triggerSystemOverlayTest() },
                                    onTestWakeScreen = { viewModel.triggerWakeScreenDemo() },
                                    onStartDelayedWakeTest = { viewModel.startDelayedScreenOffWakeTest(5) },
                                    onCancelDelayedWakeTest = viewModel::cancelDelayedWakeTest,
                                )

                                TNotFTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onToggleEdgeLighting = viewModel::setEdgeLightingEnabled,
                                    onToggleBriefPopup = viewModel::setShowBriefPopup,
                                    onToggleBackgroundMonitoring = viewModel::setBackgroundMonitoringEnabled,
                                    onToggleForegroundService = viewModel::setForegroundServiceEnabled,
                                    onToggleRestoreOnBoot = viewModel::setRestoreOnBoot,
                                    onToggleScreenWake = viewModel::setScreenWakeEnabled,
                                    onToggleVibrate = viewModel::setVibrateEnabled,
                                    onSetSpeed = viewModel::setSpeedFactor,
                                    onSetDurationMs = viewModel::setDurationMs,
                                    onSetThicknessDp = viewModel::setThicknessDp,
                                    onSetGlowIntensity = viewModel::setGlowIntensity,
                                    onSetCornerRadiusDp = viewModel::setCornerRadiusDp,
                                    onSetMarginDp = viewModel::setScreenMarginDp,
                                    onSetTransparency = viewModel::setTransparency,
                                    onSetStackingBehavior = viewModel::setStackingBehavior,
                                    onSetLockBehavior = viewModel::setLockScreenBehavior,
                                    onSetSoundEffect = { viewModel.setSoundEffect(it, preview = true) },
                                    onSetTheme = viewModel::setThemePreference,
                                    onRecoverEngine = viewModel::recoverBackgroundEngine,
                                    onClearHistory = viewModel::clearAlertHistory,
                                    onResetAllOverrides = viewModel::resetAllAppConfigs,
                                    onNavigateTab = viewModel::selectTab,
                                    onOpenAppearanceStudio = viewModel::openAppearanceStudio,
                                    onToggleReplaceSystemPopup = viewModel::setReplaceSystemPopup,
                                    onOpenDndPolicySettings = viewModel::openDndPolicySettings,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onTestRealNotification = { viewModel.triggerRealSystemNotification() },
                                )
                            }
                        }
                    }
                }
            }

            // Notification Appearance Studio (preserves 5 bottom navigation tabs)
            AnimatedVisibility(
                visible = state.showAppearanceStudio,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val selfIcon = remember(state.installedApps) {
                    state.installedApps.firstOrNull { it.isSelf }?.icon
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding(),
                ) {
                    AppearanceStudioScreen(
                        state = state,
                        previewConfig = globalPreviewConfig,
                        appIcon = selfIcon,
                        viewModel = viewModel,
                        onBack = viewModel::closeAppearanceStudio,
                    )
                }
            }

            val activeOverlay = state.activeOverlay
            val overlayIcon = remember(activeOverlay?.config?.packageName) {
                activeOverlay?.let { viewModel.appsRepository.getAppIcon(it.config.packageName) }
            }
            FullScreenEdgeOverlayHost(
                config = activeOverlay?.config,
                title = activeOverlay?.title ?: "",
                message = activeOverlay?.message ?: "",
                appIcon = overlayIcon,
                triggerId = activeOverlay?.triggerId ?: 0L,
                onDismiss = viewModel::dismissOverlay,
            )
        }
    }
}

private fun shortTabLabel(tab: TNotFTab): String = when (tab) {
    TNotFTab.HOME -> "Home"
    TNotFTab.LIGHTING -> "Lighting"
    TNotFTab.APPLICATIONS -> "Apps"
    TNotFTab.PREVIEW -> "Preview"
    TNotFTab.SETTINGS -> "Settings"
}

private fun tabIcon(tab: TNotFTab, selected: Boolean) = when (tab) {
    TNotFTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    TNotFTab.LIGHTING -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    TNotFTab.APPLICATIONS -> if (selected) Icons.Rounded.Apps else Icons.Outlined.Apps
    TNotFTab.PREVIEW -> if (selected) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle
    TNotFTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
