#!/usr/bin/env python3
"""
The sound of "Overbuilt": the game's own noises at the moments of the film, with no tune under them (Play.java). The noises are read from
the game's asset folder while this runs and are not kept here.

  tools/film/overbuilt_audio.py <asset folder with indexes/ and objects/> <out.wav>
"""
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

SR = 48000
LONG = 38.3
ASSETS, OUT = sys.argv[1], sys.argv[2]
rng = np.random.default_rng(11)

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


def hit(event, t, vol=1.0, pitch=1.0, pan=0.0, which=None, jitter=0.06, most=None):
    all_of = names(event)
    s = tuned(load(all_of[int(rng.integers(len(all_of))) if which is None else which % len(all_of)]), pitch * (1 + (rng.random() - 0.5) * jitter))
    if most is not None and len(s) > most * SR:
        s = s[:int(most * SR)] * np.minimum(1, (int(most * SR) - np.arange(int(most * SR))) / (0.15 * most * SR))
    put(s, t, vol, pan)


def rumble(a, b, vol_from, vol_to, pitch=0.5):
    """The air of flying wings, drawn out and low, for something huge that moves."""
    s = tuned(load(names("item.elytra.flying")[0]), pitch)
    n = int((b - a) * SR)
    x = np.tile(s[SR // 2:], n // max(1, len(s) - SR // 2) + 1)[:n]
    env = np.linspace(vol_from, vol_to, n) * np.minimum(1, np.arange(n) / (0.2 * SR)) * np.minimum(1, (n - np.arange(n)) / (0.2 * SR))
    put(x * env, a, 1.0)


def stream(event, a, b, count, vol, pitch=1.0, pan=0.0, spread=0.25, most=0.3):
    for i in range(count):
        t = a + (b - a) * (i + rng.random() * 0.5) / count
        hit(event, t, vol * (0.75 + 0.5 * rng.random()), pitch * (0.9 + 0.25 * rng.random()), pan + rng.uniform(-spread, spread), most=most)


def thrown(when, lasts, event="block.copper.place", vol=0.55, pitch=1.0, many=None):
    """Blocks leave the hand one by one and knock into their places 0.26 s later."""
    n = many or max(4, min(14, int(lasts * 26)))
    stream("item.armor.equip_leather", when, when + lasts, max(2, n // 3), vol * 0.5, 1.4)
    stream(event, when + 0.26, when + lasts + 0.26, n, vol, pitch)


def clank(t, much=1.0, pitch=1.0, pan=0.0):
    hit("block.netherite_block.place", t, 0.9 * much, 0.8 * pitch, pan)
    hit("block.anvil.land", t, 0.2 * much, 1.25 * pitch, pan, most=0.5)
    hit("entity.iron_golem.step", t, 0.6 * much, 0.8 * pitch, pan)


def thud(t, much=1.0, pan=0.0):
    hit("item.mace.smash_ground", t, 0.55 * much, 0.85, pan, most=1.0)
    hit("entity.warden.step", t, 0.9 * much, 0.75, pan)


def page(t):
    hit("item.book.page_turn", t, 0.9, 1.0)
    hit("item.book.page_turn", t + 0.08, 0.6, 1.3)


def stamped(t, much=1.0):
    hit("block.anvil.land", t, 0.5 * much, 0.9, most=0.7)
    hit("item.mace.smash_ground", t, 0.5 * much, 1.0, most=0.6)


def dash(t, pan=0.0):
    hit("entity.player.attack.sweep", t - 0.12, 0.35, 1.5, pan, most=0.3)
    hit("block.wool.break", t, 0.35, 1.2, pan)


def crouch(t, vol=0.3, pan=0.0, pitch=1.6):
    hit("item.armor.equip_leather", t, vol, pitch, pan, most=0.18)


# ---------------------------------------------------------------- the first one: it hops up to us
hit("entity.iron_golem.step", 0.02, 1.1, 1.1)
for hop, much in ((0.27, 1.5), (0.82, 1.8)):
    clank(hop, much)
    thud(hop, 0.6 * much)
    hit("block.piston.contract", hop - 0.22, 0.35, 1.6, most=0.25)
# it squats at us, as they do
for i in range(7):
    t = 0.98 + i * 0.27
    hit("block.piston.contract", t + 0.01, 0.33, 1.7, -0.15, most=0.18)
    hit("block.piston.extend", t + 0.13, 0.3, 1.8, -0.15, most=0.15)
stream("block.note_block.hat", 0.1, 2.9, 22, 0.12, 0.7, -0.1, 0.1)
# his rider answers with his arm
stream("entity.player.attack.weak", 2.2, 2.7, 4, 0.25, 1.2, 0.35)
page(2.5)
page(3.02)

# ---------------------------------------------------------------- the second: put together
for i, t in enumerate((3.12, 3.52, 3.86, 4.2, 4.55, 4.88, 5.2, 5.56, 6.16)):
    dash(t, (-0.4, 0.4, -0.25, 0.3)[i % 4])
thrown(3.24, 0.42, "block.netherite_block.place", 0.55)
thrown(3.72, 0.22)
thrown(4.12, 0.2)
thrown(4.36, 0.66, "block.wood.place", 0.55)
stream("block.scaffolding.place", 4.0, 5.9, 14, 0.4, 1.0, 0.0, 0.6)
for t in (4.05 + 0.02, 5.34, 5.46):
    hit("block.anvil.use", t, 0.18, 1.5, most=0.3)
for t, pan in ((5.78, -0.4), (6.08, 0.4)):
    hit("entity.player.attack.sweep", t - 0.2, 0.55, 0.8, pan)
    clank(t, 1.0, 1.1, pan)
hit("entity.firework_rocket.launch", 6.3, 0.3, 0.6, most=0.2)
clank(6.5, 1.0, 1.0)
# on the wrong way round: one hit and it spins home
hit("block.anvil.land", 6.74, 0.55, 1.5, most=0.6)
hit("block.note_block.pling", 6.76, 0.4, 1.6)
stream("block.lever.click", 6.78, 7.05, 7, 0.4, 1.5)
# it stands
hit("block.piston.extend", 7.12, 0.8, 0.6)
hit("block.beacon.activate", 7.3, 0.55, 1.1, most=1.2)
clank(7.35, 0.8, 0.9)
hit("block.scaffolding.break", 7.25, 0.9, 0.9)
stream("block.bamboo_wood.break", 7.25, 7.75, 12, 0.45, 0.9, 0.0, 0.8)
for t in (7.94, 8.44, 8.94, 9.67, 10.12):
    hit("block.piston.contract", t - 0.18, 0.5, 0.8, most=0.4)
    thud(t, 0.7)
# he has seen enough
stream("block.grass.step", 9.15, 10.2, 8, 0.45, 1.0, -0.4, 0.2)

# ---------------------------------------------------------------- the third comes
for t, much in ((9.95, 0.3), (10.28, 0.6), (10.86, 0.75), (11.32, 0.85), (11.77, 0.95), (12.3, 1.1)):
    thud(t, much, -0.2 if int(t * 10) % 2 else 0.2)
    hit("entity.generic.explode", t, 0.18 * much, 0.45, most=0.7)
rumble(10.3, 12.4, 0.3, 0.9, 0.55)
hit("entity.ravager.roar", 12.38, 0.55, 0.6, most=1.3)
for t in (12.64, 13.14, 13.64):
    thud(t, 1.0)
    clank(t, 0.45, 0.6)

# ---------------------------------------------------------------- the fourth: the plan, and four times as big
page(13.75)
stamped(14.11)
page(14.33)
for i, t in enumerate((14.47, 14.82, 15.1, 15.38, 15.68, 16.0, 16.42, 16.8, 17.12, 17.46, 17.8)):
    dash(t, (-0.4, 0.4, -0.25, 0.3)[i % 4])
stream("block.scaffolding.place", 14.53, 17.9, 22, 0.34, 0.9, 0.0, 0.7)
thrown(14.53, 0.3, "block.netherite_block.place", 0.65, 0.8, 11)
thrown(14.83, 0.34, "block.netherite_block.place", 0.65, 0.85, 11)
for t, pan in ((15.27, 0.4), (15.37, -0.4)):
    hit("entity.player.attack.sweep", t - 0.15, 0.5, 0.7, pan)
    clank(t, 0.9, 0.8, pan)
thrown(15.38, 0.24, "block.copper.place", 0.6, 0.8, 9)
hit("entity.firework_rocket.launch", 15.72, 0.35, 0.5, most=0.2)
clank(15.9, 1.2, 0.65)
thud(15.9, 0.9)
# the chest comes down on a chain
stream("block.chain.step", 16.13, 16.7, 10, 0.7, 0.8)
hit("entity.zombie.attack_wooden_door", 16.3, 0.12, 0.5)
clank(16.75, 1.4, 0.55)
thud(16.75, 1.2)
hit("block.anvil.land", 16.75, 0.45, 0.55, most=1.0)
clank(17.0, 0.8, 1.2)
for t, pan in ((17.36, 0.5), (17.66, -0.5)):
    hit("entity.player.attack.sweep", t - 0.24, 0.7, 0.6, pan)
    clank(t, 1.2, 0.7, pan)
    thud(t, 0.6, pan)
hit("entity.firework_rocket.launch", 17.9, 0.35, 0.45, most=0.22)
clank(18.12, 1.3, 0.6)
thud(18.12, 0.9)
hit("block.anvil.land", 18.5, 0.65, 1.2, most=0.7)
hit("block.note_block.pling", 18.52, 0.45, 1.4)
# it stands
hit("block.scaffolding.break", 19.2, 1.0, 0.7)
stream("block.bamboo_wood.break", 19.2, 19.8, 16, 0.5, 0.75, 0.0, 0.85)
hit("block.beacon.activate", 19.25, 0.7, 0.75, most=1.4)
hit("block.piston.extend", 19.3, 0.9, 0.5)
# and up one goes, to look him in the face
hit("entity.ender_pearl.throw", 19.5, 0.9, 1.0)
hit("entity.enderman.teleport", 19.84, 0.75, 1.0)
for t in (20.51, 21.06, 21.61):
    hit("block.piston.contract", t - 0.2, 0.55, 0.6, most=0.45)
    thud(t, 1.1)
    hit("entity.generic.explode", t, 0.2, 0.4, most=0.6)

# ---------------------------------------------------------------- and no end to it
rumble(22.25, 24.8, 0.15, 1.6, 0.45)
for i in range(8):
    t = 22.55 + i * 0.28
    thud(t, 0.4 + 0.07 * i, 0.3 if i % 2 else -0.3)
    hit("block.stone.break", t + 0.05, 0.5, 0.45, rng.uniform(-0.6, 0.6))
hit("entity.warden.roar", 24.45, 0.45, 0.5, most=1.4)
thud(25.25, 1.7)
hit("entity.generic.explode", 25.25, 0.7, 0.45, most=1.6)
for i in range(7):
    crouch(25.4 + i * 0.27, 0.45, 0.0, 1.5)
hit("item.spyglass.use", 25.66, 1.0, 1.0)
hit("item.spyglass.stop_using", 26.95, 1.0, 1.0)
# faster, and faster
t = 27.05
for lasts in (0.52, 0.44, 0.37, 0.31, 0.25, 0.2, 0.17, 0.14):
    down = t + 0.38 * lasts
    hit("block.piston.contract", t + 0.02, 0.55, 0.65 + 0.5 * (0.52 - lasts), most=lasts * 0.6)
    thud(down, 0.7 + lasts)
    crouch(t + 0.02, 0.35)
    t += lasts
rumble(27.4, 29.45, 0.2, 1.1, 0.8)
# a wheel comes off
hit("entity.firework_rocket.launch", 28.45, 0.3, 0.45, 0.6, most=0.4)
hit("entity.player.attack.sweep", 28.95, 0.9, 0.55, -0.2)
hit("block.copper.break", 29.0, 0.8, 0.5, -0.4)

# ---------------------------------------------------------------- something is wrong
hit("block.anvil.land", 29.38, 0.8, 0.55, most=1.0)
hit("block.piston.contract", 29.38, 0.8, 0.45)
# it blinks: a beep each time, as the light does (Play.heat)
n = 0
while True:
    u = (-2.2 + math.sqrt(2.2 * 2.2 + 4 * 1.7 * n)) / (2 * 1.7)
    if 29.38 + u >= 32.0:
        break
    hit("block.note_block.pling", 29.38 + u, 0.5 if n < 8 else 0.6, 1.0 + 0.04 * n, jitter=0, most=0.22)
    n += 1
hit("item.spyglass.use", 29.71, 1.0, 1.0)
stream("block.netherite_block.step", 30.14, 30.95, 7, 0.45, 1.3, 0.0, 0.3)
hit("item.spyglass.stop_using", 31.0, 1.0, 1.0)
# did you see that? nothing is said; only the fuse
hit("entity.tnt.primed", 31.05, 0.55, 0.8)
hit("entity.creeper.primed", 31.5, 0.6, 0.55)
rumble(31.2, 32.15, 0.3, 2.0, 1.4)
for i, t in enumerate(np.arange(29.6, 32.0, 0.16)):
    hit("block.chain.hit", t, 0.12 + 0.1 * (t - 29.6), 0.6)
hit("block.beacon.deactivate", 31.98, 0.9, 1.6, most=0.2)
# gone
for t, p in ((32.15, 0.6), (32.17, 0.45), (32.22, 0.9)):
    hit("entity.generic.explode", t, 1.3, p)
hit("entity.lightning_bolt.thunder", 32.15, 0.8, 0.8, most=0.9)
hit("item.mace.smash_ground_heavy", 32.15, 1.2, 0.6, most=0.9)
BLAST_DIES = 32.38  # out there nothing carries

# ---------------------------------------------------------------- out there
space = fx.copy()
fx[:] = 0
for i in range(5):
    crouch(32.5 + i * 0.16 + rng.random() * 0.04, 0.2, 0.0, 1.4)
for t, much in ((33.45, 0.5), (33.8, 0.7), (34.05, 0.9)):
    hit("block.stone.break", t, much, 0.5)
    hit("block.glass.break", t, much * 0.7, 0.45)
    hit("block.amethyst_block.break", t + 0.03, much * 0.5, 0.5)
hit("block.beacon.deactivate", 34.22, 0.5, 1.2, most=0.2)
# the end of the world, on its own so that it can die away
small = fx.copy()
fx[:] = 0
for t, p in ((34.4, 0.5), (34.42, 0.38), (34.5, 0.75), (34.66, 0.6)):
    hit("entity.generic.explode", t, 1.4, p, rng.uniform(-0.3, 0.3))
hit("entity.lightning_bolt.thunder", 34.4, 1.0, 0.6, most=1.3)
hit("item.mace.smash_ground_heavy", 34.4, 1.4, 0.5, most=1.2)
stream("block.stone.break", 34.45, 35.3, 18, 0.45, 0.6, 0.0, 0.9)
now = np.arange(len(fx)) / SR
blast = fx * np.interp(now, (0, 34.9, 35.7, 36.6), (1, 1, 0.12, 0))[:, None]
fx[:] = small
# he does not stop, and one answers
t = 34.6
while t < 38.3:
    crouch(t, 0.55 if t > 35 else 0.2, -0.25, 1.5)
    t += 0.25
for i in range(5):
    crouch(36.1 + i * 0.22, 0.7, 0.25, 1.25)
page(37.2)
stamped(37.56, 1.2)

# ---------------------------------------------------------------- the mix
# the blast is cut off where space begins; what comes after stands on its own
n = int(BLAST_DIES * SR)
fade = int(0.12 * SR)
space[n:n + fade] *= np.linspace(1, 0, fade)[:, None]
space[n + fade:] = 0
mix = (fx + space + blast)[:int(LONG * SR)]
peak = np.abs(mix).max()
# louder over all, with only the hardest blows rounded off
mix = np.tanh(mix * 0.9)
tail = int(0.12 * SR)
mix[-tail:] *= np.linspace(1, 0, tail)[:, None]
mix *= 0.94 / max(1e-9, np.abs(mix).max())
with wave.open(OUT, "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(SR)
    out.writeframes((mix * 32767).astype(np.int16).tobytes())
print("peak before", round(float(peak), 2), "rms", round(float(np.sqrt((mix ** 2).mean())), 3))
