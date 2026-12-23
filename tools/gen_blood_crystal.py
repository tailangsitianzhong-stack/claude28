#!/usr/bin/env python3
"""Generates the red crystal, its cluster and the lamp of the Crimson Soul: pictures, models, drops and names, and the
name of the dungeon. The crystals are those of the caverns in another colour.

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
              f"entity.{MOD}.crystal_spike": "結晶の棘", f"dungeon.{MOD}.blood": "血晶の魂"},
    "en_us": {f"block.{MOD}.blood_crystal": "Blood Crystal", f"block.{MOD}.blood_cluster": "Blood Crystal Cluster", f"block.{MOD}.blood_lamp": "Blood Lamp",
              f"entity.{MOD}.crystal_spike": "Crystal Spike", f"dungeon.{MOD}.blood": "Crimson Soul"},
}.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**read(path), **names})
print("blood crystal written")
