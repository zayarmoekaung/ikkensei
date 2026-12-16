package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/**
 * Burmese (Unicode) engine. Keys are typed in သင်ပုန်းကြီး spelling order:
 * ေ always comes first (သဝေထိုး မ ရေး မေ), then the consonant, then its other signs.
 *
 *     ေ မ -> မေ     မ ြ န ် -> မြန်     ေ က ျ ာ င ် း -> ကျောင်း
 *
 * Unicode stores ေ after the consonant, its stack and its medials, so the engine moves it there.
 * Medials typed out of order (မ ှ ွ) are sorted too.
 *
 * ပါဌ်ဆင့် can be typed unstacked and then stacked with a quick double space (see [BurmeseStacking]):
 * သ ဒ ် ဓ ါ, space space -> သဒ္ဓါ. The spaces are dropped, and backspace right after undoes the stacking.
 *
 * While ေ waits for its consonant it is kept apart from the previous letter by an invisible
 * [WAIT] mark (က ေ must not turn into ကေ). The mark is removed by the next key. The engine reads
 * the text before the cursor instead of remembering keys, so moving the cursor or an app clearing
 * the field can't confuse it.
 */
class BurmeseEngine(
    private val stackOnDoubleSpace: Boolean = true,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 },
) : InputEngine {
    override val id = "burmese"

    private var lastSpaceAt: Long? = null

    /** Text before and after the stacking that backspace can still undo. */
    private var undo: Pair<String, String>? = null

    override fun onText(text: String, ic: InputConnection) {
        val previousSpaceAt = lastSpaceAt
        lastSpaceAt = null
        undo = null
        if (text == " " && stackOnDoubleSpace) {
            val now = nowMillis()
            if (previousSpaceAt != null && now - previousSpaceAt <= DOUBLE_SPACE_MILLIS && stackLastWord(ic)) return
            lastSpaceAt = now
        }
        val before = textBefore(ic)
        val waiting = before.endsWith(WAITING_E)
        val c = text.singleOrNull()

        if (c == E) {
            if (!waiting) ic.commitText(WAITING_E, 1)
            return
        }
        if (c != null && isConsonant(c)) {
            when {
                waiting -> return replace(ic, WAITING_E.length, "$c$E")
                before.endsWith("$VIRAMA$E") -> return replace(ic, 1, "$c$E") // တ္ေ + တ -> တ္တေ
            }
        }
        if (c == VIRAMA && before.endsWith(E) && before.dropLast(1).lastOrNull().isConsonant()) {
            return replace(ic, 1, "$VIRAMA$E")
        }
        if (c == VIRAMA && before.endsWith(ASAT) && before.dropLast(1).lastOrNull().let { it.isConsonant() && it != 'င' }) {
            return replace(ic, 1, "$VIRAMA") // ဒ် + ္ -> ဒ္, ready for the letter below
        }
        if (c != null && isMedial(c)) {
            val signs = before.takeLastWhile { isMedial(it) || it == E }
            if (before.dropLast(signs.length).lastOrNull().isConsonant()) {
                val medials = (signs.filter(::isMedial) + c).toList().sorted().joinToString("")
                return replace(ic, signs.length, if (E in signs) "$medials$E" else medials)
            }
        }
        dropWaitMark(ic)
        ic.commitText(text, 1)
    }

    /** Called with one space already typed after the word. Returns false if nothing in it can be stacked. */
    private fun stackLastWord(ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(WORD_LOOK_BEHIND, 0)?.toString().orEmpty()
        if (!before.endsWith(" ")) return false
        val word = before.dropLast(1).takeLastWhile { it.isLetterOrMark() }
        val stacked = BurmeseStacking.stackLast(word) ?: return false
        replace(ic, word.length + 1, stacked)
        undo = word to stacked
        return true
    }

    /** Undoes keys in the order they were typed, so ေ, typed first, goes last. */
    override fun onBackspace(ic: InputConnection) {
        val stacking = undo
        undo = null
        lastSpaceAt = null
        if (stacking != null && ic.getSelectedText(0).isNullOrEmpty()) {
            val (unstacked, stacked) = stacking
            if (ic.getTextBeforeCursor(stacked.length, 0)?.toString() == stacked) {
                return replace(ic, stacked.length, unstacked)
            }
        }
        val before = textBefore(ic)
        if (!ic.getSelectedText(0).isNullOrEmpty() || !before.endsWith(E)) return deleteBackward(ic)

        val cluster = before.dropLast(1)
        val last = cluster.lastOrNull()
        when {
            last == WAIT -> replace(ic, WAITING_E.length, "")
            last != null && (isMedial(last) || last == VIRAMA) -> replace(ic, 2, E.toString())
            last.isConsonant() ->
                replace(ic, 2, if (cluster.dropLast(1).endsWith(VIRAMA)) E.toString() else WAITING_E)
            else -> deleteBackward(ic)
        }
    }

    /** Drops the [WAIT] mark if ေ never got its consonant. */
    override fun finish(ic: InputConnection?) {
        lastSpaceAt = null
        undo = null
        dropWaitMark(ic)
    }

    private fun dropWaitMark(ic: InputConnection?) {
        if (ic != null && textBefore(ic).endsWith(WAITING_E)) replace(ic, WAITING_E.length, E.toString())
    }

    private fun textBefore(ic: InputConnection) = ic.getTextBeforeCursor(LOOK_BEHIND, 0)?.toString().orEmpty()

    private fun replace(ic: InputConnection, deleteCount: Int, new: String) {
        ic.beginBatchEdit()
        if (deleteCount > 0) ic.deleteSurroundingText(deleteCount, 0)
        ic.commitText(new, 1)
        ic.endBatchEdit()
    }

    private companion object {
        const val E = 'ေ'          // ေ
        const val VIRAMA = '္'     // ္ (stacks the next consonant)
        const val ASAT = '\u103A'       // ်
        const val WAIT = '​'       // zero-width space
        const val WAITING_E = "$WAIT$E"
        const val LOOK_BEHIND = 10      // a stack plus all its medials and ေ, with room to spare

        const val WORD_LOOK_BEHIND = 64
        const val DOUBLE_SPACE_MILLIS = 500L

        /** Any Burmese letter or sign, so not spaces, digits or ၊ ။ */
        fun Char.isLetterOrMark() = this in '\u1000'..'\u103F'

        // ဿ (great sa) takes signs like a consonant does
        fun isConsonant(c: Char) = c in 'က'..'အ' || c == 'ဿ'
        fun Char?.isConsonant() = this != null && isConsonant(this)

        /** ျ ြ ွ ှ */
        fun isMedial(c: Char) = c in 'ျ'..'ှ'
    }
}
