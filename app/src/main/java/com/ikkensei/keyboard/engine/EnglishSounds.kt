package com.ikkensei.keyboard.engine

import kotlin.math.min

/**
 * Finds the English words that sound most like a Burmese spelling.
 *
 * Burmese can't write English exactly: the end of a syllable is nearly silent, R after a vowel isn't
 * said, and F, TH or SH have stand-ins. So this compares sound by sound, where every difference has a
 * price (see [PRICES]), and the cheapest words win. Common words get a head start.
 *
 * @param lines "sounds word commonness", made by tools/make_english_words.py
 */
internal class EnglishSounds(lines: Sequence<String>) {
    private class Word(val text: String, val sounds: IntArray, val commonness: Float, val sharedWithPrevious: Int)

    class Match(val word: String, val price: Float)

    private val words: List<Word>
    private val longest: Int

    init {
        var previous = IntArray(0)
        words = lines.filter { it.isNotEmpty() && it[0] != '#' }.map { line ->
            val (phones, text, commonness) = line.split(' ')
            val sounds = IntArray(phones.length) { code(phones, it) }
            var shared = 0
            while (shared < min(previous.size, sounds.size) && previous[shared] == sounds[shared]) shared++
            previous = sounds
            Word(text, sounds, commonness.toFloat(), shared)
        }.toList()
        longest = words.maxOfOrNull { it.sounds.size } ?: 0
    }

    /** The best [count] words for [sounds] (see [BurmeseSounds]), cheapest first. Also longer words that start like it. */
    fun find(sounds: String, count: Int): List<Match> {
        if (sounds.isEmpty()) return emptyList()
        val n = sounds.length
        val rows = Array(longest + 1) { FloatArray(n + 1) }
        val cheapestInRow = FloatArray(longest + 1)
        val matches = IntArray(n) { SOUNDS.indexOf(sounds[it]).also { s -> require(s >= 0) { "Unknown sound ${sounds[it]}" } } }
        for (i in 1..n) rows[0][i] = rows[0][i - 1] + LEAVE_OUT[matches[i - 1]]

        val best = HashMap<String, Float>()
        val limit = MAX_PRICE + n * 0.1f
        var validRows = 0 // words share their first rows with the word before them, so most aren't worked out again
        for (word in words) {
            validRows = min(validRows, word.sharedWithPrevious)
            var tooExpensive = false
            for (d in 1..word.sounds.size) {
                if (d > validRows) {
                    val phone = word.sounds[d - 1]
                    val above = rows[d - 1]
                    val row = rows[d]
                    val add = ADD[phone]
                    row[0] = above[0] + add
                    var cheapest = row[0]
                    for (i in 1..n) {
                        val s = matches[i - 1]
                        row[i] = minOf(above[i - 1] + PRICE[s][phone], above[i] + add, row[i - 1] + LEAVE_OUT[s])
                        if (row[i] < cheapest) cheapest = row[i]
                    }
                    cheapestInRow[d] = cheapest
                    validRows = d
                }
                if (cheapestInRow[d] > limit) { tooExpensive = true; break }
            }
            if (tooExpensive) continue
            var price = rows[word.sounds.size][n]
            if (n >= MIN_TO_COMPLETE) {
                // The rest of a longer word hasn't been typed yet
                for (d in n / 2..<word.sounds.size) {
                    price = min(price, rows[d][n] + UNFINISHED + UNFINISHED_SOUND * (word.sounds.size - d))
                }
            }
            if (price > limit) continue
            price += word.commonness * COMMONNESS
            val known = best[word.text]
            if (known == null || price < known) best[word.text] = price
        }
        return best.entries.sortedBy { it.value }.take(count).map { Match(it.key, it.value) }
    }

    companion object {
        private const val MAX_PRICE = 1.6f
        private const val COMMONNESS = 0.008f
        private const val MIN_TO_COMPLETE = 4
        private const val UNFINISHED = 0.5f
        private const val UNFINISHED_SOUND = 0.15f

        private const val VOWELS = "A@^xcWIERiyeoOuU"
        private const val CODES = 256

        /** In the last part of a syllable, where Burmese is less exact. */
        private const val ENDING = 128

        private fun code(phones: String, at: Int): Int {
            val isEnding = phones[at] !in VOWELS && (0 until at).any { phones[it] in VOWELS } &&
                (at + 1 == phones.length || phones[at + 1] !in VOWELS)
            return phones[at].code or if (isEnding) ENDING else 0
        }

        /**
         * Burmese sound, price of leaving it out, then the English sounds it can stand for and their
         * prices. Prices are in hundredths; sounds that aren't listed cost [OTHER].
         */
        private val PRICES = """
            k 90 k0 g30 C60
            g 90 g0 k30 J50
            N 80 N0 n20 g40
            s 80 s0 z15 S30 C35 T40
            z 80 z0 s25 J15 Z15 D40
            t 80 t0 d30 T35 C40
            d 80 d0 D12 t30 J50
            n 80 n0 N30 m40
            p 90 p0 b30 f35
            f 90 f0 p5 v20 b40
            b 90 b0 v5 p30 f40
            m 90 m0 n40
            j 60 j0 J40 r45
            r 80 r0 j10 l40
            l 80 l0 r40
            w 60 w0 v15 h50
            T 80 T0 D5 s20 t35 z35
            h 40 h0
            C 90 C0 J5 k40 S30 t40 Z30
            c 90 C0 S5 J30 k45
            J 90 J0 z25 Z5 C30 d50 g50
            S 90 S0 Z15 s30 C30
            Y 40 j0 r30 l40
            R 40 r0 j5 l40
            W 50 w0
            K 30 k0 t12 p15 g10 d20 b20 C25
            D 30 t0 k15 p12 d10 g20 b20 T15 C25
            X 30 t0 k10 p15 s8 z15 d15 C15 S20 T20
            ? 3 t5 k12 p12 d5 g15 b15
            ~ 20 t0 d0 k10 p15
            : 10 j0
            P 30 p0 t12 k15 b10 d20 f20 v20
            Q 60 n0 m10 N10
            M 60 m0 n10 N20
            G 60 N0 n0 m20
            I 3 n0 m5 N10
            . 12 x0 ^10 A25 @25 i25 R20 E35 u30
            a 80 A0 ^3 @10 R5 x10 c30 E50 W45 I50 r20
            q 80 ^0 @5 A10 x10 R10 c25 E30
            i 80 y0 i0 e40 x30 E40
            u 80 U0 u0 o35 x40
            e 80 e0 E20 i30 @35 y35
            3 80 E0 @0 e20 ^40 x20 i40
            0 80 c0 A10 o10 R25 ^25 x30 W35 u40 O50
            o 80 o0 c20 U40 u35 A45 x35
            5 80 u0 ^12 A20 c20 U15 x15 o30
            4 80 O0 I40 c40
            6 80 I0
            7 80 W0 c10 A20 o25 ^40
            8 80 e0 i5 y20 E30 x30
            9 80 o0 u5 U15 c30 ^40 x35
        """
        private const val OTHER = 100
        private const val NEVER = 250

        private val TABLE: List<Triple<Char, Float, Map<Char, Float>>> =
            PRICES.trim().lines().map { it.trim().split(' ') }.map { row ->
                Triple(row[0][0], row[1].toInt() / 100f, row.drop(2).associate { it[0] to it.drop(1).toInt() / 100f })
            }
        private val SOUNDS = TABLE.map { it.first }.joinToString("")
        private val LEAVE_OUT = FloatArray(TABLE.size) { TABLE[it].second }
        private val PRICE = Array(TABLE.size) { s ->
            val (sound, _, prices) = TABLE[s]
            val isVowel = prices.keys.first() in VOWELS
            FloatArray(CODES) { code ->
                val phone = (code and ENDING.inv()).toChar()
                prices[phone] ?: if (isVowel == phone in VOWELS) OTHER / 100f else NEVER / 100f
            }
        }

        /** Price of an English sound that the Burmese spelling leaves out. */
        private val ADD = FloatArray(CODES) { code ->
            val phone = (code and ENDING.inv()).toChar()
            val isEnding = code and ENDING != 0
            when (phone) {
                'x' -> .35f
                'i' -> .6f
                in VOWELS -> .9f
                'r' -> if (isEnding) .08f else .45f
                'l' -> if (isEnding) .25f else .7f
                'j' -> .35f
                'h' -> .4f
                't', 'd' -> if (isEnding) .25f else .8f
                'n', 'm', 'N' -> if (isEnding) .5f else .85f
                else -> if (isEnding) .4f else .85f
            }
        }

        /** Read once, when first used. That takes a moment, so [prepare] does it early. */
        val english: EnglishSounds by lazy {
            val file = checkNotNull(EnglishSounds::class.java.classLoader?.getResourceAsStream("english_words.txt"))
            file.bufferedReader().use { EnglishSounds(it.lineSequence()) }
        }

        fun prepare() = Thread { english }.start()
    }
}
