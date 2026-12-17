package com.ikkensei.keyboard.launchpad

import com.ikkensei.keyboard.FakeField
import com.ikkensei.keyboard.engine.EngineOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyRecordingTest {
    private var now = 0L
    private val recorder = KeyRecorder(FakeField().connection, EngineOptions()) { now }

    private fun type(keys: String, engine: String, millisApart: Long = 100) = keys.split("|").forEach {
        now += millisApart
        recorder.add(KeyStep.Text(it), engine)
    }

    /** Saves and loads it first, as a button does. */
    private fun replay(recording: KeyRecording?): String {
        val field = FakeField()
        val player = KeyPlayer(EngineOptions())
        KeyRecording.decode(recording!!.encode())!!.steps.forEach { step ->
            player.play(step, field.connection) { field.text.append("\n") }
        }
        player.finish(field.connection)
        return field.text.toString()
    }

    @Test fun textAndEnter() {
        type("g|g", "direct")
        recorder.add(KeyStep.Enter, "direct")
        val recording = recorder.finish()
        assertEquals("gg⏎", recording?.label)
        assertEquals("gg\n", replay(recording))
    }

    @Test fun burmeseIsSpelledLikeWhenItWasTyped() {
        type("ေ|က|ျ|ာ|င|်|း", "burmese")
        recorder.add(KeyStep.Enter, "burmese")
        type("o|k", "direct")
        val recording = recorder.finish()
        assertEquals("ကျောင်း⏎ok", recording?.label)
        assertEquals("ကျောင်း\nok", replay(recording))
    }

    @Test fun onlyQuickDoubleSpacesStack() {
        type("သ|ဒ|်|ဓ|ါ| | ", "burmese")
        assertEquals("သဒ္ဓါ", replay(recorder.finish()))
    }

    @Test fun slowSpacesStaySpaces() {
        type("သ|ဒ|်|ဓ|ါ| ", "burmese")
        type(" ", "burmese", millisApart = 2000)
        assertEquals("သဒ်ဓါ  ", replay(recorder.finish()))
    }

    @Test fun backspaceIsReplayed() {
        recorder.add(KeyStep.Backspace, "direct")
        type("a|b", "direct")
        recorder.add(KeyStep.Backspace, "direct")
        recorder.add(KeyStep.Literal("👍"), "direct")
        val recording = recorder.finish()
        assertEquals("⌫a👍", recording?.label)
        assertEquals("a👍", replay(recording))
    }

    @Test fun suggestedWordsAreReplayed() {
        type("အ|ိ|ု|င|်", "burmese_english")
        recorder.add(KeyStep.Pick("I'll"), "burmese_english")
        type("ဂ|ိ|ု", "burmese_english")
        recorder.add(KeyStep.Enter, "burmese_english")
        val recording = recorder.finish()
        assertEquals("I'll go⏎", recording?.label)
        assertEquals("I'll go\n", replay(recording))
    }

    @Test fun nothingTypedIsNoRecording() = assertNull(recorder.finish())

    @Test fun unreadableRecordingsAreIgnored() {
        assertNull(KeyRecording.decode("gg"))
        assertNull(KeyRecording.decode("{}"))
    }
}
