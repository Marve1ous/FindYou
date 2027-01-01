package com.example.hp.findyou.device

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.location.LocationManager.NETWORK_PROVIDER
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidLocationSourceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val providers = shadowOf(requireNotNull(app.getSystemService(LocationManager::class.java)))
    private val source = AndroidLocationSource(app)

    @Test
    fun permissionDeniedDoesNotRegisterRequests() = runTest {
        shadowOf(app).denyPermissions(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
        assertEquals(LocationResult.Denied, source.current())
        assertNoRequests()
    }

    @Test
    fun disabledServicesAreDistinctFromDeniedPermission() = runTest {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)
        providers.setLocationEnabled(false)
        assertEquals(LocationResult.Disabled, source.current())
        assertNoRequests()
    }

    @Test
    fun coarsePermissionAllowsNetworkFixAndReleasesOtherProviders() = runTest {
        shadowOf(app).denyPermissions(ACCESS_FINE_LOCATION)
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)
        enableProviders()
        val result = async(start = CoroutineStart.UNDISPATCHED) { source.current() }
        assertTrue(providers.getLocationRequests(NETWORK_PROVIDER).isNotEmpty())

        providers.simulateLocation(Location(NETWORK_PROVIDER).apply {
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = System.currentTimeMillis()
            latitude = 32.5
            longitude = 117.0
            accuracy = 1400f
        })
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocationResult.Fix(32.5, 117.0, 1400), result.await())
        assertNoRequests()
    }

    @Test
    fun cancellationReleasesAllPendingProviders() = runTest {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
        enableProviders()
        val pending = async(start = CoroutineStart.UNDISPATCHED) { source.current() }
        assertTrue(providers.getLocationRequests(NETWORK_PROVIDER).isNotEmpty())
        assertTrue(providers.getLocationRequests(GPS_PROVIDER).isNotEmpty())
        pending.cancelAndJoin()
        assertNoRequests()
    }

    private fun enableProviders() {
        providers.setLocationEnabled(true)
        providers.setProviderEnabled(NETWORK_PROVIDER, true)
        providers.setProviderEnabled(GPS_PROVIDER, true)
    }

    private fun assertNoRequests() {
        for (provider in listOf(NETWORK_PROVIDER, GPS_PROVIDER, LocationManager.FUSED_PROVIDER)) {
            assertTrue(provider, providers.getLocationRequests(provider).isEmpty())
        }
    }
}
