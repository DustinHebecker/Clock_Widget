// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/** Resolves the location (auto or manual), downloads the forecast and caches it. */
class WeatherRepository(
    context: Context,
    private val client: OpenMeteoClient = OpenMeteoClient(),
) {
    private val app = context.applicationContext
    private val settingsStore = SettingsStore(app)
    private val cache = WeatherCache(app)
    private val location = LocationProvider(app)
    private val state = app.getSharedPreferences("weather_state", Context.MODE_PRIVATE)

    sealed interface Result {
        data class Success(val snapshot: WeatherSnapshot) : Result
        data object NoLocation : Result
        data class Failure(val error: Throwable) : Result
    }

    fun cached(): WeatherSnapshot? = cache.load()

    fun lastError(): String? = state.getString("last_error", null)

    /**
     * @param interactive true if called while one of our activities is in the foreground; only then
     * (or with background permission) a fresh location fix is requested.
     */
    suspend fun refresh(interactive: Boolean): Result = mutex.withLock {
        withContext(Dispatchers.IO) {
            val settings = settingsStore.load()
            val coords = resolveCoordinates(settings, interactive) ?: run {
                state.edit { putString("last_error", "no_location") }
                return@withContext Result.NoLocation
            }
            try {
                val (raw, forecast) = client.fetchForecast(coords.lat, coords.lon, settings.tempUnit, settings.windUnit)
                val now = System.currentTimeMillis()
                cache.save(raw, coords.name, now, settings.tempUnit, settings.windUnit)
                state.edit { remove("last_error"); putLong("last_success", now) }
                Result.Success(WeatherSnapshot(forecast, coords.name, now, settings.tempUnit, settings.windUnit))
            } catch (e: Exception) {
                Log.w(TAG, "Weather refresh failed", e)
                state.edit { putString("last_error", e.message ?: e.javaClass.simpleName) }
                Result.Failure(e)
            }
        }
    }

    private data class Coords(val lat: Double, val lon: Double, val name: String)

    private suspend fun resolveCoordinates(s: WidgetSettings, interactive: Boolean): Coords? {
        if (s.locationMode == LocationMode.MANUAL) {
            return if (s.hasManualLocation) Coords(s.manualLat, s.manualLon, s.manualName) else null
        }
        // Automatic mode: try a fix, otherwise fall back to the last resolved position.
        val canLocate = location.hasForegroundPermission() && (interactive || location.hasBackgroundPermission())
        val fix = if (canLocate) runCatching { location.obtain() }.getOrNull() else null
        if (fix != null) {
            val lastLat = state.getString("auto_lat", null)?.toDoubleOrNull()
            val lastLon = state.getString("auto_lon", null)?.toDoubleOrNull()
            val lastName = state.getString("auto_name", null)
            val moved = lastLat == null || lastLon == null || distanceKm(lastLat, lastLon, fix.latitude, fix.longitude) > 2.0
            val name = if (!moved && !lastName.isNullOrBlank()) lastName
            else location.placeName(fix.latitude, fix.longitude) ?: formatCoords(fix.latitude, fix.longitude)
            state.edit {
                putString("auto_lat", fix.latitude.toString())
                putString("auto_lon", fix.longitude.toString())
                putString("auto_name", name)
            }
            return Coords(fix.latitude, fix.longitude, name)
        }
        val lat = state.getString("auto_lat", null)?.toDoubleOrNull()
        val lon = state.getString("auto_lon", null)?.toDoubleOrNull()
        if (lat != null && lon != null) {
            return Coords(lat, lon, state.getString("auto_name", null) ?: formatCoords(lat, lon))
        }
        // Last resort: a manually chosen place, if one was ever configured.
        return if (s.hasManualLocation) Coords(s.manualLat, s.manualLon, s.manualName) else null
    }

    companion object {
        private const val TAG = "WeatherRepository"
        private val mutex = Mutex()

        fun formatCoords(lat: Double, lon: Double) = "%.2f°, %.2f°".format(Locale.getDefault(), lat, lon)

        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = Math.sin(dLat / 2).let { it * it } +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2).let { it * it }
            return 2 * r * Math.asin(Math.sqrt(a))
        }
    }
}
