"""weapon_edit.py <takes> <textures> <assets> <music> <boom> <get out> <picture> <out.mp4> [nth picture] [from second] [to second]

"Strongest weapon?": four weapons and a cross for each, the mace nearly, then the chart, and whoever looks at it is dead: <picture> is there for a moment, then it falls.
Every take of Weapon.java is as long as its shot here, with a quarter of a second before and after it. A second film without the music is written beside it (…_nomusic.mp4).
<assets>: the game's own assets (indexes, objects), only read for its sounds.
"""
import json
import math
import subprocess
import sys
import tempfile
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H, R, MARK = 60, 1080, 1920, 48000, "@Minefoot"
B = .29125  # half a beat
DROP, BREAKS = 24 * B, 9.535  # when it breaks loose: in the film, in the track
MORE = 15  # pictures before a shot in its take
GOLD, GREEN, PINK, VIOLET, CYAN, MAGENTA = (255, 196, 84), (96, 255, 96), (255, 120, 176), (178, 96, 255), (40, 205, 235), (226, 84, 255)
# take (skip: half beats of it that are not seen), how many half beats, colour and how much of it, light, where it flies out to; how much light comes from the chart; blows (half beats, how hard)
SHOTS = [
    dict(take="axe", long=4, tint=((255, 176, 110), .22), light=1.25, out=(1, 0), blows=[(2, 1)], cross=3),
    dict(take="sword", long=3, tint=((255, 160, 100), .22), light=1.25, out=(-1, 0), blows=[(1, 1)], cross=2),
    dict(take="spear", long=3, tint=((255, 150, 96), .24), light=1.25, out=(0, 1), blows=[(1, 1.2)], cross=2),
    dict(take="nsword", long=2, tint=((255, 130, 90), .28), light=1.3, out=(0, -1), blows=[(1, 1.3)], cross=1.3),
    dict(take="up", long=2.5, tint=((255, 190, 110), .25), light=1.2, out=(0, 1), blows=[(.4, .8)]),
    dict(take="mace", long=2.5, tint=((255, 196, 100), .30), light=1.25, blows=[], dark=(1.55, 2.45)),
    dict(take="drop", long=9, tint=(GOLD, .10), light=1.1, out=(1, 0), blows=[(7, 1.6)], glow=.55),
    dict(take="golem", long=1, tint=(GOLD, .34), light=1.3, blows=[], glow=.5),
    dict(take="seen", name="seen1", long=1, blows=[]),
    dict(take="golem", name="golem2", skip=.93, long=2, tint=(GOLD, .34), light=1.3, out=(-1, 0), blows=[(0, 1)], glow=.5, tick=.5),
    dict(take="zombie1", long=1, tint=(GREEN, .42), light=1.7, blows=[(0, .4)], glow=.5),
    dict(take="seen", name="seen2", long=1, blows=[]),
    dict(take="zombie2", skip=.35, long=2, tint=(GREEN, .40), light=1.6, out=(1, 0), blows=[(.1, 1)], glow=.55),
    dict(take="creeper1", long=1.5, tint=(PINK, .30), light=1.1, out=(0, -1), blows=[(.5, .5)], glow=.5),
    dict(take="creeper2", long=1.5, tint=(PINK, .22), light=1.05, blows=[(.25, 1)], glow=.6),
    dict(take="seen", name="seen3", long=1, blows=[]),
    dict(take="creeper3", skip=.25, long=2, tint=(PINK, .32), light=1.1, out=(1, 0), blows=[(.1, 1)], glow=.6),
    dict(take="ender1", long=1, tint=(VIOLET, .50), light=1.7, out=(0, 1), blows=[(0, .4)], glow=.65),
    dict(take="ender2", long=2, tint=(VIOLET, .46), light=1.7, blows=[(.42, 1)], glow=.65),
    dict(take="seen", name="seen4", long=1, blows=[]),
    dict(take="ender3", skip=.25, long=2, tint=(VIOLET, .46), light=1.7, blows=[(.1, 1.1)], glow=.7),
    dict(take="warden1", long=2, tint=(CYAN, .55), light=1.9, blows=[], glow=.35, still=1),
    dict(take="warden2", long=2, tint=(CYAN, .55), light=1.9, blows=[], glow=.35, still=1),
    dict(take="seen", name="seen5", long=2, blows=[], still=1),
    dict(take="warden3", long=2, tint=(CYAN, .50), light=1.9, out=(0, 1), blows=[(0, 2)], glow=.9),
    dict(take="dragon1", long=2, tint=(MAGENTA, .40), light=1.6, out=(0, -1), blows=[(0, .6)], glow=.8),
    dict(take="dragon2", long=2, tint=(MAGENTA, .40), light=1.6, blows=[(0, .5)], glow=.8),
    dict(take="seen", name="seen6", long=2, blows=[]),
    dict(take="dragon3", long=4, tint=(MAGENTA, .36), light=1.5, blows=[(0, 1.2), (1, .6), (2, .8), (3, 1)], glow=1.0),
    dict(take="look", long=4.5, tint=(GOLD, .10), light=1.35, blows=[(3, 1)], glow=.4),
    dict(take="dead", long=4, tint=None, light=1.0, blows=[(0, .5)], plain=1),
]
at = 0
for s in SHOTS:
    s["at"] = at * B
    at += s["long"]
END = at * B
NAMED = {s.get("name", s["take"]): s["at"] for s in SHOTS}
OUT, IN, SEEN = .085, .20, 28


def smooth(x):
    x = min(max(x, 0), 1)
    return x * x * (3 - 2 * x)


# ---- signs

@lru_cache(None)
def letters(words, dot):
    font = np.array(Image.open(TEX / "font/ascii.png").convert("RGBA"))[..., 3] > 0
    rows = []
    for c in words:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    a = np.concatenate(rows, 1)[:, :-1]
    return np.repeat(np.repeat(a[a.any(1)], dot, 0), dot, 1).astype(np.float32)


@lru_cache(None)
def question():
    """Colour, and how much covers."""
    big = 2
    m, rim = (Image.new("L", (W * big, H * big)) for _ in range(2))
    for words, size, y in (("STRONGEST", 140, 316), ("WEAPON?", 168, 458)):
        font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Black.otf", size * big)
        for im, wide in ((m, 0), (rim, 14 * big)):
            ImageDraw.Draw(im).text((W * big // 2, y * big), words, 255, font, "mm", stroke_width=wide, stroke_fill=255)
    m, rim = (np.asarray(im.resize((W, H), Image.BOX), np.float32) / 255 for im in (m, rim))
    low = np.zeros_like(rim)
    low[8:] = rim[:-8]
    colour = np.where(np.arange(H)[:, None, None] < 384, np.array((255, 255, 255), np.float32), np.array((255, 210, 40), np.float32))
    return m[..., None] * colour, np.maximum(rim, low)


# strokes from point to point, round at their ends, seen from the middle of the sign
SIGNS = {"cross": ([[(-250, -250), (250, 250)], [(250, -250), (-250, 250)]], 128, (255, 34, 40)),
         "tick": ([[(-270, 20), (-85, 205), (285, -205)]], 122, (44, 226, 84))}


@lru_cache(None)
def sign(which):
    """Smooth: drawn four times too large and made small."""
    ways, thick, colour = SIGNS[which]
    big = 4
    size = 1000

    def strokes(wide):
        m = np.zeros((size * big, size * big), np.uint8)
        for way in ways:
            for p, q in zip(way, way[1:]):
                cv2.line(m, *(tuple(round((v + size / 2) * big) for v in e) for e in (p, q)), 255, round(wide * big), cv2.LINE_AA)
        return cv2.resize(m, (size, size), interpolation=cv2.INTER_AREA).astype(np.float32) / 255

    def lay(m):
        f = np.zeros((H, W), np.float32)
        y, x = (H - size) // 2 + 60, (W - size) // 2
        f[y:y + size, x:x + size] = m
        return f

    m, rim = lay(strokes(thick)), lay(strokes(thick + 34))
    shade = np.clip(1.1 - .3 * (np.arange(H, dtype=np.float32) - H / 2 + 260) / 640, .8, 1.1)[:, None, None]
    c = np.clip(np.array(colour, np.float32) * shade, 0, 255) * m[..., None] + 255 * (1 - m[..., None])
    small = cv2.resize(m, (W // 8, H // 8), interpolation=cv2.INTER_AREA)
    f = cv2.resize(cv2.GaussianBlur(small, (0, 0), 9) + .6 * cv2.GaussianBlur(small, (0, 0), 24), (W, H))
    return c, rim, f, np.array(colour, np.float32)


def stamp(im, which, q):
    """Comes in too large and hits the picture."""
    c, a, f, colour = sign(which)
    z = 1 + .9 * max(0, 1 - q / .07) ** 2 - .05 * math.sin(min(q, .3) * 40) * math.exp(-q / .05)
    m = np.array([[z, 0, W / 2 * (1 - z)], [0, z, (H / 2 + 60) * (1 - z)]], np.float32)
    a = cv2.warpAffine(a, m, (W, H))[..., None] * min(1, q / .035 + .4)
    im = im + f[..., None] * colour * (.85 + .5 * math.exp(-q / .08))
    return im * (1 - a) + cv2.warpAffine(c, m, (W, H)) * a


# ---- the pictures

def matrix(v):
    z, x, y, r = v
    a = math.radians(r)
    c, s = math.cos(a) * z, math.sin(a) * z
    return np.array([[c, -s, W / 2 + x * W - c * W / 2 + s * H / 2], [s, c, H / 2 + y * H - s * W / 2 - c * H / 2]], np.float32)


def warp(a, m):
    big = m[0, 0] ** 2 + m[1, 0] ** 2 > 1.001
    return cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_CUBIC if big else cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)


def blur(draw, s):
    a, b = draw(s, True), draw(s + 1 / FPS, True)
    c = np.array([[0, 0, 1], [W, 0, 1], [0, H, 1], [W, H, 1]], float).T
    far = np.abs((a - b) @ c).max()
    n = 1 if far < 4 else int(min(SEEN, 2 + far / 9))
    return sum(draw(s + (i + .5) / n / FPS, False).astype(np.float32) for i in range(n)) / n


def view(c, s, before):
    left = c["long"] * B - s
    z, x, y, r = 1.0, 0.0, 0.0, 0.0
    if before and before.get("out") and s < IN:
        u = (1 - s / IN) ** 4
        dx, dy = before["out"]
        x, y, r, z = -.40 * dx * u, -.28 * dy * u, 6 * (dx or dy) * u, 1 + .30 * u
    if c.get("out") and left < OUT:
        u = (1 - max(left, -.02) / OUT) ** 2.4
        dx, dy = c["out"]
        x, y, r, z = x + .5 * dx * u, y + .34 * dy * u, r - 6 * (dx or dy) * u, z + .28 * u
    for b, hard in c["blows"]:
        q = s - b * B
        if q >= 0:
            z += .10 * hard * math.exp(-q / .10)
            k = hard * math.exp(-q / .085)
            x += .013 * k * math.sin(2 * math.pi * 11 * q + .4)
            y += .011 * k * math.cos(2 * math.pi * 9 * q)
            r += 1.0 * k * math.sin(2 * math.pi * 7 * q)
    b = (c["at"] + s - DROP) / (2 * B)
    if b >= 0 and not c.get("still") and not c.get("plain"):  # with every kick of the music
        z += .035 * math.exp(-(b % 1) * 2 * B / .09)
    return z, x, y, r


@lru_cache(4)
def frame(take, k):
    k = min(max(k, 0), LAST[take])
    while not (file := TAKES / f"w_{take}" / f"{k:05d}.png").exists():  # a try-out has only every nth
        k -= 1
    a = cv2.imread(str(file))[..., ::-1]
    return a if a.shape[1] == W else cv2.resize(a, (W, H), interpolation=cv2.INTER_CUBIC)


@lru_cache(None)
def corners():
    y, x = np.mgrid[:H, :W].astype(np.float32)
    r = np.hypot((x / W - .5) * 1.7, (y / H - .5) * 1.8)
    return (1 - .5 * np.clip(r - .45, 0, 1) ** 1.5 * 1.8)[..., None].clip(.22, 1)


def grade(a, light, tint, dark=1.0, glow=.36):
    a = np.clip(a / 255, 0, 1)
    a = 1 - (1 - a) ** light if light > 1 else a * light
    a = a + .24 * (a - .5) * (1 - np.abs(2 * a - 1))
    g = a @ np.array([.3, .59, .11], np.float32)
    a = np.clip(g[..., None] + (a - g[..., None]) * 1.18, 0, 1)
    if tint:
        c, much = np.array(tint[0], np.float32) / 255, tint[1]
        t = np.clip(g[..., None] * (.35 + 1.15 * c), 0, 1) ** (1.15 - .25 * c)
        a = a * (1 - much) + t * much
    a = a * (1 - dark + dark * corners())
    q = cv2.resize(a, (W // 6, H // 6), interpolation=cv2.INTER_AREA)
    q = cv2.GaussianBlur(np.clip(q - .55, 0, 1) * 1.4, (0, 0), 9)
    a = 1 - (1 - a) * (1 - glow * cv2.resize(q, (W, H)))
    return np.clip(a, 0, 1) * 255


def split(a, much):
    n = round(much)
    if n:
        a[..., 0], a[..., 2] = np.roll(a[..., 0], n, 1), np.roll(a[..., 2], -n, 1)
    return a


@lru_cache(None)
def where(take):
    all_ = {}
    for line in (TAKES / f"w_{take}" / "where.tsv").read_text().splitlines():
        t, *w = line.split("\t")
        if w:
            p = np.array(w[1:], float).reshape(4, 3)
            all_[round((float(t) + .25) * FPS)] = (w[0], p)
    return all_


def sheet(take, k):
    """Where the chart is, as a small mask, and whether one sees its picture."""
    got = next((w for w in (where(take).get(j) for j in range(min(k, LAST[take]), k - 12, -1)) if w), None)
    if not got or (got[1][:, 2] < .1).any():
        return None
    m = np.zeros((H // 4, W // 4), np.float32)
    p = np.clip(got[1][:, :2] * (W / 4, H / 4), -4000, 4000)
    cv2.fillPoly(m, [np.round(p * 16).astype(np.int32)], 1.0, cv2.LINE_AA, 4)
    return got[0], m, p.mean(0) * 4


def rays(m, middle, long=.6):
    """Light that comes from it in all directions."""
    a, c = m.copy(), (middle[0] / 4, middle[1] / 4)
    z, n = 1 + long / 32, 5
    for _ in range(n):
        a = (a + cv2.warpAffine(a, np.array([[z, 0, c[0] * (1 - z)], [0, z, c[1] * (1 - z)]], np.float32), (W // 4, H // 4), flags=cv2.INTER_LINEAR)) / 2
        z = z * z
    return a


def lines(im, k, much, colour=(255, 255, 255)):
    """Speed lines from the rim."""
    rng = np.random.default_rng(k // 2)
    m = np.zeros((H, W), np.uint8)
    for a in rng.uniform(0, 2 * math.pi, 70):
        far, wide = rng.uniform(.62, .95), rng.uniform(.003, .016)
        d = 1300
        p = [(W / 2 + math.cos(a) * d * far * .62, H / 2 + math.sin(a) * d * far)] + [(W / 2 + math.cos(a + w) * d * 1.4, H / 2 + math.sin(a + w) * d * 1.4) for w in (-wide, wide)]
        cv2.fillPoly(m, [np.round(np.array(p) * 16).astype(np.int32)], 255, cv2.LINE_AA, 4)
    a = (m.astype(np.float32) / 255 * much)[..., None]
    return im * (1 - a) + np.array(colour, np.float32) * a


def red(im, u):
    g = (im @ np.array([.3, .59, .11], np.float32))[..., None] / 255
    r = np.concatenate([255 * g ** .75, 26 * g ** 1.5, 22 * g ** 1.5], -1) * .8
    return im * (1 - u) + r * u


@lru_cache(1)
def face():
    """The picture of whoever has seen the chart; its edges go into the dark."""
    a = cv2.imread(str(SCREAM))[..., ::-1].astype(np.float32)
    h, w = a.shape[:2]
    y, x = np.mgrid[:h, :w].astype(np.float32)
    rim = np.clip(np.minimum(np.minimum(x, w - 1 - x) / (.05 * w), np.minimum(y, h - 1 - y) / (.10 * h)), 0, 1)
    return a * (rim * rim * (3 - 2 * rim))[..., None]


def seen(s, long):
    """It is suddenly there, comes nearer and shakes."""
    a = face()
    h, w = a.shape[:2]
    z = W / w * (1.02 + .35 * math.exp(-s / .035) + .13 * s / long)
    k = 7 + 16 * math.exp(-s / .06)
    x, y = W / 2 + k * math.sin(s * 151), H * .47 + k * math.sin(s * 173 + 1)
    x = cv2.warpAffine(a, np.array([[z, 0, x - z * w / 2], [0, z, y - z * h / 2]], np.float32), (W, H), flags=cv2.INTER_CUBIC)
    return split(x + (255 - x) * .7 * max(0, 1 - s / .05), 14 * math.exp(-s / .06))


def shot(c, s, before, n):
    take = c["take"]
    left = c["long"] * B - s
    k = MORE + round((s + c.get("skip", 0) * B) * FPS)
    if c.get("out") and left < OUT:  # it runs away faster and faster
        k += round(9 * (1 - left / OUT) ** 2)
    if take == "seen":
        return seen(s, c["long"] * B)
    a = frame(take, k)
    v = view(c, s, before)
    if c.get("plain"):
        x = warp(a, matrix(v)).astype(np.float32)
        return split(x, 8 * math.exp(-s / .06))
    hurt = max([hard * math.exp(-(s - b * B) / .06) for b, hard in c["blows"] if s >= b * B - 1e-4] + [0])
    lamp = sheet(take, k) if c.get("glow") else None
    dark = take == "drop" and c["at"] + s < DROP
    if dark:  # only the chart comes up out of the black
        p = (c["at"] + s - NAMED["drop"]) / (DROP - NAMED["drop"])
        y = a.astype(np.float32)
        m = cv2.resize(lamp[1], (W, H))[..., None]
        grass = (y[..., 1] > y[..., 0] + 6) & (y[..., 1] > y[..., 2] + 14) & (np.arange(H)[:, None] > H / 2)  # its lower edge is in the ground
        m = m * (1 - cv2.dilate(cv2.morphologyEx(grass.astype(np.uint8), cv2.MORPH_OPEN, np.ones((9, 9), np.uint8)), np.ones((13, 13), np.uint8))[..., None].astype(np.float32))
        near = cv2.resize(cv2.GaussianBlur(lamp[1], (0, 0), 34), (W, H))[..., None]
        breath = 1 + .12 * math.sin(p * 21)
        y = y * m * (.06 + .39 * p ** 1.7) + y * (1 - m) * near * (.05 + .30 * p) * breath + np.array(GOLD, np.float32) * near * (1 - m) * .16 * (.3 + p) * breath
        y *= min(1, p / .12)
        z = 1 + .05 * p
        y = warp(y, matrix((z, 0, 0, 0)))
        if DROP - c["at"] - s < .10:  # the track holds its breath
            y[:] = 0
        return y
    x = blur(lambda t, only: (lambda m: m if only else warp(a, m))(matrix(view(c, t, before))), s)
    tint = c["tint"]
    x = grade(x, c["light"], tint)
    if lamp:
        side, m, middle = lamp
        mv = matrix(v)
        small = mv.copy()
        small[:, 2] /= 4
        m = cv2.warpAffine(m, small, (W // 4, H // 4))
        middle = mv @ np.array([*middle, 1])
        beat = math.exp(-(((c["at"] + s - DROP) / (2 * B)) % 1) * 2 * B / .12)
        r = cv2.resize(rays(m, middle), (W, H))[..., None]
        halo = cv2.resize(cv2.GaussianBlur(m, (0, 0), 16), (W, H))[..., None]
        on = cv2.resize(m, (W, H))[..., None]
        colour = np.array(tint[0], np.float32) * .5 + 127
        x = x + (255 - x) * np.clip((r * .8 + halo * .55) * (1 - on) * c["glow"] * (.7 + .5 * beat), 0, .85) * colour / 255
        if side == "front":  # its picture stays as clear as it is
            clear = warp(a, mv).astype(np.float32)
            x = x * (1 - on * .8) + np.minimum(clear, 250) * on * .8
    return split(x, 9 * hurt)


def picture(n):
    t = n / FPS + 1e-6
    i = max(j for j, c in enumerate(SHOTS) if c["at"] <= t)
    c, before = SHOTS[i], SHOTS[i - 1] if i else None
    s = t - c["at"]
    im = shot(c, s, before, n)
    name = c.get("name", c["take"])
    if "cross" in c:
        q = s - c["cross"] * B
        if q >= 0:
            im = red(im, min(1, q / .05)) * (.72 + .5 * math.exp(-q / .06))
            im = np.roll(im, (round(15 * math.exp(-q / .07) * math.cos(70 * q)), round(11 * math.exp(-q / .07) * math.sin(90 * q))), (0, 1))
            im = stamp(im, "cross", q)
    if "tick" in c and s >= c["tick"] * B:
        im = stamp(im * .86, "tick", s - c["tick"] * B)
    if t < 12 * B:
        col, a = question()
        z = 1.0 + .06 * sum(math.exp(-(t - x["at"] - x["blows"][0][0] * B) / .08) for x in SHOTS[:4] if t >= x["at"] + x["blows"][0][0] * B)
        z *= 1 + .10 * math.exp(-t / .07)
        m = np.array([[z, 0, W / 2 * (1 - z)], [0, z, 400 * (1 - z)]], np.float32)
        a = cv2.warpAffine(a, m, (W, H))[..., None]
        im = im * (1 - a) + cv2.warpAffine(col, m, (W, H)) * a
    if "dark" in c:  # just before it hits, everything stops and goes out
        d0, d1 = (d * B for d in c["dark"])
        im = im * (1 - smooth((s - d0) / (d1 - d0))) ** 1.5
    q = t - DROP
    if q >= 0:
        if q < 2 * B:
            im = lines(im, n, .85 * (1 - smooth((q - .30) / .28)))
        im = im + (255 - im) * max(0, 1 - q / .30) ** 1.4
    for name_, long in (("zombie2", .13), ("creeper3", .13), ("ender3", .13), ("warden3", .22), ("golem2", .13)):  # whoever dies: a flash in its colour
        c2 = next(x for x in SHOTS if x.get("name", x["take"]) == name_)
        q = t - c2["at"] - c2["blows"][0][0] * B
        if 0 <= q < long * 2:
            colour = np.array(c2["tint"][0], np.float32) * .6 + 102
            im = im + (colour - im).clip(0) * .62 * max(0, 1 - q / long) ** 1.3
    if name in ("zombie1", "creeper1", "ender1", "dragon2") or name == "warden3" and s < 1.2 * B:
        im = lines(im, n, .30 if name != "warden3" else .7, np.array(c["tint"][0], np.float32) * .5 + 127)
    q = t - NAMED["look"]  # the dragon bursts
    if -.42 < q < .5:
        im = im + (255 - im) * (smooth((q + .42) / .40) ** 2 if q < 0 else max(0, 1 - q / .45) ** 1.5)
    if name == "look" and s > 3 * B:
        q = s - 3 * B
        im = red(im, .55 * min(1, q / .04)) + np.array((90, 0, 0), np.float32) * math.exp(-q / .08)
    m = letters(MARK, 4)
    h, w = m.shape
    y0, x0 = round(H * .775), (W - w) // 2
    for d, l, a in ((4, 0, .30), (0, 255, .46)):
        p = im[y0 + d:y0 + d + h, x0 + d:x0 + d + w]
        p += (l - p) * (m * a)[..., None]
    return np.clip(im + .5, 0, 255).astype(np.uint8).tobytes()


# ---- what one hears

def read(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-vn", "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


def game(name):
    index = sorted((ASSETS / "indexes").glob("*.json"))[-1]
    h = json.loads(index.read_text())["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    return read(ASSETS / "objects" / h[:2] / h)


def sound(music, boom, last, wav):
    n = round(END * R)
    x, over = np.zeros((n + R, 2), np.float32), np.zeros((n + R, 2), np.float32)

    def lay(a, when, loud, high=1.0, until=None, into=None):
        """loud: its highest point; when: seconds; high: how much higher and faster."""
        a = a / max(np.abs(a).max(), 1e-6) * loud
        if high != 1:
            p = np.arange(0, len(a) - 1, high)
            a = np.stack([np.interp(p, np.arange(len(a)), a[:, i]) for i in (0, 1)], 1).astype(np.float32)
        if until:
            a = a[:round(until * R)].copy()
            f = min(len(a), 1900)
            a[-f:] *= np.linspace(1, 0, f)[:, None]
        i = round(when * R)
        to = over if into is None else into
        a = a[max(0, -i):]
        i = max(i, 0)
        a = a[:len(to) - i]
        to[i:i + len(a)] += a
    g = lambda take, beats=0: NAMED[take] + beats * B
    thud = read(boom)
    thud = thud[max(0, int(np.nonzero(np.abs(thud).max(1) > .03)[0][0]) - 48):]
    for c in SHOTS[:4]:
        lay(thud, c["at"] + c["cross"] * B, .46, until=(c["long"] - c["cross"]) * B + .55)
    for take, hits in (("axe", ("entity/player/attack/crit1", "mob/irongolem/hit1", "mob/irongolem/damage1")), ("sword", ("entity/player/attack/sweep2", "mob/irongolem/hit2")),
                       ("spear", ("item/spear/hit1", "mob/irongolem/hit3", "mob/irongolem/damage2")), ("nsword", ("entity/player/attack/crit2", "entity/player/attack/sweep5", "mob/irongolem/hit4"))):
        c = next(x for x in SHOTS if x["take"] == take)
        for j, h in enumerate(hits):
            lay(game(h), c["at"] + c["blows"][0][0] * B, .5 - .1 * j)
    lay(game("item/spear/lunge1"), g("spear", .1), .35)
    lay(game("entity/wind_charge/wind_burst1"), g("up", .3), .6)
    lay(game("item/mace/smash_air1"), g("mace", .2), .30, until=.62)
    lay(game("random/explode1"), DROP, .55)
    lay(thud, DROP, .5, until=1.0)
    lay(game("mob/irongolem/death"), g("golem2"), .6)
    lay(game("mob/zombie/say1"), g("zombie1"), .40, 1.1, until=.5)
    lay(game("mob/zombie/death"), g("zombie2", .05), .55, 1.1)
    lay(game("random/fuse"), g("creeper1"), .5, until=1.5 * B + .05)
    lay(game("mob/creeper/death"), g("creeper3", .05), .6)
    lay(game("mob/endermen/scream2"), g("ender2", .35), .5, 1.1, until=.55)
    lay(game("mob/endermen/death"), g("ender3", .05), .6)
    for c in SHOTS:
        if c["take"] == "seen":
            lay(thud, c["at"], .55, until=c["long"] * B + .1)
    for j in range(6):
        lay(game(f"mob/warden/heartbeat_{j % 4 + 1}"), g("warden1", j), .34)
    lay(game("mob/warden/sniff_1"), g("warden1", 1.2), .36, 1.15)
    lay(game("mob/warden/sniff_3"), g("warden2", .4), .36, 1.25, until=1.4 * B)
    lay(thud, g("warden3"), .8)
    lay(game("mob/warden/sonic_boom2"), g("warden3"), .45)
    lay(game("mob/warden/death_1"), g("warden3", .1), .6)
    lay(game("mob/enderdragon/growl2"), g("dragon1"), .55)
    for j in range(4):
        lay(game(f"mob/enderdragon/wings{j + 1}"), g("dragon1", j + .2), .35)
    for j, (b, l) in enumerate(((.2, .3), (1, .35), (1.8, .4), (2.5, .45), (3.1, .5), (3.5, .5))):
        lay(game(f"random/explode{j % 4 + 1}"), g("dragon3", b), l)
    lay(game("mob/enderdragon/end"), g("dragon3"), .55, until=4 * B + .35)
    lay(game("damage/hit2"), g("look", 3), .6)
    lay(thud, g("look", 3), .5, until=.45)
    end = read(last)
    on = np.nonzero(np.abs(end).max(1) > .02)[0]
    end = end[on[0]:on[-1] + 1]
    end = np.tanh(end / np.sqrt((end ** 2).mean()) * .42) * .86
    end[-240:] *= np.linspace(1, 0, 240)[:, None]
    lay(end, min(g("dead", .15), END - len(end) / R - .01), .86)
    if music:
        a = read(music)[round((BREAKS - DROP) * R):][:n + round(4 * B * R)]
        a = np.pad(a, ((0, max(0, n + R - len(a))), (0, 0)))
        cut, fade = round(g("warden1") * R), 480  # behind the warden two beats are left out: it breaks loose again when he dies
        b = np.concatenate([a[round(4 * B * R):], np.zeros((round(4 * B * R), 2), np.float32)])
        m = np.clip((np.arange(len(a)) - cut + fade) / fade, 0, 1)[:, None].astype(np.float32)
        a = (a * (1 - m) + b * m)[:n + R]
        # before the warden there is only a dull rest of it
        f = np.fft.rfftfreq(len(a), 1 / R)
        dull = np.fft.irfft(np.fft.rfft(a, axis=0) * (1 / (1 + (f / 170) ** 4))[:, None], len(a), axis=0).astype(np.float32)
        t = np.arange(len(a)) / R
        k = np.interp(t, [g("warden1") - .02, g("warden1") + .06, g("warden3") - .02, g("warden3")], [0, 1, 1, 0])[:, None].astype(np.float32)
        a = a * (1 - k) + dull * .38 * k
        a *= np.interp(t, [0, .004, g("look", 3) - .02, g("look", 3) + .03], [0, 1, 1, 0])[:, None]
        under = np.abs(over).max(1)  # it makes a little room for what happens
        under = np.maximum.reduceat(under, np.arange(0, len(under), 480))
        e, room = 0, []
        for v in under:
            e = max(v, e * .93)
            room.append(1 - .38 * min(1, e / .6))
        loud = t >= DROP
        a *= np.interp(np.arange(len(a)), np.arange(len(room)) * 480, room)[:, None] * np.where(loud, .74, 1.15)[:, None]
        x += a.astype(np.float32)
    x = (x + over)[:n] * (1.28 if music else 1.15)
    x[-200:] *= np.linspace(1, 0, 200)[:, None]
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "alimiter=limit=.74:attack=2:release=60:level=false:latency=1", "-c:a", "pcm_s24le", str(wav)], input=x.astype(np.float32).tobytes(), check=True)


def main():
    global TAKES, TEX, ASSETS, LAST, SCREAM
    TAKES, TEX, ASSETS, music, boom, last, SCREAM, out = (Path(a) for a in sys.argv[1:9])
    nth = int(sys.argv[9]) if len(sys.argv) > 9 else 1
    t0, t1 = (float(v) for v in sys.argv[10:12]) if len(sys.argv) > 11 else (0, END)
    LAST = {c["take"]: int(sorted((TAKES / f"w_{c['take']}").glob("0*.png"))[-1].stem) for c in SHOTS if (TAKES / f"w_{c['take']}").exists()}
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    sound(music, boom, last, d / "with.wav")
    sound(None, boom, last, d / "without.wav")
    if nth == 0:  # only the sound is new
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(out), "-map", "0:v", "-c", "copy", str(d / "p.mp4")], check=True)
    else:
        with Pool(4) as p:
            w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-c:v", "libx264", "-crf", "17", "-preset", "medium", "-maxrate", "30M", "-bufsize", "60M",
                                  "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-pix_fmt", "yuv420p", str(d / "p.mp4")], stdin=subprocess.PIPE)
            for a in p.imap(picture, range(round(t0 * FPS), int(t1 * FPS), nth), 4):
                w.stdin.write(a)
            w.stdin.close()
            w.wait()
    for wav, file in (("with", out), ("without", out.with_name(out.stem + "_nomusic.mp4"))):
        new = d / f"{wav}.mp4"
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(d / "p.mp4"), "-ss", str(t0), "-t", str(t1 - t0), "-i", str(d / f"{wav}.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart", str(new)], check=True)
        file.write_bytes(new.read_bytes())
    print("%.2f s; it breaks loose at %.3f s" % (END, DROP))


if __name__ == "__main__":
    main()
