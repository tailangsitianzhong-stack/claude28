"""Everything together: edit.py <film> <drawings> <rooms> <textures> <sounds> <music> <out.mp4> [nth picture] [from second] [to second]

<film>: the pictures of the game with notes.tsv; <drawings>: mobs/ and steve/ from mobs.py and steve.py; <rooms>: pictures of the chamber (TRIAL=look).
<sounds>: files of the game, `/` in their names written as `__`; `edit.py list <film>` tells which are needed.
Everything is counted in beats of the music.
"""
import os
import subprocess
import sys
import tempfile
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

FPS, R = 60, 48000
W, H, MARK = 1080, 1920, "@Minefoot"
BEAT, DROP = .3325, 8.395  # of the music: 180 a minute; where it breaks loose
FACE, LINE, ONE, LAST, END = 12, 16, 22, 32, 38  # beats: his face, all in rows, one by one, the breeze (second break), over
SWING = 40  # drawings for two beats
START = DROP - LINE * BEAT

# name, words behind, room, two colours (light side and dark side, red green blue), what flies round
MOBS = [
    ("zombie_baby", "BABY ZOMBIE", 5, (176, 255, 92), (255, 236, 90), ("rotten_flesh", "carrot")),
    ("husk", "HUSK", 2, (255, 214, 92), (255, 150, 60), ("sand", "sand")),
    ("stray", "STRAY", 9, (120, 224, 255), (196, 240, 255), ("arrow_slow", "snowball")),
    ("bogged", "BOGGED", 10, (120, 214, 110), (214, 230, 110), ("arrow_poison", "red_mushroom")),
    ("spider", "SPIDER", 11, (255, 84, 74), (255, 140, 70), ("cobweb", "spider_eye")),
    ("breeze", "BREEZE", 14, (176, 132, 255), (110, 190, 255), ("wind_charge", "breeze_rod")),
]
VOICES = {"zombie_baby": "mob/zombie/say1", "husk": "mob/husk/idle1", "stray": "mob/stray/idle1", "bogged": "mob/bogged/ambient1", "spider": "mob/spider/say1", "breeze": "mob/breeze/idle_air1"}
MORE = ["mob/chicken/plop", "mob/breeze/slide1", "mob/breeze/jump1", "item/elytra/elytra_loop", *VOICES.values()]
FILM = DRAWN = ROOMS = TEX = None


def notes(folder):
    when, heard, marks = [], [], {}
    for line in (Path(folder) / "notes.tsv").read_text().splitlines():
        k, what, *rest = line.split("\t")
        if what == "picture":
            when.append(float(rest[0]))
        elif what == "sound":
            if int(k) > 0 and float(rest[2]) > .01:
                heard.append((int(k), rest[1].removeprefix("minecraft:"), float(rest[2]), float(rest[3]), float(rest[4])))
        elif not rest:
            marks[what] = int(k)
    when = np.array(when)
    return when, [(when[min(k, len(when) - 1)], *more) for k, *more in heard], {k: when[v] for k, v in marks.items()}


# ---- pictures that are used again and again

@lru_cache(None)
def letters(words, dot):
    """Words in the game's letters, as a mask."""
    font = np.array(Image.open(f"{TEX}/font/ascii.png").convert("RGBA"))[..., 3] > 0
    rows = []
    for c in words:
        if c == " ":
            rows.append(np.zeros((8, 4), bool))
            continue
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    return np.repeat(np.repeat(np.concatenate(rows, 1), dot, 0), dot, 1).astype(np.float32)


def rimmed(a, wide, colour):
    """A cut out picture (colours times alpha, 0..1) with an edge like a sticker."""
    a = cv2.copyMakeBorder(a, wide, wide, wide, wide, cv2.BORDER_CONSTANT)
    around = cv2.dilate((a[..., 3] > .8).astype(np.float32), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * wide + 1, 2 * wide + 1)))
    around = cv2.GaussianBlur(around, (0, 0), .8)
    edge = np.dstack([around * c for c in colour] + [around])
    return a + edge * (1 - a[..., 3:])


@lru_cache(None)
def item(name):
    """Something that flies round them, 16 points made 13 times as large."""
    def get(path):
        a = np.array(Image.open(f"{TEX}/{path}.png").convert("RGBA")).astype(np.float32)[:16, :16] / 255
        return a[..., [2, 1, 0, 3]]

    if name.startswith("arrow_"):
        base, tip = get("item/tipped_arrow_base"), get("item/tipped_arrow_head")
        tip[..., :3] *= {"arrow_slow": (.90, .72, .52), "arrow_poison": (.20, .72, .42)}[name]
        a = np.where(tip[..., 3:] > 0, tip, base)
    elif name == "sand":
        top = get("block/sand")
        big = cv2.resize(top, (208, 208), interpolation=cv2.INTER_NEAREST)
        a = np.zeros((230, 208, 4), np.float32)
        for corners, light in ((((104, 0), (208, 52), (0, 52)), 1.0), (((0, 52), (104, 104), (0, 172)), .82), (((104, 104), (208, 52), (104, 224)), .62)):
            m = cv2.getAffineTransform(np.float32([(0, 0), (208, 0), (0, 208)]), np.float32(corners))
            b = cv2.warpAffine(big * (light, light, light, 1), m, (208, 230), flags=cv2.INTER_LINEAR)
            a = b + a * (1 - b[..., 3:])
        return rimmed(a, 7, (.05, .05, .05))
    else:
        a = get(("block/" if name in ("cobweb", "red_mushroom") else "item/") + name)
    a[..., :3] *= a[..., 3:]
    return rimmed(cv2.resize(a, (208, 208), interpolation=cv2.INTER_NEAREST), 7, (.05, .05, .05))


@lru_cache(None)
def heart(name):
    a = np.array(Image.open(f"{TEX}/gui/sprites/hud/heart/{name}.png").convert("RGBA")).astype(np.float32)[..., [2, 1, 0, 3]] / 255
    a[..., :3] *= a[..., 3:]
    return cv2.resize(a, (63, 63), interpolation=cv2.INTER_NEAREST)


@lru_cache(None)
def room(k, colour, soft=7):
    """The chamber in one colour: dark, the colour, and white where the lamps are."""
    a = cv2.imread(f"{ROOMS}/look{k}.png")
    a = cv2.resize(a, (W // 2, H // 2), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    g = cv2.GaussianBlur(a.mean(-1), (0, 0), soft / 2)
    low, high = np.percentile(g, [2, 99])
    g = np.clip((g - low) / (high - low), 0, 1) ** .55
    c = np.array(colour[::-1], np.float32) / 255
    a = np.where(g[..., None] < .72, c * (.26 + g[..., None] / .72 * .74), c + (1 - c) * (g[..., None] - .72) / .28)
    y, x = np.mgrid[0:H // 2, 0:W // 2].astype(np.float32)
    m = a.mean(-1, keepdims=True)
    a = np.clip(m + (a - m) * 1.18, 0, 1)
    a = a * (1 - .38 * np.clip(np.hypot((x / W * 2 - .5) * 1.1, (y / H * 2 - .45) * 1.2) - .25, 0, 1))[..., None]
    return cv2.resize(a, (W, H), interpolation=cv2.INTER_LINEAR)


def drawing(name, part):
    """The monster at this moment of its swing, with its white edge."""
    k = round(part % 1 * SWING) % SWING
    for j in (k, (k + 1) % SWING, k - k % 2):
        path = Path(f"{DRAWN}/cut/{name}{j:02d}.npy")
        if path.exists():
            return np.load(path, mmap_mode="r")
    raise RuntimeError(f"no drawing of {name} {k}")


def cut(job):
    source, to = job
    a = cv2.imread(str(source), cv2.IMREAD_UNCHANGED).astype(np.float32) / 255
    if "breeze" in str(source):  # where its glowing brows are seen exactly from the side they come out black
        a[(a[..., :3].max(-1) < .06) & (a[..., 3] > .5), :3] = 1
    a[..., :3] = np.clip(a[..., :3] * 1.06, 0, 1) * a[..., 3:]
    a = a.astype(np.float32)
    np.save(to, (rimmed(a, 7, (1, 1, 1)) * 255 + .5).clip(0, 255).astype(np.uint8))


# ---- putting things on each other

def put(a, b, x, y, scale=1.0, turn=0.0, flat=1.0, dark=1.0, at=None):
    """Lays b on a: its middle (or the place at) comes to x, y; flat makes it narrower."""
    h, w = b.shape[:2]
    cx, cy = at or (w / 2, h / 2)
    c, s = np.cos(np.radians(turn)) * scale, np.sin(np.radians(turn)) * scale
    m = np.array([[c * flat, -s, 0], [s * flat, c, 0]], np.float64)
    m[:, 2] = np.array((x, y)) - m[:, :2] @ (cx, cy)
    p = np.array([(0, 0), (w, 0), (w, h), (0, h)]) @ m[:, :2].T + m[:, 2]
    x0, y0 = np.maximum(np.floor(p.min(0)).astype(int) - 1, 0)
    x1, y1 = np.minimum(np.ceil(p.max(0)).astype(int) + 1, (a.shape[1], a.shape[0]))
    if x1 <= x0 or y1 <= y0:
        return
    m[:, 2] -= (x0, y0)
    b = cv2.warpAffine(np.asarray(b), m, (int(x1 - x0), int(y1 - y0)), flags=cv2.INTER_AREA if scale < .5 else cv2.INTER_LINEAR)
    if b.dtype == np.uint8:
        b = b.astype(np.float32) / 255
    part = a[y0:y1, x0:x1]
    part[:] = part * (1 - b[..., 3:]) + b[..., :3] * dark


def words(a, mask, x, y, colour, strong):
    h, w = mask.shape
    x, y = int(round(x)), int(round(y))
    x0, y0, x1, y1 = max(x, 0), max(y, 0), min(x + w, a.shape[1]), min(y + h, a.shape[0])
    if x1 > x0 and y1 > y0:
        m = mask[y0 - y:y1 - y, x0 - x:x1 - x, None] * strong
        a[y0:y1, x0:x1] = a[y0:y1, x0:x1] * (1 - m) + np.array(colour, np.float32) * m


def smear(a, long):
    """Blurred by moving sideways."""
    n = int(abs(long))
    return a if n < 3 else cv2.blur(a, (n, 1))


def move(a, scale, at=(.5, .5), off=(0, 0), turn=0.0):
    m = cv2.getRotationMatrix2D((at[0] * W, at[1] * H), turn, scale)
    m[:, 2] += off
    return cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)


def rush(a, strong, at=(.5, .5)):
    """Blurred by running forward."""
    if strong < .004:
        return a
    return sum(move(a, 1 + strong * k / 5, at) for k in range(6)) / 6


def shake(t, strong):
    return strong * np.array([np.sin(t * 71) + .6 * np.sin(t * 113 + 1), np.sin(t * 83 + 2) + .6 * np.sin(t * 127 + 4)]) * .6


def sign_on(a):
    sign = letters(MARK, 4)
    h, w = sign.shape
    s = a[1390:1390 + h, (W - w) // 2:(W - w) // 2 + w]
    dark = np.zeros((h, w), np.float32)
    dark[3:, 3:] = sign[:-3, :-3]
    s[:] = s * (1 - .35 * dark[..., None])
    s[:] = s * (1 - .45 * sign[..., None]) + .45 * sign[..., None]


# ---- the scenes

def opening(t, when, marks):
    a = cv2.imread(f"{FILM}/{int(np.abs(when - t).argmin()):05d}.png")
    if a is None:
        raise RuntimeError(f"no picture at {t}")
    a = a.astype(np.float32) / 255
    below = float(np.clip((t - marks["falls"] - .15) / .4, 0, 1))
    a = np.power(a, .60 + .20 * below) * (1 + .08 * (1 - below))
    a = a + .22 * a * (1 - a) * (2 * a - .9) * 2
    g = a.mean(-1, keepdims=True)
    a = g + (a - g) * (1.18 + .1 * below)
    since = t - marks["lands"]
    if 0 <= since < .4:
        a = move(a, 1 + .06 * np.exp(-since * 9), off=shake(t, 18 * np.exp(-since * 9)))
    since = t - marks["mobs"] - .05
    if since > -.02:
        left = FACE * BEAT - t
        near = 1 + .16 * (1 - np.exp(-max(since, 0) * 9))
        dash = max(0, 1 - left / .13) ** 2
        a = move(a, near + .9 * dash, (.44, .52), shake(t, 9 * np.exp(-max(since, 0) * 4)))
        a = rush(a, .22 * np.exp(-max(since, 0) * 16) + .5 * dash, (.44, .52))
        a = a + np.array((.10, .32, .55), np.float32) * .8 * np.exp(-max(since, 0) * 14)
    return a


def startled(t):
    since = t - FACE * BEAT
    f = min(79, max(0, int(round(since * FPS))))
    pop = since - BEAT
    colour = (255, 170, 104) if pop < 0 else (255, 116, 84)
    a = room(11, colour, 16).copy()
    a = move(a, 1.08 + .10 * since + (.35 * (1 - np.exp(-pop * 9)) if pop > 0 else 0))
    if pop > 0:
        a = rush(a, .10 + .30 * np.exp(-pop * 8))
        y, x = np.mgrid[0:H, 0:W].astype(np.float32)  # lines that run to his eyes
        way = np.arctan2(y - .36 * H, x - .5 * W)
        rays = np.clip(np.sin(way * 31 + np.floor(t * 20) * 2.4) + .6 * np.sin(way * 53 - np.floor(t * 20) * 1.7) - .75, 0, 1) * np.clip(np.hypot(x - .5 * W, y - .36 * H) / 900 - .42, 0, 1)
        a = a + rays[..., None] * 1.1 * min(1, pop * 12)
    path = Path(f"{DRAWN}/steve/{f:02d}.png")
    b = cv2.imread(str(path if path.exists() else path.with_name(f"{f // 2 * 2:02d}.png")), cv2.IMREAD_UNCHANGED).astype(np.float32) / 255
    b[..., :3] *= b[..., 3:]
    b = rimmed(b, 6, (1, 1, 1))
    put(a, b, W / 2 + (0 if pop < 0 else 7 * np.exp(-pop * 5) * np.sin(t * 90)), H / 2, W / (b.shape[1] - 12))
    if 0 <= since < .2:
        a = rush(a, .30 * np.exp(-since * 18))
    if pop > 0:
        a = a + .55 * np.exp(-pop * 16)
    left = LINE * BEAT - t
    if left < .10:
        a = a + (1 - left / .10) ** 1.5
    return a


def beaten(b):
    """How long the last beat is ago, in seconds."""
    return (b - np.floor(b + 1e-6)) * BEAT


def crowd(b):
    """All of them, two rows that pass each other, everybody in time."""
    t = (b - LINE) * BEAT
    n = int(np.floor(b + 1e-6)) - LINE
    one = MOBS[(n * 5 + 2) % 6]
    ago = beaten(b)
    a = move(room(9, one[3] if n % 2 else one[4], 9), 1.05 + .05 * np.exp(-ago * 9))
    big = letters("TRIAL CHAMBER ", 34)
    for k, y in enumerate((150, 545, 940, 1335, 1700)):
        run = (t * 330 * (1 if k % 2 else -1) + k * 777) % big.shape[1]
        for x in (run - big.shape[1], run, run + big.shape[1]):
            words(a, big, x, y, (1, 1, 1), .50 if k % 2 else .32)
    way = 1000 * t + 60 * (np.floor(b + 1e-6) - LINE - np.exp(-ago * 12))  # a push on every beat
    wide = {"spider": 740, "breeze": 560}
    for row, (y, scale) in enumerate(((575, .74), (1235, .84))):
        spots, x = [], 0
        for k in range(6):
            name = MOBS[(k + 3 * row) % 6][0]
            w = wide.get(name, 480) * scale / .70
            spots.append((name, x + w / 2))
            x += w
        for name, at in sorted(spots, key=lambda s: s[0] != "spider"):
            place = (at + (way + 120 if row else -way)) % x
            for u in (place - x, place, place + x):
                if -700 < u < W + 700:
                    c = drawing(name, (b / 2 + .25 + .5 * row) % 1)
                    lift = 14 * np.exp(-ago * 10)
                    put(a, c, u, y - lift, scale / SIZE, at=(c.shape[1] / 2, 560 * SIZE + 7))
        if row == 0:  # those in front stand out from those behind
            a[960:1450] *= np.interp(np.arange(490), [0, 250, 490], [1, .72, .72])[:, None, None].astype(np.float32)
    a = smear(a, 9)
    since = t
    if since < .25:
        a = move(a, 1 + .22 * np.exp(-since * 12), off=shake(t, 12 * np.exp(-since * 9)))
        a = a + 1.0 * np.exp(-since * 15)
    return a


def orbit(a, which, b, y, front):
    for k, name in enumerate(which):
        way = 2 * np.pi * (b / 2 + k / 2) - np.pi / 2
        deep = np.sin(way)
        if (deep > 0) != front:
            continue
        c = item(name)
        turn = 16 * np.sin(way * 1 + k) + (20 if name.startswith("arrow") else 0)
        put(a, c, W / 2 + 25 + 440 * np.cos(way), y + 125 * deep + 20 * np.sin(way * 2 + k), .95 + .28 * deep, turn, dark=.80 + .20 * (deep > 0) + .1 * min(deep, 0))


def panel(k, b):
    """One of them, large."""
    name, says, where, light, other, flies = MOBS[k]
    begins = ONE + 2 * k if k < 5 else LAST
    n = int(np.floor(b + 1e-6)) - begins
    ago = beaten(b)
    colour = light if n < 0 or n % 2 == 0 else other
    a = move(room(where, colour), 1.06 + .05 * np.exp(-ago * 8) + .012 * (b - begins))
    dot = min(34, int(1000 / letters(says, 1).shape[1]))
    big = letters(says, dot)
    many = letters(says + " ", 20)
    for j, y in enumerate(range(520, 1900, 215)):  # again and again behind, passing
        run = (b * 95 * (1 if j % 2 else -1) + j * 333) % many.shape[1]
        for x in np.arange(run - many.shape[1], W, many.shape[1]):
            words(a, many, x, y, (1, 1, 1), .22)
    top = 235 + (34 * 8 - dot * 8) // 2 - 16 * np.exp(-ago * 10)
    x = (W - big.shape[1]) / 2 + dot / 2
    words(a, big, x + dot * .5, top + dot * .5, (.04, .04, .05), .85)
    words(a, big, x, top, (1, 1, 1), 1)
    head = {"spider": 900, "zombie_baby": 880}.get(name, 850)
    orbit(a, flies, b, head + 20, False)
    c = drawing(name, (b / 2 + .25) % 1)
    beat = 1 + .045 * np.exp(-ago * 9)
    lift = 20 * np.exp(-ago * 9)
    put(a, c, W / 2 + 25, head - lift, beat * 1.08 / SIZE, at=(c.shape[1] / 2, 560 * SIZE + 7))
    orbit(a, flies, b, head + 20, True)
    return a


def bar(a, b):
    """His hearts at the side: every beat costs half a one."""
    n = int(np.floor(b + 1e-6)) - ONE
    ago = beaten(b)
    left = max(1, 19 - n)
    hop = 7 * np.exp(-ago * 12)
    for k in range(10):
        x, y = 66, 1330 - k * 66 + (hop if k % 2 else -hop) + (4 * np.sin(b * 40 + k * 2) if left <= 5 else 0)
        put(a, heart("container_blinking" if ago < .06 else "container"), x, y)
        if left >= 2 * k + 2:
            put(a, heart("full"), x, y)
        elif left == 2 * k + 1:
            put(a, heart("half"), x, y)


def slide(b):
    """Where the camera is: whole numbers are the monsters. It dashes from one to the next, goes a little too far, and stands."""
    at = -1.0
    for k in range(6):
        begins = ONE + 2 * k if k < 5 else LAST
        s = (b - begins) * BEAT
        if s < -.055:
            break
        u = (s + .055) / .055
        at = k - 1 + (.5 * u ** 2.2 if s < 0 else 1 - .5 * np.exp(-s * 30) * np.cos(s * 19))
    out = ((b - END) * BEAT + .13) / .13  # at the very end the beginning comes in again: it loops
    if out > 0:
        out = min(out, 1)
        at += out * out * (3 - 2 * out)
    return at


def solos(b, first_picture):
    at = slide(b)
    speed = (slide(b + .5 / FPS / BEAT) - slide(b - .5 / FPS / BEAT)) * W
    first = int(np.floor(at + 1e-9))
    off = int(round((at - first) * W))
    a = np.zeros((H, W, 3), np.float32)
    for k, x in ((first, -off), (first + 1, W - off)):
        if x >= W or x <= -W:
            continue
        p = crowd(min(b, ONE - .001)) if k < 0 else panel(k, b) if k < 6 else first_picture()
        x0, x1 = max(x, 0), min(x + W, W)
        a[:, x0:x1] = p[:, x0 - x:x1 - x]
    a = smear(a, speed * .9)
    if at < 5.3:
        bar(a, b)
    since = (b - LAST) * BEAT
    if since > -.02:  # the second break
        since = max(since, 0)
        a = move(a, 1 + .16 * np.exp(-since * 9), off=shake(since, 16 * np.exp(-since * 6)))
        a = a + 1.0 * np.exp(-since * 13)
    return a


def picture(job):
    t, when, marks = job
    b = t / BEAT
    if b < FACE:
        a = opening(t, when, marks)
    elif b < LINE:
        a = startled(t)
    elif slide(b) <= -1:
        a = crowd(b)
    else:
        a = solos(b, lambda: opening(0, when, marks))
    a = np.ascontiguousarray(a, np.float32)
    sign_on(a)
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


# ---- sound

def read(path, start=0.0, high=1.0):
    a = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-i", str(path), "-vn", "-af", f"aresample={R},asetrate={round(R * high)},aresample={R}", "-f", "f32le", "-ac", "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32).reshape(-1, 2).copy()


def sound(folder, music, heard, marks, out):
    n = round(END * BEAT * R)
    t = np.arange(n) / R
    file = lambda k: Path(folder) / f"{k.replace('/', '__')}.ogg"
    x = np.zeros((n, 2), np.float32)

    def once(k, when, loud, high=1.0, side=0.0, until=None):
        a = read(file(k), 0, high) * loud * np.array([1 - .7 * max(0, side), 1 - .7 * max(0, -side)], np.float32)
        p = round(when * R)
        a = a[max(0, -p):][:(n if until is None else round(until * R)) - max(0, p)]
        f = min(len(a), 600)
        a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[max(0, p):max(0, p) + len(a)] += a

    cutaway = FACE * BEAT
    for when, k, loud, high, side in heard:
        if when < cutaway:
            more = 1.5 if "trial_spawner" in k else .85 if "break" in k else 1.1
            once(k, when, loud * more, high, side * .7, cutaway + .1)
    a = np.resize(read(file("item/elytra/elytra_loop")), (n, 2))
    x += a * np.interp(t, [marks["falls"], marks["falls"] + .4, marks["lands"] - .05, marks["lands"]], [0, .6, 1.3, 0])[:, None]
    once("mob/chicken/plop", (FACE + 1) * BEAT, 1.5, .8)
    for k, (name, *_) in enumerate(MOBS):
        begins = (ONE + 2 * k if k < 5 else LAST) * BEAT
        once("mob/breeze/slide1", begins - .07, .55, 1.5, until=begins + .4)
        once(VOICES[name], begins + .06, .55, until=begins + (2 if k < 5 else 5) * BEAT)
    m = read(music, START)[:n]
    drop = LINE * BEAT
    m = m * np.interp(t, [0, .05, FACE * BEAT, drop - .01, drop], [0, .19, .24, .27, .60])[:, None]
    x[:len(m)] += m
    x[-900:] *= np.linspace(1, 0, 900)[:, None]
    x = np.tanh(x / .92) * .86
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    if sys.argv[1] == "list":
        print("\n".join(sorted({k for _, k, *_ in notes(sys.argv[2])[1]} | set(MORE))))
        sys.exit()
    FILM, DRAWN, ROOMS, TEX, sounds, music, out = sys.argv[1:8]
    nth = int(sys.argv[8]) if len(sys.argv) > 8 else 1
    first, last = float(sys.argv[9]) if len(sys.argv) > 9 else 0, float(sys.argv[10]) if len(sys.argv) > 10 else END * BEAT
    cv2.setNumThreads(1)
    when, heard, marks = notes(FILM)
    SIZE = cv2.imread(next(str(p) for p in sorted(Path(f"{DRAWN}/mobs/husk").glob("*.png")))).shape[0] / 1720
    Path(f"{DRAWN}/cut").mkdir(exist_ok=True)
    todo = [(p, Path(f"{DRAWN}/cut/{p.parent.name}{p.stem}.npy")) for p in sorted(Path(f"{DRAWN}/mobs").glob("*/*.png"))]
    todo = [j for j in todo if not j[1].exists() or j[1].stat().st_mtime < j[0].stat().st_mtime]
    d = Path(tempfile.mkdtemp())
    print({k: round(float(v), 2) for k, v in marks.items()}, "drop", round(LINE * BEAT, 2), "one by one", round(ONE * BEAT, 2), "breeze", round(LAST * BEAT, 2), "long", round(END * BEAT, 2), flush=True)
    jobs = [(f / FPS, when, marks) for f in range(round(first * FPS), round(last * FPS), nth)]
    with Pool(int(os.environ.get("WORKERS", 4))) as p:
        p.map(cut, todo, 4)
        sound(sounds, music, heard, marks, d / "sound.wav")
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-ss", str(first), "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "18", "-preset", "medium",
                              "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-shortest", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
        for b in p.imap(picture, jobs, 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
