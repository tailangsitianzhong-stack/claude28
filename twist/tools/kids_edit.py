"""kids_edit.py <picture> <font> <out.mp4> [beats a minute]: what comes before the drop: a sweet picture, and on the beat the words "Minecraft is for kids". No sound: the track is laid under it."""
import subprocess, sys
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS, W, H = 60, 1080, 1920
BEAT = 60 / float((sys.argv[4:5] or [118])[0])
COMES, LONG = 4 * BEAT, 12 * BEAT  # the words, the cut
CURVE = np.interp(np.arange(256), [0, 30, 90, 150, 200, 255], [0, 34, 122, 200, 238, 255]).astype(np.uint8)


def said(words, size, y):
    im = Image.new("L", (W * 2, H * 2))
    ImageDraw.Draw(im).text((W, y * 2), words, 255, ImageFont.truetype(sys.argv[2], size * 2), "mm")
    m = np.asarray(im.resize((W, H), Image.BOX), np.float32) / 255
    soft = cv2.GaussianBlur(m, (0, 0), 3) * .55 + cv2.GaussianBlur(m, (0, 0), 14) * .45
    return m[..., None], np.clip(np.roll(soft, 3, 0) * 1.1, 0, .75)[..., None]


def main():
    im = cv2.LUT(cv2.imread(sys.argv[1]), CURVE).astype(np.float32)
    grey = im.mean(2, keepdims=True)
    im = np.clip(grey + (im - grey) * 1.18, 0, 255)
    h, w = im.shape[:2]
    words, shade = said("Minecraft is for kids", 92, 560)
    mark, under = said("@Minefoot", 38, 1600)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "16", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", sys.argv[3]], stdin=subprocess.PIPE)
    for k in range(round(LONG * FPS)):
        t = k / FPS
        z = W / w * (1 + .10 * t / LONG)  # slowly nearer
        a = cv2.warpAffine(im, np.float32([[z, 0, W / 2 - z * w / 2], [0, z, H * .58 - z * h * .58]]), (W, H), flags=cv2.INTER_AREA if z < .9 else cv2.INTER_LINEAR)
        p = min(max((t - COMES) / .12, 0), 1)
        a = a * (1 - shade * p) * (1 - under * .6)
        a = a * (1 - words * p) + 255 * words * p
        a = a * (1 - mark * .8) + 255 * mark * .8
        out.stdin.write(np.clip(a + .5, 0, 255).astype(np.uint8).tobytes())
    out.stdin.close()
    sys.exit(out.wait())


if __name__ == "__main__":
    main()
