"""Everything together: edit.py <film> <textures> <sounds> <music> <out.mp4> [nth picture] [from second] [to second]

<film>: a folder for each take, with its pictures and notes.tsv; <sounds>: files of the game, `/` in their names written as `__`.
`edit.py list <film>` tells which sounds are needed. First the story as the camera saw it; when his eyes have moved the music breaks loose, and everything is seen again.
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

FPS, R = 60, 48000
W, H, MARK = 1080, 1920, "@Minefoot"
BEAT, DROP = .3275, 6.59  # of the music
STORY = 11.55  # so long is the story

# take, beats, first picture, pictures of the take per picture of the film, how much nearer at the end, where to
EDIT = [
    ("eyes", 2, 4, 1.0, .05, (.5, .28)),
    ("sets", 2, 36, 1.0, .05, (.7, .3)),
    ("leaves", 2, 30, 1.0, .06, (.5, .4)),
    ("side", 2, 30, 1.0, .05, (.5, .45)),
    ("low", 2, 30, 1.0, .05, (.4, .4)),
    ("behind", 2, 20, 1.0, .10, (.62, .42)),
    ("walks", 4, 60, 1.0, .06, (.5, .35)),
    ("you", 4, 0, 1.0, .05, (.5, .35)),
]
CUTS = np.cumsum([0] + [e[1] for e in EDIT]) * BEAT + STORY
BLINK, LAST = .17, .55  # seconds of black, and of what stands there afterwards
END = round((CUTS[-1] + BLINK + LAST) * FPS) / FPS
MORE = ["entity/itemframe/rotate_item2", *(f"block/campfire/crackle{k}" for k in range(1, 7)), "mob/creaking/creaking_idle3", "mob/creaking/creaking_attack1", "mob/creaking/creaking_freeze2"]
FILM = TEX = None


def notes(take):
    when, heard, marks = [], [], {}
    for line in Path(f"{FILM}/{take}/notes.tsv").read_text().splitlines():
        k, what, *rest = line.split("\t")
        if what == "picture":
            when.append(float(rest[0]))
        elif what == "sound":
            if int(k) > 0 and float(rest[2]) > .01 and "toast" not in rest[0] and "eyeblossom" not in rest[0]:
                heard.append((int(k), rest[1].removeprefix("minecraft:"), float(rest[2]), float(rest[3]), float(rest[4])))
        elif not rest:
            marks[what] = int(k)
    return np.array(when), heard, marks


@lru_cache(None)
def letters(words, dot):
    """Words in the game's letters, as a mask."""
    font = np.array(Image.open(f"{TEX}/font/ascii.png").convert("RGBA"))[..., 3] > 0
    rows = []
    for c in words:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    return np.repeat(np.repeat(np.concatenate(rows, 1), dot, 0), dot, 1).astype(np.float32)


def sign_on(a):
    sign = letters(MARK, 4)
    h, w = sign.shape
    s = a[1390:1390 + h, (W - w) // 2:(W - w) // 2 + w]
    dark = np.zeros((h, w), np.float32)
    dark[3:, 3:] = sign[:-3, :-3]
    s[:] = s * (1 - .35 * dark[..., None])
    s[:] = s * (1 - .45 * sign[..., None]) + .45 * sign[..., None]


def move(a, scale, at=(.5, .5), off=(0, 0), turn=0.0):
    m = cv2.getRotationMatrix2D((at[0] * W, at[1] * H), turn, scale)
    m[:, 2] += off
    return cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)


def rush(a, strong, at=(.5, .5)):
    """Blurred by running forward."""
    return a if strong < .004 else sum(move(a, 1 + strong * k / 5, at) for k in range(6)) / 6


def shake(t, strong):
    return strong * np.array([np.sin(t * 71) + .6 * np.sin(t * 113 + 1), np.sin(t * 83 + 2) + .6 * np.sin(t * 127 + 4)]) * .6


@lru_cache(None)
def away():
    """How far from the middle."""
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    return np.clip(np.hypot((x / W - .5) * 1.15, (y / H - .42) * 1.15) - .22, 0, 1)[..., None]


def get(take, k):
    names = sorted(p.name for p in Path(f"{FILM}/{take}").glob("*.png")) if (take not in COUNT) else None
    if names:
        COUNT[take] = names
    a = cv2.imread(f"{FILM}/{take}/{COUNT[take][min(max(k, 0), len(COUNT[take]) - 1)]}")
    return a.astype(np.float32) / 255


COUNT = {}


def plain(a):
    """The story: night, but one has to see everything on a telephone."""
    a = np.power(a, .72) * 1.05
    g = a.mean(-1, keepdims=True)
    a = g + (a - g) * 1.12
    return a * (1 - .30 * away())


def grim(a):
    """The edit: nearly without colour, only what glows keeps its own."""
    a = np.power(a, .74)
    g = a @ np.array([.12, .57, .31], np.float32)
    glow = np.clip((a[..., 2] - a[..., 0] - .42) / .25, 0, 1) * np.clip((a[..., 2] - .62) / .2, 0, 1)
    glow = cv2.GaussianBlur(glow, (0, 0), 1.2)[..., None]
    g = g[..., None]
    b = g + (a - g) * .30
    b = np.clip((b - .035) * 1.08, 0, None)
    b = b + .38 * b * (1 - b) * (2 * b - .72) * 2
    b = b * np.array([1.05, 1.0, .95], np.float32)
    b = b * (1 - glow) + a * glow
    halo = cv2.resize(cv2.GaussianBlur(cv2.resize(a * glow, (W // 4, H // 4), interpolation=cv2.INTER_AREA), (0, 0), 11), (W, H))
    return (b + halo * .55) * (1 - .85 * away())


def story(t):
    a = plain(get("story", int(round(t * FPS))))
    left = STORY - t
    if left < .05:
        a = a * (.4 + .6 * left / .05)
    return a


def edit(t):
    n = int(np.searchsorted(CUTS, t + 1e-6, "right")) - 1
    take, beats, first, pace, nearer, at = EDIT[n]
    s = t - CUTS[n]
    a = grim(get(take, int(round(first + s * FPS * pace))))
    hit = np.exp(-s * 11)
    pulse = np.exp(-((s / BEAT) % 2) * BEAT * 9) if beats > 2 and s > BEAT else 0
    a = move(a, 1.01 + nearer * s / (beats * BEAT) + .09 * hit + .025 * pulse, at, shake(s, 7 * hit))
    a = rush(a, .10 * hit, at)
    a = a + (.75 if n == 0 else .28) * np.exp(-s * (10 if n == 0 else 16))
    left = CUTS[-1] - t
    if n == len(EDIT) - 1 and left < .10:  # you blink
        y = np.abs(np.arange(H, dtype=np.float32) / H - .5)[:, None, None]
        a = a * np.clip((left / .10 * .62 - y) / .10 + .5, 0, 1)
    return a


def last(s):
    if s < 0:
        return np.zeros((H, W, 3), np.float32)
    a = plain(get("ends", int(round(s * FPS)) + 3))
    a = move(a, 1.04 + .10 * np.exp(-s * 12), (.62, .5), shake(s, 22 * np.exp(-s * 4)))
    return a


def picture(t):
    a = story(t) if t < STORY - 1e-6 else edit(t) if t < CUTS[-1] - 1e-6 else last(t - CUTS[-1] - BLINK)
    a = np.ascontiguousarray(a, np.float32)
    sign_on(a)
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


def read(path, start=0.0, high=1.0):
    a = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-i", str(path), "-vn", "-af", f"aresample={R},asetrate={round(R * high)},aresample={R}", "-f", "f32le", "-ac", "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32).reshape(-1, 2).copy()


def sound(folder, music, out):
    n = round(END * R)
    t = np.arange(n) / R
    x = np.zeros((n, 2), np.float32)

    def once(k, when, loud, high=1.0, side=0.0, until=None):
        a = read(Path(folder) / f"{k.replace('/', '__')}.ogg", 0, high) * loud * np.array([1 - .7 * max(0, side), 1 - .7 * max(0, -side)], np.float32)
        p = round(when * R)
        a = a[max(0, -p):][:(n if until is None else round(until * R)) - max(0, p)]
        f = min(len(a), 600)
        a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[max(0, p):max(0, p) + len(a)] += a

    when, heard, marks = notes("story")
    for k, name, loud, high, side in heard:
        more = 9 if "/moss/" in name else 6 if "heart" in name else 5 if "creaking" in name else 2.2 if "eat" in name or "burp" in name else 1.8
        once(name, when[k], loud * more, high, side * .7, STORY)
    first = [int(line.split("\t")[0]) for line in Path(f"{FILM}/story/notes.tsv").read_text().splitlines() if line.endswith("\thit")]
    for k, high in zip(first, (.8, .9, 1.0)):  # he puts the camera straight
        once("entity/itemframe/rotate_item2", when[k], 1.6, high)
    for k in range(6):
        once(f"block/campfire/crackle{k + 1}", 1.5 + 1.55 * k, 1.2, 1, -.3, STORY)
    once("mob/creaking/creaking_idle3", when[marks["gaze"]] - .5, 2.2, .8, until=STORY)  # it is still there
    x[:] = np.tanh(x * 2) * .9  # what is quiet in the game has to be heard on a telephone
    black = CUTS[-1]
    once("mob/creaking/creaking_attack1", black + BLINK - .02, 2.2, .9)
    once("mob/creaking/creaking_freeze2", black + .02, 1.3)
    m = read(music)
    from_ = STORY - DROP
    p = round(from_ * R)
    m = m[:n - p]
    u = np.arange(len(m)) / R + from_
    m = m * np.interp(u, [7.0, 9.0, when[marks["gaze"]], STORY - .01, STORY, black - .05, black + .03, black + .06], [0, .22, .45, .7, 2.1, 2.1, .6, 0])[:, None]
    x[p:p + len(m)] += m
    x[-500:] *= np.linspace(1, 0, 500)[:, None]
    x = np.tanh(x / .92) * .71
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    if sys.argv[1] == "list":
        FILM = sys.argv[2]
        print("\n".join(sorted({k for _, k, *_ in notes("story")[1]} | set(MORE))))
        sys.exit()
    FILM, TEX, sounds, music, out = sys.argv[1:6]
    nth = int(sys.argv[6]) if len(sys.argv) > 6 else 1
    first, till = float(sys.argv[7]) if len(sys.argv) > 7 else 0, float(sys.argv[8]) if len(sys.argv) > 8 else END
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    print("cuts", np.round(CUTS, 2), "long", round(END, 2), flush=True)
    with Pool(int(os.environ.get("WORKERS", 4))) as p:
        sound(sounds, music, d / "sound.wav")
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-ss", str(first), "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "18", "-preset", "medium",
                              "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-shortest", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
        for b in p.imap(picture, [f / FPS for f in range(round(first * FPS), round(till * FPS), nth)], 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
