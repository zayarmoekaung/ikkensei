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

/**
 * Plays a key's sound from the moment it is pressed until it is released, repeating while it is held.
 * Keys without their own sound get [defaultSound], or Android's standard click.
 *
 * @param hideKeys true in password fields. Every key then makes the same standard click, because
 *   different sounds would let someone nearby hear what is being typed.
 */
class KeySounds(
    private val context: Context,
    private val assigned: Map<String, String>,
    private val defaultSound: String?,
    private val hideKeys: () -> Boolean,
) {
    private class Playing(val stream: Int, val startedAt: Long)

    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val playing = mutableMapOf<String, Playing>()
    private val loaded = mutableSetOf<Int>()
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(ATTRIBUTES)
        .build()

    private val samples: Map<String, Int>

    init {
        pool.setOnLoadCompleteListener { _, sample, status -> if (status == 0) loaded += sample }
        val library = SoundLibrary(context)
        samples = (assigned.values + listOfNotNull(defaultSound)).distinct().mapNotNull { id ->
            library.find(id)?.let { sound ->
                id to if (sound.file != null) pool.load(sound.file.path, 1) else pool.load(context, sound.raw, 1)
            }
        }.toMap()
    }

    fun press(key: Key) {
        if (hideKeys()) return standardClick()
        val sample = samples[assigned[key.soundId] ?: defaultSound]
        if (sample == null || sample !in loaded) return standardClick(key.action)
        playing.remove(key.soundId)?.let { pool.stop(it.stream) }
        val stream = pool.play(sample, 1f, 1f, 1, REPEAT, 1f)
        if (stream != 0) playing[key.soundId] = Playing(stream, SystemClock.uptimeMillis())
    }

    /** Stops the sound with a short fade. A quick tap is still heard for [MIN_HEARD_MILLIS]. */
    fun release(key: Key) {
        val sound = playing.remove(key.soundId) ?: return
        pool.setLoop(sound.stream, 0)
        val wait = maxOf(0, MIN_HEARD_MILLIS - (SystemClock.uptimeMillis() - sound.startedAt))
        for (step in 1..FADE_STEPS) {
            val volume = 1f - step.toFloat() / FADE_STEPS
            handler.postDelayed({ pool.setVolume(sound.stream, volume, volume) }, wait + step * FADE_STEP_MILLIS)
        }
        handler.postDelayed({ pool.stop(sound.stream) }, wait + (FADE_STEPS + 1) * FADE_STEP_MILLIS)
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

    /** Silences everything, e.g. when the keyboard closes under a held key. */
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
        private const val MAX_STREAMS = 8
        private const val REPEAT = -1
        private const val MIN_HEARD_MILLIS = 150L
        private const val FADE_STEPS = 6
        private const val FADE_STEP_MILLIS = 15L
        private const val STANDARD_VOLUME = 0.5f

        /** Treated as interface sounds, so silent mode mutes them */
        val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
