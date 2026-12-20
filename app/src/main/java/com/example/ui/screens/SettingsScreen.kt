package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StackedBarChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ColorMode
import com.example.data.model.LightingStyle
import com.example.data.model.LockScreenBehavior
import com.example.data.model.SoundEffect
import com.example.data.model.StackingBehavior
import com.example.data.model.ThemePreference
import com.example.data.model.enumValueOrDefault
import com.example.data.model.resolveLightingStyle
import com.example.ui.TNotFTab
import com.example.ui.TNotFUiState
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosLargeHeader
import com.example.ui.components.IosRowSeparator
import com.example.ui.components.IosSettingsRow
import com.example.ui.components.IosSwitchRow
import com.example.ui.components.OneUiSliderControl
import com.example.ui.theme.IosBlueDark
import com.example.ui.theme.IosGrayDark
import com.example.ui.theme.IosGreenDark
import com.example.ui.theme.IosIndigoDark
import com.example.ui.theme.IosOrangeDark
import com.example.ui.theme.IosPinkDark
import com.example.ui.theme.IosPurpleDark
import com.example.ui.theme.IosRedDark
import com.example.ui.theme.IosTealDark
import com.example.wake.SystemPermissionHelper
import java.util.Locale

private enum class SettingsSheetType {
    SPEED,
    DURATION,
    THICKNESS,
    GLOW,
    CORNER_RADIUS,
    MARGIN,
    TRANSPARENCY,
    STACKING,
    LOCK_BEHAVIOR,
    SOUND_EFFECTS,
    THEME,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: TNotFUiState,
    onToggleEdgeLighting: (Boolean) -> Unit,
    onToggleBriefPopup: (Boolean) -> Unit,
    onToggleBackgroundMonitoring: (Boolean) -> Unit,
    onToggleForegroundService: (Boolean) -> Unit,
    onToggleRestoreOnBoot: (Boolean) -> Unit,
    onToggleScreenWake: (Boolean) -> Unit,
    onToggleVibrate: (Boolean) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetDurationMs: (Int) -> Unit,
    onSetThicknessDp: (Float) -> Unit,
    onSetGlowIntensity: (Float) -> Unit,
    onSetCornerRadiusDp: (Float) -> Unit,
    onSetMarginDp: (Float) -> Unit,
    onSetTransparency: (Float) -> Unit,
    onSetStackingBehavior: (StackingBehavior) -> Unit,
    onSetLockBehavior: (LockScreenBehavior) -> Unit,
    onSetSoundEffect: (SoundEffect) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onRecoverEngine: () -> Unit,
    onClearHistory: () -> Unit,
    onResetAllOverrides: () -> Unit,
    onNavigateTab: (TNotFTab) -> Unit,
    onOpenAppearanceStudio: () -> Unit,
    onToggleReplaceSystemPopup: (Boolean) -> Unit,
    onOpenDndPolicySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestRealNotification: () -> Unit,
) {
    val context = LocalContext.current
    val global = state.globalConfig
    val style = resolveLightingStyle(global.lightingStyle)
    val colorMode = enumValueOrDefault(global.colorMode, ColorMode.GRADIENT)
    val stacking = enumValueOrDefault(global.stackingBehavior, StackingBehavior.REPLACE)
    val lockBehavior = enumValueOrDefault(global.lockScreenBehavior, LockScreenBehavior.SHOW_OVER_LOCK_SCREEN)
    val soundEffect = enumValueOrDefault(global.soundEffect, SoundEffect.CHIME)
    val themePref = enumValueOrDefault(global.themePreference, ThemePreference.DARK)
    val r = state.readiness

    var openSheet by remember { mutableStateOf<SettingsSheetType?>(null) }
    var showLimitationsDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            IosLargeHeader(
                title = "Settings",
                subtitle = "T-NotF preferences & system permissions",
            )
        }

        // 1. General
        item {
            IosGroupedSection(header = "General") {
                IosSwitchRow(
                    icon = Icons.Rounded.Bolt,
                    iconBackground = IosBlueDark,
                    title = "Edge Lighting",
                    subtitle = "Master switch for all notification lighting",
                    checked = global.edgeLightingEnabled,
                    testTag = "settings_edge_toggle",
                    onCheckedChange = onToggleEdgeLighting,
                )
                IosRowSeparator()
                IosSwitchRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = IosIndigoDark,
                    title = "Brief Pop-Up Pill",
                    subtitle = "Floating translucent alert banner at top",
                    checked = global.showBriefPopup,
                    onCheckedChange = onToggleBriefPopup,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.StackedBarChart,
                    iconBackground = IosPurpleDark,
                    title = "Notification Stacking",
                    subtitle = stacking.description,
                    trailingValue = stacking.displayName,
                    onClick = { openSheet = SettingsSheetType.STACKING },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.RestartAlt,
                    iconBackground = IosRedDark,
                    title = "Reset All App Overrides",
                    subtitle = "${state.customOverrideCount} customized app${if (state.customOverrideCount == 1) "" else "s"}",
                    onClick = { showResetDialog = true },
                )
            }
        }

        // 2. Appearance
        item {
            IosGroupedSection(header = "Appearance") {
                IosSettingsRow(
                    icon = Icons.Rounded.DarkMode,
                    iconBackground = IosIndigoDark,
                    title = "Theme",
                    subtitle = "OLED Dark delivers peak edge contrast",
                    trailingValue = themePref.displayName,
                    testTag = "settings_app_theme",
                    onClick = { openSheet = SettingsSheetType.THEME },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.RoundedCorner,
                    iconBackground = IosTealDark,
                    title = "Screen Corner Radius",
                    subtitle = "Match your display's physical corner curve",
                    trailingValue = "${global.cornerRadiusDp.toInt()} dp",
                    onClick = { openSheet = SettingsSheetType.CORNER_RADIUS },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.SpaceBar,
                    iconBackground = IosBlueDark,
                    title = "Screen Margin",
                    subtitle = "Inset lighting away from bezels",
                    trailingValue = "${global.screenMarginDp.toInt()} dp",
                    onClick = { openSheet = SettingsSheetType.MARGIN },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Opacity,
                    iconBackground = IosPurpleDark,
                    title = "Transparency",
                    subtitle = "Overall edge glow opacity",
                    trailingValue = "${(global.transparency * 100).toInt()}%",
                    onClick = { openSheet = SettingsSheetType.TRANSPARENCY },
                )
            }
        }

        // 3. Lighting
        item {
            IosGroupedSection(header = "Lighting") {
                IosSettingsRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconBackground = IosBlueDark,
                    title = "Lighting Style",
                    subtitle = "${LightingStyle.entries.size} animated effects available",
                    trailingValue = style.displayName,
                    testTag = "settings_lighting_style",
                    onClick = { onNavigateTab(TNotFTab.LIGHTING) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.ColorLens,
                    iconBackground = IosPinkDark,
                    title = "Color Mode",
                    subtitle = "Solid, gradient, or rainbow spectrum",
                    trailingValue = colorMode.displayName,
                    testTag = "settings_lighting_color",
                    onClick = { onNavigateTab(TNotFTab.LIGHTING) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Apps,
                    iconBackground = IosPurpleDark,
                    title = "Individual App Colors",
                    subtitle = "${state.customOverrideCount} customized out of ${state.installedApps.size} apps",
                    testTag = "settings_app_colors",
                    onClick = { onNavigateTab(TNotFTab.APPLICATIONS) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = IosTealDark,
                    title = "Notification Appearance",
                    subtitle = "App Icon First, 11 presets, banners & effects",
                    trailingValue = com.example.data.model.enumValueOrDefault(
                        global.appearancePreset,
                        com.example.data.model.NotificationPreset.CUSTOM_TNOTF,
                    ).displayName,
                    testTag = "settings_appearance_studio",
                    onClick = onOpenAppearanceStudio,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Speed,
                    iconBackground = IosTealDark,
                    title = "Animation Speed",
                    trailingValue = String.format(Locale.US, "%.1fx", global.speedFactor),
                    testTag = "settings_speed",
                    onClick = { openSheet = SettingsSheetType.SPEED },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Timer,
                    iconBackground = IosGreenDark,
                    title = "Animation Duration",
                    trailingValue = "${global.durationMs / 1000}s",
                    testTag = "settings_duration",
                    onClick = { openSheet = SettingsSheetType.DURATION },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.LineWeight,
                    iconBackground = IosIndigoDark,
                    title = "Lighting Thickness",
                    trailingValue = String.format(Locale.US, "%.1f dp", global.thicknessDp),
                    testTag = "settings_thickness",
                    onClick = { openSheet = SettingsSheetType.THICKNESS },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.WbSunny,
                    iconBackground = IosOrangeDark,
                    title = "Glow Intensity",
                    trailingValue = "${(global.glowIntensity * 100).toInt()}%",
                    testTag = "settings_glow",
                    onClick = { openSheet = SettingsSheetType.GLOW },
                )
            }
        }

        // 4. Screen Wake
        item {
            IosGroupedSection(header = "Screen Wake") {
                IosSwitchRow(
                    icon = Icons.Rounded.ScreenLockPortrait,
                    iconBackground = IosBlueDark,
                    title = "Screen Wake",
                    subtitle = "Wake display using Android setTurnScreenOn",
                    checked = global.screenWakeEnabled,
                    testTag = "settings_screen_wake_toggle",
                    onCheckedChange = onToggleScreenWake,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Lock,
                    iconBackground = IosOrangeDark,
                    title = "Lock Screen Behavior",
                    subtitle = lockBehavior.description,
                    trailingValue = if (lockBehavior == LockScreenBehavior.SHOW_OVER_LOCK_SCREEN) "Show" else "Policy",
                    testTag = "settings_lock_behavior",
                    onClick = { openSheet = SettingsSheetType.LOCK_BEHAVIOR },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = if (r.canUseFullScreenIntent && r.postNotificationsGranted) IosGreenDark else IosRedDark,
                    title = "Full-Screen Intent Access",
                    subtitle = if (r.canUseFullScreenIntent) "Allowed for screen-off alerts" else "Required on Android 14+",
                    trailingValue = if (r.canUseFullScreenIntent) "Allowed" else "Allow",
                    onClick = {
                        if (!r.postNotificationsGranted) onRequestNotificationPermission()
                        else SystemPermissionHelper.openFullScreenIntentSettings(context)
                    },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Info,
                    iconBackground = IosTealDark,
                    title = "Send Real Test Notification",
                    subtitle = "Trigger live Screen Wake Engine alert",
                    testTag = "settings_send_real_notif",
                    onClick = onTestRealNotification,
                )
            }
        }

        // 5. Background Service
        item {
            IosGroupedSection(header = "Background Service") {
                IosSwitchRow(
                    icon = Icons.Rounded.Hearing,
                    iconBackground = IosBlueDark,
                    title = "Background Monitoring",
                    subtitle = "Listen for incoming notifications in real time",
                    checked = global.backgroundMonitoringEnabled,
                    onCheckedChange = onToggleBackgroundMonitoring,
                )
                IosRowSeparator()
                IosSwitchRow(
                    icon = Icons.Rounded.Bolt,
                    iconBackground = IosGreenDark,
                    title = "Persistent Lighting Service",
                    subtitle = "Foreground engine for reliable delivery",
                    checked = global.foregroundServiceEnabled,
                    onCheckedChange = onToggleForegroundService,
                )
                IosRowSeparator()
                IosSwitchRow(
                    icon = Icons.Rounded.RestartAlt,
                    iconBackground = IosPurpleDark,
                    title = "Restore After Reboot",
                    subtitle = "Restart service after boot or updates",
                    checked = global.restoreOnBoot,
                    onCheckedChange = onToggleRestoreOnBoot,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Hearing,
                    iconBackground = if (r.notificationListenerGranted) IosGreenDark else IosRedDark,
                    title = "Notification Access",
                    trailingValue = if (r.notificationListenerGranted) "Allowed" else "Allow",
                    onClick = { SystemPermissionHelper.openNotificationListenerSettings(context) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Layers,
                    iconBackground = if (r.canDrawOverlays) IosGreenDark else IosOrangeDark,
                    title = "Overlay Permission",
                    trailingValue = if (r.canDrawOverlays) "Allowed" else "Allow",
                    onClick = { SystemPermissionHelper.openOverlaySettings(context) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Refresh,
                    iconBackground = IosTealDark,
                    title = "Recover Background Engine",
                    subtitle = "Rebind listener and verify service health",
                    onClick = onRecoverEngine,
                )
            }
        }

        // 6. Sounds
        item {
            IosGroupedSection(header = "Sounds") {
                IosSettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    iconBackground = IosPinkDark,
                    title = "Sound Effects",
                    subtitle = soundEffect.description,
                    trailingValue = soundEffect.displayName,
                    testTag = "settings_sound_effects",
                    onClick = { openSheet = SettingsSheetType.SOUND_EFFECTS },
                )
                IosRowSeparator()
                IosSwitchRow(
                    icon = Icons.Rounded.Vibration,
                    iconBackground = IosTealDark,
                    title = "Subtle Vibration",
                    subtitle = "Gentle dual-pulse haptic feedback",
                    checked = global.vibrateEnabled,
                    onCheckedChange = onToggleVibrate,
                )
            }
        }

        // 7. Notifications
        item {
            IosGroupedSection(
                header = "Notifications",
                footer = com.example.wake.SystemDuplicateGuard.oemPopupGuidance(),
            ) {
                IosSwitchRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = if (r.peekSuppressionActive) IosGreenDark else IosIndigoDark,
                    title = "Hide System Pop-Ups",
                    subtitle = when {
                        !global.replaceSystemPopup -> "Prevent double banners when T-NotF is active"
                        !r.systemHeadsUpEnabled -> "System heads-up banners already disabled"
                        r.peekSuppressionActive -> "Active · Calls, sounds & shade icons preserved"
                        !r.notificationPolicyAccessGranted -> "Grant Do Not Disturb Access to enable"
                        else -> "Enabled · Waiting for Edge Lighting"
                    },
                    checked = global.replaceSystemPopup,
                    testTag = "settings_hide_system_popups",
                    onCheckedChange = onToggleReplaceSystemPopup,
                )
                if (global.replaceSystemPopup && !r.notificationPolicyAccessGranted && r.systemHeadsUpEnabled) {
                    IosRowSeparator()
                    IosSettingsRow(
                        icon = Icons.Rounded.Lock,
                        iconBackground = IosOrangeDark,
                        title = "Do Not Disturb Access",
                        subtitle = "Required to hide floating system banners only",
                        trailingValue = "Grant",
                        trailingValueColor = IosOrangeDark,
                        testTag = "settings_grant_dnd_access",
                        onClick = onOpenDndPolicySettings,
                    )
                }
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = if (r.postNotificationsGranted) IosGreenDark else IosRedDark,
                    title = "Notifications Permission",
                    trailingValue = if (r.postNotificationsGranted) "Allowed" else "Allow",
                    onClick = onRequestNotificationPermission,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Lock,
                    iconBackground = IosGrayDark,
                    title = "System Notification Settings",
                    subtitle = "Manage T-NotF alert channels in Android",
                    onClick = {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                        } else {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.parse("package:${context.packageName}")
                            }
                        }
                        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.DeleteOutline,
                    iconBackground = IosRedDark,
                    title = "Clear Activity History",
                    subtitle = "${state.recentAlerts.size} recorded alert${if (state.recentAlerts.size == 1) "" else "s"}",
                    onClick = onClearHistory,
                )
            }
        }

        // 8. Battery
        item {
            IosGroupedSection(
                header = "Battery",
                footer = SystemPermissionHelper.manufacturerBatteryGuidance(),
            ) {
                IosSettingsRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    iconBackground = if (r.ignoringBatteryOptimizations) IosGreenDark else IosOrangeDark,
                    title = "Battery Optimization",
                    subtitle = if (r.ignoringBatteryOptimizations) {
                        "Unrestricted — best wake reliability"
                    } else {
                        "Tap to disable battery sleep limits"
                    },
                    trailingValue = if (r.ignoringBatteryOptimizations) "OK" else "Manage",
                    testTag = "settings_battery_optimization",
                    onClick = { SystemPermissionHelper.openBatteryOptimizationSettings(context) },
                )
            }
        }

        // 9. About T-NotF
        item {
            IosGroupedSection(header = "About T-NotF") {
                IosSettingsRow(
                    icon = Icons.Rounded.Info,
                    iconBackground = IosBlueDark,
                    title = "Version",
                    subtitle = "Samsung-inspired Edge Lighting Engine",
                    trailingValue = "2.0",
                    showDisclosure = false,
                    onClick = null,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconBackground = IosIndigoDark,
                    title = "Android & OEM Limitations",
                    subtitle = "Permissions, OS termination & compatibility",
                    onClick = { showLimitationsDialog = true },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    // Polished iOS-inspired Modal Bottom Sheet
    openSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (sheet) {
                    SettingsSheetType.SPEED -> {
                        Text("Animation Speed", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Speed multiplier",
                            valueLabel = String.format(Locale.US, "%.1fx", global.speedFactor),
                            value = global.speedFactor,
                            valueRange = 0.4f..2.5f,
                            onValueChange = onSetSpeed,
                        )
                    }
                    SettingsSheetType.DURATION -> {
                        Text("Animation Duration", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Auto-stop after",
                            valueLabel = "${global.durationMs / 1000}s",
                            value = global.durationMs / 1000f,
                            valueRange = 2f..15f,
                            steps = 12,
                            onValueChange = { onSetDurationMs(it.toInt().coerceIn(2, 15) * 1000) },
                        )
                    }
                    SettingsSheetType.THICKNESS -> {
                        Text("Lighting Thickness", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Edge border width",
                            valueLabel = String.format(Locale.US, "%.1f dp", global.thicknessDp),
                            value = global.thicknessDp,
                            valueRange = 2f..16f,
                            onValueChange = onSetThicknessDp,
                        )
                    }
                    SettingsSheetType.GLOW -> {
                        Text("Glow Intensity", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Ambient bloom halo",
                            valueLabel = "${(global.glowIntensity * 100).toInt()}%",
                            value = global.glowIntensity,
                            valueRange = 0.15f..1.0f,
                            onValueChange = onSetGlowIntensity,
                        )
                    }
                    SettingsSheetType.CORNER_RADIUS -> {
                        Text("Screen Corner Radius", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Corner curve",
                            valueLabel = "${global.cornerRadiusDp.toInt()} dp",
                            value = global.cornerRadiusDp,
                            valueRange = 8f..52f,
                            onValueChange = onSetCornerRadiusDp,
                        )
                    }
                    SettingsSheetType.MARGIN -> {
                        Text("Screen Margin", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Bezel inset",
                            valueLabel = "${global.screenMarginDp.toInt()} dp",
                            value = global.screenMarginDp,
                            valueRange = 0f..24f,
                            onValueChange = onSetMarginDp,
                        )
                    }
                    SettingsSheetType.TRANSPARENCY -> {
                        Text("Transparency", style = MaterialTheme.typography.headlineMedium)
                        OneUiSliderControl(
                            title = "Opacity",
                            valueLabel = "${(global.transparency * 100).toInt()}%",
                            value = global.transparency,
                            valueRange = 0.15f..1.0f,
                            onValueChange = onSetTransparency,
                        )
                    }
                    SettingsSheetType.STACKING -> {
                        Text("Notification Stacking", style = MaterialTheme.typography.headlineMedium)
                        StackingBehavior.entries.forEach { option ->
                            IosRadioSheetRow(
                                title = option.displayName,
                                subtitle = option.description,
                                selected = stacking == option,
                                onClick = {
                                    onSetStackingBehavior(option)
                                    openSheet = null
                                },
                            )
                        }
                    }
                    SettingsSheetType.LOCK_BEHAVIOR -> {
                        Text("Lock Screen Behavior", style = MaterialTheme.typography.headlineMedium)
                        LockScreenBehavior.entries.forEach { option ->
                            IosRadioSheetRow(
                                title = option.displayName,
                                subtitle = option.description,
                                selected = lockBehavior == option,
                                onClick = {
                                    onSetLockBehavior(option)
                                    openSheet = null
                                },
                            )
                        }
                    }
                    SettingsSheetType.SOUND_EFFECTS -> {
                        Text("Sound Effects", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Tap an option to preview its real Android audio tone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SoundEffect.entries.forEach { effect ->
                            IosRadioSheetRow(
                                title = effect.displayName,
                                subtitle = effect.description,
                                selected = soundEffect == effect,
                                onClick = { onSetSoundEffect(effect) },
                            )
                        }
                    }
                    SettingsSheetType.THEME -> {
                        Text("Theme", style = MaterialTheme.typography.headlineMedium)
                        ThemePreference.entries.forEach { option ->
                            IosRadioSheetRow(
                                title = option.displayName,
                                subtitle = null,
                                selected = themePref == option,
                                onClick = {
                                    onSetTheme(option)
                                    openSheet = null
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { openSheet = null },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all app overrides?") },
            text = { Text("Every installed application will return to your global lighting configuration.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllOverrides()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showLimitationsDialog) {
        AlertDialog(
            onDismissRequest = { showLimitationsDialog = false },
            title = { Text("Android & OEM Limitations") },
            text = {
                Text(
                    "• Real-time detection requires granting Notification Access manually.\n" +
                        "• Drawing over other apps requires the Overlay permission.\n" +
                        "• Android 14+ requires Full-Screen Intent access for screen-off waking.\n" +
                        "• Aggressive OEM task killers (Samsung, Xiaomi, OnePlus, Huawei) can stop background services unless battery optimization is set to Unrestricted."
                )
            },
            confirmButton = {
                TextButton(onClick = { showLimitationsDialog = false }) {
                    Text("Got it")
                }
            },
        )
    }
}

@Composable
private fun IosRadioSheetRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
