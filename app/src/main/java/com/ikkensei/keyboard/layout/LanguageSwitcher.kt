package com.ikkensei.keyboard.layout

/**
 * Remembers the current and the previously used language.
 * A tap on the language key toggles between those two however many languages exist;
 * the full list is in the picker (hold the key).
 */
class LanguageSwitcher(
    val languages: List<KeyboardLayout>,
    currentId: String? = null,
    previousId: String? = null,
) {
    var current: KeyboardLayout = languages.find { it.id == currentId } ?: languages.first()
        private set
    var previous: KeyboardLayout? = languages.find { it.id == previousId && it != current }
        private set

    fun select(language: KeyboardLayout) {
        if (language == current) return
        previous = current
        current = language
    }

    fun toggle() {
        select(previous ?: languages[(languages.indexOf(current) + 1) % languages.size])
    }
}
