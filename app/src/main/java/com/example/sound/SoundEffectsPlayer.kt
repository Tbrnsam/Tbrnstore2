package com.example.sound

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.data.model.SoundEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SoundEffectsPlayer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun play(effect: SoundEffect, vibrate: Boolean = false) {
        if (vibrate) {
            triggerHaptic()
        }
        if (effect == SoundEffect.SILENT) return

        scope.launch {
            try {
                when (effect) {
                    SoundEffect.SILENT -> Unit
                    SoundEffect.CHIME -> playToneSequence(
                        listOf(Pair(ToneGenerator.TONE_PROP_BEEP, 130)),
                        volume = 72,
                    )
                    SoundEffect.CRYSTAL -> playToneSequence(
                        listOf(Pair(ToneGenerator.TONE_SUP_PIP, 90), Pair(ToneGenerator.TONE_PROP_ACK, 120)),
                        gapMs = 55L,
                        volume = 68,
                    )
                    SoundEffect.PULSE_TONE -> playToneSequence(
                        listOf(Pair(ToneGenerator.TONE_PROP_BEEP2, 110), Pair(ToneGenerator.TONE_PROP_BEEP, 100)),
                        gapMs = 80L,
                        volume = 76,
                    )
                    SoundEffect.SYSTEM_DEFAULT -> {
                        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        val ringtone = RingtoneManager.getRingtone(context, uri)
                        ringtone?.play()
                    }
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unable to play sound effect ${effect.name}", e)
            }
        }
    }

    private suspend fun playToneSequence(
        tones: List<Pair<Int, Int>>,
        gapMs: Long = 0L,
        volume: Int = 70,
    ) {
        var generator: ToneGenerator? = null
        try {
            generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, volume.coerceIn(0, 100))
            tones.forEachIndexed { index, (tone, durationMs) ->
                generator.startTone(tone, durationMs)
                delay(durationMs.toLong() + if (index < tones.lastIndex) gapMs else 40L)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "ToneGenerator unavailable on this device/audio route", e)
        } finally {
            try {
                generator?.release()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed releasing ToneGenerator", e)
            }
        }
    }

    private fun triggerHaptic() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 45, 55, 35), intArrayOf(0, 140, 0, 90), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 45, 55, 35), -1)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Haptic feedback unavailable", e)
        }
    }

    companion object {
        private const val TAG = "SoundEffectsPlayer"
    }
}
