package com.ikkensei.keyboard.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

class LayoutsTest {
    private fun textKeys(layout: KeyboardLayout) =
        layout.rows.flatten().filter { it.action == KeyAction.TEXT }

    @Test fun burmeseLayoutCanTypeEveryBurmeseCharacter() {
        val reachable = textKeys(Layouts.burmese).flatMap { listOf(it.output(false), it.output(true)) }
        // Skips U+1022, 1028 and 1033-1035 (Mon/Shan). U+104E is typed as part of ၎င်း.
        val needed = (('\u1000'..'\u1021') + ('\u1023'..'\u1027') + ('\u1029'..'\u1032') +
            ('\u1036'..'\u104D') + '\u104F').map { it.toString() }
        assertEquals(emptyList<String>(), needed - reachable.toSet())
    }

    @Test fun noBurmeseCharacterIsOnTwoKeys() {
        val all = textKeys(Layouts.burmese).flatMap { listOf(it.output(false), it.output(true)) }
        assertEquals(all.distinct(), all)
    }

    @Test fun englishInBurmeseLettersHasEnglishDigits() {
        val keys = textKeys(Layouts.burmeseEnglish)
        assertEquals("1234567890,.", keys.map { it.label }.filter { it.single() < '\u1000' }.joinToString(""))
        assertEquals(textKeys(Layouts.burmese).map { it.shift }, keys.map { it.shift })
        assertEquals(listOf("、", "。"), textKeys(Layouts.burmeseJapanese).map { it.label }.takeLast(2))
        assertEquals(listOf("，", "。"), textKeys(Layouts.burmeseChinese).map { it.label }.takeLast(2))
    }

    @Test fun shiftStillUppercasesEnglish() {
        val q = textKeys(Layouts.english).first { it.label == "q" }
        assertEquals("Q", q.output(true))
        assertEquals("q", q.output(false))
    }

    private fun symbolPages(language: KeyboardLayout) =
        listOf(Layouts.symbols(language), Layouts.symbols(language, more = true))

    @Test fun englishCanTypeEveryAsciiCharacter() {
        val keys = (symbolPages(Layouts.english) + Layouts.english).flatMap(::textKeys)
        val reachable = keys.flatMap { listOf(it.output(false), it.output(true)) }.toSet()
        assertEquals(emptyList<String>(), ('!'..'~').map { it.toString() } - reachable)
    }

    @Test fun everyLanguageCanTypeAsciiDigitsAndSymbols() = Layouts.all.forEach { language ->
        // Symbols pages have no shift, so only unshifted output counts
        val reachable = symbolPages(language).flatMap(::textKeys).map { it.output(false) }.toSet()
        assertEquals(emptyList<String>(), ('!'..'~').filterNot { it.isLetter() }.map { it.toString() } - reachable)
    }

    @Test fun pagesKeepTheSameHeight() = Layouts.all.forEach { language ->
        symbolPages(language).forEach { assertEquals(language.rows.size, it.rows.size) }
    }

    @Test fun everyKeyOnAPageCanHaveItsOwnSound() = Layouts.all.forEach { language ->
        (symbolPages(language) + language).forEach { page ->
            val ids = page.rows.flatten().map { it.soundId }
            assertEquals(ids.distinct(), ids)
        }
    }

    @Test fun shufflingOnlyMovesTheKeysThatTypeCharacters() = Layouts.all.forEach { language ->
        (symbolPages(language) + language).forEach { page ->
            val shuffled = page.shuffled(Random(1))
            assertNotEquals(textKeys(page), textKeys(shuffled))
            assertEquals(textKeys(page).toSet(), textKeys(shuffled).toSet())
            fun others(layout: KeyboardLayout) = layout.rows.map { row -> row.map { key -> key.takeIf { it.action != KeyAction.TEXT } } }
            assertEquals(others(page), others(shuffled))
        }
    }

    @Test fun shufflingStaysTheSameForOneSeed() {
        assertEquals(Layouts.english.shuffled(Random(7)), Layouts.english.shuffled(Random(7)))
        assertNotEquals(Layouts.english.shuffled(Random(7)), Layouts.english.shuffled(Random(8)))
    }

    @Test fun symbolsPagesLeadBackToLetters() = Layouts.all.forEach { language ->
        symbolPages(language).forEach { page ->
            assertEquals(1, page.rows.flatten().count { it.action == KeyAction.LETTERS && it.label == language.lettersLabel })
        }
    }
}
