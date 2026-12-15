package com.ikkensei.keyboard.ime

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.engine.InputEngine
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.Layouts

class IkkenseiImeService : InputMethodService() {

    private lateinit var keyboardView: KeyboardView
    private var layoutIndex = 0
    private var engine: InputEngine = EngineRegistry.create(Layouts.all[0].engineId)

    /**
     * True for password fields or when the app asks for no personalized learning.
     * Any future learning/history feature MUST check this and store nothing.
     */
    var incognito = false
        private set

    override fun onCreateInputView(): View {
        keyboardView = KeyboardView(this, ::onKey)
        keyboardView.show(Layouts.all[layoutIndex])
        return keyboardView
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        val variation = attribute.inputType and InputType.TYPE_MASK_VARIATION
        incognito = (attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0 ||
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
    }

    override fun onFinishInput() {
        engine.finish(currentInputConnection)
        super.onFinishInput()
    }

    private fun onKey(key: Key) {
        val ic = currentInputConnection ?: return
        when (key.action) {
            KeyAction.TEXT -> {
                val text = if (keyboardView.shifted) key.output.uppercase() else key.output
                engine.onText(text, ic)
                if (keyboardView.shifted) keyboardView.show(Layouts.all[layoutIndex], shift = false)
            }
            KeyAction.SPACE -> engine.onText(" ", ic)
            KeyAction.BACKSPACE -> engine.onBackspace(ic)
            KeyAction.ENTER -> {
                engine.finish(ic)
                val action = currentInputEditorInfo.imeOptions and EditorInfo.IME_MASK_ACTION
                val noEnterAction = (currentInputEditorInfo.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.performEditorAction(action)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                }
            }
            KeyAction.SHIFT -> keyboardView.show(Layouts.all[layoutIndex], shift = !keyboardView.shifted)
            KeyAction.NEXT_LAYOUT -> {
                engine.finish(ic)
                layoutIndex = (layoutIndex + 1) % Layouts.all.size
                engine = EngineRegistry.create(Layouts.all[layoutIndex].engineId)
                keyboardView.show(Layouts.all[layoutIndex])
            }
            KeyAction.NEXT_IME -> {
                engine.finish(ic)
                switchToNextInputMethod(false)
            }
        }
    }
}
