#!/usr/bin/env python3
"""Generates every data / asset file of the Abyssal Kingdom (Phase 3-6): dimension, terrain, biomes, ore, building blocks,
the guards of the seal towers, the monsters of the castle, loot tables, recipes, models and textures. The buildings are
built in Java (com.delversrealm.ruins.AbyssSiteFeature, com.delversrealm.dungeon). Run it again after changing a number
here, after the other generators (it adds to the tags they write):

    python3 tools/gen_abyss_realm.py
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


# ------------------------------------------------------------------ dimension: an endless night under a full moon
MIN_Y, HEIGHT, SEA = 0, 256, 34
write(f"{DATA}/dimension_type/abyssal_kingdom.json", {
    "ambient_light": 0.14,
    "attributes": {
        "minecraft:audio/ambient_sounds": {"loop": mc("ambient.soul_sand_valley.loop"),
                                           "additions": {"sound": mc("ambient.soul_sand_valley.additions"), "tick_chance": 0.004},
                                           "mood": {"block_search_extent": 8, "offset": 2.0, "sound": mc("ambient.cave"), "tick_delay": 6000}},
        "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never",
                                        "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
        "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/eyeblossom_open": True,
        "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:gameplay/sky_light_level": 4.0,
        "minecraft:visual/ambient_light_color": "#3b3a5c",
        "minecraft:visual/fog_start_distance": 12.0,
        "minecraft:visual/fog_end_distance": 230.0,
        "minecraft:visual/sky_light_color": "#8f9cff",
        "minecraft:visual/sky_light_factor": 0.46,
        "minecraft:visual/star_brightness": 0.9,
        "minecraft:visual/sun_angle": 215.0,
        "minecraft:visual/moon_angle": 35.0,
        "minecraft:visual/moon_phase": "full_moon",
    },
    "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": True,
    "height": HEIGHT, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": HEIGHT, "min_y": MIN_Y,
    "monster_spawn_block_light_limit": 0,
    "monster_spawn_light_level": {"type": mc("uniform"), "min_inclusive": 0, "max_inclusive": 7}, "timelines": [],
})


def climate(t, h):
    return {"temperature": t, "humidity": h, "continentalness": 0.0, "erosion": 0.0, "depth": 0.0, "weirdness": 0.0, "offset": 0.0}


write(f"{DATA}/dimension/abyssal_kingdom.json", {
    "type": mod("abyssal_kingdom"),
    "generator": {"type": mc("noise"), "settings": mod("abyssal_kingdom"), "biome_source": {"type": mc("multi_noise"), "biomes": [
        {"biome": mod("ashen_waste"), "parameters": climate(0.05, -0.1)},
        {"biome": mod("pale_thicket"), "parameters": climate(-0.4, 0.2)},
        {"biome": mod("sculk_fen"), "parameters": climate(0.35, 0.35)}]}}})

# ------------------------------------------------------------------ terrain: high plains cut by canyons with black water at the bottom
write(f"{DATA}/worldgen/noise/abyss_height.json", {"firstOctave": -8, "amplitudes": [1.0, 0.6, 0.35, 0.1]})
write(f"{DATA}/worldgen/noise/abyss_canyon.json", {"firstOctave": -8, "amplitudes": [1.0, 0.45, 0.2]})
write(f"{DATA}/worldgen/noise/abyss_canyon_mask.json", {"firstOctave": -9, "amplitudes": [1.0, 0.3]})


def noise(name, xz=1.0, y=1.0): return {"type": mc("noise"), "noise": name if ":" in name else mc(name), "xz_scale": xz, "y_scale": y}
def gradient(from_y, from_v, to_y, to_v):
    return {"type": mc("y_clamped_gradient"), "from_y": from_y, "from_value": from_v, "to_y": to_y, "to_value": to_v}
def add(a, b): return {"type": mc("add"), "argument1": a, "argument2": b}
def mul(a, b): return {"type": mc("mul"), "argument1": a, "argument2": b}
def low(a, b): return {"type": mc("min"), "argument1": a, "argument2": b}
def high(a, b): return {"type": mc("max"), "argument1": a, "argument2": b}
def spline(coordinate, points):  # value -> ground level
    return {"type": mc("spline"), "spline": {"coordinate": coordinate, "points": [{"location": l, "value": (y - 96) / 64, "derivative": 0.0} for l, y in points]}}


PLAINS = [(-1.1, 58), (-0.5, 62), (-0.05, 66), (0.02, 84), (0.38, 88), (0.45, 112), (0.62, 116), (0.72, 150), (1.1, 172)]
CANYON = [(0.0, 20), (0.035, 26), (0.07, 60), (0.1, 180)]
D = f"{DATA}/worldgen/density_function/abyssal_kingdom"
write(f"{D}/height_noise.json", {"type": mc("flat_cache"), "argument": noise(mod("abyss_height"), 1.0, 0.0)})
# Distance from the nearest canyon's middle line; canyons end where the mask is high.
write(f"{D}/canyon.json", {"type": mc("flat_cache"), "argument": add({"type": mc("abs"), "argument": noise(mod("abyss_canyon"), 0.9, 0.0)},
                                                                       high(0.0, mul(1.2, noise(mod("abyss_canyon_mask"), 1.0, 0.0))))})
write(f"{D}/offset.json", {"type": mc("flat_cache"), "argument": {"type": mc("cache_2d"), "argument":
      low(spline(mod("abyssal_kingdom/height_noise"), PLAINS), spline(mod("abyssal_kingdom/canyon"), CANYON))}})
ground = add(gradient(0, 1.5, 192, -1.5), add(mod("abyssal_kingdom/offset"), mul(0.06, noise("surface", 2.0, 2.0))))
caves = low(add(mc("overworld/caves/spaghetti_2d"), mc("overworld/caves/spaghetti_roughness_function")), mc("overworld/caves/noodle"))
buried = add(ground, -0.16)  # caves stay ten blocks below the ground
density = low({"type": mc("squeeze"), "argument": {"type": mc("interpolated"), "argument": {"type": mc("blend_density"), "argument":
              low(ground, mul(5.0, mc("overworld/caves/entrances")))}}},
              {"type": mc("range_choice"), "input": buried, "min_inclusive": 0.0, "max_exclusive": 1000.0,
               "when_in_range": caves, "when_out_of_range": 64.0})
climate_noise = lambda n: {"type": mc("shifted_noise"), "noise": mc(n), "shift_x": mc("shift_x"), "shift_y": 0.0, "shift_z": mc("shift_z"), "xz_scale": 0.42, "y_scale": 0.0}


def block(name, **p): return {"type": mc("block"), "result_state": state(name, **p)}
def seq(*rules): return {"type": mc("sequence"), "sequence": list(rules)}
def when(cond, rule): return {"type": mc("condition"), "if_true": cond, "then_run": rule}
def biome_is(*names): return {"type": mc("biome"), "biome_is": [mod(n) for n in names]}
def above(n, v): return {"type": mc("noise_threshold"), "noise": mc(n), "min_threshold": v, "max_threshold": 1.7976931348623157e308}
def depth(deep=False, second=0): return {"type": mc("stone_depth"), "surface_type": "floor", "offset": 0, "add_surface_depth": deep, "secondary_depth_range": second}
STEEP = {"type": mc("steep")}
DRY = {"type": mc("water"), "offset": -1, "surface_depth_multiplier": 0, "add_stone_depth": False}
DEEPSLATE = block("deepslate", axis="y")

surface = seq(
    when({"type": mc("vertical_gradient"), "random_name": mc("bedrock_floor"), "true_at_and_below": {"above_bottom": 0},
          "false_at_and_above": {"above_bottom": 5}}, block("bedrock")),
    when({"type": mc("above_preliminary_surface")}, seq(
        when(STEEP, when(depth(True), seq(when(above("surface", 0.25), block("basalt", axis="y")), when(above("surface", -0.2), DEEPSLATE), block("blackstone")))),
        when(depth(), when(DRY, seq(
            when(biome_is("pale_thicket"), seq(when(above("patch", 0.35), block("tuff")), block("pale_moss_block"))),
            when(biome_is("sculk_fen"), seq(when(above("patch", 0.15), block("sculk")), when(above("surface", 0.25), block("mud")), block("soul_soil"))),
            when(above("patch", 0.5), block("soul_soil")), when(above("surface", 0.35), block("smooth_basalt")), when(above("surface", -0.2), block("gravel")),
            block("blackstone")))),
        when(depth(), block("gravel")),
        when(depth(True), seq(when(biome_is("pale_thicket"), block("dirt")), when(above("surface", 0.0), block("blackstone")), block("tuff"))))))

zero = {k: 0.0 for k in ("continents", "depth", "erosion", "ridges", "vein_gap", "vein_ridged", "vein_toggle", "lava")}
write(f"{DATA}/worldgen/noise_settings/abyssal_kingdom.json", {
    "aquifers_enabled": True, "default_block": state("deepslate", axis="y"), "default_fluid": state("water", level="0"),
    "disable_mob_generation": False, "legacy_random_source": False,
    "noise": {"min_y": MIN_Y, "height": HEIGHT, "size_horizontal": 1, "size_vertical": 2},
    "noise_router": {**zero, "barrier": noise("aquifer_barrier", 1.0, 0.5), "fluid_level_floodedness": noise("aquifer_fluid_level_floodedness", 1.0, 0.67),
                     "fluid_level_spread": noise("aquifer_fluid_level_spread", 1.0, 0.7142857142857143),
                     "preliminary_surface_level": add(90.0, mul(64.0, mod("abyssal_kingdom/offset"))),
                     "final_density": density, "temperature": climate_noise("temperature"), "vegetation": climate_noise("vegetation")},
    "ore_veins_enabled": False, "sea_level": SEA, "spawn_target": [], "surface_rule": surface})

# ------------------------------------------------------------------ features
CF, PF = f"{DATA}/worldgen/configured_feature", f"{DATA}/worldgen/placed_feature"
SQUARE, IN_BIOME = {"type": mc("in_square")}, {"type": mc("biome")}
def rarity(n): return {"type": mc("rarity_filter"), "chance": n}
def surface_of(kind): return {"type": mc("heightmap"), "heightmap": kind}


write(f"{CF}/ore_abyss.json", {"type": mc("ore"), "config": {"discard_chance_on_air_exposure": 0.0, "size": 6, "targets": [
    {"target": {"predicate_type": mc("tag_match"), "tag": mc(t)}, "state": state(mod("abyss_ore"))} for t in ("stone_ore_replaceables", "deepslate_ore_replaceables")]}})
write(f"{PF}/abyss_ore.json", {"feature": mod("ore_abyss"), "placement": [{"type": mc("count"), "count": 10}, SQUARE,
      {"type": mc("height_range"), "height": {"type": mc("uniform"), "min_inclusive": {"absolute": 5}, "max_inclusive": {"absolute": 110}}}, IN_BIOME]})
write(f"{CF}/abyss_site.json", {"type": mod("abyss_site"), "config": {}})
write(f"{PF}/abyss_site.json", {"feature": mod("abyss_site"), "placement": []})  # once per chunk; decides by itself
write(f"{PF}/abyss_fragments.json", {"feature": mod("ruin_fragment"), "placement": [rarity(4), SQUARE, surface_of("OCEAN_FLOOR_WG"), IN_BIOME]})
for size, lo, hi, chance in (("small", 3, 7, 3), ("large", 10, 19, 16)):
    write(f"{CF}/abyss_spike_{size}.json", {"type": mod("crystal_spike"), "config": {"crystal": state(mod("abyss_crystal")),
          "cluster": state(mod("abyss_cluster"), facing="up", waterlogged="false"), "length": {"type": mc("uniform"), "min_inclusive": lo, "max_inclusive": hi}}})
    write(f"{PF}/abyss_spikes_{size}.json", {"feature": mod(f"abyss_spike_{size}"), "placement": [rarity(chance), SQUARE, surface_of("MOTION_BLOCKING"), IN_BIOME]})
write(f"{PF}/abyss_soul_fire.json", {"feature": mc("patch_soul_fire"), "placement": [rarity(2), SQUARE, surface_of("MOTION_BLOCKING"), IN_BIOME,
      {"type": mc("count"), "count": 40},
      {"type": mc("random_offset"), "xz_spread": {"type": mc("trapezoid"), "max": 7, "min": -7, "plateau": 0}, "y_spread": {"type": mc("trapezoid"), "max": 3, "min": -3, "plateau": 0}},
      {"type": mc("block_predicate_filter"), "predicate": {"type": mc("all_of"), "predicates": [
          {"type": mc("matching_block_tag"), "tag": mc("air")}, {"type": mc("matching_blocks"), "blocks": mc("soul_soil"), "offset": [0, -1, 0]}]}}]})
write(f"{PF}/abyss_pale_oaks.json", {"feature": mc("pale_oak"), "placement": [{"type": mc("count"), "count": 5}, SQUARE,
      {"type": mc("surface_water_depth_filter"), "max_water_depth": 0}, surface_of("OCEAN_FLOOR"), IN_BIOME,
      {"type": mc("block_predicate_filter"), "predicate": {"type": mc("would_survive"), "state": state("pale_oak_sapling", stage="0")}}]})

ORES = [mod(f"caverns_ore_{n}") for n in ("coal", "copper", "iron", "gold", "redstone", "lapis", "emerald", "diamond")] + [mod("abyss_ore"), mod("abyss_ore_umbral")]


def biome(name, attributes, effects, music, spikes, plants, monsters, temperature, downfall):
    features = [[] for _ in range(11)]
    features[2] = [mod(s) for s in spikes]
    features[3] = [mod("abyss_fragments")]
    features[4] = [mod("abyss_site")]
    features[6] = ORES
    features[9] = plants
    spawners = {k: [] for k in ("ambient", "axolotls", "creature", "misc", "monster", "underground_water_creature", "water_ambient", "water_creature")}
    spawners["monster"] = [{"type": t, "weight": w, "minCount": a, "maxCount": b} for t, w, a, b in monsters]
    write(f"{DATA}/worldgen/biome/{name}.json", {
        "attributes": {"minecraft:audio/background_music": {"default": {"min_delay": 6000, "max_delay": 18000, "sound": mc(music)}},
                       **{f"minecraft:visual/{k}": v for k, v in attributes.items()}},
        "carvers": [], "downfall": downfall, "effects": effects, "features": features, "has_precipitation": False,
        "spawn_costs": {}, "spawners": spawners, "temperature": temperature})


def wild(own, weight, least, most):
    """The monsters of a region: its own, now and then a patrol from the castle, and endermen."""
    return [(mod(own), weight, least, most), (mod("abyss_soldier"), 40, 1, 2), (mod("soulfire_archer"), 30, 1, 1), (mc("enderman"), 10, 1, 1)]


def drifting(particle, probability): return [{"particle": {"type": mc(particle)}, "probability": probability}]


biome("ashen_waste", {"fog_color": "#3a3658", "sky_color": "#17152c", "water_fog_color": "#0d0a22", "ambient_particles": drifting("white_ash", 0.02)},
      {"water_color": "#2a2560"}, "music.nether.soul_sand_valley", ["abyss_spikes_small", "abyss_spikes_large"],
      [mod("abyss_soul_fire")],
      wild("ash_revenant", 100, 1, 2), 1.0, 0.0)
biome("pale_thicket", {"fog_color": "#6f7088", "sky_color": "#2a2b42", "water_fog_color": "#1a1c33", "fog_end_distance": 140.0},
      {"water_color": "#4a5080", "grass_color": "#778272", "foliage_color": "#878d76", "dry_foliage_color": "#a0a69c"}, "music.overworld.deep_dark", ["abyss_spikes_small"],
      [mod("abyss_pale_oaks"), mc("pale_moss_patch"), mc("pale_garden_flowers")],
      wild("withered_walker", 100, 1, 2), 0.3, 0.6)
biome("sculk_fen", {"fog_color": "#12303c", "sky_color": "#0b1524", "water_fog_color": "#04141a", "fog_end_distance": 170.0, "ambient_particles": drifting("ash", 0.01)},
      {"water_color": "#123f4c"}, "music.nether.warped_forest", ["abyss_spikes_small", "abyss_spikes_large"],
      [mod("abyss_soul_fire"), mc("sculk_vein")],
      wild("mire_crawler", 100, 1, 3), 0.8, 0.9)

# ------------------------------------------------------------------ tags, block loot, recipes
def add_tag(path, *values):
    """The other generators own some of these files; keep what they wrote."""
    full = os.path.join(ROOT, f"data/{path}.json")
    old = json.load(open(full))["values"] if os.path.exists(full) else []
    write(f"data/{path}.json", {"values": old + [v for v in values if v not in old]})


CUBES = ["abyss_bricks", "cracked_abyss_bricks", "chiseled_abyss_bricks", "abyss_tiles", "abyss_lamp"]
SHAPES = ["abyss_brick_stairs", "abyss_brick_slab", "abyss_brick_wall"]
MASONRY = CUBES + SHAPES
add_tag("minecraft/tags/block/mineable/pickaxe", *[mod(b) for b in ["abyss_ore", "abyss_crystal", "abyss_cluster"] + MASONRY])
add_tag("minecraft/tags/block/needs_diamond_tool", mod("abyss_ore"))
for kind in ("stairs", "slabs", "walls"):
    add_tag(f"minecraft/tags/block/{kind}", mod(f"abyss_brick_{kind if kind == 'stairs' else kind[:-1]}"))
    add_tag(f"minecraft/tags/item/{kind}", mod(f"abyss_brick_{kind if kind == 'stairs' else kind[:-1]}"))
add_tag("c/tags/block/ores", mod("abyss_ore"))
add_tag("c/tags/item/ores", mod("abyss_ore"))


def block_loot(name, entry):
    write(f"{DATA}/loot_table/blocks/{name}.json", {"type": mc("block"), "random_sequence": mod(f"blocks/{name}"), "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}]})


SURVIVES = {"condition": mc("survives_explosion")}
for b in [c for c in MASONRY if c != "abyss_brick_slab"] + ["abyss_crystal", "abyss_cluster"]:
    block_loot(b, {"type": mc("item"), "name": mod(b), "conditions": [SURVIVES]})
block_loot("abyss_brick_slab", {"type": mc("item"), "name": mod("abyss_brick_slab"), "functions": [
    {"function": mc("set_count"), "count": 2.0, "add": False, "conditions": [{"condition": mc("block_state_property"), "block": mod("abyss_brick_slab"), "properties": {"type": "double"}}]},
    {"function": mc("explosion_decay")}]})
block_loot("abyss_ore", {"type": mc("alternatives"), "children": [
    {"type": mc("item"), "name": mod("abyss_ore"), "conditions": [{"condition": mc("match_tool"), "predicate": {"predicates": {
        "minecraft:enchantments": [{"enchantments": mc("silk_touch"), "levels": {"min": 1}}]}}}]},
    {"type": mc("item"), "name": mod("abyss_shard"), "functions": [
        {"function": mc("apply_bonus"), "enchantment": mc("fortune"), "formula": mc("ore_drops")}, {"function": mc("explosion_decay")}]}]})


def shaped(name, pattern, key, count=1, category="building", result=None):
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shaped"), "category": category, "pattern": pattern, "key": key,
                                          "result": {"id": result or mod(name), **({"count": count} if count > 1 else {})}})


shaped("abyss_key", ["SRS", "CTD"], {"S": mod("royal_seal"), "R": mod("sun_crown"), "C": mod("sun_core"), "D": mod("sun_disc"), "T": mod("forgotten_tablet")}, category="equipment")  # the treasures of the sunlit dungeons
write(f"{DATA}/recipe/netherite_from_abyss_shards.json", {"type": mc("crafting_shapeless"), "category": "misc",
      "ingredients": [mod("abyss_shard")] * 4 + [mc("gold_ingot")] * 4, "result": {"id": mc("netherite_ingot")}})
BRICK = {"#": mod("abyss_bricks")}
shaped("abyss_bricks", ["###", "#A#", "###"], {"#": mc("deepslate_bricks"), "A": mod("abyss_shard")}, 8)
shaped("abyss_tiles", ["##", "##"], BRICK, 4)
shaped("abyss_brick_stairs", ["#  ", "## ", "###"], BRICK, 4)
shaped("abyss_brick_slab", ["###"], BRICK, 6)
shaped("abyss_brick_wall", ["###", "###"], BRICK, 6)
shaped("chiseled_abyss_bricks", ["#", "#"], {"#": mod("abyss_brick_slab")})
shaped("abyss_lamp", ["#A#", "AGA", "#A#"], {"#": mod("abyss_bricks"), "A": mod("abyss_shard"), "G": mc("glowstone")}, 4)
write(f"{DATA}/recipe/cracked_abyss_bricks.json", {"type": mc("smelting"), "category": "blocks", "ingredient": mod("abyss_bricks"), "result": {"id": mod("cracked_abyss_bricks")}, "experience": 0.1, "cookingtime": 200})
for name, count in (("abyss_tiles", 1), ("abyss_brick_stairs", 1), ("abyss_brick_slab", 2), ("abyss_brick_wall", 1), ("chiseled_abyss_bricks", 1)):
    write(f"{DATA}/recipe/{name}_from_stonecutting.json", {"type": mc("stonecutting"), "ingredient": mod("abyss_bricks"), "result": {"id": mod(name), "count": count}})

# ------------------------------------------------------------------ enemies: the castle, and the guards of the seal towers and of the castle's yard
for role, names in {"front": ["abyss_soldier"], "ranged": ["soulfire_archer"], "heavy": ["abyss_knight"], "support": ["abyss_priest"],
                    "guardian": ["abyss_royal_guard"], "boss": ["abyss_king"]}.items():
    write(f"{DATA}/tags/entity_type/dungeon/abyss/{role}.json", {"values": [mod(n) for n in names]})


def guard(entity, weight, health):
    return {"weight": weight, "data": {"entity": {"id": mod(entity), "Health": health, "attributes": [{"id": mc("max_health"), "base": health}]}}}


PATROL = [guard("abyss_soldier", 4, 40.0), guard("soulfire_archer", 3, 32.0), guard("abyss_knight", 1, 56.0)]
GUARDS = [guard("abyss_soldier", 4, 40.0), guard("soulfire_archer", 3, 32.0), guard("abyss_knight", 2, 56.0), guard("abyss_priest", 1, 36.0)]
for kind, total, at_once in (("patrol", 6.0, 3.0), ("normal", 10.0, 4.0), ("ominous", 15.0, 5.0)):
    write(f"{DATA}/trial_spawner/abyss/{kind}.json", {"spawn_range": 4, "total_mobs": total, "total_mobs_added_per_player": 3.0 if kind == "patrol" else 5.0,
          "simultaneous_mobs": at_once, "simultaneous_mobs_added_per_player": 2.0, "ticks_between_spawn": 30, "spawn_potentials": PATROL if kind == "patrol" else GUARDS,
          "loot_tables_to_eject": [{"data": mod("spawners/abyss_supply" if kind == "patrol" else "spawners/abyss_sigil"), "weight": 1}]})


# ------------------------------------------------------------------ loot
def item(name, weight=1, lo=1, hi=1, enchant=None, functions=()):
    e = {"type": mc("item"), "name": name if ":" in name else mc(name), "weight": weight}
    f = list(functions)
    if hi > 1: f.append({"function": mc("set_count"), "count": {"type": mc("uniform"), "min": lo, "max": hi}, "add": False})
    if enchant: f.append({"function": mc("enchant_with_levels"), "levels": {"type": mc("uniform"), "min": enchant[0], "max": enchant[1]}, "options": "#minecraft:on_random_loot"})
    if f: e["functions"] = f
    return e


def table(path, kind, *pools):
    write(f"{DATA}/loot_table/{path}.json", {"type": mc(kind), "random_sequence": mod(path), "pools": [
        {"rolls": {"type": mc("uniform"), "min": lo, "max": hi} if lo != hi else lo, "bonus_rolls": 0.0, "entries": entries} for lo, hi, entries in pools]})


EMPTY = lambda w: {"type": mc("empty"), "weight": w}
CHANCE = lambda c: {"condition": mc("random_chance"), "chance": c}


def leaves(name, *drops):
    """What a monster leaves: (item, chance, least, most)."""
    write(f"{DATA}/loot_table/entities/{name}.json", {"type": mc("entity"), "random_sequence": mod(f"entities/{name}"), "pools": [
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [item(what, 1, lo, hi)], **({"conditions": [CHANCE(chance)]} if chance < 1 else {})} for what, chance, lo, hi in drops]})


SHARD = mod("abyss_shard")
# crest, iron, ember, heartwood and fang are what weapons are made of (gen_weapon_parts.py)
STANDS = {
    "abyss_soldier": ((SHARD, 0.15, 1, 1), (mod("soul_iron"), 0.4, 1, 1), ("bone", 0.5, 1, 2)),
    "soulfire_archer": ((SHARD, 0.15, 1, 1), (mod("soul_iron"), 0.4, 1, 1), ("blaze_powder", 0.3, 1, 1)),
    "abyss_knight": ((SHARD, 0.35, 1, 1), ("iron_ingot", 0.5, 1, 3), ("gold_ingot", 0.3, 1, 2)),
    "abyss_priest": ((SHARD, 0.25, 1, 1), (mod("healing_incense"), 0.12, 1, 1)),
    "abyss_royal_guard": ((SHARD, 1, 3, 3), (mod("royal_crest"), 1, 1, 1), ("netherite_scrap", 1, 1, 1)),
}
for name, drops in STANDS.items():
    leaves(name, *drops)
# those of the three dungeons leave what the ones of the castle do who held their places before
for names, like in ((("gaol_warder", "glass_templar", "masked_duelist"), "abyss_soldier"), (("gaol_arbalist", "prism_cantor", "silhouette_archer"), "soulfire_archer"),
                    (("gaol_brute", "rose_colossus", "fallen_chandelier"), "abyss_knight"), (("gaol_chaplain", "candle_deacon", "dirge_fiddler"), "abyss_priest"),
                    (("gaol_captain", "censer_canon", "mirror_marchioness"), "abyss_royal_guard")):
    for name in names:
        leaves(name, *STANDS[like])
leaves("ash_revenant", (SHARD, 0.12, 1, 1), (mod("ash_ember"), 0.4, 1, 1), ("bone", 0.5, 1, 2), ("phantom_membrane", 0.2, 1, 1))
leaves("withered_walker", (SHARD, 0.15, 1, 1), (mod("pale_heartwood"), 0.4, 1, 1), ("pale_oak_log", 0.6, 1, 3), ("resin_clump", 0.4, 1, 3))
leaves("mire_crawler", (SHARD, 0.12, 1, 1), (mod("mire_fang"), 0.4, 1, 1), ("string", 0.6, 1, 2), ("spider_eye", 0.3, 1, 1))
table("spawners/abyss_sigil", "chest", (1, 1, [item(mod("abyss_sigil"))]))
table("spawners/abyss_supply", "chest", (1, 1, [item("golden_carrot", 4, 3, 6), item("cooked_beef", 3, 3, 6), item("spectral_arrow", 3, 6, 12), item(mod("abyss_shard"), 3, 1, 2), item(mod("healing_incense"), 2)]))
table("chests/abyss_common", "chest",
      (3, 5, [item("golden_carrot", 10, 2, 5), item("arrow", 10, 8, 20), item("gold_ingot", 10, 3, 8), item("emerald", 10, 2, 6), item("diamond", 6, 1, 2),
              item(mod("abyss_shard"), 14, 1, 3), item(mod("mana_crystal"), 8, 2, 5), item("ender_pearl", 6, 1, 3), item("experience_bottle", 6, 2, 6)]),
      (1, 1, [item("book", 3, enchant=(18, 30)), item("golden_apple", 4), item(mod("healing_incense"), 4), item(mod("recall_stone"), 4), EMPTY(4)]))
table("chests/abyss_reward", "chest",
      (4, 6, [item("diamond", 16, 4, 9), item("emerald_block", 10, 1, 3), item("gold_block", 10, 1, 4), item(mod("abyss_shard"), 18, 4, 9),
              item("enchanted_golden_apple", 5), item("experience_bottle", 10, 10, 20)]),
      (1, 1, [item("netherite_ingot", 1, 2, 4)]),
      (1, 1, [item(mod("drill_core"), 1, 2, 4)]),
      (1, 1, [item("netherite_upgrade_smithing_template", 3), item("totem_of_undying", 3), item("nether_star", 2)]),
      (2, 2, [item("book", 8, enchant=(32, 45)), item("netherite_sword", 3, enchant=(30, 42)), item("netherite_pickaxe", 3, enchant=(30, 42)), item("netherite_chestplate", 2, enchant=(30, 42)),
              item("netherite_helmet", 2, enchant=(30, 42)), item("netherite_leggings", 2, enchant=(30, 42)), item("netherite_boots", 2, enchant=(30, 42)), item("mace", 1, enchant=(30, 42))]),
      (1, 1, [item(mod("abyss_crown"), 1), EMPTY(4)]))  # the first victory gives one for certain

# ------------------------------------------------------------------ models
def item_def(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": model}})
def model(name, parent, **textures): write(f"{ASSETS}/models/block/{name}.json", {"parent": mc(f"block/{parent}"), "textures": {k: mod(f"block/{v}") for k, v in textures.items()}})
def blockstate(name, obj): write(f"{ASSETS}/blockstates/{name}.json", obj)


for b in CUBES + ["abyss_ore", "abyss_crystal"]:
    blockstate(b, {"variants": {"": {"model": mod(f"block/{b}")}}})
    model(b, "cube_all", all=b)
    item_def(b, mod(f"block/{b}"))

faces = dict(bottom="abyss_bricks", top="abyss_bricks", side="abyss_bricks")
model("abyss_brick_stairs", "stairs", **faces); model("abyss_brick_stairs_inner", "inner_stairs", **faces); model("abyss_brick_stairs_outer", "outer_stairs", **faces)
variants = {}
for facing, turn in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
    for half in ("bottom", "top"):
        for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
            y = turn + (90 if half == "top" and shape.endswith("right") else -90 if half == "bottom" and shape.endswith("left") else 0)
            v = {"model": mod("block/abyss_brick_stairs" + ("" if shape == "straight" else "_" + shape.split("_")[0]))}
            if half == "top": v["x"] = 180
            if y % 360: v["y"] = y % 360
            if len(v) > 1: v["uvlock"] = True
            variants[f"facing={facing},half={half},shape={shape}"] = v
blockstate("abyss_brick_stairs", {"variants": variants})
item_def("abyss_brick_stairs", mod("block/abyss_brick_stairs"))
model("abyss_brick_slab", "slab", **faces); model("abyss_brick_slab_top", "slab_top", **faces)
blockstate("abyss_brick_slab", {"variants": {"type=bottom": {"model": mod("block/abyss_brick_slab")}, "type=double": {"model": mod("block/abyss_bricks")}, "type=top": {"model": mod("block/abyss_brick_slab_top")}}})
item_def("abyss_brick_slab", mod("block/abyss_brick_slab"))
for part, parent in (("post", "template_wall_post"), ("side", "template_wall_side"), ("side_tall", "template_wall_side_tall"), ("inventory", "wall_inventory")):
    model(f"abyss_brick_wall_{part}", parent, wall="abyss_bricks")
sides = []
for tall, part in (("low", "side"), ("tall", "side_tall")):
    for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        sides.append({"when": {side: tall}, "apply": {"model": mod(f"block/abyss_brick_wall_{part}"), "uvlock": True, **({"y": y} if y else {})}})
blockstate("abyss_brick_wall", {"multipart": [{"when": {"up": "true"}, "apply": {"model": mod("block/abyss_brick_wall_post")}}] + sides})
item_def("abyss_brick_wall", mod("block/abyss_brick_wall_inventory"))

model("abyss_cluster", "cross", cross="abyss_cluster")
blockstate("abyss_cluster", {"variants": {f"facing={f}": {"model": mod("block/abyss_cluster"), **r} for f, r in
           (("down", {"x": 180}), ("east", {"x": 90, "y": 90}), ("north", {"x": 90}), ("south", {"x": 90, "y": 180}), ("up", {}), ("west", {"x": 90, "y": 270}))}})
write(f"{ASSETS}/models/item/abyss_cluster.json", {"parent": mc("item/generated"), "textures": {"layer0": mod("block/abyss_cluster")}})
item_def("abyss_cluster", mod("item/abyss_cluster"))
blockstate("abyss_gate", {"variants": {"axis=x": {"model": mod("block/abyss_gate_ns")}, "axis=z": {"model": mod("block/abyss_gate_ew")}}})
for side in ("ns", "ew"):
    write(f"{ASSETS}/models/block/abyss_gate_{side}.json", {"parent": mc(f"block/nether_portal_{side}"), "textures": {"particle": mod("block/abyss_gate"), "portal": mod("block/abyss_gate")}})
for i in ("abyss_key", "abyss_sigil", "abyss_shard", "abyss_crown"):
    write(f"{ASSETS}/models/item/{i}.json", {"parent": mc("item/handheld" if i == "abyss_key" else "item/generated"), "textures": {"layer0": mod(f"item/{i}")}})
    item_def(i, mod(f"item/{i}"))

# The crown is a picture everywhere but on a head, where the head reaches from 1.6 to 14.4 in every direction.
def bar(x0, y0, z0, x1, y1, z1, part="band"):
    uv = {"band": [0, 0, 16, 5], "tip": [0, 6, 4, 11], "gem": [6, 6, 9, 9]}[part]
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"uv": uv, "texture": "#crown"} for f in ("north", "south", "east", "west", "up", "down")}}


O, I, B, T = -0.2, 0.7, 11.5, 14.8  # outside, inside, bottom and top of the band
parts = [bar(O, B, O, 16.2, T, I), bar(O, B, 15.3, 16.2, T, 16.2), bar(O, B, I, I, T, 15.3), bar(15.3, B, I, 16.2, T, 15.3)]
for a, tall in ((0.0, 4.5), (4.4, 2.5), (7.0, 6.0), (10.0, 2.5), (14.2, 4.5)):
    w = 1.8 if tall != 6.0 else 2.0
    a = max(O, a)
    for lo, hi in ((O, I), (15.3, 16.2)):
        parts.append(bar(a, T, lo, a + w, T + tall, hi, "tip"))
        if 0.5 < a < 14: parts.append(bar(lo, T, a, hi, T + tall, a + w, "tip"))
for lo, hi in ((-0.5, O), (16.2, 16.5)):
    parts.append(bar(6.9, 12.1, lo, 9.1, 14.3, hi, "gem")); parts.append(bar(lo, 12.1, 6.9, hi, 14.3, 9.1, "gem"))
write(f"{ASSETS}/models/item/abyss_crown_worn.json", {"textures": {"crown": mod("item/abyss_crown_worn"), "particle": mod("item/abyss_crown_worn")}, "elements": parts})
write(f"{ASSETS}/items/abyss_crown.json", {"model": {"type": mc("select"), "property": mc("display_context"),
      "cases": [{"when": "head", "model": {"type": mc("model"), "model": mod("item/abyss_crown_worn")}}],
      "fallback": {"type": mc("model"), "model": mod("item/abyss_crown")}}})

# ------------------------------------------------------------------ textures
TEX = os.path.join(ROOT, ASSETS, "textures")
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
def save(img, path): img.save(os.path.join(TEX, path))
def blend(stops, t):
    t = max(0.0, min(0.999, t)) * (len(stops) - 1)
    i, k = int(t), t - int(t)
    return tuple(round(stops[i][j] * (1 - k) + stops[i + 1][j] * k) for j in range(3))


STONE = [rgb(h) for h in ("#171624", "#282740", "#353453", "#444368", "#5a5984")]
GHOST = [rgb(h) for h in ("#16244a", "#355c96", "#6fb0dc", "#bdeaff", "#f6feff")]
VIOLET = [rgb(h) for h in ("#2a1050", "#5a24a0", "#9a4fe6", "#cf9bff", "#fbf0ff")]
GOLD = [rgb(h) for h in ("#5a3410", "#a8691c", "#e0a436", "#f8d873", "#fff6cc")]


def bricks(seed, height=4, width=8, shift=4):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    shade = {}
    for y in range(16):
        row = y // height
        for x in range(16):
            u = (x + (shift if row % 2 else 0)) % 16
            joint = y % height == height - 1 or u % width == width - 1
            s = shade.setdefault((row, u // width), rnd.choice((1, 2, 2, 3)))
            edge = y % height == 0 or u % width == 0
            n = 0 if joint else min(4, s + (1 if edge else 0) + (rnd.random() < 0.12) - (rnd.random() < 0.12))
            img.putpixel((x, y), STONE[max(1, n) if not joint else 0] + (255,))
    return img


save(bricks(3), "block/abyss_bricks.png")
cracked = bricks(3)
for path in ([(3, 0), (3, 1), (4, 2), (4, 3), (5, 4), (5, 5), (6, 5), (4, 6), (3, 7)], [(12, 8), (11, 9), (11, 10), (10, 11), (10, 12), (12, 11), (13, 12), (9, 13)], [(1, 12), (2, 13), (2, 14), (3, 15)]):
    for x, y in path:
        cracked.putpixel((x, y), (6, 5, 12, 255))
        if x + 1 < 16 and (x + 1, y) not in path: cracked.putpixel((x + 1, y), STONE[4] + (255,))
save(cracked, "block/cracked_abyss_bricks.png")
save(bricks(8, 8, 8, 0), "block/abyss_tiles.png")

CROWN = ["#..##..#", "##.##.##", "########", ".######.", "........", ".######."]
chiseled = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        r = max(abs(x - 7.5), abs(y - 7.5))
        chiseled.putpixel((x, y), STONE[4 if r > 7 and (x == 0 or y == 0) else 1 if r > 7 else 0 if r > 6 else 3 if r > 5 else 1] + (255,))
for j, line in enumerate(CROWN):
    for i, ch in enumerate(line):
        if ch == "#": chiseled.putpixel((i + 4, j + 5), GHOST[3 if j < 2 else 2] + (255,))
save(chiseled, "block/chiseled_abyss_bricks.png")

lamp = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        r, q = max(abs(x - 7.5), abs(y - 7.5)), math.hypot(x - 7.5, y - 7.5)
        c = STONE[3 if (x + y) % 5 else 4] if r > 6.6 else STONE[0] if r > 5.6 or (abs(abs(x - 7.5) - abs(y - 7.5)) < 0.6 and q > 4.5) else blend(GHOST, 1.05 - q / 11)
        lamp.putpixel((x, y), c + (255,))
save(lamp, "block/abyss_lamp.png")


def recolour(src, dst, stops, gain=1.0):
    img = Image.open(os.path.join(TEX, src)).convert("RGBA")
    grey = [sum(p[:3]) / 765 for p in img.get_flattened_data() if p[3]]
    lo, hi = min(grey), max(grey)
    img.putdata([blend(stops, (sum(p[:3]) / 765 - lo) / (hi - lo) * gain) + (p[3],) for p in img.get_flattened_data()])
    save(img, dst)


recolour("block/azure_crystal.png", "block/abyss_crystal.png", [GHOST[0], (34, 58, 108), GHOST[1], (74, 124, 178), GHOST[2], GHOST[3]])
recolour("block/azure_cluster.png", "block/abyss_cluster.png", [GHOST[0], GHOST[1], GHOST[2], GHOST[3], GHOST[4]])

rnd = random.Random(21)
ore = Image.new("RGBA", (16, 16))
slate = [rgb(h) for h in ("#2f2f36", "#3d3d43", "#4a4a50", "#57575e")]
for y in range(16):
    for x in range(16):
        ore.putpixel((x, y), slate[min(3, max(0, (y // 2 + x // 5) % 3 + rnd.choice((0, 0, 1))))] + (255,))
for gx, gy in ((3, 3), (10, 2), (7, 8), (2, 11), (12, 11)):
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            d = abs(dx) + abs(dy)
            if d <= 2 and 0 <= gx + dx < 16 and 0 <= gy + dy < 16:
                ore.putpixel((gx + dx, gy + dy), (VIOLET[4] if d == 0 else VIOLET[3] if d == 1 and dx + dy < 0 else VIOLET[2] if d == 1 else VIOLET[0]) + (255,))
save(ore, "block/abyss_ore.png")

FRAMES = 24
gate = Image.new("RGBA", (16, 16 * FRAMES))
stops = [rgb(h) for h in ("#04040c", "#101430", "#24407a", "#6fb0dc", "#eafbff")]
for f in range(FRAMES):
    a = 2 * math.pi * f / FRAMES
    for y in range(16):
        for x in range(16):
            u, v = 2 * math.pi * x / 16, 2 * math.pi * y / 16
            n = (math.sin(u + math.cos(v + a)) + math.sin(v * 2 - a + math.sin(u)) + math.cos(u * 2 - v + a)) / 3
            t = max(0.0, min(0.999, (n + 1) / 2)) ** 2
            gate.putpixel((x, y + 16 * f), blend(stops, t) + (round(170 + 60 * t),))
save(gate, "block/abyss_gate.png")
write(f"{ASSETS}/textures/block/abyss_gate.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})


def icon(name, rows, colours):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".": img.putpixel((x, y), colours[ch] + (255,))
    save(img, f"item/{name}.png")


icon("abyss_shard", [
    "................", "......oo........", ".....oWvo.......", ".....oWvo..o....", "....oWvvo.oWo...", "....oWvVo.ovo...", "...oWvvVooWvo...", "...oWvVVooWVo...",
    "...oWvVVoWvVo...", "...ovvVVovvVo...", "...ovvVVovVVo...", "...ovVVooVVo....", "....ovVo.oVo....", "....ovo...o.....", ".....o..........", "................"],
    {"o": VIOLET[0], "W": VIOLET[4], "v": VIOLET[3], "V": VIOLET[2]})
icon("abyss_sigil", [
    "................", "......oooo......", "....oollllDo....", "...ollDDDDlDo...", "..olDDDDDDDlDo..", "..olDGDggDGDDo..", ".olDDGGggGGDlDo.", ".olDDGgggGGDlDo.",
    ".olDDGGGGGGDlDo.", ".olDDDDDDDDDlDo.", "..olDGGGGGGDDo..", "..olDDDDDDDlDo..", "...oDllllllDo...", "....ooDDDDoo....", "......oooo......", "................"],
    {"o": STONE[0], "l": (120, 124, 168), "D": STONE[4], "G": GHOST[2], "g": GHOST[4]})
icon("abyss_crown", [
    "................", "................", ".......oo.......", ".o....oGGo....o.", "oGo...oGGo...oGo", "oGGo.oGggGo.oGGo", "oGgGooGggGooGgGo", "oGggGGggggGGggGo",
    "oGggggggggggggGo", ".ogggcgggggcggo.", ".ogdcCcgbbgcCdo.", ".oggdcdgBbgdcgo.", ".oddddddddddddo.", "..oooooooooooo..", "................", "................"],
    {"o": rgb("#2b1808"), "G": GOLD[3], "g": GOLD[2], "d": GOLD[1], "c": GHOST[2], "C": GHOST[4], "b": VIOLET[2], "B": VIOLET[4]})
worn = Image.new("RGBA", (16, 16), GOLD[1] + (255,))
for y in range(5):
    for x in range(16): worn.putpixel((x, y), GOLD[3 if y == 0 else 1 if y == 4 else 2] + (255,))
for x in range(2, 16, 4): worn.putpixel((x, 2), GHOST[3] + (255,)); worn.putpixel((x + 1, 2), GHOST[1] + (255,))
for y in range(6, 11):
    for x in range(4): worn.putpixel((x, y), GOLD[4 if y == 6 else 3 if x == 0 else 2] + (255,))
for y in range(6, 9):
    for x in range(6, 9): worn.putpixel((x, y), VIOLET[4 if (x, y) == (6, 6) else 3 if x + y < 15 else 2] + (255,))
save(worn, "item/abyss_crown_worn.png")

key = Image.open(os.path.join(TEX, "item/forgotten_key.png")).convert("RGBA")
for y in range(16):
    for x in range(16):
        p = key.getpixel((x, y))
        if not p[3]: continue
        gem = math.hypot(x - 11.5, y - 3.5) <= 1.2
        t = sum(p[:3]) / 765
        key.putpixel((x, y), (GHOST[4] if x < 12 else GHOST[2] if gem else (0, 0, 0)) + (255,) if gem else blend([STONE[1], STONE[4], (120, 124, 168), (214, 222, 255)], t) + (255,))
save(key, "item/abyss_key.png")
orb = Image.new("RGBA", (16, 16))  # what the archers throw
for y in range(16):
    for x in range(16):
        q = math.hypot(x - 7.5, y - 7.5) + 0.7 * math.sin(3 * math.atan2(y - 7.5, x - 7.5) + 0.6)
        if q < 6.6:
            orb.putpixel((x, y), rgb("#f2feff" if q < 2 else "#a8f0ff" if q < 3.4 else "#4cc8f4" if q < 4.8 else "#1c78c0") + (255,))
save(orb, "item/soul_orb.png")
write(f"{ASSETS}/models/item/soul_orb.json", {"parent": mc("item/generated"), "textures": {"layer0": mod("item/soul_orb")}})
item_def("soul_orb", mod("item/soul_orb"))
print("abyss realm data written")
