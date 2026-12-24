#!/usr/bin/env python3
"""Makes the Blockbench file from which the pieces of armour are started (docs/ARMOR_MODELS.md): the bones of the player
where the game has them, a body to build around (cubes called reference_*, to be deleted at the end) and an empty
animation "float".

    python3 tools/gen_armor_template.py
"""
import base64, io, json, os, uuid
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "models/armor_template/armor_template.bbmodel")
SIZE, DENSITY = 128, 4  # units of the texture layout, and dots of the picture for each

# As Blockbench shows a Modded Entity: feet at y 0, front -Z, the right arm on the side of +X.
BONES = {  # name: (pivot, from, to, colour); the same table is checked by tools/import_bbmodel.py (PLAYER_BONES)
    "head": ((0, 24, 0), (-4, 24, -4), (4, 32, 4), (196, 150, 120)),
    "hat": ((0, 24, 0), None, None, None),
    "body": ((0, 24, 0), (-4, 12, -2), (4, 24, 2), (110, 130, 120)),
    "right_arm": ((5, 22, 0), (4, 12, -2), (8, 24, 2), (200, 90, 80)),
    "left_arm": ((-5, 22, 0), (-8, 12, -2), (-4, 24, 2), (80, 110, 200)),
    "right_leg": ((1.9, 12, 0), (-0.1, 0, -2), (3.9, 12, 2), (90, 80, 100)),
    "left_leg": ((-1.9, 12, 0), (-3.9, 0, -2), (0.1, 12, 2), (70, 62, 80)),
}


def uid(*parts): return str(uuid.uuid5(uuid.NAMESPACE_URL, "delversrealm/armor/" + "/".join(parts)))


texture, elements, u, v, row = Image.new("RGBA", (SIZE, SIZE)), [], 0, 0, 0
for name, (pivot, start, end, colour) in BONES.items():
    if start is None:
        continue
    w, h, d = (round(end[i] - start[i]) for i in range(3))
    width, height = 2 * (w + d), d + h
    if u + width > SIZE:
        u, v, row = 0, v + row, 0
    texture.paste(colour + (255,), (u, v, u + width, v + height))
    texture.paste(tuple(min(255, c + 45) for c in colour) + (255,), (u + d, v + d, u + d + w, v + d + h))  # the front is lighter
    if name == "head":
        for x in (1, 5):
            texture.paste((30, 30, 40, 255), (u + d + x, v + d + 3, u + d + x + 2, v + d + 5))
    elements.append({"name": f"reference_{name}", "type": "cube", "uuid": uid("cube", name), "box_uv": True, "uv_offset": [u, v],
                     "from": list(start), "to": list(end), "origin": list(pivot), "faces": {}})
    u, row = u + width, max(row, height)

png = io.BytesIO()
texture.resize((SIZE * DENSITY, SIZE * DENSITY), Image.NEAREST).save(png, "PNG")


def bone(name):
    children = [uid("cube", name)] if BONES[name][1] else []
    if name == "head":
        children.append(bone("hat"))
    return {"name": name, "uuid": uid("group", name), "origin": list(BONES[name][0]), "export": True, "visibility": True, "isOpen": True,
            "children": children}


model = {"meta": {"format_version": "4.10", "model_format": "modded_entity", "box_uv": True}, "name": "armor_template",
         "modded_entity_version": "1.17", "modded_entity_flip_y": True, "visible_box": [5, 7, 3],
         "resolution": {"width": SIZE, "height": SIZE}, "elements": elements, "outliner": [bone(n) for n in BONES if n != "hat"],
         "textures": [{"name": "armor_template.png", "id": "0", "uuid": uid("texture"), "width": SIZE * DENSITY, "height": SIZE * DENSITY,
                       "uv_width": SIZE, "uv_height": SIZE, "source": "data:image/png;base64," + base64.b64encode(png.getvalue()).decode()}],
         "animations": [{"uuid": uid("animation"), "name": "float", "loop": "loop", "override": False, "length": 6, "snapping": 24, "animators": {}}]}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(model, f, separators=(",", ":"))
print("armor_template written")
