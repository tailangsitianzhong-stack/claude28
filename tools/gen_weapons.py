#!/usr/bin/env python3
"""Generates the data of the three weapons of the realms (Phase 4-2): recipes, tags and names.
What the weapons do is in com.delversrealm.item.RealmWeapons. Their models and pictures are made by somebody else
(docs/WEAPON_MODELS.md); the sources are in models/weapons/.

    python3 tools/gen_weapons.py
"""
import json, os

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


# ------------------------------------------------------------------ recipes: blade, guard and hilt above one another
# (how the parts are made is in gen_weapon_parts.py)
WEAPONS = {"thunder_sword": ("thunder_blade", "thunder_guard", "thunder_hilt"),
           "sun_greatsword": ("sun_blade", "sun_guard", "sun_hilt"),
           "umbral_scythe": ("umbral_blade", "umbral_joint", "umbral_shaft")}
for name, (blade, guard, hilt) in WEAPONS.items():
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": ["B", "G", "H"],
          "key": {"B": mod(blade), "G": mod(guard), "H": mod(hilt)}, "result": {"id": mod(name)}})

# ------------------------------------------------------------------ tags
# The greatsword cuts all around by itself, so it is no "sword" (those sweep), but takes the same enchantments.
write("data/minecraft/tags/item/swords.json", {"values": [mod("thunder_sword"), mod("umbral_scythe")]})
write("data/minecraft/tags/item/enchantable/melee_weapon.json", {"values": [mod("sun_greatsword")]})
write("data/minecraft/tags/item/enchantable/durability.json", {"values": [mod("sun_greatsword")]})
write("data/c/tags/item/tools/melee_weapon.json", {"values": [mod(n) for n in WEAPONS]})

# ------------------------------------------------------------------ names
NAMES = {
    "ja_jp": {"thunder_sword": "雷晶の剣", "thunder_sword.lore": "離れた敵を狙って攻撃すると、瞬間移動して斬り、元の場所へ戻る（4秒ごと）。4回当てるごとに、周りの敵3体まで雷が飛ぶ",
              "sun_greatsword": "陽鉄の大剣", "sun_greatsword.lore": "左クリックを続けると横薙ぎ・返し・叩きつけ。当てるとゲージが溜まり、満タンで右クリックすると8秒間、刃が炎で伸びる",
              "umbral_scythe": "冥晶の大鎌", "umbral_scythe.lore": "力を溜め切って攻撃すると、斬撃が前へ飛ぶ。敵を倒すと体力が2ハート回復する"},
    "en_us": {"thunder_sword": "Thunder Sword", "thunder_sword.lore": "Attack a distant enemy to blink there, strike and return (every 4 s). Every 4th hit sends lightning into up to 3 enemies nearby",
              "sun_greatsword": "Sun Greatsword", "sun_greatsword.lore": "Keep attacking to swing, swing back and slam. Hits fill a gauge; right click when full to lengthen the blade with fire for 8 s",
              "umbral_scythe": "Umbral Scythe", "umbral_scythe.lore": "A fully charged attack sends a cut flying ahead. Each kill restores 2 hearts"},
}
for lang, names in NAMES.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **{f"item.{MOD}.{k}": v for k, v in names.items()}})
