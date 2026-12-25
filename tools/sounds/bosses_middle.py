"""大海のリヴァイアサン, 紫電の騎士王 and 血晶の死神: water and whales, thunder and a blade, blood crystal and a chain."""
from boss_kit import *
from thunder_sword import bolt_here, slash

# ================================================================== 大海のリヴァイアサン: it sings like a whale and moves half the sea

leviathan = Of("ocean_leviathan")


def bubbles(sec, rate, low=260.0, high=900.0, density=1.0):
    """Air coming up through water: every bubble a short tone that climbs."""
    def one(_):
        f, long = low * (high / low) ** rnd(), rnd(0.03, 0.08)
        return tone(long, curve(long, (0, f), (long, f * rnd(1.4, 2.0)), log=True)) * np.exp(-clock(long) / (long * 0.35)) * np.minimum(1, clock(long) / 0.003)
    return unit(scatter(sec, int(rate * sec), one, density))


def surge(sec, peak, weight=1.0):
    """A mass of water on its way."""
    path = curve(sec, (0, 260), (peak, 900), (sec, 300), log=True)
    shape = bump(sec, peak, 0.7)
    return mix((0.0, 1.0, air(sec, path, 0.9) * shape), (0.0, 0.7, air(sec, path * 4.5, 0.9) * shape * (0.6 + 0.4 * wander(sec, 40.0))), (0.0, 0.5 * weight, air(sec, 130.0, 0.6) * shape))


def splash(sec, weight=1.0):
    return mix((0.0, 1.0, water(sec, weight)), (0.0, 0.8, surge(sec, 0.05, weight)), (0.0, 0.7 * weight, boom(min(sec, 1.4), 130, 42, 0.25)))


def whale(sec, *pitches, shape, growl=0.6):
    """Long, bending cries, as they carry through a whole ocean, over a growl that throbs."""
    line = curve(sec, *pitches, log=True)
    t = clock(sec)
    call = sum(tone(sec, line * r * (1 + 0.004 * np.sin(2 * np.pi * 5.2 * t)), drift=0.006) * g for r, g in ((2.0, 0.7), (3.0, 1.0), (4.0, 0.7), (5.0, 0.5), (7.0, 0.3), (9.0, 0.2)))
    throb = 0.45 + 0.55 * np.abs(np.sin(np.pi * np.cumsum(curve(sec, (0, 17), (sec * 0.5, 26), (sec, 13))) / SR)) ** 2
    deep = throat_of(sec, pitches, ((((0, 260), (sec * 0.4, 520), (sec, 240)), 0.45, 1.0), (((0, 800), (sec * 0.4, 1300), (sec, 700)), 0.4, 0.5), (((0, 2600), (sec, 2200)), 0.4, 0.25)), 1.0, 0.6, 0.4) * throb
    return mix((0.0, 0.75, unit(call) * shape), (0.0, growl, unit(deep) * shape))


@leviathan.tell("slash", 18, "リヴァイアサンの腕が水を引く", "Leviathan's claw draws the water back")
def leviathan_slash_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, surge(sec, sec * 0.98) * rise(sec, 0.8)), (0.0, 0.5, bubbles(sec, 40) * rise(sec, 1.2)), (0.2, 0.5, whale(sec - 0.2, (0, 60), (sec - 0.2, 92), shape=rise(sec - 0.2, 1.2))))


@leviathan.blow("slash", 2, "リヴァイアサンの爪が水を裂く", "Leviathan's claw tears through")
def leviathan_slash_blow(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.05, 0.95 + 0.05 * v)), (0.04, 0.9, blow(0.85, 1.2)), (0.04, 0.9, splash(0.9, 0.7)), (0.04, 0.4, slice_(0.4, 8000, 1600, 0.06))), 0.5, 0.18)


@leviathan.tell("slam", 22, "リヴァイアサンが両腕を上げる", "Leviathan raises its arms")
def leviathan_slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, surge(sec, sec * 0.98) * rise(sec, 1.0)), (0.0, 0.6, bubbles(sec, 60) * rise(sec, 1.0)), (0.0, 0.5, gathering(sec, 70, 420)), (0.3, 0.6, whale(0.8, (0, 56), (0.8, 110), shape=rise(0.8, 1.2))))


@leviathan.blow("slam", 2, "大波が広がる", "A ring of water runs out", -3.8)
def leviathan_slam_blow(v):
    # and the ring runs outwards for half a second
    return room(mix((0.0, 1.0, blow(1.0, 1.5)), (0.0, 1.0, splash(1.5, 1.0)), (0.01, 0.8, boom(1.7, 112, 30, 0.42, 3.0)), (0.08, 0.7, surge(1.2, 0.3)), (0.02, 0.35, rubble(1.0, 18, 0.8))), 0.7, 0.2)


@leviathan.tell("summon", 22, "深みから呼び声が響く", "A call goes out into the deep")
def leviathan_call_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, whale(sec, (0, 82), (0.4, 124), (0.7, 98), (sec, 165), shape=rise(sec, 0.7), growl=0.3)), (0.0, 0.5, bubbles(sec, 45) * rise(sec, 1.4)))


@leviathan.blow("summon", 1, "海の兵が水から現れる", "Soldiers of the sea appear", -6.0)
def leviathan_call_blow(v):
    return room(mix((0.0, 1.0, splash(1.4, 0.8)), (0.0, 0.8, blow(0.6, 1.0)), (0.22, 0.6, splash(1.0, 0.5)), (0.1, 0.5, bubbles(1.2, 40, density=1.4)), (0.0, 0.3, glimmer(1.2, 784, 12))), 0.6, 0.2)


@leviathan.tell("breath", 21, "リヴァイアサンが息を吸い込む", "Leviathan draws in its breath")
def leviathan_breath_tell(v):
    sec = 21 * T
    drawn = air(sec, curve(sec, (0, 380), (sec, 2300), log=True), 0.8) * rise(sec, 1.8)
    return mix((0.0, 1.0, drawn), (0.0, 0.8, bubbles(sec, 70, 300, 1300) * rise(sec, 1.6)), (0.0, 0.5, gathering(sec, 90, 500)), (0.0, 0.4, whale(sec, (0, 62), (sec, 88), shape=rise(sec, 1.4))))


@leviathan.blow("breath", 1, "激流が薙ぎ払う", "A torrent sweeps the floor", -4.5)
def leviathan_breath_blow(v):
    sec = 1.15  # the jet lasts fourteen ticks
    shape = curve(sec, (0, 1), (0.68, 0.9), (0.8, 0.3), (sec, 0))
    jet = mix((0.0, 1.0, air(sec, 900 * 2 ** wander(sec, 9.0, -0.4, 0.4), 0.9)), (0.0, 0.9, air(sec, 4200.0, 0.9) * (0.5 + 0.5 * wander(sec, 60.0))), (0.0, 0.7, air(sec, 190.0, 0.7) * (0.5 + 0.5 * wander(sec, 20.0))))
    return room(mix((0.0, 0.8, blow(0.8, 1.2)), (0.0, 1.0, unit(jet) * shape), (0.0, 0.5, whale(sec, (0, 120), (0.7, 100), (sec, 60), shape=shape)), (0.0, 0.4, water(sec, 1.0)), (0.6, 0.4, water(0.9, 0.7))), 0.6, 0.18)


@leviathan.voice("idle", "idle", 3, "リヴァイアサンがうたう", "Leviathan sings")
def leviathan_idle(v):
    sec = 2.2
    lines = (((0, 58), (0.8, 82), (sec, 62)), ((0, 88), (0.7, 64), (sec, 74)), ((0, 62), (1.2, 70), (1.7, 98), (sec, 80)))
    return room(mix((0.0, 1.0, whale(sec, *lines[v], shape=bump(sec, 0.8, 0.8), growl=0.45)), (0.3, 0.3, bubbles(1.4, 14))), 0.8, 0.3)


@leviathan.voice("hurt", "hurt", 3, "リヴァイアサンが悶える", "Leviathan writhes")
def leviathan_hurt(v):
    return room(mix((0.0, 1.0, whale(0.55, (0, 140 + 14 * v), (0.12, 190 + 14 * v), (0.55, 100), shape=bump(0.55, 0.1, 0.8))), (0.0, 0.7, water(0.4, 0.3)), (0.0, 0.5, blow(0.4, 0.8))), 0.3, 0.16)


@leviathan.voice("death", "roar", 1, "リヴァイアサンが叫ぶ", "Leviathan cries out")
def leviathan_death(v):
    sec = 2.5
    return room(mix((0.0, 1.0, whale(sec, (0, 118), (0.3, 170), (1.1, 116), (sec, 44), shape=swell(sec, 0.15, 1.2), growl=0.7)), (0.0, 0.5, splash(1.2, 0.6)), (1.0, 0.3, bubbles(1.4, 24))), 0.9, 0.26)


@leviathan.other("step", -12.5, 3, "リヴァイアサンが這う", "Leviathan crawls")
def leviathan_step(v):
    return room(mix((0.0, 1.0, tramp(1.0, water(0.4, 0.3), v, 0.7, 4)), (0.02, 0.3, bubbles(0.4, 16))), 0.3, 0.12)


@leviathan.other("pool", -8.5, 1, "床が海に変わる", "The floor turns into the sea")
def leviathan_pool(v):
    sec = 20 * T  # until it bursts out
    return mix((0.0, 1.0, bubbles(sec, 90, 220, 1100, 0.6) * rise(sec, 1.0)), (0.0, 0.8, surge(sec, sec * 0.98) * rise(sec, 1.2)), (0.0, 0.5, whale(sec, (0, 44), (sec, 70), shape=rise(sec, 1.2))))


@leviathan.other("burst", -4.0, 1, "海から巨体が躍り出る", "Something huge bursts out of the sea")
def leviathan_burst(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.4)), (0.0, 1.0, splash(2.0, 1.0)), (0.01, 0.8, boom(1.8, 115, 30, 0.42, 3.0)), (0.12, 0.6, splash(1.6, 0.8)), (0.4, 0.5, water(1.6, 1.0))), 0.8, 0.2)


@leviathan.other("hands", -4.5, 1, "両腕が床を打つ", "Both claws come down")
def leviathan_hands(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.4)), (0.05, 0.8, blow(0.95, 1.2)), (0.0, 0.9, splash(1.3, 0.9)), (0.01, 0.7, boom(1.5, 112, 31, 0.38, 3.0)), (0.03, 0.4, rubble(1.0, 22, 0.8))), 0.7, 0.2)


@leviathan.voice("roar", "roar", 1, "リヴァイアサンが吠える", "Leviathan roars")
def leviathan_roar(v):
    sec = 2.4
    return room(mix((0.0, 1.0, whale(sec, (0, 70), (0.4, 128), (0.9, 150), (1.6, 118), (sec, 60), shape=swell(sec, 0.35, 1.7), growl=1.0)), (0.0, 0.3, water(1.6, 0.8))), 0.9, 0.24)


@leviathan.other("slump", -7.0, 1, "リヴァイアサンが力尽きる", "Leviathan goes limp")
def leviathan_slump(v):
    return room(mix((0.0, 1.0, blow(0.95, 0.9)), (0.0, 0.8, splash(1.1, 0.7)), (0.1, 0.5, blow(0.7, 0.7)), (0.05, 0.4, rubble(0.8, 12, 0.8))), 0.5, 0.17)


@leviathan.other("sink", -9.0, 1, "海が巨体を連れ去る", "The sea takes it back")
def leviathan_sink(v):
    sec = 48 * T
    t = clock(sec)
    turn = 0.55 + 0.45 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 1.2), (sec, 5.0))) / SR)  # a whirlpool, faster and faster
    shape = curve(sec, (0, 0), (0.3, 1), (1.9, 0.9), (sec, 0))
    pull = mix((0.0, 1.0, air(sec, curve(sec, (0, 620), (sec, 260), log=True) * 2 ** (turn * 0.8), 0.7) * turn), (0.0, 0.5, air(sec, 3000 * 2 ** (turn * 0.5), 0.8) * turn))
    return room(mix((0.0, 1.0, unit(pull) * shape), (0.0, 0.6, bubbles(sec, 45, 180, 800) * shape), (0.5, 0.6, splash(1.2, 0.6)), (1.1, 0.5, splash(1.2, 0.7)), (0.3, 0.3, whale(1.9, (0, 60), (1.9, 32), shape=fall(1.9, 0.2, 0.7), growl=0.3))), 0.7, 0.2)


# ================================================================== 紫電の騎士王: thunder in his armour, and in his sword

storm = Of("storm_swordmaster")
VISOR = (420, 760, 1310, 2150)


def storm_voice(sec, *pitches, shape, rough=0.45):
    """A knight, but the storm speaks with him."""
    x = throat_of(sec, pitches, ((((0, 420), (sec * 0.3, 760), (sec, 430)), 0.4, 1.0), (((0, 1050), (sec * 0.3, 1450), (sec, 980)), 0.35, 0.8), (((0, 2900), (sec, 2600)), 0.35, 0.35)), shape, rough, 0.3, 0.35)
    return mix((0.0, 1.0, inside(x, VISOR, 0.45, 0.025)), (0.0, 0.35, crackle(sec, 260.0) * shape), (0.0, 0.5, unit(band(noise(sec), 60, 260, 1)) * shape * wander(sec, 12.0)))


def charge(sec, power=1.6):
    """Electricity gathers: a hiss that climbs, and more and more little sparks. No hum, or it would be a broken lamp."""
    return mix((0.0, 1.0, gathering(sec, 130, 900)), (0.0, 0.8, crackle(sec, 480.0) * rise(sec, power)), (0.0, 0.3, air(sec, 7500.0, 0.5) * rise(sec, power + 1)))


def plates(sec, many):
    return scatter(sec, many, lambda p: kit.clank(0.18, rnd(520, 1150), rnd(0.02, 0.05), 0.74, 1.0), 1.1)


@storm.tell("slash", 19, "騎士王の剣が雷を帯びる", "Lightning gathers on his sword")
def storm_slash_tell(v):
    sec = 19 * T
    return mix((0.0, 1.0, charge(sec)), (0.0, 0.6, kit.scrape(sec, 1100, 3600) * rise(sec, 2.4)), (0.0, 0.4, plates(sec, 6)))


@storm.blow("slash", 2, "雷の剣が薙ぎ払う", "A sweep of lightning")
def storm_slash_blow(v):
    return room(mix((0.0, 1.0, heave(0.8, 0.05, 1.1)), (0.04, 1.0, slash(v, 1.6)), (0.04, 0.8, blow(0.7, 1.3)), (0.045, 0.4, shing(1.0, 2300 + 200 * v, 10500, 0.22)), (0.04, 0.8, bolt_here(1.2, 24.0, 1.2, 0.8))), 0.45, 0.15)


@storm.tell("slam", 22, "騎士王が剣を天に掲げる", "He raises his sword to the sky")
def storm_slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, charge(sec, 2.0)), (0.0, 0.7, kit.rumble(sec, 80, 6) * rise(sec, 1.6)), (0.4, 0.6, storm_voice(0.7, (0, 92), (0.7, 152), shape=rise(0.7, 1.2))))


@sound("monster.storm_swordmaster.slam.blow", -4.0, 2, ja="剣とともに雷が落ちる", en="Lightning comes down with his sword", natural=True)
def storm_slam_blow(v):
    return mix((0.0, 0.8, blow(1.0, 1.5)), (0.0, 0.6, slash(v, 1.8)), (0.0, 1.0, bolt_here(3.2, 22.0, 0.9, 1.1)), (0.02, 0.35, rubble(1.2, 24, 0.8)), (0.1, 0.3, crackle(0.9, 380.0) * fall(0.9, 0.05, 0.3)))


@storm.tell("summon", 24, "雷雲が集まる", "Thunderclouds gather")
def storm_call_tell(v):
    sec = 24 * T
    return mix((0.0, 1.0, kit.rumble(sec, 95, 7, sec * 0.9)), (0.0, 0.8, charge(sec, 1.8)), (0.0, 0.5, wind(sec, 200, 700, sec * 0.95)))


@sound("monster.storm_swordmaster.summon.blow", -6.0, 1, ja="雷とともに兵が現れる", en="Soldiers arrive with lightning", natural=True)
def storm_call_blow(v):
    return mix((0.0, 1.0, bolt_here(2.2, 26.0, 1.0, 1.0)), (0.0, 0.6, slash(0, 1.4)), (0.13, 0.7, bolt_here(1.8, 30.0, 1.1, 1.0)), (0.13, 0.4, slash(1, 1.2)))


@storm.tell("dash", 24, "騎士王が構え、狙いを定める", "He takes aim")
def storm_dash_tell(v):
    # a clack when the lane is fixed: from then on step aside
    sec, locks = 24 * T, 15 * T
    return mix((0.0, 1.0, charge(sec, 2.2)), (0.0, 0.5, kit.scrape(locks, 900, 2300) * bump(locks, locks * 0.8, 0.8)), (locks, 0.9, kit.clank(0.25, 820, 0.05, 0.75, 1.2)), (locks, 0.5, snap(1.4)),
               (locks, 0.7, shing(sec - locks, 3200, 11500, 0.6) * rise(sec - locks, 1.2)))


@sound("monster.storm_swordmaster.dash.blow", -4.5, 2, ja="騎士王が閃光となって駆ける", en="He is gone in a flash", natural=True)
def storm_dash_blow(v):
    return mix((0.0, 1.0, slash(v, 2.0)), (0.0, 0.8, heave(0.7, 0.04, 1.25)), (0.0, 0.8, bolt_here(1.9, 20.0, 1.1, 1.2)), (0.16, 0.6, slash(1 - v, 1.4)), (0.0, 0.5, blow(0.6, 1.2)))


@sound("monster.storm_swordmaster.dash.follow", -6.0, 2, ja="駆けた跡に雷が走る", en="Lightning follows his path", natural=True)
def storm_follow(v):
    return mix((0.0, 0.6, crackle(0.5, 700.0) * fall(0.5, 0.004, 0.12)), (0.0, 0.5, snap(1.4)), (0.0, 1.0, bolt_here(1.6, 24.0, 1.1, 1.0)))


@storm.tell("flurry", 16, "剣が連撃の構えに入る", "His sword quivers")
def storm_flurry_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, charge(sec, 1.4)), (0.0, 0.7, shing(sec, 2900, 11000, 0.9) * rise(sec, 1.6) * (0.4 + 0.6 * wander(sec, 26.0))), (0.0, 0.5, plates(sec, 6)))


@storm.blow("flurry", 2, "雷の連撃", "A cut of lightning", -6.5)
def storm_flurry_blow(v):
    return room(mix((0.0, 1.0, heave(0.45, 0.04, 1.2 + 0.1 * v)), (0.03, 1.0, slash(v, 1.2)), (0.03, 0.6, blow(0.45, 1.3)), (0.03, 0.6, bolt_here(0.7, 20.0, 1.3, 1.0))), 0.35, 0.14)


@storm.other("flurry.last", -4.5, 1, "とどめの一太刀", "The last cut")
def storm_flurry_last(v):
    return room(mix((0.0, 1.0, heave(0.85, 0.04, 1.15)), (0.03, 1.0, slash(0, 2.0)), (0.03, 0.9, blow(0.85, 1.4)), (0.035, 0.4, shing(1.1, 2200, 10500, 0.24)), (0.03, 0.6, bolt_here(1.8, 22.0, 1.0, 1.1))), 0.5, 0.16)


@storm.voice("idle", "idle", 3, "騎士王の鎧に電気が走る", "Sparks run over his armour")
def storm_idle(v):
    sec = 1.4
    return room(mix((0.0, 1.0, storm_voice(sec, (0, 78 + 6 * v), (0.5, 92 + 5 * v), (sec, 70), shape=bump(sec, 0.5, 0.8))), (0.1, 0.5, crackle(1.2, 160.0)), (0.6, 0.25, plates(0.5, 3))), 0.4, 0.18)


@storm.voice("hurt", "hurt", 3, "騎士王の鎧が火花を散らす", "His armour throws sparks")
def storm_hurt(v):
    return room(mix((0.0, 1.0, kit.clank(0.35, 560 + 70 * v, 0.06, 0.76, 1.2)), (0.0, 0.5, snap()), (0.0, 0.6, crackle(0.35, 700.0) * fall(0.35, 0.003, 0.09)), (0.0, 0.7, storm_voice(0.42, (0, 150 + 12 * v), (0.09, 178), (0.42, 104), shape=bump(0.42, 0.08, 0.8), rough=0.6))), 0.25, 0.13)


@storm.voice("death", "roar", 1, "騎士王が崩れる", "He is struck down")
def storm_death(v):
    sec = 1.8
    return room(mix((0.0, 1.0, storm_voice(sec, (0, 134), (0.25, 172), (0.9, 118), (sec, 52), shape=swell(sec, 0.12, 0.8), rough=0.6)), (0.0, 0.7, bolt_here(1.6, 26.0, 1.0, 0.8)), (0.0, 0.5, kit.clank(0.6, 380, 0.1))), 0.6, 0.18)


@storm.other("step", -12.5, 3, "騎士王の足音", "He walks")
def storm_step(v):
    return room(mix((0.0, 1.0, tramp(0.95, kit.clank(0.25, 560 + 50 * v, 0.04, 0.74), v, 0.6, 4)), (0.01, 0.25, crackle(0.25, 260.0))), 0.25, 0.1)


@storm.other("gather", -10.0, 1, "雷が降りそそぐ", "The air is full of lightning")
def storm_gather(v):
    sec = 18 * T  # until he lands
    return mix((0.0, 1.0, charge(sec, 1.8)), (0.0, 0.8, kit.rumble(sec, 90, 7, sec * 0.9)), (0.0, 0.5, whoosh(sec, sec * 0.97, 200, 1400, 0.6, 0.6)))


@sound("monster.storm_swordmaster.spark", -8.5, 3, ja="小さな雷が落ちる", en="A small stroke of lightning", natural=True)
def storm_spark(v):
    return mix((0.0, 0.7, snap(1.5)), (0.0, 0.7, crackle(0.4, 800.0) * fall(0.4, 0.003, 0.09)), (0.0, 1.0, bolt_here(1.0, 34.0, 1.2, 0.9)))


@sound("monster.storm_swordmaster.land", -3.8, 1, ja="騎士王が雷とともに降り立つ", en="He comes down with the lightning", natural=True)
def storm_land(v):
    return mix((0.0, 0.8, blow(1.0, 1.6)), (0.0, 1.0, bolt_here(4.2, 22.0, 0.85, 1.1)), (0.0, 0.5, slash(0, 1.8)), (0.0, 0.4, shing(1.2, 1800, 9500, 0.28)), (0.02, 0.4, rubble(1.4, 30, 0.8)))


@storm.other("charge", -9.5, 1, "剣に紫電が満ちる", "His sword fills with lightning")
def storm_charge(v):
    return mix((0.0, 1.0, charge(15 * T, 2.4)), (0.0, 0.7, shing(15 * T, 2600, 11000, 1.5) * rise(15 * T, 2.0)), (0.0, 0.4, kit.rumble(15 * T, 90, 8, 0.7)))


@sound("monster.storm_swordmaster.bolt", -4.5, 1, ja="轟雷が落ちる", en="A mighty bolt strikes", natural=True)
def storm_bolt(v):
    return mix((0.0, 0.6, slash(0, 2.0)), (0.0, 1.0, bolt_here(4.5, 24.0, 0.85, 1.1)), (0.14, 0.5, bolt_here(3.0, 40.0, 0.9, 0.9)))


@storm.voice("roar", "roar", 1, "騎士王が吠える", "He roars")
def storm_roar(v):
    sec = 1.8
    return room(mix((0.0, 1.0, drive(storm_voice(sec, (0, 92), (0.28, 152), (1.1, 138), (sec, 78), shape=swell(sec, 0.28, 1.2), rough=0.55), 1.7))), 0.7, 0.18)


@storm.other("kneel", -6.5, 1, "騎士王が膝をつく", "He drops to his knees")
def storm_kneel(v):
    return room(mix((0.0, 1.0, blow(0.85, 1.0)), (0.0, 0.7, kit.clank(0.6, 400, 0.1, 0.76, 1.1)), (0.09, 0.5, kit.clank(0.4, 590, 0.07)), (0.1, 0.5, plates(0.7, 7)), (0.05, 0.4, crackle(0.8, 300.0) * fall(0.8, 0.02, 0.25))), 0.45, 0.16)


@storm.other("fade", -11.0, 1, "剣の光が消えていく", "The light of his sword dies")
def storm_fade(v):
    sec = 0.9  # it is gone after eleven ticks
    shape = curve(sec, (0, 0.6), (0.4, 1), (0.55, 0.2), (sec, 0))
    return room(mix((0.0, 1.0, air(sec, curve(sec, (0, 2600), (sec, 240), log=True), 0.6) * shape), (0.0, 0.8, crackle(sec, 360.0) * shape), (0.5, 0.6, kit.thump(0.35, 170, 55, 0.09))), 0.5, 0.18)


@sound("monster.storm_swordmaster.burst", -4.0, 1, ja="雷が騎士王を連れ去る", en="The lightning takes him", natural=True)
def storm_burst(v):
    return mix((0.0, 0.7, blow(0.9, 1.5)), (0.0, 0.6, slash(1, 2.2)), (0.0, 1.0, bolt_here(5.0, 22.0, 0.8, 1.1)), (0.1, 0.6, bolt_here(3.5, 34.0, 0.9, 1.0)), (0.2, 0.25, crackle(1.6, 300.0) * fall(1.6, 0.1, 0.5)))


# ================================================================== 血晶の死神: crystals that drink blood, and an axe on a chain

reaper = Of("blood_reaper")


def gore(v, sec=0.9, pitch=1.0):
    """Blood crystal: darker than amethyst, brittle, and something wet in it."""
    return mix((0.0, 0.9, unit(modes(sec, [(f * pitch * (1 + 0.05 * v), d, g) for f, d, g in ((466, 0.12, 0.8), (739, 0.1, 1.0), (1108, 0.08, 0.7), (1864, 0.06, 0.6), (2960, 0.04, 0.5), (4700, 0.03, 0.35))]))),
               (0.0, 0.7, shatter(sec, 14, 0.75)), (0.0, 0.35, water(min(sec, 0.35), 0.2)))


def reaper_voice(sec, *pitches, shape, rough=0.7):
    """Two voices at once, a rasp and a whisper, that do not quite agree."""
    low = throat_of(sec, pitches, ((((0, 300), (sec * 0.3, 560), (sec, 280)), 0.45, 1.0), (((0, 850), (sec * 0.3, 1200), (sec, 760)), 0.4, 0.7)), shape, rough, 0.9)
    high = throat_of(sec, [(t, p * 1.42) for t, p in pitches], ((((0, 700), (sec, 620)), 0.35, 1.0), (((0, 2300), (sec, 1900)), 0.4, 0.6)), shape, rough, 0.6)
    rasp = air(sec, 2400 * 2 ** wander(sec, 9.0, -0.5, 0.5), 0.7) * (0.25 + 0.75 * wander(sec, 48.0) ** 2) * shape
    return mix((0.0, 1.0, low), (0.0, 0.45, high), (0.0, 0.5, rasp))


@reaper.tell("slash", 20, "死神が大斧を振りかぶる", "Reaper swings back his axe")
def reaper_slash_tell(v):
    sec = 20 * T
    return mix((0.0, 0.9, gathering(sec, 80, 520)), (0.0, 0.6, chain(sec, 12, 0.9) * rise(sec, 0.8)), (0.0, 0.6, kit.scrape(sec, 600, 2100, 45) * rise(sec, 2.2)), (0.4, 0.6, reaper_voice(0.6, (0, 62), (0.6, 100), shape=rise(0.6, 1.1))))


@reaper.blow("slash", 2, "死神の斧が大地を裂く", "Reaper cleaves the ground")
def reaper_slash_blow(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.04, 1.0)), (0.03, 1.0, blow(0.95, 1.4)), (0.035, 0.4, shing(1.0, 2000 + 200 * v, 9500, 0.22)), (0.04, 0.5, gore(v, 0.9)), (0.05, 0.35, chain(0.6, 9))), 0.5, 0.18)


@reaper.other("spike", -9.0, 3, "血晶が突き出る", "Blood crystal breaks out")
def reaper_spike(v):
    # several of them within half a second
    return room(mix((0.0, 1.0, blow(0.45, 1.2)), (0.0, 0.9, gore(v, 0.6, 0.9 + 0.1 * v)), (0.0, 0.4, stone(0.25, 0.9 + 0.1 * v)), (0.01, 0.3, rubble(0.35, 7))), 0.3, 0.13)


@reaper.tell("slam", 21, "鎖の斧が振り回される", "The axe whirls on its chain")
def reaper_slam_tell(v):
    sec = 21 * T
    # three rounds over his head, each faster than the last
    rounds = mix(*[(at, g, whoosh(long, long * 0.55, 240, 1300 + 250 * i, 0.55, 0.7)) for i, (at, g, long) in enumerate(((0.0, 0.5, 0.45), (0.37, 0.75, 0.38), (0.68, 1.0, 0.37)))])
    return mix((0.0, 1.0, pad(rounds, sec)), (0.0, 0.7, chain(sec, 22) * rise(sec, 1.0)), (0.0, 0.3, gathering(sec, 80, 420)))


@reaper.blow("slam", 2, "鎖の斧が突き刺さる", "The axe strikes home", -4.0)
def reaper_slam_blow(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 0.6, shing(1.2, 1900 + 150 * v, 9500, 0.26)), (0.01, 0.7, boom(1.4, 120, 34, 0.34, 3.0)), (0.0, 0.5, gore(v, 0.9, 0.85)), (0.03, 0.5, rubble(1.1, 24, 0.8)), (0.06, 0.5, chain(0.8, 14))), 0.6, 0.18)


@reaper.other("pull", -7.5, 1, "鎖が引き戻される", "The chain is pulled back")
def reaper_pull(v):
    sec = 0.55  # seven ticks until he has it back
    return room(mix((0.0, 1.0, chain(sec, 30, 1.0, 0.8)), (0.0, 0.7, kit.scrape(sec, 700, 2600, 70) * bump(sec, 0.3, 0.8)), (0.0, 0.8, whoosh(sec, 0.3, 300, 1500, 0.6, 0.6)), (0.35, 0.9, blow(0.5, 1.1)), (0.35, 0.6, kit.clank(0.3, 520, 0.06, 0.75, 1.1))), 0.35, 0.14)


@reaper.tell("summon", 32, "背中の血晶が膨れ上がる", "The crystals on his back swell")
def reaper_call_tell(v):
    sec = 32 * T  # they burst after 22 ticks and come down after 32
    swells = 22 * T
    return mix((0.0, 0.9, pad(gathering(swells, 90, 700), sec)), (0.0, 0.6, pad(scatter(swells, 16, lambda p: gore(int(rnd(0, 3)), 0.2, 1.2), 0.7), sec)), (0.3, 0.7, pad(reaper_voice(swells - 0.3, (0, 58), (swells - 0.3, 112), shape=rise(swells - 0.3, 1.2)), sec - 0.3)),
               (swells, 0.8, whoosh(sec - swells, (sec - swells) * 0.95, 1500, 420, 0.7, 0.6)))


@reaper.other("shatter", -4.8, 1, "背中の血晶が砕け散る", "The crystals on his back burst")
def reaper_shatter(v):
    return room(mix((0.0, 1.0, blow(0.8, 1.5)), (0.0, 1.0, shatter(1.4, 50, 0.8)), (0.0, 0.6, gore(0, 1.2, 0.8)), (0.0, 0.8, reaper_voice(1.0, (0, 110), (0.2, 128), (1.0, 62), shape=swell(1.0, 0.08, 0.4)))), 0.6, 0.18)


@reaper.blow("summon", 1, "血晶が降りそそぐ", "Blood crystal rains down")
def reaper_call_blow(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.4)), (0.05, 0.8, blow(0.8, 1.2)), (0.0, 0.7, gore(1, 1.2, 0.8)), (0.05, 0.6, gore(2, 1.2, 0.95)), (0.0, 0.6, boom(1.2, 120, 36, 0.3)), (0.03, 0.4, rubble(1.0, 22, 0.8))), 0.6, 0.18)


@reaper.voice("idle", "idle", 3, "死神が息をする", "Reaper breathes")
def reaper_idle(v):
    sec = 1.7
    return room(mix((0.0, 1.0, reaper_voice(sec, (0, 48 + 3 * v), (0.6, 56 + 4 * v), (sec, 42), shape=bump(sec, 0.6, 0.8))), (0.9, 0.3, chain(0.6, 6, 0.9))), 0.4, 0.18)


@reaper.voice("hurt", "hurt", 3, "死神の血晶が欠ける", "Reaper's crystal chips")
def reaper_hurt(v):
    return room(mix((0.0, 1.0, gore(v, 0.5, 1.0 + 0.08 * v)), (0.0, 0.6, blow(0.35, 1.0)), (0.0, 0.8, reaper_voice(0.45, (0, 104 + 10 * v), (0.1, 126), (0.45, 74), shape=bump(0.45, 0.09, 0.8)))), 0.25, 0.14)


@reaper.voice("death", "roar", 1, "死神が呻く", "Reaper wails")
def reaper_death(v):
    sec = 2.1
    return room(mix((0.0, 1.0, reaper_voice(sec, (0, 98), (0.3, 134), (1.0, 88), (sec, 36), shape=swell(sec, 0.14, 0.9))), (0.0, 0.4, souls(sec, (87, 103.8, 130.8), swell(sec, 0.3, 1.0), 0.6))), 0.7, 0.2)


@reaper.other("step", -12.5, 3, "死神の足音", "Reaper walks")
def reaper_step(v):
    return room(mix((0.0, 1.0, tramp(1.05, gore(v, 0.3, 0.8), v, 0.35, 5)), (0.04, 0.35, chain(0.3, 5))), 0.28, 0.11)


@reaper.other("grow", -10.0, 3, "血晶が育つ", "Blood crystal grows")
def reaper_grow(v):
    cracks = scatter(0.35, 12, lambda p: gore(v, 0.12, rnd(1.0, 1.7)), 0.8)
    return room(mix((0.0, 0.9, unit(cracks)), (0.02, 0.8, gore(v, 0.7, 0.8 + 0.12 * v)), (0.0, 0.5, creak(0.35, 140, 420))), 0.35, 0.15)


@reaper.other("rise", -8.5, 1, "死神が地の底から上がる", "Reaper comes up from below")
def reaper_rise(v):
    sec = 24 * T
    return room(mix((0.0, 1.0, kit.grind(sec, 0.8, 26) * curve(sec, (0, 0.3), (0.8, 1), (sec, 0.5))), (0.0, 0.8, rubble(sec, 34, 0.8)), (0.1, 0.4, chain(1.0, 14)), (0.0, 0.6, reaper_voice(sec, (0, 40), (sec, 62), shape=rise(sec, 1.0)))), 0.4, 0.15)


@reaper.voice("roar", "roar", 1, "死神が吠える", "Reaper roars")
def reaper_roar(v):
    sec = 2.0
    return room(mix((0.0, 1.0, drive(reaper_voice(sec, (0, 62), (0.3, 106), (1.2, 92), (sec, 48), shape=swell(sec, 0.3, 1.3)), 1.7)), (0.0, 0.3, chain(1.2, 14))), 0.7, 0.2)


@reaper.other("burst", -4.0, 1, "血晶が一斉に砕ける", "All the crystal bursts")
def reaper_burst(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.0, 1.0, shatter(2.0, 80, 0.8)), (0.0, 0.7, gore(0, 1.4, 0.75)), (0.01, 0.8, boom(1.7, 120, 32, 0.4, 3.0)), (0.05, 0.4, rubble(1.3, 24, 0.8))), 0.8, 0.2)


@reaper.other("beat", -8.5, 1, "血晶が脈打つ", "The crystal beats")
def reaper_beat(v):
    return room(mix((0.0, 1.0, heartbeat(1.0)), (0.0, 0.35, gore(0, 0.4, 0.8)), (0.19, 0.2, gore(1, 0.4, 0.8))), 0.35, 0.16)


@reaper.other("kneel", -6.5, 1, "死神が膝をつく", "Reaper drops to his knees")
def reaper_kneel(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.0)), (0.0, 0.5, gore(1, 0.7, 0.8)), (0.12, 0.7, kit.clank(0.7, 330, 0.11, 0.75, 1.0)), (0.19, 0.6, chain(0.9, 22, 0.95, 1.4)), (0.02, 0.4, rubble(0.8, 14, 0.8))), 0.45, 0.16)
