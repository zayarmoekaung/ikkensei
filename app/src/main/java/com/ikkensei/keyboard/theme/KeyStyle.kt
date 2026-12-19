package com.ikkensei.keyboard.theme

import com.ikkensei.keyboard.pack.PackException
import org.json.JSONObject

enum class KeyFont { NORMAL, BOLD, SERIF, MONO, HANDWRITING }

/** One thing about a key that a theme can set, and how it is written in a pack.json. */
class Part<T : Any> private constructor(val id: String, val read: (Any) -> T?, val write: (T) -> Any, val expected: String) {
    companion object {
        /** Says that there is none, where one would otherwise come from a wider style. */
        const val NO_COLOR = 0
        const val NO_TEXTURE = "none"

        val COLOR = color("color")

        /** The color at the bottom, for a gradient. */
        val COLOR2 = color("color2")
        val TEXT = color("text")
        val BORDER = color("border")
        val BORDER_WIDTH = number("border_width", 0..6)
        val GLOW = color("glow")

        /** How far the key stands out, in dp. It sinks in when pressed. */
        val DEPTH = number("depth", 0..8)
        val SHAPE = choice<KeyShape>("shape")

        /** A name from [Textures], or the id of a picture in ThemePictures. */
        val TEXTURE = text("texture")
        val STRENGTH = number("texture_strength", 0..100)
        val FONT = choice<KeyFont>("font")

        // Percentages of the usual size
        val TEXT_SIZE = number("text_size", 50..150)
        val WIDTH = number("width", 50..200)
        val HEIGHT = number("height", 60..150)

        /** Id of a sound in SoundLibrary. */
        val SOUND = text("sound")

        val ALL: List<Part<*>> = listOf(
            COLOR, COLOR2, TEXT, BORDER, BORDER_WIDTH, GLOW, DEPTH, SHAPE, TEXTURE, STRENGTH, FONT, TEXT_SIZE, WIDTH, HEIGHT, SOUND,
        )

        private fun color(id: String) = Part(id, { parseColor(it.toString()) }, ::writeColor, "a color like #FF8800, or none")

        private fun number(id: String, range: IntRange) =
            Part<Int>(id, { (it as? Number)?.toInt()?.takeIf(range::contains) }, { it }, "a number from ${range.first} to ${range.last}")

        private fun text(id: String) = Part<String>(id, { (it as? String)?.trim()?.ifEmpty { null } }, { it }, "a name")

        private inline fun <reified E : Enum<E>> choice(id: String): Part<E> {
            val names = enumValues<E>().associateBy { it.name.lowercase() }
            return Part(id, { names[it.toString()] }, { it.name.lowercase() }, names.keys.joinToString(prefix = "one of: "))
        }

        fun parseColor(text: String): Int? {
            if (text == "none") return NO_COLOR
            val digits = text.removePrefix("#")
            if (digits == text || digits.any { it.digitToIntOrNull(16) == null }) return null
            return when (digits.length) {
                6 -> (0xFF000000 or digits.toLong(16)).toInt()
                8 -> digits.toLong(16).toInt()
                else -> null
            }
        }

        fun writeColor(color: Int): String = when {
            color == NO_COLOR -> "none"
            color ushr 24 == 0xFF -> "#" + hex(color, 8).drop(2)
            else -> "#" + hex(color, 8)
        }

        /** Not String.format, which would use the digits of the phone's language. */
        private fun hex(value: Int, length: Int) = value.toUInt().toString(16).uppercase().padStart(length, '0')
    }
}

/** What a theme says about some keys. Anything it leaves out comes from a wider style, see [Theme.style]. */
data class KeyStyle(private val values: Map<Part<*>, Any> = emptyMap()) {
    val isEmpty get() = values.isEmpty()

    @Suppress("UNCHECKED_CAST") // [with] and [parse] only add values of the part's own type
    operator fun <T : Any> get(part: Part<T>): T? = values[part] as T?

    /** Sets [part], or leaves it to a wider style again if [value] is null. */
    fun <T : Any> with(part: Part<T>, value: T?) = KeyStyle(if (value == null) values - part else values + (part to value))

    fun over(wider: KeyStyle) = KeyStyle(wider.values + values)

    fun toJson() = JSONObject().also { json -> Part.ALL.forEach { write(it, json) } }

    private fun <T : Any> write(part: Part<T>, json: JSONObject) {
        this[part]?.let { json.put(part.id, part.write(it)) }
    }

    companion object {
        fun parse(json: JSONObject, where: String) = KeyStyle(
            Part.ALL.filter { json.has(it.id) }.associateWith { part ->
                part.read(json.get(part.id)) ?: throw PackException("“${part.id}” of “$where” has to be ${part.expected}")
            },
        )
    }
}
