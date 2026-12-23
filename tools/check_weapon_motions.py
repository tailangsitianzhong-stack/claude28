#!/usr/bin/env python3
"""Checks the imported motions against points the maker of the thunder sword's motions gave (in the rig's coordinates).

    python3 tools/check_weapon_motions.py
"""
import json
import sys

import numpy as np

from import_bbmodel import ASSETS, axis_turn, sample

EXPECTED = [  # motion, seconds, hand, tip of the blade (20.6 in front of the hand)
    ("slash", 0.15, (2.7, 18.6, -15.9), (-11.1, 19.3, -31.2)),
    ("dash_slash", 0.10, (-12.4, 17.4, -15.0), (-30.8, 18.5, -5.9)),
]


def points(rig, motion, t):
    m, bones = np.eye(4), rig["animations"][motion]["bones"]
    parts = rig["parts"]
    for name in ("base", "body", "right_arm", "weapon"):
        node = next(p for p in parts if p["name"] == name)
        keys = bones.get(name, {})
        at = np.array(node["pivot"], float) + (sample(keys["position"], t) if "position" in keys else 0)
        rot = sample(keys["rotation"], t) if "rotation" in keys else (0, 0, 0)
        local = np.eye(4)
        local[:3, :3] = axis_turn("Z", rot[2]) @ axis_turn("Y", rot[1]) @ axis_turn("X", rot[0])
        local[:3, 3] = at
        m, parts = m @ local, node["children"]
    for p in ((0, 0, 0, 1), (0, 0, -20.6, 1)):
        x, y, z = (m @ np.array(p))[:3]
        yield np.array([x, 24 - y, z])  # back into the rig's coordinates


rig = json.loads((ASSETS / "weapon_motions/thunder_sword.json").read_text())
worst = 0.0
for motion, t, *expected in EXPECTED:
    for got, want in zip(points(rig, motion, t), expected):
        gap = float(np.abs(got - want).max())
        worst = max(worst, gap)
        print(motion, t, np.round(got, 2), "expected", want)
print(f"largest difference {worst:.3f} px")
sys.exit(worst > 0.06)
