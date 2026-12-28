#!/usr/bin/env python3
"""Mixes what the game played while ChainFilm filmed it: film_sound.py <folder of the take> <assets of the game> <out.f32> (48 kHz, stereo)

Each sound as loud, as high and from the side as it was heard, and the hum of the nether while the camera is there.
"""
import json, subprocess, sys
from functools import lru_cache
from pathlib import Path
import numpy as np

SR = 48000
take, assets, out = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
own = Path(__file__).resolve().parents[1]
objects = {}
for index in (assets / "indexes").glob("*.json"):
    objects.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    space, path = name.split(":", 1)
    if space == "minecraft":
        key = objects[f"minecraft/sounds/{path}.ogg"]["hash"]
        file = assets / "objects" / key[:2] / key
    else:
        file = next(f for f in own.glob(f"**/assets/{space}/sounds/{path}.ogg") if "build" not in f.parts)
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(file), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2)


where = [l.split("\t") for l in open(take / "where.tsv").read().splitlines()]
times, high = np.array([float(w[0]) for w in where]), np.array([float(w[2]) for w in where])
long = times[-1] + 0.02
mix = np.zeros((int((long + 12) * SR), 2), np.float32)
for line in open(take / "sounds.tsv", encoding="utf-8").read().splitlines():
    at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, kind = line.split("\t")
    if kind == "loop" or "/music/" in name:
        continue
    pan, loud = np.ones(2), min(float(volume), 1.0)
    data = sound(name)
    if kind == "there":
        way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
        far = np.linalg.norm(way)
        loud *= max(0.0, 1 - far / float(reach))
        turned = np.radians(float(yaw))
        side = float(way[[0, 2]] @ np.array([-np.cos(turned), -np.sin(turned)])) / max(far, 1.0)
        pan = np.array([1 - 0.5 * max(side, 0), 1 + 0.5 * min(side, 0)])
        data = np.repeat(data.mean(1, keepdims=True), 2, 1)
    if loud < 0.003:
        continue
    steps = np.arange(0, len(data) - 1, float(pitch))
    data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1)
    k = int(float(at) * SR)
    data = data[:len(mix) - k]
    mix[k:k + len(data)] += (data * loud * pan).astype(np.float32)

middle = (high.min() + high.max()) / 2
hum = sound("minecraft:ambient/nether/nether_wastes/ambience") if "minecraft/sounds/ambient/nether/nether_wastes/ambience.ogg" in objects else None
if hum is not None:
    n = np.arange(int(long * SR))
    there = np.interp(n / SR, times, (high > middle).astype(float))
    there = np.convolve(there[::480], np.ones(12) / 12, "same").repeat(480)[:len(n)]
    mix[:len(n)] += (hum[n % len(hum)] * 0.8 * there[:, None]).astype(np.float32)
mix = mix[:int(long * SR)]
print(f"loudest {np.abs(mix).max():.2f}, on average {20 * np.log10(np.sqrt((mix ** 2).mean()) + 1e-9):.1f} dB")
mix.tofile(out)
