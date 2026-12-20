"""Generates the womp womp sound in app/src/main/res/raw and the Sad Violin pack in docs/sound_packs.
Run from the project root. Everything is synthesised here, so there is nothing to license.
"""
import json, math, os, random, struct, wave

RATE = 22050
TAU = 2 * math.pi
RAW = "app/src/main/res/raw"
PACK = "docs/sound_packs/sad-violin"


def save(path, data, gain=0.9, loop=False):
    peak = max(abs(x) for x in data)
    data = [x / peak * gain for x in data]
    if not loop:
        fade = int(RATE * 0.03)
        for i in range(fade):
            data[-1 - i] *= i / fade
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(x * 32767)) for x in data))
    print(path, round(len(data) / RATE, 2), "s")


def curve(t, points):
    """Straight lines through (time, value) points."""
    for (t0, v0), (t1, v1) in zip(points, points[1:]):
        if t < t1:
            return v0 + (v1 - v0) * max(0.0, t - t0) / (t1 - t0)
    return points[-1][1]


def room(data, amount, seconds=0.5):
    """Parallel echoes, smeared by two more passes. They die out in about this many seconds."""
    n = len(data)
    wet = [0.0] * n
    for delay in (0.0297, 0.0371, 0.0411, 0.0437):
        d, back = int(RATE * delay), 10 ** (-3 * delay / seconds)
        line = [0.0] * n
        for i in range(n):
            line[i] = data[i] + (back * line[i - d] if i >= d else 0)
            wet[i] += line[i] / 4
    for delay in (0.005, 0.0017):
        d, g, out = int(RATE * delay), 0.7, [0.0] * n
        for i in range(n):
            out[i] = -g * wet[i] + (wet[i - d] + g * out[i - d] if i >= d else 0)
        wet = out
    return [x + amount * y for x, y in zip(data, wet)]


def bell(f, centre, width):
    return 1 / (1 + ((f - centre) / width) ** 2)


# --- Trombone with a plunger in front of it ---

def trombone(notes):
    """Notes are (start, length, pitch, how far it sinks in semitones, wobble)."""
    total = max(start + length for start, length, *_ in notes) + 0.12
    out = [0.0] * int(RATE * total)
    for start, length, pitch, sink, wobble in notes:
        phase, first = 0.0, int(start * RATE)
        for i in range(int(length * RATE)):
            t = i / RATE
            x = t / length
            # Scoops up into the note, then gives up
            bend = curve(x, [(0, -1.2), (0.12, 0), (0.45, 0), (1, -sink)])
            bend += wobble * math.sin(TAU * 5.2 * t) * min(1, max(0, t - 0.2) * 4)
            f = pitch * 2 ** (bend / 12)
            phase += f / RATE
            # The plunger opens and closes: "w-o-mp"
            mouth = curve(x, [(0, 260), (0.22, 1500), (0.6, 900), (1, 280)])
            level = curve(x, [(0, 0), (0.07, 1), (0.6, 0.85), (0.88, 0.4), (1, 0)])
            s = 0.0
            for k in range(1, int(min(24, 5000 / f)) + 1):
                fk = k * f
                s += math.sin(TAU * k * phase) / k ** 0.6 / (1 + (fk / mouth) ** 4) * (0.5 + bell(fk, mouth, 250))
            out[first + i] += math.tanh(1.3 * s) * level
    return out


# --- Violin ---

# Where a violin's wood rings. Vibrato moves every overtone across these, which is what makes it weep.
WOOD = ((280, 40, 0.9), (460, 50, 1.0), (560, 60, 0.9), (1000, 160, 0.5), (1250, 160, 0.5), (2500, 600, 0.9), (3400, 700, 0.45))


def violin(pitch):
    """Two seconds that repeat without a seam: the note, its vibrato and the room all end where they began."""
    n = 2 * RATE
    pitch = round(pitch * 2) / 2
    wood = [0.16 + sum(a * bell(f, c, w) for c, w, a in WOOD) for f in range(RATE)]
    r = random.Random(5)
    sway = [(k, r.uniform(0, TAU), 0.03 / k) for k in range(1, 5)]  # the bow arm isn't a machine
    out = [0.0] * n
    phases = [0.0] * n
    freqs = [pitch * 2 ** (0.36 * math.sin(TAU * 11 * i / n) / 12) for i in range(n)]
    fit = pitch * 2 / (sum(freqs) / RATE)  # exactly a whole number of waves
    total = 0.0
    for i in range(n):
        phases[i] = total
        total += freqs[i] * fit / RATE
    for k in range(1, int(8500 / pitch) + 1):
        for i in range(n):
            out[i] += math.sin(TAU * k * phases[i]) / k * wood[int(k * freqs[i])]
    # Rosin: a little noise, faded over itself so that it repeats too
    noise, dull = [], 0.0
    for _ in range(n + RATE // 4):
        x = r.uniform(-1, 1)
        dull += (x - dull) * 0.45
        noise.append(x - dull)
    for i in range(RATE // 4):
        a = i * 4 / RATE
        noise[i] = noise[i] * math.sqrt(a) + noise[n + i] * math.sqrt(1 - a)
    out = [(x + 0.018 * noise[i]) * (1 + 0.07 * math.sin(TAU * 11 * i / n + 0.8) + sum(a * math.sin(TAU * k * i / n + p) for k, p, a in sway))
           for i, x in enumerate(out)]
    out = room(out + out, 0.5, 0.9)[n:]  # the second time round already has the first one's echo
    # Starting anywhere but at zero would click on every key
    start = min((i for i in range(1, n // 20) if out[i - 1] < 0 <= out[i]), key=lambda i: abs(out[i]))
    return out[start:] + out[:start]


def pluck(pitch, seconds=0.45):
    """A string plucked with a finger."""
    r, size = random.Random(9), int(RATE / pitch)
    string = [r.uniform(-1, 1) for _ in range(size)]
    for _ in range(3):
        string = [(string[i] + string[i - 1]) / 2 for i in range(size)]
    out = []
    for i in range(int(RATE * seconds)):
        x = string[i % size]
        string[i % size] = 0.985 * (x + string[(i + 1) % size]) / 2
        out.append(x)
    return room(out, 0.25)


# --- Insults ---

def timpani():
    """Dun."""
    r, dull, out = random.Random(2), 0.0, []
    for i in range(int(RATE * 1.1)):
        t = i / RATE
        dull += (r.uniform(-1, 1) - dull) * 0.08
        f = 98 * (1 + 0.04 * math.exp(-t * 18))
        out.append(sum(a * math.sin(TAU * f * m * t) * math.exp(-t * d) for m, a, d in ((1, 1, 3.2), (1.5, 0.6, 4.5), (1.99, 0.45, 6), (2.44, 0.3, 8), (3.4, 0.2, 14)))
                   + 2.5 * dull * math.exp(-t * 45))
    return room(out, 0.3, 0.7)


def rimshot():
    """Ba dum tss."""
    r, last, out = random.Random(4), 0.0, [0.0] * int(RATE * 1.35)
    for i in range(len(out)):
        t = i / RATE
        x = r.uniform(-1, 1)
        high, last = x - last, x
        for at, f in ((0.0, 210), (0.17, 150)):
            if t >= at:
                u = t - at
                out[i] += math.sin(TAU * (f * u + 3 * (1 - math.exp(-u * 30)))) * math.exp(-u * 17) + 0.5 * x * math.exp(-u * 45)
        if t >= 0.42:
            u = t - 0.42
            out[i] += 0.5 * high * math.exp(-u * 4.5) + 0.9 * math.sin(TAU * 62 * u) * math.exp(-u * 14)
    return out


def slow_clap():
    """One person. Clap... clap."""
    r, out = random.Random(6), [0.0] * int(RATE * 1.2)
    for at, loud, tone in ((0.0, 1, 0.5), (0.62, 0.85, 0.42)):
        a = b = 0.0
        for i in range(int(at * RATE), len(out)):
            u = i / RATE - at
            x = r.uniform(-1, 1)
            a += (x - a) * tone
            b += (a - b) * 0.12
            out[i] += loud * (a - b) * (math.exp(-u * 60) + 0.5 * math.exp(-abs(u - 0.009) * 300))
    return room(out, 0.5, 0.8)


def crickets():
    """Nobody laughed."""
    out = []
    for i in range(int(RATE * 1.5)):
        t = i / RATE
        s = 0.0
        for start in (0.0, 0.75):
            u = t - start
            if 0 <= u < 0.42:
                pulse = max(0.0, math.sin(TAU * 19 * u)) ** 1.5
                s += pulse * curve(u, [(0, 0.3), (0.15, 1), (0.42, 0.6)]) * (math.sin(TAU * 4350 * t) + 0.35 * math.sin(TAU * 4480 * t))
        out.append(s)
    return room(out, 0.2, 0.6)


def scratch():
    """Stop the record."""
    r, out, where = random.Random(8), [], 0.0
    groove = [0.0]
    for _ in range(RATE):
        groove.append(groove[-1] * 0.9 + r.uniform(-1, 1))
    for i in range(int(RATE * 0.42)):
        t = i / RATE
        speed = curve(t, [(0, 0.2), (0.07, 3.4), (0.14, 0.1), (0.17, -0.2), (0.25, -4.2), (0.36, -0.6), (0.42, 0)])
        where = (where + speed) % RATE
        j = int(where)
        x = groove[j] + (groove[j + 1] - groove[j]) * (where - j)
        out.append((x + 2 * math.sin(TAU * where * 190 / RATE)) * min(1, abs(speed)))
    return out


def wrong():
    """Wrong answer."""
    out = []
    for i in range(int(RATE * 0.6)):
        t = i / RATE
        s = sum(math.sin(TAU * f * k * t) / k for f in (117, 124) for k in range(1, 26, 2))
        out.append(math.tanh(1.5 * s) * curve(t, [(0, 0), (0.01, 1), (0.55, 1), (0.6, 0)]))
    return out


save(f"{RAW}/sound_womp.wav", trombone([(0, 0.55, 233, 1.2, 0), (0.62, 1.0, 208, 3.5, 0.25)]))

os.makedirs(PACK, exist_ok=True)
# F♯ is in the middle of each octave row, as in the techno pack
for name, data, gain, loop in (
    ("violin_low", violin(370), 0.6, True), ("violin_high", violin(740), 0.5, True),
    ("sad_trombone", trombone([(0, 0.36, 294, 0.8, 0), (0.38, 0.36, 277, 0.8, 0), (0.76, 0.36, 262, 0.8, 0), (1.14, 0.74, 247, 2.5, 0.4)]), 0.85, False),
    ("womp", trombone([(0, 0.6, 233, 2.5, 0)]), 0.85, False),
    ("pluck", pluck(196), 0.5, False), ("timpani", timpani(), 0.85, False), ("rimshot", rimshot(), 0.75, False),
    ("slow_clap", slow_clap(), 0.7, False), ("crickets", crickets(), 0.4, False), ("scratch", scratch(), 0.6, False), ("wrong", wrong(), 0.5, False),
):
    save(f"{PACK}/{name}.wav", data, gain, loop)

with open("app/src/main/assets/sound_packs/techno/pack.json", encoding="utf-8") as f:
    techno = json.load(f)["keys"]
keys = {spot: {**key, "sound": key["sound"].replace("lead", "violin")} for spot, key in techno.items() if "semitones" in key}
for spots, sound, label in (
    (("row1.1", "row3.1"), "timpani", "dun"), (("row1.4", "row3.4"), "rimshot", "tss"), (("row1.8", "row3.8"), "slow_clap", "clap"),
    (("row3.9",), "crickets", "crk"), (("row3.10",), "wrong", "eh"), (("row5.1",), "womp", "womp"), (("row5.2",), "crickets", "crk"),
    (("space",), "timpani", "dun"), (("enter",), "sad_trombone", "wah"), (("backspace",), "scratch", "scr"), (("shift",), "womp", "womp"),
):
    for spot in spots:
        keys[spot] = {"sound": sound, "label": label}
keys["default"] = "pluck"
sounds = sorted({k if isinstance(k, str) else k["sound"] for k in keys.values()})
pack = {
    "name": "Sad Violin", "description": "A tiny violin, a sad trombone and crickets, for those who deserve it",
    "sounds": {s: {"file": f"{s}.wav", "play": "hold" if s.startswith("violin") else "once"} for s in sounds}, "keys": keys,
}
with open(f"{PACK}/pack.json", "w", encoding="utf-8", newline="\n") as f:
    f.write(json.dumps(pack, ensure_ascii=False, indent=2) + "\n")
