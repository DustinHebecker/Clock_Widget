// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import io.github.hebecked.weatherclock.data.WeatherCodes
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.widget.WidgetUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class SnapshotLogicTest {

    private val snap = TestData.berlinSnapshot()
    private val today = snap.forecast.daily.first()

    @Test
    fun sunTurnsIntoMoonAfterSunset() {
        val noon = TestData.at(snap, today.date.atTime(12, 0))
        val afterSunset = TestData.at(snap, today.sunset!!.plusMinutes(1))
        val beforeSunrise = TestData.at(snap, today.sunrise!!.minusMinutes(1))
        assertTrue(snap.isDaylight(noon))
        assertFalse(snap.isDaylight(afterSunset))
        assertFalse(snap.isDaylight(beforeSunrise))
        assertEquals(R.drawable.wx_clear_day, WeatherCodes.icon(0, snap.isDaylight(noon)))
        assertEquals(R.drawable.wx_clear_night, WeatherCodes.icon(0, snap.isDaylight(afterSunset)))
        assertEquals(R.drawable.wx_partly_cloudy_night, WeatherCodes.icon(2, false))
        assertEquals(R.drawable.wx_showers_night, WeatherCodes.icon(80, false))
        // the widget's wide scene follows the same day/night rule
        assertEquals(R.drawable.wxw_clear_day, WeatherCodes.wideIcon(0, snap.isDaylight(noon)))
        assertEquals(R.drawable.wxw_clear_night, WeatherCodes.wideIcon(0, snap.isDaylight(afterSunset)))
        assertEquals(R.drawable.wxw_partly_cloudy_night, WeatherCodes.wideIcon(2, false))
    }

    @Test
    fun nextSunEventIsTodaysSunsetAtNoon() {
        val noon = TestData.at(snap, today.date.atTime(12, 0))
        assertEquals(TestData.at(snap, today.sunset!!), snap.nextSunEvent(noon))
    }

    @Test
    fun staleCacheUsesHourlyForecast() {
        val fresh = snap.conditionsAt(java.time.Instant.ofEpochMilli(snap.fetchedAtMillis))
        assertEquals(snap.forecast.current.temperature, fresh.first, 1e-9)
        // 5 hours later the matching hourly value is used instead of the old "current" block
        val later = java.time.Instant.ofEpochMilli(snap.fetchedAtMillis).plusSeconds(5 * 3600)
        val local = snap.localNow(later)
        val expected = snap.forecast.hourly.last { !it.time.isAfter(local) }
        assertEquals(expected.temperature, snap.conditionsAt(later).first, 1e-9)
    }

    @Test
    fun upcomingDaysDropPastDays() {
        val inTwoDays = today.date.plusDays(2)
        assertEquals(inTwoDays, snap.upcomingDays(inTwoDays).first().date)
        assertEquals(snap.forecast.daily.size - 2, snap.upcomingDays(inTwoDays).size)
    }

    @Test
    fun redrawIsPlannedAtSunEventOrMidnight() {
        val zone = ZoneId.of("Europe/Berlin")
        val noon = TestData.at(snap, today.date.atTime(12, 0))
        val r1 = WidgetUpdater.nextRedraw(snap, noon, zone)
        assertEquals(TestData.at(snap, today.sunset!!).plusSeconds(30), r1)
        val lateEvening = TestData.at(snap, today.date.atTime(23, 0))
        val r2 = WidgetUpdater.nextRedraw(snap, lateEvening, zone)
        assertEquals(today.date.plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(5), r2)
        val noData = WidgetUpdater.nextRedraw(null, noon, zone)
        assertEquals(LocalDate.ofInstant(noon, zone).plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(5), noData)
    }

    @Test
    fun everyWmoCodeHasIconAndText() {
        val codes = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
        codes.forEach { c ->
            assertNotEquals("code $c", WeatherCodes.Kind.UNKNOWN, WeatherCodes.kind(c))
            assertNotEquals("code $c", R.string.wmo_unknown, WeatherCodes.description(c))
            assertNotNull(WeatherCodes.icon(c, true))
            for (day in listOf(true, false)) {
                // square and wide artwork must describe the same weather
                val square = ctxName(WeatherCodes.icon(c, day)).removePrefix("wx_")
                val wide = ctxName(WeatherCodes.wideIcon(c, day)).removePrefix("wxw_")
                assertEquals("code $c day $day", square, wide)
            }
        }
        assertEquals(R.drawable.wx_unknown, WeatherCodes.icon(42, true))
        assertEquals(R.drawable.wxw_unknown, WeatherCodes.wideIcon(42, true))
    }

    private fun ctxName(id: Int): String =
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources.getResourceEntryName(id)
}
