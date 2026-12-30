"""Armour that bends with him: a second skin over Steve's, a little larger, with the pictures of the game or of the mod on it."""
import math
import sys
from pathlib import Path

import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
import hero as H  # noqa: E402
import mobs  # noqa: E402
import rig  # noqa: E402
import village as V  # noqa: E402

GAME = ("iron", "diamond", "gold", "netherite")
D = math.pi / 180
END = 6  # so many rings belong to the end of a limb


class Shell(rig.Loft):
    grow = 1.0

    def lay(self, at, side, back, ws, ds, rs):
        at = np.array(at, float)
        s = rs[0] / rig.EDGE * self.grow
        a, b = rig.unit(at[0] - at[END + 2]), rig.unit(at[-1] - at[-END - 3])
        at[:END] += a * s
        at[-END:] += b * s
        return super().lay(at, side, back, np.asarray(ws) + 2 * s, np.asarray(ds) + 2 * s, rs)


def wound(a, x, y, w, h, d, mirror=False):
    s = np.roll(a[y + d:y + d + h, x:x + 2 * d + 2 * w], -d, axis=1)
    if mirror:  # front, left, back, right -> the same seen in a mirror
        f, l, b, r = s[:, :w], s[:, w:w + d], s[:, w + d:2 * w + d], s[:, 2 * w + d:]
        s = np.concatenate([q[:, ::-1] for q in (f, r, b, l)], 1)
    return s


def capped(a, first, last, fine=4):
    """As rig.capped, but what is empty stays empty."""
    h, w = a.shape[:2]
    high = max(4, h // 3)
    k = lambda q: np.asarray(mobs.Image.fromarray(q.astype(np.uint8)).resize((w * fine // 2, high * fine), mobs.Image.NEAREST), float)
    big = np.repeat(np.repeat(a, fine, 0), fine, 1)
    return np.concatenate([big, np.concatenate([k(first), k(last)], 1)]), h / (h + high)


def skin(name, a, glow, metal):
    m = rig.paint(name, a, .38 if metal else .7, .5 if metal else .25, glow=glow, clear=True)
    return m


def layer(name, a, grow, glow, metal):
    top = lambda x, y, w: a[y:y + 4, x:x + w][::-1]
    body, t0 = capped(wound(a, 16, 16, 8, 12, 4), top(28, 16, 8), top(20, 16, 8))
    parts = {}
    for k, mirror in ((0, True), (1, False)):  # his left, his right
        parts["arm", k] = capped(wound(a, 40, 16, 4, 12, 4, mirror), top(44, 16, 4), top(48, 16, 4))
        parts["leg", k] = capped(wound(a, 0, 16, 4, 12, 4, mirror), top(4, 16, 4), top(8, 16, 4))
    plain, rig.Loft = rig.Loft, type("Shell", (Shell,), {"grow": grow})
    try:
        p = lambda n: tuple(skin(f"{name} {n}{k}", parts[n, k][0], glow, metal) for k in (0, 1))
        return rig.Person(name, dict(body=skin(name + " body", body, glow, metal), body_sides=(8, 4, 8, 4), arm=p("arm"), leg=p("leg"), tall=(t0, parts["arm", 0][1], parts["leg", 0][1])))
    finally:
        rig.Loft = plain


def horns(name):
    """What the mod's own helmets have more than a box: {part: (what it hangs on, boxes, where, turned)}."""
    out = {}
    if name == "knightmetal":
        for n, f in (("r", 1), ("l", -1)):
            out[n + "1"] = (None, [((24, 0), (-5.5, -1.5, -1.5) if f > 0 else (.5, -1.5, -1.5), (5, 3, 3), .25, f < 0)], (-4 * f, -6.5, 0), (0, -15 * f * D, 10 * f * D))
            out[n + "2"] = (n + "1", [((54, 16), (-3.5, -1, -1) if f > 0 else (.5, -1, -1), (3, 2, 2), .25, False)], (-4.5 * f, 0, 0), (0, 0, 10 * f * D))
    if name == "yeti":
        for i, (high, z) in enumerate(((-8, 35), (-6, 15), (-4, -5))):
            for n, f in (("l", 1), ("r", -1)):
                out[f"{n}{i}a"] = (None, [((52, 8), (-3 if f > 0 else 0, -1.5, -1.5), (3, 3, 3), 0, False)], (-4.5 * f, high, -1), (0, -30 * f * D, z * f * D))
                out[f"{n}{i}b"] = (f"{n}{i}a", [((34, 10), (-4 if f > 0 else -1, -1, -1), (5, 2, 2), 0, False)], (-3 * f, 0, 0), (0, -20 * f * D, z * f * D))
    return out


class Outfit:
    def __init__(self, name, sword, fire=.55):
        read = lambda l: rig.skin_of((Path(V.TEX) if name in GAME else mobs.TF) / f"entity/equipment/{l}/{name}.png")
        glow = fire if name == "fiery" else 0
        metal = name in ("iron", "diamond", "knightmetal")
        a, b = read("humanoid"), read("humanoid_leggings")
        # the box of an arm and of a leg must not show what belongs to the head
        self.layers = [layer(name + " outer", a, 1.0, glow, metal), layer(name + " inner", b, .5, glow, metal)]
        self.layers[1].arms[0].ob.hide_render = self.layers[1].arms[1].ob.hide_render = True
        m = skin(name + " helmet", a, glow, metal)
        head = [((0, 0), (-4, -8, -4), (8, 8, 8), 1.0, False)] if name != "yeti" else [((0, 0), (-4.5, -8, -4), (9, 8, 8), 1.0, False)]
        if name != "yeti":
            head.append(((32, 0), (-4, -8, -4), (8, 8, 8), 1.5, False))
        self.head = [(mobs.boxes(name + " helmet", head, (64, 32), m, mobs.ONLY), np.eye(4))]
        flat, back, at = mobs.C.copy(), np.eye(4), {}
        flat[2, 3], back[:3, :3] = 0, mobs.C[:3, :3].T
        for n, (up, c, p, r) in horns(name).items():
            at[n] = (at[up] if up else flat) @ mobs.mc(p, r)
            self.head.append((mobs.boxes(f"{name} {n}", c, (64, 32), m, mobs.ONLY), at[n] @ back))
        self.layers[0].head = self.head
        self.sword = H.sword(sword, mod=name not in GAME)
        if name == "fiery":
            self.sword.data.materials[0].node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = fire * .15

    def lay(self, pose):
        for l in self.layers:
            l.lay(pose)

    def hide(self, yes=True):
        for l in self.layers:
            for q in (l.body, *l.arms, *l.legs):
                q.ob.hide_render = yes
        self.layers[1].arms[0].ob.hide_render = self.layers[1].arms[1].ob.hide_render = True
        for o, _ in self.head:
            o.hide_render = yes
        self.sword.hide_render = yes


KINDS = dict(iron="iron_sword", steeleaf="steeleaf_sword", diamond="diamond_sword", knightmetal="knightmetal_sword", yeti="ice_sword_solid", fiery="fiery_sword")
