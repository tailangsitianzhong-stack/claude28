"""chess_edit.py <folder of the takes> <the edit, from genius/tools with GENIUS=suit> <folder of chess_voice.py> <folder of the sounds> <serif.ttf> <assets> <out.mp4>: "if you larp at chess, you explode": puts it together.

<folder of the sounds>: edit.wav (music of the edit), cafe.wav (what is played in the café), alien.wav (the song of the green one), town.wav (the quiet music wherever nobody else plays any), rook.wav (the shout from upstairs).
<assets>: the game's own assets (indexes, objects), only read for its sounds."""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H, R = 60, 1080, 1920, 48000
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
FILM, EDIT, VOICE, HEARD, SERIF, ASSETS, OUT = *map(Path, sys.argv[1:7]), sys.argv[7]
# take, from which second of it, how long
TAKES = [("c_open", 0, 2.45), ("edit", 0, 6.1), ("c_bang", 0, 1.6), ("c_cafe", 0, 3.0), ("c_bob", 0, 2.6), ("c_blast", 0, 1.3), ("c_alien", 0, 5.8), ("c_house", 0, 3.13), ("c_fly", .1, .85), ("c_board", 0, 2.27)]
START, _t = {}, 0
for _n, _f, _l in TAKES:
    START[_n] = _t
    _t += _l
LONG = _t
BANG, GLASS, GREEN, ROOK, END = START["c_bang"] + .6, START["c_blast"] + .05, START["c_alien"] + 4.99, START["c_house"] + 3.0, START["c_board"] + 2.05
TOLD, WORD, SHOT = BANG + .26, START["c_board"] + 1.42, START["c_board"] + 1.05  # "you explode"; "I hate"; when it becomes the photograph
SHOUT = ROOK - 2.06  # "he sacrifices the rook": it ends with the house
SEEN, LEAD, SONG = START["c_alien"] + 1.45, 16.0, 10.593  # the green one is seen; in alien.wav: what is heard until then, and from then on: one goes on where the other stops
BEAT = 8.4  # in cafe.wav: here begins a turn of his head; before it there is another song's end
WORDS = [(.12, "In this town", 1430), (.49, "if you larp", 1430), (.97, "at chess...", 1430), (1.9, "", 0), (TOLD, "you explode", 1430), (TOLD + .74, "", 0)]


def text(words, size, edge, font=BOLD):
    font = ImageFont.truetype(str(font), size)
    box = font.getbbox(words, stroke_width=edge)
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), words, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


SAID = {w: text(w, 104, 12) for _, w, _ in WORDS if w}
HATE = text("\u201cI hate lar\u2014\u201d", 128, 7, SERIF)
MARK = text("@Minefoot", 40, 3)


def curve(lift):
    """Lighter in the middle; lift: how much."""
    x = np.arange(256) / 255
    y = x ** (1 - lift)
    return np.clip((y + .10 * np.sin(2 * np.pi * y) * -.5) * 255, 0, 255).astype(np.uint8)


LIFT = {t: curve(l) for t, l in dict(c_open=.26, c_bang=.26, c_cafe=.24, c_bob=.34, c_blast=.20, c_alien=.24, c_house=.30, c_fly=.16, c_board=.24).items()}
LAMPS = {"c_bob": (1.16, 1.03, .98), "c_cafe": (1.04, 1.0, 1.0)}  # the lamps in there are yellow
PLAIN = curve(.0)


def put(im, t, y, scale=1.0, strong=1.0):
    if scale != 1:
        t = cv2.resize(t, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = t.shape[:2]
    x0, y0 = (W - w) // 2, int(y) - h // 2
    a = t[..., 3:] / 255 * strong
    im[y0:y0 + h, x0:x0 + w] = im[y0:y0 + h, x0:x0 + w] * (1 - a) + t[..., 2::-1] * a


def flash(t, at, strong, long_=.05):
    return strong * max(0, 1 - (t - at) / long_) if t >= at - 1e-4 else 0


def picture(job):
    take, n, k = job
    t = k / FPS
    if take == "edit":
        im = np.fromfile(OUT + ".edit.raw", np.uint8, count=W * H * 3, offset=n * W * H * 3).reshape(H, W, 3).astype(np.float32)
        return np.clip(im, 0, 255).astype(np.uint8).tobytes()
    raw = cv2.imread(str(FILM / take / ("%05d.png" % n)))
    if take == "c_board" and SHOT <= t < END:  # an old photograph
        g = cv2.GaussianBlur(raw.astype(np.float32) @ np.float32([.16, .50, .34]), (0, 0), .9)
        g = 255 * np.clip((g / 255 * 1.12) ** .68, 0, 1)
        g = g + 26 * np.sin((g / 255 - .5) * np.pi * 2) * .55
        r = np.random.default_rng(n // 3)
        grain = cv2.resize(r.normal(0, 1, (H // 2, W // 2)).astype(np.float32), (W, H), interpolation=cv2.INTER_LINEAR)
        y, x = np.mgrid[0:H, 0:W].astype(np.float32)
        dark = 1 - .34 * np.clip(np.hypot((x / W - .5) * 1.5, (y / H - .55) * 1.5) - .35, 0, 1) ** 1.3
        im = np.clip((g + 9 * grain) * dark, 0, 255)[..., None].repeat(3, 2)
    else:
        im = cv2.LUT(raw, LIFT[take]).astype(np.float32) * np.float32(LAMPS.get(take, (1, 1, 1)))
        grey = im.mean(2, keepdims=True)
        im = np.clip(grey + (im - grey) * 1.12, 0, 255)
    light = max(flash(t, BANG, .75), flash(t, GLASS, .6), flash(t, GREEN, .6), flash(t, ROOK, .8), flash(t, END, 1, .06), flash(t, SHOT, .85, .16) if t < END else 0)
    if take == "c_bang":  # out of the edit: its colours come back
        p = np.clip((t - START["c_bang"]) / .35, 0, 1)
        grey = im.mean(2, keepdims=True)
        im = grey + (im - grey) * p
    im += (255 - im) * light
    now = [w for w in WORDS if w[0] <= t + 1e-6]
    if now and now[-1][1]:
        put(im, SAID[now[-1][1]], now[-1][2], np.interp(round((t - now[-1][0]) * FPS), [0, 3, 6], [.8, 1.1, 1]))
    if WORD - .02 <= t < END:
        put(im, HATE, 640, 1, min(1, (t - WORD + .05) / .15))
    put(im, MARK, 1600, 1, .8)
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


def read(f, filters="anull"):
    return np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", str(f), "-af", filters, "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32).reshape(-1, 2).copy()


@lru_cache(None)
def game(name):
    h = json.loads(sorted((ASSETS / "indexes").glob("*.json"))[-1].read_text())["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    return read(ASSETS / "objects" / h[:2] / h)


def sound(wav):
    x = np.zeros((round(LONG * R), 2), np.float32)

    def lay(a, at, loud, fast=1.0, side=0.0, until=None):
        if fast != 1:
            m = int(len(a) / fast)
            a = np.stack([np.interp(np.arange(m) * fast, np.arange(len(a)), a[:, c]) for c in (0, 1)], 1)
        i = round(at * R)
        a = a[:len(x) - i]
        if until is not None:
            a = a[:max(0, round(until * R) - i)].copy()
            f = min(240, len(a))
            a[len(a) - f:] *= np.linspace(1, 0, f)[:, None]
        x[i:i + len(a)] += a * loud * np.array([1 - .6 * max(0, side), 1 + .6 * min(0, side)], np.float32)

    for take, first, long_ in TAKES:  # what was heard there, by how near it was
        if take == "edit":
            continue
        for line in (FILM / take / "notes.tsv").read_text().splitlines():
            w = line.split("\t")
            if w[1] != "sound" or int(w[0]) == 0 or "explode" in w[2]:
                continue
            at = int(w[0]) / FPS - first
            if 0 <= at < long_ and float(w[4]) > .01:
                lay(game(w[3].split(":")[1]), START[take] + at, float(w[4]) * (3.2 if "step" in w[2] else .8), float(w[5]), float(w[6]))
    for k, (at, loud) in enumerate([(BANG, .85), (GLASS, .9), (GREEN, .95), (ROOK, 1.05), (END, 1.15)]):
        for n, much, fast in ((k % 4, 1, .9), ((k + 2) % 4, .7, .66)):  # one hit, and quiet again
            b = game("random/explode%d" % (n + 1))
            lay(b * np.exp(-np.maximum(0, np.arange(len(b)) / R * (1 / fast) - .12) / .13)[:, None], at, loud * much, fast)
    # the edit, with its own music
    lay(read(HEARD / "edit.wav", "volume=%.1fdB" % EDIT_UP), START["edit"], 1, until=START["edit"] + 6.1)
    # what comes out of the café: through the glass, and then not
    a = read(HEARD / "cafe.wav", "atrim=start=%.3f,asetpts=N/SR/TB" % BEAT)
    b = read(HEARD / "cafe.wav", "atrim=start=%.3f,asetpts=N/SR/TB,lowpass=420,lowpass=700" % BEAT)
    n = round((GLASS - START["c_cafe"]) * R)
    s = np.arange(n) / R
    inside = np.interp(s, [1.95, 2.95], [0, 1])[:, None] ** 1.6
    near = np.interp(s, [.2, .9, 1.9, 2.95], [0, .34, .62, .5])[:, None]
    lay(a[:n] * inside * CAFE + b[:n] * (1 - inside) * near * CAFE * 1.7, START["c_cafe"], 1, until=GLASS)
    # the song of the green one: from behind the houses, and then all of it
    a = read(HEARD / "alien.wav", "atrim=start=%.3f:duration=1.46,asetpts=N/SR/TB,lowpass=480,lowpass=900" % LEAD)
    lay(a * np.interp(np.arange(len(a)) / R, [0, .25, 1.4], [0, .45, 1])[:, None], START["c_alien"], SPACE * 1.5, until=SEEN)
    lay(read(HEARD / "alien.wav", "atrim=start=%.3f:duration=4,asetpts=N/SR/TB" % SONG), SEEN, SPACE, until=GREEN)
    # the town's own music: it stops for each of them, and after each bang it goes on where it was
    a, done = read(HEARD / "town.wav", "atrim=duration=40"), 0
    said = [(.12, 1.45), (TOLD, TOLD + .68), (WORD, END)]
    for t0, t1, comes, goes in ((0, START["edit"], .02, .05), (START["c_bang"], START["c_cafe"] + 1.0, .12, .8), (GLASS + .06, START["c_alien"] + .9, .25, .75), (GREEN + .06, SHOUT + .1, .25, .3), (ROOK + .06, END, .25, .01)):
        n = round((t1 - t0) * R)
        t = t0 + np.arange(n) / R
        loud = np.clip((t - t0) / comes, 0, 1) * np.clip((t1 - t) / goes, 0, 1)
        for b, e in said:
            loud = loud * (1 - .42 * np.clip(np.minimum((t - b) / .08 + 1, (e - t) / .15 + 1), 0, 1))
        lay(a[done:done + n] * loud[:, None], t0, TOWN)
        done += n
    lay(read(HEARD / "rook.wav", "highpass=90"), SHOUT, SHOUTS, side=.15, until=ROOK + .05)
    for name, at in (("town", .12), ("explode", TOLD), ("hate", WORD)):
        lay(read(VOICE / f"{name}.wav"), at, 1.0, until=END if name == "hate" else None)
    lay(game("random/click"), SHOT, .5, 1.3)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "alimiter=limit=.84:attack=2:release=60:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=(x * .96).tobytes(), check=True)


EDIT_UP, CAFE, SPACE, SHOUTS, TOWN = 1.0, .27, .49, 1.7, .95

if __name__ == "__main__":
    wav = OUT + ".wav"
    sound(wav)
    if "--sound" in sys.argv:
        sys.exit()
    step = int(sys.argv[sys.argv.index("--every") + 1]) if "--every" in sys.argv else 1
    jobs = []
    for name, first, long_ in TAKES:
        jobs += [(name, round(first * FPS) + i) for i in range(round(long_ * FPS))]
    jobs = [(a, n, k) for k, (a, n) in enumerate(jobs)][::step]
    missing = [j for j in jobs if j[0] != "edit" and not (FILM / j[0] / ("%05d.png" % j[1])).exists()]
    assert not missing, missing[0]
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", EDIT, "-t", "6.1", "-vf", "scale=in_color_matrix=bt709,format=bgr24", "-f", "rawvideo", OUT + ".edit.raw"], check=True)
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS / step), "-i", "-", "-i", wav, "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "256k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, jobs, 4):
            out.stdin.write(b)
    out.stdin.close()
    assert out.wait() == 0
    Path(wav).unlink()
    Path(OUT + ".edit.raw").unlink()
    print("%.2f s" % (len(jobs) * step / FPS))
