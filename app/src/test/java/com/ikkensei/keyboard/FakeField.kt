package com.ikkensei.keyboard

import android.view.inputmethod.InputConnection
import java.lang.reflect.Proxy

/** Just enough of a text field for the engines, with the cursor always at the end. */
class FakeField {
    val text = StringBuilder()

    /** How much of the end of [text] is still being composed */
    var composing = 0
        private set

    fun clear() {
        text.setLength(0)
        composing = 0
    }

    val connection = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(InputConnection::class.java),
    ) { _, method, args ->
        when (method.name) {
            "commitText", "setComposingText" -> {
                text.setLength(text.length - composing)
                text.append(args[0])
                composing = if (method.name == "setComposingText") (args[0] as CharSequence).length else 0
                true
            }
            "finishComposingText" -> { composing = 0; true }
            "getTextBeforeCursor" -> text.takeLast(args[0] as Int)
            "getSelectedText" -> null
            "deleteSurroundingText", "deleteSurroundingTextInCodePoints" ->
                { text.setLength(maxOf(0, text.length - args[0] as Int)); true }
            "beginBatchEdit", "endBatchEdit" -> true
            else -> error("Unexpected call: ${method.name}")
        }
    } as InputConnection
}
