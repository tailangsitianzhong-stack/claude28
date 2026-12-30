"""All one hears: the game's own sounds, as they are. Nothing is made here and nothing is bent.
While the sky turns, a sound out of a file that is given goes round and round."""
import json
import subprocess
from functools import lru_cache
from pathlib import Path

import numpy as np

SR = 48000
OBJECTS, ASSETS = {}, None


@lru_cache(None)
def sound(name):
    key = OBJECTS[f"minecraft/sounds/{name}.ogg"]["hash"]
    d = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    d = np.frombuffer(d, np.float32).reshape(-1, 2)
    return d / max(.05, np.abs(d).max())


def around(path, seconds, begin=.24, long=1.34, over=.10):
    """A piece of it, again and again; each time the end goes over into the beginning, so that one does not hear where."""
    d = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-vn", "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    d = np.frombuffer(d, np.float32).reshape(-1, 2)
    a, n, x = int(begin * SR), int(long * SR), int(over * SR)
    # the place near the end at which the waves lie on each other best
    head = d[a:a + x].mean(1)
    n += max(range(-480, 481, 2), key=lambda q: float(np.dot(head, d[a + n + q:a + n + q + x].mean(1)) / (np.linalg.norm(d[a + n + q:a + n + q + x].mean(1)) + 1e-6)))
    one = d[a:a + n].copy()
    k = np.linspace(0, 1, x)[:, None]
    one[:x] = one[:x] * np.sin(k * np.pi / 2) + d[a + n:a + n + x] * np.cos(k * np.pi / 2)
    first = d[a:a + x]
    o = np.concatenate([one] * (int(seconds * SR / n) + 2))
    o[:x] = first
    o = o[:int(seconds * SR)]
    return o / np.sqrt((o ** 2).mean())


def make(takes, assets, start, end, to, turning=None):
    global ASSETS
    ASSETS = Path(assets)
    OBJECTS.update(json.load(open(next((ASSETS / "indexes").glob("*.json"))))["objects"])
    o = np.zeros((int((end + 1) * SR), 2))

    def add(at, name, loud, pan=0.0, until=None):
        d = sound(name)
        if until is not None:
            n, fade = max(1, int((until - at) * SR)), int(.05 * SR)
            d = d[:n + fade].copy()
            if len(d) > n:
                d[n:] *= np.linspace(1, 0, fade)[:len(d) - n, None]
        k = max(0, int(at * SR))
        d = d[:max(0, len(o) - k)]
        o[k:k + len(d)] += d * loud * np.array([1 - max(0, pan), 1 + min(0, pan)])

    B, F, K, G, R, P, M, A = (start[n] for n in ("bed", "field", "sky", "grow", "bread", "primes", "morning", "again"))
    # ---- he goes to bed
    add(B + .17, "dig/cloth1", .7)
    add(B + .19, "step/wood1", .3)
    add(B + .44, "step/cloth2", .3)
    # ---- the field: the blade goes into the ground, is pulled, once more
    add(F + .22, "item/hoe/till1", .85, .15)
    add(F + .36, "step/gravel1", .22, .15)
    add(F + 1.10, "item/hoe/till3", .85, .15)
    add(F + 1.46, "mob/villager/idle2", .6, .1)
    add(F + 2.30, "mob/villager/haggle2", .65, .1)
    # ---- he looks up
    for t, k in ((.30, 1), (.58, 2), (1.0, 3), (1.30, 4)):
        add(K + t, f"step/grass{k}", .25)
    add(K + .45, "mob/villager/idle3", .6, .1)
    add(K + 1.35, "mob/villager/haggle3", .6, -.1)
    add(K + 2.36, "mob/villager/no1", .75)
    # ---- the wheat grows, withers, grows
    for t, k in ((.08, 1), (.30, 2), (.52, 3), (.98, 4), (1.20, 5), (1.42, 6)):
        add(G + t, f"item/plant/crop{k}", .45, .3 if k % 2 else -.3)
    add(G + .60, "dig/grass1", .4)
    add(G + 1.50, "dig/grass3", .4)
    add(G + .95, "mob/villager/no2", .7)
    # ---- the bread
    add(R + .20, "random/eat1", .6, until=R + .44)
    add(R + .50, "dig/gravel2", .45)
    add(R + .72, "dig/sand3", .5)
    add(R + .98, "mob/villager/haggle1", .85)
    # ---- the primes
    for k, d in enumerate((.18, .55, .93, 1.33)):
        add(P + d, f"block/amethyst_cluster/place{k + 1}", .65, -.2)
    add(P + 1.62, "mob/villager/yes2", .55)
    for k in range(3):
        add(P + 1.98 + .07 * k, f"block/amethyst_cluster/place{k + 1}", .6, .3)
    add(P + 2.72, "mob/villager/hit1", .9)
    # ---- good morning
    add(M + .02, "block/wooden_door/open1", .5, .2)
    for k in range(3):
        add(M + .28 + .17 * k, f"step/grass{k + 1}", .3, .2)
    # ---- again
    add(A + .72, "step/wood2", .25, .2)
    add(A + .90, "mob/villager/hit4", 1.0)
    # ---- the sky turns: from where the sun begins to fall until all is white, then nothing
    if turning:
        a, b = F + .85, start["white"]
        d = around(turning, b - a)
        t = np.arange(len(d)) / SR
        d = d * (np.interp(t, [0, 1.1, b - a], [0, .85, 1.15]) * np.minimum(1, (b - a - t) / .012))[:, None]
        k = int(a * SR)
        o[k:k + len(d)] += d * .16
    cut = int((start["black"]) * SR)
    o[cut:] = 0
    o[cut - 240:cut] *= np.linspace(1, 0, 240)[:, None]
    o = o[:int(end * SR)]
    # as loud as such videos are, and no peak cut off hard
    raw = to + ".f32"
    gain = 1.0
    for _ in range(3):
        y = np.tanh(o * gain * .9) / .9 * .84
        y.astype(np.float32).tofile(raw)
        said = subprocess.run(["ffmpeg", "-hide_banner", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", raw, "-af", "ebur128=peak=true", "-f", "null", "-"], capture_output=True, text=True).stderr
        now = float(said.split("Summary:")[1].split("I:")[1].split("LUFS")[0])
        gain *= 10 ** ((-14.5 - now) / 20)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", raw, to], check=True)
    print("loudness", now, flush=True)
