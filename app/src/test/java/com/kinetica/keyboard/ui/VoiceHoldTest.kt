package com.kinetica.keyboard.ui

import org.junit.Assert.*
import org.junit.Test

class VoiceHoldTest {
    @Test fun onlyTheOriginalFingerPausesAndOtherTouchesStayConsumed() {
        val hold = VoiceHold()
        var pauses = 0
        hold.begin(5) { pauses++ }
        hold.lift(2)
        assertEquals(0, pauses)
        hold.lift(5)
        assertEquals(1, pauses)
        assertTrue(hold.active)
        hold.cancel()
        assertFalse(hold.active)
        assertEquals(1, pauses)
    }

    @Test fun aCancelledGestureCannotPauseTheNextSession() {
        val hold = VoiceHold()
        val paused = mutableListOf<String>()
        hold.begin(1) { paused.add("first") }
        hold.cancel()
        hold.cancel()
        hold.begin(2) { paused.add("second") }
        hold.lift(1)
        assertEquals(listOf("first"), paused)
        hold.cancel()
        assertEquals(listOf("first", "second"), paused)
    }
}
