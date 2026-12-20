// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import io.github.hebecked.weatherclock.data.GeocodingParser
import io.github.hebecked.weatherclock.data.OpenMeteoClient
import io.github.hebecked.weatherclock.data.OpenMeteoParser
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.WeatherParseException
import io.github.hebecked.weatherclock.data.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class OpenMeteoParserTest {

    @Test
    fun parsesRecordedResponse() {
        val f = OpenMeteoParser.parse(TestData.berlinJson)
        assertEquals(ZoneId.of("Europe/Berlin"), f.timezone)
        assertEquals(52.51, f.latitude, 0.05)
        assertEquals(7, f.daily.size)
        assertEquals(25, f.hourly.size)
        assertTrue(f.current.weatherCode >= 0)
        assertNotNull(f.current.time)
        f.daily.forEach {
            assertTrue("max >= min", it.tempMax >= it.tempMin)
            assertNotNull(it.sunrise)
            assertNotNull(it.sunset)
            assertTrue(it.sunrise!!.isBefore(it.sunset))
        }
        // consecutive days
        f.daily.zipWithNext().forEach { (a, b) -> assertEquals(a.date.plusDays(1), b.date) }
        f.hourly.zipWithNext().forEach { (a, b) -> assertEquals(Duration.ofHours(1), Duration.between(a.time, b.time)) }
    }

    @Test
    fun toleratesMissingOptionalFieldsAndNulls() {
        val json = """
            {"latitude":1.0,"longitude":2.0,"timezone":"UTC",
             "current":{"time":"2026-01-01T12:00","temperature_2m":-3.4,"weather_code":71,"is_day":0,"wind_speed_10m":null},
             "daily":{"time":["2026-01-01","2026-01-02"],"temperature_2m_max":[1.0,null],"temperature_2m_min":[-5.0,-4.0],"weather_code":[71,3]}}
        """.trimIndent()
        val f = OpenMeteoParser.parse(json)
        assertEquals(-3.4, f.current.temperature, 1e-9)
        assertFalse(f.current.isDay)
        assertEquals(null, f.current.windSpeed)
        assertEquals("day with null max is skipped", 1, f.daily.size)
        assertTrue(f.hourly.isEmpty())
    }

    @Test(expected = WeatherParseException::class)
    fun apiErrorIsReported() {
        OpenMeteoParser.parse("""{"error":true,"reason":"Latitude must be in range of -90 to 90°."}""")
    }

    @Test(expected = WeatherParseException::class)
    fun garbageIsReported() {
        OpenMeteoParser.parse("<html>502</html>")
    }

    @Test
    fun parsesGeocoding() {
        val results = GeocodingParser.parse(TestData.resource("geocoding_muenchen.json"))
        assertTrue(results.isNotEmpty())
        val first = results.first()
        assertEquals("München", first.name)
        assertEquals(48.14, first.latitude, 0.05)
        assertTrue(first.label.contains("Bayern"))
        assertTrue(GeocodingParser.parse("""{"generationtime_ms":0.1}""").isEmpty())
    }

    @Test
    fun buildsForecastUrlWithUnitsAndRoundedCoordinates() {
        val url = OpenMeteoClient().forecastUrl(48.137432, 11.575490, TempUnit.FAHRENHEIT, WindUnit.MS)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertTrue(url, url.contains("latitude=48.14&longitude=11.58"))
        assertTrue(url.contains("temperature_unit=fahrenheit"))
        assertTrue(url.contains("wind_speed_unit=ms"))
        assertTrue(url.contains("timezone=auto"))
        val geo = OpenMeteoClient().geocodingUrl(" Frankfurt am Main ", "de")
        assertTrue(geo, geo.contains("name=Frankfurt+am+Main"))
    }
}
