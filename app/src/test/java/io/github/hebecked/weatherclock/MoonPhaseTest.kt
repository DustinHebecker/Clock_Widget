// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import io.github.hebecked.weatherclock.data.MoonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class MoonPhaseTest {
    private fun circularDistance(a: Double, b: Double) = minOf(Math.abs(a - b), 1 - Math.abs(a - b))

    @Test
    fun knownNewAndFullMoons() {
        // New moon (total solar eclipse) 2024-04-08 18:21 UTC; full moon 2024-04-23 23:49 UTC
        val newMoon = MoonPhase.at(Instant.parse("2024-04-08T18:21:00Z"))
        val fullMoon = MoonPhase.at(Instant.parse("2024-04-23T23:49:00Z"))
        assertTrue("new: ${newMoon.phase}", circularDistance(newMoon.phase, 0.0) < 0.03)
        assertTrue("full: ${fullMoon.phase}", circularDistance(fullMoon.phase, 0.5) < 0.03)
        assertEquals(0, newMoon.index)
        assertEquals(4, fullMoon.index)
        assertTrue(fullMoon.illumination > 0.98)
        assertTrue(newMoon.illumination < 0.02)
    }

    @Test
    fun nextFullMoonIsWithinOneCycle() {
        val from = Instant.parse("2026-12-11T00:00:00Z")
        val next = MoonPhase.next(from, 0.5)
        assertTrue(next.isAfter(from))
        assertTrue(Duration.between(from, next).toDays() <= 30)
        assertTrue(circularDistance(MoonPhase.at(next).phase, 0.5) < 0.001)
    }
}
