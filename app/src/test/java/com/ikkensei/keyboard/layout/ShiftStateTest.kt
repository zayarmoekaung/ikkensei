package com.ikkensei.keyboard.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftStateTest {
    private val shift = ShiftState(doubleTapMillis = 300)

    @Test fun oneTapLastsOneCharacter() {
        shift.press(1000)
        assertEquals(ShiftMode.ONCE, shift.mode)
        assertTrue(shift.consume())
        assertEquals(ShiftMode.OFF, shift.mode)
    }

    @Test fun doubleTapLocksUntilTheNextTap() {
        shift.press(1000)
        shift.press(1200)
        repeat(3) { assertFalse(shift.consume()) }
        assertEquals(ShiftMode.LOCKED, shift.mode)
        shift.press(5000)
        assertEquals(ShiftMode.OFF, shift.mode)
    }

    @Test fun slowSecondTapTurnsShiftOff() {
        shift.press(1000)
        shift.press(1500)
        assertEquals(ShiftMode.OFF, shift.mode)
    }

    @Test fun typingBetweenTapsDoesNotLock() {
        shift.press(1000)
        shift.consume()
        shift.press(1200)
        assertEquals(ShiftMode.ONCE, shift.mode)
    }
}
