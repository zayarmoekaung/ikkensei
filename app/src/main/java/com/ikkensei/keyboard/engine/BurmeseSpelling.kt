package com.ikkensei.keyboard.engine

/**
 * Splits Burmese spelling into syllables, for the engines that spell another language by sound.
 *
 * Covers the ways foreign words are written, which go beyond normal spelling: a letter with အသက်
 * after a finished syllable is an extra last sound of its own (the စ် of ဘတ်စ် bus).
 */
internal object BurmeseSpelling {
    const val ASAT = '်'
    const val Y = 'ျ'
    const val R = 'ြ'
    const val W = 'ွ'
    const val H = 'ှ'
    const val SHORT = '့'
    const val LONG = 'း'
    private const val VIRAMA = '္'
    private const val E = 'ေ'
    private const val VOWEL_SIGNS = "ါာိီုူေဲံ"
    private const val LETTERS = "ကခဂဃငစဆဇဈဉညဋဌဍဎဏတထဒဓနပဖဗဘမယရလဝသဿဟဠအ"

    /**
     * @param rhyme everything after the first letter and its medials, such as "ောင်". ော် is written ော.
     * @param isExtra the syllable is only a last sound, [letter] with အသက်
     * @param isCut the next syllable is such a last sound, without which this one can't have its short အ vowel
     * @param tone [SHORT], [LONG] or null
     */
    class Syllable(
        val letter: Char,
        val medials: String,
        val rhyme: String,
        val isExtra: Boolean = false,
        val isCut: Boolean = false,
        val tone: Char? = null,
    )

    /** @param isRhyme whether vowel signs and a last letter with အသက် belong together, or the last is an extra */
    fun split(burmese: String, isRhyme: (String) -> Boolean): List<Syllable> {
        val text = simplify(burmese)
        val syllables = mutableListOf<Syllable>()
        var i = 0
        while (i < text.length) {
            val letter = text[i++]
            if (letter !in LETTERS) continue
            val medials = text.substring(i).takeWhile { it in Y..H }
            i += medials.length
            if (i < text.length && text[i] == ASAT) {
                i++
                syllables += Syllable(letter, medials, "", isExtra = true)
                continue
            }
            val signs = text.substring(i).takeWhile { it in VOWEL_SIGNS }
            i += signs.length
            if ((signs == "ော" || signs == "ေါ") && i < text.length && text[i] == ASAT) i++
            val last = if (i + 1 < text.length && text[i + 1] == ASAT) text.substring(i, i + 2) else ""
            val joins = last.isNotEmpty() && isRhyme(signs + last)
            if (joins) i += 2
            val tone = text.getOrNull(i)?.takeIf { it == SHORT || it == LONG }
            if (tone != null) i++
            syllables += Syllable(letter, medials, if (joins) signs + last else signs, isCut = last.isNotEmpty() && !joins, tone = tone)
        }
        return syllables
    }

    /** Unstacks, spells out letters that are whole syllables, and drops anything that isn't a letter. */
    private fun simplify(burmese: String) = burmese
        .replace("၎င်း", "လကောင်း")
        .replace("$SHORT$ASAT", "$ASAT$SHORT") // the order Unicode wants, and the order it is typed in
        .replace("$ASAT$VIRAMA", "$ASAT").replace(VIRAMA, ASAT)
        .replace("ဥ$ASAT", "ဉ$ASAT")
        .map { WHOLE_SYLLABLES[it] ?: it.toString() }.joinToString("")
        .filter { it in LETTERS || it in VOWEL_SIGNS || it in Y..H || it == ASAT || it == SHORT || it == LONG }
        // ေ is still waiting for its letter
        .let { if (it.endsWith(E) && it.dropLast(1).lastOrNull().let { c -> c == null || c !in LETTERS && c !in Y..H }) it.dropLast(1) else it }

    private val WHOLE_SYLLABLES = mapOf(
        'ဣ' to "အိ", 'ဤ' to "အီ", 'ဥ' to "အု", 'ဦ' to "အူ", 'ဧ' to "အေ", 'ဩ' to "အော", 'ဪ' to "အော",
    )
}
