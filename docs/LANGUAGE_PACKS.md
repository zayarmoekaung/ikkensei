# Making a language pack

A language pack adds a language, or a new way of typing one, to Ikkensei. It is a `.zip` file with a `pack.json` and, if you like, a word list. Add it under **Your languages → Add a language**. It then shows up behind the 🌐 key like any other language.

A pack only holds data, never code. It can't read, save or send what you type.

## Examples to try

| Pack | What it shows |
|---|---|
| [Thai](language_packs/thai.zip) | A keyboard with its own keys |
| [Romaji](language_packs/romaji.zip) | Typing rules and words: `nihon` gives 日本 |
| [Korean in Burmese letters](language_packs/korean-in-burmese.zip) | The Burmese keys with another language's words: `ဆာရန်ဟဲယို` gives 사랑해요 |
| [Klingon in Burmese letters](language_packs/klingon.zip) | Both together: rules that can spell any word, and a list that fixes near misses: `ခပ်လာ` gives Qapla' |

The word lists in these are short, and are only there to show how it works. To make your own pack, unzip one of them, change it, and zip it again.

## A keyboard with its own keys

```json
{
  "name": "Français",
  "description": "French, with accents on shift",
  "letters": "abc",
  "rows": [
    "a z e r t y u i o p",
    "q s d f g h j k l m",
    { "keys": "w x c v b n é è à ç", "shift": "W X C V B N É È À Ç" }
  ],
  "comma": ", ;",
  "stop": ". ?"
}
```

| Field | Meaning |
|---|---|
| `name` | Required. Shown on the space bar and in the language list, up to 24 characters. |
| `description` | Shown in the settings, up to 80 characters. |
| `letters` | Up to 4 characters, for the key that leads back from the symbols. |
| `rows` | The keys, with spaces between them. Give 4 rows, or 3 to get `1` to `0` above them. |
| `comma`, `stop` | The keys beside the space bar: what they type, and after a space what they type with shift. |
| `keys_like` | Instead of `rows`: `english` or `burmese` copies those keys. |

A row is just its keys, or an object with `keys` and `shift`. Without `shift`, shift types the capital letter. There is room for 12 keys in a row and 10 in the last one, because shift and delete are added to it. The space bar, 🌐, emoji, symbols and enter are added too.

With `"keys_like": "burmese"`, people type in သင်ပုန်းကြီး order, as on the Burmese keyboard: `ေ` first, then the letter.

## Typing rules

```json
"rules": { "ka": "か", "kya": "きゃ", "n": "ん", "na": "な" }
```

Rules turn typed letters into others while you type. The longest rule that fits wins, so `n` is ん until `a` makes it な. The word stays underlined until you end it with a space, enter or punctuation, and delete takes back one typed letter at a time.

Rules also work for accents, as in `"aa": "â"` or `"e'": "é"`.

## Words

```json
"words": "words.txt",
"spaces": true
```

`words.txt` has a line for each spelling: what is typed, a tab, and the words for it with tabs between them. If there are rules, use what they make. Save it as UTF-8. Lines that start with `#` are ignored.

```
にほん	日本	二本
はし	橋	箸	端
hello
```

A line with only a word, like `hello`, suggests it while it is being typed.

- Space, enter and punctuation take the first suggestion. That is the first word for exactly what was typed, or what was typed itself if the list doesn't have it.
- **Put common words first.** Longer words that start the same are suggested in the order of the list.
- Set `spaces` to `false` for languages that don't put spaces between words. Space then only takes the suggestion, and several words can be typed in one go.

In password fields, packs with rules or words give way to the plain English keys.

## Good to know

- To update a language, add the new zip. A pack with the same `name` takes the place of the old one.
- Limits: 5,000 rules, 200,000 lines of words, 32 characters for a spelling, 64 for a word, 20 MB for the list and 50 MB for the zip.
- Files can be in a folder inside the zip, as long as `pack.json` is in that folder too.
- If something is wrong with a pack, Ikkensei says what it is and adds nothing.
- Only share word lists that you are allowed to share.
