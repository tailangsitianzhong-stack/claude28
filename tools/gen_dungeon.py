#!/usr/bin/env python3
"""Generates every data / asset file of the dungeons (Phase 3-2): the empty dungeon dimension, its biome, the altar, gate and
seal blocks, the dungeon key, and the loot tables. The rooms themselves are built in Java (com.delversrealm.dungeon).

    python3 tools/gen_dungeon.py
"""
import colorsys, json, math, os, random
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


# ------------------------------------------------------------------ dimension: an empty void, no weather, no natural spawns
write(f"{DATA}/dimension_type/dungeon.json", {
    "ambient_light": 0.16,
    "attributes": {
        "minecraft:audio/ambient_sounds": {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": mc("ambient.cave"), "tick_delay": 6000}},
        "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never",
                                        "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
        "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:gameplay/sky_light_level": 4.0,
        "minecraft:visual/ambient_light_color": "#453b5c",
        "minecraft:visual/fog_start_distance": 16.0,
        "minecraft:visual/fog_end_distance": 96.0,
        "minecraft:visual/sky_light_color": "#8f7aff",
        "minecraft:visual/sky_light_factor": 0.0,
    },
    "cardinal_light": "default", "coordinate_scale": 1.0, "has_ceiling": True, "has_ender_dragon_fight": False,
    "has_fixed_time": True, "has_skylight": False, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld",
    "logical_height": 256, "min_y": 0, "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0,
    "skybox": "none", "timelines": [],
})
write(f"{DATA}/dimension/dungeon.json", {"type": mod("dungeon"), "generator": {"type": mc("flat"), "settings": {
    "biome": mod("dungeon"), "features": False, "lakes": False, "layers": [{"block": mc("air"), "height": 1}], "structure_overrides": []}}})
write(f"{DATA}/worldgen/biome/dungeon.json", {
    "attributes": {
        "minecraft:audio/background_music": {"default": {"min_delay": 2400, "max_delay": 9600, "sound": mc("music.overworld.deep_dark")}},
        "minecraft:visual/fog_color": "#0d0a14", "minecraft:visual/sky_color": "#0d0a14", "minecraft:visual/water_fog_color": "#1d6f6a"},
    "carvers": [], "downfall": 0.0, "effects": {"water_color": "#38b8a8"}, "features": [], "has_precipitation": False, "spawn_costs": {},
    "spawners": {k: [] for k in ("ambient", "axolotls", "creature", "misc", "monster", "underground_water_creature", "water_ambient", "water_creature")},
    "temperature": 0.7})

# ------------------------------------------------------------------ recipe
write(f"{DATA}/recipe/dungeon_key.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": ["MMM", "MAM", " I "],
      "key": {"M": mod("mana_crystal"), "A": mc("amethyst_shard"), "I": mc("iron_ingot")}, "result": {"id": mod("dungeon_key")}})


# ------------------------------------------------------------------ loot
def item(name, weight, lo=1, hi=1, enchant=None):
    e = {"type": mc("item"), "name": name if ":" in name else mc(name), "weight": weight}
    f = []
    if hi > 1: f.append({"function": mc("set_count"), "count": {"type": mc("uniform"), "min": lo, "max": hi}, "add": False})
    if enchant: f.append({"function": mc("enchant_with_levels"), "levels": {"type": mc("uniform"), "min": enchant[0], "max": enchant[1]},
                          "options": "#minecraft:on_random_loot"})
    if f: e["functions"] = f
    return e


def chest(name, *pools):
    write(f"{DATA}/loot_table/chests/{name}.json", {"type": mc("chest"), "random_sequence": mod(f"chests/{name}"), "pools": [
        {"rolls": {"type": mc("uniform"), "min": lo, "max": hi} if lo != hi else lo, "bonus_rolls": 0.0, "entries": entries}
        for lo, hi, entries in pools]})


chest("dungeon_pot", (1, 1, [item("arrow", 20, 3, 8), item("bread", 15, 1, 3), item("emerald", 10, 1, 2), item("gold_nugget", 15, 3, 9),
      item("iron_nugget", 15, 3, 9), item(mod("mana_crystal"), 12, 1, 2), item("lapis_lazuli", 8, 2, 5), item("string", 5, 1, 3)]))
chest("dungeon_supplies", (3, 5, [item("bread", 20, 2, 5), item("cooked_beef", 20, 2, 4), item("golden_carrot", 10, 1, 4), item("arrow", 20, 8, 20),
      item("golden_apple", 5), item("coal", 10, 2, 6), item("iron_ingot", 10, 2, 5)]))
chest("dungeon_treasure",
      (2, 3, [item("diamond", 14, 1, 3), item("emerald", 14, 2, 6), item("gold_ingot", 14, 3, 8), item("iron_ingot", 14, 4, 10),
              item(mod("mana_crystal"), 16, 2, 6), item("golden_apple", 10), item("ender_pearl", 6, 1, 3)]),
      (1, 1, [item("book", 12, enchant=(12, 26)), item("diamond_pickaxe", 3, enchant=(10, 22)), item("diamond_sword", 4, enchant=(10, 22)),
              item("bow", 5, enchant=(10, 22)), item("diamond_chestplate", 3, enchant=(8, 20)), item("diamond_helmet", 4, enchant=(8, 20)),
              item(mod("companion_contract"), 6), item(mod("empty_contract"), 6)]))
# behind the good one of three doors
chest("dungeon_fate",
      (3, 4, [item("diamond", 16, 2, 4), item("emerald", 12, 4, 9), item(mod("abyss_shard"), 16, 2, 5), item(mod("mana_crystal"), 14, 4, 8), item("experience_bottle", 14, 5, 12)]),
      (1, 2, [item(mod("soul_iron"), 10), item("netherite_scrap", 6), item("book", 8, enchant=(22, 34)), item(mod("companion_contract"), 4), item(mod("empty_contract"), 4)]),
      (1, 1, [item("golden_apple", 1, 2, 3)]))
# one table for each theme: what every boss gives, and the crest of this one for its weapon
REWARD = [(4, 6, [item("diamond", 20, 2, 5), item("emerald", 14, 4, 10), item("gold_ingot", 12, 6, 14), item(mod("mana_crystal"), 18, 4, 9),
              item("golden_apple", 12, 1, 2), item("netherite_scrap", 5), item("experience_bottle", 12, 4, 10)]),
          (1, 2, [item("book", 12, enchant=(22, 34)), item("diamond_sword", 6, enchant=(18, 32)), item("diamond_pickaxe", 5, enchant=(18, 32)),
                  item("diamond_chestplate", 5, enchant=(18, 32)), item("diamond_leggings", 5, enchant=(18, 32)), item("crossbow", 4, enchant=(18, 32))]),
          # Bosses are the only source of drill cores (6 are needed for the best drill) and party charters.
          (1, 1, [item(mod("drill_core"), 1, 1, 2)]),
          (1, 1, [item(mod("forgotten_tablet"), 1)]),  # two make the key to the Forgotten Ruins
          (1, 1, [item(mod("party_charter"), 1), {"type": mc("empty"), "weight": 4}]),
          (1, 1, [item(mod("companion_contract"), 3), item(mod("contract_warrior"), 2), item(mod("contract_priest"), 2), item(mod("contract_miner"), 2)])]
for theme, crest in (("ruins", "citadel_crest"), ("crystal", "colossus_heart"), ("ember", "forge_spark"), ("ocean", "leviathan_pearl")):
    chest(f"dungeon_reward_{theme}", *REWARD, (1, 1, [item(mod(crest), 1)]))
# harder, so there is more in it
chest("dungeon_reward_storm", (6, 8, REWARD[0][2]), (2, 2, REWARD[1][2]), *REWARD[2:], (1, 1, [item(mod("storm_crest"), 1)]))
chest("dungeon_reward_blood", (6, 8, REWARD[0][2]), (2, 2, REWARD[1][2]), *REWARD[2:], (1, 1, [item(mod("reaper_skull"), 1)]))
# the three of the Forgotten Ruins, harder still
for theme in ("clocktower", "tomb", "mist"):
    chest(f"dungeon_reward_{theme}", (7, 9, REWARD[0][2]), (2, 3, REWARD[1][2]), REWARD[2], (1, 1, [item(mod("forgotten_tablet"), 1, 1, 2)]), *REWARD[4:],
          (1, 1, [item(mod("ancient_shard"), 1, 4, 8)]), (1, 1, [item(mod("sun_shard"), 1, 4, 6)]))
# and of the Abyssal Kingdom, the hardest
for theme in ("gaol", "cathedral", "palace"):
    chest(f"dungeon_reward_{theme}", (8, 10, REWARD[0][2]), (2, 3, REWARD[1][2]), (1, 1, [item(mod("drill_core"), 1, 2, 3)]), *REWARD[4:],
          (1, 1, [item(mod("abyss_shard"), 1, 4, 8)]), (1, 1, [item(mod("abyss_soul"), 1, 4, 6)]))
write(f"{DATA}/recipe/abyss_dungeon_key.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": [" A ", "AKA", " S "],
      "key": {"A": mod("abyss_shard"), "K": mod("dungeon_key"), "S": mod("soul_iron")}, "result": {"id": mod("abyss_dungeon_key")}})
write(f"{DATA}/recipe/forgotten_dungeon_key.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": [" A ", "AKA", " T "],
      "key": {"A": mod("ancient_shard"), "K": mod("dungeon_key"), "T": mod("forgotten_tablet")}, "result": {"id": mod("forgotten_dungeon_key")}})

# ------------------------------------------------------------------ models
write(f"{ASSETS}/blockstates/dungeon_gate.json", {"variants": {"axis=x": {"model": mod("block/dungeon_gate_ns")}, "axis=z": {"model": mod("block/dungeon_gate_ew")}}})
for side in ("ns", "ew"):
    write(f"{ASSETS}/models/block/dungeon_gate_{side}.json", {"parent": mc(f"block/nether_portal_{side}"),
          "textures": {"particle": mod("block/dungeon_gate"), "portal": mod("block/dungeon_gate")}})
write(f"{ASSETS}/blockstates/dungeon_seal.json", {"variants": {"": {"model": mod("block/dungeon_seal")}}})
write(f"{ASSETS}/models/block/dungeon_seal.json", {"parent": mc("block/cube_all"), "textures": {"all": mod("block/dungeon_seal")}})
write(f"{ASSETS}/blockstates/dungeon_altar.json", {"variants": {
    "lit=false": {"model": mod("block/dungeon_altar")}, "lit=true": {"model": mod("block/dungeon_altar_lit")}}})
for suffix in ("", "_lit"):
    write(f"{ASSETS}/models/block/dungeon_altar{suffix}.json", {"parent": mc("block/cube_bottom_top"), "textures": {
        "bottom": mc("block/polished_deepslate"), "top": mod(f"block/dungeon_altar_top{suffix}"), "side": mod(f"block/dungeon_altar_side{suffix}")}})
write(f"{ASSETS}/models/item/dungeon_key.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod("item/dungeon_key")}})
write(f"{ASSETS}/items/dungeon_key.json", {"model": {"type": mc("model"), "model": mod("item/dungeon_key")}})
write(f"{ASSETS}/models/item/forgotten_dungeon_key.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod("item/forgotten_dungeon_key")}})
write(f"{ASSETS}/items/forgotten_dungeon_key.json", {"model": {"type": mc("model"), "model": mod("item/forgotten_dungeon_key")}})

write(f"{ASSETS}/models/item/abyss_dungeon_key.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod("item/abyss_dungeon_key")}})
write(f"{ASSETS}/items/abyss_dungeon_key.json", {"model": {"type": mc("model"), "model": mod("item/abyss_dungeon_key")}})

# ------------------------------------------------------------------ textures
TEX = os.path.join(ROOT, ASSETS, "textures")
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
MANA = [rgb(h) for h in ("#0f7f78", "#17aa9a", "#38d8bd", "#8bf5dc", "#e8fff8")]


def recolour(src, dst, fn):
    img = Image.open(os.path.join(TEX, src)).convert("RGBA")
    img.putdata([fn(p) for p in img.getdata()])
    img.save(os.path.join(TEX, dst))


def ember(p):  # the crystal gate's swirl in dark crimson and gold
    stops = [rgb(h) for h in ("#2b0716", "#7a1230", "#d43b2f", "#ffa63d", "#fff0b8")]
    t = min(0.999, sum(p[:3]) / 765 * 1.15) * 4
    i, k = int(t), t - int(t)
    return tuple(round(stops[i][j] * (1 - k) + stops[i + 1][j] * k) for j in range(3)) + (min(255, p[3] + 20),)


recolour("block/crystal_gate.png", "block/dungeon_gate.png", ember)
write(f"{ASSETS}/textures/block/dungeon_gate.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})


def key_colour(p):  # crystal key: violet head -> mana, gold shaft -> dark steel
    if p[3] == 0: return p
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in p[:3]))
    return (MANA[min(4, int(v * v * 4.99))] if h > 0.5 else (rgb("#8d93a8") if v > 0.85 else rgb("#4a4e60"))) + (255,)


recolour("item/crystal_key.png", "item/dungeon_key.png", key_colour)


def forgotten_colour(p):  # the head of old gold, the shaft of green copper
    h, l, s = colorsys.rgb_to_hls(*(c / 255 for c in p[:3]))
    r, g, b = colorsys.hls_to_rgb(0.12, min(1, l * 1.05), 0.75) if 0.6 < h < 0.95 else colorsys.hls_to_rgb(0.46, l * 0.75, 0.4)
    return tuple(round(c * 255) for c in (r, g, b)) + (p[3],)


recolour("item/crystal_key.png", "item/forgotten_dungeon_key.png", forgotten_colour)


def abyss_colour(p):  # the head of soul fire, the shaft of dark violet iron
    h, l, s = colorsys.rgb_to_hls(*(c / 255 for c in p[:3]))
    r, g, b = colorsys.hls_to_rgb(0.55, min(1, l * 1.1), 0.7) if 0.6 < h < 0.95 else colorsys.hls_to_rgb(0.72, l * 0.6, 0.35)
    return tuple(round(c * 255) for c in (r, g, b)) + (p[3],)


recolour("item/crystal_key.png", "item/abyss_dungeon_key.png", abyss_colour)

seal = Image.new("RGBA", (16, 16))  # translucent rune lattice
for y in range(16):
    for x in range(16):
        d = min((x + y) % 8, (x - y) % 8)
        edge = x in (0, 15) or y in (0, 15)
        c, a = (rgb("#ffd27a"), 230) if d == 0 else (rgb("#e0523a"), 190) if d in (1, 7) or edge else (rgb("#7a1230"), 110)
        seal.putpixel((x, y), c + (a,))
seal.save(os.path.join(TEX, "block/dungeon_seal.png"))

rnd = random.Random(5)
slate = [rgb(h) for h in ("#2c2c33", "#37373f", "#42424b", "#4e4e58")]
RUNE = ["......##......", ".....#..#.....", "....#.##.#....", "...#.#..#.#...", "....#.##.#....", ".....#..#.....", "......##......"]
for lit in (False, True):
    suffix = "_lit" if lit else ""
    glow = (lambda l: MANA[l]) if lit else (lambda l: tuple(int(c * .45) for c in MANA[l]))
    side = Image.new("RGBA", (16, 16)); top = Image.new("RGBA", (16, 16))
    rnd.seed(5)
    for y in range(16):
        for x in range(16):
            n = 3 if y < 2 else 0 if y in (2, 13) else 2 if y > 13 else 1 + (rnd.random() < .3)
            side.putpixel((x, y), slate[n] + (255,))
            r = max(abs(x - 7.5), abs(y - 7.5))
            top.putpixel((x, y), (slate[3] if r > 7 else slate[0] if r > 6 else slate[1 + (rnd.random() < .3)]) + (255,))
            q = math.hypot(x - 7.5, y - 7.5)
            if 4.2 < q < 5.4: top.putpixel((x, y), glow(1) + (255,))
            if q < 2.6: top.putpixel((x, y), glow(3 if x + y < 15 else 2) + (255,))
    for j, line in enumerate(RUNE):
        for i, ch in enumerate(line):
            if ch == "#": side.putpixel((i + 1, j + 4), glow(2) + (255,))
    side.save(os.path.join(TEX, f"block/dungeon_altar_side{suffix}.png")); top.save(os.path.join(TEX, f"block/dungeon_altar_top{suffix}.png"))

# ================================================================== Phase 3-3: traps
# Every trap looks like the theme's floor (or wall) with a small tell on top. "theme" is the DungeonTheme's ordinal.
FLOORS = [mc("block/polished_andesite"), mc("block/polished_deepslate"), mc("block/polished_blackstone"), mod("block/abyss_tiles"), mc("block/polished_tuff"), mc("block/polished_deepslate"), mc("block/deepslate_tiles"),
          mc("block/polished_tuff"), mc("block/sandstone_top"), mc("block/pale_oak_planks"),
          mc("block/polished_deepslate"), mod("block/abyss_tiles"), mc("block/polished_blackstone_bricks")]
WALLS = [mc("block/stone_bricks"), mc("block/deepslate_bricks"), mc("block/polished_blackstone_bricks"), mod("block/abyss_bricks"), mc("block/prismarine_bricks"), mc("block/purpur_block"), mc("block/red_nether_bricks"),
         mc("block/tuff_bricks"), mc("block/cut_sandstone"), mc("block/deepslate_bricks"),
         mod("block/cracked_abyss_bricks"), mc("block/quartz_bricks"), mc("block/polished_blackstone")]


def trap_model(name, base, overlay, face="up", extra=None, sheet=None):
    """A full cube of the texture with a see-through overlay on one face; {extra} is drawn as crossed planes above, {sheet} as a thin layer on top."""
    faces = {f: {"texture": "#base", "cullface": f} for f in ("down", "up", "north", "south", "west", "east")}
    elements = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces},
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {face: {"texture": "#overlay", "cullface": face}}}]
    textures = {"particle": base, "base": base, "overlay": mod(f"block/{overlay}")}
    if extra:
        textures["extra"] = mod(f"block/{extra}")
        for a, b in (((0, 16, 4), (16, 30, 4)), ((0, 16, 12), (16, 30, 12)), ((4, 16, 0), (4, 30, 16)), ((12, 16, 0), (12, 30, 16))):
            sides = ("north", "south") if a[2] == b[2] else ("east", "west")
            elements.append({"from": list(a), "to": list(b), "shade": False, "faces": {f: {"uv": [0, 2, 16, 16], "texture": "#extra"} for f in sides}})
    if sheet:
        textures["sheet"] = mod(f"block/{sheet}")
        rim = {f: {"uv": [0, 0, 16, 3], "texture": "#sheet"} for f in ("north", "south", "west", "east")}
        elements.append({"from": [0, 16, 0], "to": [16, 19, 16], "shade": False, "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#sheet"}, **rim}})
    write(f"{ASSETS}/models/block/{name}.json", {"parent": mc("block/block"), "textures": textures, "elements": elements})
    return {"model": mod(f"block/{name}")}


spikes, plates, vents, darts, geysers, currents, bolts, coils = {}, {}, {}, {}, {}, {}, {}, {}
for t, floor in enumerate(FLOORS):
    for armed in ("true", "false"):
        off = "" if armed == "true" else "_off"
        for phase in range(3):
            on = armed == "true"
            name = f"spike_trap_{t}" + (off if not on else "_out" if phase == 2 else "")
            spikes[f"armed={armed},phase={phase},theme={t}"] = trap_model(name, floor, f"spike_trap{off}", extra="spikes" if on and phase == 2 else None)
            glow = "_hot" if on and phase > 0 else off
            vents[f"armed={armed},phase={phase},theme={t}"] = trap_model(f"flame_vent_{t}{glow}", floor, f"flame_vent{glow}")
            wet = "_wet" if on and phase > 0 else off
            geysers[f"armed={armed},phase={phase},theme={t}"] = trap_model(f"geyser_vent_{t}" + ("_out" if on and phase == 2 else wet), floor, f"geyser_vent{wet}",
                                                                           extra="geyser" if on and phase == 2 else None)
            flows = trap_model(f"current_vent_{t}" + ("_out" if on and phase == 2 else wet), floor, f"current_vent{wet}", sheet="current" if on and phase == 2 else None)
            for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                currents[f"armed={armed},facing={facing},phase={phase},theme={t}"] = {**flows, "y": y} if y else flows
            lit = ("", "_warn", "_lit")[phase] if on else off
            bolts[f"armed={armed},phase={phase},theme={t}"] = trap_model(f"bolt_plate_{t}{lit}", floor, f"bolt_plate{lit}")
            coil = trap_model(f"arc_coil_{t}{lit}", WALLS[t], f"arc_coil{lit}", face="north")
            for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                coils[f"armed={armed},facing={facing},phase={phase},theme={t}"] = {**coil, "y": y} if y else coil
            down = "_down" if on and phase > 0 else off
            plates[f"armed={armed},phase={phase},theme={t}"] = trap_model(f"rune_plate_{t}{down}", floor, f"rune_plate{down}")
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            v = dict(trap_model(f"dart_trap_{t}{off}", WALLS[t], f"dart_trap{off}", face="north"))
            if y: v["y"] = y
            for phase in range(3):
                darts[f"armed={armed},facing={facing},phase={phase},theme={t}"] = v
for name, variants in (("spike_trap", spikes), ("flame_vent", vents), ("rune_plate", plates), ("dart_trap", darts), ("geyser_vent", geysers), ("current_vent", currents),
                       ("bolt_plate", bolts), ("arc_coil", coils)):
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": variants})


def overlay(name, paint):
    img = Image.new("RGBA", (16, 16))
    paint(lambda x, y, c, a=255: img.putpixel((x, y), rgb(c) + (a,)))
    img.save(os.path.join(TEX, f"block/{name}.png"))


def holes(colour, edge):
    def paint(px):
        for cx in (3, 8, 13):
            for cy in (3, 8, 13):
                for dx, dy in ((0, 0), (-1, 0), (0, -1), (-1, -1)): px(cx + dx, cy + dy, colour)
                px(cx, cy + 1, edge, 130); px(cx - 1, cy + 1, edge, 130)
    return paint


def rune(colour, alpha):
    def paint(px):
        for i in range(2, 14):
            for x, y in ((i, 2), (i, 13), (2, i), (13, i)): px(x, y, colour, alpha)
        for x, y in ((7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10)): px(x, y, colour, alpha)
    return paint


def grate(bar, gap):
    def paint(px):
        for y in range(3, 13):
            for x in range(3, 13):
                px(x, y, bar if x in (3, 12) or y in (3, 12) or x % 3 == 0 else gap)
    return paint


def hole(core, ring):
    def paint(px):
        for y in range(5, 11):
            for x in range(5, 11):
                q = math.hypot(x - 7.5, y - 7.5)
                if q < 3.2: px(x, y, core if q < 2 else ring)
    return paint


overlay("spike_trap", holes("#121216", "#d8d8e0")); overlay("spike_trap_off", holes("#6a6a70", "#6a6a70"))
overlay("rune_plate", rune("#1a1a22", 170)); overlay("rune_plate_down", rune("#ff7a3d", 230)); overlay("rune_plate_off", rune("#8a8a90", 90))
overlay("flame_vent", grate("#3a3a40", "#0c0c0e")); overlay("flame_vent_hot", grate("#5a3a30", "#ff8a2a")); overlay("flame_vent_off", grate("#5a5a60", "#77777c"))


def well(rim, core):
    """A round opening in the floor."""
    def paint(px):
        for y in range(16):
            for x in range(16):
                q = math.hypot(x - 7.5, y - 7.5)
                if q < 6.2: px(x, y, rim if q > 4.6 else core if (x + y) % 3 else rim)
    return paint


def grooves(line, alpha):
    """Three arrows pointing north, the way the water goes."""
    def paint(px):
        for top in (1, 6, 11):
            for i in range(5):
                for x in (7 - i, 8 + i):
                    px(x, top + i // 2 + i % 2, line, alpha)
                    px(x, min(15, top + i // 2 + i % 2 + 1), line, alpha // 2)
    return paint


def moving(name, frames, paint):
    """An animated texture: one picture below the other."""
    img = Image.new("RGBA", (16, 16 * frames))
    for f in range(frames):
        for y in range(16):
            for x in range(16):
                img.putpixel((x, y + 16 * f), paint(x, y, f * 16 // frames))
    img.save(os.path.join(TEX, f"block/{name}.png"))
    write(f"{ASSETS}/textures/block/{name}.png.mcmeta", {"animation": {"frametime": 1}})


def streaks(seed, low, high):
    """Water rushing towards the top of the picture, endlessly."""
    rnd = random.Random(seed)
    columns = [(rnd.randrange(16), rnd.randrange(4, 9)) for _ in range(16)]
    shades = [rgb("#2f8fd0"), rgb("#58b6e6"), rgb("#9fe0f7"), rgb("#eafcff")]

    def paint(x, y, shift):
        start, length = columns[x]
        q = (y + shift - start) % 16
        shade = 3 if q == 0 else 2 if q < length // 2 else 1 if q < length else 0
        return shades[shade] + (low + (high - low) * shade // 3,)
    return paint


overlay("geyser_vent", well("#24383c", "#0b1518")); overlay("geyser_vent_wet", well("#3fa9d8", "#d8f6ff")); overlay("geyser_vent_off", well("#5a6a6c", "#77878a"))
overlay("current_vent", grooves("#12262b", 200)); overlay("current_vent_wet", grooves("#bff2ff", 255)); overlay("current_vent_off", grooves("#8a9a9c", 90))
moving("current", 8, streaks(3, 120, 235)); moving("geyser", 8, streaks(8, 150, 250))


ZIGZAG = [(9, 2), (8, 3), (7, 4), (6, 5), (5, 6), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (9, 8), (8, 9), (7, 10), (6, 11), (5, 12), (5, 13)]


def bolt_sign(line, alpha, shine=None):
    """A flash in a frame; {shine} fills the frame."""
    def paint(px):
        if shine:
            for y in range(16):
                for x in range(16): px(x, y, *shine)
        for i in range(1, 15):
            if i not in (7, 8):
                for x, y in ((i, 1), (i, 14), (1, i), (14, i)): px(x, y, line, alpha)
        for x, y in ZIGZAG:
            px(x, y, line, alpha); px(x + 1, y, line, alpha)
    return paint


def coil_face(ring, core):
    """Rings of copper around a core."""
    def paint(px):
        for y in range(2, 14):
            for x in range(2, 14):
                q = math.hypot(x - 7.5, y - 7.5)
                if q < 6: px(x, y, core if q < 2.3 else "#1c1430" if int(q) % 2 else ring)
    return paint


overlay("bolt_plate", bolt_sign("#1d1236", 190)); overlay("bolt_plate_warn", bolt_sign("#c79bff", 255, ("#7a3ff0", 90)))
overlay("bolt_plate_lit", bolt_sign("#ffffff", 255, ("#b98cff", 200))); overlay("bolt_plate_off", bolt_sign("#8a8a90", 90))
overlay("arc_coil", coil_face("#c0713f", "#4a2f7a")); overlay("arc_coil_warn", coil_face("#e08a50", "#b98cff"))
overlay("arc_coil_lit", coil_face("#f0b070", "#ffffff")); overlay("arc_coil_off", coil_face("#77777c", "#5a5a60"))
overlay("dart_trap", hole("#060608", "#2a2a30")); overlay("dart_trap_off", hole("#77777c", "#5a5a60"))


def spike_rows(px):
    for cx in (3, 8, 13):
        for y in range(3, 16):
            half = (y - 1) // 5
            for x in range(cx - half, cx + half + (y > 8)):
                if 0 <= x < 16: px(x, y, "#f2f4fa" if x < cx else "#9298a8" if x == cx else "#666c7c")
            if y < 6: px(cx, y, "#f2f4fa")


overlay("spikes", spike_rows)
write(f"{DATA}/damage_type/trap.json", {"exhaustion": 0.1, "message_id": f"{MOD}.trap", "scaling": "never"})
# falling into a chasm costs two hearts, whatever one wears and however lately one was hurt
write(f"{DATA}/damage_type/chasm.json", {"exhaustion": 0.0, "message_id": f"{MOD}.chasm", "scaling": "never"})
for rule in ("bypasses_armor", "bypasses_cooldown", "bypasses_effects", "bypasses_enchantments", "bypasses_resistance", "bypasses_shield", "no_knockback"):
    write(f"data/minecraft/tags/damage_type/{rule}.json", {"values": [mod("chasm")]})

# ================================================================== Phase 13-2: what the ways over the chasms are made of
# "look": a plate of the clock tower, a cracked slab of the gallery of the trial, a plank of the gallery of mirages;
# "phase": there, about to go, gone.
def picture(name, paint):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = paint(x, y)
            if c: img.putpixel((x, y), c)
    img.save(os.path.join(TEX, f"block/{name}.png"))


def gear(x, y):
    """Which part of a gear that fills a tile a pixel is: "hub", "hole", "ring", "tooth", "rim" of the plate or None."""
    dx, dy = x - 7.5, y - 7.5
    q, turn = math.hypot(dx, dy), math.atan2(dy, dx)
    if max(abs(dx), abs(dy)) > 7: return "rim"
    if q < 1.6: return "hole"
    if q < 3: return "hub"
    if q < 4.6 and abs(dx) > 0.8 and abs(dy) > 0.8: return "gap"
    if q < 5.4: return "ring"
    return "tooth" if q < 6.8 and math.cos(turn * 8) > 0 else None


def mottled(seed, amount):
    dots = random.Random(seed)
    table = [[dots.randint(-amount, amount) for _ in range(16)] for _ in range(16)]
    return lambda x, y, c, a=255: tuple(max(0, min(255, v + table[y][x])) for v in rgb(c)) + (a,)


brass = mottled(131, 7)
for phase, colours in enumerate(({"rim": "#e8b04a", "tooth": "#c98a35", "ring": "#d79a3e", "hub": "#f0c866", "hole": "#ffe9a0", "gap": "#5c4030", None: "#8a5a34"},
                                 {"rim": "#ff7a3c", "tooth": "#d8622c", "ring": "#f07a38", "hub": "#ffb060", "hole": "#fff0c0", "gap": "#5c2a20", None: "#8c3c24"})):
    picture(f"course_gear_{phase}", lambda x, y: brass(x, y, colours[gear(x, y)]))
picture("course_gear_2", lambda x, y: (232, 176, 74, 110) if gear(x, y) == "rim" else (232, 176, 74, 60) if gear(x, y) in ("ring", "tooth") and (x + y) % 2 else None)

sand = mottled(132, 6)
CRACKS = ["................", "....#...........", "....##......#...", ".....#.....##...", ".....##...##....", "......#####.....", ".....##...#.....", "####.#....##....",
          "...###.....#####", ".....#....##....", ".....##..##.....", "......####......", "......#..##.....", ".....##...##....", ".....#.....#....", "................"]
for phase in range(2):
    def slab(x, y):
        near = any(0 <= x + i < 16 and 0 <= y + j < 16 and CRACKS[y + j][x + i] == "#" for i in (-1, 0, 1) for j in (-1, 0, 1)) if phase else False
        if CRACKS[y][x] == "#": return sand(x, y, "#5a3c22" if phase else "#8a6a42")
        return sand(x, y, "#a8784a" if near else "#c9a86e" if max(abs(x - 7.5), abs(y - 7.5)) > 7 else "#dcc088")
    picture(f"course_slab_{phase}", slab)

violet = mottled(133, 8)
for phase, (light, dark, alpha) in enumerate((("#d9c8ff", "#8f74d8", 235), ("#ffb8e0", "#c860b0", 175), ("#d9c8ff", "#8f74d8", 0))):
    def plank(x, y):
        edge = max(abs(x - 7.5), abs(y - 7.5)) > 7
        star = (x * 5 + y * 3) % 23 == 0
        if phase == 2: return rgb(light) + (90,) if edge and (x + y) % 3 else None
        return violet(x, y, light if edge or star else dark, 255 if edge or star else alpha)
    picture(f"course_mirage_{phase}", plank)

spring = mottled(134, 6)
def cushion(x, y):
    q = math.hypot(x - 7.5, y - 7.5)
    if max(abs(x - 7.5), abs(y - 7.5)) > 7: return spring(x, y, "#5a4a78")
    return spring(x, y, "#fff0b0" if q < 1.6 else "#ff9ad0" if q < 3 else "#b45cc8" if q < 4.6 else "#ff9ad0" if q < 6 else "#7a4a98")
picture("bounce_pad_top", cushion)
picture("bounce_pad_side", lambda x, y: spring(x, y, "#ff9ad0" if y < 2 else "#b45cc8" if y < 4 else "#5a4a78" if x in (0, 15) or y in (4, 15) else "#3c3254"))


# the barrier of the bosses under the Forgotten Ruins: white honeycomb, which the game colours for each of them
def honeycomb(x, y, w=32.0, h=56.0):
    d = []
    for cx, cy in ((0, 0), (w, 0), (0, h), (w, h), (w / 2, h / 2), (w / 2, -h / 2), (-w / 2, h / 2), (w * 1.5, h / 2), (w / 2, h * 1.5)):
        dx, dy = abs(x % w - cx), abs(y % h - cy)
        d.append(max(dx, dx * 0.5 + dy * 0.8660254 * w / 32.0))
    a, b = sorted(d)[:2]
    return b - a


def ward(x, y):
    edge = honeycomb(x + 0.5, y + 0.5)
    return (255, 255, 255, 235 if edge < 1.6 else 150 if edge < 3.2 else 70 if edge < 6 else 38)


ward_picture = Image.new("RGBA", (64, 56))
ward_picture.putdata([ward(x, y) for y in range(56) for x in range(64)])
ward_picture.save(os.path.join(ROOT, f"{ASSETS}/textures/entity/ward.png"))


def course_model(name, texture, low):
    """A plate as thick as the upper half of a block, or a whole one."""
    sides = {f: {"uv": [0, 0, 16, 16 - low], "texture": "#all"} for f in ("north", "south", "west", "east")}
    write(f"{ASSETS}/models/block/{name}.json", {"parent": mc("block/block"), "textures": {"all": mod(f"block/{texture}"), "particle": mod(f"block/{texture}")},
          "elements": [{"from": [0, low, 0], "to": [16, 16, 16], "faces": {"up": {"texture": "#all"}, "down": {"texture": "#all"}, **sides}}]})
    return {"model": mod(f"block/{name}")}


write(f"{ASSETS}/models/block/course_nothing.json", {"textures": {"particle": mod("block/course_slab_0")}})
stones = {}
for look, name in enumerate(("gear", "slab", "mirage")):
    for phase in range(3):
        stones[f"look={look},phase={phase}"] = {"model": mod("block/course_nothing")} if name == "slab" and phase == 2 else course_model(
            f"course_{name}_{phase}", f"course_{name}_{phase}", 0 if name == "slab" else 8)
write(f"{ASSETS}/blockstates/course_stone.json", {"variants": stones})
write(f"{ASSETS}/models/block/bounce_pad.json", {"parent": mc("block/cube_bottom_top"), "textures": {"top": mod("block/bounce_pad_top"), "side": mod("block/bounce_pad_side"), "bottom": mc("block/deepslate_bricks")}})
write(f"{ASSETS}/blockstates/bounce_pad.json", {"variants": {"": {"model": mod("block/bounce_pad")}}})
for name in ("rising_air", "waypoint_stele"):
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": {"": {"model": mod("block/course_nothing")}}})

# ================================================================== Phase 3-3: which monsters take which role (see docs/ENEMIES.md)
ENEMIES = {
    "ruins": {"front": ["zombie", "spider"], "ranged": ["skeleton", "bogged"], "heavy": ["vindicator"], "support": ["witch"], "guardian": ["vindicator"], "boss": ["ravager"]},
    "crystal": {"front": ["zombie", "cave_spider"], "ranged": ["stray"], "heavy": ["vindicator"], "support": ["witch"], "guardian": ["stray"], "boss": ["evoker"]},
    "ember": {"front": ["husk"], "ranged": ["skeleton", "blaze"], "heavy": ["wither_skeleton"], "support": ["witch"], "guardian": ["wither_skeleton"], "boss": ["wither_skeleton"]},
    "ocean": {role: [f"delversrealm:ocean_{name}"] for role, name in (("front", "soldier"), ("ranged", "archer"), ("heavy", "golem"),
              ("support", "acolyte"), ("guardian", "seraph"), ("boss", "leviathan"))},
    "storm": {role: [f"delversrealm:storm_{name}"] for role, name in (("front", "soldier"), ("ranged", "archer"), ("heavy", "golem"),
              ("support", "acolyte"), ("guardian", "seraph"), ("boss", "swordmaster"))},
    "blood": {role: [f"delversrealm:blood_{name}"] for role, name in (("front", "soldier"), ("ranged", "archer"), ("heavy", "golem"),
              ("support", "acolyte"), ("guardian", "seraph"), ("boss", "reaper"))},
    # as far as those of docs/FORGOTTEN_DUNGEON_MONSTERS.md are not there yet, others stand in for them
    "clocktower": {"front": ["delversrealm:gear_footman"], "ranged": ["delversrealm:clock_gunner"], "heavy": ["delversrealm:piston_brute"], "support": ["delversrealm:winding_mender"],
                   "guardian": ["delversrealm:bell_warden"], "boss": ["delversrealm:clockwork_regent"]},
    "tomb": {"front": ["delversrealm:tomb_blade"], "ranged": ["delversrealm:spear_warden"], "heavy": ["delversrealm:coffin_guard"], "support": ["delversrealm:wrap_priest"],
             "guardian": ["delversrealm:jackal_executioner"], "boss": ["delversrealm:trial_pharaoh"]},
    "mist": {"front": ["delversrealm:mist_dancer"], "ranged": ["delversrealm:lamp_archer"], "heavy": ["delversrealm:resin_hulk"], "support": ["delversrealm:resin_weaver"],
             "guardian": ["delversrealm:antler_keeper"], "boss": ["delversrealm:mist_sovereign"]},
    # until those of docs/ABYSS_DUNGEON_MODELS.md are there, the monsters of the castle stand in for them
    **{theme: {role: [f"delversrealm:{name}"] for role, name in (("front", "abyss_soldier"), ("ranged", "soulfire_archer"), ("heavy", "abyss_knight"),
       ("support", "abyss_priest"), ("guardian", "abyss_royal_guard"), ("boss", {"gaol": "gaoler_king", "cathedral": "judgment_archbishop", "palace": "light_eater"}.get(theme, "abyss_king")))} for theme in ("gaol", "cathedral", "palace")},
}
for theme, roles in ENEMIES.items():
    for role, types in roles.items():
        path = f"{DATA}/tags/entity_type/dungeon/{theme}/{role}.json"
        # Written only once: the lists are meant to be edited by hand when new enemies are added.
        if not os.path.exists(os.path.join(ROOT, path)):
            write(path, {"values": [t if ":" in t else mc(t) for t in types]})
print("dungeon data written")
