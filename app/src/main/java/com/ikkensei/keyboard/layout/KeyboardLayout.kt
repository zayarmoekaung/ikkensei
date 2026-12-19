package com.ikkensei.keyboard.layout

import kotlin.random.Random

enum class KeyAction { TEXT, BACKSPACE, ENTER, SPACE, SHIFT, LANGUAGE, SYMBOLS, MORE_SYMBOLS, LETTERS, EMOJI }

data class Key(
    val label: String,
    val output: String = label,
    val action: KeyAction = KeyAction.TEXT,
    val weight: Float = 1f,
    /** What a text key shows and types while shift is on. Defaults to uppercase. */
    val shift: String = label.uppercase(),
) {
    fun label(shifted: Boolean) = if (shifted && action == KeyAction.TEXT) shift else label
    fun output(shifted: Boolean) = if (shifted && action == KeyAction.TEXT) shift else output

    /** Identifies the key for its sound. Keys that do the same thing in several layouts share one. */
    val soundId: String get() = if (action == KeyAction.TEXT) "text:$output" else "action:$action"
}

/**
 * One language (or input method) the user can pick. [name] is written in that language and
 * shown on the space bar and in the picker. [engineId] says which InputEngine interprets its keys.
 */
data class KeyboardLayout(
    val id: String,
    val name: String,
    val engineId: String,
    /** Label of the key that leads back here from the symbols pages. */
    val lettersLabel: String,
    val rows: List<List<Key>>,
    /** Types words that it guesses, which is no use for passwords. */
    val guessesWords: Boolean = false,
) {
    /**
     * Every key with its place for themes and sound packs, as in "row2.1": rows count from the top, and
     * columns count only the keys that type a character. Other keys have no place of their own.
     */
    val spots: List<List<Pair<Key, String>>>
        get() = rows.mapIndexed { i, row ->
            var column = 0
            row.map { key -> key to if (key.action == KeyAction.TEXT) "row${i + 1}.${++column}" else "" }
        }

    /**
     * Moves every key that types a character to a random place. Digits and signs mix with the letters,
     * so that not even the row gives a hint. Space, enter, shift and the like stay where they are.
     */
    fun shuffled(random: Random): KeyboardLayout {
        val keys = rows.flatten().filter { it.action == KeyAction.TEXT }.shuffled(random).iterator()
        return copy(rows = rows.map { row -> row.map { if (it.action == KeyAction.TEXT) keys.next() else it } })
    }
}

private fun chars(s: String) = s.split(" ").map { Key(it) }

private fun chars(s: String, shifted: String): List<Key> {
    val base = s.split(" ")
    val shift = shifted.split(" ")
    require(base.size == shift.size) { "Every key needs a shifted character: $s / $shifted" }
    return base.zip(shift) { b, sh -> Key(b, shift = sh) }
}

object Layouts {
    private val shiftKey = Key("⇧", action = KeyAction.SHIFT, weight = 1.5f)
    private val backspaceKey = Key("⌫", action = KeyAction.BACKSPACE, weight = 1.5f)

    private val symbolsKey = Key("?123", action = KeyAction.SYMBOLS, weight = 1.5f)

    /** [modeKey] switches between letters and symbols; [comma] and [stop] sit either side of space. */
    private fun bottomRow(modeKey: Key, comma: Key, stop: Key) = listOf(
        modeKey,
        Key("🌐", action = KeyAction.LANGUAGE, weight = 1.1f),
        Key("☺", action = KeyAction.EMOJI, weight = 1.1f),
        comma,
        Key("", " ", KeyAction.SPACE, weight = 2.8f), // labelled with the language name
        stop,
        Key("⏎", action = KeyAction.ENTER, weight = 1.5f),
    )

    val english = KeyboardLayout(
        id = "en_qwerty",
        name = "English",
        engineId = "direct",
        lettersLabel = "ABC",
        rows = listOf(
            chars("1 2 3 4 5 6 7 8 9 0"),
            chars("q w e r t y u i o p"),
            chars("a s d f g h j k l"),
            listOf(shiftKey) + chars("z x c v b n m") + backspaceKey,
            bottomRow(symbolsKey, comma = Key(",", shift = "!"), stop = Key(".", shift = "?")),
        ),
    )

    // Follows the common Myanmar Unicode keyboard arrangement, adapted to a phone-sized grid.
    // Still a draft: the final layout is a Phase 2 design task in docs/PLAN.md.
    val burmese = KeyboardLayout(
        id = "my_basic",
        name = "မြန်မာ",
        engineId = "burmese",
        lettersLabel = "ကခဂ",
        rows = listOf(
            chars("၁ ၂ ၃ ၄ ၅ ၆ ၇ ၈ ၉ ၀", shifted = "ဍ ဎ ဋ ၏ ဩ ဪ ရ * ( )"),
            chars("ဆ တ န မ အ ပ က င သ စ ဟ", shifted = "ဈ ဝ ဣ ၎င်း ဤ ၌ ဥ ၍ ဿ ဏ ဧ"),
            chars("ေ ျ ိ ် ါ ့ ြ ု ူ း", shifted = "ဗ ှ ီ ္ ွ ံ ဲ ဒ ဓ ဂ"),
            listOf(shiftKey) + chars("ဖ ထ ခ လ ဘ ည ာ", shifted = "ဇ ဌ ဃ ဠ ယ ဉ ဦ") + backspaceKey,
            bottomRow(symbolsKey, comma = Key("၊", shift = "!"), stop = Key("။", shift = "?")),
        ),
    )

    /** English by sound in Burmese letters. */
    val burmeseEnglish = spelledBySound("my_en", "ဘားဂလစ်ရှ်", "burmese_english", Key(",", shift = "!"), Key(".", shift = "?"))

    /** Japanese by sound in Burmese letters. */
    val burmeseJapanese = spelledBySound("my_ja", "ဘားခနာ かな", "burmese_japanese", Key("、", shift = "！"), Key("。", shift = "？"))

    /** Chinese by sound in Burmese letters. */
    val burmeseChinese = spelledBySound("my_zh", "ဘားယင်း 拼音", "burmese_chinese", Key("，", shift = "！"), Key("。", shift = "？"))

    /**
     * A layout from four rows that type text. Shift, delete and the bottom row are added.
     * @param letters label of the key that leads back here from the symbols pages
     */
    fun custom(
        id: String, name: String, engineId: String, letters: String, rows: List<List<Key>>, comma: Key, stop: Key, guessesWords: Boolean,
    ): KeyboardLayout {
        // Long rows need their width for the letters
        val edge = if (rows.last().size > 8) 1.1f else 1.5f
        return KeyboardLayout(
            id, name, engineId, letters,
            rows.dropLast(1) +
                listOf(listOf(shiftKey.copy(weight = edge)) + rows.last() + backspaceKey.copy(weight = edge)) +
                listOf(bottomRow(symbolsKey, comma, stop)),
            guessesWords,
        )
    }

    /** The Burmese keys, with 0-9 and another language's punctuation. */
    fun spelledBySound(id: String, name: String, engineId: String, comma: Key, stop: Key) = burmese.copy(
        id = id,
        name = name,
        engineId = engineId,
        guessesWords = true,
        rows = burmese.rows.map { row ->
            row.map { key ->
                when {
                    key.action != KeyAction.TEXT -> key
                    key.label == "၊" -> comma
                    key.label == "။" -> stop
                    key.label in "၀".."၉" -> Key(('0' + (key.label[0] - '၀')).toString(), shift = key.shift)
                    else -> key
                }
            }
        },
    )

    /**
     * The two symbols pages, shared by every language. They keep the [language]'s name and engine,
     * and have 0-9 so that languages with their own digits can still type these.
     */
    fun symbols(language: KeyboardLayout, more: Boolean = false): KeyboardLayout {
        val pageKey = Key(if (more) "?123" else "=\\<", action = if (more) KeyAction.SYMBOLS else KeyAction.MORE_SYMBOLS, weight = 1.5f)
        val rows = if (more) {
            listOf(
                chars("| ^ ` ° • … – — § ¶"),
                chars("€ £ ¥ ¢ ฿ ₹ ₩ © ® ™"),
                chars("× ÷ ± ≠ ≈ ≤ ≥ ∞ √ π"),
                listOf(pageKey) + chars("“ ” ‘ ’ « » ¿") + backspaceKey,
            )
        } else {
            listOf(
                chars("1 2 3 4 5 6 7 8 9 0"),
                chars("@ # $ % & - + ( ) /"),
                chars("* \" ' : ; ! ? _ = ~"),
                listOf(pageKey) + chars("[ ] { } < > \\") + backspaceKey,
            )
        }
        val lettersKey = Key(language.lettersLabel, action = KeyAction.LETTERS, weight = 1.5f)
        return language.copy(rows = rows + listOf(bottomRow(lettersKey, comma = Key(","), stop = Key("."))))
    }

    /**
     * Every built-in language, in picker order. Add new ones here; the first is the default.
     * Those that the user added come after them, see LanguagePacks.
     */
    val all = listOf(burmese, english, burmeseEnglish, burmeseJapanese, burmeseChinese)
}
