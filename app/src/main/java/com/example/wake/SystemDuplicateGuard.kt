package com.example.wake

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * Configures Android safely (without root or WRITE_SECURE_SETTINGS) to prevent
 * double notifications when T-NotF renders its custom floating notification banner.
 *
 * Strategy:
 * 1. When the user enables "Replace System Pop-Up" and grants Do Not Disturb Access,
 *    applies a Peek-Only NotificationManager.Policy that allows ALL alert categories
 *    (calls, messages, events, reminders, alarms, media, system, conversations) while
 *    suppressing only visual heads-up peeking banners (SUPPRESSED_EFFECT_PEEK on API 28+).
 * 2. Snapshots the user's previous policy and interruption filter so turning the toggle
 *    or Edge Lighting off cleanly restores the original system behavior.
 * 3. Provides direct deep links to Do Not Disturb Access and per-app notification settings
 *    for OEMs or users who prefer per-app pop-up control.
 */
object SystemDuplicateGuard {

    private const val TAG = "SystemDuplicateGuard"
    private const val PREFS_NAME = "tnotf_duplicate_guard"
    private const val KEY_APPLIED = "peek_suppressed_by_app"
    private const val KEY_PREV_FILTER = "prev_interruption_filter"
    private const val KEY_PREV_CATEGORIES = "prev_priority_categories"
    private const val KEY_PREV_CALL_SENDERS = "prev_priority_call_senders"
    private const val KEY_PREV_MSG_SENDERS = "prev_priority_msg_senders"
    private const val KEY_PREV_SUPPRESSED = "prev_suppressed_visual_effects"

    enum class GuardStatus {
        ACTIVE,
        NEEDS_DND_ACCESS,
        DISABLED,
        SYSTEM_HEADS_UP_ALREADY_OFF,
    }

    fun isPolicyAccessGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun isSystemHeadsUpEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, "heads_up_notifications_enabled", 1) != 0
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to read heads_up_notifications_enabled", e)
            true
        }
    }

    fun isPeekSuppressionApplied(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_APPLIED, false)) return false
        if (!isPolicyAccessGranted(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
    }

    fun inspectStatus(context: Context, featureEnabled: Boolean): GuardStatus {
        if (!featureEnabled) return GuardStatus.DISABLED
        if (!isSystemHeadsUpEnabled(context)) return GuardStatus.SYSTEM_HEADS_UP_ALREADY_OFF
        if (!isPolicyAccessGranted(context)) return GuardStatus.NEEDS_DND_ACCESS
        return if (isPeekSuppressionApplied(context)) GuardStatus.ACTIVE else GuardStatus.DISABLED
    }

    /**
     * Synchronizes system peek-only suppression with user toggles.
     * Returns true if suppression is active or cleanly restored, false if blocked by missing access.
     */
    fun sync(
        context: Context,
        edgeLightingEnabled: Boolean,
        replaceSystemPopup: Boolean,
    ): Boolean {
        val shouldSuppress = edgeLightingEnabled && replaceSystemPopup
        return if (shouldSuppress) {
            applyPeekOnlySuppression(context)
        } else {
            restoreOriginalPolicy(context)
            true
        }
    }

    fun applyPeekOnlySuppression(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        if (!nm.isNotificationPolicyAccessGranted) {
            Log.i(TAG, "DND policy access not granted; cannot suppress system heads-up pop-ups")
            return false
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_APPLIED, false)) {
            val prevPolicy = nm.notificationPolicy
            prefs.edit()
                .putInt(KEY_PREV_FILTER, nm.currentInterruptionFilter)
                .putInt(KEY_PREV_CATEGORIES, prevPolicy?.priorityCategories ?: -1)
                .putInt(KEY_PREV_CALL_SENDERS, prevPolicy?.priorityCallSenders ?: NotificationManager.Policy.PRIORITY_SENDERS_ANY)
                .putInt(KEY_PREV_MSG_SENDERS, prevPolicy?.priorityMessageSenders ?: NotificationManager.Policy.PRIORITY_SENDERS_ANY)
                .putInt(KEY_PREV_SUPPRESSED, prevPolicy?.suppressedVisualEffects ?: 0)
                .putBoolean(KEY_APPLIED, true)
                .apply()
        }

        val newPolicy = buildPeekOnlyPolicy(nm.notificationPolicy)
        return try {
            nm.setNotificationPolicy(newPolicy)
            if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
            Log.i(TAG, "Peek-only suppression active (all alert categories preserved)")
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException applying peek-only notification policy", e)
            prefs.edit().putBoolean(KEY_APPLIED, false).apply()
            false
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unexpected error applying peek-only notification policy", e)
            false
        }
    }

    fun restoreOriginalPolicy(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_APPLIED, false)) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null && nm.isNotificationPolicyAccessGranted) {
            try {
                val prevCategories = prefs.getInt(KEY_PREV_CATEGORIES, -1)
                val prevCalls = prefs.getInt(KEY_PREV_CALL_SENDERS, NotificationManager.Policy.PRIORITY_SENDERS_ANY)
                val prevMsgs = prefs.getInt(KEY_PREV_MSG_SENDERS, NotificationManager.Policy.PRIORITY_SENDERS_ANY)
                val prevSuppressed = prefs.getInt(KEY_PREV_SUPPRESSED, 0)
                if (prevCategories >= 0) {
                    val restored = NotificationManager.Policy(
                        prevCategories,
                        prevCalls,
                        prevMsgs,
                        prevSuppressed,
                    )
                    nm.setNotificationPolicy(restored)
                }
                val prevFilter = prefs.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
                nm.setInterruptionFilter(prevFilter)
                Log.i(TAG, "Restored previous system notification policy")
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to restore previous notification policy", e)
            }
        }
        prefs.edit().clear().apply()
    }

    internal fun buildPeekOnlyPolicy(existing: NotificationManager.Policy?): NotificationManager.Policy {
        var categories = (existing?.priorityCategories ?: 0) or
            NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
            NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or
            NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES or
            NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS or
            NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            categories = categories or
                NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_CONVERSATIONS
        }

        val suppressedEffects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (existing?.suppressedVisualEffects ?: 0) or NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK
        } else {
            @Suppress("DEPRECATION")
            (existing?.suppressedVisualEffects ?: 0) or NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON
        }

        return NotificationManager.Policy(
            categories,
            NotificationManager.Policy.PRIORITY_SENDERS_ANY,
            NotificationManager.Policy.PRIORITY_SENDERS_ANY,
            suppressedEffects,
        )
    }

    fun openDndPolicyAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        startSafely(context, intent)
    }

    fun openAppNotificationSettings(context: Context, packageName: String) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        }
        startSafely(context, intent)
    }

    fun oemPopupGuidance(): String {
        val m = Build.MANUFACTURER.lowercase()
        return when {
            m.contains("samsung") ->
                "Samsung One UI: Also turn off Settings → Notifications → Notification pop-up style (or Edge lighting style) so only T-NotF appears."
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "Xiaomi HyperOS/MIUI: Turn off 'Floating notifications' per app if you want T-NotF to replace system banners without DND."
            m.contains("oneplus") || m.contains("oppo") || m.contains("realme") ->
                "ColorOS/OxygenOS: Disable 'Banner' in each app's notification settings for per-app pop-up replacement."
            else ->
                "Tip: Peek-Only Guard hides floating system banners while keeping sounds, calls, alarms, and notification-shade icons active."
        }
    }

    private fun startSafely(context: Context, intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Target settings screen unavailable for ${intent.action}", e)
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission denied opening ${intent.action}", e)
        }
    }
}
