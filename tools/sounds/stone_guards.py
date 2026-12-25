"""遺跡の石の敵: soldiers, golems and archers of stone and moss; big ones are lower and slower."""
from book import sound
from kit import *

T = 0.05
CHEST = ((150, 0.4, 1.0), (330, 0.35, 0.9), (640, 0.35, 0.5), (1500, 0.4, 0.15))


def groan(sec, low, high, peak=0.35, rough=0.6, pitch=1.0):
    """No throat, only blocks that rub against one another until it sounds like a voice."""
    line = curve(sec, (0, low), (sec * peak, high), (sec, low * 0.85), log=True)
    voice = throat(sec, line, tuple((f * pitch, w, g) for f, w, g in CHEST), rough, 0.35)
    return (voice + grind(sec, pitch, 30) * 1.1) * bump(sec, sec * peak, 0.75)


@sound("monster.stone.attack.tell", "tell", 2, ticks=7, ja="石の腕が振り上げられる", en="Stone arm rises")
def attack_tell(v):
    sec = 7 * T
    return mix((0.0, 1.0, grind(sec, 1.3 + 0.1 * v, 45) * rise(sec, 1.3)), (0.0, 0.5, scatter(sec, 4, lambda p: pebble())), (0.0, 0.5, whoosh(sec, sec * 0.85, 250, 700, 0.5) * rise(sec, 1.0)))


@sound("monster.stone.attack.blow", "blow", 3, ja="石の刃がうなる", en="Stone blade swings")
def attack_blow(v):
    return room(mix((0.0, 1.0, whoosh(0.3, 0.06, 330 + 40 * v, 980 + 90 * v, 0.6, 0.6)), (0.05, 0.7, stone(0.25, 1.15 + 0.1 * v)), (0.06, 0.45, rubble(0.3, 5, 1.1))), 0.2, 0.1)


@sound("monster.stone.idle", "idle", 3, ja="石の兵がうめく", en="Stone guard groans")
def idle(v):
    return room(mix(groan(0.9, 78 + 6 * v, 96 + 5 * v, 0.4, 0.6, 1.25), (0.5, 0.25, rubble(0.4, 4))), 0.25, 0.1)


@sound("monster.stone.hurt", "hurt", 3, ja="石の兵が欠ける", en="Stone guard chips")
def hurt(v):
    return room(mix((0.0, 1.0, stone(0.3, 1.1 + 0.12 * v, 1.2)), (0.01, 0.7, rubble(0.35, 9, 1.1)), (0.0, 0.45, groan(0.3, 110, 135, 0.25, 0.6, 1.3))), 0.18, 0.1)


@sound("monster.stone.death", "death", 2, ja="石の兵が崩れる", en="Stone guard crumbles")
def death(v):
    return room(mix((0.0, 0.9, groan(0.8, 60, 118, 0.15, 0.7, 1.15)), (0.05, 1.0, stone(0.3, 0.95)), (0.22, 0.9, stone(0.3, 0.8 + 0.1 * v)), (0.38, 0.7, stone(0.3, 1.05)), (0.05, 0.9, rubble(1.0, 26)), (0.22, 0.6, thump(0.3, 140, 60, 0.08))), 0.3, 0.12)


# ------------------------------------------------------------------ the big ones

@sound("monster.stone_big.attack.tell", "tell", 1, ticks=12, ja="巨大な石の腕が上がる", en="Huge stone arm rises")
def big_attack_tell(v):
    sec = 12 * T
    return mix((0.0, 1.0, grind(sec, 0.8, 28) * rise(sec, 1.3)), (0.0, 0.7, groan(sec, 48, 82, 0.85, 0.5, 0.85) * rise(sec, 0.8)), (0.0, 0.5, scatter(sec, 7, lambda p: pebble(0.8))))


@sound("monster.stone_big.attack.blow", "blow", 2, ja="石の拳が叩きつけられる", en="Stone fist comes down")
def big_attack_blow(v):
    return room(mix((0.0, 0.65, thump(0.6, 160, 52, 0.13)), (0.0, 1.3, stone(0.4, 0.75 + 0.07 * v, 1.4)), (0.0, 0.7, air(0.25, 340.0, 0.7) * fall(0.25, 0.002, 0.05)), (0.02, 1.0, rubble(0.7, 16, 0.9)), (0.0, 0.5, whoosh(0.3, 0.02, 700, 250, 0.7))), 0.35, 0.14)


@sound("monster.stone_big.idle", "idle", 3, ja="巨石がうなる", en="Great stone rumbles")
def big_idle(v):
    return room(mix(groan(1.4, 44 + 3 * v, 58 + 3 * v, 0.4, 0.7, 0.8), (0.8, 0.25, rubble(0.6, 5, 0.8))), 0.35, 0.12)


@sound("monster.stone_big.hurt", "hurt", 3, ja="巨石にひびが入る", en="Great stone cracks")
def big_hurt(v):
    return room(mix((0.0, 1.0, stone(0.35, 0.72 + 0.08 * v, 1.3)), (0.0, 0.7, thump(0.22, 150, 65, 0.06)), (0.01, 0.8, rubble(0.45, 12, 0.85)), (0.02, 0.4, groan(0.45, 62, 84, 0.25, 0.7, 0.9))), 0.25, 0.12)


@sound("monster.stone_big.death", "roar", 1, ja="巨石が崩れ落ちる", en="Great stone collapses")
def big_death(v):
    falls = [(at, g, stone(0.4, p, 1.1)) for at, g, p in ((0.3, 0.9, 0.7), (0.52, 1.0, 0.55), (0.7, 0.8, 0.8), (0.95, 0.6, 0.65))]
    return room(mix((0.0, 0.8, groan(1.2, 38, 76, 0.15, 0.7, 0.8)), *falls, (0.52, 1.1, thump(0.8, 130, 36, 0.25)), (0.25, 0.9, rubble(1.7, 46, 0.8)), (0.3, 0.5, rumble(1.5, 60, 9))), 0.5, 0.18)


@sound("monster.stone_big.step", "step", 3, ja="巨石の足音", en="Great stone walks")
def big_step(v):
    return room(mix((0.0, 0.55, thump(0.35, 130 - 6 * v, 54, 0.08)), (0.0, 1.1, stone(0.3, 0.75 + 0.06 * v)), (0.03, 0.6, rubble(0.3, 6, 0.9))), 0.25, 0.1)


@sound("monster.ruin_colossus.slam.tell", "big_tell", 1, ticks=22, ja="大槌が振りかぶられる", en="A huge hammer is lifted")
def slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, grind(sec, 0.7, 24) * rise(sec, 1.5)), (0.0, 1.0, groan(sec, 40, 88, 0.9, 0.5, 0.8) * rise(sec, 1.4)), (0.0, 0.7, choir(sec, (73, 110, 147), rise(sec, 2.2), 8.0)), (0.0, 0.6, scatter(sec, 12, lambda p: pebble(0.8), 0.7)))


@sound("monster.ruin_colossus.slam.blow", "huge", 1, ja="大槌が大地を揺らす", en="A huge hammer shakes the ground")
def slam_blow(v):
    ring = air(1.0, curve(1.0, (0, 700), (1.0, 180), log=True), 0.6) * bump(1.0, 0.16, 0.8)  # the shock that runs out over the floor
    return room(mix((0.0, 0.9, thump(1.1, 150, 38, 0.28)), (0.0, 1.4, stone(0.4, 0.65, 1.6)), (0.0, 1.0, crack(0.3, 3, 0.03, 0.45)), (0.02, 0.9, rubble(1.3, 36, 0.8)), (0.05, 0.8, ring), (0.03, 0.6, rumble(1.4, 80, 8))), 0.6, 0.2)


# ------------------------------------------------------------------ bows

@sound("monster.bow.shoot.tell", "tell", 2, ticks=13, ja="弓が引き絞られる", en="A bow is drawn")
def bow_tell(v):
    sec = 13 * T
    # the wood creaks in little jumps, the string climbs
    creaks = unit(scatter(sec, 26, lambda p: modes(0.04, [(rnd(420, 760) * (1 + 0.4 * p), 0.008, 0.8), (rnd(1100, 1700), 0.005, 0.4)]), 0.8))
    return mix((0.0, 1.0, creaks * rise(sec, 0.8)), (0.0, 0.5, air(sec, curve(sec, (0, 350), (sec, 1100), log=True), 0.35) * rise(sec, 1.6)),
               (0.0, 0.10, tone(sec, curve(sec, (0, 120), (sec, 260), log=True), "saw") * rise(sec, 2.0)))


def string(sec, pitch, ring):
    return unit(modes(sec, [(pitch * k, ring / k ** 0.6, 1.0 / k) for k in range(1, 8)], 0.003))


@sound("monster.bow.shoot.blow", "blow", 3, ja="矢が放たれる", en="An arrow flies")
def bow_blow(v):
    return room(mix((0.0, 1.0, string(0.25, 150 + 9 * v, 0.045)), (0.0, 0.8, click(0.004, 500, 4000)), (0.01, 0.9, whoosh(0.28, 0.04, 1000, 2300, 0.45)), (0.0, 0.4, thump(0.12, 200, 110, 0.03))), 0.18, 0.1)


@sound("monster.moss_arbalist.shoot.tell", "tell", 1, ticks=22, ja="石弓が巻き上げられる", en="A crossbow is wound")
def bolt_tell(v):
    sec, set_ = 22 * T, 18 * T  # the catch falls when he no longer aims
    return mix((0.0, 0.8, ratchet(set_ - 0.06, 7, 15, 0.7, 1.4, 0.2)), (0.0, 0.6, grind(sec, 1.1, 30) * rise(sec, 1.2)), (set_, 1.3, clank(0.12, 700, 0.03)), (set_, 0.6, thump(0.1, 200, 100, 0.03)))


@sound("monster.moss_arbalist.shoot.blow", "blow", 2, ja="石弓の太矢が飛ぶ", en="A heavy bolt flies")
def bolt_blow(v):
    return room(mix((0.0, 1.0, string(0.3, 98 + 6 * v, 0.06)), (0.0, 1.0, stone(0.2, 1.2, 1.2)), (0.0, 0.9, thump(0.25, 190, 60, 0.07)), (0.01, 1.0, whoosh(0.35, 0.05, 700, 1900, 0.5, 0.4))), 0.25, 0.12)


# ------------------------------------------------------------------ those in the light of the sun: over whatever they do

@sound("monster.sunlit.tell", "shimmer", 2, ticks=14, ja="陽光が集まる", en="Sunlight gathers")
def sun_tell(v):
    sec = 14 * T
    return choir(sec, (587, 880, 1174), rise(sec, 1.6), 12.0) + glimmer(sec, 1174, 14, 0.7, 0.1) * rise(sec, 1.0) * 0.8


@sound("monster.sunlit.blow", "shimmer", 2, ja="陽光がきらめく", en="Sunlight flashes")
def sun_blow(v):
    return mix((0.0, 0.9, glimmer(0.9, 1174 * (1 + 0.125 * v), 16, 1.8, 0.14)), (0.0, 0.5, whoosh(0.3, 0.03, 2600, 1200, 0.5)), (0.0, 0.5, choir(0.8, (587, 880, 1174), fall(0.8, 0.01, 0.2), 9.0)))
