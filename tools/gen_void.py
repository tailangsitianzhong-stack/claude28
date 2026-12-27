#!/usr/bin/env python3
"""The place under the throne of the king of the abyss: its air, what its key keeps, and the texts.
Run after gen_abyssal.py, which makes the key."""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "delversrealm")
DATA = os.path.join(ROOT, "data", "delversrealm")


def read(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


# As the other dungeons, but one can see from one side to the other of it, and what is far away fades into violet.
biome = read(f"{DATA}/worldgen/biome/dungeon.json")
biome["attributes"].update({
    "minecraft:visual/fog_color": "#150d24",
    "minecraft:visual/sky_color": "#150d24",
    "minecraft:visual/fog_start_distance": 40.0,
    "minecraft:visual/fog_end_distance": 210.0,
})
write(f"{DATA}/worldgen/biome/hollow.json", biome)

kept = read(f"{DATA}/tags/item/kept_from_dungeons.json")
if "delversrealm:sealed_key" not in kept["values"]:
    kept["values"].append("delversrealm:sealed_key")
    write(f"{DATA}/tags/item/kept_from_dungeons.json", kept)

SEALED = "dungeon.delversrealm.sealed."
TEXT = {
    "entity.delversrealm.void_giant": ("千眼の虚王", "Void King of a Thousand Eyes"),
    "entity.delversrealm.void_face": ("虚王の顔", "Face of the Void King"),
    "entity.delversrealm.void_hand": ("虚王の手", "Hand of the Void King"),
    "entity.delversrealm.void_boulder": ("瓦礫", "Boulder"),
    "entity.delversrealm.void_mark": ("虚ろの光", "Void Light"),
    SEALED + "title": ("千眼の虚王", "The Void King"),
    SEALED + "form1": ("封じられた巨体", "The Sealed Colossus"),
    SEALED + "bar1": ("%s 〔封じられた巨体〕", "%s - The Sealed Colossus"),
    "entity.delversrealm.void_titan": ("千眼の虚王", "Void King of a Thousand Eyes"),
    "entity.delversrealm.void_palm": ("虚王の手", "Hand of the Void King"),
    "entity.delversrealm.void_cannon": ("虚砕きの大砲", "Voidbreaker Cannon"),
    "entity.delversrealm.void_shell": ("虚砕きの砲弾", "Voidbreaker Shell"),
    SEALED + "form2": ("完全体", "Unbound"),
    SEALED + "bar2": ("%s 〔完全体〕", "%s - Unbound"),
    SEALED + "eyes": ("目が開いた！ 大砲に乗って撃ち抜け！", "His eyes are open! Man a cannon and shoot them!"),
    SEALED + "closed": ("目が閉じている。大技の後を待とう", "His eyes are closed. Wait until an attack has tired him"),
    SEALED + "whole": ("攻撃が効かない！ 開いた目を大砲で撃とう", "Nothing gets through! Shoot his open eyes with a cannon"),
    SEALED + "soft": ("殻がゆるんだ！ 床の手に攻撃が効く。残りの目も狙え！", "His shell gives way! Strike the hands on the floor, or shoot the other eyes"),
    SEALED + "blinded": ("全部の目を潰した！ 膝をついたら頭と手を叩け！", "All eyes are shot! Strike his head and hands as he falls to his knees"),
    SEALED + "beam": ("虚滅の魔眼！ 光から横へ走れ。通った床は抜け落ちる！", "The Eye of Ruin! Run aside from the light: it melts the floor!"),
    SEALED + "cannon": ("狙った所へ飛ぶ。攻撃キーか使うキーで発射、しゃがむと降りる", "It fires where you look: attack or use to fire, sneak to get off"),
    SEALED + "shell": ("殻が硬い！ 床に置いた手か、下がった顔を狙おう", "His shell is hard! Go for the hand on the floor, or his face when it comes down"),
    "entity.delversrealm.sealed_gate": ("封印の門", "Sealed Gate"),
    "item.delversrealm.sealed_key.unsealed": ("封印の門を開けた鍵。王の城の祭壇で使うと、門の前へ直接行ける。負けてもなくならない",
                                              "It has opened the Sealed Gate. Used on a castle's altar it leads straight there. It is not lost with a fight"),
    "block.delversrealm.dungeon_altar.opening_sealed": ("鍵の中の目が開く。封印の門への道が現れる…", "The eye in the key opens. A way to the Sealed Gate appears..."),
    "block.delversrealm.dungeon_altar.needs_king": ("この鍵はまだ道を知らない。深淵の王を倒し、玉座の間の門を開けよう", "This key does not know the way yet. Beat the King of the Abyss and open the gate in his hall"),
    SEALED + "rises": ("玉座の間の床が割れ、封印の門がせり上がる…", "The floor of the hall splits, and a sealed gate rises..."),
    SEALED + "needs_key": ("無数の目が閉じたまま動かない…「封印の玉座の鍵」が必要だ", "Countless eyes stay shut... It takes the Key of the Sealed Throne"),
    SEALED + "unlocked": ("鎖がちぎれる。門の目が、こちらを見た", "The chains burst. The eye of the gate looks at you"),
    SEALED + "fighting": ("門の向こうで戦いが続いている", "There is a fight going on behind the gate"),
    SEALED + "stirs": ("足の下で、とてつもなく大きな何かが目を覚まそうとしている…", "Below your feet something immense is about to wake..."),
    SEALED + "breaks": ("床が崩れる！", "The floor is breaking!"),
    SEALED + "asleep": ("虚王の最後の目が閉じた…帰りの門が開いた", "The last eye of the Void King has closed... A gate home has opened"),
    "entity.delversrealm.void_king": ("千眼の虚王", "Void King of a Thousand Eyes"),
    "entity.delversrealm.void_shade": ("虚王の影", "Shade of the Void King"),
    SEALED + "form3": ("凝縮体", "Condensed"),
    SEALED + "bar3": ("%s 〔凝縮体〕", "%s - Condensed"),
    SEALED + "closes": ("巨体が潰れ、闇が迫ってくる…！", "The colossus caves in, and the dark closes around you...!"),
    SEALED + "storm": ("千眼の嵐！ 光線は回って戻る。最後は光の柱が立つ円へ！", "The beams turn back! At the end, get to the pillar of light!"),
}
for i, lang in enumerate(("ja_jp", "en_us")):
    names = read(f"{ASSETS}/lang/{lang}.json")
    names.update({name: value[i] for name, value in TEXT.items()})
    write(f"{ASSETS}/lang/{lang}.json", names)
print("data of the hollow written")
