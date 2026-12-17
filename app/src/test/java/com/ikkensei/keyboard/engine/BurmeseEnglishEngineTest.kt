package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.FakeField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BurmeseEnglishEngineTest {
    private val fake = FakeField()
    private val field = fake.connection
    private val engine = BurmeseEnglishEngine()
    private val text get() = fake.text.toString()

    private fun type(keys: String) = keys.split(" ").forEach { engine.onText(it, field) }
    private fun space() = engine.onText(" ", field)

    private val hello = "ဟ ယ ် လ ိ ု"

    @Test fun theWordIsUnderlinedUntilSpaceTakesTheFirstSuggestion() {
        fake.text.append("oh ")
        type(hello)
        assertEquals("oh ဟယ်လို", text)
        assertEquals("ဟယ်လို".length, fake.composing)
        assertEquals("hello", engine.suggestions.first())
        assertEquals("helo", engine.suggestions.last()) // spelled out
        space()
        assertEquals("oh hello ", text)
        assertTrue(engine.suggestions.isEmpty())
    }

    @Test fun keysGoInSpellingOrder() {
        fake.text.append("a ")
        type("ေ ဘ ဘ ီ") // ဘေဘီ
        assertEquals("a ဘေဘီ", text)
        space()
        assertEquals("a baby ", text)
    }

    @Test fun sentencesStartWithACapital() {
        type(hello)
        space()
        type("ယ ူ")
        engine.onText("?", field)
        space()
        type("ယ ူ")
        space()
        assertEquals("Hello you? You ", text)
    }

    @Test fun pickingAddsASpaceThatPunctuationTakesBack() {
        fake.text.append("a ")
        type(hello)
        engine.pick("halo", field)
        assertEquals("a halo ", text)
        space() // out of habit
        assertEquals("a halo ", text)
        type("ယ ူ")
        engine.pick("you", field)
        engine.onText(",", field)
        assertEquals("a halo you,", text)
    }

    @Test fun backspaceUndoesKeysThenText() {
        fake.text.append("a")
        type("ယ ူ")
        engine.onBackspace(field)
        assertEquals("aယ", text)
        engine.onBackspace(field)
        assertEquals("a", text)
        assertTrue(engine.suggestions.isEmpty())
        engine.onBackspace(field)
        assertEquals("", text)
    }

    @Test fun nothingIsTypedIntoTextThatTheAppCleared() {
        type(hello)
        fake.clear() // as a chat app does after sending
        engine.finish(field)
        assertEquals("", text)
        type("ယ ူ")
        space()
        assertEquals("You ", text)
    }

    @Test fun namesComeFirstWhenNoWordSoundsLikeThem() {
        type("ေ အ ာ င ် ေ အ ာ င ်")
        assertEquals("Aungaung", engine.suggestions.first())
    }
}
