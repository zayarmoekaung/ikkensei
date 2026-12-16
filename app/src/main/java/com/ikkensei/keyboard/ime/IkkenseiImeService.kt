package com.ikkensei.keyboard.ime

import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.view.WindowCompat
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.engine.InputEngine
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.LanguageSwitcher
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.layout.ShiftState
import com.ikkensei.keyboard.settings.KeyboardSettings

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

    private val settings by lazy { KeyboardSettings(this) }

    /** Applies a changed setting at once, even while the keyboard is showing. Must stay referenced: prefs hold it weakly. */
    private val onSettingChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != KeyboardSettings.CURRENT_LANGUAGE && key != KeyboardSettings.PREVIOUS_LANGUAGE) {
            engine.finish(currentInputConnection)
            loadSettings()
            setInputView(onCreateInputView())
        }
    }

    override fun onCreate() {
        super.onCreate()
        loadSettings()
        settings.prefs.registerOnSharedPreferenceChangeListener(onSettingChanged)
    }

    override fun onDestroy() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(onSettingChanged)
        super.onDestroy()
    }

    private fun loadSettings() {
        languages = LanguageSwitcher(
            settings.languages,
            currentId = settings.prefs.getString(KeyboardSettings.CURRENT_LANGUAGE, null),
            previousId = settings.prefs.getString(KeyboardSettings.PREVIOUS_LANGUAGE, null),
        )
        engine = createEngine()
    }

    private fun createEngine() = EngineRegistry.create(languages.current.engineId, settings.engineOptions)

    override fun onCreateInputView(): View {
        val style = KeyboardStyle.from(this, settings)
        keyboardView = KeyboardView(this, style, ::onKey, onLanguageKeyHeld = ::showLanguagePicker)
        window.window?.let { styleNavigationBar(it, style) }
        showPage(languages.current)
        return keyboardView
    }

    private fun styleNavigationBar(window: Window, style: KeyboardStyle) {
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !style.dark
        // Android 15+ draws the keyboard behind the bar and ignores this colour
        @Suppress("DEPRECATION")
        window.navigationBarColor = style.colors.background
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
        engine = createEngine()
        settings.prefs.edit()
            .putString(KeyboardSettings.CURRENT_LANGUAGE, languages.current.id)
            .putString(KeyboardSettings.PREVIOUS_LANGUAGE, languages.previous?.id)
            .apply()
        showPage(languages.current)
    }
}
