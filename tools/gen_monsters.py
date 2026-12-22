#!/usr/bin/env python3
"""Generates the names and spawn egg pictures of the monsters of the mossy ruins. Their models are imported by
tools/import_bbmodel.py from models/monsters/, and what they do is in com.delversrealm.enemy.

    python3 tools/gen_monsters.py
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
ASSETS = f"assets/{MOD}"


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


# name, Japanese, English, egg colour, spot colour
MONSTERS = [("ruin_soldier", "苔石の兵士", "Mossstone Soldier", "#5a6b3a", "#c9b46a"),
            ("ruin_archer", "苔石の射手", "Mossstone Archer", "#33491f", "#5fe08f"),
            ("ruin_golem", "苔石のゴーレム", "Mossstone Golem", "#6d6f66", "#e8a63a"),
            ("ruin_acolyte", "遺跡の侍祭", "Ruin Acolyte", "#2f4a45", "#66dca8"),
            ("ruin_seraph", "遺跡の守護天使", "Ruin Seraph", "#4d5248", "#3fe0a0"),
            ("ruin_knight_lord", "城塞の王", "Lord of the Fortress", "#4c5358", "#d9a32e")]
EGG = ["................", ".....oooooo.....", "....obbbbbbo....", "...obbsbbbbbo...", "...obbbbbssbo...", "..obbbbbbssbbo..", "..obssbbbbbbbo..",
       "..obssbbbbbbbo..", "..obbbbbsbbbbo..", "..obbbbbbbbsbo..", "...obbsbbbbbo...", "...obbbbbssbo...", "....obbbbbbo....", ".....oooooo.....",
       "................", "................"]

names = {"ja_jp": {}, "en_us": {}}
for name, ja, en, base, spot in MONSTERS:
    img = Image.new("RGBA", (16, 16))
    rnd = random.Random(name)
    for y, row in enumerate(EGG):
        for x, ch in enumerate(row):
            if ch == "o": img.putpixel((x, y), tuple(v // 2 for v in rgb(base)) + (255,))
            elif ch == "s": img.putpixel((x, y), rgb(spot) + (255,))
            elif ch == "b": img.putpixel((x, y), tuple(min(255, max(0, v + rnd.choice((-8, 0, 8)))) for v in rgb(base)) + (255,))
    path = os.path.join(ROOT, ASSETS, "textures/item", f"{name}_spawn_egg.png")
    img.save(path)
    write(f"{ASSETS}/models/item/{name}_spawn_egg.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}_spawn_egg"}})
    write(f"{ASSETS}/items/{name}_spawn_egg.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}_spawn_egg"}})
    for lang, label, egg in (("ja_jp", ja, f"{ja}のスポーンエッグ"), ("en_us", en, f"{en} Spawn Egg")):
        names[lang][f"entity.{MOD}.{name}"] = label
        names[lang][f"item.{MOD}.{name}_spawn_egg"] = egg
for lang, add in names.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **add})
