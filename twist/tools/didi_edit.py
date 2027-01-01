"""didi_edit.py <folder of the takes> <folder of didi_voice.py> <assets> <out.mp4>: "All of them": puts the takes together, brightens them, writes the words when they are said, and adds the voice and the sounds of the game.

<assets>: the game's own assets (indexes, objects), only read for its sounds. Without music: that is added later."""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H, R = 60, 1080, 1920, 48000
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
FILM, VOICE, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4]
# take, from which second of it, how long
TAKES = [("d_rage", 0, 1.95), ("d_all", 0, 3.95), ("d_crowd", 0, 1.75), ("d_gift", 0, 3.3), ("d_street", .15, 4.55), ("d_near", .4, 3.55)]
START, _t = {}, 0
for _n, _f, _l in TAKES:
    START[_n] = _t
    _t += _l
LONG = _t
A, C = START["d_all"], START["d_crowd"]
SAID = [("world", .1), ("cow", A + .15), ("pig", A + 1.2), ("villager", A + 1.95), ("golem", A + 2.85), ("all", C + .1)]
WORDS = [(.1, "What the hell"), (.48, "is going on"), (1.08, "with my world?!"), (1.9, ""),
         (A + .15, "The cows"), (A + 1.0, ""), (A + 1.2, "The pigs"), (A + 1.88, ""), (A + 1.95, "The villagers"), (A + 2.75, ""), (A + 2.85, "Even the"), (A + 3.07, "iron golem?!"), (A + 3.95, ""),
         (C + .1, "They ALL"), (C + .42, "turned into"), (C + .94, "DIDDY!"), (C + 1.7, "")]
Y = 1430


def text(words, size, edge):
    font = ImageFont.truetype(BOLD, size)
    box = font.getbbox(words, stroke_width=edge)
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), words, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


DRAWN = {w: text(w, 104, 12) for _, w in WORDS if w}
MARK = text("@Minefoot", 40, 3)
CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 37, 122, 203, 238, 255]).astype(np.uint8)


def put(im, t, y, scale=1.0, strong=1.0):
    if scale != 1:
        t = cv2.resize(t, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = t.shape[:2]
    x0, y0 = (W - w) // 2, y - h // 2
    a = t[..., 3:] / 255 * strong
    im[y0:y0 + h, x0:x0 + w] = im[y0:y0 + h, x0:x0 + w] * (1 - a) + t[..., 2::-1] * a


def picture(job):
    file, k = job
    t = k / FPS
    im = cv2.LUT(cv2.imread(str(file)), CURVE).astype(np.float32)
    grey = im.mean(2, keepdims=True)
    im = np.clip(grey + (im - grey) * 1.08, 0, 255)
    now = [w for w in WORDS if w[0] <= t + 1e-6]
    if now and now[-1][1]:
        put(im, DRAWN[now[-1][1]], Y, np.interp(round((t - now[-1][0]) * FPS), [0, 3, 6], [.8, 1.1, 1]))
    put(im, MARK, 1600, 1, .8)
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


def read(f):
    return np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", str(f), "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32).reshape(-1, 2)


@lru_cache(None)
def game(name):
    h = json.loads(sorted((ASSETS / "indexes").glob("*.json"))[-1].read_text())["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    return read(ASSETS / "objects" / h[:2] / h)


def sound(wav):
    x = np.zeros((round(LONG * R), 2), np.float32)

    def lay(a, at, loud, fast=1.0, side=0.0):
        if fast != 1:
            m = int(len(a) / fast)
            a = np.stack([np.interp(np.arange(m) * fast, np.arange(len(a)), a[:, c]) for c in (0, 1)], 1)
        i = round(at * R)
        a = a[:len(x) - i] * loud * np.array([1 - .6 * max(0, side), 1 + .6 * min(0, side)], np.float32)
        x[i:i + len(a)] += a

    for take, first, long_ in TAKES:  # what was heard there, by how near it was
        for line in (FILM / take / "notes.tsv").read_text().splitlines():
            w = line.split("\t")
            if w[1] != "sound" or "trial_spawner" in w[2]:
                continue
            at = int(w[0]) / FPS - first
            if int(w[0]) > 0 and 0 <= at < long_ and float(w[4]) > .01:
                lay(game(w[3].split(":")[1]), START[take] + at, float(w[4]) * (5 if "step" in w[2] and "golem" not in w[2] else .8 if take in ("d_rage", "d_all", "d_crowd") else 2.4), float(w[5]), float(w[6]))
    for name, at in SAID:
        lay(read(VOICE / f"{name}.wav"), at, 1.0)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "alimiter=limit=.84:attack=2:release=60:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=(x * 1.25).tobytes(), check=True)


if __name__ == "__main__":
    files = []
    for name, first, long_ in TAKES:
        own = [FILM / name / ("%05d.png" % (round(first * FPS) + i)) for i in range(round(long_ * FPS))]
        assert all(f.exists() for f in own), name
        files += own
    wav = OUT + ".wav"
    sound(wav)
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", wav, "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "256k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, [(f, k) for k, f in enumerate(files)], 4):
            out.stdin.write(b)
    out.stdin.close()
    assert out.wait() == 0
    Path(wav).unlink()
    print("%.2f s" % (len(files) / FPS))
