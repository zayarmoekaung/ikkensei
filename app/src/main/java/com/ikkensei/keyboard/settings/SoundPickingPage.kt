package com.ikkensei.keyboard.settings

import android.content.res.ColorStateList
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.LayoutRes
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.sound.KeySound
import com.ikkensei.keyboard.sound.KeySounds
import com.ikkensei.keyboard.sound.SoundLibrary
import com.ikkensei.keyboard.theme.Themes
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A settings page where things are given a sound, with the slide-up panel for choosing, adding and removing sounds. */
abstract class SoundPickingPage(@LayoutRes layout: Int) : Fragment(layout) {

    /** What a sound is being chosen for. The page decides what [id] means. */
    protected data class Target(val id: String?, val label: String?)

    protected val settings by lazy { KeyboardSettings(requireContext()) }
    protected val library by lazy { SoundLibrary(requireContext().applicationContext) }
    protected val themes by lazy { Themes(requireContext().applicationContext) }
    private var target: Target? = null
    private var sheet: PickerSheet? = null
    private var preview: MediaPlayer? = null
    private var playingWaveform: WaveformView? = null

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addSound(uri)
    }

    /** Id of the sound [target] has now, or null. */
    protected abstract fun currentSound(target: Target): String?
    protected abstract fun saveSound(target: Target, soundId: String?)
    protected abstract fun sheetTitle(target: Target): String

    /** Name of the choice to have no sound of its own. */
    protected abstract fun noSoundName(target: Target): Int
    protected abstract fun refresh()

    /** Nothing uses the removed sound any more, also not what the page has loaded. */
    protected open fun onSoundRemoved() = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean(STATE_CHOOSING) == true) {
            target = Target(savedInstanceState.getString(STATE_KEY), savedInstanceState.getString(STATE_LABEL))
        }
    }

    // Android may close the app while its file picker is open, so remember what it was for
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_CHOOSING, target != null)
        outState.putString(STATE_KEY, target?.id)
        outState.putString(STATE_LABEL, target?.label)
    }

    override fun onStop() {
        stopPreview()
        super.onStop()
    }

    override fun onDestroyView() {
        sheet?.dismiss()
        super.onDestroyView()
    }

    protected fun choose(newTarget: Target) {
        target = newTarget
        val current = currentSound(newTarget)
        val context = requireContext()
        val sheet = PickerSheet(context, sheetTitle(newTarget), getString(R.string.sound_hint), columns = 3)

        sheet.add(PickerTile(context, WaveformView(context), WAVEFORM_DP, getString(noSoundName(newTarget))), picked = current == null) {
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

    protected fun plus() = ImageView(requireContext()).apply {
        setImageResource(R.drawable.ic_add)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(color(R.color.primary))
    }

    protected fun open(newSheet: PickerSheet) {
        sheet?.dismiss()
        sheet = newSheet
        // A sheet that was replaced also reports being dismissed, and must not stop the new one's sound
        newSheet.setOnDismissListener { if (sheet === newSheet) stopPreview() }
        newSheet.show()
    }

    private fun assign(target: Target, sound: KeySound?) {
        saveSound(target, sound?.id)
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

    private fun confirmRemove(sound: KeySound, target: Target) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, sound.name))
            .setMessage(R.string.sound_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                stopPreview()
                themes.forgetSound(sound.id)
                settings.useTheme(themes.findOrDefault(settings.themeId).id)
                LaunchPad(requireContext()).clearSound(sound.id)
                library.remove(sound)
                onSoundRemoved()
                refresh()
                choose(target)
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

    protected open fun stopPreview() {
        preview?.release()
        preview = null
        playingWaveform?.stop()
        playingWaveform = null
    }

    private companion object {
        const val WAVEFORM_DP = 56
        const val STATE_CHOOSING = "choosing"
        const val STATE_KEY = "key"
        const val STATE_LABEL = "label"
    }
}
