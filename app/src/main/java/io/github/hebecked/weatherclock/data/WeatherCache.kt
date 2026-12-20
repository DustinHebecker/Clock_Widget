// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Persists the last successful forecast (raw JSON + metadata) in the app's private files dir. */
class WeatherCache(context: Context) {
    private val file = File(context.applicationContext.filesDir, "weather_cache.json")

    @Synchronized
    fun save(rawForecast: String, locationName: String, fetchedAtMillis: Long, tempUnit: TempUnit, windUnit: WindUnit) {
        val o = JSONObject()
            .put("raw", rawForecast)
            .put("location", locationName)
            .put("fetched", fetchedAtMillis)
            .put("temp_unit", tempUnit.name)
            .put("wind_unit", windUnit.name)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(o.toString())
            tmp.delete()
        }
    }

    @Synchronized
    fun load(): WeatherSnapshot? = runCatching {
        if (!file.exists()) return null
        val o = JSONObject(file.readText())
        WeatherSnapshot(
            forecast = OpenMeteoParser.parse(o.getString("raw")),
            locationName = o.optString("location"),
            fetchedAtMillis = o.optLong("fetched"),
            tempUnit = runCatching { TempUnit.valueOf(o.optString("temp_unit")) }.getOrDefault(TempUnit.CELSIUS),
            windUnit = runCatching { WindUnit.valueOf(o.optString("wind_unit")) }.getOrDefault(WindUnit.KMH),
        )
    }.getOrNull()

    @Synchronized
    fun clear() {
        file.delete()
    }
}
