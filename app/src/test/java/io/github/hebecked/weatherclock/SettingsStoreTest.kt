// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import io.github.hebecked.weatherclock.data.ActionType
import io.github.hebecked.weatherclock.data.BackgroundStyle
import io.github.hebecked.weatherclock.data.ClickAction
import io.github.hebecked.weatherclock.data.ClickArea
import io.github.hebecked.weatherclock.data.LocationMode
import io.github.hebecked.weatherclock.data.SettingsStore
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.ThemePreset
import io.github.hebecked.weatherclock.data.WidgetSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {
    private val store = SettingsStore(ApplicationProvider.getApplicationContext())

    @Test
    fun defaultsMatchTheClassicLook() {
        val s = store.load()
        assertEquals(WidgetSettings(), s)
        assertTrue(s.use24h)
        assertEquals(ThemePreset.CLASSIC, s.preset)
        assertEquals(ActionType.ALARMS, s.action(ClickArea.HOURS).type)
        assertEquals(ActionType.SYSTEM_INFO, s.action(ClickArea.BOTTOM_LEFT).type)
        assertEquals(ActionType.SETTINGS, s.action(ClickArea.BOTTOM_RIGHT).type)
        assertEquals(ActionType.WEATHER_DETAILS, s.action(ClickArea.WEATHER).type)
        for (day in ClickArea.FORECAST_DAYS) assertEquals(ActionType.WEATHER_DETAILS, s.action(day).type)
        assertTrue(s.alarmClockAppsOnly)
    }

    @Test
    fun choicesOfOldAreasCarryOver() {
        // 1.2 and earlier: separate date/location areas and one forecast row
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences(SettingsStore.PREFS, android.content.Context.MODE_PRIVATE).edit()
            .putString("action_date", "APP|com.example.cal/.Main")
            .putString("action_location", "REFRESH_WEATHER")
            .putString("action_forecast", "SYSTEM_INFO")
            .commit()
        val s = store.load()
        assertEquals(ComponentName("com.example.cal", "com.example.cal.Main"), s.action(ClickArea.HEADER).component)
        for (day in ClickArea.FORECAST_DAYS) assertEquals(ActionType.SYSTEM_INFO, s.action(day).type)
        // once saved, the new keys win
        store.save(s.copy(actions = s.actions + (ClickArea.DAY_2 to ClickAction(ActionType.SETTINGS))))
        assertEquals(ActionType.SETTINGS, store.load().action(ClickArea.DAY_2).type)
        assertEquals(ActionType.SYSTEM_INFO, store.load().action(ClickArea.DAY_3).type)
    }

    @Test
    fun changedLocationWinsOverUntouchedDate() {
        // 1.2 stored every area: date untouched (Calendar), location linked to an app
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences(SettingsStore.PREFS, android.content.Context.MODE_PRIVATE).edit()
            .putString("action_date", "CALENDAR")
            .putString("action_location", "APP|com.example.maps/.Main")
            .commit()
        assertEquals(ComponentName("com.example.maps", "com.example.maps.Main"), store.load().action(ClickArea.HEADER).component)
        // both untouched: the header keeps the old date action
        ctx.getSharedPreferences(SettingsStore.PREFS, android.content.Context.MODE_PRIVATE).edit()
            .clear().putString("action_date", "CALENDAR").putString("action_location", "REFRESH_WEATHER").commit()
        assertEquals(ActionType.CALENDAR, store.load().action(ClickArea.HEADER).type)
    }

    @Test
    fun roundTrip() {
        val app = ComponentName("com.example.music", "com.example.music.MainActivity")
        val s = WidgetSettings(
            preset = ThemePreset.CUSTOM, cardColor = 0xFF123456.toInt(), backgroundStyle = BackgroundStyle.PANEL,
            backgroundOpacity = 33, cardOpacity = 66, fontScale = 1.3f, use24h = false, showWeekNumber = true,
            showBattery = true, forecastDays = 5, tempUnit = TempUnit.FAHRENHEIT, locationMode = LocationMode.MANUAL,
            dateStyle = io.github.hebecked.weatherclock.data.DateStyle.ISO,
            timeZoneMode = io.github.hebecked.weatherclock.data.TimeZoneMode.CUSTOM, customZone = "Asia/Tokyo",
            manualName = "Hamburg", manualLat = 53.55, manualLon = 9.99, updateIntervalMin = 120,
            actions = WidgetSettings.DEFAULT_ACTIONS + (ClickArea.MINUTES to ClickAction(ActionType.APP, app)) +
                (ClickArea.DAY_4 to ClickAction(ActionType.REFRESH_WEATHER)),
            alarmClockAppsOnly = false,
        )
        store.save(s)
        val loaded = store.load()
        assertEquals(s, loaded)
        assertEquals(app, loaded.action(ClickArea.MINUTES).component)
        assertEquals(ActionType.REFRESH_WEATHER, loaded.action(ClickArea.DAY_4).type)
    }

    @Test
    fun clickActionDecodingIsRobust() {
        val fallback = ClickAction(ActionType.SETTINGS)
        assertEquals(fallback, ClickAction.decode(null, fallback))
        assertEquals(fallback, ClickAction.decode("BOGUS", fallback))
        assertEquals(fallback, ClickAction.decode("APP|", fallback))
        assertEquals(ClickAction(ActionType.NONE), ClickAction.decode("NONE", fallback))
        val cn = ComponentName("a.b", "a.b.C")
        assertEquals(ClickAction(ActionType.APP, cn), ClickAction.decode(ClickAction(ActionType.APP, cn).encode(), fallback))
    }
}
