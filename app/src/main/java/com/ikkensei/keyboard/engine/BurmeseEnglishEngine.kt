package com.ikkensei.keyboard.engine

/**
 * English, spelled by sound in Burmese letters: ဟယ်လို -> hello.
 *
 * Suggests the English words that sound like it, with the word spelled out in Latin letters as the
 * last resort (or the first, if it sounds like no English word, as names do).
 */
class BurmeseEnglishEngine : SpelledBySoundEngine() {
    override val id = ID
    override val writesSpaces = true

    override fun suggest(burmese: String, startsSentence: Boolean): List<String> {
        val reading = BurmeseSounds.read(burmese)
        val found = EnglishSounds.english.find(reading.sounds, COUNT)
        val words = found.map { it.word }
        val soundsEnglish = found.isNotEmpty() && found[0].price < 0.1f + 0.265f * reading.sounds.length
        val spelledOut = listOf(reading.latin).filter { it.isNotEmpty() }
        val all = if (soundsEnglish) words + spelledOut else spelledOut + words
        return if (startsSentence) all.map { it.replaceFirstChar(Char::uppercaseChar) } else all
    }

    companion object {
        const val ID = "burmese_english"
        private const val COUNT = 8
    }
}
