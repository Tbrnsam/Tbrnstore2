package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.model.SystemEventEffect
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Monitors real Android hardware/system events using least-privilege APIs:
 * - Charging state: ACTION_POWER_CONNECTED (no extra permissions)
 * - Low battery threshold: ACTION_BATTERY_CHANGED (one-shot trigger with hysteresis)
 * - Music-reactive lighting: AudioManager.AudioPlaybackCallback (API 26+, no RECORD_AUDIO)
 */
class SystemEventsMonitor(
    private val context: Context,
    private val onEventTriggered: (effect: SystemEventEffect, title: String, message: String) -> Unit,
    private val thresholdProvider: () -> Int,
    private val isEventEnabled: (SystemEventEffect) -> Boolean,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val started = AtomicBoolean(false)
    private var lowBatteryAlertedForCycle = false
    private var musicPlaying = false
    private var lastMusicPulseMs = 0L

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    if (isEventEnabled(SystemEventEffect.CHARGING)) {
                        val pct = readBatteryPercent(intent)
                        val body = if (pct in 0..100) "Charging started ($pct%)" else "Power cable connected"
                        onEventTriggered(SystemEventEffect.CHARGING, "Charging", body)
                    }
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val pct = readBatteryPercent(intent)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    val threshold = thresholdProvider().coerceIn(5, 50)
                    if (pct !in 0..100) return
                    if (plugged || pct > threshold + 5) {
                        lowBatteryAlertedForCycle = false
                    } else if (pct <= threshold && !lowBatteryAlertedForCycle && isEventEnabled(SystemEventEffect.LOW_BATTERY)) {
                        lowBatteryAlertedForCycle = true
                        onEventTriggered(
                            SystemEventEffect.LOW_BATTERY,
                            "Low Battery",
                            "Battery reached $pct% (threshold $threshold%)",
                        )
                    }
                }
            }
        }
    }

    private var playbackCallback: AudioManager.AudioPlaybackCallback? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(powerReceiver, filter)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to register system power/battery receiver", e)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioManager != null) {
            val cb = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
                    val mediaActive = configs.any { cfg ->
                        val usage = cfg.audioAttributes.usage
                        usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
                    }
                    val now = System.currentTimeMillis()
                    if (mediaActive && !musicPlaying && isEventEnabled(SystemEventEffect.MUSIC_REACTIVE)) {
                        if (now - lastMusicPulseMs > MUSIC_DEBOUNCE_MS) {
                            lastMusicPulseMs = now
                            onEventTriggered(
                                SystemEventEffect.MUSIC_REACTIVE,
                                "Music Reactive",
                                "Audio playback detected — spectrum glow active",
                            )
                        }
                    }
                    musicPlaying = mediaActive
                }
            }
            playbackCallback = cb
            try {
                audioManager.registerAudioPlaybackCallback(cb, mainHandler)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to register AudioPlaybackCallback", e)
            }
        }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        try {
            context.unregisterReceiver(powerReceiver)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Power receiver already unregistered", e)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            playbackCallback?.let { cb ->
                try {
                    audioManager?.unregisterAudioPlaybackCallback(cb)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Unable to unregister AudioPlaybackCallback", e)
                }
            }
            playbackCallback = null
        }
        musicPlaying = false
    }

    private fun readBatteryPercent(intent: Intent): Int {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
    }

    companion object {
        private const val TAG = "SystemEventsMonitor"
        private const val MUSIC_DEBOUNCE_MS = 12_000L
    }
}
