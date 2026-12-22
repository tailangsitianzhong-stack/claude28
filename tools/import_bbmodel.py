#!/usr/bin/env python3
"""Imports the companion models and their animations from Blockbench.

    python3 tools/import_bbmodel.py [warrior miner priest]

Reads  models/companions/<job>.bbmodel (box UV, one embedded texture) and writes
       assets/delversrealm/companion_models/<job>.json
       assets/delversrealm/textures/entity/companion/<job>.png

Coordinates. Blockbench is y up with the feet at 0; the game's model space is y down with the feet at 24.
Both have the front at -z, and one becomes the other by half a turn around z, so nothing gets mirrored:
    position (x, y, z) -> (-x, 24 - y, z)        rotation (x, y, z) -> (-x, -y, z)
Keyframes are stored by Blockbench with x (and for rotations y) negated already, so they are written as they are,
apart from the y of positions, which points down in the game.
"""
import base64
import json
import math
import pathlib
import sys

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/delversrealm"
# grip: turns a weapon in the hand (Blockbench degrees) without touching the file or its animations.
JOBS = {
    "warrior": {},
    "miner": {"grip": {"pickaxe": [150, 0, 45]}},  # head up: as modelled it went into the ground
    "priest": {},
}
# Faces of different cubes in one plane flicker in the game; the smaller cube is grown by this much (pixels) per layer.
LAYER = 0.02
# The game's animation code reserves the name "root" for the whole model.
RENAME = {"root": "base"}


def r(v):
    v = round(float(v), 4)
    return 0 if v == 0 else (int(v) if v == int(v) else v)


def point(p, parent):
    """A Blockbench point relative to the parent's origin, in model space."""
    return [r(-(p[0] - parent[0])), r(-(p[1] - parent[1])), r(p[2] - parent[2])]


def turn(rot):
    return [r(-rot[0]), r(-rot[1]), r(rot[2])]


def faces(e):
    """The six faces of a cube in the resting pose, as (normal, distance, corners)."""
    x, y, z = (math.radians(a) for a in e.get("rotation") or (0, 0, 0))
    c, s = math.cos, math.sin
    m = (np.array([[c(z), -s(z), 0], [s(z), c(z), 0], [0, 0, 1]]) @ np.array([[c(y), 0, s(y)], [0, 1, 0], [-s(y), 0, c(y)]])
         @ np.array([[1, 0, 0], [0, c(x), -s(x)], [0, s(x), c(x)]]))
    grow, pivot = e.get("inflate", 0), np.array(e["origin"], float)
    ends = (np.array(e["from"]) - grow, np.array(e["to"]) + grow)
    for axis in range(3):
        for side in (0, 1):
            normal = np.zeros(3)
            normal[axis] = side * 2 - 1
            corners = []
            for a, b in ((0, 0), (0, 1), (1, 1), (1, 0)):
                p = np.zeros(3)
                p[axis], p[(axis + 1) % 3], p[(axis + 2) % 3] = ends[side][axis], ends[a][(axis + 1) % 3], ends[b][(axis + 2) % 3]
                corners.append(m @ (p - pivot) + pivot)
            normal = m @ normal
            yield normal, normal @ corners[0], np.array(corners)


def overlap(a, b, normal):
    """Whether two rectangles in the same plane cover each other (more than by a sliver)."""
    for quad in (a, b):
        for i in range(2):
            axis = np.cross(normal, quad[i + 1] - quad[i])
            length = np.linalg.norm(axis)
            if length < 1e-6:
                return False
            pa, pb = a @ axis / length, b @ axis / length
            if min(pa.max(), pb.max()) - max(pa.min(), pb.min()) < 0.02:
                return False
    return True


def separate(elements):
    """Finds cubes with faces in the same plane and returns by how much to grow each of them: {uuid: pixels}."""
    volume = {e["uuid"]: math.prod(b - a for a, b in zip(e["from"], e["to"])) for e in elements}
    order = sorted((e for e in elements if e["name"] != "closed_eyes_overlay"), key=lambda e: -volume[e["uuid"]])
    sides = {e["uuid"]: list(faces(e)) for e in order}
    layer = {}
    for i, e in enumerate(order):
        layer[e["uuid"]] = max((layer[o["uuid"]] + 1 for o in order[:i] if any(
            na @ nb > 0.9999 and abs(da - db) < 0.01 and overlap(a, b, na)
            for na, da, a in sides[e["uuid"]] for nb, db, b in sides[o["uuid"]])), default=0)
    return {k: v * LAYER for k, v in layer.items() if v}


def cube(e, origin):
    size = [b - a for a, b in zip(e["from"], e["to"])]
    corner = [-(e["to"][0] - origin[0]), -(e["to"][1] - origin[1]), e["from"][2] - origin[2]]
    return {
        "name": e["name"], "origin": [r(v) for v in corner], "size": [r(v) for v in size],
        # these textures give every face its size rounded up to whole pixels
        "uv_size": [math.ceil(v - 1e-4) for v in size],
        "uv": e["uv_offset"], "inflate": r(e.get("inflate", 0)),
    }


def regrip(group, grips):
    """Puts the contents of a gripped bone into a turned child of it; the bone itself stays for the animations."""
    for child in group["children"]:
        if not isinstance(child, str):
            regrip(child, grips)
    if group["name"] in grips:
        group["children"] = [{"name": group["name"] + "_grip", "origin": group["origin"],
                              "rotation": grips[group["name"]], "children": group["children"]}]


def part(group, elements, parent_origin):
    origin = group["origin"]
    out = {"name": RENAME.get(group["name"], group["name"]), "pivot": point(origin, parent_origin),
           "rotation": turn(group.get("rotation") or [0, 0, 0]), "cubes": [], "children": []}
    tilted = {}
    for child in group["children"]:
        if not isinstance(child, str):
            out["children"].append(part(child, elements, origin))
            continue
        e = elements[child]
        if not e.get("box_uv") or e.get("mirror_uv"):
            sys.exit(f"{e['name']}: only box UV without mirroring is supported")
        rot = e.get("rotation") or [0, 0, 0]
        if not any(rot):
            out["cubes"].append(cube(e, origin))
            continue
        # The game only turns whole parts: cubes sharing a pivot and an angle become one child part.
        key = (tuple(e["origin"]), tuple(rot))
        if key not in tilted:
            tilted[key] = {"name": e["name"] + "_tilt", "pivot": point(e["origin"], origin), "rotation": turn(rot),
                           "cubes": [], "children": []}
        tilted[key]["cubes"].append(cube(e, e["origin"]))
    out["children"] += tilted.values()
    return out


def channel(name, keyframes, loop, length):
    keys = sorted(keyframes, key=lambda k: k["time"])
    rows = []
    for i, k in enumerate(keys):
        p = k["data_points"][0]
        v = [float(p["x"]), float(p["y"]), float(p["z"])]
        if name == "position":
            v[1] = -v[1]
        if name == "scale":
            v = [a - 1 for a in v]
        kinds = {k["interpolation"], keys[i - 1]["interpolation"]} if i else {"linear"}
        if i and keys[i - 1]["interpolation"] == "step":  # hold the previous value until just before this one
            rows.append([r(k["time"] - 0.001), *rows[-1][1:4], "linear"])
        unknown = kinds - {"linear", "catmullrom", "step"}
        if unknown:
            sys.exit(f"unsupported interpolation {unknown}")
        # a segment is smooth when either end is; the game reads that from the later keyframe
        smooth = "catmullrom" in kinds and "step" not in kinds
        rows.append([r(k["time"]), *(r(a) for a in v), "smooth" if smooth else "linear"])
    if loop and len(rows) > 2 and rows[0][0] == 0 and abs(rows[-1][0] - length) < 1e-3:
        # neighbours beyond both ends, so that smooth curves join up where the loop restarts
        before, after = rows[-2], rows[1]
        rows = [[r(before[0] - length), *before[1:]]] + rows + [[r(after[0] + length), *after[1:]]]
    return rows


def animation(a):
    loop = a["loop"] == "loop"
    bones = {}
    for animator in a["animators"].values():
        channels = {}
        for name in ("position", "rotation", "scale"):
            keys = [k for k in animator["keyframes"] if k["channel"] == name]
            if keys:
                channels[name] = channel(name, keys, loop, a["length"])
        if channels:
            bones[RENAME.get(animator["name"], animator["name"])] = channels
    return {"length": r(a["length"]), "loop": loop, "bones": bones}


def run(job):
    model = json.loads((ROOT / f"models/companions/{job}.bbmodel").read_text())
    elements = {e["uuid"]: e for e in model["elements"]}
    grown = separate(model["elements"])
    for uuid, amount in grown.items():
        elements[uuid]["inflate"] = elements[uuid].get("inflate", 0) + amount
    for g in model["outliner"]:
        if not isinstance(g, str):
            regrip(g, JOBS[job].get("grip", {}))
    parts = [part(g, elements, [0, 24, 0]) for g in model["outliner"] if not isinstance(g, str)]
    out = {"texture": [model["resolution"]["width"], model["resolution"]["height"]], "parts": parts,
           "animations": {a["name"]: animation(a) for a in model["animations"]}}
    target = ASSETS / f"companion_models/{job}.json"
    target.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")) + "\n")
    texture = model["textures"][0]["source"].split(",", 1)[1]
    (ASSETS / f"textures/entity/companion/{job}.png").write_bytes(base64.b64decode(texture))
    print(job, len(elements), "cubes,", len(grown), f"grown (up to {max(grown.values(), default=0):.2f}),", ", ".join(f"{n} {a['length']}s" for n, a in out["animations"].items()))


if __name__ == "__main__":
    for job in sys.argv[1:] or JOBS:
        run(job)
