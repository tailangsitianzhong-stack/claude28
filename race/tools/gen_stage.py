#!/usr/bin/env python3
"""Makes the course out of a strip of land the game has generated itself (seed 2026, from x 7008, z 480 towards the south, as written out by
the test Dump): the race track for the ranking at its start, then plains, a ravine, a river, a mountain and the sea, as they came.

    python3 -I race/tools/gen_stage.py DUMP
"""
import gzip, os, struct, sys
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/fastest/course")
# as in Dump: where the first block of the strip is, along the line, across it, and in height
X0, Z0, Y0 = -96, -160, 40
# the race track, from where to where along the line
TRACK = (-48, 330)


def load(path):
    b = gzip.open(path).read()
    high, wide, long, n = struct.unpack_from(">4i", b)
    p, names = 16, []
    for _ in range(n):
        k = struct.unpack_from(">H", b, p)[0]
        names.append(b[p + 2:p + 2 + k].decode())
        p += 2 + k
    return np.frombuffer(b, ">i2", high * wide * long, p).reshape(high, wide, long).astype(np.int16), names


a, pal = load(sys.argv[1])
pal = [s.replace("minecraft:", "") for s in pal]


def kind(state):
    if state not in pal:
        pal.append(state)
    return pal.index(state)


def of(test):
    return np.array([test(s.split("[")[0]) for s in pal])[a]


air = kind("air")
a[of(lambda n: n in ("cave_air", "void_air", "light", "chest", "spawner"))] = air

# trees that stand in the way of the camera or of the runners: their trunks go, and then all leaves that no trunk is near
X = X0 + np.arange(a.shape[2])
Z = Z0 + np.arange(a.shape[1])
log = of(lambda n: n.endswith(("_log", "_wood", "_stem")) and "mushroom" not in n)
clear = ((Z >= -8) & (Z <= 22))[:, None] & ((X <= 380))[None, :]
clear |= ((Z >= -3) & (Z <= 3))[:, None]  # and a way through every forest, for who runs
a[log & clear[None]] = air
log &= ~clear[None]
leaf = of(lambda n: n.endswith("_leaves"))
held = log.copy()
for _ in range(5):
    near = held.copy()
    for axis in range(3):
        near[tuple(slice(1, None) if i == axis else slice(None) for i in range(3))] |= held[tuple(slice(None, -1) if i == axis else slice(None) for i in range(3))]
        near[tuple(slice(None, -1) if i == axis else slice(None) for i in range(3))] |= held[tuple(slice(1, None) if i == axis else slice(None) for i in range(3))]
    held |= near & leaf
a[leaf & ~held] = air
tall = of(lambda n: n in ("tall_grass", "large_fern", "sugar_cane", "sunflower", "lilac", "rose_bush", "peony", "bush", "vine"))
a[tall & clear[None]] = air

# the ground: what lies deeper than every neighbour's top is seen by nobody (this also fills the caves)
GROUND = ("stone", "dirt", "grass_block", "sand", "red_sand", "gravel", "clay", "andesite", "diorite", "granite", "deepslate", "tuff", "snow_block", "ice", "packed_ice",
          "mud", "podzol", "coarse_dirt", "mycelium", "moss_block", "calcite", "sandstone", "terracotta", "dirt_path", "farmland", "coal_ore", "iron_ore", "copper_ore")
ground = of(lambda n: n in GROUND or n.endswith("_terracotta") or n.endswith("_ore"))
H = a.shape[0]
top = np.where(ground.any(0), H - 1 - ground[::-1].argmax(0), -1)


def lowest(t):
    p = np.pad(t, 1, mode="edge")
    return np.min([p[i:i + t.shape[0], j:j + t.shape[1]] for i in range(3) for j in range(3)], axis=0)


floor = lowest(top) - 1
y = np.arange(H)[:, None, None]
a[(y < floor[None]) & (a != air)] = -1  # ground nobody sees
del ground, log, leaf, held

# the race track: a lane of rails, a path, and blue ice, between kerbs
part = (X >= TRACK[0]) & (X < TRACK[1])
lanes = top[np.ix_((Z >= -5) & (Z <= 6), (X >= 0) & (X < 260))]
h = int(np.median(lanes[lanes >= 62 - Y0]))
print("track at y", h + Y0, "ground under it from", int(lanes.min()) + Y0, "to", int(lanes.max()) + Y0)
BASE = {-5: None, -4: "gravel", -3: "gravel", -2: "smooth_stone", -1: "dirt_path", 0: "dirt_path", 1: "dirt_path", 2: "smooth_stone", 3: "blue_ice", 4: "blue_ice", 5: "blue_ice", 6: None}
for z, base in BASE.items():
    t = z - Z0
    for s in np.nonzero(part)[0]:
        x = X0 + s
        block = base or ("red_concrete" if x // 4 % 2 == 0 else "white_concrete")
        a[h, t, s] = kind(block)
        a[h + 1:h + 12, t, s] = air
        if z == -3:
            a[h + 1, t, s] = kind("powered_rail[powered=true,shape=east_west,waterlogged=false]")
        below = int(top[t, s])
        if below < h - 1:  # over water or a hollow: a bridge, on a post now and then
            a[h - 1, t, s] = kind("spruce_planks")
            if x % 8 == 0 and z in (-4, 5):
                a[max(below, 0):h - 1, t, s] = kind("spruce_log[axis=y]")
# nothing higher than the track between it and the camera
for z in range(7, 23):
    for s in np.nonzero(part)[0]:
        column = a[h + 1:, z - Z0, s]
        if (top[z - Z0, s] > h + 1):
            column[:] = air
            a[h, z - Z0, s] = kind("grass_block[snowy=false]")

# written column by column as runs: how many of what, from the lowest up; nothing above the last
used = np.unique(a[(a >= 0) & (a != air)])
ids = np.zeros(len(pal) + 1, np.uint16)  # -1 → 0: ground nobody sees; air → 1
ids[air] = 1
ids[used] = np.arange(len(used)) + 2
highest = int(np.nonzero(((a >= 0) & (a != air)).any((1, 2)))[0].max()) + 1
cells = ids[a[:highest]].transpose(1, 2, 0)  # z, x, y
change = np.ones(cells.shape, bool)
change[..., 1:] = cells[..., 1:] != cells[..., :-1]
flat = cells.reshape(-1, highest)
starts = change.reshape(-1, highest)
rows, at = np.nonzero(starts)
ends = np.empty_like(at)
ends[:-1] = at[1:]
ends[-1] = highest
ends[ends <= at] = highest
values = flat[rows, at]
keep = ~((values == 1) & (ends == highest))  # air at the top needs no run
rows, length, values = rows[keep], (ends - at)[keep], values[keep]
counts = np.bincount(rows, minlength=flat.shape[0])
assert length.max() < 256 and counts.max() < 256
head = struct.pack(">6i", highest, a.shape[1], a.shape[2], Y0, Z0, X0) + struct.pack(">i", len(used))
for u in used:
    s = pal[u].encode()
    head += struct.pack(">H", len(s)) + s
runs = np.zeros(len(values), np.dtype([("n", "u1"), ("id", ">u2")]))
runs["n"], runs["id"] = length, values
os.makedirs(OUT, exist_ok=True)
with open(f"{OUT}/land.bin", "wb") as f:
    f.write(gzip.compress(head + counts.astype(np.uint8).tobytes() + runs.tobytes(), 9, mtime=0))
print(a.shape, "kinds", len(used), "runs", len(values), "bytes", os.path.getsize(f"{OUT}/land.bin"))
