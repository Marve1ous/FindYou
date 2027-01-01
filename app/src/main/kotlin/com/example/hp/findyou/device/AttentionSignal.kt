package com.example.hp.findyou.device

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** The foreground owner calls stop after ten seconds or as soon as it leaves the screen. */
interface AttentionSignal {
    fun start(): Boolean
    fun stop()
}

class AndroidAttentionSignal(context: Context) : AttentionSignal {
    private val app = context.applicationContext
    private var tone: Ringtone? = null
    private var motor: Vibrator? = null
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    override fun start(): Boolean {
        stop()
        val mode = try {
            val notifications = app.getSystemService(NotificationManager::class.java)
            if (notifications?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                return false
            }
            app.getSystemService(AudioManager::class.java)?.ringerMode
        } catch (_: RuntimeException) {
            return false
        }
        if (mode != AudioManager.RINGER_MODE_NORMAL && mode != AudioManager.RINGER_MODE_VIBRATE) {
            return false
        }
        val ringing = mode == AudioManager.RINGER_MODE_NORMAL && playTone()
        val vibrating = vibrate()
        return ringing || vibrating
    }

    private fun playTone(): Boolean {
        try {
            val type = RingtoneManager.TYPE_RINGTONE
            if (RingtoneManager.getActualDefaultRingtoneUri(app, type) == null) return false
            val ringtone = RingtoneManager.getRingtone(app, RingtoneManager.getDefaultUri(type))
                ?: return false
            tone = ringtone
            ringtone.audioAttributes = attributes
            // Leave the user's stream volume unchanged and avoid indefinite looping.
            ringtone.play()
            if (ringtone.isPlaying) return true
        } catch (_: RuntimeException) {
            // The selected sound may no longer be accessible. Vibration can still work.
        }
        stopTone()
        return false
    }

    @Suppress("DEPRECATION")
    private fun vibrate(): Boolean {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                app.getSystemService(Vibrator::class.java)
            }
            if (vibrator == null || !vibrator.hasVibrator()) return false
            val pattern = LongArray(20) { if (it == 0) 0L else if (it % 2 == 0) 600L else 400L }
            val effect = VibrationEffect.createWaveform(pattern, -1)
            motor = vibrator
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_RINGTONE))
            } else {
                vibrator.vibrate(effect, attributes)
            }
            return true
        } catch (_: RuntimeException) {
            stopMotor()
            return false
        }
    }

    override fun stop() {
        stopTone()
        stopMotor()
    }

    private fun stopTone() {
        val playing = tone ?: return
        tone = null
        try {
            playing.stop()
        } catch (_: RuntimeException) {
            // A failed audio service must not prevent vibration cleanup.
        }
    }

    private fun stopMotor() {
        val vibrating = motor ?: return
        motor = null
        try {
            vibrating.cancel()
        } catch (_: RuntimeException) {
            // The waveform is finite even if the service disappears.
        }
    }
}
