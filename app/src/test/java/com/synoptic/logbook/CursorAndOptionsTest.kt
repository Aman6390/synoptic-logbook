package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CursorAndOptionsTest {

    private val mainOnly = setOf(FKey.MAX, FKey.MAX_SET, FKey.MIN, FKey.MIN_SET, FKey.EVAP, FKey.WATER)
    private val mainVisible = FOCUS_CHAIN
    private val intermediateVisible = FOCUS_CHAIN.filter { it !in mainOnly }

    @Test
    fun testDefaultSequentialResolutionAndEnd() {
        assertEquals(FKey.WET, resolveNextFocusTarget(FKey.DRY, mainVisible, emptyMap()))
        assertNull(resolveNextFocusTarget(FKey.WATER, mainVisible, emptyMap()))
        assertNull(resolveNextFocusTarget(FKey.GROUND, intermediateVisible, emptyMap()))
    }

    @Test
    fun testCustomNextBoxJumpOverride() {
        val overrides = mapOf(
            FKey.WET to FKey.WIND_SPEED.name,
            FKey.RAIN to CURSOR_TARGET_DONE
        )
        // Wet bulb jumps straight to Wind kt
        assertEquals(FKey.WIND_SPEED, resolveNextFocusTarget(FKey.WET, mainVisible, overrides))
        // Rain stops cursor (Done / close keyboard)
        assertNull(resolveNextFocusTarget(FKey.RAIN, mainVisible, overrides))
    }

    @Test
    fun testHiddenTargetFallsBackSafelyAtIntermediateHour() {
        val overrides = mapOf(FKey.PAST_SLP to FKey.MAX.name)
        // Main synoptic hour (0300/1200): MAX is visible -> jumps to MAX
        assertEquals(FKey.MAX, resolveNextFocusTarget(FKey.PAST_SLP, mainVisible, overrides))
        // Intermediate hour (0600): MAX is hidden -> falls back to next visible field (RAIN)
        assertEquals(FKey.RAIN, resolveNextFocusTarget(FKey.PAST_SLP, intermediateVisible, overrides))
    }

    @Test
    fun testEditableOptionAddRenameMoveRemove() {
        val added = addOptionItem(GROUND_OPTIONS, "  Frozen/frost  ")
        assertEquals("Frozen/frost", added.last())
        // Duplicate (case-insensitive) and blank should be ignored
        assertEquals(added, addOptionItem(added, "frozen/frost"))
        assertEquals(added, addOptionItem(added, "   "))

        // Move "Frozen/frost" up two slots
        val movedUp = moveOptionItem(added, added.lastIndex, -1)
        assertEquals("Frozen/frost", movedUp[movedUp.size - 2])

        // Rename item cleanly
        val renamed = renameOptionItem(movedUp, 0, "Wet / Puddles")
        assertEquals("Wet / Puddles", renamed[0])

        // Remove item cleanly
        val removed = removeOptionItem(renamed, 0)
        assertEquals(added.size - 1, removed.size)
    }

    @Test
    fun testOktaMatrixSplitsThreeByThreeAndSlash() {
        val (rows, hasSlash) = splitOktaMatrixOptions(OKTA_OPTIONS)
        assertEquals(true, hasSlash)
        assertEquals(listOf(listOf("0", "1", "2"), listOf("3", "4", "5"), listOf("6", "7", "8")), rows)
        assertEquals("Clear", oktaSkyMeaning("0"))
        assertEquals("Overcast", oktaSkyMeaning("8"))

        // Custom okta list without '/'
        val (customRows, noSlash) = splitOktaMatrixOptions(listOf("0", "2", "4", "TR"))
        assertEquals(false, noSlash)
        assertEquals(listOf(listOf("0", "2", "4"), listOf("TR")), customRows)
        assertEquals("", oktaSkyMeaning("TR"))
    }
}
