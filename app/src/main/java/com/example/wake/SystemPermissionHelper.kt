package com.example.wake

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.service.TNotFNotificationListenerService

data class SystemReadinessState(
    val notificationsEnabled: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val canUseFullScreenIntent: Boolean = true,
    val canDrawOverlays: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val notificationPolicyAccessGranted: Boolean = false,
    val systemHeadsUpEnabled: Boolean = true,
    val peekSuppressionActive: Boolean = false,
    val isScreenInteractive: Boolean = true,
    val isKeyguardLocked: Boolean = false,
    val androidVersionLabel: String = "Android ${Build.VERSION.RELEASE}",
    val manufacturerLabel: String = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
)

object SystemPermissionHelper {

    private const val TAG = "SystemPermissionHelper"

    fun inspectReadiness(context: Context): SystemReadinessState {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val canUseFsi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm?.canUseFullScreenIntent() ?: false
        } else {
            true
        }

        val canOverlay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }

        val listenerGranted = isNotificationListenerEnabled(context)

        val ignoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        } else {
            true
        }

        val policyAccessGranted = SystemDuplicateGuard.isPolicyAccessGranted(context)
        val headsUpEnabled = SystemDuplicateGuard.isSystemHeadsUpEnabled(context)
        val peekSuppressed = SystemDuplicateGuard.isPeekSuppressionApplied(context)

        return SystemReadinessState(
            notificationsEnabled = notificationsEnabled,
            postNotificationsGranted = postNotificationsGranted,
            canUseFullScreenIntent = canUseFsi,
            canDrawOverlays = canOverlay,
            notificationListenerGranted = listenerGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            notificationPolicyAccessGranted = policyAccessGranted,
            systemHeadsUpEnabled = headsUpEnabled,
            peekSuppressionActive = peekSuppressed,
            isScreenInteractive = pm?.isInteractive ?: true,
            isKeyguardLocked = km?.isKeyguardLocked ?: false,
        )
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val component = ComponentName(context, TNotFNotificationListenerService::class.java)
        val flat = try {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to read enabled_notification_listeners", e)
            return false
        } ?: return false

        val expectedFull = component.flattenToString()
        val expectedShort = component.flattenToShortString()
        return flat.split(':').any { entry ->
            entry.equals(expectedFull, ignoreCase = true) ||
                entry.equals(expectedShort, ignoreCase = true)
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        startSafely(context, intent)
    }

    fun openOverlaySettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.fromParts("package", context.packageName, null),
            )
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        startSafely(context, intent)
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        startSafely(context, intent)
    }

    fun openFullScreenIntentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        startSafely(context, intent)
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val directIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            } else {
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            }
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        startSafely(context, directIntent)
    }

    fun manufacturerBatteryGuidance(): String {
        val m = Build.MANUFACTURER.lowercase()
        return when {
            m.contains("samsung") -> "Samsung One UI: Settings → Apps → T-NotF → Battery → Unrestricted. Also remove T-NotF from Deep Sleeping Apps."
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> "Xiaomi MIUI/HyperOS: Enable Autostart for T-NotF and set Battery Saver to No restrictions."
            m.contains("oneplus") || m.contains("oppo") || m.contains("realme") -> "ColorOS/OxygenOS: App Info → Battery usage → Allow background activity and enable Auto-launch."
            m.contains("huawei") || m.contains("honor") -> "EMUI/MagicOS: App Launch → Set T-NotF to Manage manually (Auto-launch, Secondary launch, Run in background)."
            m.contains("vivo") -> "FuntouchOS: Background Power Consumption Management → Allow high background power usage for T-NotF."
            else -> "Stock Android/Pixel: App Info → App battery usage → Allow background usage (Unrestricted) for the most reliable wake timing."
        }
    }

    private fun startSafely(context: Context, intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Target settings screen unavailable for ${intent.action}, opening general Settings", e)
            try {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (fallbackError: RuntimeException) {
                Log.e(TAG, "Unable to open Android Settings", fallbackError)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission denied opening ${intent.action}", e)
        }
    }
}
