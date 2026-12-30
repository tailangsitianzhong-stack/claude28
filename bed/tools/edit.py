"""edit.py <takes> <textures> <assets of the game> <out.mp4> [every nth picture] [width] [what is heard while the sky turns]

Puts the sky behind what was filmed, cuts it together and makes the sound. Nothing is written over it but whose it is.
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
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky  # noqa: E402

FPS, MARK = 60, "@Minefoot"
# shot, how long; "white" and "black" are only a colour
CUTS = [("bed", 1.75), ("field", 2.75), ("sky", 3.2), ("grow", 1.85), ("bread", 1.75), ("primes", 3.35), ("eye", 1.6), ("white", .55), ("morning", 2.55), ("again", 1.75), ("black", .22)]
NAMES = [n for n, _ in CUTS]
START = dict(zip(NAMES, np.concatenate([[0], np.cumsum([c for _, c in CUTS])[:-1]])))
END = sum(c for _, c in CUTS)
JOLT = dict(field=.055, sky=.03, grow=.03, bread=.02, primes=.02, eye=.04, again=.05)  # how much the picture is shaken after the cut


def main():
    global TAKES, TEX, ASSETS, W, H
    TAKES, TEX, ASSETS = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
    nth = int(sys.argv[5]) if len(sys.argv) > 5 else 1
    W = int(sys.argv[6]) if len(sys.argv) > 6 else 1080
    H = W * 16 // 9
    cv2.setNumThreads(1)
    import sound
    wav = Path(tempfile.mkdtemp()) / "sound.wav"
    with Pool(4) as p:
        noise = p.apply_async(sound.make, (TAKES, ASSETS, START, END, str(wav), sys.argv[7] if len(sys.argv) > 7 else None))
        silent = wav.with_name("picture.mp4")
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-c:v", "libx264", "-crf", "17", "-preset", "medium", "-pix_fmt", "yuv420p", str(silent)], stdin=subprocess.PIPE)
        for a in p.imap(picture, range(0, round(END * FPS), nth), 4):
            w.stdin.write(a)
        w.stdin.close()
        w.wait()
        noise.get()
    sys.exit(subprocess.call(["ffmpeg", "-y", "-v", "error", "-i", str(silent), "-i", str(wav), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-t", str(END), "-movflags", "+faststart", sys.argv[4]]))


@lru_cache(None)
def pictures(name):
    return sorted(int(f.stem) for f in (TAKES / name).glob("*.json"))


@lru_cache(None)
def mark():
    font = np.array(Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]) > 0
    rows = []
    for c in MARK:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    a = np.concatenate(rows, 1)
    s = max(1, round(W / 1080 * 4))
    return np.repeat(np.repeat(a, s, 0), s, 1).astype(np.float32)


@lru_cache(None)
def dim():
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    r = np.hypot((x / W - .5) * 1.0, (y / H - .5) * 1.0)
    return (1 - .34 * np.clip((r - .30) / .42, 0, 1) ** 2)[..., None]


def film(name, t):
    ks = pictures(name)
    k = min(ks, key=lambda v: abs(v - t * FPS))
    a = cv2.imread(str(TAKES / name / f"{k:04d}.png"), cv2.IMREAD_UNCHANGED)
    j = json.loads((TAKES / name / f"{k:04d}.json").read_text())
    if a.shape[1] != W:
        a = cv2.resize(a, (W, H), interpolation=cv2.INTER_LANCZOS4 if a.shape[1] < W else cv2.INTER_AREA)
    a = a.astype(np.float32)
    k = a[..., 3:] / 255
    im = a[..., 2::-1] * k
    if k.min() < .999:
        im += sky.picture(j, W, H, **j["sky"]) * (1 - k)
    # a little more light in the dark and a little more colour, as one watches it on a telephone
    x = np.clip(im / 255, 0, 1)
    x = x ** .90
    x = x + .10 * (x - .5) * (1 - np.abs(2 * x - 1))
    g = x.mean(-1, keepdims=True)
    return np.clip(g + (x - g) * 1.10, 0, 1) * 255


def shaken(im, y, much=1.0, turn=0.0):
    """Moved up or down by so much of its width, and a little larger so that no edge shows."""
    z = 1 + abs(y) * 1.2 + abs(turn) * .03
    m = cv2.getRotationMatrix2D((W / 2, H / 2), turn, z)
    m[1, 2] += y * W
    return cv2.warpAffine(im, m, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT)


def picture(k):
    t = k / FPS + 1e-6
    name = [n for n in NAMES if START[n] <= t][-1]
    s = t - START[name]
    if name == "black":
        im = np.zeros((H, W, 3), np.float32)
    elif name == "white":
        im = np.full((H, W, 3), 255, np.float32)
    else:
        im = film(name, s)
        y = turn = 0.0
        if name in JOLT and s < .32:
            y = JOLT[name] * math.cos(2 * math.pi * 7 * s) * math.exp(-s / .075)
            turn = 14 * JOLT[name] * math.sin(2 * math.pi * 6 * s) * math.exp(-s / .08)
        if name == "bed" and s > .18:  # he falls on it
            y += .018 * math.cos(2 * math.pi * 8 * (s - .18)) * math.exp(-(s - .18) / .07)
        if name == "again" and s > .95:  # he screams
            y += .010 * math.sin(2 * math.pi * 17 * s)
            turn += .7 * math.sin(2 * math.pi * 11 * s + 1)
        if name == "primes" and s > 2.78:
            y += .006 * math.sin(2 * math.pi * 16 * s)
        if abs(y) > 1e-4 or abs(turn) > 1e-3:
            im = shaken(im, y, 1, turn)
        im = im * dim()
        if name == "eye":
            im = im + (255 - im) * min(1, max(0, (s - 1.22) / .34)) ** 2.2
        if name == "morning":  # one opens one's eyes
            im = im + (255 - im) * max(0, 1 - s / .55) ** 1.6
    m = mark()
    h, w = m.shape
    y0, x0 = round(H * .775), (W - w) // 2
    if name not in ("white", "black"):
        d = max(1, round(W / 1080 * 4))
        for dy, c, a in ((d, 0, .30), (0, 255, .46)):
            p = im[y0 + dy:y0 + dy + h, x0 + dy:x0 + dy + w]
            p += (c - p) * (m * a)[..., None]
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


if __name__ == "__main__":
    main()
