package com.ikkensei.keyboard.language

import com.ikkensei.keyboard.FakeField
import com.ikkensei.keyboard.engine.BurmeseEngine
import com.ikkensei.keyboard.engine.DirectEngine
import com.ikkensei.keyboard.engine.EngineOptions
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.pack.PackException
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LanguagePackTest {
    @get:Rule val temp = TemporaryFolder()

    private val field = FakeField()
    private val rows = """["q w e","a s","z x"]"""
    private fun pack(rest: String = "") = LanguagePack.parse("""{"name":"Test","rows":$rows$rest}""")
    private fun words(list: String) = PackWords(PackWords.compile(list))
    private fun engine(pack: LanguagePack, list: String? = null) = PackEngine("added-1", pack, list?.let { lazyOf(words(it)) })
    private fun PackEngine.type(keys: String) = keys.forEach { onText(it.toString(), field.connection) }
    private fun textKeys(pack: LanguagePack) = pack.layout("added-1").rows.map { row -> row.filter { it.action == KeyAction.TEXT }.map(Key::label) }

    /** An example from the docs, read the way the app reads it, with its words. */
    private fun example(name: String): Pair<LanguagePack, PackEngine> {
        val folder = temp.newFolder()
        LanguagePacks.unpack(File("../docs/language_packs/$name.zip"), folder)
        val pack = LanguagePack.parse(File(folder, "pack.json").readText())
        return pack to PackEngine("added-1", pack, pack.wordsFile?.let { lazyOf(PackWords(File(folder, it).readText())) })
    }

    @Test fun threeRowsGetDigitsAboveThem() {
        val keys = textKeys(pack())
        assertEquals(5, keys.size)
        assertEquals("1", keys[0][0])
        assertEquals(listOf("z", "x"), keys[3])
        assertEquals(listOf(",", "."), keys[4])
        assertEquals("Q", pack().layout("x").rows[1][0].output(shifted = true))
    }

    @Test fun shiftAndSignsCanBeChosen() {
        val layout = LanguagePack.parse("""{"name":"T","rows":["a",{"keys":"b c","shift":"1 2"},"d"],"comma":"、 ！","stop":"。"}""").layout("x")
        assertEquals("2", layout.rows[2][1].output(shifted = true))
        val signs = layout.rows[4].filter { it.action == KeyAction.TEXT }
        assertEquals(listOf("、", "！", "。", "。"), signs.flatMap { listOf(it.output(false), it.output(true)) })
    }

    @Test fun packsCanCopyOurKeys() {
        val burmese = LanguagePack.parse("""{"name":"T","keys_like":"burmese"}""")
        assertEquals(Layouts.burmeseEnglish.rows, burmese.layout("x").rows)
        assertEquals("burmese", burmese.layout("x").engineId)
        val english = LanguagePack.parse("""{"name":"T","keys_like":"english"}""")
        assertEquals(Layouts.english.rows, english.layout("x").rows)
        assertEquals("direct", english.layout("x").engineId)
    }

    @Test fun onlyPacksThatChangeLettersAreKeptOutOfPasswords() {
        assertFalse(pack().layout("x").guessesWords)
        assertTrue(pack(""","rules":{"a":"b"}""").layout("x").guessesWords)
        assertTrue(pack(""","words":"w.txt"""").layout("x").guessesWords)
        assertEquals("x", pack(""","rules":{"a":"b"}""").layout("x").engineId)
    }

    @Test fun badPacksSayWhatIsWrong() {
        fun problem(json: String) = assertThrows(PackException::class.java) { LanguagePack.parse(json) }.message!!
        assertTrue("isn't written correctly" in problem("no json"))
        assertTrue("no name" in problem("""{"rows":$rows}"""))
        assertTrue("no keys" in problem("""{"name":"T"}"""))
        assertTrue("sound pack" in problem("""{"name":"T","sounds":{},"keys":{}}"""))
        assertTrue("2 rows" in problem("""{"name":"T","rows":["a","b"]}"""))
        assertTrue("row 3 has 11" in problem("""{"name":"T","rows":["a","b","a b c d e f g h i j k"]}"""))
        assertTrue("row 2 has 2 keys, but 1" in problem("""{"name":"T","rows":["a",{"keys":"b c","shift":"d"},"e"]}"""))
        assertTrue("too long for a key" in problem("""{"name":"T","rows":["qwertyuiop","a","b"]}"""))
        assertTrue("french" in problem("""{"name":"T","keys_like":"french"}"""))
        assertTrue("turns into nothing" in problem("""{"name":"T","rows":$rows,"rules":{"a":""}}"""))
        assertTrue("empty" in assertThrows(PackException::class.java) { words("# nothing\n\n") }.message!!)
        assertTrue("UTF-8" in assertThrows(PackException::class.java) { words("caf\uFFFD") }.message!!)
    }

    @Test fun longestRuleWins() {
        val rules = TypingRules(mapOf("n" to "ん", "na" to "な", "ka" to "か", "kya" to "きゃ"))
        assertEquals("かんな", rules.apply("kanna"))
        assertEquals("きゃ", rules.apply("kya"))
        assertEquals("ky", rules.apply("ky"))
    }

    @Test fun rulesWorkWhileTypingAndDeleting() {
        val engine = engine(pack(""","rules":{"n":"ん","na":"な"}"""))
        assertFalse(engine.hasSuggestions)
        engine.type("na")
        assertEquals("な", field.text.toString())
        engine.onBackspace(field.connection)
        assertEquals("ん", field.text.toString())
        engine.type("a b")
        assertEquals("な b", field.text.toString())
        assertEquals(0, field.composing)
        engine.onBackspace(field.connection)
        assertEquals("な ", field.text.toString())
    }

    @Test fun wordsAreFoundAndCompletedInTheOrderOfTheList() {
        val words = words("\uFEFF# list\r\nthe\r\nthere\r\nthen\r\nto\ttoo\ttwo\r\nto\tto\r\n")
        assertEquals(listOf("too", "two", "to"), words.find("to"))
        assertEquals(emptyList<String>(), words.find("th"))
        assertEquals(listOf("there", "then"), words.complete("the", 5))
        assertEquals(listOf("the", "there"), words.complete("th", 2))
        assertEquals(emptyList<String>(), words.complete("x", 5))
        assertEquals(emptyList<String>(), PackWords("").complete("", 5))
    }

    @Test fun spaceNeverTakesAWordThatWasOnlyGuessed() {
        val engine = engine(pack(), "there\nhello\n")
        engine.type("the")
        assertEquals(listOf("the", "there"), engine.suggestions)
        engine.type(" ")
        assertEquals("the ", field.text.toString())
        engine.type("Hel")
        engine.pick("Hello", field.connection)
        engine.type(".")
        assertEquals("the Hello.", field.text.toString())
    }

    @Test fun capitalsAreKept() {
        val engine = engine(pack(), "hello\nparis\tParis\n")
        engine.type("Hello")
        assertEquals("Hello", engine.suggestions.first())
        field.clear()
        engine.type("Paris")
        assertEquals("Paris", engine.suggestions.first())
        field.clear()
        engine.type("Par")
        assertEquals(listOf("Par", "Paris"), engine.suggestions)
    }

    @Test fun languagesWithoutSpacesCanTypeSentences() {
        val engine = engine(pack(""","spaces":false"""), "wo\t我\nni\t你\nnihao\t你好\nhao\t好\n")
        engine.type("woni")
        assertEquals("我你", engine.suggestions.first())
        engine.type("hao")
        assertEquals("我你好", engine.suggestions.first())
        engine.type(" ")
        assertEquals("我你好", field.text.toString())
        engine.type("x ")
        assertEquals("我你好x", field.text.toString())
    }

    @Test fun thaiExample() {
        val (pack, _) = example("thai")
        assertEquals("direct", pack.layout("x").engineId)
        assertEquals(listOf(12, 12, 11, 10, 2), textKeys(pack).map { it.size })
        // Every Thai letter except the two that nobody uses any more
        val typed = pack.layout("x").rows.flatten().flatMap { listOf(it.output(false), it.output(true)) }.toSet()
        assertEquals("ฃฅ", ('ก'..'ฮ').filter { it.toString() !in typed }.joinToString(""))
    }

    @Test fun romajiExample() {
        val (_, engine) = example("romaji")
        engine.type("watashihagakuseidesu")
        assertEquals("私は学生です", engine.suggestions.first())
        assertTrue("わたしはがくせいです" in engine.suggestions)
        engine.type("。")
        assertEquals("私は学生です。", field.text.toString())
        engine.type("gakkou")
        assertEquals("がっこう", engine.suggestions.first())
    }

    @Test fun koreanExampleUsesBurmeseSpellingOrder() {
        val (_, engine) = example("korean-in-burmese")
        engine.type("ေန")
        assertEquals("네", engine.suggestions.first())
        engine.finish(field.connection)
        field.clear()
        engine.type("ဆာရန်ဟဲယို")
        assertEquals("사랑해요", engine.suggestions.first())
    }

    @Test fun klingonExampleTypesAnyWordAndForgivesNearMisses() {
        val (_, engine) = example("klingon")
        fun first(typed: String): String {
            field.clear()
            engine.type(typed)
            return engine.suggestions.first().also { engine.finish(field.connection) }
        }
        for (typed in listOf("ခပ်လာ", "ကပ်လာ", "ခပ်လာ့")) assertEquals("Qapla'", first(typed))
        assertEquals("tlhIngan", first("လှိငန်"))
        assertEquals("tlhIngan", first("လှင်ငန်"))
        assertEquals("batlh", first("ဘတ်လှ်"))
        assertEquals("nuqneH", first("နုက်ေနဟ်"))
        // Not in the list, so it stays as the rules spell it
        assertEquals("ghIchwIj", first("ဂိချ်ဝိဂျ်"))
        field.clear()
        engine.type("ဂျိယ")
        assertTrue("jIyajbe'" in engine.suggestions)
    }

    @Test fun wordsCanBeInAFolderAndMissingFilesAreReported() {
        fun zip(vararg files: Pair<String, String>) = temp.newFile().also { file ->
            ZipOutputStream(file.outputStream()).use { zip -> files.forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()) } }
        }
        val json = """{"name":"T","rows":$rows,"words":"list/../w.txt"}"""
        val folder = temp.newFolder()
        LanguagePacks.unpack(zip("T/pack.json" to json, "T/list/../w.txt" to "hi"), folder)
        assertEquals(setOf("pack.json", "words.txt"), folder.list()!!.toSet())
        assertTrue("missing" in assertThrows(PackException::class.java) { LanguagePacks.unpack(zip("pack.json" to json), temp.newFolder()) }.message!!)
    }

    @Test fun removedLanguagesTypeTheirKeysAsTheyAre() {
        assertTrue(EngineRegistry.create("added-gone", EngineOptions()) is DirectEngine)
        assertTrue(EngineRegistry.create("burmese", EngineOptions()) is BurmeseEngine)
        assertNull(EngineOptions().packEngine("added-gone"))
    }

    @Test fun longListsAreQuickAndAnythingCanBeTyped() {
        val random = Random(1)
        fun word() = (0..random.nextInt(8)).map { 'a' + random.nextInt(26) }.joinToString("")
        val engine = engine(pack(""","spaces":false"""), (1..100_000).joinToString("\n") { word() + "\t" + word() })
        val start = System.nanoTime()
        repeat(30) { engine.type(word() + word() + word()); engine.finish(field.connection); field.clear() }
        val millis = (System.nanoTime() - start) / 1e6
        println("Typing with 100,000 words took $millis ms")
        assertTrue("$millis ms", millis < 5000)
    }
}
