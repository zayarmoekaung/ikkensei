package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.FakeField
import com.ikkensei.keyboard.layout.Layouts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class JapaneseWordsTest {
    /** Spelled as the kana is written: the spelling, its kana, and how the kana is best written */
    private val expected = """
        ဟနရှိမဆု はなします 話します|ဝတရှိ わたし 私|စုကု つく 着く|ဆုရှိ すし 寿司|မိဇု みず 水|နေကို ねこ 猫|အိနု いぬ 犬
        တိုအုကျိုအု とうきょう 東京|နိဟိုန်ဂို にほんご 日本語|နိဟွန်ဂို にほんご 日本語|အရိဂတိုအု ありがとう ありがとう|အိုဟယိုအု おはよう おはよう
        ကိုန်နိချိဟ こんにちは こんにちは|ဆယိုအုနရ さようなら さようなら|ဂက်ကိုအု がっこう 学校|ဆေန်ဆေအိ せんせい 先生|ဂကုဆေအိ がくせい 学生
        တိုမိုဒချိ ともだち 友達|ဒအိဆုကိ だいすき 大好き|ဒိုင်ဆုကိ だいすき 大好き|ဂိုဟန် ごはん ご飯|ရားမေန် らーめん ラーメン|ဗေန်တိုအု べんとう 弁当
        တဗေမဆု たべます 食べます|နိုမိမဆု のみます 飲みます|ဟိုတေရု ほてる ホテル|ဗိးရု びーる ビール|ဂျိကန် じかん 時間|ဒေန်ရှ でんしゃ 電車
        ဝတရှိဟဂကုဆေအိဒေဆု わたしはがくせいです 私は学生です|နိဟိုန်ဂိုဝိုဟနရှိမဆု にほんごをはなします 日本語を話します
        ကိုရေဟနန်ဒေဆုက これはなんですか これは何ですか|ကျိုအုဟအိအိတေန်ကိဒေဆု きょうはいいてんきです 今日はいい天気です
        အရိဂတိုအုဂိုဇအိမဆု ありがとうございます ありがとうございます|ဆုမိမဆေန် すみません すみません|ဂိုမေန်နဆအိ ごめんなさい ごめんなさい
        အိုချ おちゃ お茶|ချိုက်တို ちょっと ちょっと|ဇက်ရှိ ざっし 雑誌|စုကုအေ つくえ 机|ကုစု くつ 靴|ရှိန်ဂျုကု しんじゅく 新宿|ဟုဂျိဆန် ふじさん 富士山
        အိုအိုဆက おおさか 大阪|ရှိဂိုတို しごと 仕事|ကအိရှ かいしゃ 会社|မျန်မး みゃんまー ミャンマー|မြန်မား みゃんまー ミャンマー|စုဒုကု つづく 続く
        တိုအုကျိုအုနိဆုန်ဒေအိမဆု とうきょうにすんでいます 東京に住んでいます|အိုနေဂအိရှိမဆု おねがいします お願いします|ကအိဂြိုအု かいぎょう 開業
    """.trim().split('|', '\n').map { it.trim().split(' ') }

    /** Spelled as a Burmese speaker may write it by ear. */
    private val byEar = """
        ဝါတာရှိ 私|ဝတရှိ 私|ဆူရှိ 寿司|တိုကျို 東京|နိဟွန် 日本|နိဟွန်ဂို 日本語|အာရိဂါတို ありがとう|အာရိဂတို ありがとう
        ကွန်နိချိဝ こんにちは|ကုန်နိချိဝါ こんにちは|အိုဟာယို おはよう|ဆာယိုးနာရာ さようなら|ဂက်ကို 学校|ဂက်ကိုး 学校|ဆန်းဆေး 先生|ဆင်ဆေး 先生
        ဂက်ဆေး 学生|ဂခုဆေး 学生|တိုမိုဒါချိ 友達|ဒိုင်စုကိ 大好き|ကဝိုင် かわいい|နဲကို 猫|နေကို 猫|အိနု 犬|မိဇု 水|ဂိုဟန် ご飯
        ရာမန် ラーメン|ဘေန်တို 弁当|တာဘဲမတ်စ် 食べます|တဘေမတ်စ် 食べます|နိုမိမတ်စ် 飲みます|အိကိမတ်စ် 行きます|ဒက်စ် です|ဟိုတဲရု ホテル
        ဝါတာရှိဝါဂက်ဆေးဒက်စ် 私は学生です|ဝတရှိဝတနကဒက်စ် 私は田中です|ကိုရဲဝနန်ဒက်စ်က これは何ですか|နိဟွန်ဂိုအိုဟာနာရှိမတ်စ် 日本語を話します
        ကျိုးဝအီတဲန်ကိဒက်စ် 今日はいい天気です|အရိဂတိုဂိုဇိုင်မတ်စ် ありがとうございます|စုမိမဆန် すみません|ဂိုမန်နဆိုင် ごめんなさい
        အိုကျာ お茶|အိုချာ お茶|တဲန်ရှာ 電車|ဒန်ရှာ 電車|အဲကိ 駅|ဂျိကန် 時間|နန်ဂျိဒက်စ်က 何時ですか|အရှိတာ 明日|ကျိုး 今日
        တိုမဒါချိတိုအေးဂအိုမိမတ်စ် 友達と映画を見ます|မိမတ်စ် 見ます|ဘီးရု ビール|ပန်အိုတဘေမတ်စ် パンを食べます
        အိုဂဲန်ကိဒက်စ်က お元気ですか|ဂန်ကိဒက်စ် 元気です|ဆူကိဒက်စ် 好きです|အေးဂါ 映画|ဟာနာ 花|ယမာ 山|ဆိုရာ 空|အူမိ 海
        ရှင်ဂျူကူ 新宿|ကျိုတို 京都|အိုဆာကာ 大阪|ဖူဂျိဆန် 富士山|ရှိဂိုတို 仕事|ကိုင်ရှာ 会社|မြန်မာ ミャンマー|စကိ 好き
        အိုနေဂိုင်ရှိမတ်စ် お願いします|ဝါကာရိမာရှတာ わかりました|နိဟွန်နိအိကိတိုင်ဒက်စ် 日本に行きたいです|ဟိုက် はい|ဟိုင် はい|အိအဲ いいえ
        ကွန်ဘန်ဝါ こんばんは|တဒိုင်မ ただいま|အိတဒကိမတ်စ် いただきます|တိုမိုဒါချိ 友達|ကုတ်စု 靴|တ်စုကူးအဲ 机|ဇတ်ရှိ 雑誌|ချွတ်တို ちょっと
    """.trim().split('|', '\n').map { it.trim().split(' ', limit = 2) }

    private fun convert(burmese: String) = JapaneseWords.words.convert(JapaneseSounds.read(burmese), 8).map { it.text }

    @Test fun mostSpellingsByEarFindTheirWords() {
        val places = byEar.associate { (burmese, written) -> burmese to convert(burmese).indexOf(written) }
        val later = places.filterValues { it != 0 }
        println("BY EAR first ${places.size - later.size} of ${places.size}; later: " + later.map { "${it.key} ${it.value + 1} ${convert(it.key).take(3)}" })
        // 賛成 and 先生 sound the same when written in Burmese, so not everything can be first
        assertTrue("$later", later.size <= places.size * 2 / 10)
        assertTrue("$later", later.values.count { it !in 0..4 } <= places.size / 20)
    }

    @Test fun spellingsGiveTheirKanaAndKanji() = expected.forEach { (burmese, kana, written) ->
        assertEquals(kana, BurmeseKana.read(burmese))
        val place = convert(burmese).indexOf(written)
        assertTrue("$written is number $place", place in 0..2)
    }

    /** Every kana has its own spelling. */
    @Test fun theWholeChart() {
        fun check(burmese: String, kana: String) = assertEquals(kana, burmese.split(' ').joinToString(" ") { BurmeseKana.read(it) })
        check("အ အိ အု အေ အို", "あ い う え お")
        check("က ကိ ကု ကေ ကို ဂ ဂိ ဂု ဂေ ဂို", "か き く け こ が ぎ ぐ げ ご")
        check("ဆ ရှိ ဆု ဆေ ဆို ဇ ဂျိ ဇု ဇေ ဇို", "さ し す せ そ ざ じ ず ぜ ぞ")
        check("တ ချိ စု တေ တို ဒ ဒျိ ဒု ဒေ ဒို", "た ち つ て と だ ぢ づ で ど")
        check("န နိ နု နေ နို မ မိ မု မေ မို", "な に ぬ ね の ま み む め も")
        check("ဟ ဟိ ဟု ဟေ ဟို ဗ ဗိ ဗု ဗေ ဗို ပ ပိ ပု ပေ ပို", "は ひ ふ へ ほ ば び ぶ べ ぼ ぱ ぴ ぷ ぺ ぽ")
        check("ယ ယု ယို ရ ရိ ရု ရေ ရို ဝ ဝို န်", "や ゆ よ ら り る れ ろ わ を ん")
        check("ကျ ကျု ကျို ဂြ ဂြု ဂြို ရှ ရှု ရှို ဂျ ဂျု ဂျို ချ ချု ချို", "きゃ きゅ きょ ぎゃ ぎゅ ぎょ しゃ しゅ しょ じゃ じゅ じょ ちゃ ちゅ ちょ")
        check("နျ နျု နျို ဟျ ဟျု ဟျို ဗျ ဗျု ဗျို", "にゃ にゅ にょ ひゃ ひゅ ひょ びゃ びゅ びょ")
        check("ပျ ပျု ပျို မျ မျု မျို ရျ ရျု ရျို", "ぴゃ ぴゅ ぴょ みゃ みゅ みょ りゃ りゅ りょ")
        check("တိ ဒိ ဖ ဖိ ဖေ ဖို ဝိ ဝေ ကား", "てぃ でぃ ふぁ ふぃ ふぇ ふぉ うぃ うぇ かー")
    }

    @Test fun anythingCanBeRead() {
        val keys = Layouts.burmese.rows.flatten().flatMap { listOf(it.label, it.shift) }
        val random = Random(1)
        repeat(300) { convert((0..random.nextInt(12)).joinToString("") { keys.random(random) }) }
    }

    @Test fun rudeWordsAreNotSuggested() {
        val rude = "せい こう 性交|ご う か ん 強姦|ば い しゅ ん 売春|く そ 糞|れ い ぷ レイプ|せ っ く す セックス|ぽ る の ポルノ"
        val found = rude.split('|').mapNotNull { line ->
            val word = line.substringAfterLast(' ')
            val sounds = line.substringBeforeLast(' ').split(' ').map { listOf(KanaChoice(it, 0f)) }
            val at = JapaneseWords.words.convert(sounds, 30).indexOfFirst { it.text == word }
            if (at < 0) null else "$word ${at + 1}"
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun theEngineWritesNoSpaces() {
        val fake = FakeField()
        val engine = BurmeseJapaneseEngine()
        fun type(keys: String) = keys.split("|").forEach { engine.onText(it, fake.connection) }
        type("ဝ|ါ|တ|ာ|ရ|ှ|ိ")
        assertEquals("私", engine.suggestions.first())
        assertEquals("わたし", engine.suggestions[1])
        assertTrue("ワタシ" in engine.suggestions)
        type(" ")
        assertEquals("私", fake.text.toString())
        type("ဟ")
        engine.pick("は", fake.connection)
        type("န|ိ|ေ|ဟ|ွ|န|်|。")
        assertTrue(fake.text.toString(), fake.text.startsWith("私は") && fake.text.endsWith("。"))
        type(" ")
        assertTrue(fake.text.endsWith("。 "))
    }
}
