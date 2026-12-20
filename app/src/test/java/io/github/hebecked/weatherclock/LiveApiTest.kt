// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import io.github.hebecked.weatherclock.data.OpenMeteoClient
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.ConscryptMode
import java.time.LocalDate

/** Real network calls; only run with -PliveApi (needs access to *.open-meteo.com). */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF) // use the JVM TLS stack (Robolectric's Conscrypt trips over the sandbox proxy)
class LiveApiTest {
    @Before
    fun onlyWhenEnabled() = assumeTrue(System.getProperty("liveApi") == "true")

    @Test
    fun forecastForMunichInFahrenheit() {
        val (raw, f) = try {
            OpenMeteoClient().fetchForecast(48.137, 11.575, TempUnit.FAHRENHEIT, WindUnit.MS)
        } catch (e: java.io.IOException) {
            // Shared CI/sandbox IPs can exhaust Open-Meteo's free per-IP quota; that is not an app failure.
            assumeTrue("rate limited: ${e.message}", e.message?.startsWith("HTTP 429") != true)
            throw e
        }
        assertTrue(raw.contains("\"temperature_2m\":\"°F\""))
        assertEquals("Europe/Berlin", f.timezone.id)
        assertEquals(7, f.daily.size)
        assertTrue(f.current.temperature in -60.0..130.0)
        val today = LocalDate.now(f.timezone)
        assertTrue("first day ${f.daily.first().date} vs $today", !f.daily.first().date.isAfter(today))
    }

    @Test
    fun geocodingFindsCities() {
        val r = OpenMeteoClient().searchLocation("Hamburg", "de")
        assertTrue(r.any { it.country == "Deutschland" && it.latitude in 53.0..54.0 })
        assertTrue(OpenMeteoClient().searchLocation("xqzvwk-nonexistent").isEmpty())
    }
}
