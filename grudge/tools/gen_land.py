#!/usr/bin/env python3
"""Makes the land of the film out of a square the game has generated itself (seed 4242, 512 by 512 blocks from x -1560, z 2088, as written out
by the test Dump): the village as it was, what the fire leaves of it, and the house of the one who came.

    python3 -I grudge/tools/gen_land.py DUMP
"""
import gzip, os, struct, sys
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/lastvillager/stage")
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


# the harvest is near
for i, s in enumerate(list(pal)):
    plant = s.split("[")[0]
    if plant in ("wheat", "carrots", "potatoes", "beetroots"):
        a[a == i] = kind(f"{plant}[age={3 if plant == 'beetroots' else 7}]")

GROUND = ("stone", "dirt", "grass_block", "sand", "gravel", "clay", "andesite", "diorite", "granite", "coarse_dirt", "dirt_path", "farmland", "coal_ore", "iron_ore", "copper_ore", "water",
          "deepslate", "tuff", "sandstone", "podzol")
FULL = ("planks", "log", "wood", "cobblestone", "wool", "terracotta", "bricks", "bookshelf", "stone", "dirt", "grass_block", "furnace", "table", "hay_block")


def connected(region):
    """Fences and panes reach out to what is next to them."""
    x0, y0, z0, x1, y1, z1 = region
    for x in range(x0, x1):
        for y in range(y0, y1):
            for z in range(z0, z1):
                s = get(x, y, z)
                n = s.split("[")[0]
                if not (n.endswith("_fence") or n.endswith("_pane")):
                    continue
                sides = []
                for side, dx, dz in (("east", 1, 0), ("north", 0, -1), ("south", 0, 1), ("west", -1, 0)):
                    m = get(x + dx, y, z + dz).split("[")[0]
                    joins = m == n or m.endswith(FULL) or (n.endswith("_fence") and (m.endswith("_fence") or m.endswith("fence_gate")))
                    sides.append(f"{side}={'true' if joins else 'false'}")
                put(x, y, z, f"{n}[{','.join(sides)}]")


# ---- the house of the one who came: under a hill, above the water, and rather comfortable
def home():
    x0, x1, z0, z1, f = -1284, -1273, 2508, 2516, 75  # walls from and to, and the floor
    low, high = (x0 - 9, z0 - 13), (x1 + 13, z1 + 6)
    for x in range(low[0], high[0] + 1):  # level ground, softly into the land around
        for z in range(low[1], high[1] + 1):
            edge = min(x - low[0], high[0] - x, z - low[1], high[1] - z)
            top = max(y for y in range(Y, 100) if name(a[at(x, y, z)]) in GROUND)
            want = f if edge > 4 else f + int(round((top - f) * (1 - edge / 5)))
            for y in range(min(want, top) - 3, 100):
                put(x, y, z, "dirt" if y < want else "grass_block[snowy=false]" if y == want else air)
            if want == f and rng.random() < 0.10 and edge > 1:
                put(x, f + 1, z, "short_grass")
    # floor, walls, frame
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(f + 1, f + 7):
                put(x, y, z, air)
            put(x, f, z, "spruce_planks")
            rim = x in (x0, x1) or z in (z0, z1)
            post = (x in (x0, x1, x0 + 4, x0 + 8) and z in (z0, z1)) or (x in (x0, x1) and z in (z0, z1, z0 + 2, z1 - 2))
            if rim:
                for y in range(f + 1, f + 5):
                    put(x, y, z, "stripped_oak_log[axis=y]" if post else ("cobblestone" if (x * 3 + z * 5) % 4 else "mossy_cobblestone") if y == f + 1 else "oak_planks")
    # windows, two high
    for y in (f + 2, f + 3):
        for x in (x0 + 2, x0 + 6, x0 + 10):
            for z in (z0, z1):
                put(x, y, z, "glass_pane")
        for z in (z0 + 1, z1 - 1):
            put(x1, y, z, "glass_pane")
    # the door is in the middle of the east side, where the way from the hill ends
    dz = (z0 + z1) // 2
    for half, y in (("lower", f + 1), ("upper", f + 2)):
        put(x1, y, dz, f"dark_oak_door[facing=west,half={half},hinge=left,open=false,powered=false]")
    # roof: the ridge runs along x
    for step in range(6):
        for x in range(x0 - 1, x1 + 2):
            y = f + 4 + step
            n, s = z0 - 1 + step, z1 + 1 - step
            if n == s:
                put(x, y, n, "dark_oak_slab[type=bottom]")
                continue
            put(x, y, n, "dark_oak_stairs[facing=south,half=bottom,shape=straight]")
            put(x, y, s, "dark_oak_stairs[facing=north,half=bottom,shape=straight]")
            if x in (x0, x1):
                for z in range(n + 1, s):
                    put(x, y, z, "oak_planks" if y > f + 4 else "stripped_oak_log[axis=z]")
    put(x1, f + 6, dz, "glass_pane")
    put(x1, f + 5, dz, "glass_pane")
    # chimney with a fire in it
    for y in range(f + 1, f + 12):
        put(x0 + 3, y, z0 - 1, "bricks" if (y * 7) % 5 else "cobblestone")
    put(x0 + 3, f + 12, z0 - 1, "campfire[facing=north,lit=true,signal_fire=false]")
    # inside
    put(x0 + 1, f + 1, z0 + 1, "chest[facing=south,type=single]")
    for i, block in enumerate(("furnace[facing=south,lit=true]", "crafting_table", "smithing_table")):
        put(x0 + 4 + i, f + 1, z0 + 1, block)
    put(x0 + 1, f + 1, z1 - 2, "red_bed[facing=west,occupied=false,part=head]")
    put(x0 + 2, f + 1, z1 - 2, "red_bed[facing=west,occupied=false,part=foot]")
    for z in (z1 - 1,):
        for x in range(x0 + 5, x0 + 9):
            put(x, f + 1, z, "bookshelf")
            put(x, f + 2, z, "bookshelf")
    put(x0 + 6, f + 1, z1 - 3, "enchanting_table")
    for x in (x0 + 4, x0 + 8):
        put(x, f + 4, dz, "stripped_oak_log[axis=z]")
        for z in range(z0 + 1, z1):
            put(x, f + 4, z, "stripped_oak_log[axis=z]")
        put(x, f + 3, dz, "lantern[hanging=true]")
    # lamps beside the door, a path towards the hill
    for z in (dz - 2, dz + 2):
        put(x1 + 1, f + 3, z, "wall_torch[facing=east]")
    for x in range(x1 + 1, x1 + 12):
        for z in (dz - 1, dz, dz + 1):
            if z == dz or rng.random() < 0.55:
                put(x, f, z, "dirt_path")
                put(x, f + 1, z, air)
    for x, z in ((x1 + 6, dz + 3), (x1 + 6, dz - 3)):
        for y in (f + 1, f + 2):
            put(x, y, z, "spruce_fence")
        put(x, f + 3, z, "lantern[hanging=false]")
    # what they brought home from the village
    bx, bz = x1 + 2, dz + 4
    for x, y, z, axis in ((bx, 1, bz, "x"), (bx + 1, 1, bz, "y"), (bx, 1, bz + 1, "z"), (bx + 1, 1, bz + 1, "x"), (bx, 2, bz, "z"), (bx + 2, 1, bz, "z")):
        put(x, f + y, z, f"hay_block[axis={axis}]")
    put(x1 + 2, f + 1, dz - 3, "bell[attachment=floor,facing=east,powered=false]")
    put(x1 + 1, f + 1, dz - 4, "barrel[facing=up,open=false]")
    # a field on the north side
    for x in range(x0 + 1, x1 + 1):
        for z in range(z0 - 9, z0 - 3):
            rim = x in (x0 + 1, x1) or z in (z0 - 9, z0 - 4)
            put(x, f + 1, z, air)
            if rim:
                put(x, f + 1, z, "oak_fence" if (x, z) != (x1, z0 - 6) else "oak_fence_gate[facing=east,in_wall=false,open=false,powered=false]")
            elif z == z0 - 7:
                put(x, f, z, "water[level=0]")
            else:
                put(x, f, z, "farmland[moisture=7]")
                put(x, f + 1, z, "wheat[age=7]" if x < x0 + 7 else "carrots[age=7]")
    for x, z in ((x0 + 1, z0 - 9), (x1, z0 - 9), (x0 + 1, z0 - 4), (x1, z0 - 4)):
        put(x, f + 2, z, "torch")
    connected((low[0], f, low[1], high[0], f + 8, high[1]))


home()

# ---- what the fire leaves
before = a.copy()
bx0, bz0, bx1, bz1 = -1372, 2262, -1290, 2396
BURNS = ("oak_planks", "oak_stairs", "oak_slab", "oak_log", "stripped_oak_log", "oak_wood", "stripped_oak_wood", "oak_fence", "oak_door", "oak_trapdoor", "oak_pressure_plate", "oak_fence_gate", "wool", "carpet",
         "bed", "bookshelf", "hay_block", "oak_leaves", "crafting_table", "fletching_table", "cartography_table", "lectern", "loom", "composter", "barrel", "ladder", "flower_pot", "torch", "lantern")
STANDS = ("cobblestone", "cobblestone_stairs", "cobblestone_wall", "cobblestone_slab", "glass_pane", "terracotta", "smooth_stone", "smooth_stone_slab", "stone_bricks", "bell", "furnace", "smoker", "stonecutter", "iron_bars")


def soft(shape, step):
    """Noise without edges, 0 to 1."""
    g = rng.random((shape[0] // step + 2, shape[1] // step + 2))
    z, x = np.meshgrid(np.arange(shape[0]) / step, np.arange(shape[1]) / step, indexing="ij")
    iz, ix = z.astype(int), x.astype(int)
    fz, fx = z - iz, x - ix
    fz, fx = fz * fz * (3 - 2 * fz), fx * fx * (3 - 2 * fx)
    return (g[iz, ix] * (1 - fx) + g[iz, ix + 1] * fx) * (1 - fz) + (g[iz + 1, ix] * (1 - fx) + g[iz + 1, ix + 1] * fx) * fz


zs, xs = slice(bz0 - Z, bz1 - Z), slice(bx0 - X, bx1 - X)
part = a[:, zs, xs]
ends = lambda words: lambda n: n.endswith(words)
wood = of(ends(BURNS), part)
rest = of(ends(STANDS), part) & ~of(lambda n: n == "stone", part)
H, L, W = part.shape
rows = np.arange(H)[:, None, None]
land = of(lambda n: n in GROUND, part)
ground = H - 1 - land[::-1].argmax(0)
rough = 0.65 * soft((L, W), 5) + 0.35 * rng.random((L, W))
trunk = of(lambda n: n.endswith(("oak_log", "oak_wood")), part)
stays = (wood & ~trunk & (rows <= ground + rough * 4.6 - 0.9)) | (trunk & (rows <= ground + 1 + rough * 5.5)) | (rest & (rows <= ground + 1.2 + rough * 4.6))
stays &= ~of(ends(("bed", "oak_door", "oak_trapdoor", "torch", "hay_block", "carpet", "oak_leaves", "glass_pane", "flower_pot", "oak_pressure_plate", "ladder")), part)
stays |= of(ends(("hay_block",)), part) & (rng.random(part.shape) < 0.25) & (rows <= ground + 1)
stays |= of(ends(("glass_pane",)), part) & (rng.random(part.shape) < 0.35) & (rows <= ground + 3 + rough)
built = wood | rest
# and nothing in the air: only what rests on the ground, or is next to what does
held = np.zeros_like(built)
below = np.zeros_like(built)
below[1:] = (land | ~(built | of(lambda n: n in ("air", "short_grass", "tall_grass"), part)))[:-1]
held |= stays & below
for _ in range(14):
    near = np.zeros_like(held)
    near[1:] |= held[:-1]
    near[:, 1:] |= held[:, :-1]
    near[:, :-1] |= held[:, 1:]
    near[:, :, 1:] |= held[:, :, :-1]
    near[:, :, :-1] |= held[:, :, 1:]
    held |= near & stays
gone = built & ~held
part[gone] = air
# scorched ground around the houses, nothing grows on it
foot = (built & (rows > ground)).sum(0) >= 2
close = foot.copy()
for _ in range(2):
    c = close.copy()
    c[1:] |= close[:-1]; c[:-1] |= close[1:]; c[:, 1:] |= close[:, :-1]; c[:, :-1] |= close[:, 1:]
    close = c
burnt = close & (rough + 0.25 * foot > 0.42)
grass = kind("grass_block[snowy=false]")
PLANTS = ("short_grass", "tall_grass", "bush", "dandelion", "poppy", "oxeye_daisy", "cornflower", "azure_bluet", "fern", "leaf_litter", "wildflowers")
for k, i in np.argwhere(close):
    g = ground[k, i]
    if part[g, k, i] == grass and burnt[k, i]:
        part[g, k, i] = kind("coarse_dirt") if rng.random() < 0.7 else kind("gravel") if rng.random() < 0.3 else kind("dirt")
    if g + 2 < H and name(part[g + 1, k, i]) in PLANTS:
        part[g + 1:g + 3, k, i] = air
# fields: trodden down
for i, s in enumerate(list(pal)):
    n = s.split("[")[0]
    if n in ("wheat", "carrots", "potatoes", "beetroots"):
        for y, k, m in np.argwhere(part == i):
            if rng.random() < 0.9:
                part[y, k, m] = air
                if rng.random() < 0.75:
                    part[y - 1, k, m] = kind("dirt")
# charred where it still stands
charred = of(ends(("oak_planks", "oak_log", "oak_wood")), part)
above = np.zeros_like(charred)
above[:-1] = part[1:] == air
for y, k, i in np.argwhere(charred & (rows >= ground)):
    state = pal[part[y, k, i]]
    if rng.random() < (0.3 if above[y, k, i] else 0.04):
        part[y, k, i] = kind("coal_block")
    elif rng.random() < (0.95 if above[y, k, i] else 0.6):
        part[y, k, i] = kind("dark_oak_planks" if "planks" in state else "dark_oak_log[" + state.split("[")[1] if "[" in state else "dark_oak_log[axis=y]")
sooty = of(lambda n: n in ("cobblestone", "mossy_cobblestone"), part)
for y, k, i in np.argwhere(sooty & (rows >= ground)):
    if foot[k, i] and rng.random() < 0.12 + 0.16 * (y - ground[k, i]):
        part[y, k, i] = kind("cobbled_deepslate")
# some of it still burns
fires = 0
solid = of(ends(("oak_planks", "oak_log", "cobblestone", "coarse_dirt", "oak_wood", "coal_block", "cobbled_deepslate")), part)
for y, k, i in np.argwhere(solid[:-1] & (part[1:] == air)):
    wooden = "oak" in name(part[y, k, i]) or name(part[y, k, i]) == "coal_block"
    if foot[k, i] and y >= ground[k, i] - 1 and rng.random() < (0.13 if wooden else 0.03):
        part[y + 1, k, i] = kind("fire[age=0,east=false,north=false,south=false,up=false,west=false]")
        fires += 1
connected((bx0 + 1, 60, bz0 + 1, bx1 - 1, 125, bz1 - 1))
after, a = a, before
print("burnt:", int(gone.sum()), "blocks gone,", fires, "fires")

# ---- the ground: what lies deeper than every neighbour's top is seen by nobody (this also fills the caves)
ground = of(lambda n: n in GROUND and n != "water" and n != "farmland" and n != "dirt_path")
H = a.shape[0]
top = np.where(ground.any(0), H - 1 - ground[::-1].argmax(0), -1)
p = np.pad(top, 1, mode="edge")
floor = np.min([p[i:i + top.shape[0], j:j + top.shape[1]] for i in range(3) for j in range(3)], axis=0) - 2
hidden = (np.arange(H)[:, None, None] < floor[None]) & (a != air)
hidden |= (np.arange(H)[:, None, None] < 55 - Y)
a[hidden] = -1
after[hidden] = -1


# ---- written column by column as runs: how many of what, from the lowest up, nothing above the last; and then what is different afterwards
used = np.unique(np.concatenate([np.unique(m[(m >= 0) & (m != air)]) for m in (a, after)]))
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
other = np.argwhere(a[:highest] != after[:highest])
later = np.zeros(len(other), np.dtype([("y", "u1"), ("z", ">u2"), ("x", ">u2"), ("id", ">u2")]))
later["y"], later["z"], later["x"] = other.T
later["id"] = ids[after[:highest][tuple(other.T)]]
os.makedirs(OUT, exist_ok=True)
with open(f"{OUT}/land.bin", "wb") as f:
    f.write(gzip.compress(head + counts.astype(np.uint8).tobytes() + runs.tobytes() + struct.pack(">i", len(later)) + later.tobytes(), 9, mtime=0))
print(a.shape, "kinds", len(used), "runs", len(values), "different", len(later), "bytes", os.path.getsize(f"{OUT}/land.bin"))
