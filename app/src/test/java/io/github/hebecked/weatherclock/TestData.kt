// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import io.github.hebecked.weatherclock.data.OpenMeteoParser
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.WeatherSnapshot
import io.github.hebecked.weatherclock.data.WindUnit
import java.time.LocalDateTime

object TestData {
    fun resource(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResourceAsStream(name)) { "missing $name" }.bufferedReader().use { it.readText() }

    val berlinJson: String by lazy { resource("forecast_berlin.json") }

    /** Snapshot of the recorded Berlin forecast, "fetched" at its own current time. */
    fun berlinSnapshot(): WeatherSnapshot {
        val f = OpenMeteoParser.parse(berlinJson)
        val fetched = f.current.time!!.atZone(f.timezone).toInstant().toEpochMilli()
        return WeatherSnapshot(f, "Berlin", fetched, TempUnit.CELSIUS, WindUnit.KMH)
    }

    fun at(snapshot: WeatherSnapshot, local: LocalDateTime) = local.atZone(snapshot.forecast.timezone).toInstant()
}
