package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AlertEventEntity
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.ThemePreference
import com.example.data.model.WakeResultStatus
import com.example.data.model.enumValueOrDefault
import com.example.ui.TNotFTab
import com.example.ui.TNotFUiState
import com.example.ui.components.InteractivePhonePreview
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosLargeHeader
import com.example.ui.components.IosRowSeparator
import com.example.ui.components.IosSettingsRow
import com.example.ui.components.IosSquircleIcon
import com.example.ui.components.IosStatusPill
import com.example.ui.components.IosSwitchRow
import com.example.ui.theme.IosBlueDark
import com.example.ui.theme.IosGreenDark
import com.example.ui.theme.IosIndigoDark
import com.example.ui.theme.IosOrangeDark
import com.example.ui.theme.IosPurpleDark
import com.example.ui.theme.IosRedDark
import com.example.ui.theme.IosTealDark
import com.example.wake.SystemPermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: TNotFUiState,
    previewConfig: ResolvedEdgeConfig,
    onToggleMaster: (Boolean) -> Unit,
    onToggleTheme: () -> Unit,
    onTestScreenOn: () -> Unit,
    onTestOverlay: () -> Unit,
    onTestWakeScreen: () -> Unit,
    onStartDelayedWakeTest: () -> Unit,
    onCancelDelayedWakeTest: () -> Unit,
    onRecoverEngine: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onNavigateTab: (TNotFTab) -> Unit,
    onOpenAppearanceStudio: () -> Unit,
    onClearHistory: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    val context = LocalContext.current
    val currentTheme = enumValueOrDefault(state.globalConfig.themePreference, ThemePreference.DARK)
    val health = state.serviceStatus
    val readiness = state.readiness

    val engineActive = health.listenerConnected && health.foregroundRunning
    val statusLabel = when {
        !state.globalConfig.edgeLightingEnabled -> "Paused"
        engineActive -> "Active"
        health.foregroundRunning || readiness.notificationListenerGranted -> "Standby"
        else -> "Setup"
    }
    val statusColor = when {
        !state.globalConfig.edgeLightingEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        engineActive -> IosGreenDark
        health.foregroundRunning || readiness.notificationListenerGranted -> IosOrangeDark
        else -> IosRedDark
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Large iOS Title Header
        item {
            IosLargeHeader(
                title = "T-NotF",
                subtitle = if (state.globalConfig.edgeLightingEnabled) {
                    "${previewConfig.style.displayName} · ${previewConfig.colorMode.displayName}"
                } else {
                    "Edge lighting paused"
                },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IosStatusPill(label = statusLabel, dotColor = statusColor)
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("toggle_theme_button"),
                        ) {
                            Icon(
                                imageVector = if (currentTheme == ThemePreference.LIGHT) Icons.Rounded.Bedtime else Icons.Rounded.LightMode,
                                contentDescription = "Switch appearance theme",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
            )
        }

        // Feedback Banner
        state.lastDispatchBanner?.let { banner ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Current Lighting Effect Hero Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InteractivePhonePreview(
                        config = previewConfig,
                        previewMode = state.previewMode,
                        sampleTitle = "T-NotF",
                        sampleMessage = previewConfig.style.displayName,
                        compact = true,
                        modifier = Modifier
                            .width(114.dp)
                            .testTag("home_phone_preview"),
                        onTapPreview = onTestScreenOn,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "CURRENT EFFECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = previewConfig.style.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${previewConfig.colorMode.displayName} · ${previewConfig.durationMs / 1000}s · ${previewConfig.lightingPosition.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = onTestScreenOn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_screen_on_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Preview", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Master Switch Card
        item {
            IosGroupedSection(header = "Edge Lighting") {
                IosSwitchRow(
                    icon = Icons.Rounded.Bolt,
                    iconBackground = IosBlueDark,
                    title = "Edge Lighting",
                    subtitle = if (state.globalConfig.edgeLightingEnabled) {
                        "Active across incoming notifications"
                    } else {
                        "Paused globally — alerts won't animate"
                    },
                    checked = state.globalConfig.edgeLightingEnabled,
                    testTag = "master_edge_toggle",
                    onCheckedChange = onToggleMaster,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconBackground = IosIndigoDark,
                    title = "Customize Lighting",
                    subtitle = "20 styles, gradients, margins & speed",
                    trailingValue = previewConfig.style.displayName,
                    testTag = "open_studio_row",
                    onClick = { onNavigateTab(TNotFTab.LIGHTING) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = IosTealDark,
                    title = "Notification Appearance",
                    subtitle = "App Icon First, 11 brand presets & pop-up effects",
                    trailingValue = previewConfig.appearance.preset.displayName,
                    testTag = "open_appearance_studio_row",
                    onClick = onOpenAppearanceStudio,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = IosPurpleDark,
                    title = "Individual App Colors",
                    subtitle = "${state.installedApps.size} apps · ${state.customOverrideCount} customized",
                    testTag = "open_apps_row",
                    onClick = { onNavigateTab(TNotFTab.APPLICATIONS) },
                )
            }
        }

        // Quick Settings Cards (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "QUICK ACTIONS",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.Layers,
                        iconBackground = IosTealDark,
                        title = "Overlay Test",
                        subtitle = if (readiness.canDrawOverlays) "Draw over screen" else "Grant permission",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_overlay_button"),
                        onClick = onTestOverlay,
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.ScreenLockPortrait,
                        iconBackground = IosIndigoDark,
                        title = "Wake Demo",
                        subtitle = "Test wake display",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_wake_display_button"),
                        onClick = onTestWakeScreen,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.countdownSecondsLeft != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onCancelDelayedWakeTest)
                                .border(0.6.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                .testTag("cancel_wake_test_button"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                IosSquircleIcon(icon = Icons.Rounded.Timer, backgroundColor = IosRedDark)
                                Column {
                                    Text(
                                        text = "Cancel (${state.countdownSecondsLeft}s)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "Lock phone now",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    } else {
                        QuickActionTile(
                            icon = Icons.Rounded.Timer,
                            iconBackground = IosOrangeDark,
                            title = "5s Lock Test",
                            subtitle = "Delayed wake test",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_delayed_wake_test_button"),
                            onClick = onStartDelayedWakeTest,
                        )
                    }
                    QuickActionTile(
                        icon = Icons.Rounded.Refresh,
                        iconBackground = IosGreenDark,
                        title = "Recover Engine",
                        subtitle = "Rebind & verify",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("recover_engine_row"),
                        onClick = onRecoverEngine,
                    )
                }
            }
        }

        // Background Service Status
        item {
            IosGroupedSection(header = "Background Service Status") {
                IosSettingsRow(
                    icon = Icons.Rounded.Hearing,
                    iconBackground = when {
                        health.listenerConnected -> IosGreenDark
                        readiness.notificationListenerGranted -> IosOrangeDark
                        else -> IosRedDark
                    },
                    title = "Notification Listener",
                    subtitle = when {
                        health.listenerConnected -> "Connected & detecting alerts"
                        readiness.notificationListenerGranted -> "Enabled — awaiting system bind"
                        else -> "Disabled — tap to enable"
                    },
                    trailingValue = when {
                        health.listenerConnected -> "Active"
                        readiness.notificationListenerGranted -> "Binding"
                        else -> "Off"
                    },
                    trailingValueColor = if (health.listenerConnected) IosGreenDark else IosOrangeDark,
                    onClick = { SystemPermissionHelper.openNotificationListenerSettings(context) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Bolt,
                    iconBackground = if (health.foregroundRunning) IosGreenDark else IosOrangeDark,
                    title = "Lighting Engine",
                    subtitle = if (health.foregroundRunning) {
                        if (health.overlayActive) "Rendering edge overlay" else "Idle · low power mode"
                    } else {
                        "Paused — tap to start engine"
                    },
                    trailingValue = if (health.foregroundRunning) "Running" else "Start",
                    onClick = onRecoverEngine,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconBackground = IosTealDark,
                    title = "Last Detection",
                    subtitle = if (health.lastNotificationAtMs > 0L) {
                        val time = formatTimestamp(health.lastNotificationAtMs)
                        "${health.lastNotificationApp ?: health.lastNotificationPkg ?: "App"} at $time"
                    } else {
                        "No notifications detected yet"
                    },
                    showDisclosure = false,
                    onClick = null,
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.Refresh,
                    iconBackground = IosPurpleDark,
                    title = "Recovery Count",
                    subtitle = buildString {
                        append("${health.recoveryCount} check${if (health.recoveryCount == 1) "" else "s"}")
                        if (health.lastBootRestoreAtMs > 0L) {
                            append(" · Boot: ${formatTimestamp(health.lastBootRestoreAtMs)}")
                        }
                    },
                    trailingValue = "Check",
                    onClick = onRecoverEngine,
                )
            }
        }

        // Permission Status
        item {
            IosGroupedSection(header = "Permissions") {
                IosSettingsRow(
                    icon = Icons.Rounded.Layers,
                    iconBackground = if (readiness.canDrawOverlays) IosGreenDark else IosOrangeDark,
                    title = "Draw Over Apps",
                    subtitle = if (readiness.canDrawOverlays) "Overlay permission granted" else "Required for floating lighting",
                    trailingValue = if (readiness.canDrawOverlays) "Allowed" else "Fix",
                    trailingValueColor = if (readiness.canDrawOverlays) IosGreenDark else IosOrangeDark,
                    onClick = { SystemPermissionHelper.openOverlaySettings(context) },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.ScreenLockPortrait,
                    iconBackground = if (readiness.postNotificationsGranted && readiness.canUseFullScreenIntent) IosGreenDark else IosOrangeDark,
                    title = "Screen Wake & Alerts",
                    subtitle = when {
                        !readiness.postNotificationsGranted -> "Notifications permission needed"
                        !readiness.canUseFullScreenIntent -> "Allow full-screen intent on Android 14+"
                        else -> "Ready for lock-screen display"
                    },
                    trailingValue = if (readiness.postNotificationsGranted && readiness.canUseFullScreenIntent) "Ready" else "Review",
                    onClick = {
                        if (!readiness.postNotificationsGranted) onRequestNotificationPermission()
                        else SystemPermissionHelper.openFullScreenIntentSettings(context)
                    },
                )
                IosRowSeparator()
                IosSettingsRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    iconBackground = if (readiness.ignoringBatteryOptimizations) IosGreenDark else IosOrangeDark,
                    title = "Battery Optimization",
                    subtitle = if (readiness.ignoringBatteryOptimizations) "Unrestricted background activity" else "Recommended to prevent sleep",
                    trailingValue = if (readiness.ignoringBatteryOptimizations) "OK" else "Optimize",
                    onClick = { SystemPermissionHelper.openBatteryOptimizationSettings(context) },
                )
            }
        }

        // Recent Notification Activity
        if (state.recentAlerts.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RECENT ACTIVITY",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                    IosGroupedSection {
                        state.recentAlerts.take(6).forEachIndexed { idx, event ->
                            AlertEventRow(event = event)
                            if (idx < minOf(state.recentAlerts.lastIndex, 5)) {
                                IosRowSeparator(hasIcon = true)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    iconBackground: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IosSquircleIcon(icon = icon, backgroundColor = iconBackground)
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AlertEventRow(event: AlertEventEntity) {
    val status = enumValueOrDefault(event.wakeStatus, WakeResultStatus.FALLBACK_NOTIFICATION_ONLY)
    val timeStr = formatTimestamp(event.timestampMs)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color(event.primaryColorArgb).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (status.name.startsWith("LIMITATION")) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = Color(event.primaryColorArgb),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = event.appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${status.displayName} · ${event.styleName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatTimestamp(ms: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))
