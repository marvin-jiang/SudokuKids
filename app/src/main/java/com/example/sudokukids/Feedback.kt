package com.example.sudokukids

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/** 音效(ToneGenerator，完全离线)与震动。 */
class Feedback(ctx: Context) {
    var sound = true
    var vibrate = true

    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (e: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private val vib: Vibrator? = try {
        ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } catch (e: Exception) {
        null
    }

    fun click() { beep(ToneGenerator.TONE_PROP_BEEP, 60); buzz(12) }
    fun correct() { beep(ToneGenerator.TONE_PROP_ACK, 140); buzz(20) }
    fun wrong() { beep(ToneGenerator.TONE_SUP_ERROR, 260); buzz(160) }
    fun complete() { beep(ToneGenerator.TONE_PROP_PROMPT, 500); buzz(350) }

    private fun beep(t: Int, ms: Int) {
        if (!sound) return
        try { tone?.startTone(t, ms) } catch (e: Exception) { }
    }

    @Suppress("DEPRECATION")
    private fun buzz(ms: Long) {
        if (!vibrate) return
        try {
            val v = vib ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(ms)
            }
        } catch (e: Exception) { }
    }
}
