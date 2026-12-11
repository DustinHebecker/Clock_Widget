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
        assertEquals(ActionType.WEATHER_DETAILS, s.action(ClickArea.BOTTOM_LEFT).type)
        assertEquals(ActionType.SETTINGS, s.action(ClickArea.BOTTOM_RIGHT).type)
        assertEquals(ActionType.WEATHER_DETAILS, s.action(ClickArea.WEATHER).type)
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
            actions = WidgetSettings.DEFAULT_ACTIONS + (ClickArea.MINUTES to ClickAction(ActionType.APP, app)),
        )
        store.save(s)
        val loaded = store.load()
        assertEquals(s, loaded)
        assertEquals(app, loaded.action(ClickArea.MINUTES).component)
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
