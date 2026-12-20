package com.ikkensei.keyboard.performance

import com.ikkensei.keyboard.FakeField
import com.ikkensei.keyboard.engine.EngineOptions
import com.ikkensei.keyboard.launchpad.KeyRecorder
import com.ikkensei.keyboard.launchpad.KeyStep
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.sound.Ending
import com.ikkensei.keyboard.sound.KeyVoice
import com.ikkensei.keyboard.sound.PcmClip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceTest {
    private var now = 10_000L
    private val recorder = PerformanceRecorder(KeyRecorder(FakeField().connection, EngineOptions()) { now }) { now }

    /** Pressed at [from], let go at [to], which is when its text comes. */
    private fun tap(name: String, from: Long, to: Long) {
        val key = Key(name)
        recorder.onPress(key, name, from)
        now = to
        recorder.onRelease(key, name, to)
        recorder.onStep(KeyStep.Text(name), "burmese", key)
    }

    private fun Performance.texts() = moments.filterIsInstance<Moment.Typed>().map { it.at to it.text }

    @Test fun nothingPressedIsNoPerformance() {
        recorder.onPage(Layouts.english, ShiftMode.OFF)
        assertNull(recorder.finish())
    }

    @Test fun textShowsWhenItsKeyIsPressedAndTheWaitBeforeIsLeftOut() {
        recorder.onPage(Layouts.english, ShiftMode.OFF)
        tap("ဘ", 20_000, 20_300)
        tap("ာ", 20_400, 21_000)
        val performance = recorder.finish()!!
        assertEquals(listOf(500L to "ဘ", 900L to "ဘာ"), performance.texts())
        assertEquals(0L, performance.moments.first().at)
    }

    @Test fun keysLetGoInAnotherOrderStillTypeForward() {
        val (a, b) = Key("a") to Key("b")
        recorder.onPress(a, "", 20_000)
        recorder.onPress(b, "", 20_100)
        now = 20_200
        recorder.onRelease(b, "", now)
        recorder.onStep(KeyStep.Text("b"), "direct", b)
        now = 20_300
        recorder.onRelease(a, "", now)
        recorder.onStep(KeyStep.Text("a"), "direct", a)
        assertEquals(listOf(600L to "b", 600L to "ba"), recorder.finish()!!.texts())
    }

    @Test fun enterIsANewLineAndDeletingNothingShowsNothing() {
        now = 20_000
        recorder.onStep(KeyStep.Backspace, "direct")
        recorder.onStep(KeyStep.Text("a"), "direct")
        recorder.onStep(KeyStep.Enter, "direct")
        recorder.onStep(KeyStep.Text("b"), "direct")
        assertEquals(listOf("", "a", "a\n", "a\nb"), recorder.finish()!!.texts().map { it.second })
    }

    @Test fun keysLightUpAndFade() {
        recorder.onPage(Layouts.english, ShiftMode.ONCE)
        tap("a", 20_000, 20_400)
        val playback = Playback(recorder.finish()!!)
        assertTrue(playback.sceneAt(0).lit.isEmpty())
        assertEquals(ShiftMode.ONCE, playback.sceneAt(1).shift)
        assertEquals(1f, playback.sceneAt(700).lit.values.single())
        assertTrue(playback.sceneAt(1000).lit.values.single() in 0.1f..0.9f)
        assertTrue(playback.sceneAt(1100).lit.isEmpty())
        assertEquals("a", playback.sceneAt(1100).text)
    }

    private val rate = Soundtrack.SAMPLE_RATE

    /** Ends where it starts, so it repeats without a seam. */
    private val tone = PcmClip(ShortArray(rate / 10) { (sin(2 * PI * 440 * it / rate) * 8000).toInt().toShort() }, rate)

    private fun voice(rate: Float = 1f, once: Boolean = false) = KeyVoice("x", fromPack = true, rate, once, Ending.CRISP)

    private fun render(voice: KeyVoice?) =
        Soundtrack({ _, _ -> voice }, { KeyVoice(it, false, 1f, once = true, Ending.SOFT) }, { tone }).render(recorder.finish()!!)

    private fun PcmClip.part(from: Int, to: Int) = samples.slice(from * rate / 1000 until to * rate / 1000).map { it.toInt() }
    private fun PcmClip.loudest(from: Int, to: Int) = part(from, to).maxOf { abs(it) }
    private fun PcmClip.waves(from: Int, to: Int) = part(from, to).zipWithNext().count { (a, b) -> a < 0 && b >= 0 }.toDouble()

    @Test fun heldNotesLastAsLongAsTheKey() {
        tap("a", 20_000, 20_600)
        val sound = render(voice())
        assertEquals(0, sound.loudest(0, 499))
        assertTrue(sound.loudest(510, 600) > 7500)
        assertTrue(sound.loudest(1000, 1095) > 7500)
        assertEquals(0, sound.loudest(1135, 1500))
        assertEquals(264.0, sound.waves(500, 1100), 2.0)
    }

    @Test fun onceSoundsPlayToTheirEnd() {
        tap("a", 20_000, 20_010)
        val sound = render(voice(once = true))
        assertTrue(sound.loudest(580, 598) > 7500)
        assertEquals(0, sound.loudest(602, 1000))
    }

    @Test fun pitchFollowsTheRate() {
        tap("a", 20_000, 21_000)
        assertEquals(440.0, render(voice(rate = 2f)).waves(500, 1000), 3.0)
    }

    @Test fun manyNotesAtOnceDoNotOverflow() {
        repeat(10) { recorder.onPress(Key("k$it"), "", 20_000) }
        now = 20_500
        val sound = render(voice())
        assertTrue(sound.loudest(500, 900) in 29_000..30_001)
        assertEquals(176.0, sound.waves(550, 950), 2.0)
    }

    @Test fun plainKeysClickAndLaunchPadSoundsAreHeard() {
        tap("a", 20_000, 20_050)
        now = 21_000
        recorder.onSound("fah")
        val sound = render(null)
        assertTrue(sound.loudest(500, 505) > 3000)
        assertTrue(sound.loudest(1500, 1600) > 7500)
    }
}
