"""Generates the built-in single key sounds in app/src/main/res/raw (packs: make_sound_packs.py). Run from the project root.

They are synthesised here, so there is nothing to license. Each is at least 0.3 s long
(short ones end in silence) because a held key repeats its sound.
"""
import math, random, struct, wave

RATE = 22050
OUT = "app/src/main/res/raw/sound_%s.wav"
random.seed(1)


def save(name, seconds, f, gain=0.8, loop=False):
    n = int(RATE * seconds)
    data = [f(i / RATE) for i in range(n)]
    peak = max(abs(x) for x in data)
    data = [x / peak * gain for x in data]
    if not loop:  # avoid clicks at the edges
        fade = int(RATE * 0.004)
        for i in range(fade):
            data[-1 - i] *= i / fade
    with wave.open(OUT % name, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(x * 32767)) for x in data))


def sine(freq, t):
    return math.sin(2 * math.pi * freq * t)


def noise():
    return random.uniform(-1, 1)


# A mechanical switch: press, then a softer bottom-out
save("click", 0.3, lambda t: noise() * math.exp(-t * 900) + 0.5 * sine(2100, t) * math.exp(-t * 400)
     + (0.5 * noise() * math.exp(-(t - 0.018) * 700) if t > 0.018 else 0))
save("pop", 0.3, lambda t: math.sin(2 * math.pi * (300 * t + 4200 * t * t)) * math.exp(-t * 45))
save("wood", 0.3, lambda t: (sine(820, t) + 0.5 * sine(1890, t)) * math.exp(-t * 60) + 0.3 * noise() * math.exp(-t * 500))
save("drum", 0.4, lambda t: math.sin(2 * math.pi * (55 * t + 5 * (1 - math.exp(-t * 30)))) * math.exp(-t * 14)
     + 0.15 * noise() * math.exp(-t * 200))
save("bell", 1.2, lambda t: sum(a * sine(880 * r, t) * math.exp(-t * d)
                                for r, a, d in ((1, 1, 3.5), (2.76, 0.5, 6), (5.4, 0.25, 10))), gain=0.6)
# Whole cycles of every partial in 0.5 s, so holding the key gives one unbroken note
save("organ", 0.5, lambda t: sine(440, t) + 0.5 * sine(880, t) + 0.25 * sine(1320, t) + 0.12 * sine(2640, t), gain=0.4, loop=True)
