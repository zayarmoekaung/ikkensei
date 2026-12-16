package com.ikkensei.keyboard.layout

enum class ShiftMode { OFF, ONCE, LOCKED }

/** Shift for one character on a tap, caps lock on a double-tap. A tap turns either off again. */
class ShiftState(private val doubleTapMillis: Long) {
    var mode = ShiftMode.OFF
        private set
    private var turnedOnAt = 0L

    fun press(now: Long) {
        mode = when (mode) {
            ShiftMode.OFF -> { turnedOnAt = now; ShiftMode.ONCE }
            ShiftMode.ONCE -> if (now - turnedOnAt <= doubleTapMillis) ShiftMode.LOCKED else ShiftMode.OFF
            ShiftMode.LOCKED -> ShiftMode.OFF
        }
    }

    /** Call after typing a character. Returns true if that used up a one-character shift. */
    fun consume(): Boolean {
        if (mode != ShiftMode.ONCE) return false
        mode = ShiftMode.OFF
        return true
    }

    fun reset() { mode = ShiftMode.OFF }
}
