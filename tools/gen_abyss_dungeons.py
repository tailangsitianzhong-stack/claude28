#!/usr/bin/env python3
"""The Abyss Soul and the words of the dungeons at the seal towers of the Abyssal Kingdom (Phase 17). Their key, chests and
monsters come from tools/gen_dungeon.py like those of all other dungeons.

    python3 tools/gen_abyss_dungeons.py
"""
import json, os
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/delversrealm")


def write(path, obj):
    with open(os.path.join(ASSETS, path), "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


# a flame of soul fire with a violet heart
ART = [
    "................",
    ".......o........",
    ".......oo...o...",
    "...o...obo......",
    "......obbo......",
    ".....obBbo......",
    ".....obBBbo.o...",
    "....obBWBbo.....",
    "...obBWWBBbo....",
    "...obBWvWBbo....",
    "...obBvVvBbo....",
    "...obBvVvBbo....",
    "....obBvBbo.....",
    ".....obbbo......",
    "......ooo.......",
    "................",
]
COLOURS = {".": (0, 0, 0, 0), "o": (32, 40, 92, 255), "b": (53, 92, 150, 255), "B": (111, 176, 220, 255), "W": (234, 251, 255, 255),
           "v": (154, 79, 230, 255), "V": (90, 36, 160, 255)}
assert len(ART) == 16 and all(len(row) == 16 for row in ART)
image = Image.new("RGBA", (16, 16))
image.putdata([COLOURS[c] for row in ART for c in row])
image.save(os.path.join(ASSETS, "textures/item/abyss_soul.png"))
write("models/item/abyss_soul.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "delversrealm:item/abyss_soul"}})
write("items/abyss_soul.json", {"model": {"type": "minecraft:model", "model": "delversrealm:item/abyss_soul"}})

TEXT = {
    "item.delversrealm.abyss_soul": ("深淵魂", "Abyss Soul"),
    "item.delversrealm.abyss_soul.lore": ("封印の塔の下の迷宮で見つかる、燃え続ける魂", "A soul that still burns, from the dungeons below the seal towers"),
    "item.delversrealm.abyss_dungeon_key": ("深淵の迷宮の鍵", "Abyss Dungeon Key"),
    "item.delversrealm.abyss_dungeon_key.lore": ("封印の塔のそばの「封印の祭壇」で使う。塔ごとに行き先が違う", "For the sealed altars beside seal towers. The tower decides where it leads"),
    "item.delversrealm.abyss_dungeon_key.elsewhere": ("深淵の王国の封印の塔のそばにある「封印の祭壇」で使う鍵だ", "A key for the sealed altars beside the seal towers of the Abyssal Kingdom"),
    "block.delversrealm.dungeon_altar.needs_abyss_key": ("封印されている…「深淵の迷宮の鍵」が必要だ", "Sealed... it takes an Abyss Dungeon Key"),
    "dungeon.delversrealm.subtitle.deep": ("謎を解き、最奥を目指せ", "Solve its riddles and reach the depths"),
    "dungeon.delversrealm.gaol": ("深淵の地下牢", "Abyssal Gaol"),
    "dungeon.delversrealm.guardian.gaol": ("牢番長", "Gaol Captain"),
    "dungeon.delversrealm.boss.gaol": ("看守の巨王", "Gaoler King"),
    "dungeon.delversrealm.gaoler.phase2": ("看守の巨王が膨れ上がっていく…！", "The Gaoler King grows and grows...!"),
    "dungeon.delversrealm.gaoler.phase3": ("巨王が怒り狂う！ 両手が同時に来るぞ！", "He is furious! Both hands come at once!"),
    "dungeon.delversrealm.gaoler.hands": ("壁を破ってくる手を狙え！ 鉄の仮面は硬い", "Strike the hands that break through the walls! His iron mask is hard"),
    "dungeon.delversrealm.gaoler.eyes": ("壁に目が開いた！ 細い光から離れろ！", "Eyes open in the walls! Get away from the thin light!"),
    "entity.delversrealm.gaoler_hand_right": ("看守の巨王の右手", "Right Hand of the Gaoler King"),
    "entity.delversrealm.gaoler_hand_left": ("看守の巨王の左手", "Left Hand of the Gaoler King"),
    "entity.delversrealm.gaol_eye": ("壁の目", "Eye in the Wall"),
    "entity.delversrealm.prism_shard": ("色硝子の欠片", "Splinter of Coloured Glass"),
    "entity.delversrealm.mirror_shard": ("黒鏡の欠片", "Splinter of the Black Mirror"),
    "dungeon.delversrealm.cathedral": ("彩光の大聖堂", "Cathedral of Coloured Light"),
    "dungeon.delversrealm.guardian.cathedral": ("吊り香炉の司祭長", "Canon of the Censer"),
    "dungeon.delversrealm.boss.cathedral": ("裁きの大司教", "Archbishop of Judgment"),
    "dungeon.delversrealm.archbishop.phase2": ("大司教が高台へ舞い上がった！ 示された色の床へ移れ！", "He rises to his pulpit! Step on the colour he shows!"),
    "dungeon.delversrealm.archbishop.phase3": ("再び裁きが下る！ 今度は床の色をよく見ろ！", "Judgment falls again! Look closely at the floor!"),
    "dungeon.delversrealm.archbishop.wait": ("裁き %s/%s ― 色を待て…", "Judgment %s/%s - wait for the colour..."),
    "dungeon.delversrealm.archbishop.go": ("裁き %s/%s ― %s", "Judgment %s/%s - %s"),
    "dungeon.delversrealm.archbishop.red": ("赤（×）の床へ！", "To the red (x)!"),
    "dungeon.delversrealm.archbishop.blue": ("青（＋）の床へ！", "To the blue (+)!"),
    "dungeon.delversrealm.archbishop.violet": ("紫（◇）の床へ！", "To the violet (diamond)!"),
    "dungeon.delversrealm.archbishop.yellow": ("黄（○）の床へ！", "To the yellow (ring)!"),
    "dungeon.delversrealm.archbishop.flawless": ("裁きを無傷で越えた！ 大司教は動けない！", "Nobody was burnt! The Archbishop cannot move!"),
    "dungeon.delversrealm.archbishop.over": ("大司教が降りてきた！", "The Archbishop comes down!"),
    "entity.delversrealm.judgment": ("裁きの床", "Floor of Judgment"),
    "entity.delversrealm.light_pillar": ("裁きの光", "Light of Judgment"),
    "dungeon.delversrealm.palace": ("灯の無い宮殿", "Lightless Palace"),
    "dungeon.delversrealm.guardian.palace": ("黒鏡の女侯爵", "Marchioness of the Black Mirror"),
    "dungeon.delversrealm.boss.palace": ("灯喰らい", "Eater of Lights"),
    "dungeon.delversrealm.palace.phase2": ("灯喰らいが闇を吐いた！ 灯りが全部消え、影が這い出てくる！", "He breathes out darkness! Every light is gone, and shades crawl out!"),
    "dungeon.delversrealm.palace.phase3": ("闇がさらに深くなる！ 続けざまに跳びかかってくるぞ！", "It gets darker still! He lunges twice in a row!"),
    "dungeon.delversrealm.palace.bar": ("%1$s（第%2$s段階 / 全%3$s段階） %4$s", "%1$s (phase %2$s of %3$s) %4$s"),
    "dungeon.delversrealm.palace.bar.shrouded": ("闇の衣 ― 攻撃が効かない", "shrouded - nothing hurts him"),
    "dungeon.delversrealm.palace.bar.burning": ("衣が燃えている %s%%", "his shroud burns: %s%%"),
    "dungeon.delversrealm.palace.bar.bare": ("衣が焼け落ちた！ 今だ！", "his shroud is gone! Now!"),
    "dungeon.delversrealm.palace.bare": ("闇の衣が焼け落ちた！ 今なら攻撃が通る！", "His shroud has burnt away! Now he can be hurt!"),
    "dungeon.delversrealm.palace.unhurt": ("闇の衣が攻撃を飲み込んだ… 聖火で照らして焼き払え！", "The shroud swallows your blow... burn it away with holy fire!"),
    "dungeon.delversrealm.palace.taken": ("聖火を取った！ 灯火台まで運べ（攻撃を受けると消える）", "You carry holy fire! Bring it to a stand (a blow puts it out)"),
    "dungeon.delversrealm.palace.has": ("もう聖火を持っている", "You already carry a flame"),
    "dungeon.delversrealm.palace.carries": ("聖火を運んでいる ― 残り%s秒", "You carry holy fire - %s seconds left"),
    "dungeon.delversrealm.palace.needs": ("火が要る。四隅の聖火台から運んでこよう", "It needs a flame. Bring one from a brazier in the corners"),
    "dungeon.delversrealm.palace.lit": ("灯火台に火が灯った！ 光の輪の中へ誘い込め！", "The stand burns! Lure him into its ring of light!"),
    "dungeon.delversrealm.palace.burns": ("もう灯っている", "It burns already"),
    "dungeon.delversrealm.palace.out": ("聖火が消えてしまった！", "Your flame has gone out!"),
    "dungeon.delversrealm.palace.burnt_out": ("聖火が燃え尽きた… もう一度取りに行こう", "Your flame has burnt down... get another"),
    "dungeon.delversrealm.palace.swallowed": ("聖火を喰われた！ 灯喰らいの体力が戻った！", "He swallowed your flame, and it mended him!"),
    "entity.delversrealm.holy_brazier": ("聖火台", "Holy Brazier"),
    "entity.delversrealm.light_stand": ("灯火台", "Light Stand"),
    "entity.delversrealm.holy_flame": ("聖なる火", "Holy Flame"),
    "riddle.delversrealm.solved": ("謎が解けた！ 先への扉が開いた", "Solved! The way onward is open"),
    "riddle.delversrealm.wrong": ("違う…！", "Wrong...!"),
    "riddle.delversrealm.true_one.title": ("本物はどれか", "The True One"),
    "riddle.delversrealm.true_one.how": ("全部に当てはまる像に触れよ（左右は、こちらから見た向き）", "Touch the statue that all of this is true of (left and right as you see them)"),
    "riddle.delversrealm.clue.item": ("本物は「%s」を持つ", "The true one holds the %s"),
    "riddle.delversrealm.clue.item.not": ("「%s」を持つ像は偽物", "The one with the %s is false"),
    "riddle.delversrealm.clue.eyes": ("本物の目は%s", "The true one has %s eyes"),
    "riddle.delversrealm.clue.eyes.not": ("目が%sの像は偽物", "Those with %s eyes are false"),
    "riddle.delversrealm.clue.turn": ("本物は%sを向いている", "The true one looks %s"),
    "riddle.delversrealm.clue.turn.not": ("%sを向く像は偽物", "Those that look %s are false"),
    "riddle.delversrealm.clue.edge": ("本物は、列の端にいる", "The true one stands at an end of the row"),
    "riddle.delversrealm.clue.edge.not": ("本物は、列の端にはいない", "The true one does not stand at an end of the row"),
    "riddle.delversrealm.clue.beside_item": ("本物のすぐ隣に「%s」を持つ像がいる", "Right beside the true one, somebody holds the %s"),
    "riddle.delversrealm.clue.beside_item.not": ("本物の隣に「%s」を持つ像はいない", "Nobody beside the true one holds the %s"),
    "riddle.delversrealm.clue.beside_eyes": ("本物のすぐ隣に、目が%sの像がいる", "Right beside the true one, somebody has %s eyes"),
    "riddle.delversrealm.clue.beside_eyes.not": ("本物の隣に、目が%sの像はいない", "Nobody beside the true one has %s eyes"),
    "riddle.delversrealm.item.0": ("鍵", "key"),
    "riddle.delversrealm.item.1": ("灯り", "lantern"),
    "riddle.delversrealm.item.2": ("剣", "sword"),
    "riddle.delversrealm.item.3": ("杯", "cup"),
    "riddle.delversrealm.eyes.0": ("青", "blue"),
    "riddle.delversrealm.eyes.1": ("金", "golden"),
    "riddle.delversrealm.eyes.2": ("紫", "violet"),
    "riddle.delversrealm.turn.0": ("左", "left"),
    "riddle.delversrealm.turn.1": ("正面", "straight ahead"),
    "riddle.delversrealm.turn.2": ("右", "right"),
    "riddle.delversrealm.order.title": ("光の順番", "The Order of Lights"),
    "riddle.delversrealm.order.how": ("光った順に、台座を押せ", "Press them in the order in which they light up"),
    "riddle.delversrealm.order.round": ("%s / %s 回目（%s個）", "Round %s of %s (%s lights)"),
    "riddle.delversrealm.order.go": ("押せ！", "Now you!"),
    "riddle.delversrealm.order.right": ("正解！ 次が光る…", "Right! Watch again..."),
    "riddle.delversrealm.doors.title": ("三つの扉", "Three Doors"),
    "riddle.delversrealm.doors.how": ("開けられるのは、一つだけ", "Only one of them may be opened"),
    "riddle.delversrealm.doors.what": ("宝、敵、そして大外れ", "Treasure, monsters, or something far worse"),
    "riddle.delversrealm.doors.good": ("当たり！ 扉の奥に宝がある", "Treasure! It is behind the door"),
    "riddle.delversrealm.doors.bad": ("ハズレ… 敵が出てくる！", "Monsters come out!"),
    "riddle.delversrealm.doors.awful": ("大外れ！！ 番人が目を覚ました", "The worst of them! A guardian has woken"),
    "riddle.delversrealm.lamps.title": ("灯りの輪", "The Ring of Lamps"),
    "riddle.delversrealm.lamps.how": ("触れると、両隣の灯りも入れ替わる。全部灯せ", "Touching one turns those beside it as well. Light them all"),
    "riddle.delversrealm.lamps.left": ("あと%s回", "%s touches left"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    path = os.path.join(ASSETS, f"lang/{lang}.json")
    words = json.load(open(path, encoding="utf-8"))
    words.update({key: value[i] for key, value in TEXT.items()})
    write(f"lang/{lang}.json", words)
print("texts and the soul written")
