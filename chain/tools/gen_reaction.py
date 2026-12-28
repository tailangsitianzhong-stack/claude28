#!/usr/bin/env python3
"""Cuts the skeleton out of the clip that is played when somebody is hit, and writes it for the mod.

    python3 -I chain/tools/gen_reaction.py CLIP.mov

Three sheets of 8 x 8 pictures (640 x 360 each, 25 a second): bone as it is, black for wither skeletons, and black with three heads for
the Wither; and the clip's sound in three pitches. It all goes to chain/clip, which is not in the repository; the mod also works without it.
"""
import math, os, subprocess, sys, tempfile
import numpy as np
from multiprocessing import Pool
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'clip', 'assets', 'arrowchain')
W, H, N = 640, 360, 63
GROUND = np.array([11.0, 0.0, 11.0])
# the middle of the head in each picture, in halves of a pixel, and how far it leans to the left, in degrees
HEAD = [(187,41),(188,41),(194,41),(198,45),(203,47),(210,49),(214,46),(219,47),(225,47),(231,47),(237,48),(249,48),(258,48),(266,50),(273,50),(274,50),
        (275,48),(272,47),(270,48),(270,48),(267,46),(267,45),(274,48),(281,48),(280,48),(284,49),(287,50),(288,50),(288,50),(287,50),(283,47),(275,45),
        (266,42),(262,41),(251,41),(244,41),(238,41),(229,41),(229,41),(223,37),(215,36),(203,32),(185,30),(162,27),(163,27),(150,28),(138,31),(108,42),
        (101,42),(101,43),(98,45),(94,46),(92,46),(94,45),(97,41),(100,41),(102,39),(108,37),(114,35),(121,33),(132,33),(144,32),(156,31)]
LEANS = [0]*13 + [-12]*18 + [-8] + [0]*13 + [8, 14, 27, 28, 28, 28, 28, 28, 27, 25, 24, 22, 20, 16, 12, 8, 4, 0]
# where the sword is in front of the head: the picture to take it from
CLEAN = {6: 5, 7: 5, 8: 5, 9: 11, 10: 11, 21: 20, 22: 24, 23: 24, 34: 33}


def cut(path):
    c = np.asarray(Image.open(path).convert('RGB')).astype(float)
    r, g = c[..., 0], c[..., 1]
    # the ground has no green at all; red only counts where it is well above the ground's
    a = np.clip(np.maximum(g - 3, (r - 19) * 0.9) / 16, 0, 1)
    a = a * a * (3 - 2 * a)
    o = np.clip((c - (1 - a[..., None]) * GROUND) / np.maximum(a[..., None], 0.06), 0, 255)
    # small holes are the depth of its mouth and eyes, not the ground
    empty = Image.fromarray(((a < 0.6) * 255).astype('uint8'))
    seen = np.asarray(empty).copy()
    for y, x in zip(*np.nonzero(seen)):
        if seen[y, x] != 255:
            continue
        todo, hole = [(y, x)], []
        seen[y, x] = 1
        while todo:
            p, q = todo.pop()
            hole.append((p, q))
            for s, t in ((p + 1, q), (p - 1, q), (p, q + 1), (p, q - 1)):
                if 0 <= s < H and 0 <= t < W and seen[s, t] == 255:
                    seen[s, t] = 1
                    todo.append((s, t))
        if len(hole) < 170 and all(0 < p < H - 1 and 0 < q < W - 1 for p, q in hole):
            for p, q in hole:
                o[p, q] = c[p, q] * 0.7
                a[p, q] = 1
    return Image.fromarray(np.dstack([o, a * 255]).round().astype('uint8'), 'RGBA')


def head(pictures, i):
    """The head alone, upright, 96 x 136 with its middle in the middle."""
    i = CLEAN.get(i + 1, i + 1) - 1
    x, y = HEAD[i]
    big = Image.new('RGBA', (W + 400, H + 400))
    big.paste(pictures[i], (200, 200))
    cx, cy = 200 + 2 * x, 200 + 2 * y
    upright = big.crop((cx - 120, cy - 120, cx + 120, cy + 120)).rotate(-LEANS[i], Image.BICUBIC)
    upright = upright.crop((120 - 48, 120 - 68, 120 + 48, 120 + 68))
    mask = Image.new('L', upright.size)
    ImageDraw.Draw(mask).rounded_rectangle((8, 8, 88, 122), 30, fill=255)
    mask = np.asarray(mask.filter(ImageFilter.GaussianBlur(1.5))) / 255.0
    a = np.asarray(upright).copy()
    a[..., 3] = (a[..., 3] * mask).astype('uint8')
    return Image.fromarray(a, 'RGBA')


def put(onto, what, x, y):
    layer = Image.new('RGBA', onto.size)
    layer.paste(what, (round(x - what.width / 2), round(y - what.height / 2)))
    return Image.alpha_composite(onto, layer)


def three(pictures, i):
    """With a head more on each side, on necks of their own, behind it."""
    lean = LEANS[i] * 0.6
    cx, cy = 2 * HEAD[i][0], 2 * HEAD[i][1]
    back = Image.new('RGBA', (W + 200, H))
    for side in (-1, 1):
        j = min(N - 1, max(0, i + side * 2))  # not quite together
        turn = math.radians(-lean)
        dx, dy = side * 80, 30
        x, y = cx + dx * math.cos(turn) - dy * math.sin(turn), cy + dx * math.sin(turn) + dy * math.cos(turn)
        root = (cx + 0.35 * LEANS[i] + side * 8, cy + 92)
        draw = ImageDraw.Draw(back)
        up = (x - root[0], y + 30 - root[1])
        far = math.hypot(*up)
        for k in range(60):  # its neck, of short bones
            t = k / 59
            px, py = root[0] + up[0] * t, root[1] + up[1] * t + 7 * math.sin(math.pi * t)
            wide = 7.5 + 2.0 * abs(math.cos(math.pi * far * t / 13))
            for much, shade in ((1.0, 48), (0.45, 96)):
                draw.ellipse((px - wide * much, py - wide * much, px + wide * much, py + wide * much), fill=(shade, shade - 5, shade - 7, 255))
        h = head(pictures, j).rotate(lean - side * 13, Image.BICUBIC, expand=True)
        back = put(back, h.resize((round(h.width * 0.9), round(h.height * 0.9)), Image.LANCZOS), x, y)
    front = Image.new('RGBA', back.size)
    front.paste(pictures[i], (0, 0))
    a = np.asarray(front).copy()
    a[..., 3] = (a[..., 3] * np.clip((W - np.arange(W + 200)) / 24, 0, 1)).astype('uint8') if i < 40 else a[..., 3]
    both = Image.alpha_composite(back, Image.fromarray(a, 'RGBA'))
    shift = max(0, cx + 80 + 46 - W)
    return both.crop((shift, 0, shift + W, H))


def black(picture):
    a = np.asarray(picture).astype(float)
    light = (a[..., :3] @ [0.35, 0.45, 0.2]) / 255
    light = 9 + 118 * light ** 1.35
    # a faint edge, or it could not be told from a dark place
    alpha = a[..., 3]
    inner = np.asarray(Image.fromarray(alpha.astype('uint8')).filter(ImageFilter.GaussianBlur(2.2))).astype(float)
    light += np.clip(1 - inner / 255, 0, 1) * 70 * (alpha / 255)
    return Image.fromarray(np.dstack([light * 0.97, light * 0.97, light * 1.06, alpha]).clip(0, 255).astype('uint8'), 'RGBA')


def sheet(name, pictures):
    s = Image.new('RGBA', (W * 8, H * 8))
    for i, p in enumerate(pictures):
        s.paste(p, (i % 8 * W, i // 8 * H))
    path = os.path.join(OUT, 'textures', 'reaction', name + '.png')
    s.save(path, compress_level=6)
    with open(path + '.mcmeta', 'w') as f:
        f.write('{"texture": {"blur": true, "clamp": true}}\n')


def _three(i):
    return black(three(PICTURES, i))


if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'reaction'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'sounds', 'reaction'), exist_ok=True)
    clip = os.path.abspath(sys.argv[1])
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(['ffmpeg', '-v', 'error', '-i', clip, '-frames:v', str(N), tmp + '/%03d.png'], check=True)
        with Pool(4) as pool:
            PICTURES = pool.map(cut, [f'{tmp}/{i + 1:03}.png' for i in range(N)])
    with Pool(4) as pool:  # after the pictures are there, so that each has them
        dark, heads = pool.map(black, PICTURES), pool.map(_three, range(N))
    sheet('skeleton', PICTURES)
    sheet('wither_skeleton', dark)
    sheet('wither', heads)
    for name, pitch in (('skeleton', 1.0), ('wither_skeleton', 0.8), ('wither', 0.6)):
        tune = f'aresample=44100,asetrate={round(44100 * pitch)},aresample=44100,atempo={1 / pitch:.4f},alimiter=limit=0.8:level=0'
        if name == 'wither':
            tune = f'asplit=3[a][b][c];[b]adelay=45:all=1,asetrate=43000,aresample=44100[d];[c]adelay=80:all=1,volume=.7[e];[a][d][e]amix=3:normalize=0,{tune}'
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', clip, '-vn', '-filter_complex', '[0:a]' + tune, '-ac', '2', '-c:a', 'libvorbis', '-q:a', '5',
                        os.path.join(OUT, 'sounds', 'reaction', name + '.ogg')], check=True)
