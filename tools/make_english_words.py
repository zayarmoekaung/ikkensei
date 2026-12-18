"""Makes the list of English words, with how they sound, for typing English in Burmese letters.

    python -I tools/make_english_words.py cmudict.dict en_50k.txt

cmudict.dict: https://github.com/cmusphinx/cmudict (BSD licence)
en_50k.txt:   https://github.com/hermitdave/FrequencyWords, content/2018/en (CC BY-SA 4.0, and so is the result)

Each line of the result is "sounds word commonness", sorted by sound, so that words that start the
same are next to each other. Commonness is 10 * ln(rank): 0 is the most common word. Every sound is
one character, see SOUNDS. EnglishSounds.kt knows the same characters.
"""
import math
import pathlib
import sys

OUT = pathlib.Path(__file__).parent.parent / "app/src/main/resources/english_words.txt"

SOUNDS = {
    "AA": "A", "AE": "@", "AH": "^", "AO": "c", "AW": "W", "AY": "I", "EH": "E", "ER": "R", "EY": "e",
    "IH": "i", "IY": "y", "OW": "o", "OY": "O", "UH": "u", "UW": "U",
    "B": "b", "CH": "C", "D": "d", "DH": "D", "F": "f", "G": "g", "HH": "h", "JH": "J", "K": "k", "L": "l",
    "M": "m", "N": "n", "NG": "N", "P": "p", "R": "r", "S": "s", "SH": "S", "T": "t", "TH": "T", "V": "v",
    "W": "w", "Y": "j", "Z": "z", "ZH": "Z",
}

# The frequency list splits these in two, so they get a rank by hand, and the halves are put right below
CONTRACTIONS = {
    60: "i'm it's don't", 100: "that's you're can't i'll he's didn't let's",
    160: "she's we're they're what's there's isn't won't i've doesn't you'll",
    260: "we'll you've wasn't wouldn't couldn't i'd haven't who's aren't he'll",
    420: "shouldn't hasn't weren't we've you'd they'll here's where's how's she'll ain't we'd he'd she'd hadn't they've it'll",
}
HALVES = {"don": 3000, "won": 1500, "haven": 8000, "ll": None, "re": None, "ve": None, "ain": None, "didn": None, "doesn": None,
          "isn": None, "wasn": None, "couldn": None, "wouldn": None, "hasn": None, "aren": None, "shouldn": None, "weren": None,
          "hadn": None, "gon": None, "wan": None, "em": None}

# Words that matter more here than in film subtitles, or aren't in one of the lists: rank, and sounds if needed
EXTRA = {
    "myanmar": (900, "M Y AA N M AA"), "burma": (2500, None), "burmese": (2000, None), "yangon": (1500, "Y AA N G OW N"),
    "mandalay": (2500, None), "facebook": (700, None), "google": (900, None), "youtube": (900, None), "wifi": (1200, None),
    "viber": (2000, "V AY B ER"), "tiktok": (1500, "T IH K T AA K"), "telegram": (2000, None), "messenger": (1500, None),
    "instagram": (2000, None), "selfie": (2500, None), "app": (1500, None), "email": (1200, None), "online": (1000, None),
    "internet": (1000, None), "password": (2000, None), "iphone": (2500, None), "blog": (3000, None), "website": (2500, None),
    "download": (2500, None), "laptop": (2500, None), "covid": (4000, "K OW V IH D"), "android": (3500, None),
}

CAPITALS = set("""i i'm i'll i've i'd english burmese burma myanmar yangon mandalay america american british england london
china chinese japan japanese thailand korea korean india indian asia europe paris singapore god jesus christmas facebook google youtube
viber tiktok telegram instagram messenger android monday tuesday wednesday thursday friday saturday sunday january february april june
july august september october november december""".split())
SPECIAL = {"iphone": "iPhone", "wifi": "Wi-Fi", "ok": "OK", "tv": "TV", "usa": "USA", "youtube": "YouTube", "tiktok": "TikTok"}

# Not offered by themselves. Parts of words: nothing is lost by leaving out a few harmless ones.
RUDE = ("fuck", "shit", "cunt", "nigg", "faggot", "bitch", "whore", "slut", "retard", "cock", "dick", "pussy", "wank", "kike", "spic ", "chink", "porn", "bugger")
RUDE_WORDS = set("""ass asses asshole assholes arse arses arsehole jackass dumbass badass smartass bastard bastards bollocks damn damned
goddamn goddamned crap craps crappy piss pisses pissed pissing turd turds fag fags dyke dykes gook gooks coon coons homo homos negro negroes
negros tranny boob boobs tit tits titty titties blowjob blowjobs orgy orgies orgasm orgasms dildo dildos erotic erotica eroticism horny kinky
fetish hooker hookers stripper strippers brothel brothels pimp pimps pimping prostitute prostitutes prostitution rape raped rapes raping
rapist rapists incest incestuous molest molested molester molesters molesting molestation pedophile pedophiles masturbate masturbated
masturbating masturbation ejaculate ejaculation erection erections penis penises vagina vaginal clitoris semen sperm cum anal anus nipple
nipples nude nudes nudity nudist topless sexy sexier sexiest sexting sodom sodomy sodomized bondage""".split())
KEEP = {"cocktail", "cocktails", "peacock", "cockpit", "cockroach", "cockroaches", "hancock", "hitchcock", "dickens"}


def main(dictionary, frequencies):
    ranks = {}
    for line in open(frequencies, encoding="utf-8"):
        ranks.setdefault(line.split()[0], len(ranks) + 1)
    for word, rank in HALVES.items():
        ranks.pop(word, None)
        if rank:
            ranks[word] = rank
    for rank, words in CONTRACTIONS.items():
        ranks.update({word: rank + i * 8 for i, word in enumerate(words.split())})
    ranks.update({word: rank for word, (rank, _) in EXTRA.items()})

    sounds = {}
    for line in open(dictionary, encoding="utf-8"):
        word, *phones = line.split("#")[0].split()
        sounds.setdefault(word.split("(")[0], []).append(phones)
    sounds.update({word: [phones.split()] for word, (_, phones) in EXTRA.items() if phones})

    lines = set()
    for word, rank in ranks.items():
        if len(word) == 1 and word not in "ai" or word not in sounds or "." in word or word.startswith("'"):
            continue
        if word in RUDE_WORDS or any(part in word + " " for part in RUDE) and word not in KEEP:
            continue
        shown = SPECIAL.get(word) or (word[0].upper() + word[1:] if word in CAPITALS else word)
        for phones in sounds[word]:
            # AH0, the weak vowel of "about", is easily left out or heard as something else
            text = "".join("x" if p == "AH0" else SOUNDS[p.rstrip("012")] for p in phones)
            lines.add((text, shown, round(10 * math.log(rank))))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as out:
        out.write("# English words by sound. Made by tools/make_english_words.py from the CMU Pronouncing Dictionary and\n"
                  "# FrequencyWords by Hermit Dave. Licence: CC BY-SA 4.0. See assets/credits.txt.\n")
        out.writelines(f"{s} {w} {c}\n" for s, w, c in sorted(lines))
    print(len(lines), "lines", OUT.stat().st_size, "bytes")


main(*sys.argv[1:])
