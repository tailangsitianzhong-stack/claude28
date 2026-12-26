#!/usr/bin/env python3
"""Generates the data of the weapons of the realms (Phases 4-2, 6-3, 7-3, 7-7 and 11-1 to 11-4): recipes, tags and names.
What the weapons do is in com.delversrealm.item.RealmWeapons. Their models and pictures are made by somebody else
(docs/WEAPON_MODELS.md); the sources are in models/weapons/.

    python3 tools/gen_weapons.py
"""
import json, os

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


# ------------------------------------------------------------------ recipes: blade, guard and hilt above one another
# (how the parts are made is in gen_weapon_parts.py)
WEAPONS = {"thunder_sword": ("thunder_blade", "thunder_guard", "thunder_hilt"),
           "sun_greatsword": ("sun_blade", "sun_guard", "sun_hilt"),
           "umbral_scythe": ("umbral_blade", "umbral_joint", "umbral_shaft"),
           "poseidon_trident": ("trident_prongs", "trident_collar", "trident_shaft"),
           "verdant_whip": ("verdant_lash", "verdant_crown", "verdant_grip"),
           "prism_hammer": ("prism_head", "prism_band", "prism_handle"),
           "sand_king_twinblades": ("sand_blades", "sand_guards", "sand_hilts"),
           "mist_longbow": ("mist_string", "mist_pearl", "mist_limbs"),
           "withered_king_axe": ("king_axe_head", "king_axe_vortex", "king_axe_haft"),
           "soulfire_staff": ("soulfire_claws", "soulfire_orb", "soulfire_haft")}
for name, (blade, guard, hilt) in WEAPONS.items():
    write(f"{DATA}/recipe/{name}.json", {"type": mc("crafting_shaped"), "category": "equipment", "pattern": ["B", "G", "H"],
          "key": {"B": mod(blade), "G": mod(guard), "H": mod(hilt)}, "result": {"id": mod(name)}})

# ------------------------------------------------------------------ tags
# The greatsword, the hammer, the twin blades and the axe strike all around by themselves, and the staff nobody, so they are no "swords" (those sweep), but take the same enchantments.
write("data/minecraft/tags/item/swords.json", {"values": [mod("thunder_sword"), mod("umbral_scythe"), mod("poseidon_trident"), mod("verdant_whip")]})
# the longbow takes what bows do (but Infinity, see MistBow)
write("data/minecraft/tags/item/enchantable/bow.json", {"values": [mod("mist_longbow")]})
write("data/minecraft/tags/item/enchantable/melee_weapon.json", {"values": [mod("sun_greatsword"), mod("prism_hammer"), mod("sand_king_twinblades"), mod("withered_king_axe"), mod("soulfire_staff")]})
# gen_armor.py puts the armour in here too: only add what is missing
durability = json.load(open(os.path.join(ROOT, "data/minecraft/tags/item/enchantable/durability.json"), encoding="utf-8"))["values"]
write("data/minecraft/tags/item/enchantable/durability.json", {"values": durability + [i for i in map(mod, ("sun_greatsword", "prism_hammer", "sand_king_twinblades", "mist_longbow", "withered_king_axe", "soulfire_staff")) if i not in durability]})
write("data/c/tags/item/tools/melee_weapon.json", {"values": [mod(n) for n in WEAPONS]})

# ------------------------------------------------------------------ names
NAMES = {
    "ja_jp": {"thunder_sword": "雷晶の剣",
              "thunder_sword.lore1": "左クリック: 斬る（押しっぱなしで連続）",
              "thunder_sword.lore2": "右クリック: 狙った相手へ瞬間移動して斬り、元の場所へ戻る（12ブロックまで・4秒ごと）",
              "thunder_sword.lore3": "4回当てるごとに、周りの3体まで雷が飛ぶ",
              "thunder_sword.lore4": "%2$s キー: 3ブロック前へ五連の瞬間斬りと、とどめの一撃（10秒ごと）",
              "thunder_sword.lore5": "%3$s キー: 15秒間雷をまとい、もう一度押すたびに5ブロック瞬間移動して斬る（45秒ごと）",
              "sun_greatsword": "陽鉄の大剣",
              "sun_greatsword.lore1": "左クリック: 横薙ぎと返し（押しっぱなしで連続）",
              "sun_greatsword.lore2": "右クリック長押し: 振り上げて力を溜め、離すと叩きつける",
              "sun_greatsword.lore3": "%s キー: ゲージ満タンで炎を解放し、8秒間、刃が伸びる",
              "sun_greatsword.lore4": "攻撃を当てるとゲージが溜まる",
              "sun_greatsword.lore5": "%2$s キー: 跳んで叩きつけ、前へ溶岩の亀裂を走らせる。炎をまとうと長くなる（12ブロック・10秒ごと）",
              "sun_greatsword.lore6": "%3$s キー長押し: 力を溜め、離すと狙った方向へ超巨大な斬撃（最大20ブロック・12秒ごと）",
              "umbral_scythe": "冥晶の大鎌",
              "umbral_scythe.lore1": "左クリック: 薙ぎ払う（押しっぱなしで連続）",
              "umbral_scythe.lore2": "右クリック: 狙った方向へ幅広の斬撃を飛ばす（24ブロックまで・1秒ごと）",
              "umbral_scythe.lore3": "倒すと体力が2ハート回復する",
              "umbral_scythe.lore4": "%2$s キー長押し: 周りを振り回し、離すと投げる。弧を描いて戻る（12秒ごと）",
              "umbral_scythe.lore5": "%3$s キー長押し: 力を溜め、離すと巨大な斬撃。最大まで溜めると5つに分かれる（12秒ごと）",
              "poseidon_trident": "ポセイドンの三叉槍",
              "poseidon_trident.lore1": "左クリック: 突く（一直線に貫く・押しっぱなしで連続）",
              "poseidon_trident.lore2": "右クリック: 投げる。当たった所で水が弾け、手元へ戻る（28ブロックまで・3秒ごと）",
              "poseidon_trident.lore3": "%s キー: 水をまとって突進し、最後に水を弾けさせる（約9ブロック・6秒ごと）",
              "poseidon_trident.lore4": "持っている間は、水の中でも足が鈍らない",
              "verdant_whip": "緑王の鞭",
              "verdant_whip.lore1": "左クリック: 前をまっすぐ打つ（6ブロックまで・押しっぱなしで連続）",
              "verdant_whip.lore2": "%2$s キー: 左右に広く薙ぎ払う。 %3$s キー: 5連の乱れ打ち（5秒ごと）",
              "verdant_whip.lore3": "先端（4ブロックより先）で打つと威力1.4倍",
              "verdant_whip.lore4": "右クリック: 狙った敵を蔓で引き寄せる。大きな敵へは自分が飛びつく（10ブロックまで・3秒ごと）",
              "prism_hammer": "大晶の金槌",
              "prism_hammer.lore1": "左クリック: 横に殴り、大きく吹き飛ばす（押しっぱなしで連続）",
              "prism_hammer.lore2": "%2$s キー: 地面へ叩きつけ、周りの敵を打ち上げる（威力1.5倍）",
              "prism_hammer.lore3": "右クリック長押し: 力を溜め、離すと狙った方へ衝撃波。最大まで溜めると結晶の列が走る（6〜14ブロック）",
              "prism_hammer.lore4": "溜めている間は結晶に守られ、受けるダメージが半分",
              "sand_king_twinblades": "砂王の双剣",
              "sand_king_twinblades.lore1": "左クリック: 左右交互の速い斬り（押しっぱなしで連続）",
              "sand_king_twinblades.lore2": "背後から斬ると威力1.5倍",
              "sand_king_twinblades.lore3": "右クリック: 砂に消え、狙った敵の背後へ回って斬る（10ブロックまで・5秒ごと）",
              "sand_king_twinblades.lore4": "%1$s キー: 8連の乱れ斬りと、とどめの一撃（10秒ごと）",
              "sand_king_twinblades.lore5": "%2$s キー: 砂煙を巻き上げ、周り8ブロックの敵の狙いを4秒間外す（ボスを除く・15秒ごと）",
              "sand_king_twinblades.lore6": "%3$s キー: 両方の刃を投げる。弧を描いて戻り、行きと帰りに当たる（約9ブロック・8秒ごと）",
              "mist_longbow": "霧の長弓",
              "mist_longbow.lore1": "右クリック長押し: 霧の矢を引き絞り、離すと放つ。矢はいらない（48ブロックまで）",
              "mist_longbow.lore2": "引ききると威力が最大（途中で離すと弱い）",
              "mist_longbow.lore3": "左クリック: 弓で払い、近い敵を離す（押しっぱなしで連続）",
              "mist_longbow.lore4": "%1$s キー: 狙った所に矢の雨を降らせる（24ブロックまで・12秒ごと）",
              "mist_longbow.lore5": "%2$s キー: 後ろへ跳びながら強い矢を放つ（5秒ごと）",
              "mist_longbow.lore6": "%3$s キー: 当たった所に霧を張る矢。中の敵は歩みが鈍る（7秒間・15秒ごと）",
              "withered_king_axe": "枯王の大斧",
              "withered_king_axe.lore1": "左クリック: 大振り。前の敵すべてに同じ威力で当たる（押しっぱなしで連続）",
              "withered_king_axe.lore2": "右クリック長押し: 押している間回り続け、周りの敵を斬る（離してから4秒で再使用）",
              "withered_king_axe.lore3": "%1$s キー: 前へ根を走らせ、敵の足を約3秒止める（5ブロック・10秒ごと）",
              "withered_king_axe.lore4": "%2$s キー: 守りを砕く一撃（威力1.8倍・8秒ごと）",
              "withered_king_axe.lore5": "砕かれた敵は盾を5秒使えず、防具の守りを8秒失う（ボスは半分）",
              "withered_king_axe.lore6": "%3$s キー: 頭の上から投げる。行きと帰りに当たって戻る（約9ブロック・8秒ごと）",
              "soulfire_staff": "魂火の杖",
              "soulfire_staff.lore1": "左クリック: 敵を少し追いかける火の玉（押しっぱなしで連続）",
              "soulfire_staff.lore2": "右クリック: 狙った所に火柱を立てる（16ブロックまで・約3秒燃える・6秒ごと）",
              "soulfire_staff.lore3": "%1$s キー: 自分と周り4ブロックの味方を回復する（20秒ごと）",
              "soulfire_staff.lore4": "%2$s キー: 自分と周り8ブロックの味方の攻撃力を3割上げる（11秒間・25秒ごと）",
              "soulfire_staff.lore5": "%3$s キー: 炎の輪が周りへ広がり、敵を焼いて遠ざける（約5ブロック・12秒ごと）",
              "soulfire_staff.lore6": "剣のエンチャントが火の玉に効く"},
    "en_us": {"thunder_sword": "Thunder Sword",
              "thunder_sword.lore1": "Left click: slash (hold to go on)",
              "thunder_sword.lore2": "Right click: blink to whoever you aim at, strike and return (up to 12 blocks, every 4 s)",
              "thunder_sword.lore3": "Every 4th hit sends lightning into up to 3 others nearby",
              "thunder_sword.lore4": "%2$s key: five instant cuts 3 blocks ahead, then a final blow (every 10 s)",
              "thunder_sword.lore5": "%3$s key: lightning surrounds you for 15 s; each further press blinks 5 blocks and cuts (every 45 s)",
              "sun_greatsword": "Sun Greatsword",
              "sun_greatsword.lore1": "Left click: swing to and fro (hold to go on)",
              "sun_greatsword.lore2": "Hold right click: raise it to gather force; let go to slam it down",
              "sun_greatsword.lore3": "%s key: with a full gauge, lengthen the blade with fire for 8 s",
              "sun_greatsword.lore4": "Blows that land fill the gauge",
              "sun_greatsword.lore5": "%2$s key: leap and slam; a crack full of lava runs ahead, farther while aflame (12 blocks, every 10 s)",
              "sun_greatsword.lore6": "Hold %3$s key: gather force; let go to send a colossal cut where you aim (up to 20 blocks, every 12 s)",
              "umbral_scythe": "Umbral Scythe",
              "umbral_scythe.lore1": "Left click: sweep (hold to go on)",
              "umbral_scythe.lore2": "Right click: send a wide cut flying where you aim (up to 24 blocks, every second)",
              "umbral_scythe.lore3": "Each kill restores 2 hearts",
              "umbral_scythe.lore4": "Hold %2$s key: whirl it around you; let go to throw it out and back (every 12 s)",
              "umbral_scythe.lore5": "Hold %3$s key: gather force; let go to send a great cut, which at full force breaks into five (every 12 s)",
              "poseidon_trident": "Poseidon's Trident",
              "poseidon_trident.lore1": "Left click: thrust through all in line (hold to go on)",
              "poseidon_trident.lore2": "Right click: throw it; it bursts where it strikes and returns (up to 28 blocks, every 3 s)",
              "poseidon_trident.lore3": "%s key: rush ahead in a torrent that bursts at the end (about 9 blocks, every 6 s)",
              "poseidon_trident.lore4": "Water does not slow whoever holds it",
              "verdant_whip": "Whip of the Verdant King",
              "verdant_whip.lore1": "Left click: a lash straight ahead (up to 6 blocks, hold to go on)",
              "verdant_whip.lore2": "%2$s key: a wide sweep. %3$s key: a flurry of five (every 5 s)",
              "verdant_whip.lore3": "Its tip, from 4 blocks on, strikes 1.4 times as hard",
              "verdant_whip.lore4": "Right click: pull a foe close with a vine, or fly to a big one (up to 10 blocks, every 3 s)",
              "prism_hammer": "Great Prism Hammer",
              "prism_hammer.lore1": "Left click: a blow across that knocks foes far away (hold to go on)",
              "prism_hammer.lore2": "%2$s key: a blow on the ground that throws up all around (1.5 times as hard)",
              "prism_hammer.lore3": "Hold right click: gather force; let go to send a wave where you aim, with rows of crystal at full force (6 to 14 blocks)",
              "prism_hammer.lore4": "While gathering, crystal halves the damage you take",
              "sand_king_twinblades": "Sand King's Twin Blades",
              "sand_king_twinblades.lore1": "Left click: quick cuts from either side (hold to go on)",
              "sand_king_twinblades.lore2": "Cuts from behind do 1.5 times the damage",
              "sand_king_twinblades.lore3": "Right click: vanish into sand and strike your target from behind (up to 10 blocks, every 5 s)",
              "sand_king_twinblades.lore4": "%1$s key: eight wild cuts, then a final blow (every 10 s)",
              "sand_king_twinblades.lore5": "%2$s key: a cloud of sand; foes within 8 blocks lose you for 4 s (not bosses, every 15 s)",
              "sand_king_twinblades.lore6": "%3$s key: throw both blades; they strike on their way out and back (about 9 blocks, every 8 s)",
              "mist_longbow": "Mist Longbow",
              "mist_longbow.lore1": "Hold right click: draw an arrow of mist; let go to shoot. Needs no arrows (up to 48 blocks)",
              "mist_longbow.lore2": "Strongest when drawn all the way",
              "mist_longbow.lore3": "Left click: swipe with the bow to keep foes off (hold to go on)",
              "mist_longbow.lore4": "%1$s key: a rain of arrows where you aim (up to 24 blocks, every 12 s)",
              "mist_longbow.lore5": "%2$s key: leap back with a strong shot (every 5 s)",
              "mist_longbow.lore6": "%3$s key: an arrow that leaves a mist; foes in it are slow (7 s, every 15 s)",
              "withered_king_axe": "Axe of the Withered King",
              "withered_king_axe.lore1": "Left click: a great swing that hits everybody in front equally hard (hold to go on)",
              "withered_king_axe.lore2": "Hold right click: spin it and cut all around (again 4 s after letting go)",
              "withered_king_axe.lore3": "%1$s key: a root runs ahead and holds foes for about 3 s (5 blocks, every 10 s)",
              "withered_king_axe.lore4": "%2$s key: a blow that shatters their guard (1.8 times as hard, every 8 s)",
              "withered_king_axe.lore5": "They cannot use shields for 5 s, and armour is of no use for 8 s (by half for bosses)",
              "withered_king_axe.lore6": "%3$s key: throw it over your head; it strikes on its way out and back (about 9 blocks, every 8 s)",
              "soulfire_staff": "Soulfire Staff",
              "soulfire_staff.lore1": "Left click: a ball of fire that seeks foes a little (hold to go on)",
              "soulfire_staff.lore2": "Right click: a pillar of fire where you aim (up to 16 blocks, burns for 3 s, every 6 s)",
              "soulfire_staff.lore3": "%1$s key: heals you and allies within 4 blocks (every 20 s)",
              "soulfire_staff.lore4": "%2$s key: you and allies within 8 blocks hit 30 percent harder (11 s, every 25 s)",
              "soulfire_staff.lore5": "%3$s key: a ring of fire spreads, burns foes and pushes them away (about 5 blocks, every 12 s)",
              "soulfire_staff.lore6": "Its fire takes the enchantments of swords"},
}
# lines of text no longer in use
OLD = [f"item.{MOD}.{w}.lore" for w in ("thunder_sword", "sun_greatsword", "umbral_scythe")]
for lang, names in NAMES.items():
    path = f"{ASSETS}/lang/{lang}.json"
    write(path, {**{k: v for k, v in json.load(open(os.path.join(ROOT, path), encoding="utf-8")).items() if k not in OLD}, **{f"item.{MOD}.{k}": v for k, v in names.items()}})
