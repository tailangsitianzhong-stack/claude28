#!/usr/bin/env python3
"""Generates the files of the Revival Feather: recipe, item definition, model and texture.

    python3 tools/gen_revival.py
"""
import json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "companions/src/main/resources")


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


write("data/delversrealm/recipe/revival_feather.json", {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "pattern": [" G ", "GFG", " G "],
    "key": {"G": "minecraft:gold_ingot", "F": "minecraft:feather"},
    "result": {"id": "delversrealm:revival_feather"},
})
write("assets/delversrealm/items/revival_feather.json", {"model": {"type": "minecraft:model", "model": "delversrealm:item/revival_feather"}})
write("assets/delversrealm/models/item/revival_feather.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "delversrealm:item/revival_feather"}})

# A golden feather standing at a slant, with a few sparks. o outline, D dark, M mid, L light, q quill, * spark
ART = [
    "................",
    "...........ooo..",
    ".........ooLLLo.",
    "...*....oLLLMMo.",
    "......ooLLqMMDo.",
    ".....oLLLqMMMDo.",
    "....oLLMqMMMDo..",
    "....oLMqMMMDo..*",
    "...oLMqMMDDo....",
    "...oMqMMDoo.....",
    "...oqMDDo.......",
    "..oqooo.........",
    "..qo.......*....",
    ".qo.............",
    ".o..............",
    "................",
]
COLORS = {".": (0, 0, 0, 0), "o": (122, 74, 16, 255), "D": (214, 142, 30, 255), "M": (250, 196, 52, 255),
          "L": (255, 236, 140, 255), "q": (255, 252, 230, 255), "*": (255, 250, 200, 255)}
assert len(ART) == 16 and all(len(row) == 16 for row in ART)
image = Image.new("RGBA", (16, 16))
image.putdata([COLORS[c] for row in ART for c in row])
path = os.path.join(ROOT, "assets/delversrealm/textures/item/revival_feather.png")
image.save(path)
print("revival feather written")
