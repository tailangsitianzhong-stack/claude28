"""edit.py <takes> <textures> <the video the music comes from, or none> <out.mp4> [every nth picture] [size of the square]

Black and white, cut to the music, he himself cut out of paper with a white edge. Everything flat is made here: the clock without an end, the stars,
the frames in which it bangs, the pieces of paper, the words. A square in the middle of a tall black picture.
"""
import math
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
END = 19.0
MARK = "@Minefoot"
START = dict(study=0.12, earth=2.44, hold=3.76, face=5.08, board=5.08, worry=6.07, fall=7.28, tumble=7.28, point=9.45, giant=10.42, bow=11.93, think=14.25, reach=15.35)
WORDS = [(0.48, 1.74, "HE IS THINKING"), (1.84, 2.40, "BRILLIANT"), (2.62, 3.45, "THE WHOLE WORLD"), (3.72, 4.85, "IN HIS HANDS"), (5.16, 6.03, "IQ 9999"), (6.28, 7.05, "NO TIME LEFT"), (7.36, 8.12, "HE FALLS"),
         (8.18, 9.28, "WITH STYLE"), (9.94, 10.62, "HEY, YOU"), (10.98, 11.84, "STEVE"), (12.05, 12.74, "THANK YOU"), (12.80, 14.18, "FOR THE GAME"), (14.72, 15.62, "HE STILL THINKS"), (15.90, 16.62, "HE CAN WIN"), (17.10, 18.20, "ONE LAST MOVE")]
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


def paper(a, wide=0.0075, seed=0):
    """Cut out by hand: a white edge that is not quite even."""
    k = max(3, int(wide * N) * 2 + 1)
    solid = a[..., 3]
    d = cv2.distanceTransform((solid < 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    n = ragged(seed)[:a.shape[0], :a.shape[1]]
    edge = np.clip(k / 2 * (1 + 0.30 * n) - d + 0.5, 0, 1)
    white = np.maximum(edge * 0.97, 0)
    alpha = np.maximum(solid, edge)
    return np.dstack([a[..., :3] + (white * (1 - solid))[..., None], alpha])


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
        b = (b + cv2.warpAffine(b, m[:2], (a.shape[1], a.shape[0]), borderMode=cv2.BORDER_REPLICATE)) / 2
    return b


def smeared(a, x, y):
    """Blurred along a straight way, in parts of the square."""
    if math.hypot(x, y) * N < 1.5:
        return a
    b = a.astype(np.float32)
    for k in range(5):
        f = 0.5 ** (k + 1)
        m = np.float32([[1, 0, x * N * f], [0, 1, y * N * f]])
        b = (b + cv2.warpAffine(b, m, (a.shape[1], a.shape[0]), borderMode=cv2.BORDER_REPLICATE)) / 2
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


def caption(im, t):
    for a, b, s in WORDS:
        if a <= t < b:
            px = max(1, round(N / 1080 * 5))
            w = words(s, px)
            pad = 3 * px
            box = np.zeros((w.shape[0] + 2 * pad - px, w.shape[1] + 2 * pad), np.float32)
            box[pad:pad + w.shape[0], pad:pad + w.shape[1]] = w
            up = out(t, a, a + 0.16, 0.8)
            y = int(N * 0.955 - box.shape[0] / 2 + (1 - up) * N * 0.045)
            x = (N - box.shape[1]) // 2
            h = min(box.shape[0], N - y)
            colour = np.array(GOLD, np.float32) / 255 if s == "STEVE" else np.ones(3, np.float32)
            much = min(1, (t - a) / 0.05 + 0.3)
            im[y:y + h, x:x + box.shape[1]] = im[y:y + h, x:x + box.shape[1]] * (1 - much) + much * box[:h, :, None] * colour
    return im


# ---- the clock without an end

@lru_cache(None)
def dial(light):
    """One ring of the clock, unrolled: 12 hours wide, from its inside to its outside."""
    hour, high = 56, 60
    im = Image.new("L", (12 * hour, high), 226 if light else 196)
    d = ImageDraw.Draw(im)
    font = ImageFont.truetype("/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf", 31)
    for k, s in enumerate("XII I II III IIII V VI VII VIII IX X XI".split()):
        layer = Image.new("L", (90, 40), 0)
        ImageDraw.Draw(layer).text((45, 20), s, font=font, fill=255, anchor="mm")
        box = layer.getbbox()
        layer = layer.crop(box)
        layer = layer.resize((min(layer.width, 45), 25)).point(lambda v: 255 if v > 110 else 0)
        im.paste(8, (int((k + 0.5) * hour - layer.width / 2), 17), layer)
    a = np.array(im, float)
    x = np.arange(12 * hour)
    for m in range(60):
        c = int((m + 2.5) * hour / 5)
        a[49:54 if m % 5 else 56, max(0, c - (1 if m % 5 else 2)):c + 2] = 10
    a[47] = a[13] = 14
    a[57:] = 8
    a[:3] = 6
    teeth = (x // 7) % 2 == 0
    a[3:9] = np.where(teeth, 6, 150 if not light else 226)
    a[9:11] = 6
    a = a[::-1] / 255  # row 0 is the outside
    if not light:
        shine = 0.70 + 0.30 * np.cos(x / (12 * hour) * 4 * math.pi + 0.8) + 0.16 * np.cos(x / (12 * hour) * 10 * math.pi)
        a = a * np.clip(shine, 0.25, 1.15)
    return a.astype(np.float32)


def clock(x, y, zoom, turn, light=False, arms=1, ratio=2.3):
    """The rings are one line that winds inwards for ever. x, y: where on it; zoom in rings."""
    p = math.log(ratio)
    r, a = np.log(np.maximum(np.hypot(x, y), 1e-4)), np.arctan2(x, -y) + turn
    k = arms * p / (2 * math.pi)
    u = (r + a * k) / p - zoom
    d = dial(light)
    row = ((1 - (u - np.floor(u))) * d.shape[0]).astype(int).clip(0, d.shape[0] - 1)
    col = ((a / (2 * math.pi)) % 1 * d.shape[1]).astype(int).clip(0, d.shape[1] - 1)
    v = d[row, col]
    return v * np.clip((r + 4.2) / 1.4, 0, 1) if not light else v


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


def dust(im, t, seed=2, n=26, dark=False):
    """Scraps in the air, near the lens."""
    im = np.array(im, np.float32, order="C")
    r = np.random.default_rng(seed)
    for k in range(n):
        x, y, z = r.uniform(0, 1), r.uniform(0, 1), r.uniform(0.3, 1)
        x = (x + 0.10 * z * math.sin(t * 1.1 + k) + 0.05 * t * z) % 1
        y = (y - 0.16 * t * z) % 1
        s = N / 1080 * (2 + 9 * z * r.uniform(0.2, 1))
        m = cv2.boxPoints(((x * N, y * N), (s, s * r.uniform(0.5, 1.6)), 90 * r.uniform() + t * 160 * r.uniform(-1, 1))).astype(np.int32)
        cv2.fillConvexPoly(im, m, (0.04,) * 3 if dark or k % 3 == 0 else (0.62,) * 3)
    return im


@lru_cache(None)
def item(name):
    a = np.array(Image.open(TEX / "item" / f"{name}.png").convert("RGBA"), np.float32)[:16] / 255
    a[..., :3] *= a[..., 3:]
    return a


def vignette(im, much=0.55):
    return im * (1 - much * np.clip(FAR - 0.55, 0, 1) ** 1.5)[..., None]


def bang(im, t, white, seed=0, at=(0.5, 0.5), level=0.42):
    """A picture hit so hard that only black and white are left of it."""
    g = zoomed(im.mean(2), 0.55, at, 5)
    n = ragged(seed + 50)
    b = np.clip((g + 0.05 * n - level) * 40, 0, 1)
    if white:
        b = 1 - b
    b = np.array(b, np.float32, order="C")
    r = np.random.default_rng(seed + int(t * 60) // 2)
    ink = 0.0 if white else 1.0
    c = np.array(at) * N
    for _ in range(80):
        a, d, l = r.uniform(0, 2 * math.pi), r.uniform(0.32, 1.35), r.uniform(0.04, 0.22)
        w = r.uniform(0.001, 0.006) * N * d
        u, v = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])
        p = [c + u * d * N / 2, c + u * (d + l * 0.6) * N / 2 + v * w, c + u * (d + l) * N / 2, c + u * (d + l * 0.6) * N / 2 - v * w]
        cv2.fillConvexPoly(b, np.int32(p), ink)
    return np.repeat(b[..., None], 3, 2).astype(np.float32)


@lru_cache(None)
def diagram(cell=24, seed=0):
    """A board from above with letters for men, as in a newspaper."""
    r = np.random.default_rng(seed)
    a = np.zeros((8 * cell, 8 * cell), np.float32)
    for y in range(8):
        for x in range(8):
            a[y * cell:(y + 1) * cell, x * cell:(x + 1) * cell] = 0.86 if (x + y) % 2 == 0 else 0.42
            if r.uniform() < 0.30:
                g = words("KQRBNP"[r.integers(6)], 2)
                h, w = g.shape
                p = a[y * cell + (cell - h) // 2:, x * cell + (cell - w) // 2:][:h, :w]
                p[g > 0] = r.choice([0.02, 1.0])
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


@lru_cache(None)
def chalk():
    """Faint thoughts on a dark wall."""
    a = np.zeros((N, N), np.float32)
    f = N / 1080
    for s, x, y, px, turn in (("C H E C K", .60, .20, 9, -4), ("Qh7#", .52, .44, 11, 6), ("IQ > 9000", .30, .30, 6, 3), ("e4!!", .66, .66, 10, -8), ("Nf6+", .30, .62, 7, 5), ("1-0", .50, .82, 12, -5), ("HRMM", .16, .14, 7, -8)):
        g = words(s, px)
        a = np.maximum(a, cv2.warpAffine(g, move(f, x, y, turn, size=g.shape[::-1])[:2], (N, N)))
    g = diagram(seed=4) * .8
    a = np.maximum(a, cv2.warpAffine(g, move(1.4 * f, .80, .42, 9, size=g.shape[::-1])[:2], (N, N)))
    return (cv2.GaussianBlur(a, (0, 0), 1.2 * f) * (0.75 + 0.25 * ragged(3)))[..., None]


# ---- the scenes

def study(t):
    im = curve(take("study", t))[..., :3]
    fast = bell(t, .47, .68) * .10 + bell(t, 1.15, 1.40) * .32 + bell(t, 1.83, 2.06) * .34
    im = zoomed(im, fast)
    im = smeared(im, .06 * bell(t, .67, .87), 0)
    im = vignette(im)
    im = dust(im, t, n=20)
    return im * (1 - ease(t, 2.34, 2.45))


def earth(t):
    zoom = 1.0 + .06 * (t - 2.45) + .75 * ease(t, 3.20, 3.36, 2.4)
    im = stars(t, grow=.5 * (zoom - 1))
    e = curve(take("earth", t), .0, .9, .85)
    im = over(im, warp(e, move(.82 * zoom, .5, .5)))
    im = zoomed(im, .30 * bell(t, 3.19, 3.38))
    return im * ease(t, 2.45, 2.60, 1.5)


def hold(t):
    f = out(t, 3.76, 4.0)
    col = words("CHECKMATE", max(1, round(5 * N / 1080)))
    bg = np.zeros((N, N), np.float32)
    h, w = col.shape
    y0 = -int((t - 3.7) * 46 * N / 1080)
    for i, x in enumerate(np.linspace(.02, .98, 4)):
        for k in range(-1, N // int(h * 1.35) + 3):
            y, a = y0 + int(k * h * 1.35) + i % 2 * h // 2, int(x * N - w / 2)
            y1, y2, x1, x2 = max(0, y), min(N, y + h), max(0, a), min(N, a + w)
            if y2 > y1 and x2 > x1:
                bg[y1:y2, x1:x2] = np.maximum(bg[y1:y2, x1:x2], col[y1 - y:y2 - y, x1 - a:x2 - a] * .20)
    im = np.maximum(np.repeat(bg[..., None], 3, 2), stars(t, 8, 90, .03) * .9)
    a = curve(take("hold", t), .03, .80, 1.0)
    s = 1.0 + .10 * (1 - f) + .035 * (t - 3.8)
    im = over(im, warp(a, move(s, .5, .5 + .05 * (1 - f))))
    im = smeared(im, 0, .22 * (1 - out(t, 3.76, 3.95)))
    return im


def face(t):
    im = curve(take("face", t), .06, .86, 1.15)[..., :3].mean(2, keepdims=True) * np.ones(3, np.float32)
    b = curve(take("board", t), .05, .8)[..., :3].mean(2)
    f = out(t, 5.08, 5.30)
    m = move(1.18 + .10 * (t - 5.1), .52, .50, 7 - 9 * (t - 5.1))
    b = warp(b, m)
    im = 1 - (1 - im) * (1 - .30 * b[..., None])  # both at once, as on one film
    im *= (.60 + .62 * b[..., None])
    d = warp(diagram(seed=6), move(2.5 * N / 1080, .30 + .08 * (t - 5.1), .16, -10, size=(192, 192)))
    im = np.maximum(im, d[..., None] * .34)
    for k, (s, x, y, p) in enumerate((("VILLAGER GAMBIT", .74, .13, 4), ("HRMM DEFENSE", .22, .52, 4), ("EMERALD OPENING", .78, .60, 4), ("!!", .10, .33, 12), ("!!", .91, .36, 12), ("!!", .12, .76, 12), ("!!", .90, .82, 12))):
        w = words(s, max(1, round(p * N / 1080)))
        x += (.12 if k % 2 else -.12) * (t - 5.55)
        g = warp(w, move(1, x, y, -8 + 9 * (t - 5.1), size=w.shape[::-1]))
        im = im * (1 - g[..., None] * .55) + g[..., None] * .55
    im = im * np.array([1.0, .985, .94], np.float32)
    im = vignette(dust(im, t, 7, 18), .7)
    return smeared(im, .16 * bell(t, 5.98, 6.10), .34 * (1 - f))


def worry(t):
    f = out(t, 6.07, 6.30)
    lean = ease(t, 6.62, 6.95, 2.2)
    x, y = cx - .10 + .55 * lean, cy + .12 - .25 * lean
    c, s = math.cos(.35 * lean), math.sin(.35 * lean)
    im = np.repeat(clock((x * c - y * s) * .9, (x * s + y * c) * .9, .62 * (t - 6.0) + .5 * lean + .4 * (1 - f), .5 * (t - 6)) [..., None], 3, 2)
    im = np.clip((im - .1) * 1.25, 0, 1)
    a = paper(curve(take("worry", t), .02, .98))
    im = over(im, warp(a, move(1.10 + .10 * lean, .50 + .06 * lean, .60 + .02 * lean, 0, (.5, .5))))
    r = np.random.default_rng(4)
    for k in range(16):  # that is what time costs
        u = (t - 6.04) * r.uniform(.9, 1.7) + r.uniform(-.25, .1)
        if 0 < u < 1:
            a, d = r.uniform(0, 2 * math.pi), .1 + u * 1.1
            g = warp(item("emerald"), move((2.5 + 6 * u) * N / 1080, .5 + math.cos(a) * d * .7, .45 + math.sin(a) * d * .7, 500 * u * r.choice([-1, 1]), size=(16, 16)), True)
            im = over(im, smeared(g, math.cos(a) * .03, math.sin(a) * .03))
    im = zoomed(im, .5 * (1 - f), turn=8 * (1 - f))
    return zoomed(im, .25 * bell(t, 6.98, 7.12))


def fall(t):
    f = out(t, 7.28, 7.55)
    a = .5 + .05 * math.sin(t)
    x, y = cx * 1.0 + .06, cy * 1.0 - .10
    x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
    d = 1 / (1 + .42 * x - .18 * y)
    x, y = x * d * 1.18, y * d * .92
    slow = .26 * (t - 7.28) + .5 * (1 - f)
    im = clock(x, y, slow, .30 * (t - 7.28), True, 1, 2.0)
    im = im * .94
    far, ang = np.hypot(x, y), np.arctan2(x, -y)
    for turn, long, wide in ((2.2 * t, .86, .022), (.32 * t + 2, .62, .034)):  # its hands
        q = ang - turn
        u, v = far * np.cos(q), far * np.sin(q)
        hand = ((np.abs(v) < wide * (1 - .55 * u / long)) & (u > -.10) & (u < long)) | (np.hypot(u - long * .72, v) < wide * 2.6) & (np.hypot(u - long * .72, v) > wide * 1.5)
        im = np.where(hand, .03, im)
    im = cv2.GaussianBlur(im.astype(np.float32), (0, 0), .7 * N / 1080)
    im = np.repeat(im[..., None], 3, 2)
    men = take("tumble", t).copy()
    men[..., :3] *= .5
    im = over(im, warp(men, move(1.0 + .06 * (t - 7.3), .5, .5, 6 * (t - 7.3))))
    s = 1.12 + .05 * (t - 7.3)
    him = curve(take("fall", t), .02, .98)
    him = warp(him, move(s, .5, .5 + .012 * math.sin(t * 2.2), 0))
    shadow = cv2.GaussianBlur(np.roll(him[..., 3], (int(.03 * N), int(.02 * N)), (0, 1)), (0, 0), .02 * N)
    im = im * (1 - .45 * shadow[..., None])
    im = over(im, paper(him))
    im = dust(im, t, 9, 14, True)
    im = zoomed(im, .7 * (1 - f), turn=16 * (1 - f))
    return im * (1 - ease(t, 9.16, 9.50, 2))


def point(t):
    fade = ease(t, 9.45, 9.85, 1.6)
    z = ease(t, 10.42, 10.74, 2.6)
    big = math.exp(math.log(2.65) * (1 - z)) * (1 - .035 * (t - 9.5))
    # everything stands in the picture as it is at the end; the camera goes away from him
    feet = FEET
    hx, hy = feet[0], feet[1] - .16
    look = np.array([(1 - z) * (.42 - hx) + z * 0, (1 - z) * (.52 - hy)])
    cam = move(big, hx + look[0], hy + look[1], 0, (hx, hy)) if z < 1 else move(big, .5, .5, 0, (.5, .5))
    if 0 < z < 1:
        cam = move(big, .5, .5, 0, (.5, .5)) * z + cam * (1 - z)
    wall = chalk() * np.ones(3, np.float32) * .20 * ease(t, 10.05, 10.5, 1.5)
    wall = warp(wall, move(1.15 + .10 * (big - 1), .5 + .03 * (1 - z), .5))
    im = wall * (.35 + .9 * np.clip(1 - np.hypot(cx - .1, cy + .2), 0, 1))[..., None]
    if t > START["giant"]:
        g = curve(take("giant", t), .02, .80, .95)
        im = over(im, warp(paper(g, .0035, 2), cam @ move(1.2, .5, .5)))
    him = paper(curve(take("point", t), .02, .98))
    him = warp(him, cam @ move(.34, feet[0], feet[1], 0, (.5, FOOT)))
    im = over(im, him)
    im = zoomed(im, .30 * bell(t, 10.42, 10.74))
    im = vignette(dust(im, t, 12, 14), .4)
    return im * fade * (1 - ease(t, 11.78, 11.95, 2))


FEET, FOOT = (.395, .612), .952  # where he stands on the other one's hand; where his feet are in his own picture


def bow(t):
    f = ease(t, 12.93, 13.25, 2.4)
    im = np.zeros((N, N, 3), np.float32)
    s = 1.12 - .16 * f - .02 * (t - 13)
    if f > 0:
        c = collage()
        g = t - 13.0
        for much, slow in ((1.0, 1.0),):
            m = np.float32([[1.02 + .03 * g, 0, -N * (.40 + .12 * g * slow)], [0, 1.02 + .03 * g, -N * (.95 - .42 * f - .16 * g)]])
            im = cv2.warpAffine(c, m, (N, N)) * f * much
        im = smeared(im, 0, .25 * bell(t, 12.93, 13.25))
        im = im * (.55 + .45 * np.clip(FAR * 1.3, 0, 1))[..., None]
    him = curve(take("bow", t), .02, .98)
    him = warp(him, move(s, .5 - .02 * f, .50 + .02 * f, 0))
    im = over(im, paper(him))
    im = dust(im, t, 14, 12)
    return im * out(t, 11.93, 12.02) * (1 - ease(t, 14.12, 14.28, 2))


def frame(im, t):
    """The other one, in gold, on a black wall."""
    f = ease(t, 15.30, 16.9, 1.6)
    s = .62 - .035 * (t - 14.25) * (1 - f) - .345 * f
    x, y = .50 - .22 * f, .46 - .235 * f
    a = curve(take("think", t), .02, .42)
    a = a[..., :3].mean(2, keepdims=True) * np.ones(3, np.float32)
    a = vignette_of(a)
    h, w = a.shape[:2]
    hh = int(s * 1.02 * N)
    ww = int(hh * w / h)
    a = cv2.resize(a, (ww, hh), interpolation=cv2.INTER_AREA)
    e = max(2, int(.0065 * N * (.6 + .4 * (1 - f))))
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
        far = np.maximum(cy - .50, 1e-3)  # below this line there is a floor
        d = .32 / far
        q = (np.floor(cx * d * 2.6 + 40.3) + np.floor(d * 2.6 + (t - 16) * .45 + 9)) % 2
        v = np.where(cy > .50, (.05 + .80 * q) * np.clip((cy - .52) * 2.4, 0, 1), 0)
        im += cv2.GaussianBlur(v.astype(np.float32), (0, 0), 1.0 * N / 1080)[..., None] * floor
    im = frame(im, t) * out(t, 14.25, 14.45)
    if t >= START["reach"]:
        up = out(t, 15.42, 17.0)
        a = curve(take("reach", t), .01, .86, .95)
        a = warp(a, move(.86 + .02 * (t - 16) + .22 * ease(t, 18.16, 18.44), .70 - .02 * up + .06 * (1 - up), .60 + .95 * (1 - up), 0))
        dark = cv2.GaussianBlur(a[..., 3], (0, 0), .03 * N)
        im = im * (1 - .55 * dark[..., None])
        im = over(im, a)
    return zoomed(im, .22 * ease(t, 18.26, 18.46, 2))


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
    return dust(im, t, 21, 16) * (1 - ease(t, 18.90, 19.0, 1.5))


def square(t):
    if t < .05:
        im = np.ones((N, N, 3), np.float32)
    elif t < .13:
        im = bang(study(.3), t, True, 1, (.5, .6), .30)
    elif t < 2.45:
        im = study(t)
    elif t < 3.46:
        im = earth(t)
    elif t < 3.76:
        k = int((t - 3.46) / .05)
        im = bang(hold(3.95), t, k % 6 in (1, 2, 4), 20 + k, (.5, .5), (.30, .30, .55, .35, .50, .40)[min(5, k)])
    elif t < 4.86:
        im = hold(t)
    elif t < 5.08:
        k = int((t - 4.86) / .055)
        im = bang(hold(4.8) if k < 2 else face(5.5), t, k != 2, 30 + k, (.5, .45), (.25, .45, .45, .7)[min(3, k)])
    elif t < 6.07:
        im = face(t)
    elif t < 7.08:
        im = worry(t)
    elif t < 7.28:
        k = int((t - 7.08) / .05)
        im = np.ones((N, N, 3), np.float32) if k == 0 else bang(fall(7.7), t, k % 2 == 0, 40 + k, (.5, .5), (.5, .45, .35, .45)[min(3, k)])
    elif t < 9.48:
        im = fall(t)
    elif t < 11.95:
        im = point(t)
    elif t < 14.26:
        im = bow(t)
    elif t < 18.44:
        im = last(t)
    elif t < 18.56:
        k = int((t - 18.44) / .04)
        im = bang(last(18.42), t, k % 2 == 0, 60 + k, (.5, .5), .4)
    else:
        im = mate(t)
    im = im.astype(np.float32)
    r = np.random.default_rng(int(t * 24))
    grain = cv2.resize(r.normal(size=(N // 2, N // 2)).astype(np.float32), (N, N), interpolation=cv2.INTER_LINEAR)
    im = im + (grain * .022 * np.clip(im.mean(2) * 3, .25, 1))[..., None]
    im = caption(np.ascontiguousarray(im), t)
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
    collage()  # once for all
    chalk()
    with Pool(4) as p:
        for a in p.imap(picture, todo, 4):
            w.stdin.write(a)
    w.stdin.close()
    sys.exit(w.wait())
