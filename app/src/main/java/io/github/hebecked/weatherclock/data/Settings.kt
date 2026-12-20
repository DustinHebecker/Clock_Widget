// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Areas of the widget that react to taps. */
enum class ClickArea(val key: String, val dayOffset: Int = 0) {
    HOURS("hours"),
    MINUTES("minutes"),
    /** Location, weather condition and date together (the text rows above the clock). */
    HEADER("header"),
    WEATHER("weather"),
    /** Forecast tiles: [dayOffset] days from today (1 = tomorrow). */
    DAY_1("day_1", 1),
    DAY_2("day_2", 2),
    DAY_3("day_3", 3),
    DAY_4("day_4", 4),
    DAY_5("day_5", 5),
    DAY_6("day_6", 6),
    BOTTOM_LEFT("bottom_left"),
    BOTTOM_RIGHT("bottom_right"),
    ;

    val isForecastDay: Boolean get() = dayOffset > 0

    companion object {
        val FORECAST_DAYS: List<ClickArea> = entries.filter { it.isForecastDay }
        fun forecastDay(offset: Int): ClickArea? = FORECAST_DAYS.firstOrNull { it.dayOffset == offset }
    }
}

enum class ActionType {
    NONE, APP, ALARMS, CALENDAR, WEATHER_DETAILS, SYSTEM_INFO, SETTINGS, REFRESH_WEATHER
}

/** What happens when a [ClickArea] is tapped. [component] is only used for [ActionType.APP]. */
data class ClickAction(val type: ActionType, val component: ComponentName? = null) {
    fun encode(): String = when (type) {
        ActionType.APP -> "APP|" + (component?.flattenToString() ?: "")
        else -> type.name
    }

    companion object {
        fun decode(raw: String?, fallback: ClickAction): ClickAction {
            if (raw.isNullOrBlank()) return fallback
            val parts = raw.split('|', limit = 2)
            val type = runCatching { ActionType.valueOf(parts[0]) }.getOrNull() ?: return fallback
            if (type != ActionType.APP) return ClickAction(type)
            val cn = parts.getOrNull(1)?.let { ComponentName.unflattenFromString(it) } ?: return fallback
            return ClickAction(ActionType.APP, cn)
        }
    }
}

enum class TempUnit { CELSIUS, FAHRENHEIT }
enum class WindUnit { KMH, MS, MPH, KN }
enum class LocationMode { AUTO, MANUAL }

/** Color theme presets; [CUSTOM] uses the stored colors, [DYNAMIC] derives colors from the wallpaper. */
enum class ThemePreset { CLASSIC, GRAPHITE, DARK, LIGHT, GLASS, DYNAMIC, CUSTOM }

/** Date pattern on the widget. Localized skeletons are resolved with DateFormat.getBestDateTimePattern. */
enum class DateStyle(val skeleton: String, val localized: Boolean = true) {
    SHORT("EEEdMMM"),
    LONG("EEEEdMMMM"),
    WEEKDAY_NUMERIC("EEEddMM"),
    NUMERIC("ddMMyyyy"),
    ISO("yyyy-MM-dd", localized = false),
}

/** Which time zone the clock shows. */
enum class TimeZoneMode { SYSTEM, WEATHER_LOCATION, CUSTOM }

/** What is drawn behind the clock: the 3D platform, a rounded panel, or nothing. */
enum class BackgroundStyle { SHELF, PANEL, NONE }

data class WidgetSettings(
    val preset: ThemePreset = ThemePreset.CLASSIC,
    val cardColor: Int = 0xFFEDEDED.toInt(),
    val digitColor: Int = 0xFF1A1A1A.toInt(),
    val textColor: Int = 0xFFFFFFFF.toInt(),
    /** Color of the 3D platform (or of the panel, see [backgroundStyle]). */
    val backgroundColor: Int = PLATFORM_GREY,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.SHELF,
    /** 0..100 % opacity of the platform/panel behind the clock. */
    val backgroundOpacity: Int = 95,
    /** 0..100 % opacity of the flip cards. */
    val cardOpacity: Int = 100,
    /** Multiplier for all text sizes (0.6 .. 1.6). */
    val fontScale: Float = 1.0f,
    val use24h: Boolean = true,
    val showDate: Boolean = true,
    val dateStyle: DateStyle = DateStyle.SHORT,
    val timeZoneMode: TimeZoneMode = TimeZoneMode.SYSTEM,
    /** IANA zone id for [TimeZoneMode.CUSTOM], e.g. "America/New_York". */
    val customZone: String = "",
    val showCondition: Boolean = true,
    val showAlarm: Boolean = true,
    /** Only show alarms set by a clock app (other apps, e.g. reminders or routines, also set "alarm clocks"). */
    val alarmClockAppsOnly: Boolean = true,
    val showMoonPhase: Boolean = true,
    val showLocation: Boolean = true,
    val showWeekNumber: Boolean = false,
    val showBattery: Boolean = false,
    val showForecast: Boolean = true,
    val forecastDays: Int = 5,
    val showHighLow: Boolean = true,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val locationMode: LocationMode = LocationMode.AUTO,
    val manualName: String = "",
    val manualLat: Double = Double.NaN,
    val manualLon: Double = Double.NaN,
    /** Weather refresh interval in minutes (JobScheduler minimum is 15). */
    val updateIntervalMin: Int = 60,
    val actions: Map<ClickArea, ClickAction> = DEFAULT_ACTIONS,
) {
    fun action(area: ClickArea): ClickAction = actions[area] ?: DEFAULT_ACTIONS.getValue(area)

    val hasManualLocation: Boolean get() = !manualLat.isNaN() && !manualLon.isNaN()

    companion object {
        val DEFAULT_ACTIONS: Map<ClickArea, ClickAction> = mapOf(
            ClickArea.HOURS to ClickAction(ActionType.ALARMS),
            ClickArea.MINUTES to ClickAction(ActionType.CALENDAR),
            ClickArea.HEADER to ClickAction(ActionType.CALENDAR),
            ClickArea.WEATHER to ClickAction(ActionType.WEATHER_DETAILS),
            ClickArea.BOTTOM_LEFT to ClickAction(ActionType.SYSTEM_INFO),
            ClickArea.BOTTOM_RIGHT to ClickAction(ActionType.SETTINGS),
        ) + ClickArea.FORECAST_DAYS.associateWith { ClickAction(ActionType.WEATHER_DETAILS) }

        val INTERVALS = listOf(30, 60, 120, 180, 360)
    }
}

/** Default platform color: light grey, shaded to a 3D look by shelf_shade. */
const val PLATFORM_GREY: Int = 0xFF878B90.toInt()

data class PresetColors(
    val card: Int, val digit: Int, val text: Int, val background: Int,
    val bgOpacity: Int, val cardOpacity: Int, val style: BackgroundStyle,
)

/** Colors of a preset; returns null for presets that are resolved elsewhere (CUSTOM, DYNAMIC). */
fun ThemePreset.colors(): PresetColors? = when (this) {
    // Light flip cards with dark digits on a light grey 3D platform (like the original widget).
    ThemePreset.CLASSIC -> PresetColors(0xFFEDEDED.toInt(), 0xFF1A1A1A.toInt(), 0xFFFFFFFF.toInt(), PLATFORM_GREY, 95, 100, BackgroundStyle.SHELF)
    // Same cards on a dark graphite platform.
    ThemePreset.GRAPHITE -> PresetColors(0xFFEDEDED.toInt(), 0xFF1A1A1A.toInt(), 0xFFFFFFFF.toInt(), 0xFF3A4048.toInt(), 95, 100, BackgroundStyle.SHELF)
    ThemePreset.DARK -> PresetColors(0xFF1F1F1F.toInt(), 0xFFF2F2F2.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 60, 100, BackgroundStyle.SHELF)
    ThemePreset.LIGHT -> PresetColors(0xFFFFFFFF.toInt(), 0xFF202124.toInt(), 0xFF202124.toInt(), 0xFFF1F3F4.toInt(), 85, 100, BackgroundStyle.PANEL)
    ThemePreset.GLASS -> PresetColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 30, 40, BackgroundStyle.PANEL)
    ThemePreset.DYNAMIC, ThemePreset.CUSTOM -> null
}

/** SharedPreferences backed store. All widgets share one configuration. */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): WidgetSettings {
        val d = WidgetSettings()
        // Before 1.3 date and location were separate areas and the forecast row was one area:
        // their choices carry over to the merged header and to every forecast day.
        fun stored(key: String) = prefs.getString("action_$key", null)
        // 1.2 saved every area, so prefer whichever of date/location the user actually changed
        // (their old defaults were Calendar and Refresh weather)
        fun changed(key: String, oldDefault: ActionType) = stored(key)?.takeIf { it != oldDefault.name }
        val oldHeader = changed("date", ActionType.CALENDAR) ?: changed("location", ActionType.REFRESH_WEATHER)
            ?: stored("date")
        val actions = ClickArea.entries.associateWith { area ->
            val raw = stored(area.key) ?: when {
                area == ClickArea.HEADER -> oldHeader
                area.isForecastDay -> stored("forecast")
                else -> null
            }
            ClickAction.decode(raw, d.action(area))
        }
        return WidgetSettings(
            preset = enumOr(prefs.getString("preset", null), d.preset),
            cardColor = prefs.getInt("card_color", d.cardColor),
            digitColor = prefs.getInt("digit_color", d.digitColor),
            textColor = prefs.getInt("text_color", d.textColor),
            backgroundColor = prefs.getInt("bg_color", d.backgroundColor),
            backgroundStyle = enumOr(prefs.getString("bg_style", null), d.backgroundStyle),
            backgroundOpacity = prefs.getInt("bg_opacity", d.backgroundOpacity).coerceIn(0, 100),
            cardOpacity = prefs.getInt("card_opacity", d.cardOpacity).coerceIn(0, 100),
            fontScale = prefs.getFloat("font_scale", d.fontScale).coerceIn(0.6f, 1.6f),
            use24h = prefs.getBoolean("use_24h", d.use24h),
            showDate = prefs.getBoolean("show_date", d.showDate),
            dateStyle = enumOr(prefs.getString("date_style", null), d.dateStyle),
            timeZoneMode = enumOr(prefs.getString("tz_mode", null), d.timeZoneMode),
            customZone = prefs.getString("custom_zone", d.customZone) ?: "",
            showCondition = prefs.getBoolean("show_condition", d.showCondition),
            showAlarm = prefs.getBoolean("show_alarm", d.showAlarm),
            alarmClockAppsOnly = prefs.getBoolean("alarm_clock_apps_only", d.alarmClockAppsOnly),
            showMoonPhase = prefs.getBoolean("show_moon", d.showMoonPhase),
            showLocation = prefs.getBoolean("show_location", d.showLocation),
            showWeekNumber = prefs.getBoolean("show_week", d.showWeekNumber),
            showBattery = prefs.getBoolean("show_battery", d.showBattery),
            showForecast = prefs.getBoolean("show_forecast", d.showForecast),
            forecastDays = prefs.getInt("forecast_days", d.forecastDays).coerceIn(2, 6),
            showHighLow = prefs.getBoolean("show_high_low", d.showHighLow),
            tempUnit = enumOr(prefs.getString("temp_unit", null), d.tempUnit),
            windUnit = enumOr(prefs.getString("wind_unit", null), d.windUnit),
            locationMode = enumOr(prefs.getString("location_mode", null), d.locationMode),
            manualName = prefs.getString("manual_name", d.manualName) ?: "",
            manualLat = prefs.getString("manual_lat", null)?.toDoubleOrNull() ?: Double.NaN,
            manualLon = prefs.getString("manual_lon", null)?.toDoubleOrNull() ?: Double.NaN,
            updateIntervalMin = prefs.getInt("update_interval", d.updateIntervalMin).coerceIn(15, 24 * 60),
            actions = actions,
        )
    }

    fun save(s: WidgetSettings) {
        prefs.edit {
            putString("preset", s.preset.name)
            putInt("card_color", s.cardColor)
            putInt("digit_color", s.digitColor)
            putInt("text_color", s.textColor)
            putInt("bg_color", s.backgroundColor)
            putString("bg_style", s.backgroundStyle.name)
            putInt("bg_opacity", s.backgroundOpacity)
            putInt("card_opacity", s.cardOpacity)
            putFloat("font_scale", s.fontScale)
            putBoolean("use_24h", s.use24h)
            putBoolean("show_date", s.showDate)
            putString("date_style", s.dateStyle.name)
            putString("tz_mode", s.timeZoneMode.name)
            putString("custom_zone", s.customZone)
            putBoolean("show_condition", s.showCondition)
            putBoolean("show_alarm", s.showAlarm)
            putBoolean("alarm_clock_apps_only", s.alarmClockAppsOnly)
            putBoolean("show_moon", s.showMoonPhase)
            putBoolean("show_location", s.showLocation)
            putBoolean("show_week", s.showWeekNumber)
            putBoolean("show_battery", s.showBattery)
            putBoolean("show_forecast", s.showForecast)
            putInt("forecast_days", s.forecastDays)
            putBoolean("show_high_low", s.showHighLow)
            putString("temp_unit", s.tempUnit.name)
            putString("wind_unit", s.windUnit.name)
            putString("location_mode", s.locationMode.name)
            putString("manual_name", s.manualName)
            putString("manual_lat", if (s.manualLat.isNaN()) null else s.manualLat.toString())
            putString("manual_lon", if (s.manualLon.isNaN()) null else s.manualLon.toString())
            putInt("update_interval", s.updateIntervalMin)
            ClickArea.entries.forEach { putString("action_${it.key}", s.action(it).encode()) }
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(raw: String?, fallback: E): E =
        raw?.let { r -> enumValues<E>().firstOrNull { it.name == r } } ?: fallback

    companion object {
        const val PREFS = "settings"
    }
}
