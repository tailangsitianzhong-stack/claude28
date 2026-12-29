#!/usr/bin/env python3
"""Paints the fighters (nobody's uniform: olive and brown with an orange scarf) and builds their rifle out of the game's own blocks."""
import json, random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/client/resources/assets/chaos"
random.seed(4)


def shade(c, by):
    return tuple(max(0, min(255, int(v * by))) for v in c) + (255,)


def skin(name, coat, mask, hat):
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    def fill(x, y, w, h, colors, noise=0.09):
        for i in range(x, x + w):
            for j in range(y, y + h):
                im.putpixel((i, j), shade(random.choice(colors), 1 + random.uniform(-noise, noise)))

    camo = [coat, coat, tuple(int(v * 0.72) for v in coat), (92, 74, 48)]
    pants, boots, glove = [(86, 74, 52), (74, 64, 46)], [(44, 32, 24)], [(36, 34, 32)]
    fill(0, 0, 32, 16, [mask])  # head
    for x in range(8, 16):  # the slit for the eyes
        for y in (11, 12):
            im.putpixel((x, y), shade((176, 128, 98), 1 + random.uniform(-0.04, 0.04)))
    for x, c in ((9, (240, 240, 240)), (10, (52, 38, 30)), (13, (52, 38, 30)), (14, (240, 240, 240))):
        im.putpixel((x, 12), c + (255,))
    for x in (9, 10, 13, 14):  # they mean it
        im.putpixel((x, 11), (58, 40, 28, 255))
    fill(16, 16, 24, 16, camo)  # body
    fill(20, 20, 8, 3, [(206, 98, 30), (188, 84, 24)])  # scarf
    fill(20, 25, 8, 4, [(70, 60, 40), (62, 52, 34)])  # vest with pouches
    for x in (21, 23, 25, 27):
        for y in (26, 27):
            im.putpixel((x, y), (42, 36, 24, 255))
    fill(16, 30, 24, 1, [(40, 30, 22)])  # belt
    im.putpixel((23, 30), (190, 170, 90, 255))
    im.putpixel((24, 30), (190, 170, 90, 255))
    for x, y in ((40, 16), (32, 48)):  # arms
        fill(x, y, 16, 16, camo)
        fill(x, y + 13, 16, 3, glove)
        fill(x + 8, y, 4, 4, glove)
    for x, y in ((0, 16), (16, 48)):  # legs
        fill(x, y, 16, 16, pants)
        fill(x, y + 12, 16, 4, boots)
        fill(x + 8, y, 4, 4, boots)
    if hat == "helmet":
        fill(40, 0, 8, 8, camo)
        fill(32, 8, 32, 3, camo)
    elif hat == "beret":
        fill(40, 0, 8, 8, [(150, 40, 34), (134, 34, 30)])
        fill(32, 8, 32, 2, [(150, 40, 34), (134, 34, 30)])
        for x in range(41, 47):  # and dark glasses
            im.putpixel((x, 11), (16, 16, 18, 255))
            im.putpixel((x, 12), (24, 24, 28, 255))
    else:
        fill(32, 8, 32, 2, [(206, 98, 30), (188, 84, 24)])
        fill(56, 10, 3, 4, [(206, 98, 30), (188, 84, 24)])
    im.save(OUT / f"textures/entity/{name}.png")


skin("fighter_1", (84, 98, 52), (40, 40, 38), "helmet")
skin("fighter_2", (100, 104, 60), (52, 58, 36), "band")
skin("chief", (74, 88, 50), (34, 34, 34), "beret")

STEEL, WOOD, DARK = "#steel", "#wood", "#dark"
parts = [  # x0 y0 z0 x1 y1 z1, the muzzle at -z; round its hole four pieces, so that one looks into it
    (7.45, 7.5, -13, 8.55, 8.6, -5, STEEL), (7.0, 8.55, -15.5, 9.0, 9.05, -12.5, STEEL), (7.0, 7.05, -15.5, 9.0, 7.55, -12.5, STEEL), (7.0, 7.55, -15.5, 7.5, 8.55, -12.5, STEEL),
    (8.5, 7.55, -15.5, 9.0, 8.55, -12.5, STEEL), (7.5, 7.55, -13.2, 8.5, 8.55, -13, DARK), (7.75, 9.05, -14.6, 8.25, 10.6, -14, DARK),
    (7.0, 6.9, -6, 9.0, 9.2, 1, WOOD), (7.1, 6.9, 1, 8.9, 9.3, 11, DARK), (7.3, 9.3, 2, 8.7, 9.8, 10, STEEL), (7.7, 9.8, 7, 8.3, 10.6, 7.8, DARK),
    (7.3, 3.8, 2.2, 8.7, 6.9, 5.0, STEEL), (7.3, 1.2, 1.2, 8.7, 3.8, 4.0, STEEL), (7.3, 3.4, 8, 8.7, 6.9, 10, WOOD),
    (7.2, 6.0, 11, 8.8, 9.0, 15, WOOD), (7.2, 5.2, 15, 8.8, 9.0, 20, WOOD),
]
elements = []
for x0, y0, z0, x1, y1, z1, what in parts:
    def uv(a, b):
        return [2, 2, min(16, 2 + abs(a)), min(16, 2 + abs(b))]
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    elements.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {
        "north": {"uv": uv(dx, dy), "texture": what}, "south": {"uv": uv(dx, dy), "texture": what}, "east": {"uv": uv(dz, dy), "texture": what},
        "west": {"uv": uv(dz, dy), "texture": what}, "up": {"uv": uv(dx, dz), "texture": what}, "down": {"uv": uv(dx, dz), "texture": what}}})
json.dump({
    "textures": {"steel": "minecraft:block/cyan_terracotta", "wood": "minecraft:block/oak_planks", "dark": "minecraft:block/black_concrete", "particle": "minecraft:block/gray_concrete"},
    "elements": elements,
    "display": {
        "thirdperson_righthand": {"rotation": [0, -8, 0], "translation": [0.5, 1.5, -4], "scale": [0.95, 0.95, 0.95]},
        "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    },
}, open(OUT / "models/item/rifle.json", "w"), indent="\t")
json.dump({"model": {"type": "minecraft:model", "model": "chaos:item/rifle"}}, open(OUT / "items/rifle.json", "w"), indent="\t")
