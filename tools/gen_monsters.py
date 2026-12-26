#!/usr/bin/env python3
"""Generates the names and spawn egg pictures of the monsters of the dungeons. Their models are imported by
tools/import_bbmodel.py from models/monsters/, and what they do is in com.delversrealm.enemy.

    python3 tools/gen_monsters.py
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources")
MOD = "delversrealm"
ASSETS = f"assets/{MOD}"


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


# name, Japanese, English, egg colour, spot colour
MONSTERS = [("ruin_soldier", "苔石の兵士", "Mossstone Soldier", "#5a6b3a", "#c9b46a"),
            ("ruin_archer", "苔石の射手", "Mossstone Archer", "#33491f", "#5fe08f"),
            ("ruin_golem", "苔石のゴーレム", "Mossstone Golem", "#6d6f66", "#e8a63a"),
            ("ruin_acolyte", "遺跡の侍祭", "Ruin Acolyte", "#2f4a45", "#66dca8"),
            ("ruin_seraph", "遺跡の守護天使", "Ruin Seraph", "#4d5248", "#3fe0a0"),
            ("ruin_knight_lord", "城塞の王", "Lord of the Fortress", "#4c5358", "#d9a32e"),
            ("crystal_soldier", "晶石の兵士", "Crystal Soldier", "#4a4452", "#a06be0"),
            ("crystal_archer", "晶石の射手", "Crystal Archer", "#2c3f44", "#c48cf0"),
            ("crystal_golem", "晶石のゴーレム", "Crystal Golem", "#55515c", "#58d0e8"),
            ("crystal_mausoleum_acolyte", "霊廟の侍祭", "Mausoleum Acolyte", "#3a2a4c", "#6fb0ff"),
            ("crystal_mausoleum_seraph", "霊廟の守護天使", "Mausoleum Seraph", "#332c40", "#7fe6f0"),
            ("mausoleum_crystal_golem", "霊廟の晶石巨像", "Crystal Colossus", "#5a5560", "#8b5fd8"),
            ("ember_soldier", "熾火の兵士", "Ember Soldier", "#57504c", "#f08a1d"),
            ("ember_archer", "熾火の射手", "Ember Archer", "#2b272b", "#e8701a"),
            ("ember_golem", "熾火のゴーレム", "Ember Golem", "#6a625c", "#ffae2b"),
            ("ember_acolyte", "熾火の侍祭", "Ember Acolyte", "#47242a", "#e0a83c"),
            ("ember_siege_beast", "熾火の攻城獣", "Ember Siege Beast", "#4b4744", "#d8481c"),
            ("ember_forge_master", "熾火の鍛冶王", "Forge Master", "#3f3b39", "#ff9d1c"),
            ("ocean_soldier", "大海の兵士", "Ocean Soldier", "#465458", "#4fb8e0"),
            ("ocean_archer", "大海の射手", "Ocean Archer", "#6fb7bd", "#d2574a"),
            ("ocean_golem", "大海のゴーレム", "Ocean Golem", "#4a5552", "#d95d8a"),
            ("ocean_acolyte", "大海の侍祭", "Ocean Acolyte", "#2f3568", "#5cc9e8"),
            ("ocean_seraph", "大海の守護天使", "Ocean Seraph", "#2f6a70", "#e0704f"),
            ("ocean_leviathan", "大海のリヴァイアサン", "Ocean Leviathan", "#3c4a4e", "#46b4ec"),
            ("storm_soldier", "紫電の兵士", "Storm Soldier", "#3d3358", "#c9a6ff"),
            ("storm_archer", "紫電の射手", "Storm Archer", "#2c2444", "#f2e27a"),
            ("storm_golem", "紫電のゴーレム", "Storm Golem", "#54496e", "#e08a4c"),
            ("storm_acolyte", "紫電の侍祭", "Storm Acolyte", "#4a2f78", "#ffe98a"),
            ("storm_seraph", "紫電の守護天使", "Storm Seraph", "#3a3466", "#a86cff"),
            ("storm_swordmaster", "紫電の騎士王", "Lord of the Storm", "#231c3a", "#b47cff"),
            ("blood_soldier", "血晶の兵士", "Crimson Soldier", "#5a1f28", "#e8d5c4"),
            ("blood_archer", "血晶の射手", "Crimson Archer", "#3a121c", "#ff5468"),
            ("blood_golem", "血晶のゴーレム", "Crimson Golem", "#6a2a30", "#ff8a7a"),
            ("blood_acolyte", "血晶の侍祭", "Crimson Acolyte", "#7a1528", "#f0dcd6"),
            ("blood_seraph", "血晶の守護天使", "Crimson Seraph", "#401018", "#ff3a54"),
            ("blood_reaper", "血晶の死神", "Crimson Reaper", "#1e0a10", "#d42440"),
            ("moss_sentinel", "苔の衛兵", "Moss Sentinel", "#7d7884", "#6f8f3a"),
            ("moss_arbalist", "石弓の番兵", "Moss Arbalist", "#5a5560", "#e07a2c"),
            ("tomb_warrior", "墓守の戦士", "Tomb Warrior", "#6b6470", "#c9713f"),
            ("sand_archer", "砂の射手", "Sand Archer", "#d0b882", "#e09a2b"),
            ("mist_stalker", "霧の狩人", "Mist Stalker", "#4a4a50", "#c8c4d0"),
            ("mist_caller", "霧の術師", "Mist Caller", "#2f2b3c", "#ffcf6b"),
            ("ruin_colossus", "遺跡の大番人", "Ruin Colossus", "#7a746c", "#ffa62b"),
            ("abyss_soldier", "深淵の兵士", "Abyssal Soldier", "#33304a", "#5fd8ff"),
            ("soulfire_archer", "魂火の射手", "Soulfire Archer", "#2b2640", "#35b6e8"),
            ("abyss_knight", "深淵の重騎士", "Abyssal Knight", "#454350", "#c06a3a"),
            ("abyss_priest", "深淵の司祭", "Abyssal Priest", "#3a2a4a", "#8fe6ff"),
            ("abyss_royal_guard", "深淵の近衛騎士", "Abyssal Royal Guard", "#4c4b58", "#4cc8f4"),
            ("abyss_king", "深淵の王", "The Abyssal King", "#241f33", "#e0a838"),
            ("ash_revenant", "灰をまとう屍", "Ash Revenant", "#4a4450", "#3cc0f0"),
            ("withered_walker", "枯れ木の亡者", "Withered Walker", "#4a3a30", "#46c4f0"),
            ("mire_crawler", "沼を這うもの", "Mire Crawler", "#30263c", "#7fe0f4"),
            ("gear_footman", "歯車の衛士", "Gear Footman", "#8a6a3c", "#ffb43c"),
            ("clock_gunner", "時打ちの砲手", "Clock Gunner", "#5f5a56", "#e8962c"),
            ("winding_mender", "ぜんまいの繕い手", "Winding Mender", "#7a5a34", "#6fe08a"),
            ("cog_moth", "歯車の羽虫", "Cog Moth", "#a8803c", "#e8dcb8"),
            ("bell_warden", "鐘守", "Bell Warden", "#6e6258", "#d89a34"),
            ("clockwork_regent", "刻の番人王", "The Clockwork Regent", "#3a3f58", "#e8b04a"),
            ("tomb_blade", "王墓の刃兵", "Tomb Blade", "#c8b080", "#d9a32e"),
            ("spear_warden", "投槍の墓守", "Spear Warden", "#b08a50", "#3fc9b0"),
            ("wrap_priest", "包帯の呪術師", "Wrapped Priest", "#d8ceb0", "#8a6a3a"),
            ("tomb_scarab", "墓の甲虫", "Tomb Scarab", "#2a4f8a", "#e8c04a"),
            ("jackal_executioner", "犬面の処刑人", "Jackal Executioner", "#22222a", "#d9a32e"),
            ("trial_pharaoh", "試練の王", "The Pharaoh of Trials", "#c89a30", "#2a4f9a"),
            ("mist_dancer", "霧の剣舞者", "Mist Dancer", "#4a5a62", "#ffa63c"),
            ("lamp_archer", "灯火の射手", "Lamp Archer", "#3c4a50", "#ff9a30"),
            ("resin_weaver", "樹脂の織り手", "Resin Weaver", "#3a3f44", "#d9822b"),
            ("strayfire", "迷い火", "Strayfire", "#2f5f5a", "#ffb648"),
            ("antler_keeper", "角の大番", "Antler Keeper", "#4c5a42", "#d8a050"),
            ("piston_brute", "発条の撞き手", "Piston Brute", "#7d7884", "#4f8f80"),
            ("coffin_guard", "石棺の番人", "Coffin Guard", "#d0b882", "#c9713f"),
            ("resin_hulk", "樹脂の大甲", "Resin Hulk", "#4a4a50", "#e0782c"),
            ("mist_sovereign", "霧幻の主", "Sovereign of the Mist", "#232a33", "#ff9f40"),
            ("gaoler_king", "看守の巨王", "The Gaoler King", "#353453", "#f8d873"),
            ("judgment_archbishop", "裁きの大司教", "The Archbishop of Judgment", "#cfc6cc", "#a8691c"),
            ("light_eater", "灯喰らい", "The Eater of Lights", "#1c1626", "#ffb04a"),
            ("shade_thrall", "影の手下", "Shade Thrall", "#2a2236", "#ffcf6a"),
            ("gaol_warder", "地下牢の獄吏", "Gaol Warder", "#353453", "#8a8a9a"),
            ("gaol_arbalist", "牢番の弩兵", "Gaol Arbalist", "#353453", "#6fb0dc"),
            ("gaol_chaplain", "鍵番の教誨師", "Chaplain of the Keys", "#2a1050", "#f8d873"),
            ("gaol_brute", "鉄枷の巨漢", "Shackled Brute", "#4a4a56", "#9a4fe6"),
            ("gaol_captain", "牢番長", "Captain of the Gaol", "#24232a", "#f8d873"),
            ("glass_templar", "色硝子の聖騎士", "Glass Templar", "#cfc6cc", "#3c78e8"),
            ("prism_cantor", "彩光の歌い手", "Prism Cantor", "#cfc6cc", "#9a4fe6"),
            ("candle_deacon", "燭台の助祭", "Candle Deacon", "#cfc6cc", "#f0c83c"),
            ("rose_colossus", "薔薇窓の巨像", "Rose Window Colossus", "#8d8794", "#e8483c"),
            ("censer_canon", "吊り香炉の司祭長", "Canon of the Censer", "#3a3946", "#f0c83c"),
            ("masked_duelist", "仮面の決闘者", "Masked Duelist", "#1c1626", "#e8e0d0"),
            ("silhouette_archer", "影絵の射手", "Silhouette Archer", "#0e0c14", "#ffcf6a"),
            ("dirge_fiddler", "葬送の楽士", "Dirge Fiddler", "#24202e", "#8fe6ff"),
            ("fallen_chandelier", "墜ちた大燭台", "Fallen Chandelier", "#4a3a20", "#ffb04a"),
            ("mirror_marchioness", "黒鏡の女侯爵", "Marchioness of the Black Mirror", "#2a1a36", "#c8d8e8")]
EGG = ["................", ".....oooooo.....", "....obbbbbbo....", "...obbsbbbbbo...", "...obbbbbssbo...", "..obbbbbbssbbo..", "..obssbbbbbbbo..",
       "..obssbbbbbbbo..", "..obbbbbsbbbbo..", "..obbbbbbbbsbo..", "...obbsbbbbbo...", "...obbbbbssbo...", "....obbbbbbo....", ".....oooooo.....",
       "................", "................"]

names = {"ja_jp": {}, "en_us": {}}
for name, ja, en, base, spot in MONSTERS:
    img = Image.new("RGBA", (16, 16))
    rnd = random.Random(name)
    for y, row in enumerate(EGG):
        for x, ch in enumerate(row):
            if ch == "o": img.putpixel((x, y), tuple(v // 2 for v in rgb(base)) + (255,))
            elif ch == "s": img.putpixel((x, y), rgb(spot) + (255,))
            elif ch == "b": img.putpixel((x, y), tuple(min(255, max(0, v + rnd.choice((-8, 0, 8)))) for v in rgb(base)) + (255,))
    path = os.path.join(ROOT, ASSETS, "textures/item", f"{name}_spawn_egg.png")
    img.save(path)
    write(f"{ASSETS}/models/item/{name}_spawn_egg.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}_spawn_egg"}})
    write(f"{ASSETS}/items/{name}_spawn_egg.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}_spawn_egg"}})
    for lang, label, egg in (("ja_jp", ja, f"{ja}のスポーンエッグ"), ("en_us", en, f"{en} Spawn Egg")):
        names[lang][f"entity.{MOD}.{name}"] = label
        names[lang][f"item.{MOD}.{name}_spawn_egg"] = egg
for lang, add in names.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**json.load(open(os.path.join(ROOT, path), encoding="utf-8")), **add})
