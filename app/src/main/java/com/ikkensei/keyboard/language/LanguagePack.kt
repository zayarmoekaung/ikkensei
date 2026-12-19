package com.ikkensei.keyboard.language

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A language or way of typing that the user added, described by a pack.json. The format is in
 * docs/LANGUAGE_PACKS.md. A pack only holds data, never code, so it can do nothing but type.
 *
 * @param rows four rows of keys, or null to use the Burmese keys
 * @param rules what typed letters turn into, such as "ka" into "か"
 * @param wordsFile the file in the pack with words to suggest
 */
class LanguagePack(
    val name: String,
    val description: String?,
    private val letters: String,
    private val rows: List<List<Key>>?,
    private val comma: Key,
    private val stop: Key,
    val rules: TypingRules,
    val wordsFile: String?,
    val writesSpaces: Boolean,
) {
    val usesBurmeseKeys get() = rows == null

    /** @param id of the installed pack, which is also the id of its engine */
    fun layout(id: String): KeyboardLayout {
        // Letters that turn into something else are no use for passwords
        val composes = wordsFile != null || !rules.isEmpty
        val engine = if (composes) id else if (usesBurmeseKeys) "burmese" else "direct"
        return if (rows == null) Layouts.spelledBySound(id, name, engine, comma, stop).copy(guessesWords = composes)
        else Layouts.custom(id, name, engine, letters, rows, comma, stop, guessesWords = composes)
    }

    companion object {
        private const val MAX_NAME_LENGTH = 24
        private const val MAX_DESCRIPTION_LENGTH = 80
        private const val MAX_LETTERS_LENGTH = 4
        private const val MAX_KEY_LENGTH = 8
        private const val MAX_KEYS = 12
        private const val MAX_KEYS_LAST_ROW = 10
        private const val ROWS = 4
        private val SPACES = Regex("\\s+")

        @Throws(PackException::class)
        fun parse(json: String): LanguagePack = try {
            parse(JSONObject(json))
        } catch (e: JSONException) {
            throw PackException("${PackArchive.MANIFEST} isn't written correctly", e)
        }

        private fun parse(json: JSONObject): LanguagePack {
            if (json.optString("type") == "theme") throw PackException("it's a theme. Import it under Themes")
            if (json.has("sounds")) throw PackException("it's a sound pack. Import it in a theme's sounds")
            val name = json.optString("name").trim().take(MAX_NAME_LENGTH)
            if (name.isEmpty()) throw PackException("the pack has no name")
            val rows = when (val keys = json.optString("keys_like")) {
                "" -> rows(json.optJSONArray("rows") ?: throw PackException("the pack lists no keys"))
                "english" -> Layouts.english.rows.take(ROWS).map { row -> row.filter { it.action == KeyAction.TEXT } }
                "burmese" -> null
                else -> throw PackException("“$keys” isn't a keyboard to copy. Use english or burmese")
            }
            return LanguagePack(
                name = name,
                description = json.optString("description").trim().take(MAX_DESCRIPTION_LENGTH).ifEmpty { null },
                letters = json.optString("letters").trim().ifEmpty { name }.take(MAX_LETTERS_LENGTH),
                rows = rows,
                comma = sign(json, "comma", Key(",", shift = "!")),
                stop = sign(json, "stop", Key(".", shift = "?")),
                rules = TypingRules.parse(json.optJSONObject("rules") ?: JSONObject()),
                wordsFile = json.optString("words").trim().ifEmpty { null },
                writesSpaces = json.optBoolean("spaces", true),
            )
        }

        private fun rows(json: JSONArray): List<List<Key>> {
            val rows = (0 until json.length()).map { i ->
                // Either just the keys, or an object with what they type with shift
                val detail = json.optJSONObject(i) ?: JSONObject().put("keys", json.getString(i))
                keys(detail.getString("keys"), detail.optString("shift"), "row ${i + 1}")
            }
            val all = if (rows.size == ROWS - 1) listOf(Layouts.english.rows[0]) + rows else rows
            if (all.size != ROWS) throw PackException("it has ${rows.size} rows of keys. It needs $ROWS, or ${ROWS - 1} to get 1 to 0 above them")
            all.forEachIndexed { i, row ->
                val most = if (i == ROWS - 1) MAX_KEYS_LAST_ROW else MAX_KEYS
                if (row.size > most) throw PackException("row ${i + 1 - (ROWS - rows.size)} has ${row.size} keys. There is room for $most")
            }
            return all
        }

        private fun keys(plain: String, shifted: String, where: String): List<Key> {
            val keys = split(plain, where)
            if (keys.isEmpty()) throw PackException("$where has no keys")
            if (shifted.isBlank()) return keys.map { Key(it) }
            val shift = split(shifted, where)
            if (shift.size != keys.size) throw PackException("$where has ${keys.size} keys, but ${shift.size} with shift")
            return keys.zip(shift) { key, other -> Key(key, shift = other) }
        }

        private fun split(keys: String, where: String) = keys.trim().split(SPACES).filter { it.isNotEmpty() }.onEach {
            if (it.length > MAX_KEY_LENGTH) throw PackException("“$it” in $where is too long for a key. Put spaces between keys")
        }

        /** A key beside space: what it types, and after a space what it types with shift. */
        private fun sign(json: JSONObject, name: String, usual: Key): Key {
            val keys = split(json.optString(name), name)
            return if (keys.isEmpty()) usual else Key(keys[0], shift = keys.getOrElse(1) { keys[0] })
        }
    }
}
