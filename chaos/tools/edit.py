#!/usr/bin/env python3
"""Makes the video out of the takes: edit.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture]

A wide picture in the middle, the same blurred behind it, and whose video it is. No words and no music.
The sounds are the game's own; only the engines, the deep part of the blasts and the ringing in the ears are made here.
"""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FPS, W, H, SR = 60, 1080, 1920, 48000
WIDE, TALL, TOP_AT = 1080, 608, 656  # the picture in the middle
TAKES, TEX, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]) / "assets/minecraft/textures", Path(sys.argv[3]), sys.argv[4]
EVERY = int(sys.argv[5]) if len(sys.argv) > 5 else 1
# two videos: what is added to the name, the first cut, the one after the last, and how much faster than it was played
PARTS = [("", 0, 5, 1.5), ("-mine", 5, 6, 1.0)]
if len(sys.argv) > 6:  # only the one of that name
    PARTS = [p for p in PARTS if p[0] == sys.argv[6]]
MARK_TEXT = "@Minefoot"
WHITE = (255, 255, 255)

# take, first picture, last picture (none: to the end), brighter, and seconds of black after it
CUTS = [("village", 111, None, 1.0, 0.0), ("cave", 0, None, 1.35, 0.0), ("domain", 0, None, 1.0, 0.2), ("plains", 0, 434, 1.5, 0.2), ("dusk", 0, None, 1.12, 0.4), ("mine", 0, None, 1.3, 0.4)]
KINDS = ["heli", "plane", "heli", "plane", "heli", "plane", "heli", "plane", "plane", "heli"]  # as Takes sends them


def table(take, name):
    return [l.split("\t") for l in (TAKES / take / name).read_text().splitlines()]


FRAMES = {c[0]: table(c[0], "frames.tsv") for c in CUTS}
MARKS = {}
for take, *_ in CUTS:
    MARKS[take] = {}
    for at, what in table(take, "marks.tsv"):
        MARKS[take].setdefault(what, []).append(int(at))
LONG = [(c[2] if c[2] is not None else len(FRAMES[c[0]])) - c[1] for c in CUTS]
BLACK = [round(c[4] * FPS) for c in CUTS]
START = np.concatenate([[0], np.cumsum([a + b for a, b in zip(LONG, BLACK)])]).astype(int)


# ---------------------------------------------------------------- what is laid over it
@lru_cache(None)
def mark():
    """Whose it is: half seen through, inside the picture itself, so that it cannot be cut off with what is round it."""
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Bold.otf", 46)
    box = font.getbbox(MARK_TEXT, stroke_width=3)
    out = Image.new("RGBA", (box[2] - box[0], box[3] - box[1]), (0, 0, 0, 0))
    ImageDraw.Draw(out).text((-box[0], -box[1]), MARK_TEXT, font=font, fill=(255, 255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0, 255))
    out.putalpha(out.split()[3].point(lambda v: v * 62 // 100))
    return out


@lru_cache(None)
def pointer():
    """The arrow of a mouse, as anybody has it."""
    s = 8
    shape = [(0, 0), (0, 17), (4, 13.4), (6.8, 19.6), (9.4, 18.5), (6.7, 12.4), (12, 12.2)]
    im = Image.new("RGBA", (16 * s, 22 * s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    pts = [((x + 1.2) * s, (y + 1.2) * s) for x, y in shape]
    d.polygon(pts, fill="white")
    d.line(pts + pts[:2], fill="black", width=round(1.3 * s), joint="curve")
    return im.resize((32, 44), Image.LANCZOS)


# ---------------------------------------------------------------- the pictures
def flash(im, how, color=(255, 255, 255)):
    return Image.blend(im, Image.new("RGB", im.size, color), max(0, min(1, how))) if how > 0 else im


def lift(im, by):
    """Brighter where it is dark, and hardly where it is not."""
    if by == 1:
        return im
    v = np.arange(256) / 255
    v = v ** (1 / by)
    lut = (255 * np.clip(v + 0.22 * v * (1 - v) * (2 * v - 0.55), 0, 1)).astype(np.uint8)
    return im.point(list(lut) * 3)


def picture(n):
    k = int(np.searchsorted(START, n, side="right") - 1)
    take, first, _, bright, _ = CUTS[k]
    age = n - START[k]
    if age >= LONG[k]:
        return bytes(W * H * 3)
    i = first + age
    im = Image.open(TAKES / take / f"{i:05d}.png").convert("RGB").resize((WIDE, TALL), Image.LANCZOS)
    marks = MARKS[take]
    menu = take == "mine" and i >= marks["pause"][0]
    im = lift(im, bright if not menu or i < marks["click"][0] else 1.0)
    if take == "village":
        last = max(marks["heli"] + marks["plane"])
        for hit in marks["heli"] + marks["plane"]:
            much, lasts = (1.0, 20) if hit == last else (0.4, 6)
            if 0 <= i - hit < lasts:
                im = flash(im, much * (1 - (i - hit) / lasts) ** 1.6, (255, 250, 235))
    if take == "cave":
        since = i - (len(FRAMES[take]) - 9)
        im = flash(im, since / 8, (0, 0, 0))
    if take == "domain":
        im = flash(im, 1 - i / 14, (0, 0, 0))
    plain = im.copy()
    if menu:
        x, y = float(FRAMES[take][i][3]), float(FRAMES[take][i][4])
        down = any(0 <= i - c + 2 < 7 for c in marks["click"])
        p = pointer() if not down else pointer().resize((28, 39), Image.LANCZOS)
        im.paste(p, (round(x * WIDE) - 2, round(y * TALL) - 2), p)
    cut = plain.crop((WIDE // 2 - 171, 0, WIDE // 2 + 171, TALL)).resize((108, 192), Image.BILINEAR).filter(ImageFilter.GaussianBlur(3.2))
    whole = Image.fromarray((np.asarray(cut.resize((W, H), Image.BICUBIC)) * 0.85).astype(np.uint8))
    im.paste(mark(), (WIDE - mark().width - 28, 24), mark())
    whole.paste(im, (0, TOP_AT))
    return np.asarray(whole).tobytes()


# ---------------------------------------------------------------- the sound
OBJECTS = {}
for index in (ASSETS / "indexes").glob("*.json"):
    OBJECTS.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    key = OBJECTS[f"minecraft/sounds/{name.split(':')[-1]}.ogg"]["hash"]
    data = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(data, np.float32).reshape(-1, 2)


def low(x, hz):
    """Only what is lower than that."""
    f = np.fft.rfft(x, axis=0)
    at = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(f * (1 / (1 + (at / hz) ** 4))[(...,) + (None,) * (x.ndim - 1)], len(x), axis=0)


def mix():
    out = np.zeros((int((START[-1] / FPS + 8) * SR), 2), np.float32)
    rng = np.random.default_rng(3)

    def lay(at, data, loud=1.0, pan=(1, 1)):
        k = int(at * SR)
        if data.ndim == 1:
            data = np.repeat(data[:, None], 2, 1)
        data = data[max(0, -k):max(0, len(out) - k)]
        k = max(0, k)
        out[k:k + len(data)] += (data * loud * np.array(pan)).astype(np.float32)

    def add(at, name, loud, pitch=1.0, pan=(1, 1), until=None, mono=False):
        data = sound(name)
        if mono:
            data = np.repeat(data.mean(1, keepdims=True), 2, 1)
        steps = np.arange(0, len(data) - 1, pitch)
        data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1)
        if until is not None:  # not heard on after a cut, but for a short end
            n, fade = max(0, int((until - at) * SR)), int(0.08 * SR)
            data = data[:n + fade].copy()
            if len(data) > n:
                data[n:] *= np.linspace(1, 0, fade)[:len(data) - n, None]
        lay(at, data, loud, pan)

    def loop(name, seconds, env, pitch):
        """On and on; how loud and how high at each moment of it."""
        data = sound(name).mean(1)
        n = int(seconds * SR)
        part = np.linspace(0, 1, n)
        speed = np.interp(part, np.linspace(0, 1, len(pitch)), pitch)
        return np.interp(np.cumsum(speed) % (len(data) - 1), np.arange(len(data)), data) * np.interp(part, np.linspace(0, 1, len(env)), env)

    def thump(strong, lasts):
        t = np.arange(int(lasts * SR)) / SR
        deep = np.sin(2 * np.pi * np.cumsum(28 + 60 * np.exp(-t * 7)) / SR) * np.exp(-t * 2.6 / lasts * 1.6)
        rush = low(rng.normal(0, 1, len(t)), 420) * np.exp(-t * 4 / lasts) * 2.2
        return (deep + rush) * strong * np.minimum(1, t * 400)

    # what the game itself was heard to do
    for k, (take, first, _, _, _) in enumerate(CUTS):
        begins, ends = START[k] / FPS, (START[k] + LONG[k]) / FPS
        close = {}
        for at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, how in table(take, "sounds.tsv"):
            i = float(at) * FPS
            if how == "loop" or "/music/" in name or "ambient/cave" in name or take in ("plains", "dusk") and ("trial_spawner" in name or "minecart" in name) or i < first or i >= first + LONG[k]:
                continue
            way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
            far = np.linalg.norm(way)
            loud, pan = min(float(volume), 1.0), (1, 1)
            if how == "there":
                loud *= max(0.0, 1 - far / float(reach))
                turned = np.radians(float(yaw))
                side = float(way[[0, 2]] @ np.array([-np.cos(turned), -np.sin(turned)])) / max(far, 1.0)
                pan = (1 - 0.5 * max(side, 0), 1 + 0.5 * min(side, 0))
            if take == "mine":  # there is nothing else to be heard, and so it should be
                loud *= 3.2 if "step/stone" in name else 1.5 if "dig/" in name else 1
            crowd = 3
            if take in ("plains", "dusk") and "step/" in name:  # somebody in iron who runs, and no other sound for miles
                loud = 5.5
                add(begins + (i - first) / FPS, f"item/armor/equip_iron{round(i) % 6 + 1}", 0.10, 1.3, until=ends)
            if take == "plains" and ("bow" in name or "shield/block" in name) and i > MARKS[take]["burst"][0]:  # hundreds of them
                loud, crowd = loud * 0.3, 1
            same = (round(i), name)
            close[same] = close.get(same, 0) + 1
            if loud < 0.01 or close[same] > crowd:
                continue
            add(begins + (i - first) / FPS, name, loud, float(pitch), pan, ends, how == "there")

    def when(take, picture):
        k = [c[0] for c in CUTS].index(take)
        return (START[k] + picture - CUTS[k][1]) / FPS

    # ---- the village: engines by how far away they are
    v = FRAMES["village"]
    crashes = sorted((when("village", at), kind) for kind in ("heli", "plane") for at in MARKS["village"][kind])
    for m, kind in enumerate(KINDS):
        far = np.array([float(f[3 + m]) for f in v])
        on = np.flatnonzero(far >= 0)
        begins, seconds = when("village", on[0]) - 1.0, len(on) / FPS + 1.0  # heard before they are seen
        far = np.concatenate([np.linspace(far[on[0]] * 1.5, far[on[0]], 60), far[on]])
        near = np.clip(1.25 - far / (70 if kind == "heli" else 135), 0.0, 1) ** 1.7
        t = np.arange(int(seconds * SR)) / SR
        env = np.interp(t, np.arange(len(near)) / FPS, near) * np.minimum(1, t / 0.8)
        speed = np.interp(t, np.arange(len(far)) / FPS, np.convolve(np.gradient(far, 1 / FPS), np.ones(9) / 9, "same"))
        higher = np.clip(1 - speed / 340, 0.85, 1.3) * (0.92 + 0.035 * m)
        noise = low(rng.normal(0, 1, len(t)), 900) * 3
        if kind == "heli":  # blades that beat the air, and an engine that is about to give up
            beat = np.cumsum(11.5 * higher * (1 + 0.10 * np.sin(t * 9) * (t / t[-1]))) / SR
            chop = np.exp(-(beat % 1) * 7)
            whine = np.sin(2 * np.pi * np.cumsum(610 * higher * (1 + 0.05 * np.sin(t * 13) + 0.25 * (t / t[-1]) ** 3)) / SR) * 0.05
            data = (noise * chop * 0.75 + low(chop - chop.mean(), 160) * 1.6 + whine) * env
        else:  # old engines in a dive that only gets steeper
            data = np.zeros(len(t))
            for hz in (81, 83.5, 87, 90):
                phase = np.cumsum(hz * higher * (1 + 0.55 * (t / t[-1]) ** 2)) / SR
                data += low(((phase % 1) - 0.5) * 2, 1500) * 0.42
            howl = np.sin(2 * np.pi * np.cumsum(higher * (420 + 780 * (t / t[-1]) ** 1.6 + 8 * np.sin(t * 40))) / SR) * 0.16 * (t / t[-1])
            data = (data + howl + noise * 0.5 * (t / t[-1])) * env
        fade = int(0.02 * SR)
        data[-fade:] *= np.linspace(1, 0, fade)
        lay(begins, data, 0.30 if kind == "heli" else 0.34, (1, 0.65) if m % 2 else (0.65, 1))
    plane = crashes[-1][0]
    for i, (at, kind) in enumerate(crashes[:-1]):
        lay(at, thump(0.55, 1.2))
        add(at, f"random/explode{i % 4 + 1}", 0.75, 0.62 + 0.05 * (i % 4), ((1, 0.6), (0.6, 1))[i % 2])
    lay(plane, thump(1.3, 2.4))
    lay(plane + 0.25, thump(0.6, 1.4))
    for name, pitch in (("random/explode1", 0.55), ("random/explode3", 0.65), ("ambient/weather/thunder2", 0.75), ("ambient/weather/thunder3", 0.95)):
        add(plane, name, 0.9, pitch)
    for i in range(16):  # what comes down again
        add(plane + 0.6 + rng.uniform(0, 1.2), ("step/stone1", "step/grass3", "block/iron_trapdoor/close2", "random/bowhit2")[i % 4], rng.uniform(0.15, 0.4), rng.uniform(0.5, 0.9), (rng.uniform(0.3, 1), rng.uniform(0.3, 1)))
    end = (START[0] + LONG[0]) / FPS
    # the ears after that: everything dull for a while, and a tone in them
    a, b = int((plane + 0.4) * SR), int((plane + 1.7) * SR)
    dull = low(out[a:b].astype(np.float64), 480)
    part = np.clip(np.minimum(np.linspace(0, 6, b - a), np.linspace(2.2, 0, b - a)), 0, 1)[:, None]
    out[a:b] = (out[a:b] * (1 - part) + dull * 1.1 * part).astype(np.float32)
    t = np.arange(int(2.2 * SR)) / SR
    lay(plane + 0.2, np.sin(2 * np.pi * 3950 * t) * np.minimum(1, t * 5) * np.exp(-t * 1.7), 0.07)
    for i in range(5):  # boots, and at last the rifles
        for s in range(6):
            add(plane + 1.1 + 0.08 * i + s * 0.24 + rng.uniform(-0.02, 0.02), f"step/grass{rng.integers(1, 7)}", 0.12 + 0.07 * s, rng.uniform(0.8, 0.95), (rng.uniform(0.5, 1), rng.uniform(0.5, 1)))
        at = plane + 2.5 + 0.13 * i
        pan = [(1, 1), (1, 0.45), (0.45, 1), (0.9, 0.6), (0.6, 0.9)][i]
        add(at, "item/crossbow/loading_middle1", 0.7, 1.25, pan, end)
        add(at + 0.05, "block/iron_trapdoor/close1", 0.55, 1.9, pan, end)
        add(at + 0.13, "block/iron_door/close2", 0.35, 2.2, pan, end)
    add(end - 0.36, "block/iron_trapdoor/close3", 0.95, 1.55, until=end)
    add(end - 0.28, "item/crossbow/loading_end", 0.9, 1.1, until=end)

    # ---- the cave
    c = MARKS["cave"]
    begins, end = when("cave", 0), when("cave", LONG[1])
    add(begins, "ambient/cave/cave13", 0.35, 1.0, until=end)
    add(begins + 1.0, "mob/skeleton/say1", 0.35, 0.9, mono=True)
    turns, hands, claps, dark = (when("cave", c[w][0]) for w in ("turns", "hands", "claps", "dark"))
    for i in range(4):
        add(turns + i * 0.11, f"block/bone_block/step{i % 4 + 1}", 0.6, 0.7 + 0.05 * i)
    add(turns + 0.3, "mob/skeleton/say2", 0.7, 0.6)
    add(hands + 0.24, "random/bowhit1", 0.35, 0.7)  # its bow on the floor
    add(hands + 0.25, "block/bone_block/step2", 0.4, 0.9)
    add(claps, "block/bell/bell_use01", 0.8, 0.5)
    add(claps, "item/mace/smash_ground1", 0.7, 0.7)
    lay(claps, thump(0.5, 1.0))
    n = int((dark + 0.45 - claps) * SR)
    lay(claps, low(rng.normal(0, 1, n), 700) * np.linspace(0, 1, n) ** 2 * 2.6, 0.5)
    add(dark, "block/respawn_anchor/deplete1", 0.7, 0.6)

    # ---- where the arrows are
    d = MARKS["domain"]
    begins, end = when("domain", 0), when("domain", LONG[2])
    lay(begins - 0.02, thump(1.1, 1.8))
    add(begins, "block/end_portal/endportal", 0.32, 0.6, until=end)
    seconds = LONG[2] / FPS
    lay(begins, loop("item/elytra/elytra_loop", seconds, [0.22, 0.26, 0.2, 0.12, 0.12], [1.2, 1.3, 1.2, 1.0, 1.0]))
    lay(begins, loop("item/elytra/elytra_loop", seconds, [0.12, 0.14, 0.16], [0.35, 0.4, 0.45]))
    for i in range(26):  # ten thousand of them that tremble a little
        add(begins + rng.uniform(0, 1.6), f"item/armor/equip_iron{i % 6 + 1}", rng.uniform(0.03, 0.10), rng.uniform(1.5, 2.0), (rng.uniform(0.2, 1), rng.uniform(0.2, 1)), end)
    arm, turned, shot = (when("domain", d[w][0]) for w in ("arm", "turned", "shot"))
    add(arm, "mob/skeleton/say3", 0.8, 0.55)
    for i in range(30):  # all of them at once, look here
        add(turned + rng.uniform(0, 0.36), f"item/armor/equip_iron{i % 6 + 1}", 0.3, rng.uniform(1.2, 1.9), (rng.uniform(0.3, 1), rng.uniform(0.3, 1)), end)
    add(turned + 0.38, "mob/warden/heartbeat_1", 1.0, 0.8, until=end)
    for i in range(14):
        add(shot + rng.uniform(0, 0.1), "random/bow", 0.5, rng.uniform(0.6, 1.0), (rng.uniform(0.4, 1), rng.uniform(0.4, 1)), end)
    n = int((end - shot) * SR)
    lay(shot, low(rng.normal(0, 1, n), 2600) * np.linspace(0.1, 1, n) ** 1.6, 0.7)
    for i in range(5):
        add(end - 0.015 + i * 0.012, f"random/bowhit{i % 4 + 1}", 0.8, 0.7 + 0.08 * i, until=end + 0.2)
    last = thump(0.8, 0.5)[:int(0.28 * SR)]  # gone before the next one begins
    last[-int(0.03 * SR):] *= np.linspace(1, 0, int(0.03 * SR))
    lay(end, last)

    # ---- the plains at night
    q = MARKS["plains"]
    rattle, shot, burst, breaks, dead = (when("plains", q[w][0]) for w in ("rattle", "shot", "burst", "breaks", "dead"))
    end = when("plains", LONG[3])
    begins = when("plains", 0)
    for name, peak in (("block/firefly_bush/firefly_bush1", 0.16), ("block/firefly_bush/firefly_bush10", 0.12), ("block/dry_grass/wind2", 0.10)):  # a night outside
        add(begins, name, peak / np.abs(sound(name)).max(), 1.0, until=dead)
    add(rattle, "mob/skeleton/say1", 6.5, 1.0, (1, 0.5), mono=True)
    add(rattle + 1.15, "mob/skeleton/say3", 4.0, 1.0, mono=True)
    add(shot - 0.5, "mob/skeleton/say2", 5.0, 1.0, mono=True)
    add(shot, "random/bow", 0.9, 1.0)
    at = burst
    while at < end - 0.1:  # a bow that has become something else
        part = min(1, (at - burst) / (breaks - burst))
        quiet = 1 if at < dead else 0.35
        add(at, "random/bow", 0.8 * quiet, 1.1 + 0.5 * part + rng.uniform(-0.08, 0.08), (rng.uniform(0.6, 1), rng.uniform(0.6, 1)), end)
        lay(at, thump(0.55 * quiet, 0.12))
        at += 0.031
    n = int((dead - burst) * SR)
    lay(burst, low(rng.normal(0, 1, n), 3000) * np.linspace(0.3, 1, n), 0.45)  # what all of them do to the air
    add(breaks, "random/break", 1.0, 0.8)
    add(breaks, "item/shield/block4", 1.0, 0.6)
    lay(dead, thump(1.0, 1.2))
    add(dead, "damage/hit2", 1.0, 0.9)
    add(dead + 0.75, "mob/skeleton/say3", 6.0, 0.9, until=end, mono=True)

    # ---- the enderman at dusk
    k = MARKS["dusk"]
    begins, end = when("dusk", 0), when("dusk", LONG[4])
    strike, comes, seizes, lifts, screams, snaps, dead, goes = (when("dusk", k[w][0]) for w in ("strike", "comes", "seizes", "lifts", "screams", "snaps", "dead", "goes"))
    for name, peak in (("block/firefly_bush/firefly_bush10", 0.10), ("block/dry_grass/wind2", 0.14), ("block/dry_grass/wind5", 0.10)):
        add(begins, name, peak / np.abs(sound(name)).max(), 1.0, until=snaps)
    add(begins + 0.5, "mob/endermen/idle3", 0.35, 0.8, (0.7, 1), mono=True)
    add(strike - 1.6, "mob/endermen/stare", 0.45, 1.0, until=strike + 0.05)  # it has seen them
    add(strike, "entity/player/attack/sweep2", 0.8, 1.0)
    add(strike + 0.05, "mob/endermen/portal", 0.9, 1.0)
    add(comes, "mob/endermen/portal2", 0.9, 0.75)
    lay(comes, thump(0.45, 1.0))
    add(comes + 0.25, "mob/endermen/idle5", 0.9, 0.55, mono=True)
    n = int((seizes - comes) * SR)
    lay(comes, low(rng.normal(0, 1, n), 260) * np.linspace(0, 1, n) ** 2 * 4, 0.35)  # it only gets taller
    lay(seizes + 0.05, thump(1.0, 1.0))
    add(seizes + 0.04, "entity/player/attack/strong3", 1.0, 0.7)
    add(seizes + 0.06, "item/armor/equip_iron3", 1.0, 0.8)
    add(lifts + 0.55, "block/iron_trapdoor/close2", 0.35, 1.9, (1, 0.6))  # the sword
    at = lifts
    while at < snaps - 0.05:  # somebody in iron who kicks
        add(at, f"item/armor/equip_iron{rng.integers(1, 7)}", rng.uniform(0.15, 0.4), rng.uniform(0.9, 1.4), (rng.uniform(0.6, 1), rng.uniform(0.6, 1)), snaps + 0.02)
        at += rng.uniform(0.09, 0.17)
    at, every = lifts + 0.1, 0.48
    while at < snaps - 0.1:
        add(at, "mob/warden/heartbeat_1", 0.9, 0.9, until=snaps + 0.02)
        at += every
        every = max(0.27, every * 0.9)
    add(screams, "mob/endermen/scream2", 0.75, 0.75, until=snaps + 0.02)
    add(screams + 0.1, "mob/endermen/scream1", 0.45, 0.55, until=snaps + 0.02)
    for name, pitch in (("block/bone_block/break1", 0.6), ("block/bone_block/break3", 0.8), ("random/break", 0.6)):
        add(snaps + 0.02, name, 1.0, pitch)
    lay(snaps + 0.02, thump(1.1, 0.9))
    add(dead + 0.22, "damage/fallbig", 0.9, 0.8)
    add(dead + 0.6, "mob/endermen/idle1", 0.7, 0.6, mono=True)
    add(goes, "mob/endermen/portal", 0.9, 0.8, until=end + 0.25)

    # ---- the mine
    m = MARKS["mine"]
    begins = when("mine", 0)
    first, second, third, seen, pause = (when("mine", m[w][0]) for w in ("first", "second", "third", "seen", "pause"))
    # the game's own sounds and nothing done to them: the hiss as low as a creeper's is, from where it is loud, and its caves
    yaws = [float(f[1]) for f in FRAMES["mine"]]

    def hiss(mark, late, pan, until):
        turns = next(i for i in range(mark, len(yaws)) if abs(yaws[i] - yaws[mark]) > 3)  # they are off a tenth of a second after it
        data = sound("random/fuse").mean(1)[int(0.25 * SR):]
        data = np.interp(np.arange(0, len(data) - 1, 0.5), np.arange(len(data)), data)
        at = when("mine", turns) - 0.1 + late
        data = data[:int((until - at) * SR)] * np.minimum(1, np.arange(len(data[:int((until - at) * SR)])) / (0.02 * SR))
        data[-int(0.15 * SR):] *= np.linspace(1, 0, int(0.15 * SR))
        lay(at, data, 1.7, pan)

    nobody = [when("mine", i) for i in m["nobody"]]
    hiss(m["first"][0], 0, (0.75, 1), second)
    add(nobody[0] + 0.35, "ambient/cave/cave1", 0.9, 1.0, until=second)
    hiss(m["second"][0], 0, (1, 0.75), third)
    add(nobody[1] - 0.2, "ambient/cave/cave5", 0.75, 1.0, until=third)
    for late, pan in ((0, (1, 0.8)), (0.12, (0.4, 1)), (0.26, (1, 0.4))):  # and now it is not one
        hiss(m["third"][0], late, pan, seen + 0.8)
    lay(seen, thump(0.55, 1.2))
    add(seen, "block/bell/resonate", 0.35, 0.55, until=pause)
    for i, name in enumerate(("mob/zombie/say1", "mob/skeleton/say1", "mob/spider/say2", "mob/zombie/say3", "mob/zombie/say2")):
        add(seen + 0.1 + i * 0.16, name, 0.45, 0.85, (rng.uniform(0.4, 1), rng.uniform(0.4, 1)), pause, mono=True)
    for i in range(2):
        add(seen + 0.45 + i * 0.5, "mob/warden/heartbeat_2", 0.9, 0.9 + 0.08 * i, until=pause)
    for i in m["click"]:
        add(when("mine", i), "random/click_stereo", 0.4)
    out[int((when("mine", LONG[5]) + 0.12) * SR):] = 0
    return np.tanh(out[:int(START[-1] / FPS * SR)] * 1.1)


def main():
    sound_all = mix().astype(np.float32)
    for (take, *_), s, n in zip(CUTS, START, LONG):
        print(f"{s / FPS:6.2f} s  {take:8} {n / FPS:5.2f} s  " + "  ".join(f"{w} {(s + i[0]) / FPS:.2f}" for w, i in MARKS[take].items()))
    for name, a, b, speed in PARTS:
        out = str(Path(OUT).with_name(Path(OUT).stem + name + ".mp4"))
        first, after = int(START[a]), int(START[b])
        noise = Path(out).with_suffix(".f32")
        sound_all[int(first / FPS * SR):int(after / FPS * SR)].tofile(noise)
        faster = f"atempo={speed}," if speed != 1 else ""
        print(f"{out}: {(after - first) / FPS / speed:.2f} s at {speed} times the speed")
        write = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / EVERY), "-i", "-", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(noise),
                                  "-af", faster + "loudnorm=I=-15:TP=-1.5:LRA=14", "-ar", str(SR), "-c:v", "libx264", "-preset", "medium" if EVERY == 1 else "veryfast", "-crf", "19", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k",
                                  "-movflags", "+faststart", "-shortest", out], stdin=subprocess.PIPE)
        with Pool(4) as pool:
            for data in pool.imap(picture, [first + int(n * speed) for n in range(0, int((after - first) / speed), EVERY)], chunksize=8):
                write.stdin.write(data)
        write.stdin.close()
        if write.wait():
            raise SystemExit("ffmpeg failed")
        noise.unlink()


if __name__ == "__main__":
    main()
