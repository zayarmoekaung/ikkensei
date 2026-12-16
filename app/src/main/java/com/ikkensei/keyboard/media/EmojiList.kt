package com.ikkensei.keyboard.media

import android.content.Context
import android.graphics.Paint
import androidx.core.content.edit

/** @param variants skin tones and genders, starting with [base] itself. Empty if there are none. */
class Emoji(val base: String, val variants: List<String>)

/** Every emoji, in Unicode's order and groups. The file is made by tools/make_emoji.mjs. */
object EmojiList {
    private var loaded: List<List<Emoji>>? = null

    /** Only the emoji this phone can draw. Slow the first time: call it off the main thread. */
    @Synchronized
    fun load(context: Context): List<List<Emoji>> = loaded ?: run {
        val paint = Paint()
        val text = context.assets.open("emoji.txt").bufferedReader().use { it.readText() }
        parse(text).map { group ->
            group.filter { paint.hasGlyph(it.base) }
                .map { emoji -> Emoji(emoji.base, emoji.variants.filter(paint::hasGlyph)) }
        }.also { loaded = it }
    }

    fun parse(text: String): List<List<Emoji>> {
        val groups = mutableListOf<MutableList<Emoji>>()
        text.lineSequence().filter { it.isNotEmpty() }.forEach { line ->
            if (line == "#") {
                groups += mutableListOf<Emoji>()
            } else {
                val parts = line.split('\t')
                groups.last() += Emoji(parts[0], parts.drop(1))
            }
        }
        return groups
    }
}

/** The last emoji used, kept only on this phone. Callers must not [add] anything in incognito fields. */
class RecentEmoji(context: Context) {
    private val prefs = context.getSharedPreferences("recent_emoji", Context.MODE_PRIVATE)

    val all: List<String> get() = prefs.getString(KEY, null)?.split('\t').orEmpty()

    fun add(emoji: String) = prefs.edit { putString(KEY, (listOf(emoji) + (all - emoji)).take(MAX).joinToString("\t")) }

    fun clear() = prefs.edit { clear() }

    private companion object {
        const val KEY = "recent"
        const val MAX = 32
    }
}
