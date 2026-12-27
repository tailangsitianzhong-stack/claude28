"""
The Void King of a Thousand Eyes: his gate, the giant in the pit, the titan in the cavern and the swordsman that is left of him.

Three things belong to him and to nobody else. The void draws the air in and lets sounds run backwards, so that they swell and
break off. His eyes ring: a clouded chord of glass that belongs to no scale, and whatever comes out of an eye is announced by
it. And his voice is many voices. The giant and the titan weigh as much as a mountain; the last of them weighs nothing.
"""
import numpy as np
import kit
from kit import *
from keen import snap, shing, slice_
from boss_kit import Of, heartbeat, inside, swell, throat_of
from families import T, chimes, silk, wet
from monster_moves import shot, swing
from skills import creak, gathering, souls, wind

EYE = (1.0, 1.0595, 1.414, 2.119, 2.67)  # how the tones of the chord lie to one another


# ------------------------------------------------------------------ what he is made of

def back(x):
    """Backwards: what dies away swells and breaks off instead."""
    return x[::-1].copy()


def inhale(sec, shape, high=2400, low=150):
    """The void draws in the air."""
    return unit(kit.air(sec, curve(sec, (0, high), (sec, low), log=True), 0.8) * (0.75 + 0.25 * wander(sec, 30.0)) * shape)


def gaze(sec, shape, base=330.0, climbs=1.0, beats=(5.0, 9.0)):
    """The chord of an eye. It climbs, and it beats faster and faster."""
    t = clock(sec)
    line = curve(sec, (0, 1.0), (sec, climbs), log=True)
    beat = 1 - 0.45 * (0.5 + 0.5 * np.sin(2 * np.pi * (beats[0] * t + (beats[1] - beats[0]) * t ** 2 / (2 * sec))))
    x = sum(tone(sec, base * k * line, drift=0.004) / (i + 1) ** 0.6 for i, k in enumerate(EYE))
    glass = kit.moving(noise(sec), base * 6.3 * line, 0.05) * 9.0
    return unit(unit(np.tanh(1.4 * x / 2)) + 0.45 * unit(glass)) * beat * shape


def crowd(sec, shape, pitch=1.0):
    """A thousand of them whisper at the same time, and none can be understood."""
    x = sum(kit.moving(noise(sec), f * pitch * (0.8 + 0.4 * wander(sec, 6.0)), 0.35) * wander(sec, 11.0) ** 2 for f in (620, 1050, 1750, 2900))
    return unit(x) * shape


def huge(sec, *pitches, shape, rough=0.7, size_=1.0):
    """The voice of the giant: a throat as wide as a well, a second one below it, and the whisper of all of the eyes."""
    high = throat_of(sec, list(pitches), ((((0, 210 * size_), (sec * 0.35, 390 * size_), (sec, 190 * size_)), 0.45, 1.0), (((0, 560 * size_), (sec * 0.35, 840 * size_), (sec, 470 * size_)), 0.45, 0.75), (((0, 1700), (sec * 0.4, 2300), (sec, 1500)), 0.5, 0.3)), shape, rough, 0.5)
    low = throat_of(sec, [(t, p * 0.707) for t, p in pitches], ((((0, 150 * size_), (sec, 130 * size_)), 0.45, 1.0), (((0, 430 * size_), (sec, 370 * size_)), 0.45, 0.6)), shape, rough, 0.6)
    return mix((0.0, 1.0, unit(high)), (0.03, 0.65, unit(low)), (0.0, 0.28, crowd(sec, shape)))


def hollow(sec, *pitches, shape, rough=0.35):
    """The voice of the last one: quick and cold, from inside of an empty armour, with a shadow of itself that is too early."""
    x = throat_of(sec, list(pitches), ((((0, 380), (sec * 0.3, 640), (sec, 340)), 0.4, 1.0), (((0, 1150), (sec * 0.3, 1500), (sec, 980)), 0.35, 0.6), (((0, 2700), (sec, 2400)), 0.4, 0.3)), shape, rough, 0.6, 0.5)
    x = inside(x, (310, 540, 870, 1390), 0.55, 0.05)
    return mix((0.0, 1.0, x), (0.0, 0.35, back(x)), (0.0, 0.35, crowd(sec, shape, 1.4)))


def bones(sec, many, pitch=1.0):
    """Bones as thick as trees that grind and snap."""
    return unit(scatter(sec, many, lambda p: mix((0.0, 1.0, kit.stone(0.16, rnd(1.1, 2.2) * pitch, 1.5)), (0.0, 0.4, creak(0.12, 120 * pitch, 420 * pitch))), 1.0))


def mountain(weight=1.0, deep=1.0, v=0):
    """What it is like when a hand as large as a house comes down."""
    return mix((0.0, 0.55, snap(1.2)), (0.0, 1.0, kit.blow(1.0, 1.2)), (0.0, 0.6, kit.stone(0.5, 0.42 + 0.05 * v, 1.5)), (0.012, 1.0, kit.boom(1.0 + 0.9 * weight, 115 * deep, 27 * deep, 0.28 + 0.25 * weight)),
               (0.04, 0.6 + 0.2 * weight, kit.rubble(0.9 + 0.7 * weight, int(24 + 26 * weight), 0.7)), (0.02, 0.35 * weight, kit.rumble(1.2 + 0.8 * weight, 62.0 * deep, 9.0, 0.02)))


def lightbeam(sec, shape, base=55.0, thin=0.0):
    """Light that is so strong that one hears it: a torn chord far below, the air that burns, and the chord of the eye above."""
    line = 1 + 0.02 * (wander(sec, 9.0) - 0.5)
    body = sum(tone(sec, base * k * line, "saw", 0.006) / (i + 1) ** 0.5 for i, k in enumerate((1.0, 1.0595, 1.498, 2.0, 2.83)))
    body = kit.band(np.tanh(1.6 * unit(body)), 70.0 + 200 * thin, 1900.0)
    burning = kit.air(sec, 1500 * (1 + 0.5 * wander(sec, 13.0)) * (1 + thin), 1.1) * (0.5 + 0.5 * wander(sec, 42.0))
    return mix((0.0, 1.0 - 0.4 * thin, unit(body) * shape), (0.0, 0.8, unit(burning) * shape), (0.0, 0.35 + 0.25 * thin, gaze(sec, shape, 440.0 * (1 + thin), 1.0, (17.0, 17.0))))


def edge(v, low=2700.0, ring=0.16):
    """The edge of a blade that is not made of steel: it rings and then is drawn back into nothing."""
    x = shing(0.55, low + 170 * v, 11500, ring)
    return mix((0.0, 1.0, x), (0.12, 0.35, back(x)[:size(0.3)]))


def leaving(sec):
    """Somebody who was here is not: the air falls in, backwards."""
    return mix((0.0, 1.0, back(inhale(sec, fall(sec, 0.004, sec * 0.35), 3400, 260))), (0.0, 0.5, back(chimes(sec, 18, 1.1))), (0.0, 0.4, back(souls(sec, (311, 329.6, 466), fall(sec, 0.01, sec * 0.3), 0.8))))


# ================================================================== the gate, and the way down

gate, deep, cannon, shell = (Of(name) for name in ("sealed_gate", "hollow", "void_cannon", "void_shell"))

@gate.other("rise", -7.5, 1, "封じられた門がせり上がる", "The sealed gate rises")
def gate_rise(v):
    sec = 3.0
    return room(mix((0.0, 1.0, kit.grind(sec, 0.45, 16) * curve(sec, (0, 0.1), (0.4, 1), (2.7, 0.9), (sec, 0))), (0.0, 0.7, kit.rubble(sec, 70, 0.7)), (0.0, 0.6, kit.rumble(sec, 55.0, 6.0, 0.6)), (0.6, 0.45, gaze(sec - 0.6, rise(sec - 0.6, 1.5), 165.0, 1.12, (3.0, 6.0)))), 0.9, 0.24)


@gate.other("stand", -5.5, 1, "門が床に根を下ろす", "The gate takes root")
def gate_stand(v):
    return room(mix((0.0, 1.0, mountain(0.6)), (0.0, 0.7, kit.bell(2.2, 98.0, 0.55)), (0.02, 0.4, crowd(1.4, fall(1.4, 0.05, 0.5)))), 1.1, 0.26)


@gate.other("locked", -12.0, 1, "封じの鎖が鳴る", "The chains of the seal rattle")
def gate_locked(v):
    return room(mix((0.0, 1.0, kit.clank(0.6, 210, 0.12, 0.6, 1.3)), (0.02, 0.7, kit.clutter(0.5, 9, lambda p: kit.clank(0.09, rnd(800, 1500), 0.018, 0.8), 1.0, 2600.0)), (0.05, 0.4, gaze(0.7, fall(0.7, 0.05, 0.2), 220.0, 0.94))), 0.6, 0.22)


@gate.other("unlock", -7.0, 1, "封じが解けていく", "The seal comes undone")
def gate_unlock(v):
    sec = 2.6
    chain = kit.clutter(1.7, 46, lambda p: kit.clank(0.11, rnd(560, 1300), rnd(0.012, 0.03), 0.8), 0.7, 2300.0)
    return room(mix((0.0, 1.0, kit.clank(0.7, 340, 0.12, 0.7, 1.5)), (0.12, 0.7, kit.ratchet(0.7, 7, 20, 0.6, 1.3, 0.4)), (0.7, 0.9, chain), (0.4, 0.8, gaze(sec - 0.4, rise(sec - 0.4, 1.3), 196.0, 1.335, (4.0, 14.0))), (0.4, 0.5, gathering(sec - 0.4, 50, 420))), 0.9, 0.24)


@gate.other("open", -6.0, 1, "千の目の門が開く", "The gate of a thousand eyes opens")
def gate_open(v):
    sec = 2.8
    return room(mix((0.0, 0.6, snap(1.2)), (0.0, 0.9, kit.boom(1.8, 105, 30, 0.5)), (0.0, 0.8, gaze(sec, fall(sec, 0.02, 0.9), 261.6, 1.06, (12.0, 3.0))), (0.05, 0.8, inhale(sec, bump(sec, 0.5, 0.9), 1900, 110)), (0.1, 0.5, crowd(sec - 0.1, bump(sec - 0.1, 0.7, 0.9)))), 1.3, 0.3)


@deep.other("break", -5.0, 2, "床が砕けて落ちる", "The floor breaks away")
def hollow_break(v):
    return room(mix((0.0, 0.8, snap(1.4)), (0.0, 0.9, kit.stone(0.6, 0.5 + 0.08 * v, 1.6)), (0.0, 0.9, mountain(0.8, 1.0, v)), (0.08, 0.8, kit.rubble(1.9, 70, 0.8)), (0.1, 0.5, kit.grind(1.5, 0.5, 20) * fall(1.5, 0.05, 0.5))), 1.0, 0.22)


@deep.other("fall", -10.0, 1, "奈落へ落ちていく", "Down into the deep")
def hollow_fall(v):
    sec = 3.4
    return mix((0.0, 1.0, wind(sec, 180, 1300, sec * 0.7) * curve(sec, (0, 0), (0.8, 0.7), (2.6, 1), (sec, 0))), (0.0, 0.6, kit.air(sec, curve(sec, (0, 2600), (sec, 700), log=True), 0.7) * wander(sec, 14.0) * curve(sec, (0, 0), (1.0, 1), (sec, 0))), (0.4, 0.4, kit.rubble(sec - 0.4, 40, 0.8)), (0.6, 0.4, crowd(sec - 0.6, bump(sec - 0.6, 1.6, 0.9))))


@deep.other("land", -8.0, 1, "底に降り立つ", "The bottom")
def hollow_land(v):
    return room(mix((0.0, 1.0, kit.blow(0.75, 1.0)), (0.0, 0.7, kit.boom(0.9, 105, 38, 0.2)), (0.03, 0.5, kit.rubble(0.6, 14, 1.0))), 1.4, 0.32)


@deep.other("thrown", -8.0, 1, "虚空に押し戻される", "The void throws you back")
def hollow_thrown(v):
    return room(mix((0.0, 1.0, leaving(0.45)), (0.42, 1.0, kit.boom(0.9, 150, 40, 0.25)), (0.42, 0.9, kit.whoosh(0.7, 0.05, 220, 1500, 0.7, 0.5)), (0.42, 0.4, snap())), 0.7, 0.2)


@deep.other("closes", -7.0, 1, "闇の壁が迫る", "The dark closes in")
def hollow_closes(v):
    sec = 2.5
    return mix((0.0, 0.8, inhale(sec, rise(sec, 2.0), 1100, 220)), (0.0, 1.0, kit.rumble(sec, 52.0, 5.0, 1.2) * rise(sec, 1.4)), (0.0, 0.6, crowd(sec, rise(sec, 1.4))), (0.0, 0.5, gaze(sec, rise(sec, 1.8), 233.0, 0.84, (3.0, 11.0))), (sec - 0.35, 0.8, kit.boom(0.35, 95, 34, 0.12)))


@deep.other("opens", -9.0, 1, "闇が晴れていく", "The dark falls away")
def hollow_opens(v):
    sec = 3.2
    return room(mix((0.0, 1.0, back(inhale(sec, curve(sec, (0, 0), (sec * 0.7, 0.8), (sec, 0.2)), 1800, 160))), (0.3, 0.6, kit.choir(sec - 0.3, (196, 293.7, 392, 493.9), swell(sec - 0.3, 0.9, 2.0), 4.0)), (0.5, 0.4, kit.glimmer(sec - 0.5, 784.0, 26, 0.9, 0.3))), 1.4, 0.32)


@deep.other("rock", -10.0, 2, "岩が砕ける", "A rock crumbles")
def hollow_rock(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, kit.stone(0.35, 0.65 + 0.08 * v, 1.5)), (0.01, 0.9, kit.rubble(0.9, 32, 0.95))), 0.5, 0.18)


# ------------------------------------------------------------------ what one shoots back with

@cannon.other("fire", -5.5, 2, "大砲が火を噴く", "The cannon fires")
def cannon_fire(v):
    return room(mix((0.0, 0.9, snap(1.5)), (0.0, 1.0, kit.blow(1.0, 1.5)), (0.0, 0.9, kit.boom(1.2, 150 + 8 * v, 40, 0.3)), (0.01, 0.6, kit.clank(0.8, 260 + 20 * v, 0.14, 0.5)), (0.02, 0.6, shot(0.6, v, 300, 2400)), (0.0, 0.35, gaze(0.6, fall(0.6, 0.002, 0.14), 392.0, 0.7, (20.0, 20.0)))), 1.1, 0.24)


@shell.other("burst", -8.0, 2, "砲弾が炸裂する", "The shell bursts")
def shell_burst(v):
    return room(mix((0.0, 0.8, snap(1.3)), (0.0, 1.0, kit.blow(0.8, 1.3)), (0.0, 0.6, kit.boom(0.8, 140, 45, 0.2)), (0.01, 0.6, kit.shatter(0.6, 18, 0.8 + 0.06 * v))), 0.8, 0.22)


# ================================================================== the giant and the titan have this in common

both = Of("void")


@both.voice("idle", -17.0, 3, "千眼の虚王が息をする", "The Void King breathes")
def both_idle(v):
    sec = 3.2
    return room(mix((0.0, 1.0, huge(sec, (0, 34 + 3 * v), (1.2, 43), (sec, 31), shape=bump(sec, 1.2, 0.8), rough=0.5)), (0.2, 0.5, crowd(2.6, bump(2.6, 1.2, 0.8))), (1.4, 0.5, inhale(1.6, bump(1.6, 1.1, 0.7), 1500, 140))), 1.2, 0.3)


@both.voice("hurt", "hurt", 3, "虚王の骨が鳴る", "The Void King's bones ring")
def both_hurt(v):
    return room(mix((0.0, 1.0, kit.stone(0.3, 0.75 + 0.08 * v, 1.4)), (0.0, 0.8, bones(0.4, 6, 0.8)), (0.0, 0.7, huge(0.6, (0, 78 + 6 * v), (0.12, 92), (0.6, 50), shape=bump(0.6, 0.08, 0.8)))), 0.6, 0.2)


@both.voice("death", "death", 1, "千眼の虚王が崩れる", "The Void King crumbles")
def both_death(v):
    sec = 4.0
    return room(mix((0.0, 1.0, huge(sec, (0, 82), (0.5, 98), (sec, 24), shape=swell(sec, 0.3, 2.4))), (0.8, 0.8, bones(2.8, 40, 0.6)), (2.0, 0.5, mountain(1.0)[:size(1.9)])), 1.4, 0.3)


@both.other("glance", -11.0, 3, "攻撃が弾かれる", "The blow glances off")
def both_glance(v):
    """No good: a dull knock on something that does not care."""
    return room(mix((0.0, 0.35, snap(0.8)), (0.0, 1.0, kit.stone(0.22, 1.1 + 0.12 * v, 1.6)), (0.002, 0.7, kit.modes(0.6, [(233 + 14 * v, 0.09, 1.0), (247 + 14 * v, 0.09, 0.8), (611, 0.05, 0.5), (1433, 0.03, 0.35)]))), 0.4, 0.16)


@both.other("thud", -5.5, 3, "巨大な手が床を打つ", "A vast hand strikes the ground")
def both_thud(v):
    return room(mountain(0.55, 1.05 - 0.05 * v, v), 0.9, 0.2)


@both.other("crash", -4.5, 2, "大地が砕ける", "The ground shatters")
def both_crash(v):
    return room(mix((0.0, 1.0, mountain(1.0, 0.95, v)), (0.0, 0.5, snap(1.5)), (0.05, 0.5, kit.grind(1.6, 0.42, 15) * fall(1.6, 0.03, 0.5))), 1.3, 0.24)


@both.other("roar", -4.5, 2, "千眼の虚王が吼える", "The Void King roars")
def both_roar(v):
    sec = 3.0
    return room(mix((0.0, 1.0, huge(sec, (0, 52 + 4 * v), (0.35, 104 + 6 * v), (1.8, 88), (sec, 36), shape=swell(sec, 0.3, 2.0), rough=0.8)), (0.0, 0.45, gaze(sec, swell(sec, 0.3, 1.8), 277.0, 0.8, (22.0, 9.0))), (0.0, 0.6, kit.boom(2.2, 88, 30, 0.7)), (0.2, 0.35, kit.rubble(2.4, 40, 0.8))), 1.5, 0.28)


@both.other("strain", -14.0, 2, "虚王が荒く息をする", "The Void King gasps")
def both_strain(v):
    sec = 1.5
    return room(mix((0.0, 1.0, huge(sec, (0, 58 + 5 * v), (0.4, 50), (sec, 34), shape=bump(sec, 0.35, 0.9), rough=0.4)), (0.0, 0.7, kit.air(sec, curve(sec, (0, 900), (sec, 260), log=True), 0.8) * bump(sec, 0.3, 0.9))), 0.8, 0.24)


@both.other("boulder", -9.0, 3, "瓦礫が落ちてくる", "Rubble comes down")
def both_boulder(v):
    return room(mix((0.0, 0.6, snap(1.1)), (0.0, 1.0, kit.blow(0.9, 1.1)), (0.0, 0.8, kit.stone(0.35, 0.5 + 0.07 * v, 1.5)), (0.02, 0.8, kit.rubble(0.8, 26, 0.85))), 0.6, 0.18)


@both.other("ceiling", -6.0, 1, "天井が割れる", "The ceiling cracks")
def both_ceiling(v):
    sec = 2.4
    run = mix(*[(0.02 + 0.09 * i + rnd(0, 0.04), 1.0 - 0.06 * i, kit.stone(0.3, rnd(0.6, 1.2), 1.7)) for i in range(10)])
    return room(mix((0.0, 0.8, snap(1.4)), (0.0, 1.0, run), (0.0, 0.8, kit.boom(1.4, 110, 32, 0.4)), (0.1, 0.9, kit.rubble(sec - 0.1, 80, 0.8))), 1.3, 0.28)


# ================================================================== the giant, in his pit

giant = Of("void_giant")


@giant.tell("emerge", 32, "奈落の底から何かが昇ってくる", "Something climbs out of the pit", -8.0)
def giant_emerge(v):
    sec = 32 * T
    return mix((0.0, 1.0, kit.rumble(sec, 50.0, 7.0, 0.8) * rise(sec, 0.8)), (0.0, 0.8, kit.grind(sec, 0.42, 14) * rise(sec, 1.2)), (0.1, 0.6, huge(sec - 0.1, (0, 29), (sec - 0.1, 52), shape=rise(sec - 0.1, 1.4))), (0.0, 0.4, crowd(sec, rise(sec, 1.0))))


@giant.tell("slam", 26, "巨大な掌が持ち上がる", "A vast palm rises", -10.0)
def giant_slam(v):
    sec = 26 * T
    return mix((0.0, 1.0, wind(sec, 60, 420, sec * 0.95) * rise(sec, 1.8)), (0.0, 0.7, bones(sec, 14, 0.6) * rise(sec, 0.6)), (0.0, 0.6, huge(sec, (0, 36), (sec, 66), shape=rise(sec, 1.5))))


@giant.tell("sweep", 26, "巨大な腕が床を掴む", "A vast arm takes hold of the floor", -10.0)
def giant_sweep(v):
    sec = 26 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.6, 26) * rise(sec, 1.4)), (0.0, 0.8, kit.scrape(sec, 160, 620, 24) * rise(sec, 1.8)), (0.0, 0.6, huge(sec, (0, 44), (sec, 58), shape=rise(sec, 1.2))))


def passing(sec, v, deep=1.0):
    """An arm as long as a street goes by."""
    return mix((0.0, 1.0, kit.whoosh(sec, sec * 0.3, 70 * deep, 520 * deep + 40 * v, 0.7, 0.9)), (0.0, 0.8, kit.scrape(sec, 200 * deep, 950, 34) * bump(sec, sec * 0.3, 0.8)), (0.0, 0.8, kit.rubble(sec, int(44 * sec), 0.8)), (0.0, 0.7, kit.rumble(sec, 60.0 * deep, 12.0, 0.05)))


@giant.other("sweep.pass", -5.5, 1, "腕が床を薙ぎ払う", "The arm sweeps the floor")
def giant_sweeps(v):
    return room(passing(1.4, v), 0.8, 0.2)


@giant.tell("clap", 30, "両の拳が振り上がる", "Both fists rise", -9.5)
def giant_clap(v):
    sec = 30 * T
    return mix((0.0, 1.0, wind(sec, 55, 460, sec * 0.95) * rise(sec, 2.0)), (0.0, 0.8, bones(sec, 24, 0.55) * rise(sec, 0.5)), (0.0, 0.8, huge(sec, (0, 40), (sec, 88), shape=rise(sec, 1.4))))


@giant.tell("laser", 28, "大きな目に光が集まる", "Light gathers in the great eye", -8.5)
def giant_laser(v):
    sec = 28 * T
    return mix((0.0, 1.0, gaze(sec, rise(sec, 1.0), 262.0, 2.0, (4.0, 26.0))), (0.0, 0.8, inhale(sec, rise(sec, 1.4), 3200, 420)), (0.0, 0.5, gathering(sec, 45, 330)))


@giant.other("laser.burn", -5.0, 1, "光線が床を焼く", "The beam burns the floor")
def giant_burn(v):
    sec = 1.75
    return room(mix((0.0, 0.8, snap(1.4)), (0.0, 0.7, kit.boom(0.9, 130, 40, 0.22)), (0.0, 1.0, lightbeam(sec, curve(sec, (0, 1), (1.55, 0.9), (sec, 0))))), 0.8, 0.2)


@giant.other("laser.sear", -9.5, 3, "床が焼き切られる", "The floor is seared")
def giant_sear(v):
    return room(mix((0.0, 0.7, snap()), (0.0, 1.0, kit.steam(0.5)), (0.0, 0.9, kit.stone(0.2, 0.9 + 0.1 * v, 1.5)), (0.0, 0.7, kit.boom(0.4, 150, 55, 0.08)), (0.01, 0.6, kit.crackle(0.5, 130.0, 3000.0) * fall(0.5, 0.004, 0.14))), 0.4, 0.16)


@giant.tell("throw", 44, "床から岩がもぎ取られる", "A rock is torn out of the floor", -9.0)
def giant_throw(v):
    sec = 44 * T
    return mix((0.0, 0.8, kit.grind(1.0, 0.5, 22) * rise(1.0, 1.0, 0.1)), (0.95, 1.0, mix((0.0, 1.0, kit.stone(0.5, 0.5, 1.6)), (0.0, 0.8, kit.rubble(1.0, 30, 0.8)))), (1.1, 0.8, wind(sec - 1.1, 60, 520, 1.0) * rise(sec - 1.1, 1.8)), (1.0, 0.6, huge(sec - 1.0, (0, 40), (sec - 1.0, 92), shape=rise(sec - 1.0, 1.2))))


@giant.other("throw.cast", -6.0, 1, "岩が投げつけられる", "The rock is hurled")
def giant_cast(v):
    return room(mix((0.0, 1.0, kit.whoosh(1.0, 0.1, 80, 640, 0.7, 0.9)), (0.0, 0.6, huge(0.8, (0, 98), (0.8, 52), shape=fall(0.8, 0.02, 0.25)))), 0.8, 0.2)


@giant.tell("rubble", 24, "天井を睨み、力が満ちる", "He looks up at the ceiling", -9.5)
def giant_rubble(v):
    sec = 24 * T
    return mix((0.0, 1.0, huge(sec, (0, 42), (sec, 100), shape=rise(sec, 1.2))), (0.0, 0.7, gaze(sec, rise(sec, 1.5), 208.0, 1.5, (5.0, 18.0))), (0.0, 0.7, kit.rubble(sec, 24, 1.1) * rise(sec, 1.6)))


@giant.tell("collapse", 28, "虚王が怒り狂う", "The Void King rages", -6.0)
def giant_collapse(v):
    sec = 28 * T
    return mix((0.0, 1.0, huge(sec, (0, 46), (0.3, 110), (sec, 84), shape=curve(sec, (0, 0.1), (0.25, 1), (sec, 0.8)), rough=0.85)), (0.0, 0.7, bones(sec, 26, 0.6)), (0.0, 0.5, gaze(sec, rise(sec, 1.0), 294.0, 1.4, (14.0, 28.0))))


# ================================================================== the titan, in the cavern

titan = Of("void_titan")


@titan.tell("rise", 26, "大地が持ち上がる", "The ground heaves", -6.5)
def titan_rise(v):
    sec = 26 * T
    return mix((0.0, 1.0, kit.rumble(sec, 42.0, 8.0, 0.4) * rise(sec, 0.6)), (0.0, 0.9, kit.rubble(sec, 70, 0.6) * rise(sec, 0.6)), (0.0, 0.8, kit.grind(sec, 0.36, 13) * rise(sec, 1.0)), (0.0, 0.5, huge(sec, (0, 25), (sec, 44), shape=rise(sec, 1.5), size_=0.8)))


@titan.tell("sweep", 42, "天を覆う腕が引き絞られる", "An arm that hides the sky draws back", -8.5)
def titan_sweep(v):
    sec = 42 * T
    return mix((0.0, 1.0, wind(sec, 45, 380, sec * 0.96) * rise(sec, 1.6)), (0.0, 0.8, bones(sec, 34, 0.5) * rise(sec, 0.6)), (0.0, 0.8, huge(sec, (0, 28), (sec * 0.6, 40), (sec, 68), shape=rise(sec, 1.2), size_=0.85)), (0.0, 0.5, kit.grind(sec, 0.4, 16) * rise(sec, 1.8)))


@titan.other("sweep.pass", -4.5, 1, "腕が大空洞を薙ぎ払う", "The arm sweeps the cavern")
def titan_sweeps(v):
    return room(mix((0.0, 1.0, passing(2.0, v, 0.75)), (0.15, 0.6, kit.boom(1.6, 78, 26, 0.5))), 1.3, 0.24)


@titan.tell("stomp", 40, "足が高く上がる", "A foot rises", -9.0)
def titan_stomp(v):
    sec = 40 * T
    return mix((0.0, 0.9, bones(sec, 30, 0.5) * rise(sec, 0.5)), (0.0, 1.0, wind(sec, 40, 300, sec * 0.96) * rise(sec, 2.2)), (0.0, 0.7, huge(sec, (0, 32), (sec, 62), shape=rise(sec, 1.6), size_=0.85)))


@titan.other("ring", -7.0, 2, "衝撃の輪が走る", "A ring of force runs out")
def titan_ring(v):
    return room(mix((0.0, 1.0, kit.boom(1.0, 120 + 14 * v, 36, 0.28)), (0.0, 0.9, kit.air(1.0, curve(1.0, (0, 1700), (1.0, 190), log=True), 0.9) * fall(1.0, 0.01, 0.32)), (0.02, 0.5, kit.rubble(0.9, 20, 0.9))), 0.9, 0.22)


@titan.tell("quake", 46, "両の拳に力が溜まる", "Both fists gather force", -8.0)
def titan_quake(v):
    sec = 46 * T
    return mix((0.0, 1.0, gathering(sec, 32, 260)), (0.0, 0.9, huge(sec, (0, 28), (sec * 0.5, 42), (sec, 84), shape=rise(sec, 1.2), size_=0.85)), (0.0, 0.7, bones(sec, 40, 0.5) * rise(sec, 0.7)), (0.75, 0.7, kit.grind(sec - 0.75, 0.55, 26) * rise(sec - 0.75, 1.4)))


@titan.other("crack", -5.5, 2, "地割れが走る", "The ground splits open")
def titan_crack(v):
    run = mix(*[(0.045 * i + rnd(0, 0.02), 1.0 - 0.055 * i, kit.stone(0.3, rnd(0.55, 1.0) + 0.05 * v, 1.7)) for i in range(12)])
    return room(mix((0.0, 0.8, snap(1.5)), (0.0, 1.0, run), (0.0, 0.8, kit.boom(1.5, 105, 30, 0.45)), (0.05, 0.6, kit.rubble(1.4, 50, 0.8)), (0.0, 0.35, gaze(1.0, fall(1.0, 0.01, 0.3), 185.0, 0.8))), 1.2, 0.24)


@titan.tell("rain", 32, "虚王が天を仰ぐ", "The titan looks up", -8.5)
def titan_rain(v):
    sec = 32 * T
    return mix((0.0, 0.8, inhale(sec, rise(sec, 2.4), 1500, 420)), (0.0, 1.0, huge(sec, (0, 30), (sec, 72), shape=rise(sec, 1.4), size_=0.85)), (0.0, 0.7, kit.rubble(sec, 30, 1.0) * rise(sec, 1.4)))


@titan.other("eyes.open", -8.0, 1, "体じゅうの目が開く", "Eyes open all over him")
def titan_open(v):
    lids = mix(*[(0.02 + 0.13 * i + rnd(0, 0.05), 1.0, mix((0.0, 1.0, wet(0.3, 7, 0.7)), (0.03, 0.6, gaze(0.7, fall(0.7, 0.02, 0.22), 370.0 * (1 + 0.09 * i), 1.03)))) for i in range(6)])
    return room(mix((0.0, 1.0, lids), (0.1, 0.4, crowd(1.4, bump(1.4, 0.7, 0.9)))), 1.4, 0.3)


@titan.other("eyes.close", -10.0, 1, "目が閉じ、骨が締まる", "The eyes shut")
def titan_close(v):
    return room(mix(*[(0.05 * i + rnd(0, 0.03), 0.8, wet(0.2, 5, 0.6)) for i in range(5)], (0.25, 1.0, bones(0.9, 16, 0.6)), (0.3, 0.8, kit.stone(0.5, 0.5, 1.4))), 1.0, 0.24)


@titan.other("eye.burst", -5.0, 2, "目が撃ち抜かれる", "An eye bursts")
def titan_burst(v):
    """What one is here for, so it is told loud and clear: glass, and he screams."""
    sec = 1.7
    return room(mix((0.0, 1.0, snap(1.6)), (0.0, 1.0, kit.shatter(1.3, 60, 0.95 + 0.06 * v)), (0.0, 0.5, wet(0.4, 14, 0.8)), (0.0, 0.6, kit.boom(0.8, 150, 46, 0.2)), (0.05, 0.9, huge(sec, (0, 98), (0.2, 147 + 9 * v), (sec, 58), shape=swell(sec, 0.12, 0.9), rough=0.85)), (0.0, 0.5, gaze(1.2, fall(1.2, 0.01, 0.35), 523.0, 0.42, (26.0, 6.0)))), 1.3, 0.26)


@titan.tell("kneel", 26, "巨体が傾いていく", "The titan topples", -7.5)
def titan_kneel(v):
    sec = 26 * T
    return mix((0.0, 1.0, huge(sec, (0, 88), (0.3, 72), (sec, 30), shape=curve(sec, (0, 0.2), (0.15, 1), (sec, 0.6)), size_=0.9)), (0.1, 1.0, bones(sec - 0.1, 50, 0.5) * rise(sec - 0.1, 0.6)), (0.3, 0.9, wind(sec - 0.3, 50, 420, sec - 0.35) * rise(sec - 0.3, 1.8)))


@titan.tell("kneel_rise", 32, "巨人が立ち上がろうとする", "The titan gathers himself", -8.5)
def titan_gathers(v):
    sec = 32 * T
    return mix((0.0, 1.0, bones(sec, 40, 0.5) * rise(sec, 0.5)), (0.0, 0.9, huge(sec, (0, 30), (sec, 92), shape=rise(sec, 1.2), size_=0.9)), (0.0, 0.8, inhale(sec, rise(sec, 1.6), 1300, 160)))


@titan.other("push", -5.5, 1, "風圧が吹き飛ばす", "He blows everybody away")
def titan_push(v):
    return room(mix((0.0, 0.5, snap(1.2)), (0.0, 1.0, kit.whoosh(1.4, 0.08, 90, 1500, 0.8, 0.9)), (0.0, 0.8, kit.boom(1.4, 125, 34, 0.4)), (0.0, 0.8, huge(1.4, (0, 104), (1.4, 48), shape=swell(1.4, 0.08, 0.8)))), 1.2, 0.24)


# the light of his great eye

@titan.tell("beam_ready", 41, "大きな目が見開かれていく", "The great eye strains open", -7.0)
def titan_ready(v):
    sec = 41 * T
    return mix((0.0, 1.0, inhale(sec, rise(sec, 1.8), 2600, 300)), (0.0, 0.8, creak(sec, 45, 170) * rise(sec, 1.8)), (0.0, 0.8, gaze(sec, rise(sec, 1.4), 196.0, 1.5, (2.5, 15.0))), (0.3, 0.6, wet(sec - 0.3, 30, 0.6) * rise(sec - 0.3, 1.2)), (0.0, 0.6, huge(sec, (0, 28), (sec, 58), shape=rise(sec, 1.3))))


@titan.other("beam.open", -5.0, 1, "千の視線が注がれる", "A thousand looks fall upon you")
def titan_stare(v):
    sec = 1.6
    return room(mix((0.0, 0.8, snap(1.3)), (0.0, 1.0, gaze(sec, fall(sec, 0.005, 0.55), 349.0, 1.0, (30.0, 8.0))), (0.0, 0.7, wet(0.4, 16, 0.6)), (0.0, 0.8, kit.boom(1.2, 110, 34, 0.35)), (0.02, 0.8, crowd(sec, fall(sec, 0.03, 0.5)))), 1.4, 0.3)


def charge(sec, high):
    return mix((0.0, 1.0, gaze(sec, rise(sec, 1.3), 262.0, high, (4.0, 34.0))), (0.0, 0.8, gathering(sec, 40, 420)), (0.0, 0.7, inhale(sec, rise(sec, 1.4), 4200, 600)), (0.0, 0.6, lightbeam(sec, rise(sec, 2.6), 55.0, 0.3)))


@titan.other("beam.aim.tell", -7.5, 1, "極太の光が狙いを定める", "The great light takes aim")
def titan_aim(v):
    return charge(34 * T, 2.0)


@titan.other("beam.aim_long.tell", -6.5, 1, "最大の光が溜まっていく", "The greatest light gathers")
def titan_aim_long(v):
    return charge(66 * T, 3.0)


@titan.other("beam.lock", -7.0, 1, "視線が止まる！ 今だ", "The gaze stands still. Now!")
def titan_lock(v):
    """It no longer follows: the moment to run. Two hard, clear strokes that nothing else sounds like."""
    stroke = mix((0.0, 0.8, snap(1.0)), (0.0, 1.0, kit.modes(0.5, [(1046, 0.09, 1.0), (1109, 0.09, 0.8), (1568, 0.06, 0.6), (2960, 0.03, 0.4)], pure=True)))
    return mix((0.0, 0.8, stroke), (0.11, 1.0, stroke))


@titan.other("beam.fire", -4.0, 2, "極太の光線が放たれる", "The great light is loosed")
def titan_fire(v):
    sec = 1.9
    return room(mix((0.0, 1.0, snap(1.6)), (0.0, 1.0, kit.boom(1.7, 105, 25, 0.55)), (0.0, 1.0, lightbeam(sec, curve(sec, (0, 1), (1.05, 1), (1.35, 0.4), (sec, 0)), 41.2 + 2 * v)), (0.0, 0.5, huge(1.5, (0, 92), (1.5, 50), shape=swell(1.5, 0.05, 1.0)))), 1.5, 0.24)


@titan.other("beam.melt", -7.5, 2, "床が溶けて抜け落ちる", "The floor melts away")
def titan_melt(v):
    return room(mix((0.0, 1.0, kit.stone(0.35, 0.6 + 0.08 * v, 1.6)), (0.0, 0.8, kit.boom(0.7, 120, 38, 0.18)), (0.02, 0.8, kit.rubble(0.8, 30, 0.8)), (0.0, 0.5, kit.steam(0.7))), 0.8, 0.2)


@titan.tell("beam_end", 36, "大きな目が焼け、煙を上げる", "The great eye is burnt out", -9.0)
def titan_spent(v):
    sec = 36 * T
    return mix((0.0, 1.0, kit.air(sec, curve(sec, (0, 3200), (sec, 700), log=True), 0.9) * fall(sec, 0.02, 0.55)), (0.0, 0.8, huge(sec, (0, 66), (sec, 32), shape=bump(sec, 0.4, 0.9), rough=0.4)), (0.0, 0.6, gaze(sec, fall(sec, 0.02, 0.5), 262.0, 0.5, (12.0, 3.0))))


@titan.tell("shrink", 96, "巨体が内側へ潰れていく", "The titan falls in upon himself", -6.0)
def titan_shrink(v):
    sec = 96 * T
    beats = [(0.4 + 4.2 * (1 - 0.84 ** i) , 0.4 + 0.04 * i, heartbeat(0.8)[:size(0.45)]) for i in range(1, 13)]
    return mix((0.0, 1.0, huge(sec, (0, 88), (0.6, 104), (2.4, 60), (sec, 118), shape=curve(sec, (0, 0.1), (0.3, 1), (1.6, 0.5), (sec, 0.9)), rough=0.8)), (0.3, 0.9, bones(sec - 0.3, 130, 0.55) * rise(sec - 0.3, 0.8)), (0.8, 0.9, inhale(sec - 0.8, rise(sec - 0.8, 1.4), 2800, 90)),
               (0.0, 0.6, gaze(sec, rise(sec, 1.6), 165.0, 3.0, (3.0, 32.0))), *beats)[:size(sec)]


@titan.other("shrink.burst", -4.0, 1, "巨体が消し飛ぶ", "The titan is gone")
def titan_gone(v):
    sec = 3.0
    return room(mix((0.0, 1.0, snap(1.6)), (0.0, 1.0, kit.boom(2.2, 120, 24, 0.7)), (0.0, 0.7, kit.shatter(1.8, 90, 0.8)), (0.0, 0.8, kit.blow(1.0, 1.4)), (0.05, 0.5, crowd(sec, fall(sec, 0.03, 0.9))), (0.05, 0.5, gaze(sec, fall(sec, 0.02, 0.9), 392.0, 0.5, (20.0, 2.0)))), 1.8, 0.3)


# ================================================================== what is left of him

king = Of("void_king")


@king.voice("idle", "idle", 3, "凝縮体が囁く", "The condensed king whispers")
def king_idle(v):
    sec = 1.6
    return room(mix((0.0, 0.7, hollow(sec, (0, 92 + 6 * v), (0.5, 110), (sec, 87), shape=bump(sec, 0.5, 0.8))), (0.0, 0.8, crowd(sec, bump(sec, 0.6, 0.8), 1.3))), 0.8, 0.26)


@king.voice("hurt", "hurt", 3, "凝縮体が傷つく", "The condensed king is cut")
def king_hurt(v):
    return room(mix((0.0, 1.0, kit.stone(0.18, 1.5 + 0.15 * v, 1.4)), (0.0, 0.6, chimes(0.25, 5, 0.9)), (0.0, 0.9, hollow(0.4, (0, 175 + 14 * v), (0.08, 220), (0.4, 131), shape=bump(0.4, 0.05, 0.8)))), 0.4, 0.18)


@king.voice("death", -9.5, 1, "千眼の虚王の最後の声", "The last voice of the Void King")
def king_death(v):
    sec = 4.6
    return mix((0.0, 1.0, hollow(3.0, (0, 220), (0.4, 262), (3.0, 82), shape=swell(3.0, 0.15, 1.8), rough=0.6)), (0.3, 0.7, huge(3.6, (0, 73), (3.6, 30), shape=bump(3.6, 1.2, 0.9))), (0.8, 0.8, inhale(sec - 0.8, rise(sec - 0.8, 1.6), 3000, 200)), (0.6, 0.7, bones(sec - 0.6, 44, 1.2) * rise(sec - 0.6, 0.8)), (0.0, 0.7, gaze(sec, rise(sec, 1.8), 330.0, 2.6, (4.0, 30.0))))[:size(sec)]


@king.other("shatter", -5.0, 1, "千の目が砕け散る", "A thousand eyes shatter")
def king_shatter(v):
    sec = 3.6
    return room(mix((0.0, 1.0, snap(1.6)), (0.0, 1.0, kit.shatter(2.6, 120, 1.0)), (0.0, 0.8, kit.boom(1.6, 130, 32, 0.45)), (0.1, 0.7, kit.choir(sec - 0.1, (196, 246.9, 293.7, 392, 587.3), swell(sec - 0.1, 0.35, 1.8), 4.0)), (0.2, 0.5, kit.glimmer(3.0, 784.0, 60, 0.8, 0.35)), (0.05, 0.4, crowd(2.4, fall(2.4, 0.05, 0.8), 1.3))), 1.8, 0.32)


@king.voice("step", "step", 3, "凝縮体の足音", "Quick, light steps")
def king_step(v):
    return room(mix((0.0, 1.0, kit.stone(0.1, 1.7 + 0.2 * v, 1.2)), (0.0, 0.5, chimes(0.12, 2, 0.8)), (0.0, 0.4, kit.boom(0.2, 120, 60, 0.04))), 0.35, 0.16)


@king.tell("emerge", 44, "光が降りてくる", "A light comes down", -9.0)
def king_emerge(v):
    sec = 44 * T
    first = 1.2
    return mix((0.0, 1.0, gaze(first, rise(first, 1.0), 988.0, 0.35, (6.0, 20.0))), (0.0, 0.7, inhale(first, rise(first, 1.4), 3400, 300)), (first + 0.15, 0.9, kit.scrape(sec - first - 0.15, 900, 4200, 70) * rise(sec - first - 0.15, 1.6)), (first + 0.1, 0.8, hollow(sec - first - 0.1, (0, 98), (sec - first - 0.1, 196), shape=rise(sec - first - 0.1, 1.2))))


@king.other("land", -7.0, 1, "凝縮体が降り立つ", "He lands")
def king_land(v):
    return room(mix((0.0, 0.7, snap(1.2)), (0.0, 1.0, kit.blow(0.85, 1.2)), (0.0, 0.6, kit.stone(0.3, 0.9, 1.5)), (0.0, 0.7, kit.boom(0.9, 125, 40, 0.22)), (0.02, 0.4, chimes(0.5, 12, 0.8))), 0.9, 0.22)


def cutting(v, weight, low=420, high=3000):
    """A blade of void: bright for a moment, a body that depends on how much it means, and the air closes behind it."""
    return mix((0.0, 0.7, snap(1.0 + 0.3 * weight)), (0.0, 1.0, swing(v, low, high, 0.26 + 0.2 * weight)), (0.0, 0.7, slice_(0.2 + 0.2 * weight, 10000, 2400, 0.035 + 0.03 * weight)), (0.005, 0.5, edge(v)), (0.01, 0.9 * weight, kit.blow(0.3 + 0.6 * weight, 1.2)), (0.05, 0.4, back(inhale(0.24, rise(0.24, 1.4), 2600, 500))))


@king.blow("emerge", 1, "周りがまとめて薙ぎ払われる", "He cuts down all around", -6.0)
def king_emerges(v):
    return room(mix((0.0, 1.0, cutting(0, 0.9, 240, 2200)), (0.02, 0.7, hollow(0.9, (0, 233), (0.9, 116), shape=swell(0.9, 0.05, 0.5)))), 0.9, 0.22)


@king.tell("slash", 8, "刃が閃く", "A blade gleams", -13.0)
def king_slash_tell(v):
    sec = 8 * T
    return mix((0.0, 1.0, inhale(sec, rise(sec, 1.6), 1200, 3000)), (0.0, 0.7, back(shing(sec, 2800, 9500, 0.12))))


@king.blow("slash", 3, "虚空の刃が斬る", "The blade of void cuts", -8.0)
def king_slash(v):
    return room(cutting(v, 0.35), 0.4, 0.16)


@king.tell("delay_slash", 29, "刃が止まり、手の中の目が開く", "The blade stops; an eye opens in his hand", -11.0)
def king_delay_tell(v):
    """It begins like the quick one. Then nothing happens but the chord of the eye, and that says: not yet."""
    sec = 29 * T
    held = sec - 0.45
    return mix((0.0, 0.8, mix((0.0, 1.0, inhale(0.4, rise(0.4, 1.6), 1200, 3000)), (0.0, 0.7, back(shing(0.4, 2800, 9500, 0.12))))), (0.45, 0.6, wet(0.2, 5, 0.9)), (0.45, 1.0, gaze(held, curve(held, (0, 0.2), (0.05, 0.9), (held * 0.6, 0.4), (held, 1.0)), 622.0, 1.06, (7.0, 7.0))), (sec - 0.4, 0.9, inhale(0.4, rise(0.4, 1.6), 1000, 3600)))


@king.blow("delay_slash", 2, "溜めた一撃が斬り裂く", "The held-back cut falls", -6.0)
def king_delay(v):
    return room(mix((0.0, 1.0, cutting(v, 0.95, 260, 2300)), (0.0, 0.5, kit.boom(0.8, 135, 42, 0.2))), 0.7, 0.2)


@king.tell("combo", 29, "続けざまに刃が鳴る", "The blade sings, again and again", -12.0)
def king_combo_tell(v):
    sec = 29 * T
    third = 13 * T
    return mix((0.0, 0.9, inhale(0.4, rise(0.4, 1.6), 1200, 3000)), (0.4, 0.8, inhale(0.4, rise(0.4, 1.6), 1500, 3500)), (0.8, 1.0, inhale(third, rise(third, 1.4), 700, 3000)), (0.8, 0.7, hollow(third, (0, 116), (third, 208), shape=rise(third, 1.4))))[:size(sec)]


@king.other("combo.cut", -9.0, 2, "刃が続けて斬る", "The blade cuts again")
def king_combo_cut(v):
    return room(cutting(v + 1, 0.25, 500, 3400), 0.35, 0.15)


@king.blow("combo", 1, "身を翻して薙ぎ払う", "He spins and cuts all around", -6.5)
def king_spin(v):
    return room(mix((0.0, 1.0, cutting(0, 0.75, 300, 2600)), (0.09, 0.7, swing(2, 380, 2400, 0.4))), 0.6, 0.18)


@king.tell("dash", 7, "身が沈む", "He crouches", -12.0)
def king_dash_tell(v):
    sec = 7 * T
    return mix((0.0, 1.0, inhale(sec, rise(sec, 1.2), 500, 3800)), (0.0, 0.5, kit.stone(0.12, 1.6, 1.2)))


@king.blow("dash", 3, "一瞬で駆け抜ける", "He is past in a flash", -8.0)
def king_dash(v):
    return room(mix((0.0, 0.7, snap(1.1)), (0.0, 1.0, shot(0.42, v, 500, 4200)), (0.02, 0.7, slice_(0.34, 11000, 1800, 0.07)), (0.0, 0.5, kit.boom(0.5, 170, 60, 0.09)), (0.12, 0.4, edge(v, 3000.0))), 0.5, 0.18)


@king.other("seed.tell", -13.5, 2, "光が膨らむ", "A light swells")
def king_seed(v):
    """What will burst: from where it will, and ending when it does."""
    sec = 24 * T
    return mix((0.0, 1.0, gaze(sec, rise(sec, 1.0), 466.0 * (1 + 0.06 * v), 2.0, (6.0, 30.0))), (0.0, 0.4, inhale(sec, rise(sec, 1.8), 2600, 700)))


@king.other("burst", -7.5, 3, "光が弾ける", "A light bursts")
def king_burst(v):
    return room(mix((0.0, 0.8, snap(1.2)), (0.0, 1.0, kit.blow(0.55, 1.2)), (0.0, 0.7, kit.shatter(0.5, 14, 1.0 + 0.07 * v)), (0.0, 0.6, kit.boom(0.6, 150, 52, 0.13))), 0.6, 0.18)


@king.tell("vanish", 8, "姿が掻き消える", "He is gone", -10.5)
def king_vanish(v):
    return leaving(8 * T)


@king.tell("appear", 6, "気配が戻る", "He is there again", -11.0)
def king_appear(v):
    return mix((0.0, 1.0, back(chimes(6 * T, 10, 1.0))), (0.0, 0.8, inhale(6 * T, rise(6 * T, 1.2), 400, 2800)))


@king.other("behind.tell", -8.5, 1, "背後の床が光る", "The floor lights up behind you")
def king_behind(v):
    """From the very place, so that it is heard where it is."""
    sec = 18 * T
    return mix((0.0, 1.0, gaze(sec, curve(sec, (0, 1), (0.1, 0.7), (sec, 1)), 740.0, 1.12, (10.0, 16.0))), (0.0, 0.6, kit.bell(0.5, 1480.0, 0.1)), (0.3, 0.8, inhale(sec - 0.3, rise(sec - 0.3, 1.4), 700, 3400)))


@king.blow("backstab", 2, "背後から突き抜かれる", "A thrust from behind", -7.0)
def king_backstab(v):
    return room(mix((0.0, 0.9, snap(1.3)), (0.0, 1.0, shot(0.3, v, 700, 5200)), (0.0, 0.8, kit.blow(0.7, 1.3)), (0.005, 0.6, edge(v, 3200.0, 0.2))), 0.5, 0.18)


@king.tell("cast", 14, "手のひらに光が灯る", "Light kindles in his palm", -11.5)
def king_cast(v):
    sec = 14 * T
    return mix((0.0, 1.0, gaze(sec, rise(sec, 1.2), 415.0, 1.5, (6.0, 18.0))), (0.0, 0.6, kit.glimmer(sec, 1108.0, 10, 0.7, 0.07) * rise(sec, 1.0)))


@king.other("cast.throw", -11.0, 3, "光が足元に置かれる", "A light is set at your feet")
def king_throw(v):
    return room(mix((0.0, 1.0, shot(0.25, v, 900, 3800)), (0.03, 0.7, kit.bell(0.5, 830.0 * (1 + 0.12 * v), 0.1))), 0.4, 0.18)


@king.tell("split", 14, "姿がぶれていく", "His outline blurs", -11.0)
def king_split_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, back(souls(sec, (233, 246.9, 349.2), fall(sec, 0.01, sec * 0.4), 0.8))), (0.0, 0.8, hollow(sec, (0, 98), (sec, 147), shape=rise(sec, 1.2))), (0.0, 0.5, gaze(sec, rise(sec, 1.4), 311.0, 1.26, (8.0, 24.0))))


@king.blow("split", 1, "分身が飛び出す", "Shapes leap out of him", -8.0)
def king_split(v):
    return room(mix((0.0, 0.6, snap()), *[(0.05 * i, 1.0 - 0.15 * i, shot(0.4, i, 420, 2800)) for i in range(3)], (0.0, 0.6, kit.shatter(0.5, 14, 1.1)), (0.0, 0.6, crowd(0.9, fall(0.9, 0.02, 0.25), 1.3))), 0.7, 0.22)


@king.other("shade.pop", -12.0, 2, "偽物が霧散する", "It was not him")
def king_pop(v):
    return room(mix((0.0, 0.8, kit.shatter(0.35, 9, 1.5 + 0.1 * v)), (0.0, 1.0, kit.air(0.4, curve(0.4, (0, 2600), (0.4, 500), log=True), 0.8) * fall(0.4, 0.003, 0.1))), 0.4, 0.2)


@king.other("found", -6.5, 1, "本物を見破った！", "You have found him!")
def king_found(v):
    return room(mix((0.0, 1.0, snap(1.4)), (0.0, 0.9, kit.shatter(1.0, 34, 1.1)), (0.0, 0.8, kit.bell(1.2, 587.3, 0.3)), (0.0, 0.7, kit.blow(0.7, 1.2)), (0.04, 0.8, hollow(0.9, (0, 262), (0.12, 311), (0.9, 123), shape=swell(0.9, 0.06, 0.4), rough=0.6))), 0.9, 0.24)


@king.tell("counter", 36, "剣を立て、待ち構える", "He holds up his sword and waits", -12.5)
def king_counter(v):
    """As long as he waits for it there is this ringing, and it breaks off when he no longer does."""
    sec = 36 * T
    return mix((0.0, 0.8, shing(0.7, 2400, 9000, 0.18)), (0.0, 1.0, kit.modes(sec, [(587 * k, 2.0, 1.0 / (i + 1)) for i, k in enumerate((1.0, 1.0595, 2.0, 2.98))]) * (0.75 + 0.25 * np.sin(2 * np.pi * 4.0 * clock(sec)))), (0.0, 0.5, inhale(sec, curve(sec, (0, 0.3), (0.4, 1), (sec, 0.8)), 700, 700)))


@king.other("parry", -6.5, 2, "刃が受け流される", "Your blow is turned aside")
def king_parry(v):
    return room(mix((0.0, 1.0, snap(1.5)), (0.0, 1.0, shing(0.9, 2300 + 180 * v, 11500, 0.26)), (0.0, 0.8, kit.clank(0.5, 640 + 50 * v, 0.1, 0.8, 1.5)), (0.0, 0.5, kit.boom(0.4, 180, 70, 0.07))), 0.7, 0.2)


@king.blow("counter_hit", 1, "斬り返される", "He strikes back", -6.5)
def king_counter_hit(v):
    return room(cutting(1, 0.8, 320, 2800), 0.6, 0.18)


@king.other("tired", -11.5, 2, "凝縮体がよろめく", "He staggers")
def king_tired(v):
    sec = 1.5
    return room(mix((0.0, 1.0, hollow(sec, (0, 139 + 10 * v), (0.3, 116), (sec, 78), shape=bump(sec, 0.25, 0.9))), (0.05, 0.6, kit.clank(0.4, 520 + 40 * v, 0.06, 0.6)), (0.0, 0.5, kit.air(sec, 700.0, 0.9) * bump(sec, 0.3, 0.9))), 0.6, 0.22)


# ------------------------------------------------------------------ the storm

@king.tell("storm_rise", 24, "凝縮体が宙に浮かぶ", "He rises into the air", -7.5)
def king_storm_rise(v):
    sec = 24 * T
    return mix((0.0, 0.8, inhale(sec, rise(sec, 2.2), 2600, 700)), (0.0, 1.0, gaze(sec, rise(sec, 1.4), 262.0, 2.0, (5.0, 24.0))), (0.0, 0.6, gathering(sec, 50, 500)), (0.0, 0.5, hollow(sec, (0, 98), (sec, 220), shape=rise(sec, 1.4))))


@king.blow("storm_rise", 1, "千眼の嵐が始まる", "The storm of a thousand eyes begins", -5.5)
def king_storm(v):
    sec = 2.2
    return room(mix((0.0, 0.7, snap(1.3)), (0.0, 1.0, kit.whoosh(1.2, 0.07, 140, 2000, 0.8, 0.8)), (0.0, 0.8, kit.boom(1.3, 130, 36, 0.35)), (0.0, 0.7, gaze(sec, fall(sec, 0.01, 0.7), 392.0, 1.0, (16.0, 5.0))), (0.0, 0.6, crowd(sec, fall(sec, 0.04, 0.8), 1.2))), 1.2, 0.26)


@king.tell("storm_idle", 26, "光線の通り道が光る", "The way of the beams lights up", -9.5)
def king_beams_tell(v):
    sec = 26 * T
    return mix((0.0, 1.0, gaze(sec, rise(sec, 1.1), 349.0, 2.0, (4.0, 28.0))), (0.0, 0.7, inhale(sec, rise(sec, 1.6), 4000, 900)))


@king.other("storm.burn", -7.0, 2, "光線が回る", "The beams turn")
def king_beams(v):
    sec = 3.05
    shape = curve(sec, (0, 1), (0.25, 0.8), (sec - 0.12, 0.85), (sec, 0))
    turning = 0.8 + 0.2 * np.sin(2 * np.pi * 1.4 * clock(sec))
    return mix((0.0, 0.9, snap(1.2)), (0.0, 1.0, lightbeam(sec, shape * turning, 73.4, 0.55)), (0.0, 0.5, kit.boom(0.7, 150, 48, 0.16)))


@king.other("storm.halt.tell", -8.5, 1, "光線が止まり、向きを変える", "The beams stop, and turn back")
def king_halt(v):
    """Down to nothing, and up again the other way round: that is just what they do."""
    sec = 18 * T
    half = sec / 2
    down = gaze(half, fall(half, 0.004, half * 0.45), 698.0, 0.4, (28.0, 5.0))
    return mix((0.0, 1.0, down), (half, 1.0, back(down)), (half, 0.7, inhale(half, rise(half, 1.6), 900, 4200)))


@king.other("storm.ring", -7.5, 2, "光の輪が広がる", "A ring of light runs out")
def king_ring(v):
    return room(mix((0.0, 0.5, snap()), (0.0, 1.0, kit.air(0.9, curve(0.9, (0, 3000), (0.9, 320), log=True), 0.8) * fall(0.9, 0.008, 0.28)), (0.0, 0.8, kit.boom(0.7, 165 + 14 * v, 50, 0.16)), (0.0, 0.6, gaze(0.8, fall(0.8, 0.005, 0.22), 523.0 * (1 + 0.12 * v), 0.6))), 0.6, 0.2)


@king.tell("storm_burst", 44, "千の目が一斉に開く", "A thousand eyes open at once", -6.0)
def king_burst_tell(v):
    sec = 44 * T
    return mix((0.0, 1.0, gaze(sec, rise(sec, 0.9), 294.0, 3.0, (4.0, 38.0))), (0.0, 0.9, inhale(sec, rise(sec, 1.2), 3600, 140)), (0.0, 0.8, gathering(sec, 36, 520)), (0.0, 0.7, crowd(sec, rise(sec, 1.4), 1.2)), (0.4, 0.6, hollow(sec - 0.4, (0, 98), (sec - 0.4, 277), shape=rise(sec - 0.4, 1.6))))


@king.other("storm.safe", -7.0, 1, "光の柱が立つ", "A pillar of light stands", natural=False)
def king_safe(v):
    """The only thing in all of this that is in tune."""
    sec = 2.2
    shape = curve(sec, (0, 0), (0.06, 1), (1.6, 0.8), (sec, 0))
    return mix((0.0, 1.0, kit.choir(sec, (523.3, 659.3, 784.0, 1046.5), shape, 3.0)), (0.0, 0.9, kit.bell(1.8, 1046.5, 0.5)), (0.35, 0.5, kit.bell(1.6, 1318.5, 0.4)), (0.0, 0.4, kit.glimmer(sec, 1046.5, 26, 0.6, 0.2)))


@king.other("storm.lie", -12.0, 1, "偽りの光がちらつく", "A false light flickers")
def king_lie(v):
    sec = 2.2
    flicker = (wander(sec, 16.0) > 0.45).astype(float)
    flicker = np.convolve(flicker, np.ones(300) / 300, "same")
    return mix((0.0, 1.0, kit.choir(sec, (493.9, 523.3, 698.5, 987.8), curve(sec, (0, 0), (0.06, 1), (1.9, 0.8), (sec, 0)), 9.0) * flicker), (0.0, 0.5, crowd(sec, bump(sec, 0.6, 0.9), 1.3)))


@king.blow("storm_burst", 1, "すべてが弾け飛ぶ", "Everything bursts", -4.0)
def king_everything(v):
    sec = 2.8
    return room(mix((0.0, 1.0, snap(1.6)), (0.0, 1.0, kit.boom(2.0, 125, 25, 0.6)), (0.0, 0.8, kit.blow(1.0, 1.4)), (0.0, 0.8, lightbeam(1.4, fall(1.4, 0.004, 0.4), 49.0)), (0.0, 0.7, kit.shatter(1.6, 70, 0.9)), (0.05, 0.5, crowd(sec, fall(sec, 0.03, 0.8)))), 1.6, 0.28)
