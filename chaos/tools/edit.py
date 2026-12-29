#!/usr/bin/env python3
"""Makes the video out of the takes: edit.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture]

A wide picture in the middle, the same blurred behind it, and whose video it is. No words but how many arrows there are, and no music.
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
MARK_TEXT = "@Minefoot"
WHITE = (255, 255, 255)

# take, first picture, last picture (none: to the end), brighter, and seconds of black after it
CUTS = [("village", 0, None, 1.0, 0.0), ("cave", 0, None, 1.3, 0.12), ("domain", 0, 492, 1.0, 0.75), ("mine", 0, None, 1.25, 0.8)]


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


# ---------------------------------------------------------------- letters
FONT = Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]


@lru_cache(None)
def letter(c):
    i = ord(c)
    g = FONT.crop((i % 16 * 8, i // 16 * 8, i % 16 * 8 + 8, i // 16 * 8 + 8))
    box = g.getbbox()
    return g, 4 if box is None else box[2] + 1


@lru_cache(4096)
def words(text, size, color):
    """In the letters of the game, with their shadow."""
    m = Image.new("L", (sum(letter(c)[1] for c in text) + 2, 10), 0)
    x = 0
    for c in text:
        g, w = letter(c)
        m.paste(g, (x, 0), g)
        x += w
    out = Image.new("RGBA", m.size, (0, 0, 0, 0))
    out.paste(tuple(c // 4 for c in color) + (255,), (1, 1), m)
    out.paste(color + (255,), (0, 0), m)
    return out.resize((round(out.width * size), round(out.height * size)), Image.NEAREST)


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
        for what, much, lasts in (("heli", 0.55, 9), ("plane", 1.0, 26)):
            since = i - marks[what][0]
            if since >= 0:
                im = flash(im, much * (1 - since / lasts) ** 1.6 if since < lasts else 0, (255, 250, 235))
    if take == "cave":
        since = i - (len(FRAMES[take]) - 9)
        im = flash(im, since / 8, (0, 0, 0))
    if take == "domain":
        im = flash(im, 1 - i / 14, (0, 0, 0))
    plain = im.copy()
    if take == "domain":
        many = int(FRAMES[take][i][3])
        if many:
            tens = len(str(many)) - 1
            born = next(j for j in range(i, -1, -1) if int(FRAMES[take][j][3]) < 10 ** tens)
            pop = 1 + 0.35 * max(0, 1 - (i - born) / 9)
            t = words(f"{many:,}", 12, (255, 255, 255) if many < 9999 else (255, 70, 50))
            t = t.resize((round(t.width * pop), round(t.height * pop)), Image.NEAREST)
            im.paste(t, ((WIDE - t.width) // 2, 74 - t.height // 2), t)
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
            if how == "loop" or "/music/" in name or "ambient/cave" in name or i < first or i >= first + LONG[k]:
                continue
            way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
            far = np.linalg.norm(way)
            loud, pan = min(float(volume), 1.0), (1, 1)
            if how == "there":
                loud *= max(0.0, 1 - far / float(reach))
                turned = np.radians(float(yaw))
                side = float(way[[0, 2]] @ np.array([-np.cos(turned), -np.sin(turned)])) / max(far, 1.0)
                pan = (1 - 0.5 * max(side, 0), 1 + 0.5 * min(side, 0))
            same = (round(i), name)
            close[same] = close.get(same, 0) + 1
            if loud < 0.01 or close[same] > 3:
                continue
            add(begins + (i - first) / FPS, name, loud, float(pitch), pan, ends, how == "there")

    def when(take, picture):
        k = [c[0] for c in CUTS].index(take)
        return (START[k] + picture - CUTS[k][1]) / FPS

    # ---- the village: engines by how far away they are
    v = FRAMES["village"]
    for column, kind in ((3, "heli"), (4, "plane")):
        far = np.array([float(f[column]) for f in v])
        on = np.flatnonzero(far >= 0)
        begins, seconds = when("village", on[0]) - 0.7, len(on) / FPS + 0.7
        far = np.concatenate([np.linspace(far[on[0]] * 1.8, far[on[0]], 42), far[on]])
        near = np.clip(1.25 - far / (62 if kind == "heli" else 135), 0.0, 1) ** 1.7
        t = np.arange(int(seconds * SR)) / SR
        env = np.interp(t, np.arange(len(near)) / FPS, near)
        speed = np.interp(t, np.arange(len(far)) / FPS, np.convolve(np.gradient(far, 1 / FPS), np.ones(9) / 9, "same"))
        higher = np.clip(1 - speed / 340, 0.85, 1.3)
        noise = low(rng.normal(0, 1, len(t)), 900) * 3
        if kind == "heli":  # blades that beat the air, and an engine that is about to give up
            beat = np.cumsum(11.5 * higher * (1 + 0.10 * np.sin(t * 9) * (t / t[-1]))) / SR
            chop = np.exp(-(beat % 1) * 7)
            whine = np.sin(2 * np.pi * np.cumsum(610 * higher * (1 + 0.05 * np.sin(t * 13) + 0.25 * (t / t[-1]) ** 3)) / SR) * 0.05
            data = (noise * chop * 0.75 + low(chop - chop.mean(), 160) * 1.6 + whine) * env
            for i in range(int(seconds * 11.5 / 2)):
                add(begins + i * 2 / 11.5, f"mob/enderdragon/wings{i % 6 + 1}", 0.25 * float(np.interp(i * 2 / 11.5, t, env)), 1.7)
        else:  # four old engines in a dive that only gets steeper
            data = np.zeros(len(t))
            for hz in (81, 83.5, 87, 90):
                phase = np.cumsum(hz * higher * (1 + 0.55 * (t / t[-1]) ** 2)) / SR
                data += low(((phase % 1) - 0.5) * 2, 1500) * 0.42
            howl = np.sin(2 * np.pi * np.cumsum(420 + 780 * (t / t[-1]) ** 1.6 + 8 * np.sin(t * 40)) / SR) * 0.16 * (t / t[-1])
            data = (data + howl + noise * 0.5 * (t / t[-1])) * env
        fade = int(0.02 * SR)
        data[-fade:] *= np.linspace(1, 0, fade)
        lay(begins, data, 0.5 if kind == "heli" else 0.62)
    heli, plane = (when("village", MARKS["village"][w][0]) for w in ("heli", "plane"))
    lay(heli, thump(0.75, 1.6))
    add(heli, "ambient/weather/thunder1", 0.45, 0.8)
    add(heli + 0.02, "random/explode1", 0.9, 0.7)
    lay(plane, thump(1.3, 3.0))
    lay(plane + 0.35, thump(0.7, 1.8))
    for name, pitch in (("random/explode1", 0.55), ("random/explode3", 0.65), ("ambient/weather/thunder2", 0.6), ("ambient/weather/thunder3", 0.85)):
        add(plane, name, 0.9, pitch)
    for i in range(16):  # what comes down again
        add(plane + 0.9 + rng.uniform(0, 1.6), ("step/stone1", "step/grass3", "block/iron_trapdoor/close2", "random/bowhit2")[i % 4], rng.uniform(0.15, 0.4), rng.uniform(0.5, 0.9), (rng.uniform(0.3, 1), rng.uniform(0.3, 1)))
    end = (START[0] + LONG[0]) / FPS
    # the ears after that: everything dull for a while, and a tone in them
    a, b = int((plane + 0.55) * SR), int((plane + 2.7) * SR)
    dull = low(out[a:b].astype(np.float64), 480)
    part = np.clip(np.minimum(np.linspace(0, 6, b - a), np.linspace(2.2, 0, b - a)), 0, 1)[:, None]
    out[a:b] = (out[a:b] * (1 - part) + dull * 1.1 * part).astype(np.float32)
    t = np.arange(int(3.0 * SR)) / SR
    lay(plane + 0.3, np.sin(2 * np.pi * 3950 * t) * np.minimum(1, t * 5) * np.exp(-t * 1.25), 0.075)
    for i in range(5):  # boots, and at last the rifles
        for s in range(9):
            add(plane + 2.25 + 0.12 * i + s * 0.27 + rng.uniform(-0.02, 0.02), f"step/grass{rng.integers(1, 7)}", 0.10 + 0.05 * s, rng.uniform(0.8, 0.95), (rng.uniform(0.5, 1), rng.uniform(0.5, 1)))
        at = plane + 4.35 + 0.17 * i
        pan = [(1, 1), (1, 0.45), (0.45, 1), (0.9, 0.6), (0.6, 0.9)][i]
        add(at, "item/crossbow/loading_middle1", 0.7, 1.25, pan, end)
        add(at + 0.05, "block/iron_trapdoor/close1", 0.55, 1.9, pan, end)
        add(at + 0.13, "block/iron_door/close2", 0.35, 2.2, pan, end)
    add(end - 0.42, "block/iron_trapdoor/close3", 0.95, 1.55, until=end)
    add(end - 0.34, "item/crossbow/loading_end", 0.9, 1.1, until=end)

    # ---- the cave
    c = MARKS["cave"]
    begins, end = when("cave", 0), when("cave", LONG[1])
    add(begins, "ambient/cave/cave13", 0.35, 1.0, until=end)
    for at in (2.6, 4.4):
        add(begins + at, "mob/skeleton/say1", 0.28, 0.9, mono=True)
    turns, hands, dark = (when("cave", c[w][0]) for w in ("turns", "hands", "dark"))
    for i in range(5):
        add(turns + i * 0.13, f"block/bone_block/step{i % 4 + 1}", 0.55, 0.7 + 0.05 * i)
    add(turns + 0.55, "mob/skeleton/say2", 0.7, 0.6)
    add(hands + 0.12, "block/bell/bell_use01", 0.8, 0.5)
    add(hands + 0.12, "item/mace/smash_ground1", 0.7, 0.7)
    lay(hands + 0.12, thump(0.4, 1.0))
    n = int(0.75 * SR)
    lay(dark - 0.1, low(rng.normal(0, 1, n), 700) * np.linspace(0, 1, n) ** 2 * 2.6, 0.5)
    add(dark, "block/respawn_anchor/deplete1", 0.7, 0.6)

    # ---- where the arrows are
    d = MARKS["domain"]
    begins, end = when("domain", CUTS[2][1]), when("domain", CUTS[2][1] + LONG[2])
    many = np.array([int(f[3]) for f in FRAMES["domain"]])
    lay(begins - 0.02, thump(1.1, 2.4))
    add(begins, "block/end_portal/endportal", 0.32, 0.6, until=end)
    seconds = LONG[2] / FPS
    lay(begins, loop("item/elytra/elytra_loop", seconds, [0.1, 0.12, 0.16], [0.35, 0.4, 0.45]))
    said, last = 0, -9
    for i, m in enumerate(many):  # each one is heard, as long as there are not too many
        if m > said and i - last >= (1 if m < 60 else 2) and m < 9999:
            add(begins + i / FPS, "random/bow", 0.5 if m <= 10 else 0.32, rng.uniform(1.1, 1.5) + min(0.6, np.log10(m) * 0.13), (rng.uniform(0.4, 1), rng.uniform(0.4, 1)), end)
            last = i
        said = max(said, m)
    full = begins + int(np.argmax(many >= 9999)) / FPS
    swarm = np.interp(np.linspace(0, seconds, 200), [0, 2.5, 4.8, full - begins, full - begins + 0.35, seconds], [0, 0.02, 0.22, 0.55, 0.12, 0.12])
    lay(begins, loop("item/elytra/elytra_loop", seconds, swarm, [1.2, 1.4, 1.9]))
    arm, turned, shot = (when("domain", d[w][0]) for w in ("arm", "turned", "shot"))
    add(arm + 0.1, "mob/skeleton/say3", 0.8, 0.55)
    for i in range(26):  # all of them at once, look here
        add(turned + rng.uniform(0, 0.42), f"item/armor/equip_iron{i % 6 + 1}", 0.3, rng.uniform(1.2, 1.9), (rng.uniform(0.3, 1), rng.uniform(0.3, 1)), end)
    add(turned + 0.45, "mob/warden/heartbeat_1", 1.0, 0.8, until=end)
    for i in range(14):
        add(shot + rng.uniform(0, 0.14), "random/bow", 0.5, rng.uniform(0.6, 1.0), (rng.uniform(0.4, 1), rng.uniform(0.4, 1)), end)
    n = int((end - shot) * SR)
    lay(shot, low(rng.normal(0, 1, n), 2600) * np.linspace(0.1, 1, n) ** 1.6, 0.7)
    for i in range(5):
        add(end - 0.015 + i * 0.012, f"random/bowhit{i % 4 + 1}", 0.8, 0.7 + 0.08 * i)
    lay(end, thump(0.8, 0.7))

    # ---- the mine
    m = MARKS["mine"]
    begins = when("mine", 0)
    first, second, third, seen, pause = (when("mine", m[w][0]) for w in ("first", "second", "third", "seen", "pause"))
    add(first - 0.62, "step/stone1", 0.42, 0.75, (1, 0.6), mono=True)
    add(first - 0.30, "step/stone4", 0.5, 0.7, (1, 0.6), mono=True)
    add(first + 0.45, "ambient/cave/cave1", 0.42, 1.0, until=second)
    add(second - 0.75, "step/stone2", 0.5, 0.7, (0.6, 1), mono=True)
    add(second - 0.45, "step/stone5", 0.6, 0.65, (0.6, 1), mono=True)
    add(second - 0.42, "block/bone_block/step2", 0.35, 0.7, (0.6, 1), mono=True)
    add(second + 0.4, "ambient/cave/cave5", 0.5, 1.0, until=third)
    for i in range(6):  # more and more feet, and then none
        add(third - 0.85 + i * 0.12, f"step/stone{i % 6 + 1}", 0.35 + 0.06 * i, 0.6 + 0.04 * (i % 3), (rng.uniform(0.5, 1), rng.uniform(0.5, 1)), mono=True)
    lay(seen, thump(0.55, 1.2))
    add(seen, "block/bell/resonate", 0.35, 0.55, until=pause)
    for i in range(3):
        add(seen + 0.55 + i * 0.62, "mob/warden/heartbeat_2", 0.9, 0.9 + 0.08 * i, until=pause)
    for i in m["click"]:
        add(when("mine", i), "random/click_stereo", 0.4)
    out[int((when("mine", LONG[3]) + 0.12) * SR):] = 0
    return np.tanh(out[:int(START[-1] / FPS * SR)] * 1.1)


def main():
    noise = Path(OUT).with_suffix(".f32")
    mix().astype(np.float32).tofile(noise)
    for (take, *_), s, n in zip(CUTS, START, LONG):
        print(f"{s / FPS:6.2f} s  {take:8} {n / FPS:5.2f} s  " + "  ".join(f"{w} {(s + i[0]) / FPS:.2f}" for w, i in MARKS[take].items()))
    print(f"{START[-1] / FPS:6.2f} s in all")
    write = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / EVERY), "-i", "-", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(noise),
                              "-af", "loudnorm=I=-15:TP=-1.5:LRA=14", "-ar", str(SR), "-c:v", "libx264", "-preset", "medium" if EVERY == 1 else "veryfast", "-crf", "19", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", "-shortest", OUT], stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for data in pool.imap(picture, range(0, START[-1], EVERY), chunksize=8):
            write.stdin.write(data)
    write.stdin.close()
    if write.wait():
        raise SystemExit("ffmpeg failed")
    noise.unlink()


if __name__ == "__main__":
    main()
