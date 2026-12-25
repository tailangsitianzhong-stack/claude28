"""刻の番人王: brass, springs and a bell; and what he shares with the other two masters behind a barrier."""
from book import sound
from kit import *

NAME = "monster.clockwork_regent."
T = 0.05


def machine(sec, pitch=1.0):
    """The works inside of him, turning."""
    return unit((air(sec, 160 * pitch, 0.5) + 0.5 * air(sec, 520 * pitch, 0.4)) * (0.4 + 0.6 * wander(sec, 24.0)))


# ------------------------------------------------------------------ his attacks

@sound(NAME + "slash.tell", "tell", 1, ticks=14, ja="双剣が引き絞られる", en="Twin swords draw back")
def slash_tell(v):
    sec = 14 * T
    return mix((0.0, 0.8, ratchet(sec, 9, 26, 0.85, 1.5)), (0.0, 0.55, scrape(sec, 700, 1900) * rise(sec, 2.6)), (0.0, 0.3, machine(sec) * rise(sec, 1.4)))


@sound(NAME + "slash.blow", "blow", 2, ja="双剣がうなる", en="Twin swords sweep")
def slash_blow(v):
    # two long blades, one just after the other
    return room(mix((0.0, 1.0, whoosh(0.46, 0.07, 170, 620, 0.65, 0.8)), (0.06, 0.8, whoosh(0.46, 0.07, 210, 800, 0.65, 0.5)), (0.03, 0.45, thump(0.3, 150, 70, 0.08)),
                    (0.02, 0.20, metal(0.8, 610 + 40 * v, 0.28, 0.72)), (0.08, 0.16, metal(0.8, 790 + 30 * v, 0.24, 0.72))), 0.3, 0.12)


@sound(NAME + "thrust.tell", "tell", 1, ticks=18, ja="ばねが巻かれ、留まる", en="A spring winds and locks")
def thrust_tell(v):
    # the wheel stops with a clack when he no longer turns after anybody: from then on step aside
    sec, locks = 18 * T, 11 * T
    return mix((0.0, 0.7, ratchet(locks, 10, 34, 1.0, 1.7)), (locks, 1.3, clank(0.2, 520, 0.05, 0.7)), (locks, 0.7, thump(0.15, 190, 80, 0.04)),
               (locks, 0.65, scrape(sec - locks, 1300, 2700, 90) * rise(sec - locks, 1.6)), (0.0, 0.3, machine(sec, 1.2) * rise(sec, 1.5)))


@sound(NAME + "thrust.blow", "blow", 2, ja="双剣が突き出される", en="Twin swords thrust")
def thrust_blow(v):
    return room(mix((0.0, 1.0, clank(0.3, 340, 0.07, 0.7, 1.0)), (0.0, 0.7, thump(0.25, 200, 75, 0.06)), (0.0, 0.8, air(0.2, 380.0, 0.6) * fall(0.2, 0.002, 0.04)), (0.01, 1.0, whoosh(0.3, 0.035, 450, 1600, 0.55, 0.4)),
                    (0.05, 0.5, steam(0.45, 0.05)), (0.03, 0.16, metal(0.9, 930 + 60 * v, 0.35, 0.75))), 0.3, 0.12)


@sound(NAME + "gears.tell", "tell", 1, ticks=24, ja="背中の歯車が回り出す", en="Great wheels spin up")
def gears_tell(v):
    sec = 24 * T
    whirl = tone(sec, curve(sec, (0, 55), (sec, 210), log=True), "saw") * 0.35
    return mix((0.0, 0.9, ratchet(sec, 7, 42, 0.62, 1.8, 0.5)), (0.0, 0.5, machine(sec, 1.1) * rise(sec, 1.6)), (0.0, 0.4, moving(whirl, curve(sec, (0, 300), (sec, 1100), log=True), 0.8) * rise(sec, 2.0)))


@sound(NAME + "gears.blow", "blow", 1, ja="歯車が放たれる", en="Great wheels let go")
def gears_blow(v):
    return room(mix((0.0, 1.0, clank(0.5, 260, 0.14, 0.75, 1.0)), (0.0, 1.0, thump(0.35, 170, 55, 0.10)), (0.035, 0.7, clank(0.4, 410, 0.10, 0.7)),
                    (0.09, 0.4, scatter(0.5, 9, lambda p: tick(rnd(0.6, 1.1)))), (0.02, 0.7, whoosh(0.45, 0.09, 250, 800, 0.6, 0.6))), 0.35, 0.14)


@sound("monster.gear_disc.land", "small_blow", 2, ja="歯車が床に落ちる", en="A wheel hits the floor")
def disc_land(v):
    return room(mix((0.0, 1.0, clank(0.5, 300 + 40 * v, 0.13, 0.75)), (0.0, 0.8, thump(0.2, 170, 70, 0.06)), (0.07, 0.4, clank(0.3, 390, 0.07, 0.7))), 0.25, 0.1)


@sound("monster.gear_disc.roll", "roll", 2, ja="歯車が転がる", en="A wheel rolls")
def disc_roll(v):
    # eight ticks each, and every one goes on in the next
    sec = 0.55
    teeth = mix(*[(i * 0.045 + rnd(0, 0.006), rnd(0.5, 0.9), tick(0.62 + 0.05 * v)) for i in range(10)])
    return pad(teeth, sec) * curve(sec, (0, 0.2), (0.12, 1), (0.42, 1), (sec, 0)) + grind(sec, 1.2, 50) * 0.5 * curve(sec, (0, 0), (0.12, 1), (0.42, 1), (sec, 0))


@sound("monster.gear_disc.break", "small_blow", 2, ja="歯車が砕ける", en="A wheel breaks")
def disc_break(v):
    return room(mix((0.0, 1.0, clank(0.35, 430 + 50 * v, 0.08, 0.75, 1.0)), (0.0, 0.6, thump(0.2, 160, 70, 0.05)),
                    (0.02, 0.8, scatter(0.6, 14, lambda p: tick(rnd(0.7, 1.5))))), 0.25, 0.1)


@sound(NAME + "dial.tell", "tell", 1, ticks=24, ja="文字盤に光が灯る", en="A dial of light appears")
def dial_tell(v):
    sec = 24 * T
    chord = choir(sec, (196, 294, 392, 588, 784), rise(sec, 1.8), 9.0)
    return mix((0.0, 0.28, bell(sec, 147, 0.6)), (0.0, 1.0, chord), (0.0, 0.5, glimmer(sec, 784, 16, 0.7) * rise(sec, 1.2)), (0.0, 0.35, scrape(sec, 500, 1500) * rise(sec, 3.0)))


@sound(NAME + "dial.blow", "big", 1, ja="光の針が回り出す", en="Hands of light start to turn")
def dial_blow(v):
    return room(mix((0.0, 1.0, clank(0.5, 230, 0.12, 0.75, 1.0)), (0.0, 0.7, thump(0.5, 160, 55, 0.13)), (0.0, 0.9, stone(0.3, 0.8)), (0.0, 0.9, rubble(0.6, 14)),
                    (0.02, 0.55, bell(1.8, 196, 0.8)), (0.05, 0.35, glimmer(1.2, 1176, 14))), 0.45, 0.16)


@sound(NAME + "dial.turn", "tick", 2, ja="光の針が時を刻む", en="Hands of light tick")
def dial_turn(v):
    # every six ticks while the hands turn: the beat to jump to
    return room(mix((0.0, 1.0, tick(0.55 + 0.12 * v, 0.6)), (0.0, 0.3, modes(0.35, [(588 * (1 + v * 0.335), 0.08, 1.0), (1176 * (1 + v * 0.335), 0.05, 0.4)])),
                    (0.0, 0.6, whoosh(0.28, 0.08, 500, 1300, 0.5))), 0.2, 0.1)


# ------------------------------------------------------------------ the barrier: his and the others'

@sound("monster.warded.ward.raise", "skill", 1, ja="バリアが張られる", en="A barrier rises")
def ward_raise(v):
    sec = 1.6
    return room(mix((0.0, 1.0, choir(sec, (147, 220, 294, 440, 587), curve(sec, (0, 0), (0.5, 1), (1.0, 0.7), (sec, 0)), 6.0)),
                    (0.0, 0.7, whoosh(1.0, 0.45, 200, 900, 0.7, 0.5)), (0.25, 0.4, glimmer(1.2, 1174, 16)), (0.45, 0.6, thump(0.5, 120, 55, 0.15))), 0.4, 0.15)


@sound("monster.warded.ward.hum", "hum", 1, ja="バリアがうなる", en="A barrier hums")
def ward_hum(v):
    sec = 3.4  # started again every three seconds: one fades into the next
    shape = curve(sec, (0, 0), (0.4, 1), (3.0, 1), (sec, 0))
    return choir(sec, (110, 147, 220, 294), shape, 2.5) + 0.12 * air(sec, 900 * 2 ** wander(sec, 1.5), 0.4) * shape


@sound("monster.warded.ward.struck", "small_blow", 3, ja="バリアが攻撃をはじく", en="A barrier turns a blow aside")
def ward_struck(v):
    return room(mix((0.0, 1.0, click(0.004, 700, 4500)), modes(0.7, [(f * (1 + 0.06 * v), d, g) for f, d, g in ((587, 0.16, 0.8), (881, 0.12, 0.6), (1409, 0.08, 0.4), (2117, 0.05, 0.25))]) * 0.6,
                    (0.0, 0.5, thump(0.15, 260, 130, 0.04))), 0.3, 0.14)


@sound("monster.warded.ward.break", "big", 1, ja="バリアが砕け散る", en="A barrier shatters")
def ward_break(v):
    sinking = tone(1.0, curve(1.0, (0, 587), (1.0, 98), log=True)) * fall(1.0, 0.01, 0.3)
    return room(mix((0.0, 1.0, shatter(1.5, 46)), (0.0, 1.0, thump(0.7, 170, 40, 0.22)), (0.0, 0.8, crack(0.3, 3, 0.04, 0.8)), (0.03, 0.35, sinking), (0.3, 0.3, glimmer(1.4, 880, 12))), 0.5, 0.18)


@sound("monster.warded.ward.vanish", "skill", 1, ja="一瞬で移動する", en="Vanishes")
def ward_vanish(v):
    return room(mix(air(0.5, curve(0.5, (0, 400), (0.2, 2400), (0.5, 500), log=True), 0.5) * bump(0.5, 0.18), (0.0, 0.5, thump(0.5, 90, 220, 0.12)), (0.1, 0.3, glimmer(0.6, 880, 8))), 0.3, 0.15)


@sound("monster.warded.unleash.tell", "big_tell", 1, ticks=28, ja="力が部屋じゅうから集まる", en="Power gathers from all around")
def unleash_tell(v):
    sec = 28 * T
    return mix(air(sec, curve(sec, (0, 180), (sec, 1500), log=True), 0.7) * rise(sec, 2.4),
               tone(sec, curve(sec, (0, 55), (sec, 165), log=True), "saw") * 0.35 * rise(sec, 2.0) * (0.55 + 0.45 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 5), (sec, 22))) / SR)),
               choir(sec, (220, 233, 330, 349), rise(sec, 3.0), 12.0) * 0.8)


@sound("monster.warded.unleash.blow", "huge", 1, ja="溜めた力がはじける", en="Power bursts free")
def unleash_blow(v):
    blast = air(1.4, curve(1.4, (0, 1800), (0.25, 420), (1.4, 120), log=True), 1.0) * fall(1.4, 0.004, 0.3)
    return room(mix((0.0, 1.0, drive(blast, 2.2)), (0.0, 0.8, thump(1.4, 140, 38, 0.35)), (0.05, 0.4, rumble(2.4, 85, 6)), (0.0, 0.7, crack(0.4, 4, 0.05, 0.8)), (0.1, 0.5, rubble(1.4, 26, 0.8))), 0.7, 0.2)


# ------------------------------------------------------------------ himself

@sound(NAME + "stagger.tell", "blow", 1, ja="番人王が膝をつく", en="Regent falls to his knees")
def stagger(v):
    # everything that was wound up runs down
    down = mix(*[(at, 0.9 - 0.4 * at / 1.7, tick(1.25 - 0.45 * at / 1.7)) for at in np.cumsum(np.linspace(0.035, 0.17, 17))])
    return room(mix((0.0, 1.0, clank(0.5, 240, 0.12, 0.75, 1.0)), (0.0, 0.9, thump(0.4, 150, 50, 0.12)), (0.12, 0.6, clank(0.4, 330, 0.09)), (0.1, 0.8, down), (0.05, 0.4, steam(0.9, 0.08))), 0.35, 0.14)


@sound(NAME + "pose.tell", "skill", 1, ja="番人王が剣を構える", en="Regent takes his stance")
def pose(v):
    return room(mix((0.0, 0.7, ratchet(0.7, 8, 16, 0.8, 1.2)), (0.1, 0.5, scrape(0.6, 600, 1500) * bump(0.6, 0.4, 0.8)), (0.75, 1.0, clank(0.6, 390, 0.16)), (0.75, 0.6, thump(0.25, 150, 70, 0.07)), (0.78, 0.35, bell(1.0, 294, 0.5))), 0.35, 0.14)


VOWEL_OH = ((190, 0.35, 1.0), (430, 0.35, 1.0), (820, 0.3, 0.55), (2300, 0.3, 0.16))


@sound(NAME + "idle", "idle", 3, ja="番人王の歯車が鳴る", en="Regent ticks")
def idle(v):
    # tick, tock, and a breath of steam: no beast, a clock
    beats = mix(*[(i * 0.28, 1.0 if i % 2 == 0 else 0.7, tick(0.8 if i % 2 == 0 else 0.62)) for i in range(4 + v % 2)])
    groan = throat(1.0, curve(1.0, (0, 62 - 4 * v), (0.5, 70), (1.0, 52), log=True), VOWEL_OH, 0.5) * bump(1.0, 0.4, 0.8)
    return room(mix(beats, (0.15, 0.55, groan), (0.8, 0.25, steam(0.5, 0.1, 900, 1800))), 0.3, 0.12)


@sound(NAME + "hurt", "hurt", 3, ja="番人王がきしむ", en="Regent creaks")
def hurt(v):
    creak = moving(tone(0.35, curve(0.35, (0, 150 + 14 * v), (0.12, 210), (0.35, 120), log=True), "saw"), curve(0.35, (0, 900), (0.1, 1500), (0.35, 700), log=True), 0.5) * bump(0.35, 0.09)
    return room(mix((0.0, 1.0, clank(0.35, 340 + 45 * v, 0.07, 0.72, 1.0)), (0.0, 0.6, thump(0.18, 180, 80, 0.05)), (0.02, 0.5, creak), (0.04, 0.4, scatter(0.25, 4, lambda p: tick(rnd(0.8, 1.2))))), 0.2, 0.1)


@sound(NAME + "death", "roar", 1, ja="番人王の声が途切れる", en="Regent falls silent")
def death(v):
    sec = 1.8
    cry = throat(sec, curve(sec, (0, 95), (0.25, 120), (sec, 34), log=True), ((curve(sec, (0, 520), (sec, 260), log=True), 0.4, 1.0), (900, 0.35, 0.6), (2200, 0.3, 0.2)), 0.6) * curve(sec, (0, 0), (0.06, 1), (0.7, 0.8), (sec, 0))
    return room(mix(cry, (0.0, 0.7, clank(0.6, 230, 0.14)), (0.1, 0.35, scrape(1.2, 1400, 420) * fall(1.2, 0.05, 0.5))), 0.5, 0.16)


@sound(NAME + "step", "step", 3, ja="番人王の足音", en="Regent walks")
def step(v):
    return room(mix((0.0, 0.6, thump(0.3, 140 - 6 * v, 58, 0.07)), (0.0, 0.9, stone(0.25, 0.85)), (0.004, 0.6, clank(0.25, 310 + 30 * v, 0.05, 0.7)), (0.06, 0.2, tick(0.8))), 0.22, 0.1)


# ------------------------------------------------------------------ how he comes and goes

@sound(NAME + "tick", "tick", 2, ja="大時計が時を刻む", en="A great clock ticks")
def great_tick(v):
    return room(tick(0.85 - 0.2 * v, 0.5), 0.35, 0.22)


@sound(NAME + "descend", "big_tell", 1, ja="暗がりから番人王が降りてくる", en="Regent comes down from the dark")
def descend(v):
    sec = 38 * T  # until he lands
    return mix(choir(sec, (98, 117, 147, 196), rise(sec, 2.0), 5.0), whoosh(sec, sec * 0.93, 90, 480, 0.7, 0.5) * 0.7, machine(sec, 0.9) * rise(sec, 2.4) * 0.6)


@sound(NAME + "land", "huge", 1, ja="番人王が降り立つ", en="Regent lands")
def land(v):
    return room(mix((0.0, 1.0, thump(1.0, 145, 38, 0.28)), (0.0, 1.0, clank(0.8, 210, 0.2, 0.78, 1.0)), (0.0, 0.9, stone(0.4, 0.55)), (0.03, 0.8, rubble(1.3, 30, 0.8)), (0.06, 0.5, clank(0.6, 330, 0.12)), (0.02, 0.6, rumble(1.3, 62, 8))), 0.6, 0.2)


@sound(NAME + "unfold", "skill", 1, ja="番人王が立ち上がる", en="Regent rises")
def unfold(v):
    sec = 1.1
    return room(mix((0.0, 0.8, ratchet(sec, 12, 20, 0.6, 1.3, 0.3)), (0.0, 0.7, machine(sec) * bump(sec, 0.6, 0.9)), (0.05, 0.4, steam(0.9, 0.2)), (sec, 0.8, clank(0.4, 290, 0.10))), 0.3, 0.12)


@sound(NAME + "toll", "big", 1, ja="大鐘が鳴る", en="A great bell tolls")
def toll(v):
    return room(mix(bell(3.2, 147, 1.3), (0.0, 0.5, thump(0.5, 110, 60, 0.15))), 0.6, 0.2)


@sound(NAME + "roar", "roar", 1, ja="番人王が吠える", en="Regent roars")
def roar(v):
    sec = 1.9
    voice = throat(sec, curve(sec, (0, 58), (0.35, 88), (1.2, 80), (sec, 46), log=True),
                   ((curve(sec, (0, 300), (0.4, 640), (sec, 330), log=True), 0.4, 1.0), (curve(sec, (0, 700), (0.4, 1150), (sec, 700), log=True), 0.35, 0.8), (2500, 0.3, 0.25)), 0.55) * curve(sec, (0, 0), (0.15, 0.8), (0.5, 1), (1.2, 0.85), (sec, 0))
    return room(mix(drive(voice, 1.8), (0.1, 0.10, metal(1.6, 294, 0.9, 0.8)), (0.0, 0.3, machine(sec, 1.3) * bump(sec, 0.5, 1.0))), 0.6, 0.18)


@sound(NAME + "snap", "small_blow", 2, ja="鎖がはじけ飛ぶ", en="A chain snaps")
def snap(v):
    return room(mix((0.0, 1.0, clank(0.3, 610 + 80 * v, 0.06, 0.75, 1.0)), (0.0, 0.5, thump(0.15, 200, 90, 0.04)), (0.03, 0.7, scatter(0.55, 13, lambda p: tick(rnd(1.0, 1.7))))), 0.25, 0.12)


@sound(NAME + "halt", "big", 1, ja="文字盤が止まる", en="The dial stands still")
def halt(v):
    slowing = mix(*[(at, 0.8, tick(0.9 - 0.12 * i, 0.4)) for i, at in enumerate((0.0, 0.09, 0.21))])
    return room(mix(slowing, (0.32, 1.0, clank(0.6, 200, 0.15, 0.75, 1.0)), (0.32, 0.8, thump(0.5, 120, 45, 0.15)), (0.33, 0.6, bell(2.4, 98, 0.6))), 0.55, 0.2)


@sound(NAME + "part", "small_blow", 3, ja="部品が落ちる", en="A part falls off")
def part(v):
    return room(mix(*[(at, g, clank(0.3, (430 + 70 * v) * p, 0.07)) for at, g, p in ((0.0, 1.0, 1.0), (0.13, 0.5, 1.06), (0.21, 0.3, 1.1), (0.26, 0.18, 1.13))]), 0.25, 0.12)


@sound(NAME + "collapse", "huge", 1, ja="番人王が崩れ落ちる", en="Regent falls to pieces")
def collapse(v):
    parts = scatter(1.7, 22, lambda p: clank(0.3, rnd(260, 700), rnd(0.04, 0.10)) if rnd() < 0.5 else tick(rnd(0.6, 1.3)), 1.4)
    return room(mix((0.0, 1.2, thump(0.8, 130, 36, 0.25)), (0.0, 1.0, clank(0.7, 190, 0.18, 0.78, 1.0)), (0.02, 0.9, parts), (0.02, 0.6, rubble(1.1, 16, 0.8)), (0.1, 0.4, steam(1.2, 0.1))), 0.55, 0.2)


@sound("monster.boss.passing", "skill", 1, ja="魂が解き放たれる", en="A soul is set free")
def passing(v):
    sec = 2.4
    breath = air(sec, curve(sec, (0, 350), (1.0, 900), (sec, 1500), log=True), 0.4) * bump(sec, 0.7, 0.9)
    return room(mix(breath, (0.0, 0.8, choir(sec, (220, 330, 440, 554), curve(sec, (0, 0), (0.6, 1), (sec, 0)), 4.0)), (0.3, 0.4, glimmer(2.0, 880, 18, 0.8, 0.25))), 0.7, 0.25)
