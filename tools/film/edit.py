"""edit.py <cut list.json> <folder of takes> <song> <out.mp4> [frame,frame,... out folder]: cuts the filmed scenes to the song.

cut list: {"start": song second of the first picture, "end": ..., "shots": [{"take", "in": song second, "trim": seconds left out, "flash", "punch"}], ...}
"""
import json, subprocess, sys
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

FPS, W, H = 60, 1920, 1080
cut = json.load(open(sys.argv[1])); takes = Path(sys.argv[2])
yy, xx = np.mgrid[:H // 4, :W // 4]
r = np.hypot((xx - W / 8) / (W / 8), (yy - H / 8) / (H / 8))
VIGNETTE = np.asarray(Image.fromarray((np.clip(1 - 0.34 * np.clip(r - 0.35, 0, None) ** 1.7, 0, 1) * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), dtype=np.float32)[..., None] / 255


def blur(small, radius):
    return np.asarray(Image.fromarray((np.clip(small, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius)).resize((W, H), Image.BILINEAR), dtype=np.float32) / 255


def picture(i):
    now = cut["start"] + i / FPS
    shot = None
    for s in cut["shots"]:
        if s["in"] <= now + 1e-6:
            shot = s
    if shot is None:
        return np.zeros((H, W, 3), np.uint8).tobytes()
    t = now - shot["in"]
    n = min(int(round((t + shot.get("trim", 0)) * FPS)), len(list((takes / shot["take"]).glob("*.png"))) - 1)
    im = Image.open(takes / shot["take"] / f"{n:04d}.png").convert("RGB")
    # the picture jumps a little towards the viewer with the beat
    z = 1.0 + shot.get("punch", 0.05) * np.exp(-t * 11)
    for h in shot.get("hits", []):
        if t >= h:
            z += 0.06 * np.exp(-(t - h) * 9)
    if z > 1.001:
        w, h = W / z, H / z
        im = im.resize((W, H), Image.BICUBIC, box=((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2))
    a = np.asarray(im, dtype=np.float32) / 255
    a = np.clip(a * shot.get("light", 1.0), 0, 1)
    # what shines glows
    small = np.asarray(Image.fromarray((a * 255).astype(np.uint8)).resize((W // 4, H // 4), Image.BOX), dtype=np.float32) / 255
    top = small.max(2, keepdims=True)
    shine = small * np.clip((top - 0.58) / 0.42, 0, 1) ** 1.2
    glow = 0.55 * blur(shine, 5) + 0.65 * blur(shine, 20)
    a = 1 - (1 - a) * (1 - np.clip(glow * shot.get("glow", 1.0), 0, 1))
    # deeper shadows, richer colours, cool darkness and warm light
    a = a * a * (3 - 2 * a) * 0.38 + a * 0.62
    grey = (a @ np.array([0.3, 0.59, 0.11], np.float32))[..., None]
    a = grey + (a - grey) * 1.14
    a = a + (1 - grey) ** 3 * np.array([-0.008, 0.0, 0.014], np.float32) + grey ** 2 * np.array([0.018, 0.006, -0.014], np.float32)
    a = a * VIGNETTE
    white = shot.get("flash", 0.35) * np.exp(-t * 16)
    for h in shot.get("hits", []):
        if t >= h:
            white += 0.45 * np.exp(-(t - h) * 12)
    a = a + (1 - a) * min(white, 0.9)
    left = cut["end"] - now
    if left < cut.get("fade", 0):
        a = a * max(0.0, left / cut["fade"])
    return (np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8).tobytes()


if __name__ == "__main__":
    total = int(round((cut["end"] - cut["start"]) * FPS))
    if len(sys.argv) > 5:
        for i in [int(v) for v in sys.argv[5].split(",")]:
            Image.frombytes("RGB", (W, H), picture(i)).save(Path(sys.argv[6]) / f"e{i:04d}.png")
        sys.exit()
    long = cut["end"] - cut["start"]
    out = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
        "-ss", str(cut["start"]), "-t", str(long), "-i", sys.argv[3], "-map", "0:v", "-map", "1:a",
        "-af", f"afade=t=in:d=0.08,afade=t=out:st={long - cut.get('fade_sound', 0.6)}:d={cut.get('fade_sound', 0.6)}",
        "-c:v", "libx264", "-preset", "medium", "-crf", "17", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart", "-shortest", sys.argv[4]], stdin=subprocess.PIPE)
    with Pool(3) as pool:
        for data in pool.imap(picture, range(total), chunksize=4):
            out.stdin.write(data)
    out.stdin.close(); sys.exit(out.wait())
