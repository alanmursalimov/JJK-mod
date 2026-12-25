"""Building blocks: oscillators, filters, rooms, loudness. Signals are float arrays, mono (n,) or stereo (2, n)."""
import zlib

import numpy as np
from scipy import signal
from scipy.ndimage import minimum_filter1d

SR = 44100
NOTES = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def rng_for(*key):
    """The same key always gives the same noise, so every run makes the same files."""
    return np.random.default_rng(zlib.crc32(repr(key).encode()))


def midi(name):
    """'Eb4' -> 63."""
    semis = NOTES[name[0]] + name.count("#") - name[1:].count("b")
    return semis + 12 * (int(name.lstrip("ABCDEFG#b")) + 1)


def hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def db(x):
    return 10 ** (x / 20)


def samples(sec):
    return int(round(sec * SR))


def times(sec):
    return np.arange(samples(sec)) / SR


def curve(n, *points):
    """Straight lines between (position 0..1, value) points."""
    p, v = zip(*points)
    return np.interp(np.linspace(0, 1, n), p, v)


def glide(n, *points):
    """Like curve, but even in pitch: for frequencies."""
    return np.exp(curve(n, *[(p, np.log(v)) for p, v in points]))


def decay(n, t60):
    return 10 ** (-3 * np.arange(n) / SR / t60)


def fade(x, start=0.002, end=0.02):
    x = np.array(x, dtype=float)
    a, b = (min(max(1, samples(s)), x.shape[-1] // 2) for s in (start, end))
    x[..., :a] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(a) / a)
    x[..., -b:] *= 0.5 + 0.5 * np.cos(np.pi * (np.arange(b) + 1) / b)
    return x


# --- Oscillators -------------------------------------------------------------------------------------------------------

def phase(freq, n=None, start=0.0):
    f = np.full(n, float(freq)) if np.isscalar(freq) else freq
    return start + np.concatenate(([0.0], np.cumsum(f[:-1]))) / SR


def sine(freq, n=None, start=0.0):
    return np.sin(2 * np.pi * phase(freq, n, start))


def saw(freq, n=None, start=0.0):
    """Sawtooth with rounded corners (polyBLEP), free of audible aliasing at musical pitches."""
    f = np.full(n, float(freq)) if np.isscalar(freq) else freq
    p, d = phase(f, start=start) % 1.0, f / SR
    out = 2 * p - 1
    lo, hi = p < d, p > 1 - d
    t = p[lo] / d[lo]
    out[lo] -= 2 * t - t * t - 1
    t = (p[hi] - 1) / d[hi]
    out[hi] -= t * t + 2 * t + 1
    return out


def drift(rng, n, rate):
    """Slow random wandering of about +-1."""
    k = max(4, int(n / SR * rate) + 4)
    return np.interp(np.linspace(0, k - 1, n), np.arange(k), rng.standard_normal(k))


def warp(x, cents):
    """Bends the pitch of a finished sound."""
    pos = np.cumsum(2 ** (cents / 1200))
    return np.interp(pos - pos[0], np.arange(len(x)), x, right=0.0)


# --- Filters -----------------------------------------------------------------------------------------------------------

def _butter(x, kind, f, order):
    return signal.sosfilt(signal.butter(order, f, kind, fs=SR, output="sos"), x)


def lp(x, f, order=2):
    return _butter(x, "lowpass", min(f, SR * 0.49), order)


def hp(x, f, order=2):
    return _butter(x, "highpass", f, order)


def bp(x, lo, hi, order=2):
    return _butter(x, "bandpass", [lo, min(hi, SR * 0.49)], order)


def peak(x, f, gain_db, q=1.0):
    a, w = 10 ** (gain_db / 40), 2 * np.pi * f / SR
    al = np.sin(w) / (2 * q)
    b = [1 + al * a, -2 * np.cos(w), 1 - al * a]
    c = [1 + al / a, -2 * np.cos(w), 1 - al / a]
    return signal.lfilter(np.array(b) / c[0], np.array(c) / c[0], x)


def resonator(x, f, bw):
    """One formant or body resonance; gain 1 at its centre."""
    b, a = signal.iirpeak(f, f / bw, fs=SR)
    return signal.lfilter(b, a, x)


def shape(x, gain, n=1024):
    """Filter that moves: gain(f, t) gives the response (f column in Hz, t row in seconds)."""
    f, t, z = signal.stft(x, SR, nperseg=n, noverlap=n * 3 // 4)
    _, y = signal.istft(z * gain(np.maximum(f, 1.0)[:, None], t[None, :]), SR, nperseg=n, noverlap=n * 3 // 4)
    return y[:len(x)] if len(y) >= len(x) else np.pad(y, (0, len(x) - len(y)))


def low(f, fc, q=0.8):
    r = f / fc
    return 1 / np.sqrt((1 - r * r) ** 2 + (r / q) ** 2)


def band(f, fc, octaves):
    return np.exp(-0.5 * (np.log2(f / fc) / octaves) ** 2)


def path(sec, *points):
    """A frequency that glides over sec, as a function of time in seconds."""
    p, v = zip(*points)
    return lambda t: np.exp(np.interp(t / sec, p, np.log(v)))


def drive(x, amount):
    """Tube-like distortion, computed at four times the rate so that it does not alias."""
    up = signal.resample_poly(x, 4, 1, axis=-1)
    return signal.resample_poly(np.tanh(up * amount), 1, 4, axis=-1)[..., :x.shape[-1]]


# --- Rooms -------------------------------------------------------------------------------------------------------------

def room(rng, t60, bright=5000.0, predelay=0.012, channels=2):
    """Impulse response: a few early echoes, then noise whose highs die first."""
    n = samples(t60 * 1.15 + predelay)
    out = np.zeros((channels, n))
    p = samples(predelay)
    m = n - p
    attack = 1 - np.exp(-np.arange(m) / SR / 0.012)
    for c in range(channels):
        for lo, hi, k in ((60, 250, 1.0), (250, 1000, 1.0), (1000, 3500, 0.8), (3500, 12000, 0.45)):
            level = min(1.0, bright / lo) if lo >= 1000 else 1.0
            out[c, p:] += bp(rng.standard_normal(m), lo, hi) * decay(m, t60 * k) * attack * level
        for _ in range(7):
            out[c, p + int(rng.uniform(0.003, 0.06) * SR)] += rng.choice([-1, 1]) * rng.uniform(1.0, 3.0)
    return out / np.sqrt(np.sum(out ** 2) / channels)


def reverb(x, rng, wet, t60, bright=5000.0, predelay=0.008, extra=None):
    """Mono sound in a room; it gets longer by the tail."""
    ir = room(rng, t60, bright, predelay, 1)[0]
    n = len(x) + samples(t60 * 0.9 if extra is None else extra)
    y = signal.fftconvolve(hp(x, 170), ir)[:n] # deep bass in the room only makes mud
    return np.pad(x, (0, n - len(x))) + wet * np.pad(y, (0, n - len(y)))


# --- Loudness ----------------------------------------------------------------------------------------------------------

def _weight(x):
    """K weighting of ITU-R BS.1770: how loud the ear finds each frequency."""
    for f, gain, q, shelf in ((1681.974, 3.99984, 0.7071752, True), (38.13547, 0.0, 0.5003270, False)):
        k = np.tan(np.pi * f / SR)
        a0 = 1 + k / q + k * k
        if shelf:
            vh = 10 ** (gain / 20)
            vb = vh ** 0.4996667
            b = [(vh + vb * k / q + k * k) / a0, 2 * (k * k - vh) / a0, (vh - vb * k / q + k * k) / a0]
        else:
            b = [1.0, -2.0, 1.0]
        x = signal.lfilter(b, [1, 2 * (k * k - 1) / a0, (1 - k / q + k * k) / a0], x)
    return x


def blocks(x, win, hop):
    """Loudness (LUFS) of every window."""
    p = np.atleast_2d(_weight(x) ** 2).sum(axis=0)
    c = np.concatenate(([0.0], np.cumsum(p)))
    w, h = samples(win), samples(hop)
    if len(p) <= w:
        return np.array([-0.691 + 10 * np.log10(c[-1] / w + 1e-12)])
    i = np.arange(0, len(p) - w + 1, h)
    return -0.691 + 10 * np.log10((c[i + w] - c[i]) / w + 1e-12)


def loudness(x):
    """Integrated loudness; silence does not count (gated), so a part that rests now and then is measured fairly."""
    b = blocks(x, 0.4, 0.1)
    b = b[b > -70]
    if not len(b):
        return -120.0
    gate = 10 * np.log10(np.mean(10 ** (b / 10))) - 10
    return 10 * np.log10(np.mean(10 ** (b[b > gate] / 10)))


def limit(x, ceiling, win=0.004):
    """Look-ahead limiter: never passes the ceiling, never clips."""
    w = samples(win) | 1
    top = np.max(np.abs(np.atleast_2d(x)), axis=0)
    g = np.minimum(1.0, ceiling / np.maximum(top, 1e-9))
    g = minimum_filter1d(g, 2 * w + 1, mode="nearest")
    h = np.hanning(2 * w + 1)
    return x * signal.fftconvolve(np.pad(g, w, mode="edge"), h / h.sum(), mode="valid")


def compress(x, threshold, ratio, attack=0.02, release=0.2):
    """Gentle bus compressor, threshold in dB of RMS, no make-up gain."""
    hop = 64
    p = np.atleast_2d(x ** 2).mean(axis=0)
    m = len(p) // hop + 1
    level = 10 * np.log10(np.pad(p, (0, m * hop - len(p))).reshape(m, hop).mean(axis=1) + 1e-12)
    want = np.minimum(0, (threshold - level) * (1 - 1 / ratio))
    a, r = np.exp(-hop / SR / attack), np.exp(-hop / SR / release)
    g, out = 0.0, np.empty(m)
    for i, w in enumerate(want):
        k = a if w < g else r
        g = out[i] = k * g + (1 - k) * w
    return x * db(np.interp(np.arange(len(p)), np.arange(m) * hop, out))
