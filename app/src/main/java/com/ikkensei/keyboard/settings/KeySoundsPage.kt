package com.ikkensei.keyboard.settings

import android.content.res.ColorStateList
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.ime.KeyboardView
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.sound.InstalledPack
import com.ikkensei.keyboard.sound.KeySound
import com.ikkensei.keyboard.sound.KeySounds
import com.ikkensei.keyboard.sound.PackDemo
import com.ikkensei.keyboard.sound.SoundLibrary
import com.ikkensei.keyboard.sound.SoundPackException
import com.ikkensei.keyboard.sound.SoundPacks
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A plain keyboard where tapping a key chooses its sound. Every language and symbols page is included. */
class KeySoundsPage : Fragment(R.layout.page_key_sounds) {

    /** What a sound is being chosen for. A null [id] means all keys without their own sound. */
    private data class Target(val id: String?, val label: String?)

    private val settings by lazy { KeyboardSettings(requireContext()) }
    private val library by lazy { SoundLibrary(requireContext().applicationContext) }
    private val packs by lazy { SoundPacks(requireContext().applicationContext) }
    private var pageIndex = 0
    private var target: Target? = null
    private var sheet: PickerSheet? = null
    private var preview: MediaPlayer? = null
    private var playingWaveform: WaveformView? = null
    private var demo: PackDemo? = null

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addSound(uri)
    }

    private val pickPack = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importPack(uri)
    }

    private val pages: List<Pair<String, KeyboardLayout>> by lazy {
        val languages = settings.languages
        languages.map { it.name to it } +
            listOf("?123" to Layouts.symbols(languages.first()), "=\\<" to Layouts.symbols(languages.first(), more = true))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState ?: return
        pageIndex = savedInstanceState.getInt(STATE_PAGE)
        if (savedInstanceState.getBoolean(STATE_CHOOSING)) {
            target = Target(savedInstanceState.getString(STATE_KEY), savedInstanceState.getString(STATE_LABEL))
        }
    }

    // Android may close the app while its file picker is open, so remember which key it was for
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PAGE, pageIndex)
        outState.putBoolean(STATE_CHOOSING, target != null)
        outState.putString(STATE_KEY, target?.id)
        outState.putString(STATE_LABEL, target?.label)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<MaterialSwitch>(R.id.sound_switch).apply {
            isSaveEnabled = false // the setting itself is the truth
            setOnCheckedChangeListener { _, on ->
                if (on != settings.sound) settings.prefs.edit { putBoolean(KeyboardSettings.SOUND, on) }
            }
        }
        val chips = view.findViewById<ChipGroup>(R.id.pages)
        pageIndex = pageIndex.coerceIn(pages.indices)
        pages.forEachIndexed { index, (name, _) ->
            val chip = Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle).apply {
                id = View.generateViewId()
                text = name
                isCheckable = true
                isCheckedIconVisible = false
                isSaveEnabled = false
                setOnClickListener {
                    pageIndex = index
                    refresh()
                }
            }
            chips.addView(chip)
            if (index == pageIndex) chips.check(chip.id)
        }
        view.findViewById<View>(R.id.sound_pack).setOnClickListener { choosePack() }
        view.findViewById<View>(R.id.default_sound).setOnClickListener { choose(Target(null, null)) }
        view.findViewById<View>(R.id.reset).setOnClickListener { confirmReset() }
        refresh()
    }

    override fun onStop() {
        stopPreview()
        super.onStop()
    }

    override fun onDestroyView() {
        sheet?.dismiss()
        super.onDestroyView()
    }

    private fun refresh() {
        val view = view ?: return
        val mapped = settings.keySounds
        val installed = settings.soundPack?.let(packs::find)
        val pack = installed?.pack
        val keyboard = KeyboardView(
            requireContext(),
            KeyboardStyle.from(requireContext(), settings),
            onKey = { choose(Target(it.soundId, keyName(it))) },
            isMarked = { it.soundId in mapped },
            soundPack = pack,
        )
        keyboard.show(pages[pageIndex].second)
        view.findViewById<FrameLayout>(R.id.keyboard).apply {
            removeAllViews()
            addView(keyboard)
        }
        view.findViewById<MaterialSwitch>(R.id.sound_switch).isChecked = settings.sound
        val default = settings.defaultKeySound?.let(library::find)?.name ?: getString(R.string.sound_standard)
        view.findViewById<MaterialButton>(R.id.default_sound).apply {
            text = getString(R.string.key_sounds_default, default)
            isVisible = pack == null // a pack already covers the other keys
        }
        view.findViewById<PackArtView>(R.id.pack_art).show(installed)
        view.findViewById<TextView>(R.id.pack_name).text = pack?.name ?: getString(R.string.sound_pack_none)
        view.findViewById<View>(R.id.reset).isEnabled = mapped.isNotEmpty() || settings.defaultKeySound != null || pack != null
    }

    private fun keyName(key: Key) = when (key.action) {
        KeyAction.SPACE -> getString(R.string.space_key)
        KeyAction.SHIFT -> getString(R.string.shift_key_name)
        KeyAction.BACKSPACE -> getString(R.string.backspace_key)
        KeyAction.ENTER -> getString(R.string.enter_key)
        KeyAction.LANGUAGE -> getString(R.string.language_key_name)
        KeyAction.EMOJI -> getString(R.string.emoji_key_name)
        else -> key.label
    }

    /** The picture on a key, for keys that have one instead of a label. */
    private fun keyIcon(soundId: String?) = when (soundId) {
        "action:${KeyAction.SHIFT}" -> R.drawable.ic_key_shift
        "action:${KeyAction.BACKSPACE}" -> R.drawable.ic_key_backspace
        "action:${KeyAction.ENTER}" -> R.drawable.ic_key_enter
        "action:${KeyAction.LANGUAGE}" -> R.drawable.ic_key_globe
        "action:${KeyAction.EMOJI}" -> R.drawable.ic_key_emoji
        else -> null
    }

    private fun choose(newTarget: Target) {
        target = newTarget
        val current = if (newTarget.id == null) settings.defaultKeySound else settings.keySounds[newTarget.id]
        val context = requireContext()
        val title = newTarget.label?.let { getString(R.string.sound_for_key, it) } ?: getString(R.string.sound_for_other_keys)
        val sheet = PickerSheet(context, title, getString(R.string.sound_hint), columns = 3)
        newTarget.label?.let { sheet.showKey(it, keyIcon(newTarget.id)) }

        val none = getString(if (newTarget.id == null) R.string.sound_standard_short else R.string.sound_same_as_others)
        sheet.add(PickerTile(context, WaveformView(context), WAVEFORM_DP, none), picked = current == null) {
            stopPreview()
            assign(newTarget, null)
        }
        for (sound in library.builtIn + library.added) {
            val waveform = WaveformView(context)
            lifecycleScope.launch {
                waveform.show(withContext(Dispatchers.IO) { library.read(sound).peaks(WaveformView.BARS) })
            }
            val tile = PickerTile(context, waveform, WAVEFORM_DP, sound.name)
            if (sound.file != null) {
                waveform.setPadding(0, 0, waveform.dp(22), 0) // room for the remove button
                tile.onRemove(getString(R.string.sound_remove, sound.name)) { confirmRemove(sound, newTarget) }
            }
            sheet.add(tile, picked = sound.id == current) {
                assign(newTarget, sound)
                play(sound, waveform)
            }
        }
        sheet.addAction(PickerTile(context, plus(), WAVEFORM_DP, getString(R.string.sound_add))) {
            sheet.dismiss()
            pickFile.launch(arrayOf("audio/*", "application/ogg"))
        }
        open(sheet)
    }

    private fun choosePack() {
        val current = settings.soundPack
        val context = requireContext()
        val sheet = PickerSheet(context, getString(R.string.sound_pack), getString(R.string.sound_pack_hint), columns = 2)
        sheet.add(
            PickerTile(context, PackArtView(context), PACK_ART_DP, getString(R.string.sound_pack_none), getString(R.string.sound_pack_none_detail)),
            picked = current == null,
        ) {
            stopPreview()
            usePack(null)
        }
        for (installed in packs.builtIn + packs.imported) {
            val pack = installed.pack
            val detail = pack.description ?: resources.getQuantityString(R.plurals.sound_pack_count, pack.sounds.size, pack.sounds.size)
            val tile = PickerTile(context, PackArtView(context).apply { show(installed) }, PACK_ART_DP, pack.name, detail)
            if (installed.folder != null) tile.onRemove(getString(R.string.sound_remove, pack.name)) { confirmRemovePack(installed) }
            sheet.add(tile, picked = installed.id == current) {
                usePack(installed)
                playDemo(installed)
            }
        }
        sheet.addAction(
            PickerTile(context, plus(), PACK_ART_DP, getString(R.string.sound_pack_import), getString(R.string.sound_pack_import_detail)),
        ) {
            sheet.dismiss()
            pickPack.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
        open(sheet)
    }

    private fun plus() = ImageView(requireContext()).apply {
        setImageResource(R.drawable.ic_add)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(color(R.color.primary))
    }

    private fun open(newSheet: PickerSheet) {
        sheet?.dismiss()
        sheet = newSheet
        // A sheet that was replaced also reports being dismissed, and must not stop the new one's sound
        newSheet.setOnDismissListener { if (sheet === newSheet) stopPreview() }
        newSheet.show()
    }

    private fun usePack(installed: InstalledPack?) {
        settings.soundPack = installed?.id
        refresh()
    }

    private fun playDemo(installed: InstalledPack) {
        stopPreview()
        demo = PackDemo(requireContext().applicationContext, installed, pages.first().second)
    }

    private fun assign(target: Target, sound: KeySound?) {
        settings.setKeySound(target.id, sound?.id)
        refresh()
    }

    private fun addSound(uri: Uri) {
        val target = target ?: return
        val progress = Snackbar.make(requireView(), R.string.sound_adding, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val sound = try {
                withContext(Dispatchers.IO) { library.add(uri) }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) { // the app that owns the file took back access
                null
            }
            progress.dismiss()
            val view = view ?: return@launch
            if (sound == null) {
                Snackbar.make(view, R.string.sound_add_failed, Snackbar.LENGTH_LONG).show()
            } else {
                assign(target, sound)
                choose(target)
                play(sound, null)
            }
        }
    }

    private fun importPack(uri: Uri) {
        val progress = Snackbar.make(requireView(), R.string.sound_pack_importing, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { packs.import(uri) } }
            progress.dismiss()
            val view = view ?: return@launch
            result.onSuccess {
                usePack(it)
                playDemo(it)
                Snackbar.make(view, getString(R.string.sound_pack_imported, it.pack.name), Snackbar.LENGTH_LONG).show()
            }.onFailure { error ->
                when (error) {
                    is SoundPackException -> MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.sound_pack_failed)
                        .setMessage(getString(R.string.sound_pack_failed_reason, error.message))
                        .setPositiveButton(R.string.done, null)
                        .show()
                    is IOException, is SecurityException ->
                        Snackbar.make(view, R.string.sound_pack_failed, Snackbar.LENGTH_LONG).show()
                    else -> throw error
                }
            }
        }
    }

    private fun confirmRemovePack(installed: InstalledPack) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, installed.pack.name))
            .setMessage(R.string.sound_pack_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                if (settings.soundPack == installed.id) settings.soundPack = null
                packs.remove(installed)
                refresh()
                choosePack()
            }
            .show()
    }

    private fun confirmRemove(sound: KeySound, target: Target) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, sound.name))
            .setMessage(R.string.sound_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                stopPreview()
                settings.clearKeySounds(sound.id)
                library.remove(sound)
                refresh()
                choose(target)
            }
            .show()
    }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.key_sounds_reset_question)
            .setMessage(R.string.key_sounds_reset_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.reset) { _, _ ->
                settings.clearKeySounds()
                refresh()
            }
            .show()
    }

    private fun play(sound: KeySound, waveform: WaveformView?) {
        stopPreview()
        val context = requireContext()
        val source = sound.file?.let(Uri::fromFile) ?: "android.resource://${context.packageName}/${sound.raw}".toUri()
        preview = MediaPlayer.create(context, source, null, KeySounds.ATTRIBUTES, AudioManager.AUDIO_SESSION_ID_GENERATE)
            ?.apply { start() }
        waveform?.play(library.read(sound).audibleMillis.toLong())
        playingWaveform = waveform
    }

    private fun stopPreview() {
        preview?.release()
        preview = null
        playingWaveform?.stop()
        playingWaveform = null
        demo?.close()
        demo = null
    }

    private companion object {
        const val WAVEFORM_DP = 56
        const val PACK_ART_DP = 92
        const val STATE_PAGE = "page"
        const val STATE_CHOOSING = "choosing"
        const val STATE_KEY = "key"
        const val STATE_LABEL = "label"
    }
}
