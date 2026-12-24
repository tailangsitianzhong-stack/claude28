#!/usr/bin/env python3
"""Generates the data of the armour sets (item/ArmorSet.java): item models, names, tags and recipes.

    python3 tools/gen_armor.py

The models that are worn come from tools/import_bbmodel.py, the pictures of the items (textures/item/<set>_<piece>.png)
arrive together with them; until then this draws plain ones.
"""
import json, os
from PIL import Image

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
for armor_set, materials, ja, en in (("sun_iron", ("ember_iron", "ember_core", "forge_spark"), "陽鉄", "Sun Iron"),
                                     ("prism", ("mausoleum_shard", "mausoleum_soul", "colossus_heart"), "大晶", "Prism"),
                                     ("sea_king", ("ocean_scale", "tide_core", "leviathan_pearl"), "海王", "Sea King's"),
                                     ("thunder", ("storm_shard", "storm_core", "storm_crest"), "雷晶", "Thunder"),
                                     ("umbral", ("blood_shard", "blood_core", "reaper_skull"), "冥晶", "Umbral"),
                                     ("sand_king", ("tomb_steel", "sentinel_gear", "warden_core"), "砂王", "Sand King's"),
                                     ("mist", ("mist_thread", "sentinel_gear", "warden_core"), "霧狩り", "Mist Hunter's"),
                                     ("withered_king", ("ash_ember", "pale_heartwood", "royal_crest"), "枯王", "Withered King's"),
                                     ("soulfire", ("soul_iron", "mire_fang", "royal_crest"), "魂火", "Soulfire")):
    SETS[armor_set] = (materials, tuple(f"{ja}の{part}" for part in ("兜", "鎧", "脚甲", "靴")),
                       tuple(f"{en} {part}" for part in ("Helmet", "Chestplate", "Leggings", "Boots")))
TEXTS = {
    "set": ("%1$s（%2$s/%3$s）", "%1$s (%2$s/%3$s)"),
    "pieces": ("%1$s部位: %2$s", "%1$s pieces: %2$s"),
    "sun_iron": ("陽鉄の甲冑", "Armour of Sun Iron"),
    "sun_iron.2": ("火と溶岩のダメージを受けない", "fire and lava do not harm you"),
    "sun_iron.4": ("殴ってきた敵が燃え、燃える敵に攻撃+25%%", "who strikes you burns; +25%% on the burning"),
    "prism": ("大晶の甲冑", "Armour of the Great Prism"),
    "prism.2": ("吹き飛ばされない", "cannot be knocked back"),
    "prism.4": ("大きな一撃を9割防ぐ（6秒ごと）", "takes 90%% off a heavy blow (every 6 s)"),
    "sea_king": ("海王の甲冑", "Armour of the Sea King"),
    "sea_king.2": ("水に流されず、息が切れない", "no current moves you, breath never ends"),
    "sea_king.4": ("攻撃力+15%%、水中なら+50%%で足も鈍らない", "+15%% damage; in water +50%%, full speed"),
    "thunder": ("雷晶の装束", "Garb of Thunder"),
    "thunder.2": ("移動が25%%速い", "25%% faster on foot"),
    "thunder.4": ("走った直後の一撃に強い雷が落ちる", "heavy lightning in the blow after a run"),
    "umbral": ("冥晶の装束", "Garb of the Umbral Reaper"),
    "umbral.2": ("命を吸う結晶と衰弱を受けない", "no leech crystals, no wither"),
    "umbral.4": ("与えたダメージの2割を回復", "heals a fifth of the damage you deal"),
    "sand_king": ("砂王の装束", "Garb of the Sand King"),
    "sand_king.2": ("移動が15%%速く、鈍足を受けない", "15%% faster, never slowed"),
    "sand_king.4": ("背後からの攻撃+30%%、倒すと3秒狙われない", "+30%% from behind; a kill hides you for 3 s"),
    "mist": ("霧の狩装束", "Garb of the Mist Hunter"),
    "mist.2": ("落下ダメージを受けない", "falls do not harm you"),
    "mist.4": ("遠い敵に攻撃+25%%、殴られると鈍足の霧", "+25%% on the far; a slowing mist when struck"),
    "withered_king": ("枯王の甲冑", "Armour of the Withered King"),
    "withered_king.2": ("最大体力がハート4個分増える", "four more hearts"),
    "withered_king.4": ("近くの敵1体ごとに攻撃+10%%、被ダメ-7%%", "per foe near: +10%% damage, -7%% taken"),
    "soulfire": ("魂火の法衣", "Vestment of Soulfire"),
    "soulfire.2": ("毒・衰弱・弱体化を受けない", "no poison, wither or weakness"),
    "soulfire.4": ("自分と仲間を回復し、仲間の被ダメ-30%%", "heals you and allies; they take 30%% less"),
    "verdant_king": ("緑王の装束", "Garb of the Verdant King"),
    "verdant_king.2": ("罠のダメージが4分の1、毒を受けない", "a quarter from traps, no poison"),
    "verdant_king.4": ("殴ってきた敵を茨で4秒足止め（5秒ごと）", "thorns hold who strikes you (every 5 s)"),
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


# The pictures of the items until those of the makers arrive: the shape of each piece, and dark, main and bright colour of each set.
SHAPES = {
    "helmet": ["................", "................", "................", ".....oooooo.....", "....o222221o....", "...o22333221o...", "...o23222211o...", "...o22111111o...",
               "...o21oooo11o...", "...o21o..o11o...", "...o1o....o1o...", "...oo......oo...", "................", "................", "................", "................"],
    "chestplate": ["................", "..ooo......ooo..", ".o221o....o122o.", ".o2221oooo1222o.", ".o222233332222o.", ".o112232232211o.", "..ooo222222ooo..", "....o223322o....",
                   "....o222222o....", "....o223322o....", "....o222222o....", "....o211112o....", ".....oooooo.....", "................", "................", "................"],
    "leggings": ["................", "................", "....oooooooo....", "....o333333o....", "....o222222o....", "....o222222o....", "....o22oo22o....", "....o21oo12o....",
                 "....o21oo12o....", "....o21oo12o....", "....o21oo12o....", "....o11oo11o....", "....oooooooo....", "................", "................", "................"],
    "boots": ["................", "................", "................", "................", "................", "...oooo..oooo...", "...o23o..o32o...", "...o22o..o22o...",
              "...o22o..o22o...", "..o222o..o222o..", ".o2222o..o2222o.", ".o1111o..o1111o.", ".oooooo..oooooo.", "................", "................", "................"],
}
# outline, shade, main, bright
PLAIN = {"sand_king": ("#1c140a", "#8a5c18", "#c28827", "#3550b0"), "mist": ("#2a2420", "#a89d91", "#e0d8cc", "#f8a035"),
         "withered_king": ("#08060c", "#1c1c56", "#2f2938", "#57ebdc"), "soulfire": ("#0a1014", "#46404e", "#6f6875", "#38e8e8")}


def picture(armor_set, piece):
    colours = {c: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for c, h in zip("o123", PLAIN[armor_set])}
    img = Image.new("RGBA", (16, 16))
    img.putdata([colours.get(c, (0, 0, 0, 0)) for row in SHAPES[piece] for c in row])
    return img


names = {"ja_jp": {}, "en_us": {}}
for key, (ja, en) in TEXTS.items():
    names["ja_jp"][f"armor.{MOD}.{key}"], names["en_us"][f"armor.{MOD}.{key}"] = ja, en
for armor_set, ((shard, core, crest), ja, en) in SETS.items():
    items = [f"{armor_set}_{piece}" for piece in PIECES]
    for i, (name, place) in enumerate(zip(items, PIECES.values())):
        write(f"assets/{MOD}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": mod(f"item/{name}")}})
        write(f"assets/{MOD}/items/{name}.json", {"model": {"type": "minecraft:model", "model": mod(f"item/{name}")}})
        piece = name.removeprefix(armor_set + "_")
        if armor_set in PLAIN and not os.path.exists(os.path.join(ROOT, "../../../models/armor", f"{name}.bbmodel")):
            picture(armor_set, piece).save(path(f"assets/{MOD}/textures/item/{name}.png"))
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
