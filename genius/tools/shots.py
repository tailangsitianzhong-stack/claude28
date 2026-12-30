"""shots.py <textures> <folder> <shot> [every nth picture] [size] [samples] [part/parts]: what he does, 60 pictures a second."""
import math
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


def ease(t, a, b, p=3.0):
    """0 before a, 1 after b, slow at both ends."""
    f = min(1, max(0, (t - a) / (b - a)))
    return f ** p / (f ** p + (1 - f) ** p)


def out(t, a, b, over=0.0):
    """Quick at first; `over`: a little too far, and back."""
    f = min(1, max(0, (t - a) / (b - a)))
    c = over * 1.70158
    return 1 + (c + 1) * (f - 1) ** 3 + c * (f - 1) ** 2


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
        self.v = rig.genius(TEX)
        props.study(TEX)
        props.board((0, -29, 17.6), 0.62, turned=True)
        stage.world(0.10)
        stage.lamp((-46, -46, 66), (0, -5, 30), 52000, 16)
        stage.lamp((40, -20, 30), (0, 0, 32), 6000, 14)
        stage.lamp((34, 26, 62), (0, 4, 34), 26000, 10)
        stage.lamp((10, 4, 84), (10, 34, 60), 8000, 16)

    def at(self, t):
        s = sway(t, 0.5)
        frown = ease(t, 0.75, 1.0)
        wide = ease(t, 1.68, 1.86)
        rest = lambda k: {"hand": (k * 4.4, -7.6, -8.4), "elbow": (k * 1.0, .8, -.2)}
        self.v.lay(dict(at=(0, 0, 4.6), chest=(s[0], 5 - 2 * frown, s[1]), head=(s[2], 6 * ease(t, .1, .5) - 5 * frown - 1, s[3] - 3 * frown), arms=(rest(1), rest(-1)), look=(0.0, -0.1),
                        lids=(0.10 + .26 * frown - .36 * wide + blink(t, .34), .04 + .16 * frown - .2 * wide), brow=(-.10 * frown + .4 * wide, 9 * frown - 4 * wide), bang=1 if t > 1.93 else 0))
        for k in (0, 1):
            bpy.data.objects[f"genius pane {k}"].hide_render = t > 1.12
        eye = np.array(bpy.data.objects["genius iris 0"].matrix_world.translation)
        way = self.v.head_way @ np.array([0, -1, 0])
        face = np.array([0.0, -5, 36.0])
        half = eye + np.array([3.4, 0, -1.0])
        # (when, where it looks, how wide)
        a, b, c, d, e = (np.array([0, -4, 33.0]), 62), (face + [0, 0, -1.4], 40), (half, 20), (eye + [0.2, 0, .2], 5.4), (eye, 1.72)
        cuts = [(0.36, .56, b), (.56, .74, c), (1.04, 1.27, d), (1.72, 1.92, e)]
        to, wide = a[0], math.log(a[1] - 3 * ease(t, 0, .4, 1.5))
        for s0, s1, (p, w) in cuts:
            f = ease(t, s0, s1, 2.4)
            to, wide = to + (p - to) * f, wide + (math.log(w) - wide) * f
        wide = math.exp(wide) * (1 - .05 * (t % .5))
        flat = min(1, max(0, (math.log(40) - math.log(wide)) / (math.log(40) - math.log(3))))
        look = rot(X, 0) @ np.array([0, -1, 0]) * (1 - flat) + way * flat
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
        self.v = rig.genius(TEX)
        self.e = props.world(6.6)
        stage.world(0.012)
        stage.lamp((-30, -40, 64), (0, -6, 30), 30000, 7)
        stage.lamp((34, -26, 6), (0, -8, 20), 9000, 6)
        stage.camera((0, -110, 26), (0, -4, 27.0), 37)

    def at(self, t):
        f = out(t, 0, .5, .8)
        a, bob = .8 * math.sin(t * 3.1), .3 * math.sin(t * 2.6)
        high = (-2.4 + a, -8.0, 4.4 - 2.2 * f + bob)
        low = (2.6 - a, -6.4, -9.4 + bob)
        self.v.lay(dict(chest=(3 * math.sin(t * 2), 4, -2), head=(-4 + 5 * t, 8 - 5 * f, 5), look=(0, -.8), lids=(.22, .05), brow=(-.05, 9),
                        arms=({"hand": low, "elbow": (1, .5, -.4)}, {"hand": high, "elbow": (-1, .2, .5)})))
        self.e.location = (0, -8.6, 19.9 + bob)
        self.e.rotation_euler = (math.radians(12), math.radians(14), math.radians(-40 - 70 * t))


class Face:
    """So near that one can see him think."""
    long = 0.98

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1, clear=False)
        self.v = rig.genius(TEX)
        stage.world(0.08)
        stage.lamp((-44, -40, 50), (0, -5, 30), 34000, 10)
        stage.lamp((40, -10, 40), (0, 0, 30), 22000, 8)
        stage.camera((0, -62, 29), (0, 0, 30.6), 17)

    def at(self, t):
        f = out(t, .02, .5, .4)
        g = ease(t, .45, .75)
        self.v.lay(dict(head=(-7 + 11 * f + 3 * t, 8 - 5 * f, -4 + 13 * f + 4 * t), look=(-1.2 + 2.4 * g, -.2), lids=(.30 - .05 * g + blink(t, .47), .16), brow=(-.06 + .3 * g, 8 - 6 * g)))


class Board:
    long = 0.98

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1, clear=False)
        props.board()
        stage.world(0.15)
        stage.lamp((-50, 10, 60), (0, 0, 0), 90000, 20)

    def at(self, t):
        a = math.radians(-70 + 12 * t)
        stage.camera((60 * math.cos(a), 60 * math.sin(a), 20 + 4 * t), (2, 0, 5), 44 - 4 * t)


class Worry:
    """There is not much time."""
    long = 1.02

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = rig.genius(TEX)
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
    stage.world(0.12)
    stage.lamp((-62, -48, 66), (0, 0, 26), 80000, 14)
    stage.lamp((60, -20, 40), (0, 0, 26), 16000, 18)
    stage.lamp((20, 60, 60), (0, 0, 30), 60000, 14)


class Fall:
    """If he falls, he does it slowly."""
    long = 2.25

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = rig.genius(TEX)
        light()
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
        self.v = rig.genius(TEX)
        light()
        stage.camera((0, -140, 22), (0, 0, 21.6), 48)

    def at(self, t):
        f = out(t, .10, .50, 1.0)
        jab = 1.5 * math.sin(min(1, max(0, (t - .72) / .3)) * math.pi) + 1.5 * math.sin(min(1, max(0, (t - 1.02) / .3)) * math.pi)
        up = ease(t, 1.25, 1.6)  # and now he sees how big the other one is
        s = sway(t, .5, 1)
        far = {"hand": (-5.2, -9.6 + jab, -1.6 + .8 * jab + 2.4 * up), "elbow": (-.3, .1, -1)}
        hip = {"hand": (8.0, -1.2, -9.2), "elbow": (1, .7, 0)}
        self.v.lay(dict(turn=(64, 0, 0), pelvis=(-6, 0, 0), chest=(6 + 8 * f, 3 - 8 * up + s[0], s[1]), head=(-18 + 2 * f, 2 - 18 * up + s[2], s[3]), arms=(mix(rig.HANGING[0], hip, f), mix(rig.HANGING[1], far, f)), legs=({"foot": (2.4, 1.6, 0)}, {"foot": (-2.2, -2.4, 0)}),
                        lids=(.24 - .24 * up + blink(t, .2, 1.36, 2.05), .08 * (1 - up)), brow=(.42 * up, 8 - 18 * up), look=(0, .2 + .8 * up)))


class Giant:
    """Steve, and he is on his hand."""
    long = 1.5

    def __init__(self):
        rig.MONO = True
        stage.fresh(SIZE, SIZE, SAMPLES, 1)
        self.v = rig.steve(TEX)
        self.v.lower = 8.4  # it has to be a place to stand on
        stage.world(0.05)
        stage.lamp((-60, -50, 50), (0, 0, 28), 110000, 14)
        stage.lamp((40, 50, 50), (0, 0, 32), 60000, 10)
        stage.lamp((0, -60, 20), (4, 0, 26), 5000, 20)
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
        self.v = rig.genius(TEX)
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
        stage.fresh(int(SIZE * .56), int(SIZE * .77), SAMPLES, 1, clear=False)
        self.v = rig.steve(TEX)
        o = props.board((2, -13, 11.4), .45)
        stage.world(0.02)
        stage.lamp((-34, -36, 56), (0, -4, 30), 26000, 8)
        stage.lamp((36, 24, 50), (0, 0, 30), 20000, 8)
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
        self.v = rig.genius(TEX)
        self.man = props.man("queen", props.men_paint()[0], "queen")
        stage.world(0.10)
        stage.lamp((-44, -60, 60), (0, 0, 30), 62000, 14, (1, .96, .9))
        stage.lamp((50, 10, 50), (0, 0, 30), 60000, 12, (.75, .86, 1))
        stage.lamp((10, -70, 6), (6, -14, 26), 14000, 14)
        stage.camera((4.4, -31, 28), (4.4, 0, 28.0), 39)

    def at(self, t):
        f = out(t, .0, 1.3)
        q = lambda k, much=1.0, fast=1.7: much * math.sin(t * fast + k)
        back, go = ease(t, 2.55, 2.80, 2), max(0, (t - 2.84) / .30) ** 2.2  # he draws back - and puts it down on you
        hand = {"hand": (11.4 + q(0, .5) - 7.5 * min(1, go), -7.6 - 1.4 * f + q(1, .5) + 4.2 * back - 7 * min(1, go), -1.6 + 2.2 * f + q(2, .5) + 2.2 * back - 1.0 * min(1, go)), "elbow": (.5, .4, -1)}
        wind = lambda k, m: m * math.sin(t * 5.2 - k * 1.1)
        tie = ((-.5, -3.0, -2.4), (-2.6, -4.2 + wind(1, .5), -3.6 + wind(1, .5)), (-5.2, -4.8 + wind(2, .8), -4.2 + wind(2, .9)), (-7.8, -4.4 + wind(3, 1.0), -4.2 + wind(3, 1.5)))
        self.v.lay(dict(at=(0, 3 * back - 11.5 * min(1.1, go), 0), turn=(-14, 0, 0), chest=(-12 * f + q(3, 1.5) - 10 * back + 16 * min(1, go), 10 * f + 6 * min(1, go), 5 * f), head=(14 * f + q(0, 1.5) + 8 * back - 12 * min(1, go), -2 + q(1, 1.5) + 5 * back, 7 * f + q(2, 1.5)), shrug=(.6 * f, 0),
                        arms=(hand, {"hand": (-7.6, -2.0, -10.6), "elbow": (-.4, 1, 0)}), tie=tie, lids=(.20 + .12 * back + blink(t, .75, 2.1), .06 + .1 * back), brow=(-.02 - .1 * back, 7 + 7 * back), look=(.1, 0)))
        at, way = self.v.hands[0]
        r = rot(X, 6 + 34 * back - 10 * min(1, go)) @ rot(Y, 8 + q(1, 3))
        self.man.matrix_world = props.rig_matrix(r @ rot(Z, 30) * .62, at + way * .3 - r @ Z * 3.0)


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
