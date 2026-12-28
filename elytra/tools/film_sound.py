#!/usr/bin/env python3
"""Mixes what the game played while BudgetFilm filmed it: film_sound.py <folder of the take> <assets of the game> <out.f32> (48 kHz, stereo)

Each sound as loud, as high and from the side as it was heard.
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
times = np.array([float(w[0]) for w in where])
long = times[-1] + 0.02
mix = np.zeros((int((long + 12) * SR), 2), np.float32)
for line in open(take / "sounds.tsv", encoding="utf-8").read().splitlines():
    at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, kind = line.split("\t")
    if kind == "loop" or "/music/" in name or "elytra_loop" in name:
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



def smooth(a, b, t):
    p = np.clip((t - a) / (b - a), 0, 1)
    return p * p * (3 - 2 * p)


# the air around who flies is one long sound; as in Script.wind
t = np.interp(np.arange(len(mix)) / SR, times, times * 20)
dives, ends = smooth(380, 415, t) * (1 - smooth(440, 465, t)), smooth(522, 552, t)
loud = np.select([t < 72, t < 304, t < 552], [0.75 * smooth(14, 52, t) - 0.3 * smooth(54, 72, t), 0, 0.4 * smooth(304, 345, t) + 0.15 * dives + 0.35 * ends], 0)
pitch = np.select([t < 72, t < 304, t < 552], [1.35 - 0.3 * smooth(46, 72, t), 1, 0.95 + 0.15 * dives + 0.25 * ends], 1)
air = sound("minecraft:item/elytra/elytra_loop")
place = np.cumsum(pitch) % (len(air) - 1)
mix += (np.stack([np.interp(place, np.arange(len(air)), air[:, c]) for c in (0, 1)], 1) * loud[:, None]).astype(np.float32)

mix = mix[:int(long * SR)]
print(f"loudest {np.abs(mix).max():.2f}, on average {20 * np.log10(np.sqrt((mix ** 2).mean()) + 1e-9):.1f} dB")
mix.tofile(out)
