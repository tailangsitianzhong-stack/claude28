#!/usr/bin/env python3
"""What the soul of the abyss strengthens: the abyssal altar, the look of an abyssal key, the key it turns into in the end, the
chests of the harder dungeons, and the names.
Run after gen_dungeon.py, gen_abyss_dungeons.py and gen_sun_dungeons.py: it writes on from the chests and the item definition of the key."""
import colorsys
import json
import math
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "delversrealm")
DATA = os.path.join(ROOT, "data", "delversrealm")
ITEM = os.path.join(ASSETS, "textures", "item")


def read(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name):
    return f"delversrealm:{name}"


def mc(name):
    return f"minecraft:{name}"


# ------------------------------------------------------------------ the altar
# Drawn from its own model (models/monsters/abyss_altar.bbmodel, tools/import_bbmodel.py): the block model only says what its pieces
# look like when broken and how the item is held.
write(f"{ASSETS}/models/block/abyss_altar.json", {"parent": mc("block/block"), "textures": {"particle": mod("block/abyss_bricks")}})
write(f"{ASSETS}/blockstates/abyss_altar.json", {"variants": {"": {"model": mod("block/abyss_altar")}}})
write(f"{ASSETS}/items/abyss_altar.json", {"model": {"type": mc("special"), "base": mod("block/abyss_altar"), "model": {"type": mod("abyss_altar")}}})
write(f"{DATA}/loot_table/blocks/abyss_altar.json", {"type": mc("block"), "pools": [{"rolls": 1, "bonus_rolls": 0.0,
      "entries": [{"type": mc("item"), "name": mod("abyss_altar")}], "conditions": [{"condition": mc("survives_explosion")}]}]})
write(f"{DATA}/recipe/abyss_altar.json", {"type": mc("crafting_shaped"), "category": "building", "pattern": [" S ", "AGA", " A "],
      "key": {"S": mod("abyss_soul"), "A": mod("abyss_shard"), "G": mc("crying_obsidian")}, "result": {"id": mod("abyss_altar")}})
pickaxe = os.path.normpath(os.path.join(DATA, "../minecraft/tags/block/mineable/pickaxe.json"))
tag = read(pickaxe)
if mod("abyss_altar") not in tag["values"]:
    tag["values"].append(mod("abyss_altar"))
    write(pickaxe, tag)

# ------------------------------------------------------------------ the keys
VIOLET = [(34, 12, 66), (90, 31, 176), (192, 123, 255), (251, 238, 255)]
SILVER = [(92, 88, 122), (134, 130, 166), (190, 190, 214), (246, 244, 255)]


def shade(ramp, t):
    t *= len(ramp) - 1
    i = min(int(t), len(ramp) - 2)
    return tuple(round(a + (b - a) * (t - i)) for a, b in zip(ramp[i], ramp[i + 1])) + (255,)


def recolour(source, name, ramp_of, glint):
    """The same picture in other colours, with sparks around its head."""
    image = Image.open(f"{ITEM}/{source}.png").convert("RGBA")
    taken = {(x, y) for x in range(16) for y in range(16) if image.getpixel((x, y))[3]}
    ramps = {at: ramp_of(at, image.getpixel(at)[:3]) for at in taken}
    out = Image.new("RGBA", (16, 16))
    for at in taken:
        same = [sum(image.getpixel(other)[:3]) for other in taken if ramps[other] is ramps[at]]
        t = (sum(image.getpixel(at)[:3]) - min(same)) / max(1, max(same) - min(same))
        out.putpixel(at, shade(ramps[at], t))
    head = [at for at in taken if at[0] - at[1] > 6]
    hx, hy = sum(x for x, _ in head) / len(head), sum(y for _, y in head) / len(head)
    for turn in range(8):
        away = 4.4 if turn % 2 else 5.0
        x, y = round(hx + math.cos(turn * math.pi / 4) * away), round(hy + math.sin(turn * math.pi / 4) * away)
        if 0 <= x < 16 and 0 <= y < 16 and (x, y) not in taken:
            out.putpixel((x, y), glint)
    out.save(f"{ITEM}/{name}.png")
    write(f"{ASSETS}/models/item/{name}.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod(f"item/{name}")}})


def crystal_or_shaft(at, colour):
    return VIOLET if colour[1] > colour[0] and at[0] - at[1] > 3 else SILVER


recolour("abyss_dungeon_key", "abyssal_abyss_dungeon_key", crystal_or_shaft, (192, 123, 255, 255))
write(f"{ASSETS}/items/abyss_dungeon_key.json", {"model": {"type": mc("condition"), "property": mc("has_component"), "component": mod("abyssal"),
      "on_true": {"type": mc("model"), "model": mod("item/abyssal_abyss_dungeon_key")},
      "on_false": {"type": mc("model"), "model": mod("item/abyss_dungeon_key")}}})

# what the three conquests leave: a heavy key with an eye in its bow, as black as the throne it is for
COLOURS = {".": (0, 0, 0, 0), "k": (18, 12, 30, 255), "d": (46, 36, 70, 255), "m": (84, 70, 120, 255), "l": (150, 140, 188, 255), "w": (236, 230, 255, 255),
           "v": (90, 31, 176, 255), "V": (192, 123, 255, 255), "Y": (251, 238, 255, 255)}
ART = ["........k..k.k..",
       ".......kmkkmklk.",
       "......kmlmmlmdk.",
       ".....kmlkvvkldkk",
       ".....klkvVVvkmlk",
       "....kkmvVYYVvmkk",
       "....klmvVYYVvlk.",
       ".....kmkvVVvkmkk",
       ".....kdmkvvkmdlk",
       "....klkdmmmmdkk.",
       "...klmdkkddkkk..",
       "..klmdk.kkk.....",
       ".klmdkk.........",
       "kwmdkmdk........",
       "kmdkkddk........",
       ".kk..kk........."]
assert len(ART) == 16 and all(len(row) == 16 for row in ART), [len(row) for row in ART]
image = Image.new("RGBA", (16, 16))
image.putdata([COLOURS[c] for row in ART for c in row])
image.save(f"{ITEM}/sealed_key.png")
write(f"{ASSETS}/models/item/sealed_key.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod("item/sealed_key")}})
write(f"{ASSETS}/items/sealed_key.json", {"model": {"type": mc("model"), "model": mod("item/sealed_key")}})

# ------------------------------------------------------------------ the look of what is abyssal
# Weapons and armour that are full have models of their own: models/item/abyssal_<name>.json as Blockbench wrote them, icons
# textures/item/abyssal_<piece>.png, and what is worn from tools/import_bbmodel.py. Run this again after anything that writes
# the item definitions anew.
PIECES = [f"{armor_set}_{piece}" for armor_set in ("withered_king", "soulfire") for piece in ("helmet", "chestplate", "leggings", "boots")]
WEAPONS = ["withered_king_axe", "soulfire_staff"]
LOOKS = PIECES + WEAPONS + ["withered_king_axe_aura", "soulfire_staff_flame"]
for name in PIECES:
    write(f"{ASSETS}/models/item/abyssal_{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": mod(f"item/abyssal_{name}")}})


def swapped(node):
    """The same choice of models, each swapped for its abyssal one."""
    if isinstance(node, list):
        return [swapped(value) for value in node]
    if not isinstance(node, dict):
        return node
    if node.get("type") == mc("model") and node["model"].split("item/")[-1] in LOOKS:
        return dict(node, model=node["model"].replace("item/", "item/abyssal_"))
    return {key: swapped(value) for key, value in node.items()}


for name in PIECES + WEAPONS:
    plain = read(f"{ASSETS}/items/{name}.json")["model"]
    if plain.get("component") == mod("abyssal"):
        plain = plain["on_false"]
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("condition"), "property": mc("has_component"), "component": mod("abyssal"),
                                                     "on_true": swapped(plain), "on_false": plain}})

# The flames of both weapons and of their blows are models of their own, in teal; of abyssal ones they are violet. Only the hue is
# turned; what heals and what strengthens keeps its colour.
for name in ("king_aura", "king_cleave", "king_roots", "king_spin", "king_whirl", "root_run", "guard_shatter",
             "soul_flame", "soul_bolt", "soul_cast", "soul_pillar", "flame_ring"):
    image = Image.open(f"{ASSETS}/textures/effect/{name}.png").convert("RGBA")
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            red, green, blue, alpha = pixels[x, y]
            hue, saturation, value = colorsys.rgb_to_hsv(red / 255, green / 255, blue / 255)
            if alpha and 140 <= hue * 360 <= 215:
                hue = (276 + (hue * 360 - 178) * 0.3) / 360
                pixels[x, y] = (*(round(c * 255) for c in colorsys.hsv_to_rgb(hue, saturation * 0.85, value)), alpha)
    image.save(f"{ASSETS}/textures/effect/abyssal_{name}.png")

# ------------------------------------------------------------------ chests
for theme in ("gaol", "cathedral", "palace"):
    table = read(f"{DATA}/loot_table/chests/dungeon_reward_{theme}.json")
    table["random_sequence"] = mod(f"chests/dungeon_reward_{theme}_abyssal")
    table["pools"].append({"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": mc("item"), "name": mod("abyss_soul"), "functions": [
        {"function": mc("set_count"), "count": {"type": mc("uniform"), "min": 5, "max": 8}, "add": False}]}]})
    write(f"{DATA}/loot_table/chests/dungeon_reward_{theme}_abyssal.json", table)

# ------------------------------------------------------------------ names
KEY = "item.delversrealm.abyssal_abyss_dungeon_key"
TEXT = {
    "item.delversrealm.abyss_soul.lore": ("封印の塔の下の迷宮の宝。深淵の祭台で、枯王と魂火の武具や深淵の迷宮の鍵に注ぐ",
                                          "From the dungeons below the seal towers. Pour it into Withered King and Soulfire gear, or an Abyss Dungeon Key, on an Abyss Altar"),
    "item.delversrealm.abyssal.weapon": ("冥魂: 攻撃力+20%", "Abyssal: +20% attack damage"),
    "item.delversrealm.abyssal.armor": ("冥魂: 防御力+1・防具強度+1", "Abyssal: +1 armor, +1 toughness"),
    "item.delversrealm.abyss_power": ("冥魂力 %s/%s", "Soul power %s/%s"),
    "block.delversrealm.abyss_altar": ("深淵の祭台", "Abyss Altar"),
    "abyss_altar.delversrealm.pour": ("魂を注ぐ", "Pour souls"),
    "abyss_altar.delversrealm.power": ("冥魂力", "Power"),
    "abyss_altar.delversrealm.place": ("枯王か魂火の武具か、深淵の鍵", "Gear or dungeon key"),
    "abyss_altar.delversrealm.full": ("満タン！", "Abyssal!"),
    KEY: ("冥魂の鍵", "Abyssal Key"),
    KEY + ".lore": ("封印の塔の下の迷宮3つの、冥魂の姿を開く。制するまで何度でも使える", "Opens the abyssal form of each dungeon below the seal towers, until it is conquered"),
    KEY + ".conquered": ("冥魂の鍵が「%1$s」の制覇を刻んだ。残り%2$sつ", "The Abyssal Key remembers %1$s. %2$s to go"),
    KEY + ".spent": ("3つの迷宮をすべて制した。冥魂の鍵が黒く染まり、見知らぬ鍵に変わった…", "All three are conquered. The Abyssal Key turns black, and into a key nobody knows..."),
    "item.delversrealm.sealed_key": ("封印の玉座の鍵", "Key of the Sealed Throne"),
    "item.delversrealm.sealed_key.lore": ("何かの目が、鍵の中からこちらを見ている。深淵の王が座っていた所の下へ続く", "Something looks at you out of it. It leads below the place where the King of the Abyss sat"),
    "block.delversrealm.dungeon_altar.opening_abyssal": ("無数の魂が叫び、より険しい迷宮が目を覚ます…", "Countless souls cry out, and a harsher dungeon awakens..."),
    "dungeon.delversrealm.abyssal": ("冥魂の%s", "Abyssal %s"),
    "dungeon.delversrealm.subtitle.abyssal": ("魂を喰らい力を増した主を倒せ", "Defeat its master, grown strong on souls"),
    "dungeon.delversrealm.gaoler.lattice": ("床から鎖が来る！ 線の間に立て！ 2度目は位置がずれるぞ！", "Chains from the floor! Stand between the lines! They shift the second time!"),
    "dungeon.delversrealm.archbishop.cross": ("聖十字が回る！ 光と一緒に回って逃げろ！", "The cross turns! Run around with the light!"),
    "dungeon.delversrealm.palace.grasp": ("影の手が足元から来る！ 動き続けるか、灯の中へ！", "Hands of shadow from below! Keep moving, or get into the light!"),
    "entity.delversrealm.chain_lattice": ("鎖の牢", "Chain Lattice"),
    "entity.delversrealm.shadow_hand": ("影の手", "Shadow Hand"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    names = read(f"{ASSETS}/lang/{lang}.json")
    names.update({name: value[i] for name, value in TEXT.items()})
    for gear in sorted(PIECES + WEAPONS):
        plain = names[f"item.delversrealm.{gear}"]
        names[f"item.delversrealm.abyssal_{gear}"] = ("冥魂の" if i == 0 else "Abyssal ") + plain
    write(f"{ASSETS}/lang/{lang}.json", names)
print("abyssal data written")
