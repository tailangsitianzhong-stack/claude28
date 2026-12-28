"""Draws Gale, who is faster than everything: the suit, the lines of it that glow, and the face at rest.

    python3 race/tools/draw_gale.py

The left half is laid out as any player skin; hair, goggles and scarf are to the right of it."""
import os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '../src/client/resources/assets/fastest/textures/entity')
NAVY, DEEP, STEEL = (34, 48, 84), (22, 31, 58), (58, 76, 118)
MINT, ORANGE, RUST = (112, 245, 205), (240, 138, 42), (196, 96, 26)
SILVER, ASH = (222, 228, 238), (170, 180, 198)
SKIN, BLUSH, CHAR = (226, 176, 134), (206, 150, 112), (40, 42, 52)
random.seed(7)
skin, glow = Image.new('RGBA', (128, 64)), Image.new('RGBA', (128, 64))


def faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'under': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


def dot(at, x, y, color, shines=False, rough=5):
    fx, fy, w, h = at
    if 0 <= x < w and 0 <= y < h:
        n = random.randint(-rough, rough)
        skin.putpixel((fx + x, fy + y), tuple(max(0, min(255, c + n)) for c in color) + (255,))
        glow.putpixel((fx + x, fy + y), color + (255,) if shines else (0, 0, 0, 0))


def fill(at, color, rough=5, rows=None):
    for y in range(at[3]) if rows is None else rows:
        for x in range(at[2]):
            dot(at, x, y, color, rough=rough)


SIDES = ('right', 'front', 'left', 'back')

# --- the head: a face, with the hair combed back by the wind
head = faces(0, 0, 8, 8, 8)
for name, at in head.items():
    fill(at, SILVER if name in ('top', 'back') else SKIN, 7)
for name in ('right', 'left'):
    for y in range(8):
        for x in range(8):
            back = 7 - x if name == 'right' else x  # how far from the face
            if y < 2 or back > 3 and y < 7 or back == 3 and y < 5:
                dot(head[name], x, y, ASH if y > 5 or back == 3 else SILVER, rough=5)
front = head['front']
for x in range(8):
    dot(front, x, 0, SILVER)
    if x in (0, 1, 6, 7):
        dot(front, x, 1, SILVER if x in (0, 7) else ASH)
for x in (1, 5):  # brows, eyes
    for i in range(2):
        dot(front, x + i, 3, ASH, rough=2)
for x, c in ((1, (245, 245, 245)), (2, (42, 140, 128)), (5, (42, 140, 128)), (6, (245, 245, 245))):
    dot(front, x, 4, c, rough=0)
for x in (3, 4):
    dot(front, x, 5, BLUSH, rough=2)
    dot(front, x, 6, (158, 92, 78), rough=2)
fill(head['under'], BLUSH)

# --- the body
body = faces(16, 16, 8, 12, 4)
for at in body.values():
    fill(at, NAVY)
for name in SIDES:
    for y in (10, 11):
        for x in range(body[name][2]):
            dot(body[name], x, y, DEEP)
    for x in range(body[name][2]):
        dot(body[name], x, 9, ORANGE if name == 'front' and x in (3, 4) else CHAR, rough=3)
# two gusts, slantwise from one shoulder to the other side of the belt
for y in range(1, 9):
    dot(body['front'], 7 - y * 6 // 9, y, MINT, True, 0)
    if y < 6:
        dot(body['front'], 4 - y * 6 // 9, y, MINT, True, 0)
    if y > 4:
        dot(body['front'], 9 - y * 6 // 9, y, STEEL)
for name in ('right', 'left'):
    for y in range(9):
        dot(body[name], 1, y, STEEL)
        dot(body[name], 2, y, DEEP)
for y in range(1, 9):
    dot(body['back'], 3 - (y > 4), y, MINT, True, 0)
    dot(body['back'], 4 + (y > 4), y, MINT, True, 0)

# --- arms and legs
for u, v, outside in ((40, 16, 'right'), (32, 48, 'left')):
    arm = faces(u, v, 4, 12, 4)
    for at in arm.values():
        fill(at, NAVY)
    fill(arm['top'], STEEL)
    fill(arm['under'], CHAR)
    for name in SIDES:
        fill(arm[name], STEEL, rows=(0,))
        fill(arm[name], CHAR, rows=(9, 10, 11))
        for x in range(4):
            dot(arm[name], x, 8, ORANGE, rough=6)
    for y in range(1, 8):
        dot(arm[outside], 1 + (y > 3), y, MINT, True, 0)
for u, v, outside in ((0, 16, 'right'), (16, 48, 'left')):
    leg = faces(u, v, 4, 12, 4)
    for at in leg.values():
        fill(at, DEEP)
    fill(leg['under'], MINT, 0)
    for name in SIDES:
        fill(leg[name], NAVY, rows=range(0, 6))
        fill(leg[name], CHAR, rows=(8, 9, 10))
        for x in range(4):
            dot(leg[name], x, 7, ORANGE, rough=6)
            dot(leg[name], x, 11, MINT, True, 0)
    for y in range(0, 7):
        dot(leg[outside], 2 - (y > 3), y, MINT, True, 0)

# hands and feet are parts of their own, with an end of their own; they lie where a player has sleeves
for u, v, to, tv, end in ((40, 16, 40, 32, CHAR), (32, 48, 48, 48, CHAR), (0, 16, 0, 32, MINT), (16, 48, 0, 48, MINT)):
    whole, half = faces(u, v, 4, 12, 4), faces(to, tv, 4, 6, 4)
    for name in SIDES:
        x, y, w, h = whole[name]
        for picture in (skin, glow):
            picture.paste(picture.crop((x, y + 6, x + w, y + 12)), half[name][:2])
    fill(half['top'], DEEP)
    for y in range(4):
        for x in range(4):
            dot(half['under'], x, y, end, end == MINT, 2)
            dot(whole['under'], x, y, DEEP)

# --- what no player has
for at in faces(64, 0, 9, 2, 9).values():  # the strap of the goggles
    fill(at, CHAR, 3)
for name in ('top', 'under'):  # nothing between the strap and the head
    x, y, w, h = faces(64, 0, 9, 2, 9)[name]
    skin.paste((0, 0, 0, 0), (x, y, x + w, y + h))
lens = faces(104, 0, 4, 3, 1)
for at in lens.values():
    fill(at, ORANGE, 4)
for x in (1, 2):
    dot(lens['front'], x, 1, (150, 255, 226) if x == 1 else MINT, True, 0)
for u, v, w, h, d in ((64, 40, 3, 3, 10), (100, 12, 2, 2, 6), (100, 20, 3, 2, 6)):  # locks, darker at the root and below
    for name, at in faces(u, v, w, h, d).items():
        for y in range(at[3]):
            for x in range(at[2]):
                back = y if name in ('top', 'under') else d - 1 - x if name == 'right' else x if name == 'left' else 0
                back = d - 1 - back if name == 'top' else back
                light = 0.55 + 0.45 * back / d if name != 'under' else 0.2
                light -= 0.25 if name in ('right', 'left') and y == h - 1 else 0
                dot(at, x, y, tuple(int(a + (b - a) * max(0, light)) for a, b in zip(ASH, SILVER)), rough=5)
for name, at in faces(64, 24, 9, 2, 5).items():
    for y in range(at[3]):
        for x in range(at[2]):
            dot(at, x, y, RUST if (x + y) % 4 == 0 else ORANGE, rough=6)
for name, at in faces(64, 32, 3, 4, 1).items():
    for y in range(at[3]):
        for x in range(at[2]):
            dot(at, x, y, RUST if name in ('right', 'left') or x == 1 and y % 2 else ORANGE, rough=6)

os.makedirs(OUT, exist_ok=True)
skin.save(OUT + '/gale.png')
glow.save(OUT + '/gale_glow.png')
rest = skin.copy()  # the eyes closed: a lash, and nothing above it
for x in (1, 2, 5, 6):
    rest.putpixel((front[0] + x, front[1] + 4), (96, 66, 58, 255))
for x, y, c in ((2, 5, (158, 92, 78)), (5, 5, (158, 92, 78)), (3, 5, BLUSH), (4, 5, BLUSH)):  # and content
    rest.putpixel((front[0] + x, front[1] + y), c + (255,))
rest.save(OUT + '/gale_rest.png')
