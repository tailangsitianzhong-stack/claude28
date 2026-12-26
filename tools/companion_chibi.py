#!/usr/bin/env python3
"""Chibi companion models: geometry, UV layout and pixel art in one place.

For every job this writes
  assets/delversrealm/companion_models/<job>.json              (geometry + UVs, read by the mod)
  assets/delversrealm/textures/entity/companion/<job>_<n>.png  (one texture per colourway)

    python3 tools/companion_chibi.py

Coordinates are Minecraft model pixels (1/16 block): y grows downwards and the feet touch y = 24.
The front of the model faces -Z and the companion's right hand side is -X.
The six main parts keep the vanilla humanoid names so armour, held items and animations work.

Texture faces are drawn as seen from outside the cube:
  front: x = 0 is the viewer's left (the companion's right)
  back:  seen from behind
  right / left: seen from that side
  top:   seen from above, the last row touches the front face
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "companions/src/main/resources/assets/delversrealm")
TEX_DIR = os.path.join(ASSETS, "textures/entity/companion")
GEO_DIR = os.path.join(ASSETS, "companion_models")
COLOURWAYS = 8


# ================================================================ geometry

class Cube:
    def __init__(self, name, origin, size, inflate=0.0):
        self.name = name
        self.origin = origin
        self.size = size
        self.inflate = inflate
        self.uv = None

    @property
    def tex_size(self):
        w, h, d = self.size
        return 2 * (w + d), h + d


class Part:
    def __init__(self, name, pivot, cubes=(), children=(), rotation=(0, 0, 0)):
        self.name = name
        self.pivot = pivot
        self.cubes = list(cubes)
        self.children = list(children)
        self.rotation = rotation

    def all_cubes(self):
        yield from self.cubes
        for c in self.children:
            yield from c.all_cubes()

    def to_json(self):
        return {
            "name": self.name,
            "pivot": list(self.pivot),
            "rotation": list(self.rotation),
            "cubes": [{"name": c.name, "origin": list(c.origin), "size": list(c.size), "uv": list(c.uv),
                       "inflate": c.inflate} for c in self.cubes],
            "children": [c.to_json() for c in self.children],
        }


# Shared chibi body. Head 10^3, body 6x6x3, arms 3x6x3, legs 3x4x3; 20 px (+ hair) tall.
# Each main cube is the vanilla humanoid cube scaled per axis, which lets the mod scale
# vanilla armour onto the same shapes (see CompanionModels.java).
def chibi_body(head_extra=(), body_extra=(), right_arm_extra=(), left_arm_extra=(), leg_extra=None):
    leg_extra = leg_extra or (lambda side: [])
    return [
        Part("head", (0, 14, 0), [Cube("head", (-5, -10, -5), (10, 10, 10))],
             [Part("hat", (0, 0, 0), [Cube("hat", (-5, -10, -5), (10, 10, 10), 0.5)])] + list(head_extra)),
        Part("body", (0, 14, 0), [Cube("body", (-3, 0, -1.5), (6, 6, 3))], list(body_extra)),
        Part("right_arm", (-3.75, 15, 0), [Cube("right_arm", (-2.25, -1, -1.5), (3, 6, 3))], list(right_arm_extra)),
        Part("left_arm", (3.75, 15, 0), [Cube("left_arm", (-0.75, -1, -1.5), (3, 6, 3))], list(left_arm_extra)),
        Part("right_leg", (-1.5, 20, 0), [Cube("right_leg", (-1.5, 0, -1.5), (3, 4, 3))], leg_extra("r")),
        Part("left_leg", (1.5, 20, 0), [Cube("left_leg", (-1.5, 0, -1.5), (3, 4, 3))], leg_extra("l")),
    ]


def warrior_geometry():
    def tail(side):
        sx = -1 if side == "r" else 1
        bow_x = -2.5 if side == "r" else 1.5
        return Part("twintail_" + side, (5.5 * sx, -7, 1.5),
                    [Cube("twintail_" + side, (-1.5, -0.5, -1.5), (3, 8, 3))],
                    [Part("ribbon_" + side, (0, 0, 0), [Cube("ribbon_" + side, (bow_x, -1, -2.5), (1, 3, 5))])])

    head = [
        Part("back_hair", (0, 0, 0), [Cube("back_hair", (-4.5, -1, 3), (9, 4, 2))]),
        Part("headgear", (0, 0, 0), [Cube("headdress", (-5.5, -11.5, -3), (11, 2, 2))]),
        tail("r"), tail("l"),
    ]
    body = [
        Part("skirt", (0, 3, 0), [Cube("skirt", (-4, 0, -2.5), (8, 4, 5))]),
        Part("back_bow", (0, 3, 0), [Cube("back_bow", (-3, -0.5, 2.5), (6, 3, 1)),
                                     Cube("bow_tails", (-2, 2.5, 2.6), (4, 3, 1))]),
    ]

    def arm(side):
        o = -2.75 if side == "r" else -1.25
        g = -2.25 if side == "r" else -0.75
        return [Part("pauldron_" + side, (0, 0, 0), [Cube("pauldron_" + side, (o, -1.75, -2), (4, 2, 4), 0.15)]),
                Part("gauntlet_" + side, (0, 0, 0), [Cube("gauntlet_" + side, (g, 2, -1.5), (3, 2, 3), 0.3)])]

    left = arm("l") + [Part("shield", (2.6, 2.5, 0), [Cube("shield", (0, -3.5, -3), (1, 7, 6))])]

    def boots(side):
        return [Part("boot_" + side, (0, 0, 0), [Cube("boot_" + side, (-1.5, 2, -1.5), (3, 2, 3), 0.3)])]

    return chibi_body(head, body, arm("r"), left, boots)


def pack(parts, width=128):
    cubes = sorted((c for p in parts for c in p.all_cubes()), key=lambda c: -c.tex_size[1])
    x = y = row_h = 0
    for c in cubes:
        w, h = c.tex_size
        if x + w > width:
            x, y, row_h = 0, y + row_h, 0
        c.uv = (x, y)
        x += w
        row_h = max(row_h, h)
    height = y + row_h
    tex_h = 32
    while tex_h < height:
        tex_h *= 2
    return width, tex_h


# ================================================================ painting

def mix(a, b, t):
    return tuple(round(a[i] * (1 - t) + b[i] * t) for i in range(3))


class Face:
    """One face of a cube on the texture; (x, y) are face-local, drawn as seen from outside."""

    def __init__(self, tex, x0, y0, w, h):
        self.tex, self.x0, self.y0, self.w, self.h = tex, x0, y0, w, h

    def put(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            if c is None:
                self.tex.px[self.x0 + x, self.y0 + y] = (0, 0, 0, 0)
            else:
                self.tex.px[self.x0 + x, self.y0 + y] = (*c[:3], 255)

    def fill(self, c):
        for y in range(self.h):
            for x in range(self.w):
                self.put(x, y, c(x, y) if callable(c) else c)

    def draw(self, rows, pal):
        """ASCII art: each character is looked up in pal ('.' = transparent, ' ' = leave as is)."""
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch == " ":
                    continue
                if ch == ".":
                    self.put(x, y, None)
                else:
                    v = pal[ch]
                    self.put(x, y, v(x, y) if callable(v) else v)


class Texture:
    def __init__(self, size, cubes):
        self.img = Image.new("RGBA", size, (0, 0, 0, 0))
        self.px = self.img.load()
        self.cubes = {c.name: c for c in cubes}

    def face(self, cube, which):
        c = self.cubes[cube]
        u, v = c.uv
        w, h, d = c.size
        return Face(self, *{
            "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
        }[which])

    def sides(self, cube):
        return [self.face(cube, f) for f in ("right", "front", "left", "back")]

    def all_faces(self, cube):
        return [self.face(cube, f) for f in ("top", "bottom", "right", "front", "left", "back")]

    def fill(self, cube, c):
        for f in self.all_faces(cube):
            f.fill(c)

    def rows(self, cube, y0, y1, c):
        """Paint rows y0..y1 all the way around the cube's sides."""
        for f in self.sides(cube):
            for y in range(y0, y1 + 1):
                for x in range(f.w):
                    f.put(x, y, c(x, y) if callable(c) else c)


# ================================================================ warrior

def warrior_palette(hair, eyes, dress):
    """hair/eyes/dress: (base, dark, light) triples."""
    H, h, L = hair
    return {
        "H": lambda x, y: h if x % 3 == 2 else H,   # hair with soft strands
        "h": h, "L": L, "D": mix(h, (40, 25, 25), 0.4),
        "S": (252, 226, 210), "s": (238, 200, 186), "b": (246, 176, 176),
        "E": mix(eyes[1], (30, 20, 25), 0.5), "e": eyes[0], "l": eyes[2], "w": (255, 255, 255),
        "K": dress[0], "k": dress[1], "R": dress[2],
        "W": (248, 248, 252), "v": (212, 212, 228),
        "G": (184, 178, 194), "g": (128, 122, 142), "A": (226, 224, 236),
        "B": (112, 74, 58), "n": (80, 52, 44),
        "Y": (222, 172, 84), "m": (150, 98, 64),
    }


def paint_warrior(tex, P):
    hair = P["H"]
    # ---- head
    tex.fill("head", hair)
    tex.face("head", "bottom").fill(P["S"])
    tex.face("head", "front").draw([
        "HHHHHHHHHH",
        "HHHHHHHHHH",
        "HHHHHHHHHH",
        "HHHHHHHHHH",
        "HSHHSSHHSH",
        "HSEESSEESH",
        "HSweSSweSH",
        "HSllSSllSH",
        "hbSSSSSSbh",
        "hSSSSSSSSh",
    ], P)
    for side in ("right", "left"):
        f = tex.face("head", side)
        for y in range(5, 10):  # cheek / ear area next to the face
            f.put(9 if side == "right" else 0, y, P["S"])
    # ---- hair volume (outer layer)
    tex.fill("hat", None)
    tex.face("hat", "top").fill(lambda x, y: P["L"] if (x + y) % 5 == 0 else hair(x, y))
    tex.face("hat", "front").draw([
        "HHHHHHHHHH",
        "HLHHHHHLHH",
        "HHHHHHHHHH",
        "HHhHHhHHhH",
        "H.HH..HH.H",
        "H........H",
        "H........H",
        "H........H",
        "h........h",
        "..........",
    ], P)
    for side in ("right", "left"):
        f = tex.face("hat", side)
        front = 9 if side == "right" else 0
        for y in range(10):
            for x in range(10):
                if y == 9 and x % 2 == 1:
                    continue
                if x == front and y >= 4:
                    continue
                f.put(x, y, hair(x, y))
    tex.face("hat", "back").fill(lambda x, y: None if y == 9 and x % 2 == 0 else (P["L"] if y == 1 and x % 3 == 0 else hair(x, y)))
    bottom = tex.face("hat", "bottom")
    for x in range(10):  # only a fringe of hair under the outer layer, nothing under the chin
        for y in range(10):
            bottom.put(x, y, hair(x, y) if (x in (0, 9) or y == 9) else None)
    # back hair hanging below the head
    tex.fill("back_hair", hair)
    for f in tex.sides("back_hair"):
        for x in range(f.w):
            if x % 2 == 0:
                f.put(x, f.h - 1, None)
    tex.face("back_hair", "front").fill(P["h"])
    # maid headdress
    tex.fill("headdress", P["W"])
    for which in ("front", "back"):
        tex.face("headdress", which).draw([".W.W.W.W.W.", "WvWWvWWvWWv"], P)
    tex.face("headdress", "bottom").fill(P["v"])
    # twin tails with white ribbons
    for s in ("r", "l"):
        tex.fill("twintail_" + s, hair)
        tex.face("twintail_" + s, "top").fill(P["h"])
        for f in tex.sides("twintail_" + s):
            for x in range(f.w):
                if (x + (1 if s == "l" else 0)) % 2 == 0:
                    f.put(x, f.h - 1, None)
            f.put(0, 0, P["D"])
        tex.fill("ribbon_" + s, P["W"])
        for which in ("right", "left"):
            tex.face("ribbon_" + s, which).draw(["WW.WW", "WvWvW", "W.v.W"], P)
        for which in ("top", "bottom"):
            tex.face("ribbon_" + s, which).draw(["W", "W", ".", "W", "W"], P)

    # ---- body: black dress, white collar and apron bib
    tex.fill("body", P["K"])
    tex.face("body", "front").draw([
        "KWRRWK",
        "KWWWWK",
        "KWWWWK",
        "KWWWWK",
        "KWWWWK",
        "KWWWWK",
    ], P)
    tex.face("body", "back").draw(["KWKKWK", "KKWWKK", "KWKKWK", "KKKKKK", "KKKKKK", "KKKKKK"], P)
    tex.face("body", "top").draw(["KKKKKK", "KKKKKK", "KWRRWK"], P)
    # skirt: belt, apron, lace hem
    tex.fill("skirt", P["K"])
    tex.face("skirt", "front").draw([
        "GGGAAGGG",
        "KWWWWWWK",
        "KWWWWWWK",
        "vWWvvWWv",
    ], P)
    for which in ("right", "left"):
        tex.face("skirt", which).draw(["GGGGG", "KKKKK", "KkKkK", "WvWvW"], P)
    tex.face("skirt", "back").draw(["GGGGGGGG", "KKKKKKKK", "KkKKkKKk", "WvWvWvWv"], P)
    tex.face("skirt", "bottom").fill(lambda x, y: P["W"] if x in (0, 7) or y in (0, 4) else P["v"])
    # big ribbon on the back
    tex.fill("back_bow", P["K"])
    for which in ("front", "back"):
        tex.face("back_bow", which).draw(["KK..KK", "KKkkKK", "KK..KK"], P)
    for which in ("top", "bottom"):
        tex.face("back_bow", which).draw(["KK..KK"], P)
    tex.fill("bow_tails", None)
    for which in ("front", "back"):
        tex.face("bow_tails", which).draw(["K..K", "K..K", "k..k"], P)

    # ---- arms: puffed black sleeves, steel pauldrons and gauntlets
    for s in ("right_arm", "left_arm"):
        tex.fill(s, P["K"])
        tex.rows(s, 5, 5, P["S"])
        tex.face(s, "bottom").fill(P["S"])
    for s in ("pauldron_r", "pauldron_l"):
        tex.fill(s, P["G"])
        tex.face(s, "top").fill(lambda x, y: P["A"] if 0 < x < 3 and 0 < y < 3 else P["G"])
        tex.rows(s, 1, 1, P["g"])
        tex.face(s, "bottom").fill(P["g"])
    for s in ("gauntlet_r", "gauntlet_l"):
        tex.fill(s, P["G"])
        tex.rows(s, 0, 0, P["g"])
        tex.rows(s, 1, 1, lambda x, y: P["A"] if x == 1 else P["G"])
    # round shield with a bronze emblem (outer side faces +X = "left")
    tex.fill("shield", None)
    tex.face("shield", "left").draw([
        ".gGGg.",
        "gGmmGg",
        "GmYYmG",
        "GmYAmG",
        "GmYYmG",
        "gGmmGg",
        ".gGGg.",
    ], P)
    tex.face("shield", "right").draw([".gggg.", "gggggg", "gggggg", "gggggg", "gggggg", "gggggg", ".gggg."], P)
    for which in ("front", "back"):
        tex.face("shield", which).draw([".", "g", "g", "g", "g", "g", "."], P)
    for which in ("top", "bottom"):
        tex.face("shield", which).draw([".", "g", "g", "g", "g", "."], P)

    # ---- legs: white socks and brown boots with a steel plate
    for s in ("right_leg", "left_leg"):
        tex.fill(s, P["W"])
        tex.rows(s, 0, 0, P["K"])
        tex.rows(s, 2, 3, P["B"])
        tex.face(s, "bottom").fill(P["n"])
        tex.face(s, "top").fill(P["K"])
    for s in ("boot_r", "boot_l"):
        tex.fill(s, P["B"])
        tex.face(s, "front").draw(["BGB", "nnn"], P)
        for which in ("right", "left", "back"):
            tex.face(s, which).draw(["BBB", "nnn"], P)
        tex.face(s, "bottom").fill(P["n"])
        tex.face(s, "top").fill(None)


HAIR = {
    "brown": ((150, 96, 78), (114, 68, 58), (186, 132, 106)),
    "black": ((58, 50, 66), (38, 32, 44), (96, 86, 110)),
    "blonde": ((236, 200, 120), (204, 160, 86), (250, 226, 160)),
    "pink": ((240, 160, 186), (212, 118, 150), (252, 200, 214)),
    "silver": ((214, 214, 228), (170, 170, 190), (240, 240, 250)),
    "red": ((196, 72, 64), (150, 48, 44), (226, 112, 98)),
    "chestnut": ((168, 98, 62), (130, 70, 44), (202, 134, 92)),
    "lavender": ((176, 150, 214), (140, 112, 184), (206, 186, 236)),
}
EYES = {
    "brown": ((150, 80, 50), (70, 34, 30), (214, 136, 74)),
    "blue": ((70, 120, 210), (30, 50, 110), (130, 180, 240)),
    "green": ((60, 150, 90), (24, 70, 44), (120, 200, 130)),
    "red": ((200, 60, 70), (90, 20, 30), (240, 120, 120)),
    "purple": ((140, 90, 200), (60, 30, 100), (190, 150, 240)),
    "amber": ((210, 140, 50), (110, 60, 20), (246, 196, 100)),
}
DRESS = {
    "black": ((62, 48, 54), (40, 30, 36), (28, 22, 26)),
    "navy": ((52, 60, 104), (34, 40, 74), (24, 28, 52)),
    "wine": ((110, 40, 58), (78, 26, 40), (54, 18, 28)),
}
# colourway 0 is the reference design
WARRIOR_COLOURWAYS = [
    ("brown", "brown", "black"), ("black", "red", "black"), ("blonde", "blue", "navy"), ("pink", "purple", "black"),
    ("silver", "blue", "navy"), ("red", "amber", "black"), ("chestnut", "green", "wine"), ("lavender", "purple", "wine"),
]

JOBS = {
    "warrior": (warrior_geometry, paint_warrior,
                [warrior_palette(HAIR[h], EYES[e], DRESS[d]) for h, e, d in WARRIOR_COLOURWAYS]),
}


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(GEO_DIR, exist_ok=True)
    for job, (geometry, paint, palettes) in JOBS.items():
        if os.path.exists(os.path.join(ROOT, "models", job + ".bbmodel")):
            print(job, "has a Blockbench model, use tools/import_bbmodel.py instead")
            continue
        parts = geometry()
        size = pack(parts)
        cubes = [c for p in parts for c in p.all_cubes()]
        with open(os.path.join(GEO_DIR, job + ".json"), "w") as f:
            json.dump({"texture": list(size), "parts": [p.to_json() for p in parts]}, f, indent=1)
        assert len(palettes) == COLOURWAYS
        for i, pal in enumerate(palettes):
            tex = Texture(size, cubes)
            paint(tex, pal)
            tex.img.save(os.path.join(TEX_DIR, f"{job}_{i}.png"))
        print(job, "texture", size, "cubes", len(cubes))


if __name__ == "__main__":
    main()
