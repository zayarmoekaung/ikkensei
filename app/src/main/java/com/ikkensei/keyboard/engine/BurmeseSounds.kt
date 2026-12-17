package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.engine.BurmeseSpelling.H
import com.ikkensei.keyboard.engine.BurmeseSpelling.R
import com.ikkensei.keyboard.engine.BurmeseSpelling.W
import com.ikkensei.keyboard.engine.BurmeseSpelling.Y

/**
 * Reads Burmese spelling aloud: says how each syllable sounds, as a row of one-character sounds that
 * [EnglishSounds] can compare with English, and in Latin letters.
 *
 * The short tone hints at a T or D that is hardly heard (ဟော့ hot, ဖရန့် friend).
 */
internal object BurmeseSounds {
    /** Letter -> its sound, and how it is written in Latin letters. */
    private val LETTERS: Map<Char, Pair<String, String>> = mapOf(
        'က' to ("k" to "k"), 'ခ' to ("k" to "kh"), 'ဂ' to ("g" to "g"), 'ဃ' to ("g" to "g"), 'င' to ("N" to "ng"),
        'စ' to ("s" to "s"), 'ဆ' to ("s" to "s"), 'ဇ' to ("z" to "z"), 'ဈ' to ("z" to "z"), 'ဉ' to ("nj" to "ny"), 'ည' to ("nj" to "ny"),
        'ဋ' to ("t" to "t"), 'ဌ' to ("t" to "t"), 'ဍ' to ("d" to "d"), 'ဎ' to ("d" to "d"), 'ဏ' to ("n" to "n"),
        'တ' to ("t" to "t"), 'ထ' to ("t" to "ht"), 'ဒ' to ("d" to "d"), 'ဓ' to ("d" to "d"), 'န' to ("n" to "n"),
        'ပ' to ("p" to "p"), 'ဖ' to ("f" to "ph"), 'ဗ' to ("b" to "b"), 'ဘ' to ("b" to "b"), 'မ' to ("m" to "m"),
        'ယ' to ("j" to "y"), 'ရ' to ("r" to "y"), 'လ' to ("l" to "l"), 'ဝ' to ("w" to "w"), 'သ' to ("T" to "th"), 'ဿ' to ("T" to "th"),
        'ဟ' to ("h" to "h"), 'ဠ' to ("l" to "l"), 'အ' to ("" to ""),
    )

    /** Everything after the first letter and its medials -> its sound, and in Latin letters. Without tone marks. */
    private val RHYMES: Map<String, Pair<String, String>> = mapOf(
        "" to ("." to "a"), "ာ" to ("a" to "ar"), "ါ" to ("a" to "ar"), "ိ" to ("i" to "i"), "ီ" to ("i" to "i"),
        "ု" to ("u" to "u"), "ူ" to ("u" to "u"), "ေ" to ("e" to "ay"), "ဲ" to ("3" to "e"), "ယ်" to ("3" to "e"), "ည်" to ("i" to "i"),
        "ော" to ("0" to "aw"), "ေါ" to ("0" to "aw"), "ို" to ("o" to "o"), "ိုယ်" to ("o" to "o"),
        "က်" to ("3K" to "et"), "တ်" to ("qD" to "at"), "ပ်" to ("qP" to "at"), "စ်" to ("iX" to "it"),
        "ိတ်" to ("8D" to "eik"), "ိပ်" to ("8P" to "eik"), "ိက်" to ("8K" to "eik"),
        "ုတ်" to ("9D" to "oke"), "ုပ်" to ("9P" to "oke"), "ုက်" to ("9K" to "oke"),
        "ောက်" to ("7K" to "auk"), "ေါက်" to ("7K" to "auk"), "ိုက်" to ("6K" to "aik"),
        "န်" to ("qQ" to "an"), "ဏ်" to ("qQ" to "an"), "မ်" to ("qM" to "an"), "ံ" to ("qM" to "an"), "င်" to ("iG" to "in"), "ဉ်" to ("iG" to "in"),
        "ိန်" to ("8Q" to "ein"), "ိမ်" to ("8M" to "ein"), "ိံ" to ("8M" to "ein"),
        "ုန်" to ("9Q" to "one"), "ုမ်" to ("9M" to "one"), "ုံ" to ("9M" to "one"),
        "ောင်" to ("7G" to "aung"), "ေါင်" to ("7G" to "aung"), "ိုင်" to ("6I" to "aing"),
        // These change the sound of ွ
        "ွတ်" to ("5D" to "ut"), "ွပ်" to ("5P" to "ut"), "ွန်" to ("5Q" to "un"), "ွမ်" to ("5M" to "un"), "ွံ" to ("5M" to "un"),
        "ွိုင်" to ("4I" to "oi"), "ွိုက်" to ("4K" to "oik"),
    )

    /** @param sounds see the table in [EnglishSounds] */
    class Reading(val sounds: String, val latin: String)

    fun read(burmese: String): Reading {
        val sounds = StringBuilder()
        val latin = StringBuilder()
        for (syllable in BurmeseSpelling.split(burmese, RHYMES::containsKey)) {
            val letter = syllable.letter
            val medials = syllable.medials
            val (letterSound, letterLatin) = LETTERS.getValue(letter)
            val (start, startLatin) = withMedials(letter, letterSound, letterLatin, medials)
            if (syllable.isExtra) {
                if (sounds.lastOrNull()?.let { it in "KDPX~" } == true) sounds.setCharAt(sounds.length - 1, '?')
                sounds.append(if (letter == 'ယ') "" else start)
                latin.append(startLatin.removeSuffix("h").ifEmpty { startLatin })
                continue
            }
            val hasW = W in medials
            val wRhyme = RHYMES["$W${syllable.rhyme}"]?.takeIf { hasW }
            val rhyme = if (syllable.rhyme.isEmpty() && syllable.isCut) "ာ" else syllable.rhyme // လဗ် is said like လာဗ်
            val (rhymeSound, rhymeLatin) = wRhyme ?: RHYMES[rhyme]
                ?: (rhyme.mapNotNull { RHYMES[it.toString()]?.first }.joinToString("") to "")
            // YA after I is only the way from one vowel to the next: ဘီယာ beer
            sounds.append(if (start == "j" && sounds.lastOrNull() == 'i') ":" else start)
            latin.append(startLatin)
            if (hasW && wRhyme == null) {
                sounds.append('W')
                latin.append('w')
            }
            sounds.append(rhymeSound)
            latin.append(rhymeLatin)
            if (syllable.tone == BurmeseSpelling.SHORT) sounds.append('~')
        }
        return Reading(sounds.toString(), latin.toString())
    }

    private fun withMedials(letter: Char, sound: String, latin: String, medials: String): Pair<String, String> {
        val soft = Y in medials || R in medials
        val end = if (Y in medials) "Y" else "R"
        return when {
            letter in "ရယသလ" && H in medials && (letter != 'လ' || soft) -> "S" to "sh"
            !soft -> sound to if (H in medials) "h$latin" else latin
            letter == 'က' -> "C" to "ky"
            letter == 'ခ' -> "c" to "ch"
            letter in "ဂဃ" -> "J" to "gy"
            else -> sound + end to latin + "y"
        }
    }
}
