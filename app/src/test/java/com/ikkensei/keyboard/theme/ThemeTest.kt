package com.ikkensei.keyboard.theme

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.language.LanguagePack
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import com.ikkensei.keyboard.sound.SoundPack
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThemeTest {
    @get:Rule val temp = TemporaryFolder()

    private val enter = Key("⏎", action = KeyAction.ENTER)
    private fun theme(keys: String, rest: String = "") = Theme.parse("""{"type":"theme","name":"Test","keys":{$keys}$rest}""")
    private fun problem(json: String) = assertThrows(PackException::class.java) { Theme.parse(json) }.message!!

    @Test fun narrowerStylesCountMore() {
        val theme = theme(
            """"default":{"color":"#000001","depth":1,"shape":"cat"},"letters":{"color":"#000002"},"special":{"color":"#000003"},
               "row2":{"color":"#000004"},"row2.1":{"color":"#000005"},"w":{"color":"#000006"},"enter":{"color":"#000007"}""",
        )
        fun color(key: Key, spot: String, anonymous: Boolean = false) = theme.style(key, spot, anonymous)[Part.COLOR]!! and 0xFF
        assertEquals(2, color(Key("a"), "row3.1"))
        assertEquals(4, color(Key("e"), "row2.3"))
        assertEquals(5, color(Key("q"), "row2.1"))
        assertEquals(6, color(Key("w"), "row2.2"))
        assertEquals(6, color(Key("w"), "row2.1"))
        assertEquals(7, color(enter, ""))
        assertEquals(3, color(Key("⇧", action = KeyAction.SHIFT), ""))
        // What a narrow style doesn't mention comes from a wider one
        assertEquals(KeyShape.CAT, theme.style(Key("w"), "row2.2")[Part.SHAPE])
        assertEquals(1, theme.style(enter, "")[Part.DEPTH])
    }

    @Test fun privateKeysDontShowWhichIsWhich() {
        val theme = theme(""""w":{"color":"#000006"},"row2.1":{"width":150},"enter":{"color":"#000007"}""")
        assertNull(theme.style(Key("w"), "row2.1", anonymous = true)[Part.COLOR])
        assertEquals(150, theme.style(Key("w"), "row2.1", anonymous = true)[Part.WIDTH])
        assertEquals(7, theme.style(enter, "", anonymous = true)[Part.COLOR]!! and 0xFF)
    }

    @Test fun changingAGroupShowsOnAllOfIt() {
        val start = theme(
            """"letters":{"depth":1},"a":{"depth":2,"width":80},"row2":{"depth":3},"enter":{"depth":4}""", ""","background":{"color":"#102030"}""",
        )
        val letters = start.with(listOf(Theme.LETTERS), Part.DEPTH, 6)
        assertEquals(6, letters.style(Key("a"), "row2.1")[Part.DEPTH])
        assertEquals(80, letters.style(Key("a"), "row2.1")[Part.WIDTH])
        assertEquals(4, letters.style(enter, "")[Part.DEPTH])

        val all = start.with(listOf(Theme.ALL), Part.DEPTH, 7)
        assertEquals(7, all.style(Key("a"), "row2.1")[Part.DEPTH])
        assertEquals(7, all.style(enter, "")[Part.DEPTH])
        assertEquals(start.background, all.background)

        assertEquals(1, start.with(listOf("enter", "a"), Part.DEPTH, null).style(Key("a"), "row3.1")[Part.DEPTH])
        assertEquals(setOf(Theme.BACKGROUND), start.without(listOf(Theme.ALL)).styles.keys)
        assertEquals(setOf("enter", Theme.BACKGROUND), start.without(listOf(Theme.LETTERS)).styles.keys)
    }

    @Test fun theKeyBackToLettersIsNotTheLetters() {
        val back = Key("ABC", action = KeyAction.LETTERS)
        assertNull(theme(""""letters":{"depth":1}""").style(back, "")[Part.DEPTH])
        assertEquals(1, theme(""""abc":{"depth":1}""").style(back, "")[Part.DEPTH])
    }

    @Test fun everythingSurvivesSaving() {
        val theme = theme(
            """"default":{"color":"#80FF8800","color2":"none","text":"#FFFFFF","border":"#010203","border_width":3,"glow":"#00FF00","depth":4,
               "shape":"heart","texture":"wood","texture_strength":40,"font":"mono","text_size":120,"width":150,"height":80,"sound":"pop"}""",
            ""","description":"Hello","sound_pack":"techno","background":{"texture":"stars"}""",
        )
        assertEquals(Part.ALL.size, theme[Theme.ALL].toJson().length())
        assertEquals(theme, Theme.parse(theme.toJson().toString()))
        assertEquals("#80FF8800", Part.writeColor(0x80FF8800.toInt()))
        assertEquals("#000000", Part.writeColor(0xFF000000.toInt()))
        assertEquals(Part.NO_COLOR, theme[Theme.ALL][Part.COLOR2])
    }

    @Test fun badThemesSayWhatIsWrong() {
        fun key(style: String) = problem("""{"type":"theme","name":"T","keys":{"a":{$style}}}""")
        assertTrue("isn't written correctly" in problem("nonsense"))
        assertTrue("no name" in problem("""{"type":"theme"}"""))
        assertTrue("isn't a theme" in problem("""{"name":"T"}"""))
        assertTrue("sound pack" in problem("""{"name":"T","sounds":{},"keys":{}}"""))
        assertTrue("language pack" in problem("""{"name":"T","rows":[]}"""))
        assertTrue("a color like" in key(""""color":"red""""))
        assertTrue("“depth” of “a”" in key(""""depth":99"""))
        assertTrue("from 0 to 8" in key(""""depth":"deep""""))
        assertTrue("ghost" in key(""""shape":"blob""""))
        assertTrue("isn't a place" in problem("""{"type":"theme","name":"T","keys":{"row2.x":{}}}"""))
        val json = """{"type":"theme","name":"T"}"""
        assertTrue("it's a theme" in assertThrows(PackException::class.java) { SoundPack.parse(json) }.message!!)
        assertTrue("it's a theme" in assertThrows(PackException::class.java) { LanguagePack.parse(json) }.message!!)
    }

    @Test fun filesAreFoundByTheNamesKeysUse() {
        val rest = ""","pictures":{"sky":"img/sky.jpg","unused":"x.png"},"sounds":{"boing":"b.mp3","ding":{"file":"d.wav","name":"Ding!"}}"""
        fun files(keys: String) = theme(keys, rest).let { ThemeFiles.of(it, JSONObject("{${rest.drop(1)}}"), isSound = { id -> id == "pop" }) }
        val files = files(""""default":{"texture":"sky","sound":"boing"},"a":{"texture":"wood","sound":"ding"},"b":{"texture":"none","sound":"pop"}""")
        assertEquals(mapOf("sky" to "img/sky.jpg"), files.pictures)
        assertEquals(setOf("b.mp3 boing", "d.wav Ding!"), files.sounds.values.map { "${it.file} ${it.name}" }.toSet())
        assertTrue("no texture “lava”" in assertThrows(PackException::class.java) { files(""""a":{"texture":"lava"}""") }.message!!)
        assertTrue("no sound “moo”" in assertThrows(PackException::class.java) { files(""""a":{"sound":"moo"}""") }.message!!)
    }

    @Test fun builtInThemesUseThingsThatExist() {
        val sounds = setOf("click", "pop", "wood", "drum", "bell", "organ", "fah", "fart", "fart_squeaky", "fart_wet", "womp")
        val folder = File("src/main/assets/themes")
        val names = listOf("ikkensei", "typewriter", "techno", "neko", "galaxy")
        assertEquals(names.map { "$it.json" }.toSet(), folder.list()!!.toSet())
        for (name in names) {
            val json = File(folder, "$name.json").readText()
            val theme = Theme.parse(json)
            val files = ThemeFiles.of(theme, JSONObject(json), isSound = { it in sounds })
            assertTrue(name, files.pictures.isEmpty() && files.sounds.isEmpty())
            theme.soundPack?.let { assertTrue(File("src/main/assets/sound_packs/$it/pack.json").exists()) }
        }
        assertEquals("typewriter", Theme.parse(File(folder, "typewriter.json").readText()).soundPack)
        assertEquals("techno", Theme.parse(File(folder, "techno.json").readText()).soundPack)
    }

    @Test fun everyShapeTextureAndFontHasAName() {
        val strings = File("src/main/res/values/strings.xml").readText()
        fun count(array: String) = strings.substringAfter("<string-array name=\"$array\">").substringBefore("</string-array>").split("<item>").size - 1
        assertEquals(KeyShape.entries.size, count("key_shapes"))
        assertEquals(Textures.NAMES.size, count("key_textures"))
        assertEquals(KeyFont.entries.size, count("key_fonts"))
    }

    @Test fun texturesCanBeSeenAndHaveNoSeams() {
        for (name in Textures.NAMES - Textures.GLASS) {
            val pixels = Textures.pixels(name)
            val light = IntArray(pixels.size) { i -> (pixels[i] ushr 24) * if (pixels[i] and 0xFF > 0) 1 else -1 }
            assertTrue("$name is too faint", light.max() - light.min() > 60)
            // The step over the edge must not be bigger than steps are inside the tile
            val size = Textures.SIZE
            fun step(a: Int, b: Int) = (0 until size).sumOf { abs(light[it * size + a] - light[it * size + b]) }
            fun down(a: Int, b: Int) = (0 until size).sumOf { abs(light[a * size + it] - light[b * size + it]) }
            assertTrue("$name across", step(size - 1, 0) <= (1 until size).maxOf { step(it - 1, it) } + size * 2)
            assertTrue("$name down", down(size - 1, 0) <= (1 until size).maxOf { down(it - 1, it) } + size * 2)
        }
    }

    @Test fun aThemeCanBringItsSoundPack() {
        val file = temp.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            mapOf("T/pack.json" to "theme", "T/sound_pack/pack.json" to "pack", "T/sound_pack/0.wav" to "wav").forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        PackArchive(file).use { archive ->
            assertEquals("theme", archive.readManifest())
            archive.inside("sound_pack").use { assertEquals("pack", it.readManifest()) }
            archive.inside("other").use { assertThrows(PackException::class.java) { it.readManifest() } }
        }
    }

    @Test fun placesCountOnlyCharacters() {
        val spots = Layouts.english.spots
        assertEquals("row1.1", spots[0][0].second)
        assertEquals(listOf("", "row4.1"), spots[3].take(2).map { it.second })
        assertEquals(Layouts.english.rows, spots.map { row -> row.map { it.first } })
    }
}
