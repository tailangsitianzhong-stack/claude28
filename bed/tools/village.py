"""A village out of the game's own blocks. One block is 16 units, the ground is z = 0, the camera looks towards +y."""
import math
import sys
from functools import lru_cache
from pathlib import Path

import bpy
import numpy as np
from PIL import Image

sys.path.append(str(Path(__file__).resolve().parents[2] / "genius/tools"))
import rig  # noqa: E402

B = 16
GRASS, LEAF = np.array([145, 189, 89]) / 255, np.array([119, 171, 47]) / 255
TEX = None
FULL = [(0, 0, 0, 16, 16, 16)]


@lru_cache(None)
def texture(name):
    a = np.array(Image.open(Path(TEX) / f"{name}.png").convert("RGBA"), float)
    return a[:a.shape[1]] if name.startswith("block/") else a


def grass_side():
    a, o = texture("block/grass_block_side").copy(), texture("block/grass_block_side_overlay")
    k = o[..., 3:] / 255
    a[..., :3] = a[..., :3] * (1 - k) + o[..., :3] * GRASS * k
    return a


def tinted(name, c):
    a = texture(name).copy()
    a[..., :3] *= c
    return a


@lru_cache(None)
def stuff(name):
    """The material of one texture."""
    clear = False
    if name == "grass_top":
        a = tinted("block/grass_block_top", GRASS)
    elif name == "grass_side":
        a = grass_side()
    elif name.endswith("leaves"):
        a, clear = tinted("block/" + name, LEAF), True
    elif name in ("short_grass", "tall_grass_bottom", "tall_grass_top"):
        a, clear = tinted("block/" + name, GRASS), True
    elif name == "lit window":
        return rig.paint(name, np.array([[[255, 190, 96.0]]]), 1, 0, glow=1.6)
    else:
        a = texture("block/" + name)
        clear = a[..., 3].min() < 250
    if not clear:
        a = a[..., :3]
    m = rig.paint(name, a, 0.9, 0.1, clear=clear, glow={"torch": 1.2, "lantern": 1.0}.get(name, 0.0))
    return m


# block: top, side, bottom
KIND = {"grass": ("grass_top", "grass_side", "dirt"), "path": ("dirt_path_top", "dirt_path_side", "dirt"), "farm": ("farmland_moist", "dirt", "dirt"), "log": ("oak_log_top", "oak_log", "oak_log_top"), "strip": ("stripped_oak_log_top", "stripped_oak_log", "stripped_oak_log_top"),
        "hay": ("hay_block_top", "hay_block_side", "hay_block_top"), "planks": ("oak_planks",) * 3, "cobble": ("cobblestone",) * 3, "moss": ("mossy_cobblestone",) * 3, "leaves": ("oak_leaves",) * 3, "dirt": ("dirt",) * 3, "stone": ("stone",) * 3,
        "plaster": ("white_terracotta",) * 3, "dark": ("dark_oak_planks",) * 3, "spruce": ("spruce_planks",) * 3, "water": ("water_still",) * 3, "pumpkin": ("pumpkin_top", "pumpkin_side", "pumpkin_top"), "wool": ("purple_wool",) * 3}


def shape(kind):
    """What boxes a block is made of."""
    k, _, way = kind.partition(":")
    if k in ("path", "farm", "water"):
        return [(0, 0, 0, 16, 16, 15 if k != "water" else 14)]
    if way == "slab":
        return [(0, 0, 0, 16, 16, 8)]
    if way == "top":
        return [(0, 0, 8, 16, 16, 16)]
    if way == "post":
        return [(6, 6, 0, 10, 10, 16)]
    if way in ("n", "s", "e", "w"):  # stairs that go up to there
        half = {"n": (0, 8, 8, 16, 16, 16), "s": (0, 0, 8, 16, 8, 16), "e": (8, 0, 8, 16, 16, 16), "w": (0, 0, 8, 8, 16, 16)}[way]
        return [(0, 0, 0, 16, 16, 8), half]
    if way == "fence":
        return [(6, 6, 0, 10, 10, 16), (0, 7, 6, 16, 9, 9), (0, 7, 12, 16, 9, 15)]
    return FULL


SIDES = (((0, 0, 1), "top"), ((0, 0, -1), "bottom"), ((0, -1, 0), "side"), ((0, 1, 0), "side"), ((-1, 0, 0), "side"), ((1, 0, 0), "side"))


def build(blocks, name="village"):
    """{(x, y, z): kind} -> one mesh for each texture. Sides nobody can see are left out."""
    whole = {p for p, k in blocks.items() if ":" not in k and k not in ("leaves", "water", "path", "farm")}
    lots = {}
    for p, kind in blocks.items():
        look = KIND[kind.partition(":")[0]]
        for bx in shape(kind):
            lo, hi = np.array(bx[:3]), np.array(bx[3:])
            for (d, which) in SIDES:
                axis = next(i for i in range(3) if d[i])
                at = hi[axis] if d[axis] > 0 else lo[axis]
                q = tuple(p[i] + d[i] for i in range(3))
                if at in (0, 14, 15, 16) and (q in whole or (kind == "leaves" and blocks.get(q) == "leaves")):
                    continue
                if which == "bottom" and p[2] <= 0:
                    continue
                c = [None] * 4
                if axis == 2:
                    c = [(lo[0], lo[1], at), (hi[0], lo[1], at), (hi[0], hi[1], at), (lo[0], hi[1], at)]
                    uv = [(x / 16, y / 16) for x, y, _ in c]
                    if d[2] < 0:
                        c, uv = c[::-1], uv[::-1]
                elif axis == 1:
                    c = [(lo[0], at, lo[2]), (hi[0], at, lo[2]), (hi[0], at, hi[2]), (lo[0], at, hi[2])]
                    uv = [(x / 16, z / 16) for x, _, z in c]
                    if d[1] > 0:
                        c, uv = c[::-1], uv[::-1]
                else:
                    c = [(at, hi[1], lo[2]), (at, lo[1], lo[2]), (at, lo[1], hi[2]), (at, hi[1], hi[2])]
                    uv = [(y / 16, z / 16) for _, y, z in c]
                    if d[0] > 0:
                        c, uv = c[::-1], uv[::-1]
                tex = look[{"top": 0, "side": 1, "bottom": 2}[which]]
                co, fc, us = lots.setdefault(tex, ([], [], []))
                fc.append(tuple(range(len(co), len(co) + 4)))
                co += [tuple((np.array(v) + np.array(p) * 16).tolist()) for v in c]
                us += uv
    return [rig.mesh(f"{name} {t}", co, fc, us, stuff(t), False) for t, (co, fc, us) in lots.items()]


def house(b, x0, y0, w, d, tall=3, door=1, windows=(4,), seed=0, wall="planks", roof="dark"):
    """Its front looks at the camera (-y). The roof's ridge goes along x."""
    for x in range(w):
        for y in range(d):
            b[x0 + x, y0 + y, -1] = "cobble"
            b[x0 + x, y0 + y, -1] = "planks" if 0 < x < w - 1 and 0 < y < d - 1 else "cobble"
            rim = x in (0, w - 1) or y in (0, d - 1)
            if not rim:
                continue
            for z in range(tall):
                corner = x in (0, w - 1) and y in (0, d - 1)
                b[x0 + x, y0 + y, z] = "log" if corner else "cobble" if z == 0 else wall
            b[x0 + x, y0 + y, tall] = "strip" if not (x in (0, w - 1) and y in (0, d - 1)) else "log"
    for z in range(2):
        b.pop((x0 + door, y0, z), None)
    glass = []
    for x in windows:
        b.pop((x0 + x, y0, 1), None)
        glass.append((x0 + x, y0, 1))
    n = (d + 1) // 2 + 1
    for k in range(n):
        for x in range(-1, w + 1):
            lo, hi = y0 - 1 + k, y0 + d - k
            z = tall + k
            if lo < hi:
                b[x0 + x, lo, z] = roof + ":n"
                b[x0 + x, hi, z] = roof + ":s"
            elif lo == hi:
                b[x0 + x, lo, z] = roof + ":slab"
        for y in range(y0 + k, y0 + d - k):  # the gable
            for x in (0, w - 1):
                if tall + k > tall:
                    b.setdefault((x0 + x, y, tall + k), wall)
    return glass


def tree(b, x, y, tall=5, seed=0):
    r = np.random.default_rng(seed)
    for z in range(tall):
        b[x, y, z] = "log"
    for z in range(tall - 3, tall + 1):
        wide = 2 if z < tall - 1 else 1
        for i in range(-wide, wide + 1):
            for j in range(-wide, wide + 1):
                if abs(i) == wide and abs(j) == wide and (r.uniform() < 0.6 or z == tall):
                    continue
                b.setdefault((x + i, y + j, z), "leaves")


def flat(name, tex, w, h, at, way="-y", tilt=0):
    """A picture that stands somewhere, in units."""
    o = rig.card(name, stuff(tex) if isinstance(tex, str) else tex, w, h)
    o.location = at
    o.rotation_euler = (tilt, 0, {"-y": 0, "x": math.pi / 2, "y": math.pi, "-x": -math.pi / 2}[way])
    return o


def cross(name, tex, spots, tall=16.0, wide=16.0):
    """Flowers and grass: two pictures through each other."""
    co, fc, uv = [], [], []
    for x, y, z in spots:
        for a in (math.pi / 4, -math.pi / 4):
            c, s = math.cos(a) * wide / 2, math.sin(a) * wide / 2
            fc.append(tuple(range(len(co), len(co) + 4)))
            co += [(x - c, y - s, z), (x + c, y + s, z), (x + c, y + s, z + tall), (x - c, y - s, z + tall)]
            uv += [(0, 0), (1, 0), (1, 1), (0, 1)]
    return rig.mesh(name, co, fc, uv, stuff(tex) if isinstance(tex, str) else tex, False)


def torch(at, lamp=0.0):
    o = rig.still("torch", stuff("torch wood") if False else rig.paint("torch stick", rig.speckle((122, 92, 52), 4, 10, .1), .9, .1), (1, 1, 1, 1), [(0, 2, 2, .05), (8, 2, 2, .05)])
    o.location = at
    f = rig.still("flame", rig.paint("flame", np.array([[[255, 216, 120.0]], [[255, 170, 60.0]]]), 1, 0, glow=3.0), (1, 1, 1, 1), [(0, 2.05, 2.05, .05), (2, 2.05, 2.05, .05)])
    f.location = (at[0], at[1], at[2] + 8)
    if lamp:
        l = bpy.data.lights.new("torch", "POINT")
        l.energy, l.color, l.shadow_soft_size = lamp, (1, .62, .28), 3
        p = bpy.data.objects.new("torch light", l)
        bpy.context.scene.collection.objects.link(p)
        p.location = (at[0], at[1], at[2] + 14)
        return p


def solid(name, a, size=1.0, deep=1.0):
    """An item as one holds it: every point of its picture is a little cube. a: h, w, 4."""
    h, w = a.shape[:2]
    on = {(x, y) for y in range(h) for x in range(w) if a[y, x, 3] > 128}
    co, fc, uv = [], [], []
    for x, y in on:
        lo = np.array([(x - w / 2) * size, -deep / 2, (h / 2 - 1 - y) * size])
        c = [lo + np.array([i * size, j * deep, k * size]) for k in (0, 1) for j in (0, 1) for i in (0, 1)]
        mid = ((x + .5) / w, 1 - (y + .5) / h)
        for f, near in (((0, 1, 5, 4), None), ((3, 2, 6, 7), None), ((1, 3, 7, 5), (x + 1, y)), ((2, 0, 4, 6), (x - 1, y)), ((4, 5, 7, 6), (x, y - 1)), ((2, 3, 1, 0), (x, y + 1))):
            if near in on:
                continue
            fc.append(tuple(range(len(co), len(co) + 4)))
            co += [tuple(c[i]) for i in f]
            uv += [mid] * 4
    return rig.mesh(name, co, fc, uv, rig.paint(name, a[..., :3], .5, .35), False)


def item(name):
    return np.array(Image.open(Path(TEX) / "item" / f"{name}.png").convert("RGBA"), float)[:16]


def bed(at, way=0, colour="red"):
    """Its head is at +y. at: the middle of it on the floor."""
    a = np.array(Image.open(Path(TEX) / "entity/bed" / f"{colour}.png").convert("RGBA"), float)
    e = bpy.data.objects.new("bed", None)
    bpy.context.scene.collection.objects.link(e)
    skin = rig.paint("bed", a[..., :3], .9, .1)

    def side(p, uv):
        o = rig.mesh("bed side", p, [(0, 1, 2, 3)], [(u / 64, 1 - v / 64) for u, v in uv], skin, False)
        o.parent = e
        return o

    for part, v0, y0, y1 in (("head", 0, 0, 16), ("foot", 22, -16, 0)):
        # the picture of the top: u 6..22, v v0+6..v0+22; the pillow is above
        side([(-8, y0, 9), (8, y0, 9), (8, y1, 9), (-8, y1, 9)], [(6, v0 + 22), (22, v0 + 22), (22, v0 + 6), (6, v0 + 6)])
        side([(-8, y1, 9), (-8, y0, 9), (-8, y0, 3), (-8, y1, 3)], [(6, v0 + 6), (6, v0 + 22), (0, v0 + 22), (0, v0 + 6)])
        side([(8, y0, 9), (8, y1, 9), (8, y1, 3), (8, y0, 3)], [(22, v0 + 22), (22, v0 + 6), (28, v0 + 6), (28, v0 + 22)])
    side([(8, 16, 9), (-8, 16, 9), (-8, 16, 3), (8, 16, 3)], [(6, 6), (22, 6), (22, 0), (6, 0)])
    side([(-8, -16, 9), (8, -16, 9), (8, -16, 3), (-8, -16, 3)], [(22, 28), (38, 28), (38, 22), (22, 22)])
    wood = rig.paint("bed leg", rig.speckle((150, 118, 70), 6, 6, .1), .8, .2)
    for x in (-6.5, 6.5):
        for y in (-14.5, 14.5):
            o = rig.box("leg", wood, 3, 3, 3)
            o.location = (x, y, 0)
            o.parent = e
    e.location, e.rotation_euler = at, (0, 0, math.radians(way))
    return e


# ---- the village itself

HOME = (2, 8, 7, 6)  # Steve's house: x, y, wide, deep


def village(tex, lit=True, inside=False, gone=(), free=None, soil=()):
    """Everything that stands still. Gives what will be needed: panes of his window and so on."""
    global TEX
    TEX = str(tex)
    b = {}
    r = np.random.default_rng(7)
    X0, X1, Y0, Y1 = -26, 27, -9, 60
    for x in range(X0, X1):
        for y in range(Y0, Y1):
            far = max(0, y - 30)
            h = 0
            if y > 26:  # hills behind
                h = int(max(0, (y - 26) * .34 * (.55 + .45 * math.sin(x * .21 + 1) * math.cos(y * .13)) + 1.2 * math.sin(x * .37 + y * .2)))
            for z in range(max(0, h - 2), h + 1) if h else (0,):
                b[x, y, z - 1] = "grass" if z == h else "dirt"
    # the way through the village
    for y in range(-8, 26):
        c = round(-3.5 - .5 * math.sin(y * .35)) - 1
        for x in range(c, c + 3):
            if r.uniform() < .94:
                b[x, y, -1] = "path"
    for x in range(-2, 4):
        b[x, 7, -1] = "path"
    # the field
    field = []
    for x in range(-1, 8):
        for y in range(0, 5):
            if y == 2:
                b[x, y, -1] = "water"
                b[x, y, -2] = "dirt"
            else:
                b[x, y, -1] = "farm"
                field.append((x, y))
    for x in range(-2, 9):
        for y in (-1, 5):
            b[x, y, -1] = "strip" if y == 5 else b[x, y, -1]
    for i, j in soil:  # freshly dug
        b[i, j, -1] = "farm"
    x, y, w, d = HOME
    panes = house(b, x, y, w, d, 3, 1, (4,), wall="planks", roof="dark")
    other = house(b, -15, 11, 7, 6, 3, 5, (2,), wall="plaster", roof="spruce")
    other += house(b, 12, 15, 6, 6, 3, 1, (4,), wall="plaster", roof="dark")
    other += house(b, -8, 22, 6, 5, 3, 3, (1,), wall="planks", roof="spruce")
    # the church, where he works
    for z in range(11):
        for i in range(5):
            for j in range(5):
                if i in (0, 4) or j in (0, 4):
                    b[-19 + i, 24 + j, z] = "cobble" if (i * 7 + j * 3 + z) % 5 else "moss"
    for z in (3, 4, 8, 9):
        b.pop((-17, 24, z), None)
    for i in range(-1, 6):
        for j in range(-1, 6):
            if i in (-1, 5) or j in (-1, 5):
                b[-19 + i, 24 + j, 10] = "cobble:slab" if (i + j) % 2 else "cobble"
    for q in ((-9, 6, 5), (-13, 1, 6), (13, 6, 6), (16, 1, 5), (10, 24, 6), (-3, 30, 5), (19, 22, 7), (-22, 12, 6), (4, 32, 5)):
        if b.get((q[0], q[1], 0)) is None:
            tree(b, q[0], q[1], q[2], abs(q[0] * 7 + q[1]))
    for p in ((9, 7, 0), (10, 7, 0), (9, 8, 0), (9, 7, 1)):
        b[p] = "hay"
    for k in range(9, 13):
        b[k, 5, 0] = "planks:fence"
    if inside:
        keep = {}
        for (i, j, z), k in b.items():
            if x - 2 <= i <= x + w + 1 and y - 6 <= j <= y + d + 1 or j > 20 or z < 1:
                keep[i, j, z] = k
        b = keep
    whole = dict(b)
    for p in gone(b) if callable(gone) else gone:
        b.pop(p, None)
    build(b)
    out = dict(field=field, whole=whole, blocks=b, panes=[], lamps=[])
    for k, (i, j, z) in enumerate(panes + other):
        flat(f"glass {k}", "glass", 16, 16, (i * 16 + 8, j * 16 + 8, z * 16 + 8))
        if k == 0 and inside:
            continue
        glow = rig.paint(f"window {k}", np.array([[[255, 178, 84.0]]]), 1, 0, glow=1.0)
        flat(f"window {k}", glow, 16, 16, (i * 16 + 8, j * 16 + 11, z * 16 + 8))
        out["panes"].append(glow.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"])
    for i, j, home in ((x + 1, y, 1), (-10, 11, 0), (13, 15, 0), (-5, 22, 0)):
        for z, t in ((0, "oak_door_bottom"), (1, "oak_door_top")):
            o = flat(f"door {i} {z}", t, 16, 16, (i * 16 + 8, j * 16 + 3, z * 16 + 8))
            if home:
                out.setdefault("door", []).append(o)
    grass = [(i * 16 + 8 + r.uniform(-3, 3), j * 16 + 8 + r.uniform(-3, 3), 0) for i in range(X0, X1) for j in range(Y0, 26) if b.get((i, j, -1)) == "grass" and (i, j, 0) not in b and r.uniform() < .13]
    if free:  # x, y, how far: nothing in front of the camera
        grass = [g for g in grass if math.hypot(g[0] - free[0], g[1] - free[1]) > free[2]]
    if not inside:
        cross("grass", "short_grass", grass[::3] + grass[1::3], 15)
        cross("dandelion", "dandelion", grass[2::9])
        cross("poppy", "poppy", grass[5::9])
    if lit:
        out["lamps"] = [torch(((x - .0) * 16 + 14, y * 16 - 2, 24), 9000), torch((-10 * 16 - 6, 11 * 16 - 2, 24), 7000)]
    return out


class Wheat:
    """It can grow and die. `lay(stages)`: for each plant 0..7 how far it is, over 7 it withers."""

    def __init__(self, tex, spots):
        self.spots, self.obs = spots, []
        for k in range(8):
            self.obs.append(self._new(f"wheat {k}", f"wheat_stage{k}"))
        a = texture("block/wheat_stage7").copy()
        a[..., :3] = a[..., :3].mean(-1, keepdims=True) * np.array([.62, .50, .40])
        self.dead = self._new("wheat dead", rig.paint("wheat dead", a, .9, .1, clear=True))

    def _new(self, name, tex):
        co, fc, uv = [], [], []
        for x, y in self.spots:
            for k in range(4):
                fc.append(tuple(range(len(co), len(co) + 4)))
                co += [(0, 0, 0)] * 4
                uv += [(0, 0), (1, 0), (1, 1), (0, 1)]
        return rig.mesh(name, co, fc, uv, stuff(tex) if isinstance(tex, str) else tex, False)

    def lay(self, stages, wind=0.0):
        s = np.asarray(stages, float)
        for k, o in enumerate(self.obs + [self.dead]):
            co = np.zeros((len(self.spots) * 16, 3), np.float32)
            some = False
            for i, (x, y) in enumerate(self.spots):
                st = s[i]
                if (int(min(st, 7)) != k) if k < 8 else (st < 7.6):
                    continue
                if k == 7 and st >= 7.6:
                    continue
                some = True
                fall = max(0.0, (st - 7.6) / .8) if k == 8 else 0.0
                cx, cy, tall = x * 16 + 8, y * 16 + 8, 16 * (1 - .75 * min(1, fall))
                lean = wind * tall * .25 + (3 if (x + y) % 2 else -3) * fall
                n = 0
                for off in (-4, 4):
                    for a, b in (((off, -8), (off, 8)), ((-8, off), (8, off))):
                        p, q = (cx + a[0], cy + a[1]), (cx + b[0], cy + b[1])
                        co[i * 16 + n:i * 16 + n + 4] = [(*p, -1), (*q, -1), (q[0] + lean, q[1], tall - 1), (p[0] + lean, p[1], tall - 1)]
                        n += 4
            o.data.vertices.foreach_set("co", co.ravel())
            o.data.update()
            o.hide_render = not some


class Loose:
    """Blocks that let go of the ground, one after the other."""

    def __init__(self, blocks, spots, size=1.0):
        self.obs = []
        for k, p in enumerate(spots):
            kind = blocks.get(p, "planks").partition(":")[0]
            obs = build({(0, 0, 0): kind}, f"loose {k}")
            e = bpy.data.objects.new(f"loose {k}", None)
            bpy.context.scene.collection.objects.link(e)
            for o in obs:
                o.parent, o.location = e, (-8, -8, -8)
            self.obs.append((e, np.array(p) * 16.0 + 8))

    def lay(self, way):
        """way(k, home) gives the place, three angles and the size."""
        for k, (e, home) in enumerate(self.obs):
            at, angles, size = way(k, home)
            e.location, e.rotation_euler, e.scale = [float(v) for v in at], [float(v) for v in angles], (size,) * 3
