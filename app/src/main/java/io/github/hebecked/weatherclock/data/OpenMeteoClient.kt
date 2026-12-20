// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Minimal Open-Meteo client (https://open-meteo.com, free, no API key, no registration).
 * Uses HttpURLConnection so no extra HTTP library is needed.
 */
class OpenMeteoClient(
    private val forecastBase: String = "https://api.open-meteo.com/v1/forecast",
    private val geocodingBase: String = "https://geocoding-api.open-meteo.com/v1/search",
) {

    fun forecastUrl(lat: Double, lon: Double, tempUnit: TempUnit, windUnit: WindUnit, days: Int = 7): String {
        val params = linkedMapOf(
            // ~1 km precision is plenty for a forecast grid and shares less about the user's position
            "latitude" to "%.2f".format(Locale.ROOT, lat),
            "longitude" to "%.2f".format(Locale.ROOT, lon),
            "current" to "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
                "weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
            "hourly" to "temperature_2m,weather_code,precipitation_probability,is_day",
            "daily" to "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,daylight_duration," +
                "precipitation_sum,precipitation_probability_max,wind_speed_10m_max,uv_index_max",
            "timezone" to "auto",
            "forecast_days" to days.toString(),
            "forecast_hours" to "25",
            "temperature_unit" to if (tempUnit == TempUnit.FAHRENHEIT) "fahrenheit" else "celsius",
            "wind_speed_unit" to when (windUnit) {
                WindUnit.KMH -> "kmh"; WindUnit.MS -> "ms"; WindUnit.MPH -> "mph"; WindUnit.KN -> "kn"
            },
        )
        return forecastBase + "?" + params.entries.joinToString("&") { (k, v) -> "$k=${v.urlEncode()}" }
    }

    fun geocodingUrl(query: String, language: String, count: Int = 10): String =
        "$geocodingBase?name=${query.trim().urlEncode()}&count=$count&language=${language.urlEncode()}&format=json"

    @Throws(IOException::class, WeatherParseException::class)
    fun fetchForecast(lat: Double, lon: Double, tempUnit: TempUnit, windUnit: WindUnit): Pair<String, Forecast> {
        val body = get(forecastUrl(lat, lon, tempUnit, windUnit))
        return body to OpenMeteoParser.parse(body)
    }

    @Throws(IOException::class)
    fun searchLocation(query: String, language: String = Locale.getDefault().language): List<GeoResult> {
        if (query.isBlank()) return emptyList()
        return GeocodingParser.parse(get(geocodingUrl(query, language)))
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("User-Agent", "WeatherClockWidget/1.0 (Android)")
            val code = conn.responseCode
            val raw = if (code in 200..299) conn.inputStream else conn.errorStream
            val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true) && raw != null) GZIPInputStream(raw) else raw
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IOException("HTTP $code: ${text.take(200)}")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, "UTF-8")
}
