#!/usr/bin/env python3
"""Mixes what the game played while Film filmed it: film_sound.py <folder of the take> <assets of the game> <out.f32> (48 kHz, stereo)

Each sound as loud, as high and from the side as it was heard, at the very moment of the scene; the music comes on top of it elsewhere.
"""
import json, subprocess, sys
from functools import lru_cache
from pathlib import Path
import numpy as np

SR = 48000
LONG = 643 / 20
take, assets, out = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
# steps and hops are recorded far softer than the rest; under music nobody would hear them
SOFT = {"step/grass": 7, "step/stone": 3, "mob/rabbit/hop": 24, "entity/boat/": 4, "villager/idle": 2.5, "villager/no": 0.8, "gallop": 1.4, "launch": 5, "shimmer": 20, "cat/hitt": 2.5, "pig/say": 1.8, "horse/angry": 2, "rabbit/hurt": 2.5,
		"liquid/splash": 2, "minecart/": 2, "elytra/": 3.2}
objects = {}
for index in (assets / "indexes").glob("*.json"):
    objects.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    key = objects[f"minecraft/sounds/{name.split(':', 1)[1]}.ogg"]["hash"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(assets / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2)


def pans(way, yaw):
    """How much is left of it on the left and on the right."""
    turned = np.radians(yaw)
    side = (way[..., 0] * -np.cos(turned) + way[..., 2] * -np.sin(turned)) / np.maximum(np.linalg.norm(way, axis=-1), 1)
    return np.stack([1 - 0.5 * np.maximum(side, 0), 1 + 0.5 * np.minimum(side, 0)], -1)


mix = np.zeros((int((LONG + 6) * SR), 2), np.float32)
loudest = {}
for line in open(take / "sounds.tsv", encoding="utf-8").read().splitlines():
    at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, kind = line.split("\t")
    if any(other in name for other in ("/music/", "ui/toast", "ambient/", "liquid/splash")) and not (kind == "near" and "liquid" in name):
        continue  # the game's own
    pan, loud = np.ones(2), min(float(volume), 1.0)
    data = sound(name)
    if kind == "there":
        way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
        loud *= max(0.0, 1 - np.linalg.norm(way) / float(reach))
        pan = pans(way, float(yaw))
        data = np.repeat(data.mean(1, keepdims=True), 2, 1)
    loud *= next((more for part, more in SOFT.items() if part in name), 1)
    if loud < 0.003:
        continue
    steps = np.arange(0, len(data) - 1, float(pitch))
    data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1) * loud * pan
    k = max(0, int(float(at) * SR))
    data = data[:len(mix) - k]
    mix[k:k + len(data)] += data.astype(np.float32)
    group = name.split(":")[1].rstrip("0123456789")
    loudest[group] = max(loudest.get(group, 0), float(np.abs(data).max()))

# what does not stop
rows = [line.split("\t") for line in open(take / "hums.tsv").read().splitlines()]
now = np.arange(len(mix)) / SR
for one, name, own in (("CART", "minecraft:minecart/base", 1), ("WINGS", "minecraft:item/elytra/elytra_loop", 0.6), ("WIND", "minecraft:item/elytra/elytra_loop", 0.6)):
    mine = np.array([[float(r[0])] + [float(v) for v in r[2:]] for r in rows if r[1] == one])
    way = mine[:, 3:6]
    loud = mine[:, 1] * own * next(more for part, more in SOFT.items() if part in name) * (1 if one == "WIND" else np.maximum(0, 1 - np.linalg.norm(way, axis=1) / 16))
    pan = np.ones((len(mine), 2)) if one == "WIND" else pans(way, mine[:, 6])
    pitch = np.interp(now, mine[:, 0], mine[:, 2])
    data = sound(name)
    place = np.cumsum(pitch) % (len(data) - 1)
    heard = np.stack([np.interp(place, np.arange(len(data)), data[:, c]) * np.interp(now, mine[:, 0], loud * pan[:, c]) for c in (0, 1)], 1)
    mix += heard.astype(np.float32)
    loudest[one] = float(np.abs(heard).max())

mix = mix[:int(LONG * SR)]
print(", ".join(f"{name} {loud:.2f}" for name, loud in sorted(loudest.items())))
print(f"loudest {np.abs(mix).max():.2f}, on average {20 * np.log10(np.sqrt((mix ** 2).mean()) + 1e-9):.1f} dB")
mix.tofile(out)
