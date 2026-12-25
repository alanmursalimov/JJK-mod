"""The 25 effects. Every function gets its own random numbers and the number of the variant, and returns a mono sound."""
import numpy as np

from dsp import *
from voices import formants, glottis


def noise(rng, n):
    return rng.standard_normal(n)


def pad(x, n):
    return x[:n] if len(x) >= n else np.pad(x, (0, n - len(x)))


def layer(*parts):
    """Sum of (start in seconds, sound, level) parts; every part is brought to peak 1 first."""
    n = max(samples(at) + len(x) for at, x, _ in parts)
    out = np.zeros(n)
    for at, x, level in parts:
        i = samples(at)
        out[i:i + len(x)] += x / (np.max(np.abs(x)) + 1e-9) * level
    return out


def thump(sec, start, end, t60, fall=0.12):
    """The body of a blow: a sine that drops in pitch."""
    n = samples(sec)
    f = end + (start - end) * np.exp(-np.arange(n) / SR / (fall * 0.4))
    return fade(sine(f) * decay(n, t60), 0.001, 0.03)


def deep(x, amount=3.0):
    """Adds overtones to deep bass, so that small loudspeakers show something of it too."""
    y = drive(x / (np.max(np.abs(x)) + 1e-9) + 0.12, amount)
    return fade(hp(y, 20, 1), 0.001, 0.03)


def snap(rng, sec, lo, hi, t60):
    n = samples(sec)
    return fade(bp(noise(rng, n), lo, hi) * decay(n, t60), 0.0005, 0.005)


def sweep(rng, sec, freqs, amps, octaves=0.5, n=512):
    """Moving air: noise through a band that travels."""
    f = path(sec, *freqs)
    x = shape(noise(rng, samples(sec)), lambda fr, t: band(fr, f(t), octaves), n)
    return fade(x * curve(len(x), *amps), 0.002, 0.02)


def metal(rng, sec, base, ratios, t60, bend=0.0):
    n = samples(sec)
    f = 1 + bend * np.exp(-np.arange(n) / SR / 0.05)
    out = np.zeros(n)
    for i, r in enumerate(ratios):
        out += sine(base * r * f, start=rng.random()) * decay(n, t60 / (1 + 0.25 * i)) / (1 + 0.35 * i)
    return fade(out, 0.001, 0.02)


def grains(rng, sec, count, make, when):
    """Many little sounds; when(u) turns 0..1 into a time 0..1."""
    out = np.zeros(samples(sec) + samples(0.4))
    for _ in range(count):
        u = when(rng.random())
        g = make(rng, u)
        i = int(u * sec * SR)
        g = g[:len(out) - i]
        out[i:i + len(g)] += g
    return fade(out, 0.0005, 0.05)


def crackle(rng, lo=1500, hi=9000):
    return lambda r, u: snap(r, r.uniform(0.002, 0.012), lo, hi, 0.01) * r.uniform(0.1, 1) ** 2


# --- Blades, air and blows ---------------------------------------------------------------------------------------------

def slash(rng, v):
    k = (1.0, 1.15, 0.88)[v]
    air = sweep(rng, 0.20, [(0, 1100 * k), (0.35, 6500 * k), (1, 2600 * k)], [(0, 0), (0.22, 1), (0.5, 0.35), (1, 0)], 0.55)
    ring = metal(rng, 0.42, 2350 * k, (1, 1.52, 2.17, 2.81, 3.43), 0.38, 0.02)
    body = sweep(rng, 0.16, [(0, 500 * k), (1, 220)], [(0, 0), (0.2, 1), (1, 0)], 0.6)
    x = layer((0, air, 1.0), (0.035, snap(rng, 0.03, 2500, 12000, 0.03), 0.75), (0.035, ring, 0.22), (0.02, body, 0.5))
    return reverb(x, rng, 0.16, 0.35, 7000)


def slash_big(rng, v):
    k = (1.0, 0.9)[v]
    air = sweep(rng, 0.42, [(0, 500 * k), (0.3, 5200 * k), (1, 900)], [(0, 0), (0.25, 1), (0.5, 0.5), (1, 0)], 0.7)
    second = sweep(rng, 0.3, [(0, 7500 * k), (1, 1800)], [(0, 1), (0.3, 0.6), (1, 0)], 0.45)
    ring = metal(rng, 0.9, 1240 * k, (1, 1.49, 2.13, 2.94, 3.71, 4.6), 0.9, 0.03)
    x = layer((0, air, 0.9), (0.10, snap(rng, 0.05, 1200, 12000, 0.05), 1.0), (0.10, second, 0.7), (0.10, ring, 0.25),
              (0.09, deep(thump(0.55, 180, 50, 0.4)), 0.65), (0.10, snap(rng, 0.2, 150, 1100, 0.15), 0.75))
    return drive(reverb(x, rng, 0.25, 0.8, 5000), 1.2)


def whoosh(rng, v):
    k, sec = (1.0, 1.25, 0.8)[v], (0.38, 0.30, 0.46)[v]
    a = sweep(rng, sec, [(0, 260 * k), (0.45, 1500 * k), (1, 380 * k)], [(0, 0), (0.4, 1), (0.55, 0.8), (1, 0)], 0.6)
    b = sweep(rng, sec, [(0, 900 * k), (0.45, 4200 * k), (1, 1200 * k)], [(0, 0), (0.42, 1), (1, 0)], 0.5)
    return reverb(layer((0, a, 1.0), (0, b, 0.35)), rng, 0.12, 0.3, 4000)


def impact(rng, v):
    k = (1.0, 1.12, 0.9)[v]
    x = layer((0, snap(rng, 0.02, 1500 * k, 8000, 0.02), 0.7), (0, deep(thump(0.28, 230 * k, 66 * k, 0.26), 2), 0.7),
              (0.002, snap(rng, 0.10, 300 * k, 1900 * k, 0.10), 1.15), (0.012, snap(rng, 0.05, 700, 2600, 0.05), 0.5))
    return drive(reverb(x, rng, 0.16, 0.35, 3500), 1.6)


def impact_heavy(rng, v):
    k = (1.0, 1.12)[v]
    debris = grains(rng, 0.7, 46, lambda r, u: snap(r, r.uniform(0.01, 0.05), 300, r.uniform(1200, 5000), 0.05) * r.uniform(0.2, 1) * (1 - u) ** 1.5,
                    lambda u: 0.06 + 0.94 * u ** 1.7)
    x = layer((0, snap(rng, 0.03, 1200, 9000, 0.03), 0.8), (0, deep(thump(0.95, 170 * k, 40 * k, 0.85, 0.16)), 0.8),
              (0, snap(rng, 0.34, 130, 900, 0.30), 1.05), (0.004, snap(rng, 0.14, 400, 2600, 0.12), 0.8), (0.05, debris, 0.4))
    return drive(reverb(x, rng, 0.24, 0.9, 2500), 1.9)


def black_flash(rng, v):
    zap = shape(saw(glide(samples(0.055), (0, 5200), (1, 240))) * decay(samples(0.055), 0.09), lambda f, t: low(f, 9000), 256)
    crack = layer((0, snap(rng, 0.05, 900, 14000, 0.035), 1.0), (0, fade(zap, 0.0003, 0.004), 0.7), (0, thump(0.05, 420, 120, 0.05), 0.6))
    sparks = grains(rng, 1.1, 90, crackle(rng, 2000, 11000), lambda u: u ** 1.8)
    hum = drive(saw(glide(samples(0.9), (0, 92), (1, 41))) * decay(samples(0.9), 0.75), 3)
    boom = layer((0, deep(thump(1.5, 160, 36, 1.2, 0.2)), 0.85), (0, snap(rng, 0.03, 700, 9000, 0.03), 0.8),
                 (0, snap(rng, 0.6, 120, 1100, 0.5), 1.0), (0, bp(hum, 90, 1800), 0.5), (0.02, sparks, 0.4))
    boom = drive(reverb(boom, rng, 0.28, 1.1, 3000), 2.0)
    return layer((0, fade(crack, 0.0003, 0.008), 0.95), (0.135, boom, 1.0)) # the breath between them makes it hit


# --- Energy ------------------------------------------------------------------------------------------------------------

def charge(rng, v):
    n = samples(2.0)
    u = np.linspace(0, 1, n)
    f = glide(n, (0, 70), (0.7, 190), (1, 420))
    tone = sum(saw(f * r, start=rng.random()) for r in (1, 1.007, 1.5, 2.01)) / 4
    fc = path(2.0, (0, 260), (0.6, 1100), (1, 5200))
    tone = shape(tone, lambda fr, t: low(fr, fc(t), 1.6))
    shake = 1 - (0.25 + 0.35 * u) * (0.5 + 0.5 * sine(glide(n, (0, 5), (1, 26))))
    air = sweep(rng, 2.0, [(0, 500), (1, 6500)], [(0, 0.02), (0.6, 0.3), (1, 1)], 0.7)
    x = layer((0, tone * shake * u ** 1.4, 0.8), (0, air, 0.5), (0, sine(f / 2) * u ** 0.8, 0.22))
    return fade(drive(x, 1.5), 0.03, 0.045)


def burst(rng, v):
    fc = path(0.8, (0, 9000), (0.12, 2600), (1, 220))
    blast = shape(noise(rng, samples(0.8)), lambda f, t: low(f, fc(t), 0.7), 512) * decay(samples(0.8), 0.75)
    ring = fade(sine(glide(samples(0.5), (0, 900), (1, 180))) * decay(samples(0.5), 0.35), 0.001)
    x = layer((0, snap(rng, 0.02, 1500, 11000, 0.02), 0.8), (0, fade(blast, 0.001), 0.95), (0, deep(thump(0.8, 200, 45, 0.7)), 0.65), (0, ring, 0.3))
    return drive(reverb(x, rng, 0.22, 0.8, 4000), 1.7)


def beam(rng, v):
    sec = 1.5
    n = samples(sec)
    f = glide(n, (0, 260), (0.05, 128), (0.8, 118), (1, 80))
    tone = sum(saw(f * r, start=rng.random()) for r in (1, 1.008, 0.993, 1.5, 2.005)) / 5
    fc = path(sec, (0, 9000), (0.1, 4200), (0.75, 3200), (1, 500))
    tone = shape(drive(tone, 2.5), lambda fr, t: low(fr, fc(t), 1.2))
    # a comb that wanders through the noise gives the tearing sound of plasma
    delay = 0.0012 + 0.0008 * np.sin(2 * np.pi * 1.7 * np.arange(n) / SR)
    air = hp(noise(rng, n), 900)
    air += np.interp(np.arange(n) - delay * SR, np.arange(n), air)
    env = curve(n, (0, 0), (0.012, 1), (0.1, 0.75), (0.72, 0.7), (1, 0))
    flutter = 1 - 0.22 * (0.5 + 0.5 * sine(31.0, n))
    x = layer((0, tone * env * flutter, 1.0), (0, lp(air, 9000) * env, 0.4), (0, sine(f / 2) * env, 0.22),
              (0, snap(rng, 0.04, 1500, 12000, 0.04), 0.8))
    return reverb(fade(x, 0.001, 0.05), rng, 0.2, 0.7, 5000)


def pull(rng, sec):
    """Everything rushes towards one point: a tail played backwards that sinks in pitch."""
    n = samples(sec)
    grow = 10 ** (-2.3 * (1 - np.linspace(0, 1, n)))
    f = glide(n, (0, 880), (0.75, 520), (1, 95))
    tone = (sine(f) + 0.6 * sine(f * 1.504, start=0.3) + 0.4 * sine(f * 2.01) + 0.8 * sine(f / 2)) * (1 + 0.3 * sine(glide(n, (0, 7), (1, 22))))
    air = sweep(rng, sec, [(0, 5200), (0.8, 1500), (1, 260)], [(0, 1), (1, 1)], 0.7)
    return fade(layer((0, tone * grow, 0.8), (0, air * grow, 0.8)), 0.02, 0.012)


def blue(rng, v):
    x = layer((0, pull(rng, 0.62), 1.0), (0.63, deep(thump(0.5, 130, 44, 0.5)), 0.8), (0.625, snap(rng, 0.09, 200, 1600, 0.08), 0.8),
              (0.64, metal(rng, 0.5, 310, (1, 1.5, 2.01), 0.45, -0.3), 0.25))
    return drive(reverb(x, rng, 0.2, 0.7, 3500), 1.4)


def red(rng, v):
    away = sweep(rng, 0.55, [(0, 9500), (0.15, 3800), (1, 420)], [(0, 1), (0.15, 0.7), (1, 0)], 0.8)
    cry = shape(saw(glide(samples(0.45), (0, 1250), (0.25, 520), (1, 140))), lambda f, t: low(f, 3800, 1.3), 512) * decay(samples(0.45), 0.35)
    x = layer((0, snap(rng, 0.025, 1800, 13000, 0.02), 1.0), (0, deep(thump(0.75, 270, 46, 0.65, 0.1)), 0.75), (0.003, away, 0.75),
              (0, fade(cry, 0.0005), 0.45), (0, snap(rng, 0.15, 200, 1500, 0.14), 0.6))
    return drive(reverb(x, rng, 0.2, 0.75, 5000), 1.9)


def purple(rng, v):
    n = samples(0.95)
    tremble = saw(glide(n, (0, 60), (1, 240))) * np.linspace(0, 1, n) ** 2 * (0.6 + 0.4 * sine(glide(n, (0, 9), (1, 30))))
    before = layer((0, pull(rng, 0.95), 0.8), (0, fade(lp(tremble, 3000), 0.02, 0.01), 0.55))
    m = samples(2.6)
    low_ = drive((sine(glide(m, (0, 78), (0.25, 36), (1, 27))) + 0.5 * sine(glide(m, (0, 117), (0.25, 54), (1, 41)))) * decay(m, 1.9) + 0.1, 3.5)
    fc = path(2.2, (0, 7500), (0.15, 1500), (1, 130))
    tear = shape(noise(rng, samples(2.2)), lambda f, t: low(f, fc(t), 0.7), 1024) * decay(samples(2.2), 1.7)
    cluster = metal(rng, 1.6, 196, (1, 1.42, 1.89, 2.51, 3.36), 1.3, 0.8)
    hit = layer((0, fade(hp(low_, 22, 1), 0.001, 0.2), 0.85), (0, snap(rng, 0.03, 1000, 12000, 0.03), 0.8), (0, fade(hp(tear, 70), 0.001, 0.1), 1.15),
                (0, cluster, 0.35), (0, thump(0.4, 240, 60, 0.35), 0.7))
    return layer((0, before, 0.6), (1.03, drive(reverb(hit, rng, 0.28, 1.6, 2500), 1.9), 1.0))


# --- Elements ----------------------------------------------------------------------------------------------------------

def fire(rng, v):
    sec = 1.25
    n = samples(sec)
    fc = path(sec, (0, 700), (0.12, 3000), (1, 350))
    roar = shape(noise(rng, n), lambda f, t: low(f, fc(t), 0.8)) * (1 + 0.45 * drift(rng, n, 24)) * curve(n, (0, 0), (0.06, 1), (0.4, 0.55), (1, 0))
    spit = grains(rng, 1.1, 70, crackle(rng), lambda u: 0.05 + 0.95 * u)
    x = layer((0, roar, 1.0), (0, thump(0.6, 130, 48, 0.55), 0.7), (0, spit, 0.35), (0, snap(rng, 0.04, 900, 6000, 0.04), 0.4))
    return drive(reverb(x, rng, 0.14, 0.6, 4000), 1.5)


def thunder(rng, v):
    n = samples(2.1)
    crack = np.zeros(samples(0.3))
    for at in (0, 0.017, 0.041, 0.052, 0.09, 0.14):
        s = snap(rng, 0.07, 700, 13000, 0.045) * rng.uniform(0.5, 1) * (1 if at else 1.4)
        crack[samples(at):samples(at) + len(s)] += s
    roll = lp(noise(rng, n), 260, 2) + 0.7 * bp(noise(rng, n), 200, 900)
    roll *= np.clip(0.6 + 0.6 * drift(rng, n, 9), 0.1, 2) * decay(n, 1.5)
    hiss = fade(shape(saw(3100 + 900 * drift(rng, samples(0.12), 200)), lambda f, t: band(f, 5500, 0.8), 256), 0.0005, 0.03)
    x = layer((0, crack, 1.0), (0, hiss, 0.3), (0.012, fade(hp(roll, 60), 0.004, 0.2), 0.7), (0.01, deep(thump(1.0, 130, 40, 0.8)), 0.5))
    return drive(reverb(x, rng, 0.2, 1.0, 4000, extra=0.4), 2.0)


def bubble(r, u):
    n = samples(r.uniform(0.02, 0.06))
    f = r.uniform(260, 900)
    return fade(sine(glide(n, (0, f), (1, f * r.uniform(1.6, 2.6)))) * decay(n, 0.08), 0.002, 0.004) * r.uniform(0.3, 1)


def blood(rng, v):
    jet = sweep(rng, 0.30, [(0, 1600), (0.25, 4300), (1, 1300)], [(0, 0), (0.1, 1), (0.4, 0.5), (1, 0)], 0.5)
    fa, fb = path(0.22, (0, 420), (0.4, 1300), (1, 500)), path(0.22, (0, 1500), (0.4, 2600), (1, 900))
    squelch = shape(noise(rng, samples(0.22)), lambda f, t: band(f, fa(t), 0.22) + 0.5 * band(f, fb(t), 0.15), 512) * curve(samples(0.22), (0, 0), (0.1, 1), (1, 0))
    drops = grains(rng, 0.42, 26, bubble, lambda u: 0.15 + 0.85 * u ** 1.4)
    x = layer((0, jet, 0.7), (0.012, squelch, 1.0), (0.01, thump(0.2, 170, 75, 0.2), 0.8), (0.012, snap(rng, 0.03, 500, 5000, 0.02), 0.9), (0, drops, 0.5))
    return drive(reverb(x, rng, 0.12, 0.3, 3500), 1.4)


def shadow(rng, v):
    sec = 1.2
    n = samples(sec)
    f = glide(n, (0, 150), (0.5, 98), (1, 62))
    moan = formants(glottis(rng, f) + 0.7 * glottis(rng, f * 1.06) + 0.5 * glottis(rng, f / 2), "u", 0.85)
    env = curve(n, (0, 0), (0.12, 0.7), (0.4, 1), (1, 0))
    breath = sweep(rng, sec, [(0, 380), (0.4, 1300), (1, 260)], [(0, 0), (0.35, 1), (1, 0)], 0.5)
    x = layer((0, moan * env, 1.0), (0, breath, 0.7), (0, sine(f / 2) * env, 0.25), (0, deep(thump(0.5, 110, 44, 0.45)), 0.5), (0, snap(rng, 0.04, 200, 1400, 0.04), 0.45))
    return drive(reverb(fade(x, 0.002, 0.1), rng, 0.35, 1.0, 1800), 1.5)


def shard(lo, hi):
    def make(r, u):
        f, n = r.uniform(lo, hi), samples(r.uniform(0.05, 0.22))
        return fade((sine(f, n) + 0.5 * sine(f * 1.83, n) * decay(n, 0.05)) * decay(n, r.uniform(0.06, 0.25)), 0.0004, 0.005) * r.uniform(0.15, 1) * (1.1 - u)
    return make


def ice(rng, v):
    cracks = grains(rng, 0.4, 22, lambda r, u: snap(r, 0.018, 900, 9000, 0.015) * r.uniform(0.3, 1), lambda u: u ** 1.6)
    glass = grains(rng, 0.75, 34, shard(2200, 7200), lambda u: u ** 1.4)
    freeze = sweep(rng, 0.7, [(0, 3000), (1, 9000)], [(0, 0.2), (0.15, 1), (1, 0)], 0.5)
    x = layer((0, snap(rng, 0.03, 1100, 12000, 0.025), 0.9), (0, cracks, 0.7), (0.01, glass, 0.55), (0, freeze, 0.3), (0, thump(0.35, 230, 78, 0.22), 0.5))
    return reverb(x, rng, 0.22, 0.8, 9000)


def clap(rng, v):
    hands = np.zeros(samples(0.2))
    for at, level in ((0, 0.6), (0.007, 0.8), (0.015, 1.0)):
        s = snap(rng, 0.12, 650, 3600, 0.075 if level == 1.0 else 0.02) * level
        hands[samples(at):samples(at) + len(s)] += s
    x = layer((0, hands, 1.0), (0.013, snap(rng, 0.03, 2500, 11000, 0.02), 0.45), (0.012, thump(0.16, 280, 120, 0.10), 0.4))
    return drive(reverb(x, rng, 0.38, 0.9, 5000, 0.02), 1.4) # a big empty hall answers


def soul(rng, v):
    sec = 1.1
    n = samples(sec)
    wobble = 2 ** (np.sin(2 * np.pi * np.cumsum(curve(n, (0, 3), (1, 9))) / SR) * curve(n, (0, 0.5), (1, 2.2)) / 12)
    f = glide(n, (0, 196), (0.35, 330), (1, 165)) * wobble
    voice = formants(glottis(rng, f) + 0.6 * glottis(rng, f * 1.498), "o", 1.15)
    env = curve(n, (0, 0), (0.05, 1), (0.5, 0.7), (1, 0))
    glass = sum(sine(f * r, start=rng.random()) for r in (4.02, 6.1, 9.03)) * env ** 2
    stretch = sweep(rng, 0.5, [(0, 300), (0.6, 1900), (1, 700)], [(0, 0), (0.3, 1), (1, 0)], 0.25)
    x = layer((0, voice * env, 1.0), (0, glass, 0.18), (0, stretch, 0.4), (0, thump(0.35, 150, 66, 0.35), 0.75), (0, snap(rng, 0.03, 400, 3000, 0.03), 0.4))
    return reverb(fade(x, 0.001, 0.08), rng, 0.32, 0.9, 4000)


def teleport(rng, v):
    n = samples(0.13)
    zip_ = shape(saw(glide(n, (0, 260), (1, 3400))), lambda f, t: low(f, 6000, 1.0), 256) * np.linspace(0, 1, n) ** 2
    air = sweep(rng, 0.13, [(0, 700), (1, 7000)], [(0, 0), (1, 1)], 0.6, 256)
    out = sweep(rng, 0.22, [(0, 3600), (1, 500)], [(0, 1), (1, 0)], 0.6)
    x = layer((0, fade(zip_, 0.003, 0.004), 0.45), (0, air, 0.6), (0.132, thump(0.25, 380, 80, 0.18, 0.06), 0.8),
              (0.13, snap(rng, 0.02, 1200, 9000, 0.02), 0.7), (0.135, out, 0.45))
    return reverb(x, rng, 0.2, 0.45, 5000)


# --- Domains -----------------------------------------------------------------------------------------------------------

BELL = ((0.5, 1.0, 1.0), (1.0, 0.8, 0.8), (1.19, 0.65, 0.62), (1.5, 0.3, 0.5), (2.0, 0.65, 0.42), (2.52, 0.3, 0.3),
        (3.01, 0.32, 0.22), (4.17, 0.22, 0.14), (5.43, 0.14, 0.09))


def bell(rng, f, sec, t60):
    """Bronze temple bell: hum, prime, minor third, octave; every partial is a slowly beating pair."""
    n = samples(sec)
    out = np.zeros(n)
    for r, level, life in BELL:
        for side in (-1, 1):
            out += 0.5 * level * sine(f * r * (1 + side * 0.0011), n, rng.random()) * decay(n, t60 * life)
    return fade(out, 0.002, 0.15)


def sign(rng, v):
    n = samples(0.5)
    rise = (sine(glide(n, (0, 110), (1, 165))) + 0.4 * sine(glide(n, (0, 220), (1, 331)))) * curve(n, (0, 0), (0.6, 1), (1, 0))
    x = layer((0, snap(rng, 0.015, 1500, 7000, 0.012), 0.55), (0, bell(rng, 1046, 1.0, 1.1), 0.7), (0, bell(rng, 1568, 0.8, 0.7), 0.25),
              (0, rise, 0.18), (0, thump(0.2, 160, 85, 0.15), 0.3))
    return reverb(x, rng, 0.25, 0.8, 7000)


def domain_open(rng, v):
    sec = 3.4
    n = samples(sec)
    env = curve(n, (0, 0), (0.08, 0.25), (0.42, 1), (0.6, 0.85), (1, 0)) ** 1.3
    choir = np.zeros(n)
    for note in (38, 45, 50, 53, 57): # D minor, very low
        for _ in range(3):
            wob = 1 + 0.006 * np.sin(2 * np.pi * (rng.uniform(4.6, 5.8) * np.arange(n) / SR + rng.random())) + 0.002 * drift(rng, n, 4)
            choir += glottis(rng, hz(note) * wob * 2 ** (rng.uniform(-9, 9) / 1200)) * (0.7 if note > 50 else 1)
    choir = formants(choir, "o", 1.0) * 0.7 + formants(choir, "a", 1.0) * np.linspace(0, 1, n)
    air = sweep(rng, sec, [(0, 200), (0.45, 1800), (1, 300)], [(0, 0), (0.42, 1), (1, 0)], 0.8)
    x = layer((0, choir * env, 1.0), (0, bell(rng, 146.8, 3.4, 5.0), 0.8), (0, snap(rng, 0.02, 600, 5000, 0.02), 0.4),
              (0, deep(thump(1.8, 95, 36.7, 1.8, 0.2)), 0.55), (0, air, 0.25))
    return drive(reverb(fade(x, 0.001, 0.3), rng, 0.4, 2.0, 3500, extra=0.9), 1.3)


def domain_break(rng, v):
    glass = grains(rng, 1.5, 150, shard(1500, 8500), lambda u: u ** 2.4)
    big = grains(rng, 0.8, 22, shard(600, 2200), lambda u: u ** 1.8)
    cracks = grains(rng, 0.5, 30, crackle(rng, 700, 12000), lambda u: u ** 2)
    x = layer((0, snap(rng, 0.09, 700, 14000, 0.07), 1.0), (0, cracks, 0.7), (0.01, glass, 0.75), (0.01, big, 0.55), (0, deep(thump(1.2, 170, 41, 0.9, 0.15)), 0.65),
              (0, snap(rng, 0.4, 120, 1000, 0.35), 0.8))
    return drive(reverb(x, rng, 0.28, 1.3, 7000), 1.6)


# --- Voices ------------------------------------------------------------------------------------------------------------

def murmur(rng, base, size, syllables, sec):
    """Speech without words: a throat, a mouth that moves from vowel to vowel, and closed lips in between."""
    n = samples(sec)
    marks = np.linspace(0, 1, len(syllables) * 2 + 1)
    pts, vowels = [(0, 0.0)], []
    for i, s in enumerate(syllables):
        pts += [(marks[2 * i] + 0.35 * marks[1], 0.75 + 0.25 * rng.random()), (marks[2 * i + 1] + 0.3 * marks[1], 0.8), (marks[2 * i + 2] - 0.001, 0.22)]
        vowels.append((marks[2 * i + 1], s))
    pts[-1] = (1, 0.0)
    contour = [(0, base * 1.06)] + [(m, base * rng.uniform(0.94, 1.16)) for m, _ in vowels[:-1]] + [(0.85, base * 0.92), (1, base * 0.8)]
    f = glide(n, *contour) * (1 + 0.008 * drift(rng, n, 25))
    voice = formants(glottis(rng, f), vowels, size)
    voice += 0.05 * bp(noise(rng, n), 900, 3500)
    env = lp(np.pad(curve(n, *pts), (0, 1)), 22, 1)[:n]
    return reverb(fade(lp(voice, 3200) * env, 0.02, 0.05), rng, 0.16, 0.35, 2500)


def voice_low(rng, v):
    return murmur(rng, (92, 86, 98)[v], 0.88, ("oau", "ouoa", "ao")[v], (0.50, 0.55, 0.40)[v])


def voice_high(rng, v):
    return murmur(rng, (205, 222, 192)[v], 1.14, ("ea", "oea", "aou")[v], (0.36, 0.48, 0.50)[v])


# name: (variants, loudest 100 ms in LUFS). One value per class: light, middle, heavy, voice.
LIGHT, MIDDLE, HEAVY, VOICE = -10.5, -8.5, -7.0, -11.5
EFFECTS = {
    slash: (3, LIGHT), whoosh: (3, LIGHT), clap: (1, LIGHT), sign: (1, LIGHT), teleport: (1, LIGHT), ice: (1, LIGHT), blood: (1, LIGHT),
    impact: (3, MIDDLE), slash_big: (2, MIDDLE), charge: (1, MIDDLE), beam: (1, MIDDLE), blue: (1, MIDDLE), fire: (1, MIDDLE),
    shadow: (1, MIDDLE), soul: (1, MIDDLE), burst: (1, MIDDLE), red: (1, MIDDLE), domain_open: (1, MIDDLE), domain_break: (1, MIDDLE),
    impact_heavy: (2, HEAVY), black_flash: (1, HEAVY), purple: (1, HEAVY), thunder: (1, HEAVY),
    voice_low: (3, VOICE), voice_high: (3, VOICE),
}


def loudest(x):
    return blocks(pad(x, max(len(x), samples(0.12))), 0.1, 0.01).max()


def render(fn, v):
    """The finished effect: no DC, soft ends, loudness of its class, peak -1 dBFS."""
    x = hp(fn(rng_for(fn.__name__, v), v), 24)
    quiet = np.nonzero(np.abs(x) > np.max(np.abs(x)) * db(-56))[0][-1]
    x = x[:min(len(x), quiet + samples(0.03))]
    x = fade(x / np.max(np.abs(x)), 0.0008, min(0.12, len(x) / SR / 5))
    top, (_, target) = db(-1.2), EFFECTS[fn]
    lo, hi = -6.0, 5.0 # never flattened by more than about 4 dB
    for _ in range(14): # push it into the limiter until it is as loud as the others
        mid = (lo + hi) / 2
        lo, hi = (mid, hi) if loudest(limit(x * db(mid), top)) < target else (lo, mid)
    x = limit(x * db(lo), top)
    return x - x.mean() * np.hanning(len(x)) * 2
