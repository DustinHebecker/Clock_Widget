// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class CurrentWeather(
    val temperature: Double,
    val apparentTemperature: Double?,
    val humidity: Int?,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeed: Double?,
    val windDirection: Int?,
    val windGusts: Double?,
    val pressure: Double?,
    val precipitation: Double?,
    val time: LocalDateTime?,
)

data class DailyWeather(
    val date: LocalDate,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val sunrise: LocalDateTime?,
    val sunset: LocalDateTime?,
    val precipitationSum: Double?,
    val precipitationProbability: Int?,
    val windSpeedMax: Double?,
    val uvIndexMax: Double?,
    val daylightSeconds: Double?,
)

data class HourlyWeather(
    val time: LocalDateTime,
    val temperature: Double,
    val weatherCode: Int,
    val precipitationProbability: Int?,
    val isDay: Boolean,
)

/** Parsed Open-Meteo forecast. Temperatures are in the unit that was requested. */
data class Forecast(
    val latitude: Double,
    val longitude: Double,
    val elevation: Double? = null,
    val timezone: ZoneId,
    val current: CurrentWeather,
    val daily: List<DailyWeather>,
    val hourly: List<HourlyWeather>,
)

/** A cached forecast together with where and when it was fetched. */
data class WeatherSnapshot(
    val forecast: Forecast,
    val locationName: String,
    val fetchedAtMillis: Long,
    val tempUnit: TempUnit,
    val windUnit: WindUnit,
) {
    /** Daily entries from [today] on (drops days that are already over when the cache is old). */
    fun upcomingDays(today: LocalDate): List<DailyWeather> = forecast.daily.filter { !it.date.isBefore(today) }

    fun today(today: LocalDate): DailyWeather? = forecast.daily.firstOrNull { it.date == today }

    /** Local wall time at the forecast location. */
    fun localNow(now: Instant): LocalDateTime = LocalDateTime.ofInstant(now, forecast.timezone)

    /**
     * Whether the sun is up at the forecast location at [now]. Evaluated at render time from the
     * sunrise/sunset times, so the sun turns into the moon right after sunset even with older data.
     */
    fun isDaylight(now: Instant): Boolean {
        val local = localNow(now)
        val day = forecast.daily.firstOrNull { it.date == local.toLocalDate() }
        val rise = day?.sunrise
        val set = day?.sunset
        if (rise != null && set != null && rise.isBefore(set)) {
            return !local.isBefore(rise) && local.isBefore(set)
        }
        // Polar day/night or missing data: use the hourly flag, then the current flag.
        forecast.hourly.lastOrNull { !it.time.isAfter(local) }?.let { return it.isDay }
        return forecast.current.isDay
    }

    /** Next sunrise or sunset after [now] (as an Instant), if known. */
    fun nextSunEvent(now: Instant): Instant? {
        val local = localNow(now)
        return forecast.daily.flatMap { listOfNotNull(it.sunrise, it.sunset) }
            .filter { it.isAfter(local) }
            .minOrNull()
            ?.atZone(forecast.timezone)?.toInstant()
    }

    /**
     * Temperature and weather code to show "now". The API's current block is used while it is
     * fresh; for older caches the matching hourly forecast entry is more accurate.
     */
    fun conditionsAt(now: Instant): Pair<Double, Int> {
        val ageMin = (now.toEpochMilli() - fetchedAtMillis) / 60_000L
        if (ageMin in 0..90) return forecast.current.temperature to forecast.current.weatherCode
        val local = localNow(now)
        val hour = forecast.hourly.lastOrNull { !it.time.isAfter(local) }
        val next = forecast.hourly.firstOrNull { it.time.isAfter(local) }
        if (hour != null && next != null) return hour.temperature to hour.weatherCode
        return forecast.current.temperature to forecast.current.weatherCode
    }
}

class WeatherParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

object OpenMeteoParser {

    fun parse(json: String): Forecast = try {
        parse(JSONObject(json))
    } catch (e: WeatherParseException) {
        throw e
    } catch (e: Exception) {
        throw WeatherParseException("Invalid forecast response: ${e.message}", e)
    }

    fun parse(root: JSONObject): Forecast {
        if (root.optBoolean("error", false)) {
            throw WeatherParseException(root.optString("reason", "API error"))
        }
        val zone = runCatching { ZoneId.of(root.optString("timezone", "UTC")) }.getOrDefault(ZoneId.of("UTC"))
        val c = root.optJSONObject("current") ?: throw WeatherParseException("missing 'current'")
        val current = CurrentWeather(
            temperature = c.reqDouble("temperature_2m"),
            apparentTemperature = c.optDoubleOrNull("apparent_temperature"),
            humidity = c.optDoubleOrNull("relative_humidity_2m")?.toInt(),
            weatherCode = c.optInt("weather_code", -1),
            isDay = c.optInt("is_day", 1) == 1,
            windSpeed = c.optDoubleOrNull("wind_speed_10m"),
            windDirection = c.optDoubleOrNull("wind_direction_10m")?.toInt(),
            windGusts = c.optDoubleOrNull("wind_gusts_10m"),
            pressure = c.optDoubleOrNull("pressure_msl"),
            precipitation = c.optDoubleOrNull("precipitation"),
            time = c.optString("time").toDateTimeOrNull(),
        )

        val daily = root.optJSONObject("daily")?.let { d ->
            val dates = d.optJSONArray("time") ?: JSONArray()
            (0 until dates.length()).mapNotNull { i ->
                val date = runCatching { LocalDate.parse(dates.getString(i)) }.getOrNull() ?: return@mapNotNull null
                val max = d.optJSONArray("temperature_2m_max").doubleAt(i) ?: return@mapNotNull null
                val min = d.optJSONArray("temperature_2m_min").doubleAt(i) ?: return@mapNotNull null
                DailyWeather(
                    date = date,
                    weatherCode = d.optJSONArray("weather_code").doubleAt(i)?.toInt() ?: -1,
                    tempMax = max,
                    tempMin = min,
                    sunrise = d.optJSONArray("sunrise").stringAt(i)?.toDateTimeOrNull(),
                    sunset = d.optJSONArray("sunset").stringAt(i)?.toDateTimeOrNull(),
                    precipitationSum = d.optJSONArray("precipitation_sum").doubleAt(i),
                    precipitationProbability = d.optJSONArray("precipitation_probability_max").doubleAt(i)?.toInt(),
                    windSpeedMax = d.optJSONArray("wind_speed_10m_max").doubleAt(i),
                    uvIndexMax = d.optJSONArray("uv_index_max").doubleAt(i),
                    daylightSeconds = d.optJSONArray("daylight_duration").doubleAt(i),
                )
            }
        } ?: emptyList()

        val hourly = root.optJSONObject("hourly")?.let { h ->
            val times = h.optJSONArray("time") ?: JSONArray()
            (0 until times.length()).mapNotNull { i ->
                val t = times.optString(i).toDateTimeOrNull() ?: return@mapNotNull null
                val temp = h.optJSONArray("temperature_2m").doubleAt(i) ?: return@mapNotNull null
                HourlyWeather(
                    time = t,
                    temperature = temp,
                    weatherCode = h.optJSONArray("weather_code").doubleAt(i)?.toInt() ?: -1,
                    precipitationProbability = h.optJSONArray("precipitation_probability").doubleAt(i)?.toInt(),
                    isDay = (h.optJSONArray("is_day").doubleAt(i)?.toInt() ?: 1) == 1,
                )
            }
        } ?: emptyList()

        return Forecast(
            latitude = root.optDouble("latitude"),
            longitude = root.optDouble("longitude"),
            elevation = root.optDoubleOrNull("elevation"),
            timezone = zone,
            current = current,
            daily = daily,
            hourly = hourly,
        )
    }

    private fun JSONObject.reqDouble(name: String): Double =
        optDoubleOrNull(name) ?: throw WeatherParseException("missing '$name'")

    private fun JSONObject.optDoubleOrNull(name: String): Double? =
        if (!has(name) || isNull(name)) null else optDouble(name).takeUnless { it.isNaN() }

    private fun JSONArray?.doubleAt(i: Int): Double? =
        if (this == null || i >= length() || isNull(i)) null else optDouble(i).takeUnless { it.isNaN() }

    private fun JSONArray?.stringAt(i: Int): String? =
        if (this == null || i >= length() || isNull(i)) null else optString(i)

    private fun String?.toDateTimeOrNull(): LocalDateTime? =
        if (this.isNullOrBlank()) null else runCatching { LocalDateTime.parse(this) }.getOrNull()
}

data class GeoResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String?,
    val admin1: String?,
) {
    val label: String get() = listOfNotNull(name, admin1?.takeIf { it != name }, country).joinToString(", ")
}

object GeocodingParser {
    fun parse(json: String): List<GeoResult> {
        val root = JSONObject(json)
        val results = root.optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val o = results.optJSONObject(i) ?: return@mapNotNull null
            if (!o.has("latitude") || !o.has("longitude")) return@mapNotNull null
            GeoResult(
                name = o.optString("name"),
                latitude = o.optDouble("latitude"),
                longitude = o.optDouble("longitude"),
                country = o.optString("country").takeIf { it.isNotBlank() },
                admin1 = o.optString("admin1").takeIf { it.isNotBlank() },
            )
        }
    }
}
