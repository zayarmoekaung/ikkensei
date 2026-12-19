"""Makes the example language packs in docs/language_packs: a folder to read and a zip to import for each.

    python tools/make_language_packs.py

The format is in docs/LANGUAGE_PACKS.md.
"""
import json
import pathlib
import zipfile

OUT = pathlib.Path(__file__).parent.parent / "docs/language_packs"

THAI = {
    "name": "ไทย",
    "description": "Thai, with the usual Kedmanee keys",
    "letters": "กขค",
    "rows": [
        {"keys": "ๅ / _ ภ ถ ุ ึ ค ต จ ข ช", "shift": "+ ๑ ๒ ๓ ๔ ู ฿ ๕ ๖ ๗ ๘ ๙"},
        {"keys": "ๆ ไ ำ พ ะ ั ี ร น ย บ ล", "shift": "๐ \" ฎ ฑ ธ ํ ๊ ณ ฯ ญ ฐ ,"},
        {"keys": "ฟ ห ก ด เ ้ ่ า ส ว ง", "shift": "ฤ ฆ ฏ โ ฌ ็ ๋ ษ ศ ซ ."},
        {"keys": "ผ ป แ อ ิ ื ท ม ใ ฝ", "shift": "( ) ฉ ฮ ฺ ์ ? ฒ ฬ ฦ"},
    ],
    "comma": ", !",
    "stop": ". ?",
}


def kana_rules():
    rules = dict(zip("aiueo", "あいうえお"))
    rows = {
        "k": "かきくけこ", "s": "さしすせそ", "t": "たちつてと", "n": "なにぬねの", "h": "はひふへほ", "m": "まみむめも",
        "r": "らりるれろ", "g": "がぎぐげご", "z": "ざじずぜぞ", "d": "だぢづでど", "b": "ばびぶべぼ", "p": "ぱぴぷぺぽ",
    }
    for letter, row in rows.items():
        rules.update({letter + vowel: kana for vowel, kana in zip("aiueo", row)})
    for letter, kana in {"k": "き", "s": "し", "t": "ち", "n": "に", "h": "ひ", "m": "み", "r": "り", "g": "ぎ", "z": "じ", "b": "び", "p": "ぴ"}.items():
        rules.update({letter + "y" + vowel: kana + small for vowel, small in zip("auo", "ゃゅょ")})
    for start, kana in {"sh": "し", "ch": "ち", "j": "じ"}.items():
        rules[start + "i"] = kana
        rules.update({start + vowel: kana + small for vowel, small in zip("aueo", "ゃゅぇょ")})
    rules.update({"ya": "や", "yu": "ゆ", "yo": "よ", "wa": "わ", "wo": "を", "n": "ん", "nn": "ん", "tsu": "つ", "fu": "ふ", "-": "ー"})
    # A doubled letter is a small っ
    for typed, kana in list(rules.items()):
        if typed[0] in "kstpgzdbcj" and len(typed) > 1:
            rules[typed[0] + typed] = "っ" + kana
    rules["tchi"] = "っち"
    return rules


ROMAJI = {
    "name": "Romaji かな",
    "description": "Japanese in Latin letters: nihon gives 日本",
    "letters": "abc",
    "keys_like": "english",
    "comma": "、 ！",
    "stop": "。 ？",
    "rules": kana_rules(),
    "words": "words.txt",
    "spaces": False,
}
ROMAJI_WORDS = """# What is typed (after the rules), a tab, and the words for it, best first. Common words go first.
わたし	私
わたしは	私は
です
ます
は
が
を
に
で
と
の	の	野
にほん	日本
にほんご	日本語
がくせい	学生
せんせい	先生
ありがとう	ありがとう	有難う
こんにちは
すき	好き
たべ	食べ
たべる	食べる
のむ	飲む
いく	行く
みる	見る	観る
みず	水
ひと	人
きょう	今日
あした	明日
いま	今
はし	橋	箸	端
ねこ	猫
いぬ	犬
とうきょう	東京
ともだち	友達
"""

KOREAN = {
    "name": "ဘားရီးယန်း 한글",
    "description": "Korean in Burmese letters: ဆာရန်ဟဲယို gives 사랑해요",
    "keys_like": "burmese",
    "letters": "ကခဂ",
    "words": "words.txt",
}
KOREAN_WORDS = """# Korean by ear in Burmese letters. Several spellings can give the same word.
အန်ညောင်	안녕
အန်ညောင်ဟာဆေယို	안녕하세요
ကမ်ဆာဟမ်နီဒါ	감사합니다
ကိုမာဝေါ	고마워
ဆာရန်ဟဲ	사랑해
ဆာရန်ဟဲယို	사랑해요
မီအန်ဟဲ	미안해
မီအန်ဟဲယို	미안해요
နေ	네	내
အာနီယို	아니요
ဟန်ဂု	한국
မီယန်မာ	미얀마
ချင်ဂု	친구
အိုပါ	오빠
အွန်နီ	언니
မာရှီဆောယို	맛있어요
ဂျူဆေယို	주세요
မူလ်	물
ဟွာအီတင်း	화이팅	파이팅
"""


def write(folder, pack, words=None):
    files = {"pack.json": json.dumps(pack, ensure_ascii=False, indent=2) + "\n"}
    if words:
        files["words.txt"] = words
    (OUT / folder).mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUT / f"{folder}.zip", "w", zipfile.ZIP_DEFLATED) as zipped:
        for name, text in files.items():
            (OUT / folder / name).write_text(text, encoding="utf-8", newline="\n")
            # A fixed date, so that nothing changes unless the pack does
            zipped.writestr(zipfile.ZipInfo(f"{folder}/{name}", (2026, 1, 1, 0, 0, 0)), text.encode(), zipfile.ZIP_DEFLATED)


write("thai", THAI)
write("romaji", ROMAJI, ROMAJI_WORDS)
write("korean-in-burmese", KOREAN, KOREAN_WORDS)
