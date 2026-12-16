package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection

/** Commits keys as-is. Used for English/Latin and symbols. */
class DirectEngine : InputEngine {
    override val id = "direct"

    override fun onText(text: String, ic: InputConnection) {
        ic.commitText(text, 1)
    }

    override fun onBackspace(ic: InputConnection) = deleteBackward(ic)

    override fun finish(ic: InputConnection?) = Unit
}

internal fun deleteBackward(ic: InputConnection) {
    val selected = ic.getSelectedText(0)
    if (!selected.isNullOrEmpty()) {
        ic.commitText("", 1)
    } else {
        val emoji = EmojiClusters.lengthAtEnd(ic.getTextBeforeCursor(EmojiClusters.LOOK_BEHIND, 0) ?: "")
        if (emoji > 0) ic.deleteSurroundingText(emoji, 0) else ic.deleteSurroundingTextInCodePoints(1, 0)
    }
}
