#!/usr/bin/env python3
"""Checks that the game shows the companion and monster models exactly as Blockbench does, in every animation.

    DR_CLIENT_TEST=look xvfb-run -a ./gradlew runClientGameTest
    python3 tools/check_companion_models.py build/run/clientGameTest/companion_vertices.txt
    DR_CLIENT_TEST=monsters xvfb-run -a ./gradlew runClientGameTest
    python3 tools/check_companion_models.py build/run/clientGameTest/monster_vertices.txt

Works out every face from the .bbmodel on its own, in Blockbench's coordinates and without using the importer,
and compares corner positions and texture coordinates with the vertices written by the game.
"""
import json
import math
import multiprocessing
import pathlib
import sys

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent
# Pixels. The importer grows some cubes by a few hundredths to stop overlapping faces from flickering.
TOLERANCE = 0.2
# Monsters have more faces stacked in one plane (up to 8, grown by 0.16), and a turned cube's corner moves further.
MONSTER_TOLERANCE = 0.3
# The order the current files mean their rotations in (see "order" in import_bbmodel.py); Blockbench itself would be
# "ZYX".
ORDER = "XYZ"


def matrix(rot, origin, move=(0, 0, 0), order="ZYX"):
    x, y, z = (math.radians(a) for a in rot)
    c, s = math.cos, math.sin
    turns = {"X": np.array([[1, 0, 0], [0, c(x), -s(x)], [0, s(x), c(x)]]),
             "Y": np.array([[c(y), 0, s(y)], [0, 1, 0], [-s(y), 0, c(y)]]),
             "Z": np.array([[c(z), -s(z), 0], [s(z), c(z), 0], [0, 0, 1]])}
    m = np.eye(4)
    m[:3, :3] = turns[order[0]] @ turns[order[1]] @ turns[order[2]]
    m[:3, 3] = np.array(origin) + move - m[:3, :3] @ np.array(origin)
    return m


def sample(keys, t, length, loop):
    keys = sorted(keys, key=lambda k: k["time"])
    times = [k["time"] for k in keys]
    values = [np.array([float(k["data_points"][0][a]) for a in "xyz"]) for k in keys]
    if t <= times[0]:
        return values[0]
    for i in range(len(keys) - 1):
        if t <= times[i + 1]:
            a = (t - times[i]) / (times[i + 1] - times[i])
            kinds = {keys[i]["interpolation"], keys[i + 1]["interpolation"]}
            if keys[i]["interpolation"] == "step":
                return values[i]
            if "catmullrom" not in kinds:
                return values[i] * (1 - a) + values[i + 1] * a
            wraps = loop and len(keys) > 2 and times[0] == 0 and abs(times[-1] - length) < 1e-3
            before = values[i - 1] if i else values[-2 if wraps else 0]
            after = values[i + 2] if i + 2 < len(keys) else values[1 if wraps else -1]
            p = (before, values[i], values[i + 1], after)
            return 0.5 * (2 * p[1] + (p[2] - p[0]) * a + (2 * p[0] - 5 * p[1] + 4 * p[2] - p[3]) * a**2
                          + (3 * p[1] - p[0] - 3 * p[2] + p[3]) * a**3)
    return values[-1]


def expected(model, name, t, monster=False, cubes=None):
    """The vertices in the game's coordinates. Companions' files mean their rotations in ORDER and round texture sizes
    up to whole pixels; monsters' are as Blockbench itself reads them, with mirrored box UV."""
    order = "ZYX" if monster else ORDER
    exact = (lambda v: v) if monster else (lambda v: math.ceil(v - 1e-4))
    elements = {e["uuid"]: e for e in model["elements"]}
    # since format 5 Blockbench keeps the bones apart from the tree and no longer negates x and y in keyframes
    new = model["meta"]["format_version"].startswith("5")
    bones = {g["uuid"]: g for g in model.get("groups", ())}
    pose = {}
    if name != "none":
        a = next(a for a in model["animations"] if a["name"] == name)
        loop = a["loop"] == "loop"
        t = t % a["length"] if loop else t
        for animator in a["animators"].values():
            for kind in ("position", "rotation", "scale"):
                keys = [k for k in animator.get("keyframes", ()) if k["channel"] == kind]
                if keys:
                    pose[animator["name"], kind] = sample(keys, t, a["length"], loop)
    out = []

    def cube(e, m):
        if cubes is not None:
            cubes.append(e["uuid"])
        m = m @ matrix(e.get("rotation", (0, 0, 0)), e["origin"], order=order)
        w, h, d = (exact(b - a) for a, b in zip(e["from"], e["to"]))
        i = e.get("inflate", 0)
        x0, y0, z0 = (a - i for a in e["from"])
        x1, y1, z1 = (a + i for a in e["to"])
        u, v = e.get("uv_offset", (0, 0))
        # corners seen from outside: top left, top right, bottom right, bottom left; then u, v, width, height
        faces = (
            ((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1), u, v + d, d, h),
            ((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0), u + d, v + d, w, h),
            ((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0), u + d + w, v + d, d, h),
            ((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1), u + 2 * d + w, v + d, w, h),
            ((x1, y1, z1), (x0, y1, z1), (x0, y1, z0), (x1, y1, z0), u + d, v, w, d),
            ((x1, y0, z1), (x0, y0, z1), (x0, y0, z0), (x1, y0, z0), u + d + w, v, w, d),
        )
        if monster and e.get("mirror_uv"):
            # every face flipped left to right, and the two sides trade places
            flip = [f[:4] + (f[4] + f[6], f[5], -f[6], f[7]) for f in faces]
            flip[0], flip[2] = flip[0][:4] + flip[2][4:], flip[2][:4] + flip[0][4:]
            faces = flip
        for *corners, fu, fv, fw, fh in faces:
            for p, (tu, tv) in zip(corners, ((fu, fv), (fu + fw, fv), (fu + fw, fv + fh), (fu, fv + fh))):
                q = m @ np.array([*p, 1])
                out.append((-q[0], 24 - q[1], q[2], tu, tv))

    def walk(node, m):
        node = {**bones.get(node["uuid"], {}), **node} if bones else node
        rot = np.array(node.get("rotation") or (0, 0, 0), float)
        rot = rot + pose.get((node["name"], "rotation"), np.zeros(3)) * ((1, 1, 1) if new else (-1, -1, 1))
        m = m @ matrix(rot, node["origin"], pose.get((node["name"], "position"), np.zeros(3)) * ((1, 1, 1) if new else (-1, 1, 1)), order)
        if (node["name"], "scale") in pose:
            o = np.array(node["origin"], float)
            grow = np.diag([*pose[node["name"], "scale"], 1.0])
            grow[:3, 3] = o - grow[:3, :3] @ o
            m = m @ grow
        for child in node["children"]:
            if isinstance(child, str):
                cube(elements[child], m)
            else:
                walk(child, m)

    for node in model["outliner"]:
        walk(node, np.eye(4))
    return np.array(out)


def nearest(got, want):
    """For every expected vertex, how far off the closest one of the game is (the largest of x, y, z, u, v).
    Only those within a pixel along x are looked at; further off counts as one pixel, which is too far anyway."""
    got = got[np.argsort(got[:, 0])]
    first = np.searchsorted(got[:, 0], want[:, 0] - 1)
    last = np.searchsorted(got[:, 0], want[:, 0] + 1)
    return np.array([min(np.abs(got[a:b] - w).max(1).min(), 1.0) if b > a else 1.0 for a, b, w in zip(first, last, want)])


def compare(task):
    """How far the game is off in one pose."""
    model, monster, job, name, millis, rows = task
    got = np.array(rows)
    want = expected(model, name, millis / 1000, monster)
    if len(got) != len(want):
        raise ValueError(f"{job}: {len(got)} vertices in the game, {len(want)} in Blockbench")
    if monster:
        # the game writes texture coordinates from 0 to 1
        got[:, 3:] *= [model["resolution"]["width"], model["resolution"]["height"]]
    # the order differs: find for every expected corner the nearest one in the game (position and texture)
    return job, name, nearest(got, want).max()


def main():
    poses = {}
    for line in pathlib.Path(sys.argv[1]).read_text().splitlines():
        if line.startswith("pose"):
            _, job, name, millis = line.split()
            rows = poses.setdefault((job, name, int(millis)), [])
        else:
            rows.append([float(a) for a in line.split()])
    models, monsters = {}, set()
    for job in {k[0] for k in poses}:
        path = ROOT / f"models/companions/{job}.bbmodel"
        if not path.exists():
            path = ROOT / f"models/monsters/{job}.bbmodel"
            monsters.add(job)
        models[job] = json.loads(path.read_text())
    worst = {}
    jobs = [(models[job], job in monsters, job, name, millis, rows) for (job, name, millis), rows in poses.items()]
    # one pose at a time on every processor: there are a thousand of them
    with multiprocessing.Pool() as pool:
        for job, name, gap in pool.imap_unordered(compare, jobs, chunksize=4):
            worst[job, name] = max(worst.get((job, name), 0), gap)
    worst = {(job, name): worst[job, name] for job, name, _ in poses}

    def limit(job):
        return MONSTER_TOLERANCE if job in monsters else TOLERANCE

    for (job, name), gap in worst.items():
        print(f"{job:16} {name:8} largest difference {gap:.4f} px", "" if gap < limit(job) else "  <-- DIFFERENT")
    sys.exit(any(gap >= limit(job) for (job, _), gap in worst.items()))


if __name__ == "__main__":
    main()
