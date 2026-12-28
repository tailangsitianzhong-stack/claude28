#!/usr/bin/env python3
"""Cuts a village, a river and the mountain behind them out of land the game has generated itself (seed 2026, around x 5236, z -12140) and writes it the way Terrain.java reads it.

    python3 -I elytra/tools/gen_stage.py DUMP
"""
import gzip, os, struct, sys
import numpy as np
from collections import deque

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/budgetelytra/stage")
SOFT = "air water torch lantern vine lichen grass bush seagrass kelp poppy dandelion cornflower daisy bluet tulip wheat carrots potatoes beetroots pane door gate fence slab stairs trapdoor wall leaves litter sign candle snow mushroom carpet bell bed plate bars stonecutter grindstone lectern composter chest path farmland lava light".split()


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


a, pal, (x0, y0, z0) = load(sys.argv[1])
a = a.copy()
names = [s.split("[")[0].replace("minecraft:", "") for s in pal]
air = names.index("air")
for i, n in enumerate(names):
    if n in ("cave_air", "void_air", "light", "chest"):
        a[a == i] = air
soft = np.array([any(w in n.split("_") for w in SOFT) for n in names])
# what would stand between the camera and them
part = a[62 - y0:70 - y0, -12208 - z0:-12188 - z0, 5180 - x0:5198 - x0]
part[np.isin(part, [i for i, n in enumerate(names) if n in ("sugar_cane", "tall_grass", "short_grass", "fern", "large_fern", "bush")])] = air
# what one can get to from the sky, however far under a roof, but not the caves
free = soft[a]
seen = np.zeros_like(free)
seen[-1] = free[-1]
low = 54 - y0
todo = deque(map(tuple, np.argwhere(seen)))
H, Z, X = a.shape
while todo:
    y, z, x = todo.popleft()
    for dy, dz, dx in ((-1, 0, 0), (1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        q = (y + dy, z + dz, x + dx)
        if low <= q[0] < H and 0 <= q[1] < Z and 0 <= q[2] < X and free[q] and not seen[q]:
            seen[q] = True
            todo.append(q)
near = seen.copy()
for axis in range(3):
    near |= np.roll(near, 1, axis) | np.roll(near, -1, axis)
keep = near & (a != air)
keep[:low - 1] = False
ys = np.argwhere(keep.any((1, 2)))
y1, y2 = ys.min(), ys.max() + 1
a, keep, seen = a[y1:y2], keep[y1:y2], seen[y1:y2]
used = np.unique(a[keep])
out = np.zeros(a.shape, ">u2")
out[a == air] = 1  # 0: ground nobody sees, 1: air
for i, u in enumerate(used):
    out[keep & (a == u)] = i + 2
# all of it is moved to the middle of its world
x0, z0 = x0 - 5232, z0 + 12144
head = struct.pack(">7i", *a.shape, y0 + y1, z0, x0, len(used))
for u in used:
    s = pal[u].encode()
    head += struct.pack(">H", len(s)) + s
os.makedirs(OUT, exist_ok=True)
with open(f"{OUT}/land.bin", "wb") as f:
    f.write(gzip.compress(head + out.tobytes(), 9, mtime=0))
print(a.shape, "from", x0, y0 + y1, z0, "blocks", int(keep.sum()), "kinds", len(used), "bytes", os.path.getsize(f"{OUT}/land.bin"))
