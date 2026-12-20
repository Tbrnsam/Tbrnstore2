package com.example.wake

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.TNotFDatabase
import com.example.sound.SoundEffectsPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class EdgeAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ACTION_DISMISS_ALERT -> {
                val id = intent.getIntExtra(ScreenWakeEngine.EXTRA_NOTIFICATION_ID, -1)
                if (id >= 0) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.cancel(id)
                }
            }

            ACTION_TRIGGER_SCHEDULED_TEST -> {
                val pendingResult = goAsync()
                val packageName = intent.getStringExtra(ScreenWakeEngine.EXTRA_PACKAGE_NAME)
                    ?: context.packageName
                val title = intent.getStringExtra(ScreenWakeEngine.EXTRA_TITLE) ?: "Edge Lighting Alert"
                val message = intent.getStringExtra(ScreenWakeEngine.EXTRA_MESSAGE)
                    ?: "Scheduled screen wake test triggered."

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = TNotFDatabase.getInstance(context)
                        val appsRepo = InstalledAppsRepository(context)
                        val repo = TNotFRepository(db.tnotfDao(), appsRepo)
                        val sound = SoundEffectsPlayer(context)
                        val engine = ScreenWakeEngine(context, repo, sound)
                        engine.dispatchAlert(
                            packageName = packageName,
                            title = title,
                            message = message,
                            preferInAppOverlay = false,
                            playAudio = true,
                            fromScheduledWake = true,
                        )
                    } catch (e: RuntimeException) {
                        Log.e(TAG, "Scheduled wake test failed for $packageName", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "EdgeAlertReceiver"
        const val ACTION_DISMISS_ALERT = "com.example.tnotf.ACTION_DISMISS_ALERT"
        const val ACTION_TRIGGER_SCHEDULED_TEST = "com.example.tnotf.ACTION_TRIGGER_SCHEDULED_TEST"
    }
}
