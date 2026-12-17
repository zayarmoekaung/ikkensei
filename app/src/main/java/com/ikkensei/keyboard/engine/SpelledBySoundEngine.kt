package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/**
 * For languages that are spelled by sound in Burmese letters, one engine each.
 *
 * The Burmese spelling stays underlined while it is typed, and [suggestions] lists what it can mean.
 * Space, enter and punctuation take the first suggestion.
 */
abstract class SpelledBySoundEngine : InputEngine {
    /** What [burmese] can mean, best first. @param startsSentence for languages with capitals */
    protected abstract fun suggest(burmese: String, startsSentence: Boolean): List<String>

    /** Whether words have spaces between them. If not, a space only takes the first suggestion. */
    protected abstract val writesSpaces: Boolean

    private val buffer = TextBuffer()
    private val spelling = BurmeseEngine(stackOnDoubleSpace = false)
    private var startsSentence = false

    /** Picking a word adds a space, which punctuation takes back. */
    private var addedSpace = false

    override val hasSuggestions = true
    final override var suggestions: List<String> = emptyList()
        private set

    override fun onText(text: String, ic: InputConnection) {
        onTextChanged(ic)
        val hadAddedSpace = addedSpace
        addedSpace = false
        if (text.all { it in BURMESE_LETTERS }) {
            if (buffer.isEmpty) startsSentence = isSentenceStart(ic.getTextBeforeCursor(LOOK_BEHIND, 0)?.toString().orEmpty())
            spelling.onText(text, buffer)
            return showBuffer(ic)
        }
        if (text == " " && (hadAddedSpace || !writesSpaces && !buffer.isEmpty)) return finish(ic)
        if (hadAddedSpace && text in PUNCTUATION && ic.getTextBeforeCursor(1, 0)?.toString() == " ") ic.deleteSurroundingText(1, 0)
        finish(ic)
        ic.commitText(text, 1)
    }

    override fun onBackspace(ic: InputConnection) {
        onTextChanged(ic)
        addedSpace = false
        if (buffer.isEmpty) return deleteBackward(ic)
        spelling.onBackspace(buffer)
        showBuffer(ic)
    }

    override fun pick(suggestion: String, ic: InputConnection) {
        ic.commitText(if (writesSpaces) "$suggestion " else suggestion, 1) // takes the place of the underlined word
        clear()
        addedSpace = writesSpaces
    }

    /** Takes the first suggestion, unless the word is no longer there. */
    override fun finish(ic: InputConnection?) {
        addedSpace = false
        if (ic != null) onTextChanged(ic)
        if (buffer.isEmpty) return
        suggestions.firstOrNull()?.let { ic?.commitText(it, 1) } ?: ic?.finishComposingText()
        clear()
    }

    /** Lets go of the word if the app changed the text or the cursor was moved. */
    override fun onTextChanged(ic: InputConnection) {
        if (buffer.isEmpty) return
        val typed = buffer.toString()
        if (ic.getTextBeforeCursor(typed.length, 0)?.toString() == typed) return
        ic.finishComposingText()
        clear()
    }

    private fun clear() {
        buffer.clear()
        suggestions = emptyList()
    }

    private fun showBuffer(ic: InputConnection) {
        ic.setComposingText(buffer.toString(), 1)
        if (buffer.isEmpty) ic.finishComposingText()
        suggestions = if (buffer.isEmpty) emptyList() else suggest(buffer.toString(), startsSentence).distinct()
    }

    private companion object {
        const val LOOK_BEHIND = 8
        const val PUNCTUATION = ".,!?"
        val BURMESE_LETTERS = '\u1000'..'\u1059'

        fun isSentenceStart(before: String): Boolean {
            val text = before.trimEnd()
            return text.isEmpty() || '\n' in before.substring(text.length) || text.length < before.length && text.last() in ".!?"
        }
    }
}
