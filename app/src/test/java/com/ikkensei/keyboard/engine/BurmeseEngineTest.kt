package com.ikkensei.keyboard.engine

import android.view.inputmethod.InputConnection
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test

class BurmeseEngineTest {
    private val text = StringBuilder()
    private var now = 0L
    private var engine = BurmeseEngine(nowMillis = { now })

    /** Just enough of a text field for the engine, with the cursor always at the end. */
    private val field = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(InputConnection::class.java),
    ) { _, method, args ->
        when (method.name) {
            "commitText" -> { text.append(args[0]); true }
            "getTextBeforeCursor" -> text.takeLast(args[0] as Int)
            "getSelectedText" -> null
            "deleteSurroundingText", "deleteSurroundingTextInCodePoints" ->
                { text.setLength(text.length - args[0] as Int); true }
            "beginBatchEdit", "endBatchEdit" -> true
            else -> error("Unexpected call: ${method.name}")
        }
    } as InputConnection

    /** Types space-separated keys. */
    private fun type(keys: String): String {
        text.setLength(0)
        keys.split(" ").forEach { engine.onText(it, field) }
        return text.toString()
    }

    @Test fun wordsTypedAsSpelled() {
        assertEquals("မေ", type("ေ မ"))
        assertEquals("မြန်မာ", type("မ ြ န ် မ ာ"))
        assertEquals("သင်ပုန်းကြီး", type("သ င ် ပ ု န ် း က ြ ီ း"))
        assertEquals("ကျောင်း", type("ေ က ျ ာ င ် း"))
        assertEquals("ကြေး", type("ေ က ြ း"))
        assertEquals("နေမကောင်း", type("ေ န မ ေ က ာ င ် း"))
        assertEquals("ဿေ", type("ေ ဿ"))
    }

    @Test fun eVowelBelongsToTheNextConsonant() = assertEquals("ကမေ", type("က ေ မ"))

    @Test fun stackedConsonants() {
        assertEquals("သတ္တိ", type("သ တ ္ တ ိ"))
        assertEquals("သတ္တေ", type("သ ေ တ ္ တ"))
        assertEquals("သတ္တေ", type("သ တ ္ ေ တ"))
        assertEquals("သင်္ဘော", type("သ င ် ္ ေ ဘ ာ"))
    }

    @Test fun medialsInAnyOrder() {
        assertEquals("မွှေး", type("ေ မ ှ ွ း"))
        assertEquals("မြွှ", type("မ ှ ွ ြ"))
    }

    @Test fun noInvisibleMarkIsLeftBehind() {
        type("က ေ")
        engine.onText(" ", field)
        assertEquals("ကေ ", text.toString())

        type("က ေ")
        engine.finish(field)
        assertEquals("ကေ", text.toString())
        assertEquals("ကမေ", type("က ေ ေ မ"))
    }

    @Test fun backspaceUndoesKeysInTypingOrder() {
        type("က ေ တ ္ တ ြ")
        assertEquals("ကတ္တြေ", text.toString())
        val steps = List(6) { engine.onBackspace(field); text.toString() }
        assertEquals(listOf("ကတ္တေ", "ကတ္ေ", "ကတေ", "က\u200Bေ", "က", ""), steps)
    }

    /** Puts [word] in the field, then types two spaces [gap] ms apart. */
    private fun doubleSpace(word: String, gap: Long = 200): String {
        text.setLength(0)
        text.append(word)
        now += 10_000
        engine.onText(" ", field)
        now += gap
        engine.onText(" ", field)
        return text.toString()
    }

    @Test fun doubleSpaceStacksUnstackedSpelling() {
        mapOf(
            "သင်ဘော" to "သင်္ဘော", "သဒ်ဓါ" to "သဒ္ဓါ", "မင်ဂလာ" to "မင်္ဂလာ", "အင်ဂလိပ်" to "အင်္ဂလိပ်",
            "သင်ကြန်" to "သင်္ကြန်", "သင်ချာ" to "သင်္ချာ", "အင်ကျီ" to "အင်္ကျီ", "တက်ကသိုလ်" to "တက္ကသိုလ်",
            "မန်တလေး" to "မန္တလေး", "ကမ်ဘာ" to "ကမ္ဘာ", "သတ်တဝါ" to "သတ္တဝါ", "ဝတ်ထု" to "ဝတ္ထု",
            "ပစ်စည်း" to "ပစ္စည်း", "ဘဏ်ဍာ" to "ဘဏ္ဍာ", "ပဉ်စ" to "ပဉ္စ", "ပုဂ်ဂိုလ်" to "ပုဂ္ဂိုလ်",
            "ဗုဒ်ဓ" to "ဗုဒ္ဓ", "အိန်ဒိယ" to "အိန္ဒိယ", "နိဗ်ဗာန်" to "နိဗ္ဗာန်", "ပြသ်သနာ" to "ပြဿနာ",
        ).forEach { (typed, expected) -> assertEquals(expected, doubleSpace(typed)) }
    }

    @Test fun doubleSpaceLeavesOrdinaryWordsAlone() {
        listOf("မြန်မာ", "ကျောင်းသား", "စာအုပ်", "နေကောင်းလား", "hello").forEach {
            assertEquals("$it  ", doubleSpace(it))
        }
    }

    @Test fun slowSpacesAreJustSpaces() = assertEquals("သင်ဘော  ", doubleSpace("သင်ဘော", gap = 900))

    @Test fun onlyTheLastWordIsStacked() = assertEquals("သဒ်ဓါ ကမ္ဘာ", doubleSpace("သဒ်ဓါ ကမ်ဘာ"))

    @Test fun repeatingStacksTheNextPair() {
        assertEquals("ဥက်ကဋ္ဌ", doubleSpace("ဥက်ကဋ်ဌ"))
        assertEquals("ဥက္ကဋ္ဌ", doubleSpace(text.toString()))
    }

    @Test fun typingGoesOnWithoutASpace() {
        doubleSpace("သင်ဘော")
        engine.onText("သ", field)
        assertEquals("သင်္ဘောသ", text.toString())
    }

    @Test fun backspaceRightAfterUndoesTheStacking() {
        doubleSpace("သင်ကြား")
        assertEquals("သင်္ကြား", text.toString())
        engine.onBackspace(field)
        assertEquals("သင်ကြား", text.toString())
        engine.onBackspace(field)
        assertEquals("သင်ကြာ", text.toString())
    }

    @Test fun stackKeyAfterAsat() {
        assertEquals("သဒ္ဓါ", type("သ ဒ ် ္ ဓ ါ"))
        assertEquals("သင်္ဘော", type("သ င ် ္ ေ ဘ ာ"))
    }

    @Test fun stackingCanBeTurnedOff() {
        engine = BurmeseEngine(stackOnDoubleSpace = false, nowMillis = { now })
        assertEquals("သင်ဘော  ", doubleSpace("သင်ဘော"))
    }
}
