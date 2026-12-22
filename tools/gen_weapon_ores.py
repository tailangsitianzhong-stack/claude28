#!/usr/bin/env python3
"""Generates the three ores of the new weapons, one per dimension (Phase 4-1): data, loot, models, textures and names.
The biomes that hold them belong to the dimensions' own generators, which list the placed features written here.

    python3 tools/gen_weapon_ores.py
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
DATA, ASSETS = f"data/{MOD}", f"assets/{MOD}"


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name): return f"{MOD}:{name}"
def mc(name): return f"minecraft:{name}"


def add_tag(path, *values):
    """Other generators own some of these files; keep what they wrote."""
    full = os.path.join(ROOT, f"data/{path}.json")
    old = json.load(open(full))["values"] if os.path.exists(full) else []
    write(f"data/{path}.json", {"values": old + [v for v in values if v not in old]})


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def save(img, path):
    full = os.path.join(ROOT, ASSETS, "textures", path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


def paint(img, rows, colours, at=(0, 0)):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".": img.putpixel((at[0] + x, at[1] + y), rgb(colours[ch]) + (255,))


def ore_texture(name, stone, shapes, colours, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), rgb(stone[min(3, (x // 4 + y // 2) % 3 + rnd.choice((0, 0, 1)))]) + (255,))
    for at, rows in shapes:
        paint(img, rows, colours, at)
    save(img, f"block/{name}.png")


def icon(name, rows, colours):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    img = Image.new("RGBA", (16, 16))
    paint(img, rows, colours)
    save(img, f"item/{name}.png")


# ------------------------------------------------------------------ the ores
# name, item, tool tag, placed feature, tries per chunk, vein size, y range
ORES = [
    ("thunder_crystal_ore", "thunder_crystal", "needs_iron_tool", "caverns_ore_thunder", 6, 4, (5, 186)),
    ("sun_iron_ore", "sun_iron", "needs_diamond_tool", "ruins_ore_sun_iron", 8, 4, (5, 120)),
    ("umbral_crystal_ore", "umbral_crystal", "needs_diamond_tool", "abyss_ore_umbral", 7, 4, (5, 110)),
]

for ore, item, tool, placed, tries, size, (low, high) in ORES:
    write(f"{DATA}/worldgen/configured_feature/ore_{item}.json", {"type": mc("ore"), "config": {
        "discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
            {"target": {"predicate_type": mc("tag_match"), "tag": mc(t)}, "state": {"Name": mod(ore)}}
            for t in ("stone_ore_replaceables", "deepslate_ore_replaceables")]}})
    write(f"{DATA}/worldgen/placed_feature/{placed}.json", {"feature": mod(f"ore_{item}"), "placement": [
        {"type": mc("count"), "count": tries}, {"type": mc("in_square")},
        {"type": mc("height_range"), "height": {"type": mc("uniform"), "min_inclusive": {"absolute": low}, "max_inclusive": {"absolute": high}}},
        {"type": mc("biome")}]})
    add_tag("minecraft/tags/block/mineable/pickaxe", mod(ore))
    add_tag(f"minecraft/tags/block/{tool}", mod(ore))
    add_tag("c/tags/block/ores", mod(ore))
    add_tag("c/tags/item/ores", mod(ore))
    write(f"{DATA}/loot_table/blocks/{ore}.json", {"type": mc("block"), "random_sequence": mod(f"blocks/{ore}"), "pools": [{
        "rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": mc("alternatives"), "children": [
            {"type": mc("item"), "name": mod(ore), "conditions": [{"condition": mc("match_tool"), "predicate": {"predicates": {
                "minecraft:enchantments": [{"enchantments": mc("silk_touch"), "levels": {"min": 1}}]}}}]},
            {"type": mc("item"), "name": mod(item), "functions": [
                {"function": mc("apply_bonus"), "enchantment": mc("fortune"), "formula": mc("ore_drops")},
                {"function": mc("explosion_decay")}]}]}]}]})
    write(f"{ASSETS}/blockstates/{ore}.json", {"variants": {"": {"model": mod(f"block/{ore}")}}})
    write(f"{ASSETS}/models/block/{ore}.json", {"parent": mc("block/cube_all"), "textures": {"all": mod(f"block/{ore}")}})
    write(f"{ASSETS}/items/{ore}.json", {"model": {"type": mc("model"), "model": mod(f"block/{ore}")}})
    write(f"{ASSETS}/models/item/{item}.json", {"parent": mc("item/generated"), "textures": {"layer0": mod(f"item/{item}")}})
    write(f"{ASSETS}/items/{item}.json", {"model": {"type": mc("model"), "model": mod(f"item/{item}")}})

# ------------------------------------------------------------------ names
NAMES = {
    "ja_jp": {"block.delversrealm.thunder_crystal_ore": "雷晶鉱石", "item.delversrealm.thunder_crystal": "雷晶",
              "block.delversrealm.sun_iron_ore": "陽鉄鉱石", "item.delversrealm.sun_iron": "陽鉄",
              "block.delversrealm.umbral_crystal_ore": "冥晶鉱石", "item.delversrealm.umbral_crystal": "冥晶"},
    "en_us": {"block.delversrealm.thunder_crystal_ore": "Thunder Crystal Ore", "item.delversrealm.thunder_crystal": "Thunder Crystal",
              "block.delversrealm.sun_iron_ore": "Sun Iron Ore", "item.delversrealm.sun_iron": "Sun Iron",
              "block.delversrealm.umbral_crystal_ore": "Umbral Crystal Ore", "item.delversrealm.umbral_crystal": "Umbral Crystal"},
}
for lang, names in NAMES.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **names})

# ------------------------------------------------------------------ textures
# blue-white bolts in the dark stone of the caverns
BOLT = ["..ow", ".owb", "obb.", ".wo.", "o..."]
ore_texture("thunder_crystal_ore", ["#46464c", "#4f4f56", "#58585f", "#616168"],
            [((1, 1), BOLT), ((10, 0), BOLT), ((6, 6), BOLT), ((1, 10), BOLT), ((11, 9), BOLT)],
            {"o": "#1e3f8f", "b": "#4fa8ff", "w": "#f2fdff"}, 21)
# round vermilion lumps with a bright heart in the grey stone of the ruins
LUMP = [".oo.", "orro", "oryo", ".oo."]
ore_texture("sun_iron_ore", ["#6a6a6c", "#747476", "#7e7e80", "#88888b"],
            [((2, 1), LUMP), ((10, 2), LUMP), ((6, 6), LUMP), ((1, 10), LUMP), ((10, 11), LUMP)],
            {"o": "#5c1408", "r": "#e0451c", "y": "#ffc95a"}, 22)
# crimson shards in the deep stone of the abyss
SHARD = ["..o.", ".owo", ".oco", "occo", "oco.", ".o.."]
ore_texture("umbral_crystal_ore", ["#2b2a31", "#33323a", "#3b3a43", "#43424c"],
            [((1, 1), SHARD), ((10, 1), SHARD), ((5, 6), SHARD), ((11, 9), SHARD), ((0, 9), SHARD)],
            {"o": "#3a0612", "c": "#d81f45", "w": "#ffb8c4"}, 23)

icon("thunder_crystal", [
    "................", ".........oooo...", "........owwbo...", ".......owwbbo...", "......owwbbo....", ".....owwbbo.....", "....owwbbbooooo.", "...owwwwbbbbbbo.",
    "...ooooowwbbbo..", ".......owwbbo...", "......owwbbo....", ".....owbbbo.....", ".....owbbo......", "....owbbo.......", "....ooooo.......", "................"],
    {"o": "#122a66", "b": "#4fa8ff", "w": "#f2fdff"})
icon("sun_iron", [
    "................", "................", "......oooo......", "....ooyyyroo....", "...oyywyrrrro...", "...oywyrrrrrdo..", "..oyyyrrrrrrdo..", "..oyrrrrrrrrddo.",
    "..orrrrrrrrdddo.", "...orrrrrrddddo.", "...orrrrrddddo..", "....odrrddddo...", ".....oodddoo....", ".......ooo......", "................", "................"],
    {"o": "#4a1006", "r": "#e0451c", "y": "#ff8a2a", "w": "#ffe39a", "d": "#9c2a10"})
icon("umbral_crystal", [
    "................", "........oo......", ".......owco.....", "......owccdo....", "......owccdo....", "..oo..owccdo....", ".owco.owccdo....", ".owcdoowccdo.oo.",
    ".owcdoowccdooco.", ".owcdoowccdowdo.", ".owcddowccdocdo.", "..occddccdddcdo.", "..odccddcdddddo.", "...oodddddddoo..", ".....ooooooo....", "................"],
    {"o": "#2a040e", "c": "#d81f45", "w": "#ff9cac", "d": "#8c0f2c"})
