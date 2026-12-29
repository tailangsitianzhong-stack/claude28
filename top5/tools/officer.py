#!/usr/bin/env python3
"""Paints the uniform of the officers: shirt, vest, belt, trousers, boots. The head is a villager's, from the game itself.

Boxes as BoneModel has them when it is broad: chest 16,16  hips 16,32  arms 40,16 and 40,32  legs 0,16 and 0,32."""
import pathlib
import random
from PIL import Image

random.seed(5)
im = Image.new('RGBA', (64, 64))
SHIRT, VEST, BELT, TROUSERS, BOOTS, SKIN = (214, 218, 205), (122, 96, 48), (40, 34, 30), (112, 88, 44), (34, 29, 26), (189, 139, 114)


def fill(x, y, w, h, color, rough=7):
    for i in range(x, x + w):
        for k in range(y, y + h):
            n = random.randint(-rough, rough)
            im.putpixel((i, k), tuple(max(0, min(255, c + n)) for c in color) + (255,))


# chest: front is 20..28, back 32..40, rows 20..28
fill(20, 16, 16, 4, VEST)
fill(16, 20, 24, 8, VEST)
fill(16, 20, 4, 3, SHIRT)
fill(28, 20, 4, 3, SHIRT)
fill(23, 20, 2, 3, SHIRT)  # collar
fill(24, 23, 1, 5, tuple(c - 26 for c in VEST), 3)  # it opens there
fill(21, 23, 1, 1, (222, 186, 74), 3)  # badge
fill(26, 24, 2, 2, tuple(c - 20 for c in VEST), 3)
fill(33, 21, 6, 2, (206, 204, 180), 4)
# hips
fill(20, 32, 16, 4, TROUSERS)
fill(16, 36, 24, 4, TROUSERS)
fill(16, 36, 24, 1, BELT, 4)
fill(23, 36, 2, 1, (196, 176, 120), 4)
# arms: sleeve, then the hand
for v, colors in ((16, [SHIRT] * 6), (32, [SHIRT] * 2 + [SKIN] * 4)):
    fill(44, v, 8, 4, colors[-1])
    for i, color in enumerate(colors):
        fill(40, v + 4 + i, 16, 1, color)
fill(44, 16, 4, 4, SHIRT)
fill(44, 32, 4, 4, SHIRT)
# legs, then the boots
fill(4, 16, 8, 4, TROUSERS)
fill(0, 20, 16, 6, TROUSERS)
fill(4, 32, 8, 4, BOOTS)
fill(0, 36, 16, 3, TROUSERS)
fill(0, 39, 16, 3, BOOTS)
im.save(pathlib.Path(__file__).parent.parent / 'src/main/resources/assets/topfive/textures/entity/officer.png')
