#!/usr/bin/env python3
"""The sun shard of the Forgotten dungeons and the altar on which it upgrades: pictures, the altar's data and the names.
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

# ------------------------------------------------------------------ the altar
def mc(name):
    return f"minecraft:{name}"


# The altar is drawn from its own model (models/monsters/sunlight_altar.bbmodel, tools/import_bbmodel.py): the block model only
# says what its pieces look like when broken and how the item is held.
write(f"{ASSETS}/models/block/sun_altar.json", {"parent": mc("block/block"), "textures": {"particle": mc("block/polished_blackstone")}})
write(f"{ASSETS}/blockstates/sun_altar.json", {"variants": {"": {"model": mod("block/sun_altar")}}})
write(f"{ASSETS}/items/sun_altar.json", {"model": {"type": mc("special"), "base": mod("block/sun_altar"), "model": {"type": mod("sun_altar")}}})
write(f"{DATA}/loot_table/blocks/sun_altar.json", {"type": mc("block"), "pools": [{"rolls": 1, "bonus_rolls": 0.0,
      "entries": [{"type": mc("item"), "name": mod("sun_altar")}], "conditions": [{"condition": mc("survives_explosion")}]}]})
write(f"{DATA}/recipe/sun_altar.json", {"type": mc("crafting_shaped"), "category": "building", "pattern": [" S ", "AGA", " A "],
      "key": {"S": mod("sun_shard"), "A": mod("ancient_shard"), "G": mc("gold_block")}, "result": {"id": mod("sun_altar")}})
pickaxe = os.path.normpath(os.path.join(DATA, "../minecraft/tags/block/mineable/pickaxe.json"))
tag = json.load(open(pickaxe, encoding="utf-8"))
if mod("sun_altar") not in tag["values"]:
    tag["values"].append(mod("sun_altar"))
    write(pickaxe, tag)

# ------------------------------------------------------------------ names
UPGRADED = ["sand_king_twinblades", "mist_longbow"]
UPGRADED += [f"{armor_set}_{piece}" for armor_set in ("sand_king", "mist") for piece in ("helmet", "chestplate", "leggings", "boots")]
langs = {lang: json.load(open(f"{ASSETS}/lang/{lang}.json", encoding="utf-8")) for lang in ("ja_jp", "en_us")}
for name in UPGRADED:
    langs["ja_jp"][f"item.delversrealm.sunlit_{name}"] = "陽光の" + langs["ja_jp"][f"item.delversrealm.{name}"]
    langs["en_us"][f"item.delversrealm.sunlit_{name}"] = "Sunlit " + langs["en_us"][f"item.delversrealm.{name}"]
TEXT = {
    "item.delversrealm.sun_shard": ("太陽の欠片", "Sun Shard"),
    "item.delversrealm.sun_shard.lore": ("忘却の迷宮の宝。陽光の祭台で砂王と霧の武具に注ぐ", "From the Forgotten dungeons. Pour it into Sand King and Mist gear on a Sun Altar"),
    "item.delversrealm.sun_power": ("陽光力 %s/%s", "Sun power %s/%s"),
    "item.delversrealm.sunlit.weapon": ("陽光: 攻撃力+20%", "Sunlit: +20% attack damage"),
    "item.delversrealm.sunlit.armor": ("陽光: 防御力+1・防具強度+1", "Sunlit: +1 armor, +1 toughness"),
    "block.delversrealm.sun_altar": ("陽光の祭台", "Sun Altar"),
    "sun_altar.delversrealm.pour": ("陽光を注ぐ", "Pour sunlight"),
    "sun_altar.delversrealm.power": ("陽光力", "Power"),
    "sun_altar.delversrealm.place": ("砂王か霧の武具を置く", "Sand King or Mist gear"),
    "sun_altar.delversrealm.full": ("満タン！", "Sunlit!"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    langs[lang].update({key: value[i] for key, value in TEXT.items()})
    write(f"{ASSETS}/lang/{lang}.json", langs[lang])
print("sun altar data written")

# ------------------------------------------------------------------ the look of a sunlit weapon
# A stand-in until its own models are drawn: the same shapes, painted over in gold light, that glow in the dark. The item
# definitions choose it by the sunlit component. Run this again after anything that writes those definitions anew.
WEAPON_MODELS = ["sand_king_sun", "sand_king_wind", "mist_longbow", "mist_longbow_aura"] + [f"mist_longbow_pull_{i}" for i in range(6)]
RAMP = [(0.0, (96, 44, 6)), (0.35, (190, 104, 12)), (0.65, (255, 190, 40)), (0.85, (255, 232, 120)), (1.0, (255, 253, 224))]


def gold(rgb):
    light = (0.3 * rgb[0] + 0.59 * rgb[1] + 0.11 * rgb[2]) / 255
    light = min(1.0, light * 1.12 + 0.06)
    for (at, low), (to, high) in zip(RAMP, RAMP[1:]):
        if light <= to:
            t = (light - at) / (to - at)
            return tuple(round(low[i] + (high[i] - low[i]) * t) for i in range(3))
    return RAMP[-1][1]


def sunlit_texture(texture):
    name = texture.split("/")[-1]
    image = Image.open(os.path.join(ASSETS, f"textures/item/{name}.png")).convert("RGBA")
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            if b > r + 40:  # the blue stones burn white
                image.putpixel((x, y), (255, 250 - (255 - b) // 14, 214, a))
                continue
            new = gold((r, g, b))
            image.putpixel((x, y), tuple(round(c * 0.35 + n * 0.65) for c, n in zip((r, g, b), new)) + (a,))
    os.makedirs(os.path.join(ASSETS, "textures/item/sunlit"), exist_ok=True)
    image.save(os.path.join(ASSETS, f"textures/item/sunlit/{name}.png"))
    return mod(f"item/sunlit/{name}")


for name in WEAPON_MODELS:
    model = json.load(open(f"{ASSETS}/models/item/{name}.json", encoding="utf-8"))
    model["textures"] = {key: sunlit_texture(value) for key, value in model["textures"].items()}
    for element in model["elements"]:
        element["light_emission"] = 11
    write(f"{ASSETS}/models/item/sunlit/{name}.json", model)


def swapped(node):
    """The same choice of models, each of the weapon's own swapped for its sunlit one."""
    if isinstance(node, list):
        return [swapped(value) for value in node]
    if not isinstance(node, dict):
        return node
    if node.get("type") == mc("model") and node["model"].split("item/")[-1] in WEAPON_MODELS:
        return dict(node, model=node["model"].replace("item/", "item/sunlit/"))
    return {key: swapped(value) for key, value in node.items()}


for name in ("sand_king_twinblades", "sand_king_sun", "sand_king_wind", "mist_longbow"):
    definition = json.load(open(f"{ASSETS}/items/{name}.json", encoding="utf-8"))
    plain = definition["model"]
    if plain.get("component") == mod("sunlit"):
        plain = plain["on_false"]
    definition["model"] = {"type": mc("condition"), "property": mc("has_component"), "component": mod("sunlit"),
                           "on_true": swapped(plain), "on_false": plain}
    write(f"{ASSETS}/items/{name}.json", definition)
print("sunlit looks written")
