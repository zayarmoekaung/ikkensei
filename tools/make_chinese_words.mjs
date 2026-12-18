// Makes the dictionary that turns pinyin into Chinese words.
//
//     node tools/make_chinese_words.mjs <rawdict_utf16_65105_freq.txt>
//
// The file comes from Android's Pinyin keyboard, jni/data in
// https://android.googlesource.com/platform/packages/inputmethods/PinyinIME
// See assets/credits.txt for the licence. The result is read by ChineseWords.kt:
//
//   number of pinyin syllables (2 bytes), and each with the number of its letters before it,
//   number of readings (4 bytes), then the readings in order:
//     syllables shared with the reading before it, number of other syllables, those (2 bytes each),
//     number of words, and for each: cost / COST_STEP and its characters, one (2 bytes) per syllable
import fs from "node:fs"
import path from "node:path"

const OUT = path.join(import.meta.dirname, "../app/src/main/resources/chinese_words.bin")
const COST_STEP = 50
const COST_PER_LOG = 500
const NO_SYLLABLES = new Set(["m", "n", "ng", "hm", "hng"])

// The word list is from 2009, and doesn't know Myanmar well
const EXTRA = `
    微信 wei xin 20000|微博 wei bo 8000|抖音 dou yin 8000|视频通话 shi pin tong hua 800|朋友圈 peng you quan 4000|二维码 er wei ma 3000
    扫码 sao ma 2000|直播 zhi bo 5000|点赞 dian zan 3000|外卖 wai mai 5000|快递 kuai di 5000|网红 wang hong 2000|自拍 zi pai 2000
    表情包 biao qing bao 1500|网购 wang gou 2000|手机号 shou ji hao 2000|充电宝 chong dian bao 1000|人工智能 ren gong zhi neng 3000
    高铁 gao tie 4000|共享单车 gong xiang dan che 500|移动支付 yi dong zhi fu 500|截图 jie tu 2000|群聊 qun liao 1500|私信 si xin 1000
    缅甸 mian dian 3000|缅甸人 mian dian ren 1500|缅甸语 mian dian yu 1000|缅语 mian yu 800|缅币 mian bi 500|缅文 mian wen 500
    仰光 yang guang 600|曼德勒 man de le 500|内比都 nei bi du 400|勃固 bo gu 100|蒲甘 pu gan 200|瓦城 wa cheng 200|东枝 dong zhi 150
    密支那 mi zhi na 150|腊戌 la xu 150|木姐 mu jie 150|瑞丽 rui li 500|大金塔 da jin ta 200|伊洛瓦底江 yi luo wa di jiang 150|昂山素季 ang shan su ji 300
`.trim().split(/[|\n]/).map(line => {
    const [text, ...rest] = line.trim().split(" ")
    return { text, amount: +rest.pop(), reading: rest }
})

// Rude and sexual words are never suggested. Neutral words that only look alike are kept: 性能, 汉奸, 奸商.
// The single characters go too, or the words would be put together from them again.
const RUDE = new RegExp([
    "^[婊嫖妓娼淫奸肏屄屌]$", "他妈", "妈的$", "妈逼", "[傻牛]逼", "狗[屁屎日]", "狗娘", "吃屎", "臭屁", "屁[话事用眼]", "王八", "混蛋", "滚蛋", "杂种", "畜生",
    "婊子", "[嫖妓娼淫]", "强奸", "轮奸", "通奸", "发骚", "风骚", "闷骚", "骚货", "荡妇", "贱[货人贱]", "犯贱", "乱伦", "裸[体女聊照奔睡]", "[全半]裸",
    "肛交", "口交", "性交", "做爱", "性爱", "性欲", "情欲", "性高潮", "性幻想", "性趣", "性骚扰", "性器官", "性伴侣", "性感", "叫床", "射精", "精液", "遗精", "早泄",
    "阳痿", "勃起", "自慰", "打炮", "春药", "阳具", "龟头", "鸡巴", "阴[部茎毛蒂唇]", "乳头", "色情", "情色", "色狼", "艳照", "三级片", "三陪", "成人电影",
    "猥[亵琐]", "一夜情", "激情戏", "泡妞", "支那", "日本鬼子",
].join("|"))

const list = fs.readFileSync(process.argv[2], "utf16le").replace("﻿", "").split(/\r?\n/).filter(Boolean).map(line => {
    const [text, amount, isRare, ...reading] = line.trim().split(" ")
    return { text, amount: +amount, isRare: isRare === "1", reading }
})

const words = new Map()
for (const word of [...list.filter(w => !w.isRare), ...EXTRA]) {
    if (word.reading.some(s => NO_SYLLABLES.has(s)) || word.text.length !== word.reading.length || RUDE.test(word.text)) continue
    const key = word.text + word.reading.join(" ")
    if (!(words.get(key)?.amount > word.amount)) words.set(key, word)
}
const all = [...words.values()]
const total = all.reduce((sum, w) => sum + w.amount, 0)

const syllables = [...new Set(all.flatMap(w => w.reading))].sort()
const ids = new Map(syllables.map((s, i) => [s, i]))
const byReading = new Map()
for (const word of all.sort((a, b) => b.amount - a.amount)) {
    const key = word.reading.map(s => String.fromCharCode(ids.get(s))).join("")
    if (!byReading.has(key)) byReading.set(key, [])
    if (byReading.get(key).length < 255) byReading.get(key).push(word)
}

const out = [syllables.length >> 8, syllables.length & 255]
for (const s of syllables) out.push(s.length, ...Buffer.from(s))
const readings = [...byReading.keys()].sort((a, b) => a < b ? -1 : 1)
out.push(...[24, 16, 8, 0].map(shift => readings.length >> shift & 255))
const letters = text => [...Array(text.length).keys()].flatMap(i => [text.charCodeAt(i) >> 8, text.charCodeAt(i) & 255])
let previous = ""
for (const reading of readings) {
    let shared = 0
    while (shared < reading.length && reading[shared] === previous[shared]) shared++
    previous = reading
    out.push(shared, reading.length - shared, ...letters(reading.slice(shared)), byReading.get(reading).length)
    for (const { text, amount } of byReading.get(reading)) {
        out.push(Math.min(255, Math.round(-Math.log(amount / total) * COST_PER_LOG / COST_STEP)), ...letters(text))
    }
}
fs.writeFileSync(OUT, Buffer.from(out))
console.log(`${syllables.length} syllables, ${readings.length} readings, ${all.length} words, ${out.length} bytes`)
console.log("Without a character:", syllables.filter(s => !byReading.has(String.fromCharCode(ids.get(s)))).join(" ") || "none")
