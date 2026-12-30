"""Single pictures to look at before anything moves: stills.py <textures> <folder> <which> [size] [samples]"""
import json
import math
import sys
import time
from pathlib import Path

import bpy
import cv2
import numpy as np

sys.path.append(str(Path(__file__).resolve().parents[2] / "genius/tools"))
import people  # noqa: E402
import sky  # noqa: E402
import stage  # noqa: E402
import village as V  # noqa: E402
from mathutils import Vector  # noqa: E402

TEX, OUT, WHICH = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
sky.TEX = TEX
W = int(sys.argv[4]) if len(sys.argv) > 4 else 540
SAMPLES = int(sys.argv[5]) if len(sys.argv) > 5 else 16
H = W * 16 // 9


def sun(day, low, much=1.0):
    way, c, power, amb = sky.light(day, low)
    l = bpy.data.lights.new("sun", "SUN")
    l.energy, l.angle, l.color = power * much, .02, c
    o = bpy.data.objects.new("sun", l)
    bpy.context.scene.collection.objects.link(o)
    o.rotation_euler = (-Vector(way)).to_track_quat("-Z", "Y").to_euler()
    stage.world(1.0, amb)
    return o


def fields(b):
    x, y = b
    return x * 16 + 8, y * 16 + 8


def finish(name, spiral=None, **of):
    raw = OUT / f"{name}_raw.png"
    t = time.time()
    stage.shoot(raw)
    a = cv2.imread(str(raw), cv2.IMREAD_UNCHANGED).astype(np.float32)
    k = a[..., 3:] / 255
    s = (sky.spiral(sky.camera(), W, H, **spiral) if spiral else sky.picture(sky.camera(), W, H, **of))[..., ::-1]
    cv2.imwrite(str(OUT / f"{name}.png"), np.clip(a[..., :3] + 0 * k, 0, 255) * k + s * (1 - k))
    print(name, round(time.time() - t, 1), "s")


stage.fresh(W, H, SAMPLES, 1)
bpy.context.scene.cycles.transparent_max_bounces = 24


def sweep(day, span, low, n=5):
    """The sun when it is too fast to be one."""
    for i in range(n):
        sun((day - span * (i + .5) / n) % 1, low, 1 / n * 2.6)


if WHICH == "evening":
    v = V.village(TEX)
    w = V.Wheat(TEX, v["field"])
    w.lay([4 + (x * 3 + y) % 4 for x, y in v["field"]])
    c = people.cleric(TEX)
    c.lay(dict(at=(14, -16, 0), turn=(-42, 0, 0), pelvis=(0, 10, 0), chest=(4, 24, 0), head=(12, 12, 0), lids=(.34, .1), look=(0, -.6),
               legs=({"foot": (2.6, -2.8, 0)}, {"foot": (-2.6, 2.6, 0)}), arms=({"hand": (3.4, -7.6, -8.2)}, {"hand": (-4.4, -8.2, -5.0)})))
    h = people.hoe(TEX)
    people.hold(h, c, 0, people.rot((0, 1, 0), 45), (0, 0, 2))
    sun(.487, 32)
    stage.camera((-24, -112, 14), (20, 30, 50), 150)
    finish("evening", day=.487, low=32)
if WHICH == "bed":
    v = V.village(TEX, inside=True, lit=False)
    x, y = 6 * 16 + 8, 12 * 16
    V.bed((x, y - 8 + 8, 0))
    s = people.sleeper(TEX)
    s.lay(dict(at=(x, y - 16.5, 11), turn=(0, -90, 0), head=(0, 10, 7), lids=(.55, .2), chest=(0, 3, 0), pelvis=(0, 0, 0),
               arms=({"hand": (3.2, -4.2, -6.5), "elbow": (1, .3, -.4)}, {"hand": (-8.2, -1.6, -8), "elbow": (-1, .5, 0)})))
    b = V.rig.still("blanket", V.rig.paint("blanket", V.rig.speckle((160, 34, 32), 34, 22, .07, 4), .95, .05), (16, 20, 16, 20), [(0, 17, 19.6, .4), (4.6, 17, 19.6, .8), (5.4, 15.4, 18.4, .9)])
    b.location = (x, y - 6.5, 8.6)
    V.torch((x - 26, y + 14, 14), 12000)
    stage.lamp((x - 30, y - 50, 70), (x, y, 10), 42000, 30, (1, .74, .48))
    stage.world(.9, (.45, .5, .8))
    stage.camera((x - 10, y - 26, 62), (x - 1, y + 4, 10), 56, roll=8)
    finish("bed", day=.6)
if WHICH == "fast":
    v = V.village(TEX)
    w = V.Wheat(TEX, v["field"])
    w.lay([7.7 + (x * 3 + y) % 4 * .2 for x, y in v["field"]])
    c = people.cleric(TEX)
    c.lay(dict(at=(20, -14, 0), turn=(-18, 0, 0), pelvis=(0, -4, 0), chest=(8, -8, 0), head=(18, -14, 8), lids=(.03, .0), look=(-.3, .7), brow=(.9, -12), mouth=.35,
               legs=({"foot": (3.4, -1, 0)}, {"foot": (-3.0, 2, 0)}), arms=({"hand": (8.6, -4.5, -8.0)}, {"hand": (-8.4, -5.0, -5.5)})))
    sweep(.3, .5, 32)
    stage.camera((8, -52, 5), (21, -10, 30), 58, roll=-7)
    finish("fast", day=.20, span=.24, low=44, drift_span=30, purple=.8)
if WHICH == "primes":
    v = V.village(TEX)
    c = people.cleric(TEX)
    ax, ay = -56, -40
    c.lay(dict(at=(ax, ay + 24, 0), hip=(0, 0, -7.0), pelvis=(0, 26, 0), chest=(0, 34, 4), head=(0, 8, 6), lids=(.0, .0), look=(0, -.9), brow=(1.0, -16), mouth=.6, shrug=(1.5, 1.5),
               legs=({"foot": (3.4, 5.5, 1), "knee": (.25, -1, -.4)}, {"foot": (-3.4, 5.5, 1), "knee": (-.25, -1, -.4)}), arms=({"hand": (5.3, -2.6, 6.4), "elbow": (1, -.35, -.1)}, {"hand": (-5.3, -2.6, 6.4), "elbow": (-1, -.35, -.1)})))
    e = V.item("emerald")
    spots = []
    for r, n in enumerate((2, 3, 5, 7)):
        spots += [(ax - 6.5 + (i - (n - 1) / 2) * 3.4, ay + 4 - r * 5.2) for i in range(n)]
    spots += [(ax + 9.5 + i * 3.9, ay + 1 - j * 5.2) for i in range(3) for j in range(3)]
    for i, (x, y) in enumerate(spots):
        o = V.solid(f"emerald {i}", e, .235, .7)
        o.location, o.rotation_euler = (x, y, .5), (-math.pi / 2, 0, math.sin(i * 9.0) * .1)
    sun(.2, 60)
    stage.camera((ax + 6, ay - 62, 52), (ax + .5, ay + 9, 9), 82, roll=-4)
    finish("primes", day=.2)
if WHICH in ("morning", "ragged"):
    v = V.village(TEX)
    w = V.Wheat(TEX, v["field"])
    w.lay([4 + (x * 3 + y) % 4 for x, y in v["field"]])
    c = people.cleric(TEX, ragged=True)
    mx = 35 if WHICH == "morning" else 12
    c.lay(dict(at=(mx, -22, 0), turn=(8 if mx == 12 else -4, 0, 0), pelvis=(0, 6, 0), chest=(0, 16, 4), head=(-4, -2, -5), lids=(.0, .0), look=(0, .1), brow=(1.0, -16), mouth=.18, shrug=(1.6, 1.6), bang=0,
               legs=({"foot": (2.2, .6, 0), "knee": (-.3, -1, 0)}, {"foot": (-2.2, -.6, 0), "knee": (.3, -1, 0)}), arms=({"hand": (4.6, -4.8, -7.4), "elbow": (1, .3, -.2)}, {"hand": (-4.6, -4.8, -7.0), "elbow": (-1, .3, -.2)})))
    for o in v["door"]:
        o.rotation_euler = (0, 0, math.radians(95))
        o.location = (3 * 16 + .8, 8 * 16 - 6, o.location[2])
    s = people.sleeper(TEX)
    s.lay(dict(at=(56, 112, 0), turn=(-8, 0, 0), chest=(0, -12, 0), head=(0, -12, 0), lids=(.8, .2), mouth=.3, shrug=(2, 2), arms=({"hand": (10, -1, 8), "elbow": (1, .2, 0)}, {"hand": (-9.5, -1, 8.5), "elbow": (-1, .2, 0)})))
    sun(.09, 55)
    way = (0, 0)
    if WHICH == "morning":
        stage.camera((48, -92, 28), (43, 60, 36), 108)
    else:
        stage.camera((6, -62, 27), (11, -24, 25), 34)
    finish(WHICH, day=.09, low=55)
if WHICH == "clock":
    r = np.random.default_rng(5)

    def gone(b):
        return [p for p in b if p[2] >= 3 and 0 <= p[0] <= 9 and p[1] < 16 and r.uniform() < .55 or (p[2] == -1 and -12 < p[0] < 10 and -4 < p[1] < 7 and r.uniform() < .16)]
    v = V.village(TEX, gone=gone)
    left = [p for p in v["whole"] if p not in v["blocks"]]
    fly = V.Loose(v["whole"], left)
    mid = np.array([30, 420, 330.0])

    def way(k, home):
        f = r.uniform(.05, .95) ** 1.3
        a = f * 3.0
        d = home - mid
        x, z = d[0] * math.cos(a) - d[2] * math.sin(a), d[0] * math.sin(a) + d[2] * math.cos(a)
        return mid + np.array([x, d[1], z]) * (1 - f), r.uniform(0, 6, 3), 1 - .6 * f
    fly.lay(way)
    c = people.cleric(TEX)
    c.lay(dict(at=(-8, -26, 11), turn=(150, 24, 12), pelvis=(0, 0, 0), chest=(0, -14, 0), head=(-20, -20, 0), lids=(.0, .0),
               legs=({"foot": (4.4, 3, 1.5)}, {"foot": (-3.8, 5, 3.5)}), arms=({"hand": (11, -3, 5)}, {"hand": (-11, -2, 4)}), cloth=(0, 1.5, 0)))
    sun(.02, 40, .5)
    l = stage.lamp((30, 200, 190), (0, -20, 10), 2600000, 60, (.86, .62, 1))
    stage.camera((-30, -150, 12), (16, 30, 78), 210, roll=6)
    finish("clock", spiral=dict(mid=np.array([30, 420, 330.0]) - np.array([-30, -150, 12.0]), zoom=.3, turn=.4))
