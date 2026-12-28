#!/usr/bin/env python3
"""Cuts the two halves of the stage out of terrain the game has generated itself (seed 7741) and writes them the way Terrain.java reads them.

Dumps of the terrain come first: palette and block numbers of a region, one file for the overworld and one for the Nether.

    python3 -I chain/tools/gen_terrain.py DUMPS
"""
import gzip, os, struct, sys
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/arrowchain/stage")
SOFT = "air water lava torch fire vine lichen pointed_dripstone moss_carpet mushroom fungus roots sprouts dripleaf seagrass kelp rail bud cluster chain plant vines fence lantern snow".split()


def load(path):
    b, p = gzip.open(path).read(), 0

    def text():
        nonlocal p
        n = struct.unpack_from(">H", b, p)[0]
        s = b[p + 2:p + 2 + n].decode()
        p += 2 + n
        return s
    x0, y0, z0, size, high = map(int, text().split())
    n = struct.unpack_from(">i", b, p)[0]
    p += 4
    pal = [text() for _ in range(n)]
    return np.frombuffer(b, ">i2", size * size * high, p).reshape(high, size, size).astype(np.int32), pal, (x0, y0, z0)


def soft(state):
    name = state.split("[")[0].replace("minecraft:", "")
    return any(name == s or name.endswith("_" + s) for s in SOFT) or name in ("crimson_stem_", "lava_cauldron")


def lumps(shape, step, seed):
    """Smooth noise from 0 to 1, a new value every so many blocks."""
    rng = np.random.default_rng(seed)
    g = rng.random([s // step + 3 for s in shape])
    for axis, s in enumerate(shape):
        at = np.arange(s) / step
        i = at.astype(int)
        f = (at - i) ** 2 * (3 - 2 * (at - i))
        f = f.reshape([-1 if a == axis else 1 for a in range(3)])
        g = np.take(g, i, axis) * (1 - f) + np.take(g, i + 1, axis) * f
    return g


def spread(light, solid, rounds):
    for _ in range(rounds):
        n = light.copy()
        for axis in range(3):
            for way in (1, -1):
                n = np.maximum(n, np.roll(light, way, axis) - 1)
        light = np.where(solid, 0, n)
    return light


def cut(dump, start, box, fill, torches, level, name, clear=()):
    """start: the world's block that is 0, 0, 0. box: x, y, z from and to (not with it). Written as up, right (z), ahead (x)."""
    a, pal, (x0, y0, z0) = load(dump)
    (x1, x2), (y1, y2), (z1, z2) = box
    a = a[y1 - y0:y2 - y0, z1 - z0:z2 - z0, x1 - x0:x2 - x0].copy()
    pal = list(pal)

    def num(state):
        if state not in pal:
            pal.append(state)
        return pal.index(state)
    air = num("minecraft:air")
    for i, s in enumerate(pal):
        if s.split("[")[0] in ("minecraft:cave_air", "minecraft:void_air"):
            a[a == i] = air
        if any(w in s for w in ("spawner", "chest", "bee", "sculk_", "infested")):
            a[a == i] = num(fill(y1 + 30))
    # rough walls where the piece ends, so that nobody looks out of it
    edge = np.stack(np.broadcast_arrays(*[np.minimum(np.arange(s), s - 1 - np.arange(s)).reshape([-1 if k == ax else 1 for k in range(3)]) for ax, s in enumerate(a.shape)])).min(0)
    wall = edge < 1 + 6 * lumps(a.shape, 5, 3)
    wall[:4] = edge[:4] < 1
    isoft = np.array([soft(s) or "soul_sand" in s for s in pal])  # one can see past that, so there has to be something behind it
    for y in range(a.shape[0]):
        w = wall[y] & isoft[a[y]]
        a[y][w] = num(fill(y1 + y))
    for (x, y, z), what in clear:
        a[y - y1, z - z1, x - x1] = num(what)
    isoft = np.array([soft(s) for s in pal])
    free = isoft[a]
    airy = a == air
    for x, z, near in torches:
        ys = [y for y in range(near - 6, near + 7) if airy[y - y1, z - z1, x - x1] and not free[y - 1 - y1, z - z1, x - x1]]
        y = min(ys, key=lambda y: abs(y - near))
        a[y - y1, z - z1, x - x1] = num("minecraft:torch")
    # nothing comes to life where there is a little light: unseen lights wherever something could stand in the dark
    glow = np.array([15 if any(k in s for k in ("lava", ":fire", "glowstone", "shroomlight")) else 14 if s.endswith(":torch") else 0 for s in pal])
    light = spread(glow[a], ~free, 15)
    stand = np.zeros_like(free)
    stand[1:] = (a[1:] == air) & ~free[:-1]
    put = 0
    while True:
        dark = np.argwhere(stand & (light == 0))
        if not len(dark):
            break
        y, z, x = dark[len(dark) // 2]
        up = min(2, next((k for k in range(1, 3) if a[y + k, z, x] != air), 3) - 1)
        a[y + up, z, x] = num(f"minecraft:light[level={level},waterlogged=false]")
        one = np.zeros_like(light)
        one[y + up, z, x] = level
        light = np.maximum(light, spread(one, ~free, level))
        put += 1
    # only what can be seen, and what is behind its corners
    near = free | (a == (pal.index("minecraft:soul_sand") if "minecraft:soul_sand" in pal else -1))
    for axis in range(3):
        near = near | np.roll(near, 1, axis) | np.roll(near, -1, axis)
    keep = near & (a != air)
    used = np.unique(a[keep])
    table = {int(u): i + 2 for i, u in enumerate(used)}  # 0: leave alone, 1: air
    out = np.zeros(a.shape, np.uint8 if len(used) < 250 else None)
    out[a == air] = 1
    for u, i in table.items():
        out[keep & (a == u)] = i
    head = struct.pack(">6i", *a.shape, y1 - start[1], z1 - start[2], x1 - start[0]) + struct.pack(">i", len(used))
    for u in used:
        s = pal[u].encode()
        head += struct.pack(">H", len(s)) + s
    os.makedirs(OUT, exist_ok=True)
    with open(f"{OUT}/{name}.bin", "wb") as f:
        f.write(gzip.compress(head + out.tobytes(), 9, mtime=0))
    print(name, a.shape, "blocks", int(keep.sum()), "kinds", len(used), "lights", put, "bytes", os.path.getsize(f"{OUT}/{name}.bin"))
    print("  ", sorted({pal[u].split("[")[0].replace("minecraft:", "") for u in used}))


if __name__ == "__main__":
    dumps = sys.argv[1]
    cut(f"{dumps}/over_7741.gz", (-103, 6, -13), ((-128, -62), (-6, 36), (-40, 14)), lambda y: "minecraft:deepslate[axis=y]" if y < 3 else "minecraft:stone",
        [(-109, -14, 7), (-98, -7, 8), (-97, -19, 7), (-90, -10, 6), (-114, -4, 6)], 7, "cave")
    cut(f"{dumps}/nether_7741.gz", (46, 43, 293), ((22, 126), (27, 92), (252, 338)), lambda y: "minecraft:netherrack", [], 9, "nether")
