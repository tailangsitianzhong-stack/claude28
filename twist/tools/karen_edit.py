"""karen_edit.py <takes> <plan folder of karen_voice.py> <assets> <music> <boom> <out.mp4> [nth picture] [from second] [to second]

"In this town, everyone is AI": three takes of the town, somebody who melts into a cow, and the call with Karen: two takes one above the other, and the light from his eyes goes from the lower one into the upper one.
<assets>: the game's own assets (indexes, objects), only read for its sounds. A second film without the music is written beside it (…_nomusic.mp4).
"""
import json, math, subprocess, sys, tempfile
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H, R = 60, 1080, 1920, 48000
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
TAKES, PLAN, ASSETS, MUSIC, BOOM, OUT = (Path(a) for a in sys.argv[1:7])
NTH, FROM, TO = int((sys.argv[7:8] or [1])[0]), float((sys.argv[8:9] or [0])[0]), float((sys.argv[9:10] or [1e9])[0])
AT = {a: float(b) for a, b in (l.split("\t") for l in (PLAN / "plan.tsv").read_text().splitlines())}
WORDS = [(float(a), float(b), w, t) for a, b, w, t in (l.split("\t") for l in (PLAN / "words.tsv").read_text().splitlines())]
END, SHUT = AT["end"], .2
SHOTS = [("k_open", 0), ("k_cow", AT["cow"]), ("k_friend", AT["friend"]), ("call", AT["call"])]
# the light: when it begins, how long it stays, where it goes to
LIGHT = [(AT["blink1"] + SHUT, .32, "pot", 1), (AT["blink2"] + SHUT, .45, "shelf", 1.1), (AT["blink3"] + SHUT, .65, "wall", 1.5), (AT["white"], 1, "head", 2)]
CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 36, 124, 208, 242, 255]).astype(np.uint8)
SIDE, GAP = 12, 12
TILE = (H - 2 * SIDE - GAP) // 2  # how high each window of the call is


def smooth(x):
    x = min(max(x, 0), 1)
    return x * x * (3 - 2 * x)


def bell(t, at, wide):
    return math.exp(-2 * ((t - at) / wide) ** 2)


# ---- words

@lru_cache(None)
def text(words, size, edge):
    while True:
        font = ImageFont.truetype(BOLD, size)
        box = font.getbbox(words, stroke_width=edge)
        if box[2] - box[0] < 980:
            break
        size -= 2
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), words, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


def put(im, t, x, y, scale=1.0, strong=1.0):
    if scale != 1:
        t = cv2.resize(t, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = t.shape[:2]
    x0, y0 = min(max(int(x) - w // 2, 36), W - 36 - w), int(y) - h // 2
    if w > W - 72:
        x0 = (W - w) // 2
    a = t[..., 3:] / 255 * strong
    im[y0:y0 + h, x0:x0 + w] = im[y0:y0 + h, x0:x0 + w] * (1 - a) + t[..., 2::-1] * a


def words(im, t):
    now = [(i, w) for i, w in enumerate(WORDS) if w[0] <= t + 1e-6]
    if not now or t >= AT["white"]:
        return
    i, (since, until, who, what) = now[-1]
    if t > until + (.35 if who == "tells" else .28):
        return
    if who == "tells":
        x, y, size = W / 2, 1440, 104
        if t >= AT["call"]:
            y = 960
    elif t < AT["call"]:  # over the head of whoever says it
        x, y, size = (290, 535, 72) if who == "me" else (790, 535, 72)
    else:
        x, y, size = (W / 2, 800, 80) if who == "karen" else (W / 2, 1640, 80)
    n = round((t - since) * FPS)
    z = 1 if t < .5 else np.interp(n, [0, 3, 6], [.85, 1.06, 1])
    put(im, text(what, size, 12 if size > 90 else 10), x, y, z)


@lru_cache(None)
def name():
    """Who it is, as such programs write it."""
    font = ImageFont.truetype(BOLD, 32 * 4)
    what = "Karen · Town Library"
    w, h = int(font.getlength(what)) + 34 * 4 * 2 - 40, 58 * 4
    im = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, w - 1, h - 1), 14 * 4, fill=(18, 18, 20, 175))
    d.text((w / 2, h / 2), what, (255, 255, 255, 255), font, "mm")
    return np.array(im.resize((w // 4, h // 4), Image.BOX)).astype(np.float32)


@lru_cache(None)
def window():
    m = Image.new("L", ((W - 2 * SIDE) * 4, TILE * 4))
    ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), 34 * 4, fill=255)
    return (np.asarray(m.resize((W - 2 * SIDE, TILE), Image.BOX), np.float32) / 255)[..., None]


# ---- pictures

@lru_cache(None)
def files(take):
    return sorted(f for f in (TAKES / take).glob("[0-9]*") if f.suffix in (".png", ".jpg"))


def graded(take, t, gain=(1, 1, 1)):
    f = files(take)
    im = cv2.LUT(cv2.imread(str(f[min(max(round(t * FPS), 0), len(f) - 1)])), CURVE).astype(np.float32) * np.array(gain, np.float32)
    grey = im.mean(2, keepdims=True)
    return np.clip(grey + (im - grey) * 1.12, 0, 255)


@lru_cache(None)
def noise(seed, size):
    a = np.random.default_rng(seed).random((H // size + 3, W // size + 3)).astype(np.float32)
    return cv2.resize(a, (W, H), interpolation=cv2.INTER_CUBIC)


def melts(t):
    """Both takes are alike but for the one who walks: only there the picture flows, and comes out as something else."""
    u = t - AT["cow"]
    a, b = graded("k_cow", u), graded("k_cow_p", u)
    p = (t - AT["turns"]) / .6
    if p <= 0:
        return a
    if p >= 1:
        return b
    d = np.abs(a - b).max(2)
    d = cv2.dilate((cv2.GaussianBlur(d, (0, 0), 3) > 12).astype(np.float32), np.ones((41, 41)))
    d = cv2.GaussianBlur(cv2.resize(d, (W // 4, H // 4)), (0, 0), 9)
    d = cv2.resize(d, (W, H))
    k = d * 110 * math.sin(math.pi * p) ** 1.3
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    dx, dy = (noise(1, 120) - .5) * k + (noise(3, 40) - .5) * k * .4, (noise(2, 120) - .5) * k * 1.3 + (noise(4, 40) - .5) * k * .4
    a, b = cv2.remap(a, x + dx * 1.2, y + dy, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101), cv2.remap(b, x - dx, y - dy, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
    m = np.clip((p * 1.5 - noise(5, 90) * .5) * 1.6 - .3, 0, 1)[..., None]
    return a * (1 - m) + b * m


@lru_cache(None)
def spots(take):
    out = []
    for l in (TAKES / take / "where.tsv").read_text().splitlines():
        w = l.split("\t")
        out.append({w[i]: (float(w[i + 1]), float(w[i + 2])) for i in range(1, len(w), 4)})
    return out


def spot(take, t, which):
    """Where a point is on the whole picture."""
    s = spots(take)
    x, y = s[min(max(round((t - AT["call"]) * FPS), 0), len(s) - 1)][which]
    return np.array([x * W, y * (H // 2) - (H // 2 - TILE) / 2 + (SIDE if take == "k_her" else SIDE + TILE + GAP)])


RED = np.array((38, 44, 255), np.float32)


def beams(im, t):
    for from_, lasts, to, strong in LIGHT:
        q = t - from_
        if q < 0 or q > lasts + .1:
            continue
        last = to == "head"
        grow, thick = smooth((q + 1 / FPS) / .06), (1 if last else 1 - smooth((q - lasts) / .09)) * (1 + .13 * math.sin(t * 190) + .07 * math.sin(t * 83)) * strong
        core, wide = np.zeros((H, W), np.uint8), np.zeros((H, W), np.uint8)
        end = spot("k_her", t, to)
        for side, off in (("left", -1), ("right", 1)):
            a = spot("k_him", t, side) - (0, 24)
            b = a + (end + np.array([off * 13 * strong, 0]) - a) * grow
            n = (b - a)[::-1] * (-1, 1) / max(1, np.hypot(*(b - a)))
            for m, w0, w1 in ((core, 9, 6), (wide, 21, 15)):
                poly = np.array([a + n * w0 * thick, b + n * w1 * thick, b - n * w1 * thick, a - n * w0 * thick])
                cv2.fillConvexPoly(m, np.round(poly * 16).astype(np.int32), 255, cv2.LINE_AA, 4)
                cv2.circle(m, tuple(np.round(a * 16).astype(int)), int(w0 * 1.15 * thick * 16), 255, -1, cv2.LINE_AA, 4)
        if grow >= 1:
            r = 1 + .2 * math.sin(t * 150)
            cv2.circle(wide, tuple(np.round(end * 16).astype(int)), int(46 * r * thick * 16), 255, -1, cv2.LINE_AA, 4)
            cv2.circle(core, tuple(np.round(end * 16).astype(int)), int(26 * r * thick * 16), 255, -1, cv2.LINE_AA, 4)
        small = cv2.resize(wide, (W // 8, H // 8), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
        glow = cv2.resize(cv2.GaussianBlur(small, (0, 0), 3) * .8 + cv2.GaussianBlur(small, (0, 0), 12) * 1.1, (W, H))[..., None]
        im += glow * RED * (1.0 + .3 * strong)
        w, c = wide[..., None] / 255, core[..., None] / 255
        im[:] = im * (1 - w) + (RED * .9 + 30) * w
        im[:] = im * (1 - c) + np.array((225, 235, 255), np.float32) * c
        if last:  # and then there is nothing but light
            p = smooth(q / .2)
            y, x = np.ogrid[0:H, 0:W]
            far = np.sqrt((x - end[0]) ** 2 + (y - end[1]) ** 2).astype(np.float32)
            g = np.clip((p * 2600 - far) / 500, 0, 1)[..., None]
            im[:] = im * (1 - g) + 255 * g
            im += 255 * smooth((q - .08) / .1)


def call(t):
    u = t - AT["call"]
    gone = smooth((t - LIGHT[2][0] - .1) / .3)  # no lamp any more, only the day
    her = graded("k_her", u, [1.26 - .22 * gone, 1.05 + .01 * gone, .97 + .06 * gone])
    him = graded("k_him", u, (1.06, 1.06, 1.06))
    for from_, lasts, to, strong in LIGHT[:3]:
        q = t - from_
        if 0 <= q < lasts + .4:
            her = her * (1 + .35 * strong * math.exp(-q / .12)) + RED * .16 * (1 - smooth((q - lasts) / .2))
            him = him + RED * .10 * (1 - smooth((q - lasts) / .2))
    hold = smooth((t - AT["stare"]) / 1.5) * (1 - smooth((t - AT["relief"]) / .25))
    if hold > 0:
        her, him = her * (1 - .28 * hold), him * (1 - .28 * hold)
    im = np.full((H, W, 3), 17, np.float32)
    for k, a in enumerate((her, him)):
        cut = (H // 2 - TILE) // 2
        a = a[cut:cut + TILE, SIDE:W - SIDE]
        y = SIDE + k * (TILE + GAP)
        im[y:y + TILE, SIDE:W - SIDE] = im[y:y + TILE, SIDE:W - SIDE] * (1 - window()) + np.clip(a, 0, 255) * window()
    if u > 1.2:
        n = name()
        h, w = n.shape[:2]
        y, x, a = SIDE + 26, SIDE + 26, n[..., 3:] / 255
        y += 100  # the app writes at the very top
        im[y:y + h, x:x + w] = im[y:y + h, x:x + w] * (1 - a) + n[..., 2::-1] * a
    if u < .12:
        z = .9 + .1 * smooth(u / .12 + .15)
        im = cv2.warpAffine(im, np.float32([[z, 0, (1 - z) * W / 2], [0, z, (1 - z) * H / 2]]), (W, H), flags=cv2.INTER_LINEAR, borderValue=(17, 17, 17))
    beams(im, t)
    shake = sum(a * math.exp(-(t - f) / .16) for (f, *_), a in zip(LIGHT[:3], (7, 8, 20)) if 0 <= t - f < 1.2) + (9 if 0 <= t - LIGHT[2][0] < .65 else 0)
    if shake > .3:
        m = np.float32([[1.03, 0, -.015 * W + shake * math.sin(t * 97)], [0, 1.03, -.015 * H + shake * math.cos(t * 121)]])
        im = cv2.warpAffine(im, m, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
    return im


def picture(k):
    t = k / FPS
    take, from_ = [s for s in SHOTS if s[1] <= t + 1e-6][-1]
    im = call(t) if take == "call" else melts(t) if take == "k_cow" else graded(take, t - from_, (1.06, 1.06, 1.06))
    words(im, t)
    if t < AT["white"] and not (take == "call" and t < AT["hi"]):
        put(im, text("@Minefoot", 40, 3), W / 2, 1030 if take == "call" else 1600, 1, .8)
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


# ---- sounds

def read(f):
    return np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", str(f), "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32).reshape(-1, 2)


@lru_cache(None)
def game(name_):
    h = json.loads(sorted((ASSETS / "indexes").glob("*.json"))[-1].read_text())["objects"][f"minecraft/sounds/{name_}.ogg"]["hash"]
    return read(ASSETS / "objects" / h[:2] / h)


def sounds(wav, music):
    n = round(END * R)
    x, bed = np.zeros((n, 2), np.float32), np.zeros((n, 2), np.float32)
    b3, white = AT["blink3"] + SHUT, AT["white"]

    def lay(a, at, loud, fast=1.0, until=None, fade=.05):
        if fast != 1:
            m = int(len(a) / fast)
            a = np.stack([np.interp(np.arange(m) * fast, np.arange(len(a)), a[:, c]) for c in (0, 1)], 1)
        i = round(at * R)
        a = a[:n - i] * loud
        if until is not None:
            m, f = round((until - at) * R), round(fade * R)
            a = a[:m].copy()
            a[-f:] *= np.linspace(1, 0, min(f, len(a)))[:, None]
        x[i:i + len(a)] += a.astype(np.float32)

    lay(read(BOOM), AT["turns"] + .42, .55)
    lay(game("mob/cow/say3"), AT["turns"] + .2, .5)
    lay(game("note/bass"), AT["stuck"] - .07, .45, .8)
    lay(game("note/bell"), AT["call"] + .02, 1.1, .9)
    lay(game("note/bell"), AT["call"] + .17, 1.1, 1.2)
    for (at, lasts, to, strong), what in zip(LIGHT[:3], ("mob/ghast/fireball4", "mob/wither/shoot", "mob/warden/sonic_boom1")):
        lay(game(what), at - .03, (.55, .5, .62)[int(strong > 1) + int(strong > 1.3)], 1)
    lay(game("block/decorated_pot/shatter1"), LIGHT[0][0] + .05, 1.0)
    lay(game("random/explode4"), LIGHT[1][0] + .04, .42)
    fire, t = game("fire/fire"), LIGHT[1][0] + .1
    while t < AT["stare"]:  # it burns on, until everything holds its breath
        lay(fire, t, 1.6 if t < b3 else .9, 1, min(t + len(fire) / R, AT["stare"] + .25), .2)
        t += len(fire) / R - .15
    for k, name_ in enumerate(("random/explode1", "random/explode4", "random/explode1")):
        lay(game(name_), b3 + .08 + .2 * k, .5)
    t, step = AT["stare"] + .55, .95
    while t < AT["relief"] - .1:  # his heart
        lay(game("mob/warden/heartbeat_1"), t, .5 + .05 * (t - AT["stare"]))
        t += step
        step *= .84
    lay(game("mob/warden/sonic_boom3"), white - .02, .7)
    lay(game("random/explode1"), white + .06, .8)
    lay(read(BOOM), white + .03, .6)
    f = round(.25 * R)
    x[-f:] *= np.linspace(1, 0, f)[:, None] ** 2
    voice = read(PLAN / "voice.wav")[:n]
    if music:
        m = read(MUSIC)[:round(b3 * R)].copy()
        m = m[:n] * .55
        m[-round(.02 * R):] *= np.linspace(1, 0, round(.02 * R))[:, None]  # it goes out when the wall does
        e = np.abs(voice).max(1)
        k = round(.02 * R)
        e = np.repeat(np.array([e[i:i + k].max() for i in range(0, len(e), k)]), k)[:len(m)]
        c = np.concatenate([[0], np.cumsum(np.pad((e > .05).astype(np.float64), (R // 8, R // 8)))])
        e = ((c[R // 4:] - c[:-(R // 4)]) / (R // 4))[:len(m)].astype(np.float32)
        bed[:len(m)] = m * (1 - .45 * e[:, None])
    x[:len(voice)] += voice * .95
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "alimiter=limit=.80:attack=2:release=60:level=false:latency=1", "-c:a", "pcm_s24le", str(wav)], input=((x + bed) * 1.45).tobytes(), check=True)


def main():
    cv2.setNumThreads(1)
    which = range(round(FROM * FPS), min(round(END * FPS), round(TO * FPS)), NTH)
    with tempfile.TemporaryDirectory(dir=OUT.parent) as d:
        d = Path(d)
        pic = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS / NTH), "-i", "-", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                                "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", str(d / "p.mp4")], stdin=subprocess.PIPE)
        with Pool(4) as p:
            for b in p.imap(picture, which, 4):
                pic.stdin.write(b)
        pic.stdin.close()
        assert pic.wait() == 0
        for file, music in ((OUT, True), (OUT.with_name(OUT.stem + "_nomusic.mp4"), False)):
            sounds(d / "s.wav", music)
            subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(d / "p.mp4"), "-ss", str(which[0] / FPS), "-t", str(len(which) * NTH / FPS), "-i", str(d / "s.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-aac_coder", "fast", "-b:a", "320k", "-movflags", "+faststart", str(file)], check=True)


if __name__ == "__main__":
    main()
