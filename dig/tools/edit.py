"""Everything together: edit.py <film pictures> <picture of meme.py> <textures> <sounds> <out.mp4> [nth picture] [music] [from second of the music]

<film pictures> come with notes.tsv: which picture belongs to which moment of the game, and every sound that the game played.
<sounds>: files of the game, `/` in their names written as `__`; `edit.py list <film pictures>` tells which are needed.
"""
import os
import subprocess
import sys
import tempfile
from multiprocessing import Pool
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from night import night

FPS, R = 60, 48000
W, H, MARK = 1080, 1920, "@Minefoot"
STILL = 1.5  # how long the last picture stays
BLACK = 0  # none: the last picture runs straight into the first one
OLD = os.environ.get("OLD")  # the old picture that the last one is made after: it flashes up for a moment after the shrieker
SHOWN = .85
MORE = ["item/elytra/elytra_loop", "item/mace/smash_ground_heavy", "mob/warden/heartbeat_1", "mob/warden/heartbeat_2", "mob/warden/heartbeat_3"]


def notes(folder):
    when, looks, heard, marks = [], [], [], {}
    for line in (Path(folder) / "notes.tsv").read_text().splitlines():
        k, what, *rest = line.split("\t")
        if what == "picture":
            when.append(float(rest[0]))
            looks.append(float(rest[1]))
        elif what == "sound":
            if int(k) > 0 and float(rest[2]) > .01 and "fire.ambient" not in rest[0]:
                heard.append((int(k), rest[1].removeprefix("minecraft:"), float(rest[2]), float(rest[3]), float(rest[4])))
        elif not rest:
            marks[what] = int(k)
    when = np.array(when)
    return when, np.array(looks), [(when[min(k, len(when) - 1)], *more) for k, *more in heard], {k: when[v] for k, v in marks.items()}


def plan(marks):
    """Moments of the film against moments of the game: as fast as in life, until he roars."""
    r = marks["roar"]
    keys = [(0, 0)]
    if OLD:  # what is left out behind it nobody can see: he has less long to wait in the dark
        cut = round((marks["warden"] - .07) * FPS) / FPS
        keys += [(cut, cut), (cut + SHOWN - 1e-4, cut), (cut + SHOWN, marks["warden"] + 1.1)]
    for to, speed in ((r - 1.7, 1), (r - 1.0, 1.5), (r + 2.75, 1)) if OLD else ((r + 2.75, 1),):
        keys.append((keys[-1][0] + (to - keys[-1][1]) / speed, to))
    return np.array(keys)


def mark(tex):
    font = np.array(Image.open(Path(tex) / "font/ascii.png").convert("RGBA"))[..., 3] > 0
    rows = []
    for c in MARK:
        k = ord(c)
        g = font[k // 16 * 8:k // 16 * 8 + 8, k % 16 * 8:k % 16 * 8 + 8]
        rows.append(np.pad(g[:, :max(1, int(np.flatnonzero(g.any(0)).max()) + 1)], ((0, 0), (0, 1))))
    return np.repeat(np.repeat(np.concatenate(rows, 1), 4, 0), 4, 1).astype(np.float32)


def move(a, scale, at, off=(0, 0), turn=0.0):
    """Nearer to a place in the picture, which stays where it is; never beyond its edges."""
    h, w = a.shape[:2]
    m = cv2.getRotationMatrix2D((at[0] * w, at[1] * h), turn, scale)
    m[:, 2] += np.array(off) * w / W
    m = np.diag((W / w, H / h)) @ m
    return cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_AREA if w > W else cv2.INTER_LANCZOS4, borderMode=cv2.BORDER_REFLECT_101)


def sign_on(a, sign):
    h, w = sign.shape
    y0, x0 = 1390, (W - w) // 2
    s = a[y0:y0 + h, x0:x0 + w]
    dark = np.zeros((h, w), np.float32)
    dark[3:, 3:] = sign[:-3, :-3]
    s[:] = s * (1 - .35 * dark[..., None])
    s[:] = s * (1 - .40 * sign[..., None]) + .40 * sign[..., None]


def shake(t, strong):
    return strong * np.array([np.sin(t * 71) + .6 * np.sin(t * 113 + 1), np.sin(t * 83 + 2) + .6 * np.sin(t * 127 + 4)]) * .6


def game(a, t, falls, lands, roars, flash):
    a = a.astype(np.float32) / 255
    deep = float(np.clip((t - falls) / .5, 0, 1))  # there are torches above; the city stays as dark as it is
    a = np.power(a, .70 + .04 * deep)
    a = a + (.34 - .20 * deep) * a * (1 - a) * (2 * a - .9) * 2
    a *= np.array([1.07, 1.0, .965], np.float32)  # blue, green, red
    g = a.mean(-1, keepdims=True)
    a = g + (a - g) * 1.16
    small = cv2.resize(np.clip(a - .6, 0, 1) * 1.6, (W // 4, H // 4), interpolation=cv2.INTER_AREA)
    a = a + .30 * cv2.resize(cv2.GaussianBlur(small, (0, 0), 9), (W, H))
    since = t - lands
    off, near, at = np.zeros(2), 1.0, (.5, .5)
    if 0 <= since < .5:
        off = shake(t, 20 * np.exp(-since * 9))
        near = 1 + .06 * np.exp(-since * 8)
    if t > roars:
        part = np.clip((t - roars) / (flash - roars), 0, 1)
        off = shake(t, 6 + 11 * part)
        near, at = 1.03 + .30 * part ** 1.8, (.50, .44)
    if near > 1:
        a = move(a, near, at, off)
        if t > roars:  # the roar draws the colours apart
            d = int(round(2 + 7 * np.clip((t - roars) / (flash - roars), 0, 1)))
            a[..., 0] = np.roll(a[..., 0], d, 1)
            a[..., 2] = np.roll(a[..., 2], -d, 1)
    return a


def still(a, since):
    near = 1.03 + .10 * np.clip(since / STILL, 0, 1) + .07 * np.exp(-since * 14)
    off = np.array([3.2 * np.sin(since * 5.3) + 1.8 * np.sin(since * 11.1), 2.6 * np.sin(since * 4.1 + 1) + 1.6 * np.sin(since * 9.7)])
    b = move(a, near, (.6, .46), off, .35 * np.sin(since * 2.3))
    return night(b.astype(np.float32) / 255, seed=int(since * 15))


def upright(path):
    """A small wide picture made upright: the two faces over the whole width; above its dark goes on, and below it sinks into black."""
    a = cv2.imread(str(path)).astype(np.float32)[:, 28:224]
    high = round(a.shape[0] * W / a.shape[1])
    a = cv2.resize(a, (W, high), interpolation=cv2.INTER_CUBIC)
    a = a + .5 * (a - cv2.GaussianBlur(a, (0, 0), 5))
    top = 390
    b = cv2.copyMakeBorder(a, top, H - top - high, 0, 0, cv2.BORDER_REPLICATE)
    y = np.arange(H, dtype=np.float32)
    part = np.clip((top + 70 - y) / 90, 0, 1)[:, None, None]
    b = b * (1 - part) + cv2.GaussianBlur(b, (0, 0), 45) * part
    b *= np.interp(y, [0, top, top + high - 210, top + high - 10, H], [.35, 1, 1, .05, 0])[:, None, None]
    return np.clip(b, 0, 255).astype(np.uint8)


def old(a, since):
    near = 1.02 + .10 * since / SHOWN + .10 * np.exp(-since * 16)
    a = move(a, near, (.6, .47), shake(since, 16 * np.exp(-since * 7))).astype(np.float32) / 255
    grain = np.random.default_rng(int(since * 30)).normal(0, .035, (H // 3, W // 3)).astype(np.float32)
    return a * 1.15 + cv2.resize(grain, (W, H), interpolation=cv2.INTER_LINEAR)[..., None]


def picture(job):
    path, t, at, sign, meme, before = job
    if t >= at["dark"]:
        return bytes(W * H * 3)
    since = t - at["old"]
    if 0 <= since < SHOWN:
        a = old(before, since)
        sign_on(a, sign)
        return (np.clip(a + (1.0 if since < .03 else np.exp(-(since - .03) * 16)), 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()
    a = cv2.imread(str(meme if t >= at["flash"] else path))
    if a is None:
        raise RuntimeError(f"no picture {meme if t >= at['flash'] else path}")
    a = still(a, t - at["flash"]) if t >= at["flash"] else game(a, t, at["falls"], at["lands"], at["roars"], at["flash"])
    sign_on(a, sign)
    if since >= SHOWN:  # and back into the dark
        a = a + .8 * np.exp(-(since - SHOWN) * 18)
    elif since > -.034:
        a = a + 1
    since = t - at["flash"]
    if since > -.05:
        a = a + (1.0 if since < .05 else np.exp(-(since - .05) * 13))
    return (np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1].tobytes()


def read(path, start=0.0, high=1.0):
    a = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-i", str(path), "-af", f"aresample={R},asetrate={round(R * high)},aresample={R}", "-f", "f32le", "-ac", "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32).reshape(-1, 2).copy()


def sound(folder, heard, keys, looks, at, music, start, out):
    long = at["dark"] + BLACK
    n = round(long * R)
    t = np.arange(n) / R
    file = lambda k: Path(folder) / f"{k.replace('/', '__')}.ogg"
    x = np.zeros((n, 2), np.float32)

    def once(k, when, loud, high=1.0, side=0.0, until=None):
        a = read(file(k), 0, high)
        b = round(when * R)
        a = a[max(0, -b):][:n - max(0, b)] * loud
        a *= np.array([1 - .7 * max(0, side), 1 - .7 * max(0, -side)], np.float32)
        if until is not None:
            stop = max(0, round((until - when) * R))
            a = a[:stop]
            f = min(len(a), 300)
            a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[max(0, b):max(0, b) + len(a)] += a

    def around(k, when, loud, high, until):
        """The warden stands behind him, at 90 degrees: dull as long as he looks away, and clear as he turns round."""
        a = read(file(k), .6 if OLD and "emerge" in k else 0, high)[:round((until - when) * R)].mean(1) * loud
        f = np.fft.rfft(a)
        hz = np.fft.rfftfreq(len(a), 1 / R)
        dull = np.fft.irfft(f / (1 + (hz / 900) ** 2), len(a)) * 1.25
        b = round(when * R)
        moments = np.interp(t[b:b + len(a)], keys[:, 0], keys[:, 1])
        off = np.radians(90 - np.interp(moments, *looks))
        behind = (1 - np.cos(off)) / 2
        a = a[:len(off)] * (1 - behind) + dull[:len(off)] * behind
        right = np.sin(off) * .75
        if "emerge" in k:  # he is out, and the roar has the stage for itself
            a = a * np.interp(t[b:b + len(a)], [at["roars"] - .5, at["roars"]], [1, .15])
        a[-300:] *= np.linspace(1, 0, 300)
        x[b:b + len(a)] += np.stack([a * np.sqrt(1 - np.maximum(right, 0)), a * np.sqrt(1 + np.minimum(right, 0))], 1)

    for moment, k, loud, high, side in heard:
        when = float(np.interp(moment, keys[:, 1], keys[:, 0]))
        if when >= at["flash"] or moment >= keys[-1, 1]:
            continue
        more = 1.0
        if "warden/roar" in k:
            more = 1.8
        elif "warden/emerge" in k:
            more = .95
        elif "agitated" in k:
            more = .9
        elif "pop" in k or "orb" in k:
            more = .8
        elif "step" in k and loud < .3:
            more = 1.6
        elif "heartbeat" in k:
            more = 1.5
        elif "shriek" in k:
            more = 1.15
        if "mob/warden" in k:
            around(k, when, loud * more, high, at["flash"])
        else:
            once(k, when, loud * more, high, side * .8, at["flash"])
    # the air as he falls
    a = np.resize(read(file("item/elytra/elytra_loop"), 1.0), (n, 2))
    x += a * np.interp(t, [at["falls"], at["falls"] + .5, at["lands"] - .1, at["lands"], at["lands"] + .02], [0, .5, 2.6, 2.8, 0])[:, None]
    once("item/mace/smash_ground_heavy", at["lands"], .5)
    x = np.tanh(x * 1.5 / .9) * .9
    x[round(at["flash"] * R):] = 0
    if file("diamond").exists():  # he sees them, and a moment later he says so
        says = at["diamonds"] + .15
        x *= np.interp(t, [says - .05, says, says + .6, says + .85], [1, .6, .6, 1])[:, None]
        once("diamond", says, 1.7)
    boom = file("boom").exists()
    if boom:  # as he sees how deep it is, and with the picture at the end; the rest makes room for it
        first = at["falls"] + .45
        x *= np.interp(t, [first - .01, first, first + .45, first + .7], [1, .4, .5, 1])[:, None]
        once("boom", first, 1.0)
        if OLD:
            x *= np.interp(t, [at["old"] - .01, at["old"], at["old"] + SHOWN - .1, at["old"] + SHOWN + .1], [1, .12, .12, 1])[:, None]
            once("boom", at["old"], 1.15)
        once("boom", at["flash"], 1.15)
        print("boom", round(first, 2), round(at["flash"], 2))
    else:
        once("item/mace/smash_ground_heavy", at["flash"], 1.0)
    beat = at["flash"] + (1.1 if boom else .5)
    for k, gap in enumerate((0,) if boom else (.55, 0)):
        once(f"mob/warden/heartbeat_{k % 3 + 1}", beat, 1.35 + .2 * k, .92)
        beat += gap
    if music:
        m = read(music, start)[:n]
        x[:len(m)] = x[:len(m)] * .6 + m * .8
    x[-480:] *= np.linspace(1, 0, 480)[:, None]
    x = np.tanh(x / .95) * .95
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s16le", str(out)], input=x.astype(np.float32).tobytes(), check=True)


if __name__ == "__main__":
    if sys.argv[1] == "list":
        print("\n".join(sorted({k for _, k, *_ in notes(sys.argv[2])[2]} | set(MORE))))
        sys.exit()
    film, meme, tex, sounds, out = sys.argv[1:6]
    nth = int(sys.argv[6]) if len(sys.argv) > 6 else 1
    music, start = (sys.argv[7], float(sys.argv[8]) if len(sys.argv) > 8 else 0) if len(sys.argv) > 7 else (None, 0)
    cv2.setNumThreads(1)
    when, looks, heard, marks = notes(film)
    keys = plan(marks)
    there = lambda moment: float(np.interp(moment, keys[:, 1], keys[:, 0]))
    roar = next((m for m, k, *_ in heard if "warden/roar" in k), marks["roar"] + 1)
    at = dict(diamonds=there(marks["diamonds"]), falls=there(marks["falls"]), lands=there(marks["lands"]), roars=there(roar), flash=round(keys[-1, 0] * FPS) / FPS)
    at["dark"] = at["flash"] + STILL
    at["old"] = float(keys[1, 0]) if OLD else 1e6
    print({k: round(v, 2) for k, v in at.items()}, "warden", round(there(marks["warden"]), 2), "long", round(at["dark"] + BLACK, 2), flush=True)
    d = Path(tempfile.mkdtemp())
    sound(sounds, heard, keys, (when, looks), at, music, start, d / "sound.wav")
    if "KEEP" in os.environ:  # only the sound is new: the pictures come from the video before
        sys.exit(subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", os.environ["KEEP"], "-i", str(d / "sound.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k",
                                 "-movflags", "+faststart", out]).returncode)
    sign = mark(tex)
    before = upright(OLD) if OLD else None
    jobs = []
    for f in range(0, round((at["dark"] + BLACK) * FPS), nth):
        moment = np.interp(f / FPS, keys[:, 0], keys[:, 1])
        jobs.append((Path(film) / f"{int(np.abs(when - moment).argmin()):05d}.png", f / FPS, at, sign, meme, before if 0 <= f / FPS - at["old"] < SHOWN else None))
    w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-i", str(d / "sound.wav"), "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                          "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, jobs, 4):
            w.stdin.write(b)
    w.stdin.close()
    sys.exit(w.wait())
