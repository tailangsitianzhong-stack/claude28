"""The house: edit2.py <film> <textures> <sounds> <music> <out.mp4> [nth picture] [from second] [to second]

Two takes, both through the eyes of the friend, and hardly anything done to them: only when he turns round and Steve stands there does the music
break loose, and the picture loses its colours. `edit2.py list <film>` tells which sounds are needed.
"""
import os
import subprocess
import sys
import tempfile
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np

import edit as e
from edit import FPS, H, R, W

BEAT, DROP = .302, 4.83  # of the music
DAY, DARK = 5.25, .22  # so long is the day; then it is dark for a moment
TAKES = ("h_sees", "h_robs")
MORE = ["dig/wood3", "random/click", *(f"step/wood{k}" for k in range(1, 7)), *(f"block/dry_grass/wind{k}" for k in range(1, 5)), *(f"block/firefly_bush/firefly_bush{k}" for k in range(1, 12))]


def mark(what):
    return next(int(line.split("\t")[0]) for line in Path(f"{e.FILM}/h_robs/notes.tsv").read_text().splitlines() if line.endswith("\t" + what)) / FPS


def times():
    """When he sees Steve, and the end."""
    night = DAY + DARK
    seen = night + mark("stares") - .38
    return night, seen, seen + 13 * BEAT


def day(a):
    a = np.power(a, .86)
    g = a.mean(-1, keepdims=True)
    return (g + (a - g) * 1.08) * (1 - .12 * e.away())


def night(a, out):
    a = np.power(a, .74 - .14 * out) * np.array([1.10, .98, .88], np.float32)
    g = a.mean(-1, keepdims=True)
    return (g + (a - g) * .92) * (1 - .45 * e.away())


def grim(a):
    a = np.power(a, .60) * 1.08
    g = (a @ np.array([.14, .56, .30], np.float32))[..., None]
    b = g + (a - g) * .28
    b = np.clip((b - .03) * 1.06, 0, None)
    return (b + .42 * b * (1 - b) * (2 * b - .72) * 2) * (1 - .95 * e.away())


def hidden():
    """What tells of a game: hearts, hunger, and the cross; it is black there anyway."""
    m = np.ones((H, W, 1), np.float32)
    m[round(.82 * H):] = 0
    m = cv2.GaussianBlur(m, (0, 0), 40)[..., None]
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    return m * np.clip((np.hypot(x - W / 2, y - H / 2) - 48) / 30, 0, 1)[..., None]


HIDDEN = None


def picture(t):
    global HIDDEN
    at, seen, end = times()
    if t < DAY:
        a = day(e.get("h_sees", int(round(t * FPS)))) * min(1, (DAY - t) / .08)
    elif t < at:
        a = np.zeros((H, W, 3), np.float32)
    elif t < seen:
        a = night(e.get("h_robs", int(round((t - at) * FPS))), np.clip((mark("opens") + .1 - (t - at)) / .4, 0, 1)) * min(1, (t - at) / .12 + .1)
    else:
        if HIDDEN is None:
            HIDDEN = hidden()
        s = t - seen
        a = grim(e.get("h_robs", int(round((t - at) * FPS)))) * HIDDEN
        a = e.move(a, 1.0 + .035 * np.exp(-(s % (2 * BEAT)) * 8), (.5, .31)) + .5 * np.exp(-s * 11)
    a = np.ascontiguousarray(a, np.float32)
    e.sign_on(a)
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


def sounds_of(take):
    return [h for h in e.notes(take)[1] if not any(w in h[1] for w in ("spawner", "minecart", "bubble", "leaves", "ambient"))]


def sound(folder, music, out):
    at, seen, end = times()
    n = round(end * R)
    x = np.zeros((n, 2), np.float32)

    def once(k, when, loud, high=1.0, side=0.0):
        a = e.read(Path(folder) / f"{k.replace('/', '__')}.ogg", 0, high) * loud * np.array([1 - .7 * max(0, side), 1 - .7 * max(0, -side)], np.float32)
        p = round(when * R)
        a = a[:max(0, n - p)].copy()
        f = min(len(a), 600)
        a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[p:p + len(a)] += a

    for take, from_, till in ((TAKES[0], 0, DAY), (TAKES[1], at, seen + 1)):
        for k, name, loud, high, side in sounds_of(take):
            t = from_ + k / FPS
            if t >= till:
                continue
            if "step/" in name:
                once(name, t, loud * 7, high, side * .5)
            elif "equip_diamond" in name:
                once(name, t, 1.7, high)
            elif "equip_generic" in name:  # it falls on his head
                once(name, t, 2.6, .9)
                once("dig/wood3", t, 2.0, .62)
            elif "click" in name:
                once(name, t, min(loud * 1.5, .8), high)
            else:
                once(name, t, loud * 2, high)
    for k in range(4):  # Steve goes to his machine
        once(f"step/wood{k + 1}", 1.68 + .27 * k, .35, 1)
    x[:] = np.tanh(x * 2) * .9
    for k in range(4):  # wind by day, and what chirps by night
        once(f"block/dry_grass/wind{k + 1}", .1 + 1.3 * k, .5, 1, .3 * (-1) ** k)
    for k in range(9):
        if at + .15 + .62 * k < seen - .8:
            once(f"block/firefly_bush/firefly_bush{k + 1}", at + .15 + .62 * k, .5 if k < 5 else .22, 1, .4 * (-1) ** k)
    m = e.read(music)
    from_ = seen - DROP
    p = round(from_ * R)
    m = m[:n - p]
    u = np.arange(len(m)) / R + from_
    m = m * np.interp(u, [from_ + .2, from_ + 1.0, seen - .02, seen, end - .03, end], [0, .5, .7, 1.1, 1.1, 0])[:, None]
    x[p:p + len(m)] += m
    x = np.tanh(x / .92) * .86
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    if sys.argv[1] == "list":
        e.FILM = sys.argv[2]
        print("\n".join(sorted({h[1] for t in TAKES for h in sounds_of(t)} | set(MORE))))
        sys.exit()
    e.FILM, e.TEX, sounds, music, out = sys.argv[1:6]
    end = round(times()[2] * FPS) / FPS
    nth = int(sys.argv[6]) if len(sys.argv) > 6 else 1
    first, till = float(sys.argv[7]) if len(sys.argv) > 7 else 0, float(sys.argv[8]) if len(sys.argv) > 8 else end
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    print("night, seen, end", np.round(times(), 2), flush=True)
    sound(sounds, music, d / "sound.wav")
    with Pool(int(os.environ.get("WORKERS", 4))) as p:
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-ss", str(first), "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "18", "-preset", "medium",
                              "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-shortest", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
        for b in p.imap(picture, [f / FPS for f in range(round(first * FPS), round(till * FPS), nth)], 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
