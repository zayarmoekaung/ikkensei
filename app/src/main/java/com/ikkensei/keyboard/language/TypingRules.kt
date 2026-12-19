package com.ikkensei.keyboard.language

import com.ikkensei.keyboard.pack.PackException
import org.json.JSONObject

/** What typed letters turn into. The longest rule that fits wins: with "n", "na" and "ka", "kana" is か and な. */
class TypingRules(private val rules: Map<String, String>) {
    private val longest = rules.keys.maxOfOrNull { it.length } ?: 0
    private val letters = rules.keys.flatMapTo(HashSet()) { it.asIterable() }

    val isEmpty get() = rules.isEmpty()

    /** Whether any rule has all of these letters, so that [text] may be the start or a part of it. */
    fun use(text: String) = text.all { it in letters }

    fun apply(typed: String): String {
        if (isEmpty) return typed
        val out = StringBuilder()
        var at = 0
        while (at < typed.length) {
            val size = (minOf(longest, typed.length - at) downTo 1).find { typed.substring(at, at + it) in rules }
            out.append(if (size == null) typed[at].toString() else rules.getValue(typed.substring(at, at + size)))
            at += size ?: 1
        }
        return out.toString()
    }

    companion object {
        private const val MAX_RULES = 5000
        private const val MAX_LENGTH = 24

        fun parse(json: JSONObject): TypingRules {
            if (json.length() > MAX_RULES) throw PackException("it has more than $MAX_RULES rules")
            return TypingRules(
                json.keys().asSequence().associateWith { typed ->
                    val result = json.getString(typed)
                    if (typed.isEmpty() || typed.any(Char::isWhitespace)) throw PackException("a rule can't be empty or have a space in what is typed")
                    if (result.isEmpty()) throw PackException("the rule “$typed” turns into nothing")
                    if (typed.length > MAX_LENGTH || result.length > MAX_LENGTH) throw PackException("the rule “${typed.take(MAX_LENGTH)}” is too long")
                    result
                },
            )
        }
    }
}
