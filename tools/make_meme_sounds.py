"""Generates the launch pad's meme sounds in app/src/main/res/raw. Run from the project root.

They are our own take on the memes, synthesised here rather than cut from a clip, so there is nothing to license.
"""
import math, random, struct, wave

RATE = 22050
OUT = "app/src/main/res/raw/sound_%s.wav"
TAU = 2 * math.pi


def save(name, data, gain=0.9):
    peak = max(abs(x) for x in data)
    data = [x / peak * gain for x in data]
    fade = int(RATE * 0.03)
    for i in range(fade):
        data[-1 - i] *= i / fade
    with wave.open(OUT % name, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(x * 32767)) for x in data))
    print(name, round(len(data) / RATE, 2), "s")


def resonate(data, freq, width):
    """One resonance of a throat (or of whatever it is the air is leaving)."""
    r = math.exp(-math.pi * width / RATE)
    b, c = 2 * r * math.cos(TAU * freq / RATE), -r * r
    a = 1 - b - c
    y1 = y2 = 0.0
    out = []
    for x in data:
        y = a * x + b * y1 + c * y2
        y1, y2 = y, y1
        out.append(y)
    return out


def brighten(data, amount):
    """Less bass, which phone speakers can't play anyway."""
    return [x - amount * before for before, x in zip([0.0] + data, data)]


def curve(t, points):
    """Straight lines through (time, value) points."""
    for (t0, v0), (t1, v1) in zip(points, points[1:]):
        if t < t1:
            return v0 + (v1 - v0) * max(0.0, t - t0) / (t1 - t0)
    return points[-1][1]


def echo(data, tail, amount):
    """A big tiled room: parallel echoes, then two smearing passes."""
    data = data + [0.0] * int(RATE * tail)
    wet = [0.0] * len(data)
    for delay, feedback in ((0.0297, 0.80), (0.0371, 0.78), (0.0411, 0.76), (0.0437, 0.74)):
        d = int(RATE * delay)
        line = [0.0] * len(data)
        for i in range(len(data)):
            line[i] = data[i] + (feedback * line[i - d] if i >= d else 0)
            wet[i] += line[i] / 4
    for delay in (0.005, 0.0017):
        d, g = int(RATE * delay), 0.7
        out = [0.0] * len(wet)
        for i in range(len(wet)):
            out[i] = -g * wet[i] + (wet[i - d] + g * out[i - d] if i >= d else 0)
        wet = out
    return [x + amount * y for x, y in zip(data, wet)]


def fah():
    """Someone shouting FAAAH far too close to the microphone."""
    r = random.Random(7)
    n = int(RATE * 0.95)
    phase, source, hiss = 0.0, [], []
    for i in range(n):
        t = i / RATE
        pitch = curve(t, [(0, 190), (0.08, 200), (0.2, 300), (0.55, 285), (0.95, 190)])
        pitch *= 1 + 0.012 * math.sin(TAU * 5.5 * t) + r.uniform(-0.01, 0.01)
        phase = (phase + pitch / RATE) % 1
        # Vocal folds: a slow opening, then snapping shut
        pulse = math.sin(math.pi * phase / 0.6) ** 2 if phase < 0.6 else 0.0
        snap = -1.6 * math.exp(-((phase - 0.6) / 0.03) ** 2)
        loud = curve(t, [(0, 0), (0.08, 0), (0.13, 1), (0.6, 0.95), (0.95, 0)])
        source.append((pulse - 0.3 + snap + 0.12 * r.uniform(-1, 1)) * loud)
        hiss.append(r.uniform(-1, 1) * curve(t, [(0, 0), (0.05, 1), (0.09, 0.9), (0.14, 0), (1, 0)]))
    # The resonances of an open "ah", which is what makes it a vowel and not a buzzer
    source = brighten(source, 0.93)
    voice = [0.0] * n
    for freq, width, level in ((800, 90, 1.0), (1230, 110, 0.8), (2650, 170, 0.14), (3500, 240, 0.08)):
        voice = [v + level * x for v, x in zip(voice, resonate(source, freq, width))]
    peak = max(abs(v) for v in voice)
    voice = [math.tanh(2.8 * v / peak) for v in voice]  # overdriven, as it must be
    f = [a - b for a, b in zip(hiss, resonate(hiss, 900, 2500))]  # only the high part of the noise
    return echo([v + 0.16 * h for v, h in zip(voice, f)], tail=0.65, amount=0.45)


def fart(seed, seconds, pitch, flutter, wet, body):
    """Air escaping past something that flaps: uneven bursts, each with a puff of noise."""
    r = random.Random(seed)
    n = int(RATE * seconds)
    out, phase, strength, speed = [], 0.0, 1.0, 1.0
    for i in range(n):
        t = i / RATE
        phase += curve(t / seconds, pitch) * speed / RATE
        if phase >= 1:
            phase -= 1
            strength = r.uniform(1 - flutter, 1)
            if r.random() < wet:
                strength *= 0.1  # a bubble: this flap hardly opens
            speed = r.uniform(1 - flutter / 2, 1 + flutter / 2)
        burst = math.exp(-phase * 7) * min(1, phase * 25)
        level = curve(t / seconds, [(0, 0), (0.04, 1), (0.6, 0.85), (0.9, 0.5), (1, 0)])
        out.append((burst - 0.12 + 0.5 * burst * r.uniform(-1, 1)) * strength * level)
    out = brighten(out, 0.9)
    rich = [0.35 * x for x in out]
    for freq, width, gain in body:
        rich = [a + gain * b for a, b in zip(rich, resonate(out, freq, width))]
    peak = max(abs(x) for x in rich)
    return [math.tanh(2.2 * x / peak) for x in rich]


save("fah", fah())
save("fart", fart(3, 0.75, [(0, 120), (0.15, 95), (0.7, 78), (1, 58)], 0.35, 0.04,
                  [(230, 120, 1.0), (520, 200, 0.8), (1100, 400, 0.5)]))
save("fart_squeaky", fart(5, 0.55, [(0, 260), (0.35, 420), (0.6, 350), (1, 560)], 0.12, 0.02,
                          [(700, 250, 1.0), (1500, 350, 0.8), (2600, 600, 0.4)]))
save("fart_wet", fart(11, 1.0, [(0, 85), (0.3, 62), (0.6, 74), (1, 40)], 0.6, 0.28,
                      [(170, 110, 1.0), (420, 180, 0.8), (900, 350, 0.6)]))
