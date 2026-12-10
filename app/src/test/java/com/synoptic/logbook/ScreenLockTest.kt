package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenLockTest {

    @Test
    fun testUnlockHoldDurationIsTwoSeconds() {
        assertEquals(2000L, UNLOCK_HOLD_DURATION_MS)
    }

    @Test
    fun testUnlockHoldFractionClamping() {
        assertEquals(0f, unlockHoldFraction(-100L), 0.0001f)
        assertEquals(0f, unlockHoldFraction(0L), 0.0001f)
        assertEquals(0.25f, unlockHoldFraction(500L), 0.0001f)
        assertEquals(0.5f, unlockHoldFraction(1000L), 0.0001f)
        assertEquals(0.9995f, unlockHoldFraction(1999L), 0.0001f)
        assertEquals(1f, unlockHoldFraction(2000L), 0.0001f)
        assertEquals(1f, unlockHoldFraction(2500L), 0.0001f)
    }

    @Test
    fun testUnlockRemainingSecondsCountdown() {
        // Start of hold -> shows 2s remaining
        assertEquals(2, unlockRemainingSeconds(0f))
        // At 500ms held (1500ms left) -> still rounds up to 2s
        assertEquals(2, unlockRemainingSeconds(0.25f))
        // At 1000ms held (1000ms left) -> drops to 1s
        assertEquals(1, unlockRemainingSeconds(0.5f))
        // At 1500ms held (500ms left) -> stays 1s until completion
        assertEquals(1, unlockRemainingSeconds(0.75f))
        // At completion -> clamped at minimum 1s before unlock callback clears label
        assertEquals(1, unlockRemainingSeconds(1f))
    }
}
