package com.kinetica.keyboard.ui

import org.junit.Assert.*
import org.junit.Test

class VoiceHoldTest {
    private val hold = VoiceHold(longPressMs = 500)
    private val pauses = mutableListOf<Boolean>()

    private fun press(pointer: Int, recording: Boolean = false) {
        hold.begin(pointer, VoiceHold.Press(recording) { pauses.add(it) })
    }

    @Test fun shortTapStartsHandsFreeAndSecondTapPauses() {
        press(0)
        hold.lift(0, 90)
        hold.cancel() // final pointer leaves the container
        press(0, recording = true)
        hold.lift(0, 110)
        assertEquals(listOf(false, true), pauses)
    }

    @Test fun longPressThresholdIsInclusiveAndHoldingWhileActiveStillPauses() {
        press(0)
        hold.lift(0, 499)
        press(1, recording = true)
        hold.lift(1, 800)
        press(2)
        hold.lift(2, 500)
        assertEquals(listOf(false, true, true), pauses)
    }

    @Test fun onlyTheOriginalFingerPausesAndOtherTouchesStayConsumed() {
        press(5)
        hold.lift(2, 100)
        assertTrue(pauses.isEmpty())
        hold.lift(5, 900)
        assertTrue(hold.active)
        hold.cancel()
        assertFalse(hold.active)
        assertEquals(listOf(true), pauses)
    }

    @Test fun cancellationNeverLatchesTheMicOrPausesTheNextSession() {
        press(1)
        hold.cancel()
        hold.cancel()
        press(2)
        hold.lift(1, 50)
        assertEquals(listOf(true), pauses)
        hold.lift(2, 50)
        assertEquals(listOf(true, false), pauses)
    }
}
