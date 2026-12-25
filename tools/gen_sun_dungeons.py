#!/usr/bin/env python3
"""The sunlit dungeons: the look of a sunlit key, the three treasures of their masters, what is in their chests, and the names.
Run after gen_dungeon.py and gen_sun.py: it writes on from the chests and the item definition of the key."""
import json
import math
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "delversrealm")
DATA = os.path.join(ROOT, "data", "delversrealm")
ITEM = os.path.join(ASSETS, "textures", "item")


def read(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


def mod(name):
    return f"delversrealm:{name}"


def mc(name):
    return f"minecraft:{name}"


# ------------------------------------------------------------------ pictures
COLOURS = {".": (0, 0, 0, 0), "k": (74, 34, 8, 255), "b": (138, 90, 28, 255), "g": (208, 142, 40, 255), "G": (240, 190, 78, 255),
           "o": (232, 122, 20, 255), "y": (255, 196, 48, 255), "Y": (255, 232, 128, 255), "W": (255, 253, 232, 255),
           "t": (38, 84, 84, 255), "T": (92, 164, 156, 255), "c": (186, 228, 214, 255), "r": (150, 38, 24, 255), "R": (222, 86, 52, 255)}
ART = {
    # the clock tower: a sun that burns in a ring of teeth
    "sun_core": [
        "......kkkk......",
        "..kk.kGGGgk.kk..",
        ".kGgkgggggbkGgk.",
        ".kggggkkkkggggk.",
        "..kgkkoyyokkgk..",
        ".kggkoyYYyokgbk.",
        "kGgkoyYWWYyokgbk",
        "kGgkyYWWWWYykgbk",
        "kggkyYWWWWYykgbk",
        "kggkoyYWWYyokbbk",
        ".kggkoyYYyokgbk.",
        "..kgkkoyyokkgk..",
        ".kgggbkkkkbgggk.",
        ".kGgkbbbbbbkGbk.",
        "..kk.kbbbbk.kk..",
        "......kkkk......"],
    # the trial corridor: the sun between the wings of a crown
    "sun_crown": [
        ".......oo.......",
        ".....oyYYyo.....",
        "....oyYWWYyo....",
        "....yYWWWWYy....",
        "k...yYWWWWYy...k",
        "Gk..oyYWWYyo..kG",
        "gGk..oyYYyo..kGg",
        "kgGk.kGyyGk.kGgk",
        "kGgGkkGggGkkGgGk",
        ".kGgGGGggGGGgGk.",
        ".kGgggggggggggk.",
        ".kgrRgtTTtgrRgk.",
        ".kgrrgtTTtgrrgk.",
        ".kbgggggggggbbk.",
        "..kkkkkkkkkkkk..",
        "................"],
    # the mist corridor: a pale disc with the last of the mist around it
    "sun_disc": [
        ".......Y........",
        "..Y....y....Y...",
        "...y..kkkk.y....",
        "....kkYYYYkk....",
        "...kYYyyyyYGk...",
        "...kYyWWWWyGk...",
        "..kYyWWYYWWygk..",
        "YykYyWYYYYWygkyY",
        "..kYyWYYYYWygk..",
        "..cYyWWYYWWygkc.",
        ".cTcGyWWWWygkcTc",
        "..cTcGyyyygkcTc.",
        "tc.cTccggkkcTc.c",
        ".tcccTTcccccTcct",
        "...ttcccTTTcct..",
        "......tttttt...."],
}
for name, rows in ART.items():
    assert len(rows) == 16 and all(len(row) == 16 for row in rows), (name, [len(row) for row in rows])
    image = Image.new("RGBA", (16, 16))
    image.putdata([COLOURS[c] for row in rows for c in row])
    image.save(f"{ITEM}/{name}.png")
    write(f"{ASSETS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": mod(f"item/{name}")}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": mc("model"), "model": mod(f"item/{name}")}})

# the key, all of bright gold, with light around its head
key = Image.open(f"{ITEM}/forgotten_dungeon_key.png").convert("RGBA")
shades = [COLOURS[c] for c in "kgyYW"]
lit = Image.new("RGBA", key.size)
taken = {(x, y) for x in range(16) for y in range(16) if key.getpixel((x, y))[3]}
bright = {at: sum(key.getpixel(at)[:3]) / 765 for at in taken}
low, high = min(bright.values()), max(bright.values())
for at in taken:
    t = (bright[at] - low) / (high - low) * (len(shades) - 1)
    i = min(int(t), len(shades) - 2)
    lit.putpixel(at, tuple(round(a + (b - a) * (t - i)) for a, b in zip(shades[i], shades[i + 1])))
head = [at for at in taken if at[0] - at[1] > 6] or list(taken)
hx, hy = sum(x for x, _ in head) / len(head), sum(y for _, y in head) / len(head)
for turn in range(8):
    for away in (4.0, 5.0):
        x, y = round(hx + math.cos(turn * math.pi / 4) * away), round(hy + math.sin(turn * math.pi / 4) * away)
        if 0 <= x < 16 and 0 <= y < 16 and (x, y) not in taken:
            lit.putpixel((x, y), COLOURS["Y" if away < 5 else "y"])
lit.save(f"{ITEM}/sunlit_forgotten_dungeon_key.png")
write(f"{ASSETS}/models/item/sunlit_forgotten_dungeon_key.json", {"parent": mc("item/handheld"), "textures": {"layer0": mod("item/sunlit_forgotten_dungeon_key")}})
write(f"{ASSETS}/items/forgotten_dungeon_key.json", {"model": {"type": mc("condition"), "property": mc("has_component"), "component": mod("sunlit"),
      "on_true": {"type": mc("model"), "model": mod("item/sunlit_forgotten_dungeon_key")},
      "on_false": {"type": mc("model"), "model": mod("item/forgotten_dungeon_key")}}})

# ------------------------------------------------------------------ chests
TREASURES = {"clocktower": "sun_core", "tomb": "sun_crown", "mist": "sun_disc"}
for theme, treasure in TREASURES.items():
    table = read(f"{DATA}/loot_table/chests/dungeon_reward_{theme}.json")
    table["random_sequence"] = mod(f"chests/dungeon_reward_{theme}_sunlit")
    table["pools"] += [
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": mc("item"), "name": mod(treasure)}]},
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": mc("item"), "name": mod("sun_shard"), "functions": [
            {"function": mc("set_count"), "count": {"type": mc("uniform"), "min": 5, "max": 8}, "add": False}]}]}]
    write(f"{DATA}/loot_table/chests/dungeon_reward_{theme}_sunlit.json", table)

# ------------------------------------------------------------------ names
TEXT = {
    "item.delversrealm.sunlit_forgotten_dungeon_key": ("陽光の鍵", "Sunlit Key"),
    "item.delversrealm.sunlit_forgotten_dungeon_key.lore": ("忘却の迷宮3つの、陽光の姿を開く。制するまで何度でも使える", "Opens the sunlit form of each Forgotten dungeon, until it is conquered"),
    "item.delversrealm.sunlit_forgotten_dungeon_key.conquered": ("陽光の鍵が「%1$s」の制覇を刻んだ。残り%2$sつ", "The Sunlit Key remembers %1$s. %2$s to go"),
    "item.delversrealm.sunlit_forgotten_dungeon_key.spent": ("3つの迷宮をすべて制した。陽光の鍵は光になって消えた", "All three are conquered. The Sunlit Key turns to light"),
    "item.delversrealm.sun_core": ("時の陽核", "Sun Core of Hours"),
    "item.delversrealm.sun_core.lore": ("陽光の時計塔の宝。深淵の鍵の材料", "From the sunlit Clocktower. Part of the Abyss Key"),
    "item.delversrealm.sun_crown": ("王の陽冠", "Sun Crown of the King"),
    "item.delversrealm.sun_crown.lore": ("陽光の試練回廊の宝。深淵の鍵の材料", "From the sunlit Trial Corridor. Part of the Abyss Key"),
    "item.delversrealm.sun_disc": ("霧の日輪", "Sun Disc of the Mist"),
    "item.delversrealm.sun_disc.lore": ("陽光の霧幻の回廊の宝。深淵の鍵の材料", "From the sunlit Mist Corridor. Part of the Abyss Key"),
    "block.delversrealm.dungeon_altar.opening_sunlit": ("陽光に照らされ、より険しい迷宮が目を覚ます…", "In the light of the sun, a harsher dungeon awakens..."),
    "block.delversrealm.dungeon_altar.already_conquered": ("この鍵では、もう制した迷宮だ。ほかの地域の祭壇へ行こう", "This key has conquered this one. Try the altars of other regions"),
    "dungeon.delversrealm.sunlit": ("陽光の%s", "Sunlit %s"),
    "dungeon.delversrealm.subtitle.sunlit": ("陽光を取り戻した主を倒せ", "Defeat the master the sun has returned to"),
    "dungeon.delversrealm.sunflare": ("光がはじける！ 主のそばの輪の中か、柱の陰へ！", "The light will burst! Get into the ring beside it, or behind a pillar!"),
    "sun_altar.delversrealm.place": ("砂王か霧の武具か、忘却の鍵", "Gear or dungeon key"),
    "item.delversrealm.sun_shard.lore": ("忘却の迷宮の宝。陽光の祭台で、砂王と霧の武具や忘却の迷宮の鍵に注ぐ",
                                         "From the Forgotten dungeons. Pour it into Sand King and Mist gear, or a Forgotten Dungeon Key, on a Sun Altar"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    names = read(f"{ASSETS}/lang/{lang}.json")
    names.update({name: value[i] for name, value in TEXT.items()})
    write(f"{ASSETS}/lang/{lang}.json", names)
print("sunlit dungeon data written")
