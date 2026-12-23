#!/usr/bin/env python3
"""Makes stand-ins for the monsters of the Violet Flash until their own models are there: models of other themes in the
colours of the storm, their attacks timed as docs/STORM_MONSTERS.md asks for. A monster whose
models/monsters/<name>.bbmodel exists is left alone.

    python3 tools/gen_storm_standins.py
"""
import copy, json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/delversrealm")

# name: (model it borrows, {animation: (borrowed one, its blow, its new blow, its new length)}), in seconds
STAND_INS = {
    "storm_soldier": ("ruin_soldier", {"dash": ("attack", 0.35, 0.5, 1.1)}),
    "storm_archer": ("ruin_archer", {"shoot": ("shoot", 0.65, 0.9, 1.3)}),
    "storm_golem": ("crystal_golem", {"attack": ("attack", 0.5, 0.55, 1.1)}),
    "storm_acolyte": ("crystal_mausoleum_acolyte", {}),
    "storm_seraph": ("ruin_seraph", {"judgment": ("judgment", 0.8, 0.9, 1.4)}),
    "storm_swordmaster": ("ruin_knight_lord", {"summon": ("summon", 2.25, 1.1, 2.4), "dash": ("slash", 0.8, 1.2, 2.0),}),
}
# animations that go to and fro in a borrowed one: (time, time in the borrowed one)
REPLAYED = {
    "storm_swordmaster": {"flurry": ("slash", [(0, 0), (0.8, 0.8), (0.95, 1.0), (1.05, 0.5), (1.15, 0.8), (1.3, 1.0), (1.4, 0.3), (1.5, 0.8), (1.7, 1.1), (2.4, 1.8)])},
}
STONE = ("#0e0a18", "#2b2145", "#54437f", "#9a86c8", "#efe6ff")
LIGHT = ("#5a24b0", "#8f4cf0", "#b98cff", "#e6d2ff", "#fff6c8")


def ramp(colours, t):
    stops = [tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) for c in colours]
    t = min(0.9999, max(0.0, t)) * (len(stops) - 1)
    i, k = int(t), t - int(t)
    return tuple(round(a * (1 - k) + b * k) for a, b in zip(stops[i], stops[i + 1]))


def recolour(source, target, colours, brighter):
    img = Image.open(source).convert("RGBA")
    img.putdata([ramp(colours, (0.299 * r + 0.587 * g + 0.114 * b) / 255 * brighter) + (a,) if a else (0, 0, 0, 0) for r, g, b, a in img.getdata()])
    img.save(target)


def warp(animation, blow, new_blow, new_length):
    """The same movements with the blow and the end at other times."""
    length = animation["length"]

    def at(t):
        return round(t * new_blow / blow if t <= blow else new_blow + (t - blow) * (new_length - new_blow) / (length - blow), 4)

    result = copy.deepcopy(animation)
    result["length"] = new_length
    for channels in result["bones"].values():
        for rows in channels.values():
            for row in rows:
                row[0] = at(row[0])
    return result


def between(rows, t, key):
    """What the rows give at a time, going straight from one to the next."""
    after = next((i for i, row in enumerate(rows) if row[key] >= t), len(rows) - 1)
    a, b = rows[max(0, after - 1)], rows[after]
    k = 0 if b[key] == a[key] else min(1, max(0, (t - a[key]) / (b[key] - a[key])))
    return a, b, k


def replay(animation, knots):
    steps = round(knots[-1][0] / 0.05)
    result = {**animation, "length": knots[-1][0], "bones": {}}
    for bone, channels in animation["bones"].items():
        result["bones"][bone] = {}
        for channel, rows in channels.items():
            out = result["bones"][bone][channel] = []
            for i in range(steps + 1):
                a, b, k = between(knots, i * 0.05, 0)
                a, b, k = between(rows, a[1] + (b[1] - a[1]) * k, 0)
                out.append([round(i * 0.05, 4)] + [round(a[j] + (b[j] - a[j]) * k, 4) for j in (1, 2, 3)] + ["linear"])
    return result


for name, (source, changes) in STAND_INS.items():
    if os.path.exists(os.path.join(ROOT, "models/monsters", f"{name}.bbmodel")):
        continue
    model = json.load(open(f"{ASSETS}/monster_models/{source}.json", encoding="utf-8"))
    borrowed = model["animations"]
    model["animations"] = {**borrowed, **{new: warp(borrowed[old], *times) for new, (old, *times) in changes.items()},
                           **{new: replay(borrowed[old], knots) for new, (old, knots) in REPLAYED.get(name, {}).items()}}
    json.dump(model, open(f"{ASSETS}/monster_models/{name}.json", "w", encoding="utf-8"), separators=(",", ":"))
    more = f"{ASSETS}/monster_animations/{source}.json"
    if os.path.exists(more):
        open(f"{ASSETS}/monster_animations/{name}.json", "w", encoding="utf-8").write(open(more, encoding="utf-8").read())
    textures = f"{ASSETS}/textures/entity/monster"
    recolour(f"{textures}/{source}.png", f"{textures}/{name}.png", STONE, 1.25)
    recolour(f"{textures}/{source}_glow.png", f"{textures}/{name}_glow.png", LIGHT, 1.0)
    print(name, "<-", source)
