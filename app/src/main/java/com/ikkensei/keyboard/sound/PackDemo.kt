package com.ikkensei.keyboard.sound

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout

/** Lets people hear a pack before using it: four keys going up the keyboard, then Enter. */
class PackDemo(context: Context, pack: InstalledPack, private val layout: KeyboardLayout) {
    private val handler = Handler(Looper.getMainLooper())
    private val sounds = KeySounds(context, emptyMap(), null, pack, hideKeys = { false }, onLoaded = ::play)

    private fun play() {
        var at = 0L
        // Every other white key of a piano pack, which makes a chord
        for ((row, column) in listOf(4 to 1, 4 to 3, 4 to 5, 2 to 1)) {
            val key = layout.rows[row - 1].filter { it.action == KeyAction.TEXT }[column - 1]
            tap(key, "row$row.$column", at)
            at += STEP_MILLIS
        }
        tap(layout.rows.flatten().first { it.action == KeyAction.ENTER }, "", at)
    }

    private fun tap(key: Key, spot: String, at: Long) {
        handler.postDelayed({ sounds.press(key, spot) }, at)
        handler.postDelayed({ sounds.release(key.soundId) }, at + STEP_MILLIS - 20)
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        sounds.close()
    }

    private companion object {
        const val STEP_MILLIS = 150L
    }
}
