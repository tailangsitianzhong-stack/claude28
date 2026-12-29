#!/usr/bin/env python3
"""Draws the wood, the board and the stuff the chessmen are of: textures/entity/chess.png."""
import os

import numpy as np
from PIL import Image

rng = np.random.default_rng(4)
sheet = np.zeros((128, 128, 4), np.uint8)
sheet[..., 3] = 255


def fill(x, y, w, h, color, rough, grain=0.0):
    n = rng.normal(0, rough, (h, w))
    if grain:
        n += np.repeat(rng.normal(0, grain, (h, 1)), w, 1)
    sheet[y:y + h, x:x + w, :3] = np.clip(np.array(color)[None, None] * (1 + n[..., None]), 0, 255)


# the table: planks four texels wide
fill(0, 0, 54, 62, (104, 72, 44), 0.035, 0.05)
for x in range(0, 54):
    for y in range(0, 62):
        if x % 8 == 7:
            sheet[y, x, :3] = sheet[y, x, :3] * 0.72
        elif (y + (x // 8) * 13) % 23 == 0:
            sheet[y, x, :3] = sheet[y, x, :3] * 0.78
# the board: a rim of two, squares of four; the one in the near right corner is light
fill(56, 0, 38, 38, (70, 45, 30), 0.04)
for row in range(8):
    for line in range(8):
        light = (row + line) % 2 == 1
        fill(56 + 2 + row * 4, 2 + line * 4, 4, 4, (214, 186, 140) if light else (120, 78, 50), 0.025)
fill(0, 64, 22, 40, (233, 226, 208), 0.022)
fill(24, 64, 22, 40, (52, 47, 58), 0.05)
fill(48, 64, 22, 40, (226, 176, 58), 0.05)
out = os.path.join(os.path.dirname(__file__), "../src/main/resources/assets/checkmate/textures/entity/chess.png")
Image.fromarray(sheet).save(out, optimize=True)
