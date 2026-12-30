"""Poses in time, and what flies about: sparks, dust, fire, blades."""
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix
from PIL import Image

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
import mobs  # noqa: E402
import rig  # noqa: E402
import village as V  # noqa: E402
from rig import unit  # noqa: E402


def s01(x, a, b):
    t = min(1, max(0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def gather(x, a, b, p=2.4):
    return min(1, max(0, (x - a) / (b - a))) ** p


def out(x, a, b, p=3.0):
    return 1 - (1 - min(1, max(0, (x - a) / (b - a)))) ** p


def mix(a, b, k):
    return np.asarray(a, float) * (1 - k) + np.asarray(b, float) * k


# ---- acting

HOME = dict(at=(0, 0, 0), turn=(0, 0, 0), hip=(0, 0, 0), pelvis=(0, 0, 0), chest=(0, 0, 0), head=(0, 0, 0), shrug=(0, 0), handL=(6.1, -.5, -11.9), handR=(-6.1, -.5, -11.9), elbowL=(.1, 1, -.2), elbowR=(-.1, 1, -.2),
            footL=(2, 0, 0), footR=(-2, 0, 0), kneeL=(.05, -1, 0), kneeR=(-.05, -1, 0), look=(0, 0), lids=(.22, .10), brow=(-.3, 14), mouth=(0,), blade=(0, -.5, 1), edge=(0, -1, .1))
# what follows a little later than the rest: the hips lead, then the back, the shoulders, the arm, and last the blade
LATE = dict(look=-.03, head=-.01, pelvis=0, hip=0, at=0, turn=0, chest=.025, shrug=.03, elbowL=.035, elbowR=.035, handL=.035, handR=.04, blade=.055, edge=.055, footL=.0, footR=.02, kneeL=0, kneeR=.02)


def ease(x, how):
    if how == "hit":  # faster and faster until it is there
        return x ** 2.3
    if how == "snap":  # there at once, a little too far, and back
        return 1 - (1 - x) ** 3 + .10 * math.sin(math.pi * x) * x
    if how == "even":
        return x
    k = x * x * x * (x * (6 * x - 15) + 10)
    return k + .04 * math.sin(math.pi * min(1, max(0, (x - .55) / .45)))


class Act:
    """keys: (when, how long it takes, what changes[, how])."""

    def __init__(self, start, *keys, seed=0, alive=.6):
        self.now = {k: np.array(v, float) for k, v in dict(HOME, **start).items()}
        self.keys, self.seed, self.alive = keys, seed, alive

    def __call__(self, t):
        p = {}
        for name, v in self.now.items():
            for key in self.keys:
                at, takes, change = key[:3]
                if name in change:
                    x = (t - at - LATE.get(name, 0) * min(1, takes / .25)) / takes
                    if x > 0:
                        k = ease(min(1, x), key[3] if len(key) > 3 else "soft")
                        v = v * (1 - k) + np.array(change[name], float) * k
            p[name] = v
        a, r = self.alive, self.seed * 1.7
        w = lambda f, q: math.sin(2 * math.pi * f * t + q + r)
        p["chest"] = p["chest"] + a * np.array([.9 * w(1.1, 1), 1.0 * w(1.6, 0), .7 * w(.9, 2)])
        p["head"] = p["head"] + a * np.array([1.0 * w(1.3, 3), 1.0 * w(1.7, 1), .8 * w(1.1, 4)])
        for h, q in (("handL", 0), ("handR", 2)):
            p[h] = p[h] + a * .2 * np.array([w(1.4, q), w(1.1, q + 1), w(1.7, q + 2)])
        return p


def dressed(p):
    """As the body wants it."""
    q = dict(p)
    q["mouth"] = float(p["mouth"][0])
    q["arms"] = ({"hand": p["handL"], "elbow": p["elbowL"]}, {"hand": p["handR"], "elbow": p["elbowR"]})
    q["legs"] = ({"foot": p["footL"], "knee": p["kneeL"]}, {"foot": p["footR"], "knee": p["kneeR"]})
    return q


def run(p, t, rate=3.1, much=1.0, arms=True, lean=16):
    """Legs that run. rate: steps with the same foot in a second."""
    for s, foot, knee, hand, q in ((1, "footL", "kneeL", "handR", 0.0), (-1, "footR", "kneeR", "handL", .5)):
        a = (t * rate + q) % 1
        if a < .38:
            y, z = -7.5 + 15.5 * a / .38, 0.0
        else:
            f = (a - .38) / .62
            y, z = 8.0 - 15.5 * f * f * (3 - 2 * f), 7.6 * math.sin(math.pi * min(1, f * 1.05)) ** 1.0 * (1 - .35 * f)
        p[foot] = np.array([s * 1.9, y * much, max(0, z) * much])
        p[knee] = np.array([s * .06, -1, .1])
        if arms:
            c = math.cos(2 * math.pi * (a - .0))
            p[hand] = np.array([-s * (7.0 - 1.4 * max(0, c)), -4.5 - 4.6 * c, -6.8 + 2.8 * max(0, c)])
            p["elbow" + hand[-1]] = np.array([-s * .5, 1, -.2])
    c = math.cos(2 * math.pi * t * rate)
    p["hip"] = p["hip"] + np.array([0, 0, -2.5 + .9 * math.cos(4 * math.pi * t * rate + .6)])
    p["pelvis"] = p["pelvis"] + np.array([-8 * c, 4, 0])
    p["chest"] = p["chest"] + np.array([9 * c, lean, 0])
    return p


def about(p, middle, high=17.0):
    """Turned around his belly, which is there."""
    p["at"] = np.asarray(middle, float) - rig.turn(*p["turn"]) @ np.array([0, 0, high])
    return p


# ---- pictures that always look at the camera

def eye():
    """Where the camera is, and its directions: right, up, towards us."""
    c = bpy.context.scene.camera
    m = np.array(c.rotation_quaternion.to_matrix()) if c.rotation_mode == "QUATERNION" else np.array(c.matrix_world)[:3, :3]
    return np.array(c.location), m[:, 0], m[:, 1], m[:, 2]


STUFF = {}


def ink(name, glow=1.5, tint=(1, 1, 1), alpha=1.0, mod=False):
    k = (name, glow, tint, alpha, mod)
    if k not in STUFF:
        a = np.array(Image.open((mobs.TF if mod else Path(V.TEX)) / f"{name}.png").convert("RGBA"), float)
        a = a[:a.shape[1]].copy()
        a[..., :3] *= tint
        a[..., 3] *= alpha
        m = STUFF[k] = rig.paint(name, np.clip(a, 0, 255), 1, 0, glow=glow, clear=True)
        if glow:  # it shines, nothing shines on it
            m.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0, 0, 0, 1)
            for l in list(m.node_tree.links):
                if l.to_socket.name == "Base Color":
                    m.node_tree.links.remove(l)
    return STUFF[k]


class Card:
    def __init__(self, *inks):
        self.inks = inks
        self.ob = rig.card("card", inks[0], 1, 1)
        self.ob.visible_shadow = False
        self.ob.hide_render = True

    def show(self, at, size, k=0, roll=0.0, near=0.0, tall=None):
        """near: so much towards the camera, so that it does not stick in what is there."""
        o = self.ob
        o.hide_render = size <= 0
        if size <= 0:
            return
        c, r, u, f = eye()
        a = math.radians(roll)
        r, u = r * math.cos(a) + u * math.sin(a), u * math.cos(a) - r * math.sin(a)
        m = np.eye(4)
        m[:3, :3] = np.stack([r * size, -f, u * (tall or size)], 1)
        m[:3, 3] = np.asarray(at, float) + unit(c - np.asarray(at, float)) * near
        o.matrix_world = Matrix(m.tolist())
        o.data.materials[0] = self.inks[min(len(self.inks) - 1, max(0, int(k)))]

    def hide(self):
        self.ob.hide_render = True


def boom_inks(glow=2.0, tint=(1, 1, 1)):
    return [ink(f"particle/explosion_{k}", glow, tint) for k in range(16)]


class Boom:
    """An explosion as the game draws it, many of them, and a light."""

    def __init__(self, at, when, size=40, n=7, seed=0, tint=(1.0, .92, .78), watts=0, spread=.45, glow=2.0, long=.42):
        r = np.random.default_rng(seed)
        self.when, self.at, self.size, self.long = when, np.asarray(at, float), size, long
        self.cards = [(Card(*boom_inks(glow, tint)), r.normal(0, spread, 3) * size, r.uniform(0, .09), r.uniform(.6, 1.15), r.uniform(-20, 20)) for _ in range(n)]
        self.light = None
        if watts:
            l = bpy.data.lights.new("boom", "POINT")
            l.color, l.shadow_soft_size = (1, .62, .3) if tint[2] < .9 else (.8, .8, 1), size * .2
            self.light = bpy.data.objects.new("boom", l)
            bpy.context.scene.collection.objects.link(self.light)
            self.light.location, self.watts = self.at + [0, 0, size * .3], watts

    def lay(self, t):
        for c, d, late, s, roll in self.cards:
            x = (t - self.when - late) / self.long
            if 0 <= x < 1:
                c.show(self.at + d * (.5 + .6 * x), self.size * s * (.75 + .5 * x), x * 16, roll)
            else:
                c.hide()
        if self.light:
            x = t - self.when
            self.light.data.energy = self.watts * math.exp(-max(0, x) / .10) if x >= 0 else 0


class Bits:
    """Little cubes that are thrown. mat: list of materials. way(r) gives a speed."""

    def __init__(self, mats, n, at, when, way, size=(.6, 1.6), fall=130.0, long=.6, seed=0, floor=0.0, drag=0.0, line=0.0):
        r = np.random.default_rng(seed)
        self.when, self.fall, self.long, self.floor, self.drag, self.line = when, fall, long, floor, drag, line
        self.at = at
        self.all = []
        for k in range(n):
            s = r.uniform(*size)
            o = rig.box("bit", mats[k % len(mats)], s, s, s, edge=.02 * s)
            self.all.append((o, np.array(way(r), float), r.uniform(-9, 9, 3), r.uniform(0, .03), r.uniform(.6, 1.0), s))

    def lay(self, t):
        for o, v, w, late, much, s in self.all:
            x = t - self.when - late
            life = self.long * much
            o.hide_render = not 0 <= x < life
            if o.hide_render:
                continue
            at = self.at(self.when) if callable(self.at) else np.asarray(self.at, float)
            go = (1 - math.exp(-self.drag * x)) / self.drag if self.drag else x
            q = at + v * go + np.array([0, 0, -.5 * self.fall * x * x])
            q[2] = max(q[2], self.floor)
            k = 1 - .6 * (x / life) ** 2
            if self.line:  # a spark: long in the way it goes
                d = unit(v * math.exp(-self.drag * x) + np.array([0, 0, -self.fall * x]))
                a = unit(np.cross(d, [.3, .2, 1]))
                m = np.stack([a * k, np.cross(d, a) * k, d * self.line * k], 1)
            else:
                m = rig.rot(unit(w), math.degrees(np.linalg.norm(w)) * x) * k
            f = np.eye(4)
            f[:3, :3], f[:3, 3] = m, q
            o.matrix_world = Matrix(f.tolist())


def hot(name="spark", colour=(255, 214, 120), glow=5.0):
    return rig.paint(name, np.array([[colour]], float), 1, 0, glow=glow)


class Trail:
    """What one sees of a blade that is too fast to be seen."""

    def __init__(self, n=11, colour=(222, 240, 255), glow=2.4, alpha=.85):
        self.n = n
        a = np.zeros((8, 32, 4))
        a[..., :3] = colour
        u, v = np.meshgrid((np.arange(32) + .5) / 32, (np.arange(8) + .5) / 8)
        a[..., 3] = 255 * alpha * u ** 1.6 * (1 - v) ** .9  # v: 0 at the point, 1 at the hand; pixels, as everything here
        fc = [(i * 2, i * 2 + 1, i * 2 + 3, i * 2 + 2) for i in range(n - 1)]
        uv = [q for i in range(n - 1) for q in ((i / (n - 1), 0), (i / (n - 1), 1), ((i + 1) / (n - 1), 1), ((i + 1) / (n - 1), 0))]
        m = rig.paint("trail", a, 1, 0, glow=glow, clear=True)
        for l in list(m.node_tree.links):
            if l.to_socket.name == "Base Color":
                m.node_tree.links.remove(l)
        m.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0, 0, 0, 1)
        self.ob = rig.mesh("trail", np.zeros((n * 2, 3)), fc, uv, m, False)
        self.ob.visible_shadow = False

    def lay(self, pairs, on=True):
        """pairs: (near the hand, the point) from long ago to now."""
        self.ob.hide_render = not on
        co = np.array([q for a, b in pairs for q in (a, b)], np.float32)
        self.ob.data.vertices.foreach_set("co", co.ravel())
        self.ob.data.update()


def glow_lamp(name, colour, size=4.0):
    l = bpy.data.lights.new(name, "POINT")
    l.color, l.shadow_soft_size = colour, size
    o = bpy.data.objects.new(name, l)
    bpy.context.scene.collection.objects.link(o)
    return o
