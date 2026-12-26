#!/usr/bin/env python3
"""The end of the trailer: the logo comes out of the dark, and light runs up through its cracks.

  tools/film/ending.py <folder> <seconds> <fps> [every]

Writes the pictures as those of any other take, 1920 x 1080.
"""
import sys
from multiprocessing import Pool
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import gen_logo as logo

W, H = 1920, 1080
RUNS = (0.25, 2.0)  # the light starts to climb, and is at the top
BURST = 2.0  # everything shines at once

# the logo in the middle of a picture as wide as the film
WIDE, HIGH = 480, 270
SIDE, TOP = (WIDE - logo.W) // 2, (HIGH - logo.H) // 2 + 1
AROUND = ((TOP, HIGH - logo.H - TOP), (SIDE, WIDE - logo.W - SIDE))
canvas, lit, veins = logo.draw()
canvas, lit, veins = np.pad(canvas, AROUND + ((0, 0),)), np.pad(lit, AROUND), np.pad(veins, AROUND)
BACK = np.kron(logo.cave(WIDE, HIGH), np.ones((logo.SCALE, logo.SCALE, 1), dtype=np.float32))
rng = np.random.default_rng(5)
SPARKS = [(rng.uniform(0, W), rng.uniform(0, H), rng.uniform(14, 60), rng.uniform(0, 6.3), rng.choice((3, 4, 5)), rng.uniform(0.25, 0.8)) for _ in range(70)]


def ease(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * (3 - 2 * x)


def picture(job):
    path, t, seconds = job
    yy = np.arange(HIGH)[:, None]
    # from the feet of the letters up to the top of the key
    front = 250 - 250 * ease((t - RUNS[0]) / (RUNS[1] - RUNS[0]))
    there = np.clip((yy - front) / 14.0, 0, 1)
    edge = np.exp(-((yy - front) / 7.0) ** 2) * (RUNS[0] < t < RUNS[1] + 0.2)
    after = np.exp(-max(0.0, t - BURST) * 2.4) if t >= BURST else 0.0
    beat = 0.08 * np.sin(t * 2.2)
    shown = np.where(there > 0.5, veins, 0).astype(np.uint8)
    shine = lit * (0.12 + 0.88 * there) * (1.0 + beat) + lit * edge * 0.5
    im = canvas.astype(np.float32)
    dim = 0.16 + 0.12 * ease(t / 0.6) + 0.72 * there + 0.35 * edge
    im[..., :3] = np.clip(im[..., :3] * dim[..., None], 0, 255)
    back = BACK * (0.25 + 0.75 * ease((t - 0.2) / 2.0))
    out = logo.finish(im.astype(np.uint8), np.clip(shine, 0, 1).astype(np.float32), shown, logo.SCALE, back, 1.0 + 0.9 * after + beat)
    a = np.asarray(out, dtype=np.float32) / 255
    for x, y, speed, phase, size, bright in SPARKS:
        px = int(x + 14 * np.sin(phase + t * 0.9))
        py = int((y - speed * t) % H)
        glow = bright * (0.5 + 0.5 * np.sin(phase + t * 2.7)) * ease((t - 0.6) / 1.5)
        a[py:py + size, px:px + size] = np.clip(a[py:py + size, px:px + size] + np.array([0.35, 0.75, 1.0], dtype=np.float32) * glow, 0, 1)
    a = a + (1 - a) * np.array([0.16, 0.30, 0.42], dtype=np.float32) * after ** 2
    # it slowly comes nearer
    big = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8))
    z = 1.0 - 0.05 * t / seconds
    w, h = big.width * z, big.height * z
    cx, cy = big.width / 2, big.height / 2
    big.resize((W, H), Image.LANCZOS, box=(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)).save(path)


if __name__ == "__main__":
    out, seconds, fps = Path(sys.argv[1]), float(sys.argv[2]), int(sys.argv[3])
    every = int(sys.argv[4]) if len(sys.argv) > 4 else 1
    out.mkdir(parents=True, exist_ok=True)
    with Pool(3) as pool:
        pool.map(picture, [(out / f"{i // every:04d}.png", i / fps, seconds) for i in range(0, int(seconds * fps), every)])
