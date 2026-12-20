package com.example.service

import com.example.data.TNotFRepository
import com.example.data.db.ServiceHealthEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class LiveServiceStatus(
    val listenerConnected: Boolean = false,
    val foregroundRunning: Boolean = false,
    val overlayActive: Boolean = false,
    val activeOverlayPackage: String? = null,
    val queuedAlertsCount: Int = 0,
    val lastNotificationApp: String? = null,
    val lastNotificationPkg: String? = null,
    val lastNotificationAtMs: Long = 0L,
    val lastRecoveryAtMs: Long = 0L,
    val recoveryCount: Int = 0,
    val lastBootRestoreAtMs: Long = 0L,
    val duplicatesSkipped: Int = 0,
    val lastErrorSummary: String? = null,
)

object ServiceHealthStore {
    private val _status = MutableStateFlow(LiveServiceStatus())
    val status: StateFlow<LiveServiceStatus> = _status.asStateFlow()

    private val localDuplicateCount = AtomicInteger(0)

    fun hydrateFromEntity(entity: ServiceHealthEntity) {
        _status.update { current ->
            current.copy(
                listenerConnected = current.listenerConnected || entity.listenerConnected,
                foregroundRunning = current.foregroundRunning || entity.foregroundRunning,
                lastNotificationApp = entity.lastNotificationApp ?: current.lastNotificationApp,
                lastNotificationPkg = entity.lastNotificationPkg ?: current.lastNotificationPkg,
                lastNotificationAtMs = maxOf(entity.lastNotificationAtMs, current.lastNotificationAtMs),
                lastRecoveryAtMs = maxOf(entity.lastRecoveryAtMs, current.lastRecoveryAtMs),
                recoveryCount = maxOf(entity.recoveryCount, current.recoveryCount),
                lastBootRestoreAtMs = maxOf(entity.lastBootRestoreAtMs, current.lastBootRestoreAtMs),
                duplicatesSkipped = maxOf(entity.duplicatesSkipped, current.duplicatesSkipped),
                lastErrorSummary = entity.lastErrorSummary ?: current.lastErrorSummary,
            )
        }
        localDuplicateCount.set(maxOf(localDuplicateCount.get(), entity.duplicatesSkipped))
    }

    fun setListenerConnected(connected: Boolean) {
        _status.update { it.copy(listenerConnected = connected) }
    }

    fun setForegroundRunning(running: Boolean) {
        _status.update { it.copy(foregroundRunning = running) }
    }

    fun setOverlayState(active: Boolean, packageName: String? = null, queuedCount: Int = 0) {
        _status.update {
            it.copy(
                overlayActive = active,
                activeOverlayPackage = if (active) packageName else null,
                queuedAlertsCount = queuedCount.coerceAtLeast(0),
            )
        }
    }

    suspend fun recordNotificationDetected(
        repository: TNotFRepository,
        packageName: String,
        appLabel: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        _status.update {
            it.copy(
                lastNotificationPkg = packageName,
                lastNotificationApp = appLabel,
                lastNotificationAtMs = nowMs,
                lastErrorSummary = null,
            )
        }
        repository.updateServiceHealth {
            it.copy(
                listenerConnected = _status.value.listenerConnected,
                foregroundRunning = _status.value.foregroundRunning,
                lastNotificationPkg = packageName,
                lastNotificationApp = appLabel,
                lastNotificationAtMs = nowMs,
                lastErrorSummary = null,
            )
        }
    }

    suspend fun recordDuplicateSkipped(repository: TNotFRepository) {
        val count = localDuplicateCount.incrementAndGet()
        _status.update { it.copy(duplicatesSkipped = count) }
        repository.updateServiceHealth { it.copy(duplicatesSkipped = count) }
    }

    suspend fun recordRecovery(
        repository: TNotFRepository,
        reason: String,
        isBootRestore: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        var newRecoveryCount = 0
        _status.update {
            newRecoveryCount = it.recoveryCount + 1
            it.copy(
                lastRecoveryAtMs = nowMs,
                recoveryCount = newRecoveryCount,
                lastBootRestoreAtMs = if (isBootRestore) nowMs else it.lastBootRestoreAtMs,
                lastErrorSummary = reason,
            )
        }
        repository.updateServiceHealth {
            it.copy(
                lastRecoveryAtMs = nowMs,
                recoveryCount = maxOf(it.recoveryCount + 1, newRecoveryCount),
                lastBootRestoreAtMs = if (isBootRestore) nowMs else it.lastBootRestoreAtMs,
                lastErrorSummary = reason,
            )
        }
    }

    suspend fun recordError(repository: TNotFRepository, summary: String) {
        _status.update { it.copy(lastErrorSummary = summary) }
        repository.updateServiceHealth { it.copy(lastErrorSummary = summary) }
    }

    suspend fun resetStatus(repository: TNotFRepository) {
        localDuplicateCount.set(0)
        _status.update {
            LiveServiceStatus(
                listenerConnected = it.listenerConnected,
                foregroundRunning = it.foregroundRunning,
            )
        }
        repository.updateServiceHealth {
            ServiceHealthEntity(
                listenerConnected = it.listenerConnected,
                foregroundRunning = it.foregroundRunning,
            )
        }
    }
}
