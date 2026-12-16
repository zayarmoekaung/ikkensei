package com.ikkensei.keyboard.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageSwitcherTest {
    private val languages = listOf("my", "en", "ja", "zh").map { KeyboardLayout(it, it, "direct", "ABC", emptyList()) }

    @Test fun firstTapGoesToTheNextLanguage() {
        val switcher = LanguageSwitcher(languages)
        switcher.toggle()
        assertEquals("en", switcher.current.id)
    }

    @Test fun tapTogglesBetweenTheLastTwoLanguages() {
        val switcher = LanguageSwitcher(languages)
        switcher.select(languages[2])
        val seen = List(3) { switcher.toggle(); switcher.current.id }
        assertEquals(listOf("my", "ja", "my"), seen)
    }

    @Test fun pickingTheCurrentLanguageKeepsTheToggle() {
        val switcher = LanguageSwitcher(languages, currentId = "ja", previousId = "my")
        switcher.select(languages[2])
        switcher.toggle()
        assertEquals("my", switcher.current.id)
    }

    @Test fun unknownSavedLanguageFallsBackToTheFirst() =
        assertEquals("my", LanguageSwitcher(languages, currentId = "removed").current.id)
}
