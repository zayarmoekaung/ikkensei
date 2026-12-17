package com.ikkensei.keyboard.engine

/**
 * Reads Burmese spelling aloud: splits it into syllables and says how each one sounds, as a row of
 * one-character sounds that [EnglishSounds] can compare with English, and in Latin letters.
 *
 * Covers the ways English is written in Burmese, which go beyond normal spelling: a letter with
 * အသက် after a finished syllable is an extra last sound (ဘတ်စ် bus, ဖေ့စ် face), and the short tone
 * hints at a T or D that is hardly heard (ဟော့ hot, ဖရန့် friend).
 */
internal object BurmeseSounds {
    private const val ASAT = '်'
    private const val VIRAMA = '္'
    private const val Y = 'ျ'
    private const val R = 'ြ'
    private const val W = 'ွ'
    private const val H = 'ှ'
    private const val SHORT = '့'
    private const val E = 'ေ'
    private const val VOWEL_SIGNS = "ါာိီုူေဲံ"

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
        val text = simplify(burmese)
        val sounds = StringBuilder()
        val latin = StringBuilder()
        var i = 0
        while (i < text.length) {
            val (letterSound, letterLatin) = LETTERS[text[i]] ?: run { i++; null } ?: continue
            val letter = text[i++]
            val medialsFrom = i
            while (i < text.length && text[i] in Y..H) i++
            val medials = text.substring(medialsFrom, i)
            val (start, startLatin) = withMedials(letter, letterSound, letterLatin, medials)
            if (i < text.length && text[i] == ASAT) { // an extra last sound
                i++
                if (sounds.lastOrNull()?.let { it in "KDPX~" } == true) sounds.setCharAt(sounds.length - 1, '?')
                sounds.append(if (letter == 'ယ') "" else start)
                latin.append(startLatin.removeSuffix("h").ifEmpty { startLatin })
                continue
            }
            var signs = text.substring(i).takeWhile { it in VOWEL_SIGNS }
            i += signs.length
            if ((signs == "ော" || signs == "ေါ") && i < text.length && text[i] == ASAT) i++ // ော် is ော
            val last = if (i + 1 < text.length && text[i + 1] == ASAT) text.substring(i, i + 2) else ""
            val hasW = W in medials
            val rhyme = when {
                hasW && RHYMES.containsKey("$W$signs$last") && last.isNotEmpty() -> "$W$signs$last"
                hasW && signs == "ံ" -> "$W$signs"
                last.isNotEmpty() && RHYMES.containsKey(signs + last) -> signs + last
                else -> null
            }
            if (rhyme != null && rhyme.endsWith(ASAT)) i += 2
            if (rhyme == null && last.isNotEmpty() && signs.isEmpty()) signs = "ာ" // လဗ် is said like လာဗ်
            val (rhymeSound, rhymeLatin) = RHYMES[rhyme ?: signs] ?: (signs.mapNotNull { RHYMES[it.toString()]?.first }.joinToString("") to "")
            val wIsInRhyme = rhyme?.startsWith(W) == true
            // YA after I is only the way from one vowel to the next: ဘီယာ beer
            sounds.append(if (start == "j" && sounds.lastOrNull() == 'i') ":" else start)
            if (hasW && !wIsInRhyme) sounds.append('W')
            sounds.append(rhymeSound)
            if (i < text.length && text[i] == SHORT) {
                i++
                sounds.append('~')
            }
            latin.append(startLatin)
            if (hasW && !wIsInRhyme) latin.append('w')
            latin.append(rhymeLatin)
        }
        return Reading(sounds.toString(), latin.toString())
    }

    /** Unstacks, spells out letters that are whole syllables, and drops tones and anything that isn't a letter. */
    private fun simplify(burmese: String) = burmese
        .replace("၎င်း", "လကောင်း")
        .filter { it != 'း' }
        .replace("$SHORT$ASAT", "$ASAT$SHORT") // the order Unicode wants, and the order it is typed in
        .replace("$ASAT$VIRAMA", "$ASAT").replace(VIRAMA, ASAT)
        .replace("ဥ$ASAT", "ဉ$ASAT")
        .map { WHOLE_SYLLABLES[it] ?: it.toString() }.joinToString("")
        .filter { it in LETTERS || it in VOWEL_SIGNS || it in Y..H || it == ASAT || it == SHORT }
        // ေ is still waiting for its letter
        .let { if (it.endsWith(E) && it.dropLast(1).lastOrNull().let { c -> c == null || c !in LETTERS && c !in Y..H }) it.dropLast(1) else it }

    private val WHOLE_SYLLABLES = mapOf(
        'ဣ' to "အိ", 'ဤ' to "အီ", 'ဥ' to "အု", 'ဦ' to "အူ", 'ဧ' to "အေ", 'ဩ' to "အော", 'ဪ' to "အော",
    )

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
