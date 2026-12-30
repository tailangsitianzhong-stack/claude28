#!/usr/bin/env python3
"""
The sound of "House Cat": the game's own noises at the moments of the film, with no tune under them (Play.java). The noises are read from
the game's asset folder while this runs and are not kept here.

  tools/film/housecat_audio.py <asset folder with indexes/ and objects/> <out.wav> [cuts]

With "cuts" it is for the film with cuts, where nobody opens a chest.
"""
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 8.0
ASSETS, OUT = sys.argv[1], sys.argv[2]
CHEST = "cuts" not in sys.argv[3:]
rng = np.random.default_rng(4)

with open(os.path.join(ASSETS, "indexes", sorted(os.listdir(os.path.join(ASSETS, "indexes")))[-1])) as f:
    INDEX = json.load(f)["objects"]


def asset(name):
    h = INDEX[name]["hash"]
    return os.path.join(ASSETS, "objects", h[:2], h)


with open(asset("minecraft/sounds.json")) as f:
    EVENTS = json.load(f)
LOADED = {}


def load(path):
    if path not in LOADED:
        raw = subprocess.run(["ffmpeg", "-v", "error", "-i", asset("minecraft/sounds/%s.ogg" % path), "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                             capture_output=True, check=True).stdout
        LOADED[path] = np.frombuffer(raw, np.float32).astype(np.float64)
    return LOADED[path]


def names(event):
    out = []
    for s in EVENTS[event]["sounds"]:
        n = (s if isinstance(s, str) else s["name"]).replace("minecraft:", "")
        out += names(n) if not isinstance(s, str) and s.get("type") == "event" else [n]
    return out


fx = np.zeros((int((LONG + 6) * SR), 2))


def put(x, t, gain=1.0, pan=0.0):
    i = int(round(t * SR))
    if i < 0:
        x, i = x[-i:], 0
    n = min(len(x), len(fx) - i)
    if n <= 0:
        return
    left, right = math.cos((pan + 1) * math.pi / 4), math.sin((pan + 1) * math.pi / 4)
    fx[i:i + n] += np.stack([x[:n] * left, x[:n] * right], 1) * 1.3 * gain


def tuned(s, pitch):
    return np.interp(np.arange(0, len(s) - 1, pitch), np.arange(len(s)), s)


def snd(path, t, vol=1.0, pitch=1.0, pan=0.0, most=None, start=0.0):
    s = tuned(load(path)[int(start * SR):], pitch)
    if most is not None and len(s) > most * SR:
        n = int(most * SR)
        s = s[:n] * np.minimum(1, (n - np.arange(n)) / (0.2 * n))
    put(s, t, vol, pan)


def crack(t, vol, pitch):
    """Bones that are pulled apart and find a new place."""
    snd("mob/skeleton/hurt%d" % rng.integers(1, 5), t, 0.8 * vol, 0.62 * pitch, 0.15)
    snd("mob/warden/tendril_clicks_%d" % rng.integers(1, 7), t, 0.9 * vol, 0.8 * pitch, 0.1)
    for i in range(6):
        snd("dig/wood%d" % rng.integers(1, 5), t + 0.012 * i ** 1.25 + 0.004 * rng.random(), vol * (0.55 - 0.05 * i), (1.7 - 0.12 * i) * pitch, 0.12)
    snd("mob/skeleton/hurt%d" % rng.integers(1, 5), t + 0.09, 0.45 * vol, 0.95 * pitch, 0.1)


# the fire, which is heard as long as all is well
HUSH = 2.8
fire = np.tile(load("fire/fire"), 4)[:int(HUSH * SR)] * 0.22
fire[-int(0.03 * SR):] *= np.linspace(1, 0, int(0.03 * SR))
put(fire, 0, 1, 0.1)

# a chest, and a cat
snd("mob/cat/meow1", 0.06 if CHEST else 0.3, 0.75 if CHEST else 1.7, 1.0, -0.35 if CHEST else 0)
if CHEST:
    snd("random/chestopen", 0.38, 0.55, 0.95)
    for t, item in ((0.56, 1), (0.7, 2), (0.84, 3), (0.99, 1)):
        snd("random/click", t, 0.16, 1.5)
snd("step/wood2", 1.0, 0.4, 1.3, -0.4)
for i in range(7):
    snd("step/wood%d" % (1 + i % 6), 1.12 + i * 0.09, 0.16, 1.7, -0.6 + 0.08 * i)

# somebody comes in
snd("block/wooden_door/open1", 1.08, 0.95, 0.78, -0.8)
if CHEST:
    snd("random/chestclosed", 1.27, 0.4, 0.95, 0.3)
for i in range(5):
    snd("step/wood%d" % (1 + i), 1.3 + i * 0.24, 0.22, 0.9, -0.3)
snd("mob/cat/hiss1", 2.2, 0.55, 1.0, 0.2, 0.6)
# it burns, and then nothing is heard at all
fuse = tuned(load("random/fuse"), 1.0)[:int((HUSH - 2.05) * SR)]
fuse = fuse * np.linspace(0.7, 1.15, len(fuse))
fuse[-90:] *= np.linspace(1, 0, 90)
put(fuse, 2.05, 0.95, -0.2)

# it grows
for t, v, p in ((2.95, 0.75, 1.15), (3.3, 0.9, 1.0), (3.65, 1.0, 0.9), (4.02, 1.25, 0.76)):
    crack(t, v, p)
crack(4.36, 0.6, 1.35)
snd("mob/cat/purr2", 3.95, 1.0, 0.42, 0.1, 1.2)
snd("mob/warden/heartbeat_1", 3.42, 0.6, 0.85)
snd("mob/warden/heartbeat_2", 4.2, 0.8, 0.85)
snd("mob/warden/heartbeat_3", 4.98, 0.9, 0.9)
# something low that comes nearer
n = int(3.4 * SR)
now = np.arange(n) / SR
low = sum(np.sin(2 * np.pi * f * now + 2.2 * np.sin(2 * np.pi * 0.31 * now + f)) for f in (41, 43.7, 58.3, 82.9)) * 0.055
low *= np.interp(now, (0, 1.4, 3.02, 3.03, 3.4), (0, 0.5, 1.5, 0, 0))
put(low, 3.45, 1.0)
# two steps
for t in (4.78, 5.05):
    snd("step/wood3", t, 0.8, 0.5, 0.1)
    snd("dig/wood2", t, 0.45, 0.45, 0.1)
# it takes it, by the head and by the feet, and turns around
snd("mob/creeper/say1", 5.14, 0.9, 1.15, -0.1)
snd("dig/cloth1", 5.15, 0.9, 0.7)
snd("dig/grass2", 5.17, 0.7, 0.7)
snd("dig/cloth3", 5.45, 0.8, 0.8)
snd("step/wood5", 5.66, 0.5, 0.55)
snd("step/wood2", 5.9, 0.5, 0.55)
snd("mob/creeper/say3", 5.62, 0.8, 1.3)
snd("mob/creeper/say2", 6.05, 0.95, 1.5, most=0.45)
# it stretches
t = 5.95
while t < 6.46:
    snd("dig/cloth%d" % rng.integers(1, 5), t, 0.28 + 0.4 * (t - 5.95), 0.5 + 0.5 * (t - 5.95))
    snd("mob/warden/tendril_clicks_%d" % rng.integers(1, 7), t, 0.35 + 0.5 * (t - 5.95), 1.1 + (t - 5.95))
    t += 0.075 - 0.05 * (t - 5.95)
# and gives way
crack(6.5, 1.5, 0.85)
snd("mob/creeper/death", 6.5, 1.0, 1.1, most=0.7)
snd("dig/cloth2", 6.5, 1.3, 0.55)
snd("block/cobweb/break1", 6.5, 1.3, 0.6)
snd("item/shield/block3", 6.5, 0.6, 0.5)
snd("dig/sand1", 6.52, 0.9, 0.8)
snd("dig/sand3", 6.62, 0.5, 1.0)
for t in (6.98, 7.08, 7.2):
    snd("step/cloth%d" % rng.integers(1, 5), t, 0.35, 1.2, -0.2)
snd("mob/warden/heartbeat_4", 7.15, 0.7, 0.85)
snd("mob/cat/purr1", 7.0, 0.75, 0.45, 0.0, 1.0)

mix = fx[:int(LONG * SR)]
peak = np.abs(mix).max()
mix = np.tanh(mix * 1.1)
tail = int(0.05 * SR)
mix[-tail:] *= np.linspace(1, 0, tail)[:, None]
mix *= 0.94 / max(1e-9, np.abs(mix).max())
with wave.open(OUT, "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((mix * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
