package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/**
 * Burmese (Unicode) engine.
 *
 * People type Burmese in *visual* order: ေ (and often ြ) are written to the LEFT of
 * the consonant, so they get typed first. Unicode stores them in *logical* order:
 * consonant, then medials (ျ ြ ွ ှ, in that order), then ေ.
 * This engine accepts visual-order typing and emits correct Unicode, which is the
 * first "improve Burmese typing" feature.
 */
class BurmeseEngine : InputEngine {
    override val id = "burmese"

    private var pendingE = false          // ေ typed, waiting for its consonant
    private var consonant: String? = null
    private val medials = mutableListOf<Char>()
    private val history = mutableListOf<String>() // undo stack for backspace while composing

    private val composing get() = pendingE || consonant != null || medials.isNotEmpty()

    override fun onText(text: String, ic: InputConnection) {
        val c = text.singleOrNull()
        when {
            c == E -> {
                finish(ic)
                pendingE = true
                history += "E"
            }
            c == MEDIAL_RA && consonant == null -> {
                // ြ typed before its consonant (visual order)
                if (!pendingE) finish(ic)
                medials += c
                history += "M"
            }
            c != null && isConsonant(c) && composing && consonant == null -> {
                consonant = text
                history += "C"
            }
            c != null && isMedial(c) && consonant != null -> {
                medials += c
                history += "M"
            }
            else -> {
                finish(ic)
                ic.commitText(text, 1)
                return
            }
        }
        ic.setComposingText(render(), 1)
    }

    override fun onBackspace(ic: InputConnection) {
        if (!composing) return deleteBackward(ic)
        when (history.removeLastOrNull()) {
            "E" -> pendingE = false
            "C" -> consonant = null
            "M" -> medials.removeLastOrNull()
        }
        if (composing) ic.setComposingText(render(), 1) else ic.commitText("", 1)
    }

    override fun finish(ic: InputConnection?) {
        if (composing) ic?.commitText(render(), 1)
        pendingE = false; consonant = null; medials.clear(); history.clear()
    }

    /** Logical (Unicode) order: consonant + medials sorted by code point + ေ */
    internal fun render(): String = buildString {
        consonant?.let(::append)
        medials.sorted().forEach(::append)
        if (pendingE) append(E)
    }

    companion object {
        const val E = 'ေ'          // ေ
        const val MEDIAL_RA = 'ြ'  // ြ
        fun isConsonant(c: Char) = c in 'က'..'အ'
        fun isMedial(c: Char) = c in 'ျ'..'ှ'
    }
}
