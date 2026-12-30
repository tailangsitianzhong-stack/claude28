"""Everything together: edit.py <film pictures> <steve pictures> <textures> <sounds> <out.mp4> [nth picture] [music] [from second of the music]

<sounds>: files of the game, `/` in their names written as `__`. A row goes over the edge every half second, so a track of 120 beats a minute lies on it.
"""
import subprocess
import sys
import tempfile
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

FPS, LONG, R = 60, 15.0, 48000
W, H, MARK = 1080, 1920, "@Minefoot"


def mark(tex):
    font = np.array(Image.open(Path(tex) / "font/ascii.png").convert("RGBA"))[..., 3] > 0
    rows = []
    for c in MARK:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    return np.repeat(np.repeat(np.concatenate(rows, 1), 4, 0), 4, 1).astype(np.float32)


def grade(job):
    path, sign = job
    a = cv2.imread(str(path))
    if a is None:
        raise SystemExit(f"no picture {path}")
    a = cv2.resize(a, (W, H), interpolation=cv2.INTER_LANCZOS4).astype(np.float32) / 255
    a = np.clip(a + .35 * (a - cv2.GaussianBlur(a, (0, 0), 1.4)), 0, 1)
    a = np.power(a, .77)  # lighter in the middle, and then more contrast
    a = a + .30 * a * (1 - a) * (2 * a - 1) * 2
    g = a.mean(-1, keepdims=True)
    a = g + (a - g) * 1.14
    small = cv2.resize(np.clip(a - .72, 0, 1) * 2.2, (W // 4, H // 4), interpolation=cv2.INTER_AREA)
    a = a + .32 * cv2.resize(cv2.GaussianBlur(small, (0, 0), 9), (W, H))  # the telephones glow
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    a *= (1 - .30 * np.clip(np.hypot((x / W - .5) * 1.1, y / H - .5) * 1.55 - .35, 0, 1) ** 1.6)[..., None]
    h, w = sign.shape
    y0, x0 = 1480, (W - w) // 2
    s = a[y0:y0 + h, x0:x0 + w]
    dark = np.zeros((h, w), np.float32)
    dark[3:, 3:] = sign[:-3, :-3]
    s[:] = s * (1 - .35 * dark[..., None])
    s[:] = s * (1 - .42 * sign[..., None]) + .42 * sign[..., None]
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


def read(path, start=0.0):
    a = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-i", str(path), "-f", "f32le", "-ac", "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32).reshape(-1, 2).copy()


def sound(folder, music, start, out):
    n = round(LONG * R)
    t = np.arange(n) / R
    get = lambda k: read(Path(folder) / f"{k.replace('/', '__')}.ogg")
    x = np.zeros((n, 2), np.float32)
    level = lambda *keys: np.interp(t, [k[0] for k in keys], [k[1] for k in keys])[:, None]

    def loop(k, keys):
        a = get(k)
        f = round(.25 * R)  # its end goes over into its beginning
        w = np.linspace(0, 1, f)[:, None]
        a[:f] = a[:f] * np.sqrt(w) + a[-f:] * np.sqrt(1 - w)
        a = a[:-f]
        x[:] += np.resize(a, (n, 2)) * level(*keys)

    def once(k, at, loud):
        a = get(k)
        b = round(at * R)
        a = a[max(0, -b):]
        b = max(0, b)
        a = a[:n - b]
        x[b:b + len(a)] += a * loud
    loop("minecart/inside", ((0, .26), (1.5, .26), (4, .12), (6, .10), (8, .10), (8.4, .20), (9.5, .27), (12.9, .27), (13.3, .06), (14, 0), (14.6, 0), (15, .24)))
    loop("item/elytra/elytra_loop", ((0, 0), (2, .25), (3.2, 1.0), (5, .85), (8.0, .6), (8.4, .10), (10, .25), (12.9, .35), (13.4, 1.6), (14.3, 1.9), (14.85, .8), (15, 0)))
    for k in range(0, 7):  # the hands
        at, loud = .5 * k, (.5, 1.2, .9, .6, .42, .28, .16)[k]
        once("tile/piston/out", at - .06, .85 * loud)
        once("random/pop", at + .01, .30 * loud)
    for k in range(10, 27):  # over the edge
        at = .5 * k
        near = .55 if at < 8 else .10 if at < 10 else .30 + .10 * (at - 10)
        once(f"item/armor/equip_generic{(1, 2, 5)[k % 3]}", at + .02, 1.5 * near)
    once("random/click", 8.62, .75)
    once("random/pop", 8.70, .45)
    once("entity/wind_charge/wind_burst2", 13.02, .22)
    once("item/armor/equip_generic2", 13.68, .9)
    x = np.tanh(x * 2.3 / .9) * .9  # as loud as a video has to be, without any needle
    if music:
        m = read(music, start)[:n]
        x[:len(m)] = x[:len(m)] * .45 + m * .8
    x *= .92 / max(.92, float(np.abs(x).max()))
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    film, steve, tex, sounds, out = sys.argv[1:6]
    nth = int(sys.argv[6]) if len(sys.argv) > 6 else 1
    music, start = (sys.argv[7], float(sys.argv[8]) if len(sys.argv) > 8 else 0) if len(sys.argv) > 7 else (None, 0)
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    sound(sounds, music, start, d / "sound.wav")
    sign = mark(tex)
    jobs = [(Path(film if f < 480 else steve) / f"{f:04d}.png", sign) for f in range(0, round(LONG * FPS), nth)]
    w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                          "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(grade, jobs, 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
