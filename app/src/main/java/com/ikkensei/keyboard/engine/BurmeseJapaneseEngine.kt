package com.ikkensei.keyboard.engine

/**
 * Japanese in Burmese letters, spelled as its kana is written (ဟနရှိမဆု はなします) or by ear (ဟာနာရှိမတ်စ်).
 * A whole sentence can be typed in one go.
 *
 * After the best way to write it comes the plain hiragana that was spelled. Katakana is always there too.
 */
class BurmeseJapaneseEngine : SpelledBySoundEngine() {
    override val id = ID
    override val writesSpaces = false

    override fun suggest(burmese: String, startsSentence: Boolean): List<String> {
        val kana = BurmeseKana.read(burmese)
        if (kana.isEmpty()) return emptyList()
        val found = JapaneseWords.words.convert(JapaneseSounds.read(burmese), COUNT)
        val heard = found.take(1).map { it.reading }
        return found.take(1).map { it.text } + kana + found.drop(1).map { it.text } + heard + (heard + kana).map(JapaneseWords::katakana)
    }

    companion object {
        const val ID = "burmese_japanese"
        private const val COUNT = 10
    }
}
