package com.example.game.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class GeigerFeedback(context: Context) {
    private val appContext = context.applicationContext
    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 24)
    }.getOrNull()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tickGeiger(intensity: Float, enabled: Boolean) {
        if (!enabled) return
        val ms = (10 + (intensity * 18).toInt()).coerceIn(10, 32)
        runCatching {
            vibrator?.let {
                if (it.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        it.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        it.vibrate(ms.toLong())
                    }
                }
            }
        }
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 12)
        }
    }

    fun playAlert(enabled: Boolean) {
        if (!enabled) return
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 80)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
