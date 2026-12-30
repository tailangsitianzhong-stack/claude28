"""The villager who does not sleep, and Steve who does."""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.append(str(Path(__file__).resolve().parents[2] / "genius/tools"))
import rig  # noqa: E402
from rig import X, Y, Z, Loft, Person, box, card, carry, curve, ends, eyes, paint, pick, place, reach, rot, skin_of, speckle, turn, unit, wound  # noqa: E402

FLESH = np.array([190, 136, 108.0])


def over(a, *more):
    a = a.copy()
    for m in more:
        k = m[..., 3:] / 255
        a[..., :3] = a[..., :3] * (1 - k) + m[..., :3] * k
        a[..., 3] = np.maximum(a[..., 3], m[..., 3])
    return a


def wound4(a, x, y, w, h, d):
    return np.roll(a[y + d:y + d + h, x:x + 2 * d + 2 * w], -d, axis=1)


def mouth(who, front, z, wide, tall, skin, deep=8.0, off=.03):
    """A mouth that opens downwards: pose key `mouth` 0..1. The chin goes down with it."""
    dark = paint(who.name + " throat", speckle((52, 14, 18), 6, 6, .12, 4), .9, .1)
    tongue = paint(who.name + " tongue", speckle((168, 62, 66), 5, 3, .06, 5), .7, .3)
    m = lambda q: q.get("mouth", 0.0)
    low = lambda q: min(0.0, z - m(q) * tall + .5)  # where the chin ends
    jaw = box(who.name + " jaw", paint(who.name + " chin", skin, .7, .2), deep, deep, 1.0, (8, 8, 8, 8))
    who.head.append((jaw, lambda q: place(0, 0, low(q) - .35, scale=(1, 1, max(.02, -low(q) + .4))) if m(q) > .02 else place(0, 0, .5, scale=(.1, .1, .1))))
    who.head.append((card(who.name + " mouth", dark, wide, 1.0), lambda q: place(0, front - off, z - m(q) * tall / 2, scale=(1 - .15 * m(q), 1, max(.001, m(q) * tall))) if m(q) > .02 else place(0, 1, z)))
    who.head.append((card(who.name + " tongue", tongue, wide * .62, 1.0), lambda q: place(0, front - off - .02, z - m(q) * tall * .84, scale=(1, 1, max(.001, m(q) * tall * .28))) if m(q) > .1 else place(0, 1, z)))


class Robed(Person):
    """A villager: a robe hangs from his hips and goes where his knees go."""

    def __init__(self, name, clothes, deep, robe, long=8.0):
        super().__init__(name, clothes, deep)
        self.long = long
        self.robe_s, self.robe_i = ends(16, long, 0.04, 0.04)
        self.robe = Loft(name + " robe", robe, 1.0, self.robe_s, (8, 6, 8, 6), down=True)

    def lay(self, pose):
        super().lay(pose)
        p = dict(rig.POSE, **pose)
        whole, home, size = turn(*p["turn"]), np.array(p["at"], float), p["size"]
        r0 = turn(*p["pelvis"])
        hip = np.array([0, 0, self.hips]) + p["hip"]
        knees = []
        for k, sign in ((0, 1), (1, -1)):
            l = p["legs"][k]
            foot = np.array(l.get("foot", (sign * 2.0, 0, 0)), float)
            foot = hip + r0 @ foot if l.get("own") else foot
            joint = hip + r0 @ np.array([sign * 1.99, 0, 0])
            knee, foot = reach(joint, foot, self.thigh, self.shin, r0 @ np.array(l.get("knee", (sign * .05, -1, 0)), float))
            knees.append((knee, foot))
        k = (knees[0][0] + knees[1][0]) / 2
        f = (knees[0][1] + knees[1][1]) / 2
        apart = np.linalg.norm(knees[0][0] - knees[1][0])
        apart_low = np.linalg.norm(knees[0][1] - knees[1][1])
        swing = np.array(p.get("cloth", (0, 0, 0)), float)
        low = k + unit(f - k) * max(.6, self.long - 6) + swing
        q, wy, fine, _ = curve([hip + r0 @ Z * 1.2, k + swing * .4, low], [2.5])
        side = carry(wy, 0, r0 @ X)
        q, wy, side = pick(self.robe_s, fine, q, wy, side)
        s = self.robe_s
        wide = np.interp(s, [0, .2, .75, 1], [8.36, 8.5, max(8.7, apart + 4.9), max(9.0, apart * .5 + apart_low * .5 + 5.0)])
        deep = np.interp(s, [0, .2, 1], [self.deep + .36, self.deep + .5, self.deep + .9])
        side = [unit(v) for v in side]
        self.robe.lay([home + whole @ v * size for v in q], [whole @ v for v in side], [whole @ np.cross(b, a) * -1 for a, b in zip(wy, side)],
                      (wide - 2 * self.robe_i) * size, (deep - 2 * self.robe_i) * size, [.06 * size] * len(s))


def cleric(tex, name="cleric", ragged=False):
    t = Path(tex) / "entity/villager"
    a = skin_of(t / "villager.png")
    b, c = skin_of(t / "type/plains.png"), skin_of(t / "profession/cleric.png")
    d = over(a, b)
    r = np.random.default_rng(4)
    # the jacket of the game is one long piece of 20: above the hips it is his back, below it hangs
    skin = wound(over(a, b), 16, 20, 8, 12, 6)
    long = over(np.concatenate([np.concatenate([skin, np.full((12, 28, 1), 255.0)], -1), np.zeros((8, 28, 4))]), wound4(b, 0, 38, 8, 20, 6), wound4(c, 0, 38, 8, 20, 6))
    purple = np.array([104, 58, 98.0])
    # his cloth is the priest's: the brown of the plains becomes purple
    def dye(q):
        g = q[..., :3].mean(-1, keepdims=True) / 62
        out = q.copy()
        gold = (q[..., 0:1] > 120) & (q[..., 2:3] < 95)
        out[..., :3] = np.where(gold, q[..., :3], np.clip(purple * g, 0, 235))
        return out
    long[:3, 2:6, :3] = np.where(long[:3, 2:6, :3].mean(-1, keepdims=True) > 100, long[:3, 2:6, :3], long[:3, 2:6, :3])
    flesh = (np.abs(long[..., :3] - FLESH).sum(-1) < 90)[..., None]
    coat = np.where(flesh, long, dye(long))
    coat[12:, :, 3] = np.where(coat[12:, :, 3] > 0, 255, 0)
    top, robe = coat[:12, :, :3], coat[12:, :, :4]
    hole = robe[..., 3] < 1
    robe[hole, :3] = purple * .6
    robe[..., 3] = 255
    robe[-1, :, :3] = np.array([176, 146, 52.0]) * (1 + .1 * r.choice([-1, 0, 1], (28, 1)))
    if ragged:
        fine = np.repeat(np.repeat(robe, 2, 0), 2, 1)
        for x in range(56):
            n = int(abs(r.normal()) * 3.2 + (3 if x % 5 < 2 else 0))
            if n:
                fine[-n:, x, 3] = 0
        for _ in range(6):
            y, x = r.integers(2, 10), r.integers(0, 54)
            fine[y:y + 3, x:x + 2, 3] = 0
        robe = fine
        dirt = lambda q, much: np.clip(q * (1 - much * (r.uniform(size=(*q.shape[:2], 1)) < .35)) * [.86, .80, .70], 0, 255)
        robe[..., :3] = dirt(robe[..., :3], .35)
        top = np.repeat(np.repeat(top, 2, 0), 2, 1)
        top = dirt(top, .35)
        for _ in range(9):
            y, x = r.integers(1, 21), r.integers(0, 53)
            top[y:y + 2, x:x + 3] = FLESH * .82
    sleeve = np.zeros((12, 16, 3))
    arm = wound(d, 44, 22, 4, 8, 4)
    sleeve[:8] = dye(np.concatenate([arm, np.full((8, 16, 1), 255.0)], -1))[..., :3]
    sleeve[8] = np.array([176, 146, 52.0]) * (1 + .1 * r.choice([-1, 0, 1], (16, 1)))
    sleeve[9:] = speckle(FLESH, 16, 3, .05, 2)
    if ragged:
        sleeve = np.repeat(np.repeat(sleeve, 2, 0), 2, 1)
        for x in range(32):
            n = r.integers(0, 6)
            sleeve[18 - n:18, x] = FLESH * .86
        sleeve = dirt(sleeve, .28)
    leg = wound(d, 0, 22, 4, 12, 4)
    if ragged:
        leg = dirt(leg, .35)
    wool, trousers = paint(name + " sleeve", sleeve, .85, .15), paint(name + " leg", leg, .85, .15)
    who = Robed(name, dict(body=paint(name + " coat", top, .85, .15), body_sides=(8, 6, 8, 6), arm=(wool, wool), leg=(trousers, trousers)), 6.0,
                paint(name + " robe", robe if ragged else robe[..., :3], .85, .15, clear=ragged))
    face = wound(a, 0, 0, 8, 10, 8)
    if ragged:
        face = np.repeat(np.repeat(face, 2, 0), 2, 1)
        q = face.copy()
        for x in list(range(2, 7)) + list(range(9, 14)):  # no sleep for a very long time
            q[14, x] = q[14, x] * [.62, .52, .62]
        q = dirt(q, .16)
        q[13:14, 2:14] = q[13:14, 2:14] * .9
        face = q
        s = 2
    else:
        s = 1
    plain = speckle(FLESH, 6 * s, 3 * s, .04, 41)
    face[5 * s:8 * s, 1 * s:7 * s] = np.concatenate([plain[:2 * s], face[7 * s:8 * s, 1 * s:7 * s]]) if not ragged else np.concatenate([plain[:2 * s], face[7 * s:8 * s, 1 * s:7 * s]])
    who.head.append((box(name + " skull", paint(name + " face", face, .7, .2), 8, 8, 10, (8, 8, 8, 8)), place()))
    top_ = card(name + " crown", paint(name + " crown", a[0:8, 8:16, :3], .7, .2), 7.9, 7.9)
    who.head.append((top_, place(0, 0, 10.02, rot(X, -90))))
    eyes(who, 1.0, -4, 3.6, 2.0, speckle(FLESH * .95, 6, 3, .03, 13), (0, 150, 17))
    grey = (206, 204, 198) if ragged else (51, 36, 17)
    hair = paint(name + " brow", speckle(grey, 6, 3, .14, 14), .9, .1)
    for k, sign in ((0, 1), (1, -1)):
        o = box(f"{name} brow {k}", hair, 3.0 if not ragged else 3.3, .5, .9 if not ragged else 1.2)
        who.head.append((o, lambda q, s=sign: place(s * 1.55, -4.1, 5.0 + q["brow"][0], rot(Y, -s * q["brow"][1])) @ place(0, 0, -.45)))
    n = np.roll(a[2:6, 24:32, :3], -2, axis=1)
    nose = box(name + " nose", paint(name + " nose", n, .7, .25), 2, 2, 4, (2, 2, 2, 2))
    who.head.append((nose, lambda q: place(0, -5, -1 + q.get("nose", 0), rot(X, -q.get("mouth", 0) * 14))))
    mouth(who, -4, 1.8, 4.4, 4.2, speckle(FLESH * .97, 32, 6, .05, 9), off=.86 if ragged else .03)
    if ragged:  # a beard, as long as he has waited
        w = speckle((222, 220, 214), 10, 18, .07, 15)
        al = np.full((18, 10, 1), 255.0)
        for x in range(10):
            al[18 - int(1 + abs(x - 4.5) * 1.4 + r.integers(0, 4)):, x] = 0
        al[:3, 3:7] = 0
        m = paint(name + " beard", np.concatenate([w, al], -1), .95, .05, clear=True)
        for i, (y, wide, tall, z) in enumerate(((-4.25, 8.2, 13, 2.6), (-4.75, 6.6, 11, 1.7), (-3.9, 8.3, 9, 2.4))):
            o = card(f"{name} beard {i}", m, wide, tall)
            who.head.append((o, lambda q, y=y, tall=tall, z=z, i=i: place(0, y, z - q.get("mouth", 0) * 2.2, rot(X, -7 - 1.5 * i + q.get("beard", 0))) @ place(0, 0, -tall / 2)))
        for sign in (1, -1):
            o = card(f"{name} whisker {sign}", m, 5, 7)
            who.head.append((o, place(sign * 4.06, -1.6, 1.2, rot(Z, sign * 90))))
    who.tall_head = 10
    return who


def sleeper(tex, name="steve"):
    """Steve, but he can yawn."""
    who = rig.steve(tex, name)
    # his eyes a little bigger, so that one can see him close them
    mouth(who, -4, 2.2, 3.4, 2.6, speckle((160, 108, 84), 32, 6, .05, 9))
    return who


# ---- how they stand

def stand(**more):
    return dict(more)


def hoe(tex):
    """What he works with."""
    from village import item, solid
    return solid("hoe", item("iron_hoe"), .85, .9)


def hold(ob, who, k, r=None, off=(0, 0, 0)):
    """Something in his hand."""
    from mathutils import Matrix
    at, way = who.hands[k]
    m = np.eye(4)
    side = unit(np.cross(way, [0, 0, 1.0]) if abs(way[2]) < .95 else np.array([1.0, 0, 0]))
    base = np.stack([side, np.cross(way, side) * -1, way], 1)
    if np.linalg.det(base) < 0:
        base[:, 1] *= -1
    m[:3, :3] = base @ (np.eye(3) if r is None else r)
    m[:3, 3] = np.asarray(at) + base @ np.array(off, float)
    ob.matrix_world = Matrix(m.tolist())
