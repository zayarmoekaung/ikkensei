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
    /** Commit anything still composing, e.g. when the field loses focus or the layout changes. */
    fun finish(ic: InputConnection?)
}

object EngineRegistry {
    private val engines: Map<String, () -> InputEngine> = mapOf(
        "direct" to ::DirectEngine,
        "burmese" to { BurmeseEngine() },
        // Planned: "my_to_ja", "my_to_zh", "my_to_en" (see docs/PLAN.md, Phase 4)
    )

    fun create(id: String): InputEngine =
        engines[id]?.invoke() ?: error("Unknown engine: $id")
}
