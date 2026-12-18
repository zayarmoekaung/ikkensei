package com.ikkensei.keyboard.engine

/**
 * Turns sounds into written Japanese: わたしはがくせいです -> 私は学生です.
 *
 * Every way to cut the sounds into words is tried. Each word has a cost, and so has each pair of
 * neighbours, so that the cheapest row of words is usually the right sentence.
 *
 * @param data made by tools/make_japanese_words.mjs, which describes its format
 */
internal class JapaneseWords(private val data: ByteArray) {
    private val groups = byteAt(0)
    private val sentenceEnd: Int
    private val sentenceStart: Int
    private val nounLeft: Int
    private val nounRight: Int

    /** All readings after one another, where each one starts, and where its words are in [data] */
    private val letters: ByteArray
    private val starts: IntArray
    private val wordsAt: IntArray

    init {
        var at = 1 + groups * groups
        sentenceEnd = byteAt(at++)
        sentenceStart = byteAt(at++)
        nounLeft = byteAt(at++)
        nounRight = byteAt(at++)
        var count = 0
        repeat(4) { count = count shl 8 or byteAt(at++) }
        starts = IntArray(count + 1)
        wordsAt = IntArray(count)
        var all = ByteArray(count * 8)
        var end = 0
        for (i in 0..<count) {
            val shared = byteAt(at++)
            val own = byteAt(at++)
            if (end + shared + own > all.size) all = all.copyOf(all.size * 2)
            if (shared > 0) all.copyInto(all, end, starts[i - 1], starts[i - 1] + shared)
            data.copyInto(all, end + shared, at, at + own)
            at += own
            end += shared + own
            starts[i + 1] = end
            wordsAt[i] = at
            repeat(byteAt(at++)) {
                val size = byteAt(at + 3)
                at += 4 + if (size > 1) size else 0
            }
        }
        letters = all.copyOf(end)
    }

    private fun byteAt(i: Int) = data[i].toInt() and 255

    private fun costBetween(right: Int, left: Int) = COST_STEP * byteAt(1 + right * groups + left)

    /** A place between two kana. It has one way on ([kana]), or at the end of a syllable one for each choice. */
    private class Place(val ways: List<Way>) {
        val rows = ArrayList<Row>()
    }

    private class Way(val kana: Char, val cost: Int, val to: Int)

    /** The words so far, with the last one first. */
    private class Row(val before: Row?, val text: String, val reading: String, val right: Int, val cost: Int) {
        fun join(part: (Row) -> String): String = generateSequence(this) { it.before }.toList().asReversed().joinToString("", transform = part)
    }

    class Result(val text: String, val reading: String, val cost: Int)

    /** The best [count] ways to write [syllables], each of which can be read in several ways, best first. */
    fun convert(syllables: List<List<KanaChoice>>, count: Int): List<Result> {
        if (syllables.isEmpty() || syllables.any { it.isEmpty() }) return emptyList()
        val places = layOut(syllables)
        places[0].rows += Row(null, "", "", sentenceStart, 0)
        for (i in 0..<places.size - 1) {
            val rows = places[i].rows
            if (rows.isEmpty()) continue
            keepBest(rows)
            findWords(places, i, 0, starts.size - 1, 0, 0, StringBuilder())
        }
        return places.last().rows
            .map { Result(it.join(Row::text), it.join(Row::reading), it.cost + costBetween(it.right, sentenceEnd)) }
            .filter { it.text !in RUDE }.sortedBy { it.cost }.distinctBy { it.text }.take(count)
    }

    /** Puts every kana that can be read in order, so that all ways lead to a later place. */
    private fun layOut(syllables: List<List<KanaChoice>>): List<Place> {
        val places = mutableListOf<Place>()
        for (choices in syllables) {
            val here = places.size
            val next = here + 1 + choices.sumOf { it.kana.length - 1 }
            var inside = here + 1
            val ways = mutableListOf<Way>()
            val between = mutableListOf<Place>()
            for (choice in choices) {
                ways += Way(choice.kana[0], (choice.price * PRICE).toInt(), if (choice.kana.length == 1) next else inside)
                for (k in 1..<choice.kana.length) {
                    inside++
                    between += Place(listOf(Way(choice.kana[k], 0, if (k == choice.kana.length - 1) next else inside)))
                }
            }
            places += Place(ways)
            places += between
        }
        return places + Place(emptyList())
    }

    /** Follows every way from [at], as long as readings [from]..<[until] start with the [depth] kana read so far. */
    private fun findWords(places: List<Place>, start: Int, from: Int, until: Int, depth: Int, cost: Int, read: StringBuilder, at: Int = start) {
        for (way in places[at].ways) {
            val first = search(from, until, depth, way.kana.code - BASE)
            val end = search(first, until, depth, way.kana.code - BASE + 1)
            read.append(way.kana)
            val costNow = cost + way.cost
            if (depth == 0) addUnknown(places[start], places[way.to], read.toString(), costNow)
            if (first < end) {
                if (starts[first + 1] - starts[first] == depth + 1) addWords(first, places[start], places[way.to], read.toString(), costNow)
                findWords(places, start, first, end, depth + 1, costNow, read, way.to)
            }
            read.setLength(depth)
        }
    }

    /** The first reading in [from]..<[until] whose kana at [depth] is [letter] or later. Those that end before it come first. */
    private fun search(from: Int, until: Int, depth: Int, letter: Int): Int {
        var low = from
        var high = until
        while (low < high) {
            val middle = (low + high) ushr 1
            val at = starts[middle] + depth
            val found = if (at < starts[middle + 1]) letters[at].toInt() and 255 else -1
            if (found < letter) low = middle + 1 else high = middle
        }
        return low
    }

    private fun addWords(reading: Int, from: Place, to: Place, kana: String, cost: Int) {
        var at = wordsAt[reading]
        repeat(byteAt(at++)) {
            val left = byteAt(at)
            val right = byteAt(at + 1)
            val wordCost = cost + COST_STEP * byteAt(at + 2)
            val size = byteAt(at + 3)
            at += 4
            // The text is only made if the word gets a place
            var text: String? = null
            for (row in from.rows) {
                val total = row.cost + costBetween(row.right, left) + wordCost
                if (isTooLate(to, total)) continue
                val written = text ?: when (size) {
                    0 -> kana
                    1 -> katakana(kana)
                    else -> String(data, at, size, Charsets.UTF_8)
                }.also { text = it }
                add(to, Row(row, written, kana, right, total))
            }
            if (size > 1) at += size
        }
    }

    /** A single kana that is no word, so that there is always an answer. */
    private fun addUnknown(from: Place, to: Place, kana: String, cost: Int) {
        for (row in from.rows) {
            val total = row.cost + costBetween(row.right, nounLeft) + cost + UNKNOWN
            if (!isTooLate(to, total)) add(to, Row(row, kana, kana, nounRight, total))
        }
    }

    private fun isTooLate(place: Place, cost: Int) = place.rows.size >= KEEP * 4 && cost >= place.rows[KEEP * 4 - 1].cost

    /** Keeps the rows in order of cost. */
    private fun add(place: Place, row: Row) {
        val rows = place.rows
        var i = rows.size
        while (i > 0 && rows[i - 1].cost > row.cost) i--
        rows.add(i, row)
        if (rows.size > KEEP * 4) rows.removeAt(rows.size - 1)
    }

    /** Rows that are written the same and end in the same kind of word only differ in cost. */
    private fun keepBest(rows: ArrayList<Row>) {
        val seen = HashSet<Pair<String, Int>>()
        val best = rows.filter { seen.add(it.join(Row::text) to it.right) }.take(KEEP)
        rows.clear()
        rows += best
    }

    companion object {
        private const val COST_STEP = 50
        private const val BASE = 0x3040
        private const val KEEP = 12

        /** Rude words that aren't in the dictionary (see the tool), but can be put together from shorter words. */
        private val RUDE = "アダルトビデオ 気違い クリトリス 性感 性欲 性交 土人 中出し 中出 ポルノ ラブホテル".split(' ').toSet()
        private const val UNKNOWN = 7000

        /** What a price of 1 in [KanaChoice] is in costs. */
        private const val PRICE = 4000

        /** Read once, when first used. That takes a moment, so [prepare] does it early. */
        val words: JapaneseWords by lazy {
            val file = checkNotNull(JapaneseWords::class.java.classLoader?.getResourceAsStream("japanese_words.bin"))
            JapaneseWords(file.use { it.readBytes() })
        }

        fun prepare() = Thread { words }.start()

        fun katakana(hiragana: String) = hiragana.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")
    }
}
