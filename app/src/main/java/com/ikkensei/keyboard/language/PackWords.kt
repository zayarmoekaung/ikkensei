package com.ikkensei.keyboard.language

import com.ikkensei.keyboard.pack.PackException
import java.util.PriorityQueue

/**
 * The words of a language pack, by what is typed for them.
 *
 * @param text made by [compile]: one line for each spelling, in order, with the spelling, its place in
 *   the pack's list and then its words, with tabs between. It stays one string, so that a long list
 *   takes little memory.
 */
class PackWords(private val text: String) {
    private val starts: IntArray = IntArray(text.count { it == '\n' }).also { starts ->
        var at = 0
        for (i in starts.indices) {
            starts[i] = at
            at = text.indexOf('\n', at) + 1
        }
    }

    /** The words that are spelled exactly like this, in the order of the pack. */
    fun find(spelling: String): List<String> {
        val line = firstFrom(spelling)
        return if (line < starts.size && isSpelled(line, spelling)) words(line) else emptyList()
    }

    /** The first words in the pack's list whose spelling goes on after [start]. */
    fun complete(start: String, count: Int): List<String> {
        val best = PriorityQueue<IntArray>(count + 1) { a, b -> b[0] - a[0] } // the last in the list comes out first
        var line = firstFrom(start)
        while (line < starts.size && text.startsWith(start, starts[line])) {
            if (!isSpelled(line, start)) {
                best += intArrayOf(place(line), line)
                if (best.size > count) best.poll()
            }
            line++
        }
        return best.sortedBy { it[0] }.map { words(it[1]).first() }
    }

    /** Writes a whole sentence that was typed without spaces, with as few words as possible, or null if it can't. */
    fun sentence(typed: String): String? {
        if (typed.length > MAX_SENTENCE) return null
        class Row(val text: String, val words: Int, val places: Long)
        val rows = arrayOfNulls<Row>(typed.length + 1)
        rows[0] = Row("", 0, 0)
        for (from in typed.indices) {
            val before = rows[from] ?: continue
            for (to in from + 1..minOf(typed.length, from + MAX_SPELLING)) {
                val line = firstFrom(typed.substring(from, to))
                if (line == starts.size) break
                if (!isSpelled(line, typed.substring(from, to))) continue
                val old = rows[to]
                val places = before.places + place(line)
                if (old == null || before.words + 1 < old.words || before.words + 1 == old.words && places < old.places) {
                    rows[to] = Row(before.text + words(line).first(), before.words + 1, places)
                }
            }
        }
        return rows[typed.length]?.text
    }

    /** The first line whose spelling is [spelling] or comes after it. */
    private fun firstFrom(spelling: String): Int {
        var low = 0
        var high = starts.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (compare(middle, spelling) < 0) low = middle + 1 else high = middle
        }
        return low
    }

    private fun compare(line: Int, spelling: String): Int {
        val start = starts[line]
        for (i in spelling.indices) {
            val letter = text[start + i]
            if (letter == '\t') return -1
            if (letter != spelling[i]) return letter - spelling[i]
        }
        return if (text[start + spelling.length] == '\t') 0 else 1
    }

    private fun isSpelled(line: Int, spelling: String) = compare(line, spelling) == 0

    private fun fields(line: Int) = text.substring(starts[line], text.indexOf('\n', starts[line])).split('\t')

    private fun place(line: Int): Int {
        var at = text.indexOf('\t', starts[line]) + 1
        var place = 0
        while (text[at] != '\t') place = place * 10 + (text[at++] - '0')
        return place
    }

    private fun words(line: Int) = fields(line).drop(2)

    companion object {
        private const val MAX_LINES = 200_000
        private const val MAX_SPELLING = 32
        private const val MAX_WORD = 64
        private const val MAX_WORDS_PER_SPELLING = 60
        private const val MAX_SENTENCE = 80

        /**
         * Checks a pack's list and puts it in order. Each line is a spelling, a tab and one or more
         * words with tabs between, or only a word that is spelled as it is written.
         */
        @Throws(PackException::class)
        fun compile(list: String): String {
            if ('\uFFFD' in list) throw PackException("the word list isn't saved as UTF-8")
            val found = HashMap<String, MutableList<String>>()
            val order = HashMap<String, Int>()
            for ((i, line) in list.removePrefix("\uFEFF").lineSequence().withIndex()) {
                if (line.isBlank() || line.startsWith("#")) continue
                if (order.size >= MAX_LINES) throw PackException("the word list has more than $MAX_LINES lines")
                val fields = line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
                val spelling = fields[0]
                if (spelling.length > MAX_SPELLING) throw PackException("“${spelling.take(MAX_SPELLING)}…” on line ${i + 1} of the word list is too long")
                val words = fields.drop(1).ifEmpty { fields }
                if (words.any { it.length > MAX_WORD }) throw PackException("a word on line ${i + 1} of the word list is too long")
                order.putIfAbsent(spelling, i)
                val all = found.getOrPut(spelling) { ArrayList(1) }
                words.filterTo(all) { it !in all && all.size < MAX_WORDS_PER_SPELLING }
            }
            if (found.isEmpty()) throw PackException("the word list is empty")
            return buildString {
                for (spelling in found.keys.sorted()) {
                    append(spelling).append('\t').append(order[spelling])
                    found.getValue(spelling).forEach { append('\t').append(it) }
                    append('\n')
                }
            }
        }
    }
}
