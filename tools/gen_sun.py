#!/usr/bin/env python3
"""The sun shard of the Forgotten dungeons and what it upgrades: its picture, the recipes and the names.
Run after gen_forgotten_ruins.py and gen_armor.py. The shards themselves drop by gen_dungeon.py and gen_forgotten_ruins.py."""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "delversrealm")
DATA = os.path.join(ROOT, "data", "delversrealm")


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name):
    return f"delversrealm:{name}"


# a splinter with a bright heart and four rays
ART = [
    "................",
    ".......r........",
    ".......r........",
    "........oo......",
    ".......oyyo.....",
    "......oyYYo.....",
    "..rr.oyYWYo.....",
    ".....oyWWYo.rr..",
    ".....oOYWyo.....",
    "....oOYYyo......",
    "....oOYyo.......",
    "....oOOo........",
    ".....oo...r.....",
    "..........r.....",
    "................",
    "................",
]
COLOURS = {".": (0, 0, 0, 0), "o": (112, 48, 6, 255), "O": (214, 104, 16, 255), "y": (248, 164, 32, 255),
           "Y": (255, 214, 72, 255), "W": (255, 250, 214, 255), "r": (255, 190, 60, 255)}
assert len(ART) == 16 and all(len(row) == 16 for row in ART)
image = Image.new("RGBA", (16, 16))
image.putdata([COLOURS[c] for row in ART for c in row])
image.save(os.path.join(ASSETS, "textures/item/sun_shard.png"))
write(f"{ASSETS}/models/item/sun_shard.json", {"parent": "minecraft:item/generated", "textures": {"layer0": mod("item/sun_shard")}})
write(f"{ASSETS}/items/sun_shard.json", {"model": {"type": "minecraft:model", "model": mod("item/sun_shard")}})

# the thing in the middle, shards around it: eight for a weapon, sixteen for the four pieces of a set
PATTERNS = {"weapon": ["SSS", "SAS", "SSS"], "helmet": [" S ", "SAS"], "chestplate": ["SSS", "SAS", " S "],
            "leggings": [" S ", "SAS", " S "], "boots": [" S ", "SAS"]}
UPGRADED = [("sand_king_twinblades", "weapon"), ("mist_longbow", "weapon")]
UPGRADED += [(f"{armor_set}_{piece}", piece) for armor_set in ("sand_king", "mist") for piece in ("helmet", "chestplate", "leggings", "boots")]

langs = {lang: json.load(open(f"{ASSETS}/lang/{lang}.json", encoding="utf-8")) for lang in ("ja_jp", "en_us")}
for name, piece in UPGRADED:
    write(f"{DATA}/recipe/sunlit_{name}.json", {"type": mod("armor_upgrade"), "category": "equipment", "pattern": PATTERNS[piece],
          "key": {"A": mod(name), "S": mod("sun_shard")},
          "result": {"id": mod(name), "components": {mod("sunlit"): {}, "minecraft:item_name": {"translate": f"item.delversrealm.sunlit_{name}"}}}})
    langs["ja_jp"][f"item.delversrealm.sunlit_{name}"] = "陽光の" + langs["ja_jp"][f"item.delversrealm.{name}"]
    langs["en_us"][f"item.delversrealm.sunlit_{name}"] = "Sunlit " + langs["en_us"][f"item.delversrealm.{name}"]
TEXT = {
    "item.delversrealm.sun_shard": ("太陽の欠片", "Sun Shard"),
    "item.delversrealm.sun_shard.lore": ("忘却の迷宮の宝。砂王と霧の武具を一段強くする", "From the Forgotten dungeons. Strengthens Sand King and Mist gear"),
    "item.delversrealm.sunlit.weapon": ("陽光: 攻撃力+20%", "Sunlit: +20% attack damage"),
    "item.delversrealm.sunlit.armor": ("陽光: 防御力+1・防具強度+1", "Sunlit: +1 armor, +1 toughness"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    langs[lang].update({key: value[i] for key, value in TEXT.items()})
    write(f"{ASSETS}/lang/{lang}.json", langs[lang])
print(len(UPGRADED), "sunlit recipes written")
