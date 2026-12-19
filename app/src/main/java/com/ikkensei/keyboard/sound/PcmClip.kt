package com.ikkensei.keyboard.sound

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** Uncompressed mono audio, and the clean-up that turns any recording into a key sound. */
class PcmClip(val samples: ShortArray, val sampleRate: Int) {

    val millis: Int get() = (samples.size * 1000L / sampleRate).toInt()

    /**
     * Starts at the first audible moment, so the key responds at once, and cuts to [MAX_MILLIS].
     * Very short sounds get silence after them up to [MIN_MILLIS], because a held key repeats its sound.
     * Returns null if there is nothing to hear.
     */
    fun toKeySound(): PcmClip? {
        val start = samples.indexOfFirst { it > AUDIBLE || it < -AUDIBLE }
        if (start < 0) return null
        if (isReady(start)) return this
        val end = minOf(samples.size, start + frames(MAX_MILLIS))
        val cut = samples.copyOfRange(start, end)
        fadeEdges(cut)
        return PcmClip(cut.copyOf(maxOf(cut.size, frames(MIN_MILLIS))), sampleRate)
    }

    /**
     * Whether this already starts at once, ends quietly and has a good length, as after [toKeySound].
     * Without this, a sound would lose a little more of its start each time a theme with it is passed on.
     */
    private fun isReady(start: Int) = start < frames(SOON_MILLIS) && samples.first().toInt() == 0 && samples.last().toInt() == 0 &&
        samples.size in frames(MIN_MILLIS)..frames(MAX_MILLIS)

    /** For sounds made to repeat without a seam: only the length is limited. */
    fun toLoop(): PcmClip? {
        if (samples.none { it > AUDIBLE || it < -AUDIBLE }) return null
        return PcmClip(samples.copyOf(minOf(samples.size, frames(MAX_MILLIS))), sampleRate)
    }

    /** A few milliseconds of fade, so cutting mid-wave doesn't crackle. */
    private fun fadeEdges(clip: ShortArray) {
        val length = minOf(frames(FADE_MILLIS), clip.size / 2)
        for (i in 0 until length) {
            clip[i] = (clip[i] * i / length).toShort()
            val last = clip.size - 1 - i
            clip[last] = (clip[last] * i / length).toShort()
        }
    }

    private fun frames(millis: Int) = (sampleRate * millis.toLong() / 1000).toInt()

    /** The loudest moment in each of [count] equal parts, from 0 to 1. Silence at the end is left out. */
    fun peaks(count: Int): FloatArray {
        val end = audibleEnd()
        val peaks = FloatArray(count) { part ->
            val from = (end.toLong() * part / count).toInt()
            val to = (end.toLong() * (part + 1) / count).toInt()
            (from until to).maxOfOrNull { abs(samples[it].toInt()) }?.toFloat() ?: 0f
        }
        val loudest = peaks.max()
        return if (loudest == 0f) peaks else FloatArray(count) { sqrt(peaks[it] / loudest) } // closer to how loud it seems
    }

    /** Length without the silence at the end. */
    val audibleMillis: Int get() = (audibleEnd() * 1000L / sampleRate).toInt()

    private fun audibleEnd() = samples.indexOfLast { it > AUDIBLE || it < -AUDIBLE } + 1

    fun toWav(): ByteArray {
        val dataSize = samples.size * 2
        return ByteBuffer.allocate(WAV_HEADER + dataSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataSize); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate); putInt(sampleRate * 2)
            putShort(2); putShort(16)
            put("data".toByteArray()); putInt(dataSize)
            samples.forEach(::putShort)
        }.array()
    }

    companion object {
        const val MAX_MILLIS = 2000
        const val MIN_MILLIS = 300
        private const val SOON_MILLIS = 25 // nobody notices a start this late
        private const val FADE_MILLIS = 5
        private const val WAV_HEADER = 44
        private const val AUDIBLE = 330 // about 1% of full volume

        /** Reads back a file written by [toWav]. The built-in sounds have the same simple layout. */
        fun fromWav(wav: ByteArray): PcmClip {
            val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
            val rate = buffer.getInt(24)
            buffer.position(WAV_HEADER)
            return PcmClip(ShortArray(buffer.remaining() / 2) { buffer.getShort() }, rate)
        }

        /** Mixes interleaved [channels] down to one, and halves sample rates that SoundPool may not accept. */
        fun fromInterleaved(samples: ShortArray, channels: Int, sampleRate: Int): PcmClip {
            var mono = ShortArray(samples.size / channels) { frame ->
                var sum = 0
                for (channel in 0 until channels) sum += samples[frame * channels + channel]
                (sum / channels).toShort()
            }
            var rate = sampleRate
            while (rate > 48_000) {
                val full = mono
                mono = ShortArray(full.size / 2) { ((full[it * 2] + full[it * 2 + 1]) / 2).toShort() }
                rate /= 2
            }
            return PcmClip(mono, rate)
        }
    }
}
