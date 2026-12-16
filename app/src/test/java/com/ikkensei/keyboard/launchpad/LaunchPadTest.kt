package com.ikkensei.keyboard.launchpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchPadTest {
    @Test
    fun itemsSurviveSaving() {
        listOf(
            LaunchItem(LaunchKind.EMOJI, "👍🏽"),
            LaunchItem(LaunchKind.PHRASE, "Address: No. 5\nYangon"),
            LaunchItem(LaunchKind.PHRASE, "မင်္ဂလာပါ"),
            LaunchItem(LaunchKind.STICKER, "packs/abc/001.webp"),
            LaunchItem(LaunchKind.MEME, "memes/1.jpg"),
        ).forEach { assertEquals(it, LaunchItem.decode(it.encode())) }
    }

    @Test
    fun unreadableItemsAreEmpty() {
        assertNull(LaunchItem.decode(""))
        assertNull(LaunchItem.decode("PHRASE:"))
        assertNull(LaunchItem.decode("VIDEO:x"))
    }

    @Test
    fun singleEmojiIsNotAPhrase() {
        assertEquals(LaunchKind.EMOJI, LaunchItem.text("👍🏽").kind)
        assertEquals(LaunchKind.PHRASE, LaunchItem.text("ok 👍🏽").kind)
        assertEquals(LaunchKind.PHRASE, LaunchItem.text("5").kind)
    }

    @Test
    fun capturesSelectionOrTheCurrentLine() {
        assertEquals("on my way", PhraseCapture.from(null, "on my way "))
        assertEquals("second", PhraseCapture.from("", "first\nsecond"))
        assertEquals("two\nlines", PhraseCapture.from("two\nlines", "something else"))
        assertNull(PhraseCapture.from(null, "first\n"))
        assertNull(PhraseCapture.from(null, null))
    }
}
