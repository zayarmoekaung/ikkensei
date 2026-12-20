package com.ikkensei.keyboard.sound

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Theme
import kotlin.math.pow

/** @param minMillis how long the sound is heard at least, however short the tap */
enum class Ending(val minMillis: Long, val fadeStepMillis: Long) {
    SOFT(minMillis = 150, fadeStepMillis = 15),

    /** For packs: a note has to be gone before the next one in a fast tune. */
    CRISP(minMillis = 0, fadeStepMillis = 5);

    companion object {
        const val FADE_STEPS = 6
    }
}

/**
 * What a key sounds like.
 * @param sound its id, in the pack if [fromPack] and otherwise in the [SoundLibrary]
 * @param rate how fast it is played, which sets the pitch
 * @param once plays to the end, instead of repeating while the key is held
 */
data class KeyVoice(val sound: String, val fromPack: Boolean, val rate: Float, val once: Boolean, val ending: Ending)

/**
 * Finds the sound of a key. What the [theme] says about it comes first, then the [pack].
 * @param known the sounds that the theme names, without those that are no longer there
 */
class KeyVoices(private val theme: Theme?, private val pack: SoundPack?, known: List<KeySound>) {
    private val known = known.associateBy { it.id }

    /** Null is Android's standard click. @param spot see [SoundPack.assignmentFor] */
    fun find(key: Key, spot: String): KeyVoice? {
        known[theme?.style(key, spot)?.get(Part.SOUND)]?.let { return of(it) }
        val assignment = pack?.assignmentFor(key, spot) ?: return null
        return KeyVoice(
            assignment.sound,
            fromPack = true,
            rate = 2f.pow(assignment.semitones / 12f),
            once = pack.sounds.getValue(assignment.sound).once,
            ending = Ending.CRISP,
        )
    }

    companion object {
        fun of(sound: KeySound) = KeyVoice(sound.id, fromPack = false, rate = 1f, once = sound.once, ending = Ending.SOFT)
    }
}
