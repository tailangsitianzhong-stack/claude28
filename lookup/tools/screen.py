"""What his telephone shows: screen.py <film pictures> <tail pictures> <folder> [width]

The film goes on, with a heart that turns red; at 13.7 s he pushes it up, and the next one is the beginning of this video.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

FILM, TAIL, OUT = (Path(p) for p in sys.argv[1:4])
FPS, TAP, PUSH = 60, 8.64, 13.68
HEART = ["0110110", "1111111", "1111111", "1111111", "0111110", "0011100", "0001000"]
TALK = ["0111110", "1111111", "1010101", "1111111", "0111110", "0011000", "0010000"]
SEND = ["0001000", "0001100", "1111110", "1111111", "1111110", "0001100", "0001000"]
ease = lambda k: (lambda q: q * q * (3 - 2 * q))(min(1, max(0, k)))


def sign(rows, size, colour, alpha):
    a = np.array([[int(c) for c in r] for r in rows], np.uint8) * 255
    pad = np.pad(a, 1)
    edge = np.max([np.roll(np.roll(pad, y, 0), x, 1) for y in (-1, 0, 1) for x in (-1, 0, 1)], 0)
    im = np.zeros((*pad.shape, 4), np.uint8)
    im[edge > 0] = (18, 20, 26, 150)
    im[pad > 0] = (*colour, 255)
    im = Image.fromarray(im).resize((size, size), Image.NEAREST)
    im.putalpha(im.getchannel("A").point(lambda v: int(v * alpha)))
    return im


def lay(im, what, x, y):
    im.alpha_composite(what, (max(0, round(x - what.width / 2)), max(0, round(y - what.height / 2))))


def dressed(im, t):
    """The three signs at the right, and the large heart when he has touched it."""
    im = im.convert("RGBA")
    w, h = im.size
    much = ease((t - 8.03) / .14) * (1 - ease((t - 14.45) / .3))
    if much <= 0:
        return im.convert("RGB")
    liked = TAP <= t < PUSH + .1
    hop = 1 + .45 * np.exp(-((t - TAP - .07) / .06) ** 2)
    for k, (rows, col) in enumerate(((HEART, (255, 45, 72) if liked else (255, 255, 255)), (TALK, (255, 255, 255)), (SEND, (255, 255, 255)))):
        lay(im, sign(rows, round(w * .125 * (hop if k == 0 else 1)), col, much), w * .885, h * (.47 + .105 * k))
    s = t - TAP
    if 0 <= s < .75:
        big = ease(s / .10) * (1 + .18 * np.exp(-((s - .13) / .05) ** 2)) + .25 * max(0, s - .4)
        lay(im, sign(HEART, max(4, round(w * .50 * big)), (255, 45, 72), 1 - ease((s - .45) / .3)), w * .47, h * (.46 - .10 * max(0, s - .3)))
    bar = im.crop((0, h - round(h * .006), round(w * ((t - 8) / 9 + .45)), h))
    im.paste(Image.blend(bar, Image.new("RGBA", bar.size, (255, 255, 255, 255)), .75 * much), (0, h - round(h * .006)))
    return im.convert("RGB")


OUT.mkdir(parents=True, exist_ok=True)
tail = {int(p.stem): p for p in TAIL.glob("[0-9]*.png")}
early = {int(p.stem[1:]): p for p in FILM.glob('m*.png')}
near = lambda f: tail[min(tail, key=lambda k: (abs(k - f), k))]
for f in range(480, 900):
    t = f / FPS
    k = ease((t - PUSH) / .20)
    if t < PUSH + .2:
        im = Image.open(near(f))
        if im.width != 864:
            im = im.resize((864, 1536), Image.BICUBIC)
        if f <= 480:
            im.save(OUT / f"{f:04d}.png", compress_level=1)
            continue
        im = dressed(im, t)
    if k > 0:
        g = 900 - f
        new = Image.open(early[min(early, key=lambda k: (abs(k - g), k))]).convert("RGB")
        new = dressed(new, t) if t < 14.75 else new
        if k < 1:
            both = Image.new("RGB", im.size)
            up = round(k * im.height)
            both.paste(im, (0, -up))
            both.paste(new, (0, im.height - up))
            new = both
        im = new
    im.save(OUT / f"{f:04d}.png", compress_level=1)
