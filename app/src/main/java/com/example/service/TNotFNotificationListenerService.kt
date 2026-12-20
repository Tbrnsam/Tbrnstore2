package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.TNotFDatabase
import com.example.data.model.WakeResultStatus
import com.example.sound.SoundEffectsPlayer
import com.example.wake.ScreenWakeEngine
import com.example.wake.SystemDuplicateGuard
import com.example.wake.SystemPermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TNotFNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deduplicator = NotificationDeduplicator(windowMs = 2_500L)

    private lateinit var appsRepository: InstalledAppsRepository
    private lateinit var repository: TNotFRepository
    private lateinit var soundPlayer: SoundEffectsPlayer
    private lateinit var wakeEngine: ScreenWakeEngine

    override fun onCreate() {
        super.onCreate()
        val db = TNotFDatabase.getInstance(applicationContext)
        appsRepository = InstalledAppsRepository(applicationContext)
        repository = TNotFRepository(db.tnotfDao(), appsRepository)
        soundPlayer = SoundEffectsPlayer(applicationContext)
        wakeEngine = ScreenWakeEngine(applicationContext, repository, soundPlayer)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ServiceHealthStore.setListenerConnected(true)
        scope.launch {
            val saved = repository.getServiceHealthOnce()
            ServiceHealthStore.hydrateFromEntity(saved)
            repository.updateServiceHealth {
                it.copy(listenerConnected = true, lastErrorSummary = null)
            }
            val global = repository.getGlobalConfigOnce()
            SystemDuplicateGuard.sync(
                context = applicationContext,
                edgeLightingEnabled = global.edgeLightingEnabled,
                replaceSystemPopup = global.replaceSystemPopup,
            )
            if (global.backgroundMonitoringEnabled && global.foregroundServiceEnabled) {
                EdgeLightingForegroundService.start(applicationContext)
            }
        }
        Log.i(TAG, "NotificationListenerService connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        ServiceHealthStore.setListenerConnected(false)
        scope.launch {
            repository.updateServiceHealth { it.copy(listenerConnected = false) }
            ServiceHealthStore.recordRecovery(
                repository = repository,
                reason = "Notification listener disconnected; requested Android rebind.",
            )
        }
        requestSafeRebind(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return

        // Ignore our own notifications, ongoing system bars, and group summary shells
        if (pkg == packageName) return
        if (sbn.isOngoing) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val isCall = notification.category == Notification.CATEGORY_CALL
        val onlyAlertOnce = (notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0

        scope.launch {
            try {
                val global = repository.getGlobalConfigOnce()
                if (!global.edgeLightingEnabled || !global.backgroundMonitoringEnabled) return@launch

                if (global.preventSystemDuplicates &&
                    !deduplicator.shouldProcess(
                        notificationKey = sbn.key ?: pkg,
                        packageName = pkg,
                        title = title,
                        text = text,
                        onlyAlertOnce = onlyAlertOnce,
                    )
                ) {
                    ServiceHealthStore.recordDuplicateSkipped(repository)
                    return@launch
                }

                val config = repository.resolveConfigForApp(pkg)
                ServiceHealthStore.recordNotificationDetected(
                    repository = repository,
                    packageName = pkg,
                    appLabel = config.appLabel,
                )

                if (config.isExcluded || !config.enabled) return@launch

                val now = System.currentTimeMillis()
                val groupCount = updateGroupCount(pkg, now)
                val readiness = SystemPermissionHelper.inspectReadiness(applicationContext)
                val displayTitle = title.ifEmpty { if (isCall) "Incoming Call" else config.appLabel }
                val displayMsg = text.ifEmpty {
                    if (isCall) "Incoming call from ${config.appLabel}"
                    else "New notification from ${config.appLabel}"
                }
                val overrideColor = if (isCall && global.incomingCallEdgeEnabled) {
                    global.incomingCallColorArgb
                } else {
                    null
                }

                if (readiness.isScreenInteractive && !readiness.isKeyguardLocked) {
                    if (readiness.canDrawOverlays) {
                        soundPlayer.play(config.soundEffect, config.vibrateEnabled)
                        EdgeLightingForegroundService.showEdgeForPackage(
                            context = applicationContext,
                            packageName = pkg,
                            title = displayTitle,
                            message = displayMsg,
                            isLocked = false,
                            groupCount = groupCount,
                            overrideColorArgb = overrideColor,
                        )
                        repository.logAlertEvent(
                            config = config,
                            wasScreenOn = true,
                            status = WakeResultStatus.OVERLAY_SHOWN,
                            message = "Overlay & banner shown for $displayTitle",
                        )
                    } else {
                        wakeEngine.dispatchAlert(
                            packageName = pkg,
                            title = displayTitle,
                            message = displayMsg,
                            preferInAppOverlay = true,
                            playAudio = false,
                            allowShadeFallback = !global.preventSystemDuplicates,
                        )
                    }
                } else {
                    wakeEngine.dispatchAlert(
                        packageName = pkg,
                        title = displayTitle,
                        message = displayMsg,
                        preferInAppOverlay = false,
                        playAudio = true,
                        allowShadeFallback = !global.preventSystemDuplicates,
                    )
                }
            } catch (e: RuntimeException) {
                Log.e(TAG, "Error handling notification from $pkg", e)
                ServiceHealthStore.recordError(
                    repository,
                    "Notification error for $pkg: ${e.javaClass.simpleName}",
                )
            }
        }
    }

    private fun updateGroupCount(pkg: String, nowMs: Long): Int {
        if (groupBuckets.size > 40) {
            groupBuckets.entries.removeIf { nowMs - it.value.lastMs > GROUP_WINDOW_MS }
        }
        val prev = groupBuckets[pkg]
        val next = if (prev != null && nowMs - prev.lastMs <= GROUP_WINDOW_MS) {
            GroupBucket(count = (prev.count + 1).coerceAtMost(99), lastMs = nowMs)
        } else {
            GroupBucket(count = 1, lastMs = nowMs)
        }
        groupBuckets[pkg] = next
        return next.count
    }

    override fun onDestroy() {
        ServiceHealthStore.setListenerConnected(false)
        deduplicator.clear()
        groupBuckets.clear()
        scope.cancel()
        super.onDestroy()
    }

    private data class GroupBucket(val count: Int, val lastMs: Long)

    companion object {
        private const val TAG = "TNotFNotifListener"
        private const val GROUP_WINDOW_MS = 60_000L
        private val groupBuckets = java.util.concurrent.ConcurrentHashMap<String, GroupBucket>()

        fun requestSafeRebind(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                SystemPermissionHelper.isNotificationListenerEnabled(context)
            ) {
                try {
                    requestRebind(ComponentName(context, TNotFNotificationListenerService::class.java))
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Failed requesting NotificationListenerService rebind", e)
                }
            }
        }
    }
}
