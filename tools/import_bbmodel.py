#!/usr/bin/env python3
"""Turns a Blockbench "Modded Entity" model (models/<job>.bbmodel) into what the mod loads:

  assets/delversrealm/companion_models/<job>.json              geometry
  assets/delversrealm/textures/entity/companion/<job>_<n>.png  textures

    python3 tools/import_bbmodel.py warrior

Blockbench coordinates are used as they are: y points up, the feet are at y = 0, the front faces -Z,
and the companion's right hand side is -X. Groups may be named head / body / right_arm / left_arm /
right_leg / left_leg (underscores and capitals do not matter). Their rotation points, and those of the
known extras (skirt, twintails ...), are set here, and extras are moved under the right parent
(skirt -> body, twintails and headgear -> head, shield -> left arm) if they were made at the top level.

If the .bbmodel contains a texture painted in Blockbench, that texture and the model's own UV layout are
used. Otherwise a colour-coded placeholder is drawn (right arm red, left arm blue, eyes on the face).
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

# Rotation points in Blockbench coordinates (x, y, z). Anything not listed uses its parent's.
PIVOTS = {
    "head": (0, 10, 0), "body": (0, 10, 0),
    "right_arm": (-3.75, 9, 0), "left_arm": (3.75, 9, 0),
    "right_leg": (-1.5, 4, 0), "left_leg": (1.5, 4, 0),
    "skirt": (0, 7, 0), "twintail_r": (-5.5, 17, 1.5), "twintail_l": (5.5, 17, 1.5),
}
PARENTS = {"skirt": "body", "twintail_r": "head", "twintail_l": "head", "headgear": "head", "shield": "left_arm"}
BODY = ["head", "body", "right_arm", "left_arm", "right_leg", "left_leg"]


def norm(name):
    n = name.lower().replace(" ", "").replace("-", "").replace("_", "")
    for known in list(PIVOTS) + list(PARENTS):
        if n == known.replace("_", ""):
            return known
    return name.strip().replace(" ", "_").lower()


def to_model(p):
    """Blockbench (y up, feet at 0) -> model space (y down, feet at 24)."""
    return (p[0], 24 - p[1], p[2])


def read_tree(bb):
    """[{name, origin, cubes: [element], children: [...]}] straight from the outliner."""
    elements = {e["uuid"]: e for e in bb["elements"]}
    groups = {g["uuid"]: g for g in bb["groups"]}

    def node(n):
        g = groups[n["uuid"]]
        out = {"name": norm(g["name"]), "origin": tuple(g.get("origin", [0, 0, 0])), "cubes": [], "children": []}
        for child in n["children"]:
            if isinstance(child, str):
                if elements[child]["type"] == "cube":
                    out["cubes"].append(elements[child])
            else:
                out["children"].append(node(child))
        return out

    tree = [node(n) for n in bb["outliner"] if isinstance(n, dict)]
    by_name = {n["name"]: n for n in tree}
    for n in list(tree):
        parent = by_name.get(PARENTS.get(n["name"]))
        if parent is not None and parent is not n:
            tree.remove(n)
            parent["children"].append(n)
    return tree


def walk(nodes, top=None):
    for n in nodes:
        t = top or n["name"]
        yield n, t
        yield from walk(n["children"], t)


def check_body(tree):
    names = {n["name"] for n in tree}
    missing = [n for n in BODY if n not in names]
    if missing:
        sys.exit("missing body groups: " + ", ".join(missing))


def convert(tree, uv_of):
    """tree -> geometry parts. uv_of(element) gives the cube's texture offset."""
    cubes = []

    def part(n, parent_pivot, parent_model):
        pivot = PIVOTS.get(n["name"]) or (n["origin"] if any(n["origin"]) else parent_pivot)
        model = to_model(pivot)
        out = {"name": n["name"], "pivot": [model[i] - parent_model[i] for i in range(3)], "rotation": [0, 0, 0],
               "cubes": [], "children": []}
        for e in n["cubes"]:
            cube = {
                "name": e["name"], "uv": list(uv_of(e)), "inflate": e.get("inflate", 0.0),
                "size": [e["to"][i] - e["from"][i] for i in range(3)],
                # model-space corner: x and z as in Blockbench, y measured down from the pivot
                "origin": [e["from"][0] - pivot[0], pivot[1] - e["to"][1], e["from"][2] - pivot[2]],
            }
            out["cubes"].append(cube)
            cubes.append(cube)
        out["children"] = [part(c, pivot, model) for c in n["children"]]
        return out

    parts = [part(n, (0, 0, 0), (0, 0, 0)) for n in tree]
    head = next(p for p in parts if p["name"] == "head")
    if not any(c["name"] == "hat" for c in head["children"]):  # vanilla humanoid models expect it
        head["children"].append({"name": "hat", "pivot": [0, 0, 0], "rotation": [0, 0, 0], "cubes": [], "children": []})
    return parts, cubes


def ceil3(size):
    return [int(-(-s // 1)) for s in size]


def box_faces(uv, size):
    """The six rectangles (x, y, w, h) of a box-UV net, as the model draws them."""
    u, v = uv
    w, h, d = ceil3(size)
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def placeholder(items, size):
    """items: [(uv, size, owner)] -> colour-coded template image."""
    colours = {"head": (250, 220, 200), "body": (120, 170, 120), "right_arm": (220, 70, 70), "left_arm": (70, 110, 220),
               "right_leg": (200, 160, 80), "left_leg": (160, 120, 200)}
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    px = img.load()
    for uv, cube_size, owner in items:
        base = colours.get(owner, (200, 200, 200))
        rects = box_faces(uv, cube_size)
        for which, (x0, y0, w, h) in rects.items():
            shade = {"top": 1.15, "bottom": 0.6, "front": 1.0, "back": 0.8, "right": 0.9, "left": 0.9}[which]
            col = tuple(min(255, round(b * shade)) for b in base)
            for y in range(h):
                for x in range(w):
                    px[x0 + x, y0 + y] = (*col, 255)
        if owner == "head" and cube_size[0] >= 8:  # eyes show which way she faces
            x0, y0, w, h = rects["front"]
            for ex in (2, w - 4):
                for dy in (4, 5):
                    for dx in (0, 1):
                        px[x0 + ex + dx, y0 + dy] = (30, 20, 30, 255)
    return img


def main():
    job = sys.argv[1]
    bb = json.load(open(os.path.join(ROOT, "models", job + ".bbmodel")))
    tree = read_tree(bb)
    check_body(tree)
    parts, cubes = convert(tree, lambda e: [int(e["uv_offset"][0]), int(e["uv_offset"][1])])

    textures = bb.get("textures") or []
    if textures and textures[0].get("source", "").startswith("data:image"):
        tex = Image.open(io.BytesIO(base64.b64decode(textures[0]["source"].split(",", 1)[1]))).convert("RGBA")
        note = "painted"
    else:
        sys.exit("no texture in the model yet: run tools/prepare_paint.py " + job + " first")
    geo = os.path.join(ASSETS, "companion_models")
    os.makedirs(geo, exist_ok=True)
    with open(os.path.join(geo, job + ".json"), "w") as f:
        json.dump({"texture": list(tex.size), "parts": parts}, f, indent=1)
    out = os.path.join(ASSETS, "textures/entity/companion")
    os.makedirs(out, exist_ok=True)
    for i in range(COLOURWAYS):
        tex.save(os.path.join(out, f"{job}_{i}.png"))
    print(job, "texture", tex.size, "cubes", len(cubes), note)


if __name__ == "__main__":
    main()
