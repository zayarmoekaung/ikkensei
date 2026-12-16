package com.ikkensei.keyboard.settings

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.view.isVisible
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
import com.ikkensei.keyboard.sound.PackDemo
import com.ikkensei.keyboard.sound.SoundPackException
import com.ikkensei.keyboard.sound.SoundPacks
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A plain keyboard where tapping a key chooses its sound. Every language and symbols page is included.
 * A target without an id means all keys without their own sound.
 */
class KeySoundsPage : SoundPickingPage(R.layout.page_key_sounds) {
    private val packs by lazy { SoundPacks(requireContext().applicationContext) }
    private var pageIndex = 0
    private var demo: PackDemo? = null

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
        pageIndex = savedInstanceState?.getInt(STATE_PAGE) ?: 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PAGE, pageIndex)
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

    override fun refresh() {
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

    override fun currentSound(target: Target) = if (target.id == null) settings.defaultKeySound else settings.keySounds[target.id]

    override fun saveSound(target: Target, soundId: String?) = settings.setKeySound(target.id, soundId)

    override fun sheetTitle(target: Target) =
        target.label?.let { getString(R.string.sound_for_key, it) } ?: getString(R.string.sound_for_other_keys)

    override fun noSoundName(target: Target) =
        if (target.id == null) R.string.sound_standard_short else R.string.sound_same_as_others

    override fun decorate(sheet: PickerSheet, target: Target) {
        target.label?.let { sheet.showKey(it, keyIcon(target.id)) }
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

    private fun usePack(installed: InstalledPack?) {
        settings.soundPack = installed?.id
        refresh()
    }

    private fun playDemo(installed: InstalledPack) {
        stopPreview()
        demo = PackDemo(requireContext().applicationContext, installed, pages.first().second)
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

    override fun stopPreview() {
        super.stopPreview()
        demo?.close()
        demo = null
    }

    private companion object {
        const val PACK_ART_DP = 92
        const val STATE_PAGE = "page"
    }
}
