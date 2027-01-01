"""edit.py <takes> <textures> <the video the music comes from, or none> <out.mp4> [every nth picture] [size of the square]

Black and white, cut to the music, he himself cut out of paper with a white edge. Everything flat is made here: the clock without an end, the stars,
the frames in which it bangs, the pieces of paper, the words. A square in the middle of a tall black picture.
"""
import math
import os
import subprocess
import sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

TAKES, TEX, MUSIC, OUT = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4]
NTH = int(sys.argv[5]) if len(sys.argv) > 5 else 1
N = int(sys.argv[6]) if len(sys.argv) > 6 else 1080
SUIT = os.environ.get("GENIUS") == "suit"  # the man in the suit, and only as far as his eyes
END = 6.10 if SUIT else 18.97
MARK = "@Minefoot"
START = dict(study=0.12, earth=2.44, hold=3.75, face=5.06, board=5.06, worry=6.12, fall=7.28, tumble=7.28, point=9.45, giant=10.42, bow=11.93, think=14.25, reach=15.35)
GOLD = (232, 184, 62)
rng = np.random.default_rng(5)
cv2.setNumThreads(1)
yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
cx, cy = (xx - N / 2) / (N / 2), (yy - N / 2) / (N / 2)
FAR = np.hypot(cx, cy)


def ease(t, a, b, p=3.0):
    f = min(1, max(0, (t - a) / (b - a)))
    return f ** p / (f ** p + (1 - f) ** p)


def out(t, a, b, over=0.0):
    f = min(1, max(0, (t - a) / (b - a)))
    c = over * 1.70158
    return 1 + (c + 1) * (f - 1) ** 3 + c * (f - 1) ** 2


def bell(t, a, b):
    f = (t - a) / (b - a)
    return math.sin(math.pi * f) ** 2 if 0 < f < 1 else 0.0


# ---- pictures

@lru_cache(None)
def there(shot):
    return sorted(int(p.stem) for p in (TAKES / shot).glob("*.png"))


@lru_cache(8)
def take(shot, t):
    """What was filmed, 0..1, colour already times how much of it there is."""
    k = round((t - START[shot]) * 60)
    have = there(shot)
    k = min(have, key=lambda h: abs(h - k))
    a = cv2.imread(str(TAKES / shot / f"{k:04d}.png"), cv2.IMREAD_UNCHANGED).astype(np.float32) / 255
    if shot != "think" and a.shape[0] != N:
        a = cv2.resize(a, (N, N), interpolation=cv2.INTER_AREA)
    if a.shape[2] == 3:
        a = np.dstack([a, np.ones(a.shape[:2], np.float32)])
    a = a[..., [2, 1, 0, 3]]
    a[..., :3] *= a[..., 3:]
    return a


def curve(a, low=0.03, high=0.80, gamma=0.92):
    """Hard black and white; what has a colour keeps it."""
    c = a[..., :3]
    v = np.clip((c - low) / (high - low), 0, 1) ** gamma
    return np.dstack([v * v * (3 - 2 * v) * 0.55 + v * 0.45, a[..., 3]]) if a.shape[2] == 4 else v * v * (3 - 2 * v) * 0.55 + v * 0.45


def move(scale=1.0, x=0.0, y=0.0, turn=0.0, about=(0.5, 0.5), size=None):
    """Place a picture: `about` of it comes to (x, y) of the square (0..1), so large and so turned."""
    w, h = size or (N, N)
    c, s = math.cos(math.radians(turn)) * scale, math.sin(math.radians(turn)) * scale
    ax, ay = about[0] * w, about[1] * h
    return np.array([[c, -s, x * N - c * ax + s * ay], [s, c, y * N - s * ax - c * ay], [0, 0, 1]], float)


def warp(a, m, near=False):
    grow = math.sqrt(abs(np.linalg.det(m[:2, :2])))
    if grow < 0.55 and not near:  # small: first make it softer
        a = cv2.GaussianBlur(a, (0, 0), 0.32 / grow)
    return cv2.warpAffine(a, m[:2], (N, N), flags=cv2.INTER_NEAREST if near else cv2.INTER_LINEAR, borderValue=0)


def over(under, a, much=1.0):
    return under * (1 - a[..., 3:] * much) + a[..., :3] * much


def paper(a, wide=0.0085, seed=0, off=(0.35, -0.35)):
    """Cut out by hand: a white edge, thicker on one side, that is not quite even."""
    k = max(2.0, wide * N)
    solid = a[..., 3]
    m = np.float32([[1, 0, off[0] * k], [0, 1, off[1] * k]])
    d = cv2.distanceTransform((cv2.warpAffine(solid, m, (a.shape[1], a.shape[0])) < 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    n = ragged(seed)[:a.shape[0], :a.shape[1]]
    edge = np.clip(k * (1 + 0.22 * n) - d + 0.5, 0, 1)
    return np.dstack([a[..., :3] + (edge * (1 - solid))[..., None], np.maximum(solid, edge)])


@lru_cache(None)
def ragged(seed):
    r = np.random.default_rng(seed)
    n = cv2.resize(r.normal(size=(46, 46)).astype(np.float32), (N, N), interpolation=cv2.INTER_CUBIC)
    return np.clip(n, -1.6, 1.6)


def zoomed(a, much, at=(0.5, 0.5), turn=0.0):
    """Blurred along the way it comes nearer (and turns)."""
    if much < 0.004 and abs(turn) < 0.2:
        return a
    b = a.astype(np.float32)
    for k in range(5):  # each time twice as smooth
        f = 0.5 ** (k + 1)
        m = move(1 + much * f, at[0], at[1], turn * f, at, (a.shape[1], a.shape[0]))
        b = (b + cv2.warpAffine(b, m[:2], (a.shape[1], a.shape[0]), borderMode=cv2.BORDER_REFLECT_101)) / 2
    return b


def smeared(a, x, y):
    """Blurred along a straight way, in parts of the square."""
    if math.hypot(x, y) * N < 1.5:
        return a
    b = a.astype(np.float32)
    for k in range(5):
        f = 0.5 ** (k + 1)
        m = np.float32([[1, 0, x * N * f], [0, 1, y * N * f]])
        b = (b + cv2.warpAffine(b, m, (a.shape[1], a.shape[0]), borderMode=cv2.BORDER_REFLECT_101)) / 2
    return b


# ---- words

GLYPHS = np.array(Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]) > 0


@lru_cache(None)
def words(s, px=1):
    """In the letters of the game, 0 or 1."""
    parts = []
    for ch in s:
        o = ord(ch)
        g = GLYPHS[o // 16 * 8:o // 16 * 8 + 8, o % 16 * 8:o % 16 * 8 + 8]
        used = np.flatnonzero(g.any(0))
        parts += [g[:, :used[-1] + 1] if len(used) else np.zeros((8, 3), bool), np.zeros((8, 1), bool)]
    a = np.concatenate(parts[:-1], 1).astype(np.float32)
    return a.repeat(px, 0).repeat(px, 1)


def metal(x, seed):
    """What polished brass gives back: bright, with a few hard dark places."""
    r = np.random.default_rng(seed)
    v = np.zeros_like(x)
    for k in range(1, 7):
        v += r.normal() / k ** 0.5 * np.cos(2 * math.pi * k * x + r.uniform(0, 7))
    v = (v - v.min()) / (v.max() - v.min())
    return np.interp(v, [0, 0.10, 0.22, 0.36, 1], [0.03, 0.15, 0.72, 0.99, 1.0])


@lru_cache(None)
def dial(light):
    """One ring of the clock, unrolled: 12 hours wide, from its inside to its outside."""
    hour, high = 84, 124
    x = np.arange(12 * hour) / (12 * hour)
    a = np.zeros((high, 12 * hour))
    band0, band1 = (30, 104) if light else (52, 112)  # where the figures are
    if light:
        a[:] = 0.90
        a[band0:band1] = 0.86
        for y in (band0, band1, high - 5, 8):
            a[y:y + 3] = 0.05
        a[12:27] = np.where((np.arange(12 * hour) // 14) % 2 == 0, 0.10, 0.86)
    else:
        a[band0:band1] = metal(x, 4)
        a[band0 - 4:band0 - 2] = metal(x, 5)
        a[band1 + 3:band1 + 6] = metal(x, 6)
        teeth = (np.arange(12 * hour) // 6) % 2 == 0  # a wheel that turns in the dark
        half = (x > 0.02) & (x < 0.62)
        a[22:25] = np.where(half, 0.55, 0)
        a[25:29] = np.where(half & teeth, 0.55, 0)
        for k in range(4):  # what holds it
            c = int((k + 0.5) * 3 * hour)
            a[:band0, c - 5:c + 5] = 0.80
            a[:band0, c - 1:c + 1] = 0.05
    font = ImageFont.truetype("/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf", 60)
    for k, s in enumerate("XII I II III IIII V VI VII VIII IX X XI".split()):
        layer = Image.new("L", (260, 90), 0)
        ImageDraw.Draw(layer).text((130, 45), s, font=font, fill=255, anchor="mm")
        layer = layer.crop(layer.getbbox())
        layer = np.array(layer.resize((min(layer.width, 64), 40))) > 110
        h, w = layer.shape
        x0, y0 = int((k + 0.5) * hour - w / 2), (band0 + band1) // 2 - h // 2 + 2
        here = a[y0:y0 + h, x0:x0 + w]
        back = here.mean() < 0.35
        here[layer[::-1]] = 0.75 if back else 0.02
    for m in range(60):
        c = int((m + 2.5) * hour / 5)
        w = 3 if m % 5 == 0 else 1
        a[band1 - 9:band1 - 2, c - w:c + w + 1] = 0.02
    return a[::-1].astype(np.float32)  # row 0 is the outside


def clock(x, y, zoom, turn, light=False, arms=1, ratio=2.3):
    """The rings are one line that winds inwards for ever. x, y: where on it; zoom in rings."""
    p = math.log(ratio)
    r, a = np.log(np.maximum(np.hypot(x, y), 1e-4)), np.arctan2(x, -y) + turn
    u = (r + a * arms * p / (2 * math.pi)) / p - zoom
    d = dial(light)
    row = ((1 - (u - np.floor(u))) * d.shape[0]).astype(int).clip(0, d.shape[0] - 1)
    col = ((a / (2 * math.pi)) % 1 * d.shape[1]).astype(int).clip(0, d.shape[1] - 1)
    return d[row, col]


# ---- small things

def stars(t, seed=1, n=170, fast=0.02, grow=0.0):
    im = np.zeros((N, N, 3), np.float32)
    r = np.random.default_rng(seed)
    for k in range(n):
        x, y, z = r.uniform(-1.1, 1.1), r.uniform(-1.1, 1.1), r.uniform(0.2, 1) ** 3
        x, y = x * (1 + grow * z) - t * fast * (1 + 3 * z), y * (1 + grow * z)
        s = max(1, int(N / 1080 * (1.5 + 8 * z ** 2)))
        a, b = int((x + 1) * N / 2), int((y + 1) * N / 2)
        if 0 <= a < N - s and 0 <= b < N - s:
            im[b:b + s, a:a + s] = 0.35 + 0.65 * z
    return im


def dust(im, t, seed=2, n=16, dark=False):
    """Scraps in the air, near the lens and not sharp."""
    r = np.random.default_rng(seed)
    im = np.array(im, np.float32, order="C")
    d = np.zeros((N // 2, N // 2), np.float32)
    for k in range(n):
        x, y, z = r.uniform(0, 1), r.uniform(0, 1), r.uniform(0.3, 1)
        x = (x + 0.16 * z * math.sin(t * 1.4 + k) + 0.10 * t * z) % 1
        y = (y - 0.22 * t * z) % 1
        s = N / 1080 * (1.5 + 9 * z * r.uniform(0.15, 1))
        box = cv2.boxPoints(((x * N / 2, y * N / 2), (s * r.uniform(1, 2.4), s * 0.7), 360 * r.uniform() + t * 200 * r.uniform(-1, 1))).astype(np.int32)
        cv2.fillConvexPoly(d, box, float(r.uniform(0.45, 1)))
    d = cv2.resize(cv2.GaussianBlur(d, (0, 0), 1.3 * N / 1080 + 0.3), (N, N))[..., None]
    here = cv2.GaussianBlur(im.mean(2), (0, 0), 0.02 * N)[..., None]
    return im * (1 - d * 0.8 * (here > 0.28)) + d * 0.55 * (here <= 0.28) * (0 if dark else 1)


@lru_cache(None)
def item(name):
    a = np.array(Image.open(TEX / "item" / f"{name}.png").convert("RGBA"), np.float32)[:16] / 255
    a[..., :3] *= a[..., 3:]
    return a


def vignette(im, much=0.55):
    return im * (1 - much * np.clip(FAR - 0.55, 0, 1) ** 1.5)[..., None]


def shaken(im, t, since, much=(0.10, 0.07), fast=(5.2, 6.8), calm=0.095, turn=5.0, zoom=0.0, long=0.48):
    """After a cut the picture still swings, less and less, and is smeared along its way."""
    a = t - since
    if not 0 <= a < long:
        return im
    fade = math.exp(-a / calm) * min(1, (long - a) / 0.1)
    w0, w1 = 2 * math.pi * fast[0], 2 * math.pi * fast[1]
    x, y = much[0] * fade * math.cos(w0 * a), much[1] * fade * math.sin(w1 * a + 0.9)
    vx, vy = -much[0] * fade * (w0 * math.sin(w0 * a) + math.cos(w0 * a) / calm), much[1] * fade * (w1 * math.cos(w1 * a + 0.9) - math.sin(w1 * a + 0.9) / calm)
    m = move(1 + zoom * fade, 0.5 + x, 0.5 + y, turn * fade * math.cos(w1 * a))
    im = cv2.warpAffine(im.astype(np.float32), m[:2], (N, N), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
    return smeared(im, vx / 60 * 1.7, vy / 60 * 1.7)


@lru_cache(None)
def rays(seed):
    """How far each point is thrown outwards: another way for every direction."""
    r = np.random.default_rng(seed)
    ang = (np.arctan2(cy, cx) / (2 * math.pi) + 0.5)
    fine = np.convolve(np.tile(r.random(700), 3), np.ones(2) / 2, "same")[700:1400]
    wide = np.interp(np.arange(700) / 700 * 40, np.arange(41), np.append(r.random(40), 0))
    v = 0.65 * fine[(ang * 700).astype(int) % 700] + 0.35 * wide[(ang * 700).astype(int) % 700]
    return v.astype(np.float32)


@lru_cache(None)
def sparks(seed):
    """Small dashes away from the middle."""
    b = np.zeros((N, N), np.float32)
    r = np.random.default_rng(seed)
    for _ in range(95):
        a, d, l = r.uniform(0, 2 * math.pi), r.uniform(0.30, 1.4), r.uniform(0.015, 0.075)
        w = r.uniform(0.0015, 0.006) * N * d
        p, v = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])
        c = np.array([N / 2, N / 2])
        cv2.fillConvexPoly(b, np.int32([c + p * d * N / 2 - v * w / 2, c + p * (d + l) * N / 2 - v * w / 2, c + p * (d + l) * N / 2 + v * w / 2, c + p * d * N / 2 + v * w / 2]), 1.0)
    return b


def ink(im, part, white=False, spread=0.10, seed=0, dashes=False, soft=0.004, dark=False):
    """Of the whole picture only its brightest (or darkest) `part` is left, as ink that is blown outwards; everything else is empty."""
    g = im.mean(2).astype(np.float32)
    if dark:
        g = 1 - g
    v = rays(seed)
    k = 1 - spread * v
    g = cv2.remap(g, (cx * k + 1) * N / 2, (cy * k + 1) * N / 2, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
    g = cv2.GaussianBlur(g, (0, 0), soft * N + 0.3) + 0.02 * cv2.GaussianBlur(im.mean(2).astype(np.float32) * (1 - 2 * dark), (0, 0), 0.05 * N)
    if part <= 0:
        b = np.zeros((N, N), np.float32)
    else:
        line = np.quantile(g[::4, ::4], 1 - part)
        b = np.clip((g - line) * 30 + 0.5, 0, 1)
    if dashes:
        b = np.maximum(b, sparks(seed))
    if white:
        b = 1 - b
    return np.repeat(b[..., None], 3, 2)


def edges(im):
    """Only lines, on white."""
    g = zoomed(im.mean(2).astype(np.float32), 0.10, (0.5, 0.45))
    k = 1 - 0.05 * rays(9)
    g = cv2.remap(g, (cx * k + 1) * N / 2, (cy * k + 1) * N / 2, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
    l = np.abs(cv2.Laplacian(g, cv2.CV_32F, ksize=5))
    v = np.clip(1 - l * 0.16, 0, 1)
    return np.repeat((0.80 * v + 0.20 * (g > 0.3))[..., None], 3, 2).clip(0, 1)


MEN = {"pawn": "........ ...##... ..####.. ..####.. ...##... ..####.. .######. ........", "rook": "........ .#.##.#. .######. ..####.. ..####.. ..####.. .######. ........", "bishop": "...##... ..##.#.. ..#.##.. ..####.. ...##... ..####.. .######. ........",
       "knight": "........ ..###... .#####.. .##.###. ...####. ..####.. .######. ........", "queen": "........ #..##..# ##.##.## .######. .######. ..####.. .######. ........", "king": "...##... ..####.. ...##... .######. .######. ..####.. .######. ........"}


@lru_cache(None)
def man(kind, px):
    """A chess man out of eight times eight points."""
    a = np.array([[c == "#" for c in row] for row in MEN[kind].split()], np.float32)
    return a.repeat(px, 0).repeat(px, 1)


@lru_cache(None)
def diagram(cell=24, seed=0):
    """A board from above, as in a newspaper."""
    r = np.random.default_rng(seed)
    a = np.zeros((8 * cell, 8 * cell), np.float32)
    px = (cell - 2) // 8
    for y in range(8):
        for x in range(8):
            a[y * cell:(y + 1) * cell, x * cell:(x + 1) * cell] = 0.92 if (x + y) % 2 == 0 else 0.46
            if r.uniform() < (0.75 if y in (0, 1, 6, 7) else 0.18):
                kind = "pawn" if y in (1, 6) or r.uniform() < 0.4 else list(MEN)[1 + r.integers(5)]
                g = man(kind, px)
                o = (cell - g.shape[0]) // 2
                p = a[y * cell + o:, x * cell + o:][:g.shape[0], :g.shape[1]]
                p[g > 0] = 0.05 if y < 4 else 1.0
    return a


def flat(a, colour=(1, 1, 1), alpha=None):
    a = np.asarray(a, np.float32)
    m = np.ones_like(a) if alpha is None else np.asarray(alpha, np.float32)
    return np.dstack([a[..., None] * np.array(colour, np.float32) * m[..., None], m])


@lru_cache(None)
def collage():
    """What is in his head: a sheet much larger than the square."""
    big = np.zeros((int(1.9 * N), int(1.9 * N), 3), np.float32)
    r = np.random.default_rng(11)

    def lay(a, x, y, scale, turn=0.0, much=1.0, near=True):
        nonlocal big
        h, w = a.shape[:2]
        c, s = math.cos(math.radians(turn)) * scale, math.sin(math.radians(turn)) * scale
        m = np.float32([[c, -s, x * N - c * w / 2 + s * h / 2], [s, c, y * N - s * w / 2 - c * h / 2]])
        b = cv2.warpAffine(a, m, big.shape[1::-1], flags=cv2.INTER_NEAREST if near else cv2.INTER_LINEAR)
        big = big * (1 - b[..., 3:] * much) + b[..., :3] * much

    def block(name):
        a = np.array(Image.open(TEX / "block" / f"{name}.png").convert("L"), np.float32)[:16] / 255
        return flat(np.tile(a, (3, 4)))

    f = N / 1080
    lay(block("bookshelf"), .30, .42, 8 * f, -7, .55)
    lay(flat(diagram(seed=1)), 1.32, .32, 2.6 * f, 14, .60, False)
    lay(flat(diagram(seed=2)), .32, 1.38, 2.2 * f, -12, .55, False)
    lay(block("chiseled_bookshelf_occupied"), 1.55, 1.10, 8 * f, 6, .45)
    d = dial(True)
    ring = np.zeros((420, 420), np.float32)
    q = np.mgrid[0:420, 0:420].astype(np.float32) - 210
    rad, ang = np.hypot(q[0], q[1]) / 210, (np.arctan2(q[1], -q[0]) / (2 * math.pi)) % 1
    on = (rad < 1) & (rad > 0.45)
    ring[on] = d[((1 - rad[on]) / 0.55 * (d.shape[0] - 1)).astype(int), (ang[on] * d.shape[1]).astype(int) % d.shape[1]]
    lay(flat(ring, alpha=on), 1.52, 1.62, 1.35 * f, 0, .55, False)
    for shot, k, x, y, s, a in (("face", .5, .42, .90, .62, -5), ("think", 1.0, 1.36, .82, .72, 5)):
        g = curve(take(shot, START[shot] + k))
        g = np.dstack([np.repeat(g[..., :3].mean(2, keepdims=True), 3, 2), g[..., 3]])
        lay(g, x, y, s, a, .60, False)
    texts = (("PEOPLE THINK|THAT THEY|PLAY CHESS|WITH HIM", .86, .30, 6, 0), ("HE PLAYS|WITH THEM", 1.38, 1.30, 7, -4), ("Qh7#|Nf6+|Rxe8|e4!!|Bb5", .75, 1.55, 6, 5), ("C H E S S", .80, 1.02, 7, 0), ("HRMM|HRMM|HRMM", 1.70, .62, 7, 9))
    for s, x, y, px, a in texts:
        rows = [words(v, int(px)) for v in s.split("|")]
        w = max(v.shape[1] for v in rows)
        g = np.concatenate([np.pad(v, ((0, 2 * px), (0, w - v.shape[1]))) for v in rows])
        lay(flat(g * .8, alpha=g), x, y, f, a, .75)
    for name, x, y, s, a in (("emerald", 1.10, .66, 9, 12), ("book", .58, .62, 10, -14), ("writable_book", 1.08, 1.36, 9, 8), ("clock_00", .16, .92, 9, 6), ("spyglass", 1.72, .20, 9, 0)):
        g = item(name)
        v = g[..., :3].mean(2, keepdims=True)
        lay(np.dstack([v, v, v, g[..., 3]]), x, y, s * f, a, .8)
    for _ in range(240):
        x, y, s = r.integers(0, big.shape[1] - 9), r.integers(0, big.shape[0] - 9), r.integers(1, 6)
        big[y:y + s, x:x + s] = r.choice([0.0, 0.5])
    return big * 0.95


def chalk():
    """An old drawing of chess men, on a dark wall."""
    a = np.zeros((N, N), np.float32)
    f = N / 1080
    for kind, x, y, px, turn in (("king", .60, .34, 34, -7), ("knight", .30, .30, 24, 9), ("rook", .16, .74, 22, -5), ("pawn", .88, .78, 26, 8), ("queen", .93, .24, 20, 4)):
        g = man(kind, px)
        g = np.pad(g, 6)
        line = np.clip(cv2.dilate(g, np.ones((5, 5))) - cv2.erode(g, np.ones((5, 5))), 0, 1) + .22 * g
        a = np.maximum(a, cv2.warpAffine(line, move(f, x, y, turn, size=g.shape[::-1])[:2], (N, N)))
    for s, x, y, px, turn in (("C H E C K", .62, .11, 8, -4), ("Qh7#", .44, .60, 9, 6), ("IQ > 9000", .22, .52, 5, 3), ("e4!!", .74, .62, 9, -8), ("Nf6+", .40, .84, 7, 5), ("1-0", .66, .90, 9, -5), ("HRMM", .14, .12, 6, -8)):
        g = words(s, px)
        a = np.maximum(a, cv2.warpAffine(g, move(f, x, y, turn, size=g.shape[::-1])[:2], (N, N)))
    cloud = cv2.GaussianBlur(ragged(3), (0, 0), .02 * N) * .5 + cv2.GaussianBlur(ragged(8), (0, 0), .09 * N)
    return (cv2.GaussianBlur(a, (0, 0), 1.3 * f) * (0.55 + 0.35 * ragged(3)) + .42 + .28 * cloud)[..., None]


def smoke(x, y, wide):
    """Light that falls on the wall in one place."""
    return (np.clip(1 - np.hypot(cx - x, cy - y) / wide, 0, 1) ** 1.6)[..., None].astype(np.float32)


@lru_cache(None)
def playing(seed):
    """A card; an emerald is what counts here."""
    a = np.ones((70, 50, 4), np.float32)
    g = item("emerald").repeat(2, 0).repeat(2, 1)
    r = np.random.default_rng(seed)
    if seed % 3 == 2:
        m = man(list(MEN)[r.integers(6)], 4)
        g = np.dstack([np.zeros((32, 32, 3), np.float32), m])
    a[19:51, 9:41, :3] = a[19:51, 9:41, :3] * (1 - g[..., 3:]) + g[..., :3]
    a[3:12, 4:12, :3] = np.where(cv2.resize(g[..., 3], (8, 9))[..., None] > .5, g[..., :3].max((0, 1)) * .8, 1)
    a[[0, -1]] = a[:, [0, -1]] = (.72, .72, .72, 1)
    return a


def cards(im, t, since, seed=4, n=13):
    """They fly across, sharp while everything else is smeared."""
    r = np.random.default_rng(seed)
    for k in range(n):
        z = r.uniform(.4, 1.5) ** 1.3
        x0, y0, vx, vy = r.uniform(.15, 1.9), r.uniform(.05, 1.0), -r.uniform(1.6, 3.0) * z ** .4, r.uniform(-.25, .7)
        a = t - since
        slow = (1 - math.exp(-a * 3.2)) / 3.2
        x, y = x0 + vx * slow, y0 + vy * slow + .5 * a * a
        if not -.2 < x < 1.2 or not -.2 < y < 1.25:
            continue
        p0, p1, p2 = r.uniform(0, 6, 3) + a * r.uniform(-7, 7, 3)
        c = np.array([[-25, -35], [25, -35], [25, 35], [-25, 35]], float) * z * N / 1080 * 1.9
        q = np.stack([c[:, 0] * math.cos(p0), c[:, 1] * (.35 + .65 * abs(math.cos(p1)))], 1)
        s = 1 + (c[:, 0] * math.sin(p0)) / (N * .6)
        q = q * s[:, None] @ np.array([[math.cos(p2), math.sin(p2)], [-math.sin(p2), math.cos(p2)]]) + np.array([x * N, y * N])
        m = cv2.getPerspectiveTransform(np.float32([[0, 0], [50, 0], [50, 70], [0, 70]]), np.float32(q))
        g = cv2.warpPerspective(playing(k), m, (N, N), flags=cv2.INTER_NEAREST if z > .9 else cv2.INTER_LINEAR)
        g[..., :3] *= g[..., 3:] * (.80 + .20 * abs(math.cos(p0)))
        im = over(im, g)
    return im


# ---- the scenes

def jolt(im, t, since, much=.10, fast=6.0, calm=.070, long=.24):
    """What a new picture does when it comes too fast: up and down, once more, and it stands."""
    a = t - since
    if not 0 < a < long:
        return im
    fade = much * math.exp(-a / calm) * min(1, (long - a) / .05)
    w = 2 * math.pi * fast
    y, v = -fade * math.sin(w * a) * 1.5, -fade * 1.5 * (w * math.cos(w * a) - math.sin(w * a) / calm)
    im = cv2.warpAffine(im.astype(np.float32), move(1 + .25 * fade, .5 + .18 * y, .5 + y, 8 * y)[:2], (N, N), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
    return smeared(im, .18 * v / 60 * 1.6, v / 60 * 1.6)


def study(t):
    n = round(t * 60)
    im = curve(take("study", t), .03, .95 if n < 40 else .80 if n < 76 else 1.0, 1.1)[..., :3].mean(2, keepdims=True) * np.ones(3, np.float32)
    im = zoomed(im, .16 * min(1, max(0, (n - 104) / 8)) if n < 112.5 else 0)  # only the last time it is too fast to see
    for k, much in ((13, .035), (40, .10), (76, .10), (113, .07)):
        im = jolt(im, t, k / 60, much)
    im = dust(vignette(im, .8), t, n=22)
    return im * (1 - ease(t, 2.32, 2.47))


def earth(t):
    zoom = 1.0 + .06 * (t - 2.45) + .55 * ease(t, 3.20, 3.36, 2.4)
    im = stars(t, n=330, grow=.5 * (zoom - 1))
    e = curve(take("earth", t), .0, .9, .85)
    im = over(im, warp(e, move(.62 * zoom, .5, .5 + .008 * math.sin(3 * t), 5 * math.sin(1.7 * t))))
    im = zoomed(im, .30 * bell(t, 3.19, 3.38), turn=3 * bell(t, 3.19, 3.38))
    return im * ease(t, 2.45, 2.60, 1.5)


def columns(s, px, xs, y0, much, gap=1.35, stagger=True):
    """One word, over and over, from top to bottom."""
    col = words(s, max(1, round(px * N / 1080)))
    bg = np.zeros((N, N), np.float32)
    h, w = col.shape
    for i, x in enumerate(xs):
        for k in range(-1, N // int(h * gap) + 3):
            y, a = int(y0 * N) + int(k * h * gap) + (i % 2 * h // 2 if stagger else 0), int(x * N - w / 2)
            y1, y2, x1, x2 = max(0, y), min(N, y + h), max(0, a), min(N, a + w)
            if y2 > y1 and x2 > x1:
                bg[y1:y2, x1:x2] = np.maximum(bg[y1:y2, x1:x2], col[y1 - y:y2 - y, x1 - a:x2 - a])
    return bg[..., None] * much


def bigstars(t, seed=3, n=9):
    """A few that are near enough to have a shape."""
    im = np.zeros((N, N), np.float32)
    r = np.random.default_rng(seed)
    f = N / 1080
    for k in range(n):
        x, y, s = r.uniform(.03, .97) - .05 * (t - 4), (r.uniform(0, 1) + .03 * t) % 1, f * r.uniform(6, 15) * (1 + .25 * math.sin(9 * t + k))
        p = [(x * N + math.cos(a) * s * q, y * N + math.sin(a) * s * q) for a, q in ((i * math.pi / 4 + k, 1 if i % 2 == 0 else .42) for i in range(8))]
        cv2.fillPoly(im, [np.int32(p)], 1.0, cv2.LINE_AA)
    return im[..., None]


def hold(t):
    y0 = -.10 - .04 * (t - 3.7)
    col = columns("CHECKMATE", 6, (.02, .5, .98), y0, 1.0, stagger=False)
    im = np.maximum(col * .17 * np.ones(3, np.float32), np.maximum(stars(t, 8, 190, .03), bigstars(t)))
    a = curve(take("hold", t), .08, .80, 1.25)
    a = warp(a, move(1.06 + .035 * (t - 3.8), .5, .5))
    im = over(im, a)
    im = im + col * a[..., 3:] * .07  # it is written over him too
    return shaken(vignette(im, .5), t, 3.75, (.03, .13), calm=.12, turn=4, zoom=.05, long=.6)


def onto(a, corners):
    """A flat picture, laid into four corners (0..1)."""
    h, w = a.shape[:2]
    m = cv2.getPerspectiveTransform(np.float32([[0, 0], [w, 0], [w, h], [0, h]]), np.float32(corners) * N)
    return cv2.warpPerspective(a, m, (N, N), flags=cv2.INTER_LINEAR)


def face(t):
    u = t - 5.06
    him = curve(take("face", t), .02, .60, .92)
    him = warp(him, move(1.02 + .05 * u, .5, .5 + .01 * u))
    him[..., :3] = him[..., :3].mean(2, keepdims=True)
    im = np.full((N, N, 3), .075, np.float32)
    im += columns("!!", 9, (.06, .19, .81, .94), -.12 + .22 * u, .26, 1.5)
    im = over(im, him)
    # what he sees before him: the board, square by square, on his own forehead
    k = min(3, int(max(0, u - .10) / .22))
    q = np.array([[.17, .00], [.80, .05], [.74, .64], [.10, .57]]) + np.array([.05 * u, .03 - .10 * u]) + ((0, 0), (.02, .06), (-.05, -.10), (.04, .02))[k]
    d = onto(np.pad(diagram(40, 6 + k), 1), q)
    on = onto(np.ones((320, 320), np.float32), q)
    show = (.80 * ease(u, .12, .30, 2) * (.85 + .15 * math.sin(u * 60)))
    lit = d[..., None]
    im = im * (1 - show * on[..., None]) + show * on[..., None] * np.clip(im * (.42 + .95 * lit) + .10 * lit, 0, 1)
    for s, x, y, px, a in (("QUEEN'S GAMBIT" if SUIT else "VILLAGER GAMBIT", .68, .39 if SUIT else .70, 4, 6), ("SICILIAN DEFENSE" if SUIT else "HRMM DEFENSE", .40 if SUIT else .22, .735 if SUIT else .62, 4, 6)):
        w = words(s, max(1, round(px * N / 1080)))
        g = warp(w, move(1, x + .10 * (u - .5) * (1 if x < .5 else -1), y, a - 6 * u, size=w.shape[::-1]))
        im = im * (1 - .9 * g[..., None] * ease(u, .2, .35)) if SUIT else im + g[..., None] * .42 * ease(u, .2, .35)
    men = curve(take("board", t), .02, .50)  # the men stand between him and us, much too near to be sharp
    men[..., :3] = men[..., :3].mean(2, keepdims=True)
    men = warp(men, move(1.55 + .1 * u, .5, 1.13 - .06 * u, -4 + 5 * u))
    men = cv2.GaussianBlur(men, (0, 0), (.007 + .008 * u) * N)
    im = over(im, men, .96)
    im = cv2.GaussianBlur(im, (0, 0), max(.3, .008 * N * ease(u, .66, 1.0, 1.6)))
    im = im * np.array([1.0, .975, .90], np.float32)
    im = vignette(dust(im, t, 7, 20), 1.0)
    im = shaken(im, t, 5.06, (.03, .15), calm=.13, turn=6, zoom=.06, long=.5)
    gone = 0 if SUIT else ease(t, 6.02, 6.16, 2.0)
    if gone > 0:
        im = cv2.warpAffine(im, move(1, .5 - .75 * gone, .5)[:2], (N, N))
        im = smeared(im, .20 * bell(t, 6.0, 6.2), 0)
    return im


def worry(t):
    lean = ease(t, 6.55, 6.98, 2.0)
    u = t - 6.12
    x0, y0 = -.18 - .22 * lean, -.10 + .48 * lean  # where the clock ends, if it does
    im = np.repeat(clock((cx - x0) * .80, (cy - y0) * .80, .30 * u + .55 * lean, .45 * u + .75 * lean)[..., None], 3, 2)
    im = cv2.GaussianBlur(im, (0, 0), .8 * N / 1080)
    fine = np.hypot(cx - x0, cy - y0)[..., None]
    im = im * np.clip(fine * 7, 0, 1)
    him = curve(take("worry", t), .04, .96)
    him = paper(warp(him, move(1.06 + .10 * lean, .52 + .10 * lean, .60 - .01 * lean, 3 * lean)), .0065)
    shadow = cv2.GaussianBlur(np.roll(him[..., 3], (int(.012 * N), int(.02 * N)), (0, 1)), (0, 0), .016 * N)
    im = over(im * (1 - .6 * shadow[..., None]), him)
    im = shaken(im, t, 6.12, (.09, .05), calm=.12, turn=9, zoom=.10, long=.55)
    come = 1 - out(t, 6.10, 6.26)
    if come > .002:
        im = cv2.warpAffine(im.astype(np.float32), move(1, .5 + .9 * come, .5)[:2], (N, N))
        im = smeared(im, .28 * come ** .7, 0)
    return cards(im, t, 6.10) if u < 1.2 else im


@lru_cache(None)
def sums():
    """What is written on the dial when one looks closely."""
    a = np.zeros((N, N), np.float32)
    r = np.random.default_rng(31)
    for s in ("E = mc2", "Qh7# ?", "a2 + b2 = c2", "(x-h)2 + k", "9 x 64 = 576", "f(x) = !!", "1. e4 e5", "2. Nf3 Nc6", "x = 28,000,000", "IQ/2 > 100", "HRMM = 0") * 2:
        w = words(s, max(1, round(r.integers(2, 5) * N / 1080)))
        a = np.maximum(a, warp(w, move(1, r.uniform(.05, .95), r.uniform(.03, .97), r.uniform(-14, 14), size=w.shape[::-1])))
    return a


def fall(t):
    u = t - 7.30
    a = .5 + .10 * math.sin(.8 * u)
    x, y = cx * 1.0 + .06, cy * 1.0 - .10
    x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
    d = 1 / (1 + .42 * x - .18 * y)
    x, y = x * d * 1.0, y * d * .78
    im = clock(x, y, .20 * u, .26 * u, True, 1, 2.3)
    paperish = 1.04 + .05 * ragged(12) * .5
    im = np.where(im > .5, im * paperish, im)
    im = np.where(im > .5, np.minimum(1, im + .12 * warp(sums(), move(1.05 + .05 * u, .5 - .02 * u, .5 + .02 * u))), im)
    far, ang = np.hypot(x, y), np.arctan2(x, -y)
    for turn, long, wide in ((1.1 * t, .95, .030), (.22 * t + 2, .66, .046)):  # its hands, much too fine
        q = ang - turn
        p, v = far * np.cos(q), np.abs(far * np.sin(q))
        ring = lambda at, size, thick: (np.hypot(p - long * at, v) < wide * size) & (np.hypot(p - long * at, v) > wide * (size - thick))
        hand = ((v < wide * (1 - .75 * p / long)) & (p > -.22) & (p < long)) | ring(.62, 2.6, .9) | ring(.80, 1.7, .8) | (np.hypot(p, v) < wide * 2.0) | ring(-.22, 2.2, .9)
        hand |= (np.abs(p - long * .97) + v * 1.2 < wide * 2.2) | (np.hypot(p - long * .46, v - wide * 2.2) < wide * 1.1) & (np.hypot(p - long * .46, v - wide * 2.7) > wide * .9)
        im = np.where(hand, .02, im)
    im = cv2.GaussianBlur(im.astype(np.float32), (0, 0), 1.0 * N / 1080)
    im = np.repeat(im[..., None], 3, 2)
    men = take("tumble", t).copy()
    men[..., :3] = np.clip(men[..., :3] - .10, 0, 1) * .5  # only their outline
    im = over(im, warp(men, move(1.22 + .10 * u, .5, .5, 7 * u)))
    him = curve(take("fall", t), .03, .84)
    him = warp(him, move(1.16 + .05 * u, .5, .5 + .012 * math.sin(t * 2.2), 0))
    shadow = cv2.GaussianBlur(np.roll(him[..., 3], (int(.035 * N), int(.02 * N)), (0, 1)), (0, 0), .018 * N)
    im = im * (1 - .55 * shadow[..., None])
    im = over(im, paper(him, .012))
    near = warp(men, move(2.2 + .2 * u, 1.0 - .02 * u, 1.04 - .10 * u, 40 + 12 * u, (.10, .78)))  # one goes past the lens
    near = cv2.GaussianBlur(near, (0, 0), .010 * N)
    im = over(im, near)
    im = dust(im, t, 9, 14, True)
    im = shaken(vignette(im, .35), t, 7.317, (.04, .12), calm=.13, turn=9, zoom=.10, long=.6)
    return im * (1 - ease(t, 9.16, 9.50, 2))


def point(t):
    fade = ease(t, 9.45, 9.85, 1.6)
    z = ease(t, 10.42, 10.98, 2.2)
    big = math.exp(math.log(3.0) * (1 - z)) * (1 - .035 * (t - 9.5))
    # everything stands in the picture as it is at the end; the camera goes away from him
    hx, hy = FEET[0], FEET[1] - .16
    aim = move(big, .34, .54, 0, (hx, hy))
    cam = move(big, .5, .5, 0, (.5, .5)) * z + aim * (1 - z)
    wall = chalk()[..., 0]
    wall = warp(wall, move(1.22 + .10 * (big - 1), .5 + .04 * (1 - z) - .01 * (t - 10), .5, -3 + 2 * z))[..., None] * np.ones(3, np.float32)
    im = wall * (.03 + .36 * smoke(.35, -.1, 1.25) + .42 * z * smoke(-.02, -.25, .95)) * ease(t, 9.95, 10.45, 1.5)
    if t > START["giant"]:
        g = curve(take("giant", t), .03, .70, 1.0)
        im = over(im, warp(g, cam @ move(1.2, .5, .5)))
    him = paper(curve(take("point", t), .03, 1.0), .008)
    him = warp(him, cam @ move(.34, FEET[0], FEET[1], 0, (.5, FOOT)))
    im = over(im, him)
    im = zoomed(im, .07 * bell(t, 10.42, 10.9))
    im = vignette(dust(im, t, 12, 16), .6)
    return im * fade * (1 - ease(t, 11.78, 11.95, 2))


FEET, FOOT = (.395, .612), .952  # where he stands on the other one's hand; where his feet are in his own picture


def bow(t):
    f = ease(t, 12.95, 13.40, 2.2)
    im = np.zeros((N, N, 3), np.float32)
    s = 1.02 - .015 * (t - 12) - .13 * f - .03 * max(0, t - 13.2)
    if f > 0:
        g = t - 13.0
        m = np.float32([[1.02 + .03 * g, 0, -N * (.36 + .12 * g)], [0, 1.02 + .03 * g, -N * (.98 - .42 * f - .20 * g)]])
        im = cv2.warpAffine(collage(), m, (N, N))
        im = np.clip(im - .10, 0, 1) ** 1.25 * .95 * f
        im = smeared(im, 0, .20 * bell(t, 12.93, 13.35))
        im = im * (.30 + .55 * np.clip(FAR * 1.1, 0, 1))[..., None]
    him = curve(take("bow", t), .04, .86)
    him = warp(him, move(s, .5 - .015 * f, .50 + .02 * f, 0))
    glow = cv2.GaussianBlur(him[..., 3], (0, 0), .022 * N)
    im = im * (1 - .5 * glow[..., None]) + .30 * glow[..., None]
    im = over(im, paper(him, .011))
    im = dust(im, t, 14, 12)
    return im * out(t, 11.93, 12.02) * (1 - ease(t, 14.12, 14.28, 2))


def frame(im, t):
    """The other one, in gold, on a black wall."""
    f = ease(t, 15.30, 16.9, 1.6)
    s = .62 - .035 * (t - 14.25) * (1 - f) - .345 * f
    x, y = .50 - .22 * f, .46 - .235 * f
    a = curve(take("think", t), .03, .55, 1.15)
    a = a[..., :3].mean(2, keepdims=True) * np.ones(3, np.float32)
    a = vignette_of(a)
    h, w = a.shape[:2]
    hh = int(s * 1.02 * N)
    ww = int(hh * w / h)
    a = cv2.resize(a, (ww, hh), interpolation=cv2.INTER_AREA)
    e = max(1, round(.0042 * N * (.6 + .4 * (1 - f))))
    b = np.ones((hh + 2 * e, ww + 2 * e, 3), np.float32) * np.array(GOLD, np.float32) / 255
    b *= np.interp(np.arange(hh + 2 * e), [0, hh], [1.1, .75]).astype(np.float32)[:, None, None]
    b[e:-e, e:-e] = a
    y0, x0 = int(y * N - b.shape[0] / 2), int(x * N - b.shape[1] / 2)
    im[max(0, y0):y0 + b.shape[0], x0:x0 + b.shape[1]] = b[max(0, -y0):]
    return im


@lru_cache(4)
def shade(h, w):
    y, x = np.mgrid[-1:1:h * 1j, -1:1:w * 1j]
    return (1 - .5 * np.clip(np.hypot(x, y) - .6, 0, 1))[..., None].astype(np.float32)


def vignette_of(a):
    return a * shade(*a.shape[:2])


def last(t):
    im = np.zeros((N, N, 3), np.float32)
    floor = ease(t, 16.25, 17.4, 1.6)
    if floor > 0:
        far = np.maximum(cy - .44, 1e-3)  # below this line there is a floor
        d = .32 / far
        q = (np.floor((cx + .25) * d * 1.45 + 40.3) + np.floor(d * 1.9 + (t - 16) * .35 + 9)) % 2
        v = np.where(cy > .44, (.02 + .95 * q) * np.clip((cy - .50) * 2.3, 0, 1), 0)
        im += cv2.GaussianBlur(v.astype(np.float32), (0, 0), 1.0 * N / 1080)[..., None] * floor
    im = frame(im, t) * out(t, 14.25, 14.45)
    if t >= START["reach"]:
        up = out(t, 15.42, 17.0)
        a = curve(take("reach", t), .02, .82, 1.05)
        a = warp(a, move(.92 + .02 * (t - 16), .69 - .02 * up + .06 * (1 - up), .59 + .95 * (1 - up), 0, (.5, .5)))
        dark = cv2.GaussianBlur(a[..., 3], (0, 0), .03 * N)
        im = im * (1 - .55 * dark[..., None])
        im = over(im, a)
    im = vignette(im, .35)
    return zoomed(im, .30 * ease(t, 18.24, 18.44, 2))


def mate(t):
    """It is over."""
    im = np.zeros((N, N, 3), np.float32)
    k = t - 18.56
    w = words("CHECKMATE", max(1, round(16 * N / 1080)))
    s = 1 + .9 * (1 - out(t, 18.56, 18.66)) + .10 * k
    r = np.random.default_rng(int(t * 60) // 2)
    shake = .010 * max(0, 1 - k / .25)
    g = warp(w, move(s, .5 + shake * r.normal(), .5 + shake * r.normal(), 0, size=w.shape[::-1]))
    im += g[..., None]
    return dust(im, t, 21, 16) * (1 - ease(t, 18.84, 18.96, 1.5))


def hits():
    """The pictures that bang: number -> what of which scene is left."""
    f = {k: None for k in range(4)}
    f[4] = lambda: edges(study(.44))
    for k, p in zip(range(5, 13), (.42, .22, .06, .035, .02, .01, .004, .002)):
        f[k] = lambda p=p, k=k: ink(study(.44), p, True, .06 + .02 * (k - 5), 3)
    for k, p in zip(range(212, 217), (.045, .018, .007, .002, 0)):
        f[k] = lambda p=p, k=k: ink(earth(3.5), p, False, .12 + .05 * (k - 212), 20, k == 212)
    for k, p in zip(range(217, 225), (.003, .010, .014, .010, .004, 0, 0, .012)):
        f[k] = lambda p=p, k=k: ink(hold(4.3), p, True, .10 + .03 * (k - 217), 21 + k // 4)
    for k in range(291, 297):
        f[k] = lambda k=k: ink(hold(4.8), .075, k == 296, .05 + .008 * (k - 291), 30, True)
    for k, p in zip(range(297, 304), (.018, .010, .060, .048, .034, .024, .014)):
        f[k] = lambda p=p, k=k: ink(hold(4.8) if k < 299 else face(5.6), p, True, .10 + .04 * (k - 297), 31 + (k > 298))
    for k in range(423, 427):
        f[k] = lambda k=k: ink(worry(k / 60), .33, False, .03, 40)
    f[427], f[428], f[429] = 0, None, None
    for k, p, w in zip(range(430, 436), (.04, .13, .20, .17, .07, .06), (True, False, False, False, False, False)):
        f[k] = lambda p=p, w=w, k=k: ink(worry(7.0), p, w, .55, 41 + k // 2, soft=.002)
    for k, p in zip(range(436, 439), (.24, .36, .33)):
        f[k] = lambda p=p, k=k: ink(fall(7.9), p, True, .14 - .04 * (k - 436), 43, dark=True)
    for k, p, w in zip(range(1106, 1114), (.30, .16, .20, .08, .03, 0, .02, 0), (False, False, True, True, True, True, False, False)):
        f[k] = lambda p=p, w=w, k=k: ink(last(18.42), p, w, .30, 60 + k // 3, k == 1106)
    return f


HITS = hits()


def square(t):
    n = round(t * 60)
    if n in HITS:
        h = HITS[n]
        im = np.ones((N, N, 3), np.float32) if h is None else np.zeros((N, N, 3), np.float32) if h == 0 else h()
    elif t < 2.45:
        im = study(t)
    elif n < 212:
        im = earth(t)
    elif n < 291:
        im = hold(t)
    elif t < 6.12 or SUIT:
        im = face(t)
    elif n < 423:
        im = worry(t)
    elif t < 9.48:
        im = fall(t)
    elif t < 11.95:
        im = point(t)
    elif t < 14.26:
        im = bow(t)
    elif n < 1106:
        im = last(t)
    else:
        im = mate(t)
    im = im.astype(np.float32)
    r = np.random.default_rng(int(t * 24))
    grain = cv2.resize(r.normal(size=(N // 2, N // 2)).astype(np.float32), (N, N), interpolation=cv2.INTER_LINEAR)
    im = im + (grain * .020 * np.clip(im.mean(2) * 3, .0, 1))[..., None]
    im = np.ascontiguousarray(im)
    w = words(MARK, max(1, round(3 * N / 1080)))
    y, x = int(.030 * N), N - w.shape[1] - int(.028 * N)
    part = im[y:y + w.shape[0], x:x + w.shape[1]]
    part[:] = part * (1 - .5 * w[..., None]) + .5 * w[..., None] * (1 if part.mean() < .6 else 0)
    return np.clip(im * 255 + .5, 0, 255).astype(np.uint8)


def picture(k):
    t = k / 60
    im = np.zeros((N * 16 // 9, N, 3), np.uint8)
    y = (im.shape[0] - N) // 2
    im[y:y + N] = square(t)
    return im.tobytes()


if __name__ == "__main__":
    todo = range(0, round(END * 60), NTH)
    music = [] if MUSIC == "none" else ["-i", MUSIC]
    sound = [] if MUSIC == "none" else ["-map", "0:v", "-map", "1:a", "-af", f"loudnorm=I=-14:TP=-1.5:LRA=11,afade=t=out:st={END - .12}:d=0.12", "-ar", "48000", "-c:a", "aac", "-b:a", "192k", "-t", str(END)]
    w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{N}x{N * 16 // 9}", "-r", str(60 / NTH), "-i", "-", *music, *sound, "-c:v", "libx264", "-crf", "17", "-preset", "medium", "-pix_fmt", "yuv420p", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    if not SUIT:
        collage()  # once for all
        chalk()
    with Pool(4) as p:
        for a in p.imap(picture, todo, 4):
            w.stdin.write(a)
    w.stdin.close()
    sys.exit(w.wait())
