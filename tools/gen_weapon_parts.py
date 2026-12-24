#!/usr/bin/env python3
"""Generates what the weapons are put together from: what the monsters of each dungeon (and of the Forgotten Ruins) leave behind, the parts
crafted from that, the keys that lead to the dungeon of one theme, and the pictures of all of these.
The last step, parts to weapon, is in gen_weapons.py; the crests of the bosses are in the reward chests (gen_dungeon.py).

The pictures are stand-ins drawn here (docs/WEAPON_PARTS.md asks somebody else for better ones). When one arrives, put it
in place and add its name to DELIVERED, so that running this again does not overwrite it.

    python3 tools/gen_weapon_parts.py
"""
import json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
DATA, ASSETS = f"data/{MOD}", f"assets/{MOD}"
TEX = os.path.join(ROOT, ASSETS, "textures/item")
DELIVERED = set()


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name): return f"{MOD}:{name}"
def mc(name): return f"minecraft:{name}"


# ------------------------------------------------------------------ pictures
# o outline, 1 body, 2 light, 3 accent, 4 bright accent, s shadow
SHAPES = {
    "shard": """
................
.........oo.....
........o21o....
.......o211o....
......o2111so...
.....o2113so....
.....o211so.....
....o2111so.oo..
....o231so.o2so.
...o2111so.o1so.
...o113so...oo..
...o11so........
....oso.........
.....o..........
................
................""",
    "core": """
................
................
.....oooooo.....
....o222111o....
...o22111111o...
..o221oooo11so..
..o21o3443o1so..
..o21o4443o1so..
..o11o4433o1so..
..o11o3333osso..
..o111oooosso...
...o111111sso...
....o11sssso....
.....oooooo.....
................
................""",
    "crest": """
................
..o...o..o...o..
..oo.o3oo3o.oo..
..o3o3333333o3o.
..oooooooooooo..
..o2221111111o..
..o2113443111o..
..o2134444311o..
..o2134444311o..
...o13444431o...
...o11344311o...
....o113311o....
.....o1111o.....
......o11o......
.......oo.......
................""",
    "scale": """
................
......oooo......
....oo2222oo....
...o22222221o...
..o2223333221o..
..o2233443321o..
..o2234444321o..
..o1233443321o..
..o1223333221o..
..o1122332211o..
...o11222211o...
...os112211so...
....os1111so....
.....os11so.....
......osso......
.......oo.......""",
    "pearl": """
................
.....oooooo.....
...oo222222oo...
..o2244433322o..
..o2444333332o..
.o244433333321o.
.o244333333311o.
.o243333333311o.
.o233333333111o.
.o233333331111o.
.o223333311111o.
..o2233111111o..
..os11111111so..
...oosssssso....
.....oooooo.....
................""",
    "prongs": """
.......oo.......
..o...o24o...o..
.o2o..o42o..o2o.
.o4o..o24o..o4o.
.o2o..o42o..o2o.
.o4o..o24o..o4o.
.o2o..o42o..o2o.
.o4o..o24o..o4o.
.o21o.o12o.o12o.
..o31o1331o13o..
..o3331443133o..
...oo33443331o..
.....o3333oo....
......o11o......
......o11o......
.......oo.......""",
    "spark": """
................
.......o........
......o4o.......
......o44o..o...
.....o344o.o3o..
..o..o3443oo3o..
.o3oo334443o3o..
.o33o344444333o.
.o333344444433o.
o13344444444331o
o13344422444331o
.o1334222243331o
.o1133422433311o
..o11133331111o.
...ooooooooooo..
................""",
    "heart": """
................
................
...oooo..oooo...
..o2223oo3332o..
.o244233332331o.
.o243333333331o.
.o233333333331o.
.o23333443331so.
..o233444333so..
...o23344333so..
....o233333so...
.....o2333so....
......o23so.....
.......oso......
........o.......
................""",
    "skull": """
................
....oooooooo....
...o22222221o...
..o2222222211o..
..o2222222111o..
..o2ooo22ooo1o..
..o2o34oo34o1o..
..o2o33oo33o1o..
..o22oo22oo11o..
...o222oo111o...
....o22oo11o....
....o222111so...
....o1o1o1oso...
....o1o1o1oo....
.....ooooooo....
................""",
    "sword_blade": """
................
.............ooo
............o22o
...........o231o
..........o231o.
.........o231o..
........o231o...
.......o231o....
......o231o.....
.....o231o......
..o.o231o.......
..oo231o........
...o11o.........
...oooo.........
..o..o..........
................""",
    "great_blade": """
..........ooooo.
.........o22221o
........o223311o
.......o223311so
......o223311so.
.....o223311so..
....o223311so...
...o223311so....
..o223311so.....
..o22311so......
..o2211so.......
..o111so........
...ooso.........
....oo..........
................
................""",
    "scythe_blade": """
................
.....oooooo.....
...oo222222oo...
..o2233333322o..
.o223oooooo332o.
.o23o......oo32o
o23o.........o3o
o2o...........oo
o2o............o
o3o.............
oo..............
o...............
................
................
................
................""",
    "heartwood": """
................
......ooo.......
.....o221o......
....o2o11so.....
....o1ooo1o.....
...o21o4o1o.....
...o1o343o1o....
...o1o444o1so...
...o1o343o11o...
...o21o3o11so...
....o1ooo1so....
....o211o1so....
.....o1o1so.....
....o11o1so.....
...oosoosso.....
...ooo.ooo......""",
    "ember": """
.......4........
.....4.44.......
......o44o......
..4..o4433o.....
....o443o33o....
....o43oo133o...
...o33o12o13o...
..o33o1221s3o4..
..o3o11211so3o..
.o3oo1111sso3o..
.o3o21o11s1oso..
.oo122o1ss11so..
..o1211ss1sso...
..oo111s1ssoo...
...oosssssoo....
.....ooooo......""",
    "axe_head": """
......oooo......
....oo2222oo....
..oo22111122o...
.o221ooooo1o....
o2211o343oo.....
o211o34443o4....
.o21o44o44os4...
..oo344o443oo...
...oo34443osso..
..4.oo343oss1so.
...4oosoooos11o.
.....osssssooo..
......o1so......
.....o1so.......
....o1so........
....ooo.........""",
    "vortex": """
................
.....oooooo.....
...oo333333oo...
..o3344oooo33o..
..o34oo3333oo3o.
.o34o3344433oo3o
.o3o334ooo433o3o
.o3o34o444o43o3o
.o3o34o44oo43o3o
.o3oo34ooo34oo3o
.o33o334o433o43o
..o3oo33433o43o.
..o33ooooo443o..
...oo33333333o..
.....oooooooo...
................""",
    "guard": """
................
................
..oo........oo..
..o2o......o2o..
..o21oooooo12o..
..o2111331112o..
...o113443110...
....o134431o....
...o113443110...
..o1111331111o..
..o1soooooos1o..
..oso......oso..
..oo........oo..
................
................
................""",
    "joint": """
................
.........ooo....
........o221o...
.......o2111o...
......o21111soo.
.....ooo11ssoo..
....o443oosso...
....o4333o2o....
...ooo33oooo....
..o211ooo.......
..o2111so.......
.o2111so........
.o111so.........
.oossso.........
..oooo..........
................""",
    "hilt": """
................
................
................
................
.........oo.....
........o21o....
.......o13so....
......o33so.....
.....o13so......
....o31so.......
..oo13so........
.o233so.........
.o344o..........
..o4so..........
...oo...........
................""",
    "lash": """
................
.....oooooo.....
...oo122122oo...
..o1221oo1221o..
..o21o....o12o..
.o12o..oo..o21o.
.o21o.o12o.o12o.
.o12o.o21oo122o.
.o22o..o122221o.
..o21o..oooooo..
..o122o.........
...o1221oo......
....oo12221oo...
......oo12331o..
........oo343o..
..........ooo...""",
    "crown": """
................
................
.o.....oo.....o.
o2o...o33o...o2o
o12o..o34o..o21o
.o21oo1331oo12o.
.o211o1331o112o.
.o2111211211121o
.o1121111112111o
..o11111111111o.
..o2222222222o..
..o1331331331o..
..o1341341341o..
..osssssssssso..
...oooooooooo...
................""",
    "thread": """
................
......ooooo.....
....oo22222oo...
...o221112221o..
..o21ooo11321o..
..o1o..o223o2o..
..oo.oo221oo2o..
....o4431oo12o..
...o3421o.o12o..
..o1321ooo21o...
..o12o12221o....
..o21oooooo..o..
..o1221....oo2o.
...oo12221121o..
.....ooooooo....
................""",
    "bow_string": """
.............oo.
............o4o.
..........oo2o..
.........o42o...
........o24o....
.......o42o.....
......o24o......
.....o3333o.....
.....o3443o.....
......o42o......
.....o24o.......
....o42o........
...o24o.........
..o2oo..........
.o4o............
.oo.............""",
    "bow_limbs": """
...ooooooo......
..o1222221oo....
..oo33oo1121o...
....oo..oo121o..
..........o121o.
...........o13o.
...........o123o
............o12o
............o12o
...........o321o
...........o31o.
..........o11so.
........oo11so..
...o33oo111so...
..o111111ssoo...
...oooooooo.....""",
    "gear": """
................
......oooo......
..oo..o22o..oo..
.o22oo2211oo21o.
.o221222211111o.
..o1221111111o..
.oo221oooo11soo.
o2221o3443o1111o
o2211o4433o111so
.oo11oo33o11soo.
..o1111oo111so..
.o111111111111o.
.o11oo1111oo1so.
..oo..o1so..oo..
......oooo......
................""",
    "twin_blades": """
................
ooo..........ooo
o32o........o22o
o332o......o221o
.o332o....o221o.
..o332o..o221o..
...o332oo221o...
....o33o221o....
.....oo221o.....
.....o221oo.....
..o.o221o3o.o...
..oo221oo33oo...
...oo1o..o3oo...
..o2ooo.ooo3o...
.o2o........o3o.
.oo..........oo.""",
    "hammer_head": """
................
.....oooooo.....
...oo222222oo...
..o4oo1111oo4o..
.o44o233332o44o.
.o4oo344443oo4o.
.o43o344443o34o.
.o33o344443o33o.
.o33o344443o33o.
.o3so344443os3o.
.o3so133331os3o.
..osoo1111ooso..
...oossssssoo...
.....oossoo.....
......o11o......
.......oo.......""",
    "band": """
................
................
.....oooooo.....
...oo222222oo...
..o2233443322o..
.o213o4444o312o.
.o21oo3443oo12o.
.o12oooooooo21o.
.o121oooooo121o.
.o112222222211o.
..o1131441311o..
..os11311311so..
...ooss11ssoo...
.....oooooo.....
................
................""",
    "shaft": """
..............oo
.............o2o
............o33o
...........o21o.
..........o11o..
.........o11o...
........o34o....
.......o11o.....
......o11o......
.....o11o.......
....o34o........
...o11o.........
..o11o..........
.o33o...........
o3so............
oo..............""",
}


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def palette(outline, body, light, accent, bright, shadow):
    return {"o": rgb(outline), "1": rgb(body), "2": rgb(light), "3": rgb(accent), "4": rgb(bright), "s": rgb(shadow), "0": rgb(outline)}


# what the monsters leave, and the colours the parts share with their weapon
MOSSY = palette("#1d241c", "#6f7a68", "#a7b09b", "#4f8a3a", "#9be36a", "#474f42")
EMBER = palette("#1c1210", "#4a3b38", "#7d6660", "#d4551f", "#ffc04d", "#2c2220")
MAUSOLEUM = palette("#1f1430", "#6b4a94", "#b594dd", "#d65fae", "#ffc2ee", "#47306a")
THUNDER = palette("#14222c", "#3f6f8c", "#cdf4ff", "#57c8ea", "#f4feff", "#2a4b63")
SUN = palette("#2a1408", "#a3521c", "#ffd36b", "#e87722", "#fff1b0", "#70320f")
UMBRAL = palette("#120a10", "#37282f", "#77606a", "#b31637", "#ff5a72", "#22171d")
OCEAN = palette("#0c1c2c", "#1f5f86", "#8fe6e8", "#2fb4c4", "#e6ffff", "#143f5c")
TRIDENT = palette("#0b1a2e", "#1d3a6e", "#7fe0d8", "#c8963c", "#d8fbff", "#13254a")
STORM = palette("#150f26", "#46406a", "#b9a8f2", "#8a4fe0", "#f0e4ff", "#2a2544")
BLOOD = palette("#22060c", "#8c1a30", "#e8c9bd", "#d42440", "#ffb0b8", "#560f1f")
BONE = palette("#24100f", "#b9a08f", "#efe0d0", "#d42440", "#ff8090", "#7d6458")
VERDANT = palette("#0f2214", "#2f7d43", "#7fd07a", "#35c98b", "#d8ffe8", "#1c4a2a")
VERDANT_GOLD = palette("#241704", "#b8862f", "#f2cf68", "#2fbf83", "#d8ffe8", "#744f18")
PRISM = palette("#1c1033", "#5a3d8c", "#c9a6f5", "#e07fd0", "#fff0ff", "#3a2563")
PRISM_GOLD = palette("#241606", "#a87a34", "#efcf78", "#c78bf0", "#fbe6ff", "#6b4a1a")
SAND = palette("#2b1c10", "#9c7a4e", "#e6cf9d", "#d99a2b", "#fff0b8", "#64492b")
SAND_KING = palette("#2a1b0c", "#8f8674", "#d9cfb6", "#e2a52f", "#fff0b0", "#5d5444")
SENTINEL = palette("#221a12", "#7d6a4c", "#c0a873", "#c0682c", "#ffb25e", "#4d3f2c")
WARDEN = palette("#211d1a", "#7a746c", "#b9b0a2", "#e08a22", "#ffd27a", "#4a4640")
MIST = palette("#5c3524", "#c08a6c", "#f0cdb2", "#e08a2c", "#fff3d0", "#8f5a40")
MIST_BOW = palette("#231c1a", "#6f6963", "#aaa39a", "#d9781f", "#ffd873", "#46403c")
HEARTWOOD = palette("#2c2a26", "#a0a69c", "#dfe2d8", "#6b4fb0", "#b79aff", "#6f7168")
ASH = palette("#17151a", "#4a4450", "#8a8490", "#36b8b0", "#c8fff4", "#2b2730")
ROYAL = palette("#14131a", "#4c4b58", "#9c9bb0", "#3fb8d8", "#d6fbff", "#2b2a34")
KING_AXE = palette("#1b1210", "#8b8a90", "#cfd0d6", "#7a45d6", "#d9b8ff", "#5c3b26")
KING_HAFT = palette("#1b1210", "#6b452c", "#9c6c46", "#6a3fc0", "#7ff0dc", "#442a1b")
GOLD = palette("#2a1a08", "#b78a32", "#f1d479", "#57c8ea", "#f4feff", "#77551c")

# name: (shape, palette, stack, Japanese name, Japanese lore, English name, English lore)
ITEMS = {
    "mossy_shard": ("shard", MOSSY, "苔むした石片", "苔むした遺跡の兵士と射手が落とす。緑王の鞭ひもの材料",
                    "Mossy Shard", "Left by the soldiers and archers of the Mossy Ruins. For the verdant lash"),
    "mossy_core": ("core", MOSSY, "苔石の動力核", "苔むした遺跡のゴーレムと侍祭が落とす。緑王の柄の材料",
                   "Mossy Core", "Left by the golems and acolytes of the Mossy Ruins. For the verdant grip"),
    "citadel_crest": ("crest", MOSSY, "城塞の王の紋章", "城塞の王を倒すと宝箱に入っている。緑王の冠飾りの材料",
                      "Citadel Crest", "Found in the chest after the Citadel King falls. For the verdant crown"),
    "ember_iron": ("shard", EMBER, "熾火の灰鉄", "熾火の砦の兵士と射手が落とす。陽鉄の刃の材料",
                   "Ember Iron", "Left by the soldiers and archers of the Ember Fortress. For the sun blade"),
    "ember_core": ("core", EMBER, "熾火の炉心", "熾火の砦のゴーレムと侍祭が落とす。陽鉄の柄の材料",
                   "Ember Core", "Left by the golems and acolytes of the Ember Fortress. For the sun hilt"),
    "forge_spark": ("spark", EMBER, "鍛冶王の火種", "熾火の鍛冶王を倒すと宝箱に入っている。陽鉄の鍔の材料",
                    "Forge Spark", "Found in the chest after the Forge King falls. For the sun guard"),
    "mausoleum_shard": ("shard", MAUSOLEUM, "霊廟の晶片", "晶石の霊廟の兵士と射手が落とす。大晶の頭の材料",
                        "Mausoleum Shard", "Left by the soldiers and archers of the Crystal Mausoleum. For the hammer head"),
    "mausoleum_soul": ("core", MAUSOLEUM, "霊廟の魂晶", "晶石の霊廟のゴーレムと侍祭が落とす。大晶の柄の材料",
                       "Mausoleum Soul", "Left by the golems and acolytes of the Crystal Mausoleum. For the hammer handle"),
    "colossus_heart": ("heart", MAUSOLEUM, "巨像の心晶", "霊廟の晶石巨像を倒すと宝箱に入っている。大晶の帯の材料",
                       "Colossus Heart", "Found in the chest after the Crystal Colossus falls. For the hammer band"),
    "thunder_blade": ("sword_blade", THUNDER, "雷晶の刃", "雷晶の剣のパーツ。鍔・柄と縦に並べて完成",
                      "Thunder Blade", "A part of the Thunder Sword. Put it above the guard and the hilt"),
    "thunder_guard": ("guard", GOLD, "雷晶の鍔", "雷晶の剣のパーツ。刃と柄の間に置く",
                      "Thunder Guard", "A part of the Thunder Sword. Goes between blade and hilt"),
    "thunder_hilt": ("hilt", GOLD, "雷晶の柄", "雷晶の剣のパーツ。刃・鍔の下に置く",
                     "Thunder Hilt", "A part of the Thunder Sword. Goes below blade and guard"),
    "sun_blade": ("great_blade", SUN, "陽鉄の刃", "陽鉄の大剣のパーツ。鍔・柄と縦に並べて完成",
                  "Sun Blade", "A part of the Sun Greatsword. Put it above the guard and the hilt"),
    "sun_guard": ("guard", SUN, "陽鉄の鍔", "陽鉄の大剣のパーツ。刃と柄の間に置く",
                  "Sun Guard", "A part of the Sun Greatsword. Goes between blade and hilt"),
    "sun_hilt": ("hilt", SUN, "陽鉄の柄", "陽鉄の大剣のパーツ。刃・鍔の下に置く",
                 "Sun Hilt", "A part of the Sun Greatsword. Goes below blade and guard"),
    "umbral_blade": ("scythe_blade", UMBRAL, "冥晶の鎌刃", "冥晶の大鎌のパーツ。継ぎ手・長柄と縦に並べて完成",
                     "Umbral Scythe Blade", "A part of the Umbral Scythe. Put it above the joint and the shaft"),
    "umbral_joint": ("joint", UMBRAL, "冥晶の継ぎ手", "冥晶の大鎌のパーツ。鎌刃と長柄の間に置く",
                     "Umbral Joint", "A part of the Umbral Scythe. Goes between blade and shaft"),
    "umbral_shaft": ("shaft", UMBRAL, "冥晶の長柄", "冥晶の大鎌のパーツ。鎌刃・継ぎ手の下に置く",
                     "Umbral Shaft", "A part of the Umbral Scythe. Goes below blade and joint"),
    "ocean_scale": ("scale", OCEAN, "大海の鱗片", "大海の雫の兵士と射手が落とす。三叉の穂先の材料",
                    "Ocean Scale", "Left by the soldiers and archers of the Ocean Droplet. For the trident's prongs"),
    "tide_core": ("core", OCEAN, "潮の核", "大海の雫のゴーレムと侍祭が落とす。三叉槍の長柄の材料",
                  "Tide Core", "Left by the golems and acolytes of the Ocean Droplet. For the trident's shaft"),
    "leviathan_pearl": ("pearl", OCEAN, "海竜の宝珠", "大海のリヴァイアサンを倒すと宝箱に入っている。三叉槍の口金の材料",
                        "Leviathan Pearl", "Found in the chest after the Leviathan falls. For the trident's collar"),
    "trident_prongs": ("prongs", TRIDENT, "三叉の穂先", "ポセイドンの三叉槍のパーツ。口金・長柄と縦に並べて完成",
                       "Trident Prongs", "A part of Poseidon's Trident. Put them above the collar and the shaft"),
    "trident_collar": ("guard", TRIDENT, "三叉槍の口金", "ポセイドンの三叉槍のパーツ。穂先と長柄の間に置く",
                       "Trident Collar", "A part of Poseidon's Trident. Goes between prongs and shaft"),
    "trident_shaft": ("shaft", TRIDENT, "三叉槍の長柄", "ポセイドンの三叉槍のパーツ。穂先・口金の下に置く",
                      "Trident Shaft", "A part of Poseidon's Trident. Goes below prongs and collar"),
    "storm_shard": ("shard", STORM, "紫電の晶片", "紫電の一閃の兵士と射手が落とす。雷晶の刃の材料",
                    "Storm Shard", "Left by the soldiers and archers of the Violet Flash. For the thunder blade"),
    "storm_core": ("core", STORM, "紫電の雷核", "紫電の一閃のゴーレムと侍祭が落とす。雷晶の柄の材料",
                   "Storm Core", "Left by the golems and acolytes of the Violet Flash. For the thunder hilt"),
    "storm_crest": ("crest", STORM, "騎士王の雷紋", "紫電の騎士王を倒すと宝箱に入っている。雷晶の鍔の材料",
                    "Storm Crest", "Found in the chest after the Lord of the Storm falls. For the thunder guard"),
    "blood_shard": ("shard", BLOOD, "血晶の欠片", "血晶の魂の兵士と射手が落とす。冥晶の鎌刃の材料",
                    "Crimson Shard", "Left by the soldiers and archers of the Crimson Soul. For the umbral scythe blade"),
    "blood_core": ("core", BLOOD, "血晶の脈核", "血晶の魂のゴーレムと侍祭が落とす。冥晶の長柄の材料",
                   "Crimson Core", "Left by the golems and acolytes of the Crimson Soul. For the umbral shaft"),
    "reaper_skull": ("skull", BONE, "死神の髑髏", "血晶の死神を倒すと宝箱に入っている。冥晶の継ぎ手の材料",
                     "Reaper's Skull", "Found in the chest after the Crimson Reaper falls. For the umbral joint"),
    "verdant_lash": ("lash", VERDANT, "緑王の鞭ひも", "緑王の鞭のパーツ。冠飾り・柄と縦に並べて完成",
                     "Verdant Lash", "A part of the Whip of the Verdant King. Put it above the crown and the grip"),
    "verdant_crown": ("crown", VERDANT_GOLD, "緑王の冠飾り", "緑王の鞭のパーツ。鞭ひもと柄の間に置く",
                      "Verdant Crown", "A part of the Whip of the Verdant King. Goes between lash and grip"),
    "verdant_grip": ("hilt", VERDANT_GOLD, "緑王の柄", "緑王の鞭のパーツ。鞭ひも・冠飾りの下に置く",
                     "Verdant Grip", "A part of the Whip of the Verdant King. Goes below lash and crown"),
    "prism_head": ("hammer_head", PRISM, "大晶の頭", "大晶の金槌のパーツ。帯・柄と縦に並べて完成",
                   "Prism Hammer Head", "A part of the Great Prism Hammer. Put it above the band and the handle"),
    "prism_band": ("band", PRISM_GOLD, "大晶の帯", "大晶の金槌のパーツ。頭と柄の間に置く",
                   "Prism Hammer Band", "A part of the Great Prism Hammer. Goes between head and handle"),
    "prism_handle": ("shaft", PRISM_GOLD, "大晶の柄", "大晶の金槌のパーツ。頭・帯の下に置く",
                     "Prism Hammer Handle", "A part of the Great Prism Hammer. Goes below head and band"),
    # from the Forgotten Ruins (gen_forgotten_ruins.py says who leaves them)
    "tomb_steel": ("shard", SAND, "王墓の鋼片", "砂塵の王墓の墓守の戦士と砂の射手が落とす。砂王の双刃の材料",
                   "Tomb Steel", "Left by the warriors and archers of the Buried Dunes. For the sand king's blades"),
    "sentinel_gear": ("gear", SENTINEL, "番兵の歯車", "苔むした都の石の番兵と石弓の番兵が落とす。砂王の双柄と霧の弓身の材料",
                      "Sentinel Gear", "Left by the sentinels and arbalists of the Forgotten City. For the sand king's hilts and the limbs of the mist longbow"),
    "warden_core": ("core", WARDEN, "大番人の核", "大遺跡の遺跡の大番人が必ず落とす。砂王の鍔と渦の宝玉の材料",
                    "Colossus Core", "Always left by the Ruin Colossus of the great ruins. For the sand king's guards and the orb of the mist longbow"),
    "sand_blades": ("twin_blades", SAND_KING, "砂王の双刃", "砂王の双剣のパーツ。鍔・双柄と縦に並べて完成",
                    "Sand King's Blades", "A part of the Sand King's Twin Blades. Put them above the guards and the hilts"),
    "sand_guards": ("guard", SAND_KING, "砂王の鍔", "砂王の双剣のパーツ。双刃と双柄の間に置く",
                    "Sand King's Guards", "A part of the Sand King's Twin Blades. Go between blades and hilts"),
    "sand_hilts": ("hilt", SAND_KING, "砂王の双柄", "砂王の双剣のパーツ。双刃・鍔の下に置く",
                   "Sand King's Hilts", "A part of the Sand King's Twin Blades. Go below blades and guards"),
    "mist_thread": ("thread", MIST, "霧の糸", "静寂の霧森の霧の狩人と霧の術師が落とす。霧の弦と渦の宝玉の材料",
                    "Mist Thread", "Left by the stalkers and callers of the Silent Mistwood. For the string and the orb of the mist longbow"),
    "mist_string": ("bow_string", MIST, "霧の弦", "霧の長弓のパーツ。渦の宝玉・霧の弓身と縦に並べて完成",
                    "Mist String", "A part of the Mist Longbow. Put it above the orb and the limbs"),
    "mist_pearl": ("pearl", MIST, "渦の宝玉", "霧の長弓のパーツ。霧の弦と霧の弓身の間に置く",
                 "Swirling Orb", "A part of the Mist Longbow. Goes between string and limbs"),
    "mist_limbs": ("bow_limbs", MIST_BOW, "霧の弓身", "霧の長弓のパーツ。霧の弦・渦の宝玉の下に置く",
                   "Mist Limbs", "A part of the Mist Longbow. Go below string and orb"),
    # from the Abyssal Kingdom (gen_abyss_realm.py says who leaves them)
    "pale_heartwood": ("heartwood", HEARTWOOD, "白枯れの芯", "白枯れの森の枯れ木の亡者が落とす。枯王の長柄の材料",
                       "Pale Heartwood", "Left by the withered walkers of the Pale Thicket. For the haft of the withered king's axe"),
    "ash_ember": ("ember", ASH, "灰の残り火", "灰の荒野の灰をまとう屍が落とす。枯王の斧頭の材料",
                  "Ash Ember", "Left by the revenants of the Ashen Waste. For the head of the withered king's axe"),
    "royal_crest": ("crest", ROYAL, "近衛の紋章", "王城の深淵の近衛騎士が必ず落とす。枯王の渦の材料",
                    "Royal Guard's Crest", "Always left by the royal guards of the castle. For the vortex of the withered king's axe"),
    "king_axe_head": ("axe_head", KING_AXE, "枯王の斧頭", "枯王の大斧のパーツ。渦・長柄と縦に並べて完成",
                      "Withered King's Axe Head", "A part of the Withered King's Axe. Put it above the vortex and the haft"),
    "king_axe_vortex": ("vortex", KING_AXE, "枯王の渦", "枯王の大斧のパーツ。斧頭と長柄の間に置く",
                        "Withered King's Vortex", "A part of the Withered King's Axe. Goes between head and haft"),
    "king_axe_haft": ("shaft", KING_HAFT, "枯王の長柄", "枯王の大斧のパーツ。斧頭・渦の下に置く",
                      "Withered King's Haft", "A part of the Withered King's Axe. Goes below head and vortex"),
}


def draw(shape, colours):
    rows = SHAPES[shape].strip("\n").split("\n")
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (shape, [len(r) for r in rows])
    img = Image.new("RGBA", (16, 16))
    img.putdata([colours.get(c, (0, 0, 0, 0)) for row in rows for c in row])
    return img


def item_model(name, parent="item/generated"):
    write(f"{ASSETS}/models/item/{name}.json", {"parent": mc(parent), "textures": {"layer0": mod(f"item/{name}")}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": mod(f"item/{name}")}})


for name, (shape, colours, *_) in ITEMS.items():
    item_model(name)
    if name not in DELIVERED:
        draw(shape, colours).save(os.path.join(TEX, f"{name}.png"))

# ------------------------------------------------------------------ the keys to one theme: the plain key and a sign of it
# theme: (sign, colour of the key's picture, Japanese name of the theme, English name)
KEYS = {"ruins": ("cobblestone", (0.55, 1.1, 0.6), "苔むした遺跡", "Mossy Ruins"),
        "crystal": ("amethyst_shard", (1.0, 0.65, 1.35), "晶石の霊廟", "Crystal Mausoleum"),
        "ember": ("coal", (1.35, 0.7, 0.35), "熾火の砦", "Ember Fortress"),
        "ocean": ("lapis_lazuli", (0.45, 0.95, 1.4), "大海の雫", "Ocean Droplet"),
        "storm": ("copper_ingot", (0.95, 0.75, 1.6), "紫電の一閃", "Violet Flash"),
        "blood": ("redstone", (1.5, 0.35, 0.45), "血晶の魂", "Crimson Soul")}
KEY_NAMES = {"ruins": ("遺跡の迷宮の鍵", "Ruins Dungeon Key"), "crystal": ("霊廟の迷宮の鍵", "Mausoleum Dungeon Key"),
             "ember": ("砦の迷宮の鍵", "Fortress Dungeon Key"), "ocean": ("大海の迷宮の鍵", "Ocean Dungeon Key"),
             "storm": ("紫電の迷宮の鍵", "Storm Dungeon Key"),
             "blood": ("血晶の迷宮の鍵", "Crimson Dungeon Key")}
plain = Image.open(os.path.join(TEX, "dungeon_key.png")).convert("RGBA")
for theme, (sign, tint, _, _) in KEYS.items():
    name = f"{theme}_dungeon_key"
    item_model(name, "item/handheld")
    if name not in DELIVERED:
        img = plain.copy()
        img.putdata([tuple(min(255, round(sum(p[:3]) / 3 * f)) for f in tint) + (p[3],) for p in plain.getdata()])
        img.save(os.path.join(TEX, f"{name}.png"))
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shapeless"), "category": "equipment",
          "ingredients": [mod("dungeon_key"), mc(sign)], "result": {"id": mod(name)}})


# ------------------------------------------------------------------ parts: material and ore in a crafting table
def part(name, pattern, key):
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": pattern,
          "key": key, "result": {"id": mod(name)}})


# weapon: (ore, shards, cores, crest, blade, guard, hilt)
WEAPONS = {
    "thunder_sword": ("thunder_crystal", "storm_shard", "storm_core", "storm_crest", "thunder_blade", "thunder_guard", "thunder_hilt"),
    "sun_greatsword": ("sun_iron", "ember_iron", "ember_core", "forge_spark", "sun_blade", "sun_guard", "sun_hilt"),
    "umbral_scythe": ("umbral_crystal", "blood_shard", "blood_core", "reaper_skull", "umbral_blade", "umbral_joint", "umbral_shaft"),
    # no ore of its own: the dungeon has none, and diamonds are easy to come by
    "poseidon_trident": (mc("diamond"), "ocean_scale", "tide_core", "leviathan_pearl", "trident_prongs", "trident_collar", "trident_shaft"),
    "verdant_whip": (mc("emerald"), "mossy_shard", "mossy_core", "citadel_crest", "verdant_lash", "verdant_crown", "verdant_grip"),
    "prism_hammer": (mc("amethyst_block"), "mausoleum_shard", "mausoleum_soul", "colossus_heart", "prism_head", "prism_band", "prism_handle"),
    "sand_king_twinblades": ("sun_iron", "tomb_steel", "sentinel_gear", "warden_core", "sand_blades", "sand_guards", "sand_hilts"),
    "mist_longbow": ("sun_iron", "mist_thread", "sentinel_gear", "warden_core", "mist_string", "mist_pearl", "mist_limbs"),
    "withered_king_axe": ("umbral_crystal", "ash_ember", "pale_heartwood", "royal_crest", "king_axe_head", "king_axe_vortex", "king_axe_haft"),
}
for ore, shard, core, crest, blade, guard, hilt in WEAPONS.values():
    ore = ore if ":" in ore else mod(ore)
    part(blade, ["SSS", "SOS", "SSS"], {"S": mod(shard), "O": ore})
    if blade == "mist_string":  # made of the same as the twin blades, so not in the same pattern
        part(guard, ["TBT", "OBO"], {"O": ore, "B": mod(crest), "T": mod(shard)})
        part(hilt, ["CS", "CC", "CS"], {"C": mod(core), "S": mc("stick")})
        continue
    part(guard, ["OBO", "OBO"], {"O": ore, "B": mod(crest)})
    part(hilt, ["CSC", "CSC"], {"C": mod(core), "S": mc("stick")})


# ------------------------------------------------------------------ what the monsters leave
def pool(item, count=1, chance=None):
    entry = {"type": mc("item"), "name": mod(item)}
    if count > 1:
        entry["functions"] = [{"function": mc("set_count"), "count": count, "add": False}]
    result = {"rolls": 1, "bonus_rolls": 0.0, "entries": [entry]}
    if chance is not None:
        result["conditions"] = [{"condition": mc("random_chance"), "chance": chance}]
    return result


def drops(monster, *pools):
    write(f"{DATA}/loot_table/entities/{monster}.json", {"type": mc("entity"), "random_sequence": mod(f"entities/{monster}"), "pools": list(pools)})


# theme of the monsters' names: (soldier, archer, golem, acolyte, guardian), (shard, core)
MONSTERS = {
    "ruins": (("ruin_soldier", "ruin_archer", "ruin_golem", "ruin_acolyte", "ruin_seraph"), ("mossy_shard", "mossy_core")),
    "ember": (("ember_soldier", "ember_archer", "ember_golem", "ember_acolyte", "ember_siege_beast"), ("ember_iron", "ember_core")),
    "crystal": (("crystal_soldier", "crystal_archer", "crystal_golem", "crystal_mausoleum_acolyte", "crystal_mausoleum_seraph"),
                ("mausoleum_shard", "mausoleum_soul")),
    "ocean": (("ocean_soldier", "ocean_archer", "ocean_golem", "ocean_acolyte", "ocean_seraph"), ("ocean_scale", "tide_core")),
    "storm": (("storm_soldier", "storm_archer", "storm_golem", "storm_acolyte", "storm_seraph"), ("storm_shard", "storm_core")),
    "blood": (("blood_soldier", "blood_archer", "blood_golem", "blood_acolyte", "blood_seraph"), ("blood_shard", "blood_core")),
}
for (soldier, archer, golem, acolyte, guardian), (shard, core) in MONSTERS.values():
    drops(soldier, pool(shard, chance=0.4))
    drops(archer, pool(shard, chance=0.4))
    drops(golem, pool(core, chance=0.5))
    drops(acolyte, pool(core, chance=0.5))
    drops(guardian, pool(shard, 3), pool(core, 2))

# ------------------------------------------------------------------ names
for lang, offset in (("ja_jp", 0), ("en_us", 2)):
    names = {}
    for name, entry in ITEMS.items():
        names[f"item.{MOD}.{name}"] = entry[2 + offset]
        names[f"item.{MOD}.{name}.lore"] = entry[3 + offset]
    for theme, (_, _, ja, en) in KEYS.items():
        names[f"item.{MOD}.{theme}_dungeon_key"] = KEY_NAMES[theme][offset // 2]
        names[f"item.{MOD}.{theme}_dungeon_key.lore"] = (f"封印の祭壇で使うと、{ja}の迷宮が開く" if lang == "ja_jp"
                                                        else f"At a sealed altar it opens a dungeon of the {en}")
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **names})
