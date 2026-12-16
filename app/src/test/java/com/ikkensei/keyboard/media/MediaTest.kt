package com.ikkensei.keyboard.media

import com.ikkensei.keyboard.engine.EmojiClusters
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTest {
    private val groups = EmojiList.parse(File("src/main/assets/emoji.txt").readText())
    private val every = groups.flatten().flatMap { it.variants + it.base }.distinct()

    @Test fun emojiListIsComplete() {
        assertEquals(9, groups.size)
        assertTrue(every.size > 3000)
        assertTrue(listOf("😀", "👍🏽", "👩‍🚀", "🇲🇲", "❤️", "1️⃣").all { it in every })
    }

    @Test fun backspaceTakesEveryEmojiWhole() = every.forEach {
        assertEquals(it, it.length, EmojiClusters.lengthAtEnd(it))
        assertEquals(it, it.length, EmojiClusters.lengthAtEnd("မြန်မာ😀$it"))
        assertEquals(it, it.length, EmojiClusters.lengthAtEnd("🇲🇲$it"))
    }

    @Test fun ordinaryTextIsNotEmoji() =
        listOf("", "a", "1", "#", "မြန်", "ကေ", "a\u200D", "a\uFE0F").forEach { assertEquals(it, 0, EmojiClusters.lengthAtEnd(it)) }

    @Test fun stickersAreSentInTheBestWayTheFieldTakes() {
        fun choose(own: String, kind: MediaKind, vararg accepted: String) =
            ImageFormats.choose(own, kind, accepted.toList())?.let { it.mime to it.convert }
        val webp = "image/webp"
        assertEquals(ImageFormats.WHATSAPP_STICKER to false, choose(webp, MediaKind.STICKER, "image/gif", webp, ImageFormats.WHATSAPP_STICKER))
        assertEquals(webp to false, choose(webp, MediaKind.MEME, webp, ImageFormats.WHATSAPP_STICKER))
        assertEquals(webp to false, choose(webp, MediaKind.STICKER, "image/*"))
        assertEquals(ImageFormats.PNG to true, choose(webp, MediaKind.STICKER, ImageFormats.JPEG, ImageFormats.PNG))
        assertNull(choose(webp, MediaKind.STICKER))
        assertNull(choose(webp, MediaKind.STICKER, "text/plain", "video/mp4"))
    }

    @Test fun packsKeepOnlyStickersInOrder() {
        val names = listOf("10.webp", "2.WEBP", "tray.png", "title.txt", "cats/1.png", "__MACOSX/1.webp", "cats/.hidden.png", "run.exe")
        assertEquals(listOf("2.WEBP", "10.webp", "cats/1.png"), StickerZip.images(names))
        assertFalse("tray_icon.png" in StickerZip.images(listOf("tray_icon.png")))
    }
}
