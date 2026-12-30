"""All that moves: shots.py <textures> <folder> <shot> [every nth picture] [width] [samples] [part/parts]

Each shot is a class: `long` seconds, a set, and at(t). `day(t)` is the time in the village, 1.0 for each day; the light, the shadows and the sky follow it.
"""
import json
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix, Vector

sys.path.append(str(Path(__file__).resolve().parents[2] / "genius/tools"))
import people  # noqa: E402
import rig  # noqa: E402
import sky  # noqa: E402
import stage  # noqa: E402
import village as V  # noqa: E402

FPS = 60


def s01(x, a, b):
    t = min(1, max(0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def gather(x, a, b, p=2.6):
    return min(1, max(0, (x - a) / (b - a))) ** p


def out(x, a, b, p=3.0):
    return 1 - (1 - min(1, max(0, (x - a) / (b - a)))) ** p


def mix(a, b, k):
    return np.asarray(a, float) * (1 - k) + np.asarray(b, float) * k


# ---- acting: poses at certain times, and what lies between them. No two parts of a body set off together.

HOME = dict(at=(0, 0, 0), turn=(0, 0, 0), hip=(0, 0, 0), pelvis=(0, 0, 0), chest=(0, 0, 0), head=(0, 0, 0), shrug=(0, 0), handL=(6.1, -.5, -11.9), handR=(-6.1, -.5, -11.9),
            elbowL=(.1, 1, -.2), elbowR=(-.1, 1, -.2), footL=(2, 0, 0), footR=(-2, 0, 0), kneeL=(.05, -1, 0), kneeR=(-.05, -1, 0), look=(0, 0), lids=(.30, .08), brow=(0, 0), mouth=(0,), nose=(0,))
LATE = dict(look=-.05, lids=-.03, brow=-.03, head=0, mouth=0, nose=0, chest=.05, shrug=.06, pelvis=.08, turn=.07, hip=.07, at=.07, handL=.09, handR=.11, elbowL=.09, elbowR=.11, footL=.10, footR=.13, kneeL=.1, kneeR=.12)
FAST = dict(look=.09, lids=.10, brow=.12)


class Act:
    """keys: (time, how long it takes to get there, what changes)."""

    def __init__(self, start, *keys, seed=0, alive=1.0, shiver=0.0, blinks=()):
        self.now = {k: np.array(v, float) for k, v in dict(HOME, **start).items()}
        self.keys, self.seed, self.alive, self.shiver, self.blinks = keys, seed, alive, shiver, blinks

    def __call__(self, t):
        p = {}
        for name, v in self.now.items():
            for at, takes, change in self.keys:
                if name in change:
                    takes = min(takes, FAST.get(name, 9))
                    x = (t - at - LATE[name] * min(1, takes / .3)) / takes
                    if x > 0:
                        x = min(1, x)
                        k = x * x * x * (x * (6 * x - 15) + 10)
                        k = k + .05 * math.sin(math.pi * min(1, max(0, (x - .55) / .45))) * (name not in ("lids", "footL", "footR", "at", "mouth"))
                        v = v * (1 - k) + np.array(change[name], float) * k
            p[name] = v
        a, r = self.alive, self.seed * 1.7
        w = lambda f, q: math.sin(2 * math.pi * f * t + q + r)
        p["chest"] = p["chest"] + a * np.array([.7 * w(.31, 1), .8 * w(.46, 0), .6 * w(.27, 2)])
        p["head"] = p["head"] + a * np.array([1.2 * w(.37, 3), .9 * w(.52, 1), .8 * w(.23, 4)])
        p["hip"] = p["hip"] + a * np.array([.10 * w(.29, 0), 0, 0])
        for h, q in (("handL", 0), ("handR", 2)):
            p[h] = p[h] + a * .16 * np.array([w(.41, q), w(.33, q + 1), w(.46, q + 2)])
        s = self.shiver(t) if callable(self.shiver) else self.shiver
        if s:
            q = lambda k: s * (.6 * math.sin(2 * math.pi * 13 * t + k) + .4 * math.sin(2 * math.pi * 19.3 * t + 2.1 * k))
            p["head"] = p["head"] + np.array([1.5 * q(0), .9 * q(1), 1.2 * q(2)])
            p["shrug"] = p["shrug"] + .25 * np.array([q(3), q(4)])
            p["handL"], p["handR"] = p["handL"] + .28 * np.array([q(5), q(6), q(7)]), p["handR"] + .28 * np.array([q(8), q(9), q(10)])
            p["look"] = p["look"] + .10 * np.array([q(11), q(12)])
        lids = p["lids"].copy()
        for b in self.blinks:
            k = max(0, 1 - abs(t - b) / .075)
            lids = np.array([max(lids[0], .72 * k ** .6), max(lids[1], .28 * k ** .6)])
        return dict(at=p["at"], turn=p["turn"], hip=p["hip"], pelvis=p["pelvis"], chest=p["chest"], head=p["head"], shrug=p["shrug"], look=p["look"], lids=lids, brow=p["brow"], mouth=float(p["mouth"][0]), nose=float(p["nose"][0]),
                    arms=({"hand": p["handL"], "elbow": p["elbowL"]}, {"hand": p["handR"], "elbow": p["elbowR"]}), legs=({"foot": p["footL"], "knee": p["kneeL"]}, {"foot": p["footR"], "knee": p["kneeR"]}))


# ---- days: how fast they go by, and what that adds up to

class Days:
    def __init__(self, start, *speed):
        """speed: (time, days a second)."""
        t = np.arange(0, 12, 1 / 240)
        v = np.interp(t, [a for a, _ in speed], [b for _, b in speed])
        self.t, self.v, self.d = t, v, start + np.concatenate([[0], np.cumsum(v)[:-1]]) / 240

    def __call__(self, t):
        return float(np.interp(t, self.t, self.d))

    def fast(self, t):
        return float(np.interp(t, self.t, self.v))


class Shot:
    long, low, spin, cover, much, amb = 1.0, 40.0, 0.0, 1.0, 1.0, 1.0
    inside = False

    def __init__(self):
        self.set()
        l = bpy.data.lights.new("sun", "SUN")
        l.angle = .02
        self.sun = bpy.data.objects.new("sun", l)
        self.sun.rotation_mode = "QUATERNION"
        bpy.context.scene.collection.objects.link(self.sun)
        stage.world(1.0)
        self.sky = bpy.context.scene.world.node_tree.nodes["Background"].inputs[0]

    def daylight(self, t):
        day = self.day(t)
        way, c, power, amb = sky.light(day, self.low, self.spin)
        # near the horizon a shadow is as long as the village: it never goes quite so low
        way = way / np.linalg.norm(way)
        way[2] = max(way[2], .10)
        self.sun.data.energy, self.sun.data.color = power * self.much, c
        self.sun.rotation_quaternion = (-Vector(way)).to_track_quat("-Z", "Y")
        self.sky.default_value = (*(amb * self.amb), 1)

    def about(self, t):
        d = self.day(t)
        return dict(day=d, span=self.day.fast(t) / FPS * .5, low=self.low, spin=self.spin, drift=self.drift(t), cover=self.cover)

    def drift(self, t):
        return (self.day(t) - self.day(0)) * 3.0 + .15 * t  # the clouds hurry too, but one can still see what they are

    def wheat(self, spots=None):
        self.crop = V.Wheat(TEX, self.v["field"] if spots is None else spots)
        self.kind = [(x * 3 + y * 5) % 4 for x, y in self.crop.spots]
        self.crop.lay([4 + k for k in self.kind])


HOE = 24.0  # how long it is


def grip(ob, home, r, c, angle):
    """The hoe: c is the middle between the hands in his own directions (y, z), angle where its head points: 0 forward, 90 up."""
    a = math.radians(angle)
    way = r @ np.array([0, -math.cos(a), math.sin(a)])
    blade = r @ np.array([0, math.sin(a), math.cos(a)])  # square to the handle, and towards the ground when the head is in front
    k = 1 / math.sqrt(2)
    # the picture: the handle goes from below left to above right, the blade hangs from there to the lower right or the upper left
    x, z = (way - BLADE * blade) * k, (way + BLADE * blade) * k
    m = np.eye(4)
    m[:3, :3] = np.stack([x, np.cross(z, x), z], 1)
    m[:3, 3] = home + r @ np.array([0, *c], float) + way * (HOE / 2 - 5.2)
    ob.matrix_world = Matrix(m.tolist())


BLADE = -1  # to which side the longer part of its head looks


class Bed(Shot):
    """He falls into it, yawns, and is gone."""
    long, inside = 1.75, True

    def set(self):
        self.v = V.village(TEX, inside=True, lit=False)
        self.x, self.y = 6 * 16 + 8, 12 * 16
        V.bed((self.x, self.y, 0))
        self.who = people.sleeper(TEX)
        V.torch((self.x - 26, self.y + 14, 14), 12000)
        stage.lamp((self.x - 30, self.y - 50, 70), (self.x, self.y, 10), 42000, 30, (1, .74, .48))
        up = dict(handL=(9, -5, 1.5), handR=(-9.5, -4, 2.5), elbowL=(1, .3, -.3), elbowR=(-1, .3, -.3))
        self.act = Act(dict(up, head=(0, 8, 0), chest=(0, -6, 0), lids=(.45, .1), footL=(2.6, 0, 0), footR=(-2.4, 0, 0)),
                       (.20, .16, dict(handL=(11.5, -1.0, -1.5), handR=(-11.8, .2, .5), head=(0, 16, 0), mouth=(.12,), lids=(.8, .2))),  # he is down
                       (.42, .30, dict(head=(8, 0, 10), handR=(-8.6, -3, -7.5), chest=(0, 3, 4))),
                       (.62, .26, dict(mouth=(.85,), head=(4, -10, 6), lids=(.7, .3), handL=(2.6, -6.6, 1.6), elbowL=(1, .4, -.6), brow=(.6, -8), shrug=(1.2, .6))),
                       (1.05, .26, dict(mouth=(0,), head=(12, 3, 14), handL=(3.5, -3.6, -5.5), elbowL=(1, .3, -.4), brow=(0, 0), shrug=(0, 0), lids=(.52, .16))),
                       (1.40, .10, dict(lids=(.80, .22))), alive=.8)

    def day(self, t):
        return .52

    def daylight(self, t):
        self.sun.data.energy = 0
        self.sky.default_value = (.40, .44, .70, 1)

    def about(self, t):
        return dict(day=.55)

    def at(self, t):
        fall = gather(t, -.10, .20, 1.9)
        bounce = 2.6 * abs(math.sin(math.pi * min(1, max(0, (t - .20) / .22)))) + .7 * abs(math.sin(math.pi * min(1, max(0, (t - .42) / .15))))
        p = self.act(t)
        p["at"] = (self.x, self.y - 16.5, 9 * out(fall, 0, .6) + 2 + bounce)
        p["turn"] = (0, -28 - 62 * fall + bounce * .8, 0)
        kick = bounce * .9
        p["legs"] = ({"foot": (2.8, -kick * 1.4, .4)}, {"foot": (-2.6, -kick, .1)})
        self.who.lay(p)
        k = gather(t, 1.0, self.long, 2.2)
        at, to = mix((self.x - 9, self.y - 24, 64), (self.x - 3, self.y - 2, 42), k), mix((self.x - 1, self.y + 2, 12), (self.x, self.y + 13, 14), s01(t, .5, self.long))
        stage.camera(at, to, 60 - 34 * k, roll=9 - 12 * s01(t, 0, self.long))


class Field(Shot):
    """An evening like all others: he works his field. Then the sun goes down as if it had fallen."""
    long, low, spin = 2.75, 66.0, 76.0
    hits = (.24, 1.12)

    def set(self):
        self.v = V.village(TEX, soil=[(i, -1) for i in range(-2, 2)], free=(-20, -60, 70))
        self.wheat()
        self.who = people.cleric(TEX)
        self.hoe = V.solid("hoe", V.item("iron_hoe"), HOE / 16 / math.sqrt(2), 1.0)
        self.day = Days(.455, (0, .004), (.75, .02), (1.1, .16), (1.7, .42), (2.75, .72))
        wide = dict(footL=(3.2, -4.2, 0), footR=(-3.0, 3.6, 0))
        up = dict(chest=(0, -12, 0), pelvis=(0, -3, 0), hip=(0, .8, -.4), head=(3, 8, 0), look=(0, -.8), lids=(.24, .06), shrug=(1.2, 1.2))
        down = dict(chest=(0, 38, 0), pelvis=(0, 16, 0), hip=(0, 2.6, -1.9), head=(3, 26, 0), look=(0, -.7), lids=(.40, .1), shrug=(0, 0))
        pull = dict(chest=(0, 30, 0), pelvis=(0, 12, 0), hip=(0, 3.4, -1.6), head=(3, 24, 0))
        a, b = self.hits
        self.act = Act(dict(up, **wide, at=(27, -8, 0), turn=(-64, 0, 0)),
                       (a - .16, .16, down), (a + .10, .22, pull), (a + .36, .40, up), (b - .16, .16, down),
                       (1.42, .26, dict(head=(22, 24, -6), look=(.7, -.8), lids=(.08, .02), brow=(.6, 0))),  # what is it with my shadow?
                       (1.80, .34, dict(chest=(4, 2, 0), pelvis=(0, 0, 0), hip=(0, 0, 0), head=(34, -4, 6), look=(.5, .3), lids=(.02, 0), brow=(1.0, -8), mouth=(.12,))),
                       (2.22, .32, dict(head=(40, -24, -4), look=(.2, .9), chest=(10, -8, 0), mouth=(.36,))), blinks=(1.60, 2.16))
        # the tool leads, the hands go where it is: time, how long, (y, z) between the hands, the angle, how far apart the hands are
        self.tool = [(-1, .1, -9.6, 23.0, 106, 2.7), (a - .13, .13, -8.8, 13.6, -44, 3.6), (a + .10, .22, -5.8, 13.0, -47, 3.6), (a + .34, .42, -9.6, 23.0, 106, 2.7), (b - .13, .13, -8.8, 13.6, -44, 3.6),
                     (1.76, .36, -7.4, 17.6, -60, 3.4)]
        soil = rig.paint("clod", rig.speckle((104, 68, 44), 4, 4, .16, 3), .95, .05)
        r = np.random.default_rng(6)
        self.clods = []
        for h in self.hits:
            for k in range(11):
                s = r.uniform(.7, 1.7)
                self.clods.append((h, rig.box("clod", soil, s, s, s), np.array([r.normal(0, 9), r.uniform(-26, 6), r.uniform(26, 58)]), r.uniform(-9, 9, 3)))

    def held(self, t):
        v = np.array(self.tool[0][2:], float)
        for k, (at, takes, *to) in enumerate(self.tool[1:]):
            x = min(1, max(0, (t - at) / takes))
            hit = takes < .2
            x = x ** 1.9 if hit else x * x * (3 - 2 * x)  # it falls faster and faster; it is lifted in peace
            arc = math.sin(math.pi * x) * (4.5 if hit else 3.0 if to[2] > 90 else 0)  # not through his own chest
            v = v * (1 - x) + np.array(to, float) * x
            v[0] -= arc
        return v

    def at(self, t):
        p = self.act(t)
        y, z, angle, apart = self.held(t)
        a = math.radians(angle)
        d = np.array([0, -math.cos(a), math.sin(a)])
        c = np.array([0, y, z])
        p["arms"] = ({"hand": c + d * apart + [.7, 0, 0], "elbow": (1, .5, -.5), "own": False}, {"hand": c - d * apart - [.7, 0, 0], "elbow": (-1, .6, -.3), "own": False})
        self.who.lay(p)
        r, home = rig.turn(*p["turn"]), np.array(p["at"], float)
        grip(self.hoe, home, r, (y, z), angle)
        for h, o, v, w in self.clods:
            s = t - h
            o.hide_render = not 0 < s < .6
            q = home + r @ np.array([0, -21.5, 0]) + r @ np.array([v[0], v[1], 0]) * s + np.array([0, 0, v[2] * s - 130 * s * s])
            o.location, o.rotation_euler = [float(q[0]), float(q[1]), float(max(q[2], -1))], [float(k * s) for k in w]
        k = s01(t, .3, self.long)
        stage.camera(mix((-26, -112, 15), (-14, -92, 9), k), mix((20, 30, 45), (18, 20, 47), k), 142 - 14 * k, roll=-2 * k)


class Sky(Shot):
    """Only he keeps his time. From near the ground: he, and day and night over him."""
    long, low, spin = 3.2, 47.0, 34.0

    def set(self):
        self.v = V.village(TEX, free=(12, -40, 75))
        self.wheat()
        self.who = people.cleric(TEX)
        self.day = Days(1.86, (0, .75), (1.4, 1.5), (3.2, 2.5))
        self.act = Act(dict(at=(12, -26, 0), turn=(-25, 0, 0), head=(0, -20, 0), look=(0, .8), chest=(0, -6, 0), lids=(.02, 0), brow=(1, -10), mouth=(.22,), handL=(8.2, -3.8, -9.0), handR=(-8.2, -3.6, -8.6), footL=(3, -1, 0), footR=(-3, 1.6, 0)),
                       (.25, .42, dict(turn=(18, 0, 0), head=(26, -26, 8), look=(.6, .8), chest=(12, -8, 0), footL=(3.4, -2.4, 0), handL=(9.4, -3.6, -6.8))),
                       (.95, .40, dict(turn=(-20, 0, 0), head=(-34, -22, -10), look=(-.7, .7), chest=(-14, -8, 0), footR=(-3.8, -1.6, 0), handR=(-9.6, -4.4, -5.6), footL=(3.0, .8, 0), mouth=(.40,))),
                       (1.62, .34, dict(head=(16, 10, 5), look=(.2, -.2), chest=(6, 6, 0), handL=(2.6, -7.6, -1.6), handR=(-2.6, -7.8, -1.8), elbowL=(1, .3, -.6), elbowR=(-1, .3, -.6), mouth=(.05,), lids=(.0, .0))),  # his hands: they are as they were
                       (2.30, .30, dict(head=(-4, -30, 0), look=(0, .9), chest=(0, -16, 0), turn=(4, 0, 0), handL=(9.8, -3.4, -2.6), handR=(-9.8, -3.6, -2.0), elbowL=(1, .4, -.4), elbowR=(-1, .4, -.4), mouth=(.8,), brow=(1.4, -16), shrug=(1.4, 1.4), hip=(0, .6, -.5))), blinks=(.72, 1.50))

    def at(self, t):
        self.who.lay(self.act(t))
        a = math.radians(-24 + 40 * s01(t, -.4, self.long + .4))
        far = 46 - 6 * s01(t, 0, self.long)
        stage.camera((12 + far * math.sin(a), -26 - far * math.cos(a), 3.2), (12, -26, 32), 78 + 6 * s01(t, 0, 3), roll=-4 + 8 * s01(t, 0, self.long))


class Grow(Shot):
    """The wheat comes and goes with the days."""
    long, low, spin = 1.85, 36.0, 30.0

    def set(self):
        self.v = V.village(TEX)
        self.wheat()
        self.who = people.cleric(TEX)
        self.day = Days(3.15, (0, 2.0), (1.85, 2.4))
        self.act = Act(dict(at=(46, 40, 0), turn=(-14, 0, 0), head=(-10, 20, 0), look=(0, -.7), lids=(.02, 0), brow=(1, -8), mouth=(.15,), handL=(7.4, -5.6, -6.0), handR=(-7.4, -5.8, -5.4), elbowL=(1, .4, -.3), elbowR=(-1, .4, -.3), footL=(3, 0, 0), footR=(-3, 1, 0)),
                       (.35, .30, dict(head=(18, 22, 5), handL=(9.6, -4.4, -3.0), chest=(6, -6, 0), hip=(0, .8, 0), mouth=(.45,), footR=(-3.2, 3.6, 0))),
                       (.95, .28, dict(head=(-20, 24, -6), handR=(-9.8, -4.2, -1.6), chest=(-8, -10, 0), hip=(0, 1.4, -.6), footL=(3.4, 3.4, 0), mouth=(.75,), brow=(1.4, -15), shrug=(1.2, 1.2))), blinks=(.62,))
        self.speed = 1 / .86

    def at(self, t):
        x = (t * self.speed + .10) % 1
        st = []
        for k, (i, j) in enumerate(self.crop.spots):
            y = (x - .035 * self.kind[k] * .5 - .02 * j) % 1
            st.append(7.99 * min(1, y / .56) if y < .56 else 7.7 if y < .62 else min(9.6, 7.7 + (y - .62) / .38 * 1.5))
            if 7 <= st[-1] and y < .56:
                st[-1] = 7
        self.crop.lay(st, wind=.35 * math.sin(t * 9))
        self.who.lay(self.act(t))
        k = s01(t, 0, self.long)
        stage.camera(mix((26, -34, 13), (34, -30, 11), k), mix((44, 36, 27), (46, 38, 25), k), 92 - 10 * k, roll=3 - 5 * k)


class Bread(Shot):
    """At least there is something to eat."""
    long, low, spin = 1.75, 40.0, 20.0

    def set(self):
        self.v = V.village(TEX)
        self.wheat()
        self.who = people.cleric(TEX)
        self.day = Days(7.12, (0, 1.6), (1.75, 1.9))
        fresh = V.item("bread")
        bad = fresh.copy()
        g = bad[..., :3].mean(-1, keepdims=True)
        bad[..., :3] = g * np.array([.62, .78, .50])
        r = np.random.default_rng(2)
        m = r.uniform(size=bad.shape[:2])
        bad[m < .30, :3] = np.array([86, 132, 96.0])
        bad[(m > .80), :3] = np.array([196, 204, 190.0])
        worse = bad.copy()
        worse[..., :3] = bad[..., :3] * .55
        worse[(m > .42) & (m < .62), 3] = 0
        dust = worse.copy()
        dust[..., :3] *= .7
        dust[m > .30, 3] = 0
        self.breads = [V.solid(f"bread {k}", a, .62, 1.6) for k, a in enumerate((fresh, bad, worse, dust))]
        two = dict(handL=(2.2, -8.4, -2.2), handR=(-2.2, -8.4, -2.4), elbowL=(1, .2, -.7), elbowR=(-1, .2, -.7))
        self.act = Act(dict(two, at=(14, -20, 0), turn=(6, 0, 0), handL=(3.6, -7.4, -5.6), handR=(-3.6, -7.4, -5.8), head=(0, 12, 0), look=(0, -.7), lids=(.28, .06), mouth=(0,)),
                       (.05, .26, dict(two, head=(0, 2, 0), mouth=(.62,), look=(0, -.6), brow=(.4, 0))),
                       (.56, .14, dict(mouth=(.10,), lids=(0, 0), head=(0, 8, 0), look=(0, -.8), brow=(1.0, 0), chest=(0, -4, 0))),
                       (.92, .22, dict(head=(10, 0, 13), look=(.1, .0), lids=(.40, .22), brow=(-.35, 10), mouth=(.42,), handL=(3.2, -7.4, -6.0), handR=(-3.2, -7.4, -6.2), chest=(0, 0, 4), nose=(.35,))),  # huh?
                       (1.34, .20, dict(head=(-6, -4, -4), brow=(1.0, -12), lids=(0, 0), look=(-.1, .5), mouth=(.55,))), blinks=(.86,))

    def at(self, t):
        self.who.lay(self.act(t))
        a, b = (np.array(h[0]) for h in self.who.hands)
        k = 0 if t < .44 else 1 if t < .66 else 2 if t < .90 else 3
        r = rig.turn(6, 0, 0)
        for i, o in enumerate(self.breads):
            o.hide_render = i != k
            m = np.eye(4)
            m[:3, :3] = r @ rig.rot(rig.X, 18) @ rig.rot(rig.Y, 45)
            m[:3, 3] = (a + b) / 2 + r @ np.array([0, -1.7, 1.6 - 5 * gather(t, .95, 1.7, 2)])
            o.matrix_world = Matrix(m.tolist())
        k = out(t, .90, 1.10)
        stage.camera(mix((8, -66, 25), (12, -56, 27), k), mix((14, -22, 24.5), (14, -22, 26.5), k), 42 - 10 * k, roll=2 - 5 * k)


class Primes(Shot):
    """2, 3, 5, 7 - that calms him. And then nine."""
    long, low, spin = 3.35, 52.0, 25.0
    drops = [0.18, 0.55, 0.93, 1.33]
    nine = 1.98

    def set(self):
        self.v = V.village(TEX)
        self.who = people.cleric(TEX)
        self.day = Days(11.05, (0, 1.3), (1.9, 1.9), (3.35, 2.5))
        self.ax, self.ay = ax, ay = -56, -40
        e, self.gems = V.item("emerald"), []
        for r, n in enumerate((2, 3, 5, 7)):
            for i in range(n):
                self.gems.append((self.drops[r] + .028 * abs(i - (n - 1) / 2), ax - 5.0 + (i - (n - 1) / 2) * 3.3, ay + 4 - r * 5.2))
        for i in range(3):
            for j in range(3):
                self.gems.append((self.nine + .035 * (i + j), ax + 10.2 + i * 3.7, ay + 1 - j * 5.2))
        self.obs = [V.solid(f"emerald {k}", e, .235, .7) for k in range(len(self.gems))]
        down = dict(hip=(0, 0, -7.0), footL=(3.4, 5.5, 1), footR=(-3.4, 5.5, 1), kneeL=(.25, -1, -.4), kneeR=(-.25, -1, -.4))
        ready = dict(handL=(5, -8, -5.5), handR=(-5, -8, -5.0), chest=(0, 30, 0), pelvis=(0, 22, 0))
        keys = []
        for k, d in enumerate(self.drops):
            h, o, s = ("handL", "handR", 1) if k % 2 else ("handR", "handL", -1)
            keys += [(d - .20, .12, {h: (s * 5, -8.6, .5), "chest": (s * 3, 26, 0)}), (d - .06, .07, {h: (s * 1.6, -8.8, -8.4), o: (-s * 6.4, -7, -5.6), "chest": (-s * 6, 40, 0), "head": (-s * 3 - 4, 8, s * 3)})]
        self.act = Act(dict(down, **ready, at=(ax, ay + 24, 0), head=(0, 10, 0), look=(0, -.9), lids=(.30, .06), brow=(.2, -6), mouth=(.06,)), *keys,
                       (1.55, .24, dict(chest=(0, 24, 0), head=(0, 6, 4), lids=(.52, .16), brow=(.2, 0), handL=(5, -7, -7), handR=(-5, -7, -7), mouth=(.0,), shrug=(-.4, -.4))),  # better
                       (self.nine - .20, .12, dict(handL=(6, -8.4, .5), chest=(4, 24, 0))), (self.nine - .06, .07, dict(handL=(7.4, -8.4, -8.2), chest=(10, 40, 0), head=(14, 10, 0), look=(.6, -.9), lids=(.2, .04))),
                       (2.36, .16, dict(lids=(0, 0), brow=(1.0, -8), head=(16, 14, 0), look=(.6, -.8), handL=(8.4, -6.4, -4.6), mouth=(.12,), chest=(6, 24, 0))),
                       (2.72, .18, dict(handL=(5.3, -2.6, 6.4), handR=(-5.3, -2.6, 6.4), elbowL=(1, -.35, -.1), elbowR=(-1, -.35, -.1), chest=(0, 26, 0), head=(0, -4, 0), look=(0, .1), mouth=(.95,), brow=(1.5, -18), shrug=(1.6, 1.6))),
                       alive=.7, shiver=lambda t: .8 * s01(t, 2.7, 2.9), blinks=(1.72, 2.30))

    def at(self, t):
        self.who.lay(self.act(t))
        for (t0, x, y), o in zip(self.gems, self.obs):
            k = min(1, max(0, (t - t0 + .10) / .10))
            up = 4 * (1 - k ** 2) + 1.1 * abs(math.sin(math.pi * min(1, max(0, (t - t0) / .12)))) * (t > t0)
            o.hide_render = k <= 0
            o.location, o.rotation_euler = (x, y, .5 + up), (-math.pi / 2 + .25 * up / 4, 0, math.sin(x * 9 + y) * .10)
        a, b, k, j = self.ax, self.ay, s01(t, 0, 2.3), gather(t, 2.70, self.long, 2.2)
        at, to, w = mix((a + 6, b - 62, 56), (a + 5, b - 56, 48), k), mix((a + .5, b + 6, 7), (a + .5, b + 9, 8), k), 82 - 6 * k
        stage.camera(mix(at, (a + 1, b - 26, 30), j), mix(to, (a, b + 16, 25.0), j), w * (1 - j) + 26 * j, roll=-4 + 6 * k - 5 * j)


class Eye(Shot):
    """Sun and moon go round in it, faster and faster."""
    long, low, spin = 1.6, 40.0, 20.0

    def set(self):
        self.v = V.village(TEX)
        self.who = people.cleric(TEX)
        self.day = Days(17.1, (0, 2.5), (1.6, 2.5))
        self.act = Act(dict(at=(14, -20, 0), chest=(0, 6, 0), head=(0, 0, 0), lids=(0, 0), look=(0, 0), brow=(1.4, -14), mouth=(.55,), handL=(6.0, -3.4, 4.6), handR=(-6.0, -3.4, 4.6), elbowL=(1, -.35, -.1), elbowR=(-1, -.35, -.1), shrug=(1.4, 1.4)),
                       (.10, .3, dict(lids=(0, 0))), alive=.35, shiver=lambda t: .30 * (1 - s01(t, .2, .8)))
        glow = lambda n, c, g: rig.paint(n, np.array(c, float), 1, 0, glow=g)
        a = np.full((8, 8, 3), (255, 250, 214.0))
        a[0], a[-1], a[:, 0], a[:, -1] = [(255, 222, 110)] * 4
        m = sky.MOON[..., None] * np.array([225, 232, 250.0])
        self.dots = []
        for k, sign in ((0, 1), (1, -1)):
            back = V.rig.card(f"pupil {k}", glow("pupil", [[[5, 6, 14.0]]], .4), .50, .50)
            self.dots.append((sign, back, V.rig.card(f"in sun {k}", glow("in sun", a, 1.4), .15, .15), V.rig.card(f"in moon {k}", glow("in moon", m, .9), .12, .12)))

    def turn(self, t):
        return 2 * math.pi * (.10 + .9 * t + 1.5 * t ** 2)

    def at(self, t):
        self.who.lay(self.act(t))
        home, r = self.who.head_at, self.who.head_way
        put = lambda o, q: setattr(o, "matrix_world", Matrix(rig.place(*(home + r @ np.array(q, float)), r=r).tolist()))
        a = self.turn(t)
        mid = None
        for sign, back, sun, moon in self.dots:
            x, z = sign * 2.0 - sign * .5 * .98 * .55 * 1.0, 3.6
            put(back, (x, -4.065, z))
            put(sun, (x - .165 * math.cos(a), -4.075, z + .165 * math.sin(a)))
            put(moon, (x + .165 * math.cos(a), -4.075, z - .165 * math.sin(a)))
            if sign > 0:
                mid = home + r @ np.array([x, -4.07, z])
        # as in the last film: slowly, faster, faster still
        k = .10 * s01(t, 0, .5) + .90 * gather(t, .25, 1.45, 2.4)
        face = home + r @ np.array([0, -4, 3.4])
        to = mix(face, mid, min(1, k * 1.6) ** .7)
        wide = math.exp(math.log(24) * (1 - k) + math.log(.42) * k)
        at = to + np.array([0, -1, 0.0]) * mix(34, 2.2, k ** .5)
        stage.camera(at, to, wide, roll=10 * k)


class Morning(Shot):
    """Good morning."""
    long, low, spin = 2.55, 55.0, 0.0
    ragged = True

    def set(self):
        self.v = V.village(TEX, free=(48, -70, 60))
        self.wheat()
        self.who = people.cleric(TEX, ragged=True)
        self.steve = people.sleeper(TEX)
        self.day = Days(.085, (0, .004), (3, .004))
        hug = dict(handL=(-3.6, -4.6, -5.2), handR=(3.4, -5.4, -6.4), elbowL=(1, -.3, -.6), elbowR=(-1, -.3, -.6))
        self.act = Act(dict(hug, at=(41.5, -34, 0), turn=(-2, 0, 0), pelvis=(0, 5, 0), chest=(0, 14, 0), head=(-6, -10, -4), lids=(0, 0), look=(-.1, 0), brow=(1.1, -16), mouth=(.12,), shrug=(1.6, 1.6), footL=(2.0, .5, 0), footR=(-2.0, -.5, 0), kneeL=(-.3, -1, 0), kneeR=(.3, -1, 0), hip=(0, 0, -.5)),
                       (1.35, .10, dict(look=(.8, .05))), (1.62, .5, dict(head=(14, -8, 2))), (2.15, .10, dict(look=(0, .1))), alive=.4, shiver=.75, blinks=(.75, 2.0))
        up = dict(handL=(8.6, -1, 9.0), handR=(-8.2, -1, 9.4), elbowL=(1, .2, 0), elbowR=(-1, .2, 0))
        self.sact = Act(dict(at=(56, 128, 0), turn=(-6, 0, 0), lids=(.5, .15), handL=(6.3, -1, -11.5)),
                        (.22, .45, dict(at=(56, 104, 0))),
                        (.78, .36, dict(up, chest=(0, -14, 0), head=(0, -14, 0), lids=(.8, .2), mouth=(.55,), shrug=(1.6, 1.6), hip=(0, -.5, 0))),
                        (1.42, .32, dict(handL=(6.6, -1.5, -11.0), handR=(-6.6, -1.2, -11.2), elbowL=(.1, 1, -.2), elbowR=(-.1, 1, -.2), chest=(0, 2, 0), head=(0, 0, 0), lids=(.16, .16), brow=(.6, 0), mouth=(0,), shrug=(0, 0))),
                        (1.92, .24, dict(handR=(-9.0, -4, 6.5), elbowR=(-1, .2, -.2), head=(-8, 0, 8), lids=(.45, .3))),  # hello!
                        (2.16, .12, dict(handR=(-11.2, -3.6, 5.5))), (2.30, .12, dict(handR=(-8.6, -4, 6.6))), (2.44, .12, dict(handR=(-11.2, -3.6, 5.5))), seed=3)
        self.door = [(o, o.location[2]) for o in self.v["door"]]

    def walk(self, t, a, b, n, p):
        """His feet, while he goes from one place to the next."""
        if a < t < b:
            for k, l in enumerate(p["legs"]):
                f = (t - a) / (b - a) * n + k * .5
                f = 2 * math.pi * f
                l["foot"] = np.array(l["foot"], float) + np.array([0, -2.6 * math.sin(f), 1.6 * max(0, math.cos(f))]) * min(1, (t - a) / .08, (b - t) / .08)

    def at(self, t):
        p = self.act(t)
        self.who.lay(p)
        q = self.sact(t)
        self.walk(t, .25, .80, 1.5, q)
        self.steve.lay(q)
        a = -math.radians(100 * out(t, .02, .26))
        for o, z in self.door:
            o.rotation_euler = (0, 0, a)
            o.location = (48 + 8 * math.cos(a), 8 * 16 + 3 + 8 * math.sin(a), z)
        k = s01(t, -.5, self.long + .5)
        stage.camera(mix((50, -104, 27), (50, -100, 27), k), (45, 60, 35), 112 - 4 * k)


class Again(Morning):
    """Evening, so soon? He yawns. And the other one knows what that means."""
    long, low, spin = 1.75, 32.0, 0.0

    def set(self):
        super().set()
        self.day = Days(.488, (0, .006), (2, .006))
        hug = {k: self.act.now[k] for k in self.act.now}
        self.act = Act(hug, (.42, .12, dict(look=(.8, .05), lids=(0, 0))), (.62, .14, dict(look=(0, .05), head=(0, -4, 0), brow=(1.4, -18), shrug=(2.0, 2.0))),
                       (.90, .13, dict(mouth=(1.0,), head=(0, -12, 0), chest=(0, 4, 0), handL=(5.4, -2.6, 5.6), handR=(-5.4, -2.6, 5.6), elbowL=(1, -.35, -.1), elbowR=(-1, -.35, -.1), look=(0, 0), turn=(8, 0, 0))), alive=.4, shiver=lambda t: .8 + .8 * s01(t, .9, 1.0))
        self.sact = Act(dict(at=(56, 104, 0), turn=(-6, 0, 0), lids=(.4, .15), head=(0, 6, 0)),
                        (.02, .24, dict(handL=(2.4, -7.0, 2.6), elbowL=(1, .3, -.5), head=(0, -12, 5), mouth=(.9,), lids=(.75, .25), chest=(0, -6, 0), shrug=(1.4, .8))),
                        (.62, .3, dict(mouth=(.2,), turn=(150, 0, 0), handL=(6.2, -1, -11.5), head=(0, 8, 0))), seed=3)

    def at(self, t):
        super().at(max(t, 0))
        for o, z in self.door:
            a = -math.radians(100)
            o.rotation_euler = (0, 0, a)
            o.location = (48 + 8 * math.cos(a), 8 * 16 + 3 + 8 * math.sin(a), z)
        k = gather(t, .72, 1.12, 2.4)
        face = self.who.head_at + self.who.head_way @ np.array([0, -4, 2.2])
        stage.camera(mix((50, -103, 27), face + np.array([-1, -30, -1.5]), k), mix((45, 60, 35), face, k), 111 * (1 - k) + 19 * k - 2.5 * s01(t, 1.1, 1.75), roll=-7 * k)


SHOTS = dict(bed=Bed, field=Field, sky=Sky, grow=Grow, bread=Bread, primes=Primes, eye=Eye, morning=Morning, again=Again)

if __name__ == "__main__":
    TEX, OUT, name = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
    nth, wide, samples = (int(sys.argv[k]) if len(sys.argv) > k else d for k, d in ((4, 1), (5, 1080), (6, 4)))
    part, parts = (int(v) for v in sys.argv[7].split("/")) if len(sys.argv) > 7 else (0, 1)
    only = [int(v) for v in sys.argv[8].split(",")] if len(sys.argv) > 8 else None
    stage.fresh(wide, wide * 16 // 9, samples, 1)
    bpy.context.scene.cycles.transparent_max_bounces = 24
    shot = SHOTS[name]()
    if name == "bed":
        shot.about = lambda t: dict(day=.55)
    folder = OUT / name
    folder.mkdir(parents=True, exist_ok=True)
    ks = only or list(range(0, round(shot.long * FPS), nth))[part::parts]
    for k in ks:
        f = folder / f"{k:04d}.png"
        if f.exists():
            continue
        t = k / FPS
        shot.at(t)
        shot.daylight(t)
        stage.shoot(f)
        (folder / f"{k:04d}.json").write_text(json.dumps(dict(sky.camera(), sky=shot.about(t))))
