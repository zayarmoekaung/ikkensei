package com.ikkensei.keyboard.performance

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.sound.Ending
import com.ikkensei.keyboard.sound.KeyVoice
import com.ikkensei.keyboard.sound.PcmClip
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

/**
 * Plays a performance again into memory, the way [com.ikkensei.keyboard.sound.KeySounds] played it live.
 * No microphone is involved, so nothing else can be heard on it.
 *
 * @param voiceOf the sound of a key, or null for a plain click
 * @param libraryVoice the sound of a launch pad button, or null if it is gone
 */
class Soundtrack(
    private val voiceOf: (Key, String) -> KeyVoice?,
    private val libraryVoice: (String) -> KeyVoice?,
    private val clipOf: (KeyVoice) -> PcmClip,
) {
    private class Note(val clip: PcmClip, val rate: Float, val from: Long, val until: Long?, val fadeMillis: Long) {
        val end get() = if (until != null) until + fadeMillis else from + (clip.millis / rate).toLong()
    }

    private val clips = mutableMapOf<String, PcmClip>()

    /** Lasts until the last sound has faded, and a moment longer. */
    fun render(performance: Performance): PcmClip {
        val notes = notes(performance.moments)
        val end = maxOf(performance.moments.maxOf { it.at }, notes.maxOfOrNull { it.end } ?: 0) + TAIL_MILLIS
        val mix = FloatArray((end * SAMPLE_RATE / 1000).toInt())
        notes.forEach { add(it, mix) }
        // Many notes at once can be louder than a file can hold. Turning everything down keeps them clean.
        val loudest = mix.maxOf { abs(it) }
        val volume = if (loudest > LIMIT) LIMIT / loudest else 1f
        return PcmClip(ShortArray(mix.size) { (mix[it] * volume).toInt().toShort() }, SAMPLE_RATE)
    }

    private fun notes(moments: List<Moment>): List<Note> = moments.mapIndexedNotNull { i, moment ->
        when (moment) {
            is Moment.Press -> {
                val voice = voiceOf(moment.key, moment.spot) ?: return@mapIndexedNotNull Note(CLICK, 1f, moment.at, null, 0)
                // Pressing the key again cuts off what is left of the note
                val over = moments.drop(i + 1).firstOrNull {
                    it is Moment.Release && it.key.soundId == moment.key.soundId || it is Moment.Press && it.key.soundId == moment.key.soundId
                }
                note(voice, moment.at, over?.at ?: moment.at)
            }
            is Moment.Sound -> libraryVoice(moment.sound)?.let { note(it.copy(once = true), moment.at, moment.at) }
            else -> null
        }
    }

    private fun note(voice: KeyVoice, from: Long, released: Long): Note {
        val clip = clips.getOrPut("${voice.fromPack} ${voice.sound}") { clipOf(voice) }
        val until = if (voice.once) null else maxOf(released, from + voice.ending.minMillis)
        return Note(clip, voice.rate, from, until, voice.ending.fadeStepMillis * Ending.FADE_STEPS)
    }

    private fun add(note: Note, mix: FloatArray) {
        val samples = note.clip.samples
        if (samples.isEmpty()) return
        val start = (note.from * SAMPLE_RATE / 1000).toInt()
        val fadeAt = note.until?.let { (it * SAMPLE_RATE / 1000).toInt() } ?: Int.MAX_VALUE
        val fade = note.fadeMillis * SAMPLE_RATE / 1000f
        val step = note.rate.toDouble() * note.clip.sampleRate / SAMPLE_RATE
        var position = 0.0
        for (i in start until mix.size) {
            val volume = if (i < fadeAt) 1f else 1f - (i - fadeAt) / fade
            if (volume <= 0) return
            val index = position.toInt()
            val following = if (index + 1 < samples.size) samples[index + 1] else if (note.until != null) samples[0] else 0
            val part = (position - index).toFloat()
            mix[i] += (samples[index] * (1 - part) + following * part) * volume
            position += step
            if (position >= samples.size) {
                if (note.until == null) return
                position %= samples.size
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        private const val TAIL_MILLIS = 700L
        private const val LIMIT = 30_000f

        /** Stands in for Android's own click, which apps can play but not read. */
        private val CLICK = Random(1).let { random ->
            PcmClip(ShortArray(SAMPLE_RATE / 40) { (random.nextDouble(-1.0, 1.0) * exp(-it / 90.0) * 7000).toInt().toShort() }, SAMPLE_RATE)
        }
    }
}
