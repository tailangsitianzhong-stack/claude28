#!/usr/bin/env python3
"""Checks the imported motions against points their maker gave (in the rig's coordinates).

    python3 tools/check_weapon_motions.py
"""
import json
import sys

import numpy as np

from import_bbmodel import ASSETS, axis_turn, sample

# for each weapon: the points after the hand as (towards the cutting side, ahead of the hand), then motion, seconds, hand,
# those points
EXPECTED = {
    "prism_hammer": (((0, 14),), [  # the middle of the head
        ("sweep", 0.40, (4.2, 10.9, -13.8), (2.3, 10.9, -27.7)),
        ("slam", 0.60, (2.5, 9.6, -20.1), (2.0, 10.4, -34.1)),
        ("throw", 0.36, (2.3, 13.2, -17.6), (-1.4, 13.9, -31.0)),
        ("catch", 0.12, (-2.9, 21.9, -14.2), (-4.4, 30.0, -25.5)),
        ("charge_swing", 0.24, (4.8, 11.9, -16.2), (0.7, 13.4, -29.5)),
    ]),
    "thunder_sword": (((0, 20.6),), [
        ("slash", 0.15, (2.7, 18.6, -15.9), (-11.1, 19.3, -31.2)),
        ("dash_slash", 0.10, (-12.4, 17.4, -15.0), (-30.8, 18.5, -5.9)),
        ("blink1", 0.14, (0.4, 15.3, -21.6), (-17.3, 16.3, -32.0)),
        ("blink2", 0.14, (-10.2, 16.4, -18.4), (-29.5, 17.8, -11.3)),
        ("flurry", 0.27, (18.1, 14.5, -51.3), (26.1, 15.2, -70.2)),
        ("flurry", 0.98, (1.0, 7.0, -53.4), (10.0, -1.6, -69.8)),
    ]),
    "sun_greatsword": (((0, 31.5), (0, 61.0)), [  # the tip of the blade and of the flames
        ("swing1", 0.40, (5.7, 12.6, -12.9), (0.2, 11.0, -43.8), (-4.9, 9.4, -72.8)),
        ("swing2", 0.40, (-5.5, 13.1, -12.3), (0.0, 11.4, -43.3), (5.1, 9.9, -72.3)),
        ("slam", 0.55, (2.5, 5.7, -15.1), (2.5, -1.1, -45.8), (2.5, -7.4, -74.6)),
        ("ignite", 0.40, (-1.2, 30.4, -2.4), (-1.2, 61.8, -4.5), (-1.2, 91.2, -6.5)),
        ("charge_loop", 0.0, (-5.0, 27.5, -3.4), (-3.1, 58.7, -0.0)),
        ("sun_break", 0.30, (3.9, 9.0, -17.6), (-0.4, 13.4, -48.4)),
        ("fissure", 0.62, (2.6, 3.5, -18.9), (2.5, -2.3, -49.8)),
        ("fissure", 0.78, (2.4, 0.5, -18.5), (2.4, -9.6, -48.3)),
    ]),
    "umbral_scythe": (((0, 21.7), (18.5, 9.5)), [  # where the blade is fixed to the shaft, and its tip
        ("idle", 0.0, (-6.7, 10.0, -4.0), (-24.2, 10.7, 8.8), (-24.3, 2.2, -11.7)),
        ("reap", 0.25, (2.5, 9.6, -14.7), (-10.8, 7.3, -31.7), (11.3, 8.0, -33.5)),
        ("reap_back", 0.25, (-4.2, 11.6, -13.9), (8.4, 9.4, -31.4), (-13.7, 10.0, -32.4)),
        ("great_reap", 0.25, (5.0, 9.2, -17.3), (-2.4, 9.5, -37.7)),
    ]),
    "poseidon_trident": (((0, 28.4),), [  # the middle prong
        ("thrust", 0.20, (2.0, 16.5, -21.7), (5.4, 16.5, -49.9)),
        ("throw", 0.40, (1.8, 16.9, -21.8), (1.8, 17.4, -50.2)),
        ("catch", 0.15, (-7.1, 24.6, -11.7), (-9.0, 31.5, -39.2)),
        ("dash_loop", 0.0, (2.4, 16.5, -25.5), (4.3, 16.0, -53.8)),
    ]),
    "verdant_whip": ((), [  # the hand alone: the lash is a model of its own
        ("lash", 0.35, (1.4, 16.1, -20.6)),
        ("sweep", 0.32, (-3.6, 14.2, -17.6)),
        ("flurry", 0.60, (1.7, 18.4, -13.9)),
        ("slam", 0.50, (-1.9, 6.5, -20.7)),
    ]),
    "sand_king_twinblades": (((0, 20.6),), [
        ("slash1", 0.12, (-1.0, 11.3, -15.2), (-7.3, 11.6, -34.8)),
        ("slash2", 0.12, (-11.0, 13.2, -2.5), (-27.1, 19.1, -14.0)),
        ("backstab", 0.12, (-5.4, 11.0, -15.2), (-14.4, 13.1, -33.6)),
        ("flurry", 1.14, (-3.2, 7.5, -21.4), (-1.6, 8.1, -41.9)),
        ("throw", 0.30, (-5.4, 11.5, -17.7), (-8.3, 13.0, -38.1)),
    ]),
    "mist_longbow": (((-3, 17),), [  # the upper tip
        ("swipe1", 0.16, (-5.5, 16.3, -13.8), (-13.3, 24.3, -26.9)),
        ("swipe2", 0.16, (-4.4, 18.5, -13.6), (4.0, 26.6, -26.3)),
        ("draw", 1.0, (-5.0, 20.2, -15.4), (-6.8, 37.1, -12.4)),
        ("rain", 0.66, (-6.5, 27.2, -8.3), (-7.7, 33.1, 7.8)),
        ("backstep", 0.44, (-5.0, 24.3, -14.2), (-10.3, 40.7, -14.6)),
        ("mist_shot", 0.72, (-5.2, 16.9, -14.8), (-12.0, 31.8, -9.4)),
    ]),
    "withered_king_axe": (((0, 15.4), (8.2, 15.4)), [  # the middle of the vortex and the great blade
        ("cleave1", 0.52, (3.5, 9.8, -14.8), (0.2, 10.4, -29.8), (7.2, 6.4, -31.5)),
        ("cleave2", 0.48, (-4.4, 11.4, -13.5), (-1.7, 11.8, -28.7), (6.4, 11.6, -27.2)),
        ("spin_start", 0.50, (0.6, 13.7, -10.6), (-5.7, 14.0, -24.7), (1.8, 13.7, -28.0)),
        ("root_bind", 0.66, (0.8, 13.7, -8.6), (0.8, 29.0, -9.3), (9.0, 29.0, -9.7)),
        ("guard_break", 0.76, (0.3, 16.5, -16.9), (-0.5, 22.7, -31.0), (-0.7, 15.1, -34.3)),
        ("guard_break", 0.92, (2.7, 8.1, -19.7), (2.4, 6.8, -35.0), (2.4, -1.4, -34.3)),
        ("throw", 0.46, (1.0, 18.3, -19.0), (0.9, 28.0, -30.9), (0.8, 21.7, -36.1)),
        ("catch", 0.14, (-2.7, 23.4, -14.1), (-3.3, 35.7, -23.2), (-3.6, 30.8, -29.8)),
    ]),
    "soulfire_staff": (((0, 19.3),), [  # the middle of the ball of fire
        ("bolt1", 0.22, (-0.9, 14.5, -14.0), (-1.9, 19.5, -32.6)),
        ("bolt2", 0.22, (-6.7, 14.8, -12.2), (-5.6, 19.7, -30.8)),
        ("pillar", 0.52, (-2.4, 11.9, -15.0), (-2.6, 14.7, -34.1)),
        ("heal", 0.70, (-3.1, 9.5, -7.3), (-3.1, 28.7, -7.9)),
        ("empower", 0.58, (-6.1, 32.0, -0.1), (-6.2, 51.2, -1.8)),
        ("flame_ring", 1.02, (-3.0, 10.1, -7.5), (-3.0, 29.4, -8.2)),
    ]),
}
# the same for the weapon in the left hand
LEFT = {
    "sand_king_twinblades": (((0, 20.6),), [
        ("slash1", 0.12, (11.0, 13.1, -2.6), (27.0, 19.1, -14.0)),
        ("slash2", 0.12, (1.0, 11.3, -15.2), (7.3, 11.6, -34.8)),
        ("backstab", 0.12, (5.4, 9.3, -14.3), (14.5, 8.8, -32.8)),
        ("flurry", 1.14, (3.2, 6.1, -20.3), (1.6, 5.3, -40.9)),
        ("throw", 0.30, (5.4, 10.3, -17.1), (8.3, 11.7, -37.5)),
    ]),
}


def points(rig, motion, t, ahead, hand):
    m, bones = np.eye(4), rig["animations"][motion]["bones"]
    parts = rig["parts"]
    for name in ("base", "body", *hand):
        node = next(p for p in parts if p["name"] == name)
        keys = bones.get(name, {})
        at = np.array(node["pivot"], float) + (sample(keys["position"], t) if "position" in keys else 0)
        rot = sample(keys["rotation"], t) if "rotation" in keys else (0, 0, 0)
        local = np.eye(4)
        local[:3, :3] = axis_turn("Z", rot[2]) @ axis_turn("Y", rot[1]) @ axis_turn("X", rot[0])
        local[:3, 3] = at
        m, parts = m @ local, node["children"]
    for p in [(0, 0, 0, 1)] + [(0, down, -z, 1) for down, z in ahead]:
        x, y, z = (m @ np.array(p))[:3]
        yield np.array([x, 24 - y, z])  # back into the rig's coordinates


worst = 0.0
for weapon, hand, (ahead, moments) in [(w, ("right_arm", "weapon"), e) for w, e in EXPECTED.items()] + [(w, ("left_arm", "weapon_left"), e) for w, e in LEFT.items()]:
    rig = json.loads((ASSETS / f"weapon_motions/{weapon}.json").read_text())
    for motion, t, *expected in moments:
        for got, want in zip(points(rig, motion, t, ahead, hand), expected):  # of some moments only the first points are known
            gap = float(np.abs(got - want).max())
            worst = max(worst, gap)
            print(weapon, motion, t, np.round(got, 2), "expected", want)
print(f"largest difference {worst:.3f} px")
sys.exit(worst > 0.06)
