package com.ikkensei.keyboard.theme

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import org.json.JSONException
import org.json.JSONObject

/** A key's name in themes: the character it types, or what it does, as in "enter". */
val Key.themeName: String get() = if (action == KeyAction.TEXT) output else action.themeName

private val KeyAction.themeName get() = if (this == KeyAction.LETTERS) "abc" else name.lowercase() // "letters" is a group

/**
 * How the keyboard looks and sounds. The format is in docs/THEMES.md.
 *
 * @param soundPack id of a pack in SoundPacks, for keys whose style has no sound
 * @param styles by what they are for: [ALL], [LETTERS], [SPECIAL], a row ("row2"), a place ("row2.1")
 *   or a key's [themeName]. [BACKGROUND] is what is behind the keys.
 */
data class Theme(
    val name: String,
    val description: String? = null,
    val soundPack: String? = null,
    val styles: Map<String, KeyStyle> = emptyMap(),
) {
    val background: KeyStyle get() = this[BACKGROUND]

    operator fun get(target: String) = styles[target] ?: KeyStyle()

    /**
     * Everything the theme says about [key]. The narrower a style is, the more it counts.
     * @param spot where the key is, as in "row2.1", or "" for keys that don't type a character. See SoundPack.assignmentFor.
     * @param anonymous leaves out what is only for this character, which could tell someone which key is which
     */
    fun style(key: Key, spot: String, anonymous: Boolean = false): KeyStyle {
        val isLetter = key.action == KeyAction.TEXT
        return listOfNotNull(
            ALL,
            if (isLetter) LETTERS else SPECIAL,
            spot.substringBefore('.').ifEmpty { null },
            spot.ifEmpty { null },
            if (isLetter && anonymous) null else key.themeName,
        ).fold(KeyStyle()) { wider, name -> styles[name]?.over(wider) ?: wider }
    }

    /**
     * Sets [part] for each of [targets], or leaves it to wider styles if [value] is null.
     * Setting it for a group wins over what single keys in it had, so that the change shows on all of them.
     */
    fun <T : Any> with(targets: Collection<String>, part: Part<T>, value: T?): Theme {
        val changed = LinkedHashMap(styles)
        styles.forEach { (name, style) -> if (targets.any { isWider(it, name) }) changed[name] = style.with(part, null) }
        targets.forEach { changed[it] = (changed[it] ?: KeyStyle()).with(part, value) }
        return copy(styles = changed.filterValues { !it.isEmpty })
    }

    /** Makes [targets] look like the keys around them again. */
    fun without(targets: Collection<String>) =
        copy(styles = styles.filterKeys { name -> name !in targets && targets.none { isWider(it, name) } })

    fun mapStyles(change: (KeyStyle) -> KeyStyle) = copy(styles = styles.mapValues { change(it.value) }.filterValues { !it.isEmpty })

    /** Every value of [part] that is used anywhere. */
    fun <T : Any> all(part: Part<T>): Set<T> = styles.values.mapNotNullTo(LinkedHashSet()) { it[part] }

    fun toJson(): JSONObject = JSONObject().apply {
        put("type", TYPE)
        put("name", name)
        description?.let { put("description", it) }
        soundPack?.let { put("sound_pack", it) }
        val keys = JSONObject()
        styles.forEach { (target, style) -> if (target == BACKGROUND) put(BACKGROUND, style.toJson()) else keys.put(target, style.toJson()) }
        put("keys", keys)
    }

    companion object {
        const val TYPE = "theme"
        const val ALL = "default"
        const val LETTERS = "letters"
        const val SPECIAL = "special"
        const val BACKGROUND = "background"
        const val MAX_NAME_LENGTH = 40
        private const val MAX_DESCRIPTION_LENGTH = 80
        private const val MAX_STYLES = 1000
        private val SPOT = Regex("row\\d+(\\.\\d+)?")

        /** Names of the keys that don't type a character. */
        private val ACTIONS = KeyAction.entries.filter { it != KeyAction.TEXT }.map { it.themeName }

        private fun isWider(group: String, name: String) = when (group) {
            ALL -> name != ALL && name != BACKGROUND
            SPECIAL -> name in ACTIONS
            LETTERS -> name !in ACTIONS && name !in listOf(ALL, SPECIAL, LETTERS, BACKGROUND)
            else -> false
        }

        @Throws(PackException::class)
        fun parse(json: String): Theme = try {
            parse(JSONObject(json))
        } catch (e: JSONException) {
            throw PackException("${PackArchive.MANIFEST} isn't written correctly", e)
        }

        private fun parse(json: JSONObject): Theme {
            if (json.optString("type") != TYPE) {
                throw PackException(
                    when {
                        json.has("sounds") -> "it's a sound pack. Import it in a theme's sounds"
                        json.has("rows") || json.has("keys_like") -> "it's a language pack. Add it under Your languages"
                        else -> "it isn't a theme. Its ${PackArchive.MANIFEST} needs \"type\": \"theme\""
                    },
                )
            }
            val name = json.optString("name").trim().take(MAX_NAME_LENGTH)
            if (name.isEmpty()) throw PackException("the theme has no name")
            val keys = json.optJSONObject("keys") ?: JSONObject()
            if (keys.length() > MAX_STYLES) throw PackException("it has styles for more than $MAX_STYLES keys")
            val styles = LinkedHashMap<String, KeyStyle>()
            json.optJSONObject(BACKGROUND)?.let { styles[BACKGROUND] = KeyStyle.parse(it, BACKGROUND) }
            for (target in keys.keys()) {
                if (target == BACKGROUND) throw PackException("“$BACKGROUND” belongs beside “keys”, not in it")
                if (target.startsWith("row") && target.length > 3 && !SPOT.matches(target)) {
                    throw PackException("“$target” isn't a place. Write row2 or row2.1")
                }
                styles[target] = KeyStyle.parse(keys.getJSONObject(target), target)
            }
            return Theme(
                name = name,
                description = json.optString("description").trim().take(MAX_DESCRIPTION_LENGTH).ifEmpty { null },
                soundPack = json.optString("sound_pack").trim().ifEmpty { null },
                styles = styles.filterValues { !it.isEmpty },
            )
        }
    }
}
