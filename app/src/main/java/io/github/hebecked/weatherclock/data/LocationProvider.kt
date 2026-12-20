// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * Location without Google Play Services: uses the platform LocationManager (fused provider
 * where available) with coarse accuracy, which is all a weather forecast needs.
 */
class LocationProvider(private val context: Context) {

    private val lm = context.getSystemService(LocationManager::class.java)

    fun hasForegroundPermission(): Boolean = granted(Manifest.permission.ACCESS_COARSE_LOCATION) ||
        granted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasBackgroundPermission(): Boolean =
        hasForegroundPermission() && granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    fun isLocationEnabled(): Boolean = lm?.isLocationEnabled == true

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    /** Best cached fix of all providers, or null. */
    fun lastKnown(): Location? {
        if (!hasForegroundPermission() || lm == null) return null
        return candidateProviders().mapNotNull { p ->
            try { lm.getLastKnownLocation(p) } catch (_: SecurityException) { null } catch (_: IllegalArgumentException) { null }
        }.maxByOrNull { it.elapsedRealtimeNanos }
    }

    /**
     * Returns a location fix: a recent cached one if available (younger than [maxAgeMs]), otherwise
     * a fresh single fix (bounded by [timeoutMs]), falling back to the older cached fix.
     */
    suspend fun obtain(maxAgeMs: Long = 30 * 60_000L, timeoutMs: Long = 20_000L): Location? {
        if (!hasForegroundPermission() || lm == null) return null
        val cached = lastKnown()
        if (cached != null && ageMs(cached) <= maxAgeMs) return cached
        val provider = freshProvider() ?: return cached
        val fresh = withTimeoutOrNull(timeoutMs) { currentLocation(provider) }
        return fresh ?: cached
    }

    private fun ageMs(l: Location): Long =
        (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000L

    private fun candidateProviders(): List<String> = buildList {
        add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
    }.filter { runCatching { lm!!.hasProvider(it) }.getOrDefault(false) }

    private fun freshProvider(): String? {
        val m = lm ?: return null
        return listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { m.hasProvider(it) && m.isProviderEnabled(it) }.getOrDefault(false) }
    }

    private suspend fun currentLocation(provider: String): Location? = suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        val executor = Executors.newSingleThreadExecutor()
        cont.invokeOnCancellation {
            signal.cancel()
            executor.shutdown() // the callback never runs after a cancel (e.g. timeout)
        }
        try {
            lm!!.getCurrentLocation(provider, signal, executor) { loc ->
                executor.shutdown()
                if (cont.isActive) cont.resume(loc)
            }
        } catch (e: SecurityException) {
            executor.shutdown()
            if (cont.isActive) cont.resume(null)
        } catch (e: IllegalArgumentException) {
            executor.shutdown()
            if (cont.isActive) cont.resume(null)
        }
    }

    /** Reverse geocoding via the platform Geocoder (no extra permission); null if unavailable. */
    suspend fun placeName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = withTimeoutOrNull(8_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<android.location.Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }
                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
            }
        } ?: return null
        return address.locality ?: address.subLocality ?: address.subAdminArea ?: address.adminArea
    }
}
