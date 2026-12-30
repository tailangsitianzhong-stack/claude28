"""What stands around him: chess men, a board, a square world, a study."""
import math
from pathlib import Path

import numpy as np
from PIL import Image

import rig
from rig import X, Y, Z, card, mesh, paint, place, rot, speckle, still

BOX = (1, 1, 1, 1)
MEN = {  # height, width, how round
    "pawn": [(0, 5.0), (.9, 5.0), (.9, 4.2), (1.7, 3.6), (2.0, 2.3), (4.2, 1.7), (4.4, 2.8), (4.9, 2.8), (5.0, 2.0), (5.2, 3.2), (7.6, 3.2), (7.9, 2.6)],
    "rook": [(0, 5.8), (1.1, 5.8), (1.1, 4.9), (2.0, 4.2), (2.4, 3.3), (6.6, 3.0), (6.9, 4.4), (9.3, 4.4)],
    "bishop": [(0, 5.8), (1.1, 5.8), (1.1, 4.8), (2.0, 4.0), (2.4, 2.8), (6.6, 1.9), (6.8, 3.4), (7.4, 3.4), (7.5, 2.4), (8.2, 3.3), (9.8, 3.1), (11.0, 1.5), (11.1, 1.3), (12.0, 1.2)],
    "queen": [(0, 6.4), (1.2, 6.4), (1.2, 5.3), (2.2, 4.4), (2.7, 3.0), (8.6, 2.1), (8.8, 3.7), (9.5, 3.7), (9.6, 2.7), (12.0, 4.5), (12.4, 4.5), (12.5, 1.9), (13.6, 1.7)],
    "king": [(0, 6.4), (1.2, 6.4), (1.2, 5.3), (2.2, 4.5), (2.7, 3.2), (9.0, 2.4), (9.2, 4.0), (10.0, 4.0), (10.1, 2.9), (12.8, 4.2), (13.3, 3.4)],
}
HORSE = ["....11.......", "...1111......", "..1111111....", ".11111111....", "1111111111...", "11111111111..", "111.1111111..", "....1111111..", "...11111111..", "..111111111..", "..111111111..", "...11111111.."]


def join(obs, name):
    import bpy
    for o in bpy.context.scene.objects:
        o.select_set(False)
    for o in obs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = obs[0]
    bpy.context.view_layer.update()
    bpy.ops.object.join()
    obs[0].name = name
    return obs[0]


def voxels(name, rows, size, deep, mat):
    co, faces, on = [], [], {(x, len(rows) - 1 - y) for y, r in enumerate(rows) for x, c in enumerate(r) if c == "1"}
    wide = len(rows[0])
    for x, z in on:
        a = np.array([(x - wide / 2) * size, 0, z * size])
        c = [a + np.array([i * size, j * deep / 2, k * size]) for k in (0, 1) for j in (-1, 1) for i in (0, 1)]
        for near, f in (((x, z, 1), (0, 1, 5, 4)), ((x, z, 2), (3, 2, 6, 7)), ((x + 1, z), (1, 3, 7, 5)), ((x - 1, z), (2, 0, 4, 6)), ((x, z + 1), (4, 5, 7, 6)), ((x, z - 1), (2, 3, 1, 0))):
            if near in on:
                continue
            faces.append(tuple(range(len(co), len(co) + 4)))
            co += [c[i] for i in f]
    return mesh(name, co, faces, [(0, 0), (1, 0), (1, 1), (0, 1)] * len(faces), mat, False)


def man(kind, mat, name):
    if kind == "knight":
        foot = still(name, mat, BOX, [(z, w, w, 0.6) for z, w in [(0, 5.8), (1.1, 5.8), (1.1, 4.9), (2.0, 4.4), (2.3, 4.0)]])
        horse = voxels(name + " h", HORSE, 0.66, 2.4, mat)
        horse.location = (0.3, 0, 2.2)
        return join([foot, horse], name)
    o = still(name, mat, BOX, [(z, w, w, min(0.6, w * 0.25)) for z, w in MEN[kind]])
    if kind == "rook":
        parts = [o]
        for x in (-1, 1):
            for y in (-1, 1):
                b = still(name + " t", mat, BOX, [(0, 1.5, 1.5, .1), (1.3, 1.5, 1.5, .1)])
                b.location = (x * 1.45, y * 1.45, 9.2)
                parts.append(b)
        return join(parts, name)
    if kind == "king":
        a = still(name + " t", mat, BOX, [(0, .9, .9, .1), (3.4, .9, .9, .1)])
        a.location = (0, 0, 13.2)
        b = still(name + " t", mat, BOX, [(0, 2.8, .9, .1), (.9, 2.8, .9, .1)])
        b.location = (0, 0, 14.6)
        return join([o, a, b], name)
    if kind == "queen":
        parts = [o]
        for x, y in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            b = still(name + " t", mat, BOX, [(0, 1.1, 1.1, .1), (1.2, 1.1, 1.1, .1)])
            b.location = (x * 1.6, y * 1.6, 12.3)
            parts.append(b)
        return join(parts, name)
    return o


def men_paint():
    return paint("white man", speckle((232, 226, 212), 10, 14, 0.05, 1), 0.35, 0.5), paint("black man", speckle((44, 40, 42), 10, 14, 0.14, 2), 0.3, 0.6)


# a game that is nearly over: file, rank, who, whose
GAME = [("g", 1, "king", 0), ("f", 1, "rook", 0), ("f", 2, "pawn", 0), ("g", 2, "pawn", 0), ("h", 3, "pawn", 0), ("d", 5, "knight", 0), ("c", 4, "bishop", 0), ("e", 4, "pawn", 0), ("b", 2, "pawn", 0), ("d", 1, "queen", 0),
        ("g", 8, "king", 1), ("f", 8, "rook", 1), ("g", 7, "pawn", 1), ("h", 7, "pawn", 1), ("f", 7, "pawn", 1), ("d", 6, "pawn", 1), ("c", 6, "knight", 1), ("e", 5, "bishop", 1), ("a", 7, "pawn", 1), ("b", 6, "queen", 1)]


def board(at=(0, 0, 0), scale=1.0, game=GAME, cell=7.0, turned=False):
    """turned: the black men are his."""
    import bpy
    sq = np.zeros((8 * 8, 8 * 8, 3))
    for y in range(8):
        for x in range(8):
            c = (222, 206, 172) if (x + y) % 2 else (72, 54, 44)
            sq[y * 8:y * 8 + 8, x * 8:x * 8 + 8] = speckle(c, 8, 8, 0.05, x * 9 + y)
    top = still("board top", paint("board side", speckle((60, 42, 32), 64, 8), 0.5, 0.3), BOX, [(-1.6, 8.6 * cell, 8.6 * cell, .5), (-0.02, 8.6 * cell, 8.6 * cell, .5)])
    flat = card("board squares", paint("field", sq, 0.4, 0.4), 8 * cell, 8 * cell)
    flat.rotation_euler = (-math.pi / 2, 0, 0)
    flat.location = (0, 0, 0.03)
    white, black = men_paint()
    obs = [top, flat]
    for k, (f, r, kind, side) in enumerate(game):
        o = man(kind, black if side else white, f"man {k}")
        o.location = (("abcdefgh".index(f) - 3.5) * cell, (r - 4.5) * cell, 0)
        o.rotation_euler = (0, 0, math.pi / 2 * (1 if side else -1) + 0.3)
        obs.append(o)
    e = bpy.data.objects.new("board", None)
    bpy.context.scene.collection.objects.link(e)
    for o in obs:
        o.parent = e
    e.location, e.scale = at, (scale,) * 3
    if turned:
        e.rotation_euler = (0, 0, math.pi)
    return e


def noise(n, seed, rough=0.55, cells=3):
    r = np.random.default_rng(seed)
    out, much = np.zeros((n, n)), 1.0
    c = cells
    while c < n:
        g = r.normal(size=(c + 1, c + 1))
        out += much * np.asarray(Image.fromarray(g.astype(np.float32)).resize((n, n), Image.BICUBIC))
        c, much = c * 2, much * rough
    return out


def world(size=10.0):
    """The earth, as it is here: square."""
    import bpy
    n = 24
    e = bpy.data.objects.new("earth", None)
    bpy.context.scene.collection.objects.link(e)
    faces = [rot(Z, a) for a in (0, 90, 180, 270)] + [rot(X, -90), rot(X, 90)]
    keep, rig.MONO = rig.MONO, False
    for k, r in enumerate(faces):
        h = noise(n, 20 + k)
        a = np.zeros((n, n, 3))
        rng = np.random.default_rng(k)
        a[:] = np.array([34, 86, 190.0]) * (1 + 0.10 * rng.choice([-1, 0, 0, 1], (n, n, 1)))
        a[h > 0.05] = (52, 128, 208)
        land = h > 0.42
        a[land] = np.array([84, 150, 58.0]) * (1 + 0.12 * rng.choice([-1, 0, 1], (int(land.sum()), 1)))
        a[h > 1.15] = (190, 170, 110)
        a[h > 1.7] = (130, 130, 130)
        cold = 3 + (noise(n, 60 + k)[0] > 0) if k < 4 else 0
        if k < 4:
            for x in range(n):
                a[:2 + int(noise(n, 60)[k, x] > 0) + int(noise(n, 61)[k, x] > 0), x] = (240, 246, 250)
                a[n - 2 - int(noise(n, 62)[k, x] > 0):, x] = (240, 246, 250)
        else:
            a[:] = speckle((240, 246, 250), n, n, 0.02, k)
        o = card(f"earth {k}", paint("earth", a, 0.7, 0.2, glow=0.10), size, size)
        o.matrix_world = rig_matrix(r, r @ np.array([0, -size / 2, 0]))
        o.parent = e
        c = np.full((n, n, 4), 255.0)
        c[..., 3] = np.where(noise(n, 40 + k, 0.6) > 1.15, 235, 0)
        o = card(f"cloud {k}", paint("cloud", c, 0.9, 0, clear=True), size * 1.06, size * 1.06)
        o.matrix_world = rig_matrix(r, r @ np.array([0, -size * 0.53, 0]))
        o.parent = e
    rig.MONO = keep
    return e


def rig_matrix(r, at):
    from mathutils import Matrix
    m = np.eye(4)
    m[:3, :3], m[:3, 3] = r, at
    return Matrix(m.tolist())


def wall(name, tex, file, w, h, dark=1.0):
    """So many blocks of one texture."""
    a = np.array(Image.open(Path(tex) / "block" / f"{file}.png").convert("RGB"), float)[:16] * dark
    return card(name, paint(name, np.tile(a, (h, w, 1)), 0.9, 0.1), w * 16, h * 16)


def study(tex):
    """Books, dark wood, a picture of the best move there ever was."""
    a = wall("wall", tex, "dark_oak_planks", 12, 3)
    a.location = (0, 34, 16)
    b = wall("plaster", tex, "smooth_stone", 12, 5, 1.0)
    b.location = (0, 34, 80)
    for x, w in ((-62, 3), (66, 3)):
        o = wall("books", tex, "bookshelf", w, 4)
        o.location = (x, 28, 32)
        o = still("shelf", paint("shelf", speckle((46, 30, 18), 8, 8, .1), .8, .2), BOX, [(0, w * 16 + 3, 8, .3), (66, w * 16 + 3, 8, .3)])
        o.location = (x, 32.6, -1)
    pic = np.zeros((40, 40, 3)) + 24
    for y in range(8):
        for x in range(8):
            pic[4 + y * 4:8 + y * 4, 4 + x * 4:8 + x * 4] = 205 if (x + y) % 2 else 88
    for y, r in enumerate(["01010", "01010", "01010", "00000", "01010"]):
        for x, c in enumerate(r):
            if c == "1":
                pic[10 + y * 4:14 + y * 4, 10 + x * 4:14 + x * 4] = 250
    o = still("frame", paint("gold", speckle((180, 140, 60), 6, 6, .1), .4, .6), BOX, [(0, 25, 1.6, .3), (25, 25, 1.6, .3)])
    o.location = (17, 33, 50)
    o = card("picture", paint("picture", pic, 0.6, 0.3), 22, 22)
    o.location = (17, 32.0, 62.5)
    seat = paint("seat", speckle((66, 24, 22), 12, 16, .08), .5, .4)
    o = still("chair", seat, BOX, [(0, 19, 4, 1.5), (0.8, 21, 5, 2), (22, 21, 5, 2), (23, 19, 4, 1.5)])
    o.location = (0, 7.5, 10)
    top = np.array(Image.open(Path(tex) / "block/dark_oak_planks.png").convert("RGB"), float)
    d = card("desk", paint("desk", np.tile(top, (3, 7, 1)), 0.4, 0.4), 7 * 16, 3 * 16)
    d.rotation_euler = (-math.pi / 2, 0, 0)
    d.location = (0, -28.5, 16)
    f = card("desk front", paint("desk front", np.tile(top, (1, 7, 1)) * .7, 0.6, 0.3), 7 * 16, 16)
    f.location = (0, -52.5, 8)
