package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.engine.BurmeseSpelling.ASAT
import com.ikkensei.keyboard.engine.BurmeseSpelling.H
import com.ikkensei.keyboard.engine.BurmeseSpelling.LONG
import com.ikkensei.keyboard.engine.BurmeseSpelling.R
import com.ikkensei.keyboard.engine.BurmeseSpelling.W
import com.ikkensei.keyboard.engine.BurmeseSpelling.Y
import com.ikkensei.keyboard.engine.BurmeseSpelling.Syllable

/**
 * Writes Burmese syllables as kana, one to one and as they are: ဟနရှိမဆု -> はなします.
 *
 * A fixed chart, so that the same spelling always gives the same kana. Japanese is spelled the way it
 * is written in kana, not the way it sounds: とうきょう is တိုအုကျိုအု, and the particle は is ဟ.
 * [JapaneseSounds] adds what else a syllable can stand for, when it is spelled by ear.
 *
 *     က ကိ ကု ကေ ကို  か き く け こ      န်  ん      က် စ် တ် ပ်  っ      း  ー
 *     ဆ ရှိ ဆု ဆေ ဆို   さ し す せ そ      စု  つ      ချိ  ち      ဂျိ  じ
 */
internal object BurmeseKana {
    /** Row of the chart -> its kana for A I U E O */
    val ROWS = mapOf(
        "" to "あ い う え お", "k" to "か き く け こ", "g" to "が ぎ ぐ げ ご", "s" to "さ し す せ そ", "z" to "ざ じ ず ぜ ぞ",
        "t" to "た ち つ て と", "d" to "だ ぢ づ で ど", "n" to "な に ぬ ね の", "h" to "は ひ ふ へ ほ", "b" to "ば び ぶ べ ぼ",
        "p" to "ぱ ぴ ぷ ぺ ぽ", "m" to "ま み む め も", "y" to "や い ゆ いぇ よ", "r" to "ら り る れ ろ", "w" to "わ うぃ う うぇ を",
        "ky" to "きゃ き きゅ きぇ きょ", "gy" to "ぎゃ ぎ ぎゅ ぎぇ ぎょ", "sh" to "しゃ し しゅ しぇ しょ", "j" to "じゃ じ じゅ じぇ じょ",
        "ch" to "ちゃ ち ちゅ ちぇ ちょ", "dy" to "ぢゃ ぢ ぢゅ ぢぇ ぢょ", "ny" to "にゃ に にゅ にぇ にょ", "hy" to "ひゃ ひ ひゅ ひぇ ひょ",
        "by" to "びゃ び びゅ びぇ びょ", "py" to "ぴゃ ぴ ぴゅ ぴぇ ぴょ", "my" to "みゃ み みゅ みぇ みょ", "ry" to "りゃ り りゅ りぇ りょ",
        // Only in foreign words
        "f" to "ふぁ ふぃ ふ ふぇ ふぉ", "ts" to "つぁ つぃ つ つぇ つぉ", "ti" to "た てぃ とぅ て と", "di" to "だ でぃ どぅ で ど",
        // The other vowels of စု and ဒု have kana of their own
        "su" to "さ し つ せ そ", "du" to "だ でぃ づ で ど",
    ).mapValues { it.value.split(' ') }

    private val LETTERS = chart(
        "ကခ k", "ဂဃင g", "ဆသဿ s", "စ su", "ဇဈ z", "တဋထဌ ti", "ဒဓဍဎ du", "နဏ n", "ညဉ ny", "ပ p", "ဖ f", "ဗဘ b", "မ m",
        "ယ y", "ရလဠ r", "ဝ w", "ဟ h", "အ ",
    )

    /** With ျ or ြ. ဂြ is ぎゃ, as ဂျ is じゃ. */
    private val SOFT_LETTERS = chart(
        "က ky", "ခစဆတထ ch", "ဂဃဇဈ j", "ဒဓ dy", "သ sh", "နဏညဉင ny", "ပဖ py", "ဗဘ by", "မ my", "ရလ ry", "ဟ hy",
    )

    /** With ှ */
    private val HUSHED_LETTERS = chart("ရယသ sh")

    private val VOWELS = mapOf(
        "" to 0, "ာ" to 0, "ါ" to 0, "ိ" to 1, "ီ" to 1, "ု" to 2, "ူ" to 2, "ေ" to 3, "ဲ" to 3, "ို" to 4, "ော" to 4, "ေါ" to 4,
    )

    /** Letters with အသက် that don't end the syllable before them */
    private val EXTRAS = chart(
        "စဆသဿ す", "ကခ く", "ဂဃ ぐ", "တထ と", "ဒဓ ど", "ဖ ふ", "ပ ぷ", "ဗဘ ぶ", "လရဠ る", "နဏမင ん", "ဇဈ ず", "ယ い", "ဝ う",
    )

    private const val NASALS = "နမငဉဏံ"
    private const val STOPS = "ကစတပ"

    private fun chart(vararg rows: String) =
        rows.flatMap { row -> row.substringBefore(' ').map { it to row.substringAfter(' ') } }.toMap()

    fun read(burmese: String): String = syllables(burmese).joinToString("", transform = ::read)

    fun syllables(burmese: String): List<Syllable> {
        val all = BurmeseSpelling.split(burmese) { it[it.length - 2] in NASALS + STOPS }
        return all.filterIndexed { i, syllable -> !startsTsu(syllable, all.getOrNull(i + 1)) }
    }

    /** တ်စု is another way to write つ. At the start of a word, its တ် is no syllable of its own. */
    private fun startsTsu(syllable: Syllable, next: Syllable?) =
        syllable.isExtra && syllable.letter in "တထ" && next != null && !next.isExtra && next.letter == 'စ' && next.medials.isEmpty()

    /** Empty if there is no kana for it, as for a ဟ with အသက်. */
    fun read(syllable: Syllable): String {
        val letter = syllable.letter
        val medials = syllable.medials
        val isSoft = Y in medials || R in medials
        if (syllable.isExtra && medials.isEmpty()) return EXTRAS[letter].orEmpty()

        val row = when {
            // လျှ is another way to write SH
            H in medials && (letter in HUSHED_LETTERS || letter == 'လ' && isSoft) -> "sh"
            letter == 'ဂ' && R in medials -> "gy"
            isSoft -> SOFT_LETTERS[letter]
            else -> null
        } ?: LETTERS.getValue(letter)
        val kana = ROWS.getValue(row)

        val rhyme = syllable.rhyme.removeSuffix(ASAT.toString())
        val last = rhyme.lastOrNull()?.takeIf { it in NASALS || it in STOPS }
        val signs = if (last != null) rhyme.dropLast(1) else rhyme
        if (signs == "ို" && last == 'င') return kana[0] + "い" // ဒိုင် is said だい
        // Without a vowel sign, the last letter can change the vowel: ကင် きん, ကွန် こん
        val isWRhyme = W in medials && signs.isEmpty() && last != null
        val vowel = when {
            isWRhyme -> 4
            signs.isEmpty() && last != null && last in "ငဉစ" -> 1
            else -> VOWELS[signs] ?: VOWELS.getValue(signs.take(1))
        }
        val end = when {
            last != null -> if (last in STOPS) "っ" else "ん"
            syllable.tone == LONG -> "ー"
            else -> ""
        }
        val start = when {
            W !in medials || isWRhyme || row == "w" -> kana[vowel]
            row == "h" || row == "f" -> ROWS.getValue("f")[vowel]
            else -> kana[2] + "わいうえお"[vowel] // ကွ くわ
        }
        return start + end
    }
}
