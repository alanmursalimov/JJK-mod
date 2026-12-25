"""
The six pieces. A piece is a circle: whatever rings on past the end is added to the beginning, so the loop has no seam.
Every part (bus) gets a loudness of its own, measured, so the balance does not depend on how loud an instrument happens to be.
"""
import numpy as np
from scipy import fft

from dsp import *
from instruments import *


def tune(text):
    """'E5:1.5 -:.5 C4+E4:2' -> [(beat, [midi, ...], beats), ...]; '-' rests, '|' is only for the eye."""
    out, at = [], 0.0
    for word in text.replace("|", " ").split():
        names, _, beats = word.partition(":")
        beats = float(beats or 1)
        if names != "-":
            out.append((at, [midi(x) for x in names.split("+")], beats))
        at += beats
    return out


def length(text):
    return sum(float(w.partition(":")[2] or 1) for w in text.replace("|", " ").split())


def chords(text):
    return [[midi(x) for x in c.split("+")] for c in text.split()]


class Piece:
    def __init__(self, name, bpm, bars, per_bar=4, target=-17.0):
        self.name, self.per_bar, self.target = name, per_bar, target
        self.beat = 60.0 / bpm
        self.n = samples(bars * per_bar * self.beat)
        self.rng = rng_for(name)
        self.buses, self.settings, self.kicks, self.count = {}, {}, [], 0

    def bus(self, name, lufs, verb=0.15, duck=0.0, cut=0.0, echo=0.0):
        """verb: share of the room; duck: how far the kick pushes it down; cut: low end removed below (Hz)."""
        self.settings[name] = (lufs, verb, duck, cut, echo)
        self.buses[name] = np.zeros((2, self.n))

    def put(self, bus, beat, sound, gain=1.0, pan=0.0, loose=0.0):
        """loose: seconds a human player may be early or late."""
        if sound.ndim == 1:
            a = (pan + 1) * np.pi / 4
            sound = np.array([np.cos(a) * sound, np.sin(a) * sound])
        at = int((beat * self.beat + (self.rng.uniform(-loose, loose) if loose else 0)) * SR) % self.n
        out = self.buses[bus]
        while sound.shape[1]:
            part = sound[:, :self.n - at]
            out[:, at:at + part.shape[1]] += part * gain
            sound, at = sound[:, part.shape[1]:], 0

    def line(self, bus, start, text, play, gain=1.0, pan=0.0, loose=0.004, up=0, accent=0.12):
        """play(midi, seconds, k) makes the note; k counts up so that repeated notes are not copies."""
        for at, notes, beats in tune(text):
            for m in notes:
                self.count += 1
                on = 1 + accent * (at % self.per_bar == 0) - accent * (at % 1 != 0)
                self.put(bus, start + at, play(m + up, beats * self.beat, self.count % 3), gain * on, pan, loose)

    def steps(self, bus, start, pattern, play, step=0.25, gain=1.0, pan=0.0, swing=0.0, loose=0.003, repeat=1):
        """'X' strong, 'x' normal, 'o' soft, '.' nothing."""
        for r in range(repeat):
            for i, c in enumerate(pattern.replace(" ", "")):
                if c != ".":
                    self.count += 1
                    at = start + (r * len(pattern.replace(" ", "")) + i + swing * (i % 2)) * step
                    self.put(bus, at, play({"X": 1.0, "x": 0.75, "o": 0.4}[c], self.count % 3), gain, pan, loose)

    def beat_kick(self, start, pattern, repeat=1, swing=0.0, gain=1.0, bus="drums"):
        self.steps(bus, start, pattern, lambda v, k: kick(v, k), repeat=repeat, swing=swing, gain=gain, loose=0)
        p = pattern.replace(" ", "")
        self.kicks += [start + (r * len(p) + i + swing * (i % 2)) * 0.25 for r in range(repeat) for i, c in enumerate(p) if c != "."]

    def mix(self, t60=2.0, bright=5000, stems=None):
        def around(x, ir):
            """Convolution on the circle."""
            pad = np.zeros((2, self.n))
            pad[:, :ir.shape[1]] = ir
            return fft.irfft(fft.rfft(x) * fft.rfft(pad), self.n)

        duck = np.zeros(self.n)
        shape_ = np.exp(-np.arange(samples(0.35)) / SR / 0.09)
        for b in self.kicks:
            i = np.arange(samples(b * self.beat), samples(b * self.beat) + len(shape_)) % self.n
            duck[i] = np.maximum(duck[i], shape_)
        dry, wet = np.zeros((2, self.n)), np.zeros((2, self.n))
        for name, x in self.buses.items():
            lufs, verb, depth, cut, echo = self.settings[name]
            if cut:
                x = self.circular(x, lambda y: hp(y, cut))
            if echo: # answers three quarters of a beat later, from the other side
                d = samples(0.75 * self.beat)
                x = x + sum(np.roll(x[::-1] if i % 2 else x, d * i, axis=1) * echo ** i for i in range(1, 5))
            if depth:
                x = x * (1 - depth * duck)
            x = x * db(lufs - loudness(x))
            if stems is not None:
                stems[name] = x
            dry += x
            wet += x * verb
        wet = around(self.circular(wet, lambda y: hp(y, 180, 1)), room(rng_for(self.name, "room"), t60, bright, 0.02))
        return self.master(dry + wet)

    def circular(self, x, f):
        """Runs a filter over the circle: two seconds of run-up from the end, so that nothing starts cold."""
        r = 2 * SR
        return f(np.concatenate((x[:, -r:], x, x[:, :r]), axis=1))[:, r:-r]

    def master(self, x):
        def chain(y):
            y = hp(y, 27)
            y = peak(peak(y, 300, -1.5, 0.7), 9500, 2.0, 0.6)
            low_ = lp(y, 120, 2)
            y = y - 0.5 * (low_ - low_.mean(axis=0)) # deep bass belongs in the middle
            y = y * db(-16 - loudness(y))
            return compress(y, -16, 2.0)
        x = self.circular(x, chain)
        x = x * db(self.target - loudness(x))
        return self.circular(x, lambda y: limit(np.tanh(y * 0.9) / 0.9, db(-1.8)))


# --- 1. Academy: an evening at school. G major, two koto and a bamboo flute, 80 bpm ------------------------------------

def academy(stems=None):
    p = Piece("academy", 80, 32, target=-20)
    p.bus("lead", -18, 0.30, cut=120)
    p.bus("flute", -20, 0.40, cut=200)
    p.bus("arp", -24, 0.32, cut=100, echo=0.22)
    p.bus("pad", -26.5, 0.35, cut=130)
    p.bus("bass", -24, 0.05)
    p.bus("little", -33, 0.5, cut=300)
    pluck = lambda v: lambda m, s, k: koto(m, max(1.6, s + 0.8), v, k)
    blow = lambda m, s, k: flute(m, s * 0.96, 0.6)

    main = "G3+D4+F#4+A4+B4 E3+D4+F#4+G4+B4 C3+E4+G4+B4+D5 D3+A3+D4+E4+A4 B2+D4+G4+A4+B4 C3+E4+G4+B4+D5 A2+C4+E4+G4+B4 D3+A3+C4+G4+A4"
    dusk = "E3+B3+F#4+G4+B4 C3+E4+G4+B4+F#4 A2+C4+E4+G4+B4 B2+A3+E4+F#4+B4 E3+B3+G4+B4+F#4 C3+G3+E4+B4+D5 A2+E4+G4+C5+B4 D3+A3+C4+E4+A4"
    theme = "D5:1 B4:.5 D5:.5 E5:1 D5:1 | B4:1.5 A4:.5 G4:2 | E4:.5 G4:.5 A4:1 B4:1 G4:1 | A4:3 -:1 | D5:1 B4:.5 D5:.5 G5:1 E5:1 | D5:1.5 B4:.5 E5:2 | C5:.5 B4:.5 A4:1 G4:.5 A4:.5 E4:1 | A4:2 D4:2"
    theme2 = "D5:1 B4:.5 D5:.5 E5:1 D5:1 | B4:1.5 A4:.5 G4:2 | E4:.5 G4:.5 A4:1 B4:1 D5:1 | A4:3 B4:.5 D5:.5 | G5:1.5 E5:.5 D5:1 B4:1 | E5:1.5 D5:.5 B4:2 | C5:1 E5:.5 D5:.5 B4:1 A4:1 | G4:1 A4:1 D5:2"
    middle = "B4:1 C5:.5 B4:.5 G4:1 F#4:1 | E4:3 -:1 | E4:.5 G4:.5 C5:1 B4:1 A4:1 | B4:3 F#4:1 | E5:1 F#5:.5 G5:.5 F#5:1 B4:1 | C5:1.5 B4:.5 G4:2 | A4:1 C5:1 E5:1 G5:1 | F#5:1 E5:1 D5:2"
    p.line("lead", 0, theme, pluck(0.75), loose=0.008)
    p.line("flute", 32, theme2, blow, loose=0.012)
    p.line("lead", 34, "-:2 | G4:.5 B4:.5 D5:3 | -:2 E5:.5 D5:.5 B4:1 | -:4 | B4:.5 D5:.5 G5:3 | -:2 G5:.5 E5:.5 D5:1 | -:4", pluck(0.5), 0.6, 0.25, 0.01)
    p.line("lead", 64, middle, pluck(0.7), loose=0.008)
    p.line("flute", 80, "B4:4 | G4:4 | C5:2 E5:2 | F#5:2 A4:2", blow, 0.6, loose=0.012)
    p.line("lead", 96, theme2, pluck(0.75), loose=0.008)
    p.line("flute", 96, "B4:3 -:1 | G4:3 -:1 | E4:2 G4:2 | E4:3 -:1 | D5:2 B4:2 | G4:3 -:1 | E4:2 G4:2 | D4:2 A4:2", blow, 0.6, loose=0.012)
    # the left hand bends some long notes up from below
    for beat, note in ((12, "A4"), (28, "A4"), (76, "B4"), (108, "A4")):
        p.put("lead", beat + 1, koto(midi(note) - 12, 2.8, 0.5, 1, 1), 0.7, -0.2, 0.01)

    for bar, c in enumerate(chords(main) * 2 + chords(dusk) + chords(main)):
        at = bar * 4
        order = (0, 1, 2, 3, 4, 3, 2, 1) if bar % 2 == 0 else (0, 2, 1, 3, 2, 4, 3, 2)
        thin = bar < 4 or bar >= 28
        for i, o in enumerate(order):
            if not (thin and i % 2):
                p.put("arp", at + i * 0.5, koto(c[o], 1.8, 0.35 + 0.2 * (i == 0), (bar + i) % 3), 1.0 if i else 1.2, -0.45 + 0.12 * o, 0.009)
        for m in c[1:4]:
            p.put("pad", at, strings(m, 4 * p.beat, 0.5, 0.9, 1500, 5, 1.2))
        p.put("bass", at, soft_bass(c[0] - 12 if c[0] > 47 else c[0], 2.4 * p.beat, 0.8))
        if bar % 2:
            p.put("bass", at + 3, soft_bass(c[0] - 12 if c[0] > 47 else c[0], 0.9 * p.beat, 0.5))
        if bar >= 8:
            p.steps("little", at, "..o...o...o...x." if bar % 4 == 3 else "..o...o...o...o.", lambda v, k: wood(v, k, 1250), pan=0.4)
    for beat, note in ((0, "D6"), (33.5, "B6"), (62, "A6"), (78, "E6"), (95, "D7"), (126, "G6")): # wind chimes
        for i, up in enumerate((0, 5, 2, 9)):
            p.put("little", beat + i * 0.31, celesta(midi(note) + up, 2.0, 0.4, i % 3), 1.1, 0.5 - 0.3 * i, 0.05)
    for beat in (15.5, 63, 127): # the bamboo pipe in the garden tips over
        p.put("little", beat, wood(0.9, 1, 430), 2.4, -0.6)
    return p.mix(2.4, 5500, stems)


# --- 2. Night: something is in the dark. D with a flat second and a tritone, 60 bpm ------------------------------------

def night(stems=None):
    p = Piece("night", 60, 24, target=-22)
    p.bus("drone", -25, 0.15, cut=45)
    p.bus("pad", -26, 0.45, cut=110)
    p.bus("motif", -22, 0.45, cut=200, echo=0.42)
    p.bus("flute", -23, 0.5, cut=200, echo=0.25)
    p.bus("low", -24, 0.35)
    p.bus("pulse", -25, 0.25)
    p.bus("metal", -31, 0.5, cut=300)
    for i in range(4):
        p.put("drone", i * 24, drone(26, 29.0, 0.7))
        p.put("drone", i * 24 + 12, drone((33, 34, 33, 31)[i], 27.0, 0.4))
    pads = ("D3+A3+E4+F4", "D3+G3+Bb3+Eb4", "D3+G3+Bb3+E4", "D3+F3+Bb3+C#4", "C3+Ab3+Eb4+G4", "D3+A3+C#4+F4")
    for i, c in enumerate(pads):
        for m in chords(c)[0]:
            p.put("pad", i * 16 + 1, strings(m, 13.0, 0.5, 4.0, 1300, 6, 4.0))
            if i in (1, 3, 5):
                p.put("pad", i * 16 + 5, choir(m, 7.0, 0.5, "u", 3.0, 5, 3.0), 0.9)
    bells = lambda m, s, k: celesta(m, max(1.5, s), 0.6, k)
    p.line("motif", 0, "-:2 D5:1 A4:1 | Bb4:2 E4:2 | -:8 | -:2 D5:1 A4:1 | Bb4:2 G4:1 Eb4:1", bells, loose=0.02)
    p.line("motif", 32, "-:2 E5:1 Bb4:1 | C#5:2 G4:2 | -:4 | -:2 F5:1 E5:1 | D5:1 C#5:1 Bb4:2 | A4:3 -:1", bells, loose=0.02)
    p.line("motif", 64, "-:2 Eb5:1 C5:1 | Ab4:2 G4:2 | -:4 | -:2 D5:1 A4:1 | Bb4:2 E4:2 | F4:1 E4:1 C#4:2 | -:4", bells, loose=0.02)
    reed = lambda m, s, k: flute(m, s, 0.6, 1)
    p.line("flute", 16, "-:2 A4:4 Bb4:1 A4:1 | G4:3 E4:3 -:2", reed, 0.8, -0.3, 0.02)
    p.line("flute", 52, "D5:3 C#5:1 | Bb4:2 G4:1 A4:3 -:2", reed, 0.9, 0.3, 0.02)
    p.line("flute", 80, "-:1 A4:3 | F4:2 E4:4 -:2", reed, 0.7, -0.2, 0.02)
    for beat, notes in ((8, "D2"), (24, "Eb2+Bb2"), (31, "D2"), (47, "D2+Ab2"), (56, "Bb1"), (71, "C2+Gb2"), (88, "D2+C#3")):
        for m in chords(notes)[0]:
            p.put("low", beat, piano(m, 5.0, 0.8), 1.0, 0, 0.01)
    for beat in range(0, 96, 6): # a heart, sometimes quicker
        quick = 0.36 if 48 <= beat < 80 else 0.44
        p.put("pulse", beat, taiko(0.55, 0, 0.8), 1.0)
        p.put("pulse", beat + quick, taiko(0.35, 1, 0.8), 1.0)
        if 48 <= beat < 80:
            p.put("pulse", beat + 3, taiko(0.4, 2, 0.8), 1.0)
            p.put("pulse", beat + 3 + quick, taiko(0.25, 1, 0.8), 1.0)
    for beat, sec in ((11, 5.0), (43, 5.0), (59, 5.0), (90, 5.0)):
        p.put("metal", beat, swell(sec, 0.5, int(beat) % 3))
        p.put("metal", beat + 5, temple_bell(62 if beat != 59 else 63), 1.3)
    for beat, note in ((21.5, 91), (37.25, 86), (66.5, 92), (84.75, 85)): # drops in a tunnel
        p.put("motif", beat, celesta(note, 0.8, 0.3), 0.6, 0.7 if note % 2 else -0.7)
    return p.mix(3.6, 3500, stems)


# --- 3. Battle: curses in the street. E minor, 140 bpm, hip-hop drums, torn bass, shamisen hook ------------------------

def battle(stems=None):
    p = Piece("battle", 140, 56, target=-14.5)
    p.bus("drums", -16.5, 0.05)
    p.bus("hats", -28, 0.05)
    p.bus("taiko", -20.5, 0.22)
    p.bus("bass", -20, 0.0, duck=0.55)
    p.bus("hook", -19.5, 0.14, cut=170, echo=0.14)
    p.bus("lead", -18, 0.25, duck=0.15, cut=200)
    p.bus("pad", -25, 0.3, duck=0.4, cut=150)
    p.bus("fx", -24, 0.2, cut=150)
    bass = lambda m, s, k: grit_bass(m, s * 0.88, 0.9, k)

    def sham(m, s, k):
        """Two takes of the same line, one on each side."""
        a, b = (shamisen(m, max(0.22, s * 0.95), 0.85, (k + i) % 3) for i in (0, 1))
        return np.array([a + 0.35 * b, b + 0.35 * a])

    horn = lambda m, s, k: brass(m, s * 0.94, 0.85)
    bow = lambda m, s, k: strings(m, s * 0.95, 0.85, 0.05, 4200, 6, 0.15)
    swing = 0.12

    riff = "E1:.75 E1:.75 G1:.5 -:.25 A1:.5 G1:.25 E1:.5 D1:.5 | E1:.75 E1:.75 B1:.5 -:.25 Bb1:.5 A1:.25 G1:.5 F#1:.5"
    hook = "E4:.5 E4:.25 G4:.25 A4:.5 B4:.5 -:.25 A4:.25 G4:.25 E4:.25 D4:.5 E4:.5 | -:.5 B4:.25 D5:.25 E5:.5 D5:.25 B4:.25 A4:.5 Bb4:.25 A4:.25 G4:.5 E4:.5"
    hook2 = "E4:.5 E4:.25 G4:.25 A4:.5 B4:.5 -:.25 D5:.25 B4:.25 A4:.25 B4:.5 D5:.5 | E5:.5 G5:.25 E5:.25 D5:.5 B4:.5 Bb4:.25 A4:.25 G4:.25 A4:.25 E4:1"

    def groove(bar, bars, taikos=True, half=False):
        for b in range(bars):
            at, last = (bar + b) * 4, b % 4 == 3
            if half:
                p.beat_kick(at, "X.....x...x..x.." if b % 2 else "X..x......x.....", swing=swing)
                p.steps("drums", at, "........X......o", snare, swing=swing)
                p.steps("hats", at, "x.oox.oox.ooxxxx" if last else "x.oox.oox.oox.oo", hat, swing=swing, pan=0.25)
            else:
                p.beat_kick(at, "X..x..x...x..x.." if b % 2 == 0 else "X..x....x.x...x.", swing=swing)
                p.steps("drums", at, "....X..o.o..X.xX" if last else "....X..o.o..X..o", snare, swing=swing)
                p.steps("hats", at, "xoxoxoxoxoxoxoxo", hat, swing=swing, pan=0.25)
                p.put("hats", at + 3.5, hat(0.6, b % 3, True), 0.8, 0.25)
            if taikos:
                p.steps("taiko", at, "X.....x.....x..." if b % 2 == 0 else "X.....x...x.x.xx", taiko, swing=swing, pan=-0.15)

    def fill(bar, big=True):
        """The last two beats of a bar roll into the next part."""
        p.steps("drums", bar * 4 + 2, "xxoxxXXX", snare, loose=0.002)
        for i in range(6 if big else 3):
            p.put("taiko", bar * 4 + 2 + i / 3 * (1 if big else 2), taiko(0.6 + 0.07 * i, i % 3, (1.7, 1.5, 1.3, 1.15, 1.0, 0.85)[i]), 1.0, 0.5 - 0.2 * i)

    def hit(bar):
        p.put("fx", bar * 4, crash(0.8, bar % 3), 1.2)
        p.put("fx", bar * 4, shout(52, 0.9, bar % 3), 0.7)

    # 0-3 the hook alone over big drums
    for b in range(0, 4, 2):
        p.line("hook", b * 4, hook, sham)
    p.steps("taiko", 0, "X.....x.....x...X.....x...x.x.xx" * 2, taiko, pan=-0.1)
    p.beat_kick(0, "X...............", 4)
    p.put("fx", 4, swell(12 * p.beat, 0.7), 1.0)
    fill(3)
    # 4-19 the groove; from 12 horns answer
    groove(4, 16)
    for b in range(4, 20, 2):
        p.line("bass", b * 4, riff, bass, loose=0)
        p.line("hook", b * 4, hook if b % 4 == 0 else hook2, sham)
    for b in (12, 14, 16, 18):
        p.line("lead", b * 4, "-:2.5 E4+B4:.25 -:.25 G4+D5:.5 -:.5 | -:3 A4+E5:.25 -:.25 B4+F#5:.5" if b % 4 == 0 else "-:2.5 E4+B4:.25 -:.25 G4+D5:.5 -:.5 | Bb3+Bb4:.5 A3+A4:.5 G3+G4:.5 E3+E4:1.5 -:1", horn)
        p.put("fx", b * 4 + 7, scratch(0.7, b // 2 % 3), 1.0, 0.3)
    hit(4), hit(12)
    fill(11, False), fill(19)
    # 20-27 half as fast, horns sing
    groove(20, 8, half=True)
    p.line("lead", 80, "E4:2 G4:1 B4:1 | C5:3 B4:1 | A4:2 C5:1 E5:1 | D#5:3 B4:1 | E5:2 D5:1 B4:1 | G4:2 C5:1 E5:1 | F#5:2 D5:1 A4:1 | B4:2 D#5:2", horn)
    roots = "E1 C2 A1 B1 E1 C2 D2 B1"
    upper = "E3+B3+G4 C3+G3+E4 A3+E4+C5 B2+F#3+D#4 E3+B3+G4 C3+G3+E4 D3+A3+F#4 B2+F#3+D#4"
    for i, (r, c) in enumerate(zip(chords(roots), chords(upper))):
        p.line("bass", 80 + i * 4, "C1:1.5 C1:.5 -:.5 C1:.5 C1:1", bass, up=r[0] - 24, loose=0)
        for m in c:
            p.put("pad", 80 + i * 4, choir(m, 3.8 * p.beat, 0.7, "a", 0.15))
        low_ = r[0] + (12 if r[0] < 36 else 0)
        for j, m in enumerate((12, 19, 24, 19, 27 if i in (0, 2, 4) else 28, 24, 19, 12)):
            p.put("hook", 80 + i * 4 + j * 0.5, koto(low_ + m, 0.9, 0.6, j % 3), 0.7, -0.5 + j / 7, 0.004)
    hit(20), fill(27)
    # 28-31 everything stops: drums talk to each other
    p.steps("taiko", 112, "X..x..x.X..x..x.X.x.x.x.X.xxXxXx" * 2, taiko, pan=-0.3)
    p.steps("taiko", 112, "....x.......x.x.....x..x....xxxx" * 2, lambda v, k: taiko(v, k, 1.6), pan=0.4)
    p.line("bass", 112, "E1:4 | -:4 | E1:4 | D1:2 F#1:2", bass, loose=0)
    p.line("hook", 116, "-:.5 B4:.25 D5:.25 E5:.5 D5:.25 B4:.25 A4:.5 Bb4:.25 A4:.25 G4:.5 E4:.5 | -:4 | E5:.25 D5:.25 B4:.25 A4:.25 Bb4:.25 A4:.25 G4:.25 E4:.25 G4:.25 A4:.25 B4:.25 D5:.25 E5:.25 G5:.25 A5:.25 B5:.25", sham)
    for b in (28, 30):
        p.put("fx", b * 4, shout(52, 1.0, b % 3), 1.0)
        p.put("fx", b * 4 + 1.5, shout(55, 0.9, 1), 0.8)
    p.put("fx", 120, swell(8 * p.beat, 0.8, 1), 1.2)
    hit(28), fill(31)
    # 32-39 the groove again, with the hook doubled
    groove(32, 8)
    for b in range(32, 40, 2):
        p.line("bass", b * 4, riff, bass, loose=0)
        p.line("hook", b * 4, hook if b % 4 == 0 else hook2, sham, pan=-0.35)
        p.line("hook", b * 4, hook if b % 4 == 0 else hook2, sham, 0.6, 0.5, up=12)
        p.line("lead", b * 4, "E4+B4:.25 -:2.25 E4+B4:.25 -:.25 G4+D5:.5 -:.5 | -:3 A4+E5:.25 -:.25 B4+F#5:.5", horn, 0.9)
    hit(32), fill(39)
    # 40-55 the big melody, strings high above, horns below the second time
    big = "E5:1 G5:.5 E5:.5 C5:1 G4:1 | F#5:1 A5:.5 F#5:.5 D5:1 A4:1 | G5:1.5 F#5:.5 E5:1 B4:1 | D5:2 B4:1 G4:1 | E5:1 G5:.5 B5:.5 C6:1 G5:1 | A5:1.5 F#5:.5 D5:1 F#5:1 | D#5:1 F#5:1 B5:2 | A5:1 F#5:1 D#5:1 B4:1"
    roots, upper = "C2 D2 E1 G1 C2 D2 B1 B1", "C3+G3+E4 D3+A3+F#4 E3+B3+G4 G3+B3+D4 C3+G3+E4 D3+A3+F#4 B2+F#3+D#4 B2+A3+D#4"
    groove(40, 16)
    for turn in (0, 1):
        at = 160 + turn * 32
        p.line("lead", at, big, bow, 1.0)
        if turn:
            p.line("lead", at, big, horn, 0.7, up=-12)
            for b in (0, 2, 4):
                p.line("hook", at + b * 4, "E4:.25 E4:.25 G4:.25 E4:.25 A4:.25 E4:.25 B4:.25 E4:.25 D5:.25 E4:.25 B4:.25 E4:.25 A4:.25 E4:.25 G4:.25 E4:.25", sham, 0.7)
        for i, (r, c) in enumerate(zip(chords(roots), chords(upper))):
            p.line("bass", at + i * 4, "C1:.75 C1:.75 C1:.5 -:.25 C1:.5 C1:.25 C1:.5 C1:.5", bass, up=r[0] - 24, loose=0)
            for m in c:
                p.put("pad", at + i * 4, choir(m, 3.8 * p.beat, 0.8, "a", 0.12))
        hit(40 + turn * 8), fill(47 + turn * 8, turn == 1)
    return p.mix(1.5, 5000, stems)


# --- 4. Boss: a will of its own. D minor, 150 bpm, choir, horns, guitars -----------------------------------------------

def boss(stems=None):
    p = Piece("boss", 150, 64, target=-14)
    p.bus("drums", -17, 0.06)
    p.bus("hats", -29, 0.05)
    p.bus("taiko", -21, 0.25)
    p.bus("bass", -21, 0.0, duck=0.5)
    p.bus("guitar", -20.5, 0.06, duck=0.2)
    p.bus("run", -22.5, 0.2, duck=0.2, cut=150)
    p.bus("horns", -18.5, 0.25, cut=100)
    p.bus("choir", -20.5, 0.35, duck=0.15, cut=100)
    p.bus("fx", -25, 0.25, cut=120)
    bass = lambda m, s, k: grit_bass(m, s * 0.85, 0.9, k)
    horn = lambda m, s, k: brass(m, s * 0.95, 0.9)
    sing = lambda m, s, k: choir(m, s * 0.96, 0.9, "a", 0.09, 7, 0.25)

    # chord, bass note, run figure for the short bows
    c = {"Dm": ("D3 A3 D4 F4", "D1", "D4 D4 A4 D4 F4 D4 A4 D4"), "Bb": ("Bb2 F3 D4 F4", "Bb1", "D4 D4 Bb4 D4 F4 D4 Bb4 D4"),
         "Gm": ("G2 D3 Bb3 G4", "G1", "D4 D4 Bb4 D4 G4 D4 Bb4 D4"), "A": ("A2 E3 C#4 E4", "A1", "C#4 C#4 A4 C#4 E4 C#4 A4 C#4"),
         "C": ("C3 G3 E4 G4", "C1", "C4 C4 G4 C4 E4 C4 G4 C4"), "F": ("A2 F3 C4 F4", "A1", "C4 C4 A4 C4 F4 C4 A4 C4"),
         "Eb": ("Eb3 Bb3 Eb4 G4", "Eb1", "Eb4 Eb4 Bb4 Eb4 G4 Eb4 Bb4 Eb4")}
    first = "Dm Dm Bb Bb Gm Gm A A".split()
    second = "Dm C Bb F Gm Bb A A".split()
    theme = "D4:3 A3:1 | F4:3 E4:1 | D4:2 Bb3:1 D4:1 | F4:4 | G4:3 F4:1 | D4:2 Bb3:2 | A3:3 C#4:1 | E4:4"
    theme2 = "D4:1.5 E4:.5 F4:1 A4:1 | G4:3 E4:1 | F4:1.5 D4:.5 Bb3:1 F4:1 | C5:2 A4:2 | Bb4:1.5 A4:.5 G4:1 D4:1 | F4:2 Bb4:2 | A4:3 G4:1 | E4:2 C#4:2"

    def run(bar, names, up=0, gain=1.0):
        for i, name in enumerate(names):
            for j, m in enumerate([midi(x) for x in c[name][2].split()] * 2):
                p.put("run", (bar + i) * 4 + j * 0.25, spiccato(m + up, 0.085, 0.6 + 0.3 * (j % 4 == 0), j % 3), gain, 0, 0.003)

    def ground(bar, names, up=0, pattern="x.xxx.xxx.xxx.xx"):
        """Guitars and bass gallop on the root."""
        for i, name in enumerate(names):
            m = midi(c[name][1]) + up
            for j, ch in enumerate(pattern):
                if ch != ".":
                    p.put("bass", (bar + i) * 4 + j * 0.25, grit_bass(m, 0.09 if ch == "x" else 0.3, 0.9, j % 3))
                    p.put("guitar", (bar + i) * 4 + j * 0.25, chug(m + 12 if m < 28 else m, 0.1 if ch == "x" else 0.32, ch == "x", j % 3), 1.0 if j % 4 == 0 else 0.8)

    def sung(bar, names, up=0, gain=0.6):
        for i, name in enumerate(names):
            for x in c[name][0].split():
                p.put("choir", (bar + i) * 4, choir(midi(x) + up, 3.85 * p.beat, 0.8, "a", 0.12), gain)

    def drums(bar, bars, fast=True):
        for b in range(bars):
            at = (bar + b) * 4
            if fast:
                p.beat_kick(at, "X.xxx.xxX.xxx.xx" if b % 2 else "X.xxx.xxX.xxx.x.")
                p.steps("drums", at, "....X.......X..." if b % 4 != 3 else "....X.......XxXX", snare)
                p.steps("hats", at, "x.x.x.x.x.x.x.x.", lambda v, k: hat(v, k, True), pan=0.25)
            else:
                p.beat_kick(at, "X.....x..x......" if b % 2 == 0 else "X..x..x.......xx")
                p.steps("drums", at, "........X......." if b % 4 != 3 else "........X...xxXX", snare)
                p.steps("hats", at, "x...x...x...x...", lambda v, k: hat(v, k, True), pan=0.25)
            p.steps("taiko", at, "X.......x.....x." if b % 2 == 0 else "X.......x..x..xx", taiko, pan=-0.1)

    def roll(bar):
        for i in range(8):
            p.put("taiko", bar * 4 + 2 + i * 0.25, taiko(0.55 + 0.06 * i, i % 3, (1.7, 1.7, 1.45, 1.45, 1.2, 1.2, 0.95, 0.95)[i]), 1.0, 0.6 - 0.17 * i)

    def stab(beat, notes, sec=0.28):
        for m in chords(notes)[0]:
            p.put("horns", beat, brass(m, sec, 1.0, 0.02), 0.75)

    # 0-7 runs and stabs
    run(0, first)
    ground(4, first[4:])
    drums(4, 4)
    p.steps("taiko", 0, "X..............." * 3 + "X.......x...x.xx", taiko)
    p.beat_kick(0, "X...............", 4)
    for b, n in ((0, "D3+A3+D4+F4"), (2, "Bb2+F3+D4+F4"), (4, "G3+D4+G4+Bb4"), (6, "A3+C#4+E4+A4")):
        stab(b * 4, n, 0.5), stab(b * 4 + 3, n), stab(b * 4 + 3.5, n), stab(b * 4 + 6.5, n)
    p.put("fx", 0, crash(0.8, 0)), p.put("fx", 16, crash(0.8, 1))
    roll(3), roll(7)
    # 8-23 the theme: horns, then with choir above
    for bar, names, text in ((8, first, theme), (16, second, theme2)):
        run(bar, names, gain=0.8), ground(bar, names), drums(bar, 8), sung(bar, names, gain=0.45)
        p.line("horns", bar * 4, text, horn)
        p.put("fx", bar * 4, crash(0.8, bar % 3))
    p.line("choir", 64, theme2, sing, 1.1, up=12)
    roll(15), roll(23)
    # 24-31 it goes quiet: only voices, a bell and slow drums
    p.line("choir", 96, "A4:4 | Bb4:2 G4:2 | A4:3 F4:1 | E4:4 | D5:4 | Eb5:2 Bb4:2 | D5:2 G4:2 | C#5:4", lambda m, s, k: choir(m, s * 0.98, 0.9, "o", 0.3), 1.0)
    for i, name in enumerate("Dm Eb Dm A Bb Eb Gm A".split()):
        for x in c[name][0].split()[:3]:
            p.put("choir", 96 + i * 4, choir(midi(x), 3.9 * p.beat, 0.7, "o", 0.35), 0.6)
        p.put("bass", 96 + i * 4, grit_bass(midi(c[name][1]), 3.4 * p.beat, 0.5), 0.7)
        p.steps("taiko", 96 + i * 4, "X.....x........." if i < 6 else "X...x...X.x.X.xx", taiko)
    p.put("fx", 96, temple_bell(50, 7.0), 1.2), p.put("fx", 112, temple_bell(50, 7.0), 1.2)
    p.put("fx", 116, swell(12 * p.beat, 0.9, 2), 1.4)
    roll(31)
    # 32-39 heavy and half as fast
    slab = "XX....x.x...X.x."
    names = "Dm Dm Eb Dm Dm Dm Bb A".split()
    ground(32, names, pattern=slab), drums(32, 8, fast=False), sung(32, names, gain=0.5)
    for i, name in enumerate(names):
        n = "+".join(c[name][0].split()[1:])
        stab(128 + i * 4, n, 0.45), stab(128 + i * 4 + 3, n)
    p.line("horns", 132, "-:2 A4:.5 Ab4:.5 G4:.5 F4:.5 | -:4 | -:2 A4:.5 Ab4:.5 F4:.5 D4:.5 | -:4 | -:2 A4:.5 C5:.5 D5:1 | -:4 | E4:1 G4:1 A4:1 C#5:1", horn)
    p.put("fx", 128, crash(0.9, 2)), p.put("fx", 144, crash(0.8, 1)), p.put("fx", 128, shout(50, 1.0), 1.2)
    roll(35), roll(39)
    # 40-47 the theme a third higher
    run(40, second, 3), ground(40, second, 3), drums(40, 8), sung(40, second, 3, 0.45)
    p.line("horns", 160, theme2, horn, up=3)
    p.line("choir", 160, theme2, sing, 1.0, up=15)
    p.put("fx", 160, crash(0.9, 0))
    # 48-55 home again, everybody
    roll(47)
    run(48, first, 12, 0.8), run(48, first), ground(48, first), drums(48, 8), sung(48, first, gain=0.5)
    p.line("horns", 192, theme, horn), p.line("horns", 192, theme, horn, 0.5, up=-12)
    p.line("choir", 192, theme, sing, 1.1, up=12)
    p.line("choir", 192, "A4:4 | A4:4 | Bb4:4 | A4:4 | Bb4:4 | G4:4 | E4:4 | C#5:4", sing, 0.6)
    p.put("fx", 192, crash(1.0, 1)), p.put("fx", 192, shout(50, 1.0, 1), 1.2)
    roll(55)
    # 56-63 the ground falls away and it gathers for the next round
    turn = "Gm Gm Bb Bb C C A A".split()
    run(56, turn), sung(56, turn, gain=0.7)
    ground(60, turn[4:], pattern="x...x...x...x.x.")
    p.line("horns", 224, "G4:3 D4:1 | Bb3:4 | F4:3 D4:1 | Bb3:4 | G4:2 E4:2 | C5:2 G4:2 | C#5:2 A4:2 | E4:1 A4:1 C#5:1 E5:1", horn, 0.9)
    p.beat_kick(224, "X...............", 4)
    p.steps("taiko", 224, "X.......x......." * 4 + "X...x...x...x..." * 2 + "X.x.x.x.X.x.x.x." + "XxxxXxxxXXXXXXXX", taiko)
    for i in range(32):
        p.put("drums", 248 + i * 0.25, snare(0.25 + 0.022 * i, i % 3), 0.8, 0, 0.002)
    p.put("fx", 224, crash(0.9, 2)), p.put("fx", 240, swell(16 * p.beat, 1.0, 1), 1.6)
    return p.mix(2.0, 5000, stems)


# --- 5. King: the last fight. C minor with a flat second, seven quavers to the bar (2+2+3, now and then 3+2+2) ---------

def king(stems=None):
    p = Piece("king", 252, 60, per_bar=7, target=-14) # one beat is a quaver
    p.bus("drums", -19, 0.1)
    p.bus("taiko", -17, 0.24)
    p.bus("bass", -20, 0.0, duck=0.35)
    p.bus("guitar", -21.5, 0.06)
    p.bus("low", -21, 0.4, cut=45)
    p.bus("run", -21.5, 0.22, cut=90)
    p.bus("horns", -18, 0.28, cut=70)
    p.bus("choir", -19.5, 0.38, cut=90)
    p.bus("fx", -24, 0.35)
    horn = lambda m, s, k: brass(m, s * 0.97, 1.0, 0.06, 5)
    chant = lambda m, s, k: choir(m, s * 0.8, 1.0, "o" if k else "a", 0.05, 8, 0.12)
    sing = lambda m, s, k: choir(m, s * 0.97, 0.9, "a", 0.14, 7, 0.35)
    groups = lambda bar: (0, 3, 5) if bar % 4 == 3 else (0, 2, 4)

    prog = {"Cm": ("C3 G3 C4 Eb4", "C1"), "Db": ("Db3 Ab3 Db4 F4", "Db1"), "Ab": ("Ab2 Eb3 C4 Eb4", "Ab0"), "Fm": ("F2 C3 Ab3 F4", "F1"),
            "Bbm": ("Bb2 F3 Db4 F4", "Bb0"), "G": ("G2 D3 B3 F4", "G1"), "Cm/Eb": ("Eb3 G3 C4 G4", "Eb1")}
    # eight bars that everybody should remember: up a third, then the dark step down
    theme = "C4:4 Eb4:3 | Db4:7 | C4:4 G3:3 | Ab3:7 | C4:4 F4:3 | Eb4:4 Db4:3 | C4:5 D4:2 | B3:7"
    under = "Cm Db Cm/Eb Ab Fm Bbm Cm G".split()
    rise = "Ab4:4 G4:3 | F4:4 Db4:3 | F4:4 Ab4:3 | G4:4 B4:3"
    under2 = "Ab Bbm Db G".split()

    def war(bar, bars, dense=1, gain=1.0):
        """Big drums on the accents; dense 2 fills every quaver, 3 also the gaps between."""
        for b in range(bar, bar + bars):
            g = groups(b)
            for j in range(7):
                if j in g:
                    p.put("taiko", b * 7 + j, taiko(1.0 if j == 0 else 0.85, (b + j) % 3, 0.8 if j == 0 else 1.0), gain, 0, 0.004)
                elif dense >= 2 or (dense == 1 and j == 6):
                    p.put("taiko", b * 7 + j, taiko(0.5, (b + j) % 3, 1.5), gain, 0.45 if j % 2 else -0.45, 0.005)
                if dense >= 3:
                    p.put("taiko", b * 7 + j + 0.5, taiko(0.35, (b + j) % 3, 1.8), gain, -0.55 if j % 2 else 0.55, 0.005)

    def kit(bar, bars):
        for b in range(bar, bar + bars):
            g = groups(b)
            for j in g:
                p.put("drums", b * 7 + j, kick(1.0, j % 3))
                p.kicks.append(b * 7 + j)
                p.put("drums", b * 7 + j + 0.5, kick(0.6, j % 3))
            p.put("drums", b * 7 + g[2], snare(1.0, b % 3))
            if b % 4 == 3:
                for i in range(4):
                    p.put("drums", b * 7 + 5 + i * 0.5, snare(0.6 + 0.12 * i, i % 3))

    def run(bar, names, up=0, gain=1.0, half=False):
        """Low bows: root, root, fifth, root, root, sixth, fifth; half = twice as fast."""
        for i, name in enumerate(names):
            r = midi(prog[name][1]) + 24
            r += 12 if r < 36 else 0
            third = 3 if name in ("Cm", "Fm", "Bbm") else 4
            cell = (0, 0, 7, 0, 0, third + 12, 12)
            for j, iv in enumerate(cell):
                p.put("run", (bar + i) * 7 + j, spiccato(r + iv + up, 0.13, 0.9 if j in groups(bar + i) else 0.6, j % 3), gain, 0, 0.004)
                if half:
                    p.put("run", (bar + i) * 7 + j + 0.5, spiccato(r + up + (12 if j % 2 else 7), 0.08, 0.5, j % 3), gain, 0, 0.004)

    def ground(bar, names, guitars=True):
        for i, name in enumerate(names):
            m = midi(prog[name][1])
            g = groups(bar + i) + (7,)
            for a, b in zip(g, g[1:]):
                p.put("bass", (bar + i) * 7 + a, grit_bass(m + (12 if m < 24 else 0), (b - a) * p.beat * 0.85, 0.9, a % 3))
                if guitars:
                    p.put("guitar", (bar + i) * 7 + a, chug(m + 12, (b - a) * p.beat * 0.6, a > 0, a % 3), 1.0 if a == 0 else 0.8)

    def held(bus, bar, names, play, gain):
        for i, name in enumerate(names):
            for x in prog[name][0].split():
                p.put(bus, (bar + i) * 7, play(midi(x), 7 * p.beat, 1), gain)

    # 0-7 out of the dark: a low chant over the drums
    words = "C3:2 C3:2 Db3:3 | C3:2 C3:2 Bb2:3 | C3:2 C3:2 Eb3:3 | Db3:3 C3:4"
    p.put("low", 0, drone(24, 15.5, 0.9)), p.put("low", 28 * 2, drone(24, 15.0, 0.9), 0.8)
    for b in (0, 4):
        p.line("choir", b * 7, words, chant), p.line("choir", b * 7, words, chant, 0.9, up=-12)
    war(0, 4, 0, 0.8), war(4, 4, 1, 0.9)
    p.put("fx", 0, temple_bell(48, 8.0), 1.2), p.put("fx", 28, temple_bell(48, 8.0), 1.0)
    # 8-15 the bows wake up, the horns hint at the theme
    run(8, "Cm Cm Db Cm Cm Cm Ab G".split())
    ground(12, "Cm Cm Ab G".split(), False)
    war(8, 8, 1)
    p.line("choir", 56, words, chant, 0.8), p.line("choir", 84, "C3:2 C3:2 Db3:3 | C3:2 C3:2 Eb3:3 | Ab2:7 | G2:7", chant, 0.8)
    p.line("horns", 56, "-:14 | -:7 | C3:4 Eb3:3 | Db3:7 | C3:4 Eb3:3 | C3:7 | B2:4 D3:3", horn, 0.8)
    p.put("fx", 98, swell(14 * p.beat, 0.9), 1.3)
    # 16-27 the theme
    names = under + under2
    run(16, names), ground(16, names), war(16, 12, 2), kit(16, 12)
    held("choir", 16, names, lambda m, s, k: choir(m, s * 0.95, 0.8, "a", 0.2), 0.45)
    p.line("horns", 112, theme, horn), p.line("horns", 112, theme, horn, 0.7, up=-12)
    p.line("horns", 168, rise, horn, 0.95), p.line("horns", 168, rise, horn, 0.6, up=-12)
    p.line("choir", 168, rise, sing, 0.9, up=12)
    for b in (16, 20, 24):
        p.put("fx", b * 7, crash(0.9, b % 3), 1.2)
    # 28-35 silence, one voice remembers the theme
    p.put("low", 196, drone(24, 15.0, 1.0))
    p.line("choir", 196, theme, lambda m, s, k: choir(m, s * 0.98, 0.9, "u", 0.35, 6, 0.6), 1.0)
    p.line("low", 196, "C2:14 | Eb2:7 | Ab1:7 | F2:7 | Bb1:7 | C2:7 | G1:7", lambda m, s, k: strings(m, s, 0.9, 0.8, 900, 6, 0.8), 1.0)
    for b in range(28, 36):
        p.put("taiko", b * 7, taiko(0.7, 0, 0.75), 0.9), p.put("taiko", b * 7 + 1, taiko(0.45, 1, 0.75), 0.9)
    p.put("fx", 196, temple_bell(43, 9.0), 1.6), p.put("fx", 224, temple_bell(43, 9.0), 1.6)
    # 36-43 it climbs, a half step with every bar
    for i, r in enumerate((0, 1, 3, 4, 5, 6, 7, 7)):
        b = 36 + i
        g = groups(b) + (7,)
        for j in range(7):
            p.put("run", b * 7 + j, spiccato(36 + r + (0, 0, 7, 0, 0, 12, 7)[j], 0.13, 0.5 + 0.06 * i), 1.0, 0, 0.004)
            if i >= 4:
                p.put("run", b * 7 + j + 0.5, spiccato(48 + r + (0, 7)[j % 2], 0.09, 0.5), 1.0, 0, 0.004)
        for a, e in zip(g, g[1:]):
            p.put("bass", b * 7 + a, grit_bass(24 + r, (e - a) * p.beat * 0.85, 0.9, a % 3), 0.5 + 0.07 * i)
            for iv in (0, 7, 12):
                p.put("horns", b * 7 + a, brass(48 + r + iv, 0.22, 0.8, 0.02), 0.25 + 0.08 * i)
        for iv in (0, 7, 12, 15 if i < 6 else 16):
            p.put("choir", b * 7, choir(48 + r + iv, 6.8 * p.beat, 0.8, "o" if i < 4 else "a", 0.2), 0.25 + 0.06 * i)
        war(b, 1, 1 if i < 3 else 2 if i < 6 else 3, 0.6 + 0.06 * i)
    for i in range(28):
        p.put("drums", 42 * 7 + i * 0.5, snare(0.2 + 0.028 * i, i % 3), 1.0, 0, 0.003)
    p.put("fx", 40 * 7, swell(28 * p.beat, 1.0, 2), 2.0)
    # 44-55 everything
    run(44, names, half=True), run(44, names, 12, 0.6), ground(44, names), war(44, 12, 3), kit(44, 12)
    held("choir", 44, names, lambda m, s, k: choir(m, s * 0.95, 0.9, "a", 0.12), 0.5)
    p.line("horns", 308, theme, horn), p.line("horns", 308, theme, horn, 0.8, up=-12)
    p.line("choir", 308, theme, sing, 1.2, up=12)
    p.line("run", 308, theme, lambda m, s, k: strings(m, s * 0.97, 1.0, 0.08, 4500, 7, 0.3), 1.0, up=24)
    p.line("horns", 364, rise, horn), p.line("horns", 364, rise, horn, 0.8, up=-12), p.line("choir", 364, rise, sing, 1.2, up=12)
    p.line("run", 364, rise, lambda m, s, k: strings(m, s * 0.97, 1.0, 0.08, 4500, 7, 0.3), 1.0, up=12)
    for b in (44, 46, 48, 50, 52, 54):
        p.put("fx", b * 7, crash(1.0, b % 3), 1.2)
        p.put("fx", b * 7, shout(48, 1.0, b % 3), 1.0)
    # 56-59 the last blow and what is left of it
    p.put("fx", 392, crash(1.0, 1, 5.0), 1.6), p.put("fx", 392, temple_bell(36, 9.0), 2.2)
    for v, size in ((1.0, 0.7), (1.0, 0.8)):
        p.put("taiko", 392, taiko(v, 0, size), 1.2)
    p.put("bass", 392, grit_bass(24, 14 * p.beat, 0.9), 0.8)
    p.put("low", 392, drone(24, 9.0, 1.0), 1.0)
    p.line("choir", 392, "Db3+Ab3+Db4:7 | C3+G3+C4:7 | -:14", lambda m, s, k: choir(m, s * 1.1, 0.9, "o", 0.08, 8, 1.4), 0.8)
    p.steps("taiko", 406, "X......x.x....", lambda v, k: taiko(v, k, 0.8), step=1.0, gain=0.8)
    return p.mix(2.6, 4000, stems)


# --- 6. Sorrow: somebody is gone. A minor, piano, later strings, 66 bpm ------------------------------------------------

def sorrow(stems=None):
    p = Piece("sorrow", 66, 28, target=-20)
    p.bus("piano", -18.5, 0.24)
    p.bus("left", -22.5, 0.24)
    p.bus("strings", -24, 0.4, cut=80)
    p.bus("cello", -22, 0.35, cut=60)
    p.bus("stars", -31, 0.5, cut=300, echo=0.3)
    hand = lambda v: lambda m, s, k: piano(m, s + 0.9, v, k)

    a = "E5:1.5 D5:.5 C5:1 B4:1 | B4:2.5 -:.5 G4:.5 A4:.5 | A4:1.5 C5:.5 E5:1 A5:1 | G5:3 -:1 | F5:1.5 E5:.5 D5:1 A4:1 | E5:2 C5:1 A4:1 | D5:1.5 C5:.5 B4:1 A4:1 | A4:2 G#4:2"
    a2 = "E5:1.5 D5:.5 C5:1 B4:1 | B4:1 D5:1 G5:1.5 E5:.5 | A4:1.5 C5:.5 E5:1 A5:1 | G5:2 E5:1 C5:1 | F5:1.5 E5:.5 D5:1 A4:1 | E5:2 A5:1 E5:1 | D5:1 F5:1 E5:1 B4:1 | C5:3 A4:1"
    b = "A5:1.5 G5:.5 E5:1 C5:1 | B4:1 D5:1 G5:2 | G5:1.5 E5:.5 B4:1 D5:1 | C5:3 -:.5 E5:.5 | F5:1.5 A5:.5 C6:1 A5:1 | G5:2 E5:1 D5:1 | E5:1 F5:1 A5:1 E5:1 | D5:2 B4:1 G#4:1"
    end = "E5:1.5 D5:.5 C5:1 B4:1 | A4:4 | F5:1 E5:3 | B4:2 -:2"
    p.line("piano", 0, a, hand(0.55), loose=0.014)
    p.line("piano", 32, a2, hand(0.6), loose=0.014)
    p.line("piano", 64, b, hand(0.75), loose=0.012)
    p.line("piano", 64, "E5:4 | -:2 B4:2 | -:4 | -:4 | A4:2 F5:2 | B4:4 | A4:4 | -:4", hand(0.45), 0.8, loose=0.014)
    p.line("piano", 96, end, hand(0.45), loose=0.02)

    # the broken chords of the left hand, two chords in bars 15 and 24
    left = ["A2 E3 B3 C4", "G2 E3 G3 B3", "F2 C3 E3 A3", "E2 C3 G3 C4", "D2 A2 F3 A3", "C2 A2 E3 A3", "B1 A2 D3 F3", "E2 B2 E3 A3|E2 B2 D3 G#3",
            "A2 E3 B3 C4", "G2 E3 G3 B3", "F2 C3 E3 A3", "E2 C3 G3 C4", "D2 A2 F3 A3", "C2 A2 E3 A3", "B1 A2 D3 F3|E2 B2 D3 G#3", "A1 E2 C3 E3",
            "F2 C3 E3 A3", "G2 D3 G3 B3", "E2 B2 G3 D4", "A2 E3 G3 C4", "D2 A2 F3 C4", "E2 B2 G3 B3", "F2 C3 A3 C4", "E2 B2 E3 A3|E2 B2 D3 G#3",
            "A2 E3 B3 C4", "F2 C3 E3 A3", "D2 A2 F3 A3", "E2 B2 E3 A3"]
    for bar, text in enumerate(left):
        halves = text.split("|")
        for h, half in enumerate(halves):
            c = [midi(x) for x in half.split()]
            order = (0, 1, 2, 3, 2, 3, 1, 2) if len(halves) == 1 else (0, 1, 2, 3)
            if bar >= 25: # it runs out of strength
                order = (0, 1, 2, 3)
            for i, o in enumerate(order):
                step = 0.5 if bar < 25 else 0.75
                p.put("left", bar * 4 + h * 2 + i * step, piano(c[o], 2.6, 0.5 if i else 0.62, (bar + i) % 3), 1.0 if i else 1.25, 0, 0.012)
        if bar >= 8:
            for x in halves[0].split()[1:]:
                m = midi(x) + (12 if midi(x) < 50 else 0)
                gain = 0.6 if bar < 16 else 1.0 if bar < 24 else 0.7
                p.put("strings", bar * 4, strings(m, 4 * p.beat / len(halves), 0.6, 0.7, 2000 if bar < 16 else 2600, 6, 0.9), gain)
            if len(halves) == 2:
                for x in halves[1].split()[1:]:
                    m = midi(x) + (12 if midi(x) < 50 else 0)
                    p.put("strings", bar * 4 + 2, strings(m, 2 * p.beat, 0.6, 0.4, 2300, 6, 0.9), 0.8)
    bow = lambda m, s, k: strings(m, s * 0.98, 0.9, 0.22, 1900, 3, 0.4)
    p.line("cello", 48, "A3:3 F3:1 | E3:4 | F3:2 G#3:2 | A3:4", bow, 0.8, -0.2)
    p.line("cello", 64, "C4:3 A3:1 | B3:3 G3:1 | B3:2 G3:2 | A3:4 | F3:2 A3:2 | G3:3 B3:1 | C4:3 A3:1 | B3:2 G#3:2", bow, 1.0, -0.2)
    p.line("cello", 96, "A3:4 | F3:4 | D3:4 | E3:3 -:1", bow, 0.7, -0.2)
    p.line("stars", 97, "E6:1 B5:1 C6:1 | -:1 A5:1 E6:1 C6:1 | -:1 F6:1 E6:1 A5:1 | -:1 E6:1 B5:2", lambda m, s, k: celesta(m, 1.6, 0.4, k), loose=0.03)
    return p.mix(2.8, 4500, stems)


PIECES = {"academy": academy, "night": night, "battle": battle, "boss": boss, "king": king, "sorrow": sorrow}
