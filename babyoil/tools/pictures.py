"""pictures.py: draws all pictures of the mod but the skull, and writes its models. Needs PIL, numpy."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

HOME = Path(__file__).parent.parent / "src/main/resources/assets/babyoil"
FONT = {"B": "110 101 110 101 110", "A": "010 101 111 101 101", "Y": "101 101 010 010 010", "O": "010 101 101 101 010", "I": "1 1 1 1 1", "L": "100 100 100 100 111"}
CAP, CAP2, CAP3 = (246, 150, 190), (226, 112, 160), (255, 190, 216)
OIL, OIL2, OIL3 = (244, 205, 138), (224, 174, 102), (255, 232, 186)
WHITE, INK = (255, 250, 248), (214, 84, 140)


def save(name, px):
    Image.fromarray(px).save(HOME / "textures" / name)


def put(px, x, y, w, h, c, a=255):
    px[y:y + h, x:x + w] = (*c, a)


def word(px, text, x, y, c):
    for letter in text:
        rows = FONT[letter].split()
        for dy, row in enumerate(rows):
            for dx, on in enumerate(row):
                if on == "1":
                    px[y + dy, x + dx] = (*c, 255)
        x += len(rows[0]) + 1


def bottle():
    """32 x 32, as it is seen from the front: cap, shoulders, body with a label."""
    px = np.zeros((32, 32, 4), np.uint8)
    put(px, 12, 0, 8, 5, CAP); put(px, 12, 0, 2, 5, CAP3); put(px, 18, 0, 2, 5, CAP2); put(px, 12, 4, 8, 1, CAP2)
    put(px, 13, 5, 6, 2, OIL2)
    put(px, 9, 7, 14, 1, OIL); put(px, 8, 8, 16, 1, OIL); put(px, 7, 9, 18, 23, OIL)
    put(px, 7, 9, 2, 23, OIL3); put(px, 23, 9, 2, 23, OIL2); put(px, 7, 30, 18, 2, OIL2); put(px, 9, 7, 3, 2, OIL3)
    put(px, 8, 12, 17, 15, WHITE); put(px, 8, 12, 17, 1, CAP); put(px, 8, 26, 17, 1, CAP)
    word(px, "BABY", 9, 14, INK)
    word(px, "OIL", 11, 20, INK)
    return px


def puddle(random):
    """32 x 32, no edge: it goes on in the next one."""
    yy, xx = np.mgrid[0:32, 0:32] / 32 * 2 * np.pi
    f = np.zeros((32, 32))
    for _ in range(9):
        a, b = random.integers(-3, 4, 2)
        f += np.sin(a * xx + b * yy + random.uniform(0, 7)) / (1 + np.hypot(a, b))
    f = (f - f.min()) / np.ptp(f)
    px = np.zeros((32, 32, 4), np.uint8)
    steps = [(224, 172, 96, 165), (236, 188, 112, 160), (246, 206, 136, 160), (255, 224, 164, 175)]
    for i, c in enumerate(steps):
        px[f >= [0, 0.3, 0.55, 0.78][i]] = c
    px[f > 0.93] = (255, 250, 232, 230)
    return px


def rain(random):
    """64 x 256, like that of the game: threads that fall."""
    px = np.zeros((256, 64, 4), np.uint8)
    for _ in range(46):
        x, y, long = random.integers(0, 64), random.integers(0, 256), random.integers(10, 30)
        for i in range(long):
            px[(y + i) % 256, x] = (*(OIL3 if i > long - 4 else OIL), int(70 + 170 * i / long))
        if random.random() < 0.5:
            px[(y + long - 2) % 256, (x + 1) % 64] = (*OIL2, 220)
    return px


def soap():
    px = np.zeros((16, 16, 4), np.uint8)
    pink, dark, light = (255, 176, 208), (226, 128, 172), (255, 214, 232)
    put(px, 2, 6, 12, 7, pink); put(px, 3, 5, 10, 9, pink); put(px, 3, 12, 10, 2, dark); put(px, 2, 11, 12, 2, dark); put(px, 3, 5, 10, 1, light); put(px, 2, 6, 2, 4, light)
    put(px, 5, 7, 6, 3, light); put(px, 6, 8, 4, 1, dark)
    for x, y, s in ((10, 1, 3), (5, 2, 2), (13, 3, 2)):
        put(px, x, y, s, s, (214, 240, 255)); put(px, x, y, 1, 1, (255, 255, 255))
    return px


def egg():
    px = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / (4.3 + 0.12 * y)) ** 2 + ((y - 8.3) / 6.8) ** 2
            if d < 1:
                px[y, x] = (*(OIL2 if d > 0.72 else OIL if x > 5 else OIL3), 255)
    for x, y in ((5, 4), (10, 6), (6, 10), (11, 11), (8, 8), (4, 8), (9, 13)):
        put(px, x, y, 1 + x % 2, 1 + y % 2, CAP)
    return px


def text(path, what):
    (HOME / path).write_text(json.dumps(what, indent=2) + "\n")


def box(a, b, faces, **more):
    """faces: name: uv in points of the 32 x 32 picture."""
    return {"from": a, "to": b, "faces": {n: {"uv": [v / 2 for v in uv], "texture": "#bottle"} for n, uv in faces.items()}, **more}


def models():
    side, glass = [7, 9, 9, 32], [8, 8, 10, 10]
    body = {"south": [7, 9, 25, 32], "north": [7, 9, 25, 32], "east": [20, 28, 25, 29], "west": [20, 28, 25, 29], "up": glass, "down": [8, 30, 12, 32]}
    text("models/block/baby_oil.json", {
        "parent": "block/block",
        "textures": {"bottle": "babyoil:block/baby_oil", "particle": "babyoil:block/baby_oil"},
        "elements": [
            box([3.5, 0, 5.5], [12.5, 11.5, 10.5], body),
            box([4.5, 11.5, 6], [11.5, 12.5, 10], {n: [9, 7, 23, 9] for n in ("south", "north", "east", "west")} | {"up": glass}),
            box([6.5, 12.5, 6.7], [9.5, 13.5, 9.3], {n: [13, 5, 19, 7] for n in ("south", "north", "east", "west")}),
            box([6, 13.5, 6.2], [10, 16, 9.8], {n: [12, 0, 20, 5] for n in ("south", "north", "east", "west")} | {"up": [14, 1, 17, 3], "down": [14, 4, 18, 5]})]})
    text("models/item/baby_oil.json", {"parent": "item/generated", "textures": {"layer0": "babyoil:item/baby_oil"}})
    for n in ("soap", "oil_golem_spawn_egg"):
        text(f"models/item/{n}.json", {"parent": "item/generated", "textures": {"layer0": f"babyoil:item/{n}"}})
    for n in ("baby_oil", "soap", "oil_golem_spawn_egg"):
        text(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"babyoil:item/{n}"}})
    text("blockstates/baby_oil.json", {"variants": {f"facing={f}": {"model": "babyoil:block/baby_oil", "y": 90 * i} for i, f in enumerate(("south", "west", "north", "east"))}})
    # a puddle: its middle, and to every side either on to the next one or an edge that is not straight
    flat = {"textures": {"oil": "babyoil:block/oil", "particle": "babyoil:block/oil"}, "ambientocclusion": False}

    def lie(*areas):
        return flat | {"elements": [{"from": [a, 0.4, b], "to": [c, 0.4, d], "shade": False, "faces": {"up": {"uv": [a, b, c, d], "texture": "#oil"}}} for a, b, c, d in areas]}
    text("models/block/puddle.json", lie((2, 2, 14, 14)))
    text("models/block/puddle_on.json", lie((2, 0, 14, 2)))
    text("models/block/puddle_edge.json", lie((3, 1, 8, 2), (5, 0.5, 7, 1), (10, 1, 13, 2)))
    parts = [{"apply": {"model": "babyoil:block/puddle"}}]
    for i, f in enumerate(("north", "east", "south", "west")):
        turn = {"y": 90 * i, "uvlock": True} if i else {}
        parts += [{"when": {f: "true"}, "apply": {"model": "babyoil:block/puddle_on"} | turn}, {"when": {f: "false"}, "apply": {"model": "babyoil:block/puddle_edge"} | turn}]
    # the corner between two sides that go on
    text("models/block/puddle_corner.json", lie((14, 0, 16, 2)))
    for i, (a, b) in enumerate((("north", "east"), ("east", "south"), ("south", "west"), ("west", "north"))):
        parts.append({"when": {a: "true", b: "true"}, "apply": {"model": "babyoil:block/puddle_corner"} | ({"y": 90 * i, "uvlock": True} if i else {})})
    text("blockstates/puddle.json", {"multipart": parts})
    faces = {n: {"uv": [0, 2, 16, 16], "texture": "#oil", "cullface": n} for n in ("north", "south", "east", "west")}
    text("models/block/pool.json", flat | {"elements": [{"from": [0, 0, 0], "to": [16, 14, 16], "faces": faces | {"up": {"uv": [0, 0, 16, 16], "texture": "#oil"}, "down": {"uv": [0, 0, 16, 16], "texture": "#oil", "cullface": "down"}}}]})
    text("blockstates/pool.json", {"variants": {"": {"model": "babyoil:block/pool"}}})


random = np.random.default_rng(5)
save("block/baby_oil.png", bottle()); save("item/baby_oil.png", bottle())
save("block/oil.png", puddle(random)); save("rain.png", rain(random)); save("item/soap.png", soap()); save("item/oil_golem_spawn_egg.png", egg())
models()
