"""People of Minecraft whose joints bend like real ones.

Their bodies are the boxes of the game, with its sharp edges. But an arm, a leg and a back are one skin drawn along a curve that goes through the joint, so they bend on the way.
The pictures on them are the pixels of the game. One unit is one pixel of a skin; people look towards -y, up is z.
"""
import math
from pathlib import Path

import bpy
import numpy as np
from PIL import Image

MONO = False  # everything in grey
X, Y, Z = np.eye(3)


def unit(v):
    v = np.asarray(v, float)
    return v / max(1e-9, np.linalg.norm(v))


def rot(axis, degrees):
    a, (x, y, z) = math.radians(degrees), unit(axis)
    c, s = math.cos(a), math.sin(a)
    k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    return np.eye(3) + s * k + (1 - c) * k @ k


def turn(yaw=0, pitch=0, roll=0):
    """yaw: to his own left; pitch: nod down; roll: tilt towards his own left shoulder."""
    return rot(Z, yaw) @ rot(X, pitch) @ rot(Y, roll)


def split(r):
    """The axis and the degrees of a turn."""
    a = math.acos(np.clip((np.trace(r) - 1) / 2, -1, 1))
    if a < 1e-6:
        return Z, 0.0
    return unit([r[2, 1] - r[1, 2], r[0, 2] - r[2, 0], r[1, 0] - r[0, 1]]), math.degrees(a)


# ---- what things are made of

def grey(a):
    a = np.asarray(a, float)
    return np.repeat((a[..., :3] @ [0.30, 0.59, 0.11])[..., None], 3, -1)


def image(name, a):
    a = np.asarray(a, float)
    if MONO:
        a = np.concatenate([grey(a), a[..., 3:]], -1)
    h, w = a.shape[:2]
    if a.shape[2] == 3:
        a = np.concatenate([a, np.full((h, w, 1), 255.0)], -1)
    im = bpy.data.images.new(name, w, h, alpha=True)
    im.pixels.foreach_set((a[::-1] / 255).astype(np.float32).ravel())
    im.pack()
    return im


def paint(name, a, rough=0.75, shine=0.25, glow=0.0, clear=False):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links
    b = n["Principled BSDF"]
    t = n.new("ShaderNodeTexImage")
    t.image, t.interpolation = image(name, a), "Closest"
    t.extension = "EXTEND"  # the edge of a picture never shows what is on its other side
    l.new(t.outputs[0], b.inputs["Base Color"])
    b.inputs["Roughness"].default_value = rough
    b.inputs["Specular IOR Level"].default_value = shine
    if glow:
        l.new(t.outputs[0], b.inputs["Emission Color"])
        b.inputs["Emission Strength"].default_value = glow
    if clear:
        l.new(t.outputs[1], b.inputs["Alpha"])
    return m


def speckle(colour, w, h, much=0.06, seed=0):
    """Plain, but with the grain the game's textures have."""
    r = np.random.default_rng(seed)
    return np.clip(np.array(colour, float) * (1 + much * r.choice([-1.6, -0.7, 0, 0, 0.5, 1], (h, w, 1))), 0, 255)


# ---- shapes

def mesh(name, co, faces, uv, mat, smooth=True):
    m = bpy.data.meshes.new(name)
    m.from_pydata([tuple(c) for c in co], [], faces)
    layer = m.uv_layers.new(name="uv")
    layer.uv.foreach_set("vector", np.asarray(uv, np.float32).ravel())
    m.materials.append(mat)
    m.polygons.foreach_set("use_smooth", [smooth] * len(m.polygons))
    o = bpy.data.objects.new(name, m)
    bpy.context.scene.collection.objects.link(o)
    return o


ARC = (0.0, 0.35, 0.75, 1.0)  # from the middle of a corner to its end
SIDE = (0.06, 0.3, 0.7, 0.94)


def ring(w, d, r):
    """A square with round corners, beginning at the front left corner; for each point also the side and how far along it is."""
    r = min(r, w * 0.499, d * 0.499)
    out, where = [], []
    for s, (along, off) in enumerate(((w, d), (d, w), (w, d), (d, w))):
        a, b = along / 2, off / 2
        line = []
        for f in ARC[:-1]:
            t = math.pi / 4 * (1 - f)
            line.append((-a + r - r * math.sin(t), -b + r - r * math.cos(t)))
        line.append((-a + r, -b))
        line += [(-a + r + (along - 2 * r) * f, -b) for f in SIDE]
        line.append((a - r, -b))
        for f in ARC[-2:0:-1]:
            t = math.pi / 4 * (1 - f)
            line.append((a - r + r * math.sin(t), -b + r - r * math.cos(t)))
        for x, y in line:
            for _ in range(s):
                x, y = -y, x
            out.append((x, y))
        where += [(s, (p[0] + a) / along) for p in line]
    return np.array(out), where


COUNT = len(ring(4, 4, 1)[0])


class Loft:
    """A skin over many rings. Its picture is wound around it once: front, his left, back, his right."""

    def __init__(self, name, mat, size, ts, sides, cap=(0.5, 0.5), down=False):
        """size: how many of the picture's points belong to the four sides and to its height; ts: where the rings are, 0 to 1."""
        self.ts = np.asarray(ts, float)
        _, where = ring(4, 4, 0.06)
        widths = np.array(sides, float) / sum(sides)
        begin = np.concatenate([[0], np.cumsum(widths)])
        us = np.array([begin[s] + widths[s] * f for s, f in where] + [1.0])
        n, m = len(self.ts), COUNT
        faces, uv = [], []
        tall = size  # the part of the picture's height that is the wound part; below it are the ends
        v = lambda t: 1 - tall * (.001 + .998 * (t if down else 1 - t))
        for i in range(n - 1):
            for j in range(m):
                k = (j + 1) % m
                faces.append((i * m + j, i * m + k, (i + 1) * m + k, (i + 1) * m + j))
                a, b = us[j], us[j + 1]
                uv += [(a, v(self.ts[i])), (b, v(self.ts[i])), (b, v(self.ts[i + 1])), (a, v(self.ts[i + 1]))]
        flat, _ = ring(1, 1, 0.1)
        for i, order in ((0, range(m - 1, -1, -1)), (n - 1, range(m))):
            faces.append(tuple(i * m + j for j in order))
            half = 0.5 if i else 0.0
            for j in order:
                x, y = flat[j] * 0.96 + 0.5
                uv.append(((x + 2 * half) / 2, (1 - tall) * (.004 + .992 * (1 - y))) if tall < 1 else (us[j], v(self.ts[i])))
        self.ob = mesh(name, np.zeros((n * m, 3)), faces, uv, mat)
        for e in list(self.ob.data.polygons)[-2:]:  # the two ends are flat
            e.use_smooth = False

    def lay(self, at, side, back, ws, ds, rs):
        co = np.concatenate([p + ring(w, d, r)[0] @ np.stack([a, b]) for p, a, b, w, d, r in zip(at, side, back, ws, ds, rs)])
        self.ob.data.vertices.foreach_set("co", co.astype(np.float32).ravel())
        self.ob.data.update()
        return self


def ends(n, long, r0, r1):
    """Rings for something of this length whose ends are round, and by how much each is drawn in."""
    s, inn = [], []
    for q, sign in ((r0, 1), (r1, -1)):
        part = [(0.0, q + 0.35 * max(q, 0.3)), (0.0, q)] + [(q * (1 - math.cos(a)), q * (1 - math.sin(a))) for a in (0.4, 0.8, 1.2, math.pi / 2)] if q else [(0.0, 0.3), (0, 0.0)]
        if sign < 0:
            part = [(long - a, b) for a, b in part[::-1]]
        else:
            part += [(a, 0.0) for a in np.linspace(max(q, 0.02), long - max(r1, 0.02), n + 2)[1:-1]]
        s += [p[0] for p in part]
        inn += [p[1] for p in part]
    return np.array(s) / long, np.array(inn)


def curve(points, cuts):
    """Through the points, but round at the corners. Gives a function of 0..1 for the place and the direction."""
    p = [np.asarray(q, float) for q in points]
    line = [p[0]]
    for i in range(1, len(p) - 1):
        a, b = p[i - 1] - p[i], p[i + 1] - p[i]
        ca = min(cuts[i - 1], 0.49 * np.linalg.norm(a) if i > 1 else 0.95 * np.linalg.norm(a))
        cb = min(cuts[i - 1], 0.49 * np.linalg.norm(b) if i < len(p) - 2 else 0.95 * np.linalg.norm(b))
        q0, q2 = p[i] + unit(a) * ca, p[i] + unit(b) * cb
        for t in np.linspace(0, 1, 15):
            line.append((1 - t) ** 2 * q0 + 2 * t * (1 - t) * p[i] + t * t * q2)
    line.append(p[-1])
    line = np.array(line)
    keep = np.concatenate([[True], np.linalg.norm(np.diff(line, axis=0), axis=1) > 1e-6])
    line = line[keep]
    far = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(line, axis=0), axis=1))])
    fine = np.linspace(0, far[-1], 160)
    at = np.stack([np.interp(fine, far, line[:, k]) for k in range(3)], 1)
    way = np.gradient(at, axis=0)
    way /= np.linalg.norm(way, axis=1)[:, None]
    return at, way, fine / far[-1], far[-1]


def carry(way, start, side):
    """The sideways direction along a curve, without any twist that is not needed."""
    out = np.zeros_like(way)
    side = unit(side - way[start] * (side @ way[start]))
    out[start] = side
    for steps in (range(start + 1, len(way)), range(start - 1, -1, -1)):
        s = side
        for i in steps:
            s = unit(s - way[i] * (s @ way[i]))
            out[i] = s
    return out


def pick(ts, fine, *lines):
    return [np.stack([np.interp(ts, fine, l[:, k]) for k in range(3)], 1) for l in lines]


def reach(a, b, la, lb, pole):
    """Where the elbow is when the hand is there."""
    v = b - a
    far = np.linalg.norm(v)
    if far > (la + lb) * 0.997:
        b = a + v / far * (la + lb) * 0.997
        v, far = b - a, (la + lb) * 0.997
    along = (la * la - lb * lb + far * far) / (2 * far)
    high = math.sqrt(max(0, la * la - along * along))
    d = unit(v)
    p = unit(np.asarray(pole, float) - d * (np.asarray(pole, float) @ d))
    return a + d * along + p * high, b


# ---- a body

EDGE = 0.10  # nearly sharp: only so much that the light catches it


class Person:
    """The body of the game: a box for the back, boxes for arms and legs, no fingers, no neck. But a back, an elbow and a knee bend on the way,
    in a curve, and not only where the limb begins. `lay` takes a pose: see POSE for what is in one."""

    hips, back, deep = 12.0, 12.0, 4.0
    upper, lower = 4.2, 5.8  # from the shoulder to the elbow, from there to the end of the arm
    thigh, shin = 6.0, 6.0

    def __init__(self, name, clothes, deep=4.0):
        self.name, self.deep = name, deep
        c = clothes
        self.body_s, self.body_i = ends(30, self.back, EDGE, EDGE)
        tall = c.get("tall", (1.0, 1.0, 1.0))  # how much of the pictures is wound around: body, arms, legs; the rest are the ends
        self.body = Loft(name + " body", c["body"], tall[0], self.body_s, c["body_sides"])
        self.limb_s, self.limb_i = ends(40, 12.0, EDGE, EDGE)
        self.arms = [Loft(f"{name} arm {k}", c["arm"][k], tall[1], self.limb_s, (1, 1, 1, 1), down=True) for k in (0, 1)]
        self.legs = [Loft(f"{name} leg {k}", c["leg"][k], tall[2], self.limb_s, (1, 1, 1, 1), down=True) for k in (0, 1)]
        self.tie = None
        if "tie" in c:
            self.tie_s, self.tie_i = ends(24, 8.0, 0.05, 0.05)
            self.tie = Loft(name + " tie", c["tie"], 1.0, self.tie_s, (4, 1, 4, 1), down=True)
        self.hands = [None, None]  # where they are and where they point
        self.head = []  # what is fixed to the head, in its own directions

    def lay(self, pose):
        from mathutils import Matrix
        p = dict(POSE, **pose)
        size, home = p["size"], np.array(p["at"], float)
        whole = turn(*p["turn"])
        put = lambda q: home + whole @ np.asarray(q, float) * size
        way = lambda q: whole @ np.asarray(q, float)

        def lay(loft, at, a, b, w, d):
            loft.lay([put(q) for q in at], [way(q) for q in a], [way(q) for q in b], np.maximum(w, 0.05) * size, np.maximum(d, 0.05) * size, [EDGE * size] * len(at))

        hip = np.array([0, 0, self.hips]) + p["hip"]
        r0, r1 = turn(*p["pelvis"]), turn(*p["chest"])
        axis, much = split(r1 @ r0.T)
        # the back bends between the hips and the ribs
        steps = 80
        spine, frames, at = [], [], hip.copy()
        for k in range(steps + 1):
            f = min(1, max(0, (k / steps - 0.08) / 0.62))
            r = rot(axis, much * f * f * (3 - 2 * f)) @ r0
            spine.append(at.copy())
            frames.append(r)
            at = at + r @ Z * self.back / steps
        spine = np.array(spine)

        def on_back(z):
            i = min(steps - 1, max(0, int(z / self.back * steps)))
            return spine[i] + (spine[i + 1] - spine[i]) * (z / self.back * steps - i), frames[min(steps, int(round(z / self.back * steps)))]

        spots = [on_back(s * self.back) for s in self.body_s]
        lay(self.body, [q for q, _ in spots], [f @ X for _, f in spots], [f @ Y for _, f in spots], 8 - 2 * self.body_i, self.deep - 2 * self.body_i)
        chest, top = frames[-1], spine[-1]
        # the head
        look = turn(*p["head"])
        m = np.eye(4)
        m[:3, :3] = whole @ look * size
        m[:3, 3] = put(top + chest @ Z * 0.02)
        self.head_at, self.head_way = m[:3, 3].copy(), whole @ look
        for o, local in self.head:
            l = local(p) if callable(local) else local
            o.matrix_world = Matrix((m @ l).tolist())

        def limb(loft, a, b, end, pole, before):
            """a: where it turns, b: the elbow; it begins a little before a."""
            n = np.cross(unit(end - a), pole)
            pts = [a - unit(b - a) * before, b, end]
            q, wy, fine, _ = curve(pts, [2.7])
            side = carry(wy, 0, unit(n))
            q, wy, side = pick(self.limb_s, fine, q, wy, side)
            side = [unit(v) for v in side]
            self.end = put(end), way(unit(end - b))
            lay(loft, q, side, [np.cross(v, u) for v, u in zip(wy, side)], 4 - 2 * self.limb_i, 4 - 2 * self.limb_i)

        for k, sign in ((0, 1), (1, -1)):  # his left arm is on the right for us
            a = p["arms"][k]
            joint = top + chest @ (np.array([sign * 6.02, 0, -2 + p["shrug"][k]]) + np.array(a.get("push", (0, 0, 0)), float))
            hand = np.array(a["hand"], float)
            hand = top + chest @ hand if a.get("own", True) else hand
            pole = chest @ np.array(a.get("elbow", (sign * 0.1, 1, -0.2)), float)
            elbow, hand = reach(joint, hand, self.upper, self.lower, pole)
            limb(self.arms[k], joint, elbow, hand, pole, 2.0)
            self.hands[k] = self.end
        for k, sign in ((0, 1), (1, -1)):
            l = p["legs"][k]
            joint = hip + r0 @ np.array([sign * 1.99, 0, 0])
            foot = np.array(l.get("foot", (sign * 2.0, 0, 0)), float)
            foot = hip + r0 @ foot if l.get("own") else foot
            pole = r0 @ np.array(l.get("knee", (sign * 0.05, -1, 0)), float)
            knee, foot = reach(joint, foot, self.thigh, self.shin, pole)
            limb(self.legs[k], joint, knee, foot, pole, 0.0)
        if self.tie:
            face = lambda z, off: (lambda q, f: q + f @ np.array([0, -self.deep / 2 - off, 0]))(*on_back(z))
            if p["tie"] is None:
                pts = [face(z, 0.16) for z in np.linspace(self.back - 0.05, self.back - 8.2, 9)]
            else:
                pts = [face(self.back - 0.05, 0.16), face(self.back - 1.6, 0.2)] + [top + chest @ np.array(q, float) for q in p["tie"]]
            q, wy, fine, _ = curve(pts, [0.8] * (len(pts) - 2))
            sd = carry(wy, 0, chest @ X)
            q, wy, sd = pick(self.tie_s, fine, q, wy, sd)
            w = np.where(self.tie_s < 0.16, 1.5, np.where(self.tie_s < 0.19, 1.0, np.where(self.tie_s < 0.5, 1.5, np.where(self.tie_s < 0.9, 2.0, 1.0)))) - 2 * self.tie_i
            lay(self.tie, q, [unit(v) for v in sd], [np.cross(a, unit(b)) for a, b in zip(wy, sd)], w, 0.34 - 2 * self.tie_i)


HANGING = tuple({"hand": (s * 6.1, -0.5, -11.9)} for s in (1, -1))
POSE = dict(at=(0, 0, 0), size=1.0, turn=(0, 0, 0), hip=(0, 0, 0), pelvis=(0, 0, 0), chest=(0, 0, 0), head=(0, 0, 0), shrug=(0, 0), arms=HANGING, legs=({}, {}),
            tie=None, look=(0, 0), lids=(0.12, 0.0), brow=(0, 0), bang=0.0)


# ---- faces

def place(x=0, y=0, z=0, r=None, scale=(1, 1, 1)):
    m = np.eye(4)
    m[:3, :3] = (np.eye(3) if r is None else r) @ np.diag(scale)
    m[:3, 3] = x, y, z
    return m


def still(name, mat, sides, rings, tall=1.0, down=False, zs=None):
    """A shape that does not bend. rings: height, width, depth, how round, forward."""
    a = np.array([tuple(r) + (0,) * (5 - len(r)) for r in rings], float)
    z = a[:, 0]
    t = (z - z[0]) / (z[-1] - z[0]) if zs is None else np.asarray(zs, float)
    l = Loft(name, mat, tall, t, sides, down=down)
    n = len(a)
    return l.lay([np.array([0, -f, h]) for h, f in zip(z, a[:, 4])], [X] * n, [Y] * n, a[:, 1], a[:, 2], a[:, 3]).ob


def card(name, mat, w, h):
    """A flat picture that looks towards -y."""
    return mesh(name, [(-w / 2, 0, -h / 2), (w / 2, 0, -h / 2), (w / 2, 0, h / 2), (-w / 2, 0, h / 2)], [(0, 1, 2, 3)], [(0, 0), (1, 0), (1, 1), (0, 1)], mat, False)


def iris(colour, dark, points=48, seed=3):
    """The eye from very near: rays and rings, all in pixels, and a square pupil."""
    r = np.random.default_rng(seed)
    c = (np.arange(points) + 0.5) / points * 2 - 1
    x, y = np.meshgrid(c, c)
    far = np.maximum(np.abs(x), np.abs(y)) * 0.55 + np.hypot(x, y) * 0.45
    a = np.arctan2(y, x)
    rays = r.normal(size=72)[((a + math.pi) / (2 * math.pi) * 72).astype(int) % 72]
    thin = r.normal(size=150)[((a + math.pi) / (2 * math.pi) * 150 + 6 * far).astype(int) % 150]
    v = 0.80 + 0.17 * rays * np.clip(far * 1.4, 0, 1) + 0.13 * thin + 0.05 * r.normal(size=x.shape)
    v *= np.interp(far, [0.30, 0.42, 0.55, 0.86, 1.0], [0.62, 1.32, 1.0, 0.92, 0.42])
    out = np.array(colour, float) * v[..., None]
    out[far < 0.34] = dark
    return np.clip(out, 0, 255)


def bangs(n=48):
    """!! - what a chess player writes behind a brilliant move."""
    a = np.zeros((n, n, 4))
    a[..., :3] = 255
    s = n / 48
    for x in (19, 26):
        a[int(15 * s):int(27 * s), int(x * s):int((x + 4) * s), 3] = 255
        a[int(29 * s):int(33 * s), int(x * s):int((x + 4) * s), 3] = 255
    return a


def eyes(who, p, front, high, tall, skin, colour, wide=2.0, gap=1.0):
    """Eyes that can look, blink and frown. p: how long one pixel of the face is."""
    white = paint("white", np.full((2, 2, 3), 246.0), 0.35, 0.5)
    ball = paint("iris", iris(colour, (6, 8, 6)), 0.35, 0.5)
    bang = paint("bang", bangs() * (.62, .62, .62, 1), 1, 0, glow=0.16, clear=True)
    n, l = bang.node_tree.nodes, bang.node_tree.links  # it can come slowly
    much = n.new("ShaderNodeMath")
    much.operation = "MULTIPLY"
    l.new(next(k for k in n if k.type == "TEX_IMAGE").outputs[1], much.inputs[0])
    l.new(much.outputs[0], n["Principled BSDF"].inputs["Alpha"])
    much.inputs[1].default_value = 1
    who.bang_much = much.inputs[1]
    lid = paint("lid", skin, 0.8, 0.2)
    for k, sign in ((0, 1), (1, -1)):
        mid = sign * (gap + wide / 2) * p
        who.head.append((card(f"{who.name} white {k}", white, wide * p, tall), place(mid, front - 0.02, high)))
        size = p * 1.0
        def ball_at(q, mid=mid, sign=sign, size=size):
            return place(mid - sign * (wide / 2 - 0.5) * p * 0.98 * 0.55 + q["look"][0] * wide * p * 0.22, front - 0.04, high + q["look"][1] * tall * 0.12)
        who.head.append((card(f"{who.name} iris {k}", ball, size, min(size * 1.25, tall)), ball_at))
        who.head.append((card(f"{who.name} bang {k}", bang, size, size), lambda q, f=ball_at: f(q) @ place(0, -0.015, 0, scale=(1, 1, 1)) if q["bang"] > 0.01 else place(0, 0, 3)))
        shine = paint("shine", np.full((2, 2, 3), 255.0), 1, 0, glow=1.0)
        who.head.append((card(f"{who.name} shine {k}", shine, size * 0.13, size * 0.17), lambda q, f=ball_at: f(q) @ place(size * 0.24, -0.02, size * 0.33)))
        up = still(f"{who.name} lid up {k}", lid, (2, 1, 2, 1), [(-1, wide * p + 0.12, 0.28, 0.05), (0, wide * p + 0.12, 0.28, 0.05)])
        low = still(f"{who.name} lid low {k}", lid, (2, 1, 2, 1), [(0, wide * p + 0.12, 0.28, 0.05), (1, wide * p + 0.12, 0.28, 0.05)])
        who.head.append((up, lambda q, mid=mid: place(mid, front, high + tall / 2 + 0.02, scale=(1, 1, max(0.02, q["lids"][0]) * tall))))
        who.head.append((low, lambda q, mid=mid: place(mid, front, high - tall / 2 - 0.02, scale=(1, 1, max(0.02, q["lids"][1]) * tall))))


def skin_of(path):
    return np.array(Image.open(path).convert("RGBA"), float)


def wound(a, x, y, w, h, d):
    """front, left, back, right of a box in a skin, next to each other."""
    s = a[y + d:y + d + h, x:x + 2 * d + 2 * w, :3]
    return np.roll(s, -d, axis=1)


def capped(a, first, last, fine=4):
    """The wound part and below it both ends of a limb, each as the skin has it (its row next to the front first). Gives the picture and how much of its height is wound."""
    h, w = a.shape[:2]
    high = max(4, h // 3)
    k = lambda q: np.asarray(Image.fromarray(np.clip(q[..., :3], 0, 255).astype(np.uint8)).resize((w * fine // 2, high * fine), Image.NEAREST), float)
    big = np.repeat(np.repeat(a[..., :3], fine, 0), fine, 1)
    return np.concatenate([big, np.concatenate([k(np.asarray(first, float)), k(np.asarray(last, float))], 1)]), h / (h + high)


def box(name, mat, w, d, h, sides=(1, 1, 1, 1), edge=EDGE):
    """A plain box that stands on z = 0."""
    return still(name, mat, sides, [(0, w - 2 * edge, d - 2 * edge, edge), (edge, w, d, edge), (h - edge, w, d, edge), (h, w - 2 * edge, d - 2 * edge, edge)])


def genius(tex, name="genius"):
    """The villager: a skull that did not stop growing, glasses, a suit."""
    a = skin_of(Path(tex) / "entity/villager/villager.png")
    flesh = np.array([190, 136, 108.0])
    cloth, light = np.array([62, 72, 96.0]), np.array([84, 96, 124.0])
    # the jacket, twice as fine as the game
    f, s, h = 16, 10, 24
    coat = speckle(cloth, 2 * (f + s), h, 0.10, 5)
    lapel = speckle(light, 2 * (f + s), h, 0.07, 6)
    shirt = speckle((236, 236, 240), 2 * (f + s), h, 0.02, 7)
    for y in range(h):
        open_ = (1 - y / 14) * 4.4  # how wide the shirt is to be seen
        for x in range(f):
            far = abs(x + 0.5 - f / 2)
            if y < 14 and far < open_:
                coat[y, x] = shirt[y, x]
            elif y < 15 and far < open_ + 2.4 - (0.9 if y in (5, 6) else 0):
                coat[y, x] = lapel[y, x] * (0.8 if far < open_ + 0.6 else 1)
    coat[15:, f // 2] *= 0.72
    for y in (16, 20):
        coat[y, f // 2 - 1] = (20, 22, 30)
    coat[7, 11:15] = (238, 238, 240)  # a handkerchief
    coat[6, 12] = coat[6, 14] = (238, 238, 240)
    for x in (1, 2, 3, 4, 11, 12, 13, 14):
        coat[19, x] *= 0.68
    coat[-2:] *= 0.62
    sleeve = speckle(cloth, 32, 24, 0.10, 8)
    sleeve[17] *= 0.8
    sleeve[18] = speckle((238, 238, 240), 32, 1, 0.02, 3)
    sleeve[19:] = speckle(flesh, 32, 5, 0.05, 2)
    legs = speckle(cloth * 0.86, 32, 24, 0.10, 9)
    legs[20:] = speckle((34, 30, 32), 32, 4, 0.15, 11)
    tie = speckle((22, 150, 72), 10, 16, 0.05, 10)
    for y in range(16):
        for x in range(10):
            if (x + y) % 5 == 0:
                tie[y, x] = (120, 226, 150)
    wool = paint(name + " sleeve", sleeve, 0.85, 0.15)
    trousers = paint(name + " trousers", legs, 0.85, 0.15)
    who = Person(name, dict(body=paint(name + " coat", coat, 0.85, 0.15), body_sides=(f, s, f, s), arm=(wool, wool), leg=(trousers, trousers), tie=paint(name + " tie", tie, 0.6, 0.3)), 5.0)
    # the head: the face of the game, and above it a lot more of the same, step by step
    p = 1.3
    face = wound(a, 0, 0, 8, 10, 8)
    face[5, 1:7] = face[0, 1:7]
    face[6, 1:7] = [flesh, face[7, 3], flesh, flesh, face[7, 3], flesh]
    w = 8 * p
    front = -w / 2
    who.head.append((box(name + " skull 0", paint(name + " face", face[4:], 0.7, 0.2), w, w, 6 * p, (8, 8, 8, 8)), place()))
    for k, (z, wide, high) in enumerate(((6, 10, 7),)):
        brain = speckle(flesh, wide * 8, high * 2, 0.045, 20 + k).reshape(high * 2, wide * 8, 3)
        for y, x0, x1 in ((11, 4, 15), (9, 6, 14)):  # so much thinking
            brain[y, x0:x1] *= 0.87
        for x, y in ((24, 3), (24, 4), (25, 5), (26, 5), (26, 6), (27, 7), (27, 8), (26, 9), (23, 5), (28, 7)):  # a vein on his temple
            for q in (x, 8 * wide - 1 - (x - 2 * wide)):
                brain[y, q % (wide * 8)] *= 0.80
        m = paint(f"{name} skull {k}", brain, 0.7, 0.2)
        o = box(f"{name} skull {k + 1}", m, wide * p, wide * p, high * p)
        who.head.append((o, place(0, (wide - 8) / 2 * p * 0.45, z * p)))
    top = card(name + " skull top", paint(name + " top", speckle(flesh, 10, 10, 0.045, 31), 0.7, 0.2), 10 * p - 0.2, 10 * p - 0.2)
    who.head.append((top, place(0, p * 0.45, 13 * p + 0.01, rot(X, -90))))
    eyes(who, p, front, 3.45 * p, 1.6 * p, speckle(flesh * 0.93, 6, 3, 0.03, 13), (0, 150, 17))
    hair = paint(name + " brow", speckle((51, 36, 17), 6, 3, 0.18, 14), 0.9, 0.1)
    for k, sign in ((0, 1), (1, -1)):
        o = box(f"{name} brow {k}", hair, 3.0 * p, 0.8, 0.9 * p)
        who.head.append((o, lambda q, s=sign: place(s * 1.52 * p, front - 0.2, (5.2 + q["brow"][0]) * p, rot(Y, -s * q["brow"][1])) @ place(0, 0, -0.45 * p)))
    # the nose, the nose
    n = np.roll(a[2:6, 24:32, :3], -2, axis=1)
    who.head.append((box(name + " nose", paint(name + " nose", n, 0.7, 0.25), 2 * p, 2 * p, 4 * p, (2, 2, 2, 2)), place(0, front - p, -1.02 * p)))
    # glasses
    rim = paint(name + " rim", np.full((2, 2, 3), 26.0), 0.35, 0.5)
    glass = np.zeros((16, 16, 4)) + 255.0
    glass[..., 3] = 8
    for y in range(16):
        for x in range(16):
            if 5 <= x + y <= 6 or x + y == 8:
                glass[y, x, 3] = 90
    pane = paint(name + " pane", glass, 0.1, 0.0, glow=0.5, clear=True)
    gx, gy, gz, gw, gh, t = 2.05 * p, front - 1.1, 3.45 * p, 3.4 * p, 3.05 * p, 0.42
    for k, sign in ((0, 1), (1, -1)):
        for i, (x, z, bw, bh) in enumerate(((0, gh / 2 - t, gw, t), (0, -gh / 2, gw, t), (-gw / 2 + t / 2, -gh / 2 + t, t, gh - 2 * t), (gw / 2 - t / 2, -gh / 2 + t, t, gh - 2 * t))):
            who.head.append((box(f"{name} rim {k}{i}", rim, bw, t, bh, edge=0.04), place(sign * gx + x, gy, gz + z)))
        who.head.append((card(f"{name} pane {k}", pane, gw - 2 * t, gh - 2 * t), place(sign * gx, gy, gz)))
        who.head.append((box(f"{name} rim bow {k}", rim, t, w * 0.72, t, edge=0.04), place(sign * (w / 2 + t / 2 + 0.02), gy + w * 0.36, gz + 0.5)))
        a0, a1 = gx + gw / 2 - t, w / 2 + t + 0.02
        who.head.append((box(f"{name} rim end {k}", rim, max(t, a1 - a0), t, t, edge=0.04), place(sign * (a0 + a1) / 2, gy, gz + 0.5)))
    who.head.append((box(name + " rim bridge", rim, 2 * gx - gw + t, t, t, edge=0.04), place(0, gy, gz + 0.4 * p)))
    who.tall_head = 13 * p
    return who


def steve(tex, name="steve", plain=False):
    """plain: only his skin as it is, no eyes that move."""
    a = skin_of(Path(tex) / "entity/player/wide/steve.png")
    shirt, arm, arm2 = wound(a, 16, 16, 8, 12, 4), wound(a, 40, 16, 4, 12, 4), wound(a, 32, 48, 4, 12, 4)
    leg, leg2 = wound(a, 0, 16, 4, 12, 4), wound(a, 16, 48, 4, 12, 4)
    flesh = np.array([170, 114, 89.0])
    top = lambda x, y, w: a[y:y + 4, x:x + w][::-1]  # the ends are in the skin above the wound part
    shirt, t0 = capped(shirt, top(28, 16, 8), top(20, 16, 8))
    (arm, t1), (arm2, _) = capped(arm, top(44, 16, 4), top(48, 16, 4)), capped(arm2, top(36, 48, 4), top(40, 48, 4))
    (leg, t2), (leg2, _) = capped(leg, top(4, 16, 4), top(8, 16, 4)), capped(leg2, top(20, 48, 4), top(24, 48, 4))
    who = Person(name, dict(body=paint(name + " shirt", shirt, 0.8, 0.2), body_sides=(8, 4, 8, 4), arm=(paint(name + " arm0", arm2, 0.8, 0.2), paint(name + " arm1", arm, 0.8, 0.2)),
                            leg=(paint(name + " leg0", leg2, 0.8, 0.2), paint(name + " leg1", leg, 0.8, 0.2)), tall=(t0, t1, t2)))
    face = wound(a, 0, 0, 8, 8, 8)
    if not plain:
        face[4, 1:7] = flesh
    who.head.append((box(name + " skull", paint(name + " face", face, 0.75, 0.2), 8, 8, 8, (8, 8, 8, 8)), place()))
    hair = card(name + " hair", paint(name + " hair", a[0:8, 8:16, :3], 0.9, 0.1), 7.9, 7.9)
    who.head.append((hair, place(0, 0, 8.02, rot(X, -90))))
    if not plain:
        eyes(who, 1.0, -4, 3.5, 1.0, speckle(flesh * 0.95, 6, 3, 0.03, 13), (82, 61, 137))
    who.tall_head = 8
    return who

def suited(tex, name="genius"):
    """Somebody else in the same pictures: a player with a head of the usual size, hair combed back, black suit, red tie."""
    flesh, dark = np.array([226, 176, 142.0]), np.array([58, 36, 24.0])
    cloth, light = np.array([46, 50, 62.0]), np.array([66, 71, 86.0])
    f, s, h = 16, 8, 24
    coat, lapel, shirt = speckle(cloth, 2 * (f + s), h, 0.10, 45), speckle(light, 2 * (f + s), h, 0.07, 46), speckle((238, 238, 242), 2 * (f + s), h, 0.02, 47)
    for y in range(h):
        open_ = (1 - y / 13) * 3.8
        for x in range(f):
            far = abs(x + 0.5 - f / 2)
            if y < 13 and far < open_:
                coat[y, x] = shirt[y, x]
            elif y < 14 and far < open_ + 2.0 - (1.0 if y in (4, 5) else 0):
                coat[y, x] = lapel[y, x] * (0.78 if far < open_ + 0.6 else 1)
    coat[14:, f // 2] *= 0.7
    for y in (15, 19):
        coat[y, f // 2 - 1] = (14, 14, 18)
    coat[6, 11:14] = coat[5, 12] = (196, 30, 44)  # the handkerchief goes with the tie
    for x in (1, 2, 3, 4, 11, 12, 13, 14):
        coat[18, x] *= 0.66
    coat[-2:] *= 0.7
    sleeve = speckle(cloth, 32, 24, 0.10, 48)
    sleeve[17] *= 0.8
    sleeve[18] = speckle((238, 238, 240), 32, 1, 0.02, 43)
    sleeve[19:] = speckle(flesh, 32, 5, 0.04, 42)
    legs = speckle(cloth * 0.88, 32, 24, 0.10, 49)
    legs[20:] = speckle((22, 20, 22), 32, 4, 0.15, 41)
    tie = speckle((178, 26, 40), 10, 16, 0.06, 40)
    wool, trousers = paint(name + " sleeve", sleeve, 0.85, 0.15), paint(name + " trousers", legs, 0.85, 0.15)
    who = Person(name, dict(body=paint(name + " coat", coat, 0.85, 0.15), body_sides=(f, s, f, s), arm=(wool, wool), leg=(trousers, trousers), tie=paint(name + " tie", tie, 0.5, 0.4)), 4.2)
    face = speckle(flesh, 32, 8, 0.025, 50)  # front, his left, back, his right
    hair = speckle(dark, 32, 8, 0.16, 51)
    hair *= np.random.default_rng(52).uniform(.82, 1.2, (1, 32, 1))  # combed
    face[0] = hair[0]
    face[1, [0, 7]] = hair[1, [0, 7]]
    face[:6, 16:24] = hair[:6, 16:24]
    face[6, 17:23] = hair[6, 17:23]
    for a in (8, 24):
        front = range(a, a + 8) if a == 8 else range(a + 7, a - 1, -1)
        for k, x in enumerate(front):  # k: how far back
            face[:3 if k < 2 else 4 if k < 4 else 6, x] = hair[:3 if k < 2 else 4 if k < 4 else 6, x]
        face[3:5, a + (4 if a == 8 else 3)] *= .86  # an ear
    face[5, 3:5] *= .84
    face[6, 3:5] *= .66
    face[6, 5] *= .80
    face[7, 1:7] *= .95
    face[3:, [0, 7]] *= .93
    p, front = 1.0, -4.0
    who.head.append((box(name + " skull", paint(name + " face", face, 0.7, 0.2), 8, 8, 8, (8, 8, 8, 8)), place()))
    top = np.repeat(speckle(dark, 8, 1, 0.12, 53), 8, 0) * np.random.default_rng(54).uniform(.9, 1.1, (8, 8, 1))
    lock = paint(name + " hair", np.tile(hair[:3], (1, 1, 1)), 0.6, 0.45)
    who.head.append((box(name + " hair", lock, 8.7, 8.3, 1.5, (8, 8, 8, 8)), place(0, 0.25, 7.25)))
    who.head.append((box(name + " quiff", lock, 7.4, 1.3, 1.3, edge=0.05), place(0.3, front + 0.1, 7.9, rot(X, -14))))
    for k, sign in ((0, 1), (1, -1)):
        who.head.append((box(f"{name} side hair {k}", lock, 0.45, 5.6, 2.9), place(sign * 4.13, 1.2, 4.9)))
    who.head.append((card(name + " hair top", paint(name + " hair top", top, 0.6, 0.45), 8.5, 8.0), place(0, 0.3, 8.77, rot(X, -90))))
    eyes(who, p, front, 3.4, 1.35, speckle(flesh * 0.93, 6, 3, 0.02, 55), (70, 104, 128))
    brow = paint(name + " brow", speckle(dark * .8, 6, 3, 0.18, 56), 0.9, 0.1)
    for k, sign in ((0, 1), (1, -1)):
        o = box(f"{name} brow {k}", brow, 2.4, 0.5, 0.66, edge=0.03)
        who.head.append((o, lambda q, s=sign: place(s * 2.0, front - 0.12, 4.72 + q["brow"][0], rot(Y, -s * q["brow"][1])) @ place(0, 0, -0.31)))
    who.tall_head = 8
    return who
