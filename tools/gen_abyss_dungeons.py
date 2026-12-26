#!/usr/bin/env python3
"""The Abyss Soul and the words of the dungeons at the seal towers of the Abyssal Kingdom (Phase 17). Their key, chests and
monsters come from tools/gen_dungeon.py like those of all other dungeons.

    python3 tools/gen_abyss_dungeons.py
"""
import json, os
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/delversrealm")


def write(path, obj):
    with open(os.path.join(ASSETS, path), "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


# a flame of soul fire with a violet heart
ART = [
    "................",
    ".......o........",
    ".......oo...o...",
    "...o...obo......",
    "......obbo......",
    ".....obBbo......",
    ".....obBBbo.o...",
    "....obBWBbo.....",
    "...obBWWBBbo....",
    "...obBWvWBbo....",
    "...obBvVvBbo....",
    "...obBvVvBbo....",
    "....obBvBbo.....",
    ".....obbbo......",
    "......ooo.......",
    "................",
]
COLOURS = {".": (0, 0, 0, 0), "o": (32, 40, 92, 255), "b": (53, 92, 150, 255), "B": (111, 176, 220, 255), "W": (234, 251, 255, 255),
           "v": (154, 79, 230, 255), "V": (90, 36, 160, 255)}
assert len(ART) == 16 and all(len(row) == 16 for row in ART)
image = Image.new("RGBA", (16, 16))
image.putdata([COLOURS[c] for row in ART for c in row])
image.save(os.path.join(ASSETS, "textures/item/abyss_soul.png"))
write("models/item/abyss_soul.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "delversrealm:item/abyss_soul"}})
write("items/abyss_soul.json", {"model": {"type": "minecraft:model", "model": "delversrealm:item/abyss_soul"}})

TEXT = {
    "item.delversrealm.abyss_soul": ("深淵魂", "Abyss Soul"),
    "item.delversrealm.abyss_soul.lore": ("封印の塔の下の迷宮で見つかる、燃え続ける魂", "A soul that still burns, from the dungeons below the seal towers"),
    "item.delversrealm.abyss_dungeon_key": ("深淵の迷宮の鍵", "Abyss Dungeon Key"),
    "item.delversrealm.abyss_dungeon_key.lore": ("封印の塔のそばの「封印の祭壇」で使う。塔ごとに行き先が違う", "For the sealed altars beside seal towers. The tower decides where it leads"),
    "item.delversrealm.abyss_dungeon_key.elsewhere": ("深淵の王国の封印の塔のそばにある「封印の祭壇」で使う鍵だ", "A key for the sealed altars beside the seal towers of the Abyssal Kingdom"),
    "block.delversrealm.dungeon_altar.needs_abyss_key": ("封印されている…「深淵の迷宮の鍵」が必要だ", "Sealed... it takes an Abyss Dungeon Key"),
    "dungeon.delversrealm.subtitle.deep": ("謎を解き、最奥を目指せ", "Solve its riddles and reach the depths"),
    "dungeon.delversrealm.gaol": ("深淵の地下牢", "Abyssal Gaol"),
    "dungeon.delversrealm.guardian.gaol": ("牢番長", "Gaol Captain"),
    "dungeon.delversrealm.boss.gaol": ("看守の巨王", "Gaoler King"),
    "dungeon.delversrealm.cathedral": ("彩光の大聖堂", "Cathedral of Coloured Light"),
    "dungeon.delversrealm.guardian.cathedral": ("大聖堂の番人", "Cathedral Warden"),
    "dungeon.delversrealm.boss.cathedral": ("裁きの大司教", "Archbishop of Judgment"),
    "dungeon.delversrealm.palace": ("灯の無い宮殿", "Lightless Palace"),
    "dungeon.delversrealm.guardian.palace": ("宮殿の番人", "Palace Warden"),
    "dungeon.delversrealm.boss.palace": ("灯喰らい", "Eater of Lights"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    path = os.path.join(ASSETS, f"lang/{lang}.json")
    words = json.load(open(path, encoding="utf-8"))
    words.update({key: value[i] for key, value in TEXT.items()})
    write(f"lang/{lang}.json", words)
print("texts and the soul written")
