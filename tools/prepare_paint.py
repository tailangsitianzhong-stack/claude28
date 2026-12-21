#!/usr/bin/env python3
"""Makes a Blockbench model ready for painting.

    python3 tools/prepare_paint.py warrior      # models/warrior.bbmodel -> models/warrior_paint.bbmodel

Every cube gets a fixed place on the texture (kept in models/<job>.uv.json, so painted pixels never move
when parts are added later) and the file gets an embedded template texture to paint on. Places are also
reserved for the planned extras, so adding those later does not disturb anything. If the model already
contains a painted texture, it is kept as it is and only new cubes get their places.
"""
import base64
import io
import json
import os
import sys
import uuid

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import import_bbmodel as ib  # noqa: E402

ROOT = ib.ROOT
SIZE = 128
RESERVED = [
    ("head", (10, 10, 10)), ("body", (6, 6, 3)), ("right_arm", (3, 6, 3)), ("left_arm", (3, 6, 3)),
    ("right_leg", (3, 4, 3)), ("left_leg", (3, 4, 3)),
    ("skirt", (8, 4, 5)), ("twintail_r", (3, 8, 3)), ("twintail_l", (3, 8, 3)), ("headgear", (11, 2, 2)),
    ("shield", (1, 7, 6)),
]


class Slots:
    def __init__(self, path):
        self.path = path
        data = json.load(open(path)) if os.path.exists(path) else {"slots": {}, "cursor": [0, 0, 0]}
        self.slots, self.cursor = data["slots"], data["cursor"]
        self.sizes = data.get("sizes", {})

    def alloc(self, key, size):
        if key in self.slots:
            return self.slots[key]
        w, h, d = ib.ceil3(size)
        tw, th = 2 * (w + d), h + d
        x, y, row = self.cursor
        if x + tw > SIZE:
            x, y, row = 0, y + row, 0
        if y + th > SIZE:
            sys.exit("texture is full")
        self.slots[key] = [x, y]
        self.sizes[key] = [w, h, d]
        self.cursor = [x + tw, y, max(row, th)]
        return self.slots[key]

    def save(self):
        json.dump({"slots": self.slots, "sizes": self.sizes, "cursor": self.cursor}, open(self.path, "w"), indent=1)


def main():
    job = sys.argv[1]
    src = os.path.join(ROOT, "models", job + ".bbmodel")
    bb = json.load(open(src))
    slots = Slots(os.path.join(ROOT, "models", job + ".uv.json"))
    for key, size in RESERVED:
        slots.alloc(key, size)

    tree = ib.read_tree(bb)
    ib.check_body(tree)
    keys = {}  # element uuid -> (slot key, owner)
    for node, top in ib.walk(tree):
        for n, e in enumerate(node["cubes"]):
            key = node["name"] if n == 0 else f"{node['name']}#{n}"
            slots.alloc(key, [e["to"][i] - e["from"][i] for i in range(3)])
            keys[e["uuid"]] = (key, top)

    textures = bb.get("textures") or []
    for e in bb["elements"]:
        if e["type"] != "cube" or e["uuid"] not in keys:
            continue
        u, v = slots.slots[keys[e["uuid"]][0]]
        w, h, d = (e["to"][i] - e["from"][i] for i in range(3))
        e["box_uv"] = True
        e["uv_offset"] = [u, v]
        rect = {
            "north": [u + d, v + d, u + d + w, v + d + h], "east": [u, v + d, u + d, v + d + h],
            "south": [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h], "west": [u + d + w, v + d, u + 2 * d + w, v + d + h],
            "up": [u + d + w, v + d, u + d, v], "down": [u + d + 2 * w, v, u + d + w, v + d],
        }
        e["faces"] = {f: {"uv": r, "texture": 0} for f, r in rect.items()}

    if not (textures and textures[0].get("source", "").startswith("data:image")):
        items = [(slots.slots[k], slots.sizes[k], ib.norm(k.split("#")[0])) for k in slots.slots if k in dict(RESERVED)]
        items += [(slots.slots[k], slots.sizes[k], t) for k, t in keys.values() if k not in dict(RESERVED)]
        img = ib.placeholder(items, (SIZE, SIZE))
        buf = io.BytesIO()
        img.save(buf, "PNG")
        bb["textures"] = [{
            "path": "", "name": job + ".png", "folder": "", "namespace": "", "id": "0", "width": SIZE, "height": SIZE,
            "uv_width": SIZE, "uv_height": SIZE, "particle": False, "use_as_default": False, "layers_enabled": False,
            "sync_to_project": "", "render_mode": "default", "render_sides": "auto", "frame_time": 1,
            "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False, "visible": True,
            "internal": True, "saved": False, "uuid": str(uuid.uuid4()),
            "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode(),
        }]
    bb["resolution"] = {"width": SIZE, "height": SIZE}
    slots.save()
    out = os.path.join(ROOT, "models", job + "_paint.bbmodel")
    json.dump(bb, open(out, "w"), separators=(",", ":"))
    print("wrote", out, "cubes", len(keys))


if __name__ == "__main__":
    main()
