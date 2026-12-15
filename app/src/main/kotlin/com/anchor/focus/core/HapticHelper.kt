package com.anchor.focus.core

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Lightweight, permission-free haptic and soft-tone helper for Focus completion cues.
 */
object HapticHelper {

    fun performTick(view: View) {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } catch (_: Exception) {
        }
    }

    fun playFocusComplete(view: View) {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } catch (_: Exception) {
        }
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            view.postDelayed({ tone.release() }, 250L)
        } catch (_: Exception) {
        }
    }
}
