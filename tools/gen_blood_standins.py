#!/usr/bin/env python3
"""Makes stand-ins for the monsters of the Crimson Soul until their own models are there: models of other themes in the
colours of blood, their attacks timed as docs/BLOOD_MONSTERS.md asks for. A monster whose
models/monsters/<name>.bbmodel exists is left alone.

    python3 tools/gen_blood_standins.py
"""
import copy, json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/delversrealm")

# name: (model it borrows, {animation: (borrowed one, its blow, its new blow, its new length)}), in seconds
STAND_INS = {
    "blood_soldier": ("ruin_soldier", {}),
    "blood_archer": ("crystal_archer", {"shoot": ("shoot", 0.95, 1.0, 1.5)}),
    "blood_golem": ("crystal_golem", {"attack": ("attack", 0.5, 0.65, 1.2)}),
    "blood_acolyte": ("crystal_mausoleum_acolyte", {}),
    "blood_seraph": ("crystal_mausoleum_seraph", {"slash": ("slash", 0.4, 0.45, 0.9), "harvest": ("judgment", 0.85, 1.1, 1.6)}),
    "blood_reaper": ("ruin_knight_lord", {"slam": ("slam", 1.0, 1.1, 2.4), "summon": ("summon", 2.25, 1.1, 2.4)}),
}
STONE = ("#12060a", "#331018", "#5e2430", "#a8757a", "#f0dcd6")
LIGHT = ("#7a0a1e", "#d42440", "#ff5468", "#ffa0a4", "#fff0e4")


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


for name, (source, changes) in STAND_INS.items():
    if os.path.exists(os.path.join(ROOT, "models/monsters", f"{name}.bbmodel")):
        continue
    model = json.load(open(f"{ASSETS}/monster_models/{source}.json", encoding="utf-8"))
    borrowed = model["animations"]
    model["animations"] = {**borrowed, **{new: warp(borrowed[old], *times) for new, (old, *times) in changes.items()}}
    json.dump(model, open(f"{ASSETS}/monster_models/{name}.json", "w", encoding="utf-8"), separators=(",", ":"))
    more = f"{ASSETS}/monster_animations/{source}.json"
    if os.path.exists(more):
        open(f"{ASSETS}/monster_animations/{name}.json", "w", encoding="utf-8").write(open(more, encoding="utf-8").read())
    textures = f"{ASSETS}/textures/entity/monster"
    recolour(f"{textures}/{source}.png", f"{textures}/{name}.png", STONE, 1.25)
    recolour(f"{textures}/{source}_glow.png", f"{textures}/{name}_glow.png", LIGHT, 1.0)
    print(name, "<-", source)
