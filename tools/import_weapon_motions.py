#!/usr/bin/env python3
"""Imports how the player moves with a weapon, and the effects shown along with it, from Blockbench.

    python3 tools/import_weapon_motions.py

Reads  models/weapon_motions/<weapon>.bbmodel (the rig of tools/gen_anim_rigs.py with its animations; cubes are ignored)
       models/weapon_effects/<name>.bbmodel (box UV, one embedded texture), <name>_glow.png (what of it glows, for solid ones)
Writes assets/delversrealm/weapon_motions/<weapon>.json, weapon_effects/<name>.json and textures/effect/<name>.png

Coordinates. The rig has the right arm at -x with the front at -z and y up. Seen in Blockbench that is a left arm; the
game's model space has the right arm at -x as well, but with y down. So everything is mirrored in y alone:
    position (x, y, z) -> (x, 24 - y, z)        rotation (x, y, z) -> (-x, y, -z)
and a cube gets its texture mirrored with it (one that was mirrored already comes out plain). (Companions and monsters are turned instead, see import_bbmodel.py.)
Files saved by Blockbench 5 hold the values of keyframes as they are, older ones with x (and for rotations y) negated.
"""
import base64
import json
import pathlib
import sys

from import_bbmodel import ASSETS, RENAME, ROOT, channel, r


def load(path):
    """The file with the properties of its groups merged into the outliner, as older files have them."""
    model = json.loads(path.read_text(encoding="utf-8"))
    groups = {g["uuid"]: g for g in model.get("groups", [])}

    def merge(node):
        if isinstance(node, str):
            return node
        return {**groups.get(node["uuid"], {}), **node, "children": [merge(c) for c in node["children"]]}

    model["outliner"] = [merge(n) for n in model["outliner"]]
    return model


def turn(rot):
    return [r(-rot[0]), r(rot[1]), r(-rot[2])]


def cube(e, origin):
    size = [b - a for a, b in zip(e["from"], e["to"])]
    if not e.get("box_uv"):
        sys.exit(f"{e['name']}: only box UV is supported")
    return {"name": e["name"], "origin": [r(e["from"][0] - origin[0]), r(origin[1] - e["to"][1]), r(e["from"][2] - origin[2])],
            "size": [r(v) for v in size], "uv_size": [r(v) for v in size], "uv": e.get("uv_offset", [0, 0]),
            "inflate": r(e.get("inflate", 0)), "mirror": not e.get("mirror_uv", False)}


def part(node, elements, parent):
    o = node["origin"]
    out = {"name": RENAME.get(node["name"], node["name"]), "pivot": [r(o[0] - parent[0]), r(parent[1] - o[1]), r(o[2] - parent[2])],
           "rotation": turn(node.get("rotation") or [0, 0, 0]), "cubes": [], "children": []}
    for child in node["children"]:
        if not isinstance(child, str):
            out["children"].append(part(child, elements, o))
        elif elements is not None:
            e = elements[child]
            rot = e.get("rotation") or [0, 0, 0]
            if any(rot):  # the game only turns whole parts
                c = e["origin"]
                out["children"].append({"name": e["name"] + "_tilt", "pivot": [r(c[0] - o[0]), r(o[1] - c[1]), r(c[2] - o[2])],
                                        "rotation": turn(rot), "cubes": [cube(e, c)], "children": []})
            else:
                out["cubes"].append(cube(e, o))
    return out


def animation(a, modern):
    bones = {}
    for animator in a["animators"].values():
        channels = {}
        for name in ("position", "rotation", "scale"):
            keys = [k for k in animator.get("keyframes", []) if k["channel"] == name]
            if not keys:
                continue
            rows = channel(name, keys, a["loop"] == "loop", a["length"])  # negates y of positions
            for row in rows:
                if not modern and name != "scale":
                    row[1] = r(-row[1])
                    if name == "rotation":
                        row[2] = r(-row[2])
                if name == "rotation":
                    row[1:4] = turn(row[1:4])
            channels[name] = rows
        if channels:
            bones[RENAME.get(animator["name"], animator["name"])] = channels
    return {"length": r(a["length"]), "loop": a["loop"] == "loop", "bones": bones}


def convert(path, cubes):
    model = load(path)
    modern = int(model["meta"]["format_version"].split(".")[0]) >= 5
    elements = {e["uuid"]: e for e in model["elements"]} if cubes else None
    return model, {"texture": [model["resolution"]["width"], model["resolution"]["height"]],
                   "parts": [part(n, elements, [0, 24, 0]) for n in model["outliner"]],
                   "animations": {a["name"]: animation(a, modern) for a in model["animations"]}}


def write(folder, name, out):
    target = ASSETS / folder / f"{name}.json"
    target.parent.mkdir(exist_ok=True)
    target.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(name, ", ".join(f"{n} {a['length']}s" for n, a in out["animations"].items()))


if __name__ == "__main__":
    for path in sorted((ROOT / "models/weapon_motions").glob("*.bbmodel")):
        write("weapon_motions", path.stem, convert(path, False)[1])
    for path in sorted((ROOT / "models/weapon_effects").glob("*.bbmodel")):
        model, out = convert(path, True)
        write("weapon_effects", path.stem, out)
        png = ASSETS / f"textures/effect/{path.stem}.png"
        png.parent.mkdir(exist_ok=True)
        png.write_bytes(base64.b64decode(model["textures"][0]["source"].split(",", 1)[1]))
        glow = path.with_name(path.stem + "_glow.png")
        if glow.exists():
            png.with_name(glow.name).write_bytes(glow.read_bytes())
