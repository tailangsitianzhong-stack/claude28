#!/usr/bin/env python3
"""Generates the companion skins (standard 64x64 slim player-skin layout).

Every companion is a girl. Her outfit shows her job, and each job has SKIN_COUNT
looks that vary hair style, hair colour, eye colour and skin tone.

    python3 tools/gen_companion_skins.py            # writes into the mod's assets
    python3 tools/gen_companion_skins.py --template # also writes the UV template into docs/

The textures follow the vanilla player-skin layout (slim / "Alex" arms), so they can be
opened and repainted in any Minecraft skin editor, or replaced with a resource pack at
assets/delversrealm/textures/entity/companion/<job>_<n>.png.
"""
import os
import sys
from dataclasses import dataclass

from PIL import Image, ImageDraw

SKIN_COUNT = 8
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "companions/src/main/resources/assets/delversrealm/textures/entity/companion")

# (u, v, width, height, depth) of every box in the slim player-skin layout.
PARTS = {
    "head": (0, 0, 8, 8, 8), "hat": (32, 0, 8, 8, 8),
    "body": (16, 16, 8, 12, 4), "jacket": (16, 32, 8, 12, 4),
    "rarm": (40, 16, 3, 12, 4), "rsleeve": (40, 32, 3, 12, 4),
    "larm": (32, 48, 3, 12, 4), "lsleeve": (48, 48, 3, 12, 4),
    "rleg": (0, 16, 4, 12, 4), "rpants": (0, 32, 4, 12, 4),
    "lleg": (16, 48, 4, 12, 4), "lpants": (0, 48, 4, 12, 4),
}
BASE_PARTS = ["head", "body", "rarm", "larm", "rleg", "lleg"]


# ---------------------------------------------------------------- colours

def mix(a, b, t):
    return tuple(round(a[i] * (1 - t) + b[i] * t) for i in range(3))


def shade(c, amount):
    """amount < 0 darkens, > 0 lightens."""
    return mix(c, (0, 0, 0), -amount) if amount < 0 else mix(c, (255, 255, 255), amount)


@dataclass(frozen=True)
class Tone:
    base: tuple
    dark: tuple
    light: tuple


def tone(c, dark=0.22, light=0.25):
    return Tone(c, shade(c, -dark), shade(c, light))


SKINS = [tone((255, 226, 205), 0.10), tone((250, 214, 185), 0.10), tone((232, 186, 150), 0.12)]
HAIRS = {
    "brown": tone((120, 78, 50)), "blonde": tone((244, 208, 118), 0.18), "black": tone((52, 46, 66), 0.3, 0.2),
    "silver": tone((222, 222, 236), 0.15, 0.4), "pink": tone((246, 164, 196), 0.18), "red": tone((196, 66, 58)),
    "blue": tone((96, 130, 210)), "chestnut": tone((160, 88, 56)), "mint": tone((128, 206, 186), 0.2),
    "lavender": tone((178, 150, 220), 0.2),
}
EYES = {
    "blue": tone((70, 120, 220)), "green": tone((60, 160, 90)), "amber": tone((210, 140, 40)),
    "purple": tone((140, 80, 200)), "red": tone((200, 50, 60)), "teal": tone((40, 160, 170)),
}
RIBBONS = [(232, 70, 100), (250, 250, 250), (90, 140, 230), (250, 200, 60), (170, 90, 210)]


@dataclass(frozen=True)
class Look:
    hair: str
    style: str  # long / pony / bob
    eyes: str
    skin: int
    ribbon: int


# Eight looks per job, chosen so that each job gets a varied set.
LOOKS = {
    "warrior": [
        Look("red", "pony", "amber", 1, 0), Look("black", "long", "red", 0, 1), Look("blonde", "bob", "blue", 0, 0),
        Look("silver", "long", "purple", 0, 2), Look("brown", "pony", "green", 2, 3), Look("chestnut", "bob", "amber", 1, 4),
        Look("pink", "pony", "teal", 0, 1), Look("blue", "long", "amber", 1, 3),
    ],
    "miner": [
        Look("chestnut", "pony", "green", 1, 3), Look("blonde", "long", "teal", 2, 0), Look("brown", "bob", "amber", 0, 2),
        Look("red", "bob", "green", 0, 1), Look("black", "pony", "blue", 1, 0), Look("mint", "bob", "purple", 0, 3),
        Look("silver", "pony", "red", 2, 4), Look("lavender", "long", "amber", 0, 2),
    ],
    "priest": [
        Look("blonde", "long", "blue", 0, 2), Look("silver", "long", "teal", 0, 1), Look("pink", "bob", "purple", 0, 0),
        Look("lavender", "pony", "blue", 1, 1), Look("brown", "long", "green", 1, 3), Look("black", "bob", "purple", 0, 4),
        Look("mint", "long", "amber", 0, 2), Look("chestnut", "pony", "teal", 2, 0),
    ],
}


# ---------------------------------------------------------------- canvas

def noise(x, y, seed):
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = (h ^ (h >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFF) / 255.0 - 0.5


class Skin:
    def __init__(self, seed):
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.px = self.img.load()
        self.seed = seed

    def put(self, x, y, c, grain=0.0):
        if grain:
            n = noise(x, y, self.seed) * grain
            c = shade(c, n * 2)
        self.px[x, y] = (*c, 255)

    def clear(self, x, y):
        self.px[x, y] = (0, 0, 0, 0)

    # A box's four sides are laid out side by side (right, front, left, back), so they can be
    # treated as one strip that wraps around the part: x runs around it, y runs down it.
    def ring(self, part, x, y, c, grain=0.0):
        u, v, w, h, d = PARTS[part]
        x %= 2 * (w + d)
        if 0 <= y < h:
            self.put(u + x, v + d + y, c, grain)

    def ring_rows(self, part, y0, y1, c, grain=0.0, xs=None):
        u, v, w, h, d = PARTS[part]
        for y in range(y0, y1 + 1):
            for x in (xs if xs is not None else range(2 * (w + d))):
                self.ring(part, x, y, c, grain)

    def cap(self, part, which, x, y, c, grain=0.0):
        """which = 'top' or 'bottom'. On the top face y = depth-1 is the front edge."""
        u, v, w, h, d = PARTS[part]
        ox = u + d if which == "top" else u + d + w
        self.put(ox + x, v + y, c, grain)

    def caps(self, part, c, which=("top", "bottom"), grain=0.0):
        u, v, w, h, d = PARTS[part]
        for wh in which:
            for y in range(d):
                for x in range(w):
                    self.cap(part, wh, x, y, c, grain)


def sides(part):
    """Ring x ranges for (right, front, left, back)."""
    u, v, w, h, d = PARTS[part]
    return range(0, d), range(d, d + w), range(d + w, 2 * d + w), range(2 * d + w, 2 * (d + w))


def front_x(part, fx):
    return PARTS[part][4] + fx


def back_x(part, bx):
    u, v, w, h, d = PARTS[part]
    return 2 * d + w + bx


# ---------------------------------------------------------------- head & hair

HEAD_FRONT = 8  # head ring x where the face starts
HEAD_BACK = 24


def side_depth(x):
    """For a head-ring x on a side face: 0 = next to the face, 7 = next to the back. None otherwise."""
    if 0 <= x < 8:
        return 7 - x
    if 16 <= x < 24:
        return x - 16
    return None


def hair_px(skin, part, x, y, hair, rows_from=0):
    # vertical strands and a soft shine near the top
    c = hair.base
    if x % 3 == 0:
        c = hair.dark
    elif y == 1 + rows_from and x % 2 == 1:
        c = hair.light
    skin.ring(part, x, y, c, 0.05)


def paint_head(skin, look, job):
    sk = SKINS[look.skin]
    hair = HAIRS[look.hair]
    eye = EYES[look.eyes]
    # base head: skin everywhere, hair on top, sides and back
    skin.ring_rows("head", 0, 7, sk.base)
    skin.caps("head", sk.base, ("bottom",))
    skin.caps("head", hair.base, ("top",), 0.08)
    for x in range(32):
        d = side_depth(x)
        for y in range(8):
            if HEAD_BACK <= x:
                hair_px(skin, "head", x, y, hair)
            elif d is not None:
                cheek = d <= 1 and y >= 4 and look.style != "long"
                if not cheek:
                    hair_px(skin, "head", x, y, hair)
    fringe = (0, 1, 2, 5, 6, 7)
    for fx in range(8):
        hair_px(skin, "head", HEAD_FRONT + fx, 0, hair)
        hair_px(skin, "head", HEAD_FRONT + fx, 1, hair)
        if fx in fringe:
            hair_px(skin, "head", HEAD_FRONT + fx, 2, hair)
    # face: eyes on rows 3-5, blush row 6, small mouth row 6
    lash = mix(hair.dark, (30, 20, 30), 0.6)
    f = lambda fx, y, c: skin.ring("head", HEAD_FRONT + fx, y, c)
    for ex, outer in ((1, 1), (5, 6)):
        inner = ex + 1 if outer == ex else ex
        f(ex, 3, lash)
        f(ex + 1, 3, lash)
        f(outer, 4, (255, 255, 255))
        f(inner, 4, eye.light)
        f(ex, 5, eye.dark)
        f(ex + 1, 5, eye.base)
    blush = mix(sk.base, (255, 120, 140), 0.45)
    f(1, 6, blush)
    f(6, 6, blush)
    f(3, 6, mix(sk.base, (190, 90, 100), 0.55))
    f(4, 6, mix(sk.base, (190, 90, 100), 0.55))
    f(0, 7, sk.dark)
    f(7, 7, sk.dark)

    # hat layer: volume, fringe and side locks
    skin.caps("hat", hair.base, ("top",), 0.08)
    side_rows = {"long": 7, "bob": 6, "pony": 5}[look.style]
    for x in range(32):
        d = side_depth(x)
        if HEAD_BACK <= x:
            for y in range(0, 8 if look.style != "bob" else 7):
                hair_px(skin, "hat", x, y, hair)
        elif d is not None:
            for y in range(0, side_rows + 1):
                if d == 0 and y >= 3 and look.style == "pony":
                    continue
                hair_px(skin, "hat", x, y, hair)
    for fx in range(8):
        hair_px(skin, "hat", HEAD_FRONT + fx, 0, hair)
        hair_px(skin, "hat", HEAD_FRONT + fx, 1, hair)
        if fx in fringe:
            hair_px(skin, "hat", HEAD_FRONT + fx, 2, hair)
    lock_end = {"long": 6, "bob": 6, "pony": 4}[look.style]
    for y in range(2, lock_end + 1):
        hair_px(skin, "hat", HEAD_FRONT + 0, y, hair)
        hair_px(skin, "hat", HEAD_FRONT + 7, y, hair)

    ribbon = RIBBONS[look.ribbon]
    if look.style == "pony":
        # hair tie with a little bow at the back of the head
        for bx in (1, 2, 5, 6):
            skin.ring("hat", HEAD_BACK + bx, 4, ribbon)
            skin.ring("hat", HEAD_BACK + bx, 6, shade(ribbon, -0.2))
        for bx in (2, 5):
            skin.ring("hat", HEAD_BACK + bx, 5, ribbon)
        for bx in (3, 4):
            skin.ring("hat", HEAD_BACK + bx, 5, shade(ribbon, -0.3))  # knot
    elif look.style == "bob":
        # hair clip over the right eye
        skin.ring("hat", HEAD_FRONT + 6, 2, ribbon)
        skin.ring("hat", HEAD_FRONT + 5, 2, shade(ribbon, -0.15))


def paint_hair_down_back(skin, look):
    hair = HAIRS[look.hair]
    back = list(sides("jacket")[3])
    if look.style == "long":
        for i, x in enumerate(back):
            end = 8 if i % 2 == 0 else 9
            for y in range(0, end + 1):
                hair_px(skin, "jacket", x, y, hair)
        for x in range(8):  # over the shoulders (top face, back half)
            skin.cap("jacket", "top", x, 0, hair.base, 0.05)
    elif look.style == "pony":
        for i, x in enumerate(back[3:5]):
            for y in range(0, 7 + i):
                hair_px(skin, "jacket", x, y, hair)


# ---------------------------------------------------------------- outfits

STEEL = tone((196, 202, 216), 0.25, 0.35)
GOLD = tone((236, 190, 70), 0.25, 0.3)
LEATHER = tone((122, 78, 46), 0.25, 0.2)


def paint_limbs_skin(skin, look):
    sk = SKINS[look.skin]
    for part in BASE_PARTS[1:]:
        skin.ring_rows(part, 0, 11, sk.base)
        skin.caps(part, sk.base)


def paint_warrior(skin, look):
    cloth = tone((200, 48, 58))
    paint_limbs_skin(skin, look)
    # under-tunic with a small V neck
    skin.ring_rows("body", 0, 11, cloth.base, 0.05)
    skin.caps("body", cloth.base)
    sk = SKINS[look.skin]
    for fx in (3, 4):
        skin.ring("body", front_x("body", fx), 0, sk.base)
    # breastplate on the jacket layer
    skin.ring_rows("jacket", 1, 6, STEEL.base, 0.06)
    skin.ring_rows("jacket", 6, 6, STEEL.dark)
    for fx in range(8):
        skin.ring("jacket", front_x("jacket", fx), 1, STEEL.light)
    for fx in (3, 4):
        skin.ring("jacket", front_x("jacket", fx), 3, cloth.base)  # emblem
        skin.ring("jacket", front_x("jacket", fx), 4, cloth.dark)
    # belt and buckle
    skin.ring_rows("jacket", 7, 7, LEATHER.base)
    skin.ring("jacket", front_x("jacket", 3), 7, GOLD.base)
    skin.ring("jacket", front_x("jacket", 4), 7, GOLD.base)
    # skirt with steel tassets
    skin.ring_rows("jacket", 8, 11, cloth.base, 0.05)
    for x in range(24):
        if x % 4 == 1:
            skin.ring_rows("jacket", 9, 11, STEEL.base, xs=[x])
    for part, pants in (("rleg", "rpants"), ("lleg", "lpants")):
        skin.ring_rows(part, 0, 2, cloth.dark)          # skirt shadow on the thighs
        skin.ring_rows(pants, 0, 1, cloth.base, 0.05)   # skirt hem
        skin.ring_rows(part, 6, 11, LEATHER.base, 0.05)  # boots
        skin.ring_rows(part, 11, 11, LEATHER.dark)
        skin.ring_rows(pants, 6, 6, STEEL.light)         # greave rim
        skin.ring_rows(pants, 7, 9, STEEL.base, xs=list(sides(pants)[1]))
        skin.caps(part, LEATHER.dark, ("bottom",))
    for arm, sleeve in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        skin.ring_rows(arm, 0, 1, cloth.base)
        skin.ring_rows(sleeve, 0, 2, STEEL.base, 0.06)   # pauldron
        skin.ring_rows(sleeve, 2, 2, STEEL.dark)
        skin.caps(sleeve, STEEL.light, ("top",))
        skin.ring_rows(arm, 8, 11, LEATHER.base, 0.05)   # gloves
        skin.ring_rows(sleeve, 8, 8, STEEL.base)
    # headband
    for x in range(32):
        d = side_depth(x)
        if x in range(HEAD_FRONT, HEAD_FRONT + 8) or (d is not None and d <= 4):
            skin.ring("hat", x, 1, STEEL.base)
    skin.ring("hat", HEAD_FRONT + 3, 1, cloth.base)
    skin.ring("hat", HEAD_FRONT + 4, 1, cloth.base)
    paint_hair_down_back(skin, look)


def paint_miner(skin, look):
    shirt = tone((244, 236, 214), 0.15)
    denim = tone((70, 110, 170))
    yellow = tone((246, 196, 40), 0.25)
    gloves = tone((214, 126, 50))
    boots = tone((86, 56, 38))
    paint_limbs_skin(skin, look)
    skin.ring_rows("body", 0, 11, shirt.base, 0.04)
    skin.caps("body", shirt.base)
    sk = SKINS[look.skin]
    skin.ring("body", front_x("body", 3), 0, sk.base)
    skin.ring("body", front_x("body", 4), 0, sk.base)
    # overalls: bib + straps + waist
    bib = [front_x("jacket", fx) for fx in range(1, 7)]
    skin.ring_rows("jacket", 3, 11, denim.base, 0.06, xs=bib)
    skin.ring_rows("jacket", 7, 11, denim.base, 0.06)
    for fx in (3, 4):
        skin.ring("jacket", front_x("jacket", fx), 5, denim.dark)  # pocket
        skin.ring("jacket", front_x("jacket", fx), 6, denim.dark)
    for fx in (1, 6):
        skin.ring_rows("jacket", 0, 2, denim.base, xs=[front_x("jacket", fx)])
        skin.ring("jacket", front_x("jacket", fx), 3, yellow.base)  # buttons
    for bx in (1, 6):
        skin.ring_rows("jacket", 0, 6, denim.base, xs=[back_x("jacket", bx)])
    skin.cap("jacket", "top", 1, 0, denim.base)
    skin.cap("jacket", "top", 6, 0, denim.base)
    skin.cap("jacket", "top", 1, 3, denim.base)
    skin.cap("jacket", "top", 6, 3, denim.base)
    for part, pants in (("rleg", "rpants"), ("lleg", "lpants")):
        skin.ring_rows(part, 0, 8, denim.base, 0.06)
        skin.ring_rows(part, 9, 11, boots.base, 0.05)
        skin.ring_rows(pants, 8, 8, denim.light)   # rolled cuff
        skin.ring_rows(pants, 11, 11, boots.dark, xs=list(sides(pants)[1]))
        skin.caps(part, boots.dark, ("bottom",))
    for arm, sleeve in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        skin.ring_rows(arm, 0, 4, shirt.base, 0.04)
        skin.ring_rows(sleeve, 4, 4, shirt.dark)   # rolled sleeve
        skin.ring_rows(arm, 9, 11, gloves.base, 0.05)
        skin.ring_rows(sleeve, 9, 9, gloves.dark)
        skin.caps(arm, shirt.base, ("top",))
    paint_hair_down_back(skin, look)
    # helmet with a head lamp, drawn over the hair
    skin.caps("hat", yellow.base, ("top",), 0.05)
    skin.ring_rows("hat", 0, 1, yellow.base, 0.05)
    skin.ring_rows("hat", 2, 2, yellow.dark)
    skin.ring("hat", HEAD_FRONT + 3, 0, (120, 120, 130))
    skin.ring("hat", HEAD_FRONT + 4, 0, (120, 120, 130))
    skin.ring("hat", HEAD_FRONT + 3, 1, (255, 252, 210))
    skin.ring("hat", HEAD_FRONT + 4, 1, (255, 252, 210))


def paint_priest(skin, look):
    white = tone((248, 248, 252), 0.12)
    blue = tone((84, 118, 206))
    paint_limbs_skin(skin, look)
    skin.ring_rows("body", 0, 11, white.base, 0.03)
    skin.caps("body", white.base)
    skin.ring_rows("body", 0, 0, blue.base)  # collar
    skin.ring_rows("body", 1, 1, GOLD.base, xs=list(sides("body")[1]))
    panel = [front_x("body", 3), front_x("body", 4)]
    skin.ring_rows("body", 2, 11, blue.base, xs=panel)
    # golden cross on the chest
    skin.ring_rows("body", 3, 6, GOLD.base, xs=panel)
    skin.ring("body", front_x("body", 2), 4, GOLD.base)
    skin.ring("body", front_x("body", 5), 4, GOLD.base)
    skin.ring_rows("body", 7, 7, GOLD.dark, xs=[x for x in range(24) if x not in panel])  # sash
    # robe flaring over the legs
    skin.ring_rows("jacket", 8, 11, white.base, 0.03)
    skin.ring_rows("jacket", 8, 11, blue.base, xs=[front_x("jacket", 3), front_x("jacket", 4)])
    for part, pants in (("rleg", "rpants"), ("lleg", "lpants")):
        skin.ring_rows(part, 0, 11, white.dark)
        skin.ring_rows(pants, 0, 9, white.base, 0.03)
        skin.ring_rows(pants, 9, 9, GOLD.base)
        skin.ring_rows(part, 10, 11, (120, 86, 60))  # shoes
        skin.caps(part, (100, 70, 50), ("bottom",))
    for arm, sleeve in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        skin.ring_rows(arm, 0, 9, white.base, 0.03)
        skin.caps(arm, white.base, ("top",))
        skin.ring_rows(sleeve, 6, 9, white.base, 0.03)  # wide sleeves
        skin.ring_rows(sleeve, 9, 9, blue.base)
    paint_hair_down_back(skin, look)
    # veil over the back of the head with a golden circlet
    skin.caps("hat", white.base, ("top",), 0.03)
    for x in range(32):
        d = side_depth(x)
        if x >= HEAD_BACK or (d is not None and d >= 4):
            skin.ring_rows("hat", 0, 7, white.base, 0.03, xs=[x])
        elif d is not None or x in range(HEAD_FRONT, HEAD_FRONT + 8):
            skin.ring("hat", x, 0, white.base)
            skin.ring("hat", x, 1, GOLD.base)
    skin.ring("hat", HEAD_FRONT + 3, 1, blue.light)
    skin.ring("hat", HEAD_FRONT + 4, 1, blue.light)
    for i, x in enumerate(sides("jacket")[3]):  # veil falling down the back, covering the hair
        end = 9
        skin.ring_rows("jacket", 0, end, white.base, 0.03, xs=[x])
        skin.ring("jacket", x, end, GOLD.base)
    for x in range(8):
        skin.cap("jacket", "top", x, 0, white.base)


OUTFITS = {"warrior": paint_warrior, "miner": paint_miner, "priest": paint_priest}


def make(job, index):
    look = LOOKS[job][index]
    skin = Skin(seed=sum(map(ord, job)) * 31 + index)
    paint_head(skin, look, job)
    OUTFITS[job](skin, look)
    # base layer must be fully opaque
    for part in BASE_PARTS:
        u, v, w, h, d = PARTS[part]
        for x in range(u, u + 2 * (w + d)):
            for y in range(v, v + d + h):
                if y < v + d and not (u + d <= x < u + d + 2 * w):
                    continue
                assert skin.px[x, y][3] == 255, f"{job}_{index}: hole in {part} at {x},{y}"
    return skin.img


def template():
    colours = {
        "head": (230, 120, 120), "hat": (240, 170, 170), "body": (120, 170, 230), "jacket": (170, 200, 240),
        "rarm": (120, 210, 140), "rsleeve": (170, 230, 180), "larm": (90, 180, 110), "lsleeve": (150, 215, 160),
        "rleg": (220, 200, 100), "rpants": (240, 225, 150), "lleg": (200, 170, 80), "lpants": (230, 205, 130),
    }
    names = {"top": "T", "bottom": "B", "right": "R", "front": "F", "left": "L", "back": "K"}
    scale = 10
    img = Image.new("RGBA", (64 * scale, 64 * scale), (40, 40, 40, 255))
    draw = ImageDraw.Draw(img)
    for part, (u, v, w, h, d) in PARTS.items():
        rects = {
            "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
        }
        for face, (x, y, fw, fh) in rects.items():
            c = colours[part] if face != "front" else shade(colours[part], 0.3)
            draw.rectangle([x * scale, y * scale, (x + fw) * scale - 1, (y + fh) * scale - 1], fill=c, outline=(30, 30, 30))
            draw.text((x * scale + 2, y * scale + 1), names[face], fill=(0, 0, 0))
        draw.text((u * scale + 2, (v + d) * scale + 12), part, fill=(0, 0, 0))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for job in LOOKS:
        assert len(LOOKS[job]) == SKIN_COUNT
        for i in range(SKIN_COUNT):
            make(job, i).save(os.path.join(OUT, f"{job}_{i}.png"))
    if "--template" in sys.argv:
        docs = os.path.join(ROOT, "docs")
        os.makedirs(docs, exist_ok=True)
        template().save(os.path.join(docs, "companion_skin_template.png"))
    print("wrote", SKIN_COUNT * len(LOOKS), "skins to", OUT)


if __name__ == "__main__":
    main()
