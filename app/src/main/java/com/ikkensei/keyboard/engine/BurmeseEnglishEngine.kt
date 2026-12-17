package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/**
 * English, spelled by sound in Burmese letters: ဟယ်လို -> hello.
 *
 * The Burmese word stays underlined while it is typed, and [suggestions] lists the English words that
 * sound like it, with the word spelled out in Latin letters as the last resort (or the first, if it
 * sounds like no English word, as names do). Space, enter and punctuation take the first suggestion.
 */
class BurmeseEnglishEngine : InputEngine {
    override val id = ID

    private val buffer = TextBuffer()
    private val spelling = BurmeseEngine(stackOnDoubleSpace = false)
    private var startsSentence = false

    /** Picking a word adds a space, which punctuation takes back. */
    private var addedSpace = false

    override val hasSuggestions = true
    override var suggestions: List<String> = emptyList()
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
        if (hadAddedSpace && text == " ") return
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
        ic.commitText("$suggestion ", 1) // takes the place of the underlined word
        clear()
        addedSpace = true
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
        suggestions = suggest(buffer.toString()).map { if (startsSentence) it.replaceFirstChar(Char::uppercaseChar) else it }.distinct()
    }

    companion object {
        const val ID = "burmese_english"
        private const val COUNT = 8
        private const val LOOK_BEHIND = 8
        private const val PUNCTUATION = ".,!?"
        private val BURMESE_LETTERS = '\u1000'..'\u1059'

        internal fun suggest(burmese: String): List<String> {
            val reading = BurmeseSounds.read(burmese)
            val found = EnglishSounds.english.find(reading.sounds, COUNT)
            val words = found.map { it.word }
            val spelledOut = reading.latin.ifEmpty { return words }
            val soundsEnglish = found.isNotEmpty() && found[0].price < 0.1f + 0.265f * reading.sounds.length
            return if (soundsEnglish) words + spelledOut else listOf(spelledOut) + words
        }

        private fun isSentenceStart(before: String): Boolean {
            val text = before.trimEnd()
            return text.isEmpty() || '\n' in before.substring(text.length) || text.length < before.length && text.last() in ".!?"
        }
    }
}
