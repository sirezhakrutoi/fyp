package com.sirezhakrutoi.fyp.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ResinCalculatorTest {

    @Test
    fun `regenerates 1 resin every 8 minutes up to 200 cap`() {
        val t0 = 1_700_000_000_000L
        val after80Min = t0 + 80L * 60_000L // +10 resin
        val snap = ResinCalculator.compute(savedAmount = 100, savedAtMs = t0, nowMs = after80Min)
        assertEquals(110, snap.current)
        assertEquals(50L * 8L, snap.minutesTo160)
        assertEquals(90L * 8L, snap.minutesTo200)

        // Far future clamps cleanly at 200
        val capped = ResinCalculator.compute(savedAmount = 100, savedAtMs = t0, nowMs = t0 + 1000L * 60_000L)
        assertEquals(200, capped.current)
        assertEquals(0L, capped.minutesTo160)
        assertEquals(0L, capped.minutesTo200)
    }

    @Test
    fun `applies -20 -40 +60 deltas safely within 0 to 200`() {
        val now = 1_700_000_000_000L
        assertEquals(140, ResinCalculator.applyDelta(180, now, -40, now).first)
        assertEquals(0, ResinCalculator.applyDelta(10, now, -20, now).first)
        assertEquals(200, ResinCalculator.applyDelta(170, now, +60, now).first)
    }
}
