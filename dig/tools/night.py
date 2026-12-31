# night.py <rendered.png> <out.png>: what a cheap camera makes of it that sees in the dark
import sys

import cv2
import numpy as np


def night(a, seed=1, grain=1.0):
    """a: blue, green, red from 0 to 1; one row of the sensor is as high as four of the picture's."""
    high, wide = a.shape[:2]
    g = a @ np.array([.20, .45, .35])
    small = cv2.resize(g, (wide * 9 // 32, high * 9 // 32), interpolation=cv2.INTER_AREA) if wide > 400 else g
    h, w = small.shape
    glow = cv2.GaussianBlur(np.clip(small - .62, 0, 1), (0, 0), w / 60)
    small = small + 1.1 * glow
    y, x = np.mgrid[0:h, 0:w]
    r = np.hypot((x / w - .52) * 1.15, (y / h - .53) * 1.25)
    small = small * np.clip(1.22 - 1.25 * r ** 1.7, .12, 1.2)
    small = np.clip(small, 0, 1.2)
    small = .035 + .93 * np.clip(small * 1.32 - .05, 0, 1) ** 1.12
    noise = np.random.default_rng(seed).normal(0, 1, (h, w))
    noise = .7 * noise + .6 * cv2.GaussianBlur(np.random.default_rng(seed + 999).normal(0, 1, (h, w)), (0, 0), 1.1) * 2
    small = small + grain * .021 * noise
    soft = cv2.GaussianBlur(small, (0, 0), .7)
    sharp = small + .5 * (soft - cv2.GaussianBlur(soft, (0, 0), 1.6))
    out = np.clip(np.stack([sharp * .955, sharp * 1.0, sharp * .965], -1), 0, 1)
    bad = cv2.imdecode(cv2.imencode(".jpg", (out * 255).astype(np.uint8), [cv2.IMWRITE_JPEG_QUALITY, 46])[1], 1)
    return cv2.resize(bad, (wide, high), interpolation=cv2.INTER_CUBIC).astype(np.float32) / 255


if __name__ == "__main__":
    a = cv2.imread(sys.argv[1]).astype(np.float32) / 255
    cv2.imwrite(sys.argv[2], (np.clip(night(a), 0, 1) * 255).astype(np.uint8))
