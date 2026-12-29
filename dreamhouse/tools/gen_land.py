#!/usr/bin/env python3
"""Makes the land of the film out of a square the game has generated itself (seed 77, 768 by 768 blocks from x -384, z -384, as written out by
grudge's test Dump), turned so that the cave opens to the west onto the field, and what is built there later.

    python3 -I dreamhouse/tools/gen_land.py DUMP

The front of the house is a flat piece of scenery: it stands with its foot along x = 0, and falls to the east as if on a hinge there.
Where the two stand (x 11.5, z 0.5) its open window comes down.
"""
import gzip, os, struct, sys
from math import cos, pi, sin
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/dreamhouse/stage")
rng = np.random.default_rng(77)
MIDDLE, FOOT = -63, -206  # where x = 0, z = 0 is in the world that was generated
AROUND = 172
TURF = 102  # the block one stands on
TURN = {"north": "east", "east": "south", "south": "west", "west": "north"}


def turned(state):
    """A quarter to the right."""
    if "[" not in state:
        return state
    what, props = state[:-1].split("[")
    now = {}
    for prop in props.split(","):
        k, v = prop.split("=")
        k = TURN.get(k, k)
        v = TURN.get(v, v) if k == "facing" else {"x": "z", "z": "x"}.get(v, v) if k == "axis" else v
        now[k] = v
    return what + "[" + ",".join(f"{k}={now[k]}" for k in sorted(now)) + "]"


b = gzip.open(sys.argv[1]).read()
high, long, wide, Y, z0, x0, n = struct.unpack_from(">7i", b)
p, pal = 28, []
for _ in range(n):
    k = struct.unpack_from(">H", b, p)[0]
    pal.append(turned(b[p + 2:p + 2 + k].decode().replace("minecraft:", "")))
    p += 2 + k
a = np.frombuffer(b, ">i2", high * long * wide, p).reshape(high, long, wide).astype(np.int16)
a = a[:, FOOT - z0 - AROUND:FOOT - z0 + AROUND, MIDDLE - x0 - AROUND:MIDDLE - x0 + AROUND]
a = a.transpose(0, 2, 1)[:, :, ::-1].copy()  # south becomes west: new x = -(z - FOOT), new z = x - MIDDLE
X, Z = -AROUND + 1, -AROUND


def kind(state):
    if state not in pal:
        pal.append(state)
    return pal.index(state)


def of(test):
    return np.array([test(s.split("[")[0]) for s in pal])[a]


air = kind("air")
a[of(lambda n: n in ("cave_air", "void_air", "light", "chest", "spawner"))] = air
GROUND = ("stone", "dirt", "grass_block", "sand", "gravel", "clay", "andesite", "diorite", "granite", "coarse_dirt", "coal_ore", "iron_ore", "copper_ore", "emerald_ore", "lapis_ore",
          "deepslate", "tuff", "sandstone", "podzol", "dripstone_block", "calcite", "magma_block", "snow_block", "packed_ice")


def put(x, y, z, state):
    a[y - Y, z - Z, x - X] = kind(state) if isinstance(state, str) else state


def get(x, y, z):
    return pal[a[y - Y, z - Z, x - X]]


ground = of(lambda n: n in GROUND)
top = high - 1 - ground[::-1].argmax(0) + Y

# ---- the field: where the house comes down it is level, a step at most at its edge
for x in range(-15, 31):
    for z in range(-20, 21):
        old = top[z - Z, x - X]
        edge = min(x + 15, 30 - x, z + 20, 20 - z)
        want = TURF if abs(old - TURF) <= 1 or edge > 3 else max(TURF, old - 2 * (edge + 1))
        if want == old:
            continue
        column = [a[y - Y, z - Z, x - X] for y in range(old + 1, old + 4)]
        for y in range(min(want, old), max(want, old) + 4):
            put(x, y, z, "dirt" if y < want else "grass_block[snowy=false]" if y == want else air)
        if abs(old - want) == 1:
            for i, state in enumerate(column):
                put(x, want + 1 + i, z, state)

# ---- the trees around there: each log and leaf belongs to the trunk that is nearest
wood = of(lambda n: n.endswith(("_log", "_leaves", "_wood", "mushroom_block", "mushroom_stem")))
trunks = [(x, z) for x in range(-24, 41) for z in range(-34, 35) for y in (TURF + 1, TURF + 2) if get(x, y, z).split("[")[0].endswith("_log") and get(x, TURF, z).split("[")[0] in ("dirt", "grass_block")]


def trees(which):
    """All blocks of the trees whose trunk is there."""
    found = []
    for y, k, i in np.argwhere(wood[TURF + 1 - Y:TURF + 32 - Y, -30 - Z:31 - Z, -24 - X:41 - X]):
        x, z = i - 24, k - 30
        near = min(trunks, key=lambda t: (t[0] - x) ** 2 + (t[1] - z) ** 2)
        if which(*near) and (near[0] - x) ** 2 + (near[1] - z) ** 2 <= 50:
            found.append((int(x), int(y) + TURF + 1, int(z)))
    return found


for x, y, z in trees(lambda x, z: -6 <= x <= 5 and -4 <= z <= 4):  # what has been cut already
    put(x, y, z, air)
cut = trees(lambda x, z: -17 <= x <= 32 and -26 <= z <= 26)

# ---- the front of the house, one half of it: layers from 0 (windows) over 1 (wall) to 3 (what stands out most); c blocks from its middle, r blocks up
front = {}
QUARTZ, WALL, TEAL, GOLD, GLASS = "quartz_block", "smooth_quartz", "oxidized_cut_copper", "gold_block", "light_blue_stained_glass"
CORNICE = "quartz_stairs[facing=west,half=top,shape=straight]"
MIRROR = {"north": "south", "south": "north"}


def layer(x, r, c, state):
    for side in {1, -1} if c else {1}:
        s = state
        if side < 0 and "facing=" in s:
            f = s.split("facing=")[1].split(",")[0].split("]")[0]
            s = s.replace("facing=" + f, "facing=" + MIRROR.get(f, f)).replace("inner_left", "?").replace("inner_right", "inner_left").replace("?", "inner_right")
        if s is None or s == "air":
            front.pop((x, r, side * c), None)
        else:
            front[x, r, side * c] = s


def row(x, r, c0, c1, state):
    for c in range(c0, c1 + 1):
        layer(x, r, c, state)


def full(r):
    """How far from the middle the house reaches at that height, as pairs from and to."""
    parts = []
    if r <= 19:
        parts.append((0, 4))
    else:
        dome = {20: 4, 21: 4, 22: 4, 23: 3, 24: 2, 25: 1}.get(r)
        if dome is not None:
            parts.append((0, dome))
    if r <= 17:
        parts.append((5, 13))
    if r <= 21:
        parts.append((14, 18))
    else:
        cone = {22: 2, 23: 2, 24: 1, 25: 1, 26: 0}.get(r)
        if cone is not None:
            parts.append((16 - cone, 16 + cone))
    return parts


for r in range(28):
    for c0, c1 in full(r):
        roof = r >= 20 and c0 == 0 or c0 == 5 and r >= 15 or c0 >= 14 and r >= 22
        for x in (0, 1):
            row(x, r, c0, c1, "polished_deepslate" if r == 0 else TEAL if roof else WALL)
# ribs and knobs of the roofs
for r in range(20, 26):
    layer(2, r, 0, GOLD) if r < 25 else None
    if r < 23:
        layer(2, r, 3, "cut_copper" if False else GOLD)
layer(1, 26, 0, GOLD)
layer(1, 27, 0, "end_rod[facing=up]")
layer(1, 27, 16, "end_rod[facing=up]")
row(2, 20, 1, 2, TEAL); row(2, 21, 1, 2, TEAL); row(2, 22, 1, 2, TEAL); row(2, 23, 1, 2, TEAL); layer(2, 24, 1, TEAL); layer(2, 20, 4, TEAL)
row(2, 19, 0, 4, CORNICE)
row(2, 18, 0, 4, GOLD)


def window(x, r0, r1, c0, c1, arch=True):
    for r in range(r0, r1 + 1):
        for c in range(c0, c1 + 1):
            for k in range(1, x + 1):
                layer(k, r, c, "air")
            layer(0, r, c, GLASS)
    if arch and c1 > c0:
        layer(x, r1, c0, "smooth_quartz_stairs[facing=north,half=top,shape=straight]")
        layer(x, r1, c1, "smooth_quartz_stairs[facing=south,half=top,shape=straight]")


# the wings: tall windows between pillars
for c in (5, 9, 13):
    for r in range(1, 15):
        layer(2, r, c, "polished_deepslate" if r == 0 else GOLD if r in (6, 13) else "quartz_pillar[axis=y]")
    layer(2, 0, c, "polished_deepslate")
for c in (6, 10):
    window(1, 2, 5, c, c + 2)
    window(1, 9, 12, c, c + 2)
    for r0 in (1, 8):
        row(2, r0, c, c + 2, "flowering_azalea_leaves[distance=7,persistent=true,waterlogged=false]" if r0 == 8 else "smooth_quartz_stairs[facing=west,half=bottom,shape=straight]")
    for r in (15, 16):  # and in the roof
        layer(2, r, c + 1, WALL if r == 15 else "air")
    layer(2, 16, c + 1, GLASS)
    layer(2, 17, c + 1, "smooth_quartz_slab[type=bottom,waterlogged=false]")
    layer(2, 16, c, "smooth_quartz_stairs[facing=south,half=bottom,shape=straight]")
    layer(2, 16, c + 2, "smooth_quartz_stairs[facing=north,half=bottom,shape=straight]")
row(2, 7, 5, 13, CORNICE)
row(2, 14, 5, 13, CORNICE)
for c in range(5, 14):
    layer(1, 18, c, "gold_block" if c % 4 == 1 else "oxidized_cut_copper_slab[type=bottom,waterlogged=false]")
# the towers, almost round
for r in range(0, 22):
    row(2, r, 15, 17, "polished_deepslate" if r == 0 else WALL)
for r in (7, 14, 21):
    row(2, r, 14, 18, GOLD if r == 21 else QUARTZ)
    row(3, r, 15, 17, CORNICE)
for r0, r1 in ((2, 5), (9, 12), (16, 19)):
    window(2, r0, r1, 16, 16, False)
    layer(3, r0 - 1, 16, "flowering_azalea_leaves[distance=7,persistent=true,waterlogged=false]")
for r, w in ((22, 2), (23, 1), (24, 1), (25, 0)):
    row(2, r, 16 - w, 16 + w, TEAL)
row(3, 22, 15, 17, "oxidized_cut_copper_stairs[facing=west,half=bottom,shape=straight]")
# the middle: a door like a gate between four columns, above it the balcony and the great window, and a gable
for r in range(1, 6):
    for c in (0, 1):
        layer(0, r, c, "dark_oak_planks")
        layer(1, r, c, "dark_oak_trapdoor[facing=east,half=bottom,open=true,powered=false,waterlogged=false]" if r < 5 else GOLD)
        layer(2, r, c, "air")
for c in (2, 4):
    for r in range(0, 8):
        layer(3, r, c, "polished_deepslate" if r == 0 else GOLD if r == 7 else "quartz_pillar[axis=y]")
layer(2, 5, 3, "lantern[hanging=true,waterlogged=false]")
layer(2, 6, 3, QUARTZ)
row(2, 8, 0, 4, WALL)
row(3, 8, 0, 4, CORNICE)
row(3, 9, 0, 4, "diorite_wall[east=none,north=low,south=low,up=false,waterlogged=false,west=none]")
for c in (0, 2, 4):
    layer(3, 9, c, "diorite_wall[east=none,north=low,south=low,up=true,waterlogged=false,west=none]")
HOLE = [(r, c) for r in (10, 11, 12) for c in (0, 1)]
for r, c in HOLE:
    for x in (1, 2, 3):
        layer(x, r, c, "air")
    layer(0, r, c, GLASS)
for r in range(9, 14):
    layer(2, r, 2, "quartz_pillar[axis=y]")
row(2, 13, 0, 1, GOLD)
window(1, 10, 12, 3, 4, False)
for r in range(14, 18):
    row(2, r, 0, 5 - (r - 14), WALL)
    layer(3, r, 5 - (r - 14), "smooth_quartz_stairs[facing=north,half=bottom,shape=straight]")
row(3, 14, 0, 4, CORNICE)
layer(3, 15, 0, GOLD); layer(3, 16, 0, GOLD); layer(3, 15, 1, GOLD)
layer(3, 17, 1, GOLD); layer(3, 17, 0, GOLD); layer(3, 18, 0, GOLD)
# and all there is behind it: boards
for (x, r, c) in [k for k in front if k[0] == 0 or k[0] == 1 and k[1] > 17]:
    if (r, abs(c)) in HOLE or r > 25 or r == 18 and 5 <= abs(c) <= 13:
        continue
    brace = (r + c) % 11 == 0 or (r - c) % 11 == 0
    front[-1, r, c] = "stripped_spruce_log[axis=z]" if r in (0, 8, 16) else "stripped_spruce_log[axis=y]" if abs(c) in (4, 13) else "spruce_planks" if brace else "oak_planks"

# ---- before: where the house is to be
plot = {}
for x, y, z, s in ((17, 1, -5, "crafting_table"), (17, 1, -4, "chest[facing=east,type=single,waterlogged=false]"), (16, 1, 3, "oak_planks"), (16, 1, 4, "oak_planks"), (17, 1, 4, "oak_planks"), (16, 2, 4, "oak_planks"),
                   (18, 1, 6, "oak_log[axis=x]"), (19, 1, 6, "oak_log[axis=x]"), (18, 1, 7, "oak_log[axis=x]"), (19, 1, 7, "oak_log[axis=x]"), (18, 2, 6, "oak_log[axis=x]"), (19, 2, 6, "oak_log[axis=x]"),
                   (0, 1, -3, "oak_fence"), (0, 2, -3, "torch"), (0, 1, 3, "oak_fence"), (0, 2, 3, "torch"), (-5, 1, -3, "oak_fence"), (-5, 2, -3, "torch"), (-5, 1, 3, "oak_fence"), (-5, 2, 3, "torch")):
    plot[x, TURF + y, z] = s
for (x, y, z), s in plot.items():
    put(x, y, z, s)

# ---- after: the way to the door, lamps, what holds the front up, and where they really live
after = {(x, y, z): "air" for x, y, z in [*plot, *cut]}
for x in range(3, 34):
    for z in range(-1, 2):
        after[x, TURF, z] = "polished_andesite" if z else "polished_diorite"
        for y in (1, 2):
            after[x, TURF + y, z] = "air"
for x in range(3, 16):
    for z in range(-1, 2):
        after[x, TURF + 1, z] = "red_carpet"
for x in range(0, 30):
    for z in range(-19, 20):
        for y in (1, 2):
            if (x, TURF + y, z) not in after and get(x, TURF + y, z).split("[")[0] in ("tall_grass", "bush", "short_grass"):
                after[x, TURF + y, z] = "air"  # mown
for z in (-3, 3, -8, 8, -13, 13):
    for y, state in ((1, "spruce_fence"), (2, "spruce_fence"), (3, "spruce_fence"), (4, "lantern[hanging=false,waterlogged=false]")):
        after[30, TURF + y, z] = state
garden = {}  # it is under the house in the end
LEAVES = "flowering_azalea_leaves[distance=7,persistent=true,waterlogged=false]"
for x in range(5, 29):
    for z in (-3, 3):
        garden[x, TURF + 1, z] = LEAVES
for z0_, z1_ in ((6, 16),):
    for side in (-1, 1):
        for z in range(z0_, z1_ + 1):
            for x in (6, 16):
                garden[x, TURF + 1, side * z] = LEAVES
        for x in range(6, 17):
            for z in (z0_, z1_):
                garden[x, TURF + 1, side * z] = LEAVES
        for x in range(9, 14):
            for z in range(z0_ + 3, z1_ - 2):
                garden[x, TURF + 1, side * z] = ("red_tulip", "white_tulip", "pink_tulip")[(x + z) % 3]
        for x, z in ((6, z0_), (6, z1_), (16, z0_), (16, z1_)):
            garden[x, TURF + 2, side * z] = LEAVES
props = {}
for z in (-14, -7, 7, 14):  # poles that lean against it
    for i in range(12):
        for y in (TURF + 12 - i, TURF + 11 - i):
            if y > TURF:
                props[-2 - i, y, z] = "spruce_log[axis=y]"
for z in (-11, 11):
    for y in range(1, 15):
        for x in (-2, -3):
            props[x, TURF + y, z] = f"scaffolding[bottom={'true' if y == 1 else 'false'},distance=0,waterlogged=false]"
hut = {}
for x in range(-12, -7):
    for z in range(-2, 3):
        rim = x in (-12, -8) or z in (-2, 2)
        for y in range(1, 5):
            hut[x, TURF + y, z] = "dirt" if rim or y == 4 else "air"
for y, half in ((1, "lower"), (2, "upper")):
    hut[-8, TURF + y, 0] = f"oak_door[facing=west,half={half},hinge=left,open=false,powered=false]"
hut[-7, TURF + 3, 1] = "wall_torch[facing=east]"
after[-7, TURF + 1, -3] = "crafting_table"
after[-7, TURF + 1, 3] = "chest[facing=east,type=single,waterlogged=false]"
for d in (after, props, hut, garden):  # the grass makes way
    for x, y, z in list(d):
        if y == TURF + 1 and d[x, y, z] != "air" and (x, y + 1, z) not in d and get(x, y + 1, z) != "air":
            d[x, y + 1, z] = "air"
parts = {"front": {(x, TURF + 1 + r, c): s for (x, r, c), s in front.items()}, "after": after, "garden": garden, "props": props, "hut": {k: s for k, s in hut.items() if s != "air"}}
for part in parts.values():
    for s in part.values():
        kind(s)

# ---- whether it can come down like that: level ground under all of it, and nobody under a wall
top = high - 1 - of(lambda n: n in GROUND)[::-1].argmax(0) + Y
for x, r, c in front:
    assert top[c - Z, r - X] <= TURF, (x, r, c)
for i in range(901):
    f = i / 900 * pi / 2
    for x, r, c in front:
        if (r, abs(c)) in HOLE or not -2 <= c <= 2:
            continue
        for u, v in ((x, r), (x + 1, r), (x, r + 1), (x + 1, r + 1), (x + 0.5, r + 0.5)):
            px, py = v * sin(f) + u * cos(f), v * cos(f) - u * sin(f)
            assert not (11.15 < px < 11.85 and 0.05 < py < 1.85 and -0.45 < c + 0.5 < 1.45), (x, r, c, i)

# ---- the ground: what lies deeper than every neighbour's top is seen by nobody (this also fills the caves, all but the one)
ground = of(lambda n: n in GROUND)
rows = np.arange(high)[:, None, None]
top = np.where(ground.any(0), high - 1 - ground[::-1].argmax(0), -1)
q = np.pad(top, 1, mode="edge")
floor = np.min([q[i:i + top.shape[0], j:j + top.shape[1]] for i in range(3) for j in range(3)], axis=0) - 2
hidden = (rows < floor[None]) & (a != air)
hidden |= rows < 55 - Y
fill = (rows < floor[None])
cave = np.zeros_like(fill)
cave[88 - Y:116 - Y, -24 - Z:34 - Z, 28 - X:78 - X] = True
a[fill & ~cave] = -1
a[hidden & ~cave] = -1

used = np.unique(np.concatenate([np.unique(a[(a >= 0) & (a != air)]), np.unique([kind(s) for part in parts.values() for s in part.values() if s != "air"])]))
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
head = struct.pack(">8i", highest, a.shape[1], a.shape[2], Y, Z, X, TURF + 1, len(used))
for u in used:
    s = pal[u].encode()
    head += struct.pack(">H", len(s)) + s
runs = np.zeros(len(values), np.dtype([("n", "u1"), ("id", ">u2")]))
runs["n"], runs["id"] = length, values
tail = struct.pack(">i", len(parts))
for part, blocks in parts.items():
    tail += struct.pack(">H", len(part)) + part.encode() + struct.pack(">i", len(blocks))
    for (x, y, z), s in sorted(blocks.items(), key=lambda one: (one[0][1], one[0][0], one[0][2])):
        tail += struct.pack(">3hH", x, y, z, ids[kind(s)])
os.makedirs(OUT, exist_ok=True)
with open(f"{OUT}/land.bin", "wb") as f:
    f.write(gzip.compress(head + counts.astype(np.uint8).tobytes() + runs.tobytes() + tail, 9, mtime=0))
print(a.shape, "kinds", len(used), "runs", len(values), {k: len(v) for k, v in parts.items()}, "bytes", os.path.getsize(f"{OUT}/land.bin"))
