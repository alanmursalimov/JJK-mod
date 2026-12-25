#!/usr/bin/env python3
"""Paints the skins of everybody in the tales: textures/entity/role/KEY.png and KEY_glow.png.

places.txt (written by handoff/roles/run.sh from DuelistMesh) says where each box lies. Two pixels are one unit.
On this Mac: arch -x86_64 python3 tools/skins/paint.py [KEY...]
Everything here is drawn by rules and small pixel pictures of our own; nothing is copied from anywhere.
"""
import os
import sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../src/main/resources/assets/jjkfruits/textures/entity/role')
SCALE = 2
FACES = ('right', 'front', 'left', 'back', 'top', 'bottom')


# --- Numbers and colours ------------------------------------------------------------------------------------------------

def rnd(*k):
    h = 2166136261
    for v in k:
        for ch in str(v):
            h = ((h ^ ord(ch)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 2246822519) & 0xFFFFFFFF
    h ^= h >> 13
    return (h & 0xFFFF) / 65535.0


def soft(x, seed):
    """Smooth noise on a line."""
    i = int(x // 1)
    f = x - i
    f = f * f * (3 - 2 * f)
    return rnd(i, seed) * (1 - f) + rnd(i + 1, seed) * f


def soft2(x, y, seed):
    i = int(y // 1)
    f = y - i
    f = f * f * (3 - 2 * f)
    return soft(x, (seed, i)) * (1 - f) + soft(x, (seed, i + 1)) * f


def clamp(v):
    return 0 if v < 0 else 255 if v > 255 else int(v)


def tone(c, t):
    """t steps darker (cooler) or lighter (warmer)."""
    r, g, b = c[:3]
    if t < 0:
        k = 0.82 ** -t
        return clamp(r * k), clamp(g * k * 0.985), clamp(b * k + 3.0 * min(-t, 3))
    k = t * 0.10
    return clamp(r + (255 - r) * k + 4 * t), clamp(g + (255 - g) * k + 2 * t), clamp(b + (255 - b) * k * 0.8)


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


class P:
    """One pixel of a box: face, x, y in the face (w x h), a = way around the box, all in pixels."""
    __slots__ = ('face', 'x', 'y', 'w', 'h', 'a', 'name')

    def edge(self):
        return self.x == 0 or self.x == self.w - 1


def light(p):
    return {'top': 0.8, 'bottom': -2.0, 'back': -0.3}.get(p.face, 0.0)


# --- Stuffs -------------------------------------------------------------------------------------------------------------

def step(t):
    """Few tones, like drawn by hand."""
    return round(t * 2) / 2


def cloth(c, fold=1.0, hem=None, seed=0):
    def f(p):
        if hem and p.y >= p.h - hem[1] and p.face in FACES[:4]:
            return tone(hem[0], step(light(p) + (soft(p.a / 2.3, seed) - 0.5)))
        t = light(p) + fold * (soft(p.a / 2.6 + 0.12 * p.y, (seed, p.name)) - 0.5) * 2.4 - 0.7 * (p.y > p.h - 2) - 0.4 * p.edge()
        if p.face in ('top', 'bottom'):
            t = light(p) + (soft(p.x / 2.5, seed) - 0.5)
        return tone(c, step(t))
    return f


def hair(c, seed=0, gloss=0.3):
    def f(p):
        t = light(p) + (rnd(p.a // 1, seed) - 0.55) * 2.6 + (soft2(p.a / 3, p.y / 4, seed) - 0.5) * 1.5
        d = abs(p.y / max(p.h - 1, 1) - gloss - 0.06 * rnd(p.a, 'g', seed))
        if p.face in FACES[:4] and d < 0.09:
            t += 1.6
        return tone(c, step(t - 0.8 * (p.y > p.h - 3)))
    return f


def skin(c):
    def f(p):
        t = light(p) * 0.7 - 0.5 * p.edge() - 0.6 * (p.y >= p.h - 1) + (rnd(p.a, p.y, 's') - 0.5) * 0.35
        return tone(c, t)
    return f


def speckle(c, c2, amount, seed=0, size=1.0, base=0.8):
    """Rough stuff: stone, mud, burlap."""
    def f(p):
        n = soft2(p.a / (2.2 * size), p.y / (2.0 * size), (seed, p.name))
        t = light(p) + (n - 0.5) * 2 * base + (rnd(p.a, p.y, seed) - 0.5) * 0.9 - 0.4 * (p.y >= p.h - 1)
        return tone(c2 if rnd(p.a, p.y, 'k', seed) < amount else c, step(t))
    return f


def metal(c, seed=0):
    def f(p):
        t = light(p) + 1.3 - 3.0 * abs((p.x + 0.5) / p.w - 0.32) - 0.8 * (p.y == p.h - 1) + 0.7 * (p.y == 0) + (rnd(p.a, p.y, seed) - 0.5) * 0.7
        return tone(c, step(t))
    return f


def wood(c, seed=0):
    def f(p):
        along, across = (p.x, p.y) if p.w > p.h else (p.y, p.x)
        t = light(p) + (soft2(across * 1.3, along / 7.0, (seed, p.face)) - 0.5) * 2.6 + (rnd(across, along // 3, seed) - 0.5)
        return tone(c, step(t))
    return f


def straw(c, seed=0, frayed=0):
    def f(p):
        if frayed and p.face in FACES[:4] and p.y > p.h - 1 - frayed * rnd(p.a, 'f', seed):
            return None
        return tone(c, step(light(p) + (rnd(p.a, (p.y + int(4 * rnd(p.a, seed))) // 5, seed) - 0.5) * 4.0))
    return f


def fur(c, seed=0, frayed=2):
    def f(p):
        if frayed and p.face in FACES[:4] and p.y > p.h - 1 - frayed * rnd(p.a, 'f', seed):
            return None
        t = light(p) + (rnd(p.a, (p.y + int(3 * rnd(p.a, seed))) // 3, seed) - 0.5) * 2.4 + 0.8 * (p.y < 2)
        return tone(c, step(t))
    return f


def flat(c):
    return lambda p: tone(c, light(p) * 0.6)


def torn(stuff, depth, seed=0, wide=2.0):
    """The lower edge hangs in rags."""
    def f(p):
        if p.face in FACES[:4] and p.y > p.h - 1 - depth * soft(p.a / wide, ('t', seed, p.name)) ** 1.4 * 1.5:
            return None
        return None if p.face == 'bottom' else stuff(p)
    return f


def page(seed=0, c=(232, 220, 190), ink=(164, 150, 136)):
    """Printed paper."""
    def f(p):
        t = light(p) + (soft2(p.a / 5, p.y / 5, seed) - 0.5) * 1.2 - 0.6 * p.edge()
        if p.face in FACES[:4] and p.y % 3 == 1 and 0 < p.x < p.w - 1 and rnd(p.a // 2, p.y, seed) > 0.30 and p.x < p.w * (0.65 + 0.4 * rnd(p.y, seed, p.name)):
            return tone(ink, 0.8 * rnd(p.a, p.y))
        return tone(c, step(t))
    return f


def mirror(c, seed=0, size=7.0):
    """Shards: each one reflects something else, with a gradient of its own; dark gaps, a bright rim on one side."""
    def f(p):
        near = []
        gx, gy = p.a / size, p.y / (size * 1.35)
        for i in range(int(gx) - 1, int(gx) + 2):
            for j in range(int(gy) - 1, int(gy) + 2):
                k = (i, j, seed, p.name)
                dx, dy = gx - i - rnd(k, 'x'), gy - j - rnd(k, 'y')
                near.append((dx * dx + dy * dy, dx, dy, k))
        near.sort(key=lambda n: n[0])
        d, dx, dy, k = near[0]
        gap = near[1][0] ** 0.5 - d ** 0.5
        if gap < 0.10:
            return tone(c, -3.4)
        if gap < 0.22 and dx + dy < 0:
            return tone(c, 3.4)
        t = (rnd(k, 't') - 0.5) * 4.4 + (dx * (rnd(k, 'u') - 0.5) + dy) * 3.0 + light(p)
        tint = ((255, 196, 214), (176, 204, 255), (214, 206, 246))[int(rnd(k, 'c') * 3) % 3]
        return tone(mix(c, tint, 0.35 * (rnd(k, 'm') > 0.45)), step(t))
    return f


# --- One skin -----------------------------------------------------------------------------------------------------------

class Skin:
    def __init__(self, key, places):
        self.key = key
        self.places = places
        self.img = Image.new('RGBA', (256, 256))
        self.glow = Image.new('RGBA', (256, 256))
        self.lit = False
        self.done = set()

    def rect(self, name, face):
        u, v, w, h, d = self.places[name]
        x, y, a, b = {'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h),
                      'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d)}[face]
        return x * SCALE, y * SCALE, a * SCALE, b * SCALE

    def pixels(self, name, faces):
        u, v, w, h, d = self.places[name]
        for face in faces:
            x0, y0, a, b = self.rect(name, face)
            start = {'right': 0, 'front': d * 2, 'left': (d + w) * 2, 'back': (2 * d + w) * 2}.get(face, 0)
            for y in range(b):
                for x in range(a):
                    p = P()
                    p.face, p.x, p.y, p.w, p.h, p.a, p.name = face, x, y, a, b, start + x, name
                    yield x0 + x, y0 + y, p

    def fill(self, names, stuff, faces=FACES):
        for name in names.split():
            self.done.add(name)
            for x, y, p in self.pixels(name, faces):
                c = stuff(p)
                self.img.putpixel((x, y), (0, 0, 0, 0) if c is None else tuple(c[:3]) + (255,))

    def over(self, names, rule, faces=FACES[:4]):
        """rule(p, colour below) gives a new colour or None to leave it."""
        for name in names.split():
            for x, y, p in self.pixels(name, faces):
                old = self.img.getpixel((x, y))
                c = rule(p, old[:3]) if old[3] else None
                if c is not None:
                    self.img.putpixel((x, y), tuple(c[:3]) + (255,))

    def dot(self, name, face, x, y, c, glow=False, w=1, h=1):
        x0, y0, a, b = self.rect(name, face)
        for j in range(y, y + h):
            for i in range(x, x + w):
                if 0 <= i < a and 0 <= j < b:
                    self.img.putpixel((x0 + i, y0 + j), tuple(c[:3]) + (255,))
                    if glow:
                        self.shine(x0 + i, y0 + j, c)

    def shine(self, x, y, c, a=255):
        self.lit = True
        self.glow.putpixel((x, y), tuple(c[:3]) + (a,))

    def art(self, name, face, x, y, rows, colours, glow=''):
        """A small picture; '.' leaves what is there, '_' cuts a hole. Letters in glow shine."""
        x0, y0, a, b = self.rect(name, face)
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in '. ' or not (0 <= x + i < a and 0 <= y + j < b):
                    continue
                at = (x0 + x + i, y0 + y + j)
                if ch == '_':
                    self.img.putpixel(at, (0, 0, 0, 0))
                    continue
                self.img.putpixel(at, tuple(colours[ch][:3]) + (255,))
                if ch in glow:
                    self.shine(at[0], at[1], colours[ch])

    def glowing(self, names, rule, faces=FACES):
        """rule(p, colour) gives the light of a pixel, 0 to 1."""
        for name in names.split():
            for x, y, p in self.pixels(name, faces):
                old = self.img.getpixel((x, y))
                k = rule(p, old[:3]) if old[3] else 0
                if k > 0.02:
                    self.shine(x, y, old, clamp(k * 255))

    def hairline(self, name, depth, front=None, seed=0, sides=None):
        """Cuts the face free out of a hair box; front: rows of hair over the forehead."""
        for x, y, p in self.pixels(name, FACES[:4]):
            if p.face == 'front':
                keep = front if front is not None else depth
                edge = min(p.x, p.w - 1 - p.x)
                gone = p.y >= keep + (3 if edge < 1 else 0) + rnd(p.x // 2, seed) * 2.2
            elif p.face == 'back':
                gone = p.y >= depth + 5 + rnd(p.x, seed) * 2.5
            else:
                near = p.x if p.face == 'left' else p.w - 1 - p.x  # 0 at the face
                gone = p.y >= (sides if sides is not None else depth) + min(near, 6) * 0.75 + rnd(p.x, seed) * 1.6
            if gone:
                self.img.putpixel((x, y), (0, 0, 0, 0))

    def face(self, c, eye, brow, mood='calm', lash=None, lips=None, drop=0):
        """On the front of the head, 16 x 16."""
        dark = lash or tone(brow, -1.5)
        white = (240, 238, 232)
        shade = tone(c, -1)
        blush = mix(c, (226, 96, 84), 0.22)
        e = {'w': white, 'g': tone((214, 214, 218), 0), 'i': eye, 'd': tone(eye, -3), 'k': dark, 's': shade, 'b': brow, 'r': blush, 'l': lips or mix(c, (150, 50, 50), 0.45),
             'm': tone(c, -3.2), 'h': tone(c, 1.0), 't': (250, 248, 240), 'o': tone(c, -1.8)}
        rows = {
            'calm': ["..bbb......bbb..", "................", "..kkkk....kkkk..", "..wdiw....wdiw..", "..swis....swis..", "................", ".......ss.......", "......h..s......", "................", "......llll......"],
            'bright': ["..bbb......bbb..", "................", "..kkkk....kkkk..", ".kwddwk..kwddwk.", "..wiiw....wiiw..", "..siis....siis..", ".rr.....s....rr.", "................", ".....mttttm.....", "......mllm......"],
            'grin': ["..bbbb....bbbb..", "................", "..kkkk....kkkk..", ".kwddw....wddwk.", "..wiiw....wiiw..", "..rr...s...rr...", "................", "....mttttttm....", ".....mttttm.....", "......llll......"],
            'kind': [".bbbbb....bbbbb.", "................", "...kkk....kkk...", "..k...k..k...k..", ".rr..........rr.", ".r.....ss.....r.", "......h..s......", "....m......m....", ".....mmmmmm....."],
            'child': ["................", "...bb......bb...", "..kkk......kkk..", "..wddk....kddw..", "..wdik....kidw..", "..wiik....kiiw..", ".rrs........srr.", "................", ".......ll......."],
            'old': [".bbbb......bbbb.", "bb..bb....bb..bb", "..kkkk....kkkk..", "..sdis....sids..", "..oooo....oooo..", ".o............o.", ".......sss......", "......hs.s......"],
            'cool': ["................", "..bbbb....bbbb..", "..kkkkk..kkkkk..", "...diw....wid...", "...sss....sss...", "................", ".......ss.......", "......h.s.......", "................", ".....mlll......."],
            'hard': ["..bb........bb..", "...bbb....bbb...", "..kkkkk..kkkkk..", "..wdiw....wdiw..", "...ooo....ooo...", "................", ".......ss.......", "......h..s......", "................", "......mlll......", "................", "......ssss......"],
        }[mood]
        self.art('head', 'front', 0, (5 if len(rows) < 12 else 4) + drop, rows, e)

    def ears(self, c, y=7):
        for side in ('right', 'left'):
            x = 6
            self.art('head', side, x, y, [".oo.", "ohho", "ohso", ".oo."], {'o': tone(c, -1.2), 'h': tone(c, 0.4), 's': tone(c, -2)})

    def human(self, c):
        self.fill('head right_arm left_arm right_fore left_fore torso leg shin', skin(c))
        self.ears(c)

    def hands(self, c, rows=4):
        for i in ('right', 'left'):
            name = i + '_fore'
            s = skin(c)
            self.over(name, lambda p, old: (tone(c, -1.6) if p.y == p.h - 2 and p.x % 2 else s(p)) if p.y >= p.h - rows else None)
            self.fill(name, s, ('bottom',))

    def save(self):
        missing = [n for n in self.places if n not in self.done]
        if missing:
            print(self.key, 'not painted:', ' '.join(missing))
        self.img.save(os.path.join(OUT, self.key + '.png'), optimize=True)
        if self.lit:
            self.glow.save(os.path.join(OUT, self.key + '_glow.png'), optimize=True)


def stripe(c, at, size=1, axis='y'):
    """Rule for over(): a band at these rows (from the top; negative from the bottom)."""
    def f(p, old):
        v, n = (p.y, p.h) if axis == 'y' else (p.x, p.w)
        a = at if at >= 0 else n + at
        return tone(c, light(p) + (rnd(p.a, 'st') - 0.5) * 0.6) if a <= v < a + size else None
    return f


def buckle(s, c, name='belt'):
    x0, y0, w, h = s.rect(name, 'front')
    s.art(name, 'front', w // 2 - 2, 0, ['cccc', 'c..c', 'c..c', 'cccc'], {'c': c})


STEEL = (150, 156, 168)
BRASS = (206, 158, 66)
IRON = (92, 92, 104)


# --- Friends ------------------------------------------------------------------------------------------------------------

def haru(s):
    c = (236, 188, 150)
    s.human(c)
    s.face(c, (112, 74, 38), (92, 56, 32), 'bright')
    s.fill('hair', hair((116, 74, 42), 1))
    s.hairline('hair', 8, 6, 3)
    s.fill('cap', cloth((36, 128, 122), 0.7))
    s.over('cap', stripe((240, 236, 220), 6, 2, 'x'), ('front', 'back'))
    s.over('cap', lambda p, o: (240, 236, 220) if p.w // 2 - 1 <= p.x <= p.w // 2 else None, ('top',))
    s.fill('cap', lambda p: None, ('bottom',))
    s.fill('brim', cloth((28, 104, 100), 0.5))
    s.fill('torso jacket hem', cloth((62, 74, 100)))
    s.over('jacket', lambda p, o: (196, 204, 214) if p.w // 2 - 1 <= p.x <= p.w // 2 - 1 and p.y > 7 else None, ('front',))
    s.over('jacket', lambda p, o: (124, 78, 44) if abs((p.x if p.face == 'front' else p.w - 1 - p.x) - 2 - p.y * 0.55) < 1.3 else None, ('front', 'back'))
    s.fill('right_arm left_arm right_fore left_fore', cloth((62, 74, 100)))
    s.over('right_fore left_fore', stripe((226, 232, 236), 3, 1))
    s.hands(c)
    yellow = (250, 192, 40)
    s.fill('cape_top cape_back hood', cloth(yellow, 0.9, seed=2))
    s.fill('cape_top', lambda p: None, ('bottom',))
    s.over('cape_top', stripe(tone(yellow, -2), -1))
    s.over('cape_back', stripe((232, 238, 240), -7, 2))
    s.over('cape_back', stripe(tone(yellow, -2), -1))
    s.over('cape_top', lambda p, o: tone(yellow, -2.5) if p.w // 2 - 1 <= p.x <= p.w // 2 else None, ('front',))
    s.over('hood', lambda p, o: tone(yellow, -1.5) if p.y < 2 else None)
    s.fill('leg', cloth((72, 66, 62)))
    s.fill('shin', cloth((72, 66, 62)))
    s.over('shin', lambda p, o: (232, 232, 226) if p.y >= 7 else tone(c, light(p)) if p.y >= 3 else None)
    s.fill('shoe', cloth((214, 84, 48), 0.4))
    s.over('shoe', stripe((240, 236, 226), -1))
    s.fill('bag', cloth((134, 82, 46), 0.6))
    s.over('bag', lambda p, o: tone((134, 82, 46), 0.9) if p.y < 6 else tone((134, 82, 46), -2) if p.y == 6 else None, ('left', 'right'))
    # the letter that nobody opens looks out of the bag
    s.art('bag', 'left', 4, 3, ['wwwwwww', 'wgwwwrw', 'wwgwgrw', 'wwwgwww'], {'w': (244, 238, 220), 'g': (176, 166, 150), 'r': (206, 58, 48)})
    s.fill('grip', cloth((48, 48, 54), 0.5))
    s.fill('chain', lambda p: tone(STEEL, 1.2 if (p.x + p.y) % 4 < 2 else -0.6) if (p.y % 5 != 4 or p.x % 3 == 1) else None)


def tetsu(s):
    c = (124, 80, 54)
    s.human(c)
    s.face(c, (70, 40, 26), (44, 28, 24), 'kind', drop=2)
    s.over('head', lambda p, o: tone((48, 32, 28), rnd(p.x, p.y) - 0.5) if (p.y >= 12 or p.face != 'front' and p.y > 9 and (p.x if p.face == 'left' else p.w - 1 - p.x) < 6)
           and not (p.face == 'front' and 13 <= p.y <= 14 and 4 <= p.x <= 11) else None, ('front', 'left', 'right'))
    red = (206, 52, 46)
    s.fill('kerchief knot knot_tail', cloth(red, 0.7))
    s.over('kerchief knot_tail', lambda p, o: (246, 236, 222) if (p.a + (p.y // 4) * 3) % 6 < 1 and p.y % 4 == 1 else None)
    s.fill('kerchief', lambda p: None, ('bottom',))
    shirt = (78, 108, 138)
    s.fill('torso belly', cloth(shirt))
    s.fill('right_arm left_arm', cloth(shirt))
    s.over('right_arm left_arm', stripe(tone(shirt, 1.5), -3, 3))
    s.fill('right_fore left_fore', skin(c))
    # flour up to the elbows
    s.over('right_fore left_fore', lambda p, o: mix(o, (246, 240, 228), 0.75) if rnd(p.a, p.y, 'fl') < (p.y / p.h) ** 1.5 * 0.9 else None)
    white = (240, 234, 220)
    s.fill('bib apron', cloth(white, 0.6))
    s.over('bib apron', lambda p, o: tone(white, -1.6) if p.edge() or p.y == p.h - 1 else None, ('front',))
    s.over('apron', lambda p, o: tone(white, -1.8) if (p.y == 5 and 5 <= p.x <= 16) or (p.x in (5, 16) and 5 <= p.y <= 12) or (p.y == 12 and 5 <= p.x <= 16) else None, ('front',))
    # a loaf, stitched on by somebody who liked him
    s.art('bib', 'front', 4, 5, ['..kkkk..', '.kbhbbk.', 'kbhbhbbk', 'kbbbbbbk', '.kkkkkk.'], {'k': (120, 70, 34), 'b': (206, 140, 72), 'h': (240, 190, 120)})
    s.over('apron', lambda p, o: mix(o, (120, 80, 50), 0.45) if soft2(p.x / 3, p.y / 3, 'burn') > 0.80 else None, ('front',))
    s.fill('belt bow', cloth(white, 0.8))
    s.fill('leg shin', cloth((84, 74, 70)))
    s.fill('shoe', wood((140, 92, 54)))
    s.fill('pole', wood((150, 104, 62)))
    s.fill('peel', metal((112, 112, 122)))
    s.over('peel', lambda p, o: mix(o, (60, 40, 36), 0.5) if soft2(p.x / 4, p.y / 4, 'soot') > 0.62 else None, FACES)


def beni(s):
    c = (240, 196, 160)
    s.human(c)
    s.face(c, (150, 66, 40), (74, 34, 40), 'grin')
    h = (82, 34, 44)
    s.fill('hair fringe bun', hair(h, 5))
    s.hairline('hair', 9, 5, 5)
    s.over('fringe', lambda p, o: None)
    cut_fringe(s, 'fringe', 3, 5)
    s.fill('band', lambda p: tone((244, 238, 228), 0.4 if (p.a + p.y * 2) % 6 < 4 else -2))
    s.fill('band', lambda p: None, ('top', 'bottom'))
    red = (206, 36, 56)
    white = (246, 238, 226)
    s.fill('torso', cloth((44, 40, 54)))
    s.fill('jacket hem front tail flank', cloth(red, 0.9))
    s.fill('right_arm left_arm', cloth(red))
    s.fill('sleeve', cloth(red, 0.9))
    s.over('sleeve', lambda p, o: tone((60, 20, 30), 0) if p.y < 1 else None, ('bottom',))

    def waves(p, o):
        # one rolling wave around the hem, a thin red line in it
        crest = (3, 4, 5, 6, 6, 5, 3, 2)[p.a % 8]
        y = p.h - 1 - p.y
        return white if y <= crest and y != crest - 2 else None
    s.over('front tail flank', waves)
    s.over('sleeve', lambda p, o: white if p.y >= p.h - 2 else None)
    s.over('jacket', lambda p, o: white if abs(p.x - 7.5) in (2.5, 3.5) else tone((44, 40, 54), 0) if abs(p.x - 7.5) < 2 else None, ('front',))
    # a spiral, the sign of her troupe
    s.art('jacket', 'back', 4, 5, ['..wwww..', '.w....w.', 'w..ww..w', 'w.w..w.w', 'w.w.ww.w', 'w..w...w', '.w....w.', '..wwww..'], {'w': white})
    s.fill('right_fore left_fore', cloth((44, 40, 54), 0.6))
    s.hands(c)
    s.fill('belt', lambda p: tone(white, 0 if (p.a + p.y) % 4 < 3 else -2))
    s.fill('leg', cloth((236, 230, 218), 0.7))
    s.over('shin', lambda p, o: tone((44, 40, 54), rnd(p.a) - 0.5) if p.y >= 5 else None)
    s.fill('shoe', cloth((44, 40, 54), 0.4))
    s.fill('drum', wood((150, 70, 44)))
    s.over('drum', lambda p, o: BRASS if p.y in (2, 13) and p.a % 3 == 0 else None)
    s.fill('drum_rim', lambda p: tone((236, 216, 176), light(p) + (soft2(p.x / 4, p.y / 4, 'd') - 0.5)) if p.face in ('front', 'back') else tone((60, 34, 30), light(p)))
    for f in ('front', 'back'):
        s.over('drum_rim', lambda p, o: (60, 34, 30) if min(p.x, p.y, p.w - 1 - p.x, p.h - 1 - p.y) == 0 else red if 3.4 < ((p.x - 7.5) ** 2 + (p.y - 7.5) ** 2) ** 0.5 < 4.6 else None, (f,))
    s.fill('stick', wood((196, 146, 92)))
    s.fill('stick_end', wood((226, 186, 130)))


def cut_fringe(s, name, depth, seed, keep=2):
    """Uneven lower edge of a strip of hair."""
    for x, y, p in s.pixels(name, FACES[:4]):
        if p.y >= p.h - depth * rnd(p.a // keep, seed):
            s.img.putpixel((x, y), (0, 0, 0, 0))


def koyomi(s):
    c = (236, 206, 182)
    s.human(c)
    s.face(c, (92, 116, 70), (128, 128, 134), 'cool')
    g = (168, 168, 176)
    s.fill('hair braid braid_end', hair(g, 8))
    s.hairline('hair', 9, 5, 9)
    # parted in the middle
    s.over('hair', lambda p, o: tone(g, -2.5) if p.x in (7, 8) and p.face == 'top' else None, ('top',))
    s.over('braid braid_end', lambda p, o: tone(g, -2.4) if (p.x + p.y) % 4 == 0 or (p.y - p.x) % 6 == 0 else None)
    s.over('braid_end', stripe((196, 62, 54), 7, 2))
    s.fill('glasses', lambda p: None)
    for f in ('front', 'back'):
        s.art('glasses', f, 2, 0, ['.bbb......bbb.', 'b...b....b...b', 'b...bbbbbb...b', 'b...b....b...b', '.bbb......bbb.'], {'b': BRASS})
    s.fill('temples', lambda p: tone(BRASS, -1) if p.face in ('left', 'right') and p.y == 0 else None)
    moss = (98, 120, 64)
    s.fill('torso', cloth((222, 214, 190)))
    s.fill('coat collar front tail flank', cloth(moss, 1.0))
    s.fill('right_arm left_arm right_fore left_fore', cloth(moss))
    s.over('right_fore left_fore', stripe(tone(moss, -2), -5, 1))
    s.hands(c)
    s.over('coat', lambda p, o: tone(moss, -2.6) if p.x == 7 else BRASS if p.x == 9 and p.y % 6 == 3 else None, ('front',))
    s.over('front tail flank', stripe(tone(moss, -2), -2, 1))
    paper = (242, 234, 212)

    def dates(p, o):
        # little leaves with a number, sewn on in rows
        cx, cy = (p.a + 3 * (p.y // 8)) % 9, p.y % 8
        if rnd((p.a + 3 * (p.y // 8)) // 9, p.y // 8, p.name) < 0.35 or cx > 4 or not 1 <= cy <= 5:
            return None
        if cy == 1:
            return (198, 70, 58)
        return (74, 70, 70) if cx in (1, 3) and cy in (3, 4) and rnd(p.a, p.y) > 0.3 else paper
    s.over('coat front tail flank', dates)
    for n in ('leaf', 'leaf_low'):
        s.fill(n, flat(paper))
        for f in ('front', 'back'):
            s.art(n, f, 0, 0, ['rrrrrr', 'wwwwww', 'wkkwkw', 'wwkwkw', 'wkwwkw', 'wwwww_'] if n == 'leaf' else ['rrrrrr', 'wkwkkw', 'wkwkww', 'wkwwkw', 'wkwkkw', '_wwwww'],
                  {'r': (198, 70, 58), 'w': paper, 'k': (70, 66, 70)})
    s.fill('belt', cloth((92, 62, 40), 0.4))
    buckle(s, BRASS)
    s.fill('block', flat(paper))
    s.over('block', lambda p, o: tone(paper, -1.5) if p.y % 2 else None, ('left', 'right'))
    s.art('block', 'front', 0, 0, ['kkkkkkkk', 'rrrrrrrr', 'wwwwwwww', 'wkkwkkkw', 'wwkwkwkw', 'wwkwkkkw', 'wwkwwwkw', 'wwkwkkkw', 'wwwwwwww', 'gggggggg'],
          {'k': (66, 60, 62), 'r': (198, 70, 58), 'w': paper, 'g': tone(paper, -2)})
    s.fill('leg shin', cloth((72, 74, 62)))
    s.fill('shoe', cloth((70, 48, 36), 0.4))


def nagi(s):
    c = (202, 148, 110)
    s.human(c)
    s.face(c, (44, 122, 130), (34, 36, 46), 'cool')
    h = (30, 34, 46)
    s.fill('hair fringe bob', hair(h, 11, 0.4))
    s.hairline('hair', 9, 5, 12)
    cut_fringe(s, 'fringe', 4, 13, 3)
    cut_fringe(s, 'bob', 2, 14)
    s.over('hair fringe bob', lambda p, o: tone(h, 3) if rnd(p.a, p.y // 2, 'wet') > 0.95 else None)
    s.fill('goggles', metal(BRASS))
    s.art('goggles', 'front', 0, 0, ['.bbbbb..bbbbb.', 'bbtttbbbbtttbb', 'bttlltbbttlltb', 'btttttbbtttttb', 'bbtttbbbbtttbb', '.bbbbb..bbbbb.'], {'b': tone(BRASS, -1), 't': (60, 150, 160), 'l': (196, 240, 240)})
    teal = (34, 122, 132)
    dark = (36, 46, 60)
    s.fill('torso vest right_arm left_arm right_fore left_fore leg shin', cloth(teal, 0.6))
    s.over('torso vest', lambda p, o: tone(dark, light(p)) if p.face in ('left', 'right') else (232, 196, 70) if p.x in (3, p.w - 4) else tone(dark, 0) if p.x < 3 or p.x > p.w - 4 else None)
    s.over('vest', lambda p, o: tone(STEEL, 1) if p.x == p.w // 2 and p.y > 1 else None, ('front',))
    s.over('right_arm left_arm leg', lambda p, o: (232, 196, 70) if (p.face, p.x) in (('right', 4), ('left', 4)) else None)
    s.over('right_fore left_fore', stripe(dark, 5, 7))
    s.hands((50, 58, 70), 4)
    s.fill('ring', metal(BRASS))
    s.over('ring', lambda p, o: tone(BRASS, -2.5) if p.y in (0, p.h - 1) else tone(BRASS, 2.5) if p.a % 5 == 2 and p.y == 3 else None)
    s.fill('ring', lambda p: tone(BRASS, 1) if min(p.x, p.y, p.w - 1 - p.x, p.h - 1 - p.y) < 3 else tone(dark, -1), ('top',))
    s.fill('belt', cloth(dark, 0.4))
    s.over('belt', lambda p, o: tone((128, 130, 136), rnd(p.a) - 0.5) if p.a % 6 < 4 else None)
    s.fill('tank', metal((208, 104, 48)))
    s.over('tank', lambda p, o: tone(IRON, 0) if p.y in (4, 13) else (240, 232, 210) if 6 <= p.y <= 8 else None)
    s.fill('boot shoe', cloth((82, 66, 56), 0.4))
    s.over('boot', stripe(BRASS, 0, 1))
    s.fill('grip line', lambda p: tone((190, 156, 104), light(p) + (0.8 if (p.x + p.y) % 3 else -1.6)))
    s.fill('hook_shaft hook_bow hook_tip', metal((122, 126, 138)))


def roku(s):
    c = (206, 154, 116)
    s.human(c)
    s.face(c, (80, 84, 92), (214, 212, 206), 'old')
    g = (196, 194, 190)
    s.fill('hair beard', hair(g, 17))
    s.hairline('hair', 8, 3, 18)
    cut_fringe(s, 'beard', 6, 19)
    s.art('beard', 'front', 4, 0, ['.mm.'], {'m': (120, 66, 56)})
    y = (214, 178, 98)
    s.fill('hat_low hat_mid hat_top', straw(y, 20))
    s.fill('hat_low hat_mid hat_top', lambda p: tone(y, (1.0 if int(max(abs(p.x - p.w / 2 + 0.5), abs(p.y - p.h / 2 + 0.5))) % 3 else -0.8) + rnd(p.x, p.y) - 0.5), ('top',))
    s.fill('hat_low', lambda p: tone(y, -2.4 - (int(max(abs(p.x - 13.5), abs(p.y - 13.5))) % 3 == 0)), ('bottom',))
    s.over('hat_mid', stripe((150, 60, 50), -2, 1))
    coat = (120, 84, 56)
    s.fill('torso', cloth((210, 200, 176)))
    s.fill('coat front tail flank right_arm left_arm right_fore left_fore', cloth(coat))
    s.over('coat', lambda p, o: tone((210, 200, 176), 0) if abs(p.x - 8.5) < 2.6 - p.y * 0.12 else tone(coat, -2.4) if abs(p.x - 8.5) < 3.6 - p.y * 0.12 else None, ('front',))
    s.hands(c)
    patches = [(94, 116, 124), (164, 120, 60), (120, 60, 56), (98, 110, 70)]

    def patch(p, o):
        i, j = p.a // 9, p.y // 8
        if rnd(i, j, p.name, 'p') < 0.62:
            return None
        x, yy = p.a % 9, p.y % 8
        if not (1 <= x <= 6 and 1 <= yy <= 5):
            return None
        q = patches[int(rnd(i, j, p.name) * 4) % 4]
        return (226, 210, 170) if (x in (1, 6) or yy in (1, 5)) and (x + yy) % 2 == 0 else tone(q, rnd(p.a, p.y) - 0.5)
    s.over('coat front tail flank right_arm left_fore', patch)
    s.fill('belt', lambda p: tone((196, 168, 112), 0 if (p.a + p.y * 2) % 5 < 3 else -1.8))
    s.fill('leg shin', cloth((58, 66, 92)))
    s.over('shin', lambda p, o: tone((210, 200, 176), rnd(p.a) - 0.8) if p.y >= 6 else None)
    s.fill('shoe', straw((196, 160, 90), 21))
    s.fill('pole', wood((142, 98, 58)))
    s.fill('paddle', wood((158, 112, 66)))
    s.over('paddle', lambda p, o: tone(IRON, 1.5 if p.y == p.h - 1 else 0) if p.y >= p.h - 3 else None, ('left', 'right'))
    s.fill('paddle', metal(IRON), ('bottom', 'front'))


def curlt(p):
    """Loose rings of hair, no two alike."""
    best = 9.0
    for i in range(p.a // 5 - 1, p.a // 5 + 2):
        for j in range(p.y // 5 - 1, p.y // 5 + 2):
            d = ((p.a - i * 5 - 4 * rnd(i, j, 'cx')) ** 2 + (p.y - j * 5 - 4 * rnd(i, j, 'cy')) ** 2) ** 0.5
            best = min(best, abs(d - 1.9) + 0.4 * rnd(i, j, 'cr'))
    return 1.7 - 2.2 * min(best, 1.6)


def sora(s):
    c = (170, 114, 78)
    s.human(c)
    s.face(c, (62, 96, 140), (70, 38, 28), 'bright')
    h = (112, 58, 34)
    curl = lambda p: tone(h, light(p) + curlt(p))
    s.fill('hair curls', curl)
    s.hairline('hair', 6, 4, 23)
    for x, y, p in s.pixels('curls', FACES[:4]):
        if p.y >= p.h - 3 * rnd(p.a // 3, 24):
            s.img.putpixel((x, y), (0, 0, 0, 0))
    s.art('head', 'front', 3, 10, ['o..o..o..o'], {'o': tone(c, -1.6)})  # freckles
    white = (238, 238, 232)
    bamboo = (206, 176, 104)
    s.fill('torso jacket hem right_arm left_arm right_fore left_fore', cloth(white, 0.7))
    ribs = lambda p, o: tone(bamboo, light(p) + (1 if p.y % 5 == 1 else -1)) if p.y % 5 in (1, 2) and p.y > 3 else None
    s.over('jacket', lambda p, o: (96, 128, 176) if p.face == 'front' and p.x in (7, 8) else ribs(p, o))
    s.over('right_arm left_arm', lambda p, o: tone(bamboo, 0) if p.x == p.w // 2 and p.face in ('front', 'back', 'left', 'right') else None)
    s.over('right_fore left_fore', stripe((96, 128, 176), -6, 2))
    s.hands(c)
    blue = (156, 200, 240)
    s.fill('scarf', cloth(blue, 1.1))
    s.fill('stream stream_end', lambda p: tone(blue, (soft(p.x / 1.7, 'sf') - 0.5) * 2.4))
    s.over('stream stream_end', lambda p, o: (244, 248, 252) if p.y in (1, 4) or p.name == 'stream_end' and p.x == 6 else None)
    for x, y, p in s.pixels('stream_end', ('right',)):  # west runs from the back to the front: the fringe is at x 0
        if p.x < 3 and p.y % 2:
            s.img.putpixel((x, y), (0, 0, 0, 0))
    reds, cream, sea = (214, 74, 60), (246, 236, 208), (66, 116, 170)

    def kite(p):
        x, y = p.x if p.face == 'front' else p.w - 1 - p.x, p.y
        if min(x, y, 25 - x, 25 - y) == 0:
            return tone(bamboo, 0)
        # a fish that wants to be a bird: body along the long axis
        u, v = (x + y - 25) / 1.414, (x - y) / 1.414
        d = (u / 11.0) ** 2 + (v / 5.0) ** 2
        if (u + 6) ** 2 + (v + 1) ** 2 < 2.2:
            return (40, 40, 52)
        if d < 1:
            return tone(sea, 1.2 if int(u + abs(v) * 0.8 + 40) % 4 == 0 else 0)
        if d < 1.35:
            return cream
        return reds if (x < 13) == (y < 13) else cream
    s.fill('kite', lambda p: kite(p) if p.face in ('front', 'back') else None)
    s.fill('strut', wood(bamboo))
    s.fill('leg shin', cloth((122, 142, 164)))
    s.over('shin', lambda p, o: tone(white, rnd(p.a) - 0.8) if p.y >= 6 else None)
    s.fill('shoe', cloth((96, 128, 176), 0.4))


def yuno(s):
    c = (246, 210, 182)
    s.human(c)
    s.face(c, (92, 60, 40), (52, 44, 60), 'child')
    s.fill('hair fringe', hair((48, 42, 62), 26))
    s.hairline('hair', 10, 5, 27)
    cut_fringe(s, 'fringe', 2, 28, 3)
    wool = (206, 222, 170)
    s.fill('knit', lambda p: tone(wool, light(p) + (0.6 if p.a % 2 else -0.6) - (1.4 if p.y >= p.h - 3 else 0)))
    s.over('knit', lambda p, o: (232, 110, 80) if p.y == 2 and p.a % 4 < 2 or p.y == 3 and p.a % 4 >= 2 else None)
    s.fill('knit', lambda p: None, ('bottom',))
    s.fill('pompom', fur((250, 244, 226), 29, 0))
    o_ = (238, 122, 36)
    s.fill('torso coat collar front tail flank right_arm left_arm right_fore left_fore sleeve', cloth(o_, 1.0))
    s.over('coat front', lambda p, o: tone(o_, -2.4) if p.face == 'front' and p.name == 'coat' and p.x == 7 else None)
    for y in (4, 11, 18):
        s.art('coat', 'front', 9, y, ['bb', 'bb'], {'b': (92, 56, 40)})
    s.over('front', lambda p, o: tone(o_, -2.2) if p.y == 5 and 2 <= p.x <= 7 or p.x in (2, 7) and 5 <= p.y <= 10 or p.y == 10 and 2 <= p.x <= 7 else None, ('front',))
    s.over('front tail flank', stripe((250, 240, 220), -2, 2))
    s.over('sleeve', stripe((250, 240, 220), -3, 3))
    s.fill('sleeve', lambda p: tone((96, 40, 20), 0), ('bottom',))
    s.hands(c)
    # her name, written large on the back so that it cannot get lost again
    s.art('coat', 'back', 3, 6, ['wwwwwwwwww', 'wkwkwkwkww', 'wkwkwkwkww', 'wwkwwkkwww', 'wwwwwwwwww'], {'w': (250, 244, 228), 'k': (80, 60, 60)})
    s.fill('leg shin', cloth((86, 82, 104), 0.6))
    s.over('shin', lambda p, o: tone((200, 60, 56), light(p) + rnd(p.a) - 0.5) if p.y >= 5 else None)
    s.fill('shoe', cloth((200, 60, 56), 0.4))
    s.fill('stick', wood((120, 84, 54)))
    lamp(s, 'lantern', (46, 78, 66), (255, 214, 120))
    s.fill('lantern_top', metal((46, 78, 66)))


def lamp(s, name, frame, shine):
    """A box of glass in a frame, brightest in the middle."""
    def f(p):
        edge = min(p.x, p.w - 1 - p.x, p.y, p.h - 1 - p.y)
        if edge == 0 or p.face in ('top', 'bottom') and edge < 2:
            return tone(frame, light(p))
        d = ((p.x - p.w / 2 + 0.5) / p.w) ** 2 + ((p.y - p.h * 0.55) / p.h) ** 2
        return mix((255, 252, 236), shine, min(1, d * 7))
    s.fill(name, f)
    s.glowing(name, lambda p, c: 0.95 if min(p.x, p.w - 1 - p.x, p.y, p.h - 1 - p.y) > (1 if p.face in ('top', 'bottom') else 0) else 0)


# --- Enemies ------------------------------------------------------------------------------------------------------------

def husk(s):
    sack = (186, 156, 104)
    burlap = lambda p: tone(sack, step(light(p) + (0.5 if (p.a + p.y) % 2 else -0.5) + (soft2(p.a / 4, p.y / 4, 'b') - 0.5) * 2.4))
    s.fill('head sack', burlap)
    s.over('sack', stripe((112, 80, 48), -3, 1))
    ember = (255, 150, 40)
    s.art('sack', 'front', 2, 5, ['.kkk......kk.', 'kkekk....kkkk', 'kkekk....keek', '.kkk.....kkkk', '..........kk.', '.............', '....t.t.t.t..', '..kkkkkkkkkkk', '...t.t.t.t.t.'],
          {'k': (44, 32, 26), 'e': ember, 't': (92, 62, 40)}, 'e')
    s.art('sack', 'left', 5, 4, ['tttttt', 'tppppt', 'tppppt', 'tppppt', 'tttttt'], {'t': (92, 62, 40), 'p': (122, 130, 110)})
    y = (222, 184, 90)
    s.fill('tuft', lambda p: None if p.face in FACES[:4] and p.y < 5 * rnd(p.a, 'tu') else straw(y, 31)(p))
    s.fill('tuft', lambda p: None, ('top',))
    s.fill('straw_neck straw_hand straw_foot', straw(y, 32, 4))
    s.fill('bar', wood((104, 82, 62)))
    coat = (104, 108, 92)
    s.fill('torso', straw(y, 33))
    s.fill('coat', cloth(coat, 1.2))
    s.over('coat', lambda p, o: straw(y, 33)(p) if abs(p.x - 7.5) < 1.5 + 0.12 * p.y or soft2(p.a / 3, p.y / 3, 'hole') > 0.80 else None)
    s.art('coat', 'back', 8, 8, ['tptptp', 'pppppt', 'tppppp', 'pppppt', 'tptptp'], {'t': (210, 196, 160), 'p': (138, 70, 52)})
    s.fill('front tail flank', torn(cloth(coat, 1.3), 7, 34))
    s.fill('right_arm left_arm right_fore left_fore', cloth(coat, 1.1))
    s.over('right_arm', lambda p, o: straw(y, 33)(p) if soft2(p.a / 3, p.y / 3, 'elbow') > 0.74 else None)
    s.fill('belt', lambda p: tone((176, 146, 96), 0 if (p.a + p.y * 2) % 5 < 3 else -2))
    s.fill('leg shin', cloth((92, 78, 66), 1.2))
    s.art('leg', 'front', 2, 5, ['tpptp', 'ppppt', 'tpppp', 'ptptp'], {'t': (210, 196, 160), 'p': (104, 108, 130)})
    s.fill('shoe', straw(tone(y, -1), 35))
    s.fill('pole', wood((124, 96, 66)))
    s.fill('rake tine', speckle(IRON, (150, 84, 50), 0.4, 36))


def tallow(s):
    wax = (242, 220, 168)

    def melted(p):
        # long runs of wax: each column ends somewhere else
        t = light(p) + (soft(p.a / 2.2, ('w', p.name)) - 0.5) * 1.8
        run = 0.35 + 0.6 * soft(p.a / 1.7, ('r', p.name))
        t += 1.3 if abs(p.y / p.h - run) < 0.09 else -0.9 if 0.09 <= p.y / p.h - run < 0.2 else 0
        return tone(wax, step(t))
    s.fill('head melt shoulders torso right_arm left_arm right_fore left_fore roll pool leg shin', melted)
    s.fill('crown', melted)
    s.fill('drip drop', lambda p: None if p.face in ('front', 'back') and (p.y > p.h * (0.55 + 0.5 * rnd(p.a, 'dr'))) else melted(p))
    s.over('head', lambda p, o: mix(o, (255, 176, 90), 0.45 * (1 - p.y / 8)) if p.y < 8 else None, FACES[:4])
    s.over('crown', lambda p, o: mix(o, (255, 160, 70), 0.6), FACES)
    dark = (92, 52, 40)
    glow = (255, 150, 40)
    # drooping lids, a little moustache of its own wax, a smile for the guests
    s.art('head', 'front', 0, 4, ['..dd........dd..', '.ddddd....ddddd.', '.wwwww....wwwww.', '.kggkk....kkggk.', '..kkk......kkk..', '.......ww.......', '......wwww......', '...ww..ww..ww...', '..wwwwwwwwwwww..', '...k.www.www.k..', '....kkkkkkkk....'],
          {'d': tone(wax, -1.6), 'w': tone(wax, 1.4), 'k': dark, 'g': glow}, 'g')
    vest = (126, 32, 48)
    s.fill('belly', melted)
    s.over('belly', lambda p, o: tone(vest, light(p) + (soft(p.a / 3, 'v') - 0.5) * 1.6 - (0.9 if p.a % 6 == 0 else 0)) if p.y > 1 and (p.face != 'front' or abs(p.x - 13.5) > 9 - p.y * 0.55) and p.y < p.h - 3 - 2 * rnd(p.a // 2, 'ed') else None)
    s.over('belly', lambda p, o: (246, 240, 226) if p.y > 1 and abs(p.x - 13.5) < 7.5 - p.y * 0.55 else None, ('front',))
    for y in (13, 17):
        s.art('belly', 'front', 13, y, ['bb', 'bb'], {'b': BRASS})
    # the napkin
    s.art('belly', 'front', 8, 1, ['wwwwwwwwwwww', '.wwwgwwgwww.', '..wwwgwwww..', '...wwwwgw...', '....wwww....', '.....ww.....'], {'w': (252, 248, 240), 'g': (214, 206, 200)})
    s.fill('bow_tie', cloth((46, 26, 44), 0.6))
    s.over('bow_tie', lambda p, o: (96, 60, 84) if 4 <= p.x <= 5 else None, ('front',))
    s.over('pool', lambda p, o: tone(wax, 1.6) if p.y == 0 else None)
    s.fill('shoe', cloth((46, 26, 44), 0.4))
    s.fill('wick', flat((52, 40, 40)))
    for n in ('flame', 'flame_tip'):
        s.fill(n, lambda p: mix((255, 244, 190), (255, 132, 30), min(1, abs(p.x - p.w / 2 + 0.5) / p.w * 1.7 + (1 - p.y / p.h) * 0.45)))
        s.glowing(n, lambda p, c: 1.0)
    s.glowing('crown', lambda p, c: 0.35 if p.face == 'top' else 0.3 * (1 - p.y / p.h))
    s.glowing('head', lambda p, c: 0.16 * (1 - p.y / 7) if p.y < 7 and p.face != 'bottom' else 0, FACES[:4])
    s.art('head', 'front', 0, 7, ['..gg........gg..'], {'g': glow}, 'g')


def silt(s):
    mud = (92, 88, 58)

    def stuff(p):
        run = soft(p.a / 2.4, ('r1', p.name)) * 7
        t = light(p) + (soft2(p.a / 3.0, (p.y + run) / 9.0, ('m', p.name)) - 0.5) * 3.4 + (rnd(p.a, p.y, 'gr') - 0.5) * 0.4
        return tone((70, 74, 52) if t < -1.2 else mud, step(t))
    s.fill('torso mound slop head brow right_arm left_arm right_fore left_fore paw leg shin shoe', stuff)
    # wet: bright runs downwards
    s.over('mound slop brow paw', lambda p, o: tone(mud, 2.4) if soft(p.a / 1.6, ('wet', p.name)) > 0.72 and (p.y + int(9 * rnd(p.a, 'w'))) % 11 < 3 else None)
    for n, d in (('slop', 5), ('paw', 4)):
        cut_fringe(s, n, d, 42)
    eye = (196, 255, 150)
    s.art('head', 'front', 0, 7, ['..kkk.....kkkk..', '.kkkkk...kkkkkk.', '.kkeekk..kkeeekk', '.kkeekk..kkeeekk', '..kkkk....kkkkk.', '................', '..kkkkkkkkkkkk..', '.kskkskkkskkskk.', '..kkkkskkkkkkk..'],
          {'k': (34, 32, 26), 'e': eye, 's': (170, 164, 140)}, 'e')
    # what fell into the canal
    lost = [['.gg.', 'gkkg', 'gkkg', '.gg.'], ['rrr', 'rwr', 'rrr', 'rrr'], ['b...', 'bbbb', 'b.b.'], ['tttt', 'twwt', 'tttt']]
    for i, (f, x, y) in enumerate([('front', 4, 15), ('front', 20, 20), ('left', 6, 12), ('right', 8, 18), ('front', 22, 9), ('left', 12, 22)]):
        s.art('mound', f, x, y, lost[i % 4], {'g': (196, 170, 90), 'k': mud, 'r': (170, 60, 50), 'w': (226, 222, 210), 'b': (176, 180, 188), 't': (70, 120, 150)})

    def cage(p):
        if p.face == 'top':
            return None
        return tone(STEEL, light(p) + (0.8 if p.y % 4 == 0 else -0.5) - (2.0 if soft2(p.a / 4, p.y / 4, 'rust') > 0.62 else 0)) if p.x % 4 == 0 or p.y % 4 == 0 or p.x == p.w - 1 or p.y == p.h - 1 else None
    s.fill('trolley', cage)
    s.fill('bar', cloth((214, 104, 40), 0.4))
    s.fill('wheel', flat((44, 44, 50)))
    s.fill('lost_boot lost_toe', cloth((178, 48, 46), 0.6))
    s.over('lost_boot', stripe((226, 216, 200), -2, 1))
    s.fill('weed', lambda p: None if p.x in (0, 3) and rnd(p.y // 2, p.x) < 0.6 or p.y > p.h - 1 - 5 * rnd(p.x, 'we') else tone((74, 122, 62), 1.2 * (rnd(p.x, p.y // 3) - 0.3)))


def moth_mother(s):
    ash = (206, 198, 200)
    grey = (134, 124, 134)
    s.fill('head', skin((222, 212, 206)))
    k = (24, 20, 30)
    s.art('head', 'front', 0, 5, ['.kkkk......kkkk.', 'kkkkkk....kkkkkk', 'kkwwkkk..kkkwwkk', 'kkwwkkk..kkkwwkk', 'kkkkkkk..kkkkkkk', 'kkkkwkk..kkwkkkk', '.kkkkk....kkkkk.', '..kkk..mm..kkk..', '.......mm.......', '......m..m......'],
          {'k': k, 'w': (255, 226, 150), 'm': (120, 96, 104)}, 'w')
    s.fill('fuzz', fur(ash, 51, 0))
    s.hairline('fuzz', 8, 3, 52, 8)
    s.fill('ruff cuff', fur((232, 224, 214), 53, 3))
    s.fill('ruff', fur((232, 224, 214), 53, 0), ('top',))
    s.fill('torso right_arm left_arm right_fore left_fore leg shin shoe', cloth(grey, 1.1))
    s.hands((206, 196, 194))
    knit = lambda p: tone(grey, step(light(p) + (0.5 if (p.a + p.y // 2) % 2 else -0.5) + (soft(p.a / 3, 'kn') - 0.5) * 2))
    s.fill('front tail flank', torn(knit, 3, 54, 1.0))
    s.over('front tail flank torso', lambda p, o: tone((176, 156, 178), 0) if p.y % 8 == 6 and p.a % 4 < 2 else None)

    def feather(p):
        x = p.x if p.face == 'front' else p.w - 1 - p.x
        mid = abs(x - 5.5)
        reach = 5.5 * min(1, (p.y + 2) / 7.0) * min(1, (p.h - p.y) / 6.0)
        if mid < 1:
            return tone((112, 92, 88), 0)
        return tone((176, 156, 140), 0.6 - mid * 0.3) if mid <= reach and (p.y + int(mid)) % 3 != 0 else None
    s.fill('feeler', lambda p: feather(p) if p.face in ('front', 'back') else None)

    def wing(low):
        def f(p):
            if p.face not in ('front', 'back'):
                return None
            # x from the body outwards
            x = p.w - 1 - p.x if p.face == 'front' else p.x
            fx, fy = x / (p.w - 1), p.y / (p.h - 1)
            if not low and (fy < 0.16 * (1 - fx) ** 2 or fx > 0.97 - 0.25 * abs(fy - 0.35) ** 1.5):
                return None
            if fy > 0.93 + 0.07 * (1 if (x // 3) % 2 else 0) - (0.10 * fx if low else 0):
                return None
            fold = (soft(x / 1.9, ('cu', low)) - 0.5) * 3.2  # hangs in folds like a curtain
            cx, cy = (0.55, 0.42) if not low else (0.5, 0.55)
            d = (((fx - cx) * p.w) ** 2 + ((fy - cy) * p.h) ** 2) ** 0.5
            if d < 1.8:
                return (255, 214, 130)
            if d < 3.4:
                return k
            if d < 4.6:
                return (226, 196, 150)
            if d < 5.6:
                return tone((92, 72, 92), 0)
            if fy > 0.86:
                return tone((206, 168, 92), fold * 0.4)  # a golden fringe
            if abs(fy - 0.72 - 0.05 * fx) < 0.03 or abs(fy - 0.16) < 0.02 and not low:
                return tone((226, 214, 204), 0)
            return tone(mix(grey, (164, 138, 132), fx * 0.6), step(fold - 0.5 * low))
        return f
    s.fill('wing', wing(False))
    s.fill('wing_low', wing(True))
    s.glowing('wing wing_low', lambda p, c: 0.85 if c == (255, 214, 130) else 0, ('front', 'back'))
    lamp(s, 'lamp', (104, 78, 52), (255, 206, 110))


def marrow(s):
    c = (206, 196, 160)
    s.human(c)
    s.art('head', 'front', 0, 5, ['..oooo....oooo..', '.okkkko..okkkko.', '.okkgko..okgkko.', '.okkkko..okkkko.', '..oooo.oo.oooo..', '...o..okko..o...', '..o....oo....o..', '................', '...kkkkkkkkkk...', '...kwkwkwkwkk...'],
          {'o': tone(c, -1.8), 'k': (52, 40, 40), 'g': (240, 214, 130), 'w': (238, 232, 208)})
    clay = (184, 98, 62)
    pot = lambda p: tone(clay, step(light(p) + (soft2(p.a / 5, p.y / 2, 'pot') - 0.5) * 1.8))
    s.fill('pot pot_rim', pot)
    s.art('pot', 'front', 9, 0, ['..k', '.k.', '.kk', '..k', '.k.', 'k..'], {'k': tone(clay, -3)})
    s.over('pot_rim', stripe(tone(clay, 1.5), 0))
    s.fill('pot', lambda p: speckle((78, 56, 42), (120, 92, 60), 0.2, 61)(p) if 0 < p.x < p.w - 1 and 0 < p.y < p.h - 1 else tone(clay, 1), ('top',))
    s.fill('roots', hair((132, 96, 64), 62))
    cut_fringe(s, 'roots', 8, 63, 1)
    s.over('roots', lambda p, o: tone((132, 96, 64), -2.5) if (p.a + p.y // 3) % 4 == 0 else None)
    s.fill('torso right_arm left_arm right_fore left_fore', lambda p: tone((222, 212, 186) if (p.y // 2) % 2 else (96, 74, 82), step(light(p) + (soft(p.a / 3, 'sh') - 0.5) * 1.6)))
    green = (54, 84, 62)
    s.fill('bib belt front tail flank leg', cloth(green, 1.0))
    s.over('bib', lambda p, o: None)
    for x, y, p in s.pixels('bib', FACES[:4]):  # straps above, bib below
        if p.y < 7 and not (p.face in ('front', 'back') and (3 <= p.x <= 5 or p.w - 6 <= p.x <= p.w - 4)) or p.y < 11 and p.face in ('left', 'right'):
            s.img.putpixel((x, y), (0, 0, 0, 0))
    s.fill('bib', lambda p: None, ('top',))
    s.art('bib', 'front', 6, 10, ['tttttt', 'tggggt', 'tggggt', 'tttttt'], {'t': tone(green, -2.4), 'g': tone(green, 0.6)})
    s.over('bib', lambda p, o: BRASS if p.y in (6, 7) and p.x in (4, p.w - 5) else None, ('front',))
    # a trowel and a bone in the pocket
    s.art('bib', 'front', 7, 7, ['w.w', '.w.', '.w.'], {'w': (236, 228, 204)})
    bone = (232, 224, 198)
    s.fill('spine rib knuckle pole', lambda p: tone(bone, step(light(p) + (soft2(p.a / 3, p.y / 3, 'bo') - 0.5) * 2.2 - (1.6 if p.name == 'spine' and p.y % 5 == 4 else 0))))
    s.over('rib', lambda p, o: (92, 110, 60) if (p.x // 2 + p.y) % 7 == 0 else None)

    def rose(p):
        d = max(abs(p.x - 2.5), abs(p.y - 2.5))
        return tone((186, 30, 48), (1.4 if (p.x + p.y * 2) % 5 < 2 else -0.6) - (1.6 if d < 1 else 0) + 0.4 * light(p)) if p.face != 'bottom' else (58, 92, 48)
    s.fill('rose', rose)
    s.fill('glove', straw((214, 180, 100), 64))
    s.over('glove', stripe((150, 60, 50), 1, 1))
    s.fill('shin', cloth(green))
    s.fill('boot shoe', speckle((58, 50, 46), (96, 80, 60), 0.2, 65))
    s.fill('spade', metal((134, 134, 140)))
    s.over('spade', lambda p, o: mix(o, (86, 62, 44), 0.7) if p.y < 9 * rnd(p.x // 2, 'soil') + 3 else None, ('top', 'bottom'))


def glass(s):
    m = (158, 166, 190)
    stuff = mirror(m, 71)
    s.fill('head torso bodice right_arm left_arm right_fore left_fore leg shin shoe', stuff)
    s.fill('splinter shoulder_splinter', lambda p: None if p.face in ('front', 'back') and abs(p.x - 1.5) > (1 - p.y / p.h) * 2.4 + 0.1 else mirror(m, 72)(p))
    s.fill('front tail flank', torn(mirror(tone(m, -0.4), 73, 9.0), 9, 74, 2.4))
    s.fill('blade', lambda p: tone(m, 3) if p.face in ('left', 'right') and p.y in (0, p.h - 1) else mirror(m, 75)(p))
    s.over('blade', lambda p, o: None)
    gold = (112, 74, 92)

    def oval(p):
        if p.face in ('left', 'right', 'top', 'bottom'):
            return None
        x, y = (p.x - 8.5) / 9.0, (p.y - 10.5) / 11.0
        d = (x * x + y * y) ** 0.5
        if d > 1.02:
            return None
        if d > 0.80 or p.face == 'back':
            return tone(gold, (1.5 if (p.x + p.y) % 4 < 2 else -1) + (0.8 if y < 0 else -0.6))
        # somebody looks out of it, and half of them is somebody else
        left = p.x < 9
        c = (226, 196, 170) if left else (140, 98, 76)
        if y < -0.42 + 0.1 * ((p.x // 2) % 2):
            return tone((108, 64, 44) if left else (40, 36, 48), rnd(p.x, p.y) - 0.5)
        if 9 <= p.y <= 10 and p.x in (5, 6) or 10 <= p.y <= 11 and p.x in (11, 12):
            return (40, 60, 76)
        if p.y == 15 and 7 <= p.x <= 8 or p.y == 14 and 9 <= p.x <= 11:
            return (150, 70, 70)
        if abs(p.x - p.y * 0.35 - 5.2) < 0.7:
            return (240, 250, 250)  # the crack
        return mix(c, (190, 226, 230), 0.25 + 0.3 * (p.x + p.y < 14))
    s.fill('mirror', oval)
    s.art('mirror', 'front', 0, 0, ['.'], {})
    s.glowing('head torso bodice right_arm left_arm right_fore left_fore front tail flank splinter shoulder_splinter blade', lambda p, c: 0.6 if sum(c) > 680 else 0)
    s.glowing('mirror', lambda p, c: 0.8 if c == (240, 250, 250) else 0.12 if ((p.x - 8.5) / 9) ** 2 + ((p.y - 10.5) / 11) ** 2 < 0.62 else 0, ('front',))


def railman(s):
    blue = (46, 66, 148)
    gold = (226, 180, 72)

    def lens(p):
        if p.face in ('top', 'bottom'):
            return tone(IRON, light(p))
        d = ((p.x - 7.5) ** 2 + (p.y - 8) ** 2) ** 0.5
        if min(p.x, p.w - 1 - p.x) == 0 or p.y in (0, p.h - 1):
            return tone(IRON, -1)
        if d < 2.2:
            return (255, 255, 246)
        if 4.6 < d < 5.6:
            return (236, 190, 110)
        return mix((255, 244, 200), (246, 186, 92), min(1, d / 9))
    s.fill('head', lens)
    s.glowing('head', lambda p, c: 1.0 if p.face not in ('top', 'bottom') and sum(c) > 480 else 0)

    def bars(p):
        if p.face in ('top', 'bottom'):
            return tone(IRON, light(p)) if min(p.x, p.y, p.w - 1 - p.x, p.h - 1 - p.y) < 2 else None
        return tone(IRON, 0.6 if p.x % 5 == 0 else -0.6) if p.x % 5 == 0 or p.y < 1 or p.y > p.h - 3 or p.y == 8 and p.face != 'front' else None
    s.fill('cage', bars)
    s.fill('cap', cloth(tone(blue, -1), 0.5))
    s.over('cap', stripe((178, 42, 46), -3, 2))
    s.over('cap', stripe(gold, -1, 1))
    s.art('cap', 'front', 6, 0, ['.gggg.', 'gwwwwg', 'gkwkwg', '.gggg.'], {'g': gold, 'w': (246, 238, 214), 'k': (70, 60, 60)})
    s.fill('visor', flat((32, 32, 42)))
    s.over('visor', lambda p, o: (110, 114, 134) if p.y == p.h - 2 and p.face == 'top' else None, FACES)
    s.fill('torso coat collar front tail flank right_arm left_arm right_fore left_fore', cloth(blue, 0.8))
    s.over('coat', lambda p, o: gold if p.x in (4, 13) and p.y % 5 in (2, 3) else tone(blue, -2.6) if p.x == 3 else None, ('front',))
    s.over('coat', lambda p, o: gold if 14 <= p.x <= 16 and p.y == 13 + (p.x == 15) else None, ('front',))
    s.over('collar', lambda p, o: gold if p.y == 0 or p.face == 'front' and p.x in (6, 11) else None)
    s.over('front tail flank', stripe(gold, -2, 1))
    s.over('right_fore left_fore', lambda p, o: gold if p.y in (5, 7) else None)
    s.hands((238, 236, 230))
    s.fill('epaulette', lambda p: tone(gold, light(p) + (1 if p.a % 2 else -1.4) * (p.face not in ('top', 'bottom'))))
    s.fill('belt', cloth((38, 34, 42), 0.4))
    buckle(s, gold)
    s.fill('leg shin', cloth(tone(blue, -1.6), 0.7))
    s.over('leg shin', lambda p, o: (178, 42, 46) if p.x in (3, 4) else None, ('right', 'left'))
    s.fill('shoe', cloth((32, 30, 38), 0.4))
    s.fill('punch', metal(STEEL))
    s.over('punch', stripe((44, 40, 48), 3, 7))
    s.fill('stick', wood((226, 218, 204)))
    s.over('stick', lambda p, o: (178, 42, 46) if (max(p.x, p.y) // 4) % 2 else None, FACES)

    def disc(p):
        if p.face not in ('left', 'right'):
            return None if p.face in ('top', 'bottom') and not 4 <= p.y <= 11 or p.face in ('front', 'back') and not 4 <= p.y <= 11 else tone((178, 42, 46), -1)
        d = ((p.x - 7.5) ** 2 + (p.y - 7.5) ** 2) ** 0.5
        return None if d > 8.2 else (246, 240, 226) if d > 6.4 or abs(p.y - 7.5) < 1.6 else tone((206, 46, 46), 0)
    s.fill('disc', disc)
    s.fill('disc', lambda p: None, ('front', 'back', 'top', 'bottom'))


def rime(s):
    c = (196, 220, 236)
    s.human(c)
    eye = (220, 250, 255)
    s.art('head', 'front', 0, 5, ['..wwww....wwww..', '................', '..kkkkk..kkkkk..', '...eee....eee...', '...eee....eee...', '................', '.......ss.......', '................', '......llll......', '.......ll.......'],
          {'w': (240, 250, 255), 'k': (80, 120, 160), 'e': eye, 's': tone(c, -1.2), 'l': (96, 136, 184)}, 'e')
    s.over('head', lambda p, o: (244, 252, 255) if rnd(p.a, p.y, 'fr') > 0.9 and (p.x < 3 or p.x > 12 or p.y > 12) else None, ('front', 'left', 'right'))
    ice = (214, 234, 250)
    s.fill('hair hair_back', hair(ice, 81))
    s.hairline('hair', 10, 4, 82)
    cut_fringe(s, 'hair_back', 14, 83, 1)
    s.fill('icicle', lambda p: None if p.y > p.h * (0.5 + 0.5 * rnd(p.a, 'ic')) and p.face in FACES[:4] else tone((176, 216, 240), 1.6 - p.y * 0.12))

    def frost(p):
        # long needles of ice that grow up from the hem; blue where it is thin
        t = light(p) + (soft(p.a / 2.2, ('f', p.name)) - 0.5) * 1.6
        needle = p.h * (0.25 + 0.6 * rnd(p.a // 2, p.name, 'n'))
        c = (236, 246, 252)
        if p.face in FACES[:4] and p.h - p.y < needle:
            c = mix(c, (150, 200, 236), 0.75 if p.a % 2 else 0.35)
        return tone(c, step(t))
    s.fill('torso bodice', frost)
    s.fill('right_arm left_arm', lambda p: frost(p) if p.y < 5 + rnd(p.a, 'sl') * 3 else skin(c)(p))
    s.over('bodice', lambda p, o: (96, 150, 206) if (abs(p.x - 6.5) + abs(p.y % 8 - 3.5)) in (1.0, 3.0) else None, ('front',))
    s.fill('frill', torn(frost, 3, 84, 1.0))

    def snow(depth, seed):
        def f(p):
            if p.face in ('top', 'bottom'):
                x, y = p.x - p.w / 2 + 0.5, p.y - p.h / 2 + 0.5
                edge = 1 - max(abs(x) / (p.w / 2), abs(y) / (p.h / 2))
                if edge * p.w / 2 < 3.5 * rnd(int((x if abs(y) > abs(x) * p.h / p.w else y) // 2), seed):
                    return None
                ray = abs((x * 0.9 + y * 0.4) % 6 - 3) < 0.8 or abs((x * 0.4 - y * 0.9) % 6 - 3) < 0.8
                return tone((226, 240, 250), (0.8 if ray else -1.0) + (0 if p.face == 'top' else -1.4))
            return None if p.y > p.h - 1 - depth * rnd(p.a // 2, seed) else frost(p)
        return f
    s.fill('tutu', snow(3, 85))
    s.fill('tutu_low', snow(5, 86))
    s.fill('leg shin', lambda p: tone((206, 226, 240), light(p) + (1 if (p.a + p.y) % 5 == 0 else 0) - 0.3))
    s.fill('shoe', cloth((240, 246, 250), 0.4))
    s.over('shoe', lambda p, o: (120, 176, 220) if p.y == 1 and p.a % 2 else None)
    s.fill('crystal', mirror((160, 206, 240), 87))
    s.fill('skate', lambda p: tone((196, 222, 238), 2.6 if p.y == p.h - 1 else 0))
    s.glowing('skate', lambda p, k: 0.7 if p.y >= p.h - 2 and p.face in FACES[:4] else 0)
    s.glowing('crystal icicle', lambda p, k: 0.3)


def squall(s):
    y = (244, 206, 44)
    storm = (52, 60, 84)
    cloud = lambda p: tone(storm, step(light(p) * 0.4 + (soft2(p.a / 4, p.y / 3, 'cl') - 0.5) * 4.5))
    s.fill('head', cloud)
    s.fill('torso', cloud)
    s.fill('coat front tail flank right_arm left_arm right_fore left_fore sleeve hood peak', cloth(y, 1.0, seed=90))
    for f in ('front',):
        for x, yy, p in s.pixels('hood', (f,)):  # an opening with weather in it
            d = ((p.x - 8.5) / 7.2) ** 2 + ((p.y - 11) / 8.0) ** 2
            if d < 0.86:
                s.img.putpixel((x, yy), (0, 0, 0, 0))
            elif d < 1.15:
                s.img.putpixel((x, yy), tone(y, -2.2) + (255,))
    s.fill('hood', lambda p: None, ('bottom',))
    bolt = (255, 250, 190)
    # two flashes where a face should be, and rain below
    s.art('head', 'front', 0, 3, ['....b......b....', '...b......bb....', '..bbb......b....', '...b......bbb...', '..b........b....', '.b..........b...', '................', '....r...r...r...', '..r...r...r...r.', '..r.r.r.r.r...r.', '....r...r.r.r...', '..r...r...r...r.'],
          {'b': bolt, 'r': (120, 146, 190)}, 'b')
    s.over('coat', lambda p, o: tone(y, -2.4) if p.x == 9 else (72, 70, 80) if p.x in (6, 7) and p.y % 7 in (3, 4) else None, ('front',))
    s.over('coat', lambda p, o: (226, 232, 238) if p.y in (12, 13) else None, ('back',))
    s.over('front tail flank', stripe(tone(y, -2), -2, 1))
    s.over('front tail flank coat hood', lambda p, o: tone(y, 3) if rnd(p.a, p.y // 2, 'drop') > 0.965 else None)  # drops
    s.over('sleeve', stripe(tone(y, -2), 1, 1))
    s.fill('sleeve', cloud, ('bottom',))
    s.art('sleeve', 'bottom', 3, 2, ['...b..', '..bb..', '.bbbb.', '..bb..', '.bb...', '.b....'], {'b': bolt}, 'b')
    s.fill('right_fore left_fore', cloud, ('bottom',))
    # no legs: only rain between the coat and the boots
    rain = lambda p: tone((132, 158, 200), rnd(p.a) * 1.5) if p.face in FACES[:4] and rnd(p.a, 'ra') > 0.55 and (p.y + int(rnd(p.a) * 9)) % 7 < 4 else None
    s.fill('leg shin', rain)
    s.fill('whirl', lambda p: None if p.face in ('top',) or p.face in FACES[:4] and soft2((p.a + p.y * 1.5) / 3.0, p.y / 2.0, 'wh') < 0.42 else cloud(p))
    s.fill('boot shoe', cloth((52, 84, 72), 0.5))
    s.over('boot', stripe((226, 206, 90), 0, 2))
    s.fill('boot', lambda p: tone((26, 40, 36), 0), ('top',))
    s.glowing('whirl', lambda p, c: 0.0)


def sable(s):
    c = (214, 172, 138)
    s.human(c)
    s.face(c, (96, 106, 104), (48, 40, 42), 'hard')
    s.art('head', 'front', 10, 4, ['..h', '.h.', '.h.'], {'h': tone(c, 1.8)})  # an old cut through the brow
    h = (54, 44, 46)
    s.fill('hair', hair(tone(h, -0.4), 101))
    s.hairline('hair', 6, 3, 102, 6)
    s.over('hair', lambda p, o: mix(o, c, 0.35) if p.y > 3 and rnd(p.a, p.y, 'sh') > 0.45 else None, ('left', 'right'))  # shaved at the sides
    s.fill('crest ponytail', hair(h, 103))
    s.over('crest ponytail', lambda p, o: (196, 192, 188) if p.x in (2, 3) and p.face in ('top', 'front', 'back') else None, FACES)
    s.over('ponytail', stripe((206, 170, 90), 3, 1))
    red = (122, 26, 42)
    s.fill('torso', cloth((44, 42, 50)))
    s.fill('coat collar front tail flank right_arm right_fore left_arm left_fore', cloth(red, 1.1))
    s.over('coat', lambda p, o: tone((44, 42, 50), 0) if abs(p.x - 8.5) < 1.6 else tone(red, 1.6) if abs(p.x - 8.5) < 2.6 else None, ('front',))
    s.over('collar', lambda p, o: tone((44, 42, 50), 0) if p.face == 'front' and abs(p.x - 8.5) < 2 else tone(red, 1.4) if p.y == 0 else None)
    s.over('front tail flank', stripe((44, 42, 50), -3, 3))
    s.over('right_fore', stripe((44, 42, 50), 5, 7))
    s.hands((48, 44, 50))
    silver = (186, 194, 206)
    plates = lambda p: tone(silver, step(light(p) + 1.2 - 3.2 * abs((p.x + 0.5) / p.w - 0.35) - (2.4 if p.y % 4 == 3 else 0) + (0.8 if p.y % 4 == 0 else 0)))
    s.fill('sleeve_up sleeve_low', plates)
    s.fill('pauldron', plates)
    s.fill('pauldron', lambda p: tone(silver, 1 - 0.25 * (abs(p.x - 5.5) + abs(p.y - 5.5)) + (1.5 if p.x == 6 else 0)), ('top',))
    s.over('pauldron', lambda p, o: tone(red, 0) if p.y >= p.h - 1 else None)
    s.fill('belt', cloth((60, 44, 38), 0.4))
    buckle(s, silver)
    s.fill('leg shin', cloth((46, 44, 54), 0.7))
    s.over('shin', lambda p, o: tone((60, 44, 38), light(p) + rnd(p.a) - 0.5) if p.y >= 3 else None)
    s.fill('shoe', cloth((60, 44, 38), 0.4))
    s.fill('handle', lambda p: tone((60, 44, 50), 1 if (p.x + p.y) % 3 == 0 else -0.5))
    s.fill('guard', metal(silver))
    sword(s, 'blade', (184, 194, 206))


def sword(s, name, c):
    """A blade along its depth: two bright edges and a groove."""
    s.fill(name, lambda p: tone(c, 2.2 if p.face in FACES[:4] and p.y in (0, p.h - 1) else -1.2 if p.h > 3 and p.y == p.h // 2 else 0.2 + (rnd(p.x // 3, p.y) - 0.5)))


def paper_eater(s):
    ink = (36, 32, 52)
    s.fill('head', lambda p: tone(ink, (soft2(p.a / 3, p.y / 3, 'in') - 0.5) * 2))
    s.fill('torso wrap', page(110))
    # pages pasted over each other
    s.over('wrap', lambda p, o: tone((226, 212, 180), -2) if (p.a * 3 + p.y * 2) % 17 == 0 or (p.y - p.a // 3) % 11 == 0 else None)
    s.fill('front tail flank', torn(page(111), 10, 112, 2.2))
    s.fill('strip', torn(page(113), 6, 114, 1.4))
    s.fill('ribbon shred', torn(page(115), 5, 116, 1.0))
    s.fill('right_arm left_arm', page(117))
    s.fill('right_fore left_fore', page(118))
    # ink runs down to the fingers
    s.over('right_fore left_fore', lambda p, o: tone(ink, rnd(p.a, p.y)) if p.y > p.h * (0.75 - 0.6 * soft(p.a / 1.5, 'run')) else None)
    s.fill('right_fore left_fore nib', lambda p: tone(ink, 0.5 * light(p) + rnd(p.a, p.y)), ('bottom',))
    s.fill('nib', lambda p: tone(ink, 1.2) if p.y < p.h - 3 else tone(BRASS, 0.8 if p.x else -0.6))
    s.over('wrap front tail', lambda p, o: tone(ink, rnd(p.a, p.y)) if soft2(p.a / 4, p.y / 6, 'blot') > 0.80 else None)
    leather = (52, 84, 74)
    s.fill('cover jaw', speckle(leather, tone(leather, -1), 0.2, 119, 1.5))
    gold = (214, 172, 84)
    for n in ('cover', 'jaw'):
        s.over(n, lambda p, o: gold if (min(p.x, p.w - 1 - p.x) + min(p.y, p.h - 1 - p.y)) < 5 or min(p.x, p.w - 1 - p.x, p.y, p.h - 1 - p.y) == 2 else None, ('top', 'bottom'))
    # no title any more, only the scratches
    s.over('cover', lambda p, o: tone(gold, -1.5 + 2 * rnd(p.x, p.y)) if 6 <= p.x <= 15 and p.y in (9, 10, 12) and rnd(p.x // 2, p.y) > 0.35 else None, ('top',))
    eye = (120, 190, 255)
    s.art('cover', 'front', 0, 0, ['......................', '..kkkkk........kkkkk..', '.kkeeekk......kkeeekk.', '.kkeeekk......kkeeekk.', '..kkkkk........kkkkk..', '......................'], {'k': ink, 'e': eye}, 'e')
    leaf = lambda p: tone((232, 220, 190), (0.6 if p.y % 2 else -1.0) + light(p) * 0.5)
    s.fill('pages', lambda p: None if p.face in FACES[:4] and p.y >= p.h - 2.4 * rnd(p.a // 2, 'te') else page(120)(p) if p.face in ('top', 'bottom') else leaf(p))
    s.fill('teeth', lambda p: None if p.face in FACES[:4] and p.y < 2.6 * rnd(p.a // 2, 'tf') else page(121)(p) if p.face in ('top', 'bottom') else leaf(p))
    s.fill('bookmark', lambda p: None if p.y > p.h - 3 and abs(p.x - 1.5) < (p.y - p.h + 3) else tone((190, 40, 52), 0.8 if p.x == 1 else 0))
    s.fill('leg shin shoe', page(122))


def hollow_king(s):
    iron = (52, 48, 64)
    violet = (186, 90, 255)

    def armour(p):
        edge = p.edge() or p.y in (0, p.h - 1)
        t = light(p) + 1.0 - 2.6 * abs((p.x + 0.5) / p.w - 0.35) + (1.6 if edge else 0) + (rnd(p.a, p.y, 'ar') - 0.5) * 0.8
        if soft2(p.a / 2, p.y / 5, ('scr', p.name)) > 0.86:
            t += 1.4  # scratches
        return tone(iron, step(t))
    s.fill('right_arm left_arm right_fore left_fore torso leg shin', speckle((38, 34, 46), (28, 26, 36), 0.3, 130))
    s.fill('helm crown cuirass gorget pauldron gauntlet greave shoe', armour)
    s.fill('helm', lambda p: None, ('bottom',))
    s.fill('head', lambda p: tone((70, 30, 110), -1 + (soft2(p.a / 3, p.y / 3, 'v') - 0.5) * 3))
    s.fill('void', lambda p: mix(violet, (90, 30, 150), soft2(p.a / 3, p.y / 2, 'vo')))
    # a slit that is a little too wide, and holes to breathe that nobody needs
    s.art('helm', 'front', 0, 6, ['.__________ ___.'.replace(' ', '_'), '.______________.', '..____....____..', '.......__.......', '....._.__._.....', '................', '....._.__._.....'], {})
    s.over('helm', lambda p, o: tone(iron, 2.6) if p.x in (7, 8) and p.y < 6 else None, ('front', 'top', 'back'))
    s.glowing('head', lambda p, c: 0.95 if p.face == 'front' and 5 <= p.y <= 13 else 0)
    x0, y0, w, h = s.rect('head', 'front')
    for x in range(w):
        for y in range(5, 14):
            v = mix(violet, (240, 214, 255), 1 if x in (4, 5, 10, 11) and 6 <= y <= 7 else 0.1)
            s.img.putpixel((x0 + x, y0 + y), v + (255,))
            s.shine(x0 + x, y0 + y, v)
    s.glowing('void', lambda p, c: 0.9)
    s.over('cuirass', lambda p, o: tone(iron, -2.5) if abs(p.x - 9.5) < 1 or p.y in (9, 13) and abs(p.x - 9.5) < 9 else None, ('front', 'back'))
    # the place of a coat of arms: scratched out, light comes through
    s.art('cuirass', 'front', 5, 3, ['v........v', '.vv...vv..', '...vvv....', '..vv.vv...', '.v.....vv.'], {'v': violet}, 'v')
    s.fill('belt', cloth((40, 34, 44), 0.4))
    buckle(s, (150, 140, 160))
    s.fill('front tail flank', lambda p: tone(iron, step(light(p) + (1.6 if p.y % 5 == 0 else -0.4 - 0.3 * (p.y % 5)))))
    inks = [(198, 62, 58), (60, 104, 176), (64, 140, 90), (206, 140, 50)]

    def tagged(p, i=0):
        paper = (238, 232, 214)
        if p.y < 3:
            return inks[(p.a // 6 + i) % 4]
        return (70, 62, 72) if p.y % 3 == 1 and 0 < p.x < p.w - 1 and rnd(p.a, p.y, i) > 0.3 else tone(paper, light(p) * 0.6 - 0.6 * (rnd(p.a, p.y) > 0.8))
    s.fill('tag', tagged)
    for x, y, p in s.pixels('tag', ('front', 'back')):  # torn off the coats they were on
        if p.y > p.h - 2 and rnd(p.a, 'to') > 0.5 or p.y == 1 and p.x == 3:
            s.img.putpixel((x, y), (0, 0, 0, 0))
    night = (44, 30, 62)
    s.fill('cape_back', torn(cloth(night, 1.4), 9, 133, 2.0))

    def sewn(p, o):
        i, j = (p.x + 2 * (p.y // 7 % 2)) // 6, p.y // 7
        x, y = (p.x + 2 * (p.y // 7 % 2)) % 6, p.y % 7
        if j == 0 or rnd(i, j, p.face, 'tg') < 0.42 or x > 4 or not 1 <= y <= 4:
            return None
        return inks[int(rnd(i, j) * 4) % 4] if y == 1 else (70, 62, 72) if y == 3 and x in (1, 2, 3) and rnd(p.x, p.y) > 0.25 else tone((226, 218, 200), -0.4 * j / 3)
    s.over('cape_back', sewn, ('front', 'back'))
    s.fill('handle', lambda p: tone((58, 44, 58), 1 if (p.x + p.y) % 3 == 0 else -0.5))
    s.fill('guard', armour)
    sword(s, 'blade', (84, 80, 100))
    s.over('blade', lambda p, o: violet if abs(p.y - 3.5 - 1.6 * (soft(p.x / 3, 'cr') - 0.5) * 2) < 0.7 and rnd(p.x // 5, 'cg') > 0.25 else None, ('left', 'right'))
    s.glowing('blade', lambda p, c: 0.9 if c == violet else 0)


def main():
    places = {}
    for row in open(os.path.join(HERE, 'places.txt')):
        key, name, *n = row.split()
        places.setdefault(key, {})[name] = tuple(map(int, n))
    os.makedirs(OUT, exist_ok=True)
    for key in sys.argv[1:] or places:
        s = Skin(key, places[key])
        globals()[key](s)
        s.save()


main()
