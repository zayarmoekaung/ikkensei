package com.ikkensei.keyboard.language

import com.ikkensei.keyboard.engine.BURMESE_LETTERS
import com.ikkensei.keyboard.engine.BurmeseEngine
import com.ikkensei.keyboard.engine.ComposingEngine
import com.ikkensei.keyboard.engine.DirectEngine

/** Types with the rules and words of a [LanguagePack]. @param words loaded when first needed, null if the pack has none */
class PackEngine(
    override val id: String,
    private val pack: LanguagePack,
    private val words: Lazy<PackWords>?,
) : ComposingEngine(if (pack.usesBurmeseKeys) BurmeseEngine(stackOnDoubleSpace = false) else DirectEngine()) {

    // Without words nothing is picked, so a space always types a space
    override val writesSpaces = pack.writesSpaces || words == null
    override val hasSuggestions = words != null

    override fun composes(text: String) = pack.rules.use(text) && !pack.rules.isEmpty ||
        pack.usesBurmeseKeys && text.all { it in BURMESE_LETTERS } ||
        words != null && text.all { it.isLetter() || it.category in MARKS }

    override fun show(typed: String) = pack.rules.apply(typed)

    override fun suggest(shown: String, startsSentence: Boolean): List<String> {
        val words = (words ?: return emptyList()).value
        // "Hello" is in the list as "hello", but keeps its capital. "Hau" may be the start of "Haus", though
        val lower = shown.lowercase()
        val hasCapital = lower != shown && words.find(shown).isEmpty() && words.complete(shown, 1).isEmpty()
        val spelling = if (hasCapital) lower else shown
        val sure = words.find(spelling).ifEmpty { listOfNotNull(if (writesSpaces) null else words.sentence(spelling)) }
        val more = words.complete(spelling, COMPLETIONS)
        fun capital(word: String) = if (hasCapital && shown[0].isUpperCase()) word.replaceFirstChar(Char::uppercaseChar) else word
        return sure.map(::capital) + shown + more.map(::capital)
    }

    private companion object {
        const val COMPLETIONS = 10
        val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK)
    }
}
