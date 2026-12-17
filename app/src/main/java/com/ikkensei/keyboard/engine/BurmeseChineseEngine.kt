package com.ikkensei.keyboard.engine

/**
 * Chinese, with pinyin spelled in Burmese letters: နီဟောင် -> 你好. A whole sentence can be typed in one go.
 *
 * Many characters sound the same, so there are many suggestions. The pinyin is the last one.
 */
class BurmeseChineseEngine : SpelledBySoundEngine() {
    override val id = ID
    override val writesSpaces = false

    override fun suggest(burmese: String, startsSentence: Boolean): List<String> {
        val found = ChineseWords.words.convert(BurmesePinyin.read(burmese), COUNT)
        return found.map { it.text } + found.take(1).map { it.pinyin }
    }

    companion object {
        const val ID = "burmese_chinese"
        private const val COUNT = 30
    }
}
