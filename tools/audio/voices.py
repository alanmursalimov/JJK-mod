"""Throats and mouths: a buzzing source through the resonances of a vowel."""
import numpy as np

from dsp import *

# (centre Hz, level dB, width Hz) of the resonances of a grown man's mouth
VOWELS = {
    "a": ((620, 0, 80), (1080, -5, 90), (2450, -14, 130), (2800, -15, 150)),
    "o": ((420, 0, 60), (780, -8, 90), (2400, -20, 130), (2750, -22, 150)),
    "u": ((330, 0, 55), (620, -15, 90), (2300, -30, 130), (2700, -32, 150)),
    "e": ((430, 0, 70), (1650, -11, 110), (2350, -14, 130), (2900, -18, 150)),
}


def glottis(rng, f):
    """Vocal cords: a sawtooth without its harshest highs."""
    return lp(saw(f, start=rng.random()), 1800, 1)


def formants(x, vowel, size=1.0):
    """vowel: one letter, or a list of (0..1, letter) the mouth moves through. A smaller head (size > 1) sounds younger."""
    if isinstance(vowel, str):
        out = sum(db(g) * resonator(x, f * size, w * size) for f, g, w in VOWELS[vowel])
        return out + 0.03 * x
    at = np.array([u for u, _ in vowel]) * len(x) / SR
    rows = np.array([VOWELS[v] for _, v in vowel], dtype=float) # vowel, resonance, (f, g, w)

    def gain(f, t):
        total = np.full((f.shape[0], t.shape[1]), 0.02)
        for r in range(rows.shape[1]):
            c, g, w = (np.interp(t, at, rows[:, r, k]) for k in range(3))
            total = total + db(g) / np.sqrt(1 + ((f - c * size) / (w * size * 0.7)) ** 2)
        return total
    return shape(x, gain)
