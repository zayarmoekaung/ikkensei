package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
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
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.engine.InputEngine
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.LanguageSwitcher
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.layout.ShiftState
import com.ikkensei.keyboard.launchpad.LaunchItem
import com.ikkensei.keyboard.launchpad.LaunchKind
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.launchpad.PhraseCapture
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
    private lateinit var frame: KeyboardFrame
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

    private val launchPad by lazy { LaunchPad(this) }
    private var launchPadView: LaunchPadView? = null
    private var launchPadSounds: KeySounds? = null
    private var loadedLaunchPadSounds = emptyMap<String, String>()

    /** Waiting for the user to choose its button on the launch pad. */
    private var itemToPlace: LaunchItem? = null

    private val onLaunchPadChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        loadLaunchPadSounds()
        if (::frame.isInitialized) showLaunchPad()
    }

    /** The buttons on the toolbar. A new tool only needs an entry here. */
    private val tools = listOf(
        Tool(R.drawable.ic_settings, R.string.open_settings) { openSettings() },
        Tool(R.drawable.ic_launch_pad, R.string.launch_pad, isOn = { launchPad.isOpen }) { toggleLaunchPad() },
    )

    /** Applies a changed setting at once, even while the keyboard is showing. Must stay referenced: prefs hold it weakly. */
    private val onSettingChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key !in KeyboardSettings.MEMORY) {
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
        loadLaunchPadSounds()
        settings.prefs.registerOnSharedPreferenceChangeListener(onSettingChanged)
        launchPad.prefs.registerOnSharedPreferenceChangeListener(onLaunchPadChanged)
    }

    override fun onDestroy() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(onSettingChanged)
        launchPad.prefs.unregisterOnSharedPreferenceChangeListener(onLaunchPadChanged)
        handler.removeCallbacks(reload)
        sounds?.close()
        launchPadSounds?.close()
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
        val toolbar = KeyboardToolbar(
            this, style, tools,
            collapsed = settings.prefs.getBoolean(KeyboardSettings.TOOLBAR_COLLAPSED, false),
            onCollapsed = { settings.prefs.edit { putBoolean(KeyboardSettings.TOOLBAR_COLLAPSED, it) } },
            tapFeedback = keyboardView::tapFeedback,
        )
        frame = KeyboardFrame(this, style, toolbar, keyboardView)
        itemToPlace = null
        showLaunchPad()
        window.window?.let { styleNavigationBar(it, style) }
        showPage(languages.current)
        return frame
    }

    private fun openSettings(extras: Intent.() -> Unit = {}) {
        requestHideSelf(0)
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply(extras),
        )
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
        if (!restarting) {
            showPage(languages.current)
            stopPlacing()
            frame.toolbar.clearMessage()
        }
        launchPadView?.refresh() // an image on it may have been removed from the collection
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        inPasswordField = isPasswordField(attribute.inputType)
        incognito = inPasswordField ||
            (attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        sounds?.stopAll()
        launchPadSounds?.stopAll()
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

        override fun onEmoji(emoji: String) = typeEmoji(emoji)

        override fun onImage(image: File, kind: MediaKind) = sendImage(image, kind)

        override fun onAddToLaunchPad(emoji: String) = placeOnLaunchPad(LaunchItem(LaunchKind.EMOJI, emoji))

        override fun onAddToLaunchPad(image: File, kind: MediaKind) = placeOnLaunchPad(launchPad.imageItem(image, kind))

        override fun onShare(image: File) = imageSender.share(image, currentInputEditorInfo.packageName)

        override fun onBackspace() {
            currentInputConnection?.let(engine::onBackspace)
        }

        override fun onLetters() = showPage(languages.current)

        override fun onManage(kind: MediaKind) = openSettings { putExtra(SettingsActivity.EXTRA_COLLECTION, kind.name) }

        override fun onTabChanged(tab: MediaTab) {
            mediaTab = tab
        }

        override fun tapFeedback(view: View) = keyboardView.tapFeedback(view)
    }

    private fun typeEmoji(emoji: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(emoji, 1)
        if (!incognito) recentEmoji.add(emoji)
    }

    private fun sendImage(image: File, kind: MediaKind): Boolean {
        val ic = currentInputConnection ?: return false
        return imageSender.insert(image, kind, ic, currentInputEditorInfo)
    }

    private fun loadLaunchPadSounds() {
        val wanted = launchPad.sounds
        if (wanted == loadedLaunchPadSounds) return
        loadedLaunchPadSounds = wanted
        launchPadSounds?.close()
        launchPadSounds = if (wanted.isEmpty()) null else KeySounds(this, wanted, null, null, hideKeys = { false })
    }

    private fun toggleLaunchPad() {
        stopPlacing()
        launchPad.isOpen = !launchPad.isOpen
    }

    private fun showLaunchPad() {
        val view = if (launchPad.isOpen) {
            LaunchPadView(this, KeyboardStyle.from(this, settings), launchPad, launchPadListener)
        } else {
            null
        }
        if (itemToPlace != null) view?.ringed = ALL_SLOTS
        launchPadView = view
        frame.showBeside(view, launchPad.onLeft)
        frame.toolbar.refresh()
    }

    // Sending an image may have to convert it first. That is rare, quick, and has to be done before it can be sent.
    @SuppressLint("ThreadConstraint")
    private val launchPadListener = object : LaunchPadView.Listener {
        override fun onTap(slot: Int) {
            val placing = itemToPlace
            val item = launchPad.item(slot)
            when {
                placing != null -> saveToLaunchPad(slot, placing)
                item != null -> launch(item)
                else -> typedPhrase()?.let { saveToLaunchPad(slot, it) }
            }
        }

        override fun onHold(slot: Int) {
            if (itemToPlace != null) return onTap(slot)
            val context = this@IkkenseiImeService
            val item = launchPad.item(slot)
            val edit = KeyboardToolbar.Action(R.string.launch_pad_edit) {
                openSettings { putExtra(SettingsActivity.EXTRA_LAUNCH_PAD_SLOT, slot) }
            }
            if (item == null) {
                frame.toolbar.message(LaunchPadView.slotName(context, slot), listOf(edit))
            } else {
                val remove = KeyboardToolbar.Action(R.string.remove) { launchPad.setItem(slot, null) }
                frame.toolbar.message(LaunchPadView.describe(context, item), listOf(remove, edit))
            }
        }

        override fun onAdd() {
            keyboardView.tapFeedback(keyboardView)
            typedPhrase()?.let(::placeOnLaunchPad)
        }

        override fun onPress(slot: Int, view: View) {
            val hasSound = launchPadSounds?.press(LaunchPad.soundKey(slot)) == true
            if (hasSound) keyboardView.vibrate(view) else keyboardView.tapFeedback(view)
        }

        override fun onRelease(slot: Int) {
            launchPadSounds?.release(LaunchPad.soundKey(slot))
        }
    }

    private fun launch(item: LaunchItem) {
        engine.finish(currentInputConnection)
        val kind = item.mediaKind
        when {
            item.kind == LaunchKind.EMOJI -> typeEmoji(item.value)
            kind == null -> currentInputConnection?.commitText(item.value, 1)
            !sendImage(launchPad.fileOf(item), kind) -> {
                val message = if (kind == MediaKind.STICKER) R.string.stickers_not_accepted else R.string.memes_not_accepted
                val share = KeyboardToolbar.Action(R.string.share_instead) {
                    imageSender.share(launchPad.fileOf(item), currentInputEditorInfo.packageName)
                }
                frame.toolbar.message(getString(message), listOf(share))
            }
        }
    }

    /** What the user has just typed or selected. Tells them if there is nothing that can be saved. */
    private fun typedPhrase(): LaunchItem? {
        val ic = currentInputConnection ?: return null
        engine.finish(ic)
        val phrase = if (inPasswordField) {
            null
        } else {
            PhraseCapture.from(ic.getSelectedText(0), ic.getTextBeforeCursor(PhraseCapture.MAX_LENGTH + 1, 0))
        }
        val problem = when {
            inPasswordField -> R.string.launch_pad_password
            phrase == null -> R.string.launch_pad_type_first
            phrase.length > PhraseCapture.MAX_LENGTH -> R.string.launch_pad_too_long
            else -> return LaunchItem.text(phrase)
        }
        frame.toolbar.message(getString(problem))
        return null
    }

    /** Opens the launch pad and lets the user tap the button that [item] should go on. */
    private fun placeOnLaunchPad(item: LaunchItem) {
        itemToPlace = item
        if (launchPad.isOpen) launchPadView?.ringed = ALL_SLOTS else launchPad.isOpen = true
        frame.toolbar.message(
            getString(R.string.launch_pad_choose, LaunchPadView.describe(this, item)),
            onClose = ::stopPlacing,
        )
    }

    private fun stopPlacing() {
        if (itemToPlace == null) return
        itemToPlace = null
        launchPadView?.ringed = emptySet()
        frame.toolbar.clearMessage()
    }

    private fun saveToLaunchPad(slot: Int, item: LaunchItem) {
        stopPlacing()
        launchPad.setItem(slot, item)
        frame.toolbar.message(getString(R.string.launch_pad_added, LaunchPadView.describe(this, item)))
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

    private companion object {
        val ALL_SLOTS = (0 until LaunchPad.SLOTS).toSet()
    }
}
