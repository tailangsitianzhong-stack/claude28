"""edit.py <takes> <pictures> <the old picture> <music> <textures> <out.mp4> [every nth picture] [from second] [to second]

The old picture; a flash; the same picture with Steve in it, still, only the camera comes nearer; it gets red and dark, and when the music breaks loose one fight after the other,
all his armour, the hydra, and at the end he stands before her as in the first picture, so that it can begin again.
<pictures>: still.png, end.png and ranks/<armour>.png
From shot to shot everything flies out of the picture and in again, blurred as a camera would see it; the takes run faster towards a blow and slowly through it.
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
DROP = 8 * BEAT
CLAP = 2.75  # in every four beats the hardest clap comes here
FLASH, DARK = CLAP * BEAT, (4 + CLAP) * BEAT
AGAIN = 32 * BEAT  # in between the track only repeats its beginning, louder
CUTS = eval(Path(__file__).with_name("cuts.txt").read_text())
END = DROP + CUTS[-1]["at"][1] * BEAT
OUT, IN = .11, .30  # how long a shot needs to fly out and to come to rest
SEEN = 32  # so many looks make one blurred picture


def main():
    global TAKES, PICS, OLD, TEX
    TAKES, PICS, OLD, music, TEX, out = (Path(a) for a in sys.argv[1:7])
    nth = int(sys.argv[7]) if len(sys.argv) > 7 else 1
    t0, t1 = (float(v) for v in sys.argv[8:10]) if len(sys.argv) > 9 else (0, END)
    cv2.setNumThreads(1)
    d = Path(tempfile.mkdtemp())
    sound(music, d / "sound.wav", t0)
    with Pool(4) as p:
        w = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / nth), "-i", "-", "-c:v", "libx264", "-crf", "16", "-preset", "medium",
                              "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-pix_fmt", "yuv420p", str(d / "p.mp4")], stdin=subprocess.PIPE)
        for a in p.imap(picture, range(round(t0 * FPS), round(t1 * FPS), nth), 4):
            w.stdin.write(a)
        w.stdin.close()
        w.wait()
    sys.exit(subprocess.call(["ffmpeg", "-y", "-v", "error", "-i", str(d / "p.mp4"), "-i", str(d / "sound.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-t", f"{t1 - t0:.4f}", "-movflags", "+faststart", str(out)]))


def sound(music, wav, t0):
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
    x = x[round(t0 * r):] * .78  # the track is so loud that it would be cut off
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


def card(path, size, back=255):
    a = Image.open(path).convert("RGBA")
    b = Image.new("RGBA", a.size, (back,) * 3 + (255,))
    b.alpha_composite(a)
    return np.array(b.convert("RGB").resize(size, Image.LANCZOS), np.float32)


@lru_cache(None)
def still(name="still"):
    return card(PICS / f"{name}.png", (W - LEFT, W))


@lru_cache(None)
def last():
    """The end, as large as the screen: the same picture, with some white above it."""
    a = Image.open(PICS / "end.png")
    k = H / a.height
    return card(PICS / "end.png", (round(a.width * k), H))


@lru_cache(2)
def rank(name):
    a = np.array(Image.open(PICS / f"ranks/{name}.png").convert("RGBA").resize((W, H), Image.LANCZOS), np.float32) / 255
    a[..., :3] *= a[..., 3:]
    return a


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


# ---- how things move

def smooth(x):
    x = min(max(x, 0), 1)
    return x * x * (3 - 2 * x)


def along(run, b):
    """Which picture of the take is to be seen after b beats: a curve through the points that never runs back (Fritsch and Carlson)."""
    x, y = np.array(run, float).T
    h, d = np.diff(x), np.diff(y) / np.diff(x)
    m = np.concatenate([[d[0]], np.where(d[1:] * d[:-1] > 0, 2 * d[1:] * d[:-1] / np.maximum(d[1:] + d[:-1], 1e-9), 0), [d[-1]]])
    b = min(max(b, x[0]), x[-1])
    i = min(len(h) - 1, int(np.searchsorted(x, b, "right")) - 1)
    t = (b - x[i]) / h[i]
    return (2 * t ** 3 - 3 * t * t + 1) * y[i] + (t ** 3 - 2 * t * t + t) * h[i] * m[i] + (3 * t * t - 2 * t ** 3) * y[i + 1] + (t ** 3 - t * t) * h[i] * m[i + 1]


def view(c, s, before):
    """Where the camera is s seconds after the shot began: nearer, aside, up, turned. It comes from where the last shot flew to."""
    left = (c["at"][1] - c["at"][0]) * BEAT - s
    z, x, y, r = 1.0, 0.0, 0.0, 0.0
    if before and "out" in before and s < IN:
        u = (1 - s / IN) ** 4
        dx, dy = before["out"]
        x, y, r, z = -.42 * dx * u, -.30 * dy * u, 7 * (dx or dy) * u, 1 + .30 * u
    if "out" in c and left < OUT:
        u = (1 - max(left, -.02) / OUT) ** 2.6
        dx, dy = c["out"]
        x, y, r, z = x + .50 * dx * u, y + .34 * dy * u, r - 6 * (dx or dy) * u, z + .28 * u
    for b, hard in c.get("blows", ()):
        q = s - b * BEAT
        if q >= 0:
            z += .085 * hard * math.exp(-q / .11)
            k = hard * math.exp(-q / .085)
            x += .011 * k * math.sin(2 * math.pi * 11 * q + .4)
            y += .010 * k * math.cos(2 * math.pi * 9 * q)
            r += .9 * k * math.sin(2 * math.pi * 7 * q)
    return z, x, y, r


def matrix(v, size, near=(1, .5, .5)):
    """From a picture of this size to the screen."""
    w, h = size
    z, x, y, r = v
    k = max(W / w, H / h) * near[0]
    cx, cy = min(max(near[1] * w, W / k / 2), w - W / k / 2), min(max(near[2] * h, H / k / 2), h - H / k / 2)
    k *= z
    a = math.radians(r)
    c, s = math.cos(a) * k, math.sin(a) * k
    return np.array([[c, -s, W / 2 + x * W - c * cx + s * cy], [s, c, H / 2 + y * H - s * cx - c * cy]], np.float32)


def blur(draw, s):
    """draw(time) as a camera sees it whose shutter is open for one whole picture."""
    a, b = draw(s, True), draw(s + 1 / FPS, True)
    corners = np.array([[0, 0, 1], [1100, 0, 1], [0, 2000, 1], [1100, 2000, 1]], float).T
    far = np.abs((a - b) @ corners).max()
    n = 1 if far < 3 else int(min(SEEN, 2 + far / 8))
    return sum(draw(s + (i + .5) / n / FPS, False).astype(np.float32) for i in range(n)) / n


def raw(name, k):
    return cv2.imread(str(TAKES / name / f"{k:05d}.png"))[..., ::-1]


@lru_cache(4)
def frame(name, k):
    return np.ascontiguousarray(raw(name, k))


@lru_cache(2)
def flow(name, k):
    g = [cv2.cvtColor(cv2.resize(frame(name, i), None, fx=.5, fy=.5, interpolation=cv2.INTER_AREA), cv2.COLOR_RGB2GRAY) for i in (k, k + 1)]
    f = cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM)
    return [cv2.resize(f.calc(*q, None), frame(name, k).shape[1::-1]) * 2 for q in (g, g[::-1])]


def between(name, p, slow):
    """The picture p of a take. In slow motion also what is between two pictures: every point goes on its way from one to the other."""
    k, f = int(p), p - int(p)
    if not slow or f < .04 or f > .96:
        return frame(name, round(p))
    f = np.float32(f)
    a, b = frame(name, k), frame(name, k + 1)
    there, back = flow(name, k)
    h, w = a.shape[:2]
    y, x = np.mgrid[:h, :w].astype(np.float32)
    p0 = cv2.remap(a, x - there[..., 0] * f, y - there[..., 1] * f, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
    p1 = cv2.remap(b, x - back[..., 0] * (1 - f), y - back[..., 1] * (1 - f), cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
    return cv2.addWeighted(p0, float(1 - f), p1, float(f), 0)


# ---- how things look

@lru_cache(None)
def corners():
    y, x = np.mgrid[:H, :W].astype(np.float32)
    r = np.hypot((x / W - .5) * 1.75, (y / H - .47) * 1.9)
    return (1 - .5 * np.clip(r - .48, 0, 1) ** 1.5 * 1.7)[..., None].clip(.25, 1)


def grade(a, light, tint, dark=1.0, glow=.38):
    """a: 0..255. More contrast, the colour of the fight over it, light that spills over, dark corners."""
    a = np.clip(a / 255, 0, 1)
    a = 1 - (1 - a) ** light if light > 1 else a * light
    a = a + .22 * (a - .5) * (1 - np.abs(2 * a - 1))
    g = a @ np.array([.3, .59, .11], np.float32)
    a = np.clip(g[..., None] + (a - g[..., None]) * 1.14, 0, 1)
    if tint:
        c, much = np.array(tint[0], np.float32) / 255, tint[1]
        t = np.clip(g[..., None] * (.35 + 1.15 * c), 0, 1) ** (1.15 - .25 * c)
        a = a * (1 - much) + t * much
    a = a * (1 - dark + dark * corners())
    q = cv2.resize(a, (W // 6, H // 6), interpolation=cv2.INTER_AREA)
    q = cv2.GaussianBlur(np.clip(q - .52, 0, 1) * 1.5, (0, 0), 9)
    a = 1 - (1 - a) * (1 - glow * cv2.resize(q, (W, H)))
    return np.clip(a, 0, 1) * 255


def split(a, much):
    """Red and blue a little apart, right after a blow."""
    n = round(much)
    if n:
        a[..., 0], a[..., 2] = np.roll(a[..., 0], n, 1), np.roll(a[..., 2], -n, 1)
    return a


def warp(a, m, border=cv2.BORDER_REFLECT_101):
    big = m[0, 0] ** 2 + m[1, 0] ** 2 > 1
    return cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_CUBIC if big else cv2.INTER_LINEAR, borderMode=border)


def hurt(c, s):
    """How fresh the last blow is."""
    return max([hard * math.exp(-(s - b * BEAT) / .06) for b, hard in c.get("blows", ()) if s >= b * BEAT - 1e-4] + [0])


def fight(c, s, before):
    b = s / BEAT
    p, q = along(c["run"], b), along(c["run"], b + 1 / FPS / BEAT)
    if q - p > 1.6:  # fast: what lies between two pictures is seen as well
        a = np.mean([frame(c["take"], round(p + (q - p) * i / 3)) for i in range(3)], 0).astype(np.uint8)
    else:
        a = between(c["take"], p, q - p < .85)
    size = a.shape[1::-1]
    x = blur(lambda t, only: (lambda m: m if only else warp(a, m))(matrix(view(c, t, before), size, c["near"])), s)
    x = grade(x, c["light"], c["tint"])
    return split(x, 9 * hurt(c, s))


def armour(c, s, before):
    """He stays where he is, what he wears and what is behind him changes."""
    f, k = c["back"]
    a = frame(f, k)
    long = (c["at"][1] - c["at"][0]) * BEAT
    x = blur(lambda t, only: (lambda m: m if only else warp(a, m))(matrix((lambda v: (v[0] * (1.25 + .25 * t), *v[1:]))(view(c, t, before)), a.shape[1::-1])), s)
    x = grade(cv2.GaussianBlur(x, (0, 0), 7), 1.1, c["tint"], glow=.6) * .62
    him, colour = rank(c["rank"]), np.array(c["tint"][0], np.float32)
    final = c["rank"] == "fiery"
    e = math.exp(-s / .05)

    def at(t, only):
        q = t / (.34 if final else .16)
        z = 1 + (.30 if final else .13) * max(0, 1 - q) ** 3 + (.05 * t if final else 0)
        left = long - t
        o = 0
        if final and left < OUT:
            o = (1 - max(left, -.02) / OUT) ** 2.6
        m = matrix((z * (1 + .5 * o), 0, .02 + c["out"][1] * .4 * o * final, 0), (W, H))
        return m if only else warp(him, m, cv2.BORDER_CONSTANT)
    h = blur(at, s)
    h = np.clip(h, 0, 1)
    halo = cv2.resize(cv2.GaussianBlur(cv2.resize(h[..., 3], (W // 6, H // 6)), (0, 0), 16 if final else 9), (W, H))[..., None]
    x += (colour - x) * np.clip(halo * (.75 if final else .55) + (.3 if final else .1) * e, 0, 1)
    body = h[..., :3] * 255
    body = body + (h[..., 3:] * 255 - body) * (.85 if final else .32) * e  # for a moment only his shape, white
    x = x * (1 - h[..., 3:]) + body
    return split(x, 8 * e)


def finish(c, s, before):
    """As at the beginning, but she is a hydra and he has everything. At last it shrinks to where the first picture is."""
    a, left = last(), END - DROP - c["at"][0] * BEAT - s
    long = .22
    size = a.shape[1::-1]

    def at(t, only):
        o = smooth(1 - (left - (t - s)) / long) if left < long else 0
        z, x, y, r = view(c, t, before)
        m = matrix((z * (1 + .035 * t), x, y, r), size, (1, .5, .5))
        k = (W - LEFT) / size[0]
        there = np.array([[k, 0, LEFT], [0, k, TOP]], np.float32)
        m = m * (1 - o) + there * o
        return m if only else cv2.warpAffine(a, m, (W, H), flags=cv2.INTER_AREA if m[0, 0] < 1 else cv2.INTER_CUBIC, borderMode=cv2.BORDER_CONSTANT, borderValue=(255, 255, 255))
    x = blur(at, s)
    o = smooth(1 - left / long) if left < long else 0
    x = x * (1 - (1 - o) * (1 - corners()) * .5)
    if o:  # the black above and below comes in, and the words
        e = round(TOP * o)
        x[:e], x[H - e:] = 0, 0
        w = np.full((W, LEFT - 8, 3), 255, np.float32) * (1 - o) + old()[:, :LEFT - 8] * o
        x[TOP:TOP + W, :LEFT - 8] = np.minimum(x[TOP:TOP + W, :LEFT - 8], w)
    return split(x, 9 * hurt(c, s))


def opening(t):
    im = np.zeros((H, W, 3), np.float32)
    sq = im[TOP:TOP + W]
    sq[:] = old()
    first = t < FLASH
    s = t if first else t - FLASH
    if first:
        z = 1 + .035 * smooth(t / FLASH)
        part, x0 = old()[:, LEFT:], LEFT
    else:
        z = 1 + .11 * math.exp(-s / .10) + .05 * s / (DROP - FLASH)
        q = t - DARK
        if q >= 0:
            z += .06 * math.exp(-q / .1) + .16 * (q / (DROP - DARK)) ** 2.2
        part, x0 = still(), LEFT
        sq[:, LEFT - 8:LEFT] = 253
    h, w = part.shape[:2]
    m = np.array([[z, 0, w * .55 * (1 - z)], [0, z, h * .45 * (1 - z)]], np.float32)
    sq[:, x0:] = np.clip(cv2.warpAffine(part, m, (w, h), flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE), 0, 255)
    white = max(0, 1 - s / .36) ** 1.5 if not first else 0
    sq += (255 - sq) * white
    q = t - DARK
    if q >= 0:  # red, and darker and darker
        u = q / (DROP - DARK)
        g = (sq @ np.array([.3, .59, .11], np.float32))[..., None] / 255
        red = np.concatenate([255 * g ** .8, 40 * g ** 1.6, 34 * g ** 1.6], -1) * (1 - .55 * u)
        k = min(1, .55 + 3 * u)
        shade = np.clip(1.25 - 1.5 * u * np.hypot((np.arange(W) / W - .68)[None, :], (np.arange(W) / W - .42)[:, None]), 0, 1)[..., None]
        sq[:] = (sq * (1 - k) + red * k) * shade
        n = round(5 * math.exp(-q / .07) + 4 * u * abs(math.sin(43 * q)))
        split(sq, n)
        dy = round(16 * math.exp(-q / .08) * math.cos(60 * q) + 7 * u * math.sin(95 * q))
        im = np.roll(im, dy, 0)
        if DROP - t < .10:
            im[:] = 0
    return im


def picture(k):
    t = k / FPS + 1e-6
    m = mark()
    h, w = m.shape
    if t < DROP:
        im = opening(t)
        y0, x0 = TOP + W - h - 34, LEFT - 24 - w
        p = im[y0:y0 + h, x0:x0 + w]
        p += (120 - p) * (m * .55)[..., None] * (p.mean() > 60)
    else:
        b = (t - DROP) / BEAT
        i = next((i for i, c in enumerate(CUTS) if b < c["at"][1]), len(CUTS) - 1)
        c = CUTS[i]
        s, before = t - DROP - c["at"][0] * BEAT, CUTS[i - 1] if i else None
        im = (armour if "rank" in c else finish if "end" in c else fight)(c, s, before)
        q = t - DROP
        im = im + (255 - im) * max(0, 1 - q / .34) ** 1.5
        if "end" in c:
            im = im + (255 - im) * .85 * max(0, 1 - s / .22) ** 1.6
        if t > END - .2:
            m = m * 0
        y0, x0 = round(H * .775), (W - w) // 2
        for d, l, a in ((4, 0, .30), (0, 255, .46)) if "end" not in c else ((0, 90, .5),):
            p = im[y0 + d:y0 + d + h, x0 + d:x0 + d + w]
            p += (l - p) * (m * a)[..., None]
    return np.clip(im + .5, 0, 255).astype(np.uint8).tobytes()


if __name__ == "__main__":
    main()
