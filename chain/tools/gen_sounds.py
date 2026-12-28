#!/usr/bin/env python3
"""Makes the sounds of Arrow Chain and the picture of the round eye, with the kit of tools/sounds. No bells and no single high notes."""
import os, subprocess, sys, zlib
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "../../tools/sounds"))
import numpy as np
from PIL import Image, ImageDraw
import kit, keen
from kit import air, band, curve, fall, mix, tone, unit

ASSETS = os.path.join(HERE, "../src/main/resources/assets/arrowchain")


def pop():
    """Two eyes jump out: a cork, and something wet that stretches."""
    path = curve(0.16, (0, 170), (0.05, 620), (0.16, 420), log=True)
    return mix((0, 1.0, tone(0.16, path) * fall(0.16, 0.003, 0.035)), (0, 0.35, keen.hiss(0.05, 700, 2600, 0.001, 0.008)), (0.012, 0.4, keen.punch(300, 120, 0.02)))


def chase():
    """The air along an arrow."""
    sec = 1.15
    return mix((0, 1.0, keen.whoosh(sec, 0.25, 350, 1900, flutter=0.5)), (0, 0.5, unit(air(sec, 900.0, 0.9)) * kit.bump(sec, 0.35, 0.8)))


def dread():
    """Nobody moves: a heart that beats, over something low."""
    sec = 2.3
    beat = lambda: unit(keen.punch(95, 42, 0.07))
    low = unit(band(sum(tone(sec, np.full(kit.size(sec), f), "saw") for f in (41.0, 43.5, 61.0)), 30.0, 210.0)) * fall(sec, 0.5, 2.5)
    return mix((0, 0.35, low), *((t + d, g, beat()) for t in (0.1, 0.85, 1.6) for d, g in ((0, 1.0), (0.19, 0.65))))


def relief():
    """All of them breathe out."""
    sec = 1.1
    return mix(*((0.05 * i, 0.5, unit(air(sec, curve(sec, (0, 1500 - 130 * i), (sec, 520 - 30 * i), log=True), 0.9)) * kit.bump(sec, 0.22, 0.7)) for i in range(3)))


def slam():
    """The end of the picture."""
    return mix((0, 1.0, keen.boom(1.5, 130, 34, 0.35)), (0, 0.4, keen.punch(420, 110, 0.03)))


SOUNDS = {"pop": (pop, -15.0), "chase": (chase, -20.0), "dread": (dread, -15.0), "relief": (relief, -23.0), "slam": (slam, -11.0)}

if __name__ == "__main__":
    os.makedirs(ASSETS + "/sounds", exist_ok=True)
    os.makedirs(ASSETS + "/textures/entity", exist_ok=True)
    for name, (make, loud) in SOUNDS.items():
        kit.seed(zlib.crc32(name.encode()))
        x = keen.clear(make(), loud)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(kit.SR), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                        "-c:a", "libvorbis", "-q:a", "5", f"{ASSETS}/sounds/{name}.ogg"], input=x.astype(np.float32).tobytes(), check=True)
        print(f"{name:7} {len(x) / kit.SR:5.2f}s {kit.loudest(x):6.1f}dB  peak {np.abs(x).max():.2f}")
    # the left half is the ball of the eye with its dark rim, the right half the pupil
    big = Image.new("RGBA", (1024, 512))
    draw = ImageDraw.Draw(big)
    draw.ellipse((8, 8, 503, 503), fill=(16, 14, 16, 255))
    draw.ellipse((52, 52, 459, 459), fill=(255, 255, 252, 255))
    draw.ellipse((520, 8, 1015, 503), fill=(12, 10, 12, 255))
    draw.ellipse((600, 80, 760, 240), fill=(255, 255, 255, 255))
    small = big.resize((128, 64), Image.LANCZOS)
    a = np.asarray(small).copy()
    a[..., 3] = np.where(a[..., 3] > 127, 255, 0)
    Image.fromarray(a, "RGBA").save(ASSETS + "/textures/entity/eye.png")
