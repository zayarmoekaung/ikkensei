package com.ikkensei.keyboard.engine

import com.ikkensei.keyboard.layout.Layouts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EnglishSoundsTest {
    /** English as Burmese speakers write it. The first suggestion should be right. */
    private val expected = """
        ဟယ်လို hello|ဟဲလို hello|ကွန်ပျူတာ computer|ဂွတ် good|မောနင်း morning|သန့်ခ် thank|ယူ you
        အိုင် I|လပ်ဖ် love|လာဗ် love|ယက်စ် yes|နို no|ဝပ် what|စကူး school|ဘတ်စ် bus|ကား car|ဖုန်း phone|ဖေ့စ်ဘုတ် Facebook
        အင်တာနက် internet|ကော်ဖီ coffee|တက္ကစီ taxi|ဂိမ်း game|အိုကေ okay|ဘေဘီ baby|ဆောရီး sorry|ပလိစ် please|ဘိုင် bye
        ဖရန့် friend|ဟက်ပီး happy|ဘတ်ဒေး birthday|ဘြူတီဖူး beautiful|ဝေါလ် world|ဝါတာ water|ဟောက် how|အာ are|မိုင် my|နိမ်း name
        အစ် it|သစ်စ် this|ဝီ we|ရှီ she|ဟီ he|ဒေး day|နိုက် night|တူဒေး today|တူမောရိုး tomorrow|ဂိုး go|ဟုမ်း home
        မျူးဇစ် music|ဗီဒီယို video|တီဗီ TV|ဟိုတယ် hotel|ဘဏ် bank|ပါတီ party|ဂျော့ဘ် job|ချစ်ကင် chicken|ခေါ်လ် call|မန်နေဂျာ manager
        ဒေါက်တာ doctor|တီချာ teacher|စတူးဒင့် student|မာကက် market|ဝိုင်ဖိုင် Wi-Fi|ပါဆာဝတ် password|မြန်မာ Myanmar|အင်္ဂလိပ် English
        ဟော့ hot|ကိုးလ် cold|ရိန်း rain|ဆန်း sun|ဝမ်း one|တူး two|သရီး three|ဖိုး four|ဖိုက်ဖ် five|ဝဲ where|ဝှိုင်း why|ဘရားသား brother|မားသား mother
        ဝုတ် would|လိုက်ခ် like|ဝမ့် want|နူး new|ယီးယား year|ပီဇာ pizza|ဘာဂါ burger|ဘီယာ beer|ဝီကန်း weekend|ဆူပါ super|စမတ် smart
        ဘတ် but|အန်ဒ် and|ဒဲ there|အော့ဖ် of|ဖော့ for|ဝစ်သ် with|ဟက်ဗ် have|ဒိတ် that|အစ်ဇ် is|ကမ်း come|လွတ်ခ် look|တိတ်ခ် take|ဂစ်ဗ် give|သင့်ခ် think|နိုး know|ဝေါ့ခ် work|ပီးပဲလ် people|အာဖတာ after|ဘီးကော့စ် because|လစ်တယ် little|ဘိုင်စကယ် bicycle|မိုဘိုင်း mobile|ချောကလက် chocolate|အိုက်စ်ကရင်မ် ice-cream|ဘော့စ် boss|ဖက်ရှင် fashion|အွန်လိုင်း online|တယ်လီဖုန်း telephone|ကင်မရာ camera|ဟောလိဒေး holiday|မက်ဆေ့ချ် message|နံပါတ် number|ကလပ် club|ဂိုးလ် goal|ဘောလုံး ball|ရီပို့ report|အော်ဒါ order|ဆာဗစ် service|လိုက်ဖ် life|မန်နီ money|ဆပ်စ် sucks|ဆန်းဒေး Sunday
    """.trim().split('|', '\n').map { it.trim().split(' ', limit = 2).let { (my, en) -> my to en } }

    @Test fun mostSpellingsFindTheirWord() {
        val places = expected.associate { (my, en) ->
            my to EnglishSounds.english.find(BurmeseSounds.read(my).sounds, 8).indexOfFirst { it.word == en }
        }
        // Words that sound the same, such as two, to and too, can't all be first
        assertTrue("First: ${places.values.count { it == 0 }}", places.values.count { it == 0 } >= places.size * 8 / 10)
        val notEasyToFind = places.filterValues { it !in 0..3 }.keys
        assertTrue("$notEasyToFind", notEasyToFind.size <= places.size / 10)
    }

    @Test fun namesAreSpelledOut() = mapOf(
        "အောင်အောင်" to "aungaung", "ကျော်ကျော်" to "kyawkyaw", "ဇော်မိုးထက်" to "zawmohtet", "လှ" to "hla", "မြန်မာ" to "myanmar",
    ).forEach { (burmese, latin) -> assertEquals(latin, BurmeseSounds.read(burmese).latin) }

    @Test fun anythingCanBeRead() {
        // Half-typed words and wrong spellings must not fail either
        val keys = Layouts.burmese.rows.flatten().flatMap { listOf(it.label, it.shift) }
        val random = Random(1)
        repeat(300) {
            val text = (0..random.nextInt(8)).joinToString("") { keys.random(random) }
            EnglishSounds.english.find(BurmeseSounds.read(text).sounds, 3)
        }
    }
}
