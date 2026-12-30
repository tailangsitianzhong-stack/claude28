"""All one hears. The game's own sounds, and some made here: the clock, the days that go by, the yawn and the screams (out of the villager's own voice)."""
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


def band(x, low, high):
    f = np.fft.rfft(x)
    at = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(f * (1 / (1 + (at / high) ** 4)) * (1 - 1 / (1 + (at / low) ** 4)), len(x))


@lru_cache(None)
def throat():
    """Single beats of his voice while his mouth is wide open."""
    beats = []
    for name, a, b in (("mob/villager/yes1", .165, .30), ("mob/villager/hit3", .032, .085)):
        x = sound(name).mean(1)[int(a * SR):int(b * SR)]
        at = 260
        while at < len(x) - 520:
            f = x[at - 240:at + 480] - x[at - 240:at + 480].mean()
            ac = np.correlate(f, f, "full")[len(f) - 1:]
            long = 150 + int(ac[150:290].argmax())
            top = at + int(np.abs(x[at:at + long]).argmax())
            g = x[max(0, top - long):top + long]
            if len(g) == 2 * long:
                beats.append((g * np.hanning(2 * long) / np.sqrt((g ** 2).mean()), long))
            at += long
    return beats


def voice(seconds, pitch, mouth=(1.0,), shakes=(.03, 6.0), rough=.15, loud=(1,), seed=1):
    """How high (Hz), how small the throat, how loud: each on the way from the beginning to the end."""
    r, beats, n = np.random.default_rng(seed), throat(), int(seconds * SR)
    o = np.zeros(n + 6000)
    way = lambda v, t: float(np.interp(t / seconds, np.linspace(0, 1, len(v)), v))
    t, k, phase = 0.0, 0, 0.0
    while t < seconds:
        f = np.exp(way(np.log(pitch), t))
        phase += 2 * np.pi * shakes[1] / f
        f *= (1 + shakes[0] * np.sin(phase)) * (1 + .005 * r.normal())
        walk = abs((t * 38 + .5 * r.normal()) % (2 * len(beats) - 2) - (len(beats) - 1))
        g, long = beats[int(np.clip(walk, 0, len(beats) - 1))]
        g = np.interp(np.arange(0, len(g) - 1, way(mouth, t)), np.arange(len(g)), g)
        a = int(t * SR)
        o[a:a + len(g)] += g[:len(o) - a] * (1 + rough * (-1) ** k * .6) * (1 + rough * .5 * r.normal()) * (240 / f) ** .5
        t, k = t + 1 / f, k + 1
    o = band(o[:n], 90, 5200)
    o = np.tanh(o / np.sqrt((o ** 2).mean()) * (.55 + .5 * rough))
    o *= np.interp(np.linspace(0, 1, n), np.linspace(0, 1, len(loud)), loud)
    o *= np.minimum(1, np.minimum(np.arange(n) / (.02 * SR), np.arange(n)[::-1] / (.012 * SR)))
    return o / np.abs(o).max()


def make(takes, assets, start, end, to):
    global ASSETS
    ASSETS = Path(assets)
    OBJECTS.update(json.load(open(next((ASSETS / "indexes").glob("*.json"))))["objects"])
    rng = np.random.default_rng(3)
    o = np.zeros((int((end + 1) * SR), 2))

    def lay(at, d, loud=1.0, pan=0.0):
        k = max(0, int(at * SR))
        d = np.repeat(d[:, None], 2, 1) if d.ndim == 1 else d
        d = d[:max(0, len(o) - k)]
        o[k:k + len(d)] += d * loud * np.array([1 - max(0, pan), 1 + min(0, pan)])

    def add(at, name, loud, pitch=1.0, pan=0.0, until=None, low=None):
        d = sound(name)
        s = np.arange(0, len(d) - 1, pitch)
        d = np.stack([np.interp(s, np.arange(len(d)), d[:, c]) for c in (0, 1)], 1)
        if until is not None:
            n, fade = max(1, int((until - at) * SR)), int(.05 * SR)
            d = d[:n + fade].copy()
            if len(d) > n:
                d[n:] *= np.linspace(1, 0, fade)[:len(d) - n, None]
        if low:
            d = np.stack([band(d[:, c], 25, low) for c in (0, 1)], 1)
        lay(at, d, loud, pan)

    def thump(strong, lasts=.7, deep=34):
        t = np.arange(int(lasts * 2 * SR)) / SR
        tone = np.sin(2 * np.pi * np.cumsum(deep + 70 * np.exp(-t * 11)) / SR) * np.exp(-t * 4.2 / lasts)
        return (tone + band(rng.normal(0, 1, len(t)), 20, 380) * np.exp(-t * 9 / lasts) * 1.6) * strong * np.minimum(1, t * 500)

    def tick(hz, loud):
        t = np.arange(int(.05 * SR)) / SR
        return (np.sin(2 * np.pi * hz * t) * np.exp(-t * 190) + .5 * np.sin(2 * np.pi * hz * 2.7 * t) * np.exp(-t * 330) + .35 * rng.normal(0, 1, len(t)) * np.exp(-t * 900)) * loud

    B, F, K, G, R, P, E, M, A = (start[n] for n in ("bed", "field", "sky", "grow", "bread", "primes", "eye", "morning", "again"))
    white = start["white"]
    # ---- he goes to bed
    add(B + .17, "dig/cloth1", .75, .75)
    add(B + .19, "step/wood1", .35, .6)
    lay(B + .17, thump(.45, .3, 55))
    add(B + .44, "dig/cloth3", .28, 1.0)
    lay(B + .66, voice(.62, (175, 235, 200, 120), (.80, .72, .95), (.015, 4), .10, (.3, 1, .8, .15), 5), .30)
    lay(B + 1.42, thump(1.0, .9, 30))
    # ---- the field
    for t, p in ((.30, 1.0), (.88, .94)):
        add(F + t, "item/hoe/till1" if p == 1 else "item/hoe/till3", .60, p, .15)
    for k in range(4):
        add(F + .15 + .55 * k, f"block/firefly_bush/firefly_bush{k + 1}", .10, 1.0, -.4)
    add(F + 1.28, "mob/villager/idle2", .55, .96, .1)
    add(F + 2.16, "mob/villager/haggle2", .62, 1.0, .1)
    # ---- what the days sound like: a tick for each two hours, a breath for each dawn and dusk; they follow the sky itself
    days = []
    for name in ("field", "sky", "grow", "bread", "primes", "eye"):
        for f in sorted((Path(takes) / name).glob("*.json")):
            days.append((start[name] + int(f.stem) / 60, json.loads(f.read_text())["sky"]["day"], name))
    for (a, d0, n0), (b, d1, n1) in zip(days, days[1:]):
        if n0 != n1 or b >= white:
            continue
        fast = (d1 - d0) / (b - a)
        soft = float(np.interp(fast, [.02, .3, 1.5, 2.5], [.9, .75, .42, .34])) * (.55 if n0 == "primes" else 1)
        for q in range(int(np.floor(d0 * 12)) + 1, int(np.floor(d1 * 12)) + 1):
            at = a + (q / 12 - d0) / (d1 - d0) * (b - a)
            lay(at, tick(1500 if q % 2 else 1150, .34 * soft), 1, .25 if q % 2 else -.25)
        for half in (0, .5):
            if np.floor(d0 - half) != np.floor(d1 - half) and fast > .1:
                at = a + (np.floor(d1 - half) + half - d0) / (d1 - d0) * (b - a)
                n = int(min(.9, .55 / max(.3, fast)) * SR)
                x = np.linspace(0, 1, n)
                breath = band(rng.normal(0, 1, n), 180, 900 + 500 * (half == 0)) * np.sin(np.pi * x) ** 2
                lay(at - n / 2 / SR, breath / np.abs(breath).max(), .20 if n0 != "eye" else .26, .5 if half else -.5)
                if half == 0 and n0 in ("sky", "grow"):
                    add(at, f"mob/chicken/say{1 + int(at * 7) % 3}", .20, 1 + .16 * fast, .5, until=at + .35)
    # something low that comes nearer all the time
    n = int((white - F - 1.0) * SR)
    x = np.linspace(0, 1, n)
    f = 38 + 34 * x ** 2
    hum = np.sin(2 * np.pi * np.cumsum(f) / SR) + .5 * np.sin(2 * np.pi * np.cumsum(f * 1.5) / SR + .4 * np.sin(2 * np.pi * 3 * x * n / SR))
    lay(F + 1.0, np.tanh(hum * 1.2) * (.03 + .14 * x ** 1.6) * np.minimum(1, (1 - x) * n / (.02 * SR)))
    # ---- he looks up
    lay(F + 2.75, thump(.5, .5, 36))
    add(K + .35, "mob/villager/idle3", .55, .93, .2)
    add(K + 1.30, "mob/villager/haggle3", .5, 1.0, -.2)
    lay(K + 2.36, voice(.62, (190, 285, 262, 215), (.95, 1.05, 1.0), (.03, 7), .15, (.5, 1, .9, .5), 8), .50)
    # ---- the wheat
    lay(G, thump(.45, .4, 40))
    for k in range(14):
        add(G + .02 + k * .125, f"item/plant/crop{1 + k % 6}", .30 if k % 7 < 4 else .18, 1.1 + .1 * (k % 5) - (.45 if k % 7 > 3 else 0), rng.uniform(-.6, .6))
    add(G + .42, "mob/villager/no2", .55, 1.0)
    add(G + 1.05, "mob/villager/hit2", .55, .86)
    # ---- the bread
    add(R + .22, "random/eat1", .38, 1.0, until=R + .42)
    add(R + .44, "dig/grass2", .5, .7)
    add(R + .66, "dig/gravel2", .5, .85)
    add(R + .90, "dig/sand3", .6, .8)
    lay(R + .98, voice(.46, (150, 172, 238, 262), (.86, .92, 1.0), (.01, 4), .20, (.6, 1, 1, .5), 9), .66)  # haaa?
    add(R + 1.42, "mob/villager/no3", .5, 1.0)
    # ---- the primes
    notes = [1.0, 1.122, 1.26, 1.498]
    for d, p in zip((.18, .55, .93, 1.33), notes):
        add(P + d, "block/amethyst_cluster/place1", .55, p * .8, -.2)
        add(P + d + .02, "step/stone2", .30, 1.3)
        add(P + d + .01, "random/pop", .22, 1.2 * p)
    lay(P + 1.62, voice(.40, (170, 158, 120), (.85, .80), (.01, 4), .08, (.4, .9, .1), 4), .24)  # hmm: better
    for k in range(3):
        add(P + 1.98 + .07 * k, "block/amethyst_cluster/place2", .5, .62, .3)
        add(P + 1.99 + .07 * k, "step/stone3", .32, 1.0, .3)
    lay(P + 2.36, thump(.75, .8, 30))
    add(P + 2.36, "block/bell/bell_use01", .22, .5)
    lay(P + 2.76, voice(.60, (205, 330, 318, 300), (1.0, 1.12, 1.1), (.05, 7.5), .32, (.7, 1, 1, .9), 2), .74)
    # ---- into his eye, and nothing more
    for k, t in enumerate(np.cumsum([0, .36, .32, .27, .22, .18, .14, .11])):
        if t < 1.5:
            add(E + .02 + t, f"mob/warden/heartbeat_{1 + k % 4}", .55 + .05 * k, 1 + .05 * k, until=white)
    n = int(1.6 * SR)
    x = np.linspace(0, 1, n)
    rise = band(rng.normal(0, 1, n), 300, 5000)
    f = 110 * 2 ** (3.2 * x ** 1.5)
    rise = rise / np.abs(rise).max() * .5 + .35 * np.sin(2 * np.pi * np.cumsum(f) / SR) + .25 * np.sin(2 * np.pi * np.cumsum(f * 1.498) / SR)
    lay(E, rise * x ** 2.2 * np.minimum(1, (1 - x) * n / (.01 * SR)), .72)
    o[int(white * SR):] = 0  # it is quiet
    # ---- good morning
    for t, nm, p, pan in ((.05, "mob/parrot/idle1", 1.25, -.6), (.95, "mob/parrot/idle3", 1.35, .6), (1.75, "mob/parrot/idle5", 1.2, -.3)):
        add(M + t - .15, nm, .13, p, pan)
    add(M + .02, "block/wooden_door/open1", .42)
    for k in range(3):
        add(M + .28 + .17 * k, f"step/grass{k + 1}", .26, 1.0, .2)
    lay(M + .84, voice(.60, (150, 200, 235, 170), (.80, .74, .9), (.015, 4), .08, (.2, 1, .8, .1), 6), .26, .2)
    n0 = int((A - M - .3) * 13)
    for k in range(n0):  # his teeth
        lay(M + .30 + k / 13 + rng.uniform(0, .012), tick(2300 + 500 * (k % 2), .085), 1, -.3)
    # ---- again
    lay(A, thump(.9, .7, 32))
    lay(A + .06, voice(.50, (160, 215, 190, 130), (.80, .74, .9), (.015, 4), .08, (.2, 1, .8, .1), 7), .28, .2)
    for k in range(10):
        lay(A + .1 + k / 13, tick(2300 + 500 * (k % 2), .085), 1, -.3)
    lay(A + .90, voice(.85, (215, 345, 365, 350, 330), (1.0, 1.10, 1.12, 1.08), (.05, 7.0), .36, (.7, 1, 1, 1, .95), 3), .95)
    lay(A + .92, thump(.7, .8, 34))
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
