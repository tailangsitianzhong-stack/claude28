"""The machine: edit2.py <film> <textures> <sounds> <music> <out.mp4> [nth picture] [from second] [to second]

As edit.py, which has the grades and all the moves. First the story as somebody standing by saw it, up to the inventory; then the
music breaks loose, and we see who had thrown the lever. `edit2.py list <film>` tells which sounds are needed.
"""
import os
import subprocess
import sys
import tempfile
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

import edit as e
from edit import FPS, H, R, W

BEAT, DROP = .302, 4.83  # of the music
# take, from which second of it, how long
STORY = [
    ("b_dress", .22, .90),
    ("b_near", 1.12, 1.36),
    ("b_peeps", .45, 1.00),
    ("b_dress", 2.95, 1.65),
    ("b_tries", 1.00, 1.95),
    ("b_blind", 2.95, 2.05),
    ("b_stumbles", .45, 1.75),
    ("b_stuck", .15, 2.15),
]
FROM = np.cumsum([0] + [s[2] for s in STORY])
# take, beats, first picture, pictures of the take per picture of the film, how much nearer at the end, where to
EDIT = [
    ("b_knows", 4, 0, 1.0, .05, (.5, .5)),
    ("b_peeps", 2, 40, .7, .06, (.5, .45)),
    ("b_lever", 4, 22, 1.0, .05, (.4, .4)),
    ("b_tries", 2, 206, .6, .06, (.42, .45)),
    ("b_leaves", 4, 50, 1.0, .05, (.4, .4)),
    ("b_you", 4, 24, 1.0, .05, (.4, .5)),
]
CUTS = np.cumsum([0] + [x[1] for x in EDIT]) * BEAT + FROM[-1]
BLACK, LAST = .12, .90  # then it falls on our own head
END = round((CUTS[-1] + BLACK + LAST) * FPS) / FPS
MORE = ["dig/wood3", "random/click"]


@lru_cache(None)
def pointed():
    """Where the mouse is, for each picture of the inventory."""
    ks, at = [], []
    for line in Path(f"{e.FILM}/b_stuck/notes.tsv").read_text().splitlines():
        k, what, *rest = line.split("\t")
        if what == "mouse":
            ks.append(int(k))
            at.append((float(rest[0]) * W, float(rest[1]) * H))
    return np.array(ks), np.array(at)


def arrow(a, k):
    ks, at = pointed()
    x, y = (np.interp(k, ks, at[:, i]) for i in (0, 1))
    shape = np.array([(0, 0), (0, 16.5), (3.9, 12.9), (6.5, 19), (9.1, 17.9), (6.5, 12), (11.8, 12)]) * 4.2 + (x, y)
    points = np.round(shape * 16).astype(np.int32)
    cv2.fillPoly(a, [points], (.98, .98, .98), cv2.LINE_AA, 4)
    cv2.polylines(a, [points], True, (.03, .03, .03), 5, cv2.LINE_AA, 4)


@lru_cache(None)
def pumpkin():
    return cv2.resize(np.array(Image.open(f"{e.TEX}/misc/pumpkinblur.png").convert("RGBA")).astype(np.float32) / 255, (W, H), interpolation=cv2.INTER_LINEAR)


def bright(a):
    g = np.power(a, .92).mean(-1, keepdims=True)
    a = np.power(a, .92)
    return (g + (a - g) * 1.10) * (1 - .16 * e.away())


def story(t):
    n = min(int(np.searchsorted(FROM, t + 1e-6, "right")) - 1, len(STORY) - 1)
    take, first, _ = STORY[n]
    k = int(round((first + t - FROM[n]) * FPS))
    a = e.get(take, k)
    if take == "b_stuck":
        a = np.ascontiguousarray(a)
        arrow(a, k)
        a = e.move(a, 1.0 + .22 * np.clip((t - FROM[n] - .5) / .9, 0, 1) ** 2, (.36, .31))  # what stands there has to be read
        return a
    a = bright(a)
    left = FROM[-1] - t
    return a * (.4 + .6 * left / .05) if left < .05 else a


def edit(t):
    n = min(int(np.searchsorted(CUTS, t + 1e-6, "right")) - 1, len(EDIT) - 1)
    take, beats, first, pace, nearer, at = EDIT[n]
    s = t - CUTS[n]
    a = e.grim(e.get(take, int(round(first + s * FPS * pace))) * .86)
    hit = np.exp(-s * 11)
    pulse = np.exp(-((s / BEAT) % 2) * BEAT * 9) if beats > 2 and s > BEAT else 0
    a = e.move(a, 1.01 + nearer * s / (beats * BEAT) + .09 * hit + .025 * pulse, at, e.shake(s, 7 * hit))
    a = e.rush(a, .10 * hit, at)
    return a + (.75 if n == 0 else .28) * np.exp(-s * (10 if n == 0 else 16))


def last(s):
    if s < 0:
        return np.zeros((H, W, 3), np.float32)
    a = bright(e.get("b_ours", int(round(s * FPS)) + 2))
    p = e.move(pumpkin(), 1.02 + .16 * np.exp(-s * 13), (.5, .5), e.shake(s, 26 * np.exp(-s * 6)))
    return a * (1 - p[..., 3:]) + p[..., 2::-1] * p[..., 3:]


def picture(t):
    a = story(t) if t < FROM[-1] - 1e-6 else edit(t) if t < CUTS[-1] - 1e-6 else last(t - CUTS[-1] - BLACK)
    a = np.ascontiguousarray(a, np.float32)
    e.sign_on(a)
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


def sounds_of(take):
    return [h for h in e.notes(take)[1] if not any(w in h[1] for w in ("spawner", "minecart", "bubble", "leaves", "ambient"))]


def sound(folder, music, out):
    n = round(END * R)
    x = np.zeros((n, 2), np.float32)

    def once(k, when, loud, high=1.0, side=0.0, until=None):
        a = e.read(Path(folder) / f"{k.replace('/', '__')}.ogg", 0, high) * loud * np.array([1 - .7 * max(0, side), 1 - .7 * max(0, -side)], np.float32)
        p = round(when * R)
        a = a[:(n if until is None else round(until * R)) - p].copy()
        f = min(len(a), 600)
        a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[p:p + len(a)] += a

    for (take, first, long), at in zip(STORY, FROM):
        for k, name, loud, high, side in sounds_of(take):
            s = k / FPS - first
            if not 0 <= s < long:
                continue
            if "step/" in name:
                once(name, at + s, loud * 8, high, side * .6)
            elif "equip_diamond" in name:
                once(name, at + s, 2.6, high)
            elif "equip_generic" in name:  # it falls on his head
                once(name, at + s, 2.6, .9)
                once("dig/wood3", at + s, 2.0, .62)
            elif take == "b_stumbles" or "click" in name or "pop" in name:
                once(name, at + s, loud * 1.6, high)
            else:
                once(name, at + s, loud * 2, high)
    for s, k in ((.05, 3), (.42, 5)):  # somebody is there behind the tree
        once(f"step/grass{k}", FROM[2] + s, 1.6, .9, .5)
    first = STORY[-1][1]
    for line in Path(f"{e.FILM}/b_stuck/notes.tsv").read_text().splitlines():
        if line.endswith("\tclick"):  # and it does not come off
            once("random/click", FROM[-2] + int(line.split("\t")[0]) / FPS - first, .5, 1.5)
    x[:] = np.tanh(x * 2) * .9
    black = CUTS[-1]
    once("random/click", black + BLACK - .03, 1.2)
    once("item/armor/equip_generic5", black + BLACK, 2.6, .9)
    once("dig/wood3", black + BLACK, 2.2, .62)
    m = e.read(music)
    from_ = FROM[-1] - DROP
    p = round(from_ * R)
    m = m[:n - p]
    u = np.arange(len(m)) / R + from_
    m = m * np.interp(u, [from_ + .3, from_ + 1.2, FROM[-1] - .02, FROM[-1], black - .05, black + .02, black + .05], [0, .55, .7, 1.1, 1.1, .3, 0])[:, None]
    x[p:p + len(m)] += m
    x[-500:] *= np.linspace(1, 0, 500)[:, None]
    x = np.tanh(x / .92) * .86
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    if sys.argv[1] == "list":
        e.FILM = sys.argv[2]
        print("\n".join(sorted({h[1] for s in STORY for h in sounds_of(s[0])} | set(MORE) | {"item/armor/equip_generic5", "step/grass3", "step/grass5"})))
        sys.exit()
    e.FILM, e.TEX, sounds, music, out = sys.argv[1:6]
    nth = int(sys.argv[6]) if len(sys.argv) > 6 else 1
    first, till = float(sys.argv[7]) if len(sys.argv) > 7 else 0, float(sys.argv[8]) if len(sys.argv) > 8 else END
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    print("story", np.round(FROM, 2), "cuts", np.round(CUTS, 2), "long", round(END, 2), flush=True)
    sound(sounds, music, d / "sound.wav")
    with Pool(int(os.environ.get("WORKERS", 4))) as p:
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-ss", str(first), "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "18", "-preset", "medium",
                              "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-shortest", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
        for b in p.imap(picture, [f / FPS for f in range(round(first * FPS), round(till * FPS), nth)], 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
