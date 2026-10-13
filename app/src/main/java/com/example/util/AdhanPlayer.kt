package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AdhanPlayer {

    /**
     * Plays a peaceful melodic Islamic prayer call tone and triggers rhythmic vibration.
     */
    fun playPrayerAlert(context: Context) {
        val vibrator = getVibrator(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 500, 250, 500, 250, 1000),
                    -1
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(longArrayOf(0, 500, 250, 500), -1)
        }

        CoroutineScope(Dispatchers.Default).launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_ALARM, 80)
                // Melodic sequence resembling opening takbeer harmonics
                val tones = listOf(
                    ToneGenerator.TONE_PROP_BEEP2 to 400L,
                    ToneGenerator.TONE_CDMA_HIGH_L to 600L,
                    ToneGenerator.TONE_PROP_PROMPT to 500L,
                    ToneGenerator.TONE_CDMA_ALERT_NETWORK_LITE to 800L
                )
                for ((tone, dur) in tones) {
                    toneGen.startTone(tone, dur.toInt())
                    delay(dur + 100L)
                }
                toneGen.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Plays a gentle double-pulse warning 2 minutes prior to lock.
     */
    fun playWarningAlert(context: Context) {
        val vibrator = getVibrator(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(300)
        }

        CoroutineScope(Dispatchers.Default).launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 300)
                delay(350)
                toneGen.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
