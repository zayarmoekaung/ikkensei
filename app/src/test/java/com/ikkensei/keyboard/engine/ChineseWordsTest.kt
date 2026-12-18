package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.FakeField
import com.ikkensei.keyboard.layout.Layouts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChineseWordsTest {
    /** Chinese as a Burmese speaker may write it by ear. */
    private val byEar = """
        နီဟောင် 你好|နီဟောက် 你好|ရှဲရှဲ 谢谢|ရှယ်ရှယ် 谢谢|ဝေါ် 我|ဝေါ်အိုက်နီ 我爱你|ဝေါ်အိုင်နီ 我爱你|ကျုံးကော် 中国|ကျုန်းကော 中国|ကျုံးဝမ် 中文
        ပေကျင်း 北京|ပေကျင် 北京|ရှန်ဟိုင် 上海|ရှန်ဟိုင်း 上海|မျန်တျန် 缅甸|မျန်တျန်ရင် 缅甸人|လောင်ရှီ 老师|ရှွဲရှန် 学生|ရှွဲရှင် 学生|ဖုန်းယို 朋友|ဖိန်းယို 朋友
        ဇိုက်ကျန့် 再见|ဇိုင်ကျန် 再见|တွေပူချီ 对不起|တွေ့ပူချိ 对不起|မေကွမ်းရှီ 没关系|မေယို 没有|ချစ်ဖန် 吃饭|ချီဖန် 吃饭|ဟယ်ရွှေ 喝水|ဟရွှေ 喝水
        ဟိန်ကွေ့ 很贵|တောရှောင်ချန် 多少钱|တောရှောင်ချျန် 多少钱|ကျင်ထျန် 今天|မင်ထျန် 明天|ဇောထျန် 昨天|ရှန်မ 什么|ရှိန်မ 什么|နာလီ 哪里|ကျယ်လီ 这里
        ဝေါ်ရှီမျန်တျန်ရန် 我是缅甸人|ဝေါ်ရှီရှွဲရှန် 我是学生|နီကျောင်ရှန်မမင်ဇ 你叫什么名字|ဝေါ်ပူကျစ်တောင် 我不知道|ကျစ်တောင် 知道|ဟိန်ဟောင် 很好
        ရှိုကျိ 手机|ရှိုကျီ 手机|တျန်နောင် 电脑|ဝေရှင် 微信|ယန်ကွမ်း 仰光|ကုန်ဇော 工作|မိုင်တုန်ရှီ 买东西|ဖေကျီ 飞机|ဟောချယ် 火车|ထရှီ 他是|မာမာ 妈妈|ပါပါ 爸爸
        အာရ် 二|ယီ 一|အိ 一|စန် 三|စီ 四|ဝူ 五|လျို 六|ချီ 七|ပါ 八|ကျို 九|ရှီ 是|ကျယ်ရှီရှန်မ 这是什么|နီချူနာရ် 你去哪儿|ဝေါ်ယောင်ချီပေကျင် 我要去北京
        ဝေါ်ရှီဟွမ်နီ 我喜欢你|ကျောင်ရှန်ဟောင် 早上好|ဝမ်အန် 晚安|ရှင်နျန်ကွိုင်လော် 新年快乐|ကုန်ရှီဖာချိုင် 恭喜发财|ကျာယို 加油|ယွဲ့လျန် 月亮|ယွမ် 元|ထိုင်ကွေ့လ 太贵了
    """.trim().split('|', '\n').map { it.trim().split(' ', limit = 2) }

    private fun convert(burmese: String) = ChineseWords.words.convert(BurmesePinyin.read(burmese), 30)

    @Test fun mostSpellingsByEarFindTheirWords() {
        val places = byEar.map { (b, w) -> Triple(b, w, convert(b).indexOfFirst { it.text == w }) }
        println("BY EAR first ${places.count { it.third == 0 }} top3 ${places.count { it.third in 0..2 }} of ${places.size}")
        val later = places.filter { it.third != 0 }.joinToString("\n") { (b, w, p) -> "$b $w ${p + 1} ${convert(b).take(3).map { it.text }}" }
        println(later)
        // Without tones, 七 and 其 are the same, so not everything can be first
        assertTrue(later, places.count { it.third == 0 } >= places.size * 8 / 10)
        assertTrue(later, places.count { it.third !in 0..9 } <= places.size / 20)
    }

    /** With the chart in BurmesePinyin, each pinyin syllable can be spelled so that it is the plain reading. */
    @Test fun everySyllableHasASpelling() {
        val starts = mapOf("" to "အ", "b" to "ပ", "p" to "ဖ", "m" to "မ", "f" to "ဖွ", "d" to "တ", "t" to "ထ", "n" to "န", "l" to "လ", "g" to "က", "k" to "ခ", "h" to "ဟ",
            "z" to "ဇ", "c" to "ဆ", "s" to "စ", "j" to "ကျ", "q" to "ချ", "x" to "ရှ", "zh" to "ကြ", "ch" to "ခြ", "sh" to "သျှ", "r" to "ရ", "y" to "ယ", "w" to "ဝ")
        val ends = listOf("", "ာ", "ိ", "ီ", "ု", "ူ", "ော", "ိုင်", "ေ", "ောင်", "ို", "ဲ", "န်", "ာင်", "ိန်", "ိင်", "ီန်", "င်", "ုန်", "ာရ်")
            .flatMap { listOf(it, "ွ$it", "ျ$it") } + listOf("ွမ်", "ျွမ်", "ျွဲ")
        val spelled = HashMap<String, String>()
        for ((_, letter) in starts) for (end in ends) {
            val read = BurmesePinyin.read(letter + end).singleOrNull() ?: continue
            if (read[0].price < .06f && (read.size == 1 || read[1].price > read[0].price)) spelled.putIfAbsent(read[0].pinyin, letter + end)
        }
        assertEquals(listOf("lo"), ChineseWords.words.syllables - spelled.keys)
    }

    @Test fun anythingCanBeRead() {
        val keys = Layouts.burmese.rows.flatten().flatMap { listOf(it.label, it.shift) }
        val random = Random(1)
        repeat(300) { convert((0..random.nextInt(20)).joinToString("") { keys.random(random) }) }
    }

    @Test fun rudeWordsAreNotSuggested() {
        val rude = "ta ma de 他妈的|qiang jian 强奸|xing jiao 性交|zuo ai 做爱|ji nv 妓女|se qing 色情|wang ba dan 王八蛋|hun dan 混蛋|sha bi 傻逼"
        val found = rude.split('|').mapNotNull { line ->
            val word = line.substringAfterLast(' ')
            val sounds = line.substringBeforeLast(' ').split(' ').map { listOf(PinyinChoice(it, 0f)) }
            val at = ChineseWords.words.convert(sounds, 30).indexOfFirst { it.text == word }
            if (at < 0) null else "$word ${at + 1}"
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun theEngineWritesNoSpaces() {
        val fake = FakeField()
        val engine = BurmeseChineseEngine()
        fun type(keys: String) = keys.split("|").forEach { engine.onText(it, fake.connection) }
        type("န|ီ|ဟ|ေ|ာ|င|်")
        assertEquals("你好", engine.suggestions.first())
        assertEquals("ni hao", engine.suggestions.last())
        type("，")
        type("ဝ|ိ|ု")
        engine.pick("我", fake.connection)
        assertEquals("你好，我", fake.text.toString())
    }
}
