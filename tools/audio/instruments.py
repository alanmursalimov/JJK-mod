"""Instruments. Each returns one note, mono (n,) or stereo (2, n); m = MIDI number, sec = held length, v = strength 0..1."""
from functools import lru_cache

import numpy as np
from scipy import signal

from dsp import *
from effects import bell, noise
from voices import formants, glottis


def spread(parts, width=1.0):
    """Places several players from left to right."""
    k = len(parts)
    out = np.zeros((2, max(len(p) for p in parts)))
    for i, p in enumerate(parts):
        a = (0.5 + (i / max(1, k - 1) - 0.5) * width) * np.pi / 2
        out[0, :len(p)] += np.cos(a) * p
        out[1, :len(p)] += np.sin(a) * p
    return out / np.sqrt(k)


def adsr(n_held, attack, release, sustain=1.0, fall=0.3):
    a, r = samples(attack), samples(release)
    n = max(n_held, a + 1)
    t = np.arange(n) / SR
    env = sustain + (1 - sustain) * np.exp(-np.maximum(0, t - attack) / fall)
    env[:a] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(a) / a)
    return np.concatenate((env, env[-1] * (0.5 + 0.5 * np.cos(np.pi * np.arange(1, r + 1) / r))))


# --- Plucked strings (Karplus-Strong: a burst of noise runs round a loop that is one period long) ----------------------

def string(rng, m, sec, t60, bright, pick=0.13, damp=0.25):
    f, n = hz(m), samples(sec)
    period = SR / f
    whole = int(period - 2.5)
    frac = period - whole - 2 # 0.5..1.5
    lag = [1.0] * 4
    d = frac
    for i in range(4): # Lagrange interpolation for the fraction of a sample, else high notes are out of tune
        for j in range(4):
            if j != i:
                lag[i] *= (d - j) / (i - j)
    loop = np.convolve([damp / 2, 1 - damp, damp / 2], lag) * 10 ** (-3 / (f * t60))
    a = np.zeros(whole + 1 + len(loop))
    a[0] = 1
    a[whole + 1:] = -loop
    p = int(round(period))
    burst = np.zeros(n)
    burst[:p] = noise(rng, p)
    burst[:p] -= burst[:p].mean()
    burst = lp(burst, bright, 1)
    q = max(1, int(p * pick))
    burst[q:] -= burst[:-q] * 0.9
    x = signal.lfilter([1.0], a, burst)
    return x / (np.max(np.abs(x)) + 1e-9)


@lru_cache(None)
def koto(m, sec=2.2, v=0.7, k=0, bend=0):
    rng = rng_for("koto", m, k)
    n = samples(sec + 0.4)
    x = string(rng, m, sec + 0.4, 3.0 if m < 60 else 2.2, 1800 + 4200 * v, 0.09)
    if bend: # the left hand presses the string behind the bridge
        x = warp(x, -bend * 100 * np.clip(1 - (np.arange(n) / SR - 0.05) / 0.09, 0, 1))
    x = x + 0.5 * resonator(x, 310, 90) + 0.35 * resonator(x, 720, 160)
    x += 0.12 * v * np.pad(snap_(rng, 0.03, 1800, 6000, 0.02), (0, n - samples(0.03)))
    return fade(x, 0.0005, 0.35) * (0.4 + 0.6 * v)


def snap_(rng, sec, lo, hi, t60):
    n = samples(sec)
    return bp(noise(rng, n), lo, hi) * decay(n, t60)


@lru_cache(None)
def shamisen(m, sec=0.5, v=0.8, k=0, bend=0):
    """Hard plectrum on a string over a drum skin, with its buzz."""
    rng = rng_for("shamisen", m, k)
    n = samples(sec + 0.25)
    x = string(rng, m, sec + 0.25, 0.75, 7500, 0.07, 0.18)
    if bend:
        x = warp(x, -bend * 100 * np.clip(1 - np.arange(n) / SR / 0.08, 0, 1))
    x = drive(x, 2.2) + 0.4 * resonator(x, 520, 120) + 0.4 * resonator(x, 1150, 260)
    x[:samples(0.05)] += 0.9 * snap_(rng, 0.05, 500, 3800, 0.035)
    return fade(x, 0.0005, 0.12) * v


@lru_cache(None)
def chug(m, sec=0.2, mute=True, k=0):
    """Distorted guitars, one left and one right, playing root and fifth."""
    sides = []
    for side in range(2):
        rng = rng_for("chug", m, k, side)
        t60 = 0.35 if mute else 3.5
        x = sum(string(rng, m + iv, sec + 0.08, t60, 2200 if mute else 5000, 0.1, 0.3 if mute else 0.15) * g for iv, g in ((0, 1), (7, 0.8), (12, 0.5)))
        x = drive(hp(x, 110), 14 if mute else 9)
        x = lp(peak(peak(hp(x, 85), 2300, 4, 1.0), 420, -4, 0.8), 4600, 4) # the loudspeaker cabinet
        sides.append(fade(x, 0.001, 0.06))
    return np.array(sides)


# --- Piano, bells, basses ----------------------------------------------------------------------------------------------

@lru_cache(None)
def piano(m, sec=2.0, v=0.6, k=0):
    rng = rng_for("piano", m, k)
    f, tail = hz(m), 0.35
    n = samples(sec + tail)
    stiff = 0.00035 * (f / 261.6) ** 1.2
    long = 9.0 * (261.6 / f) ** 0.55
    out = np.zeros((2, n))
    for h in range(1, 28):
        fh = f * h * np.sqrt(1 + stiff * h * h)
        if fh > 9500:
            break
        level = abs(np.sin(np.pi * h * 0.118)) / h ** (1.55 - 0.7 * v) * np.exp(-fh / (2200 + 4200 * v))
        life = long / (1 + 0.32 * (h - 1))
        env = 0.72 * decay(n, life * 0.35) + 0.28 * decay(n, life * 1.6) # quick then slow, like two strings and a board
        for side, (det, g) in enumerate(((-0.35, 1.0), (0.35, 1.0))):
            out[side] += level * g * env * np.sin(2 * np.pi * fh * 2 ** (det / 1200) * np.arange(n) / SR + rng.uniform(0, 6.28) * (0.15 if side else 0))
    felt = lp(noise(rng, samples(0.06)), 420) * decay(samples(0.06), 0.05)
    out[:, :len(felt)] += 0.25 * felt * v
    a = samples(0.004)
    out[:, :a] *= np.linspace(0, 1, a)
    lean = np.clip((m - 60) / 60, -0.35, 0.35)
    out *= np.array([[1 - lean], [1 + lean]])
    return fade(out, 0.0005, tail) * (0.35 + 0.65 * v)


@lru_cache(None)
def celesta(m, sec=1.6, v=0.6, k=0):
    rng = rng_for("celesta", m, k)
    n, f = samples(sec + 0.6), hz(m)
    x = sum(g * sine(f * r, n, rng.random()) * decay(n, t) for r, g, t in ((1, 1, 2.6), (2.003, 0.25, 1.6), (4.02, 0.3, 0.5), (6.6, 0.1, 0.2)))
    return fade(x, 0.002, 0.5) * v


@lru_cache(None)
def temple_bell(m, sec=6.0, k=0):
    return bell(rng_for("bell", m, k), hz(m), sec, 7.0)


@lru_cache(None)
def soft_bass(m, sec=1.0, v=0.7):
    n = samples(sec + 0.15)
    f = hz(m)
    x = sine(f, n) + 0.35 * sine(2 * f, n) * decay(n, 0.8) + 0.12 * sine(3 * f, n) * decay(n, 0.4)
    return x * adsr(samples(sec), 0.008, 0.15, 0.45, 0.5)[:n] * v


@lru_cache(None)
def grit_bass(m, sec=0.4, v=0.9, k=0):
    """Distorted bass: clean sub below, torn sawtooth above."""
    rng = rng_for("grit", m, k)
    n = samples(sec + 0.05)
    f = hz(m) * (1 + 0.02 * np.exp(-np.arange(n) / SR / 0.02))
    raw = saw(f, start=0.0) + 0.7 * saw(f * 1.006, start=rng.random())
    raw = shape(raw, lambda fr, t: low(fr, 350 + 2600 * np.exp(-t / 0.13), 1.6), 512)
    top = lp(hp(drive(raw, 3.5), 130), 3400, 2)
    return (0.95 * sine(f) + 0.62 * top) * adsr(samples(sec), 0.003, 0.05, 0.75, 0.25)[:n] * v


# --- Groups of players -------------------------------------------------------------------------------------------------

def players(rng, m, n, count, detune, vibrato, late=0.3):
    """The slightly different pitches of several people who play the same note."""
    t = np.arange(n) / SR
    for i in range(count): # evenly spread around the true pitch, so the group as a whole is in tune
        depth = vibrato * np.clip(t / late, 0, 1)
        cents = detune * (2 * i / (count - 1) - 1) + depth * np.sin(2 * np.pi * (rng.uniform(4.8, 6.0) * t + rng.random())) + 2.5 * drift(rng, n, 3)
        yield hz(m) * 2 ** (cents / 1200)


@lru_cache(None)
def strings(m, sec, v=0.6, attack=0.18, bright=2600, count=6, release=0.35):
    rng = rng_for("strings", m, sec)
    n = samples(max(sec, attack + 0.01) + release) + 2
    x = spread([saw(f, start=rng.random()) for f in players(rng, m, n, count, 9, 11)])
    x = peak(lp(hp(x, 90, 1), bright * (0.6 + 0.7 * v), 2), 1100, 2, 0.9)
    env = adsr(samples(sec), attack, release)
    return x[:, :len(env)] * env[:x.shape[1]] * v


@lru_cache(None)
def spiccato(m, sec=0.12, v=0.7, k=0):
    """Short bow strokes for a driving figure."""
    rng = rng_for("spic", m, k)
    n = samples(sec + 0.12)
    x = spread([saw(f, start=rng.random()) for f in players(rng, m, n, 5, 8, 0)], 0.8)
    x = lp(hp(x, 120, 1), 3800, 2) + 0.12 * bp(noise(rng, n), 1500, 6000) * decay(n, 0.06)
    env = adsr(samples(sec), 0.008, 0.11, 0.25, 0.07)
    return x[:, :len(env)] * env[:n] * v


@lru_cache(None)
def choir(m, sec, v=0.7, vowel="o", attack=0.25, count=7, release=0.5):
    rng = rng_for("choir", m, sec, vowel)
    n = samples(max(sec, attack + 0.01) + release) + 2
    size = 0.92 if m < 55 else 1.0 if m < 64 else 1.18
    x = spread([formants(glottis(rng, f), vowel, size * rng.uniform(0.96, 1.04)) for f in players(rng, m, n, count, 13, 16)])
    x += 0.004 * bp(rng.standard_normal((2, n)), 1500, 6000)
    env = adsr(samples(sec), attack, release)
    return x[:, :len(env)] * env[:n] * v


@lru_cache(None)
def brass(m, sec, v=0.8, attack=0.05, count=4, release=0.12):
    """The louder, the brighter: overtones open with the breath and close first."""
    rng = rng_for("brass", m, sec)
    n = samples(max(sec, attack + 0.01) + release) + 2
    env = adsr(samples(sec), attack, release, 0.72, 0.25)[:n]
    env = np.pad(env, (0, n - len(env)))
    voices = []
    for f in players(rng, m, n, count, 7, 7, 0.5):
        f = f * (1 - 0.025 * np.exp(-np.arange(n) / SR / 0.03)) # the lips slide into the note
        z = np.exp(2j * np.pi * phase(f, start=rng.random()))
        zk, x = np.ones(n, complex), np.zeros(n)
        opened = 500 + 3600 * v * env ** 1.6
        for h in range(1, int(min(26, 8000 / hz(m))) + 1):
            zk = zk * z
            x += zk.imag / h ** 0.75 / (1 + (h * f / opened) ** 3)
        voices.append(x)
    x = spread(voices, 0.8) * env
    return peak(x, 1300, 3, 1.0) * v


@lru_cache(None)
def flute(m, sec, v=0.6, slide=0):
    """Bamboo flute: breath first, then the note, trembling late."""
    rng = rng_for("flute", m, sec)
    n = samples(sec + 0.18)
    t = np.arange(n) / SR
    cents = -slide * 100 * np.exp(-t / 0.05) - 35 * np.exp(-t / 0.03) + 22 * np.clip((t - 0.35) / 0.5, 0, 1) * np.sin(2 * np.pi * 5.1 * t) + 4 * drift(rng, n, 4)
    f = hz(m) * 2 ** (cents / 1200)
    x = sine(f) + 0.32 * sine(2 * f) + 0.13 * sine(3 * f) + 0.05 * sine(4 * f)
    air = resonator(noise(rng, n), hz(m), hz(m) * 0.25) * 1.2 + 0.05 * bp(noise(rng, n), 1500, 6000, 1)
    x = x * (1 + 0.1 * np.sin(2 * np.pi * 5.1 * t + 1)) + air * (0.35 + 1.0 * np.exp(-t / 0.05))
    return x * adsr(samples(sec), 0.055, 0.18, 0.85, 0.5)[:n] * v


@lru_cache(None)
def drone(m, sec, v=0.6):
    """Low bowed metal that slowly opens and closes."""
    rng = rng_for("drone", m, sec)
    n = samples(sec)
    parts = []
    for i in range(6):
        x = saw(hz(m) * 2 ** ((rng.uniform(-6, 6) + 3 * drift(rng, n, 0.5)) / 1200), start=rng.random())
        a, b = rng.uniform(0.05, 0.12), rng.random()
        parts.append(shape(x, lambda f, t: low(f, 260 * 2 ** (1.2 * np.sin(2 * np.pi * (a * t + b))), 1.8), 2048))
    return fade(spread(parts), sec * 0.12, sec * 0.12) * v


# --- Drums -------------------------------------------------------------------------------------------------------------

@lru_cache(None)
def kick(v=1.0, k=0, long=0.32):
    rng = rng_for("kick", k)
    n = samples(long + 0.05)
    t = np.arange(n) / SR
    x = sine(47 + 95 * np.exp(-t / 0.022) + 260 * np.exp(-t / 0.004)) * decay(n, long)
    x[:samples(0.02)] += 0.35 * snap_(rng, 0.02, 1500, 6500, 0.012)
    return fade(np.tanh(1.7 * x), 0.0005, 0.03) * v


@lru_cache(None)
def snare(v=1.0, k=0):
    rng = rng_for("snare", k)
    n = samples(0.26)
    t = np.arange(n) / SR
    shell = sine(188 + 70 * np.exp(-t / 0.012)) * decay(n, 0.16) + 0.6 * sine(331.0, n) * decay(n, 0.1)
    wires = bp(noise(rng, n), 1300, 9500) * decay(n, 0.10 + 0.13 * v)
    x = 0.75 * shell + 0.65 * wires
    x[:samples(0.01)] += 0.7 * snap_(rng, 0.01, 1800, 9000, 0.008)
    return fade(np.tanh(1.5 * x), 0.0005, 0.03) * v


@lru_cache(None)
def hat(v=0.6, k=0, open_=False):
    rng = rng_for("hat", k, open_)
    sec = 0.32 if open_ else 0.06
    n = samples(sec)
    x = sum(np.sign(sine(f, n, rng.random())) for f in (3170, 4210, 5330, 6470, 7390)) / 5 + 0.9 * noise(rng, n)
    return fade(hp(x, 7200, 4) * decay(n, sec), 0.0005, 0.01) * v


@lru_cache(None)
def crash(v=0.7, k=0, sec=2.6):
    rng = rng_for("crash", k)
    n = samples(sec)
    out = []
    for _ in range(2):
        x = noise(rng, n) + 1.2 * sum(sine(f, n, rng.random()) for f in rng.uniform(2800, 9000, 24)) / 5
        out.append(hp(x, 2600, 2) * (0.6 * decay(n, 0.5) + 0.4 * decay(n, sec)))
    return fade(np.array(out), 0.001, 0.3) * v


@lru_cache(None)
def swell(sec, v=0.6, k=0):
    """A bowed cymbal, or a rise before a new part: grows and is cut off."""
    rng = rng_for("swell", k)
    n = samples(sec)
    fc = path(sec, (0, 900), (1, 7500))
    out = [shape(noise(rng, n), lambda f, t: band(f, fc(t), 0.9)) * np.linspace(0, 1, n) ** 2.2 for _ in range(2)]
    return fade(np.array(out), 0.05, 0.03) * v


@lru_cache(None)
def taiko(v=1.0, k=0, size=1.0):
    """Big barrel drum: a skin with its own overtones, the wood, the slap of the stick."""
    rng = rng_for("taiko", k, size)
    n = samples(1.3 / size ** 0.5)
    t = np.arange(n) / SR
    f = 62 * size * (1 + 0.55 * np.exp(-t / 0.03))
    x = sum(g * sine(f * r, start=rng.random() * 0.1) * decay(n, l / size ** 0.5) for r, g, l in ((1, 1, 1.3), (1.59, 0.5, 0.6), (2.14, 0.35, 0.4), (2.65, 0.2, 0.3), (3.5, 0.12, 0.2)))
    x += 0.5 * lp(noise(rng, n), 900) * decay(n, 0.09)
    x[:samples(0.03)] += 0.35 * snap_(rng, 0.03, 900, 5000, 0.02)
    return fade(np.tanh(1.6 * x), 0.0005, 0.1) * v


@lru_cache(None)
def wood(v=0.6, k=0, f=850):
    rng = rng_for("wood", k)
    n = samples(0.16)
    x = sine(f, n) * decay(n, 0.09) + 0.5 * sine(f * 2.43, n) * decay(n, 0.05)
    x[:samples(0.008)] += 0.5 * snap_(rng, 0.008, 1200, 6000, 0.006)
    return fade(x, 0.0005, 0.02) * v


@lru_cache(None)
def shout(m=52, v=0.8, k=0):
    """A group calls one short 'ha'."""
    rng = rng_for("shout", m, k)
    n = samples(0.13) + samples(0.1)
    fall = 2 ** (-np.arange(n) / SR * 1.6)
    x = spread([formants(glottis(rng, f * fall) + 0.12 * noise(rng, n), "a", rng.uniform(0.95, 1.12)) for f in players(rng, m, n, 6, 45, 0)])
    return x * adsr(samples(0.13), 0.012, 0.1)[:n] * v


@lru_cache(None)
def scratch(v=0.7, k=0):
    """A record pushed back and forth."""
    rng = rng_for("scratch", k)
    n = samples(0.34)
    speed = np.abs(np.sin(2 * np.pi * np.array([1.5, 2.0, 2.5])[k % 3] * np.arange(n) / n)) + 0.03
    x = formants(saw(520 * speed) + 0.5 * noise(rng, n) * speed, "a", 1.3)
    return fade(bp(x, 350, 6000) * speed ** 0.5, 0.003, 0.02) * v
