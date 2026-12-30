"""Everybody: the game's own people, with telephones. Each posture of each of them is made once and then stands in many places.

One unit is a sixteenth of a block, they look and are carried towards -y, up is z.
"""
import sys
from functools import lru_cache
from pathlib import Path

import bpy
import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
import people as P  # noqa: E402
import rig  # noqa: E402
from rig import Person, X, box, capped, card, paint, place, rot, skin_of, speckle, turn, unit, wound  # noqa: E402

TEX = None
SKINS = ("alex", "ari", "zuri", "sunny", "noor", "makena", "efe", "kai", "v:plains", "v:savanna", "v:snow")
PALE = .78  # how much of its colours the crowd keeps


def paled(a, much):
    a = a.copy()
    a[..., :3] = rig.grey(a) * (1 - much) + a[..., :3] * much
    return a


def lit(name, a, glow):
    """A head; its front shines a little, from the telephone."""
    m = paint(name, a, .75, .2)
    if glow:
        n, l = m.node_tree.nodes, m.node_tree.links
        t = n.new("ShaderNodeTexImage")
        b = a[..., :3] * (.80, .95, 1.15) * np.linspace(.45, 1.0, a.shape[0])[:, None, None]
        b[:, 8:] = 0
        t.image, t.interpolation, t.extension = rig.image(name + " lit", np.clip(b, 0, 255)), "Closest", "EXTEND"
        l.new(t.outputs[0], n["Principled BSDF"].inputs["Emission Color"])
        n["Principled BSDF"].inputs["Emission Strength"].default_value = glow
    return m


def player(skin, name, pale=1.0, glow=0.0):
    a = skin_of(Path(TEX) / f"entity/player/wide/{skin}.png")
    a[..., 3] = np.where(a[..., 3] > 127, 255, 0)
    # what is worn over the skin is drawn onto it
    for (x, y, w, h), (u, v) in (((0, 0, 32, 16), (32, 0)), ((0, 16, 56, 16), (0, 32)), ((16, 48, 16, 16), (0, 48)), ((32, 48, 16, 16), (48, 48))):
        a[y:y + h, x:x + w] = P.over(a[y:y + h, x:x + w], a[v:v + h, u:u + w])
    a = paled(a, pale)
    shirt, arm, arm2 = wound(a, 16, 16, 8, 12, 4), wound(a, 40, 16, 4, 12, 4), wound(a, 32, 48, 4, 12, 4)
    leg, leg2 = wound(a, 0, 16, 4, 12, 4), wound(a, 16, 48, 4, 12, 4)
    top = lambda x, y, w: a[y:y + 4, x:x + w][::-1]
    shirt, t0 = capped(shirt, top(28, 16, 8), top(20, 16, 8))
    (arm, t1), (arm2, _) = capped(arm, top(44, 16, 4), top(48, 16, 4)), capped(arm2, top(36, 48, 4), top(40, 48, 4))
    (leg, t2), (leg2, _) = capped(leg, top(4, 16, 4), top(8, 16, 4)), capped(leg2, top(20, 48, 4), top(24, 48, 4))
    c = lambda k, q: paint(f"{name} {k}", q, .8, .2)
    who = Person(name, dict(body=c("shirt", shirt), body_sides=(8, 4, 8, 4), arm=(c("arm0", arm2), c("arm1", arm)), leg=(c("leg0", leg2), c("leg1", leg)), tall=(t0, t1, t2)))
    who.head.append((box(name + " skull", lit(name + " face", wound(a, 0, 0, 8, 8, 8), glow), 8, 8, 8, (8, 8, 8, 8)), place()))
    who.head.append((card(name + " hair", paint(name + " hair", a[0:8, 8:16, :3], .9, .1), 7.9, 7.9), place(0, 0, 8.02, rot(X, -90))))
    who.head.append((card(name + " chin", paint(name + " chin", a[0:8, 16:24, :3], .9, .1), 7.9, 7.9), place(0, 0, -.02, rot(X, 90))))
    return who


def villager(kind, name, pale=1.0, glow=0.0):
    t = Path(TEX) / "entity/villager"
    a, b = skin_of(t / "villager.png"), skin_of(t / f"type/{kind}.png")
    d = paled(P.over(a, b), pale)
    back = np.concatenate([paled(wound4(d, 16, 20, 8, 12, 6), 1), np.zeros((8, 28, 4))])
    long = P.over(back, paled(P.wound4(b, 0, 38, 8, 20, 6), pale))
    cloth = paled(b[44:58, 0:28][None], pale)[0]
    cloth = cloth[cloth[..., 3] > 200][:, :3].mean(0)
    robe = np.where(long[12:, :, 3:] > 127, long[12:, :, :3], speckle(cloth * .8, 28, 8, .08, 3))
    flesh = paled(P.FLESH[None, None], pale)[0, 0]
    arm = wound(d, 44, 22, 4, 8, 4)
    sleeve = np.concatenate([arm, speckle(flesh, 16, 4, .05, 2)])
    neck = d[20:26, 22:30, :3][::-1]
    top, t0 = capped(long[:12, :, :3], neck * .6, neck)
    sleeve, t1 = capped(sleeve, d[22:26, 48:52, :3], speckle(flesh, 4, 4, .05, 3))
    c = lambda k, q: paint(f"{name} {k}", q, .85, .15)
    wool, trousers = c("sleeve", sleeve), c("leg", wound(d, 0, 22, 4, 12, 4))
    who = P.Robed(name, dict(body=c("coat", top), body_sides=(8, 6, 8, 6), arm=(wool, wool), leg=(trousers, trousers), tall=(t0, t1, 1.0)), 6.0, c("robe", robe))
    who.head.append((box(name + " skull", lit(name + " face", wound(d, 0, 0, 8, 10, 8), glow), 8, 8, 10, (8, 8, 8, 8)), place()))
    who.head.append((card(name + " crown", c("crown", d[0:8, 8:16, :3]), 7.9, 7.9), place(0, 0, 10.02, rot(X, -90))))
    who.head.append((box(name + " nose", c("nose", np.roll(d[2:6, 24:32, :3], -2, axis=1)), 2, 2, 4, (2, 2, 2, 2)), place(0, -5, -1)))
    return who


wound4 = P.wound4

# ---- the telephone

WIDE, TALL, THICK = 5.0, 5.0 * 16 / 9, .7


def frame(centre, up, face):
    """Columns: to the right for who reads it, up, out of the screen; and where it is."""
    n = unit(face)
    u = unit(np.asarray(up, float) - n * (n @ np.asarray(up, float)))
    m = np.eye(4)
    m[:3, 0], m[:3, 1], m[:3, 2], m[:3, 3] = np.cross(u, n), u, n, centre
    return m


def phone(m, shell, screen):
    """Pieces: points, faces, picture places, material."""
    w, h, t = WIDE / 2 + .22, TALL / 2 + .30, THICK
    c = np.array([(x, y, z) for z in (-t, 0) for x, y in ((-w, -h), (w, -h), (w, h), (-w, h))])
    f = [(3, 2, 1, 0), (4, 5, 6, 7), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)]
    s = np.array([(-WIDE / 2, -TALL / 2, .04), (WIDE / 2, -TALL / 2, .04), (WIDE / 2, TALL / 2, .04), (-WIDE / 2, TALL / 2, .04)])
    q = lambda v: v @ m[:3, :3].T + m[:3, 3]
    return [(q(c), f, [[(.5, .5)] * 4] * 6, shell), (q(s), [(0, 1, 2, 3)], [[(0, 0), (1, 0), (1, 1), (0, 1)]], screen)]


# ---- how they stand. A posture is made of numbers that can be mixed.

def mix(a, b, k):
    if isinstance(a, dict):
        return {q: mix(a[q], b[q], k) for q in a}
    return np.asarray(a, float) * (1 - k) + np.asarray(b, float) * k


WAIT = dict(hip=(0, 0, 0), chest=(0, 1, 0), head=(0, 3, 0), shrug=(0, 0), handL=(6.2, -.7, -11.9), handR=(-6.2, -.7, -11.9), elbowL=(.1, 1, -.2), elbowR=(-.1, 1, -.2), phone=(0, -8.8, 18.8), tip=(0, .70, .72))
READY = dict(WAIT, head=(0, -10, 0), handL=(3.6, -7.9, -6.0), handR=(-3.6, -7.9, -6.0), elbowL=(.6, .5, -1), elbowR=(-.6, .5, -1), chest=(0, -1, 0))
HOLD = (
    dict(WAIT, hip=(0, .4, -.15), chest=(0, 9, 0), head=(0, 36, 0), shrug=(.4, .4), handL=(3.2, -8.3, -6.1), handR=(-3.2, -8.3, -6.1), elbowL=(.6, .5, -1), elbowR=(-.6, .5, -1), phone=(0, -9.5, 19.0)),
    dict(WAIT, hip=(0, .4, -.15), chest=(-4, 10, 1), head=(3, 38, -4), shrug=(.3, .6), handL=(3.3, -8.3, -6.1), handR=(-3.0, -7.6, -5.2), elbowL=(.6, .5, -1), elbowR=(-.8, .4, -.8), phone=(.4, -9.5, 19.0)),
    dict(WAIT, hip=(0, .3, -.1), chest=(6, 8, -1), head=(-4, 34, 3), shrug=(0, .5), handL=(6.4, .3, -11.8), handR=(-3.6, -8.4, -5.8), elbowL=(.1, 1, -.2), elbowR=(-.6, .5, -1), phone=(-.9, -9.5, 19.2)),
)


def ease(k):
    k = min(1, max(0, k))
    return k * k * (3 - 2 * k)


def held(kind, u):
    """With it in his hands; u runs from 0 to 1 while his thumb pushes the next film up."""
    p = {k: np.array(v, float) for k, v in HOLD[kind].items()}
    if kind == 1:
        up = ease(u / .28) - ease((u - .34) / .3)
        p["handR"] = p["handR"] + np.array([-.1, -.5 * up, 2.9 * up])
        p["head"] = p["head"] + np.array([0, -2.0 * up, 0])
    else:
        s = np.sin(2 * np.pi * u)
        p["head"] = p["head"] + np.array([1.2 * s, .9 * np.cos(2 * np.pi * u), 0])
        p["handR"] = p["handR"] + np.array([0, 0, .35 * s])
    return p


def given(kind, u):
    """u: seconds since it was given to him. First he waits, then his hands come up, then his head falls."""
    if u < -.42:
        return dict(WAIT)
    if u < 0:
        return mix(WAIT, READY, ease((u + .42) / .40))
    p = mix(READY, HOLD[kind], ease(u / .42))
    k = np.clip((u - .10) / .26, 0, 1)
    fall = k * k if k < 1 else 1 + .16 * np.exp(-(u - .36) * 9) * np.sin((u - .36) * 17)  # it drops, and swings a little
    p["head"] = mix(READY["head"], HOLD[kind]["head"], fall)
    p["chest"] = mix(READY["chest"], HOLD[kind]["chest"], ease((u - .12) / .42))
    return p


def rigged(p):
    return dict(hip=tuple(p["hip"]), chest=tuple(p["chest"]), head=tuple(p["head"] + np.array([0, 0, 0])), shrug=tuple(p["shrug"]), pelvis=(0, 0, 0),
                arms=({"hand": p["handL"], "elbow": p["elbowL"]}, {"hand": p["handR"], "elbow": p["elbowR"]}),
                legs=({"foot": (2, 0, 0)}, {"foot": (-2, 0, 0)}))


def phone_at(p):
    f = p["tip"]
    return frame(p["phone"], (0, -f[1], f[2] * 1.3), (0, f[2], f[1]))


class Folk:
    """One of them, in any posture, as one mesh."""

    def __init__(self, skin, shell, screen, pale=PALE, glow=.42, name=None):
        name = name or skin
        make = (lambda g: villager(skin[2:], name + g[0], pale, g[1])) if skin.startswith("v:") else (lambda g: player(skin, name + g[0], pale, g[1]))
        self.who = make(("", glow))
        self.shell, self.screen = shell, screen
        self.all = [l.ob for l in [self.who.body, *self.who.arms, *self.who.legs] + ([self.who.robe] if hasattr(self.who, "robe") else [])]
        self.heads = [o for o, _ in self.who.head]
        for o in self.all + self.heads:
            bpy.context.scene.collection.objects.unlink(o)
        self.shapes = {}
        self.name = name
        # with the lamp of the telephone on his face, and without
        self.face = next(m for o in self.heads for m in o.data.materials if "face" in m.name)
        self.dark = self.face.copy()
        self.dark.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 0

    def mesh(self, p, has=True, into=None):
        w = self.who
        w.lay(rigged(p))
        m = np.eye(4)
        m[:3, :3], m[:3, 3] = w.head_way, w.head_at
        co = []
        for o in self.all:
            co.append(points(o))
        for o, local in w.head:
            q = m @ local
            co.append(points(o) @ q[:3, :3].T + q[:3, 3])
        tail = phone(phone_at(p), self.shell, self.screen) if has else []
        base = self.shapes.get(has)
        if base is None:
            faces, uv, mats, which, n, smooth = [], [], [], [], 0, []
            for o, c in zip(self.all + self.heads, co):
                d = o.data
                mats.append(d.materials[0] if has or d.materials[0] != self.face else self.dark)
                l = np.empty(len(d.loops) * 2, np.float32)
                d.uv_layers[0].uv.foreach_get("vector", l)
                uv.append(l.reshape(-1, 2))
                for f in d.polygons:
                    faces.append([v + n for v in f.vertices])
                    which.append(len(mats) - 1)
                    smooth.append(f.use_smooth)
                n += len(c)
            for c, f, u, mat in tail:
                mats.append(mat)
                for a, b in zip(f, u):
                    faces.append([v + n for v in a])
                    uv.append(np.array(b, np.float32))
                    which.append(len(mats) - 1)
                    smooth.append(False)
                n += len(c)
            base = bpy.data.meshes.new(self.name)
            base.from_pydata([(0, 0, 0)] * n, [], faces)
            base.uv_layers.new(name="uv").uv.foreach_set("vector", np.concatenate(uv).ravel())
            for mat in mats:
                base.materials.append(mat)
            base.polygons.foreach_set("material_index", which)
            base.polygons.foreach_set("use_smooth", smooth)
            self.shapes[has] = base
        me = into or base.copy()
        me.vertices.foreach_set("co", np.concatenate(co + [t[0] for t in tail]).astype(np.float32).ravel())
        me.update()
        return me

    @lru_cache(None)
    def given(self, kind, step):
        """step: thirtieths of a second."""
        u = step / 30
        return self.mesh(given(kind, u), u >= 0)

    @lru_cache(None)
    def held(self, kind, step, of=20):
        return self.mesh(held(kind, step / of))


def points(o):
    c = np.empty(len(o.data.vertices) * 3, np.float32)
    o.data.vertices.foreach_get("co", c)
    return c.reshape(-1, 3).astype(float)
