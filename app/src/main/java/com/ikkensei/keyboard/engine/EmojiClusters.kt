package com.ikkensei.keyboard.engine

/** Many emoji are several characters, such as 👩🏽‍🚀 (woman, skin tone, joiner, rocket). Backspace has to delete them whole. */
object EmojiClusters {
    /** Longer than any emoji */
    const val LOOK_BEHIND = 64

    private const val JOINER = 0x200D
    private const val EMOJI_STYLE = 0xFE0F
    private const val KEYCAP = 0x20E3
    private const val BLACK_FLAG = 0x1F3F4
    private const val END_TAG = 0xE007F
    private val skinTones = 0x1F3FB..0x1F3FF
    private val flagLetters = 0x1F1E6..0x1F1FF
    private val tags = 0xE0020..0xE007E

    /** How many chars the emoji at the end of [text] takes, or 0 if it doesn't end with one. */
    fun lengthAtEnd(text: CharSequence): Int {
        val last = before(text, text.length) ?: return 0
        val start = when (last) {
            in flagLetters -> flagStart(text)
            END_TAG -> tagFlagStart(text)
            KEYCAP -> keycapStart(text)
            else -> joinedStart(text)
        }
        return if (start == null) 0 else text.length - start
    }

    /** Two letters make a flag, so in a row of flags only an even count ends with a whole one. */
    private fun flagStart(text: CharSequence): Int {
        var at = text.length
        var letters = 0
        while (before(text, at)?.let { it in flagLetters } == true) {
            at -= 2
            letters++
        }
        return text.length - if (letters % 2 == 0) 4 else 2
    }

    /** England, Scotland and Wales: a black flag followed by invisible letters. */
    private fun tagFlagStart(text: CharSequence): Int? {
        var at = text.length - 2
        while (before(text, at)?.let { it in tags } == true) at -= 2
        return if (before(text, at) == BLACK_FLAG) at - 2 else null
    }

    private fun keycapStart(text: CharSequence): Int? {
        var at = text.length - 1
        if (before(text, at) == EMOJI_STYLE) at--
        val key = before(text, at) ?: return null
        return if (key.toChar() in "0123456789#*") at - 1 else null
    }

    private fun joinedStart(text: CharSequence): Int? {
        var start = singleStart(text, text.length) ?: return null
        while (before(text, start) == JOINER) start = singleStart(text, start - 1) ?: break
        return start
    }

    /** One emoji with its optional style mark and skin tone. */
    private fun singleStart(text: CharSequence, end: Int): Int? {
        var at = end
        if (before(text, at) == EMOJI_STYLE) at--
        if (before(text, at)?.let { it in skinTones } == true && before(text, at - 2)?.let(::isEmoji) == true) at -= 2
        val base = before(text, at) ?: return null
        return if (isEmoji(base)) at - Character.charCount(base) else null
    }

    private fun isEmoji(c: Int) = c in 0x1F000..0x1FAFF || c in 0x2190..0x2BFF ||
        c == 0xA9 || c == 0xAE || c == 0x203C || c == 0x2049 || c == 0x2122 || c == 0x2139 ||
        c == 0x3030 || c == 0x303D || c == 0x3297 || c == 0x3299

    private fun before(text: CharSequence, end: Int) = if (end <= 0) null else Character.codePointBefore(text, end)
}
