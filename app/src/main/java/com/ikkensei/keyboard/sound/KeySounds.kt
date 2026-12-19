package com.ikkensei.keyboard.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Theme
import kotlin.math.pow

/**
 * Plays a key's sound from the moment it is pressed until it is released, repeating while it is held.
 * Sounds that a pack marks as "once" play to their end instead.
 *
 * What the [theme] says about a key comes first, then the [pack], then Android's standard click.
 *
 * @param assigned sounds of buttons that aren't keys, by their id
 * @param hideKeys true in password fields and while ultra privacy is at work. Every key then makes the same standard click, because
 *   different sounds would let someone nearby hear what is being typed.
 */
class KeySounds(
    context: Context,
    private val assigned: Map<String, String> = emptyMap(),
    private val theme: Theme? = null,
    private val pack: InstalledPack? = null,
    private val hideKeys: () -> Boolean,
    private val onLoaded: (() -> Unit)? = null,
) {
    private class Voice(val sample: Int, val rate: Float = 1f, val once: Boolean = false, val ending: Ending)
    private class Playing(val stream: Int, val startedAt: Long, val ending: Ending)

    /** @param minMillis how long the sound is heard at least, however short the tap */
    private enum class Ending(val minMillis: Long, val fadeStepMillis: Long) {
        SOFT(minMillis = 150, fadeStepMillis = 15),

        /** For packs: a note has to be gone before the next one in a fast tune. */
        CRISP(minMillis = 0, fadeStepMillis = 5),
    }

    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val playing = mutableMapOf<String, Playing>()
    private val loaded = mutableSetOf<Int>()
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(ATTRIBUTES)
        .build()

    private val samples: Map<String, Int>
    private val onceSamples = mutableSetOf<Int>()
    private val packSamples: Map<String, Int>

    init {
        var finished = 0
        pool.setOnLoadCompleteListener { _, sample, status ->
            if (status == 0) loaded += sample
            if (++finished == samples.size + packSamples.size) onLoaded?.invoke()
        }
        val library = SoundLibrary(context)
        samples = (assigned.values + theme?.all(Part.SOUND).orEmpty()).distinct().mapNotNull { id ->
            library.find(id)?.let { sound ->
                val sample = if (sound.file != null) pool.load(sound.file.path, 1) else pool.load(context, sound.raw, 1)
                if (sound.once) onceSamples += sample
                id to sample
            }
        }.toMap()
        packSamples = pack?.let { SoundPacks(context).load(it, pool) }.orEmpty()
    }

    private fun voiceFor(key: Key, spot: String): Voice? {
        samples[theme?.style(key, spot)?.get(Part.SOUND)]?.let { return Voice(it, once = it in onceSamples, ending = Ending.SOFT) }
        pack?.pack?.assignmentFor(key, spot)?.let { assignment ->
            return Voice(
                sample = packSamples.getValue(assignment.sound),
                rate = 2f.pow(assignment.semitones / 12f),
                once = pack.pack.sounds.getValue(assignment.sound).once,
                ending = Ending.CRISP,
            )
        }
        return null
    }

    /** @param spot see [SoundPack.assignmentFor] */
    fun press(key: Key, spot: String) {
        if (hideKeys()) return standardClick()
        val voice = voiceFor(key, spot)
        if (voice == null || voice.sample !in loaded) return standardClick(key.action)
        start(key.soundId, voice)
    }

    /** For buttons that aren't keys: plays the whole sound, even after a quick tap. Returns false if [id] has none of its own. */
    fun press(id: String): Boolean {
        val sample = samples[assigned[id]]?.takeIf { it in loaded } ?: return false
        start(id, Voice(sample, once = true, ending = Ending.SOFT))
        return true
    }

    private fun start(id: String, voice: Voice) {
        playing.remove(id)?.let { pool.stop(it.stream) }
        val stream = pool.play(voice.sample, 1f, 1f, 1, if (voice.once) 0 else REPEAT, voice.rate)
        if (stream != 0 && !voice.once) {
            playing[id] = Playing(stream, SystemClock.uptimeMillis(), voice.ending)
        }
    }

    /** Stops a held sound with a short fade, because cutting it dead would crackle. */
    fun release(id: String) {
        val sound = playing.remove(id) ?: return
        val wait = maxOf(0, sound.ending.minMillis - (SystemClock.uptimeMillis() - sound.startedAt))
        for (step in 1..FADE_STEPS) {
            val volume = 1f - step.toFloat() / FADE_STEPS
            handler.postDelayed({ pool.setVolume(sound.stream, volume, volume) }, wait + step * sound.ending.fadeStepMillis)
        }
        handler.postDelayed({ pool.stop(sound.stream) }, wait + (FADE_STEPS + 1) * sound.ending.fadeStepMillis)
    }

    fun standardClick(action: KeyAction? = null) {
        val effect = when (action) {
            KeyAction.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
            KeyAction.ENTER -> AudioManager.FX_KEYPRESS_RETURN
            KeyAction.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
            else -> AudioManager.FX_KEYPRESS_STANDARD
        }
        audio.playSoundEffect(effect, STANDARD_VOLUME)
    }

    /** Silences every held sound, e.g. when the keyboard closes under a held key. */
    fun stopAll() {
        playing.values.forEach { pool.stop(it.stream) }
        playing.clear()
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        pool.release()
        playing.clear()
    }

    companion object {
        private const val MAX_STREAMS = 12
        private const val REPEAT = -1
        private const val FADE_STEPS = 6
        private const val STANDARD_VOLUME = 0.5f

        /** Treated as interface sounds, so silent mode mutes them */
        val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
