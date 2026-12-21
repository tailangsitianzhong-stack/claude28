#!/usr/bin/env python3
"""Turns a Blockbench "Modded Entity" model (models/<job>.bbmodel) into what the mod loads:

  assets/delversrealm/companion_models/<job>.json              geometry
  assets/delversrealm/textures/entity/companion/<job>_<n>.png  textures

    python3 tools/import_bbmodel.py warrior

Blockbench coordinates are used as they are: y points up, the feet are at y = 0, the front faces -Z,
and the companion's right hand side is -X. The six body groups may be named head / body / right_arm /
left_arm / right_leg / left_leg (underscores and capitals do not matter); their rotation points are
set here, so the model does not need to define them.

If the .bbmodel has a texture painted in Blockbench, that texture and the model's own UV layout are
used (the same image for every colourway, until recoloured). Otherwise a colour-coded placeholder is
drawn: right arm red, left arm blue, and eyes on the face, so that the orientation can be checked.
"""
import base64
import io
import json
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/delversrealm")
COLOURWAYS = 8

# Rotation points in Blockbench coordinates (x, y, z).
PIVOTS = {
    "head": (0, 10, 0), "body": (0, 10, 0),
    "right_arm": (-3.75, 9, 0), "left_arm": (3.75, 9, 0),
    "right_leg": (-1.5, 4, 0), "left_leg": (1.5, 4, 0),
}
BODY = ["head", "body", "right_arm", "left_arm", "right_leg", "left_leg"]


def norm(name):
    n = name.lower().replace(" ", "").replace("-", "").replace("_", "")
    for canonical in PIVOTS:
        if n == canonical.replace("_", ""):
            return canonical
    return name.strip().replace(" ", "_").lower()


def to_model(p):
    """Blockbench (y up, feet at 0) -> model space (y down, feet at 24)."""
    return [p[0], 24 - p[1], p[2]]


def convert(bb):
    elements = {e["uuid"]: e for e in bb["elements"]}
    groups = {g["uuid"]: g for g in bb["groups"]}
    cubes = []

    def part(node, parent_pivot):
        g = groups[node["uuid"]]
        name = norm(g["name"])
        origin = g.get("origin", [0, 0, 0])
        pivot = PIVOTS.get(name) or (tuple(origin) if any(origin) else parent_pivot)
        out = {"name": name, "pivot": to_model(pivot), "rotation": [0, 0, 0], "cubes": [], "children": []}
        for child in node["children"]:
            if isinstance(child, str):
                e = elements[child]
                if e["type"] != "cube":
                    continue
                size = [e["to"][i] - e["from"][i] for i in range(3)]
                cube = {
                    "name": e["name"], "uv": [0, 0], "inflate": e.get("inflate", 0.0), "size": size,
                    # model-space corner: x and z as in Blockbench, y measured down from the pivot
                    "origin": [e["from"][0] - pivot[0], pivot[1] - e["to"][1], e["from"][2] - pivot[2]],
                    "_uv_offset": e.get("uv_offset", [0, 0]),
                }
                out["cubes"].append(cube)
                cubes.append(cube)
            else:
                out["children"].append(part(child, pivot))
        return out

    parts = [part(n, (0, 0, 0)) for n in bb["outliner"] if isinstance(n, dict)]
    names = {p["name"] for p in parts}
    missing = [n for n in BODY if n not in names]
    if missing:
        sys.exit("missing body groups: " + ", ".join(missing))
    head = next(p for p in parts if p["name"] == "head")
    if not any(c["name"] == "hat" for c in head["children"]):  # vanilla humanoid models expect it
        head["children"].append({"name": "hat", "pivot": [0, 0, 0], "rotation": [0, 0, 0], "cubes": [], "children": []})
    return parts, cubes


def pack(cubes, width):
    """Lay the cubes' box-UV nets out left to right, top to bottom."""
    x = y = row = 0
    for c in sorted(cubes, key=lambda c: -(c["size"][1] + c["size"][2])):
        w, h, d = (int(-(-s // 1)) for s in c["size"])
        tw, th = 2 * (w + d), h + d
        if x + tw > width:
            x, y, row = 0, y + row, 0
        c["uv"] = [x, y]
        x += tw
        row = max(row, th)
    return y + row


def faces(c):
    u, v = c["uv"]
    w, h, d = (int(-(-s // 1)) for s in c["size"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def placeholder(parts_by_cube, size):
    colours = {"head": (250, 220, 200), "body": (120, 170, 120), "right_arm": (220, 70, 70), "left_arm": (70, 110, 220),
               "right_leg": (200, 160, 80), "left_leg": (160, 120, 200)}
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    px = img.load()
    for c, owner in parts_by_cube:
        base = colours.get(owner, (200, 200, 200))
        for which, (x0, y0, w, h) in faces(c).items():
            shade = {"top": 1.15, "bottom": 0.6, "front": 1.0, "back": 0.8, "right": 0.9, "left": 0.9}[which]
            col = tuple(min(255, round(b * shade)) for b in base)
            for y in range(h):
                for x in range(w):
                    px[x0 + x, y0 + y] = (*col, 255)
        if owner == "head":  # eyes show which way she faces
            x0, y0, w, h = faces(c)["front"]
            for ex in (2, w - 4):
                for dy in (4, 5):
                    for dx in (0, 1):
                        px[x0 + ex + dx, y0 + dy] = (30, 20, 30, 255)
        if owner == "body":
            x0, y0, w, h = faces(c)["front"]
            for x in range(w):
                px[x0 + x, y0 + 1] = (255, 255, 255, 255)
    return img


def main():
    job = sys.argv[1]
    bb = json.load(open(os.path.join(ROOT, "models", job + ".bbmodel")))
    width, height = bb["resolution"]["width"], bb["resolution"]["height"]
    parts, cubes = convert(bb)

    painted = None
    if bb.get("textures") and bb["textures"][0].get("source", "").startswith("data:image"):
        painted = Image.open(io.BytesIO(base64.b64decode(bb["textures"][0]["source"].split(",", 1)[1]))).convert("RGBA")
        for c in cubes:
            c["uv"] = [int(c.pop("_uv_offset")[0]), int(0)]  # placeholder, replaced below
        # the model's own UV offsets
        for c, e in zip(cubes, [e for e in bb["elements"] if e["type"] == "cube"]):
            c["uv"] = [int(e["uv_offset"][0]), int(e["uv_offset"][1])]
        size = painted.size
    else:
        height = max(height, 16)
        used = pack(cubes, width)
        while height < used:
            height *= 2
        size = (width, height)
    for c in cubes:
        c.pop("_uv_offset", None)

    owner = {}

    def walk(p, top):
        for c in p["cubes"]:
            owner[id(c)] = top
        for ch in p["children"]:
            walk(ch, top)

    for p in parts:
        walk(p, p["name"])
    geo = os.path.join(ASSETS, "companion_models")
    os.makedirs(geo, exist_ok=True)
    with open(os.path.join(geo, job + ".json"), "w") as f:
        json.dump({"texture": list(size), "parts": parts}, f, indent=1)

    tex = painted or placeholder([(c, owner[id(c)]) for c in cubes], size)
    out = os.path.join(ASSETS, "textures/entity/companion")
    os.makedirs(out, exist_ok=True)
    for i in range(COLOURWAYS):
        tex.save(os.path.join(out, f"{job}_{i}.png"))
    print(job, "texture", size, "cubes", len(cubes), "painted" if painted else "placeholder")


if __name__ == "__main__":
    main()
