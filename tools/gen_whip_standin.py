#!/usr/bin/env python3
"""Makes a stand-in for the whip of the verdant king until its own model and motions are there: a wound-up whip as the item,
motions on the rig of the weapons and the three effects, all with the times docs/anim/verdant_whip.md asks for.
What exists in models/ (weapons/verdant_whip.bbmodel, weapon_motions/verdant_whip.bbmodel, weapon_effects/whip_*.bbmodel) is
left alone.

    python3 tools/gen_whip_standin.py
"""
import json
import math
import pathlib
import random

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/delversrealm"
DARK, GREEN, LIGHT, GOLD, WOOD = "#1c3320", "#4fae5a", "#d8ffb0", "#b8953c", "#604629"
# the picture is made of plain squares of 16 pixels, with a little grain
SWATCHES = {"dark": DARK, "green": GREEN, "light": LIGHT, "gold": GOLD, "wood": WOOD, "moss": "#6f8f3a"}
PLACE = {name: (i % 4 * 16, i // 4 * 16) for i, name in enumerate(SWATCHES)}


def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def picture(path):
    rnd = random.Random(4)
    img = Image.new("RGBA", (64, 64))
    for name, colour in SWATCHES.items():
        rgb = [int(colour[i:i + 2], 16) for i in (1, 3, 5)]
        for y in range(16):
            for x in range(16):
                k = rnd.uniform(0.78, 1.08)
                img.putpixel((PLACE[name][0] + x, PLACE[name][1] + y), tuple(min(255, round(c * k)) for c in rgb) + (255,))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


# ------------------------------------------------------------------ the item: a handle and the lash wound up at its end
def item():
    elements = []

    def box(name, lo, hi, colour, angle=0.0, about=(8, 8, 8)):
        u, v = (c / 4 for c in PLACE[colour])
        size = [min(3.9, (b - a) / 4) for a, b in zip(lo, hi)]
        faces = {f: {"uv": [u, v, round(u + size[a], 3), round(v + size[b], 3)], "texture": "#0"}
                 for f, a, b in (("north", 0, 1), ("south", 0, 1), ("east", 2, 1), ("west", 2, 1), ("up", 0, 2), ("down", 0, 2))}
        e = {"name": name, "from": [round(c, 3) for c in lo], "to": [round(c, 3) for c in hi], "faces": faces}
        if angle:
            e["rotation"] = {"angle": round(angle, 3), "axis": "z", "origin": list(about)}
        elements.append(e)

    box("handle", (6.9, -6, 6.9), (9.1, 6, 9.1), "wood")
    for y in (-4, -1, 2):
        box("wrap", (6.7, y, 6.7), (9.3, y + 1, 9.3), "moss")
    box("collar", (6.2, 6, 6.2), (9.8, 7.4, 9.8), "gold")
    box("pommel", (6.4, -8, 6.4), (9.6, -6, 9.6), "gold")
    for x in (6.4, 7.6, 8.8):
        box("crown", (x, -9.4, 7.4), (x + 0.8, -8, 8.6), "gold")
    for ring, (radius, z, colour) in enumerate(((5.6, 7.0, "green"), (4.6, 9.0, "moss"), (6.3, 8.2, "dark"))):
        middle, n = 7.4 + 5.6, 14
        half = radius * math.tan(math.pi / n) + 0.3
        for i in range(n):
            box(f"coil{ring}_{i}", (8 - half, middle - radius - 0.8, z - 0.8), (8 + half, middle - radius + 0.8, z + 0.8), colour,
                (360 * i / n + ring * 9 + 180) % 360 - 180, (8, middle, 8))
    box("tip", (12.6, 16, 7.4), (13.6, 20, 8.4), "light", -25, (13, 16, 8))
    display = json.loads((ASSETS / "models/item/thunder_sword.json").read_text(encoding="utf-8"))["display"]
    display["gui"] = {"rotation": [12, -22, -45], "translation": [0.4, 0.4, 0], "scale": [0.62, 0.62, 0.62]}
    dump(ASSETS / "models/item/verdant_whip.json", {"texture_size": [64, 64], "textures": {"0": "delversrealm:item/verdant_whip", "particle": "delversrealm:item/verdant_whip"},
                                                    "elements": elements, "gui_light": "front", "display": display})
    dump(ASSETS / "items/verdant_whip.json", {"model": {"type": "minecraft:model", "model": "delversrealm:item/verdant_whip"}})
    picture(ASSETS / "textures/item/verdant_whip.png")


# ------------------------------------------------------------------ the motions: those of the thunder sword at other times, and one made up
def at(rows, t, key=0):
    """What the rows give at a time, going straight from one to the next."""
    after = next((i for i, row in enumerate(rows) if row[key] >= t), len(rows) - 1)
    a, b = rows[max(0, after - 1)], rows[after]
    k = 0 if b[key] == a[key] else min(1, max(0, (t - a[key]) / (b[key] - a[key])))
    return [x + (y - x) * k for x, y in zip(a[1:], b[1:])]


def replay(animation, knots, keep=lambda bone: True):
    """The animation at other times; knots: (time, time in the borrowed one)."""
    length = knots[-1][0]
    bones = {}
    for bone, channels in animation["bones"].items():
        if keep(bone):
            bones[bone] = {c: [[round(t, 4), *(round(v, 4) for v in at([r[:4] for r in rows], at(knots, t)[0])), "linear"]
                               for t in np.linspace(0, length, round(length / 0.025) + 1).tolist()] for c, rows in channels.items()}
    return {"length": length, "loop": False, "bones": bones}


def turn(x, y, z):
    x, y, z = map(math.radians, (x, y, z))
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


def angles(m):
    return [math.degrees(a) for a in (math.atan2(m[2, 1], m[2, 2]), -math.asin(max(-1, min(1, m[2, 0]))), math.atan2(m[1, 0], m[0, 0]))]


def aimed(idle, length, arms, bodies, pitches, places=None):
    """From the stance through these poses and back; the weapon is aimed by its pitch: 0 level, 90 straight up. None: as in the stance."""
    rest = {b: {c: r[0][1:4] for c, r in ch.items()} for b, ch in idle["bones"].items()}
    weapon = rest["weapon"]["rotation"]

    def filled(keys, usual):
        return [(t, *map(float, usual if v is None else v)) for t, v in keys]

    arms = filled(arms, rest["right_arm"]["rotation"])
    bodies = filled(bodies, rest.get("body", {}).get("rotation", [0, 0, 0]))
    bones = {b: {c: [[0, *v, "linear"]] for c, v in ch.items()} for b, ch in rest.items()}
    if places:
        usual = rest["right_arm"]["position"]
        bones["right_arm"]["position"] = [[t, *(round(u + d, 4) for u, d in zip(usual, move)), "linear"] for t, move in places]
    else:
        bones["body"]["rotation"] = [[*key, "linear"] for key in bodies]
        bones["head"]["rotation"] = [[t, -x, -y, 0, "linear"] for t, x, y, z in bodies]
    turns, aims = [], []
    for t in np.linspace(0, length, round(length / 0.025) + 1).tolist():
        arm = at(arms, t)
        frame = turn(*at(bodies, t)) @ turn(*arm)
        there = angles(np.linalg.inv(frame) @ turn(-at(pitches, t)[0], 0, 0))  # y is down here
        share = min(1, t / 0.15, (length - t) / 0.2)
        turns.append([round(t, 4), *(round(v, 4) for v in arm), "linear"])
        aims.append([round(t, 4), *(round(w + ((v - w + 180) % 360 - 180) * share, 4) for v, w in zip(there, weapon)), "linear"])
    bones["right_arm"]["rotation"], bones["weapon"]["rotation"] = turns, aims
    return {"length": length, "loop": False, "bones": bones}


def motions():
    sword = json.loads((ASSETS / "weapon_motions/thunder_sword.json").read_text(encoding="utf-8"))
    old, new = sword["animations"], {}
    for view in ("", "_fp"):
        slash = old["slash" + view]
        new["idle" + view] = old["idle" + view]
        # winds up, strikes at 0.25 s and comes to rest; the way back runs the same picture backwards
        new["lash1" + view] = replay(slash, [(0, 0), (0.12, 0.0833), (0.17, 0.11), (0.25, 0.165), (0.34, 0.2), (0.44, 0.25), (0.65, 0.4)])
        new["lash2" + view] = replay(slash, [(0, 0.4), (0.12, 0.25), (0.17, 0.21), (0.25, 0.175), (0.34, 0.14), (0.44, 0.0833), (0.65, 0)])
    stance, own = old["idle"], old["idle_fp"]
    new["pull"] = aimed(stance, 0.8, [(0, None), (0.12, [-30, 0, 20]), (0.25, [-92, -12, 0]), (0.40, [-92, -12, 0]), (0.50, [-55, 25, 20]), (0.8, None)],
                        [(0, None), (0.12, [-4, 22, 0]), (0.25, [10, -14, 0]), (0.40, [8, -10, 0]), (0.50, [-12, 24, 0]), (0.8, None)], [(0.1, 30), (0.25, 0), (0.40, 0), (0.5, 10)])
    new["pull_fp"] = aimed(own, 0.8, [(0, None), (0.12, None), (0.25, [-105, 25, 60]), (0.40, [-105, 25, 60]), (0.8, None)], [(0, [0, 0, 0])], [(0.1, 40), (0.22, 5), (0.40, 5), (0.5, 12)],
                           [(0, (0, 0, 0)), (0.12, (-1, 0, 3)), (0.25, (3, -1, -3)), (0.40, (3, -1, -3)), (0.50, (-1, 1, 4)), (0.8, (0, 0, 0))])
    down = [(0.2, 70), (0.3, 120), (0.36, 125), (0.45, -24), (0.60, -28), (0.7, 0)]
    new["bind"] = aimed(stance, 0.9, [(0, None), (0.28, [-175, 0, 12]), (0.36, [-178, 0, 12]), (0.45, [-50, -8, 0]), (0.60, [-50, -8, 0]), (0.9, None)],
                        [(0, None), (0.28, [-8, 14, 0]), (0.36, [-8, 14, 0]), (0.45, [24, -6, 0]), (0.60, [24, -6, 0]), (0.9, None)], down)
    new["bind_fp"] = aimed(own, 0.9, [(0, None), (0.28, [-150, 30, 60]), (0.36, [-150, 30, 60]), (0.45, [-95, 25, 50]), (0.60, [-95, 25, 50]), (0.9, None)], [(0, [0, 0, 0])], down,
                           [(0, (0, 0, 0)), (0.28, (0, -6, -2)), (0.36, (0, -6, -2)), (0.45, (3, 0, -4)), (0.60, (3, 0, -4)), (0.9, (0, 0, 0))])
    dump(ASSETS / "weapon_motions/verdant_whip.json", {**sword, "animations": new})


# ------------------------------------------------------------------ the effects
def node(name, pivot, cubes=(), children=(), rotation=(0, 0, 0)):
    return {"name": name, "pivot": [round(v, 3) for v in pivot], "rotation": [round(v, 3) for v in rotation], "cubes": list(cubes), "children": list(children)}


def cube(origin, size, colour):
    size = [round(v, 3) for v in size]
    # boxes unfold over twice their depth and width: they have to stay inside one square
    return {"name": "c", "origin": [round(v, 3) for v in origin], "size": size, "uv_size": [min(v, 3) for v in size], "uv": list(PLACE[colour]), "inflate": 0, "mirror": False}


def rows(keys):
    return [[t, *(round(v, 4) for v in values), "linear"] for t, *values in keys]


def grown(keys):
    """Scales are kept as what they add to the full size."""
    return rows((t, *(v - 1 for v in values)) for t, *values in keys)


SEGMENTS, SEGMENT = 12, 8.0


def lash():
    chain = None
    for i in reversed(range(SEGMENTS)):
        thick = 1.7 - 1.0 * i / SEGMENTS
        cubes = [cube((-thick / 2, -thick / 2, -SEGMENT - 0.3), (thick, thick, SEGMENT + 0.6), "light" if i >= SEGMENTS - 2 else "green")]
        if i % 2:
            cubes.append(cube((-thick / 2 - 1.2, -0.15, -5), (thick + 2.4, 0.3, 1.6), "moss"))  # leaves
        chain = node(f"seg_{i}", (0, 0, -SEGMENT if i else 0), cubes, [chain] if chain else [])

    def wave(axis, bend, shown, reach):
        """bend(t, i): how much a segment is turned against the one before; shown and reach: times and sizes."""
        times = np.linspace(0, shown[-1][0], round(shown[-1][0] / 0.025) + 1).tolist()
        bones = {"lash": {"scale": grown((t, s, s, at(reach, t)[0] * min(1, s * 4)) for t in times for s in at(shown, t))}}
        for i in range(SEGMENTS):
            bones[f"seg_{i}"] = {"rotation": rows((round(t, 4), *((bend(t, i), 0, 0) if axis == "x" else (0, bend(t, i), 0))) for t in times)}
        return {"length": shown[-1][0], "loop": False, "bones": bones}

    def crack(t, i, blow):
        """The bend runs along the lash and is out at its end at the blow; then it swings a little further."""
        late = i / SEGMENTS
        if t <= blow:
            return 26 * (1 - (t / blow) ** 2) * min(1, max(0.0, 1.0 + late - t / blow)) + (t < blow) * 6 * math.sin(math.pi * t / blow) * late
        return -16 * min(1, (t - blow) / 0.2) * (0.4 + late)

    sweep = [(0, 0), (0.08, 0.2), (0.16, 1), (0.45, 1), (0.60, 0.3), (0.65, 0)]
    far = [(0, 0.3), (0.12, 0.6), (0.25, 1), (0.40, 1), (0.65, 0.3)]
    whole = node("base", (0, 24, 0), (), [node("lash", (0, 0, 0), (), [chain])])
    animations = {
        # the edge of the weapon leads, so the lash lags behind towards its back
        "lash1": wave("x", lambda t, i: -crack(t, i, 0.25), sweep, far),
        "lash2": wave("x", lambda t, i: crack(t, i, 0.25), sweep, far),
        "pull": wave("y", lambda t, i: 9 * math.sin(i * 1.1 + t * 30) * (max(0.0, 1 - t / 0.25) if t < 0.25 else 0.25 * max(0.0, 1 - (t - 0.25) / 0.1)),
                     [(0, 0), (0.08, 0.4), (0.15, 1), (0.60, 1), (0.72, 0), (0.80, 0)], [(0, 0.05), (0.10, 0.15), (0.25, 1), (0.40, 1), (0.65, 0.2), (0.80, 0.1)]),
        "bind": wave("x", lambda t, i: (-20 if t < 0.36 else -20 + 20 * min(1, (t - 0.36) / 0.09)) * (0.3 + i / SEGMENTS),
                     [(0, 0), (0.12, 0.3), (0.25, 1), (0.62, 1), (0.8, 0), (0.9, 0)], [(0, 0.3), (0.3, 0.6), (0.45, 0.6), (0.6, 0.6), (0.9, 0.2)]),
    }
    return whole, animations


def crack_burst():
    rnd = random.Random(9)
    parts, bones = [], {}
    for i in range(16):
        yaw, pitch, far = rnd.uniform(0, 360), rnd.uniform(-70, 70), rnd.uniform(7, 12)
        size = rnd.uniform(1.0, 2.0)
        leaf = node(f"leaf_{i}", (0, 0, 0), [cube((-size / 2, -0.2, -size), (size, 0.4, size * 2), "light" if i % 3 == 0 else "green")])
        parts.append(node(f"ray_{i}", (0, 0, 0), (), [leaf], (pitch, yaw, 0)))
        bones[f"leaf_{i}"] = {"position": rows([(0, 0, 0, 0), (0.08, 0, 0, -far * 0.7), (0.25, 0, 0, -far)]), "scale": grown([(0, 0.4, 1, 0.6), (0.08, 1.3, 1, 1.6), (0.25, 0, 0, 0)])}
    return node("base", (0, 24, 0), (), parts), {"burst": {"length": 0.25, "loop": False, "bones": bones}}


def thorns():
    rnd = random.Random(21)
    parts, grow, stay, wither = [], {}, {}, {}
    spikes = [(56, i * 360 / 26, rnd.uniform(11, 20)) for i in range(26)] + [(rnd.uniform(16, 44), rnd.uniform(0, 360), rnd.uniform(5, 12)) for _ in range(20)]
    for i, (radius, angle, height) in enumerate(spikes):
        x, z = radius * math.sin(math.radians(angle)), radius * math.cos(math.radians(angle))
        lean = rnd.uniform(-24, 24)
        spike = node(f"spike_{i}", (0, 0, 0), [cube((-1.1, -height * 0.6, -1.1), (2.2, height * 0.6, 2.2), "green"), cube((-0.6, -height, -0.6), (1.2, height * 0.4, 1.2), "light")],
                     (), (lean, 0, rnd.uniform(-20, 20)))
        parts.append(node(f"root_{i}", (x, 0, z), (), [spike], (0, angle, 0)))
        late = rnd.uniform(0, 0.12)
        grow[f"root_{i}"] = {"scale": grown([(0, 1, 0, 1), (round(late, 3), 1, 0, 1), (round(late + 0.12, 3), 1, 1.2, 1), (0.3, 1, 1, 1)])}
        sway = rnd.uniform(3, 6)
        stay[f"root_{i}"] = {"rotation": rows([(0, 0, 0, 0), (0.25, sway, 0, 0), (0.75, -sway, 0, 0), (1.0, 0, 0, 0)])}
        wither[f"root_{i}"] = {"scale": grown([(0, 1, 1, 1), (0.4, 0.5, 0, 0.5)])}
    for i in range(26):  # the vine that joins them
        a = math.radians(i * 360 / 26)
        parts.append(node(f"vine_{i}", (56 * math.sin(a), 0, 56 * math.cos(a)), [cube((-7, -1.6 - i % 2, -0.8), (14, 1.6, 1.6), "moss")], (), (0, i * 360 / 26, 0)))
        grow[f"vine_{i}"] = {"scale": grown([(0, 0, 1, 1), (0.2, 1, 1, 1)])}
        wither[f"vine_{i}"] = {"scale": grown([(0, 1, 1, 1), (0.4, 0, 1, 1)])}
    return node("base", (0, 24, 0), (), parts), {"grow": {"length": 0.3, "loop": False, "bones": grow}, "stay": {"length": 1.0, "loop": True, "bones": stay},
                                                 "wither": {"length": 0.4, "loop": False, "bones": wither}}


if __name__ == "__main__":
    if not (ROOT / "models/weapons/verdant_whip.bbmodel").exists():
        item()
    if not (ROOT / "models/weapon_motions/verdant_whip.bbmodel").exists():
        motions()
    for name, make in (("whip_lash", lash), ("whip_crack", crack_burst), ("whip_thorns", thorns)):
        if not (ROOT / f"models/weapon_effects/{name}.bbmodel").exists():
            whole, animations = make()
            dump(ASSETS / f"weapon_effects/{name}.json", {"texture": [64, 64], "parts": [whole], "animations": animations})
            picture(ASSETS / f"textures/effect/{name}.png")
