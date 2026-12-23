#!/usr/bin/env python3
"""Generates the red crystal, its cluster and the lamp of the Crimson Soul, its two traps and its arrow: pictures, models,
drops and names, and the name of the dungeon. The crystals are those of the caverns in another colour.

    python3 tools/gen_blood_crystal.py
"""
import json, math, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
ASSETS, DATA = f"assets/{MOD}", f"data/{MOD}"
TEX = os.path.join(ROOT, ASSETS, "textures/block")
RED = ["#4a0614", "#8f1028", "#d42440", "#ff6a78", "#ffe0dc"]  # dark -> light
SOFT = ["#7c0f24", "#a51b34", "#c92c45", "#e64d60", "#ff9ca0"]  # for whole blocks of it
IRON = ["#1c1418", "#33262c", "#4d3a40"]


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def read(path): return json.load(open(os.path.join(ROOT, path), encoding="utf-8"))
def mod(name): return f"{MOD}:{name}"
def mc(name): return f"minecraft:{name}"
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


# ------------------------------------------------------------------ pictures
def recolour(source, target, shades):
    """Step by step from the darkest to the lightest colour of the picture."""
    img = Image.open(os.path.join(TEX, source)).convert("RGBA")
    light = lambda p: 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]
    steps = sorted({p[:3] for p in img.getdata() if p[3]}, key=light)
    colour = {c: rgb(shades[round(i * (len(shades) - 1) / max(1, len(steps) - 1))]) for i, c in enumerate(steps)}
    img.putdata([colour[p[:3]] + (p[3],) if p[3] else (0, 0, 0, 0) for p in img.getdata()])
    img.save(os.path.join(TEX, target))


recolour("azure_crystal.png", "blood_crystal.png", SOFT)
recolour("rose_cluster.png", "blood_cluster.png", RED)
lamp = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        edge, heart = max(dx, dy), dx + dy
        if edge > 6.6: c = IRON[2 if (x + y) % 5 else 1]
        elif edge > 5.6 or abs(dx - dy) < 0.6 and heart > 7: c = IRON[0]
        else: c = RED[4 if heart < 3 else 3 if heart < 5.5 else 2 if heart < 8.5 else 1]
        lamp.putpixel((x, y), rgb(c) + (255,))
lamp.save(os.path.join(TEX, "blood_lamp.png"))



def picture(path, size, paint):
    img = Image.new("RGBA", size)
    paint(lambda x, y, c, a=255: img.putpixel((x, y), rgb(c) + (a,)))
    os.makedirs(os.path.dirname(os.path.join(ROOT, ASSETS, path)), exist_ok=True)
    img.save(os.path.join(ROOT, ASSETS, path))


def seams(line, shine, alpha):
    """Cracks in the floor, out of which it will come."""
    def paint(px):
        for cx, cy in ((3, 3), (8, 5), (13, 3), (4, 8), (11, 9), (2, 13), (8, 13), (13, 13)):
            for dx, dy in ((0, 0), (1, 1), (-1, 1), (1, -1), (-1, 0)):
                if 0 <= cx + dx < 16 and 0 <= cy + dy < 16: px(cx + dx, cy + dy, line, alpha)
            px(cx, cy, shine)
    return paint


def points(px):
    """Three tall splinters in a row."""
    for cx, top, half in ((3, 5, 2), (8, 2, 3), (13, 6, 2)):
        for y in range(top, 16):
            wide = min(half, (y - top) // 2 + (y > top))
            for x in range(cx - wide, cx + wide + 1):
                if 0 <= x < 16:
                    side = (x - cx) / max(1, wide)
                    px(x, y, RED[4] if y < top + 2 else RED[3] if side < -0.3 else RED[2] if side < 0.4 else RED[1])


def heart(core, ring, alpha):
    """What beats in a crystal that drains life."""
    def paint(px):
        for y in range(16):
            for x in range(16):
                q = abs(x - 7.5) + abs(y - 7.5)
                if q < 3: px(x, y, core)
                elif q < 5: px(x, y, ring, alpha)
                elif 6 < q < 7.5: px(x, y, ring, alpha // 2)
    return paint


def arrow(px):
    """The picture of an arrow (see the game's own): the shaft from its end to its tip, below it the end from behind."""
    for x in range(16):
        thick = 2 if x > 12 else 1 if x > 9 or x < 4 else 0
        for y in range(2 - thick, 3 + (thick if thick < 2 else 1)):
            if 0 <= y < 5: px(x, y, RED[4] if x > 13 else RED[3] if y == 2 else RED[2] if y < 2 else RED[1])
    for i in range(5):
        px(i, 5 + i, RED[3]); px(4 - i, 5 + i, RED[2])


picture("textures/block/blood_spikes.png", (16, 16), seams("#4a0614", "#8f1028", 200))
picture("textures/block/blood_spikes_warn.png", (16, 16), seams("#d42440", "#ffe0dc", 255))
picture("textures/block/blood_spikes_off.png", (16, 16), seams("#77777c", "#8a8a90", 110))
picture("textures/block/blood_points.png", (16, 16), points)
picture("textures/block/leech_heart.png", (16, 16), heart("#ff6a78", "#4a0614", 255))
picture("textures/block/leech_heart_warn.png", (16, 16), heart("#ffe0dc", "#8f1028", 255))
picture("textures/block/leech_heart_lit.png", (16, 16), heart("#ffffff", "#ffe0dc", 255))
picture("textures/block/leech_heart_off.png", (16, 16), heart("#1c1418", "#4d3a40", 255))
picture("textures/entity/projectiles/blood_arrow.png", (32, 32), arrow)
grey = Image.open(os.path.join(TEX, "blood_crystal.png")).convert("RGBA")  # a crystal that is dead
grey.putdata([(int(l * 0.62) + 18, int(l * 0.55) + 14, int(l * 0.58) + 16, a) for r, g, b, a in grey.getdata() for l in [0.5 * r + 0.3 * g + 0.2 * b]])
grey.save(os.path.join(TEX, "leech_dead.png"))

# ------------------------------------------------------------------ the traps (see tools/gen_dungeon.py for how the others are made)
FLOORS = [mc("block/polished_andesite"), mc("block/polished_deepslate"), mc("block/polished_blackstone"), mod("block/abyss_tiles"), mc("block/polished_tuff"), mc("block/polished_deepslate"), mc("block/deepslate_tiles")]
SIDES = ("north", "south", "west", "east")


def planes(texture, low, high):
    """Four upright planes, crossed."""
    out = []
    for a, b in (((0, low, 4), (16, high, 4)), ((0, low, 12), (16, high, 12)), ((4, low, 0), (4, high, 16)), ((12, low, 0), (12, high, 16))):
        out.append({"from": list(a), "to": list(b), "shade": False, "light_emission": 10, "faces": {f: {"uv": [0, 0, 16, 16], "texture": texture} for f in (("north", "south") if a[2] == b[2] else ("east", "west"))}})
    return out


def cube(name, base, overlay, faces, more=(), textures=()):
    write(f"{ASSETS}/models/block/{name}.json", {"parent": mc("block/block"), "textures": {"particle": base, "base": base, "overlay": mod(f"block/{overlay}"), **dict(textures)}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#base", "cullface": f} for f in ("down", "up", *SIDES)}},
        {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#overlay", "cullface": f} for f in faces}}, *more]})
    return {"model": mod(f"block/{name}")}


spikes, leeches = {}, {}
for t, floor in enumerate(FLOORS):
    for armed in ("true", "false"):
        for phase in range(3):
            state = "_off" if armed == "false" else ("", "_warn", "_out")[phase]
            key = f"armed={armed},phase={phase},theme={t}"
            out = state == "_out"
            spikes[key] = cube(f"blood_spikes_{t}{state}", floor, "blood_spikes" + ("_warn" if out else state), ("up",), planes("#points", 16, 32) if out else (), {"points": mod("block/blood_points")} if out else {})
            state = "_off" if armed == "false" else ("", "_warn", "_lit")[phase]
            leeches[key] = cube(f"leech_crystal{state}", mod("block/leech_dead" if armed == "false" else "block/blood_crystal"), f"leech_heart{state}", SIDES,
                                planes("#points", 16, 30) if armed == "true" else (), {"points": mod("block/blood_points")} if armed == "true" else {})
write(f"{ASSETS}/blockstates/blood_spikes.json", {"variants": spikes})
write(f"{ASSETS}/blockstates/leech_crystal.json", {"variants": leeches})

# ------------------------------------------------------------------ models, drops, tags
for name in ("blood_crystal", "blood_lamp"):
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": {"": {"model": mod(f"block/{name}")}}})
    write(f"{ASSETS}/models/block/{name}.json", {"parent": mc("block/cube_all"), "textures": {"all": mod(f"block/{name}")}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": mod(f"block/{name}")}})
for path in ("blockstates/{}.json", "models/block/{}.json", "models/item/{}.json", "items/{}.json"):
    text = json.dumps(read(f"{ASSETS}/{path.format('rose_cluster')}"))
    write(f"{ASSETS}/{path.format('blood_cluster')}", json.loads(text.replace("rose_cluster", "blood_cluster")))
for name in ("blood_crystal", "blood_cluster", "blood_lamp"):
    text = json.dumps(read(f"{DATA}/loot_table/blocks/rose_crystal.json"))
    write(f"{DATA}/loot_table/blocks/{name}.json", json.loads(text.replace("rose_crystal", name)))
tag = "data/minecraft/tags/block/mineable/pickaxe.json"
values = read(tag)["values"]
write(tag, {"values": values + [v for v in map(mod, ("blood_crystal", "blood_cluster", "blood_lamp")) if v not in values]})

# ------------------------------------------------------------------ names
for lang, names in {
    "ja_jp": {f"block.{MOD}.blood_crystal": "血晶", f"block.{MOD}.blood_cluster": "血晶の芽", f"block.{MOD}.blood_lamp": "血晶のランプ",
              f"entity.{MOD}.crystal_spike": "結晶の棘", f"entity.{MOD}.blood_arrow": "血晶の矢",
              f"block.{MOD}.blood_spikes": "血晶の棘の床", f"block.{MOD}.leech_crystal": "命を吸う結晶", f"dungeon.{MOD}.blood": "血晶の魂"},
    "en_us": {f"block.{MOD}.blood_crystal": "Blood Crystal", f"block.{MOD}.blood_cluster": "Blood Crystal Cluster", f"block.{MOD}.blood_lamp": "Blood Lamp",
              f"entity.{MOD}.crystal_spike": "Crystal Spike", f"entity.{MOD}.blood_arrow": "Crystal Splinter",
              f"block.{MOD}.blood_spikes": "Rising Crystal", f"block.{MOD}.leech_crystal": "Leech Crystal", f"dungeon.{MOD}.blood": "Crimson Soul"},
}.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**read(path), **names})
print("blood crystal written")
