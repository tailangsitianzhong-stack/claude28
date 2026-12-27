#!/usr/bin/env python3
"""Where the hands, elbows and the face of the void giant are while he moves, so that the server knows what can be hit and what hits.
Run after import_bbmodel.py void_giant. Writes data/delversrealm/void_giant_track.json: for each animation and point one position
every second tick, in blocks as he is drawn (four pixels are one block): x to his right, y up from the floor he looks out of, z behind him."""
import json
import math
import pathlib

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
MODEL = json.loads((ROOT / "assets/delversrealm/monster_models/void_giant.json").read_text())
FLOOR = {"pit_": 118.0}
SCALE = 4.0
STEP = 2
# bone, and the point in the resting model that moves with it (Blockbench pixels)
POINTS = {
    "eye": ("great_eye", (0, 147.5, -27)), "face": ("head", (0, 144, -16)), "neck": ("head", (0, 144.5, -13.5)), "chin": ("head", (0, 126, -20)),
    "right_palm": ("right_hand", (35, 37, 2)), "right_wrist": ("right_hand", (35, 51, 3)), "right_tips": ("right_f2c", (32.4, 14, 2)), "right_elbow": ("right_forearm", (35, 92, 3)),
    "left_palm": ("left_hand", (-35, 37, 2)), "left_wrist": ("left_hand", (-35, 51, 3)), "left_tips": ("left_f2c", (-32.4, 14, 2)), "left_elbow": ("left_forearm", (-35, 92, 3)),
    "rock": ("fx_rock", (35, 33, 14)),
}
# the middle of those bones themselves: only while he stands on his feet
OWN = {"hips": "hips", "torso": "chest", "right_foot": "right_foot", "left_foot": "left_foot"}
# where cannons are aimed: only in the animations in which these eyes are open or seen to close
EYES = {f"eye_{n}": f"eye_{n}" for n in range(1, 8)}
EYED = ("tired", "flinch", "kneel")


def turn(x, y, z):
    x, y, z = (math.radians(a) for a in (x, y, z))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def sample(rows, t):
    if not rows:
        return np.zeros(3)
    if t <= rows[0][0]:
        return np.array(rows[0][1:4], float)
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]:
            f = (t - a[0]) / (b[0] - a[0]) if b[0] > a[0] else 1.0
            return np.array(a[1:4], float) * (1 - f) + np.array(b[1:4], float) * f
    return np.array(rows[-1][1:4], float)


chains = {}


def index(parts, above):
    for part in parts:
        chains[part["name"]] = above + [part]
        index(part["children"], above + [part])


index(MODEL["parts"], [])


def pose(bone, bones, t):
    m, at = np.eye(3), np.zeros(3)
    for part in chains[bone]:
        keys = bones.get(part["name"], {})
        at = at + m @ (np.array(part["pivot"], float) + sample(keys.get("position"), t))
        m = m @ turn(*(np.array(part["rotation"], float) + sample(keys.get("rotation"), t)))
    return m, at


REST = {bone: pose(bone, {}, 0) for bone, _ in POINTS.values()}
out = {}
for name, animation in MODEL["animations"].items():
    floor = next((f for start, f in FLOOR.items() if name.startswith(start)), 0.0)
    ticks = round(animation["length"] * 20)
    own = {} if name.startswith("pit_") else OWN | (EYES if name in EYED else {})
    rows = {point: [] for point in [*POINTS, *own] if point != "rock" or name.startswith("pit_")}
    for tick in range(0, ticks + STEP, STEP):
        for point, bone in own.items():
            _, at = pose(bone, animation["bones"], min(tick, ticks) / 20)
            rows[point].append([round(float(v), 2) for v in (-at[0] / SCALE, (24 - at[1] - floor) / SCALE, at[2] / SCALE)])
        for point, (bone, rest) in POINTS.items():
            if point not in rows:
                continue
            m0, at0 = REST[bone]
            game = np.array([-rest[0], 24 - rest[1], rest[2]], float)
            m, at = pose(bone, animation["bones"], min(tick, ticks) / 20)
            p = m @ (m0.T @ (game - at0)) + at
            rows[point].append([round(float(v), 2) for v in (-p[0] / SCALE, (24 - p[1] - floor) / SCALE, p[2] / SCALE)])
    out[name] = rows
path = ROOT / "data/delversrealm/void_giant_track.json"
path.write_text(json.dumps(out, separators=(",", ":")) + "\n")
print("track written,", path.stat().st_size, "bytes")
