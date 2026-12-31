#!/usr/bin/env python3
"""Makes the land of the film out of a square the game has generated itself (seed 4242, 384 by 384 blocks from x -10176, z -6544, as written out
by the test Find): a village on a cliff, just as it is there, and the little that somebody who lives there has put beside the edge.

    python3 -I doubletake/tools/gen_land.py DUMP
"""
import gzip, os, struct, sys
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/doubletake/stage")
rng = np.random.default_rng(4242)


def load(path):
    b = gzip.open(path).read()
    high, long, wide, y, z, x, n = struct.unpack_from(">7i", b)
    p, names = 28, []
    for _ in range(n):
        k = struct.unpack_from(">H", b, p)[0]
        names.append(b[p + 2:p + 2 + k].decode())
        p += 2 + k
    return np.frombuffer(b, ">i2", high * long * wide, p).reshape(high, long, wide).astype(np.int16), names, (x, y, z)


a, pal, (X, Y, Z) = load(sys.argv[1])
pal = [s.replace("minecraft:", "").replace(",waterlogged=false", "").replace("waterlogged=false,", "").replace("[waterlogged=false]", "").replace(",powered=false", "") for s in pal]


def kind(state):
    if state not in pal:
        pal.append(state)
    return pal.index(state)


def name(i):
    return pal[i].split("[")[0]


def of(test, where=None):
    return np.array([test(s.split("[")[0]) for s in pal])[a if where is None else where]


air = kind("air")
a[of(lambda n: n in ("cave_air", "void_air", "light", "chest", "spawner"))] = air


def at(x, y, z):
    return y - Y, z - Z, x - X


def put(x, y, z, state):
    a[at(x, y, z)] = kind(state) if isinstance(state, str) else state


def get(x, y, z):
    return pal[a[at(x, y, z)]]


GROUND = {"stone", "dirt", "grass_block", "sand", "gravel", "clay", "andesite", "diorite", "granite", "coal_ore", "iron_ore", "copper_ore", "sandstone", "coarse_dirt", "tuff", "water"}


def top(x, z):
    y = Y + a.shape[0] - 1
    while name(a[at(x, y, z)]) not in GROUND and name(a[at(x, y, z)]) != "dirt_path":
        y -= 1
    return y + 1


# somebody has spent some days here: what they work with, a wall they never got done with, and lights against what comes at night
for x, z, state in ((-9984, -6378, "crafting_table"), (-9983, -6378, "furnace[facing=south,lit=true]"), (-9981, -6378, "chest[facing=south,type=single]"),
                    (-9979, -6376, "torch"), (-9986, -6379, "torch"), (-9982, -6370, "torch"), (-9984, -6365, "torch"), (-9988, -6367, "torch"),
                    (-9987, -6379, "cobblestone"), (-9988, -6378, "cobblestone"), (-9989, -6378, "cobblestone")):
    y = top(x, z)
    put(x, y, z, state)
    put(x, y + 1, z, "air")
put(-9988, top(-9988, -6378) + 1, -6378, "cobblestone")

# where they walk, nothing stands before their eyes
for x in range(-9991, -9985):
    for z in range(-6374, -6371):
        for y in range(top(x, z), top(x, z) + 2):
            if "grass" in get(x, y, z) or "fern" in get(x, y, z):
                put(x, y, z, "air")

# ---- what hangs in the sky without holding on to anything is taken away
full = a != air
held = np.zeros_like(full)
held[:12] = full[:12]
while True:
    more = held.copy()
    more[1:] |= held[:-1]
    more[:-1] |= held[1:]
    more[:, 1:] |= held[:, :-1]
    more[:, :-1] |= held[:, 1:]
    more[:, :, 1:] |= held[:, :, :-1]
    more[:, :, :-1] |= held[:, :, 1:]
    more &= full
    if (more == held).all():
        break
    held = more
print("hung in the sky:", int((full & ~held).sum()))
a[full & ~held] = air

# ---- the ground: what lies deeper than every neighbour's top is seen by nobody (this also fills the caves)
ground = of(lambda n: n in GROUND and n != "water" and n != "farmland" and n != "dirt_path")
H = a.shape[0]
top = np.where(ground.any(0), H - 1 - ground[::-1].argmax(0), -1)
p = np.pad(top, 1, mode="edge")
floor = np.min([p[i:i + top.shape[0], j:j + top.shape[1]] for i in range(3) for j in range(3)], axis=0) - 2
hidden = (np.arange(H)[:, None, None] < floor[None]) & (a != air)
hidden |= (np.arange(H)[:, None, None] < 55 - Y)
a[hidden] = -1


# ---- written column by column as runs: how many of what, from the lowest up, nothing above the last
used = np.unique(np.concatenate([np.unique(m[(m >= 0) & (m != air)]) for m in (a,)]))
ids = np.zeros(len(pal) + 1, np.uint16)  # -1 -> 0: ground nobody sees; air -> 1
ids[air] = 1
ids[used] = np.arange(len(used)) + 2
highest = int(np.nonzero(((a >= 0) & (a != air)).any((1, 2)))[0].max()) + 1
cells = ids[a[:highest]].transpose(1, 2, 0)  # z, x, y
change = np.ones(cells.shape, bool)
change[..., 1:] = cells[..., 1:] != cells[..., :-1]
flat = cells.reshape(-1, highest)
rows, start = np.nonzero(change.reshape(-1, highest))
ends = np.empty_like(start)
ends[:-1] = start[1:]
ends[-1] = highest
ends[ends <= start] = highest
values = flat[rows, start]
keep = ~((values == 1) & (ends == highest))
rows, length, values = rows[keep], (ends - start)[keep], values[keep]
counts = np.bincount(rows, minlength=flat.shape[0])
assert length.max() < 256 and counts.max() < 256
head = struct.pack(">7i", highest, a.shape[1], a.shape[2], Y, Z, X, len(used))
for u in used:
    s = pal[u].encode()
    head += struct.pack(">H", len(s)) + s
runs = np.zeros(len(values), np.dtype([("n", "u1"), ("id", ">u2")]))
runs["n"], runs["id"] = length, values
os.makedirs(OUT, exist_ok=True)
with open(f"{OUT}/land.bin", "wb") as f:
    f.write(gzip.compress(head + counts.astype(np.uint8).tobytes() + runs.tobytes(), 9, mtime=0))
print(a.shape, "kinds", len(used), "runs", len(values), "bytes", os.path.getsize(f"{OUT}/land.bin"))
