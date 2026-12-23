#!/usr/bin/env python3
"""Makes the item of the verdant whip (inventory, ground, frames, and the hand while swimming or eating) out of the model
that bends in the player's hand: the same parts with the lash wound up above the handle.
Once there is a model of its own in models/weapons/verdant_whip.bbmodel, this is no longer needed.

    python3 tools/gen_whip_item.py
"""
import base64
import io
import json
import math
import pathlib

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/delversrealm"
SOURCE = ROOT / "models/weapon_effects/verdant_whip_body.bbmodel"
# the lash goes round twice; every turn lies a little behind the one before
PER_LINK, BACK = 30.0, 4.4
EMISSION = 10


def turn(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    m = np.eye(3)
    a, b = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m[a, a] = m[b, b] = c
    m[a, b], m[b, a] = -s, s
    return m


def angles(m):
    """x, y and z so that turn(z) @ turn(y) @ turn(x) is m, the order the game uses for items."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    return [math.degrees(v) for v in (math.atan2(m[2, 1], m[2, 2]), y, math.atan2(m[1, 0], m[0, 0]))]


model = json.loads(SOURCE.read_text(encoding="utf-8"))
elements = {e["uuid"]: e for e in model["elements"]}
groups = {g["uuid"]: g for g in model["groups"]}
size = model["resolution"]["width"]
glow = np.array(Image.open(SOURCE.with_name(SOURCE.stem + "_glow.png")).convert("RGBA"))
out, spans = [], []


def glows(faces):
    lit = total = 0
    for face in faces.values():
        x0, y0, x1, y1 = face["uv"]
        a = glow[int(min(y0, y1)):math.ceil(max(y0, y1)), int(min(x0, x1)):math.ceil(max(x0, x1))]
        lit += int(((a[..., 3] > 0) & (a[..., :3].max(-1) > 40)).sum())
        total += a.shape[0] * a.shape[1]
    return total and lit * 2 > total


def add(e, m, move):
    pivot = np.array(e.get("origin", [0, 0, 0]), float)
    rot = e.get("rotation") or [0, 0, 0]
    own = turn("z", rot[2]) @ turn("y", rot[1]) @ turn("x", rot[0])
    middle = (np.array(e["from"], float) + np.array(e["to"], float)) / 2
    half = (np.array(e["to"], float) - np.array(e["from"], float)) / 2
    at = m @ (pivot + own @ (middle - pivot)) + move + np.array([8, 0, 8])
    angle = angles(m @ own)
    piece = {"name": e["name"], "from": [round(v, 4) for v in at - half], "to": [round(v, 4) for v in at + half]}
    if glows(e["faces"]):
        piece["light_emission"] = EMISSION
    if any(abs(a) > 1e-3 for a in angle):
        piece["rotation"] = {**{k: round(a, 4) for k, a in zip("xyz", angle)}, "origin": [round(v, 4) for v in at]}
    piece["faces"] = {side: {"uv": [round(c * 16 / size, 4) for c in face["uv"]], "texture": "#0"} for side, face in e["faces"].items()}
    out.append(piece)
    spans.append(at)


def walk(node, m, move):
    """m and move: from the model's coordinates to those of the item, for what hangs on this part."""
    group = groups[node["uuid"]]
    if group["name"].startswith("link_") or group["name"] == "tip":
        pivot = np.array(group["origin"], float)
        first = group["name"] == "link_1"
        bend = turn("z", 90.0 - PER_LINK / 2 if first else -PER_LINK)
        if first:  # leans back all the way round
            bend = turn("x", -math.degrees(math.atan2(BACK, 38.0))) @ bend
        move = m @ pivot + move - m @ bend @ pivot
        m = m @ bend
    for child in node["children"]:
        if isinstance(child, str):
            add(elements[child], m, move)
        else:
            walk(child, m, move)


for node in model["outliner"]:
    walk(node, np.eye(3), np.zeros(3))
low, high = min(min(p["from"]) for p in out), max(max(p["to"]) for p in out)
print(len(out), "parts from", low, "to", high, "in y", min(p["from"][1] for p in out), max(p["to"][1] for p in out), "lit", sum("light_emission" in p for p in out))
assert low >= -16 and high <= 32

HAND = {"rotation": [0, -90, 0], "translation": [0, 6.7, 1.2], "scale": [1, 1, 1]}
OWN = {"rotation": [0, -62, 18], "translation": [0, 3.4, -1.5], "scale": [0.5, 0.5, 0.5]}
item = {"texture_size": [size, size], "textures": {"0": "delversrealm:item/verdant_whip", "particle": "delversrealm:item/verdant_whip"}, "elements": out,
        "gui_light": "front",
        "display": {"thirdperson_righthand": HAND, "thirdperson_lefthand": HAND, "firstperson_righthand": OWN, "firstperson_lefthand": OWN,
                    "ground": {"rotation": [0, 0, -45], "translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]},
                    "gui": {"rotation": [0, 0, -45], "translation": [-0.3, -0.3, 0], "scale": [0.46, 0.46, 0.46]},
                    "fixed": {"rotation": [0, -180, -45], "scale": [0.62, 0.62, 0.62]},
                    "on_shelf": {"rotation": [0, -180, -45], "scale": [0.48, 0.48, 0.48]}}}
(ASSETS / "models/item/verdant_whip.json").write_text(json.dumps(item, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
png = base64.b64decode(model["textures"][0]["source"].split(",", 1)[1])
Image.open(io.BytesIO(png)).save(ASSETS / "textures/item/verdant_whip.png")
