package com.ikkensei.keyboard.sound

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcmClipTest {
    private fun loud(frames: Int) = ShortArray(frames) { if (it % 2 == 0) 10_000 else -10_000 }

    @Test fun longRecordingsAreCutToTheLimit() {
        val sound = PcmClip(loud(44_100 * 5), 44_100).toKeySound()!!
        assertEquals(PcmClip.MAX_MILLIS, sound.millis)
    }

    @Test fun silenceAtTheStartIsSkipped() {
        val sound = PcmClip(ShortArray(8_000) + loud(8_000), 8_000).toKeySound()!!
        assertEquals(1000, sound.millis)
        assertEquals(-10_000, sound.samples[101].toInt())
    }

    @Test fun shortSoundsArePaddedSoTheyDontBuzzWhenHeld() {
        val sound = PcmClip(loud(80), 8_000).toKeySound()!!
        assertEquals(PcmClip.MIN_MILLIS, sound.millis)
        assertEquals(0, sound.samples.last().toInt())
    }

    @Test fun silenceIsNotASound() = assertNull(PcmClip(ShortArray(8_000), 8_000).toKeySound())

    @Test fun stereoBecomesMonoAndHighRatesAreHalved() {
        val stereo = shortArrayOf(100, 300, -100, -300)
        assertArrayEquals(shortArrayOf(200, -200), PcmClip.fromInterleaved(stereo, 2, 44_100).samples)
        val highRate = PcmClip.fromInterleaved(shortArrayOf(100, 300, 500, 700), 1, 96_000)
        assertEquals(48_000, highRate.sampleRate)
        assertArrayEquals(shortArrayOf(200, 600), highRate.samples)
    }

    @Test fun wavCanBeReadBack() {
        val clip = PcmClip.fromWav(PcmClip(shortArrayOf(1, -2, 3), 8_000).toWav())
        assertEquals(8_000, clip.sampleRate)
        assertArrayEquals(shortArrayOf(1, -2, 3), clip.samples)
    }

    @Test fun peaksFollowTheSoundAndLeaveOutSilenceAtTheEnd() {
        val clip = PcmClip(ShortArray(100) { 10_000 } + ShortArray(100) { -2_500 } + ShortArray(800), 1_000)
        assertArrayEquals(floatArrayOf(1f, 0.5f), clip.peaks(2), 0.001f)
        assertEquals(200, clip.audibleMillis)
        assertArrayEquals(FloatArray(3), PcmClip(ShortArray(10), 1_000).peaks(3), 0f)
    }

    @Test fun builtInSoundsCanBeDrawn() = File("src/main/res/raw").listFiles()!!.forEach {
        assertEquals(1f, PcmClip.fromWav(it.readBytes()).peaks(17).max(), 0.001f)
    }

    @Test fun wavHeaderMatchesTheData() {
        val wav = ByteBuffer.wrap(PcmClip(shortArrayOf(1, -2, 3), 8_000).toWav()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(50, wav.capacity())
        assertEquals(42, wav.getInt(4))
        assertEquals(8_000, wav.getInt(24))
        assertEquals(6, wav.getInt(40))
        assertEquals(-2, wav.getShort(46).toInt())
    }

    @Test fun preparingASoundAgainChangesNothing() {
        val files = java.io.File("src/main/res/raw").listFiles()!!.filter { it.extension == "wav" } +
            java.io.File("src/main/assets/sound_packs").walk().filter { it.extension == "wav" }
        for (file in files) {
            val once = PcmClip.fromWav(file.readBytes()).toKeySound()!!
            assertArrayEquals(file.name, once.samples, once.toKeySound()!!.samples)
        }
    }
}
