#!/usr/bin/env python3
"""Draws the logo of Delvers' Realm: letters of stone with blue crystal light running through them, over the dungeon key.

usage: gen_logo.py <folder>
Writes logo.png (nothing behind it), logo_dark.png (on the dark of a cave) and icon.png.
Everything is drawn in big pixels first; only the glow is soft.
"""
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H, SCALE = 426, 240, 5
INK = (11, 12, 20)
STONE = [(52, 57, 74), (74, 80, 99), (98, 105, 125), (124, 132, 152), (152, 160, 178), (182, 190, 205), (214, 221, 232), (241, 246, 251)]
IRON = [(22, 25, 40), (36, 41, 62), (54, 61, 87), (77, 87, 118), (106, 119, 153), (144, 160, 193), (190, 205, 230), (228, 239, 252)]
SIDE = [(24, 26, 40), (32, 35, 52), (42, 46, 66)]
CRYSTAL = [(16, 62, 130), (26, 101, 184), (44, 146, 226), (92, 196, 250), (164, 232, 255), (240, 253, 255)]
VEIN = [(52, 156, 240), (236, 253, 255)]

# each letter: how wide it is, its outline and its hole, 100 high
GLYPHS = {
    "D": (80, [(0, 0), (54, 0), (80, 26), (80, 74), (54, 100), (0, 100)], [(28, 25), (43, 25), (52, 35), (52, 65), (43, 75), (28, 75)]),
    "E": (70, [(0, 0), (70, 0), (70, 25), (28, 25), (28, 39), (60, 39), (60, 62), (28, 62), (28, 75), (70, 75), (70, 100), (0, 100)], None),
    "L": (68, [(0, 0), (28, 0), (28, 74), (68, 74), (68, 100), (0, 100)], None),
    "V": (90, [(0, 0), (30, 0), (45, 58), (60, 0), (90, 0), (61, 100), (29, 100)], None),
    "R": (82, [(0, 0), (56, 0), (79, 20), (79, 48), (63, 62), (82, 100), (51, 100), (36, 68), (28, 68), (28, 100), (0, 100)], [(28, 23), (44, 23), (51, 29), (51, 39), (44, 46), (28, 46)]),
    "S": (76, [(20, 0), (74, 0), (74, 24), (30, 24), (27, 28), (27, 35), (31, 38), (56, 38), (76, 56), (76, 82), (56, 100), (0, 100), (0, 76), (45, 76), (49, 72), (49, 66), (45, 62), (20, 62), (0, 44), (0, 18)], None),
    "A": (90, [(29, 0), (61, 0), (90, 100), (60, 100), (55, 81), (35, 81), (30, 100), (0, 100)], [(45, 26), (52, 59), (38, 59)]),
    "M": (104, [(0, 0), (30, 0), (52, 42), (74, 0), (104, 0), (104, 100), (76, 100), (76, 48), (61, 78), (43, 78), (28, 48), (28, 100), (0, 100)], None),
    "'": (26, [(0, 0), (26, 0), (26, 22), (10, 42), (0, 42)], None),
}


def noise(w, h, cell, seed):
    """Smooth random hills between 0 and 1."""
    r = np.random.default_rng(seed)
    grid = Image.fromarray((r.random((h // cell + 2, w // cell + 2)) * 255).astype(np.uint8))
    return np.asarray(grid.resize((w, h), Image.BICUBIC), dtype=np.float32) / 255


def line_width(text, size, gap):
    return sum(GLYPHS[c][0] for c in text) * size / 100 + gap * (len(text) - 1)


def letters(text, size, gap, top, w=W, h=H):
    """One mask for every letter of a line in the middle of the picture."""
    x = (w - line_width(text, size, gap)) / 2
    out = []
    for c in text:
        wide, outline, hole = GLYPHS[c]
        im = Image.new("L", (w, h))
        d = ImageDraw.Draw(im)
        at = lambda pts: [(round(x + px * size / 100), round(top + py * size / 100)) for px, py in pts]
        d.polygon(at(outline), fill=255)
        if hole:
            d.polygon(at(hole), fill=0)
        out.append((x, wide * size / 100, np.asarray(im) > 0))
        x += wide * size / 100 + gap
    return out


def shift(mask, dx, dy):
    out = np.zeros_like(mask)
    h, w = mask.shape
    out[max(0, dy):h + min(0, dy), max(0, dx):w + min(0, dx)] = mask[max(0, -dy):h - max(0, dy), max(0, -dx):w - max(0, dx)]
    return out


def chip(mask, rng, much):
    """Takes small bites out of the edges, as of old stone."""
    mask = mask.copy()
    inside = mask & shift(mask, 1, 0) & shift(mask, -1, 0) & shift(mask, 0, 1) & shift(mask, 0, -1)
    ys, xs = np.where(mask & ~inside)
    for _ in range(much):
        i = rng.randrange(len(ys))
        r = rng.choice((1, 1, 2))
        y, x = ys[i], xs[i]
        yy, xx = np.ogrid[:mask.shape[0], :mask.shape[1]]
        mask[(abs(yy - y) + abs(xx - x)) < r + 0.5] = False
    return mask


def depth(mask, most):
    """How far each pixel is from the edge, up to {@code most}."""
    out = np.zeros(mask.shape, dtype=int)
    m = mask
    for _ in range(most):
        out += m
        m = m & shift(m, 1, 0) & shift(m, -1, 0) & shift(m, 0, 1) & shift(m, 0, -1)
    return out


def stone(canvas, mask, top, size, seed, deep):
    """The face of the letters, the light on their edges and their thickness below."""
    h, w = mask.shape
    body = mask.copy()
    for i in range(1, deep + 1):
        body |= shift(mask, 0, i)
    outline = body.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1), (2, 0), (-2, 0), (0, 2), (0, -2)):
        outline |= shift(body, dx, dy)
    canvas[outline] = (*INK, 255)
    n = noise(w, h, 5, seed + 1)
    yy = np.arange(h)[:, None].repeat(w, 1)
    side = body & ~mask
    for y, x in zip(*np.where(side)):
        # the lowest row catches a little of the light below, and joints run down the side
        k = 0 if (x * 7 + y // 4 * 3) % 11 == 0 else 1 if n[y, x] < 0.6 else 2
        canvas[y, x, :3] = SIDE[k]
    d = depth(mask, 4)
    up = mask & ~shift(mask, 0, 1)
    left = mask & ~shift(mask, 1, 0)
    down = mask & ~shift(mask, 0, -1)
    right = mask & ~shift(mask, -1, 0)
    rough = noise(w, h, 7, seed + 2) * 0.6 + noise(w, h, 3, seed + 3) * 0.4
    v = 5.1 - 2.5 * (yy - top) / size + (rough - 0.5) * 3.4
    # blocks of stone: joints between them, each a little lighter or darker than the next
    block_h = max(9, size // 5)
    row = (yy - top) // block_h
    xx = np.arange(w)[None, :].repeat(h, 0)
    col = (xx + (row % 2) * 8) // 17
    tone = np.random.default_rng(seed).random((64, 64))
    v += (tone[row % 64, col % 64] - 0.5) * 1.3
    joint = (((yy - top) % block_h == 0) | ((xx + (row % 2) * 8) % 17 == 0)) & (d >= 3)
    v[joint] -= 1.5
    # the second pixel from the edge carries the bevel
    second = d == 2
    v[second & (shift(up, 0, 1) | shift(left, 1, 0))] += 0.9
    v[second & (shift(down, 0, -1) | shift(right, -1, 0))] -= 1.0
    level = np.clip(np.round(v), 1, 6).astype(int)
    level[right] = np.minimum(level[right], 1)
    level[down] = np.minimum(level[down], 1)
    level[left] = np.maximum(level[left], 6)
    level[up] = 7
    pal = np.array(STONE, dtype=np.uint8)
    canvas[mask, :3] = pal[level[mask]]
    canvas[mask, 3] = 255


def crack(veins, mask, start, angle, length, rng, strength=2, fork=0.07):
    """Light in a crack: a jagged way through one letter, with branches."""
    x, y = start
    order = 0
    turn = 0
    while length > 0:
        xi, yi = round(x), round(y)
        if not (0 <= xi < W and 0 <= yi < H) or not mask[yi, xi]:
            break
        veins[yi, xi] = max(veins[yi, xi], strength)
        if turn <= 0:
            bend = rng.uniform(-0.95, 0.95)
            turn = rng.randint(3, 6)
        if rng.random() < fork and strength > 1:
            crack(veins, mask, (x, y), angle + rng.choice((-1, 1)) * rng.uniform(0.7, 1.2), length * 0.24, rng, 1, 0)
        x += math.cos(angle + bend)
        y += math.sin(angle + bend)
        turn -= 1
        length -= 1
        order += 1


def shard(canvas, lit, x, y, angle, length, width, hue=CRYSTAL):
    """One crystal growing from (x, y): a six-sided pillar with a point. Angle 0 is up, right is positive."""
    ux, uy = math.sin(angle), -math.cos(angle)
    px, py = -uy, ux
    neck = length * 0.68
    p = lambda along, across: (x + ux * along + px * across, y + uy * along + py * across)
    half = width / 2
    a, b, c, e = -half, -half * 0.25, half * 0.45, half
    im = Image.new("L", (canvas.shape[1], canvas.shape[0]))
    d = ImageDraw.Draw(im)
    tip = p(length, half * 0.05)
    # faces from the light to the shade, then those of the point
    for k, pts in enumerate((
            [p(-2, a), p(neck * 0.92, a), p(neck, b), p(-2, b)],
            [p(-2, b), p(neck, b), p(neck * 0.97, c), p(-2, c)],
            [p(-2, c), p(neck * 0.97, c), p(neck * 0.86, e), p(-2, e)],
            [p(neck * 0.92, a), tip, p(neck, b)],
            [p(neck, b), tip, p(neck * 0.97, c)],
            [p(neck * 0.97, c), tip, p(neck * 0.86, e)])):
        d.polygon([(round(q[0]), round(q[1])) for q in pts], fill=k + 1)
    faces = np.asarray(im)
    mask = faces > 0
    if not mask.any():
        return
    edge = mask.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= shift(mask, dx, dy)
    canvas[edge & ~mask] = (*INK, 255)
    tones = [0, 4, 3, 1, 5, 4, 2]
    if math.sin(angle) < -0.5:
        tones = [0, 4, 3, 1, 5, 5, 3]
    pal = np.array([hue[t] for t in tones], dtype=np.uint8)
    canvas[mask, :3] = pal[faces[mask]]
    canvas[mask, 3] = 255
    # the foot is darker, and one line of light runs along the front edge
    yy, xx = np.mgrid[:canvas.shape[0], :canvas.shape[1]]
    along = (xx - x) * ux + (yy - y) * uy
    foot = mask & (along < length * 0.16)
    canvas[foot, :3] = (canvas[foot, :3] * 0.62).astype(np.uint8)
    for i in range(int(neck * 0.25), int(neck * 0.85)):
        q = p(i, b)
        xi, yi = round(q[0]), round(q[1])
        if 0 <= yi < mask.shape[0] and 0 <= xi < mask.shape[1] and mask[yi, xi]:
            canvas[yi, xi, :3] = hue[5]
    lit[mask] = np.maximum(lit[mask], 0.62)


def cluster(canvas, lit, x, y, shards, hue=CRYSTAL, floor=None):
    """Crystals from one root, the first at the back."""
    under, dark = canvas.copy(), lit.copy()
    for dx, angle, length, width in shards:
        shard(canvas, lit, x + dx, y, math.radians(angle), length, width, hue)
    if floor is not None:
        canvas[floor:], lit[floor:] = under[floor:], dark[floor:]


def key(canvas, lit, cx, top, bottom, size=1.0, claw=1.0):
    """The dungeon key, point down: a head of crystal in a claw of stone, a shaft and its teeth."""
    s = lambda v: v * size
    im = Image.new("L", (canvas.shape[1], canvas.shape[0]))
    d = ImageDraw.Draw(im)
    head = top + s(48)
    box = lambda x0, y0, x1, y1, k: d.rectangle([round(cx + s(x0)), round(y0), round(cx + s(x1)) - 1, round(y1) - 1], fill=k)
    # shaft: three faces
    box(-6, head, -2, bottom, 3)
    box(-2, head, 3, bottom, 2)
    box(3, head, 6, bottom, 1)
    d.polygon([(round(cx + s(-6)), round(bottom)), (round(cx + s(5)), round(bottom)), (round(cx), round(bottom + s(6)))], fill=2)
    # collars
    for y, r in ((head + s(4), 10), (head + s(13), 8)):
        box(-r, y, -r + 4, y + s(5), 3)
        box(-r + 4, y, r - 4, y + s(5), 2)
        box(r - 4, y, r, y + s(5), 1)
    # teeth to the right, stepped as those of the item
    for y, r, drop in ((bottom - s(28), 19, 5), (bottom - s(12), 26, 5)):
        box(6, y, r, y + s(7), 2)
        box(r - 6, y + s(2), r, y + s(7 + drop), 2)
        box(6, y, r, y + s(2), 3)
        box(r - 2, y + s(2), r, y + s(7 + drop), 1)
    # the claw that holds the head
    for side in (-1, 1):
        pts = [(4, 2), (15, -9), (21, -25), (17, -36), (14, -24), (8, -11), (0, -4)]
        d.polygon([(round(cx + side * s(px)), round(head + s(4) + s(py) * claw)) for px, py in pts], fill=3 if side < 0 else 2)
    part = np.asarray(im)
    mask = part > 0
    edge = mask.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
        edge |= shift(mask, dx, dy)
    canvas[edge] = (*INK, 255)
    n = noise(canvas.shape[1], canvas.shape[0], 3, 77)
    level = np.choose(part, [0, 1, 3, 5]) + np.where(n > 0.66, 1, 0) - np.where(n < 0.3, 1, 0)
    top_edge = mask & ~shift(mask, 0, 1)
    level[top_edge] += 1
    pal = np.array(IRON, dtype=np.uint8)
    canvas[mask, :3] = pal[np.clip(level[mask], 0, 7)]
    # the head: a cut jewel, longer above than below
    jewel = Image.new("L", im.size)
    d = ImageDraw.Draw(jewel)
    q = lambda px, py: (round(cx + s(px)), round(top + s(py)))
    faces = [
        ([q(0, 0), q(-13, 18), q(-5, 21)], 5), ([q(0, 0), q(-5, 21), q(6, 21)], 4), ([q(0, 0), q(6, 21), q(13, 18)], 2),
        ([q(-13, 18), q(-13, 30), q(-5, 33), q(-5, 21)], 4), ([q(-5, 21), q(-5, 33), q(6, 33), q(6, 21)], 3), ([q(6, 21), q(6, 33), q(13, 30), q(13, 18)], 1),
        ([q(-13, 30), q(0, 47), q(-5, 33)], 3), ([q(-5, 33), q(0, 47), q(6, 33)], 2), ([q(6, 33), q(0, 47), q(13, 30)], 0)]
    for pts, k in faces:
        d.polygon(pts, fill=k + 1)
    face = np.asarray(jewel)
    m = face > 0
    edge = m.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= shift(m, dx, dy)
    canvas[edge & ~m] = (*INK, 255)
    canvas[m, :3] = np.array(CRYSTAL, dtype=np.uint8)[face[m] - 1]
    canvas[m, 3] = 255
    d = ImageDraw.Draw(jewel)
    glint = Image.new("L", im.size)
    g = ImageDraw.Draw(glint)
    g.line([q(-5, 20), q(-5, 32)], fill=255)
    g.line([q(-1, 5), q(-5, 20)], fill=255)
    g.line([q(-12, 18), q(-5, 21)], fill=255)
    canvas[(np.asarray(glint) > 0) & m, :3] = CRYSTAL[5]
    lit[m] = np.maximum(lit[m], 1.0)


def finish(canvas, lit, veins, scale, back=None, glow=1.0):
    """Big pixels, with the soft light of the crystals and cracks around them."""
    h, w = lit.shape
    canvas = canvas.copy()
    for k in (1, 2):
        canvas[veins == k, :3] = VEIN[k - 1]
    big = Image.fromarray(canvas).resize((w * scale, h * scale), Image.NEAREST)
    light = np.maximum(lit * 0.55, np.where(veins == 2, 1.0, np.where(veins == 1, 0.55, 0))) * glow
    li = Image.fromarray((np.clip(light, 0, 1) * 255).astype(np.uint8)).resize(big.size, Image.NEAREST)
    near = np.asarray(li.filter(ImageFilter.GaussianBlur(scale * 1.6)), dtype=np.float32) / 255
    far = np.asarray(li.filter(ImageFilter.GaussianBlur(scale * 7)), dtype=np.float32) / 255
    a = np.asarray(big, dtype=np.float32) / 255
    soft = np.clip(near * 0.75 + far * 1.15, 0, 1)[..., None]
    colour = np.array([70, 175, 255], dtype=np.float32) / 255
    rgb, alpha = a[..., :3], a[..., 3:]
    if back is not None:
        rgb = rgb * alpha + back * (1 - alpha)
        rgb = 1 - (1 - rgb) * (1 - colour * soft * 0.85)
        return Image.fromarray((np.clip(rgb, 0, 1) * 255).astype(np.uint8))
    # with nothing behind, the light itself becomes a half clear blue
    over = 1 - (1 - rgb) * (1 - colour * soft * 0.85)
    out_a = alpha + (1 - alpha) * soft * 0.8
    out = np.where(alpha > 0, over, colour)
    return Image.fromarray((np.clip(np.concatenate([out, out_a], 2), 0, 1) * 255).astype(np.uint8), "RGBA")


def cave(w, h):
    """The dark behind the logo: rock that is a little lighter in the middle."""
    yy, xx = np.mgrid[:h, :w]
    r = np.hypot((xx - w / 2) / w, (yy - h / 2) / h)
    n = noise(w, h, 24, 5) * 0.5 + noise(w, h, 8, 6) * 0.3 + noise(w, h, 3, 7) * 0.2
    v = np.clip(1 - r * 1.75, 0, 1) * (0.55 + 0.6 * n)
    v = np.floor(v * 9) / 9
    lo, hi = np.array([5, 6, 12]), np.array([32, 43, 74])
    return ((lo + (hi - lo) * v[..., None]) / 255).astype(np.float32)


def rubble(canvas, x, y, wide, rng, back=False):
    """Broken stones round the root of the crystals."""
    stones = sorted(((x + rng.uniform(-wide, wide), rng.choice((3, 4, 6, 7, 8))) for _ in range(int(wide * 0.45))), key=lambda q: q[1])
    for sx, r in reversed(stones):
        im = Image.new("L", (canvas.shape[1], canvas.shape[0]))
        d = ImageDraw.Draw(im)
        h = r * 0.8
        pts = [(sx - r, y), (sx - r * 0.7, y - h), (sx + r * rng.uniform(-0.2, 0.4), y - h * 1.35), (sx + r * 0.85, y - h * 0.6), (sx + r, y)]
        d.polygon([(round(a), round(b)) for a, b in pts], fill=255)
        m = np.asarray(im) > 0
        edge = m.copy()
        for dx, dy in ((1, 0), (-1, 0), (0, -1), (0, 1)):
            edge |= shift(m, dx, dy)
        canvas[edge & ~m] = (*INK, 255)
        tone = rng.choice((2, 3, 3))
        yy, xx = np.mgrid[:m.shape[0], :m.shape[1]]
        level = np.full(m.shape, tone) - (xx > sx + r * 0.25) - (yy > y - h * 0.4)
        level[m & ~shift(m, 0, 1)] = tone + 2
        canvas[m, :3] = np.array(STONE, dtype=np.uint8)[np.clip(level[m], 0, 7)]
        canvas[m, 3] = 255


def draw():
    """The parts of the logo: its pixels, how brightly each shines, and the cracks."""
    rng = random.Random(28)
    canvas = np.zeros((H, W, 4), dtype=np.uint8)
    lit = np.zeros((H, W), dtype=np.float32)
    veins = np.zeros((H, W), dtype=np.uint8)
    mid = W // 2
    key(canvas, lit, mid, 7, H - 12)
    # crystals behind the letters
    cluster(canvas, lit, mid - 141, 88, [(-2, -72, 25, 8), (0, -26, 33, 9), (-2, -49, 41, 12)])
    cluster(canvas, lit, mid + 143, 88, [(2, 72, 25, 8), (3, 27, 31, 9), (2, 48, 40, 12)])
    lines = (("DELVERS'", 46, 4, 58, 7, 100), ("REALM", 64, 5, 120, 9, 200))
    masks = []
    for text, size, gap, top, deep, seed in lines:
        whole = np.zeros((H, W), dtype=bool)
        for i, (x, wide, mask) in enumerate(letters(text, size, gap, top)):
            mask = chip(mask, rng, 7 if text[i] != "'" else 2)
            whole |= mask
            masks.append((text, i, x, wide, top, size, mask))
        stone(canvas, whole, top, size, seed, deep)
        for i in range(-2, deep + 3):
            lit[shift(whole, 0, i)] = 0
    # the light starts at the feet of the letters and climbs
    for text, i, x, wide, top, size, mask in masks:
        if text[i] == "'":
            continue
        feet = [px for px in range(W) if mask[int(top + size - 2), px]]
        roofs = [px for px in range(W) if mask[int(top + 1), px]]
        first = feet[int(len(feet) * rng.uniform(0.15, 0.45))]
        crack(veins, mask, (first, top + size - 2), -math.pi / 2 + rng.uniform(-0.25, 0.25), size * 0.95, rng)
        if rng.random() < 0.8:
            other = roofs[int(len(roofs) * rng.uniform(0.55, 0.85))]
            crack(veins, mask, (other, top + 1), math.pi / 2 + rng.uniform(-0.4, 0.4), size * 0.5, rng)
    # crystals in front, growing from the feet
    ground = 194
    cluster(canvas, lit, mid - 145, ground, [(-8, -54, 27, 9), (13, 36, 23, 8), (6, 8, 36, 11), (-3, -22, 45, 14)], floor=ground)
    rubble(canvas, mid - 144, ground + 2, 24, rng)
    cluster(canvas, lit, mid + 146, ground, [(8, 54, 26, 9), (-13, -32, 22, 8), (-6, -6, 35, 11), (3, 24, 45, 14)], floor=ground)
    rubble(canvas, mid + 145, ground + 2, 24, rng)
    for x, shards in ((mid - 68, [(-4, -30, 13, 5), (3, 18, 17, 7)]), (mid + 72, [(4, 34, 13, 5), (-2, -14, 18, 7)])):
        cluster(canvas, lit, x, ground - 1, shards, floor=ground)
        rubble(canvas, x, ground + 1, 9, rng)
    colours = {tuple(c) for c in STONE}
    veins[lit > 0] = 0
    # what lies in front of the letters hides the cracks and the light as well
    for y, x in zip(*np.where(veins > 0)):
        if tuple(int(v) for v in canvas[y, x, :3]) not in colours or y > ground - 9 and (abs(x - mid) > 118 or abs(abs(x - mid) - 70) < 11):
            veins[y, x] = 0
    return canvas, lit, veins


def icon(side=64):
    """The key before the dark of a cave in a frame of stone, for the list of mods."""
    canvas = np.zeros((side, side, 4), dtype=np.uint8)
    lit = np.zeros((side, side), dtype=np.float32)
    hall = cave(side, side)
    hall = np.clip(hall * 1.5, 0, 1)
    canvas[..., :3] = (hall * 255).astype(np.uint8)
    canvas[..., 3] = 255
    frame = np.ones((side, side), dtype=bool)
    frame[5:side - 5, 5:side - 5] = False
    for y, x in ((5, 5), (5, side - 6), (side - 6, 5), (side - 6, side - 6)):
        frame[y - 1:y + 2, x - 1:x + 2] = True
    inner = shift(frame, 1, 0) | shift(frame, -1, 0) | shift(frame, 0, 1) | shift(frame, 0, -1)
    canvas[inner & ~frame, :3] = INK
    yy, xx = np.mgrid[:side, :side]
    level = 3 + np.round((noise(side, side, 4, 9) - 0.5) * 3).astype(int)
    level -= ((xx % 13 == 0) & ((yy < 5) | (yy >= side - 5))) * 2 + ((yy % 13 == 0) & ((xx < 5) | (xx >= side - 5))) * 2
    level[(yy == 0) | (xx == 0)] = 6
    level[(yy == side - 1) | (xx == side - 1)] = 1
    canvas[frame, :3] = np.array(STONE, dtype=np.uint8)[np.clip(level[frame], 0, 7)]
    key(canvas, lit, side // 2 - 3, 7, side - 10, 0.56, 0.5)
    cluster(canvas, lit, 8, side - 5, [(6, 24, 11, 5), (0, 2, 16, 7)], floor=side - 5)
    cluster(canvas, lit, side - 9, side - 5, [(-5, -24, 9, 5), (0, -4, 14, 7)], floor=side - 5)
    return canvas, lit


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    canvas, lit, veins = draw()
    finish(canvas, lit, veins, SCALE).save(out / "logo.png")
    dark = np.kron(cave(W, H), np.ones((SCALE, SCALE, 1), dtype=np.float32))
    finish(canvas, lit, veins, SCALE, dark).save(out / "logo_dark.png")
    small, shine = icon()
    finish(small, shine, np.zeros(shine.shape, dtype=np.uint8), 4, np.zeros(3, dtype=np.float32), 0.7).save(out / "icon.png")


if __name__ == "__main__":
    main()
