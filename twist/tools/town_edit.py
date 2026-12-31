"""town_edit.py <folder of the takes> <folder of town.py> <out.mp4>: "In this town": puts the takes together, grades them and writes the words on them, each when it is said."""
import subprocess, sys
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H = 60, 1080, 1920
BOLD = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf"
TAKES = [("t_open", 3.1), ("t_test", 2.7), ("t_date", 2.7), ("t_press", 4.2), ("t_sheep", 5.4)]
ASKED = 8.5  # the interview begins
SEEN = 12.7 + 1.95  # the sheep comes into the picture
# when, what, how high; nothing is written over a face
WORDS = [(0, "In this town", 1000), (.78, "you can see", 1000), (1.32, "where", 860), (1.6, "everyone", 860), (2.05, "is looking", 860), (2.95, "", 0),
         (3.1, "So nobody", 1420), (3.62, "can cheat", 1420), (4.12, "on a test", 1420), (5.6, "", 0),
         (5.8, "Boyfriends", 1440), (6.45, "are never", 1440), (6.9, "safe", 1440), (8.3, "", 0),
         (8.6, "And in interviews", 1062), (9.55, "everyone knows", 1062), (10.3, "what you're", 1062), (10.75, "really looking at", 1062), (12.35, "", 0),
         (12.7, "But the one", 1440), (13.2, "everyone looks at", 1440), (13.9, "the most", 1440), (SEEN, "is the town's", 1490), (SEEN + .6, "SHEEP", 1480), (SEEN + 1.7, "", 0)]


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


# ---- the interview: one sees it as the machine does that follows their eyes

YELLOW, RED, CYAN, INK = (40, 214, 255), (66, 48, 255), (232, 224, 64), (14, 11, 6)
HUES = [YELLOW, RED, CYAN]
SAYS = ["TRACKING", "TARGET LOCKED", "LOOKING AWAY"]
TOP, HIGH = 250, 870  # where the hall is in the picture
CAMERA = np.array([-.25, 171.75, -35.0]), np.array([-.25, 171.08, -40.0]), 36.5  # like in Town.java
BEFORE = 15
LAMPS = 1.42, 1.13, 1.04  # the lamps of the game are yellow


def eyes(folder):
    """For each of the two, step by step: how they look (0 looks, 1 has found, 2 looks away), and at which point."""
    out = {}
    for line in open(Path(folder) / "t_press.tsv"):
        w = line.rstrip("\n").split("\t")
        if w[0] in ("ten", "seven"):
            out[w[0]] = np.array([[float(v) for v in step.split()[6:]] for step in w[4:]])
    return out


def on_screen(p):
    at, to, lens = CAMERA
    front = (to - at) / np.linalg.norm(to - at)
    right = np.cross(front, [0, 1, 0]) / np.linalg.norm(np.cross(front, [0, 1, 0]))
    d, k = p - at, HIGH / 2 / np.tan(np.radians(lens / 2))
    return W / 2 + k * (d @ right) / (d @ front), TOP + HIGH / 2 - k * (d @ np.cross(right, front)) / (d @ front)


def corners(im, x0, y0, x1, y1, long_, colour, wide):
    for x, sx in ((x0, 1), (x1, -1)):
        for y, sy in ((y0, 1), (y1, -1)):
            cv2.line(im, (int(x), int(y)), (int(x + sx * long_), int(y)), colour, wide, cv2.LINE_AA)
            cv2.line(im, (int(x), int(y)), (int(x), int(y + sy * long_)), colour, wide, cv2.LINE_AA)


def cross(im, x, y, r, colour, wide):
    q = lambda v: int(round(v * 16))
    cv2.circle(im, (q(x), q(y)), q(r), colour, wide, cv2.LINE_AA, 4)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        cv2.line(im, (q(x + dx * r * .55), q(y + dy * r * .55)), (q(x + dx * r * 1.25), q(y + dy * r * 1.25)), colour, wide, cv2.LINE_AA, 4)


FONTS = {}


def label(im, words, x, y, size, colour, font=BOLD, right=False):
    """y: the middle of its capitals."""
    f = FONTS.setdefault((font, size), ImageFont.truetype(font, size))
    box = f.getbbox(words, anchor="ls")
    t = Image.new("L", (box[2] + 4, size * 2))
    ImageDraw.Draw(t).text((0, int(size * 1.4)), words, font=f, fill=255, anchor="ls")
    a = np.array(t).astype(np.float32)[..., None] / 255
    y0, x0 = int(y + size * .36 - int(size * 1.4)), int(x - (box[2] if right else 0))
    im[y0:y0 + a.shape[0], x0:x0 + a.shape[1]] = im[y0:y0 + a.shape[0], x0:x0 + a.shape[1]] * (1 - a) + np.array(colour, np.float32) * a


def interview(folder, plan, k):
    im = np.empty((H, W, 3), np.float32)
    im[:] = INK
    hall = graded(Path(folder) / "t_press" / f"{k:05d}.png", LAMPS)
    y = np.arange(HIGH)[:, None, None] / HIGH
    dark = np.interp(y, [0, .1, .34, .86, 1], [0, .5, 1, 1, 0]).astype(np.float32)  # the hall fades into the black
    im[TOP:TOP + HIGH] = hall * dark + im[TOP:TOP + HIGH] * (1 - dark)
    i, part = BEFORE + k // 3, (k % 3) / 3
    how, spot, since, locks = {}, {}, {}, {}
    for who, rows in plan.items():
        state = rows[:, 0].astype(int)
        how[who] = state[i + 1]
        spot[who] = on_screen(rows[i, 1:] * (1 - part) + rows[i + 1, 1:] * part)
        first = i + 1
        while first > BEFORE and state[first - 1] == state[first]:
            first -= 1
        since[who] = max(0, k - 3 * (first - 1 - BEFORE))
        locks[who] = int(((state[BEFORE + 1:i + 2] == 1) & (state[BEFORE:i + 1] != 1)).sum())
    met = all(how[w] == 2 and np.hypot(*(np.array(spot["ten"]) - spot["seven"])) < 3 for w in how)  # and in the end each other
    corners(im, 44, TOP + 14, W - 44, TOP + HIGH - 14, 34, (150, 150, 140), 4)
    for who in how:
        x, y = spot[who]
        if TOP + 20 < y < TOP + HIGH - 20 and not met:
            c = HUES[how[who]]
            cross(im, x, y, 21 if how[who] == 1 else 15, c, 4 if how[who] == 1 else 3)
            if how[who] == 1:
                r = np.interp(since[who], [0, 7], [120, 56])
                corners(im, x - r, y - r, x + r, y + r, 24, c, 6)
    hot = any(h == 1 for h in how.values())
    c = RED if hot or met else CYAN
    cross(im, 78, 178, 25, c, 5)
    label(im, "EYE CONTACT" if met else "TARGET LOCKED" if hot else "SCANNING", 124, 178, 54, c)
    for who, name, x0 in (("ten", "No. 10", 44), ("seven", "No. 7", 552)):
        x1, y0, y1, h = x0 + 484, 1206, 1572, how[who]
        c = RED if met else HUES[h]
        label(im, name, x0 + 4, 1170, 44, (245, 245, 245))
        label(im, f"LOCKS {locks[who]:02d}", x1 - 2, 1172, 28, c, MONO, True)
        near = graded(Path(folder) / ("t_press_10" if who == "ten" else "t_press_7") / f"{k:05d}.png", LAMPS)[30:30 + 794, 15:15 + 1050]
        near = cv2.resize(near, (x1 - x0, y1 - y0), interpolation=cv2.INTER_AREA)
        if h == 1 or met:
            near = near * np.array([.72, .72, 1], np.float32) + np.array([18, 10, 62], np.float32)
        im[y0:y1, x0:x1] = np.clip(near, 0, 255)
        mx, my = (x0 + x1) / 2, y0 + (y1 - y0) * .42
        corners(im, x0, y0, x1, y1, 44, c, 8)
        if h == 1 or met:
            cv2.circle(im, (int(mx), int(my)), int(np.interp(since[who], [0, 8], [150, 96])), c, 4, cv2.LINE_AA)
        else:
            corners(im, mx - 130, my - 78, mx + 130, my + 78, 24, c, 4)
        if h == 0:  # it is searching
            y = int(y0 + (y1 - y0) * (.5 - .5 * np.cos(k / 14)))
            cv2.line(im, (x0, y), (x1, y), c, 3)
        if h == 1 or met:
            im[y1 + 6:y1 + 72, x0:x1] = c
        ink = (255, 255, 255) if h == 1 or met else c
        label(im, "EYE CONTACT" if met else SAYS[h], x0 + 18, y1 + 39, 36, ink)
        cross(im, x1 - 38, y1 + 39, 17, ink, 3)
    return im


def picture(job):
    file, k = job
    t = k / FPS
    im = interview(sys.argv[1], PLAN, round((t - ASKED) * FPS)) if file.parent.name == "t_press" else graded(file)
    p = (t - SEEN) * FPS
    if -1e-3 <= p < 9:  # it jumps at one
        z = 1 + .16 * (1 - p / 9) ** 2
        im = cv2.warpAffine(im, np.float32([[z, 0, (1 - z) * W / 2], [0, z, (1 - z) * H * .47]]), (W, H), flags=cv2.INTER_LINEAR)
        im += (255 - im) * max(0, .55 * (1 - p / 4))
    since, word, y = [w for w in WORDS if w[0] <= t + 1e-6][-1]
    if word:
        n = round((t - since) * FPS)
        put(im, SAID[word], y, 1 if t < .5 else np.interp(n, [0, 3, 6], [.8, 1.1, 1]))
    put(im, MARK, 1690 if file.parent.name == "t_press" else 1600, 1, .8)
    return np.clip(im, 0, 255).astype(np.uint8).tobytes()


PLAN = eyes(sys.argv[2]) if len(sys.argv) > 2 else None

if __name__ == "__main__":
    files = []
    for name, long_ in TAKES:
        own = sorted((Path(sys.argv[1]) / name).glob("[0-9]*.png"))[:round(long_ * FPS)]
        assert len(own) == round(long_ * FPS), (name, len(own))
        files += own
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", sys.argv[3]], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(picture, [(f, k) for k, f in enumerate(files)], 4):
            out.stdin.write(b)
    out.stdin.close()
    sys.exit(out.wait())
