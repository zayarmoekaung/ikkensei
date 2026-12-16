"""Generates the built-in sound packs in app/src/main/assets/sound_packs. Run from the project root.

Everything is synthesised here, so there is nothing to license. The packs use the same format
as imported ones (docs/SOUND_PACKS.md), so zipping one of the folders gives a working example.
"""
import json, math, os, random, struct, wave

RATE = 44100
OUT = "app/src/main/assets/sound_packs"
TAU = 2 * math.pi


def save(pack, name, data, gain, fade=True):
    peak = max(abs(x) for x in data)
    data = [x / peak * gain for x in data]
    if fade:
        n = int(RATE * 0.005)
        for i in range(n):
            data[-1 - i] *= i / n
    os.makedirs(f"{OUT}/{pack}", exist_ok=True)
    with wave.open(f"{OUT}/{pack}/{name}.wav", "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(x * 32767)) for x in data))


def manifest(pack, content):
    with open(f"{OUT}/{pack}/pack.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump(content, f, ensure_ascii=False, indent=2)
        f.write("\n")


def render(seconds, f):
    return [f(i / RATE) for i in range(int(RATE * seconds))]


def noise(seed, cutoff=None):
    """White noise as a function of time order; with a cutoff (Hz) it is smoothed into a duller sound."""
    r = random.Random(seed)
    if cutoff is None:
        return lambda: r.uniform(-1, 1)
    a, state = 1 - math.exp(-TAU * cutoff / RATE), [0.0]

    def step():
        state[0] += a * (r.uniform(-1, 1) - state[0])
        return state[0] * math.sqrt(2 / a)
    return step


def hit(t, at, decay):
    """1 at the moment [at], fading with the given rate after it, 0 before."""
    return math.exp(-(t - at) * decay) if t >= at else 0.0


# ---- Typewriter -----------------------------------------------------------------------------

def strike(seed, body, ring, length=0.16, thump=0.5):
    """Key lever, then the type slug hitting paper on the roller, then the frame ringing briefly."""
    bright, dull = noise(seed), noise(seed + 1, 900)
    return render(length, lambda t:
        0.25 * bright() * hit(t, 0, 900)
        + 1.0 * bright() * hit(t, 0.012, 420)
        + thump * dull() * hit(t, 0.012, 70)
        + 0.5 * math.sin(TAU * body * t) * hit(t, 0.012, 75)
        + 0.22 * math.sin(TAU * ring * t) * hit(t, 0.012, 55)
        + 0.12 * math.sin(TAU * ring * 1.61 * t) * hit(t, 0.012, 80)
        + 0.2 * bright() * hit(t, 0.062, 600))


def chime():
    """The margin bell: a small struck bell, after the key itself."""
    click = strike(40, 190, 1900, 1.6)
    partials = ((1, 1.0, 3.2), (2.01, 0.35, 5), (2.74, 0.45, 6), (4.15, 0.22, 10), (5.43, 0.15, 16))
    bell = render(1.6, lambda t: sum(
        a * math.sin(TAU * 2093 * r * (t - 0.03)) * hit(t, 0.03, d) for r, a, d in partials))
    return [0.5 * c + 0.6 * b for c, b in zip(click, bell)]


def spacebar():
    clack, dull = noise(50), noise(51, 500)
    return render(0.2, lambda t:
        1.1 * dull() * hit(t, 0, 45) + 0.5 * clack() * hit(t, 0, 500)
        + 0.6 * math.sin(TAU * 120 * t) * hit(t, 0, 40) + 0.35 * clack() * hit(t, 0.07, 500))


def ratchet():
    n = noise(60)
    return render(0.16, lambda t: sum(
        (n() + 0.6 * math.sin(TAU * 2600 * t)) * hit(t, at, 650) for at in (0, 0.035, 0.07)))


def shift():
    clack, dull = noise(70), noise(71, 350)
    return render(0.2, lambda t:
        1.2 * dull() * hit(t, 0, 35) + 0.5 * math.sin(TAU * 85 * t) * hit(t, 0, 30) + 0.4 * clack() * hit(t, 0.01, 300))


save("typewriter", "key", strike(1, 240, 2300), 0.75)
save("typewriter", "key_low", strike(11, 205, 1950, thump=0.65), 0.75)
save("typewriter", "chime", chime(), 0.8)
save("typewriter", "space", spacebar(), 0.75)
save("typewriter", "backspace", ratchet(), 0.6)
save("typewriter", "shift", shift(), 0.75)

once = lambda file: {"file": file + ".wav", "play": "once"}
manifest("typewriter", {
    "name": "Typewriter",
    "description": "Key strikes, and a chime on Enter",
    "sounds": {n: once(n) for n in ("key", "key_low", "chime", "space", "backspace", "shift")},
    "keys": {
        "default": "key",
        # Alternate keys strike a little lower, so fast typing doesn't sound like a machine gun
        **{f"row{r}.{c}": "key_low" for r in range(1, 6) for c in range(1 + r % 2, 12, 2)},
        "enter": "chime", "space": "space", "backspace": "backspace", "shift": "shift",
    },
})


# ---- Techno keyboard ------------------------------------------------------------------------

def lead(freq):
    """One second of three slightly detuned saw waves.

    Every partial completes whole cycles in that second, so it repeats without a seam and a held
    key gives one unbroken, slowly moving note. The side waves are too quiet to ever cancel the
    main one, which would make the note flip up an octave. Partials stop well below the point where they
    would fold back when the note is played an octave higher.
    """
    table = [math.sin(TAU * i / RATE) for i in range(RATE)]
    out = [0.0] * RATE
    for f, level in ((freq, 1.0), (freq - 1, 0.3), (freq + 2, 0.3)):
        k = 1
        while k * f < 9000:
            amp = level / k / math.sqrt(1 + (k * f / 3500) ** 4)  # soft low-pass filter
            step = k * f
            for i in range(RATE):
                out[i] += amp * table[(step * i) % RATE]
            k += 1
    return out


def kick():
    n = noise(80)
    return render(0.35, lambda t: math.sin(TAU * (48 * t + 4.2 * (1 - math.exp(-t * 35)))) * math.exp(-t * 11)
                  + 0.25 * n() * math.exp(-t * 500))


def snare():
    n = noise(81)
    return render(0.25, lambda t: 0.8 * n() * math.exp(-t * 22) + 0.7 * math.sin(TAU * 190 * t) * math.exp(-t * 30))


def hat(decay, length):
    n, last = noise(82), [0.0]

    def f(t):
        x = n(); y = x - last[0]; last[0] = x  # keeps only the high part
        return y * math.exp(-t * decay)
    return render(length, f)


def clap():
    n, dull = noise(83), noise(84, 2500)
    return render(0.3, lambda t: (0.5 * n() + dull()) * (
        sum(hit(t, at, 350) for at in (0, 0.011, 0.023)) + 0.8 * hit(t, 0.034, 20)))


# F♯ sits in the middle of each octave row, so no note is shifted far from the recording
save("techno", "lead_low", lead(370), 0.5, fade=False)
save("techno", "lead_high", lead(740), 0.45, fade=False)
save("techno", "kick", kick(), 0.85)
save("techno", "snare", snare(), 0.6)
save("techno", "hat", hat(70, 0.1), 0.4)
save("techno", "open_hat", hat(14, 0.35), 0.4)
save("techno", "clap", clap(), 0.65)

NAMES = ("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
WHITE = (0, 2, 4, 5, 7, 9, 11)


def notes(white_row, sound, count):
    """A piano over two keyboard rows: white keys on one, black keys on the row above, between them."""
    keys = {}

    def put(row, column, semitone):
        keys[f"row{row}.{column}"] = {"sound": sound, "semitones": semitone - 6, "label": NAMES[semitone % 12]}
    for i in range(count):
        semitone = 12 * (i // 7) + WHITE[i % 7]
        put(white_row, i + 1, semitone)
        if i > 0 and i % 7 not in (0, 3):
            put(white_row - 1, i + 1, semitone - 1)
    return keys


def drum(sound, label):
    return {"sound": sound, "label": label}


keys = {**notes(4, "lead_low", 7), **notes(2, "lead_high", 11)}
# The keys between the black ones would be silent on a piano. Here they are drums.
for name, sound, label in (
    ("row3.1", "kick", "kick"), ("row3.4", "snare", "snr"), ("row3.8", "clap", "clap"),
    ("row3.9", "hat", "hat"), ("row3.10", "open_hat", "open"),
    ("row1.1", "kick", "kick"), ("row1.4", "snare", "snr"), ("row1.8", "clap", "clap"),
    ("row5.1", "hat", "hat"), ("row5.2", "open_hat", "open"),
):
    keys[name] = drum(sound, label)
keys.update({"space": drum("kick", "kick"), "enter": drum("clap", "clap"),
             "backspace": drum("snare", "snr"), "shift": drum("hat", "hat"), "default": "hat"})
manifest("techno", {
    "name": "Techno keyboard",
    "description": "Play tunes: synth notes and drums",
    "sounds": {"lead_low": {"file": "lead_low.wav", "play": "hold"}, "lead_high": {"file": "lead_high.wav", "play": "hold"},
               **{n: once(n) for n in ("kick", "snare", "hat", "open_hat", "clap")}},
    "keys": keys,
})
