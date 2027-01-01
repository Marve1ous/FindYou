package com.example.hp.findyou.device

import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.media.AudioManager
import android.os.VibratorManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeviceAdaptersTest {
    @Test
    fun handoffsOpenDraftsWithAnInternationalRecipient() {
        val number = "+15550101234"
        val dial = FamilyIntents.dial(number)
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel", dial.scheme)
        assertEquals(number, dial.data?.schemeSpecificPart)

        val body = "到家了 ✓\nhttps://example.org/?a=1&b=2#map"
        val sms = FamilyIntents.sms(number, body)
        assertEquals(Intent.ACTION_SENDTO, sms.action)
        assertEquals("smsto", sms.scheme)
        assertEquals(number, sms.data?.schemeSpecificPart)
        assertEquals(body, sms.getStringExtra("sms_body"))
    }

    @Test
    fun freshnessUsesElapsedTimeAndPreservesCoarseAccuracy() {
        val location = Location("network").apply {
            elapsedRealtimeNanos = 1_000_000_000L
            latitude = 0.0
            longitude = -120.0
            accuracy = 1325.2f
        }
        assertEquals(LocationResult.Fix(0.0, -120.0, 1326), location.freshFix(31_000_000_000L))
        assertNull(location.freshFix(31_000_000_001L))
        assertNull(location.freshFix(999_999_999L))
        location.latitude = Double.NaN
        assertNull(location.freshFix(2_000_000_000L))
    }

    @Test
    fun vibrateModeStartsAFinitePatternAndManualStopCancelsIt() {
        val app = RuntimeEnvironment.getApplication()
        val audio = requireNotNull(app.getSystemService(AudioManager::class.java))
        val manager = requireNotNull(app.getSystemService(VibratorManager::class.java))
        val vibrator = shadowOf(manager.defaultVibrator)
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        val signal = AndroidAttentionSignal(app)

        assertTrue(signal.start())
        assertTrue(vibrator.isVibrating)
        assertEquals(-1, vibrator.repeat)
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode)
        signal.stop()
        assertFalse(vibrator.isVibrating)
    }

    @Test
    fun signalRespectsSilentModeAndDoNotDisturb() {
        val app = RuntimeEnvironment.getApplication()
        val audio = requireNotNull(app.getSystemService(AudioManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val signal = AndroidAttentionSignal(app)
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(signal.start())
        assertEquals(AudioManager.RINGER_MODE_SILENT, audio.ringerMode)

        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        assertFalse(signal.start())
        signal.stop()
    }
}
