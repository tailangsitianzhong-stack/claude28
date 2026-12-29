#!/usr/bin/env python3
"""
The sound of "Checkmate": the game's own noises at the moments of the chess scene (Play.java), and, if one is given, a track under the
end of it and all of the second half. The noises are read from the game's asset folder while this runs; neither they nor the track are
kept here.

  tools/film/checkmate_audio.py <asset folder with indexes/ and objects/> <out.wav> <length> [track from_in_track at]

`at` is the second of the film where the track sets in, `from_in_track` the second of the track heard there.
"""
import json
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
ASSETS, OUT, LONG = sys.argv[1], sys.argv[2], float(sys.argv[3])
rng = np.random.default_rng(7)
with open(os.path.join(ASSETS, "indexes", sorted(os.listdir(os.path.join(ASSETS, "indexes")))[-1])) as f:
    INDEX = json.load(f)["objects"]


def asset(name):
    h = INDEX[name]["hash"]
    return os.path.join(ASSETS, "objects", h[:2], h)


with open(asset("minecraft/sounds.json")) as f:
    EVENTS = json.load(f)
LOADED = {}


def decode(path, channels=1):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-vn", "-f", "f32le", "-ac", str(channels), "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(np.float64)
    return x if channels == 1 else x.reshape(-1, channels)


def load(path):
    if path not in LOADED:
        LOADED[path] = decode(asset("minecraft/sounds/%s.ogg" % path))
    return LOADED[path]


def names(event):
    out = []
    for s in EVENTS[event]["sounds"]:
        n = (s if isinstance(s, str) else s["name"]).replace("minecraft:", "")
        out += names(n) if not isinstance(s, str) and s.get("type") == "event" else [n]
    return out


fx = np.zeros((int((LONG + 4) * SR), 2))


def put(x, t, gain=1.0, pan=0.0):
    i = int(round(t * SR))
    n = min(len(x), len(fx) - i)
    if n <= 0:
        return
    left, right = np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)
    fx[i:i + n] += np.stack([x[:n] * left, x[:n] * right], 1) * 1.3 * gain


def hit(event, t, vol=1.0, pitch=1.0, pan=0.0, which=None):
    all_of = names(event)
    s = load(all_of[int(rng.integers(len(all_of))) if which is None else which % len(all_of)])
    pitch *= 1 + (rng.random() - 0.5) * 0.06
    put(np.interp(np.arange(0, len(s) - 1, pitch), np.arange(len(s)), s), t, vol, pan)


def lift(t, pan=0.0):
    hit("block.wooden_button.click_on", t, 0.55, 1.5, pan)


def down(t, much=1.0, pan=0.0):
    """A man of wood comes to stand."""
    hit("block.wood.place", t, 0.75 * much, 1.45, pan)
    hit("block.wood.hit", t + 0.01, 0.6 * much, 1.7, pan)


# queen takes rook
hit("entity.player.attack.weak", 0.40, 0.35, 1.1)
lift(0.41)
down(0.66, 1.0, -0.2)
down(1.02, 0.6, -0.5)
# and he lets the other know
for t in np.arange(1.12, 1.75, 1 / 5.6):
    hit("entity.player.attack.weak", t, 0.3, 1.05)
# the queen that is given
lift(1.85, 0.2)
down(2.69, 1.0, 0.25)
# for nothing?
lift(3.50, 0.3)
down(4.02, 1.1, 0.35)
hit("entity.item.pickup", 4.16, 0.8, 1.0, 0.2)
# look what I have
for i, t in enumerate(np.arange(4.42, 5.55, 0.25)):
    hit("entity.player.attack.sweep", t, 0.20, 1.35, 0.3 if i % 2 else -0.1)
hit("entity.experience_orb.pickup", 4.40, 0.4, 1.0, 0.2)
hit("entity.experience_orb.pickup", 4.62, 0.4, 1.3, 0.2)
# the knight
lift(5.70, 0.1)
hit("item.mace.smash_ground", 6.60, 1.2, 0.85)
hit("block.wood.break", 6.60, 0.9, 0.8)
down(6.60, 1.4)
for t in (6.76, 6.80, 6.85, 6.88, 6.93):
    hit("block.wood.hit", t, 0.35, 1.9, rng.uniform(-0.6, 0.6))
# no way out: his own heart
for t in (7.02, 7.32, 7.52, 7.72, 7.92):
    hit("entity.warden.heartbeat", t, 0.9, 1.15)
# the king falls, and she falls out of the hand
hit("block.wood.break", 8.46, 0.7, 1.35, 0.15)
down(8.47, 0.9, 0.15)
down(8.64, 0.4, 0.15)
down(8.62, 0.8, 0.45)
down(8.76, 0.5, 0.45)
down(8.95, 0.25, 0.45)
# the air before what comes
air = load(names("item.elytra.flying")[0])[SR:SR + int(1.0 * SR)].copy()
air *= np.linspace(0, 1, len(air)) ** 2.5
put(air, 9.15, 1.6)

mix = fx[:int(LONG * SR)].copy()
peak = np.abs(mix).max()
mix = np.tanh(mix / max(1.0, peak / 1.6))
mix *= 0.85 / max(1e-9, np.abs(mix).max())
mix[int((LONG - (15.5 - 5.4) * 0.6441 / 0.680) * SR):] = 0       # the second half is the track's alone
if len(sys.argv) > 4:
    track, start, at = sys.argv[4], float(sys.argv[5]), float(sys.argv[6])
    s = decode(track, 2)[int(start * SR):][:int((LONG - at) * SR)].copy()
    s *= np.minimum(1, np.arange(len(s)) / (0.15 * SR))[:, None]
    s *= np.minimum(1, (len(s) - np.arange(len(s))) / (0.35 * SR))[:, None]
    i = int(round(at * SR))
    mix *= 0.8
    mix[i:i + len(s)] += s * 0.82
    over = np.abs(mix) > 0.9
    mix[over] = np.sign(mix[over]) * (0.9 + 0.09 * np.tanh((np.abs(mix[over]) - 0.9) / 0.09))
with wave.open(OUT, "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((np.clip(mix, -1, 1) * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
