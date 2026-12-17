package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.engine.BurmeseSpelling.H
import com.ikkensei.keyboard.engine.BurmeseSpelling.R
import com.ikkensei.keyboard.engine.BurmeseSpelling.W
import com.ikkensei.keyboard.engine.BurmeseSpelling.Y
import com.ikkensei.keyboard.engine.BurmeseSpelling.Syllable

/** A pinyin syllable without its tone. @param price 0 for the plain reading; 1 is about as bad as a very rare word */
internal class PinyinChoice(val pinyin: String, val price: Float)

/**
 * Says which pinyin a Burmese spelling of Chinese can stand for: နီဟောင် -> ni hao.
 *
 * Every pinyin syllable has a spelling of its own, with price 0:
 *
 *     b ပ   p ဖ   m မ   f ဖွ   d တ   t ထ   n န   l လ   g က   k ခ   h ဟ   z ဇ   c ဆ   s စ
 *     j ကျ  q ချ  x ရှ   zh ကြ  ch ခြ  sh သျှ  r ရ   y ယ   w ဝ
 *     a ာ   e (no sign)   i ိ ီ   u ု   ü ူ   o uo ော   ai ိုင်   ei ေ   ao ောင်   ou iu ို   ie üe ဲ
 *     an န်   ang ာင်   en ိန်   eng ိင်   in ီန်   ing င်   ong ုန်   ua.. ွာ   un ွန်   uan ွမ်
 *
 * Others that sound close cost a little, so that Chinese can be spelled by ear: Burmese hardly tells j
 * from zh, or -n from -ng. Tones are ignored; [ChineseWords] finds the words that fit best.
 */
internal object BurmesePinyin {
    /** Letter -> how its pinyin starts, with prices in hundredths */
    private val LETTERS = prices(
        "က g k50", "ခ k", "ဂဃ g5", "င 20 g40", "စ s z20 c30", "ဆ c s15 ch30", "သဿ s5 sh40", "ဇဈ z zh20 c40 j30 r30",
        "တဋ d t50", "ထဌ t", "ဒဓဍဎ d5", "နဏ n", "ညဉ n", "ပ b p40", "ဖ p f3", "ဗဘ b5", "မ m", "ယ y r25", "ရ r l25 y35",
        "လဠ l", "ဝ w", "ဟ h", "အ - y10 w10",
    )

    /** The same with ျ */
    private val SOFT_LETTERS = prices(
        "က j zh2 z25", "ခ q ch2 c30", "ဂဃ j5 zh5", "စ j10 zh10 x20", "ဆ q10 ch10 x15", "ဇဈ j10 zh10", "သ x5 sh5", "ဟ x10", "ဒ d5 j25", "တ d j30", "ထ t q30",
    )

    /** The same with ြ, which Burmese says like ျ */
    private val RETROFLEX_LETTERS = prices("က zh j5", "ခ ch q5", "ဂဃ zh5 j10", "စဇဈ zh10 j15", "ဆ ch10 q15", "သ sh5 x10")

    /** The same with ှ */
    private val HUSHED_LETTERS = prices("ရ x sh2", "ယ x5 sh5", "သ sh x10", "ဆ sh10 x10")

    /** Rhymes -> pinyin. ie is said as in xie, and v is ü. */
    private val RHYMES = prices(
        "- e a10 i45 o35", "ာ a e30 er20", "ါ a e30 er20", "ိ i", "ီ i v30", "ု u", "ူ v u4", "ေ ei ie10 e40", "ဲ ie ei15 ai20 e20", "ယ် ie5 e5 ei20",
        "ော o ao15 ou25 e35", "ေါ o ao15 ou25 e35", "ို ou o15 u40",
        "န် an ang8 en20 eng25", "မ် an5 ang5 en25", "ံ an5 ang5 en25", "ာန် an ang15", "ာမ် an5 ang5", "ာင် ang", "ဲန် an", "ယ်န် an",
        "င် ing in3 eng15 en20 ang25", "ဉ် in5 ing5", "ီန် in ing10", "ီင် ing in10", "ိန် en eng5 in10 ing15", "ိမ် en5 eng5 in15", "ိံ en5 eng5 in15",
        "ိင် eng en10 ing10", "ုန် ong un8 eng20", "ုမ် ong5 un10 eng25", "ုံ ong5 un10 eng25", "ုင် ong", "ောင် ao ang15 ong20", "ေါင် ao ang15 ong20", "ိုင် ai",
        "က် a5 e5", "တ် a5 e5", "ပ် a5 e10", "စ် i5", "ိတ် i10 e15 ei15", "ိပ် i10 e15 ei15", "ိက် i10 e15 ei15", "ိစ် i5",
        "ုတ် u5 ou15", "ုပ် u5 ou15", "ုက် u5 ou15", "ောက် ao5 ou15 o15", "ေါက် ao5 ou15 o15", "ိုက် ai5",
        split = false,
    )

    /** What ွ changes */
    private val W_RHYMES = prices(
        "- a5 o15", "န် un an10 ang20 ong30", "မ် an un10 ang15", "ံ an5 un10", "င် un5 ang10", "တ် a5 o5", "ပ် a5 o5", "က် a5 o5", split = false,
    )

    private const val LAST_LETTERS = "ကစတပနမငဉယ"
    private const val MOST_CHOICES = 14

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

    /** The choices for each syllable of [burmese], cheapest first. */
    fun read(burmese: String): List<List<PinyinChoice>> {
        val syllables = BurmeseSpelling.split(burmese) { it[it.length - 2] in LAST_LETTERS }
        return syllables.mapIndexedNotNull { i, syllable ->
            when {
                !syllable.isExtra -> choices(syllable, isEr = isR(syllables.getOrNull(i + 1)) && syllable.letter == 'အ')
                // အာရ် is er, and နာရ် is na er
                isR(syllable) && syllables.getOrNull(i - 1)?.letter != 'အ' -> listOf(PinyinChoice("er", 0f))
                else -> null
            }?.takeIf { it.isNotEmpty() }
        }
    }

    private fun isR(syllable: Syllable?) = syllable != null && syllable.isExtra && syllable.letter in "ရလ"

    private fun choices(syllable: Syllable, isEr: Boolean): List<PinyinChoice> {
        if (isEr) return listOf(PinyinChoice("er", 0f))
        val letter = syllable.letter.toString()
        val medials = syllable.medials
        val changed = when {
            H in medials -> HUSHED_LETTERS[letter]
            R in medials -> RETROFLEX_LETTERS[letter]
            Y in medials -> SOFT_LETTERS[letter]
            else -> null
        }
        val isSoft = Y in medials || R in medials || letter == "ည"
        val hasW = W in medials
        val starts = when {
            changed != null -> changed
            hasW && letter == "ဖ" -> listOf("f" to 0f, "p" to .3f)
            else -> LETTERS.getValue(letter)
        }
        val rhyme = syllable.rhyme
        val rhymes = W_RHYMES[rhyme].takeIf { hasW && letter !in "ဖဝ" } ?: RHYMES[rhyme] ?: RHYMES[rhyme.take(1)] ?: RHYMES.getValue("ာ")
        // ိ and ု are for zhi and zhu, ီ and ူ for ji and ju
        val isShort = rhyme == "ိ" || rhyme == "ု"
        val isLong = rhyme == "ီ" || rhyme == "ူ"

        val best = HashMap<String, Float>()
        fun add(all: List<Pair<String, Float>>, extra: Float) {
            for ((start, startPrice) in starts) for ((end, endPrice) in all) {
                val pinyin = spell(start, isSoft, hasW && letter !in "ဖဝ", end) ?: continue
                if (pinyin !in valid) continue
                val length = if (isShort && start in PALATALS || isLong && start in NOT_PALATAL) .03f else 0f
                val price = startPrice + endPrice + length + extra
                if (price < (best[pinyin] ?: Float.MAX_VALUE)) best[pinyin] = price
            }
        }
        add(rhymes, 0f)
        if (best.isEmpty()) add(ANY_RHYME, .3f)
        return best.map { PinyinChoice(it.key, it.value) }.sortedBy { it.price }.take(MOST_CHOICES)
    }

    private val ANY_RHYME = listOf("a", "i", "u", "e", "o", "ou", "ie").map { it to 0f }
    private val PALATALS = setOf("j", "q", "x")
    private val NOT_PALATAL = setOf("zh", "ch", "sh", "r", "z", "c", "s")
    private val valid by lazy { ChineseWords.words.syllables.toHashSet() }

    /** Puts a start and a rhyme together by the rules of pinyin, where ui is short for uei. Not everything it makes exists. */
    private fun spell(start: String, isSoft: Boolean, hasW: Boolean, end: String): String? = when {
        start == "y" -> when {
            hasW -> when (end) { "ie", "ei", "e" -> "yue"; "an" -> "yuan"; "un", "en", "in" -> "yun"; else -> null }
            end == "ie" || end == "ei" -> "ye"
            end == "v" -> "yu"
            else -> "y$end"
        }
        start == "w" -> when (end) { "un" -> "wen"; "ong" -> "weng"; "v" -> "wu"; else -> "w$end" }
        start in PALATALS || isSoft && start !in NOT_PALATAL -> when {
            hasW -> when (end) { "ie", "ei", "e" -> start + "ue"; "an" -> start + "uan"; "un", "en", "in" -> start + "un"; else -> null }
            else -> when (end) {
                "a", "ao", "an", "ang", "ong" -> "${start}i$end"
                "ie", "ei" -> start + "ie"
                "ou" -> start + "iu"
                "v" -> if (start in PALATALS) start + "u" else start + "v"
                "i", "u", "in", "ing", "un" -> start + end
                else -> null
            }
        }
        hasW -> when (end) {
            "a", "o", "ai", "an", "ang" -> "${start}u$end"
            "ei", "ie", "i" -> start + "ui"
            "un", "en" -> start + "un"
            else -> null
        }
        end == "o" -> if (start.isEmpty() || start in "bpmf") start + "o" else start + "uo"
        end == "v" -> if (start == "n" || start == "l") start + "v" else null // ူ is listed as u too
        else -> start + end
    }
}
