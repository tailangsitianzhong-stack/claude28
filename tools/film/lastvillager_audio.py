#!/usr/bin/env python3
"""
The sound of "The Last Villager": a tune of our own, and on top of it the game's own noises at the moments of the film
(Raid.java, Vow.java, Duel.java). The noises are read from the game's asset folder while this runs and are not kept here.

  tools/film/lastvillager_audio.py <asset folder with indexes/ and objects/> <out.wav>
"""
import json
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 67.0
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


def steps(a, b, every, vol=0.18, event="block.grass.step", pan=0.0, pitch=0.9):
    t = a
    while t < b:
        hit(event, t + (rng.random() - 0.5) * 0.02, vol, pitch, pan)
        t += every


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


# ---------------------------------------------------------------- the raid, 0-22
loop("block.fire.ambient", 0.0, 4.4, 1.1, fade=0.08, pitch=0.9)
hit("entity.villager.hurt", 0.12, 0.28, 0.95, 0.6)                 # far away, outside
hit("entity.villager.hurt", 0.62, 0.2, 1.2, -0.6)
loop("block.fire.ambient", 4.4, 22.0, 0.55, pitch=1.0, pan=0.15)
hit("entity.generic.explode", 1.1, 0.42, 0.55)                     # behind walls
hit("entity.villager.hurt", 1.22, 0.55, 1.15)
hit("entity.villager.ambient", 2.45, 0.4, 1.2)
hit("block.wooden_door.open", 3.72, 0.8)
for t, pan in [(3.4, -0.3), (3.9, -0.3), (4.7, 0.2), (5.78, 0.2), (6.12, 0.2), (7.02, -0.2), (8.32, -0.2), (8.66, -0.2), (10.4, 0.1)]:
    hit("block.crop.break", t, 0.6, 0.9, pan)
    hit("block.grass.break", t + 0.02, 0.35, 1.0, pan)
for t in (5.78, 6.12, 8.32, 8.66):
    hit("entity.player.attack.sweep", t, 0.65, 1.0, 0.1)
for t in (4.12, 6.42):
    hit("block.grass.step", t, 0.4, 0.8)
    hit("block.grass.step", t + 0.45, 0.45, 0.7)
steps(3.4, 4.0, 0.27, 0.2, pan=-0.2)
steps(4.0, 5.3, 0.3, 0.2)
steps(10.0, 10.55, 0.24, 0.22)
hit("entity.villager.ambient", 4.55, 0.45, 1.3, -0.4)
steps(4.75, 7.2, 0.3, 0.1, pan=-0.5)
hit("entity.generic.explode", 7.2, 1.0, 0.95, -0.2)
hit("entity.generic.explode", 7.32, 0.7, 0.8, 0.15)
for t in (8.75, 9.0, 9.22):
    hit("entity.villager.no", t, 0.55, 1.1, -0.15)
hit("entity.player.attack.crit", 9.5, 0.75)
hit("entity.villager.death", 9.52, 0.75, 1.0, -0.15)
hit("entity.generic.big_fall", 10.3, 0.3, 1.0, -0.2)
hit("entity.item.pickup", 10.52, 0.2, 0.5)
steps(10.3, 10.85, 0.28, 0.2, pan=0.1)
hit("item.flintandsteel.use", 10.98, 0.85, 0.95)
hit("item.flintandsteel.use", 11.2, 0.9, 1.05)
hit("item.firecharge.use", 11.45, 0.35, 0.9)
loop("block.fire.ambient", 11.3, 13.0, 0.55, 0.3, 1.1)
hit("block.wooden_door.open", 11.75, 0.8, 1.0, 0.25)
hit("entity.villager.hurt", 11.9, 0.55, 1.1, 0.3)
hit("entity.villager.hurt", 12.22, 0.5, 1.25, 0.35)
steps(11.8, 12.9, 0.17, 0.16, pan=0.35)
# the golem and the pillar
for t in (12.95, 13.4, 13.85, 14.2):
    hit("entity.iron_golem.step", t, 0.55, 1.0, -0.35)
for t in (13.4, 13.91, 14.46):
    hit("block.stone.place", t, 0.8, 0.85)
hit("entity.iron_golem.attack", 14.3, 0.8, 1.0, -0.2)
for i, t in enumerate((14.9, 15.34, 15.95, 16.38, 16.95)):
    hit("entity.player.attack.strong" if i % 2 == 0 else "entity.player.attack.crit", t, 0.65)
    hit("entity.iron_golem.hurt", t + 0.02, 0.7, 1.0, -0.15, which=i)
hit("entity.iron_golem.death", 17.95, 0.9, 1.0, -0.15)
hit("entity.item.pickup", 18.1, 0.25, 0.7)
# teabag: two soft taps each time
for t in np.arange(17.3, 18.5, 0.27):
    hit("block.stone.hit", t + 0.05, 0.25, 0.8)
hit("entity.villager.ambient", 19.3, 0.35, 0.85, -0.1)
steps(19.7, 20.6, 0.24, 0.25, pan=0.2)
hit("entity.villager.hurt", 20.1, 0.4, 1.3, 0.3)
hit("entity.player.attack.sweep", 20.65, 0.7)
hit("entity.player.attack.strong", 20.65, 0.7)
hit("entity.villager.death", 20.68, 0.75, 1.1, 0.1)
steps(21.62, 22.0, 0.19, 0.2)

# ---------------------------------------------------------------- burning down and the oath, 22-31.8
loop("block.fire.ambient", 21.9, 24.6, 0.85, 0.2, 1.0)
for t in np.arange(22.7, 24.5, 0.17):
    hit("block.wood.break", t + rng.random() * 0.1, 0.2 + 0.25 * rng.random(), 0.6 + 0.35 * rng.random(), rng.uniform(-0.6, 0.6))
for t in (24.45, 24.6):
    hit("block.fire.extinguish", t, 0.22, 0.8)
steps(24.8, 25.9, 0.42, 0.2, pitch=0.75)
for t in (26.3, 26.65, 26.95):
    hit("entity.villager.ambient", t, 0.45, 0.75)
hit("block.wood.break", 27.3, 0.85, 1.4)
hit("entity.player.attack.crit", 27.3, 0.55, 1.2)
hit("entity.villager.yes", 27.7, 0.3, 0.9)
hit("entity.item.pickup", 28.8, 0.5, 1.0)
hit("entity.item.pickup", 28.92, 0.4, 1.25)
hit("entity.player.attack.sweep", 29.6, 0.3, 0.7)
hit("entity.villager.no", 31.05, 0.65, 0.65)

# ---------------------------------------------------------------- what is needed, 31.8-38.4
for i, t in enumerate((32.12, 32.54, 32.96, 33.36)):
    hit("block.stone.hit", t, 0.85, 0.75)
    hit("block.stone.break", t + 0.01, 0.35, 1.1)
hit("block.stone.break", 33.78, 1.0, 0.8)
hit("entity.item.pickup", 34.2, 0.45, 1.0)
loop("block.fire.ambient", 34.3, 35.6, 0.3, 0.2, 0.7, -0.3)
for t in (34.4, 34.75, 35.2):
    hit("block.furnace.fire_crackle", t, 0.8, 1.0, -0.2)
hit("entity.item.pickup", 35.05, 0.55, 0.9)
for i, t in enumerate((35.86, 36.42, 36.98, 37.21)):
    hit("item.armor.equip_iron", t, 1.0, 1.0, 0.0, which=i)
hit("block.anvil.place", 36.42, 0.18, 1.5)
hit("entity.player.attack.sweep", 37.75, 0.85, 0.85)

# ---------------------------------------------------------------- what is hard, 38.4-49
for t in np.arange(38.4, 40.3, 0.5):
    hit("weather.rain", t, 0.55, 1.0, rng.uniform(-0.4, 0.4))
loop("weather.rain", 38.35, 40.45, 0.5, 0.15)
for t in (38.62, 39.2, 39.82):
    hit("entity.villager.hurt", t, 0.32, 0.75)
steps(40.45, 42.15, 0.27, 0.45, pan=0.0, pitch=0.8)
hit("entity.villager.ambient", 41.1, 0.4, 0.8)
for i, t in enumerate((42.62, 42.98, 43.34)):
    hit("entity.player.attack.sweep", t, 0.45, 1.15)
    hit("block.grass.break", t + 0.01, 0.8, 0.85)
hit("entity.player.attack.strong", 44.3, 0.9, 0.9)
hit("entity.player.attack.crit", 44.31, 0.8)
hit("block.wood.break", 44.32, 0.7, 0.8)
hit("entity.item.pickup", 44.55, 0.55, 0.5)
t = 45.3
while t < 46.8:
    hit("entity.player.attack.sweep", t, 0.55, 1.05)
    t += 0.42
for t in (46.9, 47.0):
    hit("item.armor.equip_iron", t, 0.3, 0.9)
hit("entity.villager.ambient", 47.55, 0.5, 0.65)
hit("entity.villager.no", 47.85, 0.55, 0.75)
steps(48.05, 49.0, 0.36, 0.35, pan=0.1, pitch=0.75)

# ---------------------------------------------------------------- the night, 49-61.95
steps(49.05, 50.45, 0.38, 0.28, pan=0.45, pitch=0.75)
steps(51.45, 51.85, 0.25, 0.3, pan=0.3)
hit("entity.player.attack.sweep", 52.25, 0.75, 0.75)
hit("entity.villager.no", 53.4, 1.0, 0.62)
hit("entity.villager.hurt", 53.45, 0.9, 0.55)
hit("entity.villager.ambient", 53.65, 0.6, 0.5)
loop("block.fire.ambient", 54.2, 55.4, 0.22, 0.15, 0.7, -0.4)
hit("block.furnace.fire_crackle", 54.3, 0.5, 1.0, -0.3)
hit("entity.generic.eat", 54.5, 0.2, 0.9, -0.2)
hit("block.wooden_door.open", 55.6, 1.0, 1.0)
steps(55.75, 56.6, 0.32, 0.3, event="block.grass.step", pan=0.05)
hit("entity.villager.no", 58.15, 0.95, 0.68)
hit("entity.villager.hurt", 58.55, 0.8, 0.55)
hit("entity.villager.no", 59.25, 0.9, 0.62)
hit("entity.villager.hurt", 60.2, 0.85, 0.55)
steps(58.15, 61.0, 0.23, 0.45, pitch=0.82)
hit("item.armor.equip_iron", 58.7, 0.35, 0.9)
hit("item.armor.equip_iron", 59.9, 0.35, 0.9)
hit("entity.wind_charge.throw", 60.56, 0.85, 0.9)
hit("entity.wind_charge.wind_burst", 60.76, 1.0, 1.0)
hit("entity.player.attack.sweep", 61.1, 0.9, 0.85)
hit("entity.villager.ambient", 61.45, 0.75, 1.35)

# ---------------------------------------------------------------- the end, 61.95-67
hit("item.mace.smash_ground_heavy", 61.95, 1.6, 1.0)
hit("entity.generic.explode", 61.95, 0.55, 0.55)
hit("entity.player.attack.crit", 61.95, 1.0)
hit("entity.villager.death", 62.0, 1.0, 0.95)
hit("entity.generic.big_fall", 62.08, 0.9, 0.8)
hit("entity.item.pickup", 62.98, 0.6, 0.55)
hit("item.armor.equip_iron", 63.05, 0.4, 0.8)
for t in (63.72, 63.98, 64.24, 64.5, 64.76):
    hit("entity.generic.eat", t, 0.75, 1.0)
hit("entity.player.burp", 65.08, 0.7, 1.0)
steps(65.2, 66.25, 0.34, 0.25, pan=-0.05)
hit("block.wooden_door.close", 66.45, 1.0)


# ---------------------------------------------------------------- our own tune
music = np.zeros((len(fx), 2))


def hz(m):
    return 440 * 2 ** ((m - 69) / 12)


def band(x, lo=None, hi=None):
    X = np.fft.rfft(x, axis=0)
    f = np.fft.rfftfreq(len(x), 1 / SR) + 1e-6
    g = np.ones_like(f)
    if hi:
        g /= np.sqrt(1 + (f / hi) ** 6)
    if lo:
        g /= np.sqrt(1 + (lo / f) ** 6)
    return np.fft.irfft(X * (g[:, None] if x.ndim > 1 else g), len(x), axis=0)


def ends(x, a=0.004, r=0.03):
    n = len(x)
    e = np.minimum(1, np.arange(n) / max(1, a * SR)) * np.minimum(1, (n - np.arange(n)) / max(1, r * SR))
    return x * (e[:, None] if x.ndim > 1 else e)


def wave_(m, d, harmonics, fall=0.0, detune=0.0, vib=0.0):
    n = int(d * SR)
    t = np.arange(n) / SR
    f = hz(m) * (1 + vib * np.sin(2 * np.pi * 5.3 * t) * np.clip(t * 3 - 0.5, 0, 1))
    ph = 2 * np.pi * np.cumsum(f) / SR if vib else 2 * np.pi * hz(m) * t
    x = np.zeros(n)
    for k, a in harmonics:
        if k * hz(m) < 9000:
            x += a * np.sin(k * ph) * np.exp(-t * fall * k ** 0.6)
            if detune:
                x += a * np.sin(k * ph * (1 + detune) + k) * np.exp(-t * fall * k ** 0.6)
    return x


SAW = [(k, 1 / k) for k in range(1, 16)]
SOFT = [(1, 1.0), (2, 0.35), (3, 0.12), (4, 0.05)]


def pluck(m, d=0.28):
    return ends(wave_(m, d, SAW, fall=10, detune=0.004), 0.002, 0.03) * 0.3


def piano(m, d=1.6):
    return ends(wave_(m, d, [(1, 1.0), (2, 0.5), (3, 0.22), (4, 0.12), (5, 0.06)], fall=1.7, detune=0.0012), 0.004, 0.2) * 0.3


def strings(notes, d, a=0.3, r=0.4, bright=1800):
    n = int(d * SR)
    x = np.zeros((n, 2))
    for i, m in enumerate(notes):
        for side, dt in ((0, 0.0035), (1, -0.0035)):
            v = wave_(m + dt * 12 + (i % 3 - 1) * 0.05, d, SAW[:10], vib=0.003)
            x[:, side] += v[:n]
    return ends(band(x, 120, bright), a, r) * 0.085


def brass(m, d):
    x = wave_(m, d, [(k, 1 / k ** 0.8) for k in range(1, 14)], detune=0.003, vib=0.004)
    n = len(x)
    swell = np.minimum(1, np.arange(n) / (0.05 * SR))
    return ends(band(x, 200, 3200) * swell, 0.02, 0.08) * 0.16


def bass(m, d):
    x = wave_(m, d, [(1, 1.0), (2, 0.5), (3, 0.25), (4, 0.1)], fall=2.5)
    return np.tanh(ends(x, 0.004, 0.04) * 1.6) * 0.34


def kick(g=1.0):
    n = int(0.3 * SR)
    t = np.arange(n) / SR
    return np.tanh(np.sin(2 * np.pi * np.cumsum(48 + 130 * np.exp(-t * 35)) / SR) * np.exp(-t * 10) * 2) * 0.55 * g


def snare(g=1.0):
    n = int(0.18 * SR)
    t = np.arange(n) / SR
    return (np.sin(2 * np.pi * 190 * t) * np.exp(-t * 32) * 0.6 + band(rng.normal(0, 1, n), 1200, 8500) * np.exp(-t * 24)) * 0.28 * g


def hat(g=1.0):
    n = int(0.08 * SR)
    t = np.arange(n) / SR
    return band(rng.normal(0, 1, n), 7000, 14000) * np.exp(-t * 60) * 0.18 * g


def cymbal(g=1.0, d=1.6):
    n = int(d * SR)
    t = np.arange(n) / SR
    return ends(np.stack([band(rng.normal(0, 1, n), 3000, 13000) for _ in range(2)], 1) * np.exp(-t * 2.6)[:, None], 0.002, 0.2) * 0.16 * g


def timpani(m, g=1.0):
    n = int(1.2 * SR)
    t = np.arange(n) / SR
    x = np.sin(2 * np.pi * np.cumsum(hz(m) * (1 + 0.25 * np.exp(-t * 30))) / SR) * np.exp(-t * 3.5) + band(rng.normal(0, 1, n), 60, 700) * np.exp(-t * 14) * 0.5
    return ends(x, 0.002, 0.15) * 0.45 * g


def roll(a, b, g0, g1, every=0.07):
    t = a
    while t < b:
        put(music, snare(g0 + (g1 - g0) * (t - a) / (b - a)), t, 1.0, 0.05)
        t += every


def riser(a, b, g=0.2):
    n = int((b - a) * SR)
    t = np.arange(n) / n
    f = hz(50) * 2 ** (t * 2)
    x = sum(np.sin(2 * np.pi * k * np.cumsum(f) / SR) / k for k in range(1, 7)) * 0.25 + band(rng.normal(0, 1, n), 1500, 8000) * 0.4 * t
    put(music, ends(x * t ** 1.8, 0.01, 0.004), a, g)


# the raid: a nervous pizzicato in D minor that keeps coming back, 150 to the minute
B = 0.4
ROOTS = [38, 38, 34, 33]                                      # D D Bb A
t, bar = 1.3, 0
while t < 21.9:
    root = ROOTS[bar % 4]
    for i, step in enumerate([0, 7, 12, 7, 3 if root != 33 else 4, 7, 12, 10]):
        put(music, pluck(root + 24 + step), t + i * B / 2, 0.55 if i % 4 == 0 else 0.38, 0.25 if i % 2 else -0.25)
    for i in range(4):
        put(music, bass(root, 0.34), t + i * B, 0.55 if i % 2 == 0 else 0.35)
        if t > 7.2:
            put(music, hat(), t + i * B + B / 2, 0.7)
            put(music, kick(0.7) if i % 2 == 0 else snare(0.55), t + i * B)
    if 12.9 <= t < 18.6:
        put(music, strings([root + 24, root + 31], 4 * B + 0.1, 0.2, 0.2), t, 0.8)
    t += 4 * B
    bar += 1
put(music, timpani(38, 1.2), 7.2)
put(music, cymbal(0.8), 7.2)
for x in (20.65,):
    put(music, brass(62, 0.5), x, 0.8)
    put(music, brass(61, 0.9), x + 0.4, 0.8)

# it burns down
put(music, strings([50, 53, 57], 3.0, 0.6, 0.8, 1400), 21.9, 1.1)
for i, m in enumerate([74, 72, 70, 69, 65]):
    put(music, piano(m, 1.4), 22.4 + i * 0.45, 0.55)

# the oath: a slow sad tune on the piano, then it stands up
for t_, m in [(24.8, 62), (25.45, 65), (26.1, 69), (27.45, 70), (28.05, 69), (28.65, 65), (29.2, 67)]:
    put(music, piano(m + 12, 2.0), t_, 0.8, 0.1)
for t_, ch in [(24.7, [50, 57, 62]), (26.3, [46, 53, 62]), (28.0, [48, 55, 64])]:
    put(music, strings(ch, 1.9, 0.5, 0.5, 1500), t_, 0.9)
roll(29.2, 29.9, 0.1, 0.8)
put(music, timpani(38, 1.2), 29.9)
put(music, cymbal(1.0, 2.0), 29.9)
put(music, strings([50, 57, 62, 66, 69], 1.9, 0.02, 0.3, 3000), 29.9, 1.4)
for i, m in enumerate([62, 66, 69]):
    put(music, brass(m, 0.9), 29.9 + i * 0.12, 0.9)
roll(31.0, 31.78, 0.2, 1.0)

# the training: heroic and busy, D major with a minor turn, 150 to the minute
MONT = [(38, [62, 66, 69]), (36, [60, 64, 67]), (31, [59, 62, 67]), (33, [61, 64, 69])]     # D C G A
TUNE = [[74, 78, 81, 78], [76, 79, 84, 79], [74, 79, 83, 86], [85, 81, 76, 81]]
t, bar = 31.8, 0
while t < 46.75:
    root, ch = MONT[bar % 4]
    for i in range(4):
        if t + i * B >= 46.75:
            break
        put(music, kick(1.0), t + i * B, 0.95 if i % 2 == 0 else 0.55)
        if i % 2 == 1:
            put(music, snare(1.0), t + i * B)
        for h in range(2):
            put(music, hat(), t + i * B + h * B / 2, 0.8, 0.3)
            put(music, bass(root + (12 if h else 0), 0.18), t + i * B + h * B / 2, 0.7)
    put(music, strings(ch, 4 * B + 0.05, 0.05, 0.1, 2600), t, 0.7)
    if t > 34.2:
        for i, m in enumerate(TUNE[bar % 4]):
            if t + i * B < 46.75:
                put(music, brass(m - 12, B * 0.95), t + i * B, 0.85 if t < 40.4 else 1.0, -0.15)
    t += 4 * B
    bar += 1
for c in (31.8, 35.6, 40.4, 45.0):
    put(music, cymbal(0.7), c)
    put(music, timpani(38, 0.9), c)
for c in (35.86, 36.42, 36.98):
    put(music, timpani(33, 0.6), c)

# leaving
put(music, strings([50, 57, 62, 65], 2.3, 0.4, 0.6, 1600), 46.8, 1.1)
put(music, timpani(38, 0.8), 46.8)
for i, m in enumerate([74, 77, 76, 69]):
    put(music, piano(m, 1.5), 46.95 + i * 0.45, 0.6)
roll(48.3, 49.0, 0.05, 0.5)

# night: a low note that does not let go, a heartbeat
put(music, strings([38, 45, 50], 9.0, 1.2, 0.3, 700), 49.0, 1.5)
put(music, strings([62, 63], 6.0, 3.0, 0.4, 2000), 52.3, 0.35)
t, gap = 49.3, 0.95
while t < 58.0:
    put(music, kick(0.8), t)
    put(music, kick(0.5), t + 0.2)
    gap = max(0.55, gap * 0.95)
    t += gap
for t_ in (52.3, 53.35):
    put(music, timpani(38, 1.1), t_)
    put(music, strings([50, 51, 56], 0.8, 0.01, 0.3, 3000), t_, 1.2)
# the family comes to the door: a comic pause with two small notes
for t_, m in [(55.75, 72), (56.15, 67)]:
    put(music, pluck(m, 0.4), t_, 0.55)

# the charge: everything at once, faster and higher, and then nothing
t, i = 58.1, 0
while t < 61.9:
    put(music, kick(1.0), t, 0.9)
    put(music, snare(0.8), t + 0.1)
    put(music, bass(38 + [0, 0, 3, 5, 7, 8, 10, 12][min(i // 2, 7)], 0.18), t, 0.9)
    put(music, pluck(74 + [0, 0, 3, 5, 7, 8, 10, 12][min(i // 2, 7)], 0.2), t, 0.6)
    t += 0.2
    i += 1
for i, (t_, m) in enumerate([(58.1, 62), (58.9, 65), (59.7, 69), (60.5, 74)]):
    put(music, brass(m, 0.8), t_, 1.1)
    put(music, strings([m - 12, m - 5], 0.8, 0.02, 0.1, 2800), t_, 1.0)
roll(59.6, 61.9, 0.15, 1.1, 0.06)
riser(60.2, 61.9, 0.35)
# (nothing is left of the tune once the mace has landed)
music[int(61.93 * SR):] = 0

# ---------------------------------------------------------------- the mix
# the noises matter more than the tune; the tune gives way when something loud happens
level = np.abs(fx).max(1)
step = int(0.02 * SR)
env = np.array([level[i:i + step].max() for i in range(0, len(level), step)])
smooth = env.copy()
for i in range(1, len(smooth)):
    smooth[i] = max(env[i], smooth[i - 1] * 0.82)
duck = np.interp(np.arange(len(level)), np.arange(len(smooth)) * step, 1 / (1 + np.clip(smooth - 0.25, 0, None) * 1.6))
mix = fx * 0.95 + music * 0.55 * duck[:, None]
mix = mix[:int(LONG * SR)]
peak = np.abs(mix).max()
mix = np.tanh(mix / max(1.0, peak / 1.6))
tail = int(0.35 * SR)
mix[-tail:] *= np.linspace(1, 0, tail)[:, None]
mix *= 0.93 / max(1e-9, np.abs(mix).max())
with wave.open(sys.argv[2], "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((mix * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
