// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.data

import androidx.annotation.StringRes
import io.github.hebecked.weatherclock.R
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/** Simple mean-synodic-month moon phase model (accuracy: a few hours, plenty for an icon). */
object MoonPhase {
    const val SYNODIC_MONTH_DAYS = 29.530588853
    /** Reference new moon: 2000-01-06 18:14 UTC. */
    private const val REFERENCE_NEW_MOON_MS = 947_182_440_000L

    data class Info(
        /** 0 = new moon, 0.5 = full moon, in [0, 1). */
        val phase: Double,
        val ageDays: Double,
        /** Illuminated fraction 0..1. */
        val illumination: Double,
        /** Index 0..7 for the 8 phase icons. */
        val index: Int,
    ) {
        @get:StringRes
        val nameRes: Int
            get() = when (index) {
                0 -> R.string.moon_new
                1 -> R.string.moon_waxing_crescent
                2 -> R.string.moon_first_quarter
                3 -> R.string.moon_waxing_gibbous
                4 -> R.string.moon_full
                5 -> R.string.moon_waning_gibbous
                6 -> R.string.moon_last_quarter
                else -> R.string.moon_waning_crescent
            }
    }

    fun at(instant: Instant): Info {
        val days = (instant.toEpochMilli() - REFERENCE_NEW_MOON_MS) / 86_400_000.0
        val cycles = days / SYNODIC_MONTH_DAYS
        val phase = cycles - floor(cycles)
        val age = phase * SYNODIC_MONTH_DAYS
        val illumination = (1 - cos(2 * PI * phase)) / 2
        val index = (phase * 8).roundToInt() % 8
        return Info(phase, age, illumination, index)
    }

    /** Next instant (after [from]) at which the phase equals [targetPhase] (0 = new, 0.5 = full). */
    fun next(from: Instant, targetPhase: Double): Instant {
        val current = at(from).phase
        var delta = targetPhase - current
        if (delta <= 0) delta += 1.0
        return from.plusMillis((delta * SYNODIC_MONTH_DAYS * 86_400_000.0).toLong())
    }
}
