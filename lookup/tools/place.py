"""The lanes, the edge, the hands that give out telephones, and everybody who is carried along.

The belts run towards -y with SPEED and end at y = 0. Row j of lane i is at y = GAP * j - SPEED * t; so each half second a row goes over the edge.
"""
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix

sys.path.insert(0, str(Path(__file__).resolve().parent))
import folk as F  # noqa: E402
import rig  # noqa: E402
import village as V  # noqa: E402
from rig import mesh, paint, rot, speckle  # noqa: E402

SPEED, GAP, LANE = 48.0, 24.0, 26.0
GATE = 960.0  # where the telephones are given out
LANES = 34
FALL = 165.0
SKY = ((-1.0, (.004, .006, .010)), (-.55, (.008, .012, .020)), (-.16, (.070, .092, .125)), (0, (.215, .255, .315)), (.25, (.30, .345, .41)), (1, (.40, .45, .52)))
FOG = [900.0]


# ---- mist, in every material, of the colour of the sky behind

def sky_group():
    g = bpy.data.node_groups.new("sky", "ShaderNodeTree")
    g.interface.new_socket("way", in_out="INPUT", socket_type="NodeSocketVector")
    g.interface.new_socket("colour", in_out="OUTPUT", socket_type="NodeSocketColor")
    n, l = g.nodes, g.links
    i, o = n.new("NodeGroupInput"), n.new("NodeGroupOutput")
    s, r = n.new("ShaderNodeSeparateXYZ"), n.new("ShaderNodeValToRGB")
    m = n.new("ShaderNodeMapRange")
    m.inputs["From Min"].default_value = -1
    l.new(i.outputs[0], s.inputs[0])
    l.new(s.outputs[2], m.inputs["Value"])
    l.new(m.outputs[0], r.inputs[0])
    e = r.color_ramp.elements
    for k, (z, c) in enumerate(SKY):
        q = e[k] if k < 2 else e.new((z + 1) / 2)
        q.position, q.color = (z + 1) / 2, (*c, 1)
    l.new(r.outputs[0], o.inputs[0])
    return g


def misty(m, group):
    """How much of a thing is lost in the mist: by how far it is, and by how deep it has fallen."""
    if m.get("misty"):
        return
    m["misty"] = True
    n, l = m.node_tree.nodes, m.node_tree.links
    out = next(k for k in n if k.type == "OUTPUT_MATERIAL")
    was = out.inputs[0].links[0].from_socket
    cam, geo, ray = n.new("ShaderNodeCameraData"), n.new("ShaderNodeNewGeometry"), n.new("ShaderNodeLightPath")
    neg = n.new("ShaderNodeVectorMath")
    neg.operation = "SCALE"
    neg.inputs["Scale"].default_value = -1
    l.new(geo.outputs["Incoming"], neg.inputs[0])
    sky = n.new("ShaderNodeGroup")
    sky.node_tree = group
    l.new(neg.outputs[0], sky.inputs[0])

    def calc(op, a, b):
        q = n.new("ShaderNodeMath")
        q.operation = op
        for k, v in enumerate((a, b)):
            if isinstance(v, (int, float)):
                q.inputs[k].default_value = v
            elif v is not None:
                l.new(v, q.inputs[k])
        return q.outputs[0]
    far = calc("DIVIDE", cam.outputs["View Distance"], FOG[0])
    k = calc("SUBTRACT", 1, calc("EXPONENT", calc("MULTIPLY", calc("POWER", far, 1.6), -1), None))
    k = calc("MULTIPLY", k, ray.outputs["Is Camera Ray"])
    e, mix = n.new("ShaderNodeEmission"), n.new("ShaderNodeMixShader")
    l.new(sky.outputs[0], e.inputs[0])
    l.new(k, mix.inputs[0])
    l.new(was, mix.inputs[1])
    l.new(e.outputs[0], mix.inputs[2])
    l.new(mix.outputs[0], out.inputs[0])
    m.cycles.emission_sampling = "NONE"


def mist_everywhere():
    g = bpy.data.node_groups.get("sky") or sky_group()
    for m in bpy.data.materials:
        if m.use_nodes and not m.get("own"):
            misty(m, g)
    if not bpy.context.scene.world:
        w = bpy.data.worlds.new("world")
        bpy.context.scene.world = w
        w.use_nodes = True
        n, l = w.node_tree.nodes, w.node_tree.links
        c, s = n.new("ShaderNodeTexCoord"), n.new("ShaderNodeGroup")
        s.node_tree = g
        l.new(c.outputs["Generated"], s.inputs[0])
        l.new(s.outputs[0], n["Background"].inputs[0])
        p, k = n.new("ShaderNodeLightPath"), n.new("ShaderNodeMapRange")  # it lights more than one sees of it
        k.inputs["To Min"].default_value, k.inputs["To Max"].default_value = 1.7, 1.0
        l.new(p.outputs["Is Camera Ray"], k.inputs["Value"])
        l.new(k.outputs[0], n["Background"].inputs[1])


# ---- the machine

def tiled(name, a, rough=.8, shine=.3):
    m = paint(name, a, rough, shine)
    t = next(k for k in m.node_tree.nodes if k.type == "TEX_IMAGE")
    t.extension = "REPEAT"
    return m, t


def quads(name, co, uv, mat):
    co = np.asarray(co, float).reshape(-1, 3)
    return mesh(name, co, [tuple(range(k, k + 4)) for k in range(0, len(co), 4)], np.asarray(uv, float).reshape(-1, 2), mat, False)


def grain(name):
    return V.texture("block/" + name)[..., :3]


class Machine:
    def __init__(self):
        r = np.random.default_rng(2)
        # the belt: dark, an arrow every two blocks, and a seam every half
        a = np.repeat(np.repeat(grain("gray_concrete")[:, :], 1, 0), 1, 1)
        a = np.concatenate([a, a]) * .62
        a = np.clip(a * (1 + .05 * r.choice([-1, 0, 0, 1], (32, 16, 1))), 0, 255)
        for y in range(0, 32, 8):
            a[y] *= .62
            a[y + 1] *= 1.18
        for k in range(8):  # the arrow points to the lower edge of the picture
            for t in (0, 1, 2):
                y = 14 + k - 7 + t + (0)
                for x in (k, 15 - k):
                    if 1 <= x <= 14:
                        a[y, x] = np.array([205, 172, 58.0]) * (.80 + .06 * ((x + y) % 2))
        m, t = tiled("belt", a[:, :], .7, .3)
        n, l = m.node_tree.nodes, m.node_tree.links
        c, self.run = n.new("ShaderNodeUVMap"), n.new("ShaderNodeMapping")
        l.new(c.outputs[0], self.run.inputs[0])
        l.new(self.run.outputs[0], t.inputs[0])
        half, far = 9.0, 3200.0
        # along the top and round the roller
        way = [(far, 0.0), (0.0, 0.0)] + [(-6 * math.sin(q), -6 + 6 * math.cos(q)) for q in np.linspace(0, math.pi, 9)[1:]] + [(60, -12)]
        way = np.array(way)
        long = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(way, axis=0), axis=1))]) - far
        co, uv = [], []
        for i in range(-LANES, LANES + 1):
            x = i * LANE
            for k in range(len(way) - 1):
                (y0, z0), (y1, z1) = way[k], way[k + 1]
                co += [(x - half, y1, z1), (x + half, y1, z1), (x + half, y0, z0), (x - half, y0, z0)]
                v0, v1 = -long[k] / 32, -long[k + 1] / 32
                uv += [(0, v1), (1, v1), (1, v0), (0, v0)]
        quads("belts", co, uv, m)
        # what is between them
        iron, _ = tiled("rail", np.clip(rig.grey(grain("polished_deepslate")) * (1.02, 1.05, 1.12), 0, 255), .55, .5)
        co, uv = [], []
        w = LANE / 2 - half
        for i in range(-LANES, LANES + 2):
            x, h = (i - .5) * LANE, 3.0
            lo, hi, y0, y1 = x - w, x + w, -3.0, far
            for (p, q) in (((lo, y0, h, hi, y1, h), "z"), ((lo, y0, -12, hi, y0, h), "y"), ((lo, y0, -12, lo, y1, h), "x"), ((hi, y0, -12, hi, y1, h), "X")):
                if q == "z":
                    c, u = [(lo, y0, h), (hi, y0, h), (hi, y1, h), (lo, y1, h)], [(0, y0), (2 * w, y0), (2 * w, y1), (0, y1)]
                elif q == "y":
                    c, u = [(lo, y0, -12), (hi, y0, -12), (hi, y0, h), (lo, y0, h)], [(0, 0), (2 * w, 0), (2 * w, 15), (0, 15)]
                elif q == "x":
                    c, u = [(lo, y1, -12), (lo, y0, -12), (lo, y0, h), (lo, y1, h)], [(y1, 0), (y0, 0), (y0, 15), (y1, 15)]
                else:
                    c, u = [(hi, y0, -12), (hi, y1, -12), (hi, y1, h), (hi, y0, h)], [(y0, 0), (y1, 0), (y1, 15), (y0, 15)]
                co += c
                uv += [(a / 16, b / 16) for a, b in u]
        quads("rails", co, uv, iron)
        self.cliff(r)
        self.gate()

    def cliff(self, r):
        V.KIND.update(deep=("deepslate_top", "deepslate", "deepslate_top"), cobbled=("cobbled_deepslate",) * 3, brick=("deepslate_bricks",) * 3, tuff=("tuff",) * 3, tile=("deepslate_tiles",) * 3)
        b = {}
        wide = int(LANES * LANE / 16)
        grid = {(x, z): r.normal() for x in range(-wide - 1, wide + 3) for z in range(-62, 2)}
        for x in range(-wide, wide + 1):
            for z in range(-60, 0):
                q = sum(grid[x + a, z + c] for a in (0, 1) for c in (0, 1))
                out = 0 if z > -4 else int(q > 1.2) + int(q > 2.6)
                k = "brick" if z > -3 else "tuff" if q < -2.3 else "cobbled" if q < -.4 else "deep"
                for d in range(out + 1):
                    b[x, -d, z] = k
        o = V.build(b, "cliff")
        for q in (o if isinstance(o, (list, tuple)) else [o]):
            if q is not None:
                q.location = (0, 6, -12)

    def gate(self):
        """A dark beam across everything; arms come down out of it."""
        m, _ = tiled("beam", np.clip(rig.grey(grain("deepslate_tiles")) * (.92, .96, 1.05), 0, 255), .6, .4)
        x, y0, y1, z0, z1 = LANES * LANE + 40, GATE - 52, GATE + 44, 104, 176
        co = [(-x, y0, z0), (x, y0, z0), (x, y0, z1), (-x, y0, z1), (-x, y0, z1), (x, y0, z1), (x, y1, z1), (-x, y1, z1), (x, y0, z0), (-x, y0, z0), (-x, y1, z0), (x, y1, z0), (x, y1, z0), (-x, y1, z0), (-x, y1, z1), (x, y1, z1)]
        a, b, c = 2 * x / 16, (z1 - z0) / 16, (y1 - y0) / 16
        uv = [(0, 0), (a, 0), (a, b), (0, b), (0, 0), (a, 0), (a, c), (0, c), (0, 0), (a, 0), (a, c), (0, c), (0, 0), (a, 0), (a, b), (0, b)]
        quads("beam", co, uv, m)

    def at(self, t):
        self.run.inputs["Location"].default_value[1] = (SPEED * t / 32) % 1


def screens(atlas, n=4):
    """What they look at: many films, a new one every second or two."""
    m = bpy.data.materials.new("screen")
    m.use_nodes = True
    n_, l = m.node_tree.nodes, m.node_tree.links
    n_.remove(n_["Principled BSDF"])
    t = n_.new("ShaderNodeTexImage")
    t.image = bpy.data.images.load(str(atlas))
    t.extension = "EXTEND"
    uv, info, clock, comb, add = (n_.new("ShaderNode" + k) for k in ("UVMap", "ObjectInfo", "Value", "CombineXYZ", "VectorMath"))

    def calc(op, a, b=0.0):
        q = n_.new("ShaderNodeMath")
        q.operation = op
        for k, v in enumerate((a, b)):
            if isinstance(v, (int, float)):
                q.inputs[k].default_value = v
            else:
                l.new(v, q.inputs[k])
        return q.outputs[0]
    r = calc("DIVIDE", info.outputs["Object Index"], 1000.0)
    which = calc("FLOORED_MODULO", calc("ADD", calc("FLOOR", calc("MULTIPLY", r, 97.0)), calc("MULTIPLY", calc("FLOOR", calc("ADD", calc("MULTIPLY", clock.outputs[0], .62), calc("MULTIPLY", r, 13.7))), 5.0)), n * n)
    l.new(calc("FLOORED_MODULO", which, n), comb.inputs[0])
    l.new(calc("FLOOR", calc("DIVIDE", which, n)), comb.inputs[1])
    l.new(uv.outputs[0], add.inputs[0])
    l.new(comb.outputs[0], add.inputs[1])
    s = n_.new("ShaderNodeVectorMath")
    s.operation = "SCALE"
    s.inputs["Scale"].default_value = 1 / n
    l.new(add.outputs[0], s.inputs[0])
    l.new(s.outputs[0], t.inputs[0])
    lift = n_.new("ShaderNodeMix")
    lift.data_type = "RGBA"
    lift.inputs["Factor"].default_value = .06
    lift.inputs[7].default_value = (.62, .84, 1, 1)
    l.new(t.outputs[0], lift.inputs[6])
    e = n_.new("ShaderNodeEmission")
    e.inputs[1].default_value = 1.15
    l.new(lift.outputs[2], e.inputs[0])
    l.new(e.outputs[0], next(k for k in n_ if k.type == "OUTPUT_MATERIAL").inputs[0])
    return m, clock


# ---- everybody

def chance(i, j, k):
    """A number between 0 and 1 which belongs to him, always the same."""
    x = math.sin(i * 127.1 + j * 311.7 + k * 74.7 + .5) * 43758.5453
    return x - math.floor(x)


class Crowd:
    def __init__(self, atlas, special=None):
        self.shell = paint("phone", np.array([[[24, 25, 29.0]]]), .35, .5)
        self.screen, self.clock = screens(atlas)
        self.kinds = {}
        self.special = special or {}
        self.free, self.used = [], {}
        self.hands()

    def folk(self, skin):
        if skin not in self.kinds:
            self.kinds[skin] = F.Folk(skin, self.shell, self.screen, glow=.42)
            mist_everywhere()
        return self.kinds[skin]

    def hands(self):
        """An arm in a black suit, with a telephone and without."""
        w = 16
        a = np.concatenate([speckle((24, 26, 32), w, 58, .10, 1), speckle((232, 234, 238), w, 2, .02, 2), speckle((196, 168, 150), w, 4, .04, 3)])
        m = paint("suit", a, .8, .2)
        skin = paint("palm", speckle((196, 168, 150), 4, 4, .04, 3), .8, .2)
        co, fa, uv = [], [], []
        h = 2.0
        c = [(-h, -h), (h, -h), (h, h), (-h, h)]
        for k in range(4):
            (x0, y0), (x1, y1) = c[k], c[(k + 1) % 4]
            n = len(co)
            co += [(x0, y0, 0), (x1, y1, 0), (x1, y1, 64), (x0, y0, 64)]
            fa.append((n, n + 1, n + 2, n + 3))
            uv += [(k / 4, 0), ((k + 1) / 4, 0), ((k + 1) / 4, 1), (k / 4, 1)]
        co += [(-h, h, 0), (h, h, 0), (h, -h, 0), (-h, -h, 0)]
        fa.append((16, 17, 18, 19))
        uv += [(0, 0), (1, 0), (1, 1), (0, 1)]
        # it holds the telephone at the side, so that his face stays free
        at = F.phone_at(dict(F.READY, phone=(0, 0, 0)))
        top = np.array([4.6, 0, 0]) + at[:3, 1] * 2.6 - rig.Z * 1.6
        self.grip = np.array(F.READY["phone"]) + top
        self.arm = []
        for has in (True, False):
            c_, f_, u_, ms, wh = list(co), list(fa), list(uv), [m, skin], [0] * 4 + [1]
            if has:
                q = at.copy()
                q[:3, 3] = -top
                for pts, faces, places, mat in F.phone(q, self.shell, self.screen):
                    ms.append(mat)
                    for f, u in zip(faces, places):
                        f_.append(tuple(v + len(c_) for v in f))
                        u_ += u
                        wh.append(len(ms) - 1)
                    c_ += [tuple(p) for p in pts]
            o = mesh("suit arm", c_, f_, u_, m, False)
            o.data.materials.clear()
            for k in ms:
                o.data.materials.append(k)
            o.data.polygons.foreach_set("material_index", wh)
            bpy.context.scene.collection.objects.unlink(o)
            self.arm.append(o.data)

    # where he is, and how he stands

    def place(self, i, j, t):
        """His feet, how he is turned (degrees), and since when he falls."""
        y = GAP * j + (chance(i, j, 1) - .5) * 3 * (0 if (i, j) in self.special else 1) - SPEED * t
        x = i * LANE + (chance(i, j, 2) - .5) * 2.2
        yaw = (chance(i, j, 3) - .5) * 9
        lean = 1.1 * math.sin(t * (1.1 + chance(i, j, 4)) + 6.28 * chance(i, j, 5))
        if y > 0:
            return np.array([x, y, 0]), (yaw, 0, lean), 0
        s = -y / SPEED
        w = 52 + 62 * chance(i, j, 6)
        tip = w * s * min(1, s / .28) + 9 * min(1, s / .12)
        return np.array([x + (chance(i, j, 7) - .5) * 9 * s, y - 7 * s, -.5 * FALL * s * s]), (yaw + (chance(i, j, 8) - .5) * 70 * s, tip, lean + (chance(i, j, 9) - .5) * 44 * s), s

    @staticmethod
    def matrix(at, way, s):
        r = rig.turn(*way)
        c = np.array([0, 0, 13.0 * min(1, s / .35)])  # first he tips over his toes, then he turns around his middle
        m = np.eye(4)
        m[:3, :3] = r
        m[:3, 3] = at + c - r @ c
        return m

    def shape(self, i, j, t, near):
        skin = self.special.get((i, j)) or F.SKINS[int(chance(i, j, 10) * len(F.SKINS))]
        kind = int(chance(i, j, 11) * 3)
        u = (GATE - (GAP * j + (chance(i, j, 1) - .5) * 3 * (0 if (i, j) in self.special else 1) - SPEED * t)) / SPEED
        f = self.folk(skin)
        if u < 1.0:
            step = round(u * 30 * 2) / 2 if near < 170 else round(u * 10) * 3
            return f.given(kind, min(30, max(-13, step)))
        of = 40 if near < 200 else 10
        return f.held(kind, int(((t / (1.3 + chance(i, j, 12)) + chance(i, j, 13)) % 1) * of), of)

    def at(self, t, cam, far=2300, but=(), bare=()):
        """Puts everybody the camera can see where he is. cam: its place, its directions, its two half angles as tangents."""
        self.clock.outputs[0].default_value = t
        eye, way, (tx, ty) = cam
        want = {}
        j0, j1 = int((SPEED * t - 48 * 3.2) / GAP), int((SPEED * t + 2900) / GAP)
        for j in range(j0, j1):
            for i in range(-LANES, LANES + 1):
                if (i, j) in but:
                    continue
                at, turns, s = self.place(i, j, t)
                q = way.T @ (at + (0, 0, 16) - eye)
                d = -q[2]
                n = math.sqrt(q @ q)
                if n > far or (n > 60 and (abs(q[0]) > tx * d + 44 or abs(q[1]) > ty * d + 44 or d < -20)):
                    continue
                want["p", i, j] = (self.shape(i, j, t, n), self.matrix(at, turns, s), int(chance(i, j, 14) * 997))
                u = (GATE - at[1]) / SPEED if s == 0 else 9
                if -.62 < u < .62 and (i, j) not in bare:
                    up = 72 * (F.ease((-u - .12) / .48) if u < 0 else F.ease((u - .05) / .5) * 1.0)
                    m = np.eye(4)
                    m[:3, 3] = at + self.grip + (0, 2.5 * F.ease((u - .02) / .2), up)
                    want["a", i, j] = (self.arm[0 if u < 0 else 1], m, int(chance(i, j, 14) * 997))
        self.fill(want)
        return len(want)

    def fill(self, want):
        for k in [k for k in self.used if k not in want]:
            o = self.used.pop(k)
            o.hide_render = o.hide_viewport = True
            self.free.append(o)
        for k, (data, m, number) in want.items():
            o = self.used.get(k)
            if o is None:
                if self.free:
                    o = self.free.pop()
                    o.hide_render = o.hide_viewport = False
                else:
                    o = bpy.data.objects.new("one", data)
                    bpy.context.scene.collection.objects.link(o)
                self.used[k] = o
            if o.data is not data:
                o.data = data
            o.pass_index = number
            o.matrix_world = Matrix(m.tolist())
