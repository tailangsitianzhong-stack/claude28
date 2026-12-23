#!/usr/bin/env python3
"""Makes the rigs on which the weapon motions are animated (docs/anim/): the player's body in Blockbench's coordinates
(front -Z, right arm -X, feet at y 0) with a stand-in of one weapon in the right hand. The game will read the animations
by the bone names, so names and pivots must stay as they are here.

    python3 tools/gen_anim_rigs.py
"""
import base64, io, json, os, uuid
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "models/anim_rigs")
HAND = (-6, 13, 0)  # the pivot of the bone "weapon": the middle of the fist that leads the grip

BODY = {  # name: (pivot, from, to, colour)
    "body": ((0, 12, 0), (-4, 12, -2), (4, 24, 2), (110, 130, 120)),
    "head": ((0, 24, 0), (-4, 24, -4), (4, 32, 4), (196, 150, 120)),
    "right_arm": ((-5, 22, 0), (-8, 12, -2), (-4, 24, 2), (200, 90, 80)),
    "left_arm": ((5, 22, 0), (4, 12, -2), (8, 24, 2), (80, 110, 200)),
    "right_leg": ((-2, 12, 0), (-4, 0, -2), (0, 12, 2), (90, 80, 100)),
    "left_leg": ((2, 12, 0), (0, 0, -2), (4, 12, 2), (70, 62, 80)),
}


def along(z0, z1, half_x, half_y, y=0, colour=(150, 150, 150)):
    """A box of the weapon, from z0 to z1 measured from the fist (negative is forward), y above it."""
    x, hy, hz = HAND
    return ((x - half_x, hy + y - half_y, hz + z0), (x + half_x, hy + y + half_y, hz + z1), colour)


GOLD, GRIP, ICE, SUN, DARK, RED = (190, 150, 70), (50, 40, 60), (130, 200, 250), (235, 110, 50), (50, 45, 60), (216, 40, 80)
WOOD, LEAF, VIOLET = (96, 70, 44), (70, 160, 80), (143, 104, 230)
WEAPONS = {
    # at rotation 0 the blade (or pole) points forward and its cutting side down
    "thunder_sword": [along(-3, 5, 1, 1, colour=GRIP), along(-5, -3, 1, 4, colour=GOLD), along(-21, -5, 1, 2, colour=ICE)],
    "sun_greatsword": [along(-3, 9, 1, 1, colour=GRIP), along(-5, -3, 1, 6, colour=GOLD), along(-33, -5, 1, 3, colour=SUN)],
    "umbral_scythe": [along(-24, 14, 1, 1, colour=DARK), along(-26, -22, 1, 2, colour=GOLD),
                      along(-25, -22, 1, 4, y=-6, colour=RED), along(-21, -18, 1, 3, y=-11, colour=RED)],
    # head and shaft of the great hammer; the head's flat side strikes
    "crystal_hammer": [along(-22, 12, 1, 1, colour=DARK), along(-30, -20, 4, 7, y=-1, colour=VIOLET), along(-31, -29, 3, 5, y=-1, colour=GOLD)],
    # the coiled whip; its lash is a model of its own (whip_lash)
    "verdant_whip": [along(-5, 6, 1, 1, colour=WOOD), along(-7, -5, 2, 2, colour=GOLD), along(-9, -1, 1, 3, y=-5, colour=LEAF)],
}


def uid(*parts): return str(uuid.uuid5(uuid.NAMESPACE_URL, "delversrealm/rig/" + "/".join(parts)))


def rig(weapon):
    cubes = [(name, *BODY[name][1:]) for name in BODY] + [(f"weapon_{i}", *c) for i, c in enumerate(WEAPONS[weapon])]
    tex = Image.new("RGBA", (256, 256))
    elements, u, v, row = [], 0, 0, 0
    for name, start, end, colour in cubes:
        w, h, d = (end[i] - start[i] for i in range(3))
        width, height = 2 * (w + d), d + h
        if u + width > 256:
            u, v, row = 0, v + row, 0
        tex.paste(colour + (255,), (u, v, u + width, v + height))
        light = tuple(min(255, c + 45) for c in colour)
        tex.paste(light + (255,), (u + d, v + d, u + d + w, v + d + h))  # the front face is lighter
        if name == "head":
            for x in (1, 5):
                tex.paste((30, 30, 40, 255), (u + d + x, v + d + 3, u + d + x + 2, v + d + 5))
        pivot = BODY[name][0] if name in BODY else HAND
        elements.append({"name": name, "type": "cube", "uuid": uid(weapon, "cube", name), "box_uv": True, "uv_offset": [u, v],
                         "from": list(start), "to": list(end), "origin": list(pivot), "faces": {}})
        u, row = u + width, max(row, height)

    def group(name, pivot, children):
        own = [uid(weapon, "cube", name)] if name in BODY else []
        return {"name": name, "uuid": uid(weapon, "group", name), "origin": list(pivot), "export": True, "visibility": True,
                "isOpen": True, "children": own + children}

    held = group("weapon", HAND, [uid(weapon, "cube", f"weapon_{i}") for i in range(len(WEAPONS[weapon]))])
    upper = [group("head", BODY["head"][0], []), group("right_arm", BODY["right_arm"][0], [held]), group("left_arm", BODY["left_arm"][0], [])]
    body = group("body", BODY["body"][0], upper)
    root = group("root", (0, 0, 0), [body, group("right_leg", BODY["right_leg"][0], []), group("left_leg", BODY["left_leg"][0], [])])
    png = io.BytesIO()
    tex.save(png, "PNG")
    return {"meta": {"format_version": "4.10", "model_format": "modded_entity", "box_uv": True}, "name": f"rig_{weapon}",
            "model_identifier": f"rig_{weapon}", "resolution": {"width": 256, "height": 256}, "elements": elements, "outliner": [root],
            "textures": [{"name": "rig.png", "id": "0", "uuid": uid(weapon, "texture"), "uv_width": 256, "uv_height": 256,
                          "source": "data:image/png;base64," + base64.b64encode(png.getvalue()).decode()}],
            "animations": []}


os.makedirs(OUT, exist_ok=True)
for weapon in WEAPONS:
    with open(os.path.join(OUT, f"rig_{weapon}.bbmodel"), "w", encoding="utf-8") as f:
        json.dump(rig(weapon), f, separators=(",", ":"))
    print(weapon, "written")
