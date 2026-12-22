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
chest("dungeon_reward",
      (4, 6, [item("diamond", 20, 2, 5), item("emerald", 14, 4, 10), item("gold_ingot", 12, 6, 14), item(mod("mana_crystal"), 18, 4, 9),
              item("golden_apple", 12, 1, 2), item("netherite_scrap", 5), item("experience_bottle", 12, 4, 10)]),
      (1, 2, [item("book", 12, enchant=(22, 34)), item("diamond_sword", 6, enchant=(18, 32)), item("diamond_pickaxe", 5, enchant=(18, 32)),
              item("diamond_chestplate", 5, enchant=(18, 32)), item("diamond_leggings", 5, enchant=(18, 32)), item("crossbow", 4, enchant=(18, 32))]),
      (1, 1, [item(mod("companion_contract"), 3), item(mod("contract_warrior"), 2), item(mod("contract_priest"), 2), item(mod("contract_miner"), 2)]))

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
print("dungeon data written")
