package com.ikkensei.keyboard.engine

import android.os.Bundle
import android.os.Handler
import android.view.KeyEvent
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo

/** A small text field in memory with the cursor at its end, so that one engine can type into another. */
internal class TextBuffer : InputConnection {
    private val text = StringBuilder()

    override fun toString() = text.toString()

    val isEmpty get() = text.isEmpty()

    fun clear() = text.setLength(0)

    override fun commitText(text: CharSequence, newCursorPosition: Int) = true.also { this.text.append(text) }
    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = text.takeLast(n)
    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int) =
        true.also { text.setLength(maxOf(0, text.length - beforeLength)) }

    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int) = true.also {
        repeat(beforeLength) { if (text.isNotEmpty()) text.setLength(text.offsetByCodePoints(text.length, -1)) }
    }

    override fun beginBatchEdit() = true
    override fun endBatchEdit() = true

    // Engines don't use the rest
    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = ""
    override fun getSelectedText(flags: Int): CharSequence? = null
    override fun getCursorCapsMode(reqModes: Int) = 0
    override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? = null
    override fun setComposingText(text: CharSequence?, newCursorPosition: Int) = false
    override fun setComposingRegion(start: Int, end: Int) = false
    override fun finishComposingText() = true
    override fun commitCompletion(text: CompletionInfo?) = false
    override fun commitCorrection(correctionInfo: CorrectionInfo?) = false
    override fun setSelection(start: Int, end: Int) = false
    override fun performEditorAction(editorAction: Int) = false
    override fun performContextMenuAction(id: Int) = false
    override fun sendKeyEvent(event: KeyEvent?) = false
    override fun clearMetaKeyStates(states: Int) = false
    override fun reportFullscreenMode(enabled: Boolean) = false
    override fun performPrivateCommand(action: String?, data: Bundle?) = false
    override fun requestCursorUpdates(cursorUpdateMode: Int) = false
    override fun getHandler(): Handler? = null
    override fun closeConnection() = Unit
    override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?) = false
}
