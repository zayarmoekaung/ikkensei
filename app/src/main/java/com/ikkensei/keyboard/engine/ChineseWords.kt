package com.ikkensei.keyboard.engine

/**
 * Turns pinyin into written Chinese: wo shi xue sheng -> 我是学生.
 *
 * Every way to cut the syllables into words is tried. A common word is cheap, so the cheapest row of
 * words is usually the right sentence.
 *
 * @param data made by tools/make_chinese_words.mjs, which describes its format
 */
internal class ChineseWords(private val data: ByteArray) {
    /** Every pinyin syllable, in order */
    val syllables: List<String>

    /** All readings after one another, as places in [syllables], where each one starts, and where its words are in [data] */
    private val ids: CharArray
    private val starts: IntArray
    private val wordsAt: IntArray

    init {
        var at = 2
        syllables = List(charAt(0).code) {
            val size = byteAt(at)
            at += 1 + size
            String(data, at - size, size, Charsets.US_ASCII)
        }
        val count = (charAt(at).code shl 16) or charAt(at + 2).code
        at += 4
        starts = IntArray(count + 1)
        wordsAt = IntArray(count)
        var all = CharArray(count * 4)
        var end = 0
        for (i in 0..<count) {
            val shared = byteAt(at++)
            val own = byteAt(at++)
            val size = shared + own
            if (end + size > all.size) all = all.copyOf(all.size * 2)
            if (shared > 0) all.copyInto(all, end, starts[i - 1], starts[i - 1] + shared)
            repeat(own) { all[end + shared + it] = charAt(at + 2 * it) }
            at += 2 * own
            end += size
            starts[i + 1] = end
            wordsAt[i] = at
            at += 1 + byteAt(at) * (1 + 2 * size)
        }
        ids = all.copyOf(end)
    }

    private fun byteAt(i: Int) = data[i].toInt() and 255

    private fun charAt(i: Int) = (byteAt(i) shl 8 or byteAt(i + 1)).toChar()

    private class Choice(val id: Int, val cost: Int)

    /** The words so far, with the last one first. */
    private class Row(val text: String, val pinyin: String, val cost: Int)

    class Result(val text: String, val pinyin: String)

    /** The best [count] ways to write [sounds], each of which can be one of several syllables, best first. */
    fun convert(sounds: List<List<PinyinChoice>>, count: Int): List<Result> {
        if (sounds.isEmpty()) return emptyList()
        val choices = sounds.map { all ->
            all.mapNotNull { choice ->
                syllables.binarySearch(choice.pinyin).takeIf { it >= 0 }?.let { Choice(it, (choice.price * PRICE).toInt()) }
            }
        }
        val places = List(sounds.size + 1) { ArrayList<Row>() }
        places[0] += Row("", "", 0)
        for (start in sounds.indices) {
            if (places[start].isNotEmpty()) findWords(choices, start, places, 0, starts.size - 1, 0, 0)
        }
        return places.last().filter { it.text !in RUDE }.take(count).map { Result(it.text, it.pinyin.trim()) }
    }

    /** Follows every choice for the syllable at [start] + [depth], as long as readings [from]..<[until] go on with it. */
    private fun findWords(choices: List<List<Choice>>, start: Int, places: List<ArrayList<Row>>, from: Int, until: Int, depth: Int, cost: Int) {
        for (choice in choices[start + depth]) {
            val first = search(from, until, depth, choice.id)
            val end = search(first, until, depth, choice.id + 1)
            if (first == end) continue
            val costNow = cost + choice.cost
            if (starts[first + 1] - starts[first] == depth + 1) addWords(first, places[start], places[start + depth + 1], costNow)
            if (start + depth + 1 < choices.size) findWords(choices, start, places, first, end, depth + 1, costNow)
        }
    }

    /** The first reading in [from]..<[until] whose syllable at [depth] is [id] or later. Those that end before it come first. */
    private fun search(from: Int, until: Int, depth: Int, id: Int): Int {
        var low = from
        var high = until
        while (low < high) {
            val middle = (low + high) ushr 1
            val at = starts[middle] + depth
            val found = if (at < starts[middle + 1]) ids[at].code else -1
            if (found < id) low = middle + 1 else high = middle
        }
        return low
    }

    private fun addWords(reading: Int, from: List<Row>, to: ArrayList<Row>, cost: Int) {
        val size = starts[reading + 1] - starts[reading]
        val pinyin by lazy { (0..<size).joinToString("") { " " + syllables[ids[starts[reading] + it].code] } }
        var at = wordsAt[reading]
        repeat(byteAt(at++)) {
            val wordCost = cost + COST_STEP * byteAt(at)
            // Words of a reading get more and more expensive, and so do the rows before them
            if (to.size >= KEEP && from[0].cost + wordCost >= to.last().cost) return
            val text by lazy { String(CharArray(size) { i -> charAt(at + 1 + 2 * i) }) }
            for (row in from) {
                val total = row.cost + wordCost
                if (to.size >= KEEP && total >= to.last().cost) break
                add(to, Row(row.text + text, row.pinyin + pinyin, total))
            }
            at += 1 + 2 * size
        }
    }

    /** Keeps the rows in order of cost, and only the cheapest of those that are written the same. */
    private fun add(rows: ArrayList<Row>, row: Row) {
        val same = rows.indexOfFirst { it.text == row.text }
        if (same >= 0) {
            if (rows[same].cost <= row.cost) return
            rows.removeAt(same)
        }
        var i = rows.size
        while (i > 0 && rows[i - 1].cost > row.cost) i--
        rows.add(i, row)
        if (rows.size > KEEP) rows.removeAt(rows.size - 1)
    }

    companion object {
        private const val COST_STEP = 50
        private const val KEEP = 40

        /** Rude words that aren't in the dictionary (see the tool), but can be put together from shorter words. */
        private val RUDE = ("半裸 全裸 裸聊 裸女 裸睡 裸体 裸照 成人电影 臭屁 狗屁 狗日 屁话 屁事 屁眼 屁用 春药 打炮 发骚 风骚 闷骚 骚货 龟头 滚蛋 混蛋 " +
            "激情戏 贱人 叫床 口交 乱伦 牛逼 泡妞 情色 色狼 色情 日本鬼子 乳头 三级片 三陪 射精 他妈 他妈的 王八 性爱 性伴侣 性感 最性感 性高潮 性幻想 " +
            "性交 性器官 性骚扰 一夜情 阴部 阴毛 杂种 早泄 支那 做爱").split(' ').toSet()

        /** What a price of 1 in [PinyinChoice] is in costs. */
        private const val PRICE = 4000

        /** Read once, when first used. That takes a moment, so [prepare] does it early. */
        val words: ChineseWords by lazy {
            val file = checkNotNull(ChineseWords::class.java.classLoader?.getResourceAsStream("chinese_words.bin"))
            ChineseWords(file.use { it.readBytes() })
        }

        fun prepare() = Thread { words }.start()
    }
}
