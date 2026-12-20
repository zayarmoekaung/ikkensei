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
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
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
import com.ikkensei.keyboard.launchpad.KeyPlayer
import com.ikkensei.keyboard.launchpad.KeyRecorder
import com.ikkensei.keyboard.launchpad.KeyRecording
import com.ikkensei.keyboard.launchpad.KeyStep
import com.ikkensei.keyboard.launchpad.LaunchItem
import com.ikkensei.keyboard.launchpad.LaunchKind
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.launchpad.PhraseCapture
import com.ikkensei.keyboard.media.ImageSender
import com.ikkensei.keyboard.media.MediaKind
import com.ikkensei.keyboard.media.RecentEmoji
import com.ikkensei.keyboard.media.SharedFolder
import com.ikkensei.keyboard.performance.Performance
import com.ikkensei.keyboard.performance.PerformanceActivity
import com.ikkensei.keyboard.performance.PerformanceRecorder
import com.ikkensei.keyboard.settings.KeyboardSettings
import com.ikkensei.keyboard.settings.SettingsActivity
import com.ikkensei.keyboard.sound.InstalledPack
import com.ikkensei.keyboard.sound.KeySounds
import com.ikkensei.keyboard.sound.SoundPacks
import com.ikkensei.keyboard.theme.Theme
import com.ikkensei.keyboard.theme.Themes
import java.io.File
import java.security.SecureRandom
import kotlin.random.Random

class IkkenseiImeService : InputMethodService() {

    private lateinit var keyboardView: KeyboardView
    private lateinit var frame: KeyboardFrame
    private lateinit var languages: LanguageSwitcher
    private lateinit var engine: InputEngine

    /** The chosen language, or plain English where it can't be used: guessed words are no use for passwords. */
    private val language: KeyboardLayout
        get() = languages.current.let { if (inPasswordField && it.guessesWords) Layouts.english else it }

    private val shift = ShiftState(ViewConfiguration.getDoubleTapTimeout().toLong())

    /**
     * True for password fields or when the app asks for no personalized learning.
     * Any future learning/history feature MUST check this and store nothing.
     */
    var incognito = false
        private set

    private var inPasswordField = false

    /** Whether the ultra privacy settings apply to the field being typed in. */
    private var keysArePrivate = false

    /** Places the keys in shuffle mode. Kept until the next shuffle, so that ?123 and back changes nothing. */
    private var shuffleSeed: Long? = null
    private var keysUntilShuffle = 0
    private val secureRandom = SecureRandom()

    /** The unshuffled [page]. */
    private lateinit var orderedPage: KeyboardLayout

    /** What [keyboardView] shows, or goes back to after a panel. */
    private lateinit var page: KeyboardLayout

    private var sounds: KeySounds? = null
    private var soundPack: InstalledPack? = null
    private lateinit var theme: Theme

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

    /** Set only between the user tapping record and stop. */
    private var recorder: KeyRecorder? = null

    /** Set only between the user tapping the video button and done. */
    private var performer: PerformanceRecorder? = null

    /** Recorded just before the keyboard closed, and offered when it opens again. */
    private var unseenPerformance: Performance? = null
    private val stopPerforming = Runnable { finishPerformance() }

    private val keysToPlay = ArrayDeque<KeyStep>()
    private var player: KeyPlayer? = null
    private val playNextKeys = Runnable { playKeys() }

    private val onLaunchPadChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        loadLaunchPadSounds()
        if (::frame.isInitialized) showLaunchPad()
    }

    /** The buttons on the toolbar. A new tool only needs an entry here. */
    private val tools = listOf(
        Tool(R.drawable.ic_settings, R.string.open_settings) { openSettings() },
        Tool(R.drawable.ic_launch_pad, R.string.launch_pad, isOn = { launchPad.isOpen }) { toggleLaunchPad() },
        Tool(R.drawable.ic_video, R.string.performance_record, isOn = { performer != null }) {
            if (performer == null) startPerformance() else finishPerformance()
        },
        Tool(
            R.drawable.ic_eye, R.string.peek,
            isShown = { keysArePrivate && settings.hideKeyNames },
            onHeld = { keyboardView.hideNames = !it },
        ),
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
        finishWord()
        loadSettings()
        setInputView(onCreateInputView())
    }

    override fun onCreate() {
        super.onCreate()
        Themes(this).adoptOldSounds(settings)
        SharedFolder.open(this) // removes what is left of old videos
        loadSettings()
        loadLaunchPadSounds()
        settings.prefs.registerOnSharedPreferenceChangeListener(onSettingChanged)
        launchPad.prefs.registerOnSharedPreferenceChangeListener(onLaunchPadChanged)
    }

    override fun onDestroy() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(onSettingChanged)
        launchPad.prefs.unregisterOnSharedPreferenceChangeListener(onLaunchPadChanged)
        handler.removeCallbacks(reload)
        handler.removeCallbacks(stopPerforming)
        stopPlayingKeys()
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
        theme = Themes(this).findOrDefault(settings.themeId).theme
        soundPack = if (settings.sound) theme.soundPack?.let(SoundPacks(this)::find) else null
        sounds = if (settings.sound) {
            KeySounds(this, theme = theme, pack = soundPack, hideKeys = { inPasswordField || keysArePrivate })
        } else {
            null
        }
    }

    /** Commits what is still being typed. Anything other than typing on starts with this. */
    private fun finishWord() {
        engine.finish(currentInputConnection)
        showSuggestions()
    }

    private fun showSuggestions() {
        if (!::frame.isInitialized) return
        frame.toolbar.suggest(engine.suggestions) { word ->
            val ic = currentInputConnection ?: return@suggest
            record(KeyStep.Pick(word))
            engine.pick(word, ic)
            showSuggestions()
        }
    }

    private fun createEngine() = EngineRegistry.create(language.engineId, settings.engineOptions)

    override fun onCreateInputView(): View {
        cancelPerformance()
        val style = KeyboardStyle.from(this, settings, theme)
        keyboardView = KeyboardView(this, style, ::onKey, ::showLanguagePicker, sounds, soundPack = soundPack?.pack)
        val toolbar = KeyboardToolbar(
            this, style, tools,
            collapsed = settings.prefs.getBoolean(KeyboardSettings.TOOLBAR_COLLAPSED, false),
            onCollapsed = { settings.prefs.edit { putBoolean(KeyboardSettings.TOOLBAR_COLLAPSED, it) } },
            tapFeedback = keyboardView::tapFeedback,
        )
        frame = KeyboardFrame(this, style, toolbar, keyboardView)
        itemToPlace = null
        recorder = null
        showLaunchPad()
        window.window?.let { styleNavigationBar(it, style) }
        protectKeys()
        showPage(language)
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
        // Web pages go from one field to the next by restarting, so the password field may only start now
        if (!restarting || keysArePrivate != shouldProtectKeys() || orderedPage.id != language.id) {
            protectKeys()
            showPage(language) // never reopen on a picker left open in another field
        }
        if (!restarting) {
            val item = itemToPlace
            when {
                recorder != null -> showRecording()
                unseenPerformance != null && !keysArePrivate && !inPasswordField -> offerPerformance()
                item?.kind == LaunchKind.KEYS -> placeOnLaunchPad(item) // recorded just before the keyboard closed
                else -> {
                    stopPlacing()
                    frame.toolbar.clearMessage()
                }
            }
        }
        launchPadView?.refresh() // an image on it may have been removed from the collection
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        inPasswordField = isPasswordField(attribute.inputType)
        incognito = inPasswordField ||
            (attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        if (inPasswordField) {
            cancelRecording()
            cancelPerformance()
        }
        if (engine.id != language.engineId) {
            engine = createEngine()
            showSuggestions()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // The app may have sent the text, or the user moved the cursor away from the word
        if (engine.suggestions.isEmpty()) return
        currentInputConnection?.let(engine::onTextChanged)
        showSuggestions()
    }

    private fun shouldProtectKeys() =
        (settings.shuffleKeys || settings.hideKeyNames) && (settings.privateEverywhere || inPasswordField)

    /** Applies the ultra privacy settings to this field. Keys take new places with the next [showPage]. */
    private fun protectKeys() {
        keysArePrivate = shouldProtectKeys()
        if (keysArePrivate) cancelPerformance()
        if (keysArePrivate && settings.shuffleKeys) newShuffle() else shuffleSeed = null
        keyboardView.hideNames = keysArePrivate && settings.hideKeyNames
        keyboardView.showSoundLabels = !keysArePrivate
        keyboardView.anonymous = keysArePrivate
        frame.toolbar.refresh()
    }

    private fun newShuffle() {
        shuffleSeed = secureRandom.nextLong()
        keysUntilShuffle = SHUFFLE_AFTER.first + secureRandom.nextInt(SHUFFLE_AFTER.count())
    }

    /**
     * Counts a typed character. In shuffle mode the keys move again after every few of them, how many
     * is random too. Returns true if they did.
     */
    private fun shuffleIfDue(): Boolean {
        if (shuffleSeed == null || --keysUntilShuffle > 0) return false
        newShuffle()
        arrange(orderedPage)
        keyboardView.show(page, shift.mode) // caps lock stays on
        return true
    }

    private fun arrange(layout: KeyboardLayout) {
        orderedPage = layout
        page = shuffleSeed?.let { layout.shuffled(Random(it)) } ?: layout
    }

    /** Recording never goes on out of sight. What was recorded so far can still be put on a button. */
    override fun onWindowHidden() {
        super.onWindowHidden()
        stopPlayingKeys()
        if (recorder != null) finishRecording()
        performer?.let {
            unseenPerformance = it.finish()
            cancelPerformance()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        sounds?.stopAll()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() {
        finishWord()
        super.onFinishInput()
    }

    private fun onKey(key: Key) {
        val ic = currentInputConnection ?: return
        when (key.action) {
            KeyAction.TEXT -> {
                val text = key.output(shift.mode != ShiftMode.OFF)
                record(KeyStep.Text(text), key)
                engine.onText(text, ic)
                showSuggestions()
                val shiftUsedUp = shift.consume()
                if (!shuffleIfDue() && shiftUsedUp) keyboardView.show(page)
            }
            KeyAction.SPACE -> {
                record(KeyStep.Text(" "), key)
                engine.onText(" ", ic)
                showSuggestions()
                shuffleIfDue()
            }
            KeyAction.BACKSPACE -> backspace(key)
            KeyAction.ENTER -> {
                record(KeyStep.Enter, key)
                finishWord()
                pressEnter(ic)
            }
            KeyAction.SHIFT -> {
                shift.press(SystemClock.uptimeMillis())
                keyboardView.show(page, shift.mode)
            }
            KeyAction.SYMBOLS -> showPage(Layouts.symbols(language))
            KeyAction.MORE_SYMBOLS -> showPage(Layouts.symbols(language, more = true))
            KeyAction.LETTERS -> showPage(language)
            KeyAction.LANGUAGE -> changeLanguage { toggle() }
            KeyAction.EMOJI -> showMedia()
        }
    }

    private fun backspace(key: Key? = null) {
        val ic = currentInputConnection ?: return
        record(KeyStep.Backspace, key)
        engine.onBackspace(ic)
        showSuggestions()
    }

    /** Does what the field wants enter to do, such as send or search, or else starts a new line. */
    private fun pressEnter(ic: InputConnection) {
        val action = currentInputEditorInfo.imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (currentInputEditorInfo.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    /** Opens a page with shift off. */
    private fun showPage(layout: KeyboardLayout) {
        shift.reset()
        arrange(layout)
        frame.toolbar.keepOpen = engine.hasSuggestions
        keyboardView.show(page)
    }

    private fun showLanguagePicker() {
        keyboardView.showLanguages(
            languages = languages.languages,
            current = languages.current,
            onPick = { picked: KeyboardLayout -> changeLanguage { select(picked) } },
            onOtherKeyboards = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
            onClose = { showPage(language) },
        )
    }

    /** Opens the emoji, sticker and meme panel on the tab used last. */
    private fun showMedia() {
        finishWord()
        shift.reset()
        val panel = MediaPanel(this, KeyboardStyle.from(this, settings, theme), language.lettersLabel, mediaActions)
        keyboardView.showPanel(panel, language)
        panel.open(mediaTab)
    }

    private val mediaActions = object : MediaPanel.Actions {
        override val recentEmoji get() = this@IkkenseiImeService.recentEmoji.all

        override fun onEmoji(emoji: String) = typeEmoji(emoji)

        override fun onImage(image: File, kind: MediaKind) = sendImage(image, kind)

        override fun onAddToLaunchPad(emoji: String) = placeOnLaunchPad(LaunchItem(LaunchKind.EMOJI, emoji))

        override fun onAddToLaunchPad(image: File, kind: MediaKind) = placeOnLaunchPad(launchPad.imageItem(image, kind))

        override fun onShare(image: File) = imageSender.share(image, currentInputEditorInfo.packageName)

        override fun onBackspace() = backspace()

        override fun onLetters() = showPage(language)

        override fun onManage(kind: MediaKind) = openSettings { putExtra(SettingsActivity.EXTRA_COLLECTION, kind.name) }

        override fun onTabChanged(tab: MediaTab) {
            mediaTab = tab
        }

        override fun tapFeedback(view: View) = keyboardView.tapFeedback(view)
    }

    private fun typeEmoji(emoji: String) {
        val ic = currentInputConnection ?: return
        record(KeyStep.Literal(emoji))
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
        launchPadSounds = if (wanted.isEmpty()) null else KeySounds(this, wanted, hideKeys = { false })
    }

    private fun toggleLaunchPad() {
        stopPlacing()
        cancelRecording()
        launchPad.isOpen = !launchPad.isOpen
    }

    private fun showLaunchPad() {
        val view = if (launchPad.isOpen) {
            LaunchPadView(this, KeyboardStyle.from(this, settings, theme), launchPad, launchPadListener)
        } else {
            null
        }
        if (itemToPlace != null) view?.lit = ALL_SLOTS
        view?.recording = recorder != null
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
                recorder != null -> finishRecording(slot)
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
            if (recorder != null) finishRecording() else typedPhrase()?.let(::placeOnLaunchPad)
        }

        override fun onRecord() {
            keyboardView.tapFeedback(keyboardView)
            if (recorder != null) finishRecording() else startRecording()
        }

        override fun onPress(slot: Int, view: View) {
            val hasSound = launchPadSounds?.press(LaunchPad.soundKey(slot)) == true
            if (hasSound) loadedLaunchPadSounds[LaunchPad.soundKey(slot)]?.let { performer?.onSound(it) }
            if (hasSound) keyboardView.vibrate(view) else keyboardView.tapFeedback(view)
        }
    }

    @SuppressLint("ThreadConstraint") // as for launchPadListener
    private fun launch(item: LaunchItem) {
        finishWord()
        val kind = item.mediaKind
        when {
            item.kind == LaunchKind.EMOJI -> typeEmoji(item.value)
            item.kind == LaunchKind.KEYS -> item.recording?.let(::play)
            kind == null -> {
                record(KeyStep.Literal(item.value))
                currentInputConnection?.commitText(item.value, 1)
            }
            !sendImage(launchPad.fileOf(item), kind) -> {
                val message = if (kind == MediaKind.STICKER) R.string.stickers_not_accepted else R.string.memes_not_accepted
                val share = KeyboardToolbar.Action(R.string.share_instead) {
                    imageSender.share(launchPad.fileOf(item), currentInputEditorInfo.packageName)
                }
                frame.toolbar.message(getString(message), listOf(share))
            }
        }
    }

    /** Until done is tapped, everything pressed and typed goes into a video. */
    private fun startPerformance() {
        if (inPasswordField || keysArePrivate) return frame.toolbar.message(getString(R.string.performance_private))
        stopPlacing()
        cancelRecording()
        finishWord()
        unseenPerformance = null
        val typing = KeyRecorder(BaseInputConnection(View(this), true), settings.engineOptions, SystemClock::uptimeMillis)
        performer = PerformanceRecorder(typing, SystemClock::uptimeMillis).also {
            it.onPage(page, shift.mode)
            keyboardView.watcher = it
        }
        handler.postDelayed(stopPerforming, PerformanceRecorder.MAX_MILLIS)
        frame.toolbar.message(
            getString(R.string.performance_recording),
            listOf(KeyboardToolbar.Action(R.string.done) { finishPerformance() }),
            onClose = ::cancelPerformance,
        )
    }

    private fun finishPerformance() {
        val performance = performer?.finish()
        cancelPerformance()
        if (performance == null) return frame.toolbar.message(getString(R.string.launch_pad_nothing_recorded))
        showPerformance(performance)
    }

    private fun cancelPerformance() {
        if (performer == null) return
        performer = null
        keyboardView.watcher = null
        handler.removeCallbacks(stopPerforming)
        frame.toolbar.clearMessage()
        frame.toolbar.refresh()
    }

    private fun offerPerformance() {
        val performance = unseenPerformance ?: return
        frame.toolbar.message(
            getString(R.string.performance_ready),
            listOf(KeyboardToolbar.Action(R.string.performance_watch) { showPerformance(performance) }),
            onClose = { unseenPerformance = null },
        )
    }

    private fun showPerformance(performance: Performance) {
        unseenPerformance = null
        Performance.ready = performance
        requestHideSelf(0)
        startActivity(
            Intent(this, PerformanceActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }

    private fun startRecording() {
        if (inPasswordField) return frame.toolbar.message(getString(R.string.launch_pad_password))
        stopPlacing()
        cancelPerformance()
        finishWord()
        // A text field of its own, not connected to any app, to show what the keys amount to
        val preview = BaseInputConnection(View(this), true)
        recorder = KeyRecorder(preview, settings.engineOptions, SystemClock::uptimeMillis)
        launchPadView?.recording = true
        showRecording()
    }

    private fun showRecording() {
        val keys = recorder?.label.orEmpty()
        frame.toolbar.message(
            if (keys.isEmpty()) getString(R.string.launch_pad_recording)
            else getString(R.string.launch_pad_recording_keys, if (keys.length > 24) "…" + keys.takeLast(24) else keys),
            listOf(KeyboardToolbar.Action(R.string.done) { finishRecording() }),
            onClose = ::cancelRecording,
        )
    }

    /** Notes a key press if the user is recording, and does nothing otherwise. @param key the one that was pressed, if it was one */
    private fun record(step: KeyStep, key: Key? = null) {
        performer?.let {
            it.onStep(step, language.engineId, key)
            if (it.isFull) finishPerformance()
        }
        val recorder = recorder ?: return
        recorder.add(step, language.engineId)
        if (recorder.isFull) finishRecording() else showRecording()
    }

    /** Puts the recording on the button at [slot], or lets the user choose one. */
    private fun finishRecording(slot: Int? = null) {
        val recording = recorder?.finish()
        cancelRecording()
        if (recording == null) return frame.toolbar.message(getString(R.string.launch_pad_nothing_recorded))
        val item = LaunchItem(LaunchKind.KEYS, recording.encode())
        if (slot == null) placeOnLaunchPad(item) else saveToLaunchPad(slot, item)
    }

    private fun cancelRecording() {
        if (recorder == null) return
        recorder = null
        launchPadView?.recording = false
        frame.toolbar.clearMessage()
    }

    private fun play(recording: KeyRecording) {
        performer?.let {
            it.onRecording(recording)
            if (it.isFull) finishPerformance()
        }
        recorder?.let {
            it.add(recording)
            if (it.isFull) finishRecording() else showRecording()
        }
        val alreadyPlaying = keysToPlay.isNotEmpty()
        if (keysToPlay.size > KeyRecorder.MAX_KEYS) return
        keysToPlay += recording.steps
        if (!alreadyPlaying) playKeys()
    }

    private fun playKeys() {
        val player = player ?: KeyPlayer(settings.engineOptions).also { player = it }
        while (true) {
            val ic = currentInputConnection
            val step = keysToPlay.removeFirstOrNull()
            if (ic == null || step == null) {
                player.finish(ic)
                return stopPlayingKeys()
            }
            player.play(step, ic) { pressEnter(ic) }
            // Enter may send a message or open another field: let the app do that before typing on
            if (step == KeyStep.Enter && keysToPlay.isNotEmpty()) {
                handler.postDelayed(playNextKeys, AFTER_ENTER_MILLIS)
                return
            }
        }
    }

    private fun stopPlayingKeys() {
        handler.removeCallbacks(playNextKeys)
        keysToPlay.clear()
        player = null
    }

    /** What the user has just typed or selected. Tells them if there is nothing that can be saved. */
    private fun typedPhrase(): LaunchItem? {
        val ic = currentInputConnection ?: return null
        finishWord()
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
        if (launchPad.isOpen) launchPadView?.lit = ALL_SLOTS else launchPad.isOpen = true
        frame.toolbar.message(
            getString(R.string.launch_pad_choose, LaunchPadView.describe(this, item)),
            onClose = ::stopPlacing,
        )
    }

    private fun stopPlacing() {
        if (itemToPlace == null) return
        itemToPlace = null
        launchPadView?.lit = emptySet()
        frame.toolbar.clearMessage()
    }

    private fun saveToLaunchPad(slot: Int, item: LaunchItem) {
        stopPlacing()
        launchPad.setItem(slot, item)
        frame.toolbar.message(getString(R.string.launch_pad_added, LaunchPadView.describe(this, item)))
    }

    private fun changeLanguage(change: LanguageSwitcher.() -> Unit) {
        finishWord()
        languages.change()
        engine = createEngine()
        settings.prefs.edit()
            .putString(KeyboardSettings.CURRENT_LANGUAGE, languages.current.id)
            .putString(KeyboardSettings.PREVIOUS_LANGUAGE, languages.previous?.id)
            .apply()
        showPage(language)
    }

    private companion object {
        val SHUFFLE_AFTER = 2..5
        const val AFTER_ENTER_MILLIS = 150L
        val ALL_SLOTS = (0 until LaunchPad.SLOTS).toSet()
    }
}
