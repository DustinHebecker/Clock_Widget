// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.ui

import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.WindUnit
import kotlin.math.roundToInt

object Format {
    fun temp(t: Double?, unit: TempUnit? = null): String =
        if (t == null) "–" else "${t.roundToInt()}°" + when (unit) { TempUnit.CELSIUS -> "C"; TempUnit.FAHRENHEIT -> "F"; null -> "" }

    fun windUnitRes(u: WindUnit): Int = when (u) {
        WindUnit.KMH -> R.string.unit_kmh
        WindUnit.MS -> R.string.unit_ms
        WindUnit.MPH -> R.string.unit_mph
        WindUnit.KN -> R.string.unit_kn
    }

    /** 16-point compass direction for a bearing in degrees (direction the wind comes from). */
    fun compass(deg: Int?): String {
        if (deg == null) return ""
        val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        return dirs[(((deg % 360) + 360) % 360 / 22.5 + 0.5).toInt() % 16]
    }

    fun bytes(b: Long): String {
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = b.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return if (i <= 1) "%.0f %s".format(v, units[i]) else "%.1f %s".format(v, units[i])
    }
}
