"""All that is filmed: takes.py <textures> <mod sources> <mod pictures> <folder> <take> [every nth picture] [width] [samples] [part/parts] [only k,k,...]

A take is a class: `beats` long, a set, and at(t). What happens on a beat of the music is written as a multiple of B.
"""
import json
import math
import sys
from pathlib import Path

import bpy
import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
sys.path.insert(0, str(Path(__file__).resolve().parent))
import fx  # noqa: E402
import hero as H  # noqa: E402
import mobs  # noqa: E402
import rig  # noqa: E402
import stage  # noqa: E402
import village as V  # noqa: E402
from fx import Act, Bits, Boom, Card, Trail, about, dressed, gather, hot, ink, mix, out, run, s01  # noqa: E402
from mobs import home  # noqa: E402
from rig import turn, unit  # noqa: E402

FPS = 60
B = .60365  # one beat
SHAPE = 1080 / 596  # the picture's part of the meme: high through wide

V.KIND.update({"quartz": ("quartz_block_top", "quartz_block_side", "quartz_block_top"), "smooth": ("quartz_block_bottom",) * 3, "pillar": ("quartz_pillar_top", "quartz_pillar", "quartz_pillar_top"), "qbrick": ("quartz_bricks",) * 3,
               "chisel": ("chiseled_quartz_block_top", "chiseled_quartz_block", "chiseled_quartz_block_top"), "maze": ("tf_mazestone",) * 3, "mbrick": ("tf_mazestone_brick",) * 3, "mdeco": ("tf_decorative_mazestone",) * 3, "mcut": ("tf_cut_mazestone",) * 3,
               "mmoss": ("tf_mossy_mazestone",) * 3, "mcrack": ("tf_cracked_mazestone",) * 3, "nbare": ("tf_nagastone_bare",) * 3, "netch": ("tf_nagastone_bare", "tf_etched_nagastone_down", "tf_nagastone_bare"),
               "npill": ("tf_nagastone_pillar_end", "tf_nagastone_pillar_side", "tf_nagastone_pillar_end"), "hedge": ("tf_hedge",) * 3, "tlog": ("tf_twilight_oak_log_top", "tf_twilight_oak_log", "tf_twilight_oak_log_top"),
               "under": ("tf_underbrick",) * 3, "umoss": ("tf_mossy_underbrick",) * 3, "ucrack": ("tf_cracked_underbrick",) * 3, "ufloor": ("tf_underbrick_floor",) * 3, "tower": ("tf_towerwood",) * 3, "tcase": ("tf_encased_towerwood",) * 3,
               "sbrick": ("stone_bricks",) * 3, "smoss": ("mossy_stone_bricks",) * 3, "scrack": ("cracked_stone_bricks",) * 3, "books": ("oak_planks", "bookshelf", "oak_planks"), "packed": ("packed_ice",) * 3, "blue": ("blue_ice",) * 3, "snow": ("snow",) * 3,
               "mud": ("mud",) * 3, "pod": ("podzol_top", "podzol_side", "dirt"), "mstone": ("mossy_cobblestone",) * 3, "black": ("blackstone_top", "blackstone", "blackstone_top"), "magma": ("magma",) * 3, "sandwarm": ("cut_sandstone",) * 3,
               "red_glow": ("tf_carminite_reactor",) * 3, "apill": ("tf_aurora_pillar_top", "tf_aurora_pillar", "tf_aurora_pillar_top"),
               **{f"dot{k}": (f"{c}_concrete",) * 3 for k, c in enumerate(("lime", "orange", "yellow", "light_gray", "cyan"))}})


def camera(at, to, high, roll=0.0):
    stage.camera(at, to, high, roll)


def lamp(at, to, watts, size, colour=(1, 1, 1)):
    return stage.lamp(at, to, watts, size, colour)


def sun(way, power, colour=(1, 1, 1), soft=.03):
    """way: where its light comes from."""
    from mathutils import Vector
    l = bpy.data.lights.new("sun", "SUN")
    l.energy, l.color, l.angle = power, colour, soft
    o = bpy.data.objects.new("sun", l)
    bpy.context.scene.collection.objects.link(o)
    o.rotation_euler = (-Vector(way)).to_track_quat("-Z", "Y").to_euler()
    return o


class Take:
    beats = 1
    sky = dict(top=(255, 255, 255), low=(255, 255, 255))

    def __init__(self):
        self.who = H.hero(TEX)
        self.sword = H.sword("iron_sword")
        self.trail = Trail()
        self.cut = [(9, 9)]  # when the blade is fast
        self.set()
        self.long = self.beats * B

    def pose(self, t):
        return dressed(self.act(t))

    def lay(self, t):
        """Him, at that time. Gives where his blade is."""
        p = self.pose(t)
        self.who.lay(p)
        r, size = self.who.whole, p.get("size", 1.0)
        at, way = self.who.hands[1]
        point = unit(r @ np.asarray(p["blade"], float))
        H.wield(self.sword, at - way * 1.5 * size, point, r @ np.asarray(p["edge"], float), 5.4)
        self.now = p
        return at + point * 5, at + point * 19.5

    def steve(self, t):
        cut = any(a <= t <= b for a, b in self.cut)
        if cut:
            pairs = [self.lay(max(0, t - .085 * (1 - k / 10))) for k in range(10)]
        pairs = (pairs if cut else []) + [self.lay(t)]
        self.trail.lay(pairs if cut else [pairs[-1]] * 11, cut)


# ---- the temple of the picture

def temple():
    b = {}
    for x in range(-14, 12):
        for y in range(-10, 34):
            b[x, y, -1] = "smooth"
    X = 3  # where the row of pillars is
    for y in range(-3, 34):
        for x in range(X - 1, 12):
            b[x, y, 0] = "quartz:slab"
        for x in range(X, 12):
            b[x, y, 0] = "smooth"
    for y in range(-2, 34, 4):
        b[X, y, 1] = "chisel"
        for z in range(2, 5):
            b[X, y, z] = "pillar"
        b[X, y, 5] = "chisel"
    for y in range(-4, 34):
        for x in range(X, 12):
            b[x, y, 6] = "qbrick"
            b[x, y, 8] = "smooth"
        for x in range(X - 1, 12):
            b[x, y, 9] = "smooth:slab" if x == X - 1 else "smooth"
        b[X, y, 7] = f"dot{(y // 2) % 5}" if y % 2 else "smooth"
    for y in range(-3, 34):
        for z in range(1, 6):
            b[X + 4, y, z] = "qbrick" if (y // 2) % 3 else "smooth"
    V.build(b, "temple")
    sun((-.55, -.62, .72), 2.5, (1, .97, .93))
    # a lilac shade, as painted
    stage.world(.80, (.74, .70, 1.0))


BULL = dict(size=1.6, at=(-7, 32, 0), turn=(18, 0, 0), hip=(0, -1.0, -2.6), pelvis=(0, 14, 0), chest=(4, 40, 0), head=(2, 24, 4), shrug=(1.6, .4), handL=(4.4, -5.0, -11.0), handR=(-8.4, -7.2, -4.6), elbowL=(1, .5, -.1), elbowR=(-1, .7, -.6),
            footL=(4.2, 3.0, 0), footR=(-5.0, -4.6, 0), kneeL=(.4, -1, 0), kneeR=(-.45, -1, 0))
STEVE = dict(at=(17, -10, 0), turn=(-153, 0, 0), hip=(-.6, -1.4, -2.7), pelvis=(-8, 12, 0), chest=(-20, 16, 4), head=(6, -14, -2), handL=(9.2, -5.6, 3.6), handR=(-9.4, 1.2, -5.8), elbowL=(1, .2, -.7), elbowR=(-1, .5, -.3), footL=(4.6, -8.4, 0), footR=(-4.4, 6.2, 0),
             kneeL=(.5, -1, 0), kneeR=(-.5, -1, 0), blade=(-.10, -.18, 1), edge=(1, -.1, 0), look=(.2, .4), brow=(-.5, 18), shrug=(.8, 0))
VIEW = dict(at=(4, -128, 40), to=(9.5, 0, 23.5), high=76)


class Beast:
    """The minotaur, and what he holds."""

    def __init__(self, act, axe=True):
        self.who, self.act = mobs.bull(), act
        self.axe = H.sword("gold_minotaur_axe", 1.55, 1.6, True) if axe else None

    def pose(self, t):
        return dressed(self.act(t))

    def lay(self, t):
        p = self.pose(t)
        self.who.lay(p)
        r = turn(*p["turn"])
        if self.axe:
            at, way = self.who.hands[1]
            H.wield(self.axe, at - way * 2, r @ np.asarray(p["blade"], float), r @ np.asarray(p["edge"], float), 3.6)


class Still(Take):
    """The old picture, with the two of them in it."""
    beats = .1
    sky = dict(top=(255, 255, 255), low=(246, 243, 255))

    def set(self):
        temple()
        self.act = Act(STEVE, alive=0)
        self.bull = Beast(Act(BULL, alive=0), axe=False)

    def at(self, t):
        self.steve(0)
        self.bull.lay(0)
        camera(VIEW["at"], VIEW["to"], VIEW["high"])


class Clash(Still):
    """His axe comes down, and is stopped. Then the two of them, very near."""
    beats = 2

    def set(self):
        temple()
        hit = self.hit = .52
        self.act = Act(dict(STEVE, at=(12, -14, 0), turn=(-166, 0, 0)),
                       (.02, .22, dict(at=(12, -18, 0), hip=(0, 1.2, -1.6), chest=(-6, -6, 0), head=(0, -18, 0), handR=(-7.5, -6.5, -2.5), blade=(.5, -.3, .8), handL=(6.5, -7, -4.5), footL=(3.4, -4.5, 0), footR=(-4.2, 6.5, 0))),
                       (.24, .22, dict(handR=(-6.8, -5.6, 7.6), handL=(7.4, -5.8, 7.4), elbowR=(-1, .4, -.3), elbowL=(1, .4, -.3), blade=(1, -.05, .06), edge=(0, -.3, 1), chest=(0, -4, 0), hip=(0, .6, -2.4), head=(0, -22, 0), lids=(.3, .2), brow=(-.6, 22)), "snap"),
                       (hit, .10, dict(hip=(0, 2.2, -5.4), at=(12, -26, 0), chest=(0, 14, -5), handR=(-6.6, -6.2, 5.0), handL=(7.2, -6.4, 5.0), head=(-4, -20, 6), mouth=(.5,), footR=(-5.0, 7.6, 0), footL=(4.6, -7.4, 0)), "snap"),
                       (hit + .16, .50, dict(at=(12, -31, 0), hip=(0, 1.6, -4.4))),
                       (hit + .34, .32, dict(hip=(0, -.6, -2.6), chest=(0, 4, 0), at=(12, -25, 0), handR=(-6.4, -6.8, 7.4), handL=(7.0, -6.8, 7.4), mouth=(.9,), head=(0, -14, 0))), alive=.7)
        up = dict(handL=(3.4, -4.6, 9.4), handR=(-3.4, -3.0, 10.4), elbowL=(1, -.3, .2), elbowR=(-1, -.3, .2), chest=(0, -16, 0), pelvis=(0, -4, 0), hip=(0, 0, -.6), head=(0, 6, 0), blade=(.1, .75, .65), edge=(0, -1, .5))
        self.bull = Beast(Act(dict(BULL, at=(2, 74, 0), turn=(6, 0, 0)),
                              (0, .26, up, "snap"), (0, hit - .03, dict(at=(5, 27, 0)), "even"),
                              (hit - .17, .17, dict(handL=(3.0, -11.0, -1.0), handR=(-2.6, -11.6, 1.2), elbowL=(1, .5, -.4), elbowR=(-1, .5, -.4), chest=(0, 34, 0), pelvis=(0, 14, 0), hip=(0, -2, -2.2), head=(0, 2, 0), blade=(.12, -1, .10), edge=(0, 0, -1)), "hit"),
                              (hit + .02, .4, dict(at=(5, 22, 0), head=(5, 10, -5), chest=(0, 38, 3))), (hit + .36, .3, dict(chest=(0, 28, -3), at=(5, 26, 0))), alive=.8))
        r = lambda n, up: (lambda q: np.array([q.normal(0, n), q.normal(-10, n), q.uniform(20, up)]))
        self.bits = [Bits([hot(), hot("spark w", (255, 250, 225), 7)], 60, (8, -20, 41), hit, r(75, 120), (.35, .8), 190, .55, 3, line=2.6, drag=2.0),
                     Bits([V.stuff("quartz_block_bottom")], 22, (8, -26, 1), hit, r(34, 60), (.8, 2.4), 170, .6, 4)]
        self.flash = Card(ink("particle/flash", 6.0, (1, .95, .8)))
        self.dust = [Boom((8 + x, -28, 3), hit, 17, 4, k, (1, 1, 1), glow=.9, long=.5) for k, x in enumerate((-16, 16))]
        self.bang = fx.glow_lamp("clash", (1, .85, .55))

    def at(self, t):
        h = self.hit
        s = t if t < h + .10 else h + .10 + (t - h - .10) * .86
        if .06 < t < h:
            q = self.bull.act
        self.steve(s)
        p = self.bull.pose(s)
        self.bull.lay(s)
        if s < h - .10:  # he runs
            k = 1 - s01(s, h - .2, h - .08)
            a = 2 * math.pi * 2.4 * s
            p["legs"] = ({"foot": (3.0, -7 * math.cos(a) * k, 5 * max(0, math.sin(a)) * k)}, {"foot": (-3.0, 7 * math.cos(a) * k, 5 * max(0, -math.sin(a)) * k)})
            self.bull.who.lay(p)
        for b in self.bits + self.dust:
            b.lay(s)
        x = s - h
        self.flash.show((8, -21, 41), 60 * math.exp(-max(0, x) / .05) if x >= 0 else 0, near=20, roll=20)
        self.bang.location = (8, -30, 44)
        self.bang.data.energy = 90000 * math.exp(-x / .09) if x >= 0 else 0
        if t < h + .10:
            k = s01(t, 0, h)
            camera(mix((-34, -104, 9), (-30, -92, 6), k), mix((6, 6, 35), (8, -4, 37), k), 100 - 12 * k, roll=6 - 5 * k)
        else:
            k = out(t, h + .10, 1.3, 2)
            camera(mix((74, -62, 30), (62, -74, 26), k), mix((7, -9, 39), (8, -10, 40), k), 72 - 8 * k, roll=-9 + 6 * k)


# ---- the labyrinth

def torchlight(at, watts=26000, colour=(1, .60, .26)):
    V.torch(at)
    o = fx.glow_lamp("torch light", colour, 3)
    o.location, o.data.energy = (at[0], at[1] - 5, at[2] + 13), watts
    return o


class Mino(Take):
    """Her front hoofs come down, the floor bursts, and he flies."""
    sky = dict(top=(10, 14, 14), low=(16, 22, 20))

    def set(self):
        b, r = {}, np.random.default_rng(3)
        for x in range(-6, 7):
            for y in range(-6, 16):
                b[x, y, -1] = ["maze", "maze", "mcut", "mmoss", "mcrack"][r.choice(5, p=[.35, .25, .2, .12, .08])]
                if abs(x) >= 4 or y == 15:
                    for z in range(0, 7):
                        b[x, y, z] = "mdeco" if z == 3 else "mcut" if z in (0, 6) else ["mbrick", "mmoss", "mcrack"][r.choice(3, p=[.72, .16, .12])]
        for x in range(-1, 2):
            for z in range(0, 5):
                b.pop((x, 15, z), None)
        V.build(b, "maze")
        for x, y in ((-55, 70), (55, 70), (-55, 150), (55, 150), (-55, -10)):
            torchlight((x, y, 42), 34000)
        stage.world(.40, (.55, .75, .70))
        lamp((40, -90, 80), (0, 10, 20), 200000, 40, (1, .86, .7))
        lamp((-30, 120, 80), (0, 50, 30), 160000, 40, (1, .45, .30))
        self.mob = mobs.Mob("MinoshroomModel", "entity/minoshroomtaur", 1.5)
        self.axe = H.sword("diamond_minotaur_axe", 1.6, 1.6, True)
        self.caps = []
        m = V.stuff("red_mushroom")
        for y, z in ((-6, 3), (4, 3)):
            for a in (45, -45):
                o = rig.card("cap", m, 16, 16)
                self.caps.append((o, y, z, a))
        self.hit = .16
        self.act = Act(dict(STEVE, at=(13, -4, 0), turn=(-170, 0, 0), chest=(0, 12, 0)),
                       (0, .15, dict(hip=(0, 1, -3), chest=(0, 4, 0), handL=(7, -7, 2), handR=(-7, -7, 1), blade=(.6, -.4, .7), head=(0, -14, 0))),
                       (.17, .16, dict(chest=(12, -34, 10), pelvis=(0, -16, 0), head=(0, 24, 10), handL=(10.5, -3.4, 4.5), handR=(-10.5, -4.0, 3.0), footL=(4.6, -8.5, 5), footR=(-4.0, -4.5, 2.5), blade=(-.7, -.5, .6), mouth=(1.0,), lids=(0, 0), brow=(1.0, -14)), "snap"))
        self.cracks = []
        for k in range(22):
            d = k / 21
            s = r.uniform(4, 8) * (1 - .4 * d)
            o = rig.box("chunk", V.stuff("tf_mazestone" if k % 3 else "tf_cracked_mazestone"), s, s, s, edge=.1)
            self.cracks.append((o, np.array([r.normal(0, 8 + 14 * d), 36 - 34 * d, 0]), self.hit + .10 * d, r.uniform(48, 120), r.uniform(-7, 7, 3), s, r.normal(0, 30)))
        way = lambda q: np.array([q.normal(0, 55), q.normal(-50, 45), q.uniform(30, 120)])
        self.bits = [Bits([V.stuff("tf_mazestone"), V.stuff("tf_mossy_mazestone")], 40, (0, 28, 2), self.hit, way, (1, 3.2), 190, .7, 5)]
        self.booms = [Boom((x, y, 5), self.hit + d, 30, 5, k, (.66, .72, .66), glow=0, long=.42) for k, (x, y, d) in enumerate(((0, 34, 0), (-14, 18, .04), (14, 14, .06), (0, 0, .09)))]

    def pose(self, t):
        p = self.act(t)
        x = max(0, t - .19)
        p["turn"] = p["turn"] + np.array([90 * x, -210 * x, 60 * x])
        return dressed(about(p, (13 - 34 * x, -4 - 112 * x, 17 + 92 * x - 190 * x * x), 15)) if x else dressed(p)

    def at(self, t):
        f = 1 - gather(t, .02, self.hit, 2.2) if t < self.hit else .10 * math.exp(-(t - self.hit) / .08)
        shake = math.sin(60 * t) * 3 * math.exp(-max(0, t - self.hit) / .08) if t > self.hit else 0
        back = dict(cow_torso=(90 - f * 36, 0, 0), left_front_leg=(-54 * f + 6, 0, 0), right_front_leg=(-62 * f, 0, 0), right_arm=(-150 * f - 62 * (1 - f), 0, -11), left_arm=(-20 - 50 * f, 0, 14), head=(18 - 30 * f, 0, shake))
        go = dict(head=(0, -3 * f, 6 * f), body=(0, -3 * f, 6 * f), cow_torso=(0, f, 4 * f), right_arm=(0, -3 * f, 6 * f), left_arm=(0, -3 * f, 6 * f), left_front_leg=(0, -5 * f, f + 1), right_front_leg=(0, -5 * f, f + 1))
        self.mob.lay(home((0, 56 - 6 * (1 - f), 0), 0, 0, 0), back, go)
        for o, y, z, a in self.caps:
            m = self.mob.at["cow_torso"] @ mobs.mc((0, y, 3 + 8), (-math.pi / 2, 0, 0)) @ mobs.mc((0, 0, 0), (math.pi, math.radians(a), 0))
            q = np.eye(4)
            q[:3, :3] = np.array([[1, 0, 0], [0, 0, 1], [0, 1, 0]]).T
            o.matrix_world = fx.Matrix((m @ q).tolist())
        h = self.mob.spot("right_arm", (-1, 9, 0))
        d = unit(self.mob.spot("right_arm", (-1, 9, -5)) - h)
        H.wield(self.axe, h, d, unit(self.mob.spot("right_arm", (-1, 14, 0)) - h), 3.4)
        self.steve(t)
        for o, at, when, v, w, s, side in self.cracks:
            x = t - when
            o.hide_render = x < 0
            if x >= 0:
                o.location = (at[0] + side * x, at[1] - 30 * x, max(-s * .4, -s + v * x - 160 * x * x))
                o.rotation_euler = tuple(w * x)
        for b in self.bits + self.booms:
            b.lay(t)
        k = t / self.long
        camera((-20 + 4 * k, -92 + 6 * k, 10), (1, 20, 36), 100 - 4 * k, roll=5 - 10 * k)


# ---- the naga's yard

class Naga(Take):
    """He runs at her, jumps, turns over above her head, and his sword goes along her back."""
    beats = 2
    sky = dict(top=(38, 30, 92), low=(232, 128, 142), stars=.7)

    def set(self):
        b, r = {}, np.random.default_rng(5)
        for x in range(-12, 13):
            for y in range(-9, 40):
                b[x, y, -1] = "grass" if r.uniform() > .13 else ["nbare", "netch"][r.integers(2)]
        for x in range(-12, 13):
            for z in range(0, 3 + (x % 4 == 0)):
                b[x, 26, z] = "netch" if z % 2 else "nbare"
        for s in (-1, 1):
            for y in range(-6, 26, 6):
                for z in range(0, 6 if (y // 6) % 2 else 3):
                    b[s * 7, y, z] = "npill"
                if (y // 6) % 2:
                    b[s * 7, y, 6] = "netch"
            for y in range(-9, 26):
                for z in range(0, 2 + (y % 5 == 0)):
                    b[s * 10, y, z] = "hedge"
        for k in range(22):
            x, y, h = int(r.integers(-22, 23)), int(r.integers(29, 40)), int(r.integers(11, 17))
            for z in range(h):
                b[x, y, z] = "tlog"
            for i in range(-3, 4):
                for j in range(-3, 4):
                    for z in range(3):
                        if abs(i) + abs(j) + z < 6 and r.uniform() > .15:
                            b.setdefault((x + i, y + j, h + z), "leaves")
        V.build(b, "yard")
        V.cross("grass", "short_grass", [(int(r.integers(-10, 11)) * 16 + 8, int(r.integers(-3, 25)) * 16 + 8, 0) for _ in range(60)] if False else [q for q in [(int(r.integers(-10, 11)) * 16 + 8, int(r.integers(0, 25)) * 16 + 8, 0) for _ in range(70)] if abs(q[0]) > 44])
        sun((.45, .75, .42), 3.2, (1, .62, .50))
        stage.world(.75, (.62, .55, 1.0))
        lamp((-50, -80, 70), (0, 0, 30), 150000, 50, (.8, .85, 1))
        self.head = mobs.Mob("NagaModel", "entity/nagahead_charging", 2.0)
        self.body = [mobs.Mob("NagaModel", "entity/nagasegment", 2.0) for _ in range(12)]
        self.act = Act(dict(STEVE, turn=(176, 0, 0), chest=(0, 10, 0), handL=(7, -5, -5), handR=(-7, -5, -5), blade=(-.5, .5, .7)),
                       (.20, .10, dict(hip=(0, 0, -4.4), chest=(0, 26, 0), handL=(7.5, 3, -9), handR=(-7.5, 3.5, -8), footL=(2.4, -4, 0), footR=(-2.4, 3, 0))),
                       (.30, .16, dict(hip=(0, 0, 0), chest=(0, -10, 0), handR=(-7.5, 1.0, 9.0), handL=(8.5, -5, 4), footL=(2.6, -5.5, 4.0), footR=(-2.6, 4.5, 2.0), blade=(-.2, .7, .7), elbowR=(-1, .1, -.3)), "snap"),
                       (.50, .16, dict(chest=(-12, 34, 0), handR=(-3.0, -10.5, 3.0), blade=(.15, -1, .35), edge=(0, 0, 1), footL=(3.0, -3.0, 6.0), footR=(-3.0, 2.0, 5.0), mouth=(.9,)), "snap"),
                       (.90, .22, dict(chest=(0, 16, 0), footL=(3.6, -5, 0), footR=(-3.6, 5, 0), handR=(-9, 2, -4), blade=(-.7, .5, .3), hip=(0, 0, -3), handL=(8, -5, -3))))
        self.cut = [(.50, 1.02)]
        way = lambda q: np.array([q.normal(0, 40), q.normal(-60, 40), q.uniform(10, 90)])
        self.bits = [Bits([hot()], 14, lambda s, k=k: self.edge(s), .60 + .045 * k, way, (.4, .9), 170, .42, 20 + k, line=2.4) for k in range(8)]
        self.dust = [Boom((x, 60 - 40 * k, 4), .05 + .16 * k, 26, 4, k, (.62, .52, .40), glow=0, long=.45) for k, x in enumerate((-14, 16, -18, 14))]

    def edge(self, s):
        return self.track(s - .02) + np.array([0, 4, 34.0])

    def track(self, s, behind=0.0):
        """Where she is; behind: so much further back along her way."""
        y = 210 - 235 * s - 70 * s * s + behind
        return np.array([13 * math.sin(y / 34.0 + .6) * min(1, abs(y + 30) / 60 + .25), y, 3.5 * (1 + math.sin(y / 21.0))])

    def pose(self, t):
        p = self.act(t)
        run_ = 1 - s01(t, .16, .26)
        y = -58 + 150 * min(t, .30)
        if t < .28:
            q = run({k: v.copy() for k, v in p.items()}, t + .1, 3.3)
            for k in p:
                p[k] = mix(p[k], q[k], run_)
        p["at"] = np.array([2.0, y, 0])
        x = t - .30
        if x > 0:
            f = min(1, x / .72)
            slow = f + .16 * math.sin(2 * math.pi * f) * -1  # he hangs above her for a moment
            z = 17 + 4 * 56 * f * (1 - f) + 0 * slow
            flip = 360 * s01(f, .10, .94)
            p["turn"] = p["turn"] + np.array([0, flip, 0])
            p = about(p, (2 - 6 * f, y + 62 * f, max(z, 14.5)), 17)
        return dressed(p)

    def at(self, t):
        a, b_ = self.track(t), self.track(t, 12)
        d = unit(b_ - a)
        yaw = math.degrees(math.atan2(-d[0], d[1]))
        self.head.lay(home(a + np.array([0, 0, 0]), yaw, 6 + 5 * math.sin(13 * t), 5 * math.sin(9 * t)) @ mobs.home((0, 0, -24 * 2 + 24 * 2 + 8 - 48 + 0)))
        for k, m in enumerate(self.body):
            q, q1, q0 = (self.track(t, 33 * (k + 1) + e) for e in (0, 8, -8))
            d = unit(q1 - q0)
            yaw = math.degrees(math.atan2(-d[0], d[1]))
            m.lay(home(q, yaw, math.degrees(math.asin(d[2])), 0) @ mobs.home((0, 0, 8 - 48)))
        self.steve(t)
        for b in self.bits + self.dust:
            b.lay(t)
        k = s01(t, .1, 1.0)
        camera(mix((22, -120, 13), (30, -118, 26), k), mix((2, 20, 34), (2, 10, 46), k), 116 - 8 * math.sin(math.pi * k), roll=5 - 12 * k)


# ---- the lich's tower

class Lich(Take):
    """His bolt comes, and goes back."""
    sky = dict(top=(6, 4, 14), low=(10, 6, 22))

    def set(self):
        b, r = {}, np.random.default_rng(6)
        for x in range(-7, 8):
            for y in range(-7, 14):
                b[x, y, -1] = ["sbrick", "smoss", "scrack"][r.choice(3, p=[.6, .22, .18])] if (x + y) % 5 else "dark"
                if abs(x) == 7 or y == 13:
                    for z in range(0, 12):
                        b[x, y, z] = "books" if z in (1, 2, 5, 6) and (x + y) % 6 not in (0, 5) else ["sbrick", "smoss", "scrack"][r.choice(3, p=[.6, .22, .18])]
        for x in range(-2, 3):
            for y in range(7, 11):
                b[x, y, 0] = "sbrick" if abs(x) == 2 or y in (7, 10) else "dark"
        for x, y in ((-4, 9), (4, 9)):
            for z in range(0, 9):
                b[x, y, z] = "sbrick" if z % 4 else "dark"
        V.build(b, "tower")
        for x, y, z in ((-64, 119, 24), (64, 119, 24), (-98, 60, 60), (98, 60, 60)):
            torchlight((x, y, z), 26000, (1, .62, .34))
        stage.world(.42, (.52, .42, 1.0))
        lamp((50, -60, 80), (0, 0, 20), 110000, 40, (.85, .80, 1))
        lamp((-60, 100, 100), (0, 20, 20), 190000, 40, (.62, .30, 1))
        self.mob = mobs.Mob("LichModel", "entity/twilightlich64", 1.5)
        self.eyes = mobs.Mob("LichModel", "entity/twilightlich64_eyes", 1.503, glow=3.0, only=("head",))
        self.staff = H.sword("twilight_scepter", 1.5, 1.5, True)
        self.hit, self.back = .23, .45
        self.act = Act(dict(STEVE, at=(9, -20, 0), turn=(170, 0, 0), chest=(38, 8, 0), pelvis=(16, 4, 0), head=(-26, -8, 0), handR=(-7.0, 5.0, 1.0), blade=(-.8, .5, .4), edge=(1, 0, 0), elbowR=(-1, .4, -.2), handL=(7, -7, -1), hip=(0, 1, -2.6)),
                       (.10, .16, dict(chest=(-44, 10, 0), pelvis=(-20, 8, 0), head=(30, -8, 0), handR=(3.0, -10.4, -1.5), elbowR=(-1, -.3, -.5), blade=(.95, -.55, .10), edge=(0, 0, 1), handL=(10, 3.0, -3), hip=(1, -2, -3.4), mouth=(.9,)), "hit"),
                       (.27, .3, dict(chest=(-52, 12, 0), handR=(5.0, -8.6, -2.5), blade=(.9, .5, -.1))), alive=.5)
        self.cut = [(.12, .34)]
        self.orb, self.halo = Card(ink("particle/twilight_orb", 5.0, (1.5, 1.0, 1.6), mod=True)), Card(ink("particle/flash", 2.6, (.72, .35, 1.0)))
        self.more = [Card(ink("particle/twilight_orb_swirl", 3.5, (1.3, .8, 1.5), mod=True)) for _ in range(9)]
        self.lamp = fx.glow_lamp("bolt", (.66, .32, 1.0), 6)
        way = lambda q: np.array([q.normal(0, 60), q.normal(30, 50), q.normal(20, 55)])
        self.bits = [Bits([hot("violet", (196, 110, 255), 6), hot("w", (250, 235, 255), 7)], 44, self.fly(self.hit), self.hit, way, (.3, .7), 60, .34, 8, line=2.8, drag=1.5, floor=-99),
                     Bits([hot("violet", (196, 110, 255), 6)], 50, self.fly(self.back), self.back, way, (.6, 1.4), 80, .5, 9, line=1.6, drag=1.0, floor=-99)]
        self.boom = Boom(self.fly(self.back) + [0, -8, 0], self.back, 44, 9, 4, (.80, .42, 1.25), watts=900000, glow=1.25)

    def fly(self, t):
        a, m, b = np.array([-2, 122, 64.0]), np.array([3, -31, 27.0]), np.array([0, 124, 52.0])
        return mix(a, m, gather(t, -.03, self.hit, 1.25)) if t < self.hit else mix(m, b, out(t, self.hit, self.back, 1.25))

    def at(self, t):
        self.steve(t)
        x = max(0, t - self.back)
        cast = math.exp(-t / .10)
        m = home((0, 132 + 40 * out(x, 0, .25, 2), 30 + 2.5 * math.sin(5 * t)), 0, -34 * out(x, 0, .14), 12 * out(x, 0, .2))
        k = dict(right_arm=(-88 - 34 * cast + 40 * out(x, 0, .1), -8, 0), left_arm=(-172 + 14 * math.sin(7 * t), 0, 26), head=(12 - 40 * out(x, 0, .1), 6, 0), cloak=(12 + 30 * out(x, 0, .2) + 5 * math.sin(8 * t), 0, 0), right_leg=(12, 0, 0), left_leg=(20, 0, 0))
        self.mob.lay(m, k)
        self.eyes.lay(m, k)
        h = self.mob.spot("right_arm", (0, 9.5, 0))
        d = unit(self.mob.spot("right_arm", (0, 9.5, -5)) - h)
        H.wield(self.staff, h, unit(d + np.array([0, -.5, 0])), unit(self.mob.spot("right_arm", (0, 14, 0)) - h), 4.0)
        q = self.fly(t)
        on = t < self.back
        s = 1 + .35 * math.exp(-((t - self.hit) / .03) ** 2)
        self.orb.show(q, 13 * s if on else 0, roll=900 * t)
        self.halo.show(q, 27 * s if on else 0, near=-3)
        for i, c in enumerate(self.more):
            a = t - .012 * (i + 1)
            fwd = (a < self.hit) == (t < self.hit)
            c.show(self.fly(a) + 1.5 * np.array([math.sin(40 * a), 0, math.cos(37 * a)]), (11 - i) * .9 if on and fwd and a > -.03 else 0, roll=700 * a + 40 * i)
        self.lamp.location, self.lamp.data.energy = q, 70000 * s if on else 0
        for b in self.bits + [self.boom]:
            b.lay(t)
        k = t / self.long
        camera(mix((-24, -92, 20), (-18, -86, 18), k), mix((3, 40, 40), (2, 46, 41), k), 100 - 8 * k, roll=6 - 9 * k)


# ---- the knights' hall

class Knights(Take):
    """Three of them at once. He turns once around himself."""
    sky = dict(top=(4, 8, 6), low=(8, 14, 10))

    def set(self):
        b, r = {}, np.random.default_rng(9)
        for x in range(-9, 10):
            for y in range(-7, 14):
                b[x, y, -1] = "ufloor" if (x + y) % 2 else ["under", "umoss", "ucrack"][r.choice(3, p=[.6, .25, .15])]
                if abs(x) >= 8 or y >= 12:
                    for z in range(0, 10):
                        b[x, y, z] = ["under", "umoss", "ucrack"][r.choice(3, p=[.6, .25, .15])]
        for x in (-5, 5):
            for y in (2, 8):
                for z in range(0, 10):
                    b[x, y, z] = "under" if z % 3 else "ufloor"
        V.build(b, "hall")
        for x, y in ((-80, 24), (80, 24), (-60, 185), (60, 185)):
            torchlight((x, y, 30), 40000, (.45, 1, .40))
        stage.world(.38, (.50, .85, .62))
        lamp((-40, -70, 90), (0, 0, 20), 170000, 40, (1, .92, .78))
        lamp((50, 90, 90), (0, 0, 24), 200000, 30, (.40, 1, .48))
        plate = "entity/equipment/humanoid/phantom"
        self.mobs = []
        for k in range(3):
            m = mobs.Mob("KnightPhantomModel", "entity/phantomskeleton", 1.25, glow=.10)
            helm = mobs.Mob("KnightPhantomModel", plate, 1.25 * 1.08, method="createTrophy", only=("helmet", "right_horn_1", "right_horn_2", "left_horn_1", "left_horn_2"))
            mail = mobs.Mob("KnightPhantomModel", plate, 1.25, only=("body", "right_arm", "left_arm"),
                            other=dict(body=[((16, 16), (-4, 0, -2), (8, 12, 4), .9, False)], right_arm=[((40, 16), (-3, -2, -2), (4, 12, 4), .6, False)], left_arm=[((40, 16), (-1, -2, -2), (4, 12, 4), .6, True)]))
            self.mobs.append((m, helm, mail, H.sword("knightmetal_sword", 1.25, 1.2, True)))
        self.where = [(-104, .235), (166, .27), (88, .31)]  # from where each comes, and when it is hit
        self.act = Act(dict(STEVE, at=(0, 0, 0), turn=(-60, 0, 0), chest=(46, 14, 0), pelvis=(18, 6, 0), head=(-20, -6, 0), handR=(-6.5, 5.5, -3.0), blade=(-.9, .35, .1), edge=(0, 0, 1), handL=(6, -7, -2), hip=(0, 0, -4.6), footL=(5, -6, 0), footR=(-5, 5, 0)),
                       (.13, .11, dict(chest=(-30, 8, 0), pelvis=(-8, 4, 0), head=(16, -4, 0), handR=(-9.6, -5.4, -2.0), blade=(-.9, -.55, .06), hip=(0, 0, -3.8), handL=(9, 4, -3), mouth=(.8,)), "hit"),
                       (.13, .27, dict(turn=(430, 0, 0)), "even"), (.40, .14, dict(turn=(452, 0, 0), chest=(-40, 14, 0), handR=(-7.5, 3, -5), blade=(-.8, .7, -.1), hip=(0, 0, -5.0)), "snap"), alive=.4)
        self.cut = [(.16, .46)]
        way = lambda a: (lambda q: np.array([math.sin(math.radians(a)) * 90, -math.cos(math.radians(a)) * 90, 20]) * q.uniform(.4, 1.3) + q.normal(0, 26, 3))
        self.bits = [Bits([hot("green", (190, 255, 150), 5), hot("w", (245, 255, 235), 7)], 26, self.place(a, w)[0] * .72 + np.array([0, 0, 24]), w, way(a), (.4, 1.0), 130, .4, 30 + k, line=2.8, drag=1.0) for k, (a, w) in enumerate(self.where)]
        self.flash = [Card(ink("particle/flash", 5.0, (.85, 1, .75))) for _ in self.where]
        self.puffs = [Boom((0, 0, 3), .15, 40, 6, 3, (.45, .48, .38), glow=0, long=.4, spread=.7)]

    def place(self, a, w, t=None):
        d = np.array([math.sin(math.radians(a)), -math.cos(math.radians(a)), 0])
        t = w if t is None else t
        far = 27 + 118 * (1 - s01(t, w - .34, w)) if t < w else 27 + 150 * (t - w) * (1 - .6 * (t - w))
        high = 16 * (1 - s01(t, w - .3, w)) + 3 if t < w else 3 + 60 * (t - w)
        return d * far + np.array([0, 0, high]), d

    def at(self, t):
        self.steve(t)
        for k, ((m, helm, mail, blade), (a, w)) in enumerate(zip(self.mobs, self.where)):
            q, d = self.place(a, w, t)
            yaw = a + 180
            x = max(0, t - w)
            base = home(q, yaw + 160 * x * (-1) ** k, 24 - 330 * x, 90 * x * (-1) ** k)
            up = 1 - gather(t, w - .20, w, 2)
            r = dict(right_arm=(-178 * up - 62 * (1 - up) - 60 * out(x, 0, .1), 0, -6), left_arm=(-50 - 60 * out(x, 0, .1), 0, 10), right_leg=(28, 0, 0), left_leg=(36, 0, 0), head=(8, 0, 0))
            for e in (m, mail):
                e.lay(base, {n: v for n, v in r.items()})
            f = m.at["head"] @ mobs.mc((0, 4 / 1.08 * 1.0, 0)) @ np.diag([1.08, 1.08, 1.08, 1])
            for n, o in helm.ob.items():
                chain, u = [], n
                while u:
                    chain.append(u)
                    u = helm.parts[u][0]
                g = f.copy()
                for u in chain[::-1]:
                    g = g @ mobs.mc(helm.parts[u][2], helm.parts[u][3])
                back = np.eye(4)
                back[:3, :3] = mobs.C[:3, :3].T
                o.matrix_world = fx.Matrix((g @ back).tolist())
            h = m.spot("right_arm", (0, 9.4, 0))
            H.wield(blade, h, unit(m.spot("right_arm", (0, 9.4, -5)) - h + (m.spot("right_arm", (0, 12, 0)) - h) * .5), unit(m.spot("right_arm", (0, 14, 0)) - h), 5.4)
            self.flash[k].show(self.place(a, w)[0] * .75 + np.array([0, 0, 24]), 26 * math.exp(-x / .04) if t >= w else 0, near=12, roll=30 * k)
        for b in self.bits + self.puffs:
            b.lay(t)
        k = t / self.long
        a = math.radians(24 - 34 * k)
        camera((92 * math.sin(a), -92 * math.cos(a), 48 - 8 * k), (0, 6, 22), 92 - 14 * s01(t, 0, .3), roll=-7 + 12 * k)


# ---- the yeti's cave

class Yeti(Take):
    """He is thrown at us."""
    sky = dict(top=(120, 170, 215), low=(190, 225, 245))

    def set(self):
        b, r = {}, np.random.default_rng(12)
        for x in range(-13, 14):
            for y in range(-9, 18):
                b[x, y, -1] = "snow" if r.uniform() > .22 else "packed"
                wall = abs(x) + max(0, y - 10) * .7 + r.uniform(-.8, .8)
                if wall > 10 or y == 17:
                    for z in range(0, 14):
                        b[x, y, z] = ["packed", "blue", "snow"][r.choice(3, p=[.6, .22, .18])]
        V.build(b, "cave")
        ice = V.stuff("packed_ice")
        for k in range(26):  # what hangs from above
            x, y, s, h = r.uniform(-120, 120), r.uniform(30, 210), r.uniform(3, 8), r.uniform(26, 80)
            o = rig.still("icicle", ice, (1, 1, 1, 1), [(0, .3, .3, .05), (h, s, s, .05)])
            o.location = (x, y, 175 - h - abs(x) * .3)
        stage.world(.55, (.55, .75, 1.0))
        lamp((60, -90, 120), (0, 30, 50), 150000, 60, (1, .97, .92))
        lamp((-90, 120, 160), (0, 50, 60), 900000, 60, (.45, .72, 1))
        self.mob = mobs.Mob("AlphaYetiModel", "entity/yetialpha", 1.0)
        self.go = .17
        self.act = Act(dict(turn=(0, 0, 0), chest=(0, -20, 0), pelvis=(0, -8, 0), handL=(10, 0, 5), handR=(-10, 1, 5), footL=(4, 5, 3), footR=(-4, 6, 1), blade=(-1, .2, .5), mouth=(.8,), lids=(0, 0), brow=(1.0, -14), head=(10, -10, 0)),
                       (self.go, .16, dict(chest=(-10, 20, 12), pelvis=(8, 10, 0), handL=(10.5, -6, 4), handR=(-10.5, -4, 6), footL=(5, 5, 6), footR=(-3.5, 9, 3), mouth=(1.0,), head=(0, -34, 0)), "snap"),
                       (self.go + .15, .2, dict(handL=(11, 2, 1), handR=(-10, -7, 1), footL=(3, 9, 2), footR=(-4.5, 4, 7), chest=(14, 10, -10)), "soft"))
        way = lambda q: np.array([q.normal(0, 50), q.normal(-110, 60), q.normal(5, 40)])
        self.bits = [Bits([V.stuff("snow")], 60, (0, 0, 110), self.go, way, (.8, 2.8), 110, .7, 3)]
        self.flakes = [(Card(ink("particle/snow_0", .9, mod=True)), r.uniform(-60, 60), r.uniform(-70, 120), r.uniform(0, 150), r.uniform(1.6, 3.4), r.uniform(0, 6)) for _ in range(70)]

    def middle(self, t):
        x = max(0, t - self.go)
        a = np.array([0, 28 - 8 * s01(t, 0, self.go), 112 + 10 * math.sin(math.pi * min(1, t / self.go) * .5)])
        return a + np.array([26 * x, -330 * x + 40 * x * x, -170 * x - 230 * x * x])

    def pose(self, t):
        p = self.act(t)
        x = max(0, t - self.go)
        p["turn"] = np.array([0 + 120 * x, 74 - 10 * s01(t, 0, self.go) + 300 * x, 20 * math.sin(9 * t) + 170 * x])
        return dressed(about(p, self.middle(t), 15))

    def at(self, t):
        g = self.go
        f = gather(t, .05, g + .03, 2.0)
        back = 1 - s01(t, 0, .07)
        arm = -176 - 12 * back + 108 * f
        self.mob.lay(home((0, 44 - 10 * f, 0), 0, -9 + 22 * f + 2 * back, 3 * math.sin(8 * t)), dict(right_arm=(arm, 10, 24 * (1 - f)), left_arm=(arm, -10, -24 * (1 - f)), right_leg=(-26 * f, 0, 0), left_leg=(24 * f, 0, 0)))
        self.steve(t)
        for b in self.bits:
            b.lay(t)
        for c, x, y, z, s, a in self.flakes:
            c.show((x + 6 * math.sin(3 * t + a) + 40 * t, y - 40 * t, (z - 60 * t) % 150), s, roll=60 * a + 90 * t)
        k = t / self.long
        camera((-10 + 4 * k, -112 + 6 * k, 22), mix((0, 20, 72), (0, 10, 64), s01(t, g, .5)), 164 - 14 * k, roll=-5 + 8 * k + (3 * math.sin(50 * (t - g)) * math.exp(-(t - g) / .08) if t > g else 0))


# ---- the queen's palace

class Queen(Take):
    """Her breath of ice, and his shield in it."""
    sky = dict(top=(30, 60, 120), low=(150, 120, 220))

    def set(self):
        b, r = {}, np.random.default_rng(15)
        for x in range(-9, 10):
            for y in range(-8, 20):
                n = int(7.5 + 7.4 * math.sin(x * .45 + y * .30))
                V.KIND.setdefault(f"aur{n}", (f"tf_aurora_block_{n}",) * 3)
                b[x, y, -1] = f"aur{n}"
                if abs(x) >= 8 or y == 19:
                    for z in range(0, 13):
                        n = int(7.5 + 7.4 * math.sin(z * .55 + (x + y) * .28))
                        V.KIND.setdefault(f"aur{n}", (f"tf_aurora_block_{n}",) * 3)
                        b[x, y, z] = f"aur{n}"
        for x in (-5, 5):
            for y in range(-2, 19, 5):
                for z in range(0, 13):
                    b[x, y, z] = "apill"
        for x in range(-2, 3):
            for y in range(13, 17):
                b[x, y, 0] = "apill"
        V.build(b, "palace")
        stage.world(.62, (.70, .78, 1.0))
        lamp((60, -60, 100), (0, 0, 20), 170000, 50, (1, .95, 1))
        lamp((-60, 150, 120), (0, 60, 30), 480000, 60, (.50, .75, 1))
        self.mob = mobs.Mob("SnowQueenModel", "entity/snowqueen", 1.6)
        self.shield = H.shield(TEX)
        self.act = Act(dict(STEVE, at=(3, -14, 0), turn=(174, 0, 0), chest=(20, 26, 0), pelvis=(8, 14, 0), head=(-10, -12, 0), hip=(0, -1, -4.6), handL=(2.0, -9.6, -2.0), elbowL=(1, .2, -.5), handR=(-8.5, 5.0, -7.0), blade=(-.55, .8, .3), footL=(3.6, -7.6, 0), footR=(-4.0, 7.6, 0), lids=(.4, .25)),
                       (.07, .5, dict(at=(3, -27, 0)), "even"), (.30, .22, dict(chest=(24, 32, 0), hip=(0, -2, -4.0), head=(-14, -16, 0), mouth=(.7,))), alive=2.2)
        shard, white = rig.paint("shard", np.array([[[170, 226, 255.0]]]), .2, .6, glow=.9), rig.paint("white ice", np.array([[[238, 250, 255.0]]]), .3, .5, glow=1.4)
        q = np.random.default_rng(2)
        self.shards = []
        for k in range(120):
            s = q.uniform(.7, 2.4)
            self.shards.append((rig.box("shard", white if k % 3 else shard, s, s, s * q.uniform(1.5, 4), edge=.05), q.uniform(0, 1), q.uniform(0, 2 * math.pi), q.uniform(.1, 1) ** .6, q.uniform(.7, 1.3)))
        self.cards = [(Card(ink("particle/snow_0", 2.2, mod=True), ink("particle/snow_1", 2.2, mod=True)), q.uniform(0, 1), q.uniform(0, 2 * math.pi), q.uniform(0, 1), q.uniform(4, 9)) for _ in range(70)]
        self.puffs = [(Card(*fx.boom_inks(1.0, (.72, .92, 1.25))), k / 16, q.uniform(0, 6.3)) for k in range(16)]
        self.lamp = fx.glow_lamp("ice", (.55, .85, 1.0), 8)

    def at(self, t):
        self.steve(t)
        w = self.who
        at, way = w.hands[0]
        front = at + w.whole @ np.array([-1.5, -2.6, 1.0])
        H.bear(self.shield, front, w.whole @ unit(np.array([-.05, -1, .22])))
        self.mob.lay(home((0, 196, 22 + 3 * math.sin(4 * t)), 0, 8, 0), dict(right_arm=(-94 + 5 * math.sin(20 * t), -14, 0), left_arm=(-94 + 5 * math.sin(20 * t + 1), 14, 0), head=(6, 0, 0)))
        a, b = np.array([0, 180, 62.0]), front + np.array([0, 3, 0])
        d = unit(b - a)
        s1 = unit(np.cross(d, [0, 0, 1]))
        s2 = np.cross(s1, d)
        burst = out(t, -.05, .08)

        def path(f, ang, wide):
            """Along the breath to the shield, and past it on all sides."""
            if f < .72:
                g = f / .72
                return a + (b - a) * g + (s1 * math.cos(ang) + s2 * math.sin(ang)) * wide * (2 + 7 * g), d
            g = (f - .72) / .28
            e = s1 * math.cos(ang) + s2 * math.sin(ang)
            e = e + np.array([0, 0, .15])
            v = unit(e * 1.0 + d * (.35 + .8 * g))
            return b + e * (6 * wide + 30 * g) + d * (4 * g + 26 * g * g), v
        for o, f, ang, wide, sp in self.shards:
            g = (f + t * 2.6 * sp) % 1
            p, v = path(g, ang + 2 * t, wide)
            o.hide_render = bool(p[2] < 0 or g > burst * 1.2)
            m = np.eye(4)
            x = unit(np.cross(v, [.2, .1, 1]))
            k = 1 - .8 * max(0, g - .72) / .28
            m[:3, :3], m[:3, 3] = np.stack([x, np.cross(v, x), v], 1) * k, p
            o.matrix_world = fx.Matrix(m.tolist())
        for c, f, ang, wide, s in self.cards:
            g = (f + t * 2.3) % 1
            c.show(path(g, ang, wide)[0], s * (.6 + .7 * g), k=int(ang * 7) % 2, roll=200 * t + 57 * ang)
        for c, f, ang in self.puffs:
            g = (f + t * 3.0) % 1
            p = b + (s1 * math.cos(ang) + s2 * math.sin(ang)) * (4 + 20 * g) + d * 9 * g
            c.show(p, 9 + 13 * g, k=g * 16, roll=60 * ang)
        self.lamp.location, self.lamp.data.energy = b + np.array([0, 12, 4]), 60000 + 16000 * math.sin(70 * t)
        k = t / self.long
        camera(mix((-46, -72, 15), (-38, -84, 13), k), mix((2, 20, 26), (2, 10, 25), k), 74 - 6 * k, roll=7 - 9 * k)


# ---- the ur-ghast

class Ghast(Take):
    """He runs for his life over the roof of the tower."""
    beats = 2
    sky = dict(top=(30, 4, 12), low=(190, 42, 34), stars=.5)

    def set(self):
        b, r = {}, np.random.default_rng(18)
        for x in range(-9, 10):
            for y in range(-24, 22):
                b[x, y, -1] = "tcase" if (x % 6 == 0 or y % 6 == 0) else "tower"
            for y in (21,):
                b[x, y, 0] = "tcase"
        for s in (-9, 9):
            for y in range(-24, 22):
                b[s, y, 0] = "tcase"
                if y % 6 == 0:
                    for z in range(1, 4):
                        b[s, y, z] = "tower"
                    b[s, y, 4] = "tcase"
        V.build(b, "roof")
        sun((-.5, -.55, .62), 1.7, (1, .80, .70))
        stage.world(.55, (1, .45, .42))
        lamp((0, 260, 60), (0, 0, 20), 1500000, 80, (1, .25, .14))
        self.mob = mobs.Mob("UrGhastModel", "entity/towerboss_fire", 8.5)
        self.falls = [(.06, -30, 10), (.30, 27, -34), (.60, -26, -66), (.90, 24, -104), (1.06, 0, -100)]
        fire = ink("item/fire_charge", 3.2, (1.2, 1.0, .9))
        self.balls = [(Card(fire), Card(ink("particle/flash", 2.6, (1, .42, .14))), [Card(ink("particle/flame", 3.0)) for _ in range(7)]) for _ in self.falls]
        way = lambda q: np.array([q.normal(0, 60), q.normal(0, 50), q.uniform(40, 130)])
        self.booms = [Boom((x, y, 10), w, 52 if k < 4 else 80, 9, 40 + k, (1.15, .58, .24), watts=1100000, glow=1.25, long=.40) for k, (w, x, y) in enumerate(self.falls)]
        self.bits = [Bits([V.stuff("tf_towerwood"), hot("ember", (255, 130, 40), 4)], 26, (x, y, 2), w, way, (1, 4), 170, .8, 60 + k) for k, (w, x, y) in enumerate(self.falls)]
        self.act = Act(dict(turn=(0, 0, 0), lids=(.02, 0), brow=(.8, -14), mouth=(.7,), blade=(-.7, .3, .8), head=(0, -6, 0)),
                       (.30, .16, dict(head=(46, -8, 0), look=(.6, .3))), (.54, .16, dict(head=(0, -8, 0), look=(0, 0))),
                       (1.02, .16, dict(chest=(0, -16, 0), pelvis=(0, -8, 0), handL=(9.5, -6, 6), handR=(-9.5, -5, 6), footL=(3.0, 5, 3), footR=(-3.0, 8, 5), mouth=(1.0,), head=(0, -20, 0)), "snap"))

    def pose(self, t):
        p = self.act(t)
        x = 7 * math.sin(4.6 * t + .4)
        y = 8 - 108 * t
        k = 1 - s01(t, 1.02, 1.12)
        q = run({n: v.copy() for n, v in p.items()}, t, 3.5, 1.05)
        for n in p:
            p[n] = mix(p[n], q[n], k)
        p["at"] = np.array([x, y, 0])
        p["turn"] = np.array([-16 * math.cos(4.6 * t + .4), 0, 9 * math.cos(4.6 * t + .4)])
        d = max(0, t - 1.05)
        if d:
            p["turn"] = p["turn"] + np.array([0, 260 * d, 0])
            p = about(p, (x, y - 80 * d, 17 + 110 * d - 100 * d * d), 17)
        return dressed(p)

    def at(self, t):
        self.steve(t)
        cam = np.array([4, -56 - 100 * t, 12.0])
        turns = {}
        for i in range(9):
            u = (t * 20 + i * 9) / 2
            turns[f"tentacle_{i}"] = (12 + 18 * math.cos(u * .5), 22 * math.sin(u * .4), math.degrees(self.mob.parts[f"tentacle_{i}"][3][2]))
            for n, (a, c) in enumerate(((.67, 16), (.8, 20), (.95, 24)), 1):
                turns[f"tentacle_{i}_{n}"] = (6 + c * math.cos(u * a + i), 0, 0)
        self.mob.lay(home((0, 205 - 92 * t, 46 + 6 * math.sin(3 * t)), 0, 10 + 4 * math.sin(4 * t), 0), turns)
        for (w, x, y), (ball, halo, tail) in zip(self.falls, self.balls):
            a, b = np.array([x * .2, 150 - 92 * w, 130.0]), np.array([x, y, 6.0])
            f = (t - (w - .34)) / .34
            on = 0 < f < 1
            q = mix(a, b, max(0, min(1, f)))
            ball.show(q, 22 if on else 0, roll=500 * t)
            halo.show(q, 74 if on else 0, near=-5)
            for i, c in enumerate(tail):
                g = f - .05 * (i + 1)
                c.show(mix(a, b, max(0, g)), (17 - 1.8 * i) if on and g > 0 else 0, roll=60 * i)
        for b in self.booms + self.bits:
            b.lay(t)
        j = sum(math.exp(-(t - w) / .09) * math.sin(55 * (t - w)) for w, *_ in self.falls if t > w)
        camera(cam + np.array([0, 0, .8 * j]), (0, -10 - 100 * t, 40), 90, roll=4 * math.sin(3.5 * t) + 2.4 * j)


# ---- the hydra

class Hydra(Take):
    """Three heads of fire. He jumps into the middle."""
    beats = 3
    sky = dict(top=(52, 22, 34), low=(255, 128, 44))

    def set(self):
        b, r = {}, np.random.default_rng(21)
        for x in range(-24, 25):
            for y in range(-14, 34):
                h = int(max(0, (abs(x) - 11) * .5 + (y - 22) * .4 + r.uniform(-1, 1)))
                for z in range(max(0, h - 1), h + 1):
                    b[x, y, z - 1] = ["pod", "mud", "mstone", "dirt"][r.choice(4, p=[.35, .35, .15, .15])] if r.uniform() > .07 else "magma"
        for k in range(12):
            x, y, h = int(r.choice([-1, 1]) * r.integers(12, 22)), int(r.integers(4, 32)), int(r.integers(7, 14))
            for z in range(h):
                b[x, y, z + 1] = "tlog"
        V.build(b, "swamp")
        self.fires = [(Card(ink("particle/flame", 2.6)), r.uniform(-120, 120), r.uniform(-20, 260), r.uniform(6, 13), r.uniform(0, 1)) for _ in range(34)]
        sun((.35, .80, .30), 2.6, (1, .50, .22))
        stage.world(.60, (.85, .55, .55))
        lamp((-60, -120, 90), (0, 0, 40), 420000, 60, (1, .80, .62))
        self.key = lamp((40, -20, 60), (0, 60, 90), 260000, 40, (1, .72, .5))
        skip = [f"{a}_{n}" for a in ("head", "jaw", "frill") for n in "123"] + [f"neck_{a}{c}" for a in "123" for c in "abc"]
        self.body = mobs.Mob("HydraModel", "entity/hydra4", 1.0, leave=skip)
        self.heads = [mobs.Mob("HydraHeadModel", "entity/hydra4", 1.0) for _ in range(3)]
        self.necks = [[mobs.Mob("HydraNeckModel", "entity/hydra4", 1.0) for _ in range(6)] for _ in range(3)]
        flame, puff = ink("particle/flame", 3.4), fx.boom_inks(1.35, (1.2, .55, .18))
        q = np.random.default_rng(4)
        self.breath = [[(Card(*(puff if k % 3 else [flame])), q.uniform(0, 1), q.normal(0, 1, 3), k % 3) for k in range(46)] for _ in range(3)]
        self.glow = [fx.glow_lamp("mouth", (1, .42, .12), 10) for _ in range(3)]
        self.land, self.leap, self.up, self.end = .66, .80, 1.207, 1.72
        self.act = Act(dict(STEVE, turn=(180, 0, 0), chest=(-10, 6, 0), handR=(-8.6, 1, -8.6), blade=(-.5, -.5, -.7), handL=(7, -2, -9.5), hip=(0, 0, -1.4), footL=(3.4, -3, 0), footR=(-3.4, 3, 0), head=(0, -24, 0), pelvis=(0, 0, 0)),
                       (.06, .26, dict(blade=(-.7, .2, .8), handR=(-9, -2, -4.6), handL=(8, -5, -5), chest=(-12, 14, 0), hip=(0, 0, -3))),
                       (self.leap - .12, .10, dict(hip=(0, 0, -5.2), chest=(0, 30, 0), handL=(7.5, 3.5, -8), handR=(-7.5, 4, -8), footL=(2.4, -4, 0), footR=(-2.4, 4, 0))),
                       (self.leap, .20, dict(hip=(0, 0, 0), chest=(0, -20, 0), pelvis=(0, -8, 0), handR=(-3.4, -.5, 10.6), handL=(3.0, -1.2, 10.4), elbowR=(-1, -.2, .1), elbowL=(1, -.2, .1), blade=(.1, .85, .5), edge=(0, -1, 0), footL=(2.6, -6.5, 5.5), footR=(-2.6, 6.5, 3.0), head=(0, -4, 0), mouth=(.7,)), "snap"),
                       (self.up + .06, .30, dict(chest=(0, -30, 0), pelvis=(0, -14, 0), blade=(.1, 1, .0), footL=(2.8, -4, 6.5), footR=(-2.8, 8.5, 5.0), mouth=(1.0,), brow=(-.7, 24))),
                       (self.end - .17, .17, dict(chest=(0, 44, 0), pelvis=(0, 16, 0), handR=(-2.2, -11, -2.0), handL=(2.4, -11, -2.4), blade=(0, -1, -.35), edge=(0, 0, -1), elbowR=(-1, .3, -.4), elbowL=(1, .3, -.4), footL=(2.8, 2, 3), footR=(-2.8, 5, 1.5)), "hit"))
        self.cut = [(self.end - .15, 9)]
        way = lambda q: np.array([q.normal(0, 70), q.normal(-50, 60), q.uniform(20, 120)])
        self.bits = [Bits([V.stuff("mud"), V.stuff("mossy_cobblestone")], 46, (0, 22, 2), self.land, way, (1.5, 6), 190, .9, 4)]
        self.booms = [Boom((x, y, 8), self.land, 44, 6, 70 + k, (.40, .31, .24), glow=0, long=.5) for k, (x, y) in enumerate(((-18, 22), (18, 26), (0, 10)))]
        self.last = Card(ink("particle/flash", 7.0, (1, .92, .74)))

    def pose(self, t):
        p = self.act(t)
        go = s01(t, .26, .40) * (1 - s01(t, self.leap - .16, self.leap - .10))
        q = run({n: v.copy() for n, v in p.items()}, t, 3.4, 1.05)
        for n in p:
            p[n] = mix(p[n], q[n], go)
        y = -78 + 118 * gather(t, .26, self.leap, 1.25)
        x = max(0, t - self.leap)
        p["at"] = np.array([0, y, 0])
        if x:
            f = x / (self.end - self.leap)
            f = f + .11 * math.sin(2 * math.pi * f)  # quick away from the ground, then he hangs in the air
            p["turn"] = p["turn"] + np.array([0, -14 * math.sin(math.pi * min(1, f)) + 24 * gather(f, .7, 1.1, 2), 0])
            p = about(p, (0, y + 52 * f, 17 + 118 * out(f, 0, 1.05, 1.9)), 17)
        return dressed(p)

    def head_at(self, k, t):
        """Where each head is, where it looks (yaw, pitch), how far its mouth is open."""
        s = (-1, 0, 1)[k]
        w = lambda f, q: math.sin(f * t + q + k * 2.1)
        a = np.array([s * 74 + 5 * w(3.1, 0), 118 - 6 * abs(s) + 5 * w(2.3, 1), 146 - 22 * abs(s) + 6 * w(2.7, 2)])
        yaw, pitch, mouth = -s * 14 + 5 * w(2.2, 1), 14 + 4 * w(3.3, 0), .28 + .12 * w(5, 0)
        roar = math.sin(math.pi * min(1, max(0, (t - .02 - .05 * k) / .42)))
        a = a + np.array([0, 10, 16]) * roar
        pitch, mouth = pitch - 20 * roar, mouth + .95 * roar
        if k == 0:  # this one bites where he was
            g = gather(t, .44, self.land, 2.6)
            back = s01(t, self.land + .22, self.land + .7)
            d = g * (1 - back)
            a = mix(a, (-15, 34, 24), d)
            yaw, pitch, mouth = yaw * (1 - d) - 6 * d, pitch * (1 - d) + 32 * d, mouth * (1 - d) + d * (.95 if t < self.land - .02 else .05)
        if k == 1:  # and this one waits for him, its mouth open
            g = s01(t, .82, 1.15)
            a, pitch, mouth = mix(a, (0, 150, 128), g), pitch * (1 - g) + 2 * g, mouth * (1 - g) + 1.15 * g
        return a, yaw, pitch, mouth

    def at(self, t):
        self.steve(t)
        base = np.array([0, 205, 0.0])
        self.body.lay(home(base, 0, 0, 0), dict(tail_1=(0, 6 * math.sin(3 * t), 0)))
        for k in range(3):
            a, yaw, pitch, mouth = self.head_at(k, t)
            m = home(a, yaw, pitch, 5 * math.sin(3.4 * t + k)) @ home((0, 0, -24))
            self.heads[k].lay(m, dict(head=(-15 * mouth, 0, 0), jaw=(60 * mouth, 0, 0)))
            root = base + np.array([(-1, 0, 1)[k] * 34, -8, 74.0])
            r = turn(yaw, pitch, 0)
            e = a + r @ np.array([0, 20, 0])
            c1, c2 = root + np.array([(-1, 0, 1)[k] * 16, -6, 58]), e + r @ np.array([0, 54, 14])
            for i, n in enumerate(self.necks[k]):
                f = (i + .4) / len(self.necks[k])
                g = 1 - f
                q = g ** 3 * root + 3 * g * g * f * c1 + 3 * g * f * f * c2 + f ** 3 * e
                d = unit(3 * g * g * (c1 - root) + 6 * g * f * (c2 - c1) + 3 * f * f * (e - c2))
                yw, pt = math.degrees(math.atan2(d[0], -d[1])), -math.degrees(math.asin(np.clip(d[2], -1, 1)))
                n.lay(home(q, yw, pt, 0) @ home((0, 0, -16)))
            # fire
            blow = (0 if k == 0 else 1) * s01(t, .14 + .1 * k, .26 + .1 * k) * (1 - s01(t, .60, .72)) if k != 1 else s01(t, .12, .24) * (1 - s01(t, .46, .56)) + .55 * s01(t, 1.0, 1.25)
            j = turn(yaw, pitch + 8, 0)
            hot_ = a + j @ np.array([0, -30, -4])
            for c, f, d, kind in self.breath[k]:
                g = (f + 2.4 * t) % 1
                far = (150 if t < .9 else 34) * g
                c.show(hot_ + j @ np.array([d[0] * (3 + .11 * far), -far, d[2] * (3 + .10 * far) - .03 * far]), blow * ((12 if kind else 8) + .18 * far) * (1 - .3 * g), k=g * 13, roll=60 * d[1] + 200 * t)
            self.glow[k].location, self.glow[k].data.energy = hot_ + j @ np.array([0, -8, 0]), 30000 + 500000 * blow * (.85 + .15 * math.sin(60 * t))
        for c, x, y, s, q in self.fires:
            g = (q + 1.4 * t) % 1
            c.show((x + 5 * math.sin(6 * t + q * 9), y, 4 + 60 * g), s * (1 - g) if abs(x) > 26 else 0)
        for b in self.bits + self.booms:
            b.lay(t)
        x = t - self.end
        tip = self.who.hands[1][0]
        self.last.show(tip + np.array([0, 16, -6]), 70 * min(1, .4 + x / .06) if x > .012 else 0, near=16, roll=15)
        j = math.exp(-(t - self.land) / .09) * math.sin(52 * (t - self.land)) if t > self.land else 0
        if t < 2 * B - .19:
            k = s01(t, 0, .95)
            camera(mix((16, -146, 10), (20, -92, 8), k), mix((0, 60, 92), (0, 56, 82), k), 206 - 20 * k, roll=-4 + 6 * k + 2.5 * j)
        else:  # up there with him
            k = s01(t, 2 * B - .19, self.long)
            m = self.who.hip_at + np.array([0, 0, 4])
            camera(m + mix((84, -88, -34), (96, -62, -16), k), m + mix((2, 22, 6), (0, 20, 2), k), 124 - 18 * k, roll=-12 + 9 * k)


class Last(Still):
    """And back into the picture: a jump, the ground, the pose."""
    beats = 1

    def set(self):
        temple()
        self.land = .30
        down = dict(STEVE)
        self.act = Act(dict(STEVE, chest=(0, -18, 0), pelvis=(0, -6, 0), handR=(-7.4, 1.5, 9.5), handL=(9, -5, 5), blade=(-.2, .7, .8), edge=(0, -1, 0), footL=(3.4, -6.5, 5), footR=(-3.4, 6.5, 4), hip=(0, 0, 0), head=(0, -4, 0), mouth=(.9,)),
                       (self.land - .02, .09, dict(hip=(0, -1, -6.2), pelvis=(-4, 20, 0), chest=(-14, 40, 0), handR=(-8.6, -4.5, -7), handL=(8.4, -6.5, -4), blade=(-.55, -.8, .2), footL=STEVE["footL"], footR=STEVE["footR"], kneeL=STEVE["kneeL"], kneeR=STEVE["kneeR"], head=(0, -22, 0)), "snap"),
                       (self.land + .10, .19, {k: v for k, v in STEVE.items() if k not in ("at", "turn")} | dict(mouth=(0,)), "soft"), alive=0)
        fierce = dict(chest=(0, -14, 0), pelvis=(0, 0, 0), handL=(9.6, -4.4, 4.0), handR=(-9.6, -4.4, 4.6), hip=(0, 0, -.6), head=(-6, -16, 0), footL=(4, 4, 0), footR=(-4, -2, 0))
        self.bull = Beast(Act(dict(BULL, **fierce), (.04, .20, dict(head=(8, -20, 6), handR=(-10, -3, 6.5)), "soft"), (self.land - .03, .26, {k: v for k, v in BULL.items() if k != "size"}, "snap"), alive=0), axe=False)
        way = lambda q: np.array([q.normal(0, 46), q.normal(0, 46), q.uniform(10, 50)])
        self.bits = [Bits([V.stuff("quartz_block_bottom")], 26, (15, -12, 1), self.land, way, (.7, 2.0), 170, .28, 6)]
        self.dust = [Boom((15 + x, -14, 3), self.land, 15, 4, k, (1, 1, 1), glow=.9, long=.24) for k, x in enumerate((-12, 12))]

    def pose(self, t):
        p = self.act(t)
        f = 1 - min(1, t / self.land)
        p["at"] = np.array(STEVE["at"], float) + np.array([10 * f, -58 * f, 0])
        z = 60 * f * (1.25 - .25 * f)
        if f > 0:
            p["turn"] = p["turn"] + np.array([0, -330 * f * f, 0]) * (1 if f < .999 else 1)
            p = about(p, p["at"] + np.array([0, 0, 15 + z]), 15)
        return dressed(p)

    def at(self, t):
        self.steve(t)
        self.bull.lay(t)
        for b in self.bits + self.dust:
            b.lay(t)
        k = out(t, .0, .52, 2.4)
        camera(mix((14, -128, 26), VIEW["at"], k), mix((6, 0, 34), VIEW["to"], k), 92 * (1 - k) + VIEW["high"] * k, roll=-9 * (1 - k))


TAKES = dict(still=Still, clash=Clash, mino=Mino, naga=Naga, lich=Lich, knights=Knights, yeti=Yeti, queen=Queen, ghast=Ghast, hydra=Hydra, last=Last)

if __name__ == "__main__":
    TEX, SRC, PICS, OUT, name = *sys.argv[1:4], Path(sys.argv[4]), sys.argv[5]
    nth, wide, samples = (int(sys.argv[k]) if len(sys.argv) > k else d for k, d in ((6, 1), (7, 596), (8, 4)))
    part, parts = (int(v) for v in sys.argv[9].split("/")) if len(sys.argv) > 9 else (0, 1)
    only = [int(v) for v in sys.argv[10].split(",")] if len(sys.argv) > 10 else None
    stage.fresh(wide, round(wide * SHAPE / 2) * 2, samples, 1)
    bpy.context.scene.cycles.transparent_max_bounces = 16
    mobs.begin(TEX, SRC, PICS)
    take = TAKES[name]()
    folder = OUT / name
    folder.mkdir(parents=True, exist_ok=True)
    ks = only or list(range(0, math.ceil(take.long * FPS), nth))[part::parts]
    for k in ks:
        f = folder / f"{k:04d}.png"
        if f.exists():
            continue
        t = k / FPS
        take.at(t)
        take.at(t)  # once more: what always looks at the camera has to know where it is
        c = bpy.context.scene.camera
        stage.shoot(f)
        m = np.array(c.matrix_world)
        (folder / f"{k:04d}.json").write_text(json.dumps(dict(sky=take.sky, way=m[:3, :3].tolist(), angle=c.data.angle)))
