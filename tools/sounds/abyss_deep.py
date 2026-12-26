"""
Those of the three dungeons of the abyss: what each of the fifteen does that its family has no sound for, and the three
masters at the end of them, the Gaoler King with his hands and the eyes in his walls, the Archbishop and the Eater of Lights.
"""
import numpy as np
import kit
from kit import *
from book import sound
from keen import snap, shing
from skills import creak, flame, gathering, souls, water, wind
from families import T, bowed, chimes, cry, links, silk
from monster_moves import blow, hit_, one, shot, swing, tell, twang
from boss_kit import Of, chain, heartbeat, inside, swell, throat_of, tramp


def strings(sec, pitches, shape, shake=5.5, sinks=1.0):
    return mix(*[(0.012 * i, 1.0 - 0.18 * i, bowed(sec, p, shape, shake + 0.4 * i, sinks)) for i, p in enumerate(pitches)])


def organ(sec, pitches, shape):
    """Pipes: many together that do not tire."""
    parts = []
    for p in pitches:
        for ratio, loud in ((1.0, 1.0), (2.0, 0.45), (3.0, 0.25), (4.0, 0.14), (1.005, 0.5)):
            parts.append((0.0, loud, kit.tone(sec, p * ratio, drift=0.002)))
    return unit(mix(*parts)) * shape


def candles(sec, shape):
    return mix((0.0, 1.0, flame(sec, 300, 1200, 140.0) * shape), (0.0, 0.4, kit.crackle(sec, 90.0, 3200.0) * shape))


def thud(weight=1.0, deep=1.0):
    return mix((0.0, 1.0, kit.blow(weight, 1.2)), (0.01, 0.9, kit.boom(1.1, 120 * deep, 36 * deep, 0.3)))


# ================================================================== the abyssal gaol

@tell("gaol_arbalist.shoot", 20, "弩が巻き上げられる", "A great crossbow is cranked")
def arbalist_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, kit.ratchet(sec * 0.85, 8, 22, 0.7, 1.3, 0.25)), (0.0, 0.4, creak(sec, 70, 190) * rise(sec, 1.2)), (sec - 0.12, 0.8, kit.clank(0.12, 900, 0.02, 0.7)))


@blow("gaol_arbalist.shoot", "太い矢が放たれる", "A heavy bolt flies")
def arbalist_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, twang(0.35, 130 + 8 * v, 0.07)), (0.0, 0.7, kit.clank(0.25, 420 + 40 * v, 0.03, 0.6)), (0.02, 0.8, shot(0.3, v, 400, 1900)))


@tell("gaol_chaplain.heal", 8, "教誨師が唱える", "The chaplain mutters")
def chaplain_tell(v):
    sec = 8 * T
    return mix((0.0, 0.8, throat_of(sec, [(0, 98), (sec, 116)], ((((0, 400), (sec, 560)), 0.4, 1.0), (((0, 900), (sec, 800)), 0.4, 0.6)), rise(sec, 1.0), 0.3, 0.4)), (0.0, 0.7, links(sec, 7, 1.7) * rise(sec, 1.0)))


@blow("gaol_chaplain.heal", "鍵束が鳴り傷が塞がる", "Keys ring, wounds close", -13.0)
def chaplain_blow(v):
    return room(mix((0.0, 0.8, links(0.3, 9, 2.0 + 0.1 * v)), (0.03, 1.0, kit.choir(0.8, (196, 233, 294), fall(0.8, 0.03, 0.22), 5.0)), (0.0, 0.6, kit.bell(0.9, 392.0, 0.25))), 0.5, 0.22)


@tell("gaol_brute.slam", 24, "鉄球が唸りを上げる", "An iron ball is swung up", "big_tell")
def brute_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, links(sec, 60, 0.75) * rise(sec, 1.0)), (0.0, 0.8, wind(sec, 90, 520, sec * 0.95) * rise(sec, 1.6)), (0.1, 0.5, cry(sec - 0.1, ((0, 44), (sec - 0.1, 78)), 300, 560, 1300, rise(sec - 0.1, 1.3), 0.7, 0.45)))


@blow("gaol_brute.slam", "鉄球が床を砕く", "The iron ball breaks the floor", -5.5)
def brute_blow(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, thud(1.0, 0.9)), (0.0, 0.8, kit.clank(0.9, 140 + 10 * v, 0.16, 0.55, 1.4)), (0.03, 0.6, links(0.7, 20, 0.8) * fall(0.7, 0.005, 0.25)), (0.03, 0.6, kit.rubble(1.2, 30, 0.7)), tail=0.55, wetness=0.18)


@tell("gaol_captain.swing", 13, "矛槍が引き絞られる", "A halberd is drawn back", "big_tell")
def captain_swing_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, kit.scrape(sec, 500, 2000) * rise(sec, 2.0)), (0.0, 0.6, links(sec, 14, 1.0) * rise(sec, 1.0)), (0.0, 0.4, wind(sec, 180, 700, sec * 0.9) * rise(sec, 1.4)))


@blow("gaol_captain.swing", "矛槍が薙ぎ払う", "A halberd sweeps", -8.0)
def captain_swing(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 170, 800, 0.45)), (0.04, 0.9, kit.blow(0.9, 1.2)), (0.05, 0.6, kit.clank(0.7, 310 + 30 * v, 0.12, 0.6)), (0.05, 0.3, shing(0.7, 1600 + 100 * v, 7800, 0.18)))


@tell("gaol_captain.chain", 20, "鎖が振り回される", "A chain whirls overhead", "big_tell")
def captain_chain_tell(v):
    sec = 20 * T
    spin = 0.5 + 0.5 * np.sin(2 * np.pi * (3.0 * kit.clock(sec) + 4.0 * kit.clock(sec) ** 2))
    return mix((0.0, 1.0, wind(sec, 250, 1400, sec * 0.95) * spin * rise(sec, 1.0)), (0.0, 0.8, links(sec, 46, 1.1) * spin * rise(sec, 0.8)))


@blow("gaol_captain.chain", "鎖が伸びて獲物を捕らえる", "The chain lashes out", -7.5)
def captain_chain(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, chain(0.55, 40, 0.9, 0.6)), (0.0, 0.7, shot(0.4, v, 300, 2200)), (0.12, 0.8, kit.clank(0.5, 520 + 40 * v, 0.08, 0.7, 1.2)), (0.2, 0.5, links(0.4, 12, 0.8)))


# ================================================================== the cathedral of coloured light

@tell("prism_cantor.shoot", 20, "歌声が光を集める", "A note rises and gathers light")
def cantor_tell(v):
    sec = 20 * T
    note = curve(sec, (0, 392), (sec * 0.7, 587), (sec, 659), log=True) * (1 + 0.02 * np.sin(2 * np.pi * 6.0 * kit.clock(sec)))
    return mix((0.0, 1.0, throat_of(sec, [(0, 392), (sec * 0.7, 587), (sec, 659)], ((((0, 700), (sec, 900)), 0.35, 1.0), (((0, 1200), (sec, 1500)), 0.35, 0.6)), rise(sec, 1.2), 0.05, 0.2)), (0.0, 0.4, kit.tone(sec, note * 2.0) * rise(sec, 1.8)), (0.0, 0.5, kit.glimmer(sec, 1568.0, 16, 0.6, 0.06) * rise(sec, 1.4)))


@blow("prism_cantor.shoot", "色硝子の欠片が飛ぶ", "A splinter of glass flies")
def cantor_blow(v):
    return hit_((0.0, 0.8, kit.bell(0.6, 1319.0 * (1 + 0.06 * v), 0.14)), (0.0, 0.7, shot(0.25, v, 1200, 4200)), (0.02, 0.5, chimes(0.3, 7, 1.2)))


@one("glass_shard.hit", "硝子の欠片が砕ける", "A splinter of glass breaks", -13.0, 2)
def shard_hit(v):
    return hit_((0.0, 0.4, snap()), (0.0, 1.0, kit.shatter(0.35, 9, 1.4 + 0.15 * v)), (0.0, 0.3, kit.stone(0.12, 1.8, 0.8)), wetness=0.12)


@tell("candle_deacon.heal", 8, "燭台の火が高まる", "The candles flare up")
def deacon_tell(v):
    sec = 8 * T
    return mix((0.0, 1.0, candles(sec, rise(sec, 1.4))), (0.0, 0.5, kit.choir(sec, (330, 392), rise(sec, 1.4), 7.0)))


@blow("candle_deacon.heal", "灯の祈りが傷を癒す", "The light of candles mends", -13.0)
def deacon_blow(v):
    return room(mix((0.0, 0.9, kit.bell(1.0, 784.0 * (1 + 0.06 * v), 0.28)), (0.0, 0.8, kit.choir(0.8, (392, 494, 587), fall(0.8, 0.03, 0.22), 6.0)), (0.0, 0.4, candles(0.5, fall(0.5, 0.01, 0.12)))), 0.5, 0.22)


@tell("rose_colossus.slam", 24, "薔薇窓が赤く輝く", "The rose window glows", "big_tell")
def colossus_tell(v):
    sec = 24 * T
    return mix((0.0, 0.8, organ(sec, (65.4, 98, 138.6), rise(sec, 1.8))), (0.0, 0.7, kit.glimmer(sec, 988.0, 34, 0.7, 0.08) * rise(sec, 1.4)), (0.0, 0.6, kit.grind(sec, 0.6, 20) * rise(sec, 1.6)))


@blow("rose_colossus.slam", "床から色硝子が突き上がる", "Glass bursts from the floor", -5.5)
def colossus_blow(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, thud(1.0, 1.0)), (0.0, 0.9, kit.shatter(1.3, 46, 0.9 + 0.05 * v)), (0.03, 0.6, chimes(0.9, 24, 0.8)), (0.03, 0.5, organ(1.0, (65.4, 98, 130.8), fall(1.0, 0.01, 0.28))), tail=0.6, wetness=0.2)


@tell("censer_canon.swing", 13, "錫杖が振り上げられる", "A heavy staff is raised", "big_tell")
def canon_swing_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, wind(sec, 150, 800, sec * 0.9) * rise(sec, 1.6)), (0.0, 0.6, links(sec, 16, 1.6) * rise(sec, 1.0)), (0.0, 0.4, organ(sec, (98, 146.8), rise(sec, 2.0))))


@blow("censer_canon.swing", "錫杖が打ち払う", "The staff sweeps", -8.0)
def canon_swing(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 150, 700, 0.45)), (0.04, 1.0, kit.blow(0.95, 1.1)), (0.05, 0.6, kit.bell(1.0, 262.0 + 20 * v, 0.24)))


@tell("censer_canon.incense", 20, "吊り香炉が振り回される", "The great censer swings", "big_tell")
def incense_tell(v):
    sec = 20 * T
    pace = 0.55 + 0.45 * np.sin(2 * np.pi * (2.0 * kit.clock(sec) + 2.5 * kit.clock(sec) ** 2))
    return mix((0.0, 0.8, links(sec, 34, 1.4) * pace), (0.0, 0.9, flame(sec, 120, 800, 120.0) * pace * rise(sec, 0.8)), (0.0, 0.6, wind(sec, 120, 600, sec * 0.95) * pace * rise(sec, 1.2)))


@blow("censer_canon.incense", "香炉が砕け火の粉が散る", "The censer falls, embers fly", -6.0)
def incense_blow(v):
    return hit_((0.0, 0.6, snap(1.2)), (0.0, 0.8, thud(0.9, 1.1)), (0.0, 0.8, kit.bell(1.6, 175.0 + 14 * v, 0.4)), (0.01, 1.0, flame(1.2, 140, 1600, 220.0) * fall(1.2, 0.004, 0.3)), (0.05, 0.6, kit.crackle(1.3, 110.0, 3400.0) * fall(1.3, 0.01, 0.45)), tail=0.55, wetness=0.18)


# ================================================================== the palace without lights

@blow("masked_duelist.attack", "細剣が風を裂く", "A thin blade whips")
def duelist_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 0.9, shot(0.22, v, 1400, 5200)), (0.02, 0.6, shing(0.45, 2800 + 150 * v, 10500, 0.09)), (0.04, 0.7, kit.blow(0.35, 1.4)), tail=0.25, wetness=0.1)


@tell("silhouette_archer.shoot", 20, "影の弦が引き絞られる", "A string of shadow is drawn")
def silhouette_tell(v):
    sec = 20 * T
    return mix((0.0, 0.7, creak(sec, 160, 420) * rise(sec, 1.4)), (0.0, 0.7, bowed(sec, 147.0, rise(sec, 2.2), 8.0)), (0.0, 0.5, silk(sec, 0.6) * rise(sec, 1.2)))


@blow("silhouette_archer.shoot", "影の矢が放たれる", "An arrow of shadow flies")
def silhouette_blow(v):
    return hit_((0.0, 1.0, twang(0.3, 220 + 14 * v, 0.05)), (0.0, 0.7, shot(0.25, v, 500, 2400)), (0.0, 0.5, silk(0.22, 1.1) * fall(0.22, 0.004, 0.07)))


@tell("dirge_fiddler.heal", 8, "葬送の調べが始まる", "A dirge begins")
def fiddler_tell(v):
    sec = 8 * T
    return mix((0.0, 1.0, strings(sec, (293.7, 349.2), rise(sec, 1.0), 6.0)), (0.0, 0.3, silk(sec, 1.4) * rise(sec, 1.0)))


@blow("dirge_fiddler.heal", "弦の調べが傷を縫う", "The strings stitch wounds", -13.0)
def fiddler_blow(v):
    return room(mix((0.0, 1.0, strings(0.9, (220.0, 261.6, 329.6) if v == 0 else (196.0, 246.9, 293.7), fall(0.9, 0.06, 0.3), 5.0)), (0.1, 0.4, kit.glimmer(0.7, 880.0, 8, 1.4, 0.14))), 0.6, 0.24)


@tell("fallen_chandelier.slam", 24, "大燭台が軋みながら起き上がる", "The chandelier rears up, creaking", "big_tell")
def chandelier_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, creak(sec, 60, 240) * rise(sec, 1.0)), (0.0, 0.7, chimes(sec, 40, 1.0) * rise(sec, 0.8)), (0.0, 0.7, candles(sec, rise(sec, 2.0))), (0.0, 0.5, links(sec, 20, 1.2) * rise(sec, 1.0)))


@blow("fallen_chandelier.slam", "大燭台が落ちて砕ける", "The chandelier crashes down", -5.5)
def chandelier_blow(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, thud(1.0, 1.1)), (0.0, 0.8, kit.clank(0.9, 230 + 20 * v, 0.16, 0.65, 1.3)), (0.01, 0.9, chimes(1.3, 60, 1.0) * fall(1.3, 0.003, 0.45)), (0.01, 0.7, flame(1.0, 160, 1400, 200.0) * fall(1.0, 0.004, 0.28)), (0.03, 0.4, kit.rubble(0.8, 16, 1.0)), tail=0.55, wetness=0.18)


@tell("mirror_marchioness.swing", 13, "扇の刃が開く", "A bladed fan snaps open", "big_tell")
def marchioness_swing_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, silk(sec, 0.8) * rise(sec, 1.4)), (0.0, 0.6, kit.scrape(sec, 1200, 4200) * rise(sec, 2.2)), (0.0, 0.5, strings(sec, (233.1, 246.9), rise(sec, 2.0), 9.0)))


@blow("mirror_marchioness.swing", "舞いながら斬り払う", "She whirls and cuts", -8.0)
def marchioness_swing(v):
    return hit_((0.0, 0.5, snap()), (0.0, 0.9, swing(v, 500, 2600, 0.4)), (0.13, 0.8, swing(v + 1, 600, 3000, 0.35)), (0.03, 0.6, shing(0.8, 2400 + 120 * v, 10000, 0.2)), (0.05, 0.7, kit.blow(0.7, 1.3)), (0.0, 0.5, silk(0.45, 1.0) * fall(0.45, 0.01, 0.16)))


@tell("mirror_marchioness.reflect", 20, "黒い鏡が唸りを上げる", "The black mirror hums", "big_tell")
def reflect_tell(v):
    sec = 20 * T
    hum = mix(*[(0.0, loud, kit.tone(sec, curve(sec, (0, f), (sec, f * 1.5), log=True), drift=0.004)) for f, loud in ((220.0, 1.0), (233.0, 0.8), (659.0, 0.4), (1397.0, 0.2))])
    return mix((0.0, 1.0, unit(hum) * rise(sec, 1.6)), (0.0, 0.5, kit.glimmer(sec, 1760.0, 26, 0.6, 0.05) * rise(sec, 2.0)))


@blow("mirror_marchioness.reflect", "鏡の欠片が扇に飛ぶ", "Shards of the mirror fly", -7.5)
def reflect_blow(v):
    return hit_((0.0, 0.6, snap(1.2)), (0.0, 1.0, kit.shatter(0.9, 30, 0.9 + 0.05 * v)), (0.0, 0.7, shot(0.4, v, 900, 4500)), (0.02, 0.6, kit.bell(0.9, 1047.0, 0.22)), (0.0, 0.5, kit.boom(0.5, 150, 55, 0.12)), tail=0.45, wetness=0.18)


# ================================================================== 看守の巨王: a king of iron, whose voice comes out of an iron mask

king = Of("gaoler_king")


def king_voice(sec, *pitches, shape, v=0):
    return mix((0.0, 1.0, inside(throat_of(sec, list(pitches), ((((0, 240), (sec * 0.4, 430), (sec, 220)), 0.4, 1.0), (((0, 620), (sec * 0.4, 880), (sec, 560)), 0.4, 0.7), (((0, 2000), (sec, 1800)), 0.4, 0.2)), shape, 0.75, 0.4), (170, 310, 520, 830), 0.6, 0.05)), (0.0, 0.3, links(sec, int(sec * 7), 0.55) * shape))


def iron_hit(v, weight=1.0, ring=150.0):
    return mix((0.0, 1.0, thud(weight, 0.85)), (0.0, 0.9, kit.clank(1.1, ring + 9 * v, 0.2, 0.55, 1.5)), (0.03, 0.6, links(0.8, 22, 0.6) * fall(0.8, 0.005, 0.28)))


@king.voice("idle", "idle", 3, "看守の巨王がうなる", "The Gaoler King growls")
def king_idle(v):
    sec = 2.0
    return room(mix((0.0, 1.0, king_voice(sec, (0, 46 + 3 * v), (0.7, 58), (sec, 41), shape=bump(sec, 0.8, 0.75), v=v)), (0.2, 0.3, links(1.6, 12, 0.6))), 0.7, 0.24)


@king.voice("hurt", "hurt", 3, "看守の巨王の鎧が軋む", "The Gaoler King's iron groans")
def king_hurt(v):
    return room(mix((0.0, 1.0, kit.clank(0.5, 240 + 40 * v, 0.09, 0.6, 1.3)), (0.0, 0.7, king_voice(0.55, (0, 82 + 5 * v), (0.15, 96), (0.55, 58), shape=bump(0.55, 0.1, 0.8), v=v))), 0.4, 0.16)


@king.voice("death", "death", 1, "看守の巨王が崩れ落ちる", "The Gaoler King falls")
def king_death(v):
    sec = 3.4
    return room(mix((0.0, 1.0, king_voice(2.3, (0, 92), (0.4, 104), (2.3, 34), shape=swell(2.3, 0.2, 1.4), v=v)), (0.6, 0.8, links(2.4, 60, 0.55) * fall(2.4, 0.1, 0.9)), (1.7, 1.0, iron_hit(0, 1.0, 110.0)), (2.05, 0.7, kit.clank(1.2, 84, 0.3, 0.5)), (2.0, 0.6, kit.rubble(1.4, 30, 0.6))), 1.0, 0.25)


@king.voice("step", "step", 3, "看守の巨王の足音", "The Gaoler King walks")
def king_step(v):
    return room(tramp(1.0, mix((0.0, 1.0, kit.clank(0.5, 190 + 20 * v, 0.07, 0.5)), (0.02, 0.8, links(0.4, 9, 0.7))), v, 0.5, 6), 0.45, 0.16)


@king.tell("attack", 14, "巨王の槌が振り上がる", "The king raises his maul")
def king_attack_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, wind(sec, 80, 420, sec * 0.95) * rise(sec, 1.6)), (0.0, 0.6, links(sec, 22, 0.65) * rise(sec, 1.0)), (0.0, 0.5, king_voice(sec, (0, 52), (sec, 90), shape=rise(sec, 1.2))))


@king.blow("attack", 3, "巨王の槌が薙ぎ払う", "The maul sweeps", -5.0)
def king_attack(v):
    return room(mix((0.0, 0.6, snap(1.3)), (0.0, 0.9, swing(v, 110, 520, 0.45)), (0.05, 1.0, iron_hit(v))), 0.6, 0.18)


@king.other("slash.blow", -6.0, 2, "巨王の鉄が叩きつけられる", "The king's iron strikes")
def king_slash(v):
    return room(mix((0.0, 0.5, snap(1.2)), (0.0, 0.8, swing(v, 140, 600, 0.35)), (0.04, 1.0, iron_hit(v, 0.95, 190.0))), 0.5, 0.18)


@king.tell("chain", 24, "巨王の鎖が唸る", "The king's chains whirl")
def king_chain_tell(v):
    sec = 24 * T
    spin = 0.5 + 0.5 * np.sin(2 * np.pi * (2.0 * kit.clock(sec) + 3.0 * kit.clock(sec) ** 2))
    return mix((0.0, 1.0, chain(sec, 90, 0.7) * spin * rise(sec, 0.8)), (0.0, 0.8, wind(sec, 120, 900, sec * 0.95) * spin * rise(sec, 1.2)), (0.3, 0.5, king_voice(sec - 0.3, (0, 58), (sec - 0.3, 98), shape=rise(sec - 0.3, 1.2))))


@king.blow("chain", 2, "鎖が放たれ獲物を引き寄せる", "Chains fly and drag", -5.5)
def king_chain(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, chain(0.6, 60, 0.75, 0.5)), (0.0, 0.7, shot(0.45, v, 200, 1700)), (0.14, 0.9, kit.clank(0.7, 320 + 30 * v, 0.12, 0.65, 1.4)), (0.28, 0.7, chain(0.6, 30, 0.6) * fall(0.6, 0.02, 0.3))), 0.6, 0.18)


@king.other("beat", -15.0, 1, "鎖が軋み、脈打つ", "Chains strain and throb")
def king_beat(v):
    return mix((0.0, 1.0, heartbeat(0.9)), (0.0, 0.4, links(0.35, 8, 0.6) * fall(0.35, 0.02, 0.12)))


@king.tell("emerge", 32, "壁が割れる音がする", "Stone splits apart")
def king_emerge(v):
    sec = 32 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.5, 18) * rise(sec, 0.8)), (0.0, 0.7, kit.rubble(sec, 46, 0.6) * rise(sec, 0.6)), (0.4, 0.6, links(sec - 0.4, 40, 0.55) * rise(sec - 0.4, 1.0)))


@king.tell("roar", 16, "巨王が大きく息を吸う", "The king draws a great breath")
def king_roar_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, kit.air(sec, curve(sec, (0, 180), (sec, 900), log=True), 0.8) * rise(sec, 1.4)), (0.0, 0.5, king_voice(sec, (0, 40), (sec, 66), shape=rise(sec, 1.8))))


@king.other("roar", -5.0, 1, "看守の巨王が吼える", "The Gaoler King roars")
def king_roar(v):
    sec = 2.0
    return room(mix((0.0, 1.0, king_voice(sec, (0, 88), (0.25, 126), (1.2, 104), (sec, 52), shape=swell(sec, 0.18, 1.3))), (0.0, 0.6, kit.boom(1.6, 90, 34, 0.5)), (0.1, 0.5, links(1.7, 50, 0.6) * fall(1.7, 0.1, 0.6))), 1.1, 0.26)


@king.tell("transform", 60, "鉄の仮面が軋み、巨王が膨れ上がる", "The iron mask strains; the king swells")
def king_transform(v):
    sec = 60 * T
    return mix((0.0, 0.8, kit.grind(sec, 0.55, 22) * rise(sec, 1.0)), (0.0, 0.7, links(sec, 120, 0.55) * rise(sec, 0.8)), (0.2, 0.9, king_voice(sec - 0.2, (0, 38), (1.6, 62), (sec - 0.2, 110), shape=rise(sec - 0.2, 1.0))), (0.0, 0.5, gathering(sec, 40, 300) * rise(sec, 1.4)), (sec - 0.45, 1.0, kit.clank(0.45, 130, 0.12, 0.6, 1.5)))


@king.other("cast.tell", -8.0, 1, "深淵の呪いが唱えられる", "A curse of the abyss is spoken")
def king_cast(v):
    sec = 1.4
    return room(mix((0.0, 0.8, king_voice(sec, (0, 49), (0.5, 55), (sec, 46), shape=bump(sec, 0.5, 0.8))), (0.0, 0.8, souls(sec, (73.4, 87.3, 110), rise(sec, 1.4), 0.8)), (0.0, 0.5, gathering(sec, 60, 420))), 0.7, 0.24)


@king.other("wave.blow", -5.5, 2, "衝撃が床を走る", "A shock runs over the floor")
def king_wave(v):
    return room(mix((0.0, 1.0, kit.boom(1.5, 130 + 8 * v, 30, 0.42)), (0.0, 0.7, kit.blow(1.0, 1.4)), (0.02, 0.8, wind(1.0, 1400, 140, 0.08) * fall(1.0, 0.01, 0.35)), (0.05, 0.6, kit.rubble(1.3, 36, 0.8))), 0.8, 0.2)


@king.other("slam.blow", -4.5, 2, "巨王が床を打ち砕く", "The king breaks the floor")
def king_slam(v):
    return room(mix((0.0, 0.7, snap(1.4)), (0.0, 1.0, iron_hit(v, 1.0, 120.0)), (0.0, 0.8, kit.boom(1.8, 100, 26, 0.55)), (0.03, 0.8, kit.rubble(1.5, 44, 0.65))), 0.9, 0.22)


# ------------------------------------------------------------------ his hands, which break through the walls

hand = Of("gaoler_hand")


@hand.voice("hurt", "hurt", 3, "巨大な手が打たれる", "A great hand is struck")
def hand_hurt(v):
    return room(mix((0.0, 1.0, kit.stone(0.3, 0.6 + 0.05 * v, 1.3)), (0.0, 0.7, kit.clank(0.4, 300 + 40 * v, 0.07, 0.6, 1.3))), 0.4, 0.16)


@hand.voice("death", "death", 1, "巨大な手が崩れる", "A great hand crumbles")
def hand_death(v):
    return room(mix((0.0, 1.0, kit.grind(1.4, 0.55, 20) * fall(1.4, 0.03, 0.5)), (0.1, 0.9, kit.rubble(1.4, 40, 0.65)), (0.3, 0.7, links(1.2, 30, 0.6) * fall(1.2, 0.05, 0.4)), (0.4, 0.8, kit.boom(0.9, 100, 34, 0.28))), 0.8, 0.22)


@hand.tell("emerge", 16, "壁が破られる", "Something breaks through the wall")
def hand_emerge(v):
    sec = 16 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.6, 24) * rise(sec, 1.2)), (0.0, 0.8, kit.rubble(sec, 30, 0.8) * rise(sec, 0.8)), (sec * 0.6, 0.9, thud(0.8, 1.0)[:int(sec * 0.4 * kit.SR)]))


@hand.tell("retreat", 16, "手が壁の中へ退く", "The hand draws back")
def hand_retreat(v):
    sec = 16 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.55, 20) * fall(sec, 0.05, sec * 0.4)), (0.0, 0.7, links(sec, 24, 0.65) * fall(sec, 0.03, sec * 0.4)), (0.1, 0.5, kit.rubble(sec - 0.1, 18, 0.9) * fall(sec - 0.1, 0.03, sec * 0.3)))


@hand.tell("slam", 24, "手が高く持ち上がる", "A hand rises high")
def hand_slam_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, wind(sec, 70, 380, sec * 0.95) * rise(sec, 1.8)), (0.0, 0.8, kit.grind(sec, 0.5, 16) * rise(sec, 1.4)), (0.0, 0.5, links(sec, 30, 0.6) * rise(sec, 1.0)))


@hand.blow("slam", 2, "手が叩きつけられる", "The hand slams down", -5.0)
def hand_slam(v):
    return room(mix((0.0, 0.6, snap(1.3)), (0.0, 1.0, thud(1.0, 0.8)), (0.0, 0.7, kit.stone(0.5, 0.45 + 0.04 * v, 1.5)), (0.03, 0.7, kit.rubble(1.3, 34, 0.7))), 0.7, 0.2)


@hand.tell("sweep", 20, "手が床を擦る", "A hand drags over the floor")
def hand_sweep_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, kit.scrape(sec, 180, 900, 30) * rise(sec, 1.6)), (0.0, 0.7, kit.rubble(sec, 24, 1.1) * rise(sec, 1.0)))


@hand.blow("sweep", 2, "手が薙ぎ払う", "The hand sweeps the floor", -6.0)
def hand_sweep(v):
    return room(mix((0.0, 1.0, swing(v, 90, 460, 0.7)), (0.0, 0.8, kit.scrape(0.8, 240 + 20 * v, 1100, 40) * fall(0.8, 0.02, 0.3)), (0.05, 0.8, kit.blow(0.9, 0.9)), (0.05, 0.6, kit.rubble(0.9, 24, 0.9))), 0.6, 0.18)


@hand.tell("grab", 24, "指が開いて掴みかかる", "Fingers open to seize")
def hand_grab_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, creak(sec, 40, 130) * rise(sec, 1.0)), (0.0, 0.8, kit.ratchet(sec, 5, 18, 0.4, 1.4, 0.35) * rise(sec, 1.0)), (0.0, 0.6, gathering(sec, 50, 240) * rise(sec, 1.6)))


@hand.blow("grab", 2, "手が握り締める", "The fist closes", -6.0)
def hand_grab(v):
    return room(mix((0.0, 1.0, thud(0.85, 1.1)), (0.0, 0.7, kit.clank(0.6, 260 + 20 * v, 0.1, 0.6, 1.4)), (0.05, 0.7, creak(0.7, 50, 180) * fall(0.7, 0.02, 0.25)), (0.05, 0.5, links(0.5, 14, 0.7))), 0.6, 0.18)


@hand.other("kneel", -6.5, 1, "巨王が膝をつく", "The king falls to his knees")
def hand_kneel(v):
    return room(mix((0.0, 1.0, iron_hit(0, 1.0, 100.0)), (0.3, 0.7, thud(0.9, 0.8)), (0.1, 0.6, links(1.3, 36, 0.55) * fall(1.3, 0.02, 0.45))), 0.9, 0.22)


@hand.other("slash.blow", -7.0, 2, "手が突き出される", "A hand thrusts out")
def hand_slash(v):
    return room(mix((0.0, 0.9, swing(v, 120, 560, 0.45)), (0.05, 1.0, kit.blow(0.9, 1.1)), (0.05, 0.7, kit.stone(0.35, 0.6 + 0.04 * v, 1.3))), 0.5, 0.17)


# ------------------------------------------------------------------ and the eyes that open in the walls

eye = Of("gaol_eye")


@eye.tell("open", 12, "壁の目が開く", "An eye opens in the wall")
def eye_open(v):
    sec = 12 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.7, 30) * bump(sec, sec * 0.5, 0.8)), (0.0, 0.7, souls(sec, (138.6, 207.7), rise(sec, 1.4), 0.7)), (0.1, 0.4, water(sec - 0.1, 0.1)[:int((sec - 0.1) * kit.SR)]))


@eye.tell("charge", 24, "瞳に光が集まる", "Light gathers in the eye")
def eye_charge(v):
    sec = 24 * T
    return mix((0.0, 1.0, gathering(sec, 110, 900)), (0.0, 0.5, kit.tone(sec, curve(sec, (0, 220), (sec, 1760), log=True)) * rise(sec, 2.2)), (0.0, 0.4, souls(sec, (207.7, 311.1), rise(sec, 1.6), 0.6)))


@eye.blow("fire", 2, "瞳が光を放つ", "The eye fires its beam", -7.0)
def eye_fire(v):
    sec = 0.9
    beam = mix(*[(0.0, loud, kit.tone(sec, f * (1 + 0.02 * v), "saw", 0.01)) for f, loud in ((466.0, 1.0), (470.0, 0.8), (932.0, 0.4))])
    return room(mix((0.0, 0.5, snap(1.2)), (0.0, 0.7, kit.band(unit(beam), 300.0, 5200.0) * fall(sec, 0.01, 0.35)), (0.0, 0.7, kit.arc(sec, 90.0, 0.4, 900.0, 3600.0) * fall(sec, 0.01, 0.3)), (0.0, 0.8, kit.boom(0.6, 190, 60, 0.14))), 0.5, 0.17)


@eye.tell("close", 12, "壁の目が閉じる", "The eye shuts")
def eye_close(v):
    sec = 12 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.6, 24) * fall(sec, 0.05, sec * 0.5)), (sec * 0.6, 0.8, kit.stone(sec * 0.4, 0.7, 1.2)))


@eye.voice("hurt", "hurt", 3, "壁の目が傷つく", "The eye is hurt")
def eye_hurt(v):
    return room(mix((0.0, 1.0, water(0.3, 0.15)), (0.0, 0.8, cry(0.3, ((0, 420 + 40 * v), (0.3, 210)), 600, 1200, 2400, bump(0.3, 0.05, 0.8), 0.6, 0.5)), (0.0, 0.5, kit.stone(0.2, 1.1))), 0.4, 0.16)


@eye.voice("death", "death", 1, "壁の目が潰れる", "The eye bursts")
def eye_death(v):
    return room(mix((0.0, 1.0, water(0.7, 0.5)), (0.0, 0.8, cry(1.2, ((0, 520), (1.2, 90)), 560, 1100, 2200, fall(1.2, 0.02, 0.4), 0.6, 0.6)), (0.15, 0.6, kit.rubble(0.8, 18, 0.9))), 0.7, 0.22)


# ================================================================== 裁きの大司教: bells, an organ, and an old voice that sings

bishop = Of("judgment_archbishop")


def bishop_voice(sec, *pitches, shape):
    one_ = throat_of(sec, list(pitches), ((((0, 420), (sec * 0.5, 640), (sec, 380)), 0.4, 1.0), (((0, 800), (sec * 0.5, 1150), (sec, 760)), 0.4, 0.7), (((0, 2700), (sec, 2500)), 0.4, 0.2)), shape, 0.25, 0.3)
    echo = throat_of(sec, [(t, p * 1.498) for t, p in pitches], ((((0, 520), (sec, 480)), 0.4, 1.0), (((0, 1000), (sec, 920)), 0.4, 0.6)), shape, 0.15, 0.3)
    return mix((0.0, 1.0, unit(one_)), (0.015, 0.45, unit(echo)))


@bishop.voice("idle", "idle", 3, "大司教が祈りを唱える", "The Archbishop intones")
def bishop_idle(v):
    sec = 2.2
    f = (98.0, 110.0, 87.3)[v]
    return room(mix((0.0, 1.0, bishop_voice(sec, (0, f), (0.6, f * 1.122), (1.4, f * 1.122), (sec, f), shape=bump(sec, 0.9, 0.8))), (0.0, 0.3, kit.bell(1.8, 196.0, 0.5))), 1.2, 0.3)


@bishop.voice("hurt", "hurt", 3, "大司教がうめく", "The Archbishop is hurt")
def bishop_hurt(v):
    return room(mix((0.0, 1.0, bishop_voice(0.5, (0, 156 + 9 * v), (0.12, 175), (0.5, 98), shape=bump(0.5, 0.08, 0.8))), (0.0, 0.7, kit.shatter(0.3, 7, 1.0 + 0.1 * v)), (0.0, 0.5, kit.bell(0.4, 392.0 + 30 * v, 0.08))), 0.5, 0.18)


@bishop.voice("death", "death", 1, "大司教が倒れ、鐘が鳴り響く", "The Archbishop falls; bells toll")
def bishop_death(v):
    sec = 3.6
    return room(mix((0.0, 1.0, bishop_voice(2.4, (0, 196), (0.5, 175), (2.4, 65), shape=swell(2.4, 0.2, 1.4))), (0.4, 0.8, kit.shatter(2.0, 60, 0.8)), (0.9, 0.9, kit.bell(2.7, 98.0, 1.0)), (1.8, 0.7, kit.bell(1.8, 147.0, 0.6)), (1.4, 0.7, thud(0.9, 0.9))), 1.4, 0.3)


@bishop.voice("step", "step", 3, "大司教の足音", "The Archbishop walks")
def bishop_step(v):
    return room(mix((0.0, 1.0, kit.blow(0.55, 0.5)), (0.0, 0.6, kit.stone(0.2, 1.1 + 0.05 * v)), (0.01, 0.35, chimes(0.25, 4, 0.9))), 0.5, 0.2)


@bishop.tell("attack", 14, "大司教が錫杖を振りかぶる", "The Archbishop raises his crozier")
def bishop_attack_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, wind(sec, 140, 800, sec * 0.95) * rise(sec, 1.6)), (0.0, 0.6, organ(sec, (98, 146.8), rise(sec, 1.8))), (0.0, 0.3, kit.glimmer(sec, 1175.0, 12, 0.6, 0.06) * rise(sec, 1.4)))


@bishop.blow("attack", 3, "錫杖が薙ぎ払う", "The crozier sweeps", -5.5)
def bishop_attack(v):
    return room(mix((0.0, 0.5, snap(1.2)), (0.0, 0.9, swing(v, 160, 800, 0.45)), (0.05, 1.0, thud(0.95, 1.0)), (0.05, 0.6, kit.bell(1.2, 294.0 + 18 * v, 0.3))), 0.7, 0.2)


@bishop.other("slash.blow", -7.0, 2, "聖なる刃が走る", "A holy edge flashes")
def bishop_slash(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 0.9, shing(0.9, 1900 + 120 * v, 9500, 0.24)), (0.0, 0.6, swing(v, 300, 1500, 0.3)), (0.04, 0.6, kit.boom(0.5, 170, 55, 0.12))), 0.6, 0.2)


@bishop.other("slam.blow", -4.8, 2, "裁きの一撃が床を打つ", "Judgment strikes the floor")
def bishop_slam(v):
    return room(mix((0.0, 0.7, snap(1.3)), (0.0, 1.0, thud(1.0, 0.9)), (0.0, 0.8, kit.bell(1.8, 131.0 + 9 * v, 0.6)), (0.03, 0.6, kit.glimmer(1.2, 880.0, 20, 1.2, 0.2))), 0.9, 0.24)


@bishop.other("toll", -7.0, 1, "裁きの鐘が鳴る", "The bell of judgment tolls")
def bishop_toll(v):
    return room(mix((0.0, 1.0, kit.bell(2.4, 147.0, 0.85)), (0.0, 0.5, kit.bell(2.0, 220.5, 0.6)), (0.0, 0.3, kit.boom(0.8, 100, 50, 0.2))), 1.4, 0.3)


@bishop.tell("rays", 24, "天の窓に光が集まる", "Light gathers in the windows")
def bishop_rays_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, kit.choir(sec, (220, 277, 330, 440), rise(sec, 1.8), 6.0)), (0.0, 0.6, organ(sec, (55, 110), rise(sec, 1.6))), (0.0, 0.6, kit.glimmer(sec, 1319.0, 30, 0.6, 0.07) * rise(sec, 1.4)))


@bishop.blow("rays", 1, "光の柱が降り注ぐ", "Pillars of light fall", -6.0)
def bishop_rays(v):
    return room(mix((0.0, 0.6, snap(1.2)), (0.0, 1.0, organ(1.4, (110, 164.8, 220, 277.2), fall(1.4, 0.01, 0.5))), (0.0, 0.7, kit.boom(1.1, 150, 40, 0.3)), (0.0, 0.7, shing(1.4, 1500, 9000, 0.4))), 1.0, 0.26)


@bishop.other("volley.blow", -9.0, 2, "光の弾が弾ける", "Bursts of light")
def bishop_volley(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, kit.bell(0.6, 880.0 + 90 * v, 0.12)), (0.0, 0.8, shot(0.3, v, 900, 3600)), (0.0, 0.6, kit.boom(0.35, 200, 70, 0.08))), 0.45, 0.18)


@bishop.tell("ascend", 21, "大司教が高台へ舞い上がる", "The Archbishop rises")
def bishop_ascend(v):
    sec = 21 * T
    return mix((0.0, 1.0, wind(sec, 200, 1800, sec * 0.8) * bump(sec, sec * 0.7, 0.8)), (0.0, 0.8, kit.choir(sec, (262, 330, 392), rise(sec, 1.0), 7.0)), (0.0, 0.4, organ(sec, (131, 196), rise(sec, 1.2))))


@bishop.tell("descend", 18, "大司教が舞い降りる", "The Archbishop descends")
def bishop_descend(v):
    sec = 18 * T
    return mix((0.0, 1.0, wind(sec, 1600, 240, sec * 0.4) * rise(sec, 0.8)), (0.0, 0.7, kit.choir(sec, (392, 330, 262), rise(sec, 1.4), 7.0)))


@bishop.blow("descend", 1, "大司教が地に降り立つ", "He lands", -6.0)
def bishop_land(v):
    return room(mix((0.0, 1.0, thud(1.0, 0.9)), (0.0, 0.6, kit.bell(1.4, 165.0, 0.45)), (0.02, 0.5, kit.rubble(0.8, 18, 0.9))), 0.8, 0.22)


@bishop.tell("judge_call", 10, "大司教が色を告げる", "A colour is called")
def bishop_call_tell(v):
    sec = 10 * T
    return mix((0.0, 1.0, bishop_voice(sec, (0, 110), (sec, 165), shape=rise(sec, 1.0))), (0.0, 0.4, kit.glimmer(sec, 988.0, 8, 0.8, 0.08) * rise(sec, 1.0)))


@bishop.blow("judge_call", 1, "色の裁きが告げられる", "The judgment of colour is spoken", -8.0)
def bishop_call(v):
    return room(mix((0.0, 1.0, bishop_voice(1.0, (0, 175), (0.2, 196), (1.0, 147), shape=swell(1.0, 0.08, 0.55))), (0.0, 0.7, kit.bell(1.2, 523.0, 0.35))), 1.0, 0.28)


@bishop.tell("stagger", 30, "大司教がよろめく", "The Archbishop staggers")
def bishop_stagger(v):
    sec = 30 * T
    return mix((0.0, 1.0, bishop_voice(sec * 0.7, (0, 131), (sec * 0.2, 147), (sec * 0.7, 82), shape=swell(sec * 0.7, 0.15, sec * 0.35))), (0.0, 0.6, kit.shatter(sec, 20, 1.0)), (0.3, 0.6, kit.blow(0.7, 0.6)))


# ================================================================== 灯喰らい: a shadow that eats what shines; it has no voice but what it swallowed

eater = Of("light_eater")


def maw(sec, *pitches, shape, rough=0.55):
    low = throat_of(sec, list(pitches), ((((0, 200), (sec * 0.4, 340), (sec, 180)), 0.45, 1.0), (((0, 540), (sec * 0.4, 700), (sec, 480)), 0.45, 0.7)), shape, rough, 0.75)
    under = throat_of(sec, [(t, p * 0.749) for t, p in pitches], ((((0, 160), (sec, 140)), 0.45, 1.0), (((0, 420), (sec, 380)), 0.45, 0.6)), shape, rough, 0.6)
    return mix((0.0, 1.0, unit(low)), (0.02, 0.6, unit(under)), (0.0, 0.35, souls(sec, (103.8, 110, 155.6), shape, 0.9)))


def swallow(sec, shape):
    """The air drawn into something that does not fill."""
    return unit(kit.air(sec, curve(sec, (0, 2400), (sec, 160), log=True), 0.8) * shape)


@eater.voice("idle", "idle", 3, "灯喰らいが息をする", "The Eater of Lights breathes")
def eater_idle(v):
    sec = 2.4
    return room(mix((0.0, 0.8, maw(sec, (0, 52 + 3 * v), (1.0, 62), (sec, 46), shape=bump(sec, 1.0, 0.8))), (0.3, 0.6, swallow(1.4, bump(1.4, 0.9, 0.7)))), 0.9, 0.28)


@eater.voice("hurt", "hurt", 3, "灯喰らいが身をよじる", "The Eater writhes")
def eater_hurt(v):
    return room(mix((0.0, 1.0, maw(0.6, (0, 104 + 8 * v), (0.15, 131), (0.6, 70), shape=bump(0.6, 0.1, 0.8))), (0.0, 0.7, silk(0.35, 0.7) * fall(0.35, 0.004, 0.12))), 0.5, 0.2)


@eater.voice("death", "death", 1, "呑んだ灯を吐き、影が崩れる", "The shadow gives back its lights and falls apart")
def eater_death(v):
    sec = 4.0
    return room(mix((0.0, 1.0, maw(2.6, (0, 131), (0.5, 156), (2.6, 33), shape=swell(2.6, 0.2, 1.6))), (0.3, 0.7, silk(2.4, 0.5) * fall(2.4, 0.1, 0.9)), (1.8, 0.9, kit.glimmer(2.2, 659.0, 60, 0.8, 0.3)), (1.9, 0.7, kit.choir(2.0, (262, 330, 392, 523), swell(2.0, 0.3, 1.1), 6.0)), (1.6, 0.6, kit.boom(1.4, 90, 30, 0.45))), 1.5, 0.32)


@eater.tell("attack", 13, "影の爪が伸びる", "Claws of shadow reach out")
def eater_attack_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, swallow(sec, rise(sec, 1.6))), (0.0, 0.6, maw(sec, (0, 58), (sec, 98), shape=rise(sec, 1.4))))


@eater.blow("attack", 3, "影の爪が薙ぎ払う", "The claws rake", -5.5)
def eater_attack(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 120, 700, 0.5)), (0.02, 0.7, silk(0.45, 0.8) * fall(0.45, 0.01, 0.16)), (0.05, 0.9, thud(0.9, 0.9)), (0.05, 0.4, souls(0.8, (103.8, 155.6 + 8 * v), fall(0.8, 0.01, 0.2), 0.9))), 0.7, 0.22)


@eater.other("slash.tell", -11.0, 2, "影がざわめく", "The shadow stirs")
def eater_slash_tell(v):
    sec = 0.6
    return mix((0.0, 1.0, swallow(sec, rise(sec, 1.4))), (0.0, 0.6, silk(sec, 0.6 + 0.1 * v) * rise(sec, 1.0)))


@eater.other("slash.blow", -6.5, 2, "影が斬りつける", "Shadow cuts")
def eater_slash(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 260, 1400, 0.35)), (0.04, 0.8, kit.blow(0.8, 1.2)), (0.04, 0.5, souls(0.6, (207.7, 220 + 10 * v), fall(0.6, 0.005, 0.15), 0.9))), 0.6, 0.2)


@eater.other("slam.blow", -4.8, 2, "闇が叩きつけられる", "Darkness slams down")
def eater_slam(v):
    return room(mix((0.0, 1.0, thud(1.0, 0.75)), (0.0, 0.8, kit.boom(1.7, 90, 24, 0.55)), (0.02, 0.7, swallow(0.8, fall(0.8, 0.005, 0.3))), (0.03, 0.4, kit.rubble(1.0, 20, 0.6))), 1.0, 0.24)


@eater.other("wave.tell", -9.0, 1, "闇が膨れ上がる", "The dark swells")
def eater_wave_tell(v):
    sec = 1.1
    return mix((0.0, 1.0, swallow(sec, rise(sec, 2.0))), (0.0, 0.7, maw(sec, (0, 41), (sec, 82), shape=rise(sec, 1.6))), (0.0, 0.5, gathering(sec, 40, 220) * rise(sec, 1.4)))


@eater.other("wave.blow", -5.5, 2, "闇の波が広がる", "A wave of dark spreads")
def eater_wave(v):
    return room(mix((0.0, 1.0, kit.boom(1.6, 110 + 7 * v, 26, 0.5)), (0.0, 0.8, swallow(1.2, fall(1.2, 0.02, 0.45))), (0.02, 0.6, wind(1.2, 1100, 110, 0.1) * fall(1.2, 0.01, 0.4)), (0.0, 0.4, souls(1.4, (77.8, 82.4), fall(1.4, 0.02, 0.45), 0.9))), 1.0, 0.24)


@eater.tell("devour", 40, "灯喰らいが大口を開ける", "The Eater opens its maw")
def eater_devour_tell(v):
    sec = 40 * T
    return mix((0.0, 1.0, swallow(sec, rise(sec, 1.0))), (0.0, 0.7, maw(sec, (0, 36), (sec * 0.6, 49), (sec, 73), shape=rise(sec, 1.2))), (0.0, 0.5, gathering(sec, 50, 260)), (0.0, 0.4, heartbeats(sec)))


def heartbeats(sec):
    at, gap, parts = 0.0, 0.62, []
    while at < sec - 0.3:
        parts.append((at, 0.5 + 0.5 * at / sec, heartbeat(0.9)))
        at += gap
        gap *= 0.82
    return mix(*parts)[:int(sec * kit.SR)]


@eater.blow("devour", 1, "闇が喰らいつく", "The maw snaps shut", -4.5)
def eater_devour(v):
    return room(mix((0.0, 0.8, snap(1.5)), (0.0, 1.0, thud(1.0, 0.8)), (0.0, 0.8, kit.stone(0.4, 0.5, 1.4)), (0.02, 0.7, maw(1.3, (0, 98), (0.2, 82), (1.3, 41), shape=fall(1.3, 0.02, 0.4))), (0.0, 0.6, kit.boom(1.5, 120, 28, 0.45))), 0.9, 0.22)


@eater.tell("lunge", 16, "影が身を縮める", "The shadow coils")
def eater_lunge_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, creak(sec, 40, 140) * rise(sec, 1.4)), (0.0, 0.8, swallow(sec, rise(sec, 2.0))), (0.0, 0.5, maw(sec, (0, 62), (sec, 104), shape=rise(sec, 1.8))))


@eater.blow("lunge", 2, "影が飛びかかる", "The shadow lunges", -5.5)
def eater_lunge(v):
    return room(mix((0.0, 1.0, shot(0.5, v, 160, 1600)), (0.0, 0.7, silk(0.5, 0.6) * fall(0.5, 0.01, 0.2)), (0.12, 1.0, thud(0.95, 1.0))), 0.6, 0.2)


@eater.tell("snuff", 24, "灯が吸い消される", "The lights are sucked out")
def eater_snuff(v):
    sec = 24 * T
    return mix((0.0, 1.0, swallow(sec, bump(sec, sec * 0.7, 0.8))), (0.0, 0.7, candles(sec, fall(sec, 0.02, sec * 0.45))), (0.0, 0.6, maw(sec, (0, 55), (sec, 65), shape=bump(sec, sec * 0.6, 0.8))), (sec - 0.3, 0.8, kit.boom(0.3, 100, 40, 0.1)))


@eater.other("fade", -10.0, 1, "影が薄れて消える", "The shadow fades")
def eater_fade(v):
    return room(mix((0.0, 1.0, swallow(1.0, fall(1.0, 0.05, 0.3))), (0.0, 0.6, souls(1.2, (311.1, 207.7, 155.6), fall(1.2, 0.05, 0.4), 0.9))), 1.0, 0.3)


@eater.tell("vanish", 16, "灯喰らいが闇に溶ける", "The Eater melts into the dark")
def eater_vanish(v):
    sec = 16 * T
    return mix((0.0, 1.0, swallow(sec, fall(sec, 0.1, sec * 0.5))), (0.0, 0.6, silk(sec, 0.5) * fall(sec, 0.05, sec * 0.4)))


@eater.other("rise", -7.5, 1, "闇から灯喰らいが現れる", "The Eater rises out of the dark")
def eater_rise(v):
    sec = 1.8
    return room(mix((0.0, 1.0, maw(sec, (0, 41), (0.7, 98), (sec, 55), shape=swell(sec, 0.6, 1.2))), (0.0, 0.7, swallow(sec, rise(sec, 1.4) * fall(sec, 1.2, 0.3))), (0.6, 0.7, kit.boom(1.1, 90, 30, 0.35))), 1.0, 0.28)


@eater.tell("appear", 14, "背後に気配が立つ", "Something stands behind you")
def eater_appear(v):
    sec = 14 * T
    return mix((0.0, 1.0, souls(sec, (155.6, 164.8), rise(sec, 1.8), 0.9)), (0.0, 0.7, silk(sec, 0.7) * rise(sec, 1.4)))


@eater.other("soul", -11.0, 2, "呑まれた灯が解き放たれる", "A swallowed light breaks free")
def eater_soul(v):
    return room(mix((0.0, 1.0, kit.glimmer(1.0, 784.0 * (1 + 0.06 * v), 16, 1.4, 0.2)), (0.0, 0.6, kit.choir(0.8, (523, 659), fall(0.8, 0.02, 0.25), 7.0)), (0.0, 0.3, kit.bell(0.8, 1047.0, 0.2))), 0.7, 0.26)


@eater.tell("burned", 16, "灯を浴びて影が焼ける", "The light burns the shadow")
def eater_burned(v):
    sec = 16 * T
    return mix((0.0, 1.0, flame(sec, 700, 3200, 260.0) * fall(sec, 0.01, sec * 0.4)), (0.0, 0.9, maw(sec, (0, 175), (sec * 0.2, 233), (sec, 98), shape=fall(sec, 0.02, sec * 0.45), rough=0.8)), (0.0, 0.5, kit.glimmer(sec, 1319.0, 12, 1.4, 0.1)))


@eater.tell("exposed", 16, "影の衣が剥がれる", "Its cloak of shadow falls away")
def eater_exposed(v):
    sec = 16 * T
    return mix((0.0, 1.0, maw(sec, (0, 93), (sec, 55), shape=bump(sec, sec * 0.3, 0.8), rough=0.3)), (0.0, 0.6, kit.air(sec, 900.0, 0.8) * fall(sec, 0.02, sec * 0.3)))


@eater.tell("recover", 20, "影が再びまとわりつく", "The shadow wraps itself again")
def eater_recover(v):
    sec = 20 * T
    return mix((0.0, 1.0, swallow(sec, rise(sec, 1.2))), (0.0, 0.8, silk(sec, 0.5) * rise(sec, 0.8)), (0.0, 0.6, maw(sec, (0, 49), (sec, 82), shape=rise(sec, 1.4))))


@eater.other("cracks", -7.0, 1, "床に闇の亀裂が走る", "Cracks of dark race over the floor")
def eater_cracks(v):
    run = mix(*[(i * 0.06, 1.0 - 0.07 * i, mix((0.0, 1.0, kit.stone(0.25, 0.7 + 0.08 * i, 1.3)), (0.0, 0.5, swallow(0.25, fall(0.25, 0.003, 0.08))))) for i in range(8)])
    return room(mix((0.0, 1.0, run), (0.0, 0.6, kit.boom(1.0, 100, 34, 0.3))), 0.6, 0.2)


@eater.other("summon.blow", -7.0, 1, "影の手下が這い出る", "Thralls crawl out of the shadow")
def eater_summon(v):
    return room(mix((0.0, 1.0, souls(1.4, (103.8, 155.6, 207.7), swell(1.4, 0.3, 0.8), 0.9)), (0.0, 0.7, silk(1.1, 0.6) * bump(1.1, 0.3, 0.8)), (0.1, 0.6, maw(1.0, (0, 62), (1.0, 93), shape=bump(1.0, 0.4, 0.8)))), 0.9, 0.28)


# ================================================================== their abyssal forms: what the soul of the abyss lets them do

@sound("monster.abyssal.tell", "shimmer", 2, ticks=14, ja="無数の魂がざわめく", en="Countless souls stir")
def abyssal_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, souls(sec, (185, 277.2, 370), rise(sec, 1.4), 0.9)), (0.0, 0.5, gathering(sec, 120, 700)))


@sound("monster.abyssal.blow", "shimmer", 2, ja="魂の炎が吹き上がる", en="Soulfire flares")
def abyssal_blow(v):
    return mix((0.0, 1.0, flame(0.7, 260, 1500, 70.0) * fall(0.7, 0.01, 0.18)), (0.0, 0.7, souls(0.9, (370 + 25 * v, 277.2, 185), fall(0.9, 0.02, 0.25), 0.8)))


@king.tell("lattice", 32, "床の下を鎖が走る", "Chains run below the floor")
def king_lattice_tell(v):
    sec = 32 * T
    return mix((0.0, 1.0, chain(sec, 70, 0.7) * rise(sec, 1.3)), (0.0, 0.7, grind(sec) * rise(sec, 1.6)), (0.0, 0.6, gathering(sec, 45, 220)))


@king.blow("lattice", 2, "鎖が床から突き上がる", "Chains burst out of the floor", -5.0)
def king_lattice(v):
    return room(mix((0.0, 0.8, snap(1.4)), (0.0, 1.0, iron_hit(v, 0.8, 170.0)), (0.0, 0.9, chain(0.7, 40, 1.05) * fall(0.7, 0.004, 0.2)), (0.0, 0.7, kit.boom(1.2, 120, 34, 0.35)), (0.02, 0.6, kit.rubble(0.9, 26, 0.8))), 0.8, 0.22)


@bishop.tell("cross", 24, "聖十字に光が満ちる", "Light fills the cross")
def bishop_cross_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, organ(sec, (73.4, 110, 146.8), rise(sec, 1.5))), (0.0, 0.8, kit.choir(sec, (220, 293.7, 349.2), rise(sec, 1.8), 6.0)), (sec - 0.45, 0.6, kit.bell(0.45, 587.0, 0.16)))


@bishop.blow("cross", 1, "聖十字が焼き払う", "The cross burns all around", -6.0)
def bishop_cross(v):
    return room(mix((0.0, 0.7, snap(1.2)), (0.0, 1.0, organ(1.8, (73.4, 110, 146.8, 220), fall(1.8, 0.01, 0.8))), (0.0, 0.8, kit.boom(1.2, 150, 40, 0.3)), (0.0, 0.7, shing(1.6, 1200, 8000, 0.5)), (0.0, 0.6, flame(1.6, 300, 1900, 90.0) * fall(1.6, 0.02, 0.6))), 1.0, 0.26)


@bishop.other("cross.turn", -11.0, 2, "光の十字が回る", "The cross of light turns")
def bishop_cross_turn(v):
    return room(mix((0.0, 1.0, kit.whoosh(0.8, 0.35, 260, 1100 + 120 * v, 0.6)), (0.0, 0.7, organ(0.8, (146.8, 220), bump(0.8, 0.35, 0.8))), (0.0, 0.5, flame(0.8, 300, 1500, 90.0) * bump(0.8, 0.35, 0.8))), 0.6, 0.2)


@eater.tell("grasp", 16, "影の腕が床に沈む", "Arms of shadow sink into the floor")
def eater_grasp_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, swallow(sec, rise(sec, 1.2))), (0.0, 0.8, maw(sec, (0, 73), (sec, 46), shape=rise(sec, 1.2))), (0.0, 0.5, creak(sec, 40, 120) * rise(sec, 1.5)))


@eater.blow("grasp", 1, "影が床を這っていく", "Shadow crawls over the floor", -7.0)
def eater_grasp(v):
    return room(mix((0.0, 1.0, thud(0.7, 0.8)), (0.0, 0.8, swallow(1.1, fall(1.1, 0.02, 0.35))), (0.0, 0.5, silk(1.0, 0.6) * fall(1.0, 0.05, 0.3))), 0.7, 0.22)


@eater.other("grasp.close", -8.5, 3, "影の手が掴みかかる", "A hand of shadow closes")
def eater_grasp_close(v):
    return room(mix((0.0, 0.8, snap(1.0)), (0.0, 1.0, kit.blow(0.6, 1.0)), (0.0, 0.7, kit.stone(0.25, 0.55 + 0.07 * v, 1.3)), (0.0, 0.7, swallow(0.4, fall(0.4, 0.004, 0.1)))), 0.35, 0.18)
