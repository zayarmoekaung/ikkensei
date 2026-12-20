package com.ikkensei.keyboard.sound

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SoundPackTest {
    @get:Rule val temp = TemporaryFolder()

    private val assets = File("src/main/assets/sound_packs")
    private fun builtIn(id: String) = SoundPack.parse(File(assets, "$id/pack.json").readText())
    private val enter = Key("", action = KeyAction.ENTER)

    private fun pack(keys: String, sounds: String = """"s":{"file":"s.wav"},"t":{"file":"t.wav","play":"hold"}""") =
        SoundPack.parse("""{"name":"Test","sounds":{$sounds},"keys":{$keys}}""")

    @Test fun namedKeysWinOverSpotsAndDefault() {
        val pack = pack(""""default":"s","row2.1":{"sound":"t","semitones":3,"label":"C"},"q":"s","enter":"t"""")
        assertEquals("s", pack.assignmentFor(Key("q"), "row2.1")!!.sound)
        assertEquals(3, pack.assignmentFor(Key("ဆ"), "row2.1")!!.semitones)
        assertEquals("C", pack.assignmentFor(Key("ဆ"), "row2.1")!!.label)
        assertEquals("t", pack.assignmentFor(enter, null)!!.sound)
        assertEquals("s", pack.assignmentFor(Key("x"), "row4.2")!!.sound)
    }

    @Test fun keysWithoutASoundAreAllowed() = assertNull(pack(""""q":"s"""").assignmentFor(Key("x"), "row4.2"))

    @Test fun soundsPlayOnceUnlessThePackSaysHold() {
        val sounds = pack(""""q":"s"""").sounds
        assertTrue(sounds.getValue("s").once)
        assertTrue(!sounds.getValue("t").once)
    }

    @Test fun badPacksSayWhatIsWrong() {
        fun problem(json: String) = assertThrows(PackException::class.java) { SoundPack.parse(json) }.message!!
        assertTrue("isn't written correctly" in problem("not json"))
        assertTrue("no name" in problem("""{"sounds":{}}"""))
        assertTrue("“x”" in problem("""{"name":"P","sounds":{"s":{"file":"s.wav"}},"keys":{"q":"x"}}"""))
        assertTrue("“loop”" in problem("""{"name":"P","sounds":{"s":{"file":"s.wav","play":"loop"}},"keys":{"q":"s"}}"""))
    }

    @Test fun builtInPacksHaveAllTheirFiles() = listOf("typewriter", "techno").forEach { id ->
        builtIn(id).sounds.values.forEach { assertTrue(it.file, File(assets, "$id/${it.file}").exists()) }
    }

    @Test fun sadViolinPlaysTheSameTunesAsTheTechnoPack() {
        val folder = File("../docs/sound_packs/sad-violin")
        val violin = SoundPack.parse(File(folder, "pack.json").readText())
        val techno = builtIn("techno")
        violin.sounds.values.forEach { assertTrue(it.file, File(folder, it.file).exists()) }
        for (row in 1..5) for (column in 1..11) {
            val note = techno.assignmentFor(Key("x"), "row$row.$column")!!
            if (note.sound.startsWith("lead")) {
                val same = violin.assignmentFor(Key("x"), "row$row.$column")!!
                assertEquals(listOf(note.sound.replace("lead", "violin"), note.semitones, note.label), listOf(same.sound, same.semitones, same.label))
                assertTrue(!violin.sounds.getValue(same.sound).once)
            }
        }
        assertEquals("sad_trombone", violin.assignmentFor(enter, null)!!.sound)
    }

    @Test fun typewriterChimesOnEnterAndStrikesEverywhereElse() {
        val pack = builtIn("typewriter")
        assertEquals("chime", pack.assignmentFor(enter, null)!!.sound)
        Layouts.all.flatMap { it.rows.flatten() }.filter { it.action != KeyAction.ENTER }.forEach {
            assertTrue(pack.assignmentFor(it, "row1.1")!!.sound != "chime")
        }
        assertTrue(pack.sounds.values.all { it.once })
    }

    /** Semitones above the lowest C, for the keys that play notes. */
    private fun technoNotes(): List<Int> = (1..5).flatMap { row ->
        (1..11).mapNotNull { column ->
            val note = builtIn("techno").assignmentFor(Key("x"), "row$row.$column")!!
            when (note.sound) {
                "lead_low" -> note.semitones + 6
                "lead_high" -> note.semitones + 18
                else -> null
            }
        }
    }

    @Test fun technoHasEveryNoteOfItsRangeOnEveryLanguage() {
        assertEquals((0..29).toList(), technoNotes().sorted())
        // English has one key fewer in that row, so it stops one note earlier
        Layouts.all.forEach { assertTrue(it.rows[1].size >= 10 && it.rows[3].count { k -> k.action == KeyAction.TEXT } == 7) }
    }

    private fun zip(vararg entries: Pair<String, String>): File = temp.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()) }
        }
    }

    @Test fun packCanBeAtTheTopOfTheZipOrInAFolder() {
        for (folder in listOf("", "My pack/")) {
            PackArchive(zip("__MACOSX/pack.json" to "junk", "${folder}s.wav" to "sound", "${folder}pack.json" to "{}")).use {
                assertEquals("{}", it.readManifest())
                val out = temp.newFile()
                it.copyFile("s.wav", out)
                assertEquals("sound", out.readText())
                assertThrows(PackException::class.java) { it.copyFile("other.wav", out) }
            }
        }
    }

    @Test fun otherFilesAreRefused() {
        assertThrows(PackException::class.java) { PackArchive(zip("readme.txt" to "hi")) }
        assertThrows(PackException::class.java) { PackArchive(temp.newFile().apply { writeText("not a zip") }) }
    }

    @Test fun hugeEntriesAreRefusedWhileReading() {
        val archive = PackArchive(zip("pack.json" to " ".repeat(300 * 1024)))
        archive.use { assertThrows(PackException::class.java) { it.readManifest() } }
    }
}
