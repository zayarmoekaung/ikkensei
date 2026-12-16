package com.ikkensei.keyboard.ime

import android.content.Intent
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import com.ikkensei.keyboard.media.ImageSender
import com.ikkensei.keyboard.media.MediaKind
import com.ikkensei.keyboard.media.RecentEmoji
import com.ikkensei.keyboard.settings.KeyboardSettings
import com.ikkensei.keyboard.settings.SettingsActivity
import com.ikkensei.keyboard.sound.InstalledPack
import com.ikkensei.keyboard.sound.KeySounds
import com.ikkensei.keyboard.sound.SoundPacks
import java.io.File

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

    private var inPasswordField = false
    private var sounds: KeySounds? = null
    private var soundPack: InstalledPack? = null

    private val settings by lazy { KeyboardSettings(this) }
    private val recentEmoji by lazy { RecentEmoji(this) }
    private val imageSender by lazy { ImageSender(this) }
    private var mediaTab = MediaTab.EMOJI

    /** Applies a changed setting at once, even while the keyboard is showing. Must stay referenced: prefs hold it weakly. */
    private val onSettingChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != KeyboardSettings.CURRENT_LANGUAGE && key != KeyboardSettings.PREVIOUS_LANGUAGE) {
            // Several changes can arrive together, so reload once after all of them
            handler.removeCallbacks(reload)
            handler.post(reload)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val reload = Runnable {
        engine.finish(currentInputConnection)
        loadSettings()
        setInputView(onCreateInputView())
    }

    override fun onCreate() {
        super.onCreate()
        loadSettings()
        settings.prefs.registerOnSharedPreferenceChangeListener(onSettingChanged)
    }

    override fun onDestroy() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(onSettingChanged)
        handler.removeCallbacks(reload)
        sounds?.close()
        super.onDestroy()
    }

    private fun loadSettings() {
        languages = LanguageSwitcher(
            settings.languages,
            currentId = settings.prefs.getString(KeyboardSettings.CURRENT_LANGUAGE, null),
            previousId = settings.prefs.getString(KeyboardSettings.PREVIOUS_LANGUAGE, null),
        )
        engine = createEngine()
        sounds?.close()
        soundPack = if (settings.sound) settings.soundPack?.let(SoundPacks(this)::find) else null
        sounds = if (settings.sound) {
            KeySounds(this, settings.keySounds, settings.defaultKeySound, soundPack, hideKeys = { inPasswordField })
        } else {
            null
        }
    }

    private fun createEngine() = EngineRegistry.create(languages.current.engineId, settings.engineOptions)

    override fun onCreateInputView(): View {
        val style = KeyboardStyle.from(this, settings)
        keyboardView = KeyboardView(this, style, ::onKey, ::showLanguagePicker, sounds, soundPack = soundPack?.pack)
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
        inPasswordField = isPasswordField(attribute.inputType)
        incognito = inPasswordField ||
            (attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        sounds?.stopAll()
        super.onFinishInputView(finishingInput)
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
            KeyAction.EMOJI -> showMedia()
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

    /** Opens the emoji, sticker and meme panel on the tab used last. */
    private fun showMedia() {
        engine.finish(currentInputConnection)
        shift.reset()
        val panel = MediaPanel(this, KeyboardStyle.from(this, settings), languages.current.lettersLabel, mediaActions)
        keyboardView.showPanel(panel, languages.current)
        panel.open(mediaTab)
    }

    private val mediaActions = object : MediaPanel.Actions {
        override val recentEmoji get() = this@IkkenseiImeService.recentEmoji.all

        override fun onEmoji(emoji: String) {
            val ic = currentInputConnection ?: return
            ic.commitText(emoji, 1)
            if (!incognito) this@IkkenseiImeService.recentEmoji.add(emoji)
        }

        override fun onImage(image: File, kind: MediaKind): Boolean {
            val ic = currentInputConnection ?: return false
            return imageSender.insert(image, kind, ic, currentInputEditorInfo)
        }

        override fun onShare(image: File) = imageSender.share(image, currentInputEditorInfo.packageName)

        override fun onBackspace() {
            currentInputConnection?.let(engine::onBackspace)
        }

        override fun onLetters() = showPage(languages.current)

        override fun onManage(kind: MediaKind) {
            requestHideSelf(0)
            startActivity(
                Intent(this@IkkenseiImeService, SettingsActivity::class.java)
                    .putExtra(SettingsActivity.EXTRA_COLLECTION, kind.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }

        override fun onTabChanged(tab: MediaTab) {
            mediaTab = tab
        }

        override fun tapFeedback(view: View) = keyboardView.tapFeedback(view)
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
