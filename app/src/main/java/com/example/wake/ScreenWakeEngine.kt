package com.example.wake

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.TNotFRepository
import com.example.data.model.LockScreenBehavior
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.WakeResultStatus
import com.example.sound.SoundEffectsPlayer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class ActiveEdgeOverlay(
    val config: ResolvedEdgeConfig,
    val title: String,
    val message: String,
    val triggerId: Long = System.currentTimeMillis(),
)

data class WakeDispatchResult(
    val status: WakeResultStatus,
    val explanation: String,
    val config: ResolvedEdgeConfig,
    val limitationBanner: String? = null,
)

class ScreenWakeEngine(
    private val context: Context,
    private val repository: TNotFRepository,
    private val soundEffectsPlayer: SoundEffectsPlayer,
) {
    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureNotificationChannels()
    }

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val alertChannel = NotificationChannel(
                CHANNEL_EDGE_ALERTS,
                context.getString(R.string.notification_channel_edge_alerts_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_edge_alerts_desc)
                enableLights(true)
                enableVibration(false)
                setSound(null, audioAttrs)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val fallbackChannel = NotificationChannel(
                CHANNEL_FALLBACK_ALERTS,
                context.getString(R.string.notification_channel_fallback_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_fallback_desc)
                enableLights(true)
                setSound(null, audioAttrs)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }

            notificationManager.createNotificationChannel(alertChannel)
            notificationManager.createNotificationChannel(fallbackChannel)
        }
    }

    suspend fun dispatchAlert(
        packageName: String,
        title: String,
        message: String,
        forceWakeActivity: Boolean = false,
        preferInAppOverlay: Boolean = true,
        playAudio: Boolean = true,
        fromScheduledWake: Boolean = false,
        allowShadeFallback: Boolean = true,
    ): WakeDispatchResult {
        ensureNotificationChannels()
        val config = repository.resolveConfigForApp(packageName)
        val readiness = SystemPermissionHelper.inspectReadiness(context)
        val screenOn = readiness.isScreenInteractive
        val locked = readiness.isKeyguardLocked

        if (!config.enabled) {
            val explanation = "Edge lighting is turned off globally or muted for ${config.appLabel}."
            repository.logAlertEvent(config, screenOn, WakeResultStatus.SKIPPED_DISABLED, explanation)
            return WakeDispatchResult(WakeResultStatus.SKIPPED_DISABLED, explanation, config)
        }

        if (playAudio) {
            soundEffectsPlayer.play(config.soundEffect, config.vibrateEnabled)
        }

        if (forceWakeActivity) {
            launchWakeActivityDirectly(config, title, message, isLockPreview = true)
            val explanation = "Launched full-screen edge lighting display with setTurnScreenOn and setShowWhenLocked."
            repository.logAlertEvent(config, screenOn, WakeResultStatus.DIRECT_WAKE_LAUNCHED, explanation)
            return WakeDispatchResult(WakeResultStatus.DIRECT_WAKE_LAUNCHED, explanation, config)
        }

        if (screenOn && !locked && preferInAppOverlay && !fromScheduledWake) {
            _inAppOverlayEvents.tryEmit(
                ActiveEdgeOverlay(
                    config = config,
                    title = title,
                    message = message,
                )
            )
            val explanation = "Edge lighting rendered immediately over the current screen for ${config.appLabel}."
            repository.logAlertEvent(config, true, WakeResultStatus.SHOWN_IN_APP, explanation)
            return WakeDispatchResult(WakeResultStatus.SHOWN_IN_APP, explanation, config)
        }

        if (config.lockScreenBehavior == LockScreenBehavior.NOTIFICATION_ONLY) {
            if (!allowShadeFallback) {
                val explanation = "Skipped duplicate shade notification because the source notification is already present."
                repository.logAlertEvent(config, screenOn, WakeResultStatus.SKIPPED_DISABLED, explanation)
                return WakeDispatchResult(WakeResultStatus.SKIPPED_DISABLED, explanation, config)
            }
            return postFallbackAndLog(
                config = config,
                title = title,
                message = message,
                readiness = readiness,
                status = WakeResultStatus.FALLBACK_NOTIFICATION_ONLY,
                explanation = "Posted as a standard notification per your Lock Screen Behavior setting.",
                limitation = null,
            )
        }

        if (locked && config.lockScreenBehavior == LockScreenBehavior.UNLOCKED_ONLY) {
            if (!allowShadeFallback) {
                val explanation = "Screen wake skipped (Unlocked Only); avoided posting a duplicate shade alert."
                repository.logAlertEvent(config, screenOn, WakeResultStatus.SKIPPED_LOCKED_POLICY, explanation)
                return WakeDispatchResult(WakeResultStatus.SKIPPED_LOCKED_POLICY, explanation, config)
            }
            return postFallbackAndLog(
                config = config,
                title = title,
                message = message,
                readiness = readiness,
                status = WakeResultStatus.SKIPPED_LOCKED_POLICY,
                explanation = "Screen wake skipped because Lock Screen Behavior is set to Unlocked Only.",
                limitation = null,
            )
        }

        if (!screenOn && !config.screenWakeEnabled) {
            if (!allowShadeFallback) {
                val explanation = "Screen Wake is disabled for ${config.appLabel}; kept original notification only."
                repository.logAlertEvent(config, screenOn, WakeResultStatus.SKIPPED_DISABLED, explanation)
                return WakeDispatchResult(WakeResultStatus.SKIPPED_DISABLED, explanation, config)
            }
            return postFallbackAndLog(
                config = config,
                title = title,
                message = message,
                readiness = readiness,
                status = WakeResultStatus.SKIPPED_DISABLED,
                explanation = "Screen Wake is disabled for ${config.appLabel}; posted a standard notification instead.",
                limitation = null,
            )
        }

        if (!readiness.postNotificationsGranted || !readiness.notificationsEnabled) {
            val limitation =
                "Notification permission is disabled. Enable notifications in Android Settings so T-NotF can trigger alerts when the screen is off."
            repository.logAlertEvent(
                config,
                screenOn,
                WakeResultStatus.LIMITATION_NO_NOTIF_PERMISSION,
                limitation,
            )
            return WakeDispatchResult(
                WakeResultStatus.LIMITATION_NO_NOTIF_PERMISSION,
                limitation,
                config,
                limitationBanner = limitation,
            )
        }

        if (!readiness.canUseFullScreenIntent) {
            val limitation =
                "Android 14+ requires Full-Screen Intent permission to wake the display automatically. Grant it in System Settings; a standard notification was posted instead."
            if (allowShadeFallback) {
                postNotificationInternal(
                    config = config,
                    title = title,
                    message = message,
                    channelId = CHANNEL_FALLBACK_ALERTS,
                    useFullScreenIntent = false,
                    explanationText = "Grant Full-Screen Intent access to allow screen-off edge lighting wake.",
                )
            }
            repository.logAlertEvent(
                config,
                screenOn,
                WakeResultStatus.LIMITATION_NO_FSI_PERMISSION,
                limitation,
            )
            return WakeDispatchResult(
                WakeResultStatus.LIMITATION_NO_FSI_PERMISSION,
                limitation,
                config,
                limitationBanner = limitation,
            )
        }

        acquireBriefWakeLock()
        postNotificationInternal(
            config = config,
            title = title,
            message = message,
            channelId = CHANNEL_EDGE_ALERTS,
            useFullScreenIntent = true,
            explanationText = null,
        )

        val explanation = if (!screenOn || locked) {
            "Dispatched high-priority full-screen wake intent for ${config.appLabel} (${config.durationMs / 1000}s)."
        } else {
            "Dispatched high-priority edge alert notification for ${config.appLabel}."
        }
        repository.logAlertEvent(config, screenOn, WakeResultStatus.FULL_SCREEN_INTENT_SENT, explanation)
        return WakeDispatchResult(WakeResultStatus.FULL_SCREEN_INTENT_SENT, explanation, config)
    }

    private suspend fun postFallbackAndLog(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        readiness: SystemReadinessState,
        status: WakeResultStatus,
        explanation: String,
        limitation: String?,
    ): WakeDispatchResult {
        if (!readiness.postNotificationsGranted || !readiness.notificationsEnabled) {
            val permLimitation =
                "Notifications are turned off for T-NotF, so the fallback notification could not be displayed."
            repository.logAlertEvent(
                config,
                readiness.isScreenInteractive,
                WakeResultStatus.LIMITATION_NO_NOTIF_PERMISSION,
                permLimitation,
            )
            return WakeDispatchResult(
                WakeResultStatus.LIMITATION_NO_NOTIF_PERMISSION,
                permLimitation,
                config,
                limitationBanner = permLimitation,
            )
        }
        postNotificationInternal(
            config = config,
            title = title,
            message = message,
            channelId = CHANNEL_FALLBACK_ALERTS,
            useFullScreenIntent = false,
            explanationText = explanation,
        )
        repository.logAlertEvent(config, readiness.isScreenInteractive, status, explanation)
        return WakeDispatchResult(status, explanation, config, limitationBanner = limitation)
    }

    private fun postNotificationInternal(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        channelId: String,
        useFullScreenIntent: Boolean,
        explanationText: String?,
    ) {
        val wakeIntent = buildWakeIntent(config, title, message, isLockPreview = false)
        val requestCode = (config.packageName.hashCode() and 0x7FFFFFFF) + 100
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            wakeIntent,
            pendingFlags,
        )

        val dismissIntent = Intent(context, EdgeAlertReceiver::class.java).apply {
            action = EdgeAlertReceiver.ACTION_DISMISS_ALERT
            putExtra(EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_BASE + (requestCode % 50))
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode + 5000,
            dismissIntent,
            pendingFlags,
        )

        val visibility = when (config.lockScreenBehavior) {
            LockScreenBehavior.SHOW_OVER_LOCK_SCREEN -> NotificationCompat.VISIBILITY_PUBLIC
            LockScreenBehavior.ICON_ONLY_ON_LOCK -> NotificationCompat.VISIBILITY_PRIVATE
            LockScreenBehavior.UNLOCKED_ONLY -> NotificationCompat.VISIBILITY_SECRET
            LockScreenBehavior.NOTIFICATION_ONLY -> NotificationCompat.VISIBILITY_PRIVATE
        }

        val notificationId = NOTIFICATION_ID_BASE + (requestCode % 50)
        val displayBody = explanationText ?: message
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setColor(config.primaryColor().toArgbCompat())
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(
                if (useFullScreenIntent) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setVisibility(visibility)
            .setAutoCancel(true)
            .setTimeoutAfter(config.durationMs.toLong() + 12_000L)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(
                0,
                context.getString(R.string.action_dismiss_edge_lighting),
                dismissPendingIntent,
            )

        if (useFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        try {
            notificationManager.notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied while posting alert for ${config.packageName}", e)
        }
    }

    private fun launchWakeActivityDirectly(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        isLockPreview: Boolean,
    ) {
        val intent = buildWakeIntent(config, title, message, isLockPreview)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        try {
            context.startActivity(intent)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to start EdgeLightingWakeActivity directly", e)
        }
    }

    fun buildWakeIntent(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        isLockPreview: Boolean,
    ): Intent = Intent(context, EdgeLightingWakeActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra(EXTRA_PACKAGE_NAME, config.packageName)
        putExtra(EXTRA_APP_LABEL, config.appLabel)
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_MESSAGE, message)
        putExtra(EXTRA_STYLE, config.style.name)
        putExtra(EXTRA_COLOR_MODE, config.colorMode.name)
        putExtra(EXTRA_SOLID_COLOR, config.solidColorArgb)
        putExtra(EXTRA_GRADIENT_START, config.gradientStartArgb)
        putExtra(EXTRA_GRADIENT_MID, config.gradientMidArgb)
        putExtra(EXTRA_GRADIENT_END, config.gradientEndArgb)
        putExtra(EXTRA_GRADIENT_COUNT, config.gradientColorCount)
        putExtra(EXTRA_SPEED, config.speedFactor)
        putExtra(EXTRA_DURATION_MS, config.durationMs)
        putExtra(EXTRA_THICKNESS_DP, config.thicknessDp)
        putExtra(EXTRA_GLOW_INTENSITY, config.glowIntensity)
        putExtra(EXTRA_BRIGHTNESS, config.brightness)
        putExtra(EXTRA_TRANSPARENCY, config.transparency)
        putExtra(EXTRA_COLOR_INTENSITY, config.colorIntensity)
        putExtra(EXTRA_GRADIENT_DIRECTION, config.gradientDirection.name)
        putExtra(EXTRA_ANIMATION_DIRECTION, config.animationDirection.name)
        putExtra(EXTRA_SCREEN_MARGIN_DP, config.screenMarginDp)
        putExtra(EXTRA_LIGHTING_POSITION, config.lightingPosition.name)
        putExtra(EXTRA_STACKING_BEHAVIOR, config.stackingBehavior.name)
        putExtra(EXTRA_SHOW_POPUP, config.showBriefPopup)
        putExtra(EXTRA_CORNER_RADIUS_DP, config.cornerRadiusDp)
        putExtra(EXTRA_LOCK_BEHAVIOR, config.lockScreenBehavior.name)
        putExtra(EXTRA_CUSTOM_PULSE_RATE, config.customPulseRate)
        putExtra(EXTRA_CUSTOM_DASH_RATIO, config.customDashRatio)
        putExtra(EXTRA_CUSTOM_SHIMMER, config.customShimmerAmount)
        putExtra(EXTRA_IS_LOCK_PREVIEW, isLockPreview)
        // Notification Appearance Studio extras
        val ap = config.appearance
        putExtra(EXTRA_APPEARANCE_PRESET, ap.preset.name)
        putExtra(EXTRA_POPUP_DESIGN, ap.popupDesign.name)
        putExtra(EXTRA_BANNER_ANIMATION, ap.bannerAnimation.name)
        putExtra(EXTRA_ICON_ANIMATION, ap.iconAnimation.name)
        putExtra(EXTRA_BANNER_POSITION, ap.position.name)
        putExtra(EXTRA_BANNER_WIDTH, ap.widthFraction)
        putExtra(EXTRA_BANNER_HEIGHT_DP, ap.heightDp)
        putExtra(EXTRA_BANNER_BG_COLOR, ap.backgroundColorArgb)
        putExtra(EXTRA_BANNER_TRANSPARENCY, ap.transparency)
        putExtra(EXTRA_BANNER_CORNER_DP, ap.cornerRadiusDp)
        putExtra(EXTRA_BANNER_BORDER_DP, ap.borderThicknessDp)
        putExtra(EXTRA_BANNER_SHADOW, ap.shadowIntensity)
        putExtra(EXTRA_BANNER_BLUR, ap.blurEnabled)
        putExtra(EXTRA_ICON_SIZE_DP, ap.iconSizeDp)
        putExtra(EXTRA_ICON_DELAY_MS, ap.iconInitialDelayMs)
        putExtra(EXTRA_ICON_EXPAND_MS, ap.iconExpandSpeedMs)
        putExtra(EXTRA_BANNER_DURATION_MS, ap.bannerDurationMs)
        putExtra(EXTRA_SHOW_APP_ICON, ap.showAppIcon)
        putExtra(EXTRA_SHOW_APP_NAME, ap.showAppName)
        putExtra(EXTRA_SHOW_TITLE, ap.showTitle)
        putExtra(EXTRA_SHOW_MESSAGE, ap.showMessage)
        putExtra(EXTRA_SHOW_TIMESTAMP, ap.showTimestamp)
        putExtra(EXTRA_BANNER_TEXT_SIZE, ap.textSizeSp)
        putExtra(EXTRA_BANNER_TEXT_COLOR, ap.textColorArgb)
        putExtra(EXTRA_GROUP_NOTIFICATIONS, ap.groupNotifications)
        putExtra(EXTRA_HIDE_SENSITIVE, ap.hideSensitiveContent)
        putExtra(EXTRA_ICON_ONLY_PRIVACY, ap.iconOnlyPrivacy)
        putExtra(EXTRA_HIDE_PREVIEWS_LOCK, ap.hidePreviewsOnLockScreen)
        putExtra(EXTRA_BUBBLES_ENABLED, ap.notificationBubblesEnabled)
    }

    private fun acquireBriefWakeLock() {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "tnotf:ScreenWakeHandoff",
            )
            wakeLock.setReferenceCounted(false)
            wakeLock.acquire(3_500L)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to acquire brief partial wake lock", e)
        }
    }

    fun scheduleDelayedWakeTest(
        delaySeconds: Int,
        packageName: String,
        title: String,
        message: String,
    ): Boolean {
        return try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            val intent = Intent(context, EdgeAlertReceiver::class.java).apply {
                action = EdgeAlertReceiver.ACTION_TRIGGER_SCHEDULED_TEST
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_MESSAGE, message)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                9021,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val triggerAt = SystemClock.elapsedRealtime() + (delaySeconds * 1000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
            }
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed scheduling delayed wake test alarm", e)
            false
        }
    }

    private fun androidx.compose.ui.graphics.Color.toArgbCompat(): Int {
        val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
        val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    companion object {
        private const val TAG = "ScreenWakeEngine"
        const val CHANNEL_EDGE_ALERTS = "edge_lighting_alerts_v1"
        const val CHANNEL_FALLBACK_ALERTS = "edge_lighting_fallback_v1"
        const val NOTIFICATION_ID_BASE = 4100

        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_STYLE = "extra_style"
        const val EXTRA_COLOR_MODE = "extra_color_mode"
        const val EXTRA_SOLID_COLOR = "extra_solid_color"
        const val EXTRA_GRADIENT_START = "extra_gradient_start"
        const val EXTRA_GRADIENT_MID = "extra_gradient_mid"
        const val EXTRA_GRADIENT_END = "extra_gradient_end"
        const val EXTRA_GRADIENT_COUNT = "extra_gradient_count"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_DURATION_MS = "extra_duration_ms"
        const val EXTRA_THICKNESS_DP = "extra_thickness_dp"
        const val EXTRA_GLOW_INTENSITY = "extra_glow_intensity"
        const val EXTRA_BRIGHTNESS = "extra_brightness"
        const val EXTRA_TRANSPARENCY = "extra_transparency"
        const val EXTRA_COLOR_INTENSITY = "extra_color_intensity"
        const val EXTRA_GRADIENT_DIRECTION = "extra_gradient_direction"
        const val EXTRA_ANIMATION_DIRECTION = "extra_animation_direction"
        const val EXTRA_SCREEN_MARGIN_DP = "extra_screen_margin_dp"
        const val EXTRA_LIGHTING_POSITION = "extra_lighting_position"
        const val EXTRA_STACKING_BEHAVIOR = "extra_stacking_behavior"
        const val EXTRA_SHOW_POPUP = "extra_show_popup"
        const val EXTRA_CORNER_RADIUS_DP = "extra_corner_radius_dp"
        const val EXTRA_LOCK_BEHAVIOR = "extra_lock_behavior"
        const val EXTRA_CUSTOM_PULSE_RATE = "extra_custom_pulse_rate"
        const val EXTRA_CUSTOM_DASH_RATIO = "extra_custom_dash_ratio"
        const val EXTRA_CUSTOM_SHIMMER = "extra_custom_shimmer"
        const val EXTRA_IS_LOCK_PREVIEW = "extra_is_lock_preview"

        const val EXTRA_APPEARANCE_PRESET = "extra_appearance_preset"
        const val EXTRA_POPUP_DESIGN = "extra_popup_design"
        const val EXTRA_BANNER_ANIMATION = "extra_banner_animation"
        const val EXTRA_ICON_ANIMATION = "extra_icon_animation"
        const val EXTRA_BANNER_POSITION = "extra_banner_position"
        const val EXTRA_BANNER_WIDTH = "extra_banner_width"
        const val EXTRA_BANNER_HEIGHT_DP = "extra_banner_height_dp"
        const val EXTRA_BANNER_BG_COLOR = "extra_banner_bg_color"
        const val EXTRA_BANNER_TRANSPARENCY = "extra_banner_transparency"
        const val EXTRA_BANNER_CORNER_DP = "extra_banner_corner_dp"
        const val EXTRA_BANNER_BORDER_DP = "extra_banner_border_dp"
        const val EXTRA_BANNER_SHADOW = "extra_banner_shadow"
        const val EXTRA_BANNER_BLUR = "extra_banner_blur"
        const val EXTRA_ICON_SIZE_DP = "extra_icon_size_dp"
        const val EXTRA_ICON_DELAY_MS = "extra_icon_delay_ms"
        const val EXTRA_ICON_EXPAND_MS = "extra_icon_expand_ms"
        const val EXTRA_BANNER_DURATION_MS = "extra_banner_duration_ms"
        const val EXTRA_SHOW_APP_ICON = "extra_show_app_icon"
        const val EXTRA_SHOW_APP_NAME = "extra_show_app_name"
        const val EXTRA_SHOW_TITLE = "extra_show_title"
        const val EXTRA_SHOW_MESSAGE = "extra_show_message"
        const val EXTRA_SHOW_TIMESTAMP = "extra_show_timestamp"
        const val EXTRA_BANNER_TEXT_SIZE = "extra_banner_text_size"
        const val EXTRA_BANNER_TEXT_COLOR = "extra_banner_text_color"
        const val EXTRA_GROUP_NOTIFICATIONS = "extra_group_notifications"
        const val EXTRA_HIDE_SENSITIVE = "extra_hide_sensitive"
        const val EXTRA_ICON_ONLY_PRIVACY = "extra_icon_only_privacy"
        const val EXTRA_HIDE_PREVIEWS_LOCK = "extra_hide_previews_lock"
        const val EXTRA_BUBBLES_ENABLED = "extra_bubbles_enabled"

        private val _inAppOverlayEvents = MutableSharedFlow<ActiveEdgeOverlay>(extraBufferCapacity = 4)
        val inAppOverlayEvents: SharedFlow<ActiveEdgeOverlay> = _inAppOverlayEvents.asSharedFlow()
    }
}
