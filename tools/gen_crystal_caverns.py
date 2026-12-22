#!/usr/bin/env python3
"""Generates every data / asset file of the Crystal Caverns (Phase 3-1): dimension, noise, biomes, ores, features,
block models, textures, loot tables, tags and recipes. Run it again after changing a number here:

    python3 tools/gen_crystal_caverns.py
"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
DATA, ASSETS = f"data/{MOD}", f"assets/{MOD}"


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name): return f"{MOD}:{name}"
def mc(name): return f"minecraft:{name}"
def state(name, **props):
    s = {"Name": name if ":" in name else mc(name)}
    if props: s["Properties"] = props
    return s


# ------------------------------------------------------------------ dimension
MIN_Y, HEIGHT, SEA = 0, 192, 28

write(f"{DATA}/dimension_type/crystal_caverns.json", {
    "ambient_light": 0.1,
    "attributes": {
        "minecraft:audio/ambient_sounds": {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": mc("ambient.cave"), "tick_delay": 6000}},
        "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never",
                                        "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
        "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:gameplay/sky_light_level": 4.0,
        "minecraft:visual/ambient_light_color": "#3a3156",
        "minecraft:visual/fog_start_distance": 24.0,
        "minecraft:visual/fog_end_distance": 176.0,
        "minecraft:visual/sky_light_color": "#8f7aff",
        "minecraft:visual/sky_light_factor": 0.0,
    },
    "cardinal_light": "default", "coordinate_scale": 1.0, "has_ceiling": True, "has_ender_dragon_fight": False,
    "has_fixed_time": True, "has_skylight": False, "height": HEIGHT, "infiniburn": "#minecraft:infiniburn_overworld",
    "logical_height": HEIGHT, "min_y": MIN_Y, "monster_spawn_block_light_limit": 0,
    "monster_spawn_light_level": {"type": mc("uniform"), "min_inclusive": 0, "max_inclusive": 7},
    "skybox": "none", "timelines": [],
})


def climate(t, h):
    return {"temperature": t, "humidity": h, "continentalness": 0.0, "erosion": 0.0, "depth": 0.0, "weirdness": 0.0, "offset": 0.0}


write(f"{DATA}/dimension/crystal_caverns.json", {
    "type": mod("crystal_caverns"),
    "generator": {"type": mc("noise"), "settings": mod("crystal_caverns"), "biome_source": {
        "type": mc("multi_noise"), "biomes": [
            {"biome": mod("crystal_caverns"), "parameters": climate(0.0, 0.0)},
            {"biome": mod("glowmoss_hollow"), "parameters": climate(-0.35, 0.35)},
            {"biome": mod("ember_depths"), "parameters": climate(0.45, -0.25)},
        ]}},
})

# ------------------------------------------------------------------ terrain
write(f"{DATA}/worldgen/density_function/crystal_caverns/base_3d_noise.json", {
    "type": mc("old_blended_noise"), "smear_scale_multiplier": 8.0,
    "xz_scale": 0.25, "y_scale": 0.45, "xz_factor": 90.0, "y_factor": 60.0})


def gradient(from_y, from_v, to_y, to_v):
    return {"type": mc("y_clamped_gradient"), "from_y": from_y, "from_value": from_v, "to_y": to_y, "to_value": to_v}


def add(a, b): return {"type": mc("add"), "argument1": a, "argument2": b}
def mul(a, b): return {"type": mc("mul"), "argument1": a, "argument2": b}


# The nether formula stretched to 192 blocks: solid at the top and bottom, wide open caverns between.
density = {"type": mc("squeeze"), "argument": mul(0.64, {"type": mc("interpolated"), "argument": {
    "type": mc("blend_density"), "argument":
        add(2.5, mul(gradient(-8, 0.0, 22, 1.0),
            add(-2.5, add(0.9375, mul(gradient(HEIGHT - 30, 1.0, HEIGHT, 0.0),
                add(-0.9375, mod("crystal_caverns/base_3d_noise")))))))}})}


def climate_noise(name):
    return {"type": mc("shifted_noise"), "noise": mc(f"nether/{name}"), "shift_x": 0.0, "shift_y": 0.0, "shift_z": 0.0,
            "xz_scale": 0.35, "y_scale": 0.0}


def block(name, **p): return {"type": mc("block"), "result_state": state(name, **p)}
def seq(*rules): return {"type": mc("sequence"), "sequence": list(rules)}
def when(cond, rule): return {"type": mc("condition"), "if_true": cond, "then_run": rule}
def biome_is(*names): return {"type": mc("biome"), "biome_is": [mod(n) for n in names]}
def noise_above(noise, v): return {"type": mc("noise_threshold"), "noise": mc(noise), "min_threshold": v, "max_threshold": 1.7976931348623157e308}


def surface(kind, deep=False):
    return {"type": mc("stone_depth"), "surface_type": kind, "offset": 0, "add_surface_depth": deep, "secondary_depth_range": 0}


surface_rule = seq(
    when({"type": mc("vertical_gradient"), "random_name": mc("bedrock_floor"), "true_at_and_below": {"above_bottom": 0},
          "false_at_and_above": {"above_bottom": 5}}, block("bedrock")),
    when({"type": mc("not"), "invert": {"type": mc("vertical_gradient"), "random_name": mc("bedrock_roof"),
          "true_at_and_below": {"below_top": 5}, "false_at_and_above": {"below_top": 0}}}, block("bedrock")),
    when(biome_is("crystal_caverns"), seq(
        when(surface("floor", True), seq(
            when(noise_above("patch", -0.05), block("calcite")),
            when(noise_above("surface", 0.35), block("smooth_basalt")),
            block("tuff"))),
        when(surface("ceiling", True), when(noise_above("surface", 0.0), block("tuff"))))),
    when(biome_is("glowmoss_hollow"), seq(
        when(surface("floor"), seq(when(noise_above("patch", 0.25), block("clay")), block("moss_block"))),
        when(surface("floor", True), block("rooted_dirt")),
        when(surface("ceiling"), when(noise_above("surface", 0.0), block("moss_block"))))),
    when(biome_is("ember_depths"), seq(
        when(surface("floor", True), seq(
            when(noise_above("patch", 0.5), block("magma_block")),
            when(noise_above("surface", 0.0), block("basalt", axis="y")),
            block("blackstone"))),
        when(surface("ceiling", True), block("basalt", axis="y")))),
)

zero = {k: 0.0 for k in ("barrier", "continents", "depth", "erosion", "fluid_level_floodedness", "fluid_level_spread", "lava",
                         "preliminary_surface_level", "ridges", "vein_gap", "vein_ridged", "vein_toggle")}
write(f"{DATA}/worldgen/noise_settings/crystal_caverns.json", {
    "aquifers_enabled": False, "default_block": state("deepslate", axis="y"), "default_fluid": state("water", level="0"),
    "disable_mob_generation": False, "legacy_random_source": False,
    "noise": {"min_y": MIN_Y, "height": HEIGHT, "size_horizontal": 1, "size_vertical": 2},
    "noise_router": {**zero, "final_density": density, "temperature": climate_noise("temperature"), "vegetation": climate_noise("vegetation")},
    "ore_veins_enabled": False, "sea_level": SEA, "spawn_target": [], "surface_rule": surface_rule})

# ------------------------------------------------------------------ features
write(f"{DATA}/worldgen/configured_feature/ore_mana_crystal.json", {"type": mc("ore"), "config": {
    "discard_chance_on_air_exposure": 0.0, "size": 6, "targets": [
        {"target": {"predicate_type": mc("tag_match"), "tag": mc("stone_ore_replaceables")}, "state": state(mod("mana_crystal_ore"))},
        {"target": {"predicate_type": mc("tag_match"), "tag": mc("deepslate_ore_replaceables")}, "state": state(mod("mana_crystal_ore"))}]}})

CLUSTERS = {"azure": state(mod("azure_cluster"), facing="up", waterlogged="false"),
            "rose": state(mod("rose_cluster"), facing="up", waterlogged="false"),
            "amber": state(mod("amber_cluster"), facing="up", waterlogged="false"),
            "violet": state("amethyst_cluster", facing="up", waterlogged="false")}
for colour, cluster in CLUSTERS.items():
    for size, (lo, hi) in {"small": (4, 8), "large": (10, 18)}.items():
        write(f"{DATA}/worldgen/configured_feature/{colour}_spike_{size}.json", {"type": mod("crystal_spike"), "config": {
            "crystal": state(mod(f"{colour}_crystal")), "cluster": cluster,
            "length": {"type": mc("uniform"), "min_inclusive": lo, "max_inclusive": hi}}})


def height(lo, hi, kind="uniform"):
    return {"type": mc("height_range"), "height": {"type": mc(kind), "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}}


def placed(name, feature, *placement):
    write(f"{DATA}/worldgen/placed_feature/{name}.json", {"feature": feature, "placement": [*placement, {"type": mc("biome")}]})
    return mod(name)


def count(n): return {"type": mc("count"), "count": n}
def rarity(n): return {"type": mc("rarity_filter"), "chance": n}
SQUARE = {"type": mc("in_square")}
TOP = HEIGHT - 6

# (name, vanilla configured feature, tries per chunk, y range): several times richer than the overworld.
ORES = [("coal", "ore_coal", 22, 5, TOP), ("copper", "ore_copper_large", 14, 5, TOP), ("iron", "ore_iron", 32, 5, TOP),
        ("gold", "ore_gold", 14, 5, TOP), ("redstone", "ore_redstone", 14, 5, 100), ("lapis", "ore_lapis", 10, 5, TOP),
        ("emerald", "ore_emerald", 16, 60, TOP), ("diamond", "ore_diamond_medium", 9, 5, 90)]
ore_features = [placed(f"caverns_ore_{n}", mc(f), count(c), SQUARE, height(lo, hi)) for n, f, c, lo, hi in ORES]
mana = placed("caverns_ore_mana_crystal", mod("ore_mana_crystal"), count(8), SQUARE, height(5, TOP))
extra_gold = placed("ember_ore_gold", mc("ore_gold"), count(20), SQUARE, height(5, TOP))
extra_diamond = placed("ember_ore_diamond", mc("ore_diamond_medium"), count(8), SQUARE, height(5, 110))

spikes = {}
for colour, (small, large) in {"azure": (12, 2), "violet": (9, 2), "rose": (5, 3), "amber": (16, 3)}.items():
    spikes[colour] = [placed(f"{colour}_spikes_small", mod(f"{colour}_spike_small"), count(small), SQUARE, height(8, TOP)),
                      placed(f"{colour}_spikes_large", mod(f"{colour}_spike_large"), count(large), SQUARE, height(8, TOP))]
write(f"{DATA}/worldgen/configured_feature/ember_lava_pool.json", {"type": mc("delta_feature"), "config": {
    "contents": state("lava", level="0"), "rim": state("magma_block"),
    "size": {"type": mc("uniform"), "min_inclusive": 3, "max_inclusive": 6},
    "rim_size": {"type": mc("uniform"), "min_inclusive": 0, "max_inclusive": 2}}})
lava_pools = placed("ember_lava_pools", mod("ember_lava_pool"), {"type": mc("count_on_every_layer"), "count": 14})
sparse_azure = placed("azure_spikes_hollow", mod("azure_spike_small"), count(4), SQUARE, height(8, TOP))
lichen = placed("caverns_glow_lichen", mc("glow_lichen"), count(40), SQUARE, height(5, TOP))
springs_lava = placed("ember_spring_lava", mc("spring_lava_overworld"), count(24), SQUARE, height(30, TOP))


def biome(name, fog, water, music, decoration, ores, monsters, extra=None):
    features = [[] for _ in range(11)]
    features[2] = decoration
    features[6] = ores
    features[8] = (extra or {}).get(8, [])
    features[9] = (extra or {}).get(9, [])
    spawners = {k: [] for k in ("ambient", "axolotls", "creature", "misc", "monster", "underground_water_creature", "water_ambient", "water_creature")}
    spawners["monster"] = [{"type": mc(t), "weight": w, "minCount": a, "maxCount": b} for t, w, a, b in monsters]
    spawners["ambient"] = [{"type": mc("bat"), "weight": 10, "minCount": 2, "maxCount": 4}]
    spawners["underground_water_creature"] = [{"type": mc("glow_squid"), "weight": 10, "minCount": 2, "maxCount": 4}]
    write(f"{DATA}/worldgen/biome/{name}.json", {
        "attributes": {
            "minecraft:audio/background_music": {"default": {"min_delay": 6000, "max_delay": 18000, "sound": mc(music)}},
            "minecraft:visual/fog_color": fog, "minecraft:visual/sky_color": fog, "minecraft:visual/water_fog_color": water},
        "carvers": [], "downfall": 0.5, "effects": {"water_color": water}, "features": features, "has_precipitation": False,
        "spawn_costs": {}, "spawners": spawners, "temperature": 0.7})


base_ores = ore_features + [mana, mod("caverns_ore_thunder")]  # the thunder ore is written by gen_weapon_ores.py
biome("crystal_caverns", "#17122b", "#3f8fe4", "music.overworld.dripstone_caves",
      spikes["azure"] + spikes["violet"] + spikes["rose"], base_ores,
      [("zombie", 90, 2, 4), ("skeleton", 100, 2, 4), ("spider", 70, 1, 3), ("cave_spider", 40, 1, 3), ("creeper", 50, 1, 2), ("enderman", 8, 1, 1)],
      {9: [lichen]})
biome("glowmoss_hollow", "#10261f", "#35c9a8", "music.overworld.lush_caves",
      [sparse_azure], base_ores,
      [("slime", 80, 2, 4), ("spider", 90, 2, 4), ("bogged", 60, 1, 3), ("zombie", 60, 1, 3), ("witch", 12, 1, 1)],
      {9: [lichen, mc("lush_caves_ceiling_vegetation"), mc("cave_vines"), mc("lush_caves_vegetation"), mc("spore_blossom")]})
biome("ember_depths", "#2b1410", "#7a5a4a", "music.nether.basalt_deltas",
      [lava_pools] + spikes["amber"], base_ores + [extra_gold, extra_diamond],
      [("magma_cube", 40, 1, 3), ("zombie", 90, 2, 4), ("skeleton", 90, 2, 4), ("creeper", 60, 1, 2), ("enderman", 12, 1, 1)],
      {8: [springs_lava]})

# ------------------------------------------------------------------ tags, loot, recipes
CRYSTALS = ["azure_crystal", "rose_crystal", "violet_crystal", "amber_crystal"]
CLUSTER_BLOCKS = ["azure_cluster", "rose_cluster", "amber_cluster"]


def tag(path, *values):
    """Later generators add to some of these files; keep what they wrote."""
    full = os.path.join(ROOT, f"data/{path}.json")
    old = json.load(open(full))["values"] if os.path.exists(full) else []
    write(f"data/{path}.json", {"values": old + [v for v in values if v not in old]})


tag("minecraft/tags/block/mineable/pickaxe", *map(mod, CRYSTALS + CLUSTER_BLOCKS + ["mana_crystal_ore", "mana_crystal_block"]))
tag("minecraft/tags/block/needs_iron_tool", mod("mana_crystal_ore"), mod("mana_crystal_block"))
tag("c/tags/block/ores", mod("mana_crystal_ore"))
tag("c/tags/item/ores", mod("mana_crystal_ore"))
tag("c/tags/item/gems", mod("mana_crystal"))


def loot(name, entry, conditions=True):
    pool = {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}
    if conditions: pool["conditions"] = [{"condition": mc("survives_explosion")}]
    write(f"{DATA}/loot_table/blocks/{name}.json", {"type": mc("block"), "pools": [pool], "random_sequence": mod(f"blocks/{name}")})


for b in CRYSTALS + CLUSTER_BLOCKS + ["mana_crystal_block"]:
    loot(b, {"type": mc("item"), "name": mod(b)})
loot("mana_crystal_ore", {"type": mc("alternatives"), "children": [
    {"type": mc("item"), "name": mod("mana_crystal_ore"), "conditions": [{"condition": mc("match_tool"), "predicate": {"predicates": {
        "minecraft:enchantments": [{"enchantments": mc("silk_touch"), "levels": {"min": 1}}]}}}]},
    {"type": mc("item"), "name": mod("mana_crystal"), "functions": [
        {"function": mc("apply_bonus"), "enchantment": mc("fortune"), "formula": mc("ore_drops")}, {"function": mc("explosion_decay")}]}]}, False)

write(f"{DATA}/recipe/crystal_key.json", {"type": mc("crafting_shaped"), "category": "equipment",
      "pattern": [" A ", "ADA", " G "], "key": {"A": mc("amethyst_shard"), "D": mc("diamond"), "G": mc("gold_ingot")},
      "result": {"id": mod("crystal_key")}})
write(f"{DATA}/recipe/mana_crystal_block.json", {"type": mc("crafting_shaped"), "category": "building", "pattern": ["MMM", "MMM", "MMM"],
      "key": {"M": mod("mana_crystal")}, "result": {"id": mod("mana_crystal_block")}})
write(f"{DATA}/recipe/mana_crystal_from_block.json", {"type": mc("crafting_shapeless"), "category": "misc",
      "ingredients": [mod("mana_crystal_block")], "result": {"id": mod("mana_crystal"), "count": 9}})

# ------------------------------------------------------------------ models
def item_def(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": model}})


for b in CRYSTALS + ["mana_crystal_ore", "mana_crystal_block"]:
    write(f"{ASSETS}/blockstates/{b}.json", {"variants": {"": {"model": mod(f"block/{b}")}}})
    write(f"{ASSETS}/models/block/{b}.json", {"parent": mc("block/cube_all"), "textures": {"all": mod(f"block/{b}")}})
    item_def(b, mod(f"block/{b}"))
for b in CLUSTER_BLOCKS:
    m = mod(f"block/{b}")
    write(f"{ASSETS}/blockstates/{b}.json", {"variants": {
        "facing=down": {"model": m, "x": 180}, "facing=east": {"model": m, "x": 90, "y": 90}, "facing=north": {"model": m, "x": 90},
        "facing=south": {"model": m, "x": 90, "y": 180}, "facing=up": {"model": m}, "facing=west": {"model": m, "x": 90, "y": 270}}})
    write(f"{ASSETS}/models/block/{b}.json", {"parent": mc("block/cross"), "textures": {"cross": m}})
    write(f"{ASSETS}/models/item/{b}.json", {"parent": mc("item/generated"), "textures": {"layer0": m}})
    item_def(b, mod(f"item/{b}"))
write(f"{ASSETS}/blockstates/crystal_gate.json", {"variants": {"axis=x": {"model": mod("block/crystal_gate_ns")}, "axis=z": {"model": mod("block/crystal_gate_ew")}}})
for side in ("ns", "ew"):
    write(f"{ASSETS}/models/block/crystal_gate_{side}.json", {"parent": mc(f"block/nether_portal_{side}"),
          "textures": {"particle": mod("block/crystal_gate"), "portal": mod("block/crystal_gate")}})
for i in ("mana_crystal", "crystal_key"):
    parent = "item/handheld" if i == "crystal_key" else "item/generated"
    write(f"{ASSETS}/models/item/{i}.json", {"parent": mc(parent), "textures": {"layer0": mod(f"item/{i}")}})
    item_def(i, mod(f"item/{i}"))

# ------------------------------------------------------------------ textures
def save(img, path):
    full = os.path.join(ROOT, ASSETS, "textures", path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


PALETTES = {  # dark -> light
    "azure": ["#1b5f9e", "#2787c9", "#3fb1ea", "#7ad8fb", "#d6f8ff"],
    "rose": ["#9c2f6d", "#c9488d", "#ea70ae", "#fba5cf", "#ffe3f1"],
    "violet": ["#4f2f9e", "#6b45c4", "#8f68e6", "#b99cfa", "#ece2ff"],
    "amber": ["#a8430f", "#d9691a", "#f7982f", "#ffc865", "#fff1c4"],
    "mana": ["#0f7f78", "#17aa9a", "#38d8bd", "#8bf5dc", "#e8fff8"],
}


def facets(seed, pal, points=9):
    """Tileable crystal facets: Voronoi cells, each lit from the top left with a bright edge."""
    rnd = random.Random(seed)
    pts = [(rnd.uniform(0, 16), rnd.uniform(0, 16), rnd.randrange(1, 4)) for _ in range(points)]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            best = []
            for i, (px, py, shade) in enumerate(pts):
                for ox in (-16, 0, 16):
                    for oy in (-16, 0, 16):
                        dx, dy = x + .5 - px - ox, y + .5 - py - oy
                        best.append((math.hypot(dx * 1.25, dy * .8), i, shade, dx, dy))
            best.sort(key=lambda b: b[0])
            d, i, shade, dx, dy = best[0]
            second = next(b for b in best if b[1] != i)
            level = shade + (1 if dx + dy < -2 else 0) - (1 if dx + dy > 3 else 0)
            if second[0] - d < 0.8: level = 4 if dx + dy < 0 else 0
            img.putpixel((x, y), rgb(pal[max(0, min(4, level))]) + (255,))
    return img


for i, c in enumerate(("azure", "rose", "violet", "amber")):
    save(facets(20 + i, PALETTES[c]), f"block/{c}_crystal.png")
save(facets(41, PALETTES["mana"], 5), "block/mana_crystal_block.png")


def crystal_shard(img, cx, base, tip, half, pal, lean=0.0):
    """One upright pointed crystal, light on its left side."""
    for y in range(tip, base + 1):
        t = (y - tip) / max(1, base - tip)
        w = half * min(1.0, t * 2.2 + 0.15)
        mid = cx + lean * (base - y)
        for x in range(16):
            o = x + .5 - mid
            if abs(o) <= w and 0 <= y < 16:
                level = 4 if o < -w * .45 else 3 if o < 0 else 2 if o < w * .5 else 1
                if y >= base - 1: level = max(0, level - 1)
                img.putpixel((x, y), rgb(pal[level]) + (255,))


for c in ("azure", "rose", "amber"):
    img = Image.new("RGBA", (16, 16))
    pal = PALETTES[c]
    crystal_shard(img, 3.2, 15, 8, 1.5, pal, -.12)
    crystal_shard(img, 12.6, 15, 6, 1.6, pal, .12)
    crystal_shard(img, 10.2, 15, 9, 1.4, pal, .02)
    crystal_shard(img, 7.4, 15, 1, 2.3, pal)
    save(img, f"block/{c}_cluster.png")

rnd = random.Random(7)  # ore: dark slate with teal gems
stone = ["#3b3b40", "#45454b", "#505057", "#5a5a62"]
ore = Image.new("RGBA", (16, 16))
row = [rnd.randrange(4) for _ in range(16)]
for y in range(16):
    for x in range(16):
        n = max(0, min(3, row[y] + rnd.choice((-1, 0, 0, 0, 1))))
        ore.putpixel((x, y), rgb(stone[n]) + (255,))
for gx, gy in ((3, 3), (11, 2), (7, 8), (2, 12), (12, 12)):
    for dx, dy, l in ((0, -1, 4), (-1, 0, 3), (0, 0, 3), (1, 0, 2), (0, 1, 1), (1, 1, 0), (-1, 1, 0), (1, -1, 2)):
        ore.putpixel((gx + dx, gy + dy), rgb(PALETTES["mana"][l]) + (255,))
save(ore, "block/mana_crystal_ore.png")

FRAMES = 24  # the gate: a looping, translucent swirl
gate = Image.new("RGBA", (16, 16 * FRAMES))
stops = [rgb(h) for h in ("#2a1f7a", "#4d3fc4", "#5f8df0", "#7ce0ff", "#e9fbff")]
for f in range(FRAMES):
    a = 2 * math.pi * f / FRAMES
    for y in range(16):
        for x in range(16):
            u, v = 2 * math.pi * x / 16, 2 * math.pi * y / 16
            n = (math.sin(u + math.sin(v + a)) + math.sin(2 * v - a + math.cos(u)) + math.sin(u - 2 * v + a * 2)) / 3
            t = max(0.0, min(0.999, (n + 1) / 2)) ** 1.3 * 4
            i, k = int(t), t - int(t)
            c = tuple(round(stops[i][j] * (1 - k) + stops[i + 1][j] * k) for j in range(3))
            gate.putpixel((x, y + 16 * f), c + (round(135 + 25 * t),))
save(gate, "block/crystal_gate.png")
write(f"{ASSETS}/textures/block/crystal_gate.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})

gem = Image.new("RGBA", (16, 16))
OUT = rgb("#0a4a47") + (255,)
shape = ["................", "................", ".......##.......", "......####......", ".....######.....", "....########....",
         "....########....", "....########....", "....########....", "....########....", "....########....", ".....######.....",
         "......####......", ".......##.......", "................", "................"]
for y, line in enumerate(shape):
    for x, ch in enumerate(line):
        if ch != "#": continue
        edge = any(shape[y + b][x + a] != "#" for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        l = 4 if (x + y) % 16 in (10, 11) and x < 8 else 3 if x < 7 else 2 if x < 9 else 1
        gem.putpixel((x, y), OUT if edge else rgb(PALETTES["mana"][l]) + (255,))
save(gem, "item/mana_crystal.png")

key = Image.new("RGBA", (16, 16))
def px(x, y, c): key.putpixel((x, y), rgb(c) + (255,))
for i in range(8):  # shaft, bottom left -> centre
    px(2 + i, 13 - i, "#f7d560"); px(3 + i, 13 - i, "#b8862b")
for x, y in ((3, 10), (2, 9), (5, 8), (4, 7)): px(x, y, "#f7d560")  # teeth
for (x, y), l in {(11, 1): 4, (10, 2): 4, (11, 2): 3, (12, 2): 2, (9, 3): 3, (10, 3): 4, (11, 3): 3, (12, 3): 2, (13, 3): 1,
                  (9, 4): 3, (10, 4): 3, (11, 4): 2, (12, 4): 1, (13, 4): 1, (10, 5): 2, (11, 5): 1, (12, 5): 0, (11, 6): 0}.items():
    px(x, y, PALETTES["violet"][l])
save(key, "item/crystal_key.png")
print("crystal caverns data written")
