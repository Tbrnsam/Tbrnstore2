package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AnimationDirection
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.LightingPosition
import com.example.data.model.LightingStyle
import com.example.data.model.LockScreenBehavior
import com.example.data.model.SoundEffect
import com.example.data.model.StackingBehavior
import com.example.data.model.ThemePreference

@Entity(tableName = "global_config")
data class GlobalConfigEntity(
    @PrimaryKey val id: Int = 1,
    val edgeLightingEnabled: Boolean = true,
    val lightingStyle: String = LightingStyle.SAMSUNG_BASIC.name,
    val colorMode: String = ColorMode.GRADIENT.name,
    val solidColorArgb: Long = 0xFF3E91FF,
    val gradientStartArgb: Long = 0xFF3E91FF,
    val gradientMidArgb: Long = 0xFF6B5BFF,
    val gradientEndArgb: Long = 0xFF00E5FF,
    val gradientColorCount: Int = 2,
    val speedFactor: Float = 1.0f,
    val durationMs: Int = 5000,
    val thicknessDp: Float = 5.5f,
    val glowIntensity: Float = 0.85f,
    val brightness: Float = 1.0f,
    val transparency: Float = 1.0f,
    val colorIntensity: Float = 1.0f,
    val gradientDirection: String = GradientDirection.CLOCKWISE.name,
    val animationDirection: String = AnimationDirection.CLOCKWISE.name,
    val screenMarginDp: Float = 0f,
    val lightingPosition: String = LightingPosition.FULL_BORDER.name,
    val stackingBehavior: String = StackingBehavior.REPLACE.name,
    val screenWakeEnabled: Boolean = true,
    val lockScreenBehavior: String = LockScreenBehavior.SHOW_OVER_LOCK_SCREEN.name,
    val soundEffect: String = SoundEffect.CHIME.name,
    val vibrateEnabled: Boolean = true,
    val showBriefPopup: Boolean = true,
    val cornerRadiusDp: Float = 36f,
    val themePreference: String = ThemePreference.DARK.name,
    val onboardingDismissed: Boolean = false,
    val backgroundMonitoringEnabled: Boolean = true,
    val foregroundServiceEnabled: Boolean = true,
    val restoreOnBoot: Boolean = true,
    val customPulseRate: Float = 1.6f,
    val customDashRatio: Float = 0.35f,
    val customShimmerAmount: Float = 0.55f,
    // Notification Appearance Studio & App Icon First
    val appearancePreset: String = "CUSTOM_TNOTF",
    val popupDesign: String = "APP_ICON_FIRST",
    val bannerAnimation: String = "APP_ICON_FIRST",
    val iconAnimation: String = "SPRING_POP",
    val bannerPosition: String = "TOP",
    val bannerWidthFraction: Float = 0.92f,
    val bannerHeightDp: Float = 68f,
    val bannerBgColorArgb: Long = 0xFF1A1D24,
    val bannerTransparency: Float = 0.90f,
    val bannerCornerRadiusDp: Float = 24f,
    val bannerBorderThicknessDp: Float = 1.2f,
    val bannerShadowIntensity: Float = 0.55f,
    val bannerBlurEnabled: Boolean = true,
    val iconSizeDp: Float = 36f,
    val iconInitialDelayMs: Int = 550,
    val iconExpandSpeedMs: Int = 420,
    val bannerDurationMs: Int = 4500,
    val showAppIcon: Boolean = true,
    val showAppName: Boolean = true,
    val showTitle: Boolean = true,
    val showMessage: Boolean = true,
    val showTimestamp: Boolean = true,
    val bannerTextSizeSp: Float = 13f,
    val bannerTextColorArgb: Long = 0xFFFFFFFF,
    val groupNotifications: Boolean = true,
    // Privacy & duplicates
    val hideSensitiveContent: Boolean = false,
    val iconOnlyPrivacy: Boolean = false,
    val hidePreviewsOnLockScreen: Boolean = false,
    val preventSystemDuplicates: Boolean = true,
    val replaceSystemPopup: Boolean = false,
    // Edge Mask-inspired advanced effects
    val chargingEdgeEnabled: Boolean = true,
    val chargingColorArgb: Long = 0xFF30D158,
    val lowBatteryEdgeEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 15,
    val lowBatteryColorArgb: Long = 0xFFFF9F0A,
    val musicReactiveEnabled: Boolean = false,
    val incomingCallEdgeEnabled: Boolean = true,
    val incomingCallColorArgb: Long = 0xFF0A84FF,
    val notificationBubblesEnabled: Boolean = true,
)

@Entity(tableName = "app_edge_config")
data class AppEdgeConfigEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val useCustomOverride: Boolean = false,
    val enabled: Boolean = true,
    val colorMode: String = ColorMode.SOLID.name,
    val solidColorArgb: Long = 0xFF3E91FF,
    val gradientStartArgb: Long = 0xFF3E91FF,
    val gradientMidArgb: Long = 0xFF6B5BFF,
    val gradientEndArgb: Long = 0xFF00E5FF,
    val gradientColorCount: Int = 2,
    val lightingStyle: String = LightingStyle.SAMSUNG_BASIC.name,
    val durationMs: Int = 5000,
    val brightness: Float = 1.0f,
    val screenWakeEnabled: Boolean = true,
    val soundEffect: String = SoundEffect.CHIME.name,
    val updatedAtMs: Long = System.currentTimeMillis(),
    // Per-app Appearance Studio overrides
    val appearancePreset: String = "CUSTOM_TNOTF",
    val popupDesign: String = "APP_ICON_FIRST",
    val bannerAnimation: String = "APP_ICON_FIRST",
    val iconAnimation: String = "SPRING_POP",
    val bannerBgColorArgb: Long = 0xFF1A1D24,
    val bannerTransparency: Float = 0.90f,
    val excluded: Boolean = false,
    val replaceSystemPopup: Boolean = false,
    val hideSensitiveContent: Boolean = false,
)

@Entity(tableName = "alert_events")
data class AlertEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val colorMode: String,
    val primaryColorArgb: Long,
    val styleName: String,
    val wasScreenOn: Boolean,
    val wakeStatus: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "service_health")
data class ServiceHealthEntity(
    @PrimaryKey val id: Int = 1,
    val listenerConnected: Boolean = false,
    val foregroundRunning: Boolean = false,
    val lastNotificationPkg: String? = null,
    val lastNotificationApp: String? = null,
    val lastNotificationAtMs: Long = 0L,
    val lastRecoveryAtMs: Long = 0L,
    val recoveryCount: Int = 0,
    val lastBootRestoreAtMs: Long = 0L,
    val duplicatesSkipped: Int = 0,
    val lastErrorSummary: String? = null,
)
