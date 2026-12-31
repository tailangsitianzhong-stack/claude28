"""town_edit.py <folder of the take> <out.mp4>: "In this town": grades the pictures and writes the words on them, each when it is said."""
import subprocess, sys
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H = 60, 1080, 1920
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
WORDS = [(0, "In this town"), (.78, "you can see"), (1.32, "where"), (1.6, "everyone"), (2.05, "is looking"), (2.95, "")]


def text(words, size, edge):
    font = ImageFont.truetype(BOLD, size)
    box = font.getbbox(words, stroke_width=edge)
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), words, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


SAID = {w: text(w, 104, 12) for _, w in WORDS if w}
MARK = text("@Minefoot", 40, 3)
CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 36, 124, 208, 242, 255]).astype(np.uint8)


def put(im, t, y, scale=1.0, strong=1.0):
    if scale != 1:
        t = cv2.resize(t, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = t.shape[:2]
    x0, y0 = (W - w) // 2, y - h // 2
    a = t[..., 3:] / 255 * strong
    im[y0:y0 + h, x0:x0 + w] = im[y0:y0 + h, x0:x0 + w] * (1 - a) + t[..., 2::-1] * a


def picture(job):
    file, k = job
    im = cv2.LUT(cv2.imread(str(file)), CURVE).astype(np.float32)
    grey = im.mean(2, keepdims=True)
    im = np.clip(grey + (im - grey) * 1.1, 0, 255)
    t = k / FPS
    since, word = [w for w in WORDS if w[0] <= t + 1e-6][-1]
    if word:
        n = round((t - since) * FPS)
        put(im, SAID[word], 1000 if t < 1.32 else 860, 1 if k == n else np.interp(n, [0, 3, 6], [.8, 1.1, 1]))
    put(im, MARK, 1500, 1, .8)
    return im.astype(np.uint8).tobytes()


if __name__ == "__main__":
    files = sorted(Path(sys.argv[1]).glob("[0-9]*.png"))
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", sys.argv[2]], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, [(f, k) for k, f in enumerate(files)], 4):
            out.stdin.write(b)
    out.stdin.close()
    sys.exit(out.wait())
