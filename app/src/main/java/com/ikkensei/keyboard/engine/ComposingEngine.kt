package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/** For languages that are spelled by sound in Burmese letters, one engine each. */
abstract class SpelledBySoundEngine : ComposingEngine(BurmeseEngine(stackOnDoubleSpace = false)) {
    override fun composes(text: String) = text.all { it in BURMESE_LETTERS }
}

internal val BURMESE_LETTERS = '\u1000'..'\u1059'

/**
 * For languages where what is typed isn't the result yet.
 *
 * The word stays underlined while it is typed, and [suggestions] lists what it can mean.
 * Space, enter and punctuation take the first suggestion, or the word as it is if there are none.
 *
 * @param spelling puts the keys in order, as [BurmeseEngine] does
 */
abstract class ComposingEngine(private val spelling: InputEngine) : InputEngine {
    /** Whether [text] belongs to a word, or else ends it. */
    protected abstract fun composes(text: String): Boolean

    /** What is underlined for the keys [typed] so far. */
    protected open fun show(typed: String): String = typed

    /** What the [shown] word can mean, best first. @param startsSentence for languages with capitals */
    protected abstract fun suggest(shown: String, startsSentence: Boolean): List<String>

    /** Whether words have spaces between them. If not, a space only takes the first suggestion. */
    protected abstract val writesSpaces: Boolean

    private val buffer = TextBuffer()
    private var shown = ""
    private var startsSentence = false

    /** Picking a word adds a space, which punctuation takes back. */
    private var addedSpace = false

    override val hasSuggestions: Boolean get() = true
    final override var suggestions: List<String> = emptyList()
        private set

    override fun onText(text: String, ic: InputConnection) {
        onTextChanged(ic)
        val hadAddedSpace = addedSpace
        addedSpace = false
        if (composes(text)) {
            if (shown.length >= MAX_LENGTH) finish(ic)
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
        if (ic.getTextBeforeCursor(shown.length, 0)?.toString() == shown) return
        ic.finishComposingText()
        clear()
    }

    private fun clear() {
        buffer.clear()
        shown = ""
        suggestions = emptyList()
    }

    private fun showBuffer(ic: InputConnection) {
        shown = show(buffer.toString())
        ic.setComposingText(shown, 1)
        if (buffer.isEmpty) ic.finishComposingText()
        suggestions = if (buffer.isEmpty) emptyList() else suggest(shown, startsSentence).distinct()
    }

    private companion object {
        const val LOOK_BEHIND = 8
        const val PUNCTUATION = ".,!?"

        /** Nobody types words this long. It keeps every key quick if someone never ends one. */
        const val MAX_LENGTH = 200

        fun isSentenceStart(before: String): Boolean {
            val text = before.trimEnd()
            return text.isEmpty() || '\n' in before.substring(text.length) || text.length < before.length && text.last() in ".!?"
        }
    }
}
