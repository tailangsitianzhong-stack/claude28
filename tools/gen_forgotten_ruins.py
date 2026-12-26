#!/usr/bin/env python3
"""Generates every data / asset file of the Forgotten Ruins (Phase 3-5): dimension, terrain, biomes, ore, the guards and
vaults of the great ruins, loot tables, recipes, models and textures. The ruins themselves are built in Java
(com.delversrealm.ruins). Run it again after changing a number here:

    python3 tools/gen_forgotten_ruins.py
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


# ------------------------------------------------------------------ dimension: an open sky with a sun that never sets
MIN_Y, HEIGHT, SEA = 0, 256, 50
write(f"{DATA}/dimension_type/forgotten_ruins.json", {
    "ambient_light": 0.12,
    "attributes": {
        "minecraft:audio/ambient_sounds": {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": mc("ambient.cave"), "tick_delay": 6000}},
        "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never",
                                        "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
        "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:gameplay/sky_light_level": 5.0,  # dark enough for monsters on the surface
        "minecraft:visual/ambient_light_color": "#3a2f3a",
        "minecraft:visual/cloud_color": "#b0ffb98a",
        "minecraft:visual/cloud_height": 200.0,
        "minecraft:visual/fog_start_distance": 16.0,
        "minecraft:visual/fog_end_distance": 260.0,
        "minecraft:visual/sky_light_color": "#ffc48f",
        "minecraft:visual/sky_light_factor": 0.62,
        "minecraft:visual/star_brightness": 0.35,
        "minecraft:visual/sun_angle": 80.0,
        "minecraft:visual/moon_angle": 260.0,
        "minecraft:visual/sunrise_sunset_color": "#c8ff7a35",
    },
    "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": True,
    "height": HEIGHT, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": HEIGHT, "min_y": MIN_Y,
    "monster_spawn_block_light_limit": 0,
    "monster_spawn_light_level": {"type": mc("uniform"), "min_inclusive": 0, "max_inclusive": 7}, "timelines": [],
})


def climate(t, h):
    return {"temperature": t, "humidity": h, "continentalness": 0.0, "erosion": 0.0, "depth": 0.0, "weirdness": 0.0, "offset": 0.0}


BIOMES = ["forgotten_city", "buried_dunes", "silent_mistwood"]
write(f"{DATA}/dimension/forgotten_ruins.json", {
    "type": mod("forgotten_ruins"),
    "generator": {"type": mc("noise"), "settings": mod("forgotten_ruins"), "biome_source": {"type": mc("multi_noise"), "biomes": [
        {"biome": mod("forgotten_city"), "parameters": climate(0.0, 0.0)},
        {"biome": mod("buried_dunes"), "parameters": climate(0.4, -0.3)},
        {"biome": mod("silent_mistwood"), "parameters": climate(-0.35, 0.3)}]}}})

# ------------------------------------------------------------------ terrain: flat terraces with cliffs between them
write(f"{DATA}/worldgen/noise/ruins_height.json", {"firstOctave": -8, "amplitudes": [1.0, 0.7, 0.4, 0.15]})


def noise(name, xz=1.0, y=1.0): return {"type": mc("noise"), "noise": name if ":" in name else mc(name), "xz_scale": xz, "y_scale": y}
def gradient(from_y, from_v, to_y, to_v):
    return {"type": mc("y_clamped_gradient"), "from_y": from_y, "from_value": from_v, "to_y": to_y, "to_value": to_v}
def add(a, b): return {"type": mc("add"), "argument1": a, "argument2": b}
def mul(a, b): return {"type": mc("mul"), "argument1": a, "argument2": b}
def low(a, b): return {"type": mc("min"), "argument1": a, "argument2": b}


# noise value -> ground level
TERRACES = [(-1.1, 36), (-0.52, 42), (-0.42, 57), (-0.14, 61), (-0.07, 77), (0.16, 81), (0.22, 100), (0.44, 104), (0.51, 126), (1.1, 134)]
D = f"{DATA}/worldgen/density_function/forgotten_ruins"
write(f"{D}/height_noise.json", {"type": mc("flat_cache"), "argument": noise(mod("ruins_height"), 1.0, 0.0)})
write(f"{D}/offset.json", {"type": mc("flat_cache"), "argument": {"type": mc("cache_2d"), "argument": {"type": mc("spline"), "spline": {
    "coordinate": mod("forgotten_ruins/height_noise"),
    "points": [{"location": l, "value": (y - 96) / 64, "derivative": 0.0} for l, y in TERRACES]}}}})
ground = add(gradient(0, 1.5, 192, -1.5), add(mod("forgotten_ruins/offset"), mul(0.05, noise("surface", 2.0, 2.0))))
caves = low(add(mc("overworld/caves/spaghetti_2d"), mc("overworld/caves/spaghetti_roughness_function")), mc("overworld/caves/noodle"))
# Caves stay ten blocks below the ground, except where an entrance opens.
buried = add(ground, -0.16)
density = low({"type": mc("squeeze"), "argument": {"type": mc("interpolated"), "argument": {"type": mc("blend_density"), "argument":
              low(ground, mul(5.0, mc("overworld/caves/entrances")))}}},
              {"type": mc("range_choice"), "input": buried, "min_inclusive": 0.0, "max_exclusive": 1000.0,
               "when_in_range": caves, "when_out_of_range": 64.0})
climate_noise = lambda n: {"type": mc("shifted_noise"), "noise": mc(n), "shift_x": mc("shift_x"), "shift_y": 0.0, "shift_z": mc("shift_z"), "xz_scale": 0.4, "y_scale": 0.0}


def block(name, **p): return {"type": mc("block"), "result_state": state(name, **p)}
def seq(*rules): return {"type": mc("sequence"), "sequence": list(rules)}
def when(cond, rule): return {"type": mc("condition"), "if_true": cond, "then_run": rule}
def biome_is(*names): return {"type": mc("biome"), "biome_is": [mod(n) for n in names]}
def above(n, v): return {"type": mc("noise_threshold"), "noise": mc(n), "min_threshold": v, "max_threshold": 1.7976931348623157e308}
def depth(deep=False, second=0): return {"type": mc("stone_depth"), "surface_type": "floor", "offset": 0, "add_surface_depth": deep, "secondary_depth_range": second}
STEEP = {"type": mc("steep")}
DRY = {"type": mc("water"), "offset": -1, "surface_depth_multiplier": 0, "add_stone_depth": False}

# Right below the grass, so that the cliffs between the terraces are rock instead of earth.
ROCK = seq(when(above("surface", 0.2), block("tuff")), when(above("surface", -0.15), block("stone")), block("andesite"))

surface = seq(
    when({"type": mc("vertical_gradient"), "random_name": mc("bedrock_floor"), "true_at_and_below": {"above_bottom": 0},
          "false_at_and_above": {"above_bottom": 5}}, block("bedrock")),
    when({"type": mc("above_preliminary_surface")}, seq(
        when(STEEP, when(depth(True), seq(when(biome_is("buried_dunes"), block("sandstone")), when(above("surface", 0.0), block("tuff")), block("andesite")))),
        when(biome_is("buried_dunes"), seq(when(depth(True), block("sand")), when(depth(True, 6), block("sandstone")))),
        when(biome_is("silent_mistwood"), seq(
            when(depth(), when(DRY, seq(when(above("patch", 0.3), block("moss_block")), when(above("surface", 0.1), block("podzol", snowy="false")), block("grass_block", snowy="false")))),
            when(depth(True), ROCK))),
        when(depth(), when(DRY, seq(when(above("patch", 0.55), block("mossy_cobblestone")), when(above("surface", 0.45), block("coarse_dirt")), block("grass_block", snowy="false")))),
        when(depth(), block("gravel")),
        when(depth(True), ROCK))),
    when({"type": mc("vertical_gradient"), "random_name": mc("deepslate"), "true_at_and_below": {"absolute": 16}, "false_at_and_above": {"absolute": 26}},
         block("deepslate", axis="y")))

zero = {k: 0.0 for k in ("continents", "depth", "erosion", "ridges", "vein_gap", "vein_ridged", "vein_toggle", "lava")}
write(f"{DATA}/worldgen/noise_settings/forgotten_ruins.json", {
    "aquifers_enabled": True, "default_block": state("stone"), "default_fluid": state("water", level="0"),
    "disable_mob_generation": False, "legacy_random_source": False,
    "noise": {"min_y": MIN_Y, "height": HEIGHT, "size_horizontal": 1, "size_vertical": 2},
    "noise_router": {**zero, "barrier": noise("aquifer_barrier", 1.0, 0.5), "fluid_level_floodedness": noise("aquifer_fluid_level_floodedness", 1.0, 0.67),
                     "fluid_level_spread": noise("aquifer_fluid_level_spread", 1.0, 0.7142857142857143),
                     "preliminary_surface_level": add(90.0, mul(64.0, mod("forgotten_ruins/offset"))),
                     "final_density": density, "temperature": climate_noise("temperature"), "vegetation": climate_noise("vegetation")},
    "ore_veins_enabled": False, "sea_level": SEA, "spawn_target": [], "surface_rule": surface})

# ------------------------------------------------------------------ features
CF, PF = f"{DATA}/worldgen/configured_feature", f"{DATA}/worldgen/placed_feature"
SQUARE, IN_BIOME = {"type": mc("in_square")}, {"type": mc("biome")}
write(f"{CF}/ore_ancient.json", {"type": mc("ore"), "config": {"discard_chance_on_air_exposure": 0.0, "size": 7, "targets": [
    {"target": {"predicate_type": mc("tag_match"), "tag": mc(t)}, "state": state(mod("ancient_ore"))} for t in ("stone_ore_replaceables", "deepslate_ore_replaceables")]}})
write(f"{PF}/ruins_ore_ancient.json", {"feature": mod("ore_ancient"), "placement": [{"type": mc("count"), "count": 12}, SQUARE,
      {"type": mc("height_range"), "height": {"type": mc("uniform"), "min_inclusive": {"absolute": 5}, "max_inclusive": {"absolute": 120}}}, IN_BIOME]})
write(f"{CF}/great_ruin.json", {"type": mod("great_ruin"), "config": {}})
write(f"{PF}/great_ruin.json", {"feature": mod("great_ruin"), "placement": []})  # once per chunk; decides by itself
write(f"{CF}/ruin_fragment.json", {"type": mod("ruin_fragment"), "config": {}})
write(f"{PF}/ruin_fragments.json", {"feature": mod("ruin_fragment"), "placement": [{"type": mc("rarity_filter"), "chance": 2}, SQUARE,
      {"type": mc("heightmap"), "heightmap": "OCEAN_FLOOR_WG"}, IN_BIOME]})

ORES = [mod(f"caverns_ore_{n}") for n in ("coal", "copper", "iron", "gold", "redstone", "lapis", "emerald", "diamond")] + [mod("ruins_ore_ancient"), mod("ruins_ore_sun_iron")]


def biome(name, attributes, effects, music, plants, monsters, creatures, temperature, downfall):
    features = [[] for _ in range(11)]
    features[3] = [mod("ruin_fragments")]
    features[4] = [mod("great_ruin")]
    features[6] = ORES
    features[8] = [mc("spring_water")]
    features[9] = [mc(p) for p in plants]
    spawners = {k: [] for k in ("ambient", "axolotls", "creature", "misc", "monster", "underground_water_creature", "water_ambient", "water_creature")}
    group = lambda rows: [{"type": t if ":" in t else mc(t), "weight": w, "minCount": a, "maxCount": b} for t, w, a, b in rows]
    spawners["monster"], spawners["creature"] = group(monsters), group(creatures)
    write(f"{DATA}/worldgen/biome/{name}.json", {
        "attributes": {"minecraft:audio/background_music": {"default": {"min_delay": 6000, "max_delay": 18000, "sound": mc(music)}},
                       **{f"minecraft:visual/{k}": v for k, v in attributes.items()}},
        "carvers": [], "downfall": downfall, "effects": effects, "features": features, "has_precipitation": False,
        "spawn_costs": {}, "spawners": spawners, "temperature": temperature})


# The realm has monsters of its own; endermen stay because the recall stone takes their pearls.
biome("forgotten_city", {"fog_color": "#d99a6c", "sky_color": "#6d5a8c", "water_fog_color": "#3d4a52"},
      {"water_color": "#5f8f96", "grass_color": "#9a9a4e", "foliage_color": "#8f9446", "dry_foliage_color": "#a3713c"}, "music.overworld.cherry_grove",
      ["glow_lichen", "trees_windswept_forest", "patch_bush", "patch_grass_plain", "flower_plains", "vines"],
      [(mod("moss_sentinel"), 100, 1, 3), (mod("moss_arbalist"), 80, 1, 2), ("enderman", 10, 1, 2)],
      [("rabbit", 8, 2, 3), ("chicken", 8, 2, 4)], 0.8, 0.4)
biome("buried_dunes", {"fog_color": "#e0a468", "sky_color": "#8a6480", "water_fog_color": "#5a5238"},
      {"water_color": "#7f9f8a", "grass_color": "#b0a050", "foliage_color": "#a89848"}, "music.overworld.desert",
      ["glow_lichen", "patch_dry_grass_desert", "patch_dead_bush_2", "patch_cactus_desert"],
      [(mod("tomb_warrior"), 100, 1, 3), (mod("sand_archer"), 80, 1, 2), ("enderman", 10, 1, 2)],
      [("rabbit", 12, 2, 3)], 2.0, 0.0)
biome("silent_mistwood", {"fog_color": "#8f8a96", "sky_color": "#5c5672", "water_fog_color": "#2c3a3a", "fog_start_distance": 0.0, "fog_end_distance": 96.0},
      {"water_color": "#4a6a66", "grass_color": "#6f7f55", "foliage_color": "#5f7048", "dry_foliage_color": "#7a5a3a"}, "music.overworld.old_growth_taiga",
      ["glow_lichen", "dark_forest_vegetation", "pale_moss_patch", "patch_grass_forest", "vines"],
      [(mod("mist_stalker"), 100, 1, 3), (mod("mist_caller"), 70, 1, 2), ("enderman", 15, 1, 2)],
      [("rabbit", 8, 2, 3), ("fox", 6, 1, 2)], 0.6, 0.8)

# ------------------------------------------------------------------ tags, block loot, recipes
def add_tag(path, *values):
    """The other generator owns some of these files; keep what it wrote."""
    full = os.path.join(ROOT, f"data/{path}.json")
    old = json.load(open(full))["values"] if os.path.exists(full) else []
    write(f"data/{path}.json", {"values": old + [v for v in values if v not in old]})


add_tag("minecraft/tags/block/mineable/pickaxe", mod("ancient_ore"))
add_tag("minecraft/tags/block/needs_diamond_tool", mod("ancient_ore"))
add_tag("c/tags/block/ores", mod("ancient_ore"))
add_tag("c/tags/item/ores", mod("ancient_ore"))
write(f"{DATA}/loot_table/blocks/ancient_ore.json", {"type": mc("block"), "random_sequence": mod("blocks/ancient_ore"), "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
    {"type": mc("alternatives"), "children": [
        {"type": mc("item"), "name": mod("ancient_ore"), "conditions": [{"condition": mc("match_tool"), "predicate": {"predicates": {
            "minecraft:enchantments": [{"enchantments": mc("silk_touch"), "levels": {"min": 1}}]}}}]},
        {"type": mc("item"), "name": mod("ancient_shard"), "functions": [
            {"function": mc("apply_bonus"), "enchantment": mc("fortune"), "formula": mc("ore_drops")}, {"function": mc("explosion_decay")}]}]}]}]})
write(f"{DATA}/recipe/forgotten_key.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": ["MTM", " D ", "MTM"],
      "key": {"M": mod("mana_crystal"), "T": mod("forgotten_tablet"), "D": mc("diamond")}, "result": {"id": mod("forgotten_key")}})
write(f"{DATA}/recipe/recall_stone.json", {"type": mc("crafting_shapeless"), "category": "misc",
      "ingredients": [mod("ancient_shard")] * 3 + [mc("ender_pearl")], "result": {"id": mod("recall_stone"), "count": 2}})
write(f"{DATA}/recipe/healing_incense.json", {"type": mc("crafting_shapeless"), "category": "misc",
      "ingredients": [mod("ancient_shard")] * 3 + [mc("glistering_melon_slice"), mc("blaze_powder")], "result": {"id": mod("healing_incense")}})

# ------------------------------------------------------------------ guards of the great ruins (trial spawners), see docs/ENEMIES.md
def guard(entity, weight, health):
    return {"weight": weight, "data": {"entity": {"id": entity, "Health": health, "attributes": [{"id": mc("max_health"), "base": health}]}}}


GUARDS = {
    "stone": [guard(mod("moss_sentinel"), 4, 34.0), guard(mod("moss_arbalist"), 3, 26.0)],
    "sand": [guard(mod("tomb_warrior"), 4, 32.0), guard(mod("sand_archer"), 3, 24.0)],
    "mist": [guard(mod("mist_stalker"), 4, 28.0), guard(mod("mist_caller"), 3, 26.0)],
}
# The colossus stays with the sigil; the patrols at the entrance come without it.
COLOSSUS = {"normal": 1, "ominous": 2}
for name, mobs in GUARDS.items():
    path = f"{DATA}/trial_spawner/ruins/{name}"
    # "patrol" guards the way in and only drops supplies; the other two guard the sigil.
    for kind, total, at_once in (("patrol", 5.0, 2.0), ("normal", 8.0, 3.0), ("ominous", 12.0, 4.0)):
        # Written only once: these lists are meant to be edited by hand when new enemies are added.
        if not os.path.exists(os.path.join(ROOT, f"{path}/{kind}.json")):
            write(f"{path}/{kind}.json", {"spawn_range": 4, "total_mobs": total, "total_mobs_added_per_player": 2.0 if kind == "patrol" else 4.0, "simultaneous_mobs": at_once,
                  "simultaneous_mobs_added_per_player": 1.5, "ticks_between_spawn": 30, "spawn_potentials": mobs + ([guard(mod("ruin_colossus"), COLOSSUS[kind], 80.0)] if kind in COLOSSUS else []),
                  "loot_tables_to_eject": [{"data": mod("spawners/ruin_supply" if kind == "patrol" else "spawners/ruin_sigil"), "weight": 1}]})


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
table("spawners/ruin_sigil", "chest", (1, 1, [item(mod("ruin_sigil"))]))
table("spawners/ruin_supply", "chest", (1, 1, [item("bread", 3, 2, 4), item("golden_carrot", 2, 1, 3), item("arrow", 3, 6, 12), item("emerald", 2, 1, 3),
      item(mod("ancient_shard"), 2, 1, 2), item(mod("healing_incense"), 1)]))
table("chests/ruin_common", "chest",
      (2, 4, [item("bread", 10, 1, 4), item("golden_carrot", 8, 1, 3), item("arrow", 12, 4, 14), item("gold_ingot", 10, 1, 5), item("iron_ingot", 12, 2, 6),
              item("emerald", 10, 1, 4), item(mod("ancient_shard"), 14, 1, 3), item(mod("mana_crystal"), 8, 1, 3), item("ender_pearl", 5, 1, 2)]),
      (1, 1, [item("book", 3, enchant=(8, 20)), item("golden_apple", 3), item("name_tag", 2), item(mod("recall_stone"), 4), EMPTY(8)]))
table("chests/ruin_hidden", "chest",
      (3, 4, [item("diamond", 8, 1, 4), item("gold_block", 5, 1, 2), item("emerald", 8, 3, 8), item(mod("ancient_shard"), 12, 3, 7), item("golden_apple", 5, 1, 2)]),
      (1, 1, [item("book", 3, enchant=(18, 30)), item("netherite_scrap", 1)]))
table("chests/ruin_vault", "chest",
      (1, 1, [item(mod("royal_seal"))]),
      (1, 1, [item(mod("ancient_shard"), 1, 4, 8)]),
      (2, 3, [item("diamond", 14, 2, 5), item("emerald", 10, 4, 9), item("golden_apple", 10, 1, 2), item("netherite_scrap", 8, 1, 2),
              item(mod("mana_crystal"), 10, 4, 8), item(mod("recall_stone"), 10, 1, 3), item(mod("healing_incense"), 10, 1, 2)]),
      (1, 1, [item("book", 10, enchant=(26, 38)), item("diamond_sword", 5, enchant=(24, 36)), item("diamond_pickaxe", 4, enchant=(24, 36)), item("bow", 4, enchant=(24, 36)),
              item("diamond_helmet", 4, enchant=(24, 36)), item("diamond_chestplate", 4, enchant=(24, 36)), item("diamond_leggings", 4, enchant=(24, 36)),
              item("diamond_boots", 4, enchant=(24, 36)), item("netherite_upgrade_smithing_template", 2), item("enchanted_golden_apple", 1), item("totem_of_undying", 2)]))
# what the monsters of this realm leave
SHARD = (1, 1, [item(mod("ancient_shard"), 1), EMPTY(7)])
PART = lambda name: (1, 1, [item(mod(name), 2), EMPTY(3)])  # what weapons are made of (gen_weapon_parts.py)
some = lambda name, hi: (1, 1, [item(name, hi, 1, hi), EMPTY(1)])
table("entities/moss_sentinel", "entity", SHARD, PART("sentinel_gear"), some("copper_ingot", 2))
table("entities/moss_arbalist", "entity", SHARD, PART("sentinel_gear"), some("arrow", 3), (1, 1, [item("copper_ingot", 1), EMPTY(2)]))
table("entities/tomb_warrior", "entity", SHARD, PART("tomb_steel"), some("gold_nugget", 4))
table("entities/sand_archer", "entity", SHARD, PART("tomb_steel"), some("arrow", 3), some("bone", 2))
table("entities/mist_stalker", "entity", SHARD, PART("mist_thread"), some("string", 2))
table("entities/mist_caller", "entity", SHARD, PART("mist_thread"), some("resin_clump", 3), (1, 1, [item("glowstone_dust", 1, 1, 2), EMPTY(2)]))
table("entities/ruin_colossus", "entity", (1, 1, [item(mod("ancient_shard"), 1, 2, 3)]), (1, 1, [item(mod("warden_core"), 1)]), (1, 1, [item("iron_ingot", 2, 2, 4), item("gold_ingot", 2, 2, 4), item("diamond", 1)]))
# those of the clock tower, a dungeon under the city, leave the same as the guards of the city itself
table("entities/piston_brute", "entity", SHARD, PART("sentinel_gear"), PART("sentinel_gear"), some("copper_ingot", 3))
table("entities/coffin_guard", "entity", SHARD, PART("tomb_steel"), PART("tomb_steel"), some("gold_ingot", 2))
table("entities/resin_hulk", "entity", SHARD, PART("mist_thread"), PART("mist_thread"), some("resin_clump", 4))
table("entities/gear_footman", "entity", SHARD, PART("sentinel_gear"), some("copper_ingot", 2))
table("entities/clock_gunner", "entity", SHARD, PART("sentinel_gear"), some("gunpowder", 2), (1, 1, [item("copper_ingot", 1), EMPTY(2)]))
table("entities/winding_mender", "entity", SHARD, PART("sentinel_gear"), some("redstone", 3))
table("entities/cog_moth", "entity", (1, 1, [item("copper_nugget", 1, 1, 3), EMPTY(1)]))
table("entities/bell_warden", "entity", (1, 1, [item(mod("ancient_shard"), 1, 2, 3)]), (1, 1, [item(mod("warden_core"), 1)]), (1, 1, [item("iron_ingot", 2, 2, 4), item("gold_ingot", 2, 2, 4), item("diamond", 1)]), (1, 1, [item(mod("sun_shard"), 1, 1, 2)]))
# and those of the trial corridor, under the tomb of the sand, the same as the guards of the tomb
table("entities/tomb_blade", "entity", SHARD, PART("tomb_steel"), some("gold_nugget", 4))
table("entities/spear_warden", "entity", SHARD, PART("tomb_steel"), some("bone", 2))
table("entities/wrap_priest", "entity", SHARD, PART("tomb_steel"), some("string", 3))
table("entities/tomb_scarab", "entity", (1, 1, [item("gold_nugget", 1, 1, 3), EMPTY(1)]))
table("entities/jackal_executioner", "entity", (1, 1, [item(mod("ancient_shard"), 1, 2, 3)]), (1, 1, [item(mod("warden_core"), 1)]), (1, 1, [item("iron_ingot", 2, 2, 4), item("gold_ingot", 2, 2, 4), item("diamond", 1)]), (1, 1, [item(mod("sun_shard"), 1, 1, 2)]))
# and those of the mist corridor, under the silent mistwood, the same as the hunters of the wood
table("entities/mist_dancer", "entity", SHARD, PART("mist_thread"), some("string", 2))
table("entities/lamp_archer", "entity", SHARD, PART("mist_thread"), some("arrow", 3), (1, 1, [item("glowstone_dust", 1, 1, 2), EMPTY(2)]))
table("entities/resin_weaver", "entity", SHARD, PART("mist_thread"), some("resin_clump", 3))
table("entities/strayfire", "entity", (1, 1, [item("glowstone_dust", 1, 1, 2), EMPTY(1)]))
table("entities/antler_keeper", "entity", (1, 1, [item(mod("ancient_shard"), 1, 2, 3)]), (1, 1, [item(mod("warden_core"), 1)]), (1, 1, [item("iron_ingot", 2, 2, 4), item("gold_ingot", 2, 2, 4), item("diamond", 1)]), (1, 1, [item(mod("sun_shard"), 1, 1, 2)]))
table("archaeology/ruins", "archaeology", (1, 1, [item(mod("ancient_shard"), 6), item("emerald", 3), item("gold_nugget", 4), item("diamond", 1), item("bone", 3),
      item("arms_up_pottery_sherd"), item("brewer_pottery_sherd"), item("miner_pottery_sherd"), item("prize_pottery_sherd"), item("skull_pottery_sherd")]))

# ------------------------------------------------------------------ models
def item_def(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": model}})


write(f"{ASSETS}/blockstates/ancient_ore.json", {"variants": {"": {"model": mod("block/ancient_ore")}}})
write(f"{ASSETS}/models/block/ancient_ore.json", {"parent": mc("block/cube_all"), "textures": {"all": mod("block/ancient_ore")}})
item_def("ancient_ore", mod("block/ancient_ore"))
write(f"{ASSETS}/blockstates/forgotten_gate.json", {"variants": {"axis=x": {"model": mod("block/forgotten_gate_ns")}, "axis=z": {"model": mod("block/forgotten_gate_ew")}}})
for side in ("ns", "ew"):
    write(f"{ASSETS}/models/block/forgotten_gate_{side}.json", {"parent": mc(f"block/nether_portal_{side}"),
          "textures": {"particle": mod("block/forgotten_gate"), "portal": mod("block/forgotten_gate")}})
ITEMS = ["forgotten_tablet", "forgotten_key", "ancient_shard", "ruin_sigil", "royal_seal", "recall_stone", "healing_incense"]
for i in ITEMS:
    write(f"{ASSETS}/models/item/{i}.json", {"parent": mc("item/handheld" if i == "forgotten_key" else "item/generated"), "textures": {"layer0": mod(f"item/{i}")}})
    item_def(i, mod(f"item/{i}"))

# ------------------------------------------------------------------ textures
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
def save(img, path):
    full = os.path.join(ROOT, ASSETS, "textures", path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


GOLD = ["#6b3f12", "#a8691c", "#d99a2e", "#f5c95a", "#fff0b8"]
rnd = random.Random(11)  # ore: grey stone with glyph-like golden inlays
stone = ["#6a6a6c", "#747476", "#7e7e80", "#88888b"]
ore = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        ore.putpixel((x, y), rgb(stone[min(3, max(0, (x // 3 + y // 2) % 3 + rnd.choice((0, 0, 1))))]) + (255,))
for gx, gy, w in ((2, 2, 4), (9, 1, 5), (5, 7, 5), (1, 11, 4), (10, 10, 4)):
    for dx in range(w):
        for dy in range(3):
            edge = dx in (0, w - 1) or dy in (0, 2)
            if (dx, dy) in ((0, 0), (w - 1, 2)): continue
            ore.putpixel((gx + dx, gy + dy), rgb(GOLD[0] if edge and dy == 2 else GOLD[2] if edge else GOLD[4]) + (255,))
save(ore, "block/ancient_ore.png")

FRAMES = 24
gate = Image.new("RGBA", (16, 16 * FRAMES))
stops = [rgb(h) for h in ("#3a1c0a", "#8a4a16", "#d98a2b", "#ffcf6b", "#fff6d6")]
for f in range(FRAMES):
    a = 2 * math.pi * f / FRAMES
    for y in range(16):
        for x in range(16):
            u, v = 2 * math.pi * x / 16, 2 * math.pi * y / 16
            n = (math.sin(u - math.cos(v - a)) + math.sin(v * 2 + a + math.sin(u)) + math.cos(u * 2 + v - a)) / 3
            t = max(0.0, min(0.999, (n + 1) / 2)) ** 1.4 * 4
            i, k = int(t), t - int(t)
            c = tuple(round(stops[i][j] * (1 - k) + stops[i + 1][j] * k) for j in range(3))
            gate.putpixel((x, y + 16 * f), c + (round(140 + 25 * t),))
save(gate, "block/forgotten_gate.png")
write(f"{ASSETS}/textures/block/forgotten_gate.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})


def icon(name, rows, colours):
    img = Image.new("RGBA", (16, 16))
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".": img.putpixel((x, y), rgb(colours[ch]) + (255,))
    save(img, f"item/{name}.png")


STONE = {"o": "#2f2b33", "d": "#5a5560", "m": "#7d7884", "l": "#a39dab", "g": "#d99a2e", "G": "#ffe08a"}
icon("forgotten_tablet", [
    "................", "...oooooooo.....", "..ollllllmmo....", "..olmmmmmmmdo...", "..olmGgmgGmdo...", "..olmmgmmgmdo...", "..olmmmmmmmdo...", "..olmgGGgmmdo...",
    "..olmmmgmmgdo...", "..olmmmmmmmdo...", "..olmGmgGgmdo...", "..olmmmmmmddo...", "..omdddmdddo....", "...oodoooooo....", ".....o..........", "................"], STONE)
icon("ancient_shard", [
    "................", "..........oo....", ".........oGGo...", "........oGglo...", ".......oGglgo...", "......oGgllgo...", ".....oGgllggo...", "....oGgllggo....",
    "....oGllggo.....", "...oGgllgo......", "...ogllggo......", "...oglggo.......", "...oggoo........", "....oo..........", "................", "................"],
    {"o": "#4a2c0c", "G": "#fff0b8", "g": "#d99a2e", "l": "#f5c95a"})
icon("ruin_sigil", [
    "................", ".....oooooo.....", "...oollllllOo...", "..olLLLLLLLLOo..", "..olLLggggLLOo..", ".olLLgLLLLgLLOo.", ".olLgLLGGLLgLOo.", ".olLgLGLLGLgLOo.",
    ".olLgLGLLGLgLOo.", ".olLgLLGGLLgLOo.", ".olLLgLLLLgLLOo.", "..olLLggggLLOo..", "..oOLLLLLLLLOo..", "...ooOOOOOOoo...", ".....oooooo.....", "................"],
    {"o": "#1f2f2c", "l": "#a7d8c4", "L": "#4f8f80", "O": "#33645a", "g": "#1f463f", "G": "#dffff2"})
icon("royal_seal", [
    "................", "..o....oo....o..", ".oGo..oGGo..oGo.", ".oGGo.oGGo.oGGo.", ".oGgGoGrrGoGgGo.", ".oGggGgrrgGggGo.", ".oGgggggggggggo.", ".oggggggggggddo.",
    "..oddddddddddo..", "...oooooooooo...", "....oRrrrrRo....", "....oRrGGrRo....", "....oRrGGrRo....", ".....oRrrRo.....", "......oooo......", "................"],
    {"o": "#3a1a0a", "G": "#fff0b8", "g": "#f5c95a", "d": "#c98a24", "r": "#e2415a", "R": "#8f1f38"})
icon("recall_stone", [
    "................", "................", "......oooo......", "....oobbbboo....", "...obBBBBBbdo...", "..obBBwwwBBbdo..", "..obBwBBBwBbdo..", ".obBBwBBBBBBbdo.",
    ".obBBwBwwwBBbdo.", "..obBwBBwBBbddo.", "..obBBwwBBbbdo..", "...obBBBBbbddo..", "....odbbbddoo...", ".....ooooooo....", "................", "................"],
    {"o": "#14203a", "b": "#3a5f9e", "B": "#5f8fd8", "d": "#27406f", "w": "#f2f8ff"})
icon("healing_incense", [
    "......w.........", ".......w........", "......ww..w.....", ".......w.w......", "......w...w.....", ".......w.w......", "................", "...oooooooooo...",
    "..oGgrrrrrrgGo..", "..oggRrrRrrggo..", "...oggggggggo...", "....ogggdddo....", ".....ogddo......", "....oggdddo.....", "...oGgggdddo....", "...ooooooooo...."],
    {"o": "#3a240a", "G": "#fff0b8", "g": "#d99a2e", "d": "#a8691c", "r": "#4fae6a", "R": "#b8f0c4", "w": "#cfeadb"})
key = Image.new("RGBA", (16, 16))
def px(x, y, c): key.putpixel((x, y), rgb(c) + (255,))
for i in range(8): px(2 + i, 13 - i, "#c9c3d1"); px(3 + i, 13 - i, "#6f6978")
for x, y in ((3, 10), (2, 9), (5, 8), (4, 7), (6, 9 - 2)): px(x, y, "#c9c3d1")
for y in range(1, 7):
    for x in range(9, 15):
        q = math.hypot(x - 11.5, y - 3.5)
        if 1.2 < q < 3.0: px(x, y, GOLD[3] if x + y < 14 else GOLD[1])
        elif q <= 1.2: px(x, y, "#ff7a4a" if x < 12 else "#b83a1a")
save(key, "item/forgotten_key.png")
# the ball of mist the callers throw: amber light inside, mist around it
orb = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        q = math.hypot(x - 7.5, y - 7.5) + (0.7 if (x * 7 + y * 5) % 3 == 0 else 0)
        if q < 7.4:
            orb.putpixel((x, y), rgb("#fff6d6" if q < 2 else "#ffcf6b" if q < 3.4 else "#d98a2b" if q < 4.4 else "#dcd8e2" if q < 6 else "#a9a4b2") + (255,))
save(orb, "item/mist_orb.png")
write(f"{ASSETS}/models/item/mist_orb.json", {"parent": mc("item/generated"), "textures": {"layer0": mod("item/mist_orb")}})
item_def("mist_orb", mod("item/mist_orb"))
print("forgotten ruins data written")
