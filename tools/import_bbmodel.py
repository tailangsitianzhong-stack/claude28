#!/usr/bin/env python3
"""Imports the models of companions, monsters and armour and their animations from Blockbench.

    python3 tools/import_bbmodel.py [warrior miner priest ruin_soldier verdant_king_helmet ...]

Reads  models/companions/<job>.bbmodel, models/monsters/<name>.bbmodel or models/armor/<set>_<piece>.bbmodel (box UV,
       one embedded texture) and writes
       assets/delversrealm/{companion,monster,armor}_models/<name>.json
       assets/delversrealm/textures/entity/{companion,monster,armor}/<name>.png

Coordinates. Blockbench is y up with the feet at 0; the game's model space is y down with the feet at 24.
Both have the front at -z, and one becomes the other by half a turn around z, so nothing gets mirrored:
    position (x, y, z) -> (-x, 24 - y, z)        rotation (x, y, z) -> (-x, -y, z)
Keyframes are stored by Blockbench with x (and for rotations y) negated already, so they are written as they are,
apart from the y of positions, which points down in the game.
"""
import base64
import io
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/delversrealm"
COMPANION_ASSETS = ROOT / "companions/src/main/resources/assets/delversrealm"  # a mod of their own
# order: the order the axes of a rotation are applied in, outermost first. Blockbench and the game use "ZYX", but
# the current files were written for "XYZ": read Blockbench's way, the heads of the axe and the pickaxe come off their
# handles and the warrior's axe arm goes behind her hair. Cubes and animations are both turned into "ZYX". Drop it
# once a file opens correctly in Blockbench.
# grip: turns a weapon in the hand (Blockbench degrees) without touching the file or its animations; unused now.
JOBS = {
    "warrior": {"order": "XYZ"},
    "miner": {"order": "XYZ"},
    "priest": {"order": "XYZ"},
}
# Monsters are made for Blockbench as it is: rotations in its order, mirrored box UV, and texture coordinates from the
# exact cube sizes (the companions' textures round them up to whole pixels).
# A monster may come with models/monsters/<name>_glow.png, the dots of its texture that shine in the dark.
MONSTERS = ["ruin_soldier", "ruin_archer", "ruin_golem", "ruin_acolyte", "ruin_seraph", "ruin_knight_lord",
            "crystal_soldier", "crystal_archer", "crystal_golem", "crystal_mausoleum_acolyte", "crystal_mausoleum_seraph",
            "mausoleum_crystal_golem", "ember_soldier", "ember_archer", "ember_golem", "ember_acolyte", "ember_siege_beast",
            "ember_forge_master", "ocean_soldier", "ocean_archer", "ocean_golem", "ocean_acolyte", "ocean_seraph", "ocean_leviathan",
            "storm_soldier", "storm_archer", "storm_golem", "storm_acolyte", "storm_seraph", "storm_swordmaster",
            "blood_soldier", "blood_archer", "blood_golem", "blood_acolyte", "blood_seraph", "blood_reaper", "abyss_king"]
# The monsters of the open realms and of the castle: many cubes each, and many of them in sight at once, so that like
# armour they note which faces are worth drawing.
WILD = ["moss_sentinel", "moss_arbalist", "tomb_warrior", "sand_archer", "mist_stalker", "mist_caller", "ruin_colossus",
        "abyss_soldier", "soulfire_archer", "abyss_knight", "abyss_priest", "abyss_royal_guard", "ash_revenant", "withered_walker", "mire_crawler",
        "gear_footman", "clock_gunner", "winding_mender", "cog_moth", "bell_warden", "waypoint_stele",
        "clockwork_regent", "clock_cannon", "cannonball", "time_core",
        "tomb_blade", "spear_warden", "wrap_priest", "tomb_scarab", "jackal_executioner", "trial_pharaoh",
        "mist_dancer", "lamp_archer", "resin_weaver", "strayfire", "antler_keeper", "mist_sovereign", "spirit_lantern",
        "sunlit_gear_footman", "sunlit_clock_gunner", "sunlit_winding_mender", "sunlit_cog_moth", "sunlit_bell_warden", "sunlit_clockwork_regent",
        "sunlit_tomb_blade", "sunlit_spear_warden", "sunlit_wrap_priest", "sunlit_tomb_scarab", "sunlit_jackal_executioner", "sunlit_trial_pharaoh",
        "sunlit_mist_dancer", "sunlit_lamp_archer", "sunlit_resin_weaver", "sunlit_strayfire", "sunlit_antler_keeper", "sunlit_mist_sovereign",
        "piston_brute", "coffin_guard", "resin_hulk", "sunlit_piston_brute", "sunlit_coffin_guard", "sunlit_resin_hulk",
        "riddle_statue", "order_button", "fate_door", "riddle_lamp",
        "gaoler_king", "gaoler_head", "gaoler_hand_right", "gaoler_hand_left", "gaol_eye",
        "judgment_archbishop", "judgment_sigil",
        "light_eater", "shade_thrall", "holy_brazier", "light_stand", "holy_flame",
        "gaol_warder", "gaol_arbalist", "gaol_chaplain", "gaol_brute", "gaol_captain",
        "glass_templar", "prism_cantor", "candle_deacon", "rose_colossus", "censer_canon",
        "masked_duelist", "silhouette_archer", "dirge_fiddler", "fallen_chandelier", "mirror_marchioness",
        "abyssal_gaol_warder", "abyssal_gaol_arbalist", "abyssal_gaol_chaplain", "abyssal_gaol_brute", "abyssal_gaol_captain",
        "abyssal_gaoler_king", "abyssal_gaoler_head", "abyssal_gaoler_hand_right", "abyssal_gaoler_hand_left", "abyssal_gaol_eye",
        "abyssal_glass_templar", "abyssal_prism_cantor", "abyssal_candle_deacon", "abyssal_rose_colossus", "abyssal_censer_canon", "abyssal_judgment_archbishop",
        "abyssal_masked_duelist", "abyssal_silhouette_archer", "abyssal_dirge_fiddler", "abyssal_fallen_chandelier", "abyssal_mirror_marchioness",
        "abyssal_light_eater", "abyssal_shade_thrall", "shadow_hand",
        "void_giant", "void_boulder", "void_king", "void_cannon", "void_shell", "sealed_gate",
        "sunlight_altar", "abyss_altar"]  # no monsters but things, imported the same way
MONSTERS += WILD
# Armour is drawn as it is: what flickers has to be seen to by whoever makes it. Its bones are those of the player
# (docs/ARMOR_MODELS.md), it floats by one animation, and it always comes with models/armor/<name>_glow.png.
ARMOR = [f"{armor_set}_{piece}" for armor_set in ("verdant_king", "sun_iron", "prism", "sea_king", "thunder", "umbral",
                                                   "sand_king", "mist", "withered_king", "soulfire",
                                                   "sunlit_sand_king", "sunlit_mist", "abyssal_withered_king", "abyssal_soulfire") for piece in ("helmet", "chestplate", "leggings", "boots")]
PLAYER_BONES = {"head": (0, 24, 0), "hat": (0, 24, 0), "body": (0, 24, 0), "right_arm": (5, 22, 0), "left_arm": (-5, 22, 0),
                "right_leg": (1.9, 12, 0), "left_leg": (-1.9, 12, 0)}
# Animations the game calls by another name, those of the sunlit ones as well.
CALLED = {"blood_reaper": {"rend": "slash", "hurl": "slam", "shatter": "summon"}, "clockwork_regent": {"sweep": "slash"},
          "spear_warden": {"throw": "shoot"}, "jackal_executioner": {"chop": "attack", "hurl": "shoot"}, "trial_pharaoh": {"sceptre": "slam"}}
# Faces of different cubes in one plane flicker in the game; the smaller cube is grown by this much (pixels) per layer.
LAYER = 0.02
# Keyframes per second when an animation has to be turned into another order, which only works point by point.
BAKE_RATE = 60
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


def axis_turn(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return np.array({"X": [[1, 0, 0], [0, c, -s], [0, s, c]], "Y": [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                     "Z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def reorder(rot, order):
    """The "ZYX" angles that turn the same way as ``rot`` does in ``order``."""
    turns = dict(zip("XYZ", (axis_turn(a, v) for a, v in zip("XYZ", rot))))
    m = turns[order[0]] @ turns[order[1]] @ turns[order[2]]
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    if abs(m[2, 0]) < 0.999999:
        x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else:  # straight up or down: x and z turn about the same line
        x, z = math.atan2(-m[1, 2], m[1, 1]), 0.0
    return [r(math.degrees(a)) for a in (x, y, z)]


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


def cube(e, origin, exact):
    size = [b - a for a, b in zip(e["from"], e["to"])]
    corner = [-(e["to"][0] - origin[0]), -(e["to"][1] - origin[1]), e["from"][2] - origin[2]]
    out = {
        "name": e["name"], "origin": [r(v) for v in corner], "size": [r(v) for v in size],
        # the companions' textures give every face its size rounded up to whole pixels
        "uv_size": [r(v) if exact else math.ceil(v - 1e-4) for v in size],
        "uv": e.get("uv_offset", [0, 0]), "inflate": r(e.get("inflate", 0)),
    }
    if e.get("mirror_uv"):
        out["mirror"] = True
    return out


def regrip(group, grips):
    """Puts the contents of a gripped bone into a turned child of it; the bone itself stays for the animations."""
    for child in group["children"]:
        if not isinstance(child, str):
            regrip(child, grips)
    if group["name"] in grips:
        group["children"] = [{"name": group["name"] + "_grip", "origin": group["origin"],
                              "rotation": grips[group["name"]], "children": group["children"]}]


def part(group, elements, parent_origin, exact):
    origin = group["origin"]
    out = {"name": RENAME.get(group["name"], group["name"]), "pivot": point(origin, parent_origin),
           "rotation": turn(group.get("rotation") or [0, 0, 0]), "cubes": [], "children": []}
    tilted = {}
    for child in group["children"]:
        if not isinstance(child, str):
            out["children"].append(part(child, elements, origin, exact))
            continue
        e = elements[child]
        if not e.get("box_uv") or e.get("mirror_uv") and not exact:
            sys.exit(f"{e['name']}: only box UV is supported, mirrored only for monsters")
        rot = e.get("rotation") or [0, 0, 0]
        if not any(rot):
            out["cubes"].append(cube(e, origin, exact))
            continue
        # The game only turns whole parts: cubes sharing a pivot and an angle become one child part.
        key = (tuple(e["origin"]), tuple(rot))
        if key not in tilted:
            tilted[key] = {"name": e["name"] + "_tilt", "pivot": point(e["origin"], origin), "rotation": turn(rot),
                           "cubes": [], "children": []}
        tilted[key]["cubes"].append(cube(e, e["origin"], exact))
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


def sample(rows, t):
    """The value of a channel at time ``t``, between the rows the way the game goes between keyframes."""
    if t <= rows[0][0]:
        return np.array(rows[0][1:4], float)
    for i in range(len(rows) - 1):
        a, b = rows[i], rows[i + 1]
        if t <= b[0]:
            f = (t - a[0]) / (b[0] - a[0])
            p1, p2 = np.array(a[1:4], float), np.array(b[1:4], float)
            if b[4] != "smooth":
                return p1 * (1 - f) + p2 * f
            p0, p3 = np.array(rows[max(i - 1, 0)][1:4], float), np.array(rows[min(i + 2, len(rows) - 1)][1:4], float)
            return 0.5 * (2 * p1 + (p2 - p0) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f**2 + (3 * p1 - p0 - 3 * p2 + p3) * f**3)
    return np.array(rows[-1][1:4], float)


def closest(angles, to):
    """Of all the angles that turn the same way as ``angles``, those nearest to ``to``, so that nothing spins round."""
    x, y, z = angles
    options = []
    for option in (np.array([x, y, z], float), np.array([x + 180, 180 - y, z + 180], float)):
        options.append(option - 360 * np.round((option - to) / 360))
    return min(options, key=lambda o: np.abs(o - to).sum())


def reorder_channel(rows, length, rest, order):
    """Rotation rows of a bone that rests at ``rest``, turned from ``order`` into "ZYX"."""
    # in the file x and y are negated against what Blockbench turns the bone by
    sign = np.array([-1, -1, 1])
    used = {i for row in rows for i in range(3) if row[1 + i] or rest[i]}
    if len(used) < 2:
        return rows  # about one axis every order is the same
    steps = max(1, math.ceil(length * BAKE_RATE))
    out, previous = [], None
    for i in range(steps + 1):
        t = length * i / steps
        total = np.array(rest, float) + sample(rows, t) * sign
        turned = closest(reorder(total, order), total if previous is None else previous)
        previous = turned
        out.append([r(t), *(r(v) for v in (turned - reorder(rest, order)) * sign), "linear"])
    return out


def animation(a, rests, order):
    loop = a["loop"] == "loop"
    bones = {}
    for animator in a["animators"].values():
        channels = {}
        for name in ("position", "rotation", "scale"):
            keys = [k for k in animator["keyframes"] if k["channel"] == name]
            if keys:
                channels[name] = channel(name, keys, loop, a["length"])
                if name == "rotation" and order != "ZYX":
                    channels[name] = reorder_channel(channels[name], a["length"], rests.get(animator["name"], [0, 0, 0]), order)
        if channels:
            bones[RENAME.get(animator["name"], animator["name"])] = channels
    return {"length": r(a["length"]), "loop": loop, "bones": bones}


def effect_cubes(node, inside=False):
    """The cubes of the "fx_" bones: effects that are hidden or blown up by scaling."""
    inside = inside or node["name"].startswith("fx_")
    for child in node["children"]:
        if isinstance(child, str):
            if inside:
                yield child
        else:
            yield from effect_cubes(child, inside)


def read(path):
    """
    The file the way older versions of Blockbench wrote it: since format 5 the bones are listed apart from the tree, and
    keyframes are no longer stored with x (and for rotations y) negated.
    """
    model = json.loads(path.read_text())
    groups = {g["uuid"]: g for g in model.get("groups", [])}

    def whole(node):
        return node if isinstance(node, str) else {**groups.get(node["uuid"], {}), **node, "children": [whole(c) for c in node["children"]]}

    model["outliner"] = [whole(n) for n in model["outliner"]]
    for a in model.setdefault("animations", []):
        for animator in a["animators"].values():
            for k in animator.setdefault("keyframes", []):
                if int(model["meta"]["format_version"].split(".")[0]) >= 5 and k["channel"] != "scale":
                    for p in k["data_points"]:
                        for axis in "xy" if k["channel"] == "rotation" else "x":
                            p[axis] = -float(p[axis])
    return model


def check_armor(job, model):
    left = [e["name"] for e in model["elements"] if e["name"].startswith("reference_")]
    if left:
        sys.exit(f"{job}: the body of the template is still there: {left}")
    bones, nodes = {}, [n for n in model["outliner"] if not isinstance(n, str)]
    if len(nodes) != len(model["outliner"]):
        sys.exit(f"{job}: cubes outside of the bones")
    while nodes:
        n = nodes.pop()
        bones[n["name"]] = tuple(n["origin"])
        nodes += [c for c in n["children"] if not isinstance(c, str)]
    for name, pivot in PLAYER_BONES.items():
        if bones.get(name) != pivot:
            sys.exit(f"{job}: the bone {name} has to be at {pivot}, not at {bones.get(name)}")
    if [a["name"] for a in model["animations"]] != ["float"]:
        sys.exit(f"{job}: one animation called float is expected")
    moved = {a["name"] for a in model["animations"][0]["animators"].values() if a["keyframes"]}
    if moved & set(PLAYER_BONES):
        sys.exit(f"{job}: float must not move {moved & set(PLAYER_BONES)}, they follow the player")


def mark_faces(node, pictures, scale):
    """
    Notes which of the six faces of each cube have anything on them, in the texture ("faces") and in what glows ("glows"),
    so that the game can leave out the others. Bit 0 to 5: down, up, west, north, east, south, as ModelPart.Cube lays them out.
    """
    for c in node["cubes"]:
        (w, h, d), (u, v) = c["uv_size"], c["uv"]
        across, down = (u, u + d, u + d + w, u + 2 * d + w, u + 2 * (d + w)), (v, v + d, v + d + h)
        areas = [(across[1], down[0], across[2], down[1]), (across[2], down[0], across[2] + w, down[1])] + [(across[i], down[1], across[i + 1], down[2]) for i in range(4)]
        for key, picture in pictures.items():
            c[key] = sum(1 << i for i, (x0, y0, x1, y1) in enumerate(areas) if picture.crop(
                (math.floor(x0 * scale), math.floor(y0 * scale), math.ceil(x1 * scale), math.ceil(y1 * scale))).getbbox())
    for child in node["children"]:
        mark_faces(child, pictures, scale)


def run(job):
    armor, monster = job in ARMOR, job in MONSTERS
    kind = "armor" if armor else "monster" if monster else "companion"
    folder = ROOT / "models" / (kind if armor else kind + "s")
    settings = {} if armor or monster else JOBS[job]
    model = read(folder / f"{job}.bbmodel")
    if armor:
        check_armor(job, model)
    elements = {e["uuid"]: e for e in model["elements"]}
    order = settings.get("order", "ZYX")
    for e in model["elements"]:
        if order != "ZYX" and any(e.get("rotation") or ()):
            e["rotation"] = reorder(e["rotation"], order)
    effects = {c for g in model["outliner"] if not isinstance(g, str) for c in effect_cubes(g)}
    grown = {} if armor else separate([e for e in model["elements"] if e["uuid"] not in effects])
    for uuid, amount in grown.items():
        elements[uuid]["inflate"] = elements[uuid].get("inflate", 0) + amount
    for g in model["outliner"]:
        if not isinstance(g, str):
            regrip(g, settings.get("grip", {}))
    rests = {}
    bones = list(model["outliner"])
    while bones:
        g = bones.pop()
        if not isinstance(g, str):
            rests[g["name"]] = g.get("rotation") or [0, 0, 0]
            if order != "ZYX" and sum(map(bool, rests[g["name"]])) > 1:
                sys.exit(f"{g['name']}: a bone resting at an angle about several axes is not converted")
            bones += g["children"]
    parts = [part(g, elements, [0, 24, 0], armor or monster) for g in model["outliner"] if not isinstance(g, str)]
    out = {"texture": [model["resolution"]["width"], model["resolution"]["height"]], "parts": parts,
           "animations": {CALLED.get(job.removeprefix("sunlit_"), {}).get(a["name"], a["name"]): animation(a, rests, order) for a in model["animations"]}}
    texture = base64.b64decode(model["textures"][0]["source"].split(",", 1)[1])
    if armor or job in WILD:
        pictures = {"faces": Image.open(io.BytesIO(texture)), "glows": Image.open(folder / f"{job}_glow.png")}
        pictures = {key: p.convert("RGBA").getchannel("A") for key, p in pictures.items()}
        for p in parts:
            mark_faces(p, pictures, pictures["faces"].width / out["texture"][0])
    if monster and any(Image.open(io.BytesIO(texture)).convert("RGBA").getchannel("A").histogram()[1:255]):
        out["translucent"] = True  # water, which can be seen through
    assets = COMPANION_ASSETS if kind == "companion" else ASSETS
    target = assets / f"{kind}_models/{job}.json"
    target.parent.mkdir(exist_ok=True)
    target.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")) + "\n")
    png = assets / f"textures/entity/{kind}/{job}.png"
    png.parent.mkdir(exist_ok=True)
    png.write_bytes(texture)
    glow = folder / f"{job}_glow.png"
    if armor or glow.exists():
        (png.parent / glow.name).write_bytes(glow.read_bytes())
    print(job, len(elements), "cubes,", len(grown), f"grown (up to {max(grown.values(), default=0):.2f}),", ", ".join(f"{n} {a['length']}s" for n, a in out["animations"].items()))


if __name__ == "__main__":
    for job in sys.argv[1:] or [*JOBS, *MONSTERS, *ARMOR]:
        run(job)
