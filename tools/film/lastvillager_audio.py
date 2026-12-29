#!/usr/bin/env python3
"""
The sound of "The Last Villager": the game's own noises at the moments of the film, with no tune under them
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


# ---------------------------------------------------------------- the mix
mix = fx[:int(LONG * SR)] * 0.95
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
