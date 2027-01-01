package com.example.hp.findyou.device

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

interface LocationSource {
    suspend fun current(): LocationResult
}

sealed interface LocationResult {
    data class Fix(val latitude: Double, val longitude: Double, val accuracyMeters: Int?) : LocationResult
    data object Disabled : LocationResult
    data object Denied : LocationResult
    data object Unavailable : LocationResult
}

class AndroidLocationSource(context: Context) : LocationSource {
    private val app = context.applicationContext

    override suspend fun current(): LocationResult = withContext(Dispatchers.Main.immediate) {
        val fine = ContextCompat.checkSelfPermission(app, ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
        if (!fine && ContextCompat.checkSelfPermission(app, ACCESS_COARSE_LOCATION) != PERMISSION_GRANTED) {
            return@withContext LocationResult.Denied
        }
        val manager = app.getSystemService(LocationManager::class.java)
            ?: return@withContext LocationResult.Unavailable
        try {
            if (!LocationManagerCompat.isLocationEnabled(manager)) {
                return@withContext LocationResult.Disabled
            }
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                if (fine || Build.VERSION.SDK_INT >= 31) add(LocationManager.GPS_PROVIDER)
            }.filter { manager.isProviderEnabled(it) }
            if (providers.isEmpty()) return@withContext LocationResult.Unavailable
            withTimeoutOrNull(20_000L) { firstFix(manager, providers) } ?: LocationResult.Unavailable
        } catch (_: SecurityException) {
            LocationResult.Denied
        } catch (_: IllegalArgumentException) {
            LocationResult.Unavailable
        }
    }

    // Permission checked in current(). Registration and callbacks both run on the main thread.
    @SuppressLint("MissingPermission")
    private suspend fun firstFix(manager: LocationManager, providers: List<String>): LocationResult {
        val requests = providers.map { CancellationSignal() }
        val executor = ContextCompat.getMainExecutor(app)
        try {
            return suspendCancellableCoroutine { continuation ->
                var remaining = providers.size
                var failure: LocationResult = LocationResult.Unavailable

                fun complete(location: Location?) {
                    if (!continuation.isActive) return
                    val fix = location?.freshFix(SystemClock.elapsedRealtimeNanos())
                    remaining--
                    if (fix != null || remaining == 0) continuation.resume(fix ?: failure)
                }

                providers.forEachIndexed { index, provider ->
                    if (!continuation.isActive) return@forEachIndexed
                    try {
                        LocationManagerCompat.getCurrentLocation(
                            manager, provider, requests[index], executor,
                        ) { location -> complete(location) }
                    } catch (_: SecurityException) {
                        failure = LocationResult.Denied
                        complete(null)
                    } catch (_: IllegalArgumentException) {
                        // A provider can disappear between the enabled check and registration.
                        complete(null)
                    }
                }
            }
        } finally {
            // Also cancel the other providers after a successful fix.
            requests.forEach { it.cancel() }
        }
    }
}

internal fun Location.freshFix(nowNanos: Long): LocationResult.Fix? {
    if (elapsedRealtimeNanos <= 0 || nowNanos - elapsedRealtimeNanos !in 0L..30_000_000_000L) return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    val meters = if (hasAccuracy() && accuracy.isFinite() && accuracy >= 0f) {
        ceil(accuracy).toInt()
    } else null
    return LocationResult.Fix(latitude, longitude, meters)
}
