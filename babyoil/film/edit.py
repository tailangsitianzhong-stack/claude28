"""edit.py <folder of the take> <assets> <out.mp4> [from] [to]: one take without a cut, a little brighter, with the sounds of the game that were heard.

<assets>: the game's own assets (indexes, objects), only read for its sounds. Without music: that is added later."""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, R = 60, 48000
TAKE, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
FROM, TO = float(sys.argv[4]), float(sys.argv[5])
FILES = [TAKE / f"{k:05d}.png" for k in range(round(FROM * FPS), round(TO * FPS))]
CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 38, 121, 199, 234, 255]).astype(np.uint8)
NOT_HEARD = ("trial_spawner", "toast", "music", "bee.loop")
LOUDER = {"grass.step": 2.5, "slime_block.step": 2.2, "slime_block.break": .75, "metal.place": 1.5, "iron_golem.hurt": 1.3}


def mark():
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Bold.otf", 40)
    box = font.getbbox("@Minefoot", stroke_width=3)
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), "@Minefoot", font=font, fill=(255, 255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


MARK = mark()


def picture(file):
    im = cv2.LUT(cv2.imread(str(file)), CURVE).astype(np.float32)
    grey = im.mean(2, keepdims=True)
    im = grey + (im - grey) * 1.08
    h, w = MARK.shape[:2]
    y, x = round(im.shape[0] * .8), (im.shape[1] - w) // 2
    a = MARK[..., 3:] / 255 * .8
    im[y:y + h, x:x + w] = im[y:y + h, x:x + w] * (1 - a) + MARK[..., 2::-1] * a
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


@lru_cache(None)
def game(name):
    h = json.loads(sorted((ASSETS / "indexes").glob("*.json"))[-1].read_text())["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / h[:2] / h), "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2)


def sound(wav):
    x = np.zeros((round(len(FILES) / FPS * R), 2), np.float32)
    for line in (TAKE / "notes.tsv").read_text().splitlines():
        w = line.split("\t")
        if w[1] != "sound" or any(n in w[2] for n in NOT_HEARD) or float(w[4]) < .01:
            continue
        i = round((int(w[0]) / FPS - FROM) * R)
        if int(w[0]) == 0 or i < 0 or i >= len(x):
            continue
        loud = float(w[4]) * next((v for k, v in LOUDER.items() if k in w[2]), 1)
        a, fast, side = game(w[3].split(":")[1]), float(w[5]), float(w[6])
        m = int(len(a) / fast)
        a = np.stack([np.interp(np.arange(m) * fast, np.arange(len(a)), a[:, c]) for c in (0, 1)], 1)[:len(x) - i]
        x[i:i + len(a)] += a * loud * np.array([1 - .6 * max(0, side), 1 + .6 * min(0, side)])
        print(f"{i / R:5.2f} {w[2]} {loud:.2f}")
    fade = round(.03 * R)
    x[-fade:] *= np.linspace(1, 0, fade)[:, None]
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "volume=3dB,alimiter=limit=.84:attack=2:release=80:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=x.tobytes(), check=True)


if __name__ == "__main__":
    assert all(f.exists() for f in FILES)
    h, w = cv2.imread(str(FILES[0])).shape[:2]
    wav = OUT + ".wav"
    sound(wav)
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{w}x{h}", "-r", str(FPS), "-i", "-", "-i", wav, "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "256k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, FILES, 4):
            out.stdin.write(b)
    out.stdin.close()
    assert out.wait() == 0
    Path(wav).unlink()
    print("%.2f s" % (len(FILES) / FPS))
