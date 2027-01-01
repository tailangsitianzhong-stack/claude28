"""shots.py <textures> <folder> <shot> [every nth picture] [size] [samples] [part/parts]: what he does, 60 pictures a second."""
import math
import os
import sys
from pathlib import Path

import bpy
import numpy as np

import props
import rig
import stage
from rig import X, Y, Z, rot, turn

TEX, OUT, SHOT = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
STEP = int(sys.argv[4]) if len(sys.argv) > 4 else 6
SIZE = int(sys.argv[5]) if len(sys.argv) > 5 else 360
SAMPLES = int(sys.argv[6]) if len(sys.argv) > 6 else 4
PART, PARTS = map(int, sys.argv[7].split("/")) if len(sys.argv) > 7 else (0, 1)
SUIT = os.environ.get("GENIUS") == "suit"  # the same pictures, but with a player in a suit: for the edit within "In this town"
who = rig.suited if SUIT else rig.genius
LESS = .80 if SUIT else 1  # his head is smaller


def ease(t, a, b, p=3.0):
    """0 before a, 1 after b, slow at both ends."""
    f = min(1, max(0, (t - a) / (b - a)))
    return f ** p / (f ** p + (1 - f) ** p)


def out(t, a, b, over=0.0):
    """Quick at first; `over`: a little too far, and back."""
    f = min(1, max(0, (t - a) / (b - a)))
    c = over * 1.70158
    return 1 + (c + 1) * (f - 1) ** 3 + c * (f - 1) ** 2


def gather(t, a, b, p=1.6):
    """Slow at first, then faster and faster; it does not slow down again."""
    return min(1, max(0, (t - a) / (b - a))) ** p


def mix(a, b, t):
    if isinstance(a, dict):
        return {k: (mix(a[k], b[k], t) if k in a and k in b else a.get(k, b.get(k))) for k in {**a, **b}}
    if isinstance(a, str) or isinstance(b, str):
        return b
    if a is None or isinstance(a, bool):
        return b
    if isinstance(a, tuple) and a and isinstance(a[0], dict):
        return tuple(mix(p, q, t) for p, q in zip(a, b))
    return (1 - t) * np.asarray(a, float) + t * np.asarray(b, float)


def full(p):
    return dict(rig.POSE, **p)


def sway(t, much=1.0, seed=0):
    """Nobody stands quite still."""
    return [much * (math.sin(t * (1.3 + .4 * k) + seed + 2.1 * k) + .5 * math.sin(t * (2.9 + .3 * k) + 1.7 * seed + k)) for k in range(4)]


def blink(t, *when):
    return max([0] + [math.exp(-((t - w) / 0.05) ** 2) for w in when])


# ---- in his study: nearer, nearer, into the eye

class Study:
    long = 2.32

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1, clear=False)
        self.v = who(TEX)
        props.study(TEX)
        props.board((0, -29, 17.6), 0.62, turned=True)
        stage.world(0.03)
        stage.lamp((-44, -30, 40), (0, -5, 33), 42000, 6)
        self.fill = stage.lamp((24, -44, 40), (0, 0, 32), 2500, 10)
        stage.lamp((34, 26, 62), (0, 4, 34), 9000, 10)
        stage.lamp((10, 0, 84), (10, 34, 62), 5000, 16)

    def at(self, t):
        """Three times: slowly, faster, faster - and at its fastest it is suddenly another picture. n: the number of the picture in the video."""
        n = round(t * 60) + 7
        s = sway(t, 0.15)
        near, eye_only, inside = n >= 40, n >= 76, n >= 113
        frown = 1.0 if near else 0.3
        self.fill.data.energy = 19000 if eye_only else 13000 + 6000 * gather(n, 62, 76) if near else 2500
        if SUIT and near:  # his skin is lighter
            self.fill.data.energy *= .5
        rest = lambda k: {"hand": (k * 4.4, -7.6, -8.4), "elbow": (k * 1.0, .8, -.2)}
        self.v.lay(dict(at=(0, 0, 4.6), chest=(s[0], 4, s[1]), head=(s[2], 1, -1.5 + s[3]), arms=(rest(1), rest(-1)), look=(0.0, -0.1),
                        lids=(.17 if eye_only and not inside else .10, .05), brow=(-.04 * frown, 6 * frown), bang=1 if inside else 0))
        for k in (0, 1):
            if not SUIT:
                bpy.data.objects[f"genius pane {k}"].hide_render = near
        self.v.bang_much.default_value = .24 * ease(n, 116, 130, 1.6)
        eye = np.array(bpy.data.objects["genius iris 0"].matrix_world.translation)
        way = self.v.head_way @ np.array([0, -1, 0])
        # where the eye is in the picture (0..1) and how wide the picture is
        if inside:
            x, y, wide = .50, .50, 1.64 - .09 * (n - 113) / 34
        elif eye_only:
            f = gather(n, 103, 113)
            x, y, wide = .47 + .03 * f, .47 + .03 * f, 4.4 * (1 - .06 * (n - 76) / 27) * .50 ** f
        elif near:
            f = gather(n, 61, 76)
            x, y, wide = .26 + .17 * f, .36 + .03 * f, 19.5 * (1 - .05 * min(1, (n - 40) / 21)) * .27 ** f
        else:
            f = gather(n, 27, 40)
            x, y, wide = .545 - .25 * f, .47 - .09 * f, 50 * (1 - .05 * min(1, (n - 13) / 14)) * .37 ** f
        wide *= LESS
        to = eye + np.array([(.5 - x) * wide, 0, (y - .5) * wide])
        flat = min(1, max(0, (math.log(40) - math.log(wide)) / (math.log(40) - math.log(3))))
        look = np.array([0, -1, 0]) * (1 - flat) + way * flat
        look = look / np.linalg.norm(look)
        stage.camera(to + look * max(1.15 * wide, .9) + Z * wide * .06 * (1 - flat), to, wide)


class Earth:
    long = 1.10

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.e = props.world()
        stage.world(0.05)
        stage.lamp((-26, -34, 18), (0, 0, 0), 15000, 5)
        stage.camera((0, -60, 9), (0, 0, 0), 30)

    def at(self, t):
        self.e.rotation_euler = (math.radians(14), math.radians(16), math.radians(-20 - 95 * t))


class Hold:
    """He has the whole world in his hands."""
    long = 1.14

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        self.v.upper, self.v.lower = 7.0, 9.4  # arms that go round the world
        self.e = props.world(9.6)
        stage.world(0.0)
        stage.lamp((-34, -44, 14), (0, -10, 18), 11000, 4)
        stage.lamp((-34, -18, 30), (0, -5, 28), 9000, 4)
        stage.lamp((30, -40, 2), (4, -10, 10), 16000, 5)
        stage.camera((0, -110, 21), (0, -4, 21.0), 37) if SUIT else stage.camera((0, -110, 24), (0, -4, 24.0), 41)

    def at(self, t):
        f = out(t, 0, .5, .8)
        a, bob = .9 * math.sin(t * 3.1), .35 * math.sin(t * 2.6)
        high = (-3.4 + a, -11.0, (-1.2 if SUIT else 2.2) - 1.6 * f + bob)
        low = (3.6 - a, -9.6, -15.2 + bob)
        self.v.lay(dict(chest=(3 * math.sin(t * 2), 4, -2), head=(-9 + 6 * t, 9 - 4 * f, 5), look=(0, -.8), lids=(.22, .05), brow=(-.05, 9),
                        arms=({"hand": low, "elbow": (1, .5, -.2)}, {"hand": high, "elbow": (-1, .2, -.3)})))
        self.e.location = (0, -11.4, (14.6 if SUIT else 17.0) + bob)
        self.e.rotation_euler = (math.radians(12), math.radians(14), math.radians(-40 - 70 * t))


class Face:
    """So near that one can see him think."""
    long = 0.98

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        stage.world(0.05)
        stage.lamp((-34, -44, 38), (0, -5, 30), 30000, 7)
        stage.lamp((44, 8, 36), (0, 0, 30), 24000, 6)
        for k in (0, 1):
            if not SUIT:
                bpy.data.objects[f"genius pane {k}"].hide_render = True
        stage.camera((0, -62, 26.6), (0, 0, 28.0), 12.2) if SUIT else stage.camera((0, -62, 26.6), (0, 0, 28.4), 15.4)

    def at(self, t):
        f = out(t, .02, .5, .4)
        g = ease(t, .45, .75)
        self.v.lay(dict(head=(-7 + 11 * f + 3 * t, 8 - 5 * f, -4 + 13 * f + 4 * t), look=(-1.2 + 2.4 * g, -.2), lids=(.30 - .05 * g + blink(t, .47), .16), brow=(-.06 + .3 * g, 8 - 6 * g)))


class Board:
    long = 0.98

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        props.board()
        for o in bpy.data.objects:
            o.hide_render = o.name.startswith("board")
        stage.world(0.05)
        stage.lamp((-50, 0, 50), (0, 0, 0), 90000, 12)

    def at(self, t):
        a = math.radians(-70 + 12 * t)
        stage.camera((60 * math.cos(a), 60 * math.sin(a), 20 + 4 * t), (2, 0, 5), 44 - 4 * t)


class Worry:
    """There is not much time."""
    long = 1.02

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        light()
        stage.camera((0, -110, 27), (0, 0, 26.5), 46)

    def at(self, t):
        up = out(t, .12, .42, .9)
        lean = ease(t, .55, .85, 2.2)
        s = sway(t * 1.4, .7, 2)
        side = lambda k: mix({"hand": (k * 6.3, -1.5, -11.6), "elbow": (k * .1, 1, 0)}, {"hand": (k * 12.6, -4.6, -2.2 + s[2] * .3), "elbow": (k * .35, .5, -1)}, up)
        self.v.lay(dict(turn=(-12, 0, 0), pelvis=(0, 0, 4 * lean), chest=(4 * lean, 4, 15 * lean + s[0]), head=(6 - 16 * lean, 8 - 4 * up, -5 + 24 * lean + s[1]), shrug=(1.4 * up, 1.4 * up), arms=(side(1), side(-1)),
                        lids=(.13 + blink(t, .5), 0), brow=(.30 + .1 * up, -15), look=(-.6 + 1.4 * lean, .1)))


def light():
    """One hard light from the left and one from behind; the rest is black."""
    stage.world(0.05)
    stage.lamp((-46, -34, 44), (0, 0, 27), 62000, 7)
    stage.lamp((-10, -70, 8), (0, 0, 24), 9000, 12)
    stage.lamp((44, 34, 44), (0, 0, 30), 60000, 9)


class Fall:
    """If he falls, he does it slowly."""
    long = 2.25

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        light()
        stage.lamp((40, -56, 20), (0, 0, 0), 30000, 9)
        stage.camera((0, -120, 0), (0, 0, 0), 60)

    def at(self, t):
        q = lambda k, much=1.0, fast=2.3: much * math.sin(t * fast + k)
        first = 1 - out(t, 0, .7)
        whole = (16 + 6 * t, -14 + q(0, 3), 62 - 9 * t + 40 * first)
        arms = ({"hand": (12.4 + q(1, .8), -3.6 + q(2, 1.4), 3.6 + q(0, 1.8)), "elbow": (.6, .9, -.7)}, {"hand": (-13.0 + q(4, .8), -3.4 + q(5, 1.4), -4.6 + q(3, 2)), "elbow": (-.3, .9, .5)})
        legs = ({"own": True, "foot": (3.4 + q(2, .5), -6.2 + q(1, 1.2), -7.8 + q(4, .6)), "knee": (.25, -1, .3)}, {"own": True, "foot": (-3.2 + q(5, .4), 3.8 + q(3, 1.4), -10.2), "knee": (-.1, -1, 0)})
        tie = ((.6, -3.4, -.6), (2.0 + q(0, .5, 6), -4.0, 1.0 + q(1, .4, 6)), (4.0 + q(1, .8, 6), -4.4 + q(2, .6, 6), 2.4 + q(2, .7, 6)), (6.0 + q(2, 1, 6), -4.2 + q(3, .8, 6), 4.0 + q(3, 1, 6)))
        at = -(turn(*whole) @ np.array([0, 0, 21.5]))
        self.v.lay(dict(at=at + [q(0, .6), 0, q(1, .8)], turn=whole, pelvis=(0, 6, 0), chest=(-8 + q(1, 4), -16 + q(0, 4), 10 + q(2, 3)), head=(-14 + q(2, 5), -8 + q(3, 4), 8 + q(4, 4)), arms=arms, legs=legs, tie=tie,
                        lids=(.16 + blink(t, .9, 1.02), .04), brow=(.32, -11), look=(q(0, .9, 1.4), .3)))


class Tumble:
    """The men that fall with him."""
    long = 2.25
    WHERE = [("king", -20, 24, 1.15), ("knight", 28, 26, 1.5), ("rook", -28, -16, 1.2), ("queen", 27, -22, 1.35), ("pawn", -4, -29, 1.3), ("bishop", 4, 31, 1.0), ("pawn", -31, 6, .9)]

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        _, black = props.men_paint()
        self.men = []
        for k, (kind, x, y, s) in enumerate(self.WHERE):
            o = props.man(kind, black, f"m{k}")
            for v in o.data.vertices:
                v.co.z -= 6
            o.data.update()
            o.scale = (s,) * 3
            self.men.append((o, x, y, k))
        stage.world(0.03)
        stage.lamp((-50, -60, 70), (0, 0, 0), 30000, 22)
        stage.camera((0, -120, 0), (0, 0, 0), 66)

    def at(self, t):
        for o, x, y, k in self.men:
            o.location = (x + 1.5 * math.sin(t * 1.3 + k), 0, y + (3 + k % 3) * (t - 1.1))
            o.rotation_euler = (.5 * math.sin(k) + t * .5, .9 * math.sin(2.3 * k) + t * (.7 if k % 2 else -.6), k + t * .8)


class Point:
    """You there."""
    long = 2.45

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        self.v.upper, self.v.lower = 5.0, 6.8
        light()
        stage.lamp((34, -50, 38), (0, 0, 28), 34000, 8)
        stage.camera((0, -140, 22), (0, 0, 21.6), 48)

    def at(self, t):
        f = out(t, .10, .50, 1.0)
        jab = 1.5 * math.sin(min(1, max(0, (t - .72) / .3)) * math.pi) + 1.5 * math.sin(min(1, max(0, (t - 1.02) / .3)) * math.pi)
        up = ease(t, 1.25, 1.6)  # and now he sees how big the other one is
        s = sway(t, .5, 1)
        far = {"hand": (-5.6, -11.6 + jab, -1.0 + .8 * jab + 2.4 * up), "elbow": (-.3, .1, -1)}
        hip = {"hand": (8.0, -1.2, -9.2), "elbow": (1, .7, 0)}
        self.v.lay(dict(turn=(80, 0, 0), pelvis=(-2, 0, 0), chest=(2 + 6 * f, 3 - 8 * up + s[0], s[1]), head=(-56 + 6 * f, 2 - 18 * up + s[2], s[3]), arms=(mix(rig.HANGING[0], hip, f), mix(rig.HANGING[1], far, f)), legs=({"foot": (2.2, .7, 0)}, {"foot": (-2.2, -1.1, 0)}),
                        lids=(.24 - .24 * up + blink(t, .2, 1.36, 2.05), .08 * (1 - up)), brow=(.42 * up, 8 - 18 * up), look=(0, .2 + .8 * up)))


class Giant:
    """Steve, and he is on his hand."""
    long = 1.5

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = rig.steve(TEX)
        self.v.lower = 8.4  # it has to be a place to stand on
        stage.world(0.04)
        stage.lamp((-54, -34, 40), (0, 0, 27), 70000, 8)
        stage.lamp((44, 40, 50), (0, 0, 32), 90000, 9)
        stage.lamp((0, -60, 10), (4, 0, 24), 9000, 14)
        stage.camera((-3.2, -110, 24.5), (-3.2, 0, 24.0), 28.2)

    def at(self, t):
        s = sway(t, .5, 4)
        near = ease(t, .35, .8)
        hand = {"own": False, "hand": (.4, -10.6, 19.2 + .15 * math.sin(t * 2)), "elbow": (.1, -.3, -1)}
        self.v.lay(dict(at=(3.4, 0, 0), turn=(-62, 0, 0), chest=(0, 3 + s[0], s[1]), head=(-4 + s[2], 4 + 8 * near, 2 * near), arms=(hand, rig.HANGING[1]), look=(0, -.4 - .5 * near), lids=(.10 + .12 * near + blink(t, .55), 0)))


class Bow:
    """Thank you for the game."""
    long = 2.33

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        light()
        stage.camera((0, -140, 21), (0, 0, 20.0), 50)

    def at(self, t):
        f = ease(t, .02, .42, 2.2)
        deep = f * (1 + .10 * math.sin(min(1, max(0, (t - .3) / .6)) * math.pi)) + .05 * t
        s = sway(t, .5, 3)
        start = {"hand": (-10.5, -6.0, 2.0), "elbow": (-.6, .3, -1)}
        heart = {"hand": (-.4, -4.9, -5.4), "elbow": (-1, .1, -.35)}
        behind = mix({"hand": (8.0, -2.5, -10.5), "elbow": (.1, 1, 0)}, {"hand": (13.0, 4.4, -5.6), "elbow": (.2, .8, -.8)}, ease(t, .06, .55))
        self.v.lay(dict(at=(0, 2, 0), turn=(-26, 0, 0), hip=(0, 2.0 * deep, -.4 * deep), pelvis=(0, 15 * deep, 0), chest=(-3 * deep, 46 * deep, 3 * deep + s[0]), head=(-6 * deep, 30 * deep + s[1], 6 * deep + s[2]), arms=(behind, mix(start, heart, ease(t, .0, .38))),
                        legs=({"foot": (2.1, -.6, 0)}, {"foot": (-2.1, 1.2, 0)}), lids=(.16 + .62 * f - .5 * ease(t, 1.55, 1.75), .1 * f), brow=(.12, -2 + 8 * ease(t, 1.55, 1.75)), look=(.2, .8 * ease(t, 1.5, 1.7))))


class Think:
    """The other one does not know what to do."""
    long = 4.7

    def __init__(self):
        rig.MONO = True
        stage.fresh(int(SIZE * .56), int(SIZE * .77), SAMPLES, 1)
        self.v = rig.steve(TEX)
        o = props.board((2, -13, 11.4), .45)
        stage.world(0.01)
        stage.lamp((-30, -30, 44), (0, -4, 27), 15000, 5)
        stage.lamp((36, 24, 44), (0, 0, 28), 16000, 7)
        stage.camera((0, -100, 27), (0, 0, 22.4), 25)

    def at(self, t):
        s = sway(t * .8, .6, 6)
        self.v.lay(dict(turn=(10, 0, 0), chest=(0, 10 + s[0], 2 + s[1]), head=(4 + s[2], 10 + s[3], 6), arms=({"hand": (2.4, -7.0, -7.0), "elbow": (1, .5, -.3)}, {"hand": (-1.0, -5.2, -1.0), "elbow": (-.35, .1, -1)}),
                        look=(.6 * math.sin(t * 1.7), -.6), lids=(.16 + blink(t, .8, 2.5, 3.9), 0)))


class Reach:
    """Check. Mate."""
    long = 3.45

    def __init__(self):
        rig.MONO = False
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = who(TEX)
        self.v.upper, self.v.lower = 5.6, 8.0
        self.man = props.man("queen", props.men_paint()[0], "queen")
        stage.world(0.05)
        stage.lamp((-34, -46, 46), (0, 0, 29), 29000, 7, (1, .95, .88))
        stage.lamp((46, 16, 44), (0, 0, 30), 90000, 8, (.70, .84, 1))
        stage.lamp((26, -44, 20), (10, -14, 24), 9000, 8, (1, .97, .92))
        stage.camera((6, -29, 27), (3, 0, 27.4), 42)

    def at(self, t):
        f = out(t, .0, 1.3)
        q = lambda k, much=1.0, fast=1.7: much * math.sin(t * fast + k)
        back, go = ease(t, 2.50, 2.78, 2), min(1.0, max(0, (t - 2.82) / .28) ** 2.0)  # he draws back - and puts it down on you
        hand = {"hand": (12.6 + q(0, .5) - 9.0 * go, -10.0 - 3.0 * f + q(1, .6) + 7.0 * back - 9.0 * go, -1.0 + 3.6 * f + q(2, .6) + 3.0 * back - 2.0 * go), "elbow": (.7, .3, -1)}
        wind = lambda k, m: m * math.sin(t * 5.2 - k * 1.1)
        tie = ((-.5, -3.0, -2.4), (-2.6, -4.2 + wind(1, .5), -3.6 + wind(1, .5)), (-5.2, -4.8 + wind(2, .8), -4.2 + wind(2, .9)), (-7.8, -4.4 + wind(3, 1.0), -4.2 + wind(3, 1.5)))
        self.v.lay(dict(at=(0, 2.5 * back - 6 * go, 0), turn=(-9, 0, 0), pelvis=(0, 0, -5 * f), chest=(-8 * f + q(3, 1.5) - 10 * back + 16 * go, 14 * f + 8 * go, -9 * f), head=(12 * f + q(0, 1.5) + 8 * back - 12 * go, -4 + q(1, 1.5) + 6 * back, 2 + 5 * f + q(2, 1.5)), shrug=(.6 * f, 0),
                        arms=(hand, {"hand": (-7.6, -2.0, -10.6), "elbow": (-.4, 1, 0)}), tie=tie, lids=(.20 + .12 * back + blink(t, .75, 2.1), .06 + .1 * back), brow=(-.02 - .1 * back, 7 + 7 * back), look=(.1, 0)))
        at, way = self.v.hands[0]
        r = rot(X, 16 + 24 * back - 10 * go) @ rot(Y, 14 + q(1, 3))
        self.man.matrix_world = props.rig_matrix(r @ rot(Z, 30) * .62, at + way * .3 - r @ Z * 4.0)


SHOTS = {c.__name__.lower(): c for c in (Study, Earth, Hold, Face, Board, Worry, Fall, Tumble, Point, Giant, Bow, Think, Reach)}

if __name__ == "__main__":
    shot = SHOTS[SHOT]()
    folder = OUT / SHOT
    folder.mkdir(parents=True, exist_ok=True)
    todo = list(range(0, round(shot.long * 60) + 1, STEP))
    for k in todo[PART::PARTS]:
        name = folder / f"{k:04d}.png"
        if name.exists():
            continue
        shot.at(k / 60)
        stage.shoot(name)
