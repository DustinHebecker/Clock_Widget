// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.hebecked.weatherclock.R

/** Mapping of WMO weather interpretation codes (as delivered by Open-Meteo) to icons and texts. */
object WeatherCodes {

    enum class Kind { CLEAR, MOSTLY_CLEAR, PARTLY_CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, HEAVY_RAIN, FREEZING_RAIN, SNOW, SLEET, SHOWERS, SNOW_SHOWERS, THUNDER, UNKNOWN }

    fun kind(code: Int): Kind = when (code) {
        0 -> Kind.CLEAR
        1 -> Kind.MOSTLY_CLEAR
        2 -> Kind.PARTLY_CLOUDY
        3 -> Kind.OVERCAST
        45, 48 -> Kind.FOG
        51, 53, 55 -> Kind.DRIZZLE
        56, 57, 66, 67 -> Kind.FREEZING_RAIN
        61, 63 -> Kind.RAIN
        65 -> Kind.HEAVY_RAIN
        71, 73, 75, 77 -> Kind.SNOW
        80, 81, 82 -> Kind.SHOWERS
        85, 86 -> Kind.SNOW_SHOWERS
        95, 96, 99 -> Kind.THUNDER
        else -> Kind.UNKNOWN
    }

    @DrawableRes
    fun icon(code: Int, isDay: Boolean = true): Int = when (kind(code)) {
        Kind.CLEAR -> if (isDay) R.drawable.wx_clear_day else R.drawable.wx_clear_night
        Kind.MOSTLY_CLEAR, Kind.PARTLY_CLOUDY -> if (isDay) R.drawable.wx_partly_cloudy_day else R.drawable.wx_partly_cloudy_night
        Kind.OVERCAST -> R.drawable.wx_cloudy
        Kind.FOG -> R.drawable.wx_fog
        Kind.DRIZZLE -> R.drawable.wx_drizzle
        Kind.RAIN -> R.drawable.wx_rain
        Kind.HEAVY_RAIN -> R.drawable.wx_heavy_rain
        Kind.FREEZING_RAIN, Kind.SLEET -> R.drawable.wx_sleet
        Kind.SNOW -> R.drawable.wx_snow
        Kind.SHOWERS -> if (isDay) R.drawable.wx_showers_day else R.drawable.wx_showers_night
        Kind.SNOW_SHOWERS -> R.drawable.wx_snow
        Kind.THUNDER -> R.drawable.wx_thunder
        Kind.UNKNOWN -> R.drawable.wx_unknown
    }

    /** Wide (3:2) scene for the widget's main weather picture. */
    @DrawableRes
    fun wideIcon(code: Int, isDay: Boolean = true): Int = when (kind(code)) {
        Kind.CLEAR -> if (isDay) R.drawable.wxw_clear_day else R.drawable.wxw_clear_night
        Kind.MOSTLY_CLEAR, Kind.PARTLY_CLOUDY -> if (isDay) R.drawable.wxw_partly_cloudy_day else R.drawable.wxw_partly_cloudy_night
        Kind.OVERCAST -> R.drawable.wxw_cloudy
        Kind.FOG -> R.drawable.wxw_fog
        Kind.DRIZZLE -> R.drawable.wxw_drizzle
        Kind.RAIN -> R.drawable.wxw_rain
        Kind.HEAVY_RAIN -> R.drawable.wxw_heavy_rain
        Kind.FREEZING_RAIN, Kind.SLEET -> R.drawable.wxw_sleet
        Kind.SNOW -> R.drawable.wxw_snow
        Kind.SHOWERS -> if (isDay) R.drawable.wxw_showers_day else R.drawable.wxw_showers_night
        Kind.SNOW_SHOWERS -> R.drawable.wxw_snow
        Kind.THUNDER -> R.drawable.wxw_thunder
        Kind.UNKNOWN -> R.drawable.wxw_unknown
    }

    @StringRes
    fun description(code: Int): Int = when (code) {
        0 -> R.string.wmo_0
        1 -> R.string.wmo_1
        2 -> R.string.wmo_2
        3 -> R.string.wmo_3
        45 -> R.string.wmo_45
        48 -> R.string.wmo_48
        51 -> R.string.wmo_51
        53 -> R.string.wmo_53
        55 -> R.string.wmo_55
        56, 57 -> R.string.wmo_56
        61 -> R.string.wmo_61
        63 -> R.string.wmo_63
        65 -> R.string.wmo_65
        66, 67 -> R.string.wmo_66
        71 -> R.string.wmo_71
        73 -> R.string.wmo_73
        75 -> R.string.wmo_75
        77 -> R.string.wmo_77
        80 -> R.string.wmo_80
        81 -> R.string.wmo_81
        82 -> R.string.wmo_82
        85, 86 -> R.string.wmo_85
        95 -> R.string.wmo_95
        96, 99 -> R.string.wmo_96
        else -> R.string.wmo_unknown
    }
}
