#!/usr/bin/env python3
"""Generates the data of the armour sets (item/ArmorSet.java): item models, names, tags and recipes.

    python3 tools/gen_armor.py

The models that are worn come from tools/import_bbmodel.py, the pictures of the items (textures/item/<set>_<piece>.png)
arrive together with them. tools/gen_weapons.py writes enchantable/durability.json anew, so run this one after it.
"""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
PIECES = {"helmet": "head", "chestplate": "chest", "leggings": "leg", "boots": "foot"}
# How a piece of diamond armour (D) becomes one of a set: with 16 shards (S), 4 cores (C) and one crest of the boss (B) for all.
PATTERNS = {"helmet": [" C ", "SDS", " S "], "chestplate": ["SCS", "SDS", "SBS"], "leggings": ["SCS", "SDS"], "boots": [" C ", "SDS", " S "]}
# set: (shard, which also repairs it, core, crest), (Japanese names), (English names)
SETS = {
    "verdant_king": (("mossy_shard", "mossy_core", "citadel_crest"), ("緑王の兜", "緑王の鎧", "緑王の脚甲", "緑王の靴"),
                     ("Verdant King's Helmet", "Verdant King's Chestplate", "Verdant King's Leggings", "Verdant King's Boots")),
}
# What the sets do is in item/ArmorEffects.java.
TEXTS = {
    "set": ("%1$s（%2$s/%3$s）", "%1$s (%2$s/%3$s)"),
    "pieces": ("%1$s部位: %2$s", "%1$s pieces: %2$s"),
    "verdant_king": ("緑王の装束", "Garb of the Verdant King"),
    "verdant_king.2": ("罠のダメージが半分", "half the damage from traps"),
    "verdant_king.4": ("殴ってきた敵を茨で足止め（8秒ごと）", "thorns hold who strikes you (every 8 s)"),
}


def path(name): return os.path.join(ROOT, name)
def mod(name): return f"{MOD}:{name}"


def read(name, default):
    return json.load(open(path(name), encoding="utf-8")) if os.path.exists(path(name)) else default


def write(name, obj):
    os.makedirs(os.path.dirname(path(name)), exist_ok=True)
    with open(path(name), "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def add(tag, values):
    table = read(tag, {"values": []})
    table["values"] += [v for v in values if v not in table["values"]]
    write(tag, table)


names = {"ja_jp": {}, "en_us": {}}
for key, (ja, en) in TEXTS.items():
    names["ja_jp"][f"armor.{MOD}.{key}"], names["en_us"][f"armor.{MOD}.{key}"] = ja, en
for armor_set, ((shard, core, crest), ja, en) in SETS.items():
    items = [f"{armor_set}_{piece}" for piece in PIECES]
    for i, (name, place) in enumerate(zip(items, PIECES.values())):
        write(f"assets/{MOD}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": mod(f"item/{name}")}})
        write(f"assets/{MOD}/items/{name}.json", {"model": {"type": "minecraft:model", "model": mod(f"item/{name}")}})
        piece = name.removeprefix(armor_set + "_")
        key = {"D": f"minecraft:diamond_{piece}", "S": mod(shard), "C": mod(core), "B": mod(crest)}
        write(f"data/{MOD}/recipe/{name}.json", {"type": mod("armor_upgrade"), "category": "equipment", "pattern": PATTERNS[piece],
                                                 "key": {k: v for k, v in key.items() if k in "".join(PATTERNS[piece])}, "result": {"id": mod(name)}})
        names["ja_jp"][f"item.{MOD}.{name}"], names["en_us"][f"item.{MOD}.{name}"] = ja[i], en[i]
        # not minecraft:head_armor and so on: those can be trimmed, which would not be seen on these models
        add(f"data/minecraft/tags/item/enchantable/{place}_armor.json", [mod(name)])
    for tag in ("durability", "equippable"):
        add(f"data/minecraft/tags/item/enchantable/{tag}.json", [mod(n) for n in items])
    write(f"data/{MOD}/tags/item/repairs_{armor_set}_armor.json", {"values": [mod(shard)]})
for lang, table in names.items():
    file = f"assets/{MOD}/lang/{lang}.json"
    write(file, {**read(file, {}), **table})
