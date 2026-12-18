// Makes the dictionary that turns Japanese sounds into words with kanji.
//
//     node tools/make_japanese_words.mjs <folder>
//
// The folder holds dictionary00.txt to dictionary09.txt and connection_single_column.txt from
// https://github.com/google/mozc, src/data/dictionary_oss. See assets/credits.txt for the licences.
//
// Mozc's dictionary says for each word how it is read, how common it is (a lower cost is more common)
// and which of 2672 types of word it is at its left and right side. A table has the cost of every type
// following every other. Here only the common words are kept, and types that behave alike are grouped,
// which makes the table 100 times smaller. The result is read by JapaneseWords.kt:
//
//   groups G (1 byte), G * G costs / COST_STEP by [right group of a word][left group of the next],
//   left group of the sentence end, right group of the sentence start, left and right group of nouns,
//   number of readings (4 bytes), then the readings in order:
//     letters shared with the reading before it, number of other letters, those letters (kana - BASE),
//     number of words, and for each: left group, right group, cost / COST_STEP, and the bytes of its
//     text with their number before it, or 0 if it is the reading itself, or 1 if it is that in katakana
import fs from "node:fs"
import path from "node:path"

const OUT = path.join(import.meta.dirname, "../app/src/main/resources/japanese_words.bin")
const MAX_COST = 5600
const MAX_WORDS_PER_READING = 24
const GROUPS = 254
const EXACT = 190 // types that are used most get a group of their own
const COST_STEP = 50
const BASE = 0x3040
const NOUN = 1851

// Rude and sexual words are never suggested. Neutral words that only look alike are kept: 裸足, ヌードル, 色情報.
const RUDE = new RegExp([
    "^(くそ|クソ|糞)(?![尿便])", "胸(くそ|クソ|糞)", "けったくそ", "(ドチャ|バチ|サブカル)クソ", "[キき][チち][ガが][イい]$", "気違い", "^ビッチ$", "ファック(?!ス)", "^支那", "^土人",
    "(?<!ユニ)セックス", "ポルノ(?!グラフィティ)", "^極?エロ($|[いぅうかきくけさっ本画動漫ゲ可])", "エロチ", "エログロ", "レイプ", "[強輪獣]姦", "相姦", "性交", "売春", "買春", "[淫娼]",
    "猥[褻談]", "わいせつ", "ワイセツ", "陰[茎核毛]", "ペニス", "クリトリス", "^(ちん|チン)(ぽ|ポ|こ|コ|ちん|チン)$", "^(まんこ|マンコ)$", "オナニー", "自慰(?!隊)", "フェラチオ", "^フェラ$",
    "射精", "精液", "勃起", "[巨爆]乳", "乳首", "おっぱい", "ヌード(?!ル)", "全裸", "痴[漢女]", "アダルト(ビデオ|サイト|グッズ)", "童貞", "潮吹(?!岩)", "中出(し|$)", "騎乗位", "援交",
    "[凌陵]辱", "緊縛", "情欲", "性欲", "性感", "色情(?!報)", "愛液", "ラブホ(?!リ)", "ラブホテル", "ソープランド", "デリヘル", "風俗(嬢|店)", "ヤリマン", "^(レズ|ホモ)$",
].join("|"))

const folder = process.argv[2]
const byte = cost => Math.min(255, Math.max(0, Math.round(cost / COST_STEP)))
const katakana = text => text.replace(/[ぁ-ゖ]/g, c => String.fromCharCode(c.charCodeAt(0) + 0x60))

const all = []
for (let i = 0; i < 10; i++) {
    for (const line of fs.readFileSync(path.join(folder, `dictionary0${i}.txt`), "utf8").split("\n")) {
        const [reading, left, right, cost, text] = line.split("\t")
        if (text) all.push({ reading, left: +left, right: +right, cost: +cost, text })
    }
}

const file = fs.readFileSync(path.join(folder, "connection_single_column.txt"))
let at = 0
const number = () => {
    let value = 0
    while (file[at] >= 48) value = value * 10 + file[at++] - 48
    while (at < file.length && file[at] < 48) at++
    return value
}
const size = number()
const connection = new Float32Array(size * size).map(number)

/** Groups the rows (or columns) of the table that are alike, by k-means. Returns the group of each type. */
function group(value, weight) {
    const order = [...weight.keys()].sort((a, b) => weight[b] - weight[a])
    const groups = new Int32Array(size).fill(-1)
    order.slice(0, EXACT).forEach((type, i) => { groups[type] = i })
    const rest = order.slice(EXACT).filter(type => weight[type] > 0)
    const k = GROUPS - EXACT
    let centres = Array.from({ length: k }, (_, i) => Float32Array.from({ length: size }, (_, j) => value(rest[Math.floor(i * rest.length / k)], j)))
    for (let round = 0; round < 12; round++) {
        const sums = centres.map(() => new Float64Array(size)), totals = new Float64Array(k)
        for (const type of rest) {
            let best = 0, bestDistance = Infinity
            centres.forEach((centre, c) => {
                let distance = 0
                for (let j = 0; j < size && distance < bestDistance; j++) distance += (value(type, j) - centre[j]) ** 2
                if (distance < bestDistance) { bestDistance = distance; best = c }
            })
            groups[type] = EXACT + best
            totals[best] += weight[type]
            for (let j = 0; j < size; j++) sums[best][j] += value(type, j) * weight[type]
        }
        centres = centres.map((centre, c) => totals[c] ? Float32Array.from(sums[c], s => s / totals[c]) : centre)
    }
    return groups
}

const byReading = new Map()
let leftOut = 0
for (const word of all.sort((a, b) => a.cost - b.cost)) {
    if (word.cost > MAX_COST) break
    const isLatin = /^[ -~]*$/.test(word.text) // a text of 1 byte would also be taken for katakana
    if (!/^[ぁ-ゖー]+$/.test(word.reading) || isLatin || Buffer.byteLength(word.text) > 255 || RUDE.test(word.text)) { leftOut++; continue }
    if (!byReading.has(word.reading)) byReading.set(word.reading, [])
    const words = byReading.get(word.reading)
    if (words.length < MAX_WORDS_PER_READING && !words.some(w => w.text === word.text && w.left === word.left && w.right === word.right)) words.push(word)
}

// How often each type is used, found by walking through sentences: from the start, follow the table to
// the next word again and again, as likely as the costs say (500 times the natural logarithm).
const likely = cost => Math.exp(-cost / 500)
const kinds = new Map()
for (const words of byReading.values()) for (const { left, right, cost } of words) {
    const key = left * size + right
    kinds.set(key, (kinds.get(key) ?? 0) + likely(cost))
}
const follows = connection.map(likely)
const leftWeight = new Float64Array(size), rightWeight = new Float64Array(size)
let now = new Float64Array(size)
now[0] = 1
for (let step = 0; step < 25; step++) {
    const starts = new Float64Array(size), next = new Float64Array(size)
    now.forEach((amount, r) => {
        if (amount > 1e-9) for (let l = 0; l < size; l++) starts[l] += amount * follows[r * size + l]
    })
    let total = 0
    for (const [key, amount] of kinds) {
        const left = Math.floor(key / size), used = starts[left] * amount
        leftWeight[left] += 1e-12
        rightWeight[key % size] += 1e-12
        next[key % size] += used
        total += used
    }
    for (const [key, amount] of kinds) leftWeight[Math.floor(key / size)] += starts[Math.floor(key / size)] * amount / total
    now = next.map((amount, r) => { rightWeight[r] += amount / total; return amount / total })
}
for (const type of [0, NOUN]) leftWeight[type] = rightWeight[type] = 100
const rightGroup = group((type, j) => connection[type * size + j], rightWeight)
const leftGroup = group((type, j) => connection[j * size + type], leftWeight)

const sums = new Float64Array(GROUPS * GROUPS), totals = new Float64Array(GROUPS * GROUPS)
for (let r = 0; r < size; r++) for (let l = 0; l < size; l++) {
    if (rightGroup[r] < 0 || leftGroup[l] < 0) continue
    const cell = rightGroup[r] * GROUPS + leftGroup[l], weight = rightWeight[r] * leftWeight[l]
    sums[cell] += connection[r * size + l] * weight
    totals[cell] += weight
}

const out = [GROUPS]
for (let i = 0; i < sums.length; i++) out.push(byte(totals[i] ? sums[i] / totals[i] : 12000))
out.push(leftGroup[0], rightGroup[0], leftGroup[NOUN], rightGroup[NOUN])
const readings = [...byReading.keys()].sort((a, b) => a < b ? -1 : 1)
out.push(...[24, 16, 8, 0].map(shift => readings.length >> shift & 255))
let previous = "", count = 0
for (const reading of readings) {
    let shared = 0
    while (shared < reading.length && reading[shared] === previous[shared]) shared++
    previous = reading
    const letters = [...reading.slice(shared)].map(c => c.charCodeAt(0) - BASE)
    const words = byReading.get(reading)
    out.push(shared, letters.length, ...letters, words.length)
    for (const word of words) {
        count++
        out.push(leftGroup[word.left], rightGroup[word.right], byte(word.cost))
        if (word.text === reading) out.push(0)
        else if (word.text === katakana(reading)) out.push(1)
        else out.push(Buffer.byteLength(word.text), ...Buffer.from(word.text))
    }
}
fs.writeFileSync(OUT, Buffer.from(out))
console.log(`${readings.length} readings, ${count} words, ${out.length} bytes, ${leftOut} left out for other letters`)
const c = (r, l) => [connection[r * size + l], COST_STEP * out[1 + rightGroup[r] * GROUPS + leftGroup[l]]].join(" -> ")
console.log("tabe+masu", c(694, 240), "| masu+tabe", c(240, 694), "| gakusei+desu", c(1851, 172), "| watashi+ha", c(1851, 283))
