"""chess_skins.py <folder> [sheet.png]: the people of the old town ("if you larp at chess"): everyone new, drawn here. Names ending in _s have thin arms.

larper: the man in the suit; streamer: black hair combed back, glasses, full beard, a dark shirt with leaves, like the drawn figure in the clip that
his music comes from; caster: the loud one upstairs. The others are t00 to t47."""
import sys
from pathlib import Path
import cv2
import numpy as np
from skins import Skin, front

ALL = ("front", "back", "left", "right")
TONES = ["F2C9A8", "E6B08A", "D69A72", "B67C55", "8A5A3C", "67432D", "F6DAC6", "CB9468", "A56C48"]
HAIRS = ["17130F", "2E1D12", "4B2F1B", "70461F", "B07B3A", "D8B268", "8C3B1C", "3A3A40", "A7A29A", "D9D4CA"]
COATS = ["6B4A32", "2E4A3B", "7A2F33", "31425E", "B8935A", "4A4A50", "8A8F7A", "5B3A55", "C9B48A", "3F6A73"]
KNITS = ["D9D0BC", "B5533C", "4F7A5A", "D99A2B", "5A6E9A", "8E4A62", "E8E2D4", "3E3A38", "9DB3A0", "C77F8E"]
LEGS = ["3A3F4C", "5E4B3A", "2A2C30", "7B6F5C", "4C5B46", "6A6F7A", "38322E", "8C7A62"]
BOOTS = ["3B2618", "1C1A1A", "6A4226", "8A8178", "2C3440"]


def faces(s, tone, iris, brow, she=False, smile=False, old=False):
    """Two points for each eye, like everyone here; the rest of a face is light and shade."""
    d = lambda x, y, c, k=1.0: s.dot("head", "front", x, y, c, k)
    for x in (1, 6):
        d(x, 4, "FBFBF8")
    for x in (2, 5):
        d(x, 4, iris)
    for x in (1, 2, 5, 6):
        d(x, 3, brow, .9) if not she else d(x, 3, tone, .93)
    if she:
        d(1, 3, "2A1B14")
        d(6, 3, "2A1B14")
        d(1, 5, "E58E82")
        d(6, 5, "E58E82")
    d(3, 5, tone, .88)
    d(4, 5, tone, .82)
    if smile:
        for x in (2, 3, 4, 5):
            d(x, 6, "FFFFFF" if x in (3, 4) else tone, 1 if x in (3, 4) else .68)
    else:
        for x in (3, 4):
            d(x, 6, "B45A50" if she else tone, 1 if she else .70)
    if old:
        d(1, 5, tone, .88)
        d(6, 5, tone, .88)


def locks(s, kind, c):
    p = s.paint
    p("head", c, (0, 0), ("top",), streaks=True)
    back = {"bald": 0, "crop": 5, "side": 5, "waves": 7, "plait": 6, "knot": 6, "mop": 6, "straight": 8, "back": 6}[kind]
    if kind == "bald":
        p("head", c, (3, 6), ("back",), streaks=True)
        p("head", c, (3, 5), ("left", "right"), streaks=True)
        return
    p("head", c, (0, back), ("back",), streaks=True)
    p("head", c, (0, {"waves": 7, "straight": 8, "mop": 5}.get(kind, 3)), ("left", "right"), streaks=True)
    p("head", c, (0, 1), ("front",), streaks=True)
    over = lambda side, pts: [s.dot("hat", side, x, y, c, s.r.uniform(.82, 1.14)) for x, y in pts]
    if kind == "side":
        over("front", [(x, 0) for x in range(8)] + [(x, 1) for x in range(5)] + [(0, 2), (1, 2)])
        p("hat", c, (0, 0), ("top",), streaks=True)
    if kind == "back":
        over("front", [(x, 0) for x in range(8)])
        p("hat", c, (0, 0), ("top",), streaks=True)
        p("hat", c, (0, 2), ("left", "right", "back"), streaks=True)
    if kind in ("waves", "straight"):
        over("front", [(x, 0) for x in range(8)] + [(x, 1) for x in (0, 1, 2, 5, 6, 7)] + [(0, y) for y in range(2, 8)] + [(7, y) for y in range(2, 8)])
        p("hat", c, (0, 0), ("top",), streaks=True)
        p("hat", c, (0, 8), ("back", "left", "right"), streaks=True)
        p("coat", c, (0, 4 if kind == "waves" else 6), ("back",), streaks=True, cols=(1, 7))
    if kind == "plait":
        over("front", [(x, 0) for x in range(8)] + [(x, 1) for x in (0, 1, 6, 7)])
        for y in range(7):
            s.dot("coat", "back", 3 + y % 2, y, c, .95)
            s.dot("coat", "back", 4, y, c, .85)
    if kind == "knot":
        p("hat", c, (0, 0), ("top",), streaks=True)
        over("back", [(x, y) for x in (2, 3, 4, 5) for y in (1, 2, 3)])
        over("front", [(x, 0) for x in range(8)])
    if kind == "mop":
        p("hat", c, (0, 0), ("top",), streaks=True)
        for side in ALL:
            over(side, [(x, y) for x in range(8) for y in range(4 if side != "front" else 2) if y < 2 or s.r.random() < .6])
        over("front", [(x, 2) for x in range(8) if s.r.random() < .5])


def beard(s, c, full=True):
    for x in range(8):
        for y in (5, 6, 7):
            if y == 7 or x in (0, 7) or full and x in (1, 6) or y == 5 and x in (2, 5) and full:
                s.dot("head", "front", x, y, c, s.r.uniform(.86, 1.12))
    for side in ("left", "right"):
        for x in range(4):
            for y in (4, 5, 6, 7) if x < 2 else (6, 7):
                s.dot("head", side, x if side == "left" else 7 - x, y, c, s.r.uniform(.84, 1.1))


def clothes(s, kind, a, b, tone, legs, boots):
    p, d = s.paint, s.dot
    for leg in ("rleg", "lleg"):
        p(leg, legs, (0, 10))
        p(leg, boots, (9, 12))
    p("body", a, (0, 12))
    arms = ("rarm", "larm")
    for arm in arms:
        p(arm, a, (0, 10))
    if kind == "coat":  # long, with a belt; it reaches over the legs
        for x in (3, 4):
            for y in range(0, 4):
                d("body", "front", x, y, b)
        for y in range(4, 12):
            d("body", "front", 4, y, a, .72)
        p("body", "2A1E16", (7, 8), ALL)
        d("body", "front", 4, 7, "C9A24A")
        for leg in ("rover", "lover"):
            p(leg, a, (0, 6), ALL)
        for x in (1, 2, 5, 6):
            d("body", "front", x, 1, a, 1.2)
    elif kind == "knit":  # wool, with a pattern across
        for part in ("body",) + arms:
            for y in (3, 5):
                p(part, b, (y, y + 1), ALL)
            for side in ALL:
                w = s.face(part, side).shape[1]
                for x in range(0, w, 2):
                    d(part, side, x, 4, b)
        p("body", a, (10, 12), ALL, grain=.12)
    elif kind == "apron":  # from a shop
        for arm in arms:
            p(arm, tone, (5, 10), grain=.02)
        p("body", b, (2, 12), ("front",), cols=(1, 7))
        for y in range(2):
            d("body", "front", 2, y, b)
            d("body", "front", 5, y, b)
        for leg in ("rover", "lover"):
            p(leg, b, (0, 4), ("front",))
        p("body", b, (7, 8), ("back", "left", "right"))
    elif kind == "shirt":  # checked, sleeves rolled up
        for part in ("body",) + arms:
            for side in ALL:
                f = s.face(part, side)
                for y in range(0, 11 if part == "body" else 6):
                    for x in range(f.shape[1]):
                        if x % 3 == 1 or y % 3 == 1:
                            f[y, x, :3] = f[y, x, :3] * .5 + np.array([int(b[i:i + 2], 16) for i in (0, 2, 4)]) * .5
        for arm in arms:
            p(arm, tone, (6, 10), grain=.02)
        for y in range(1, 10, 3):
            d("body", "front", 4, y, "F4F0E4")
    elif kind == "vest":  # without sleeves, over a light shirt
        for arm in arms:
            p(arm, b, (0, 10))
        for y in range(6):
            for x in range(2 + y // 3, 6 - y // 3):
                d("body", "front", x, y, b)
        for y in (6, 8, 10):
            d("body", "front", 4, y, "D8B45A")
        p("coat", a, (0, 11), ("back",))
        p("coat", a, (0, 11), ("front",), cols=(0, 2))
        p("coat", a, (0, 11), ("front",), cols=(6, 8))
    elif kind == "gown":  # down to the calves, with flowers
        for arm in arms:
            p(arm, tone, (4, 10), grain=.02)
        for leg in ("rleg", "lleg"):
            p(leg, tone, (0, 10), grain=.02)
            p(leg, a, (0, 7))
            p(leg.replace("leg", "over"), a, (0, 8), ALL)
        p("body", b, (6, 7), ALL)
        for part in ("body", "rover", "lover"):
            for side in ALL:
                f = s.face(part, side)
                for _ in range(5):
                    d(part, side, s.r.integers(f.shape[1]), s.r.integers(0, 8 if part != "body" else 12), b, 1.05)
    elif kind == "raincoat":
        for y in range(1, 12, 3):
            d("body", "front", 4, y, "8A5A2A")
        for y in range(12):
            d("body", "front", 3, y, a, .78)
        p("coat", a, (0, 3), ("back", "left", "right"))
        p("coat", a, (0, 1), ("front",))
        for leg in ("rover", "lover"):
            p(leg, a, (0, 3), ALL)
    for arm in arms:
        p(arm, tone, (10, 12), grain=.02)


def more(s, kind, c):
    p, d = s.paint, s.dot
    if kind == "scarf":
        p("coat", c, (0, 2), ALL)
        p("coat", c, (2, 6), ("front",), cols=(5, 7))
    elif kind == "flat cap":
        p("hat", c, (0, 0), ("top",))
        p("hat", c, (0, 2), ALL)
        for x in range(1, 7):
            d("hat", "front", x, 2, c, .7)
    elif kind == "straw hat":
        p("hat", "DDBB6E", (0, 0), ("top",), grain=.1)
        p("hat", "DDBB6E", (0, 2), ALL, grain=.1)
        p("hat", c, (1, 2), ALL)
    elif kind == "beret":
        p("hat", c, (0, 0), ("top",))
        p("hat", c, (0, 1), ALL)
        for x in range(4):
            d("hat", "front", x, 1, c, .92)
    elif kind == "round glasses":
        for x in (0, 1, 2, 3, 4, 5, 6, 7):
            if x in (0, 3, 4, 7):
                d("hat", "front", x, 4, "B58A3A")
            if x in (1, 2, 5, 6):
                d("hat", "front", x, 5, "B58A3A")
    elif kind == "backpack":
        p("coat", c, (1, 10), ("back",), cols=(1, 7))
        p("coat", "2A2A2A", (4, 5), ("back",), cols=(1, 7))
        for y in range(0, 7):
            d("coat", "front", 1, y, c, .8)
            d("coat", "front", 6, y, c, .8)
    elif kind == "bag":
        for y in range(0, 10):
            d("coat", "front", min(7, int(y * .8)), y, c)
            d("coat", "back", min(7, int(y * .8)), y, c)


def person(seed):
    r = np.random.default_rng(4200 + seed * 13)
    she = seed % 2 == 1
    s = Skin(4200 + seed, she)
    tone, hair = r.choice(TONES), r.choice(HAIRS[:7] if r.random() < .75 else HAIRS[7:])
    s.body(tone)
    kind = ["coat", "knit", "apron", "shirt", "vest", "raincoat", "coat", "knit", "shirt"][(seed // 2) % 9] if not she else ["gown", "coat", "knit", "gown", "raincoat", "shirt", "apron", "knit", "gown"][(seed // 2) % 9]
    a = r.choice(COATS if kind in ("coat", "vest") else ["D9B43A", "C2533A", "3F6A8A", "4F7A5A"] if kind == "raincoat" else KNITS)
    b = r.choice([c for c in KNITS + ["F2EEE4"] if c != a])
    clothes(s, kind, a, b, tone, r.choice(LEGS), r.choice(BOOTS))
    old = hair in HAIRS[7:]
    faces(s, tone, r.choice(["2B1B12", "4A6E8A", "4E6B3A", "5A3A20", "2B1B12"]), hair, she, r.random() < .3, old)
    locks(s, r.choice(["waves", "straight", "plait", "knot", "mop", "waves"]) if she else r.choice(["crop", "side", "back", "mop", "side", "bald" if old else "crop"]), hair)
    if not she and r.random() < .35:
        beard(s, hair, r.random() < .6)
    extra = r.choice(["", "", "scarf", "flat cap", "straw hat", "beret", "round glasses", "backpack", "bag", "scarf"])
    if extra:
        more(s, extra, r.choice(COATS + KNITS))
    return s


def larper():
    """Like the one in the edit: hair combed back, black suit, red tie."""
    s = Skin(1)
    tone, hair, suit = "E2B08E", "3A2418", "2E323E"
    s.body(tone)
    for leg in ("rleg", "lleg"):
        s.paint(leg, suit, (0, 10), grain=.07)
        s.paint(leg, "161416", (10, 12))
    s.paint("body", suit, (0, 12), grain=.07)
    for arm in ("rarm", "larm"):
        s.paint(arm, suit, (0, 9), grain=.07)
        s.paint(arm, "F1F1F3", (9, 10), ALL)
    for y in range(6):
        for x in range(2 + y // 2, 6 - y // 2):
            s.dot("body", "front", x, y, "F1F1F3")
        for x in (1 + y // 2, 6 - y // 2):
            s.dot("body", "front", x, y, "424856")
    for y in range(7):
        s.dot("body", "front", 3, y, "B21A28")
        s.dot("body", "front", 4, y, "B21A28", .86)
    s.dot("body", "front", 6, 3, "C41E2C")
    s.dot("body", "front", 4, 8, "0E0E12")
    faces(s, tone, "46687E", hair)
    for x in (1, 2, 5, 6):
        s.dot("head", "front", x, 3, hair, .8)
    locks(s, "back", hair)
    s.dot("head", "front", 0, 1, hair)
    s.dot("head", "front", 7, 1, hair)
    return s


FINE = 4  # his face is drawn: so much finer than the others


def streamer():
    """A whole skin of 256 x 256: a drawn face needs more than eight points."""
    from PIL import Image, ImageDraw
    s = Skin(2)
    skin, hair = "FBEFB4", "191824"
    s.body(skin)
    for leg in ("rleg", "lleg"):
        s.paint(leg, "2F3138", (0, 10))
        s.paint(leg, "E8E8E8", (10, 12))
    s.paint("body", "1B1B22", (0, 12), grain=.02)
    for arm in ("rarm", "larm"):
        s.paint(arm, "1B1B22", (0, 6), grain=.02)
    s.paint("head", hair, (0, 0), ("top",))
    s.paint("head", hair, (0, 8), ("back",), streaks=True)
    big = np.clip(s.im, 0, 255).astype(np.uint8).repeat(FINE, 0).repeat(FINE, 1)
    im = Image.fromarray(big, "RGBA")
    d = ImageDraw.Draw(im)
    rgb_ = lambda c: tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    K, H, W, FLESH = rgb_("111118"), rgb_(hair), (255, 255, 255, 255), rgb_("F3C59E")

    def part(x, y, w, h):
        """Draws in a layer of its own, so that nothing runs over the edge."""
        layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        return layer, ImageDraw.Draw(layer), (x, y)

    def lay(l):
        im.alpha_composite(l[0], l[2])

    f = part(32, 32, 32, 32)  # the front of the head
    g = f[1]
    g.rectangle((0, 0, 31, 31), rgb_(skin))
    g.polygon([(0, 0), (31, 0), (31, 9), (29, 7), (28, 5), (22, 4), (18, 7), (14, 5), (8, 5), (4, 7), (2, 11), (0, 15)], H)
    g.line([(17, 4), (19, 9), (18, 11)], H)  # one lock that does not stay
    g.polygon([(0, 13), (2, 15), (3, 20), (5, 22), (8, 22), (10, 20), (14, 19), (17, 19), (21, 20), (23, 22), (26, 22), (28, 20), (29, 15), (31, 13), (31, 31), (0, 31)], H)  # the beard
    g.polygon([(9, 22), (22, 22), (22, 24), (20, 26), (17, 27), (14, 27), (11, 26), (9, 24)], W)
    g.line([(9, 22), (22, 22)], K)
    g.line([(13, 27), (18, 27)], rgb_("D98A78"))
    g.rectangle((14, 29, 17, 29), rgb_("3A3A46"))
    for x in (4, 19):
        g.rectangle((x + 1, 10, x + 8, 10), K)  # a brow
        g.rectangle((x + 2, 9, x + 7, 9), K)
        g.rectangle((x + 2, 14, x + 6, 16), W)
        g.rectangle((x + 3, 13, x + 6, 16), K)
        g.point((x + 4, 14), W)
        g.rectangle((x, 12, x + 8, 17), None, rgb_("2C2C36"))  # the glasses
    g.line([(13, 13), (18, 13)], rgb_("2C2C36"))
    g.line([(15, 17), (17, 17)], rgb_("D79A78"))
    lay(f)
    for x0, near in ((64, 0), (0, 31)):  # his left, his right: near is where the face begins
        f = part(x0, 32, 32, 32)
        g = f[1]
        k = (lambda x: x) if near == 0 else (lambda x: 31 - x)
        box = lambda a, b, c, e, col: g.rectangle((min(k(a), k(c)), b, max(k(a), k(c)), e), col)
        g.rectangle((0, 0, 31, 31), rgb_(skin))
        box(0, 0, 31, 9, H)
        box(5, 0, 31, 13, H)
        box(18, 0, 31, 27, H)
        box(0, 20, 8, 31, H)
        box(5, 12, 8, 31, H)
        box(0, 26, 13, 31, H)
        box(11, 13, 16, 21, FLESH)  # an ear
        box(13, 15, 14, 19, rgb_("D79A78"))
        box(0, 13, 12, 13, rgb_("2C2C36"))
        lay(f)
    f = part(160, 32, 32, 32)  # the hair stands off the brow
    f[1].polygon([(0, 0), (31, 0), (31, 4), (27, 2), (20, 2), (15, 5), (7, 3), (3, 6), (0, 9)], H)
    f[1].line([(8, 1), (12, 3)], rgb_("6A6C86"), 2)
    f[1].line([(20, 1), (25, 1)], rgb_("4A4C62"), 1)
    lay(f)
    for x0 in (128, 192, 224):
        f = part(x0, 32, 32, 32)
        f[1].rectangle((0, 0, 31, 8), H)
        for x in range(2, 30, 5):
            f[1].line([(x, 1), (x + 2, 6)], rgb_("34364A"))
        lay(f)
    f = part(160, 0, 32, 32)
    f[1].rectangle((0, 0, 31, 31), H)
    for x in range(3, 30, 6):
        f[1].line([(x, 2), (x + 2, 28)], rgb_("34364A"))
    lay(f)
    r = np.random.default_rng(8)

    def leaves(x, y, w, h, many):
        f = part(x, y, w, h)
        for _ in range(many):  # fingers on both sides of a stalk
            cx, cy, a, size = r.uniform(0, w), r.uniform(0, h), r.uniform(0, 2 * np.pi), r.uniform(7, 10)
            c = rgb_(["A89E88", "8F8878", "B8AC90"][r.integers(3)])
            tip = lambda p, q: (cx + np.cos(a) * p - np.sin(a) * q, cy + np.sin(a) * p + np.cos(a) * q)
            f[1].line([tip(-size, 0), tip(size, 0)], c, 2)
            for p in (-.5, 0, .5):
                for q in (-1, 1):
                    f[1].line([tip(p * size, 0), tip(p * size + 3, q * size * .62)], c, 2)
        lay(f)

    leaves(64, 80, 96, 48, 15)
    leaves(160, 80, 64, 24, 7)
    leaves(128, 208, 64, 24, 7)
    f = part(80, 80, 32, 14)  # open at the neck
    f[1].polygon([(9, 0), (22, 0), (16, 12)], FLESH)
    f[1].line([(8, 0), (16, 13), (23, 0)], K)
    lay(f)
    s.im = np.asarray(im).astype(float)
    return s


def alien():
    """The green one in the clip with the song: brown hair combed up, a black hood, and he smiles and smiles. His feelers are drawn by Bits.java."""
    s = Skin(4)
    tone, hair = "5FBE63", "5B402C"
    s.body(tone)
    for leg in ("rleg", "lleg"):
        s.paint(leg, "26272E", (0, 10))
        s.paint(leg, "E8E8E8", (10, 12))
    for part in ("body", "rarm", "larm"):
        s.paint(part, "1D1D22", (0, 12 if part == "body" else 10), grain=.05)
    s.paint("coat", "24242A", (0, 2), ALL)  # the hood lies on his shoulders
    for x in (3, 4):
        s.dot("body", "front", x, 0, tone, .9)
    for y in range(1, 5):
        for x in (2, 5):
            s.dot("body", "front", x, y, "B9B9BE")
    faces(s, tone, "3E5A52", "3C4A2A", smile=False)
    for x, y, k in ((1, 5, .84), (6, 5, .84), (2, 6, .55), (3, 6, .5), (4, 6, .5), (5, 6, .55), (1, 6, .8), (6, 6, .8), (3, 7, .9), (4, 7, .9)):
        s.dot("head", "front", x, y, tone, k)
    s.dot("head", "front", 1, 5, tone, .6)  # the corners go up
    s.dot("head", "front", 6, 5, tone, .6)
    locks(s, "crop", hair)
    for x, y in ((0, 1), (1, 1), (6, 1), (7, 1), (0, 2), (7, 2)):
        s.dot("head", "front", x, y, hair, s.r.uniform(.85, 1.1))
    return s


def caster():
    s = Skin(3)
    tone, hair = "C98E62", "5A2A14"
    s.body(tone)
    clothes(s, "shirt", "F0B429", "D9432F", tone, "3A4A66", "F0F0EC")
    faces(s, tone, "3A2414", hair)
    for x in (2, 3, 4, 5):  # he shouts
        s.dot("head", "front", x, 6, "7A2420")
        s.dot("head", "front", x, 7, "FFFFFF" if x in (3, 4) else "7A2420")
    locks(s, "mop", hair)
    s.paint("hat", "26282E", (0, 0), ("top",), cols=(0, 8))
    for side in ("left", "right"):
        for x in (3, 4):
            for y in range(6):
                s.dot("hat", side, x, y, "26282E" if y < 3 else "E0402E")
    return s


def main(folder, sheet=None):
    Path(folder).mkdir(parents=True, exist_ok=True)
    for name, make in (("larper", larper), ("streamer", streamer), ("caster", caster), ("alien", alien)):
        make().save(folder, name)
    for i in range(48):
        person(i).save(folder, f"t{i:02d}")
    if sheet:
        tiles = []
        for f in sorted(Path(folder).glob("*.png")):
            a = cv2.imread(str(f), -1)
            a = front(cv2.resize(a, (64, 64), interpolation=cv2.INTER_AREA) if a.shape[0] != 64 else a, f.stem.endswith("_s"))
            t = np.full((34, 18, 3), 120, np.uint8)
            m = a[..., 3] > 0
            t[1:33, 1:17][m] = a[..., :3][m]
            tiles.append(cv2.resize(t, None, fx=7, fy=7, interpolation=cv2.INTER_NEAREST))
        n = 13
        tiles += [np.zeros_like(tiles[0])] * (-len(tiles) % n)
        cv2.imwrite(sheet, np.vstack([np.hstack(tiles[i:i + n]) for i in range(0, len(tiles), n)]))


if __name__ == "__main__":
    main(*sys.argv[1:])
