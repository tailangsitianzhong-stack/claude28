"""城塞の王, 霊廟の晶石巨像 and 熾火の鍛冶王: iron and souls, crystal and rock, fire and an anvil."""
from boss_kit import *

# ================================================================== 城塞の王: a dead king in armour; his voice comes out of an empty helmet

king = Of("ruin_knight_lord")
HELMET = (310, 540, 905, 1460)


def king_voice(sec, *pitches, shape, rough=0.5):
    x = throat_of(sec, pitches, ((((0, 330), (sec * 0.3, 610), (sec, 340)), 0.4, 1.0), (((0, 760), (sec * 0.3, 1050), (sec, 720)), 0.35, 0.7), (((0, 2400), (sec, 2100)), 0.35, 0.28)), shape, rough, 0.35)
    return mix((0.0, 1.0, inside(x, HELMET, 0.55, 0.03)), (0.0, 0.30, souls(sec, (98, 116.5, 146.8), shape, 0.4)))


def armour(sec, many, pitch=1.0):
    return kit.clutter(sec, many, lambda p: kit.clank(0.12, rnd(420, 900) * pitch, rnd(0.012, 0.03), 0.8, 1.0), 1.2, 1900.0 * pitch)


@king.tell("slash", 16, "城塞の王が剣を引く", "Lord draws back his sword")
def king_slash_tell(v):
    sec = 16 * T
    return mix((0.0, 0.8, kit.scrape(sec, 900, 3100) * rise(sec, 2.4)), (0.0, 0.6, armour(sec, 6)), (0.0, 0.6, gathering(sec, 110, 420)), (0.3, 0.45, king_voice(0.45, (0, 74), (0.45, 104), shape=rise(0.45, 1.0))))


@king.blow("slash", 2, "城塞の王の剣がうなる", "Lord's sword sweeps")
def king_slash_blow(v):
    return room(mix((0.0, 1.0, heave(0.95, 0.05, 0.95 + 0.08 * v)), (0.04, 0.9, blow(0.75, 1.3)), (0.045, 0.5, shing(1.1, 2000 + 180 * v, 9500, 0.24)), (0.05, 0.35, souls(0.8, (98, 146.8), fall(0.8, 0.03, 0.2)))), 0.5, 0.18)


@king.tell("slam", 20, "城塞の王が剣を振り上げる", "Lord raises his sword")
def king_slam_tell(v):
    sec = 20 * T
    return mix((0.0, 0.7, gathering(sec, 80, 520)), (0.0, 0.6, armour(sec, 8, 0.9)), (0.0, 0.5, flame(sec, 160, 900, 90.0) * rise(sec, 1.8)), (0.35, 0.7, king_voice(0.65, (0, 66), (0.65, 118), shape=rise(0.65, 1.2))))


@king.blow("slam", 2, "城塞の王の剣が床を割る", "Lord's sword splits the floor", -3.8)
def king_slam_blow(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.5)), (0.01, 0.9, boom(1.7, 118, 31, 0.42, 3.0)), (0.0, 0.55, shing(1.0, 1800 + 150 * v, 9000, 0.2)), (0.0, 0.6, stone(0.5, 0.5, 1.5)), (0.03, 0.6, rubble(1.4, 32, 0.8)),
                    (0.03, 0.5, flame(1.1, 180, 1000, 130.0) * fall(1.1, 0.01, 0.3))), 0.7, 0.2)


@king.tell("summon", 45, "死者を呼ぶ声がする", "Lord calls the dead", -12.0)
def king_call_tell(v):
    sec = 45 * T
    chant = king_voice(1.9, (0, 62), (0.5, 78), (1.0, 70), (1.9, 98), shape=curve(1.9, (0, 0), (0.3, 0.7), (0.9, 0.5), (1.8, 1), (1.9, 0.6)), rough=0.35)
    return mix((0.3, 1.0, chant), (0.0, 0.8, souls(sec, (98, 116.5, 146.8, 196), rise(sec, 1.6), 0.6)), (0.0, 0.4, gathering(sec, 60, 420)))


@king.blow("summon", 1, "死者の兵が立ち上がる", "The dead rise", -6.0)
def king_call_blow(v):
    return room(mix((0.0, 1.0, blow(0.8, 1.1)), (0.0, 0.9, souls(1.6, (98, 146.8, 196), fall(1.6, 0.03, 0.45), 0.7)), (0.02, 0.6, rubble(0.9, 18, 0.9)), (0.0, 0.5, flame(1.0, 200, 1300, 120.0) * fall(1.0, 0.01, 0.25)), (0.15, 0.45, armour(0.8, 9))), 0.6, 0.2)


@king.voice("idle", "idle", 3, "城塞の王がうなる", "Lord groans")
def king_idle(v):
    sec = 1.5
    return room(mix((0.0, 1.0, king_voice(sec, (0, 58 + 4 * v), (0.5, 68 + 3 * v), (sec, 50), shape=bump(sec, 0.5, 0.8))), (0.7, 0.2, armour(0.6, 4))), 0.4, 0.2)


@king.voice("hurt", "hurt", 3, "城塞の王の鎧が鳴る", "Lord's armour rings")
def king_hurt(v):
    return room(mix((0.0, 1.0, kit.clank(0.4, 430 + 60 * v, 0.07, 0.75, 1.2)), (0.0, 0.5, snap()), (0.0, 0.7, king_voice(0.45, (0, 120 + 10 * v), (0.1, 138), (0.45, 80), shape=bump(0.45, 0.09, 0.8), rough=0.7))), 0.25, 0.14)


@king.voice("death", "roar", 1, "城塞の王が倒れる", "Lord falls")
def king_death(v):
    sec = 1.9
    return room(mix((0.0, 1.0, king_voice(sec, (0, 104), (0.25, 132), (0.9, 90), (sec, 40), shape=swell(sec, 0.12, 0.8), rough=0.65)), (0.0, 0.6, kit.clank(0.7, 280, 0.14)), (0.4, 0.4, armour(1.2, 9))), 0.6, 0.2)


@king.other("step", -12.5, 3, "城塞の王の足音", "Lord walks")
def king_step(v):
    return room(tramp(1.0, kit.clank(0.3, 420 + 40 * v, 0.05, 0.72), v, 0.6), 0.25, 0.1)


@king.voice("descend", "big_tell", 1, "空から剣が落ちてくる", "A sword falls from above", ticks=14)
def king_descend(v):
    sec = 14 * T
    return mix((0.0, 1.0, whoosh(sec, sec * 0.97, 260, 1900, 0.6, 0.8)), (0.0, 0.5, souls(sec, (98, 146.8), rise(sec, 1.5))), (0.2, 0.35, shing(sec - 0.2, 2600, 10000, 0.5) * rise(sec - 0.2, 1.5)))


@king.other("sword", -3.8, 1, "剣が床に突き刺さる", "The sword pierces the floor")
def king_sword(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 0.8, shing(1.8, 1500, 9000, 0.4)), (0.01, 0.8, boom(1.6, 120, 33, 0.38, 3.0)), (0.0, 0.6, stone(0.5, 0.55, 1.5)), (0.03, 0.7, rubble(1.5, 36, 0.8))), 0.7, 0.2)


@king.other("rise", -8.5, 1, "床を割って何かが現れる", "Something breaks through the floor")
def king_rise(v):
    sec = 24 * T
    return room(mix((0.0, 1.0, kit.grind(sec, 0.8, 26) * curve(sec, (0, 0.2), (0.6, 1), (sec, 0.5))), (0.0, 1.0, kit.rubble(sec, 34, 0.85)), *[(at, 0.8, kit.stone(0.3, rnd(0.6, 0.9), 1.4)) for at in (0.05, 0.32, 0.61, 0.84, 1.02)], (0.2, 0.5, armour(0.9, 9))), 0.4, 0.15)


@king.other("eyes", -9.0, 1, "兜の奥に火がともる", "Fire lights up in his helmet")
def king_eyes(v):
    return room(mix((0.0, 1.0, flame(0.9, 260, 1300, 90.0) * bump(0.9, 0.05, 1.0)), (0.0, 0.8, souls(1.2, (146.8, 220, 293.7), bump(1.2, 0.12, 1.0), 0.6)), (0.0, 0.4, kit.boom(0.5, 140, 60, 0.12))), 0.5, 0.2)


@king.voice("roar", "roar", 1, "城塞の王が吠える", "Lord roars")
def king_roar(v):
    sec = 1.9
    return room(mix((0.0, 1.0, drive(king_voice(sec, (0, 72), (0.3, 112), (1.1, 100), (sec, 56), shape=swell(sec, 0.3, 1.2), rough=0.6), 1.8)), (0.0, 0.3, armour(1.2, 8))), 0.7, 0.2)


@king.other("kneel", -6.5, 1, "城塞の王が膝をつく", "Lord drops to his knees")
def king_kneel(v):
    return room(mix((0.0, 1.0, blow(0.85, 0.9)), (0.0, 0.8, kit.clank(0.7, 300, 0.12, 0.75, 1.1)), (0.09, 0.6, kit.clank(0.5, 440, 0.08)), (0.1, 0.5, armour(0.7, 8)), (0.02, 0.5, kit.rubble(0.7, 12))), 0.45, 0.17)


@king.other("fade", -9.5, 1, "兜の火が消える", "The fire in his helmet dies")
def king_fade(v):
    sec = 1.0  # goes out after eight ticks
    dying = flame(0.45, 300, 900, 60.0) * curve(0.45, (0, 0.3), (0.3, 1), (0.45, 0.2))
    return room(mix((0.0, 0.8, dying), (0.4, 1.0, kit.steam(0.6, 0.02, 900, 3200)), (0.4, 0.8, souls(0.9, (146.8, 110, 87), fall(0.9, 0.02, 0.3), 0.8)), (0.4, 0.5, kit.thump(0.4, 150, 45, 0.12))), 0.6, 0.22)


@king.other("part", -9.0, 3, "鎧が崩れ落ちる", "Armour falls to pieces")
def king_part(v):
    return room(mix(*[(at, g, kit.clank(0.35, (330 + 60 * v) * p, 0.06, 0.74, 1.1)) for at, g, p in ((0.0, 1.0, 1.0), (0.11, 0.5, 1.08), (0.18, 0.3, 1.13))], (0.0, 0.5, kit.thump(0.2, 150, 65, 0.05)), (0.02, 0.4, kit.rubble(0.4, 6))), 0.3, 0.13)


# ================================================================== 霊廟の晶石巨像: boulders held together by a singing crystal

colossus = Of("mausoleum_crystal_golem")
CHEST = ((((0, 150), (1, 170)), 0.4, 1.0), (((0, 340), (1, 380)), 0.35, 0.8), (((0, 900), (1, 1000)), 0.35, 0.35))


def singing(sec, pitches, shape, shake=5.5):
    """The rim of a glass: clear tones that swell and beat against one another."""
    x = sum(tone(sec, f * (1 + d), drift=0.001) / (1 + i * 0.3) for i, f in enumerate(pitches) for d in (0.0, 0.0031))
    return unit(x * (0.75 + 0.25 * np.sin(2 * np.pi * shake * clock(sec)))) * shape


def rock_voice(sec, *pitches, shape, bright=0.35):
    x = throat_of(sec, pitches, CHEST, shape, 0.7, 0.3) + 0.8 * kit.grind(sec, 0.9, 30) * shape
    return mix((0.0, 1.0, inside(x, (220, 466, 1045), 0.35)), (0.0, bright, singing(sec, (523, 783, 1318, 2093), shape)))


@colossus.tell("slash", 16, "巨像の腕が引かれる", "Colossus draws back its arm")
def colossus_slash_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, kit.grind(sec, 1.0, 36) * rise(sec, 1.5)), (0.0, 0.45, singing(sec, (392, 587, 1175, 1760), rise(sec, 1.8))), (0.0, 0.4, kit.rubble(sec, 8)), (0.0, 0.35, gathering(sec, 120, 500)))


@colossus.blow("slash", 2, "巨像の腕が薙ぎ払う", "Colossus sweeps")
def colossus_slash_blow(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.05, 0.9)), (0.04, 1.0, blow(0.85, 1.2)), (0.045, 0.55, crystals(v, 1.0, 420)), (0.045, 0.5, shatter(0.8, 14, 0.9)), (0.05, 0.4, stone(0.4, 0.7, 1.3))), 0.5, 0.18)


@colossus.tell("slam", 20, "巨像の斧が振り上げられる", "Colossus raises its axe")
def colossus_slam_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.85, 28) * rise(sec, 1.4)), (0.0, 0.6, singing(sec, (392, 587, 932, 1865), rise(sec, 2.0), 9.0)), (0.0, 0.5, gathering(sec, 80, 600)), (0.0, 0.4, kit.rubble(sec, 10, 0.9)))


@colossus.blow("slam", 2, "水晶の斧が大地を砕く", "Crystal axe shatters the ground", -3.8)
def colossus_slam_blow(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.5)), (0.01, 0.9, boom(1.7, 112, 30, 0.42, 3.0)), (0.0, 0.7, shatter(1.5, 44, 0.9)), (0.0, 0.5, crystals(v, 1.4, 330)), (0.0, 0.6, stone(0.5, 0.45, 1.5)), (0.03, 0.55, rubble(1.5, 36, 0.75))), 0.7, 0.2)


@colossus.tell("summon", 21, "水晶が共鳴する", "Crystals resonate")
def colossus_call_tell(v):
    sec = 21 * T
    climbing = mix(*[(i * 0.125, 0.4 + 0.08 * i, crystals(0, 0.7, 260 * 2 ** (n / 12))) for i, n in enumerate((0, 3, 7, 10, 12, 15, 19, 22))])
    return mix((0.0, 1.0, pad(climbing, sec) * rise(sec, 0.8)), (0.0, 0.5, singing(sec, (523, 783, 1175), rise(sec, 1.6), 11.0)))


@colossus.blow("summon", 1, "水晶から兵が生まれる", "Soldiers grow out of crystal", -6.0)
def colossus_call_blow(v):
    return room(mix((0.0, 1.0, blow(0.7, 1.2)), (0.0, 0.8, shatter(1.3, 36)), (0.0, 0.8, crystals(1, 1.6, 392)), (0.05, 0.5, crystals(2, 1.4, 587)), (0.1, 0.4, glimmer(1.4, 1046, 18))), 0.6, 0.2)


@colossus.voice("idle", "idle", 3, "巨像の核がうたう", "Colossus hums")
def colossus_idle(v):
    sec = 1.8
    return room(mix((0.0, 1.0, rock_voice(sec, (0, 40 + 3 * v), (0.7, 48 + 3 * v), (sec, 36), shape=bump(sec, 0.6, 0.8), bright=0.45)), (0.9, 0.2, kit.rubble(0.6, 4))), 0.5, 0.2)


@colossus.voice("hurt", "hurt", 3, "巨像の水晶が欠ける", "Colossus chips")
def colossus_hurt(v):
    return room(mix((0.0, 1.0, kit.stone(0.35, 0.8 + 0.1 * v, 1.3)), (0.0, 0.5, snap()), (0.0, 0.8, crystals(v, 0.6, 520)), (0.01, 0.6, kit.rubble(0.4, 9)), (0.0, 0.4, rock_voice(0.4, (0, 70), (0.4, 50), shape=bump(0.4, 0.1, 0.8)))), 0.25, 0.14)


@colossus.voice("death", "roar", 1, "巨像がひび割れる", "Colossus cracks")
def colossus_death(v):
    sec = 1.8
    return room(mix((0.0, 1.0, rock_voice(sec, (0, 62), (0.3, 84), (sec, 30), shape=swell(sec, 0.15, 0.8))), (0.0, 0.8, kit.crack(0.4, 4, 0.08, 0.8)), (0.1, 0.5, shatter(1.2, 20)), (0.2, 0.5, kit.rubble(1.3, 20, 0.8))), 0.6, 0.2)


@colossus.other("step", -12.5, 3, "巨像の足音", "Colossus walks")
def colossus_step(v):
    return room(tramp(1.15, crystals(v, 0.5, 330), v, 0.3, 8), 0.3, 0.12)


@colossus.voice("whirl", "skill", 1, "岩が渦を巻いて集まる", "Boulders whirl together")
def colossus_whirl(v):
    sec = 48 * T
    t = clock(sec)
    rounds = np.cumsum(curve(sec, (0, 0.9), (sec, 4.5))) / SR  # they circle faster and faster
    passing = 0.35 + 0.65 * (0.5 + 0.5 * np.cos(2 * np.pi * rounds * 2)) ** 2
    grow = 0.3 + 0.7 * t / sec
    x = mix((0.0, 1.0, air(sec, 260 * 2 ** (0.9 * passing + 0.6 * t / sec), 0.6) * passing * grow), (0.0, 0.8, kit.grind(sec, 0.9, 30) * passing * grow), (0.0, 0.35, singing(sec, (262, 392, 587), grow, 3.0)))
    return room(x * np.minimum(1, (sec - t) / 0.15) * np.minimum(1, t / 0.2), 0.4, 0.15)


@colossus.voice("chime", "tick", 2, "水晶が鳴る", "A crystal chimes")
def colossus_chime(v):
    return room(crystals(v * 2, 1.4, 262), 0.6, 0.25)


@colossus.other("joint", -8.0, 3, "岩がはまる", "A boulder locks in place")
def colossus_joint(v):
    return room(mix((0.0, 1.0, kit.stone(0.4, 0.62 + 0.09 * v, 1.5)), (0.0, 0.9, blow(0.7, 0.9)), (0.01, 0.4, crystals(v, 0.7, 440)), (0.02, 0.4, kit.rubble(0.4, 7))), 0.35, 0.15)


@colossus.other("heart", -7.0, 1, "巨像の核が輝く", "The heart of the colossus lights up")
def colossus_heart(v):
    return room(mix((0.0, 1.0, blow(0.6, 0.9)), (0.0, 0.9, singing(2.2, (392, 587, 783, 1175, 1568), fall(2.2, 0.03, 0.7))), (0.0, 0.8, crystals(0, 1.8, 392)), (0.0, 0.5, glimmer(1.6, 1175, 22)), (0.0, 0.5, boom(1.0, 130, 50, 0.25))), 0.7, 0.24)


@colossus.other("burst", -4.2, 1, "水晶がはじける", "Crystal bursts")
def colossus_burst(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 0.9, shatter(2.0, 70, 0.9)), (0.01, 0.9, boom(1.8, 125, 32, 0.42, 3.0)), (0.0, 0.5, crystals(1, 1.8, 300)), (0.05, 0.4, rubble(1.5, 30, 0.8)), (0.2, 0.3, glimmer(2.0, 1046, 22))), 0.8, 0.22)


@colossus.voice("roar", "roar", 1, "巨像が吠える", "Colossus roars")
def colossus_roar(v):
    sec = 2.2
    return room(mix((0.0, 1.0, drive(rock_voice(sec, (0, 44), (0.4, 74), (1.4, 66), (sec, 36), shape=swell(sec, 0.35, 1.4), bright=0.4), 1.7)), (0.0, 0.4, kit.rumble(sec, 65, 8))), 0.8, 0.22)


@colossus.other("beat", -8.5, 1, "核が脈打つ", "Its heart beats")
def colossus_beat(v):
    return room(mix((0.0, 1.0, heartbeat(1.15)), (0.0, 0.35, crystals(1, 0.6, 330)), (0.19, 0.2, crystals(2, 0.5, 330))), 0.35, 0.16)


# ================================================================== 熾火の鍛冶王: fire in an iron belly, and a hammer that falls as on an anvil

forge = Of("ember_forge_master")


def anvil(v=0, sec=1.6, pitch=1.0):
    """Hard on hard, and it sings: the ring of an anvil, high and pure enough not to be a tin can."""
    return mix((0.0, 1.0, snap(1.6)), (0.0, 0.8, shing(sec, 2300 * pitch, 10500, 0.3)), (0.0, 0.5, unit(modes(sec, [(f * pitch * (1 + 0.02 * v), d, g) for f, d, g in ((1130, 0.35, 1.0), (1790, 0.3, 0.8), (2890, 0.22, 0.7), (4240, 0.14, 0.5))]))))


def bellows(sec, shape):
    """Air pressed into the coals."""
    return mix((0.0, 0.7, air(sec, curve(sec, (0, 420), (sec, 1500), log=True), 0.7) * shape), (0.0, 1.0, flame(sec, 170, 1100, 110.0) * shape))


def forge_voice(sec, *pitches, shape, rough=0.65):
    x = throat_of(sec, pitches, ((((0, 380), (sec * 0.3, 700), (sec, 360)), 0.45, 1.0), (((0, 900), (sec * 0.3, 1250), (sec, 850)), 0.4, 0.75), (((0, 2700), (sec, 2300)), 0.4, 0.3)), shape, rough, 0.5)
    return mix((0.0, 1.0, drive(x, 1.6)), (0.0, 0.45, flame(sec, 200, 1000, 90.0) * shape))


@forge.tell("slash", 18, "鍛冶王が槌を引く", "Forge Master draws back his hammer")
def forge_slash_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, bellows(sec, rise(sec, 1.6))), (0.0, 0.5, kit.scrape(sec, 500, 1700, 40) * rise(sec, 2.0)), (0.4, 0.5, forge_voice(0.5, (0, 70), (0.5, 96), shape=rise(0.5, 1.0))))


@forge.blow("slash", 2, "燃える槌が薙ぎ払う", "Burning hammer sweeps")
def forge_slash_blow(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.05, 0.95)), (0.04, 1.0, blow(0.9, 1.3)), (0.04, 0.35, anvil(v, 1.0, 0.9)), (0.03, 0.6, flame(1.0, 190, 1400, 170.0) * fall(1.0, 0.02, 0.24))), 0.5, 0.18)


@forge.tell("slam", 22, "鍛冶王が槌を振りかぶる", "Forge Master lifts his hammer high")
def forge_slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, bellows(sec, rise(sec, 2.0))), (0.0, 0.5, gathering(sec, 80, 480)), (0.5, 0.7, forge_voice(0.6, (0, 66), (0.6, 112), shape=rise(0.6, 1.2))))


@forge.blow("slam", 2, "大槌が床を打ち鳴らす", "Great hammer strikes", -3.6)
def forge_slam_blow(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 0.7, anvil(v, 1.8)), (0.01, 0.9, boom(1.8, 118, 30, 0.42, 3.0)), (0.02, 0.6, flame(1.4, 150, 1300, 190.0) * fall(1.4, 0.01, 0.34)), (0.03, 0.4, rubble(1.2, 26, 0.8)), (0.0, 0.4, sparkle(0.9, 900, 0.2, 2600))), 0.7, 0.2)


@forge.tell("summon", 22, "ふいごが炉を熾す", "Bellows fan the furnace")
def forge_call_tell(v):
    sec = 22 * T
    three = mix(*[(at, g, bellows(0.36, bump(0.36, 0.2, 0.6))) for at, g in ((0.0, 0.5), (0.36, 0.75), (0.72, 1.0))])
    return mix((0.0, 1.0, pad(three, sec)), (0.0, 0.4, gathering(sec, 90, 420)))


@forge.blow("summon", 1, "炉から兵が打ち出される", "Soldiers come out of the furnace", -6.0)
def forge_call_blow(v):
    return room(mix((0.0, 1.0, blow(0.8, 1.2)), (0.0, 0.8, flame(1.5, 170, 1500, 180.0) * fall(1.5, 0.01, 0.4)), (0.0, 0.6, anvil(1, 1.3, 1.1)), (0.24, 0.4, anvil(2, 1.0, 1.2)), (0.0, 0.5, boom(1.0, 140, 45, 0.25))), 0.6, 0.18)


@forge.voice("idle", "idle", 3, "鍛冶王の炉が燃える", "Forge Master's furnace burns")
def forge_idle(v):
    sec = 1.6
    return room(mix((0.0, 1.0, forge_voice(sec, (0, 52 + 4 * v), (0.6, 64 + 4 * v), (sec, 46), shape=bump(sec, 0.5, 0.8))), (0.0, 0.5, flame(sec, 160, 600, 60.0) * bump(sec, 0.8, 0.9))), 0.35, 0.15)


@forge.voice("hurt", "hurt", 3, "鍛冶王が火花を散らす", "Forge Master throws sparks")
def forge_hurt(v):
    return room(mix((0.0, 0.7, anvil(v, 0.5, 0.75 + 0.08 * v)), (0.0, 1.0, kit.clank(0.35, 330 + 40 * v, 0.06, 0.75, 1.0)), (0.0, 0.8, forge_voice(0.45, (0, 105 + 8 * v), (0.1, 128), (0.45, 72), shape=bump(0.45, 0.09, 0.8))), (0.01, 0.4, sparkle(0.35, 900, 0.08, 2600))), 0.25, 0.13)


@forge.voice("death", "roar", 1, "鍛冶王の炎が噴き出す", "Forge Master's flames break out")
def forge_death(v):
    sec = 2.0
    return room(mix((0.0, 1.0, forge_voice(sec, (0, 96), (0.3, 124), (1.0, 84), (sec, 36), shape=swell(sec, 0.12, 0.9))), (0.0, 0.7, flame(1.6, 200, 1600, 170.0) * fall(1.6, 0.02, 0.5)), (0.0, 0.5, kit.clank(0.7, 240, 0.14))), 0.6, 0.18)


@forge.other("step", -12.5, 3, "鍛冶王の足音", "Forge Master walks")
def forge_step(v):
    return room(tramp(1.1, kit.clank(0.3, 300 + 30 * v, 0.05, 0.7), v, 0.5), 0.28, 0.12)


@forge.other("kindle", -8.0, 1, "床から炎が噴き上がる", "Flames leap from the floor")
def forge_kindle(v):
    sec = 42 * T
    return room(mix((0.0, 1.0, flame(sec, 150, 1100, 130.0) * curve(sec, (0, 0), (0.08, 1), (0.5, 0.6), (1.4, 1), (sec, 0))), (0.0, 0.6, blow(0.6, 0.6)), (0.0, 0.15, kit.rumble(sec, 90, 7))), 0.4, 0.14)


@forge.other("climb", -6.5, 1, "炎の中から巨体が上がる", "Something huge climbs out of the fire")
def forge_climb(v):
    return room(mix((0.0, 1.0, blow(0.95, 0.9)), (0.0, 0.6, kit.clank(0.6, 240, 0.12)), (0.02, 0.8, kit.rubble(0.9, 20, 0.8)), (0.15, 0.4, kit.scrape(0.6, 400, 900, 35) * bump(0.6, 0.25))), 0.4, 0.15)


@forge.other("ignite", -3.6, 1, "槌の一撃で王冠が燃え上がる", "A blow of the hammer lights his crown")
def forge_ignite(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 0.9, anvil(0, 2.4)), (0.01, 0.9, boom(1.8, 118, 31, 0.42, 3.0)), (0.04, 0.9, flame(2.0, 170, 1700, 200.0) * fall(2.0, 0.05, 0.55)), (0.0, 0.5, sparkle(1.2, 900, 0.3, 2400))), 0.8, 0.2)


@forge.voice("roar", "roar", 1, "鍛冶王が吠える", "Forge Master roars")
def forge_roar(v):
    sec = 1.9
    return room(forge_voice(sec, (0, 64), (0.3, 104), (1.2, 92), (sec, 50), shape=swell(sec, 0.3, 1.25)), 0.7, 0.18)


@forge.other("kneel", -6.5, 1, "鍛冶王が膝をつく", "Forge Master drops to his knees")
def forge_kneel(v):
    return room(mix((0.0, 1.0, blow(0.95, 0.9)), (0.0, 0.7, kit.clank(0.7, 230, 0.13, 0.75, 1.1)), (0.1, 0.5, kit.clank(0.5, 340, 0.08)), (0.03, 0.5, kit.rubble(0.7, 12)), (0.05, 0.4, kit.steam(0.8, 0.08))), 0.45, 0.16)


@forge.other("hammer", -7.0, 1, "槌が手から落ちる", "The hammer slips from his hand")
def forge_hammer(v):
    return room(mix((0.0, 1.0, blow(0.8, 1.2)), (0.0, 0.8, anvil(0, 1.6, 0.85)), (0.19, 0.4, anvil(1, 0.9, 0.93)), (0.31, 0.2, anvil(2, 0.6, 0.97))), 0.55, 0.18)


@forge.other("quench", -9.5, 2, "炎が消える", "A fire goes out")
def forge_quench(v):
    return room(mix((0.0, 1.0, kit.steam(0.9, 0.02, 1100 - 200 * v, 4200)), (0.0, 0.6, kit.thump(0.25, 160, 60, 0.07)), (0.05, 0.4, crackle(0.8, 90.0) * fall(0.8, 0.01, 0.2))), 0.4, 0.16)


@forge.other("collapse", -4.5, 1, "鍛冶王が倒れ伏す", "Forge Master falls on his face")
def forge_collapse(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.2)), (0.01, 1.0, boom(1.7, 110, 30, 0.42, 3.0)), (0.0, 0.5, anvil(0, 1.2, 0.6)), (0.0, 0.5, stone(0.5, 0.5, 1.3)), (0.03, 0.6, rubble(1.4, 30, 0.8)), (0.12, 0.4, unit(kit.clank(0.6, 260, 0.1)))), 0.7, 0.2)


@forge.voice("burn", -20.0, 1, "残り火が体を包む", "The last embers consume him")
def forge_burn(v):
    sec = 30 * T
    return room(flame(sec, 140, 700, 110.0) * curve(sec, (0, 0), (0.15, 1), (0.7, 0.8), (sec, 0)), 0.4, 0.15)
