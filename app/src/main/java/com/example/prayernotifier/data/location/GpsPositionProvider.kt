package com.example.prayernotifier.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * [PositionProvider] backed by Android's own `LocationManager` GPS — no
 * Google Play services anywhere in the chain. A fix younger than
 * [FRESH_AGE_MS] is reused at once; otherwise GPS is asked for a fresh
 * one (up to [FIX_TIMEOUT_MS], cancellable), falling back to the last
 * known GPS location of any age so an indoor fix still lands somewhere.
 *
 * Note: this provider only *checks* permissions — requesting them needs
 * an Activity, so that stays in the UI layer.
 */
class GpsPositionProvider(context: Context) : PositionProvider {
    private val app = context.applicationContext

    override suspend fun currentFix(): PositionOutcome = withContext(Dispatchers.IO) {
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return@withContext PositionOutcome.PermissionMissing

        val manager = app.getSystemService(LocationManager::class.java)
            ?: return@withContext PositionOutcome.ServiceDisabled
        val gpsEnabled = try {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (e: SecurityException) {
            return@withContext PositionOutcome.PermissionMissing
        } catch (e: IllegalArgumentException) {
            false
        }
        if (!gpsEnabled) return@withContext PositionOutcome.ServiceDisabled

        val lastKnown = try {
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        } catch (e: SecurityException) {
            return@withContext PositionOutcome.PermissionMissing
        } catch (e: Exception) {
            null
        }
        if (lastKnown != null && isFreshFix(lastKnown.time, System.currentTimeMillis())) {
            return@withContext PositionOutcome.Fix(LatLng(lastKnown.latitude, lastKnown.longitude))
        }

        val fresh = try {
            withTimeoutOrNull(FIX_TIMEOUT_MS) { requestGpsFix(manager) }
        } catch (e: CancellationException) {
            throw e // caller cancelled (way to stop "looking for GPS")
        } catch (e: SecurityException) {
            return@withContext PositionOutcome.PermissionMissing
        } catch (e: Exception) {
            null
        }
        val location = fresh ?: lastKnown ?: return@withContext PositionOutcome.NoFix
        PositionOutcome.Fix(LatLng(location.latitude, location.longitude))
    }

    /** One fresh GPS fix. Resumes null only via timeout/cancellation around it. */
    private suspend fun requestGpsFix(manager: LocationManager): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    manager.getCurrentLocation(
                        LocationManager.GPS_PROVIDER,
                        signal,
                        ContextCompat.getMainExecutor(app),
                    ) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (cont.isActive) cont.resume(location)
                    }

                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                cont.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
                try {
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(
                        LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper()
                    )
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    companion object {
        /** GPS alone can take a minute indoors; the UI shows progress and a cancel. */
        const val FIX_TIMEOUT_MS = 60_000L

        /** A fix younger than this is reused instantly, like the old fused request. */
        const val FRESH_AGE_MS = 60_000L

        /** True when a last-known fix at [fixTimeMs] is fresh enough to reuse at [nowMs]. */
        fun isFreshFix(fixTimeMs: Long, nowMs: Long, maxAgeMs: Long = FRESH_AGE_MS): Boolean =
            (nowMs - fixTimeMs).coerceAtLeast(0L) <= maxAgeMs
    }
}
