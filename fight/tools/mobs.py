"""Enemies of the Twilight Forest mod, put together from the mod's own sources: no shape and no picture of it is kept here.

`Mob` reads the boxes out of a model class (as Java) and gives each part its place. Inside a mob everything is as in the game (y down, it looks to -z); outside, z is up and people look to -y.
"""
import math
import re
import sys
from functools import lru_cache
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / "bed/tools"), str(ROOT / "genius/tools")]
import rig  # noqa: E402
import village as V  # noqa: E402

SRC = TF = None  # where the mod's sources and its pictures are
C = np.array([[1, 0, 0, 0], [0, 0, 1, 0], [0, -1, 0, 24], [0, 0, 0, 1.0]])  # from the game's directions to ours


def begin(tex, src, pictures):
    """Textures of the game, the mod's sources, the mod's pictures."""
    global SRC, TF
    V.TEX, SRC, TF = str(tex), Path(src), Path(pictures) / "assets/twilightforest/textures"

    @lru_cache(None)
    def texture(name):
        f = Path(tex) / f"{name}.png"
        k = name.split("/")[-1]
        if k.startswith("tf_"):
            f = TF / "block" / f"{k[3:]}.png"
        a = np.array(Image.open(f).convert("RGBA"), float)
        return a[:a.shape[1]] if name.startswith("block/") else a
    V.texture = texture


# ---- reading a model

NUM = re.compile(r"(?<![\w.])(\d+(?:\.\d+)?)F\b")


def value(s, names=None):
    s = NUM.sub(r"\1", s)
    s = s.replace("Mth.DEG_TO_RAD", str(math.pi / 180)).replace("Mth.HALF_PI", str(math.pi / 2)).replace("Mth.PI", str(math.pi)).replace("CubeDeformation.NONE", "0")
    s = re.sub(r"new CubeDeformation\(([^)]*)\)", r"(\1)", s)
    return eval(s.strip(), {"__builtins__": {}}, dict(names or {}, deformation=.25))


def call(s, i):
    """What is between the bracket at i and its end, and where that is."""
    d, k = 0, i
    while True:
        d += {"(": 1, ")": -1}.get(s[k], 0)
        if d == 0:
            return s[i + 1:k], k
        k += 1


def comma(s):
    out, d, last = [], 0, 0
    for k, c in enumerate(s):
        d += {"(": 1, ")": -1}.get(c, 0)
        if c == "," and d == 0:
            out.append(s[last:k])
            last = k + 1
    return out + [s[last:]]


def cubes(chain):
    out, uv, mirror, i = [], (0, 0), False, 0
    for m in re.finditer(r"\.(texOffs|addBox|mirror)\(", chain):
        a, _ = call(chain, m.end() - 1)
        if m[1] == "mirror":
            mirror = True
        elif m[1] == "texOffs":
            uv = tuple(value(q) for q in comma(a))
        else:
            v = [value(q) for q in comma(a)]
            out.append((uv, v[:3], v[3:6], v[6] if len(v) > 6 else 0.0, mirror))
    return out


def pose(s):
    m = re.search(r"PartPose\.(\w+)", s)
    if m[1] == "ZERO":
        return (0, 0, 0), (0, 0, 0)
    v = [value(q) for q in comma(call(s, s.index("(", m.end()))[0])]
    return tuple(v[:3]), tuple(v[3:6]) if len(v) > 3 else (0, 0, 0)


BIPED = {"head": (None, [((0, 0), (-4, -8, -4), (8, 8, 8), 0, False)], (0, 0, 0), (0, 0, 0)), "hat": ("head", [((32, 0), (-4, -8, -4), (8, 8, 8), .5, False)], (0, 0, 0), (0, 0, 0)),
         "body": (None, [((16, 16), (-4, 0, -2), (8, 12, 4), 0, False)], (0, 0, 0), (0, 0, 0)), "right_arm": (None, [((40, 16), (-3, -2, -2), (4, 12, 4), 0, False)], (-5, 2, 0), (0, 0, 0)),
         "left_arm": (None, [((40, 16), (-1, -2, -2), (4, 12, 4), 0, True)], (5, 2, 0), (0, 0, 0)), "right_leg": (None, [((0, 16), (-2, 0, -2), (4, 12, 4), 0, False)], (-1.9, 12, 0), (0, 0, 0)),
         "left_leg": (None, [((0, 16), (-2, 0, -2), (4, 12, 4), 0, True)], (1.9, 12, 0), (0, 0, 0))}


def read(name, method="create"):
    """{part: (what it hangs on, boxes, where, how it is turned)} and the size of the picture."""
    s = (SRC / f"twilightforest/client/model/entity/{name}.java").read_text()
    s = re.sub(r"//[^\n]*", "", s)
    k = s.index("{", s.index(f"LayerDefinition {method}("))
    d, e = 0, k
    while True:
        d += {"{": 1, "}": -1}.get(s[e], 0)
        if d == 0:
            break
        e += 1
    body, parts, names = s[k + 1:e], {}, {}
    if "HumanoidModel.createMesh" in body:
        parts.update(BIPED)
    for line in body.split(";"):
        m = re.search(r"(?:PartDefinition (\w+) = )?(\w+)((?:\.getChild\(\"\w+\"\))?)\s*\.addOrReplaceChild\(", line)
        if not m:
            continue
        a = comma(call(line, m.end() - 1)[0])
        part = a[0].strip().strip('"')
        up = re.search(r'getChild\("(\w+)"\)', m[3])
        up = up[1] if up else names.get(m[2])
        parts[part] = (up, cubes(",".join(a[1:-1])), *pose(a[-1]))
        if m[1]:
            names[m[1]] = part
    w, h = re.search(r"LayerDefinition\.create\(\w+, (\d+), (\d+)\)", body).groups()
    deg = math.pi / 180
    if name == "AlphaYetiModel":
        for n, (high, z) in enumerate(((-58, 35), (-46, 15), (-36, -5)), 1):
            for side, x, y, x0, x1, tx in (("left", -24, -8, -9, -14, -8), ("right", 24, 0, -1, -2, 8)):
                f = -1 if side == "left" else 1
                parts[f"{side}_horn_{n}"] = ("body", [((0, 108), (x0, -5, -5), (10, 10, 10), 0, False)], (x, high, y), (0, f * 30 * deg, -f * z * deg))
                parts[f"{side}_horn_{n}_top"] = (f"{side}_horn_{n}", [((40, 108), (x1, -4, -4), (18, 8, 8), 0, False)], (tx, 0, 0), (0, f * 20 * deg, -f * z * deg))
    if name == "SnowQueenModel":
        for kind, (tuv, box) in dict(front=((28, 30), ((-4.5, -.5, -.5), (9, 1, 1))), side=((28, 28), ((-3.5, -.5, -.5), (7, 1, 1)))).items():
            for i, (deep, off, a) in enumerate(((-1, -4, 10), (0, 4, -10))):
                me = f"crown_{kind}_{i}"
                parts[me] = ("hat", [(tuv, *box, 0, False)], (0, -6, off) if kind == "front" else (off, -6, 0), (0, 0, 0) if kind == "front" else (0, math.pi / 2, 0))
                for sp, u, x, y, hh, r in (("4", (48, 27), 0, -3.5, 4, (a * 1.5, 0, 0)), ("3l", (52, 28), -2.5, -2.5, 3, (a, 0, -10)), ("3r", (52, 28), 2.5, -2.5, 3, (a, 0, 10))):
                    parts[f"{me}_{sp}"] = (me, [(u, (-.5, y, deep), (1, hh, 1), 0, False)], (x, 0, 0), tuple(v * deg for v in r))
    if name == "UrGhastModel":
        spots = [((4.5, 7, 4.5), 0), ((-4.5, 7, 4.5), 0), ((0, 7, 0), 0), ((5.5, 7, -4.5), 0), ((-5.5, 7, -4.5), 0), ((-7.5, 3.5, -1), 45), ((-7.5, -1.5, 3.5), 60), ((7.5, 3.5, -1), -45), ((7.5, -1.5, 3.5), -60)]
        for i, (at, z) in enumerate(spots):
            t = f"tentacle_{i}"
            parts[t] = ("body", [((i % 3, 0), (-1.5, 0, -1.5), (3, 5, 3), 0, False)], at, (0, 0, z * deg))
            for up, me, v in ((t, t + "_1", 0), (t + "_1", t + "_2", 4), (t + "_2", t + "_3", 9)):
                parts[me] = (up, [((i % 4, v), (-1.5, 1, -1.5), (3, 4, 3), 0, False)], (0, 4, 0), (0, 0, 0))
    return parts, (int(w), int(h))


# ---- boxes with the game's way of putting a picture on them

def boxes(name, cubes_, size, mat, k=C):
    """k: turns what is inside into the directions one wants."""
    co, fc, uv = [], [], []
    W, H = size
    for (u, v), lo, (w, h, d), grow, mirror in cubes_:
        if w * h * d == 0:
            continue
        lo = np.array(lo, float) - grow
        hi = lo + np.array([w, h, d]) + 2 * grow
        x0, x1 = (hi[0], lo[0]) if mirror else (lo[0], hi[0])
        (y0, y1), (z0, z1) = (lo[1], hi[1]), (lo[2], hi[2])
        # each side: its corners as one looks at the picture (above left, above right, below right, below left), and where in the picture
        for c, (a, b, e, f) in (
                (((x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)), (u + d, v + d, w, h)),
                (((x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)), (u + 2 * d + w, v + d, w, h)),
                (((x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)), (u, v + d, d, h)),
                (((x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)), (u + d + w, v + d, d, h)),
                (((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)), (u + d, v, w, d)),
                (((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)), (u + d + w, v, w, d))):
            n = len(co)
            q = [(a, b), (a + e, b), (a + e, b + f), (a, b + f)]
            mx, my = a + e / 2, b + f / 2
            q = [((mx + (s - mx) * .998) / W, 1 - (my + (t - my) * .998) / H) for s, t in q]
            fc.append((n, n + 1, n + 2, n + 3))
            co += [tuple(k[:3, :3] @ np.array(p) + 0) for p in c]
            uv += q
    return rig.mesh(name, co, fc, uv, mat, False) if co else None


def mc(at=(0, 0, 0), r=(0, 0, 0), scale=1.0):
    """The game's way to turn a part: around z, y, x."""
    (a, b, c) = r
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    m = np.eye(4)
    m[:3, :3], m[:3, 3] = Z @ Y @ X * scale, at
    return m


ONLY = np.eye(4)
ONLY[:3, :3] = C[:3, :3]


def picture(name, glow=0.0, rough=.75, alpha=None):
    a = np.array(Image.open(TF / f"{name}.png").convert("RGBA"), float)
    if alpha is not None:
        a[..., 3] *= alpha
    return rig.paint(name, a, rough, .2, clear=True, glow=glow)


class Mob:
    def __init__(self, model, skin, scale=1.0, leave=(), glow=0.0, method="create", alpha=None, only=None, other=None):
        self.parts, size = read(model, method)
        for n, c in (other or {}).items():  # other boxes than the ones that are written there
            self.parts[n] = (self.parts[n][0], c, *self.parts[n][2:])
        self.scale = scale
        self.mat = picture(skin, glow, alpha=alpha) if isinstance(skin, str) else skin
        self.ob = {}
        for n, (_, c, _, _) in self.parts.items():
            if c and n not in leave and (only is None or n in only):
                o = boxes(f"{model} {n}", c, size, self.mat, ONLY)
                if o:
                    self.ob[n] = o
        self.at = {}

    def lay(self, home, turns=None, moves=None):
        """home: a 4x4 in our directions; turns: {part: (x, y, z) in degrees, as in the game}; moves: {part: how far from where it is}."""
        turns, moves = turns or {}, moves or {}
        base = np.asarray(home) @ np.diag([self.scale] * 3 + [1]) @ C
        self.at = {}
        back = np.eye(4)
        back[:3, :3] = C[:3, :3].T
        for n, (up, _, at, r) in self.parts.items():
            if n in turns:
                r = tuple(math.radians(v) for v in turns[n])
            m = self.at[up] if up else base
            self.at[n] = m @ mc(np.array(at) + np.array(moves.get(n, (0, 0, 0))), r)
        for n, o in self.ob.items():
            o.matrix_world = Matrix((self.at[n] @ back).tolist())

    def spot(self, part, p):
        """Where a point of a part is, in our directions."""
        return (self.at[part] @ np.array([*p, 1.0]))[:3]

    def hide(self, yes=True):
        for o in self.ob.values():
            o.hide_render = yes


def home(at=(0, 0, 0), yaw=0, pitch=0, roll=0, scale=1.0):
    m = np.eye(4)
    m[:3, :3], m[:3, 3] = rig.turn(yaw, pitch, roll) * scale, at
    return m


# ---- the minotaur has joints like our people

def bull(scale=1.45):
    a = np.array(Image.open(TF / "entity/minotaur.png").convert("RGBA"), float)
    w = rig.wound
    top = lambda x, y, n: a[y:y + 4, x:x + n][::-1]
    flip = lambda q: np.roll(q[:, ::-1], 0, axis=1)
    body, t0 = rig.capped(w(a, 16, 16, 8, 12, 4), top(28, 16, 8), top(20, 16, 8))
    arm, t1 = rig.capped(w(a, 40, 16, 4, 12, 4), top(44, 16, 4), top(48, 16, 4))
    leg, t2 = rig.capped(w(a, 0, 16, 4, 12, 4), top(4, 16, 4), top(8, 16, 4))
    def other(q, t):  # the left one is the right one in a mirror: front, left, back, right -> front, right, back, left
        q = q.copy()
        n = round(q.shape[0] * t)
        k = q.shape[1] // 4
        f, l, b, r = (q[:n, i * k:(i + 1) * k, :][:, ::-1] for i in range(4))
        q[:n] = np.concatenate([f, r, b, l], 1)
        return q
    m = lambda n, q: rig.paint("bull " + n, q, .85, .15)
    who = rig.Person("bull", dict(body=m("body", body), body_sides=(8, 4, 8, 4), arm=(m("arm0", other(arm, t1)), m("arm1", arm)), leg=(m("leg0", other(leg, t2)), m("leg1", leg)), tall=(t0, t1, t2)))
    parts, size = read("MinotaurModel")
    skin = picture("entity/minotaur")
    at = {}
    flat = C.copy()
    flat[2, 3] = 0
    back = np.eye(4)
    back[:3, :3] = C[:3, :3].T
    for n, (up, c, p, r) in parts.items():
        if n in ("body", "right_arm", "left_arm", "right_leg", "left_leg", "hat"):
            continue
        at[n] = (at[up] if up else flat) @ mc(p, r)
        who.head.append((boxes("bull " + n, c, size, skin, ONLY), at[n] @ back))
    who.scale = scale
    return who
