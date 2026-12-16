package com.ikkensei.keyboard.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.engine.InputEngine
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.LanguageSwitcher
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.layout.ShiftState

class IkkenseiImeService : InputMethodService() {

    private lateinit var keyboardView: KeyboardView
    private lateinit var languages: LanguageSwitcher
    private lateinit var engine: InputEngine
    private val shift = ShiftState(ViewConfiguration.getDoubleTapTimeout().toLong())

    /**
     * True for password fields or when the app asks for no personalized learning.
     * Any future learning/history feature MUST check this and store nothing.
     */
    var incognito = false
        private set

    private val prefs by lazy { getSharedPreferences("keyboard", Context.MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        languages = LanguageSwitcher(
            Layouts.all,
            currentId = prefs.getString(PREF_LANGUAGE, null),
            previousId = prefs.getString(PREF_PREVIOUS_LANGUAGE, null),
        )
        engine = EngineRegistry.create(languages.current.engineId)
    }

    override fun onCreateInputView(): View {
        keyboardView = KeyboardView(this, ::onKey, onLanguageKeyHeld = ::showLanguagePicker)
        showPage(languages.current)
        return keyboardView
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        // Never reopen on a picker left open in another field
        if (!restarting) showPage(languages.current)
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
                engine.onText(key.output(shift.mode != ShiftMode.OFF), ic)
                if (shift.consume()) keyboardView.show(languages.current)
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
            KeyAction.SHIFT -> {
                shift.press(SystemClock.uptimeMillis())
                keyboardView.show(languages.current, shift.mode)
            }
            KeyAction.SYMBOLS -> showPage(Layouts.symbols(languages.current))
            KeyAction.MORE_SYMBOLS -> showPage(Layouts.symbols(languages.current, more = true))
            KeyAction.LETTERS -> showPage(languages.current)
            KeyAction.LANGUAGE -> changeLanguage { toggle() }
        }
    }

    /** Opens a page with shift off. */
    private fun showPage(page: KeyboardLayout) {
        shift.reset()
        keyboardView.show(page)
    }

    private fun showLanguagePicker() {
        keyboardView.showLanguages(
            languages = languages.languages,
            current = languages.current,
            onPick = { picked: KeyboardLayout -> changeLanguage { select(picked) } },
            onOtherKeyboards = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
            onClose = { showPage(languages.current) },
        )
    }

    private fun changeLanguage(change: LanguageSwitcher.() -> Unit) {
        engine.finish(currentInputConnection)
        languages.change()
        engine = EngineRegistry.create(languages.current.engineId)
        prefs.edit()
            .putString(PREF_LANGUAGE, languages.current.id)
            .putString(PREF_PREVIOUS_LANGUAGE, languages.previous?.id)
            .apply()
        showPage(languages.current)
    }

    private companion object {
        const val PREF_LANGUAGE = "language"
        const val PREF_PREVIOUS_LANGUAGE = "previous_language"
    }
}
