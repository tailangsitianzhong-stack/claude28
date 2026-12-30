"""edit.py <takes> <still.png> <the old picture> <music> <textures> <out.mp4> [every nth picture]

The old picture; a flash; the same picture with Steve in it, still; another flash when the music breaks loose, and then one fight after the other.
The words of the old picture stay as long as the picture is still; the fights fill the whole screen.
"""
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

FPS, MARK = 60, "@Minefoot"
W, H, TOP, LEFT = 1080, 1920, 420, 484  # the square in the middle, and where its picture begins
BEAT = 0.60365
FLASH, DROP = 1.8, 8 * BEAT
AGAIN = 32 * BEAT  # in between the track only repeats its beginning, louder
# fight, beats, first picture, how bright, and where in it one comes nearer: (how much, across, down)
CUTS = eval(Path(__file__).with_name("cuts.txt").read_text())
END = DROP + sum(c[1] for c in CUTS) * BEAT


def main():
    global TAKES, STILL, OLD, TEX
    TAKES, STILL, OLD, music, TEX, out = (Path(a) for a in sys.argv[1:7])
    nth = int(sys.argv[7]) if len(sys.argv) > 7 else 1
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    sound(music, d / "sound.wav")
    with Pool(4) as p:
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-c:v", "libx264", "-crf", "16", "-preset", "medium",
                              "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-pix_fmt", "yuv420p", str(d / "p.mp4")], stdin=subprocess.PIPE)
        for a in p.imap(picture, range(0, round(END * FPS), nth), 4):
            w.stdin.write(a)
        w.stdin.close()
        w.wait()
    sys.exit(subprocess.call(["ffmpeg", "-y", "-v", "error", "-i", str(d / "p.mp4"), "-i", str(d / "sound.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-t", f"{END:.4f}", "-movflags", "+faststart", str(out)]))


def sound(music, wav):
    """The track up to the break, and from the break on; joined with a very short fade so that it does not click."""
    r = 48000
    a = np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", str(music), "-f", "f32le", "-ac", "2", "-ar", str(r), "-"], stdout=subprocess.PIPE, check=True).stdout, np.float32).reshape(-1, 2)
    f = round(.006 * r)
    n, m, e = round(DROP * r), round(AGAIN * r), round(END * r)
    one, two = a[:n + f].copy(), a[m:m + e - n].copy()
    k = np.linspace(0, 1, f)[:, None]
    two[:f] = two[:f] * k + one[n:] * (1 - k)
    x = np.concatenate([one[:n], two])
    x[-f:] *= 1 - k
    x *= .78  # the track is so loud that it would be cut off
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(r), "-i", "-", "-c:a", "pcm_s24le", str(wav)], input=x.astype(np.float32).tobytes(), check=True)


@lru_cache(None)
def old():
    a = np.array(Image.open(OLD).convert("RGB"), np.float32)
    a[:, :2], a[-2:] = 253, np.where(np.arange(a.shape[1])[None, :, None] < 190, 253, a[-4:-2])  # a dark line runs along its edge
    a = cv2.resize(a, (W, W), interpolation=cv2.INTER_LANCZOS4)
    b = a + .7 * (a - cv2.GaussianBlur(a, (0, 0), 2.2))
    x = np.clip((cv2.GaussianBlur(a[:, :LEFT - 8], (0, 0), .8).mean(-1, keepdims=True) - 95) / 75, 0, 1)
    b[:, :LEFT - 8] = 253 * x * x * (3 - 2 * x)  # its words, made sharp
    return np.clip(b, 0, 255)


@lru_cache(None)
def still():
    a = Image.open(STILL).convert("RGBA")
    b = Image.new("RGBA", a.size, (255, 255, 255, 255))
    b.alpha_composite(a)
    return np.array(b.convert("RGB").resize((W - LEFT, W), Image.LANCZOS), np.float32)


@lru_cache(None)
def mark():
    font = np.array(Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]) > 0
    rows = []
    for c in MARK:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    a = np.concatenate(rows, 1)
    return np.repeat(np.repeat(a, 4, 0), 4, 1).astype(np.float32)


def film(name, k, light, near, punch, jolt):
    """One picture of a fight, as large as the screen."""
    a = cv2.imread(str(TAKES / name / f"{k:05d}.png"))
    h, w = a.shape[:2]
    z, x, y = near
    z *= punch
    cw, ch = w / z, w / z * H / W
    if ch > h:
        cw, ch = h * W / H / z, h / z
    x0 = min(max(x * w - cw / 2, 0), w - cw)
    y0 = min(max(y * h - ch / 2 + jolt * h, 0), h - ch)
    m = np.array([[W / cw, 0, -x0 * W / cw], [0, H / ch, -y0 * H / ch]], np.float32)
    a = cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)[..., ::-1].astype(np.float32) / 255
    a = 1 - (1 - a) ** light if light > 1 else a * light
    a = a + .12 * (a - .5) * (1 - np.abs(2 * a - 1))
    g = a.mean(-1, keepdims=True)
    return np.clip(g + (a - g) * 1.12, 0, 1) * 255


def picture(k):
    t = k / FPS + 1e-6
    im = np.zeros((H, W, 3), np.float32)
    sq = im[TOP:TOP + W]
    sq[:] = old()
    white = 0.0
    if t >= FLASH:
        sq[:, LEFT - 8:LEFT] = 253
        if t < DROP:
            sq[:, LEFT:] = still()
            white = max(0, 1 - (t - FLASH) / .36) ** 1.5
        else:
            at = DROP
            before = None
            for name, beats, first, light, near in CUTS:
                if t < at + beats * BEAT:
                    break
                at += beats * BEAT
                before = name
            s = t - at
            new = name != before
            punch = 1 + (.09 if new else .05) * math.exp(-s / .09)
            jolt = (.012 if new else .006) * math.cos(2 * math.pi * 7 * s) * math.exp(-s / .08)
            im[:] = film(name, first + round(s * FPS), light, near, punch, jolt)
            if new and before is not None:
                im += (255 - im) * .22 * max(0, 1 - s / .12)
            white = max(max(0, 1 - s / .36) ** 1.5 if before is None else 0, max(0, 1 - (END - t) / .1))
    elif FLASH - t < .05:
        white = 1 - (FLASH - t) / .05
    if t < DROP:
        sq += (255 - sq) * white
    else:
        im += (255 - im) * white
    m = mark()
    h, w = m.shape
    if t < DROP:
        y0, x0 = TOP + W - h - 34, LEFT - 24 - w
        p = im[y0:y0 + h, x0:x0 + w]
        p += (120 - p) * (m * .55)[..., None]
    else:
        y0, x0 = round(H * .775), (W - w) // 2
        for d, c, a in ((4, 0, .30), (0, 255, .46)):
            p = im[y0 + d:y0 + d + h, x0 + d:x0 + d + w]
            p += (c - p) * (m * a)[..., None]
    return np.clip(im + .5, 0, 255).astype(np.uint8).tobytes()


if __name__ == "__main__":
    main()
