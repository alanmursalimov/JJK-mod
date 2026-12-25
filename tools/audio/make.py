"""
Makes every sound and piece of music of the mod from nothing but arithmetic.
    python -m venv venv && venv/bin/pip install numpy scipy soundfile
    venv/bin/python tools/audio/make.py            everything
    venv/bin/python tools/audio/make.py slash boss only these (effects by name, pieces without 'music.')
Writes sounds/fx, sounds/music and sounds.json; subtitles are in src/main/lang/sounds.json.
"""
import json
import pathlib
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
import soundfile

import effects
import music
from dsp import SR

ASSETS = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/jjkfruits"
QUALITY = {"fx": 0.45, "academy": 0.3, "night": 0.4, "sorrow": 0.36, "battle": 0.3, "boss": 0.30, "king": 0.34}
# heard from farther away than the usual 16 blocks, and voices softer than blows
FAR = {"impact_heavy": 32, "black_flash": 32, "purple": 48, "red": 32, "blue": 32, "burst": 32, "beam": 32, "thunder": 48, "fire": 24,
       "slash_big": 24, "domain_open": 48, "domain_break": 48}
SOFT = {"voice_low": 0.6, "voice_high": 0.55}


def write(path, x, quality):
    path.parent.mkdir(parents=True, exist_ok=True)
    with soundfile.SoundFile(path, "w", SR, x.shape[0] if x.ndim == 2 else 1, "VORBIS", format="OGG", compression_level=1 - quality) as f:
        for i in range(0, x.shape[-1], SR): # libsndfile crashes on very long blocks
            f.write(x[..., i:i + SR].T.astype(np.float32))
    return f"{path.relative_to(ASSETS)}  {x.shape[-1] / SR:.2f} s  {path.stat().st_size / 1024:.0f} KB"


def job(what):
    kind, name, v, file = what
    if kind == "fx":
        return write(ASSETS / "sounds/fx" / f"{file}.ogg", effects.render(getattr(effects, name), v), QUALITY["fx"])
    return write(ASSETS / "sounds/music" / f"{name}.ogg", music.PIECES[name](), QUALITY[name])


def main(only):
    jobs, table = [], json.loads((ASSETS / "sounds.json").read_text())
    for fn, (variants, _) in effects.EFFECTS.items():
        name, sounds = fn.__name__, []
        for v in range(variants):
            file = f"{name}_{v + 1}" if variants > 1 else name
            jobs.append(("fx", name, v, file))
            sounds.append({"name": f"jjkfruits:fx/{file}"} | ({"attenuation_distance": FAR[name]} if name in FAR else {}) | ({"volume": SOFT[name]} if name in SOFT else {}))
        table[name] = {"subtitle": f"subtitles.jjkfruits.{name}", "sounds": sounds}
    for name in music.PIECES:
        jobs.append(("music", name, 0, name))
        table[f"music.{name}"] = {"subtitle": f"subtitles.jjkfruits.music.{name}", "sounds": [{"name": f"jjkfruits:music/{name}", "stream": True}]}
    with ProcessPoolExecutor() as pool:
        for line in pool.map(job, [j for j in jobs if not only or j[1] in only]):
            print(line)
    (ASSETS / "sounds.json").write_text(json.dumps(table, indent=2) + "\n")


if __name__ == "__main__":
    main(set(sys.argv[1:]))
