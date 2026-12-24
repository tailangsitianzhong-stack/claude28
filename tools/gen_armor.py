#!/usr/bin/env python3
"""Generates the data of the armour sets (item/ArmorSet.java): item models, names, tags and recipes.

    python3 tools/gen_armor.py

The models that are worn come from tools/import_bbmodel.py, the pictures of the items (textures/item/<set>_<piece>.png)
arrive together with them. Pieces without a file in models/armor/ get stand-ins drawn by armor_art.py: an icon, and the
flat look of other armour, which the game uses for as long as there is no model (RealmArmorRenderer). tools/gen_weapons.py writes enchantable/durability.json anew, so run this one after it.
"""
import json, os

import armor_art

HOME = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ROOT = os.path.join(HOME, "src/main/resources")
MOD = "delversrealm"
PIECES = {"helmet": "head", "chestplate": "chest", "leggings": "leg", "boots": "foot"}
# How a piece of diamond armour (D) becomes one of a set: with 16 shards (S), 4 cores (C) and one crest of the boss (B) for all.
PATTERNS = {"helmet": [" C ", "SDS", " S "], "chestplate": ["SCS", "SDS", "SBS"], "leggings": ["SCS", "SDS"], "boots": [" C ", "SDS", " S "]}
# set: (shard, which also repairs it, core, crest), (Japanese names), (English names)
SETS = {
    "verdant_king": (("mossy_shard", "mossy_core", "citadel_crest"), ("緑王の兜", "緑王の鎧", "緑王の脚甲", "緑王の靴"),
                     ("Verdant King's Helmet", "Verdant King's Chestplate", "Verdant King's Leggings", "Verdant King's Boots")),
}
for armor_set, materials, ja, en in (("sun_iron", ("ember_iron", "ember_core", "forge_spark"), "陽鉄", "Sun Iron"),
                                     ("prism", ("mausoleum_shard", "mausoleum_soul", "colossus_heart"), "大晶", "Prism"),
                                     ("sea_king", ("ocean_scale", "tide_core", "leviathan_pearl"), "海王", "Sea King's"),
                                     ("thunder", ("storm_shard", "storm_core", "storm_crest"), "雷晶", "Thunder"),
                                     ("umbral", ("blood_shard", "blood_core", "reaper_skull"), "冥晶", "Umbral")):
    SETS[armor_set] = (materials, tuple(f"{ja}の{part}" for part in ("兜", "鎧", "脚甲", "靴")),
                       tuple(f"{en} {part}" for part in ("Helmet", "Chestplate", "Leggings", "Boots")))
# For the stand-ins: (outline, shadow, body, light, accent, bright accent), what is on the chest. The colours are those of docs/ARMOR_MODELS.md.
ART = {
    "sun_iron": (("#1c1210", "#33211d", "#4a3b38", "#8a6e66", "#e0451c", "#ffe39a"), "sun"),
    "prism": (("#1f1430", "#37333f", "#5c5a66", "#8a8a96", "#7830c0", "#c0f0f0"), "crystal"),
    "sea_king": (("#001848", "#0f3c70", "#186090", "#48c0c0", "#d8a848", "#e6ffff"), "scales"),
    "thunder": (("#17102a", "#2a2048", "#3d2f66", "#7a68b0", "#4fa8ff", "#f2fdff"), "bolt"),
    "umbral": (("#14080c", "#26101a", "#3a141c", "#6e3038", "#d42440", "#e8d8c4"), "skull"),
}
# What the sets do is in item/ArmorEffects.java.
TEXTS = {
    "set": ("%1$s（%2$s/%3$s）", "%1$s (%2$s/%3$s)"),
    "pieces": ("%1$s部位: %2$s", "%1$s pieces: %2$s"),
    "sun_iron": ("陽鉄の甲冑", "Armour of Sun Iron"),
    "sun_iron.2": ("火のダメージと燃える時間が半分", "half the damage and time of burning"),
    "sun_iron.4": ("近くから殴った敵が燃える", "who strikes you catches fire"),
    "prism": ("大晶の甲冑", "Armour of the Great Prism"),
    "prism.2": ("吹き飛ばされにくい", "hard to knock back"),
    "prism.4": ("大きな一撃を7割防ぐ（10秒ごと）", "takes 70%% off a heavy blow (every 10 s)"),
    "sea_king": ("海王の甲冑", "Armour of the Sea King"),
    "sea_king.2": ("水に流されにくく、息が長く続く", "currents hardly move you, breath lasts"),
    "sea_king.4": ("水中で足が鈍らず、攻撃力+20%%", "in water: full speed, 20%% more damage"),
    "thunder": ("雷晶の装束", "Garb of Thunder"),
    "thunder.2": ("移動が10%%速い", "10%% faster on foot"),
    "thunder.4": ("走った直後の一撃に雷が落ちる", "lightning in the blow after a run"),
    "umbral": ("冥晶の装束", "Garb of the Umbral Reaper"),
    "umbral.2": ("命を吸う結晶のダメージが半分", "half the damage from leech crystals"),
    "umbral.4": ("与えたダメージの1割を回復", "heals a tenth of the damage you deal"),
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
for armor_set, (palette, emblem) in ART.items():
    missing = [p for p in PIECES if not os.path.exists(os.path.join(HOME, f"models/armor/{armor_set}_{p}.bbmodel"))]
    for piece in missing:
        armor_art.icon(piece, palette).save(path(f"assets/{MOD}/textures/item/{armor_set}_{piece}.png"))
    if missing:
        layers = armor_art.looks(palette, emblem)
        for layer, picture in layers.items():
            os.makedirs(path(f"assets/{MOD}/textures/entity/equipment/{layer}"), exist_ok=True)
            picture.save(path(f"assets/{MOD}/textures/entity/equipment/{layer}/{armor_set}.png"))
        write(f"assets/{MOD}/equipment/{armor_set}.json", {"layers": {layer: [{"texture": mod(armor_set)}] for layer in layers}})
for lang, table in names.items():
    file = f"assets/{MOD}/lang/{lang}.json"
    write(file, {**read(file, {}), **table})
