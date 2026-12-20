package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.TNotFDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndPackageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = TNotFDatabase.getInstance(appContext)
                        val repo = TNotFRepository(db.tnotfDao(), InstalledAppsRepository(appContext))
                        val global = repo.getGlobalConfigOnce()

                        if (global.backgroundMonitoringEnabled && global.restoreOnBoot) {
                            val isBoot = action != Intent.ACTION_MY_PACKAGE_REPLACED
                            ServiceHealthStore.recordRecovery(
                                repository = repo,
                                reason = if (isBoot) {
                                    "Service restored after device reboot."
                                } else {
                                    "Service restored after T-NotF update."
                                },
                                isBootRestore = isBoot,
                            )
                            TNotFNotificationListenerService.requestSafeRebind(appContext)
                            if (global.foregroundServiceEnabled) {
                                EdgeLightingForegroundService.start(appContext)
                            }
                        }
                    } catch (e: RuntimeException) {
                        Log.e(TAG, "Failed handling $action in BootAndPackageReceiver", e)
                    } finally {
                        pending.finish()
                    }
                }
            }

            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REMOVED,
            -> {
                val pkgName = intent.data?.schemeSpecificPart ?: return
                InstalledAppsRepository.notifyPackageChanged(pkgName)
            }
        }
    }

    companion object {
        private const val TAG = "BootAndPackageReceiver"
    }
}
