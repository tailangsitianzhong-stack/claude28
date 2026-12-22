#!/usr/bin/env python3
"""Generates the data of the three weapons of the realms (Phase 4-2): recipes, tags, names and stand-in pictures.
What the weapons do is in com.delversrealm.item.RealmWeapons.

The models are made by somebody else (docs/WEAPON_MODELS.md). When one arrives, put it in place of the stand-in and take
the weapon out of STAND_INS below, so that running this again does not overwrite it.

    python3 tools/gen_weapons.py
"""
import json, os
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


# ------------------------------------------------------------------ recipes: five of the material around a core, on a stick
WEAPONS = {"thunder_sword": ("thunder_crystal", "mana_crystal_block"),
           "sun_greatsword": ("sun_iron", "ruin_sigil"),
           "umbral_scythe": ("umbral_crystal", "abyss_sigil")}
for name, (material, core) in WEAPONS.items():
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": ["MMM", "MCM", " S "],
          "key": {"M": mod(material), "C": mod(core), "S": mc("stick")}, "result": {"id": mod(name)}})

# ------------------------------------------------------------------ tags
# The greatsword cuts all around by itself, so it is no "sword" (those sweep), but takes the same enchantments.
write("data/minecraft/tags/item/swords.json", {"values": [mod("thunder_sword"), mod("umbral_scythe")]})
write("data/minecraft/tags/item/enchantable/melee_weapon.json", {"values": [mod("sun_greatsword")]})
write("data/minecraft/tags/item/enchantable/durability.json", {"values": [mod("sun_greatsword")]})
write("data/c/tags/item/tools/melee_weapon.json", {"values": [mod(n) for n in WEAPONS]})

# ------------------------------------------------------------------ names
NAMES = {
    "ja_jp": {"thunder_sword": "雷晶の剣", "thunder_sword.lore": "4回当てるごとに、周りの敵3体まで雷が飛ぶ",
              "sun_greatsword": "陽鉄の大剣", "sun_greatsword.lore": "周りの敵をまとめて斬り、火をつける",
              "umbral_scythe": "冥晶の大鎌", "umbral_scythe.lore": "敵を倒すと体力が2ハート回復する"},
    "en_us": {"thunder_sword": "Thunder Sword", "thunder_sword.lore": "Every 4th hit sends lightning into up to 3 enemies nearby",
              "sun_greatsword": "Sun Greatsword", "sun_greatsword.lore": "Cuts all enemies around you and sets them on fire",
              "umbral_scythe": "Umbral Scythe", "umbral_scythe.lore": "Each kill restores 2 hearts"},
}
for lang, names in NAMES.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **{f"item.{MOD}.{k}": v for k, v in names.items()}})


# ------------------------------------------------------------------ stand-in pictures
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def line(px, a, b, colour):
    n = max(abs(b[0] - a[0]), abs(b[1] - a[1]), 1)
    for i in range(n + 1):
        px[(round(a[0] + (b[0] - a[0]) * i / n), round(a[1] + (b[1] - a[1]) * i / n))] = colour


def outline(px, colour):
    for x, y in list(px):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, y + dy) not in px: px[(x + dx, y + dy)] = colour


def grip(px, dark, light):
    line(px, (1, 13), (4, 10), light)
    line(px, (1, 14), (5, 10), dark)


def thunder():
    px = {}
    for d, c in ((0, "#4fa8ff"), (1, "#f2fdff")): line(px, (5 + d, 9), (13, 1 + d) if d else (13, 1), c)
    line(px, (6, 10), (14, 2), "#4fa8ff")
    outline(px, "#122a66")
    line(px, (3, 8), (7, 12), "#6fd6c8")
    grip(px, "#5a4030", "#7a5a44")
    return px


def greatsword():
    px = {}
    for d, c in ((-1, "#ffe39a"), (0, "#ff8a2a"), (1, "#e0451c")):
        line(px, (6 + d, 8 + d) if d <= 0 else (7, 9), (13, 1) if d < 0 else (13 + d, 1 + d), c)
        line(px, (6 + d, 9 + d), (13 + d if d < 1 else 14, 2 + d), c)
    outline(px, "#4a1006")
    line(px, (3, 7), (8, 12), "#d99a2e")
    grip(px, "#3a2f33", "#5a4a50")
    return px


def scythe():
    px = {}
    for i, (x, y) in enumerate(((2, 6), (3, 5), (4, 4), (5, 3), (6, 2), (7, 2), (8, 2), (9, 2), (10, 2), (11, 3))):
        px[(x, y)] = "#ff9cac"
        px[(x, y + 1)] = "#d81f45" if i else "#ff9cac"
        if 3 < i < 9: px[(x, y + 2)] = "#8c0f2c"
    outline(px, "#2a040e")
    line(px, (3, 14), (13, 4), "#4a4656")
    line(px, (3, 13), (12, 4), "#2b2834")
    return px


STAND_INS = {"thunder_sword": (thunder, 1.0), "sun_greatsword": (greatsword, 1.45), "umbral_scythe": (scythe, 1.45)}
for name, (draw, size) in STAND_INS.items():
    img = Image.new("RGBA", (16, 16))
    for (x, y), c in draw().items():
        if 0 <= x < 16 and 0 <= y < 16: img.putpixel((x, y), rgb(c) + (255,))
    img.save(os.path.join(ROOT, ASSETS, "textures/item", f"{name}.png"))
    model = {"parent": mc("item/handheld"), "textures": {"layer0": mod(f"item/{name}")}}
    if size != 1.0:  # the big ones are bigger in the hand
        third = {"translation": [0, 4.0 * size, 0.5], "scale": [round(0.85 * size, 3)] * 3}
        first = {"translation": [1.13, 3.2 + (size - 1) * 4, 1.13], "scale": [round(0.68 * size, 3)] * 3}
        model["display"] = {"thirdperson_righthand": {"rotation": [0, -90, 55], **third}, "thirdperson_lefthand": {"rotation": [0, 90, -55], **third},
                            "firstperson_righthand": {"rotation": [0, -90, 25], **first}, "firstperson_lefthand": {"rotation": [0, 90, -25], **first}}
    write(f"{ASSETS}/models/item/{name}.json", model)
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": mod(f"item/{name}")}})
