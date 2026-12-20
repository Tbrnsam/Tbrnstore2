package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.GlobalConfigEntity
import com.example.data.db.TNotFDatabase
import com.example.data.model.ColorMode
import com.example.data.model.LightingStyle
import com.example.data.model.SystemEventEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class EdgeLightingForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var appsRepository: InstalledAppsRepository
    private lateinit var repository: TNotFRepository
    private lateinit var overlayManager: SystemOverlayManager
    private lateinit var systemEventsMonitor: SystemEventsMonitor

    @Volatile
    private var cachedGlobal: GlobalConfigEntity = GlobalConfigEntity()

    override fun onCreate() {
        super.onCreate()
        isRunning.set(true)
        ServiceHealthStore.setForegroundRunning(true)

        val db = TNotFDatabase.getInstance(applicationContext)
        appsRepository = InstalledAppsRepository(applicationContext)
        repository = TNotFRepository(db.tnotfDao(), appsRepository)
        overlayManager = SystemOverlayManager(applicationContext)
        ensureServiceChannel()

        systemEventsMonitor = SystemEventsMonitor(
            context = applicationContext,
            onEventTriggered = { effect, title, message ->
                handleSystemEvent(effect, title, message)
            },
            thresholdProvider = { cachedGlobal.lowBatteryThreshold },
            isEventEnabled = { effect ->
                val g = cachedGlobal
                g.edgeLightingEnabled && g.backgroundMonitoringEnabled && when (effect) {
                    SystemEventEffect.CHARGING -> g.chargingEdgeEnabled
                    SystemEventEffect.LOW_BATTERY -> g.lowBatteryEdgeEnabled
                    SystemEventEffect.MUSIC_REACTIVE -> g.musicReactiveEnabled
                    SystemEventEffect.INCOMING_CALL -> g.incomingCallEdgeEnabled
                }
            },
        )

        serviceScope.launch {
            cachedGlobal = repository.getGlobalConfigOnce()
            val saved = repository.getServiceHealthOnce()
            ServiceHealthStore.hydrateFromEntity(saved)
            repository.updateServiceHealth { it.copy(foregroundRunning = true) }
            repository.globalConfig.collect { latest ->
                cachedGlobal = latest
            }
        }
        systemEventsMonitor.start()
    }

    private fun handleSystemEvent(effect: SystemEventEffect, title: String, message: String) {
        serviceScope.launch {
            val g = repository.getGlobalConfigOnce()
            cachedGlobal = g
            if (!g.edgeLightingEnabled) return@launch
            val base = repository.resolveConfigForApp(packageName)
            val eventConfig = when (effect) {
                SystemEventEffect.CHARGING -> base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.chargingColorArgb,
                    style = LightingStyle.BREATHING_LIGHT,
                )
                SystemEventEffect.LOW_BATTERY -> base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.lowBatteryColorArgb,
                    style = LightingStyle.NEON_PULSE,
                )
                SystemEventEffect.MUSIC_REACTIVE -> base.copy(
                    colorMode = ColorMode.RAINBOW,
                    style = LightingStyle.SPECTRUM,
                )
                SystemEventEffect.INCOMING_CALL -> base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.incomingCallColorArgb,
                    style = LightingStyle.DUAL_COLOR_WAVE,
                )
            }
            overlayManager.showWithBanner(
                config = eventConfig,
                title = title,
                message = message,
                iconBitmap = appsRepository.getAppIconBitmap(packageName),
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        ensureForegroundPromotion()

        when (action) {
            ACTION_STOP_SERVICE -> {
                overlayManager.dismissAll()
                stopSelfCleanly()
                return START_NOT_STICKY
            }

            ACTION_STOP_EDGE -> {
                overlayManager.dismissAll()
            }

            ACTION_SHOW_EDGE -> {
                val pkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME) ?: packageName
                val title = intent?.getStringExtra(EXTRA_TITLE)
                val message = intent?.getStringExtra(EXTRA_MESSAGE)
                val isLocked = intent?.getBooleanExtra(EXTRA_IS_LOCKED, false) ?: false
                val groupCount = intent?.getIntExtra(EXTRA_GROUP_COUNT, 1) ?: 1
                val overrideColor = if (intent?.hasExtra(EXTRA_OVERRIDE_COLOR_ARGB) == true) {
                    intent.getLongExtra(EXTRA_OVERRIDE_COLOR_ARGB, 0L)
                } else {
                    null
                }

                serviceScope.launch {
                    val base = repository.resolveConfigForApp(pkg)
                    if (!base.enabled || base.isExcluded) return@launch
                    val config = if (overrideColor != null && overrideColor != 0L) {
                        base.copy(
                            colorMode = ColorMode.SOLID,
                            solidColorArgb = overrideColor,
                        )
                    } else {
                        base
                    }
                    val iconBitmap = appsRepository.getAppIconBitmap(pkg)
                    val shown = overlayManager.showWithBanner(
                        config = config,
                        title = title?.takeIf { it.isNotBlank() } ?: config.appLabel,
                        message = message?.takeIf { it.isNotBlank() } ?: "New notification",
                        iconBitmap = iconBitmap,
                        isLocked = isLocked,
                        groupCount = groupCount,
                    )
                    if (!shown) {
                        ServiceHealthStore.recordError(
                            repository,
                            "Overlay permission missing; grant Draw Over Other Apps to render over other apps.",
                        )
                    }
                }
            }

            ACTION_START -> {
                if (intent == null) {
                    serviceScope.launch {
                        ServiceHealthStore.recordRecovery(
                            repository = repository,
                            reason = "Foreground service recovered after OS process restart.",
                        )
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun ensureForegroundPromotion() {
        val notification = buildServiceNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Unable to promote EdgeLightingForegroundService to foreground", e)
            serviceScope.launch {
                ServiceHealthStore.recordError(
                    repository,
                    "OS restricted foreground start (${e.javaClass.simpleName}). Open T-NotF to resume.",
                )
            }
        }
    }

    private fun buildServiceNotification(): Notification {
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openPending = PendingIntent.getActivity(this, 701, openIntent, pendingFlags)

        val stopIntent = Intent(this, EdgeLightingForegroundService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(this, 702, stopIntent, pendingFlags)

        val status = ServiceHealthStore.status.value
        val contentText = if (status.listenerConnected) {
            "Monitoring notifications · Low-power idle mode"
        } else {
            "Running · Enable Notification Access for live detection"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("T-NotF Lighting Engine")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.action_stop_engine), stopPending)
            .build()
    }

    private fun ensureServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_service_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_service_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun stopSelfCleanly() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        systemEventsMonitor.stop()
        overlayManager.release()
        isRunning.set(false)
        ServiceHealthStore.setForegroundRunning(false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.updateServiceHealth { it.copy(foregroundRunning = false) }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed persisting service stop state", e)
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "EdgeForegroundService"
        private const val CHANNEL_ID = "tnotf_engine_status_v1"
        private const val NOTIFICATION_ID = 4201

        const val ACTION_START = "com.example.tnotf.service.ACTION_START"
        const val ACTION_SHOW_EDGE = "com.example.tnotf.service.ACTION_SHOW_EDGE"
        const val ACTION_STOP_EDGE = "com.example.tnotf.service.ACTION_STOP_EDGE"
        const val ACTION_STOP_SERVICE = "com.example.tnotf.service.ACTION_STOP_SERVICE"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_IS_LOCKED = "extra_is_locked"
        const val EXTRA_GROUP_COUNT = "extra_group_count"
        const val EXTRA_OVERRIDE_COLOR_ARGB = "extra_override_color_argb"

        val isRunning = AtomicBoolean(false)

        fun start(context: Context) {
            if (isRunning.get()) {
                return
            }
            val intent = Intent(context, EdgeLightingForegroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to start foreground service from current state", e)
            }
        }

        fun showEdgeForPackage(
            context: Context,
            packageName: String,
            title: String? = null,
            message: String? = null,
            isLocked: Boolean = false,
            groupCount: Int = 1,
            overrideColorArgb: Long? = null,
        ) {
            val intent = Intent(context, EdgeLightingForegroundService::class.java).apply {
                action = ACTION_SHOW_EDGE
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                if (title != null) putExtra(EXTRA_TITLE, title)
                if (message != null) putExtra(EXTRA_MESSAGE, message)
                putExtra(EXTRA_IS_LOCKED, isLocked)
                putExtra(EXTRA_GROUP_COUNT, groupCount)
                if (overrideColorArgb != null) putExtra(EXTRA_OVERRIDE_COLOR_ARGB, overrideColorArgb)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to dispatch overlay trigger to foreground service", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, EdgeLightingForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            try {
                context.startService(intent)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to send stop command to foreground service", e)
            }
        }
    }
}
