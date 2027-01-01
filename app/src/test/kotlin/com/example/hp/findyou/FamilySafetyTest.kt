package com.example.hp.findyou

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.VIBRATE
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
import com.example.hp.findyou.device.FamilyIntents
import com.example.hp.findyou.device.LocationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FamilySafetyTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun mergedManifestLimitsAndroidPermissionsToVibrationAndForegroundLocation() {
        val info = app.packageManager.getPackageInfo(
            app.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
        )
        val platformPermissions = info.requestedPermissions.orEmpty()
            .filter { it.startsWith("android.permission.") }.toSet()
        assertEquals(setOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION, VIBRATE), platformPermissions)
    }

    @Test fun reviewingLocalRecordsOnlyOpensSystemScreens() {
        val calls = FamilyIntents.calls()
        assertEquals(Intent.ACTION_VIEW, calls.action)
        assertEquals(CallLog.Calls.CONTENT_TYPE, calls.type)
        assertNull(calls.data)
        assertNull(calls.extras)
        val messages = FamilyIntents.messages()
        assertEquals(Intent.ACTION_MAIN, messages.action)
        assertTrue(requireNotNull(messages.selector).hasCategory(Intent.CATEGORY_APP_MESSAGING))
        assertNull(messages.data)
        assertNull(messages.extras)
    }

    @Test fun smsPreviewIsSelfContainedAndPreservesCoordinateSignsAndAccuracy() {
        val composer = MessageComposer(app.resources)
        val plain = composer.compose(MessageKind.HELP, null)
        val withLocation = composer.compose(MessageKind.HELP, LocationResult.Fix(-36.123456, 0.125, 900))
        assertTrue(withLocation.startsWith(plain))
        assertTrue(withLocation.contains("-36.12346"))
        assertTrue(withLocation.contains("0.12500"))
        assertTrue(withLocation.contains("精度约 900 米"))
        assertFalse(withLocation.contains("http"))
        assertFalse(plain.contains("纬度"))
        assertTrue(composer.compose(MessageKind.SAFE, null).contains("安全"))
        assertTrue(composer.compose(MessageKind.CHECK_IN_REQUEST, null).contains("报平安"))
    }
}
