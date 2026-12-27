#!/usr/bin/env python3
"""The guide book: its picture, its recipe and everything written in it (Japanese and English)."""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "delversrealm")
DATA = os.path.join(ROOT, "data", "delversrealm")
# what is said about companions is in their own mod, so that nothing speaks of them without it
COMPANION_ASSETS = os.path.join(ROOT, "..", "..", "..", "companions", "src", "main", "resources", "assets", "delversrealm")


def write(path, obj):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent="\t")
        f.write("\n")


ART = [
    "................",
    "...ooooooooooo..",
    "..oBBBBBBBBBBBo.",
    "..oBGBBBBBBBGBo.",
    "..oBBBBBcBBBBBo.",
    "..oBBBBcCcBBBBo.",
    "..oBBBcCWCcBBBo.",
    "..oBBBBcCcBBBBo.",
    "..oBBBBBcBBBBBo.",
    "..oBGBBBBBBBGBo.",
    "..oBBBBBBBBBBBo.",
    "..obbbbbbbbbbbo.",
    "..opppppppppprb.",
    "..obbbbbbbbbbrb.",
    "...oooooooooor..",
    "................",
]
COLORS = {".": (0, 0, 0, 0), "o": (38, 20, 14, 255), "B": (128, 58, 40, 255), "b": (92, 40, 28, 255),
          "G": (236, 190, 72, 255), "c": (64, 150, 214, 255), "C": (130, 208, 250, 255), "W": (240, 252, 255, 255),
          "p": (236, 224, 192, 255), "r": (196, 40, 48, 255)}
assert len(ART) == 16 and all(len(row) == 16 for row in ART)
image = Image.new("RGBA", (16, 16))
image.putdata([COLORS[c] for row in ART for c in row])
image.save(os.path.join(ASSETS, "textures/item/guide_book.png"))

write(os.path.join(ASSETS, "models/item/guide_book.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "delversrealm:item/guide_book"}})
write(os.path.join(ASSETS, "items/guide_book.json"), {"model": {"type": "minecraft:model", "model": "delversrealm:item/guide_book"}})
write(os.path.join(DATA, "recipe/guide_book.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
      "ingredients": ["minecraft:book", "delversrealm:mana_crystal"], "result": {"id": "delversrealm:guide_book"}})

# key -> (Japanese, English). "%1$s" in a text is a key of the keyboard, filled in by the screen.
TEXT = {
    "item.delversrealm.guide_book": ("冒険の手引き", "Delver's Guide"),
    "item.delversrealm.guide_book.lore": ("右クリックで読む。本と魔水晶で作り直せる", "Right-click to read. A book and a mana crystal make another"),
    "guide.delversrealm.contents": ("目次", "Contents"),
    "guide.delversrealm.previous": ("前へ", "Back"),
    "guide.delversrealm.next": ("次へ", "Next"),
    "guide.delversrealm.chapter.journey": ("進め方", "The Journey"),
    "guide.delversrealm.chapter.arms": ("武器", "Weapons"),
    "guide.delversrealm.chapter.armor": ("防具", "Armour"),
    "guide.delversrealm.chapter.recipes": ("レシピ", "Recipes"),
    "guide.delversrealm.more": ("続き: %s ▶", "More: %s ▶"),
    "guide.delversrealm.chapter.bosses": ("ボス図鑑", "Bestiary"),
    "guide.delversrealm.chapter.bosses_forgotten": ("忘却の主", "Forgotten Bosses"),
    "guide.delversrealm.chapter.bosses_deep": ("深淵の主", "Bosses of the Deep"),
    "guide.delversrealm.chapter.void": ("虚の主", "The Void"),
    "guide.delversrealm.boss.name.void_giant": ("封じられた虚王", "Sealed Void King"),
    "guide.delversrealm.boss.name.void_titan": ("完全なる虚王", "Unbound Void King"),
    "guide.delversrealm.boss.name.void_lord": ("凝縮した虚王", "Condensed Void King"),
    "guide.delversrealm.boss.void": ("封印の門の向こうの主", "Beyond the Sealed Gate"),
    "guide.delversrealm.boss.nothing": ("何も落とさない", "Leaves nothing"),
    "guide.delversrealm.met": ("冒険の手引きの図鑑に「%s」が加わった", "Added to your guide: %s"),
    "guide.delversrealm.beaten": ("冒険の手引きに「%s」の落とし物が加わった", "Your guide now lists what is left by: %s"),
    "guide.delversrealm.boss.unknown": ("？？？", "???"),
    "guide.delversrealm.boss.not_met": ("まだ出会っていない", "Not met yet"),
    "guide.delversrealm.boss.master": ("%sの主", "Master of the %s"),
    "guide.delversrealm.boss.guardian": ("%sの守護者", "Guards the %s"),
    "guide.delversrealm.boss.king": ("深淵の王国、王城の玉座", "The throne of the abyss"),
    "guide.delversrealm.boss.health": ("体力 %s（人数で増える）", "Health %s (more in party)"),
    "guide.delversrealm.boss.drops": ("落とし物と報酬", "Leaves"),
    "guide.delversrealm.boss.not_beaten": ("倒すとわかる", "Beat it to find out"),
    "guide.delversrealm.recipes_tools.title": ("道具", "Tools"),
    "guide.delversrealm.recipes_keys.title": ("鍵と移動", "Keys & Travel"),
    "guide.delversrealm.recipes_weapons.title": ("武器とパーツ", "Weapons & Parts"),
    "guide.delversrealm.recipes_armor.title": ("防具", "Armour"),
    "guide.delversrealm.recipes_other.title": ("素材と建材", "Materials"),
    "guide.delversrealm.recipe.shapeless": ("順不同", "any way"),
    "guide.delversrealm.recipe.furnace": ("かまど", "furnace"),
    "guide.delversrealm.recipe.stonecutter": ("石切台", "cutter"),
    "guide.delversrealm.recipe.none": ("レシピがありません", "No recipe known"),
}


# key -> (Japanese, English), for the language files of Delvers' Companions. "<key>.allies" is shown in place of <key> when that mod is there.
COMPANION = {
    "guide.delversrealm.chapter.allies": ("仲間", "Allies"),
    "guide.delversrealm.recipes_allies.title": ("仲間の品", "For Companions"),
}


def section(name, title, body, allies=None):
    TEXT[f"guide.delversrealm.{name}.title"] = (title[0], title[1])
    TEXT[f"guide.delversrealm.{name}.body"] = (body[0], body[1])
    if allies:
        COMPANION[f"guide.delversrealm.{name}.body.allies"] = (allies[0], allies[1])


def companion_section(name, title, body):
    COMPANION[f"guide.delversrealm.{name}.title"] = (title[0], title[1])
    COMPANION[f"guide.delversrealm.{name}.body"] = (body[0], body[1])


def without(text, *cuts):
    """The text as it is without companions: each cut says what to replace in Japanese, and in English unless that is None."""
    ja, en = text
    for (ja_old, ja_new), english in cuts:
        assert ja_old in ja and (english is None or english[0] in en), (ja_old, english)
        ja = ja.replace(ja_old, ja_new)
        en = en.replace(*english) if english else en
    return ja, en


def section_with_allies(name, title, allies, *cuts):
    section(name, title, without(allies, *cuts), allies)


section_with_allies("start", ("はじめに", "Start Here"), (
    "掘るのは楽に、迷宮は手ごわく。道具と仲間をそろえて、奥へ進もう。\n\n"
    "大まかな道のり:\n1. 掘る道具と仲間をそろえる\n2. 水晶の洞窟界へ\n3. 迷宮でボスを倒す\n4. 忘却の遺跡界へ\n5. 深淵の王国で王に挑む\n6. 塔の下の迷宮で武具を冥魂に\n\n青い字とレシピの絵はクリックできる。ページは←→キーかホイールでめくる。",
    "Mining is easy here; dungeons are not.\n\n"
    "The road:\n1. Tools and companions\n2. The Crystal Caverns\n3. The dungeon bosses\n4. The Forgotten Ruins\n5. The Abyssal King\n6. The depths under the towers\n\nClick blue words and the pictures of recipes. Turn pages with the arrow keys or the wheel."),
    (("道具と仲間をそろえて", "道具をそろえて"), None),
    (("掘る道具と仲間をそろえる", "掘る道具をそろえる"), ("Tools and companions", "Good tools")))
section("mining", ("掘る道具", "Mining Tools"), (
    "%1$sキー: ベインマイナー入切。鉱石や原木をまとめて壊す。\n\n"
    "ドリルピック: Mk.Iは3x3。ツルハシ・斧・シャベル・クワを兼ねる。Mk.II(5x5)とMk.III(7x7)には迷宮のドリルコアが要る。\n\n"
    "鉱石レーダー: 右クリックで周りの鉱石が光る。\n\n"
    "ポータブル倉庫: 右クリックで開く。しゃがみ右クリックで素材を一括収納(ホットバー以外)。",
    "%1$s: vein miner on/off (breaks connected ores and logs).\n\nDrill pick: Mk.I digs 3x3 and is pickaxe, axe, shovel and hoe in one. Mk.II (5x5) and Mk.III (7x7) need drill cores.\n\nOre radar: right-click; ores glow.\n\nPortable storage: right-click; sneak to stow materials."))
section("caverns", ("水晶の洞窟界", "Crystal Caverns"), (
    "水晶の鍵(アメジストの欠片3+ダイヤ+金インゴット)を作る。何度でも使える。\n\n"
    "アメジストブロックで内側が横2×縦3の枠を作り(角は不要)、鍵を使うと門が開く。\n\n"
    "鉱石は地上の何倍も多い。魔水晶鉱石(鉄のツルハシ以上)の魔水晶は迷宮の鍵の材料。雷晶もここで採れる。",
    "Crystal Key: 3 amethyst shards, a diamond and a gold ingot. Never used up.\n\nBuild an amethyst block frame, 2 wide and 3 high inside, and use the key on it.\n\nOres are rich here. Mana crystals (iron pickaxe) make dungeon keys. Thunder crystals too."))
section("dungeons", ("迷宮への入り方", "Entering Dungeons"), (
    "洞窟界の「封印の祭壇」で迷宮の鍵(魔水晶5+アメジストの欠片+鉄インゴット)を使う。鍵は1回で無くなる。\n\n"
    "鍵を空中で使うと、近くの祭壇の方向と距離がわかる。\n\n"
    "次を足すと行き先を選べる:\n・丸石: 苔むした遺跡(鞭)\n・石炭: 熾火の砦(大剣)\n・アメジスト: 晶石の霊廟(金槌)\n・ラピスラズリ: 大海の雫(槍)\n・銅: 紫電の一閃(雷晶の剣)\n・レッドストーン: 血晶の魂(大鎌)",
    "Use a Dungeon Key on a Sealed Altar in the caverns. Key: 5 mana crystals, amethyst shard, iron ingot.\n\nUsed in the air, it points to an altar.\n\nTo choose, add to the key:\n- Cobblestone: Mossy Ruins\n- Coal: Ember Fortress\n- Amethyst: Mausoleum\n- Lapis: Ocean Droplet\n- Copper: Violet Flash\n- Redstone: Crimson Soul"))
section_with_allies("rules", ("迷宮のきまり", "Dungeon Rules"), (
    "・ブロックは壊せず、置けない(壺は壊せる)\n・満腹でも自然に回復しない\n・回復は合計60まで(緑のゲージ)\n・休憩部屋の焚き火で全回復(1人1回)\n"
    "・倒れると、中で手に入れた物は消える。持ち込んだ物は残る。門から出れば確定\n・罠はしゃがめば作動しない。鉱夫がそばにいると罠が光る",
    "- No breaking or placing blocks (pots break)\n- A full stomach does not heal\n- Healing: 60 in all (green gauge)\n- Rest campfire: full heal, once each\n- Fall and you lose what you found inside. Leave by the gate to keep it\n- Sneak past traps. A miner makes them glow"),
    (("。鉱夫がそばにいると罠が光る", ""), (". A miner makes them glow", "")))
section("foes", ("迷宮の敵の耐性", "What Foes Resist"), (
    "迷宮の敵とボスは、罠もボスの床の攻撃も受けない。自分の迷宮にちなむ効果も効かない(攻撃のダメージは通る)。\n\n"
    "・苔むした遺跡: 拘束・鈍足・引き寄せ(鞭は自分が飛びつく)\n・熾火の砦: 炎と溶岩\n・晶石の霊廟: 吹き飛ばし・打ち上げ\n・大海の雫: 溺れ・水流\n・紫電の一閃: 雷(剣の連鎖雷・装束の雷)",
    "Traps and a boss's floor attacks do not touch its monsters. Each dungeon's theme does nothing to its own, though blows still hurt.\n\n"
    "- Ruins: holds, slows, pulls\n- Fortress: fire, lava\n- Mausoleum: knockback\n- Ocean: drowning, currents\n- Violet Flash: lightning"))
section("ocean", ("大海の雫の水", "Ocean Droplet"), (
    "海に沈んだ神殿。床の水が仕掛けになっている。\n\n"
    "・水流の床: 矢印の方へ押し流される。しゃがむと踏ん張れる\n・間欠泉の床: 水柱で打ち上げられる\n"
    "・潮: 戦いの間、水が満ち引きする。満ちると足が鈍るが、敵は鈍らない。足場の上は乾いている\n\n"
    "ボスの最後の大波は、光らない2本の道に立つか、跳んでかわす。",
    "A sunken temple whose water fights you.\n\n"
    "- Currents push you where the arrows point. Sneak to hold on\n- Geysers throw you up\n"
    "- The tide rises and falls in a fight. It slows you, not them. The stands stay dry\n\n"
    "Its boss sends a great wave: stand on one of the two dark lanes or jump."))
section("storm", ("紫電の一閃の雷", "Violet Flash"), (
    "雷の満ちる城。敵はほかの迷宮より一段強く、宝箱の中身も多い。\n\n"
    "・落雷の床: 光って1秒あまりで雷が落ちる。隣の床はいつも安全\n・放電柱: 2本の間を膝の高さの電流が走る。跳び越えるか、止むのを待つ。片方を壊せば止まる\n\n"
    "敵が床に光る線を引いたら、横へ避ける。広がる電流の輪は跳ぶ。",
    "A castle full of lightning. Its foes are stronger than elsewhere, its chests richer.\n\n"
    "- Bolt plates glow, then lightning strikes. The next plate is always safe\n- Arc coils: a current at knee height. Jump it, wait, or break one coil\n\n"
    "Step aside from a line of light on the floor. Jump the rings that spread."))
section("blood", ("血晶の魂の結晶", "Crimson Soul"), (
    "赤い結晶が命を吸う地下墓地。紫電の一閃と同じ強さで、敵は当てた分だけ回復する。\n\n"
    "・棘の床: 4列が波のように順に出る。引っ込んだ時に渡る\n・命を吸う結晶: 7マス以内で見えていると吸われる。壊すか、柱の陰へ\n\n"
    "兵士は倒れた1秒後に弾ける。すぐ離れる。",
    "Catacombs where red crystal drinks life. As hard as the Violet Flash, and foes heal by hitting you.\n\n"
    "- Spikes rise row by row. Cross while they are down\n- Leech crystals drain whoever they see within 7 blocks. Break them or hide\n\n"
    "Soldiers burst 1 s after they fall. Back off."))
section_with_allies("rewards", ("ボスと報酬", "Bosses & Rewards"), (
    "一番奥でボスが待つ。体力が減ると3段階に変わり、光った床は少し後に攻撃される。\n\n"
    "勝つと宝箱が人数分出る:\n・ドリルコア(必ず)\n・忘却の石板(次の世界の鍵の材料)\n・仲間の証(たまに。種類ごとの初勝利では必ず)\n・武器と防具の素材",
    "A boss waits at the end. It has three phases; glowing floor is struck soon after.\n\nOne chest each:\n- Drill cores (always)\n- Forgotten tablets\n- A Party Charter (sometimes; surely on a first win)\n- A material for weapons and armour"),
    (("\n・仲間の証(たまに。種類ごとの初勝利では必ず)", ""), ("\n- A Party Charter (sometimes; surely on a first win)", "")))
section("ruins", ("忘却の遺跡界", "Forgotten Ruins"), (
    "忘却の鍵(忘却の石板2+魔水晶4+ダイヤ)を作る。水晶の洞窟界に模様入りの凝灰岩レンガの枠(内側2×3)を作って使う。\n\n"
    "大遺跡で印の守り手を倒して「遺跡の印」を取り、宝物庫を開けると「王の印章」と古代片が手に入る。\n\n"
    "鍵を空中で使うと、まだ見つけていない大遺跡を指す。陽鉄はここで採れる(ダイヤのツルハシ以上)。",
    "Forgotten Key: 2 tablets, 4 mana crystals, a diamond. Frame of chiseled tuff bricks in the caverns.\n\nIn great ruins, beat the sigil guards and open the vault with the Ruin Sigil: Royal Seals and ancient shards.\n\nThe key, in the air, points to a new ruin. Sun iron (diamond pickaxe)."))
section("guards", ("遺跡界の守り手", "Guards of the Ruins"), (
    "地域ごとに前衛と射手がいて、大遺跡も守っている。時々、古代片を落とす。\n\n"
    "・石弓の番兵: 構えて止まると、速い矢が来る。放つ直前に横へ\n・霧の狩人: 身を沈めたら4マス跳びかかる。横へ\n"
    "・霧の術師: 霧の玉は遅いが、弾けると周りの足が鈍る。離れる\n\n"
    "遺跡の大番人は、大遺跡だけの強敵。床に橙の輪が出たら外へ出て、そこから広がる輪は跳ぶ。古代片を必ず落とす。",
    "Two kinds in each region, and in its great ruins. Some leave ancient shards.\n\n"
    "- Arbalist: takes aim, then a fast bolt. Sidestep late\n- Stalker: crouches, then leaps 4 blocks\n- Caller: slow balls that burst and slow you\n\n"
    "Ruin Colossus: leave the amber ring, then jump the one that spreads. It always leaves shards."))
section("abyss", ("深淵の王国", "Abyssal Kingdom"), (
    "深淵の鍵(陽光の迷宮の宝3種+王の印章2+忘却の石板)を作る。忘却の遺跡界に模様入りの深層岩の枠(内側2×3)を作って使う。\n\n"
    "明けない夜の世界。封印の塔の守り手を全滅させると「深淵の証」。3つまとめて王城の祭壇に捧げると、城の迷宮が開く。\n\n"
    "最後に深淵の王が待つ。鍵を空中で使うと城と塔の方向がわかる。冥晶はここで採れる。",
    "Abyss Key: the 3 treasures of the sunlit dungeons, 2 Royal Seals, a tablet. Frame of chiseled deepslate in the Forgotten Ruins.\n\nEndless night. Clear seal towers for Abyss Sigils; offer three at the castle altar.\n\nThe Abyssal King waits. The key points the way. Umbral crystals are here."))
section_with_allies("forgotten", ("忘却の迷宮", "Forgotten Dungeons"), (
    "大遺跡の近くに封印の祭壇が建つ。鍵(迷宮の鍵+忘却の石板+古代片3)を使う。行き先は地域で決まる:\n・苔むした都: 歯車の時計塔\n・砂塵の王墓: 王の試練回廊\n・静寂の霧森: 霧幻の回廊\n\n"
    "裂け目を跳んで渡る。落ちると中継の碑に戻り、ハート2個。仲間は入れない。回復は合計50まで。\n\n"
    "ボスは途中で2回バリアを張る。45秒で解けないと全体攻撃を受け、体力が15%戻る。宝箱に太陽の欠片。",
    "Sealed altars stand by the great ruins. Key: a Dungeon Key, a tablet and 3 ancient shards. The region picks the dungeon:\n- City: Clocktower\n- Tomb: Trial Corridor\n- Mistwood: Mist Corridor\n\n"
    "Leap the chasms; a fall costs 2 hearts and sends you to the last stele. No companions. Healing: 50.\n\n"
    "Twice a boss raises a barrier; break it in 45 s or it heals. Chests hold Sun Shards."),
    (("仲間は入れない。", ""), ("No companions. ", "")))
section("sun_dungeons", ("陽光の迷宮", "Sunlit Dungeons"), (
    "陽光の祭台で、忘却の迷宮の鍵に太陽の欠片を5個注ぐと「陽光の鍵」になる。同じ祭壇で使うと、より険しい迷宮が開く。\n\n"
    "・鍵は制した迷宮を覚える。失敗しても無くならず、3つ制すと消える\n・敵は強く、仕掛けは速い。バリアは35秒、回復は30まで\n"
    "・宝箱に「時の陽核」「王の陽冠」「霧の日輪」。3つで深淵の鍵を作る\n\n"
    "ボスの新しい攻撃:\n・番人王: 床を回る光の針は跳ぶ\n・試練の王: 光の輪から出る。2回来る\n・霧幻の主: そばの輪の中か、柱の陰へ",
    "Pour 5 Sun Shards into a Forgotten Dungeon Key on a Sun Altar. At the same altars this Sunlit Key opens harder dungeons.\n\n"
    "- It stays until all three are conquered\n- Stronger foes, faster traps, 35 s for a barrier, 30 healing\n- Each holds a treasure; all three make the Abyss Key\n\n"
    "New attacks:\n- Regent: jump the hands of light\n- Pharaoh: leave the rings, twice\n- Sovereign: get close, or behind a pillar"))
section("sunlit", ("陽光の強化", "Sunlit Gear"), (
    "陽光の祭台で、砂王の双剣・霧の長弓とその装束に太陽の欠片を注ぐ。台は古代片3+金ブロック+太陽の欠片で作る。\n\n"
    "品物を置いて「陽光を注ぐ」。押し続けると続けて注ぐ。途中で取り出しても、注いだ分は残る。\n\n"
    "1個ごとに少し強くなり、満タンで一気に強くなり、見た目も変わる。\n・武器: 8個(攻撃力+20%)\n・鎧: 6個\n・脚甲: 4個\n・兜と靴: 3個\n(防具は1つごとに防御力+1・強度+1)",
    "Pour Sun Shards on a Sun Altar into the Sand King's blades, the Mist Longbow and their sets. The altar takes 3 ancient shards, a gold block and a sun shard.\n\n"
    "Place a piece and pour; hold the button to go on. What is poured stays in it.\n\n"
    "Each shard helps a little, the last a lot, and it changes its look.\n- Weapon: 8 (+20% damage)\n- Chestplate: 6\n- Leggings: 4\n- Helmet, boots: 3\n(+1 armor, +1 toughness each)"))
section_with_allies("deep", ("封印の下の迷宮", "Depths of the Seals"), (
    "深淵の王国の封印の塔のそばに「封印の祭壇」が建つ(近くを歩くと現れる)。深淵の迷宮の鍵(深淵石3+迷宮の鍵+王城の魂鉄)を使う。行き先は塔で決まる:\n・深淵の地下牢\n・彩光の大聖堂\n・灯の無い宮殿\n\n"
    "鍵を空中で使うと一番近い祭壇、しゃがむと3つの方向がわかる。1回で1本使う。\n\n"
    "道には謎解きが3つ。間違えると炎か敵の波が来る(三つの扉は別)。仲間は連れて行ける。回復は合計50まで。敵はとても手強い。\n\n"
    "主を倒すと宝箱に深淵魂。\n\n"
    "【冥魂の迷宮】\n深淵の祭台で、深淵の迷宮の鍵に深淵魂を5個注ぐと「冥魂の鍵」になる。同じ祭壇で使うと、より険しい迷宮が開く。\n\n"
    "・鍵は失敗しても残り、制した迷宮を覚える\n・敵は体力1.4倍・攻撃1.25倍。回復は30まで。謎は1段難しい\n・宝箱の深淵魂が増える\n・3つ制すと鍵が「封印の玉座の鍵」になる。王城の王を倒すと玉座の間に封印の門が現れ、この鍵で開く。一度開けた鍵は、王城の祭壇から直接行ける\n\n"
    "主の新しい攻撃:\n・看守の巨王: 床の鎖の線の間に立つ。2度目はずれる\n・裁きの大司教: 回る聖十字と一緒に走る\n・灯喰らい: 影の手は動き続けるか、灯の中へ",
    "Sealed Altars rise by the seal towers of the Abyssal Kingdom. Use an Abyss Dungeon Key (3 abyss shards, a Dungeon Key, castle soul iron). The tower picks the dungeon:\n- Abyssal Gaol\n- Cathedral of Coloured Light\n- Lightless Palace\n\n"
    "Use the key in the air for the nearest altar, sneaking for all three. One key per run.\n\n"
    "Three riddles wait; a wrong answer brings fire or foes (not at the three doors). Companions may come. Healing: 50. Foes are fierce.\n\n"
    "Abyss Souls lie in the reward chest.\n\n"
    "[Abyssal Trials]\nPour 5 Abyss Souls into an Abyss Dungeon Key on an Abyss Altar. At the same altars this Abyssal Key opens harder dungeons.\n\n"
    "- It stays until all three are conquered\n- Foes: 1.4x health, 1.25x damage. Healing: 30. Harder riddles\n- More souls in the chest\n- After all three it becomes the Key of the Sealed Throne. Beat the King of the Abyss and a sealed gate rises in his hall; the key opens it, and afterwards leads there straight from a castle altar\n\n"
    "New attacks:\n- Gaoler King: stand between the chains; they shift\n- Archbishop: run with the turning cross\n- Eater of Lights: keep moving from the hands, or stay in the light"),
    (("仲間は連れて行ける。", ""), ("Companions may come. ", "")))
section("abyssal", ("冥魂の強化", "Abyssal Gear"), (
    "深淵の祭台で、枯王の大斧・魂火の杖とその装束に深淵魂を注ぐ。台は深淵石3+泣く黒曜石+深淵魂1で作る。\n\n"
    "品物を置いて「魂を注ぐ」。押し続けると続けて注ぐ。途中で取り出しても、注いだ分は残る。\n\n"
    "1個ごとに少し強くなり、満タンで一気に強くなり、見た目も変わる。\n・武器: 8個(攻撃力+20%)\n・鎧: 6個\n・脚甲: 4個\n・兜と靴: 3個\n(防具は1つごとに防御力+1・強度+1)",
    "Pour Abyss Souls on an Abyss Altar into the Withered King's Axe, the Soulfire Staff and their sets. The altar takes 3 abyss shards, crying obsidian and a soul.\n\n"
    "Place a piece and pour; hold the button to go on. What is poured stays in it.\n\n"
    "Each soul helps a little, the last a lot, and it changes its look.\n- Weapon: 8 (+20% damage)\n- Chestplate: 6\n- Leggings: 4\n- Helmet, boots: 3\n(+1 armor, +1 toughness each)"))
section("abyss_foes", ("深淵の敵", "Foes of the Abyss"), (
    "王城の者は塔も守り、外も見回る。床の青い印が次に来る場所。\n\n"
    "・魂火の射手: 火の玉は初めだけ曲がる。近くまで引きつけて横へ\n・重騎士: 離れると青い2本線を突進する。線の外へ\n"
    "・司祭: 足元の輪に火柱。仲間も治すので先に倒す\n\n"
    "・灰をまとう屍: とても速い\n・枯れ木の亡者: 足元の輪から根が出て、捕まると遅くなる\n・沼を這うもの: 身を縮めたら跳ぶ。毒がある",
    "They hold castle and towers, and patrol. Blue marks warn you.\n\n"
    "- Archer: its fire bends only at first\n- Knight: charges between two blue lines\n- Priest: a pillar in the ring. Heals; kill it first\n\n"
    "- Revenant: very fast\n- Walker: roots in the ring\n- Crawler: leaps; poison"))
section("parts", ("迷宮の武器", "Dungeon Weapons"), (
    "パーツを3つ作り、作業台で縦に 刃・鍔・柄の順に並べる。鉱石は下の( )の物。\n\n"
    "・刃: 兵士と射手の素材8+鉱石1\n・鍔: ボスの素材2+鉱石4\n・柄: ゴーレムと侍祭の素材4+棒2\n\n"
    "苔むした遺跡: 鞭(エメラルド)\n熾火の砦: 大剣(陽鉄)\n晶石の霊廟: 金槌(アメジストブロック)\n大海の雫: 三叉槍(ダイヤ)\n紫電の一閃: 剣(雷晶)\n血晶の魂: 大鎌(冥晶)",
    "Stack blade, guard, grip:\n\n- Blade: 8 soldier drops, 1 ore drop\n- Guard: 2 boss drops, 4 ore drops\n- Grip: 4 golem drops, 2 sticks\n\n"
    "Ruins: Whip (emeralds)\nFortress: Greatsword\nMausoleum: Hammer (amethyst blocks)\nOcean: Trident (diamonds)\nStorm: Thunder Sword\nCrimson: Umbral Scythe"))
section("thunder", ("雷晶の剣", "Thunder Sword"), (
    "速い片手剣。4回当てるごとに周りの3体へ雷が飛ぶ。\n\n左クリック: 斬る\n\n右クリック: 狙った相手(12マス)へ瞬間移動して斬り、戻る。4秒ごと。\n\n"
    "%2$sキー: 3マス前に5連撃ととどめ。間は傷を受けない。10秒ごと。\n\n%3$sキー: 15秒雷をまとい、押すたびに5マス瞬間移動して斬る。45秒ごと。",
    "Fast, one-handed. Every 4th hit throws lightning at 3 foes.\n\nLeft click: cut\n\nRight click: flash to a foe (12 blocks), strike, return. Every 4 s.\n\n"
    "%2$s: five cuts 3 blocks ahead, then a last blow. Every 10 s.\n\n%3$s: for 15 s each press flashes you 5 blocks on. Every 45 s."))
section("sun", ("陽鉄の大剣", "Sun Greatsword"), (
    "重い両手剣。当てるとゲージが溜まる。\n\n左クリック: 横薙ぎと返し\n右クリック長押し: 叩きつけ\n%1$sキー: 満タンで8秒炎をまとい、刃が伸びる\n\n"
    "%2$sキー: 12マス先まで溶岩の亀裂。炎をまとうと18マス。10秒ごと。\n\n%3$sキー長押し: 溜めて離すと、狙った方へ超巨大な斬撃。12秒ごと。",
    "Heavy, two-handed. Hits fill its gauge.\n\nLeft click: sweep and back\nHold right click: slam\n%1$s: full gauge, 8 s of flame, longer blade\n\n"
    "%2$s: a crack of lava 12 blocks ahead, 18 while aflame. Every 10 s.\n\nHold %3$s: let go for a colossal cut where you aim. Every 12 s."))
section("scythe", ("冥晶の大鎌", "Umbral Scythe"), (
    "長い両手の鎌。倒すたびに体力が2ハート戻る。\n\n左クリック: 広く薙ぎ払う\n右クリック: 狙った方向へ斬撃を飛ばす(24マス、1秒ごと)\n\n"
    "%2$sキー長押し: 周りを振り回し、離すと投げる。12秒ごと。\n\n%3$sキー長押し: 溜めて離すと巨大な斬撃。満タンなら10マス先で5つに分かれる。12秒ごと。",
    "Long, two-handed. Each kill restores 2 hearts.\n\nLeft click: a wide reap\nRight click: send a cut where you aim (24 blocks, every 1 s)\n\n"
    "Hold %2$s: whirl it; let go to throw it out and back. Every 12 s.\n\nHold %3$s: let go for a great cut; at full force it breaks into five. Every 12 s."))
section("trident", ("ポセイドンの三叉槍", "Poseidon's Trident"), (
    "長い槍。反対の手は使えない。水の中でも足が鈍らない。\n\n左クリック: 突いて一直線に貫く\n\n"
    "右クリック: 投げる(28マスまで、3秒ごと)。当たった所で水が弾け、手元へ戻る。\n\n%1$sキー: 水をまとって約9マス突進し、最後に水が弾ける。6秒ごと。",
    "A long spear; your other hand stays empty. Water does not slow you.\n\nLeft click: thrust through all in line\n\n"
    "Right click: throw it (28 blocks, every 3 s). Water bursts where it hits, and it returns.\n\n%1$s: rush about 9 blocks in a cloak of water that bursts at the end. Every 6 s."))
section("whip", ("緑王の鞭", "Verdant Whip"), (
    "6マス先まで届く片手の鞭。4マスより先は先端が当たり、1.4倍痛い。\n\n左クリック: 前打ち\n%2$sキー: 薙ぎ払い\n%3$sキー: 5連の乱れ打ち(5秒ごと)\n\n"
    "右クリック: 狙った敵(10マスまで)を引き寄せる。大きな敵へは自分が飛びつく。3秒ごと。\n\n%1$sキー: 地面を打ち、前6マスに茨を生やして敵を縛る。10秒ごと。",
    "One-handed, reaches 6 blocks. Beyond 4 its tip hits 1.4 times as hard.\n\nLeft click: a lash ahead\n%2$s: a wide sweep\n%3$s: a flurry, every 5 s\n\n"
    "Right click: pull a foe close (10 blocks), or fly to a big one. Every 3 s.\n\n%1$s: strike the ground; thorns hold all within 6 blocks ahead. Every 10 s."))
section("hammer", ("大晶の金槌", "Prism Hammer"), (
    "一番遅くて一番重い両手の金槌。反対の手は使えない。\n\n左クリック: 横殴りで吹き飛ばす\n%2$sキー: 叩きつけで打ち上げる\n\n"
    "右クリック長押し: 溜めて離すと、狙った方へ衝撃波(上下も可)。満タンなら結晶の列が敵を打ち上げる。溜め中は被ダメージ半分。\n\n%1$sキー: 投げる。弧を描いて戻り、行きと帰りに当たる。6秒ごと。",
    "The slowest and heaviest; your other hand stays empty.\n\nLeft click: a blow across\n%2$s: smash the ground, throwing foes up\n\n"
    "Hold right click: let go to send a wave where you aim; at full force crystals throw foes up. You take half damage while holding.\n\n%1$s: throw it out and back. Every 6 s."))
section("relics", ("遺跡界の武器", "Ruins Weapons"), (
    "忘却の遺跡界の守り手の素材で作る、迷宮の武器より一段強い武器。作り方は同じで、パーツを3つ作り、作業台で縦に並べる。\n\n"
    "砂王の双剣(鉱石は陽鉄):\n・双刃: 王墓の鋼片8+陽鉄1(砂塵の王墓の戦士と射手)\n・鍔: 大番人の核2+陽鉄4(大遺跡の大番人が必ず落とす)\n・双柄: 番兵の歯車4+棒2(苔むした都の番兵)\n\n"
    "霧の長弓(陽鉄):\n・弦: 霧の糸8+陽鉄1(静寂の霧森の狩人と術師)\n・宝玉: 大番人の核2+霧の糸2+陽鉄2\n・弓身: 番兵の歯車4+棒2",
    "A step above the dungeon weapons, made of what the guards of the Forgotten Ruins leave. Craft three parts and stack them.\n\n"
    "Twin Blades (sun iron):\n- Blades: 8 tomb steel, 1 iron (Buried Dunes)\n- Guards: 2 colossus cores, 4 iron (great ruins)\n- Hilts: 4 sentinel gears, 2 sticks (Forgotten City)\n\n"
    "Mist Longbow (sun iron):\n- String: 8 mist threads, 1 iron (Silent Mistwood)\n- Orb: 2 colossus cores, 2 threads, 2 iron\n- Limbs: 4 sentinel gears, 2 sticks"))
section("twinblades", ("砂王の双剣", "Twin Blades"), (
    "両手に1本ずつ持つ、一番速い剣。背後から斬ると1.5倍。反対の手は使えない。\n\n左クリック: 左右交互の斬り\n"
    "右クリック: 砂に消え、狙った敵(10マスまで)の背後から斬る。5秒ごと。\n\n%1$sキー: 8連の乱れ斬りととどめ。10秒ごと。\n"
    "%2$sキー: 砂煙。周り8マスの敵が4秒あなたを見失う(ボス以外)。15秒ごと。\n%3$sキー: 両方の刃を投げ、弧を描いて戻す。8秒ごと。",
    "The fastest; both hands hold one. Cuts from behind do 1.5 times the damage.\n\nLeft click: quick cuts\n"
    "Right click: vanish and strike a foe (10 blocks) from behind. Every 5 s.\n\n%1$s: eight cuts and a last blow. Every 10 s.\n"
    "%2$s: foes within 8 blocks lose you for 4 s (not bosses). Every 15 s.\n%3$s: throw both out and back. Every 8 s."))
section("longbow", ("霧の長弓", "Mist Longbow"), (
    "霧の矢を放つ弓。矢はいらない。両手がふさがる。\n\n右クリック長押し: 引き絞り、離すと放つ。1秒弱で引ききり、威力が最大。48マスまで。\n"
    "左クリック: 弓で払う。威力は低い。\n\n%1$sキー: 狙った所(24マスまで)に矢の雨。12秒ごと。\n"
    "%2$sキー: 後ろへ跳びながら強い矢。5秒ごと。\n%3$sキー: 当たった所に7秒間霧を張る矢。中の敵は鈍足。15秒ごと。\n\n"
    "弓のエンチャントが付く(無限を除く)。射撃ダメージ増加は1つ目16%%、以後8%%ずつ。",
    "Shoots arrows of mist and needs no others. Takes both hands.\n\nHold right click: draw; let go to shoot, up to 48 blocks. Strongest after a second.\n"
    "Left click: a weak swipe.\n\n%1$s: a rain of arrows where you aim (24 blocks). Every 12 s.\n"
    "%2$s: leap back with a strong shot. Every 5 s.\n%3$s: an arrow that leaves a mist for 7 s; foes in it are slow. Every 15 s.\n\n"
    "Takes the enchantments of bows but Infinity."))
section("abyss_arms", ("深淵の武器", "Abyss Weapons"), (
    "深淵の王国の敵の素材で作る、一番強い武器。作り方は同じで、パーツを3つ作り、作業台で縦に並べる。\n\n"
    "枯王の大斧(鉱石は冥晶):\n・斧頭: 灰の残り火8+冥晶1(灰の荒野の灰をまとう屍)\n・渦: 近衛の紋章2+冥晶4(王城の近衛騎士が必ず落とす)\n・長柄: 白枯れの芯4+棒2(白枯れの森の枯れ木の亡者)\n\n"
    "魂火の杖(鉱石は冥晶):\n・爪冠: 王城の魂鉄8+冥晶1(王城の兵士と射手)\n・宝珠: 近衛の紋章2+冥晶2+王城の魂鉄2\n・長柄: 沼の毒牙4+棒2(蠢く沼原の沼を這うもの)",
    "The strongest weapons, made of what the foes of the Abyssal Kingdom leave. Craft three parts and stack them.\n\n"
    "Withered King's Axe (umbral crystal):\n- Head: 8 ash embers, 1 crystal (Ashen Waste)\n- Vortex: 2 royal guard's crests, 4 crystals (castle)\n- Haft: 4 pale heartwoods, 2 sticks (Pale Thicket)\n\n"
    "Soulfire Staff (umbral crystal):\n- Claws: 8 castle soul irons, 1 crystal (castle)\n- Orb: 2 crests, 2 crystals, 2 soul irons\n- Haft: 4 mire fangs, 2 sticks (Sculk Fen)"))
section("king_axe", ("枯王の大斧", "Withered King's Axe"), (
    "遅いが一番重い武器。前の敵すべてに同じ威力で当たる。両手がふさがる。\n\n左クリック: 大振り\n右クリック長押し: 押している間(5秒まで)回り続ける。離してから4秒で再使用。\n\n"
    "%1$sキー: 前へ5マス根を走らせ、敵の足を約3秒止める。大きな敵は鈍足。10秒ごと。\n"
    "%2$sキー: 守りを砕く一撃。盾を5秒、防具の守りを8秒奪う(ボスは半分)。8秒ごと。\n%3$sキー: 投げて戻す。8秒ごと。",
    "Slow, but the heaviest: hits everybody in front equally hard. Takes both hands.\n\nLeft click: a great swing\nHold right click: spin it for up to 5 s. Again 4 s after letting go.\n\n"
    "%1$s: a root runs 5 blocks ahead and holds foes for 3 s (big ones are slowed). Every 10 s.\n"
    "%2$s: takes shields for 5 s and the use of armour for 8 s (half of it from bosses). Every 8 s.\n%3$s: throw it out and back. Every 8 s."))
section("soulfire", ("魂火の杖", "Soulfire Staff"), (
    "味方を助ける杖。離れた敵を火で攻める。両手がふさがる。\n\n左クリック: 敵を少し追いかける火の玉(24マス)\n右クリック: 狙った所に火柱。約3秒燃える。6秒ごと。\n\n"
    "%1$sキー: 自分と4マス以内の味方を回復。20秒ごと。\n%2$sキー: 自分と8マス以内の味方の攻撃力を11秒間3割上げる。25秒ごと。\n%3$sキー: 炎の輪が5マス広がり、敵を焼いて遠ざける。12秒ごと。\n\n"
    "迷宮では、杖の回復も回復の上限に数える。",
    "Helps your allies, and strikes with fire from afar. Takes both hands.\n\nLeft click: a ball of fire that seeks foes a little (24 blocks)\nRight click: a pillar of fire where you aim, for 3 s. Every 6 s.\n\n"
    "%1$s: heals you and allies within 4 blocks. Every 20 s.\n%2$s: you and allies within 8 blocks hit 30 percent harder for 11 s. Every 25 s.\n%3$s: a ring of fire spreads 5 blocks and pushes foes away. Every 12 s.\n\n"
    "In dungeons its healing counts towards the limit."))
companion_section("contracts", ("仲間を迎える", "Companions"), (
    "仲間の契約書をブロックに使うと仲間が加わる。剣・鉄のツルハシ・金のリンゴと合わせて作ると、職業を指定できる。\n\n"
    "空の契約書を自分の仲間に使うと、そのまま封印して持ち運べる。\n\n"
    "最初は2人まで。仲間の証(空中で使う)で最大6人。",
    "Use a Companion Contract on a block and someone joins you. Craft it with an iron sword, iron pickaxe or golden apple to choose the job.\n\n"
    "Use an Empty Contract on your companion to seal them inside and carry them.\n\n"
    "Two at first; each Party Charter (use it in the air) adds one, up to six."))
companion_section("jobs", ("仲間の職業", "Jobs"), (
    "戦士: 打たれ強い前衛。主人を守って戦う。\n\n鉱夫: ただ一人、鉱石を掘れる。迷宮の罠を光らせる。掘れる新しい鉱石は雷晶だけ。\n\n"
    "僧侶: 一番傷ついた人を回復する。\n\n敵を倒したりして経験値が入り、最大Lv20。Lv5・10・15・20で新しい力を覚える。",
    "Warrior: a sturdy fighter who guards you.\n\nMiner: the only one who mines ores, and shows dungeon traps. Of the new ores, only thunder crystal.\n\n"
    "Priest: heals whoever is hurt the most.\n\nThey gain experience up to Lv 20, learning something new at 5, 10, 15 and 20."))
companion_section("orders", ("指示と世話", "Orders & Care"), (
    "%1$sキー: 指示の輪。追従・待機・採掘・集合・装備を返す。仲間を狙って開くと、その一人だけに命じる。\n\n"
    "右クリック:\n・食べ物: 傷を治す\n・防具や盾: 身につける\n・その他の物: 持たせる\n・素手(押し続ける): 撫でる\n・しゃがんで素手: 装備の画面",
    "%1$s: the order wheel (follow, wait, mine, gather, return gear). Aim at one companion to order only them.\n\n"
    "Right click with:\n- Food: heals them\n- Armour or shield: they wear it\n- Other things: they carry it\n- Empty hand (hold): pat them\n- Sneaking, empty hand: their gear"))
companion_section("revival", ("気絶と蘇生", "Knocked Out"), (
    "仲間は倒されると気絶する。5分以内に「蘇生の羽」(金インゴット4+羽)を使えば、体力半分で起き上がる。\n\n"
    "間に合わないと失う(装備と持ち物はその場に落ちる)。\n\nあなたがゲームにいて、仲間のいる場所が読み込まれている間だけ時間が進む。",
    "A felled companion is only knocked out. Use a Revival Feather (4 gold ingots and a feather) within 5 minutes and they rise at half health.\n\n"
    "Too late and they are lost, leaving their gear behind.\n\nThe clock runs only while you are in the game and their surroundings are loaded."))

section_with_allies("armor", ("迷宮と異界の防具", "Special Armour"), (
    "迷宮ごとの6セットと、武器に合わせた4セット。兜・鎧・脚甲・靴の4点。\n\n"
    "作り方: 作業台の真ん中にダイヤの防具を置き、そのセットの素材で囲む。1セットで主な素材16・副素材4・貴重な素材1。\n\n"
    "エンチャント・名前・傷みは引き継ぎ、装飾は消える。エンチャント済みの物はレシピ本では並ばないので手で置く。修理は主な素材で。\n\n"
    "防御力はダイヤと同じ。強度と耐久はより上で、4点なら吹き飛ばしも2割防ぐ。紫電と血晶は強度がネザライト並み、砂王と霧は守りがネザライト並み、枯王と魂火はネザライト以上で、陽光の強化をした砂王・霧よりも上。\n\n"
    "同じセットを2点・4点そろえると効果が出る。説明の文が緑なら効いている。\n\n"
    "仲間も着られるが、守りだけで、見た目は変わらない。",
    "Six sets of the dungeons and four that go with weapons: helmet, chestplate, leggings and boots.\n\n"
    "Crafting: a diamond piece in the middle of the table, the set's materials around it. A set takes 16 of the first, 4 of the second and 1 rare one.\n\n"
    "Enchantments, name and wear stay; a trim is lost. Put enchanted pieces in by hand. Repair with the first.\n\n"
    "Armour of diamond but tougher; the Sand King's and the Mist Hunter's are as netherite, the last two better, even than those sunlit.\n\n"
    "Wear 2 or 4 of a set for its effects; a green line means it works.\n\n"
    "Companions can wear them, for defence only, and look the same."),
    (("\n\n仲間も着られるが、守りだけで、見た目は変わらない。", ""), ("\n\nCompanions can wear them, for defence only, and look the same.", "")))
section("set_verdant_king", ("緑王の装束", "Verdant King"), (
    "素材(苔むした遺跡): 苔むした石片・苔石の動力核・城塞の王の紋章\n\n"
    "2部位: 罠のダメージが4分の1(ボスの床は別)。毒を受けない。\n\n"
    "4部位: 近くから殴ってきた敵を茨で4秒足止めする。5秒ごと。大きな敵とボスは遅くなるだけ。",
    "Materials (Mossy Ruins): Mossy Shard, Mossy Core, Citadel Crest\n\n"
    "2 pieces: a quarter damage from traps (not a boss's floor); no poison.\n\n"
    "4 pieces: thorns hold whoever strikes you up close for 4 s. Every 5 s. Big foes and bosses are only slowed."))
section("set_sun_iron", ("陽鉄の甲冑", "Sun Iron"), (
    "素材(熾火の砦): 熾火の灰鉄・熾火の炉心・鍛冶王の火種\n\n"
    "2部位: 火と溶岩のダメージを受けない。\n\n"
    "4部位: 近くから殴ってきた敵が8秒燃える(火に強い敵は燃えない)。燃える敵への攻撃は25%増し。\n\n防具そのものは燃えない。",
    "Materials (Ember Fortress): Ember Iron, Ember Core, Forge Spark\n\n"
    "2 pieces: fire and lava do not harm you.\n\n"
    "4 pieces: whoever strikes you up close burns for 8 s (not fireproof foes). You hit the burning 25% harder.\n\nThe armour never burns."))
section("set_prism", ("大晶の甲冑", "Great Prism"), (
    "素材(晶石の霊廟): 霊廟の晶片・霊廟の魂晶・巨像の心晶\n\n"
    "2部位: 吹き飛ばされない。\n\n"
    "4部位: ハート2個分以上の一撃は、結晶が9割防ぐ。砕けた結晶は6秒で生え直す。\n\n6セットで一番長持ち。",
    "Materials (Crystal Mausoleum): Mausoleum Shard, Mausoleum Soul, Colossus Heart\n\n"
    "2 pieces: you cannot be knocked back.\n\n"
    "4 pieces: crystal takes 9 tenths off a blow of 2 hearts or more, then grows again in 6 s.\n\nLasts longest of all."))
section("set_sea_king", ("海王の甲冑", "Sea King"), (
    "素材(大海の雫): 大海の鱗片・潮の核・海竜の宝珠\n\n"
    "2部位: 流れる水やボスの波に押されない。息が切れない。\n\n"
    "4部位: 水中でも潮でも足が鈍らない。攻撃力が15%増し、水に触れていれば50%増し。",
    "Materials (Ocean Droplet): Ocean Scale, Tide Core, Leviathan Pearl\n\n"
    "2 pieces: no flowing water, current or boss's wave pushes you. Your breath never ends.\n\n"
    "4 pieces: no slowing in water or tide; you hit 15% harder, in water 50%."))
section("set_thunder", ("雷晶の装束", "Thunder"), (
    "素材(紫電の一閃): 紫電の晶片・紫電の雷核・騎士王の雷紋\n\n"
    "2部位: 移動が25%速い。\n\n"
    "4部位: 1秒走ると帯電する。3秒以内の直接の一撃に強い雷が落ち、近くの4体にも飛ぶ。",
    "Materials (Violet Flash): Storm Shard, Storm Core, Storm Crest\n\n"
    "2 pieces: a quarter faster on foot.\n\n"
    "4 pieces: run 1 s to charge. A direct blow within 3 s brings lightning, which jumps to 4 foes nearby."))
section("set_umbral", ("冥晶の装束", "Umbral Reaper"), (
    "素材(血晶の魂): 血晶の欠片・血晶の脈核・死神の髑髏\n\n"
    "2部位: 命を吸う結晶と衰弱が効かない。\n\n"
    "4部位: 直接与えたダメージの2割を回復する。迷宮では回復の上限60に数える。",
    "Materials (Crimson Soul): Crimson Shard, Crimson Core, Reaper's Skull\n\n"
    "2 pieces: leech crystals and wither cannot harm you.\n\n"
    "4 pieces: heal a fifth of the damage you deal directly. In dungeons it counts against the 60."))
section("set_sand_king", ("砂王の装束", "Sand King"), (
    "素材: 王墓の鋼片(砂塵の王墓)・番兵の歯車(苔むした都)・大番人の核(大遺跡)\n\n"
    "2部位: 移動が15%速い。鈍足を受けない。\n\n"
    "4部位: 背後からの直接の攻撃が30%増し。敵を倒すと3秒狙われない(ボスは別)。\n\n"
    "砂王の双剣を持つと技の待ち時間が2割減。",
    "Materials: Tomb Steel, Sentinel Gear, Colossus Core\n\n"
    "2 pieces: 15% faster; never slowed.\n\n"
    "4 pieces: +30% from behind. A kill hides you for 3 s (not from bosses).\n\n"
    "+ Twin Blades: 20% shorter waits."))
section("set_mist", ("霧の狩装束", "Mist Hunter"), (
    "素材: 霧の糸(静寂の霧森)・番兵の歯車(苔むした都)・大番人の核(大遺跡)\n\n"
    "2部位: 落下のダメージを受けない。\n\n"
    "4部位: 8マス以上離れた敵に25%増し。近くから殴られると敵を鈍らせる霧が出る(10秒ごと)。\n\n"
    "霧の長弓を持つと技の待ち時間が2割減。",
    "Materials: Mist Thread, Sentinel Gear, Colossus Core\n\n"
    "2 pieces: falls do not harm you.\n\n"
    "4 pieces: +25% from 8 blocks off. Struck up close, a slowing mist rises (10 s).\n\n"
    "+ Mist Longbow: 20% shorter waits."))
section("set_withered_king", ("枯王の甲冑", "Withered King"), (
    "素材: 灰の残り火(灰の荒野)・白枯れの芯(白枯れの森)・近衛の紋章(王城の深淵)\n\n"
    "2部位: 最大体力がハート4個分増える。\n\n"
    "4部位: 周り6マスの敵1体ごとに攻撃10%増し・被ダメージ7%減(5体まで)。\n\n"
    "枯王の大斧を持つと技の待ち時間が2割減。",
    "Materials: Ash Ember, Pale Heartwood, Royal Guard's Crest\n\n"
    "2 pieces: four more hearts.\n\n"
    "4 pieces: per foe within 6 blocks, +10% damage, 7% less taken (5 at most).\n\n"
    "+ his axe: 20% shorter waits."))
section("set_soulfire", ("魂火の法衣", "Soulfire"), (
    "素材: 王城の魂鉄(王城の深淵)・沼の毒牙(蠢く沼原)・近衛の紋章(王城の深淵)\n\n"
    "2部位: 毒・衰弱・弱体化を受けない。\n\n"
    "4部位: 周り10マスの自分と味方を3秒ごとにハート1個回復(迷宮では回復の上限に数える)。味方の被ダメージは3割減。\n\n"
    "魂火の杖を持つと技の待ち時間が2割減。",
    "Materials: Castle Soul Iron, Mire Fang, Royal Guard's Crest\n\n"
    "2 pieces: no poison, wither or weakness.\n\n"
    "4 pieces: heals you and allies near you; allies take 30% less.\n\n"
    "+ Soulfire Staff: 20% shorter waits."))

for attack, names in {"slash": ("斬り払い", "Slash"), "judgment": ("裁き", "Judgment"), "gore": ("突き上げ", "Gore"), "stomp": ("踏みつけ", "Stomp"),
                      "cannon": ("大砲", "Cannon"), "thrust": ("突き", "Thrust"), "tide": ("水柱", "Tide"), "breath": ("水のブレス", "Water breath"), "sweep": ("横薙ぎ", "Sweep"), "slam": ("叩きつけ", "Slam"), "call": ("手下を呼ぶ", "Call to arms"),
                      "flurry": ("連続打ち", "Flurry"), "flash": ("一閃", "Flash"), "bloom": ("翼の開花", "Unfolding wings"), "reap": ("大鎌投げ", "Scythe throw"), "hurl": ("鎖斧投げ", "Axe throw"),
                      "shatter": ("結晶砕き", "Shattering"), "crystals": ("命を吸う結晶", "Leech crystals"),
                      "floor": ("光る床", "Glowing floor"), "sword": ("王の剣", "The king's sword"), "wave": ("魂の波", "Soul wave"),
                      "strike": ("鐘の棒", "Bell hammer"), "toll": ("大鐘", "The great bell"), "gears": ("歯車投げ", "Thrown gears"), "chop": ("振り下ろし", "Chop"),
                      "axe": ("斧投げ", "Thrown axe"), "sandstorm": ("砂嵐", "Sandstorm"), "charge": ("突進", "Charge"), "volley": ("4つの灯", "Four lights"),
                      "blink": ("霧渡り", "Mist step"), "ordeal": ("バリア", "Barrier"),
                      "hammer": ("戦鎚", "War hammer"), "chain": ("引き寄せる鎖", "Dragging chains"), "grow": ("巨大化", "Growing"), "hands": ("巨大な手", "Giant hands"),
                      "eyes": ("壁の目", "Eyes in the walls"), "crosier": ("司教杖", "Crosier"), "pillars": ("降る光", "Falling light"),
                      "rays": ("四色の光線", "Four rays"), "colours": ("四色の裁き", "Judgment of colours"),
                      "shroud": ("闇の衣", "Shroud of darkness"), "claws": ("爪", "Claws"), "lunge": ("跳びかかり", "Lunge"), "devour": ("腹の口", "The mouth in his belly"),
                      "vanish": ("床に沈む", "Through the floor"), "thralls": ("影の手下", "Shades"),
                      "clap": ("挟み込み", "Clap"), "pit_beam": ("払う光線", "Sweeping beam"), "boulder": ("岩投げ", "Boulders"), "rubble": ("落石", "Falling rock"),
                      "half": ("半面なぎ払い", "Half sweep"), "quake": ("両拳の地割れ", "Cracking fists"), "rain": ("瓦礫の雨", "Rain of rubble"),
                      "void_eyes": ("開く目", "Opening eyes"), "doom": ("虚滅の魔眼", "Eye of Ruin"), "blades": ("虚の太刀", "Void blades"),
                      "backstab": ("背後取り", "From behind"), "split": ("分身", "Doubles"), "counter": ("返しの構え", "Counter stance"),
                      "storm": ("千眼の嵐", "Storm of Eyes")}.items():
    TEXT[f"guide.delversrealm.attack.{attack}"] = names

SWEEP = ("前を広く薙ぐ。2回続く。後ろへ回るか、離れる。", "Wide, twice in a row. Get behind it or back off.")
CALL = ("体力2/3から兵士2体、1/3から侍祭も。回復役の侍祭を先に倒す。", "2 soldiers from 2/3 health, a healer too from 1/3. Kill the healer first.")
# what an attack does and how to get out of its way: Boss.java, Seraph.java, SiegeBeast.java, BossHazards.java, BossFight.java
ATTACKS = {
    "ruin_seraph": {
        "slash": ("大剣で前と左右を広く斬る。振りかぶったら後ろへ回るか、離れる。", "Cuts wide to the front and sides. Get behind it or back off as it winds up."),
        "judgment": ("7秒ごとに、狙った相手の足元に光の輪。輪は動かないので、すぐ外へ出る。", "Every 7 s a ring of light under its target. The ring stays put: step out at once.")},
    "crystal_seraph": {
        "slash": ("大剣で前と左右を広く斬る。振りかぶったら後ろへ回るか、離れる。", "Cuts wide to the front and sides. Get behind it or back off as it winds up."),
        "judgment": ("7秒ごとに、正面3マス先の輪から結晶が噴き出す。横か後ろへ回る。", "Every 7 s crystals burst from a ring 3 blocks ahead of it. Go to its side or back.")},
    "ember_siege_beast": {
        "gore": ("角で突き、遠くへ飛ばす。正面に立たず、横へ回る。", "Gores and throws you far. Stay out of its front."),
        "stomp": ("突き上げ2回の次に来る。正面の炎の輪に溶岩が噴き、燃える。横か後ろへ。", "Follows two gores. Lava bursts from the ring before it and burns. Go to its side or back."),
        "cannon": ("5マスより離れると撃つ。着弾点に炎の輪が出るので、外へ出る。近くにいれば撃たない。", "Fired beyond 5 blocks. Leave the ring of fire where it will land, or stay close.")},
    "ruin_knight_lord": {
        "sweep": SWEEP,
        "slam": ("自分の周り6マスすべて。当たる瞬間に跳べば受けない。", "All within 6 blocks. Jump as it lands and it misses you."),
        "call": CALL,
        "floor": ("体力2/3から。光った床から槍が出る。光っていない床へ。", "From 2/3 health. Spikes rise where it glows. Step off.")},
    "crystal_colossus": {
        "sweep": SWEEP,
        "slam": ("正面の輪に落とす。離れた相手にも撃つ。横か後ろへ回るか、跳ぶ。", "Hits the ring before it, near or far. Go to its side or jump."),
        "call": CALL,
        "floor": ("体力2/3から。光った床の槍に当たると足が遅くなる。", "From 2/3 health. Spikes where it glows; they slow you.")},
    "ember_forge_master": {
        "sweep": SWEEP,
        "slam": ("正面の輪に溶岩。当たると燃える。横か後ろへ回るか、跳ぶ。", "Lava in the ring before it sets you alight. Go to its side or jump."),
        "call": CALL,
        "floor": ("体力2/3から。光った床から炎が噴き出し、燃える。", "From 2/3 health. Flames where it glows; they burn.")},
    "ocean_seraph": {
        "thrust": ("槍で正面を遠くまで突く。幅は狭いので、横へ一歩よければ当たらない。", "Its spear reaches far, but only straight ahead. One step aside is enough."),
        "tide": ("7秒ごとに、正面3マス先の光の輪から水柱が噴き出す。横か後ろへ回る。", "Every 7 s water bursts from a ring 3 blocks ahead of it. Go to its side or back.")},
    "ocean_leviathan": {
        "sweep": ("前を広く薙ぐ。2回続く。後ろへ回るか、離れる。", "Wide, twice in a row. Get behind it."),
        "slam": ("正面の輪に水柱。2/3からは水の輪も広がる。跳んでかわす。", "A ring before it. From 2/3 jump the wave."),
        "breath": ("遠くの光る扇形を薙ぐ。足元か外へ。1/3からは2連続。", "Sweeps the glow. Get close. Twice at 1/3."),
        "call": ("2/3から兵士2体、1/3から侍祭も。侍祭を先に倒す。", "2 soldiers from 2/3, a healer from 1/3."),
        "floor": ("2/3から水柱、1/3から大波も。光らない床へ。大波は跳べる。", "Geysers at 2/3, a wave at 1/3. Avoid glow.")},
    "storm_seraph": {
        "thrust": ("槍で正面を遠くまで突く。幅は狭いので、横へ一歩よければ当たらない。", "Its spear reaches far, but only straight ahead. One step aside is enough."),
        "judgment": ("7秒ごとに、正面の3つの輪へ雷が落ちる。すぐ足元へ入るか、後ろへ回る。", "Every 7 s lightning strikes three rings ahead of it. Go right up to it or behind it.")},
    "storm_swordmaster": {
        "sweep": ("鉄球で前を広く薙ぐ。離れる。", "Wide. Back off."),
        "flurry": ("正面へ3回。最後は遠くまで。", "Three blows ahead."),
        "slam": ("正面の輪に落とす。2/3からは広がる電流の輪を跳ぶ。", "The ring ahead. From 2/3 jump the current."),
        "flash": ("光る2本の線を駆け抜ける。横へ避け、線に戻らない。", "Rushes down two lines. Get off them; bolts follow."),
        "call": ("2/3から兵士、1/3から侍祭。", "Soldiers, then a healer."),
        "floor": ("2/3から落雷。1/3からは床の半分ずつ。光らない床へ。", "Bolts. At 1/3 half the floor, then the rest.")},
    "blood_seraph": {
        "bloom": ("翼で身を包む間は傷が3割になる。開くと周り3.6マスを裂くので、輪の外へ出て待つ。", "Wrapped in its wings it takes only 30%. Then they open: wait outside the ring."),
        "reap": ("大鎌を投げ、行きと帰りで2回当たる。光る線の外へ、横によける。", "Throws its scythe, which hits going out and coming back. Step sideways out of the lines.")},
    "blood_reaper": {
        "sweep": ("正面へ地割れの列。2/3から長く、1/3から3方向。横へ。", "Spikes ahead, 3 rows at 1/3. Go aside."),
        "hurl": ("離れると鎖斧を投げ、当たると引き寄せる。横へ一歩。", "Hooks the far. Take one step aside."),
        "shatter": ("左右に柱が落ちる。背の結晶が無い約1秒は1.5倍効く。", "Pillars beside him. Then hit: 1.5x."),
        "crystals": ("2/3から手下と命を吸う結晶。結晶を先に壊す。", "From 2/3, with helpers. Break them."),
        "floor": ("2/3から光る床に棘。光らない床へ。", "From 2/3. Spikes where it glows.")},
    "abyss_royal_guard": {
        "slash": ("大鉈で前と左右を広く斬る。振りかぶったら後ろへ回るか、離れる。", "Cuts wide to the front and sides. Get behind it or back off as it winds up."),
        "thrust": ("青い2本線の間を7.5マス先まで貫き、衰弱させる。線の外へ、横によける。体力が半分を切ると、狙い直して2回続ける。", "Thrusts 7.5 blocks between blue lines; it withers. Step aside. Twice below half health.")},
    "abyss_king": {
        "sword": ("前を薙ぐ。全ての攻撃に衰弱。", "Wide. All withers you."),
        "flurry": ("正面へ3回。最後は遠くまで。", "Three ahead, far."),
        "slam": ("足元の輪の外へ。2/3からは床を走る裂け目の間に立つ。", "Leave ring and cracks."),
        "wave": ("胸の火から広がる輪を跳ぶ。段階ごとに1つ増える。", "Jump each ring."),
        "floor": ("光る床に槍。2/3から輪、1/3から帯の形。光らない床へ。", "Step off the glow."),
        "call": ("2/3から兵士、1/3から司祭。", "Soldiers, then a priest.")},
    "bell_warden": {
        "strike": ("前を大きく打つ。振りかぶったら離れる。", "A wide blow ahead. Back off as it winds up."),
        "toll": ("大鐘を置く。下にいると潰される。鳴った後の広がる輪は跳ぶ。当たると足が鈍る。", "Sets down its bell: get out from under. Jump the ring it sends; it slows you.")},
    "clockwork_regent": {
        "sweep": ("長針で前を薙ぐ。2段階目からは突きが続く。", "Sweeps with the long hand. Later a thrust follows."),
        "thrust": ("短針で2本線の間を突く。横へ。", "Stabs between two lines. Step aside."),
        "gears": ("歯車を転がす。1・3・5枚と増える。線の間へ。", "Rolls 1, 3, then 5 gears. Stand between."),
        "ordeal": ("75%と40%で無敵。大砲(右クリックで乗り左で撃つ)で飛ぶ核を45秒以内に全部壊す。", "At 75% and 40% use a cannon (right to board, left to fire) on every core in 45 s.")},
    "jackal_executioner": {
        "chop": ("正面に斧を振り下ろす。横か後ろへ。", "Chops ahead. Go to its side or back."),
        "axe": ("離れると斧を投げる。光る線の外へ。人は貫き、壁で止まる。", "Hurls its axe at the far. Leave the line.")},
    "trial_pharaoh": {
        "sweep": ("前を広く薙ぐ。離れる。", "Wide. Back off."),
        "slam": ("正面に杖を突き、砂の輪。外へ。", "A ring of sand. Get out."),
        "call": ("2段階目から刃兵と呪術師を呼ぶ。", "Later calls blades and a priest."),
        "sandstorm": ("離れると扇形の砂嵐。扇の外へ。", "A fan of sand at the far. Leave it."),
        "ordeal": ("75%と40%で無敵。呼んだ手下を45秒以内に全部倒す。", "At 75% and 40%: kill all in 45 s.")},
    "antler_keeper": {
        "chop": ("灯籠の鎚を正面に振り下ろす。横か後ろへ。", "Smashes ahead. Go to its side or back."),
        "charge": ("離れると2本線の間を突進する。線の外へ。", "Charges between two lines. Get off them.")},
    "mist_sovereign": {
        "sweep": ("長柄で前を薙ぐ。離れる。", "Wide. Back off."),
        "volley": ("4つの灯を放つ。床の炎の線の間に立つ。", "Four lights. Stand between the flames."),
        "blink": ("霧になって背後に現れる。すぐ振り向く。", "Appears behind you. Turn at once."),
        "ordeal": ("75%と40%で姿を消す。大灯籠を右手に持つ影が本物。その前の灯籠を右クリック。偽物の前を灯すと全部消える。", "Hides at 75% and 40%. The real shape holds its lantern in its right hand: light the lantern before it.")},
    "gaoler_king": {
        "hammer": ("正面に戦鎚。横か後ろへ。", "Go around him."),
        "slam": ("床を突く。広がる輪は跳ぶ。", "Jump the ring."),
        "chain": ("離れると鎖。2本線の外へ。", "Leave its two lines."),
        "grow": ("半分で巨大化。顔は攻撃が半減、口の火は中央を通る。", "At half. The mask halves blows."),
        "hands": ("壁から来る手を殴る。床に置いた間が好機。", "Hit them on the floor."),
        "eyes": ("壁の目の細い線から離れる。撃つと閉じる。", "Leave their lines. Shoot them shut.")},
    "judgment_archbishop": {
        "crosier": ("正面を杖で打つ。横か後ろへ。", "Go around him."),
        "pillars": ("足元の色の輪から出る。直後に光が落ちる。", "Leave the coloured rings."),
        "rays": ("扇形に4本。細い線の間に立つ。2回目はずれる。", "Stand between the thin lines."),
        "colours": ("75%と40%で高台へ。真上から見た床で、示された色へ移る。他の色は燃える。全員無傷なら長く動けない。", "At 75% and 40%. Go to the colour he shows: the rest burns. If nobody burns he is stunned.")},
    "light_eater": {
        "shroud": ("衣の間は無敵。四隅の火を台へ運び、光の輪で焼く。", "Burn it off with holy fire."),
        "claws": ("前を薙ぐ。火を持つ人を狙う。", "They put out your flame."),
        "slam": ("床を叩く。輪は跳ぶ。", "Jump the ring."),
        "lunge": ("2本線の外へ。", "Leave its two lines."),
        "devour": ("吸って噛む。柱の陰へ。", "Hide behind a pillar."),
        "vanish": ("炎の輪から出る。", "Leave the burning ring."),
        "thralls": ("半分から。灯りで焼ける。", "At half. Light burns them.")},
    "void_giant": {
        "slam": ("円を出て、広がる輪は跳ぶ。", "Leave it, jump the ring."),
        "sweep": ("穴の縁に寄れば腕の下。", "Safe by the pit's edge."),
        "clap": ("2つの円を避け、輪は跳ぶ。", "Leave both, jump the ring."),
        "pit_beam": ("光る帯の外か、岩の陰へ。", "Leave the band or hide."),
        "boulder": ("外れた岩は残り、盾になる。", "Missed rocks are cover."),
        "rubble": ("床の影の印から出る。", "Leave the shadows.")},
    "void_titan": {
        "half": ("足元か、一番遠くへ逃げる。", "At his feet, or far off."),
        "stomp": ("円を出て、3つの輪を跳ぶ。", "Jump all three rings."),
        "quake": ("割れ目の間へ逃げる。", "Stand between cracks."),
        "rain": ("床の印を避けて走り回る。", "Keep off the marks."),
        "void_eyes": ("開いた目を大砲で撃つ。", "Shoot them by cannon."),
        "doom": ("音が2回したら走る。", "Two thumps: run!")},
    "void_lord": {
        "blades": ("遅れて来る斬りに注意。", "Some cuts come late."),
        "charge": ("線を避ける。残像は爆発する。", "Afterimages burst."),
        "backstab": ("光った床に出るので離れる。", "Leave the lit floor."),
        "split": ("影がある方が本物。", "Only he casts a shadow."),
        "counter": ("構えている間は手を出さない。", "Do not strike his guard."),
        "storm": ("回る光線、輪、本物の光の円へ。", "Beams, rings, true light.")},
}
section("void_giant_guide", ("巨体の攻略", "Against the Colossus"), (
    "攻撃が通るのは顔と手だけ。ふだんは殻が硬く、手は3割、顔は半分しか効かない。\n\n叩きつけの後の6秒は殻が割れ、全部通る。床の手か、下がった顔を狙おう。\n\n外れた岩は残る(5つまで)。光線を防ぐ盾になる。\n\n体力を2/3削ると床が崩れる。落ちても傷は受けない。",
    "Only his face and hands can be hit. The shell lets through 30% on a hand, 50% on the face.\n\nFor 6 seconds after a slam it cracks. Go for the hand on the floor or the lowered face.\n\nRocks that miss stay (up to 5) and block the beam.\n\nAt two thirds of his health the floor breaks. The fall does not hurt."))
section("void_titan_guide", ("完全体の攻略", "Against the Unbound"), (
    "剣も弓も効かない。攻撃の後、膝に手をつく間に目が開く。4つの大砲で撃とう(装填1.5秒)。目を1つ撃つごとに傷を与え、手も攻撃できる。開いた目を全部撃つと膝をつき、頭と手を長く攻撃できる。\n\n足元と背後では風に押し返される。\n\n【虚滅の魔眼】視点が固定され、太い光線を3回(怒ると4回)撃つ。撃つ直前に狙いが止まる。音が2回したら横へ走る。当たった床は20秒抜け、落ちると大きな傷を受けて吹き上げられる。撃ち終わると目が開く。\n\n体力を半分削ると姿が変わる。",
    "Swords and bows do nothing. After each attack he leans on his knees and eyes open: shoot them with the 4 cannons (1.5 s to load). Each eye hurts him and opens his hands for a while. Shoot every open eye and he kneels, head and hands open to you.\n\nA wind pushes you back near his feet and behind him.\n\n[Eye of Ruin] The view is held while he fires 3 great beams (4 when angry). The aim stops just before. Two thumps: run aside. Floor that is hit falls away for 20 s; falling in hurts badly and throws you back up. Then eyes open.\n\nAt half health he changes."))
section("void_lord_guide", ("凝縮体の攻略", "Against the Condensed"), (
    "剣も弓もふつうに効く。体力は完全体の残り(半分)から。\n\n・返しの構えに攻撃すると反撃される。構えが解けた隙を狙う\n・分身は影がある方が本物。当てると膝をつく\n・続けて何度も当てると背後へ回る\n・体力を半分削ると怒る\n\n【千眼の嵐】宙に浮いて無敵になる。回る光線は止まって戻る。次に輪を跳び、最後は部屋中が爆発する。本物の光の柱(澄んだ音)の円に入ろう。終わると疲れて隙ができる。\n\n倒すと壁が消え、帰りの門が開く。",
    "Weapons work as usual; he goes on from the half he has left.\n\n- Strike his counter stance and he pays you back. Wait for the opening\n- Among doubles only he casts a shadow; hit him and he kneels\n- Hit him many times running and he is behind you\n- At half health he is angry\n\n[Storm of Eyes] He rises, untouchable. The turning beams stop and turn back. Then jump the rings, and at last the whole room bursts: stand in the true pillar of light (it rings clear). Then he is spent.\n\nWhen he falls the walls go and the way home opens."))

for boss, attacks in ATTACKS.items():
    for attack, text in attacks.items():
        TEXT[f"guide.delversrealm.boss.{boss}.{attack}"] = text

for i, lang in enumerate(("ja_jp", "en_us")):
    path = os.path.join(ASSETS, "lang", f"{lang}.json")
    with open(path, encoding="utf-8") as f:
        table = json.load(f)
    for old in ("hint", "attack.wrath", "boss.abyss_king.wrath", "abyssal_dungeons.title", "abyssal_dungeons.body"):
        table.pop(f"guide.delversrealm.{old}", None)
    for moved in COMPANION:
        table.pop(moved, None)
    table.update({key: value[i] for key, value in TEXT.items()})
    write(path, table)
    path = os.path.join(COMPANION_ASSETS, "lang", f"{lang}.json")
    with open(path, encoding="utf-8") as f:
        table = json.load(f)
    table.update({key: value[i] for key, value in COMPANION.items()})
    write(path, table)
print(len(TEXT), "guide texts written,", len(COMPANION), "for the companions")
