package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.engine.BurmeseSpelling.LONG
import com.ikkensei.keyboard.engine.BurmeseSpelling.SHORT
import com.ikkensei.keyboard.engine.BurmeseSpelling.Syllable

/** @param price 0 for the kana that is spelled; 1 is about as bad as a very rare word */
internal class KanaChoice(val kana: String, val price: Float)

/**
 * Says which kana a Burmese spelling of Japanese can stand for.
 *
 * The kana of the chart in [BurmeseKana] is free. Others cost a little, so that spelling Japanese by ear
 * works too, for what Burmese leaves open: long vowels (တို is と or とう), voicing, short endings (မတ်စ်
 * ます), and the particles は and を, spelled as said. [JapaneseWords] then finds the words that fit best.
 */
internal object JapaneseSounds {
    /** The choices for each syllable of [burmese], cheapest first. */
    fun read(burmese: String): List<List<KanaChoice>> {
        val syllables = BurmeseKana.syllables(burmese)
        return syllables.indices.map { i ->
            val spelled = KanaChoice(BurmeseKana.read(syllables[i]), 0f)
            val others = choices(syllables[i], syllables.getOrNull(i - 1), syllables.getOrNull(i + 1))
                .filter { it.kana != spelled.kana }.map { KanaChoice(it.kana, it.price + BY_EAR) }
            (listOf(spelled) + others).filter { it.kana.isNotEmpty() }.take(MOST_CHOICES)
        }.filter { it.isNotEmpty() }
    }

    /** The price of every kana that is not the one spelled */
    private const val BY_EAR = .2f

    /** Letter -> the rows it can stand for, with prices in hundredths */
    private val LETTERS = prices(
        "က k g50", "ခ k g70", "ဂဃ g k60", "င g40 n60", "စ s ts35 z50 ch70", "ဆသဿ s ts35 ch70 z70", "ဇဈ z j30 s60",
        "တဋ t ti30 d50", "ထဌ t ti30 d70", "ဒဓဍဎ d di30 t60", "နဏ n", "ပ p b50", "ဖ p10 f15 h40", "ဗဘ b p60", "မ m",
        "ယ y", "ရလဠ r", "ဝ w", "ဟ h", "အ -", "ညဉ ny n50",
    )

    /** The same with ျ or ြ */
    private val SOFT_LETTERS = prices(
        "က ky ch5 gy50", "ခ ch ky30", "ဂဃ j gy15 ch60", "စဆသ sh ch30", "ဇဈ j", "တထ ch", "ဒဓ j", "နဏညဉ ny", "ပဖ py p30", "ဗဘ by b30", "မ my",
        "ရလ ry", "ဟ hy", "ယ y", "ဝ w", "င ny", "အ y",
    )

    private val HUSHED_LETTERS = prices("ရယလသ sh") // with ှ

    /** Vowel signs -> A I U E O and what follows, with prices in hundredths */
    private val VOWELS = prices(
        "- a10 u35 o60 i60", "ာ a aー35 aあ50", "ါ a aー35 aあ50", "ိ i iい30 iー35", "ီ i iい25 iー30",
        "ု u uう25 uー35", "ူ u uう20 uー30", "ေ e eい15 eー35 eえ50", "ဲ e eえ45 eー40 eい50", "ော o oう25 oー35 oお50", "ေါ o oう25 oー35 oお50",
        "ို o oう20 oー35 oお40", split = false,
    )

    /** Rhymes that end in a nasal */
    private val NASALS = prices(
        "န် aん eん35 oん60", "ဏ် aん eん35", "မ် aん eん40 oん60", "ံ aん eん40", "င် iん eん25", "ဉ် iん eん25",
        "ိန် eん iん10 eいん40", "ိမ် eん iん10", "ိံ eん iん10", "ိင် iん", "ုန် oん uん10 oうん40", "ုမ် oん uん10", "ုံ oん uん10",
        "ောင် oう30 oん30 aう40", "ေါင် oう30 oん30 aう40", "ိုင် aい aいん30 aいい40", "ွန် oん uん10", "ွမ် oん uん10", "ွံ oん uん10",
        split = false,
    )

    /** The vowel of rhymes that stop short. What the stop stands for depends on what comes next. */
    private val STOPS = prices(
        "က် a e10", "တ် a", "ပ် a", "စ် i e40", "ိတ် e i10", "ိပ် e i10", "ိက် e i10", "ိစ် i", "ုတ် o u10", "ုပ် o u10", "ုက် o u10",
        "ောက် o20 oう30 aう45", "ေါက် o20 oう30 aう45", "ိုက် aい", "ွတ် o u10", "ွပ် o u10", "ွက် o u20 a40", split = false,
    )

    /** Letters with အသက် after a finished syllable */
    private val EXTRAS = prices(
        "စဆသဿ す つ40", "ကခ く き40", "ဂဃ ぐ ぎ50", "တထ と20 つ20 ち50", "ဒဓ ど", "ဖ ふ ぷ30", "ပဗဘ ぶ10 ぷ10", "လရဠ る り50", "မ む20 ん20",
        "နဏင ん", "ဇဈ ず じ40", "ယ い", "ဝ う",
    )

    private const val UNVOICED = "ကခစဆတထပဖသ"
    private const val MOST_CHOICES = 16

    private fun prices(vararg rows: String, split: Boolean = true): Map<String, List<Pair<String, Float>>> = buildMap {
        rows.forEach { row ->
            val (keys, values) = row.split(' ', limit = 2)
            val choices = values.split(' ').map { value ->
                val name = value.trimEnd { it in '0'..'9' }
                name.removePrefix("-") to (value.drop(name.length).toIntOrNull() ?: 0) / 100f
            }
            if (split) keys.forEach { put(it.toString(), choices) } else put(keys.removePrefix("-"), choices)
        }
    }

    private fun choices(syllable: Syllable, previous: Syllable?, next: Syllable?): List<KanaChoice> {
        val letter = syllable.letter.toString()
        val isSoft = BurmeseSpelling.Y in syllable.medials || BurmeseSpelling.R in syllable.medials
        val isHushed = BurmeseSpelling.H in syllable.medials && letter in HUSHED_LETTERS && (letter != "လ" || isSoft)
        if (syllable.isExtra) {
            val extra = when {
                isHushed -> listOf("し" to 0f, "しゅ" to .4f)
                isSoft -> listOf("ち" to 0f, "っち" to .3f)
                else -> EXTRAS[letter].orEmpty()
            }
            return extra.map { KanaChoice(it.first, it.second) }
        }

        var rows = (if (isHushed) HUSHED_LETTERS[letter] else if (isSoft) SOFT_LETTERS[letter] else null) ?: LETTERS.getValue(letter)
        val isTs = previous?.let { !it.isExtra && it.rhyme.endsWith("တ်") } == true && letter in "စဆ" && !isSoft
        if (isTs) rows = rows.map { if (it.first == "ts") "ts" to 0f else it }

        val hasW = BurmeseSpelling.W in syllable.medials
        val wRhyme = "${BurmeseSpelling.W}${syllable.rhyme}".takeIf { hasW && (it in NASALS || it in STOPS) }
        val rhymes = rhymes(wRhyme ?: syllable.rhyme, syllable, next)
        val best = HashMap<String, Float>()
        fun add(kana: String, price: Float) {
            if (price < (best[kana] ?: 1.1f)) best[kana] = price
        }
        for ((row, rowPrice) in rows) for ((rhyme, rhymePrice) in rhymes) {
            val vowel = "aiueo".indexOf(rhyme[0])
            val tail = rhyme.drop(1)
            val price = rowPrice + rhymePrice
            when {
                !hasW || wRhyme != null || row == "w" -> add(BurmeseKana.ROWS.getValue(row)[vowel] + tail, price)
                row == "h" || row == "p" || row == "f" -> add(BurmeseKana.ROWS.getValue("f")[vowel] + tail, price)
                else -> add(BurmeseKana.ROWS.getValue(row)[2] + "わいうえお"[vowel] + tail, price) // ကွာ くわ
            }
        }
        // Particles are written differently from how they sound
        if (syllable.medials.isEmpty()) when (letter + syllable.rhyme) {
            "ဝ", "ဝါ", "ဝာ" -> add("は", .2f)
            "အို" -> add("を", .25f)
            "ဝို" -> add("お", .3f)
            "အေ", "အဲ" -> add("へ", .4f)
        }
        return best.map { KanaChoice(it.key, it.value) }.sortedBy { it.price }.take(MOST_CHOICES)
    }

    private fun rhymes(rhyme: String, syllable: Syllable, next: Syllable?): List<Pair<String, Float>> {
        NASALS[rhyme]?.let { return it }
        val open = rhyme.removeSuffix(BurmeseSpelling.ASAT.toString())
        if (open == rhyme) {
            val vowels = VOWELS[if (rhyme.isEmpty() && syllable.isCut) "ာ" else rhyme] ?: VOWELS.getValue("ာ")
            return vowels.map { (kana, price) ->
                val isLong = kana.length > 1
                kana to when (syllable.tone) {
                    LONG -> if (isLong) price * .3f else price + .12f
                    SHORT -> if (isLong) price + .3f else price
                    else -> price
                }
            }
        }
        val last = open.last()
        // Vowels that don't normally go with this last letter, such as ီန်
        val vowels = STOPS[rhyme] ?: VOWELS[open.dropLast(1)]?.filter { it.first.length == 1 } ?: listOf("a" to 0f)
        if (last in "နမငဉဏ") return vowels.map { (kana, price) -> kana + "ん" to price }
        val ends = ends(last, next)
        return vowels.flatMap { (kana, price) -> ends.map { (end, endPrice) -> kana + end to price + endPrice } }
    }

    /** What a stopped syllable ends in: usually っ before another sound, or a vowel that is hardly said (がくせい). */
    private fun ends(last: Char, next: Syllable?): List<Pair<String, Float>> {
        val quiet = when (last) {
            'က' -> listOf("く" to .3f, "き" to .6f)
            'စ' -> listOf("ち" to .5f, "つ" to .6f)
            'ပ' -> emptyList()
            else -> listOf("つ" to .4f, "ち" to .6f)
        }
        val doubles = next != null && !next.isExtra && (next.letter in UNVOICED || next.letter == 'ရ' && BurmeseSpelling.H in next.medials)
        return when {
            next?.isExtra == true -> listOf("" to 0f, "っ" to .4f)
            doubles && last == 'တ' && next?.letter in "စဆ" -> listOf("" to .1f, "っ" to .05f) + quiet
            doubles -> listOf("っ" to 0f, "" to .35f) + quiet
            else -> listOf("" to .1f, "っ" to .3f) + quiet
        }
    }

    private operator fun String.contains(c: Char?) = c != null && indexOf(c) >= 0
}
