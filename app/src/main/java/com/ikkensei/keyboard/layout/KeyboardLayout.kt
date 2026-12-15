package com.ikkensei.keyboard.layout

enum class KeyAction { TEXT, BACKSPACE, ENTER, SPACE, SHIFT, NEXT_LAYOUT, NEXT_IME }

data class Key(
    val label: String,
    val output: String = label,
    val action: KeyAction = KeyAction.TEXT,
    val weight: Float = 1f,
)

/** A keyboard page. [engineId] says which InputEngine interprets its keys. */
data class KeyboardLayout(
    val id: String,
    val engineId: String,
    val rows: List<List<Key>>,
)

private fun chars(s: String) = s.split(" ").map { Key(it) }

object Layouts {
    private val bottomRow = listOf(
        Key("🌐", action = KeyAction.NEXT_IME, weight = 1.2f),
        Key("ABC/မြန်", action = KeyAction.NEXT_LAYOUT, weight = 1.6f),
        Key("space", " ", KeyAction.SPACE, weight = 4.5f),
        Key("⏎", action = KeyAction.ENTER, weight = 1.7f),
    )

    val english = KeyboardLayout(
        id = "en_qwerty",
        engineId = "direct",
        rows = listOf(
            chars("1 2 3 4 5 6 7 8 9 0"),
            chars("q w e r t y u i o p"),
            chars("a s d f g h j k l"),
            listOf(Key("⇧", action = KeyAction.SHIFT, weight = 1.5f)) + chars("z x c v b n m") +
                Key("⌫", action = KeyAction.BACKSPACE, weight = 1.5f),
            bottomRow,
        ),
    )

    // First-draft Burmese (Unicode) layout. The final layout is a Phase 2 design task in docs/PLAN.md.
    val burmese = KeyboardLayout(
        id = "my_basic",
        engineId = "burmese",
        rows = listOf(
            chars("၁ ၂ ၃ ၄ ၅ ၆ ၇ ၈ ၉ ၀"),
            chars("ဆ တ န မ အ ပ က င သ စ"),
            chars("ေ ျ ိ ် ါ ့ ြ ု ူ း"),
            listOf(Key("ဟ")) + chars("ဖ ထ ခ လ ဘ ည ာ ွ") +
                Key("⌫", action = KeyAction.BACKSPACE, weight = 1.5f),
            bottomRow.dropLast(1) + Key("။") + bottomRow.last(),
        ),
    )

    val all = listOf(burmese, english)
}
