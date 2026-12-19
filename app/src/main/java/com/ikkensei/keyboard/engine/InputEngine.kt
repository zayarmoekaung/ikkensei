package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/**
 * Turns key presses into text. Every script or input method (Burmese, Latin,
 * and later Burmese->Japanese / Burmese->Chinese / Burmese->English transliteration)
 * is one engine, so new ones plug in without touching the keyboard UI.
 *
 * Engines run fully on-device. They must never do network I/O.
 */
interface InputEngine {
    val id: String
    fun onText(text: String, ic: InputConnection)
    fun onBackspace(ic: InputConnection)

    /** For engines that guess whole words: whether they ever have [suggestions], and the current ones, best first. */
    val hasSuggestions: Boolean get() = false
    val suggestions: List<String> get() = emptyList()

    /** The user tapped one of the [suggestions]. */
    fun pick(suggestion: String, ic: InputConnection) = Unit

    /** The text or the cursor changed, by the engine itself or by the app or user. */
    fun onTextChanged(ic: InputConnection) = Unit

    /** Commit anything still composing, e.g. when the field loses focus or the layout changes. */
    fun finish(ic: InputConnection?)
}

/**
 * Typing settings that engines care about.
 * @param packEngine finds the engine of a language the user added, see LanguagePacks
 */
data class EngineOptions(val stackOnDoubleSpace: Boolean = true, val packEngine: (String) -> InputEngine? = { null })

object EngineRegistry {
    private val engines: Map<String, (EngineOptions) -> InputEngine> = mapOf(
        "direct" to { _ -> DirectEngine() },
        "burmese" to { options -> BurmeseEngine(options.stackOnDoubleSpace) },
        BurmeseEnglishEngine.ID to { _ ->
            EnglishSounds.prepare()
            BurmeseEnglishEngine()
        },
        BurmeseJapaneseEngine.ID to { _ ->
            JapaneseWords.prepare()
            BurmeseJapaneseEngine()
        },
        BurmeseChineseEngine.ID to { _ ->
            ChineseWords.prepare()
            BurmeseChineseEngine()
        },
    )

    /** The language of an engine may have been removed since a key recording was made. Its keys are then typed as they are. */
    fun create(id: String, options: EngineOptions): InputEngine =
        engines[id]?.invoke(options) ?: options.packEngine(id) ?: DirectEngine()
}
