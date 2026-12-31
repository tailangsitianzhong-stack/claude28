#!/usr/bin/env python3
"""
The sound of "Double Take": the game's own noises at the moments of the film, with no tune under them (Play.java). The noises are read from
the game's asset folder while this runs and are not kept here.

  tools/film/doubletake_audio.py <asset folder with indexes/ and objects/> <out.wav> <lines.txt of the filming> <73622.mp3 or 784964.mp3>

The creaking while they turn is a real hinge, stretched to how fast the head goes round in the pictures (lines.txt).
"""
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 17.15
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
HIT, FALLS, LEAVES, SEES, AWAY, CREEPS, TAP = 2.05, 3.25, 5.45, 6.05, 7.25, 9.05, 14.45
LANDS = TAP + 1.05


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


# they are down there, and have not seen anybody yet
for t, v, p, pan, which in ((0.0, 0.8, 1.0, -0.3, 1), (0.75, 0.6, 0.92, 0.4, 2), (1.5, 0.55, 1.08, -0.5, 3), (2.4, 0.6, 0.97, 0.3, 1), (2.95, 0.7, 1.05, -0.2, 2), (3.4, 0.75, 0.95, 0.35, 3), (3.95, 0.8, 1.0, -0.3, 1), (4.5, 0.75, 1.07, 0.2, 2), (5.0, 0.75, 0.95, 0.35, 3), (5.5, 0.75, 1.0, -0.3, 1), (5.95, 0.75, 1.06, 0.1, 2)):
    groan(t, v, p, pan, which)
step(0.03, 0.4, 1.0, -0.1)
snd("mob/villager/idle1", 1.0, 1.15, 1.0)
step(HIT - 0.1, 0.4, 1.0, 0.1)
snd("entity/player/attack/knockback1", HIT + 0.03, 0.75)
snd("entity/player/attack/strong2", HIT + 0.03, 0.55)
snd("mob/villager/hit1", HIT + 0.05, 1.25, 1.0)
step(HIT + 0.13, 0.4, 1.0, -0.1)
# down he is, and they are on their way already
snd("damage/fallbig", FALLS, 0.6, 1.0)
snd("dig/grass2", FALLS, 0.35)
snd("mob/villager/hit3", FALLS + 0.02, 0.85, 1.0)
snd("mob/villager/hit2", FALLS + 0.62, 0.8, 1.0)
snd("mob/villager/hit4", FALLS + 1.18, 0.8, 1.0)
snd("mob/villager/hit1", FALLS + 1.74, 0.75, 1.0)

# nothing at all
until(SEES + 0.14)
# but what comes nearer behind
snd("mob/irongolem/walk3", AWAY + 1.2, 0.8, 0.9, 0.0)
# one hears only a little wind while they look again
n = int((TAP - CREEPS) * SR)
hiss = np.convolve(rng.standard_normal(n + 400), np.ones(90) / 90, "same")[:n]
hiss *= np.interp(np.arange(n) / SR, (0, 0.8, 4.2, TAP - CREEPS), (0, 0.13, 0.13, 0.03))
put(hiss, CREEPS, 1.0)



# real hinges, both given to everybody (CC0) at freesound.org: "Squeeky Door @ 44,100" by daytripper (73622) and "Squeaky Door" by
# apintofmild (784964). From when to when each of the six pulls takes its creak out of them. They are read here and not kept here.
HINGES = {
    "73622": ((0.12, 0.66), (0.66, 1.2), (4.95, 5.8), (1.2, 2.0), (6.4, 6.95), (0.3, 1.35)),
    "784964": ((16.62, 17.12), (13.02, 13.5), (4.85, 5.56), (2.4, 3.1), (13.5, 13.93), (4.95, 5.9)),
}


def creaks(lines, hinge, pieces, start, end):
    """The hinge goes as the head goes: a creak for each pull, higher and louder the faster it turns, and nothing while it stands still."""
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", hinge, "-af", "highpass=f=380:p=2,highpass=f=380:p=2", "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                         capture_output=True, check=True).stdout
    raw = np.frombuffer(raw, np.float32).astype(np.float64)
    rows = [json.loads(line.split(" ", 1)[1]) for line in open(lines) if line.strip()]
    t, one = np.unique([r["t"] for r in rows], return_index=True)
    yaw = np.degrees(np.unwrap(np.radians([r["yaw"] for r in rows])))[one]
    at = np.arange(int(start * SR), int(end * SR)) / SR
    speed = np.interp(at, t, np.abs(np.gradient(yaw, t)))
    out = np.zeros(len(at))
    turns = np.flatnonzero(np.diff(np.concatenate([[0], speed > 5, [0]])))
    turns = [(a, b) for a, b in zip(turns[::2], turns[1::2]) if b - a > 0.15 * SR]
    assert len(turns) == len(pieces), turns
    for (a, b), (first, last) in zip(turns, pieces):
        v = speed[a:b]
        # mostly by the clock: a hinge has its own way up and down, and by the angle alone it would whistle
        far = 0.87 * np.linspace(0, 1, b - a) + 0.13 * np.cumsum(v) / v.sum()
        x = np.interp((first + (last - first) * far) * SR, np.arange(len(raw)), raw)
        # the recording has its own ups and downs; most of them go
        power = np.sqrt(np.convolve(x ** 2, np.ones(4800) / 4800, "same")) + 1e-6
        x = x * (np.median(power) / power) ** 0.7 * (v / v.max()) ** 0.35
        n = int(0.012 * SR)
        x[:n] *= np.linspace(0, 1, n)
        x[-n:] *= np.linspace(1, 0, n)
        out[a:b] = x / np.sqrt((x ** 2).mean())
        print("creak %.2f-%.2f s, %.2f times as fast" % (at[a], at[b - 1], (last - first) * SR / (b - a)))
    return out


if len(sys.argv) > 4:
    put(creaks(sys.argv[3], sys.argv[4], HINGES[os.path.basename(sys.argv[4]).split(".")[0]], CREEPS - 0.1, CREEPS + 4.8), CREEPS - 0.1, 0.062)

# it is only a tap
snd("mob/irongolem/hit2", TAP, 0.75, 1.5)
snd("random/anvil_land", TAP, 0.1, 1.9, most=0.35)
snd("damage/hit1", TAP + 0.02, 0.75)
# and down
long = LANDS - TAP - 0.1
fall = tuned(load("item/elytra/elytra_loop")[int(1.0 * SR):], 1.25)[:int(long * SR)]
put(fall * np.linspace(0.02, 1, len(fall)) ** 1.2 * 2.2, TAP + 0.1)
groan(TAP + 0.6, 0.5, 1.0, -0.4, 2)
snd("damage/fallbig", LANDS, 1.1)
snd("dig/grass3", LANDS, 0.6, 0.85)
snd("damage/hit3", LANDS + 0.01, 0.8)
# all of them want to say hello
groan(LANDS + 0.3, 0.7, 0.95, 0.5, 3)
snd("mob/zombie_villager/say1", LANDS + 0.65, 1.3, 0.95, 0.0)
groan(LANDS + 1.05, 0.8, 1.06, -0.5, 1)
for i in range(4):
    snd("mob/zombie/step%d" % (1 + i), LANDS + 0.35 + 0.28 * i, 0.3, 1.0, 0.5 - 0.3 * i)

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
