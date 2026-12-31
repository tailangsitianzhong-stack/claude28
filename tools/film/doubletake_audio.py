#!/usr/bin/env python3
"""
The sound of "Double Take": the game's own noises at the moments of the film, with no tune under them (Play.java). The noises are read from
the game's asset folder while this runs and are not kept here.

  tools/film/doubletake_audio.py <asset folder with indexes/ and objects/> <out.wav>
"""
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 10.4
ASSETS, OUT = sys.argv[1], sys.argv[2]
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


# the moments of Play.java
HIT, DOWN, TURNS, SEES, AWAY, AGAIN, SEEN, TAP, LANDS, ASIDE = 1.1, 2.15, 3.2, 3.5, 4.0, 4.75, 6.55, 7.2, 8.2, 8.85


def groan(t, vol, pitch=1.0, pan=0.0, which=None):
    snd("mob/zombie/say%d" % (which or rng.integers(1, 4)), t, vol, pitch, pan)


def until(t):
    """All that has been put so far stops there."""
    i = int(t * SR)
    n = int(0.03 * SR)
    fx[i - n:i] *= np.linspace(1, 0, n)[:, None]
    fx[i:] = 0


def step(t, vol, pitch=1.0, pan=0.0):
    snd("step/grass%d" % rng.integers(1, 7), t, vol, pitch, pan)


# they wait down there
for t, v, p, pan, which in ((0.0, 0.85, 1.0, -0.3, 1), (0.62, 0.6, 0.92, 0.4, 2), (1.2, 0.6, 1.08, -0.5, 3), (1.75, 0.55, 0.97, 0.3, 1), (2.2, 0.75, 1.05, -0.2, 2), (2.6, 0.8, 0.95, 0.35, 3), (2.95, 0.8, 1.1, -0.3, 1)):
    groan(t, v, p, pan, which)
# and somebody has no idea
snd("mob/villager/idle1", 0.25, 1.1, 1.0)
snd("entity/player/attack/knockback1", HIT + 0.03, 0.75)
snd("entity/player/attack/strong2", HIT + 0.03, 0.55)
snd("mob/villager/hit1", HIT + 0.05, 1.25, 1.0)
for i, t in enumerate((1.4, 1.65, 1.88)):
    step(t, 0.25, 1.0, 0.1 * (-1) ** i)
snd("damage/fallsmall", DOWN, 0.6, 1.0)
snd("dig/grass2", DOWN, 0.4)
snd("mob/villager/hit3", DOWN + 0.02, 0.75, 1.0)
snd("mob/villager/hit2", 2.5, 0.8, 1.02)
snd("damage/hit2", 2.5, 0.45)
snd("mob/villager/hit4", 3.0, 0.8, 1.0)
snd("damage/hit1", 3.0, 0.45)
# their knees, very pleased
for t in (2.12, 2.24, 2.36, 2.48, 2.6, 2.72, 2.84, 2.95):
    snd("step/cloth%d" % rng.integers(1, 5), t, 0.22, 1.35)

# nothing at all
until(SEES)

# the hop, and the feet are back on the ground
step(AWAY - 0.12, 0.3, 1.2)
step(AWAY + 0.48, 0.55, 0.95)
snd("dig/grass1", AWAY + 0.48, 0.25, 0.9)
# one hears only a little wind while they look again
n = int((TAP - 4.55) * SR)
hiss = np.convolve(rng.standard_normal(n + 400), np.ones(90) / 90, "same")[:n]
hiss *= np.interp(np.arange(n) / SR, (0, 0.8, 2.0, TAP - 4.55), (0, 0.13, 0.13, 0.05))
put(hiss, 4.55, 1.0)

# it is only a tap
snd("mob/irongolem/hit2", TAP, 0.75, 1.5)
snd("random/anvil_land", TAP, 0.1, 1.9, most=0.35)
snd("damage/hit1", TAP + 0.02, 0.75)
# and down
long = LANDS - TAP - 0.1
fall = tuned(load("item/elytra/elytra_loop")[int(1.0 * SR):], 1.25)[:int(long * SR)]
put(fall * np.linspace(0.02, 1, len(fall)) ** 1.2 * 2.2, TAP + 0.1)
for t in (TAP + 0.5, TAP + 0.88):
    snd("mob/irongolem/walk%d" % rng.integers(1, 5), t, 0.4, 0.95, -0.1)
snd("damage/fallbig", LANDS, 1.1)
snd("dig/grass3", LANDS, 0.6, 0.85)
snd("damage/hit3", LANDS + 0.01, 0.8)
# they are not alone there
groan(LANDS + 0.35, 0.4, 0.95, 0.5, 2)
snd("mob/zombie_villager/say1", ASIDE - 0.25, 1.15, 0.95, -0.5)
for i in range(5):
    snd("mob/zombie/step%d" % (1 + i), ASIDE + 0.3 + 0.27 * i, 0.22, 1.0, 0.6 - 0.05 * i)
groan(ASIDE + 0.55, 0.45, 1.05, 0.6, 3)
snd("mob/zombie_villager/say3", 9.72, 1.3, 0.9, 0.0)

mix = fx[:int(LONG * SR)]
peak = np.abs(mix).max()
mix = np.tanh(mix * 1.7)
tail = int(0.05 * SR)
mix[-tail:] *= np.linspace(1, 0, tail)[:, None]
mix *= 0.94 / max(1e-9, np.abs(mix).max())
with wave.open(OUT, "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((mix * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
