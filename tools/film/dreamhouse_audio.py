#!/usr/bin/env python3
"""
The sound of "Dream House": the game's own noises at the moments of the film, with no tune under them (Play.java). The noises are read from
the game's asset folder while this runs and are not kept here.

  tools/film/dreamhouse_audio.py <asset folder with indexes/ and objects/> <out.wav> [boom [last]]

The boom is a sound of one's own, struck when the house lies, when the dirt hut is looked at and when that lies too; the last
one is struck when the other bows at the very end. Neither is kept here.
"""
import json
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 34.6
rng = np.random.default_rng(11)

# ---------------------------------------------------------------- the game's noises
ASSETS = sys.argv[1]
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


fx = np.zeros((int((LONG + 4) * SR), 2))


def put(bus, x, t, gain=1.0, pan=0.0):
    i = int(round(t * SR))
    if i < 0:
        x, i = x[-i:], 0
    n = min(len(x), len(bus) - i)
    if n <= 0:
        return
    if x.ndim == 1:
        left, right = np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)
        x = np.stack([x * left, x * right], 1) * 1.3
    bus[i:i + n] += x[:n] * gain


def pick(event, which=None):
    sounds = EVENTS[event]["sounds"]
    names = [s if isinstance(s, str) else s["name"] for s in sounds]
    names = [n.replace("minecraft:", "") for n in names]
    return names[int(rng.integers(len(names))) if which is None else which % len(names)]


def hit(event, t, vol=1.0, pitch=1.0, pan=0.0, which=None, jitter=0.06):
    s = load(pick(event, which))
    pitch *= 1 + (rng.random() - 0.5) * jitter
    at = np.arange(0, len(s) - 1, pitch)
    put(fx, np.interp(at, np.arange(len(s)), s), t, vol, pan)


def loop(event, a, b, vol, fade=0.6, pitch=1.0, pan=0.0):
    s = load(pick(event, 0))
    if pitch != 1.0:
        at = np.arange(0, len(s) - 1, pitch)
        s = np.interp(at, np.arange(len(s)), s)
    n = int((b - a) * SR)
    out = np.zeros(n)
    over = int(0.25 * SR)
    ramp = np.ones(len(s))
    ramp[:over] = np.linspace(0, 1, over)
    ramp[-over:] = np.linspace(1, 0, over)
    start = 0
    while start < n:
        m = min(len(s), n - start)
        out[start:start + m] += (s * ramp)[:m]
        start += len(s) - over
    env = np.minimum(1, np.arange(n) / (fade * SR)) * np.minimum(1, (n - np.arange(n)) / (fade * SR))
    put(fx, out * env, a, vol, pan)


# when a foot comes down (seconds), on what, how near (1 = one's own), and whether after a jump; taken from how the two move in the film
STEPS = [(2.95, 'g', 1.0, 0), (3.1, 'g', 0.79, 0), (3.35, 'g', 1.0, 0), (3.9, 'g', 0.71, 1), (4.55, 'g', 0.71, 1), (5.3, 'g', 0.71, 1), (5.35, 'g', 1.0, 0),
(5.7, 'g', 1.0, 0), (6.0, 'g', 1.0, 0), (6.3, 'g', 1.0, 0), (6.45, 'g', 0.36, 0), (6.6, 'g', 1.0, 0), (6.75, 'g', 0.21, 0), (6.9, 's', 1.0, 0), (7.05,
'g', 0.08, 0), (7.2, 's', 1.0, 0), (7.35, 'g', 0, 0), (7.5, 's', 1.0, 0), (7.65, 'g', 0, 0), (7.8, 's', 1.0, 0), (7.95, 'g', 0, 0), (8.1, 's', 1.0,
0), (8.25, 'g', 0, 0), (8.4, 's', 1.0, 0), (8.95, 's', 1.0, 0), (9.25, 's', 1.0, 0), (9.55, 's', 1.0, 0), (9.9, 's', 1.0, 0), (10.2, 'd', 1.0, 0),
(10.5, 'g', 1.0, 0), (12.1, 's', 0, 1), (13.15, 'g', 1.0, 1), (13.2, 's', 0, 1), (13.4, 'g', 1.0, 0), (14.15, 'g', 1.0, 1), (14.25, 's', 0, 0), (14.3,
'g', 1.0, 0), (14.55, 's', 0.04, 0), (14.6, 'g', 1.0, 0), (14.85, 's', 0.21, 0), (14.9, 'g', 1.0, 0), (16.2, 's', 1.0, 1), (16.3, 's', 1.0, 0), (16.6,
's', 1.0, 0)]
GROUND = {"g": "block.grass.step", "s": "block.stone.step", "c": "block.wool.step", "d": "block.gravel.step"}

for t, what, near, landed in STEPS:
    hit(GROUND[what], t, (0.6 if landed else 0.36) * near, 0.95 if near == 1 else 1.0, 0.0 if near == 1 else 0.2)

LIES = 24.77          # the front of the house lies
CREAKS, FALLS, AGAIN = 21.95, 22.95, 30.4

# ---------------------------------------------------------------- the greeting: both hit the button (the game itself is silent on a miss)
for t in (0.02, 0.13, 0.3, 0.5, 0.67, 0.87, 1.01, 1.19, 1.33, 1.54, 1.74, 1.93, 3.94, 4.14, 4.31, 4.47, 4.69, 4.89):
    hit("entity.player.attack.weak", t, 0.3, 1.05)
for t in (0.0, 0.14, 0.32, 0.51, 0.7, 0.87, 1.08, 1.24, 1.46, 1.67, 1.84, 2.05, 2.23, 2.8, 3.04, 3.27, 3.7, 3.87, 4.07, 4.27, 4.43, 4.58,
          4.79, 4.98, 5.16, 5.34, 5.5):
    hit("entity.player.attack.weak", t, 0.16, 0.9, 0.25)

# ---------------------------------------------------------------- going in: the cave lets itself be heard, until the dark
low = load(pick("ambient.cave", 2))[:int(1.9 * SR)].copy()
low *= np.minimum(1, np.minimum(np.arange(len(low)) / (0.4 * SR), (len(low) - np.arange(len(low))) / (0.5 * SR)))
put(fx, low, 6.9, 0.3)

# ---------------------------------------------------------------- the chicken comes down and flaps
for t, vol in ((18.25, 0.25), (18.65, 0.3), (19.05, 0.35), (19.45, 0.42), (19.85, 0.5), (20.25, 0.6), (20.6, 0.65)):
    hit("entity.parrot.fly", t, vol, 1.1, -0.1)
hit("entity.chicken.ambient", 18.45, 0.35, 1.0, -0.2)
hit("entity.chicken.ambient", 20.05, 0.6, 1.05)
hit("entity.chicken.step", 21.0, 0.6)
hit("entity.chicken.ambient", 21.35, 0.8)
for t in (21.45, 21.6, 21.75):
    hit("entity.parrot.fly", t, 1.0, 1.25)

# ---------------------------------------------------------------- it gives way
for t, much in ((CREAKS, 0.7), (CREAKS + 0.5, 0.85), (CREAKS + 0.75, 1.0)):
    hit("entity.creaking.sway", t, much, 0.55)
    hit("block.wooden_door.open", t + 0.02, much * 0.8, 0.5)
    hit("block.bamboo_wood.break", t + 0.05, much * 0.7, 0.55, 0.3)
for t in np.arange(CREAKS + 0.1, FALLS + 0.6, 0.13):
    hit("block.wood.break", t + rng.random() * 0.08, 0.15 + 0.2 * rng.random(), 0.5 + 0.3 * rng.random(), rng.uniform(-0.7, 0.7))
# it comes: the air before it, louder and louder
air = load(pick("item.elytra.flying", 0))
part = air[SR:SR + int((LIES - FALLS) * SR)].copy()
part *= np.linspace(0, 1, len(part)) ** 2
put(fx, part, FALLS, 2.2)
hit("entity.creaking.sway", FALLS + 0.55, 0.8, 0.5, -0.2)
hit("block.wooden_door.open", FALLS + 1.1, 0.7, 0.5, 0.3)

# ---------------------------------------------------------------- it lies
hit("block.glass.break", LIES - 0.1, 1.0, 1.0, -0.2)
hit("block.glass.break", LIES - 0.06, 0.8, 0.85, 0.25)
hit("item.mace.smash_ground_heavy", LIES, 1.5, 0.75)
hit("entity.generic.explode", LIES, 0.8, 0.55)
for i in range(26):
    at = LIES + rng.random() ** 2 * 0.55
    hit("block.wood.break" if i % 3 else "block.stone.break", at, 0.55 * (1 - (at - LIES)), 0.55 + 0.4 * rng.random(), rng.uniform(-0.9, 0.9))
for t in (LIES + 0.12, LIES + 0.3, LIES + 0.5, LIES + 0.66):
    hit("entity.parrot.fly", t, 0.7, 1.2, -0.3)
hit("entity.chicken.hurt", LIES + 0.18, 0.55, 1.05, -0.2)
hit("entity.chicken.step", LIES + 0.95, 0.5)

# ---------------------------------------------------------------- what one then sees
hit("entity.chicken.ambient", 26.55, 0.55, 1.0, -0.25)
hit("entity.chicken.ambient", 29.2, 0.6, 0.95, -0.25)
for t in (AGAIN, AGAIN + 0.15, AGAIN + 0.3):
    hit("entity.parrot.fly", t, 1.0, 1.25, -0.2)
hit("entity.chicken.ambient", AGAIN + 0.05, 0.6, 1.05, -0.2)
hit("block.bamboo_wood.break", AGAIN + 0.75, 0.7, 0.6)
hit("entity.creaking.sway", AGAIN + 0.8, 0.5, 0.8)
for i, t in enumerate((31.75, 31.85, 31.91, 31.99, 32.02)):
    hit("block.rooted_dirt.break" if i % 2 else "block.gravel.break", t, 0.8 if i == 0 else 0.55, 0.8, (-0.3, 0.3, -0.15, 0.15, 0.0)[i])
hit("block.wood.break", 31.78, 0.5, 0.8)
if len(sys.argv) <= 4:                                   # else the last word is somebody else's
    hit("entity.chicken.ambient", 34.0, 0.7, 1.1, -0.2)

# ---------------------------------------------------------------- the mix
mix = fx[:int(LONG * SR)] * 0.95
peak = np.abs(mix).max()
mix = np.tanh(mix / max(1.0, peak / 1.6))
tail = int(0.25 * SR)
mix[-tail:] *= np.linspace(1, 0, tail)[:, None]
mix *= 0.93 / max(1e-9, np.abs(mix).max())
def own(path):
    """A sound of one's own, from its first blow on."""
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-vn", "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(np.float64).reshape(-1, 2).copy()
    x = x[int(np.argmax(np.abs(x).max(1) > 0.1 * np.abs(x).max())):]                   # no silence before it
    x *= np.minimum(1, (len(x) - np.arange(len(x))) / (0.12 * SR))[:, None]
    return x * (0.9 / np.abs(x).max())


if len(sys.argv) > 3:
    # what is struck, when, and how long the game steps back for it
    struck = [(own(sys.argv[3]), t, 1.3) for t in (LIES, 26.8, 31.75)]
    if len(sys.argv) > 4:
        struck.append((own(sys.argv[4]), 33.9, 0.55))
    under = np.ones(len(mix))
    now = np.arange(len(mix)) / SR
    for _, t, long in struck:
        under = np.minimum(under, 1 - 0.65 * np.clip(np.minimum((now - t + 0.03) / 0.03, (t + long - now) / min(0.4, long / 2)), 0, 1))
    mix *= under[:, None]
    for sound, t, _ in struck:
        put(mix, sound, t)
    mix = np.clip(mix, -1, 1)
with wave.open(sys.argv[2], "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((mix * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
