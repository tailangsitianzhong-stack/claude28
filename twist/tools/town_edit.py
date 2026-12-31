"""town_edit.py <folder of the takes> <voice of town_voice.py> <out.mp4>: "In this town": puts the takes together, grades them, writes the words on them, each when it is said, and adds the voice."""
import subprocess, sys
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H = 60, 1080, 1920
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
TAKES = [("t_open", 3.1), ("t_test", 2.7), ("t_date", 2.7), ("t_press", 4.2), ("t_sheep", 5.4)]
SEEN = 12.7 + 1.95  # the sheep comes into the picture
# when, what, how high; nothing is written over a face
WORDS = [(0, "In this town", 1000), (.74, "you can see", 1000), (1.05, "where everyone", 640), (1.47, "is looking", 640), (2.6, "", 0),
         (3.22, "So nobody", 1420), (3.57, "can cheat", 1420), (4, "on a test", 1420), (5.2, "", 0),
         (5.92, "Boyfriends", 1440), (6.29, "are never", 1440), (6.56, "safe", 1440), (7.7, "", 0),
         (8.62, "And in interviews", 1590), (9.49, "everyone knows", 1590), (9.95, "what you're", 1590), (10.29, "really looking at", 1590), (11.8, "", 0),
         (12.8, "But the one", 1440), (13.13, "everyone looks at", 1440), (13.83, "the most", 1440), (SEEN, "is the town's", 1490), (15.2, "SHEEP", 1480), (SEEN + 1.7, "", 0)]
LAMPS = 1.42, 1.13, 1.04  # the lamps of the hall are yellow


def text(words, size, edge):
    font = ImageFont.truetype(BOLD, size)
    box = font.getbbox(words, stroke_width=edge)
    im = Image.new("RGBA", (box[2] - box[0] + 4, box[3] - box[1] + 4))
    ImageDraw.Draw(im).text((2 - box[0], 2 - box[1]), words, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im).astype(np.float32)


SAID = {w: text(w, 170 if w == "SHEEP" else 104, 15 if w == "SHEEP" else 12) for _, w, _ in WORDS if w}
MARK = text("@Minefoot", 40, 3)
CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 36, 124, 208, 242, 255]).astype(np.uint8)


def put(im, t, y, scale=1.0, strong=1.0):
    if scale != 1:
        t = cv2.resize(t, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = t.shape[:2]
    x0, y0 = (W - w) // 2, y - h // 2
    a = t[..., 3:] / 255 * strong
    im[y0:y0 + h, x0:x0 + w] = im[y0:y0 + h, x0:x0 + w] * (1 - a) + t[..., 2::-1] * a


def graded(file, light=1.0):
    im = cv2.LUT(cv2.imread(str(file)), CURVE).astype(np.float32) * np.array(light, np.float32)
    grey = im.mean(2, keepdims=True)
    return np.clip(grey + (im - grey) * 1.1, 0, 255)


def picture(job):
    file, k = job
    t = k / FPS
    press = file.parent.name == "t_press"
    im = graded(file, LAMPS if press else 1.0)
    p = (t - SEEN) * FPS
    if -1e-3 <= p < 9:  # it jumps at one
        z = 1 + .16 * (1 - p / 9) ** 2
        im = cv2.warpAffine(im, np.float32([[z, 0, (1 - z) * W / 2], [0, z, (1 - z) * H * .47]]), (W, H), flags=cv2.INTER_LINEAR)
        im += (255 - im) * max(0, .55 * (1 - p / 4))
    since, word, y = [w for w in WORDS if w[0] <= t + 1e-6][-1]
    if word:
        n = round((t - since) * FPS)
        put(im, SAID[word], y, 1 if t < .5 else np.interp(n, [0, 3, 6], [.8, 1.1, 1]))
    put(im, MARK, 1700 if press else 1600, 1, .8)
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


if __name__ == "__main__":
    files = []
    for name, long_ in TAKES:
        own = sorted((Path(sys.argv[1]) / name).glob("[0-9]*.png"))[:round(long_ * FPS)]
        assert len(own) == round(long_ * FPS), (name, len(own))
        files += own
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", sys.argv[2], "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "192k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", sys.argv[3]], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, [(f, k) for k, f in enumerate(files)], 4):
            out.stdin.write(b)
    out.stdin.close()
    sys.exit(out.wait())
