package com.ikkensei.keyboard.settings

import android.content.DialogInterface
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.radiobutton.MaterialRadioButton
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
    private var chooser: DialogInterface? = null
    private var preview: MediaPlayer? = null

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
        chooser?.dismiss()
        super.onDestroyView()
    }

    private fun refresh() {
        val view = view ?: return
        val mapped = settings.keySounds
        val pack = settings.soundPack?.let(packs::find)?.pack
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
        view.findViewById<MaterialButton>(R.id.sound_pack).text =
            getString(R.string.sound_pack_current, pack?.name ?: getString(R.string.sound_pack_none))
        view.findViewById<View>(R.id.reset).isEnabled = mapped.isNotEmpty() || settings.defaultKeySound != null || pack != null
    }

    private fun keyName(key: Key) = when (key.action) {
        KeyAction.SPACE -> getString(R.string.space_key)
        KeyAction.SHIFT -> getString(R.string.shift_key_name)
        KeyAction.BACKSPACE -> getString(R.string.backspace_key)
        KeyAction.ENTER -> getString(R.string.enter_key)
        KeyAction.LANGUAGE -> getString(R.string.language_key_name)
        else -> key.label
    }

    private class Choice(val name: String, val selected: Boolean, val onRemove: (() -> Unit)? = null, val onPick: () -> Unit)

    private fun choose(newTarget: Target) {
        target = newTarget
        val current = if (newTarget.id == null) settings.defaultKeySound else settings.keySounds[newTarget.id]
        val none = getString(if (newTarget.id == null) R.string.sound_standard else R.string.sound_same_as_others)
        showChoices(
            title = newTarget.label?.let { getString(R.string.sound_for_key, it) } ?: getString(R.string.sound_for_other_keys),
            choices = listOf(Choice(none, current == null) { assign(newTarget, null) }) +
                library.builtIn.map { Choice(it.name, it.id == current) { assign(newTarget, it) } } +
                library.added.map {
                    Choice(it.name, it.id == current, onRemove = { confirmRemove(it, newTarget) }) { assign(newTarget, it) }
                },
            addLabel = R.string.sound_add,
            onAdd = { pickFile.launch(arrayOf("audio/*", "application/ogg")) },
        )
    }

    private fun choosePack() {
        val current = settings.soundPack
        showChoices(
            title = getString(R.string.sound_pack),
            choices = listOf(Choice(getString(R.string.sound_pack_none), current == null) { usePack(null) }) +
                packs.builtIn.map { Choice(it.pack.name, it.id == current) { usePack(it) } } +
                packs.imported.map {
                    Choice(it.pack.name, it.id == current, onRemove = { confirmRemovePack(it) }) { usePack(it) }
                },
            addLabel = R.string.sound_pack_import,
            onAdd = { pickPack.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
        )
    }

    private fun usePack(installed: InstalledPack?) {
        settings.soundPack = installed?.id
        refresh()
    }

    /** A list of sounds or packs. Picking applies at once, so the dialog can stay open to try several. */
    private fun showChoices(title: String, choices: List<Choice>, @StringRes addLabel: Int, onAdd: () -> Unit) {
        chooser?.dismiss()
        val list = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        choices.forEach { choice ->
            val row = LayoutInflater.from(requireContext()).inflate(R.layout.row_sound, list, false)
            row.findViewById<MaterialRadioButton>(R.id.choice).apply {
                text = choice.name
                isChecked = choice.selected
                setOnClickListener {
                    // The remove buttons rule out a RadioGroup, so uncheck the others here
                    for (i in 0 until list.childCount) {
                        list.getChildAt(i).findViewById<MaterialRadioButton>(R.id.choice).isChecked = false
                    }
                    isChecked = true
                    choice.onPick()
                }
            }
            if (choice.onRemove != null) row.findViewById<ImageButton>(R.id.remove).apply {
                isVisible = true
                contentDescription = getString(R.string.sound_remove, choice.name)
                setOnClickListener { choice.onRemove.invoke() }
            }
            list.addView(row)
        }
        chooser = MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(NestedScrollView(requireContext()).apply { addView(list) })
            .setPositiveButton(R.string.done, null)
            .setNeutralButton(addLabel) { _, _ -> onAdd() }
            .setOnDismissListener { stopPreview() }
            .show()
    }

    /** Saves the choice and plays it once, so it can be heard before closing the dialog. */
    private fun assign(target: Target, sound: KeySound?) {
        settings.setKeySound(target.id, sound?.id)
        refresh()
        if (sound != null) play(sound) else stopPreview()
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

    private fun play(sound: KeySound) {
        stopPreview()
        val context = requireContext()
        val source = sound.file?.let(Uri::fromFile) ?: "android.resource://${context.packageName}/${sound.raw}".toUri()
        preview = MediaPlayer.create(context, source, null, KeySounds.ATTRIBUTES, AudioManager.AUDIO_SESSION_ID_GENERATE)
            ?.apply { start() }
    }

    private fun stopPreview() {
        preview?.release()
        preview = null
    }

    private companion object {
        const val STATE_PAGE = "page"
        const val STATE_CHOOSING = "choosing"
        const val STATE_KEY = "key"
        const val STATE_LABEL = "label"
    }
}
