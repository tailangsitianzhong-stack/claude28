"""
The ordinary monsters, by what they are made of: every family has its own voice, its own blow, what chips off when it is hit,
how it falls, and, if it is big, its steps. Those of a family sound alike, so that one learns to know them by ear.
The stone ones are in stone_guards.py, whose way this follows: kit materials, soft voices, warnings that grow until the blow.
"""
import numpy as np
import kit
from kit import *
from book import sound
from keen import snap
from skills import crystals, creak, flame, sand, souls, water, wind

T = 0.05


def vowels(a, b, c):
    """A throat of three resonances."""
    return ((a, 0.4, 1.0), (b, 0.35, 0.8), (c, 0.35, 0.35))


def links(sec, many, pitch=1.0):
    """Links of a heavy chain that run over one another."""
    return unit(scatter(sec, many, lambda p: kit.clank(0.13, rnd(700, 1600) * pitch, rnd(0.012, 0.035), 0.7, 1.0), 1.1))


def chimes(sec, many, pitch=1.0):
    """Little panes of glass that touch."""
    def pane(p):
        f = rnd(1400, 3600) * pitch
        return kit.modes(0.22, [(f, rnd(0.02, 0.06), 1.0), (f * 2.76, 0.015, 0.35)])
    return unit(scatter(sec, many, pane, 1.0))


def silk(sec, pitch=1.0):
    """Stiff cloth drawn through the air."""
    return unit(kit.air(sec, curve(sec, (0, 1600 * pitch), (sec * 0.4, 4200 * pitch), (sec, 1200 * pitch), log=True), 0.7) * (0.35 + 0.65 * wander(sec, 34.0)) * bump(sec, sec * 0.3, 0.8))


def bowed(sec, pitch, shape, shake=5.5, sinks=1.0):
    """A string that is bowed; sinks: to how much of its pitch it slides by the end."""
    line = curve(sec, (0, pitch), (sec, pitch * sinks), log=True) * (1 + 0.012 * np.sin(2 * np.pi * shake * clock(sec)))
    x = kit.tone(sec, line, "saw") * 0.7 + kit.tone(sec, line * 1.004, "saw") * 0.5
    return unit(kit.band(x, pitch * 0.8, 3800.0)) * shape


def cry(sec, pitches, a, b, c, shape, rough=0.45, breath=0.25, chest=0.7):
    line = curve(sec, *pitches, log=True) * (1 + 0.04 * (wander(sec, 8.0) - 0.5))
    return kit.throat(sec, line, vowels(a, b, c) + ((140.0, 0.55, chest),), rough, breath) * shape


def wet(sec, many, pitch=1.0):
    """Something wet that moves."""
    def blob(p):
        return kit.air(0.09, curve(0.09, (0, rnd(500, 900) * pitch), (0.09, rnd(160, 320) * pitch), log=True), 0.55) * fall(0.09, 0.006, 0.02)
    return unit(scatter(sec, many, blob, 1.1))


def bubbles(sec, many, pitch=1.0):
    def bubble(p):
        low = rnd(250, 800) * pitch
        return kit.tone(0.08, curve(0.08, (0, low), (0.08, low * 2.2), log=True)) * fall(0.08, 0.004, 0.022)
    return unit(scatter(sec, many, bubble, 1.0))


def chitter(sec, many, pitch=1.0):
    """Legs and jaws: small dry clicks in bursts."""
    def click_(p):
        f = rnd(1800, 3800) * pitch
        return kit.modes(0.03, [(f, 0.004, 0.8), (f * 1.4, 0.003, 0.4)]) + pad(click(0.002, 1500, 7000), 0.03) * 0.4
    return unit(scatter(sec, many, click_, 1.0))


def plates(sec, many, pitch=1.0):
    return unit(scatter(sec, many, lambda p: kit.clank(0.16, rnd(520, 1300) * pitch, rnd(0.015, 0.045), 0.72, 1.0), 1.2))


def gears(sec, many, pitch=1.0):
    return unit(scatter(sec, many, lambda p: kit.tick(rnd(0.7, 1.4) * pitch), 1.0))


def motor(sec, pitch, shape):
    x = kit.tone(sec, pitch, "saw") * (0.6 + 0.4 * wander(sec, 30.0))
    return kit.band(x, 90.0, 1500.0) * shape


def whine(sec, low, high, shape):
    return kit.tone(sec, curve(sec, (0, low), (sec, high), log=True)) * shape + 0.3 * kit.tone(sec, curve(sec, (0, low * 2.01), (sec, high * 2.01), log=True)) * shape


class Stuff:
    """What a family is made of. voice(sec, pitches, shape, v): how it cries. hit, chip, fall_: what is added to its blow, to a wound and to its death."""

    def __init__(self, voice, hit, warn, chip, fall_, step):
        self.voice, self.hit, self.warn, self.chip, self.fall_, self.step = voice, hit, warn, chip, fall_, step


# ------------------------------------------------------------------ the materials

crystal = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.7, cry(sec, pitches, 700, 1500, 2900, shape, 0.2, 0.15, 0.3)), (0.0, 0.8, kit.choir(sec, (pitches[0][1] * 5, pitches[0][1] * 7.5), shape, 11.0)), (0.05, 0.35, crystals(v, min(sec, 0.9), 330.0))),
    hit=lambda v: mix((0.0, 0.8, kit.shatter(0.45, 14, 1.3 + 0.1 * v)), (0.0, 0.5, crystals(v, 0.5, 420.0))),
    warn=lambda sec: mix((0.0, 0.8, kit.glimmer(sec, 988.0, 18, 0.7, 0.1) * rise(sec, 1.4)), (0.0, 0.5, kit.choir(sec, (330, 495), rise(sec, 2.0), 12.0))),
    chip=lambda v: mix((0.0, 1.0, kit.shatter(0.3, 8, 1.4 + 0.1 * v)), (0.0, 0.5, crystals(v, 0.3, 500.0))),
    fall_=lambda sec: mix((0.0, 1.0, kit.shatter(sec, 34, 1.0)), (0.1, 0.7, crystals(0, sec, 294.0)), (0.3, 0.7, kit.shatter(sec * 0.7, 18, 0.8))),
    step=lambda v: crystals(v, 0.3, 520.0))

fire = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.9, cry(sec, pitches, 380, 800, 1900, shape, 0.75, 0.5)), (0.0, 0.8, flame(sec, 200, 1000, 130.0) * shape)),
    hit=lambda v: mix((0.0, 0.9, flame(0.5, 220, 1500 + 150 * v, 170.0) * fall(0.5, 0.004, 0.12)), (0.0, 0.5, kit.crackle(0.4, 260.0, 3600.0) * fall(0.4, 0.002, 0.14))),
    warn=lambda sec: mix((0.0, 0.9, flame(sec, 150, 900, 130.0) * rise(sec, 1.6)), (0.0, 0.4, kit.air(sec, curve(sec, (0, 300), (sec, 1400), log=True), 0.5) * rise(sec, 1.4))),
    chip=lambda v: mix((0.0, 1.0, flame(0.3, 260, 1600 + 100 * v, 220.0) * fall(0.3, 0.004, 0.08)), (0.0, 0.5, kit.stone(0.2, 1.2))),
    fall_=lambda sec: mix((0.0, 1.0, flame(sec, 130, 900, 150.0) * fall(sec, 0.04, sec * 0.3)), (0.15, 0.6, kit.air(sec, curve(sec, (0, 2500), (sec, 500), log=True), 0.9) * fall(sec, 0.02, sec * 0.25))),
    step=lambda v: flame(0.3, 300, 900, 160.0) * fall(0.3, 0.004, 0.08))

sea = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, cry(sec, pitches, 320, 640, 1100, shape, 0.35, 0.2)), (0.0, 0.7, bubbles(sec, int(sec * 22), 0.9 + 0.08 * v) * shape), (0.0, 0.35, pad(water(sec, 0.2), sec) * shape)),
    hit=lambda v: mix((0.0, 1.0, water(0.55, 0.6)), (0.05, 0.6, bubbles(0.4, 14, 1.1 + 0.1 * v)), (0.0, 0.5, wet(0.3, 8))),
    warn=lambda sec: mix((0.0, 0.9, bubbles(sec, int(sec * 40), 0.8) * rise(sec, 1.4)), (0.0, 0.5, kit.air(sec, curve(sec, (0, 400), (sec, 2400), log=True), 0.8) * rise(sec, 1.8))),
    chip=lambda v: mix((0.0, 0.9, water(0.3, 0.3)), (0.0, 0.6, wet(0.25, 9, 1.2 + 0.1 * v))),
    fall_=lambda sec: mix((0.0, 0.9, water(sec, 0.8)), (0.1, 0.8, bubbles(sec * 0.9, 40, 0.8)), (0.25, 0.6, water(sec * 0.6, 0.5))),
    step=lambda v: mix((0.0, 1.0, wet(0.2, 7, 0.9 + 0.1 * v)), (0.02, 0.5, water(0.25, 0.3))))

bolt = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, cry(sec, pitches, 500, 1200, 2300, shape, 0.5, 0.2)), (0.0, 0.5, kit.arc(sec, 110.0 + 15 * v, 0.55, 900.0, 3200.0) * shape)),
    hit=lambda v: mix((0.0, 0.9, kit.crack(0.35, 4, 0.05, 1.1)), (0.01, 0.6, kit.arc(0.35, 100.0, 0.4) * fall(0.35, 0.002, 0.1)), (0.0, 0.4, kit.clank(0.3, 900 + 80 * v, 0.05, 0.75, 1.0))),
    warn=lambda sec: mix((0.0, 0.8, kit.arc(sec, 90.0, 0.6, 700.0, 3400.0) * rise(sec, 1.8)), (0.0, 0.5, whine(sec, 200, 1400, rise(sec, 1.6)))),
    chip=lambda v: mix((0.0, 1.0, kit.arc(0.25, 140.0 + 20 * v, 0.35) * fall(0.25, 0.002, 0.07)), (0.0, 0.6, kit.clank(0.2, 1000 + 100 * v, 0.03, 0.7))),
    fall_=lambda sec: mix((0.0, 0.6, kit.band(kit.crack(0.5, 6, 0.12), None, 7000.0)), (0.1, 0.7, kit.arc(sec, 80.0, 0.55) * fall(sec, 0.01, sec * 0.28)), (0.05, 0.8, plates(sec, 14))),
    step=lambda v: mix((0.0, 1.0, kit.clank(0.2, 620 + 60 * v, 0.03, 0.7)), (0.01, 0.4, kit.arc(0.15, 150.0, 0.5) * fall(0.15, 0.002, 0.04))))

crimson = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.9, cry(sec, pitches, 420, 900, 2000, shape, 0.65, 0.4)), (0.0, 0.5, wet(sec, int(sec * 14), 0.8) * shape), (0.05, 0.25, crystals(v, min(sec, 0.8), 262.0))),
    hit=lambda v: mix((0.0, 1.0, wet(0.35, 12, 1.0 + 0.1 * v)), (0.0, 0.5, kit.shatter(0.3, 8, 1.0)), (0.0, 0.4, crystals(v, 0.4, 260.0))),
    warn=lambda sec: mix((0.0, 0.8, wet(sec, int(sec * 20), 0.7) * rise(sec, 1.2)), (0.0, 0.6, kit.choir(sec, (147, 156, 220), rise(sec, 2.0), 9.0))),
    chip=lambda v: mix((0.0, 1.0, wet(0.25, 10, 1.2 + 0.12 * v)), (0.0, 0.7, kit.shatter(0.2, 5, 1.3))),
    fall_=lambda sec: mix((0.0, 0.9, wet(sec, 34, 0.7)), (0.05, 0.9, kit.shatter(sec, 24, 0.9)), (0.2, 0.6, crystals(1, sec, 220.0))),
    step=lambda v: mix((0.0, 1.0, wet(0.2, 5, 0.7 + 0.1 * v)), (0.01, 0.5, kit.shatter(0.15, 3, 1.4))))

clockwork = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, gears(sec, int(sec * 26), 1.0 + 0.08 * v) * shape), (0.0, 0.6, motor(sec, curve(sec, *pitches, log=True) * 1.6, shape)), (0.1, 0.35, kit.steam(sec * 0.6, 0.05) )),
    hit=lambda v: mix((0.0, 1.0, kit.clank(0.45, 640 + 90 * v, 0.08, 0.75, 1.2)), (0.0, 0.6, gears(0.3, 8)), (0.03, 0.4, kit.steam(0.35, 0.03))),
    warn=lambda sec: mix((0.0, 1.0, kit.ratchet(sec, 9, 30, 0.9, 1.5, 0.15)), (0.0, 0.4, whine(sec, 180, 760, rise(sec, 1.4)))),
    chip=lambda v: mix((0.0, 1.0, kit.clank(0.3, 820 + 110 * v, 0.04, 0.7, 1.1)), (0.01, 0.6, gears(0.25, 6, 1.2))),
    fall_=lambda sec: mix((0.0, 0.9, plates(sec, 18, 0.9)), (0.05, 0.9, gears(sec, 32)), (0.0, 0.5, motor(sec, curve(sec, (0, 190), (sec, 35), log=True), fall(sec, 0.01, sec * 0.3))), (0.4, 0.6, kit.steam(sec * 0.55, 0.1))),
    step=lambda v: mix((0.0, 1.0, kit.clank(0.2, 420 + 50 * v, 0.03, 0.65)), (0.0, 0.7, kit.tick(0.6 + 0.05 * v, 0.6))))

dune = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, cry(sec, pitches, 500, 1100, 2600, shape, 0.7, 0.9, 0.4)), (0.0, 0.5, sand(sec, shape, 1200.0))),
    hit=lambda v: mix((0.0, 0.8, sand(0.45, fall(0.45, 0.004, 0.12), 1600.0 + 200 * v)), (0.0, 0.5, kit.clank(0.3, 700 + 60 * v, 0.04, 0.6))),
    warn=lambda sec: mix((0.0, 0.9, sand(sec, rise(sec, 1.5), 900.0)), (0.0, 0.4, creak(sec, 90, 200) * rise(sec, 1.0))),
    chip=lambda v: mix((0.0, 1.0, sand(0.3, fall(0.3, 0.003, 0.08), 1500.0 + 200 * v)), (0.0, 0.5, kit.stone(0.15, 1.6, 0.8))),
    fall_=lambda sec: mix((0.0, 1.0, sand(sec, fall(sec, 0.05, sec * 0.32), 1100.0)), (0.0, 0.6, kit.rubble(sec * 0.7, 14, 1.2))),
    step=lambda v: sand(0.3, fall(0.3, 0.005, 0.08), 800.0 + 100 * v))

haze = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.7, cry(sec, pitches, 640, 1300, 2400, shape, 0.1, 0.8, 0.2)), (0.0, 0.8, kit.choir(sec, (pitches[0][1] * 4, pitches[0][1] * 6), shape, 7.0)), (0.0, 0.5, wind(sec, 300, 900) * shape)),
    hit=lambda v: mix((0.0, 0.8, wind(0.5, 500, 2200 + 150 * v, 0.05)), (0.0, 0.6, kit.glimmer(0.5, 880.0 + 80 * v, 9, 1.6, 0.1))),
    warn=lambda sec: mix((0.0, 0.9, wind(sec, 250, 1900, sec * 0.9) * rise(sec, 1.2)), (0.0, 0.5, kit.choir(sec, (392, 523, 587), rise(sec, 1.8), 6.0))),
    chip=lambda v: mix((0.0, 0.9, wind(0.25, 700, 2400 + 100 * v, 0.03)), (0.0, 0.6, kit.glimmer(0.3, 1100.0, 5, 1.4, 0.07))),
    fall_=lambda sec: mix((0.0, 0.9, wind(sec, 1800, 500, 0.1)), (0.1, 0.7, kit.glimmer(sec, 784.0, 20, 1.1, 0.18)), (0.0, 0.5, kit.choir(sec, (523, 440, 349), fall(sec, 0.05, sec * 0.3), 5.0))),
    step=lambda v: wind(0.22, 400 + 60 * v, 900, 0.05) * fall(0.22, 0.01, 0.07))

wood = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, cry(sec, pitches, 340, 700, 1500, shape, 0.55, 0.35)), (0.0, 0.8, creak(sec, 80 + 8 * v, 220) * shape)),
    hit=lambda v: mix((0.0, 0.9, creak(0.3, 160, 420) * fall(0.3, 0.002, 0.08)), (0.0, 1.0, kit.stone(0.25, 0.8 + 0.08 * v, 1.2)), (0.0, 0.6, kit.air(0.2, 1500.0, 0.8) * fall(0.2, 0.002, 0.04))),
    warn=lambda sec: mix((0.0, 1.0, creak(sec, 60, 300) * rise(sec, 1.3)), (0.0, 0.4, wind(sec, 200, 700, sec * 0.9) * rise(sec, 1.6))),
    chip=lambda v: mix((0.0, 1.0, creak(0.3, 180 + 20 * v, 400) * fall(0.3, 0.002, 0.09)), (0.0, 0.6, kit.stone(0.2, 1.4))),
    fall_=lambda sec: mix((0.0, 1.0, creak(sec, 50, 250) * fall(sec, 0.02, sec * 0.4)), (0.3, 0.8, kit.stone(0.4, 0.6, 1.3)), (0.35, 0.6, kit.rubble(sec * 0.6, 16, 0.7))),
    step=lambda v: mix((0.0, 1.0, creak(0.3, 90 + 10 * v, 180) * fall(0.3, 0.01, 0.09)), (0.0, 0.7, kit.boom(0.3, 120, 55, 0.07))))

bug = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 1.0, chitter(sec, int(sec * 34), 0.9 + 0.1 * v) * shape), (0.0, 0.45, cry(sec, pitches, 900, 1900, 3200, shape, 0.85, 0.8, 0.1))),
    hit=lambda v: mix((0.0, 0.9, chitter(0.25, 14, 0.9 + 0.1 * v)), (0.0, 0.7, wet(0.25, 7, 1.4))),
    warn=lambda sec: mix((0.0, 1.0, chitter(sec, int(sec * 50), 1.0) * rise(sec, 1.4)), (0.0, 0.4, kit.air(sec, curve(sec, (0, 2000), (sec, 4200), log=True), 0.5) * rise(sec, 1.6))),
    chip=lambda v: mix((0.0, 1.0, chitter(0.2, 10, 1.3 + 0.1 * v)), (0.0, 0.6, kit.stone(0.15, 1.8, 1.0))),
    fall_=lambda sec: mix((0.0, 1.0, chitter(sec, 40, 0.8) * fall(sec, 0.02, sec * 0.35)), (0.05, 0.6, wet(sec * 0.6, 20, 0.9))),
    step=lambda v: chitter(0.18, 8, 1.2 + 0.08 * v))

armour = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 1.0, hollow(cry(sec, pitches, 360, 700, 1800, shape, 0.55, 0.4))), (0.0, 0.2, plates(sec, int(sec * 5), 0.8) * shape), (0.0, 0.25, souls(sec, (98, 123.5), shape, 0.5))),
    hit=lambda v: mix((0.0, 1.0, kit.clank(0.5, 520 + 70 * v, 0.09, 0.75, 1.2)), (0.0, 0.5, plates(0.3, 6))),
    warn=lambda sec: mix((0.0, 0.7, kit.scrape(sec, 700, 2600) * rise(sec, 2.0)), (0.0, 0.6, plates(sec, int(sec * 16), 0.9) * rise(sec, 1.0))),
    chip=lambda v: mix((0.0, 1.0, kit.clank(0.3, 640 + 100 * v, 0.05, 0.75, 1.2)), (0.0, 0.5, plates(0.2, 4, 1.2))),
    fall_=lambda sec: mix((0.0, 1.0, plates(sec, 30, 0.8)), (0.3, 0.8, kit.clank(0.8, 280, 0.12, 0.7)), (0.0, 0.4, souls(sec, (98, 146.8), fall(sec, 0.02, sec * 0.3), 0.6))),
    step=lambda v: mix((0.0, 1.0, kit.clank(0.25, 380 + 40 * v, 0.045, 0.65)), (0.0, 0.5, plates(0.15, 3, 1.1))))


def hollow(x):
    from boss_kit import inside
    return inside(x, (330, 610, 950, 1500), 0.55, 0.03)


void = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.9, cry(sec, pitches, 300, 640, 1500, shape, 0.6, 0.6)), (0.0, 0.7, cry(sec, tuple((t, p * 1.52) for t, p in pitches), 420, 880, 2100, shape, 0.5, 0.5, 0.2)), (0.0, 0.5, souls(sec, (98, 116.5, 146.8), shape, 0.6))),
    hit=lambda v: mix((0.0, 0.9, souls(0.5, (110, 164.8 + 6 * v), fall(0.5, 0.004, 0.12), 0.8)), (0.0, 0.7, kit.air(0.4, curve(0.4, (0, 2600), (0.4, 400), log=True), 0.8) * fall(0.4, 0.002, 0.09))),
    warn=lambda sec: mix((0.0, 0.9, souls(sec, (98, 116.5, 146.8), rise(sec, 1.8), 0.7)), (0.0, 0.4, wind(sec, 180, 800, sec * 0.9) * rise(sec, 1.4))),
    chip=lambda v: mix((0.0, 0.9, souls(0.3, (147 + 12 * v, 220), fall(0.3, 0.004, 0.09), 0.8)), (0.0, 0.5, kit.air(0.25, 1700.0, 0.8) * fall(0.25, 0.002, 0.04))),
    fall_=lambda sec: mix((0.0, 1.0, souls(sec, (196, 146.8, 98), fall(sec, 0.04, sec * 0.35), 0.8)), (0.1, 0.5, wind(sec, 1500, 300, 0.1))),
    step=lambda v: souls(0.35, (73 + 6 * v, 98), fall(0.35, 0.02, 0.09), 0.9))


# those of the three dungeons of the abyss: the iron of the gaol, the coloured glass of the cathedral, the shadows of the palace

iron = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 1.0, hollow(cry(sec, pitches, 300, 560, 1400, shape, 0.7, 0.45))), (0.0, 0.3, links(sec, int(sec * 9), 0.7 + 0.05 * v) * shape)),
    hit=lambda v: mix((0.0, 1.0, kit.clank(0.5, 360 + 50 * v, 0.07, 0.6, 1.3)), (0.02, 0.6, links(0.35, 9, 0.9))),
    warn=lambda sec: mix((0.0, 0.9, links(sec, int(sec * 26), 0.8) * rise(sec, 1.4)), (0.0, 0.5, kit.grind(sec, 0.6, 24) * rise(sec, 1.8))),
    chip=lambda v: mix((0.0, 1.0, kit.clank(0.3, 450 + 70 * v, 0.045, 0.6, 1.2)), (0.01, 0.5, links(0.2, 4, 1.1))),
    fall_=lambda sec: mix((0.0, 1.0, links(sec, 34, 0.75) * fall(sec, 0.02, sec * 0.4)), (0.3, 0.8, kit.clank(0.8, 190, 0.12, 0.55)), (0.35, 0.5, kit.stone(0.4, 0.7, 1.2))),
    step=lambda v: mix((0.0, 1.0, kit.clank(0.22, 260 + 30 * v, 0.04, 0.55)), (0.01, 0.6, links(0.2, 4, 0.8 + 0.05 * v))))

stained = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.7, cry(sec, pitches, 500, 900, 2400, shape, 0.2, 0.3, 0.4)), (0.0, 0.7, kit.choir(sec, (pitches[0][1] * 3, pitches[0][1] * 4), shape, 6.0)), (0.0, 0.2, chimes(sec, int(sec * 7), 1.0 + 0.06 * v) * shape)),
    hit=lambda v: mix((0.0, 0.9, kit.shatter(0.45, 14, 1.0 + 0.08 * v)), (0.0, 0.7, kit.bell(0.5, 660 + 70 * v, 0.12))),
    warn=lambda sec: mix((0.0, 0.8, kit.choir(sec, (294, 370, 440), rise(sec, 1.8), 7.0)), (0.0, 0.6, kit.glimmer(sec, 1175.0, int(sec * 30), 0.7, 0.07) * rise(sec, 1.2))),
    chip=lambda v: mix((0.0, 1.0, kit.shatter(0.25, 7, 1.3 + 0.1 * v)), (0.0, 0.5, kit.bell(0.3, 990 + 110 * v, 0.06))),
    fall_=lambda sec: mix((0.0, 1.0, kit.shatter(sec, 40, 0.85)), (0.15, 0.6, chimes(sec * 0.8, 16, 0.8)), (0.3, 0.5, kit.bell(sec * 0.7, 330.0, sec * 0.2))),
    step=lambda v: mix((0.0, 1.0, kit.stone(0.15, 1.5, 0.9)), (0.005, 0.5, chimes(0.2, 3, 1.2 + 0.08 * v))))

shadow = Stuff(
    voice=lambda sec, pitches, shape, v: mix((0.0, 0.8, cry(sec, pitches, 420, 1000, 2100, shape, 0.15, 0.7, 0.3)), (0.0, 0.5, bowed(sec, pitches[0][1] * 2.0, shape, 5.0 + 0.5 * v)), (0.0, 0.3, souls(sec, (103.8, 155.6), shape, 0.6))),
    hit=lambda v: mix((0.0, 0.9, silk(0.3, 1.0 + 0.1 * v)), (0.01, 0.6, kit.modes(0.4, [(311 + 30 * v, 0.09, 1.0), (466, 0.06, 0.6), (932, 0.03, 0.3)]))),
    warn=lambda sec: mix((0.0, 0.8, bowed(sec, 196.0, rise(sec, 1.8), 7.0)), (0.0, 0.5, silk(sec, 0.7) * rise(sec, 1.2)), (0.0, 0.4, wind(sec, 200, 900, sec * 0.9) * rise(sec, 1.4))),
    chip=lambda v: mix((0.0, 1.0, silk(0.22, 1.2 + 0.1 * v)), (0.0, 0.5, souls(0.25, (207.7 + 12 * v, 311.1), fall(0.25, 0.004, 0.07), 0.8))),
    fall_=lambda sec: mix((0.0, 1.0, bowed(sec, 207.7, fall(sec, 0.03, sec * 0.35), 4.0, 0.6)), (0.05, 0.8, silk(sec, 0.6) * fall(sec, 0.02, sec * 0.4)), (0.2, 0.4, souls(sec, (155.6, 103.8), fall(sec, 0.04, sec * 0.3), 0.8))),
    step=lambda v: silk(0.2, 0.8 + 0.1 * v) * fall(0.2, 0.01, 0.06))


# ------------------------------------------------------------------ the families

def family(name, ja, en, stuff, big=False, attack=True, pitch=1.0):
    """pitch: of the voice, 1 for a man-sized one. ticks of the warning: as long as the usual blow of its size takes."""
    n = "monster." + name + "."
    base = (62.0 if big else 112.0) * pitch
    ticks = 11 if big else 7
    heavy = 0.9 if big else 0.55

    @sound(n + "idle", "idle", 3, ja=ja + "がうなる", en=en + " murmurs")
    def idle(v):
        sec = 1.5 if big else 0.95
        f = base * (1 + 0.06 * v)
        return room(mix(stuff.voice(sec, ((0, f * 0.92), (sec * 0.4, f * 1.18), (sec, f * 0.86)), bump(sec, sec * 0.4, 0.75), v)), 0.3, 0.14)

    @sound(n + "hurt", "hurt", 3, ja=ja + "が傷つく", en=en + " is hurt")
    def hurt(v):
        sec = 0.5 if big else 0.34
        f = base * (1.5 + 0.08 * v)
        return room(mix((0.0, 1.0, stuff.chip(v)), (0.0, 0.7 if big else 0.6, stuff.voice(sec, ((0, f), (sec * 0.25, f * 1.2), (sec, f * 0.72)), bump(sec, sec * 0.18, 0.8), v))), 0.2, 0.1)

    @sound(n + "death", "death", 1, ja=ja + "が崩れ落ちる" if big else ja + "が倒れる", en=en + " falls")
    def death(v):
        sec = 1.8 if big else 1.0
        cut = sec * 0.7
        f = base * 1.4
        parts = [(0.0, 0.8, stuff.voice(cut, ((0, f), (cut * 0.2, f * 1.25), (cut, f * 0.5)), bump(cut, cut * 0.15, 0.9), v)), (0.05, 1.0, stuff.fall_(sec * 0.85))]
        if big:
            parts += [(0.45, 0.9, kit.boom(0.8, 130, 38, 0.22)), (0.5, 0.6, kit.rubble(1.1, 24, 0.8))]
        return room(mix(*parts), 0.45, 0.16)

    if attack:
        @sound(n + "attack.tell", "big_tell" if big else "tell", 1 if big else 2, ticks=ticks, ja=ja + "が身構える", en=en + " winds up")
        def tell(v):
            sec = ticks * T
            f = base * 0.9
            parts = [(0.0, 1.0, stuff.warn(sec)), (0.0, 0.45, stuff.voice(sec, ((0, f), (sec, f * 1.45)), rise(sec, 1.4), v))]
            if big:
                parts.append((0.0, 0.4, kit.grind(sec, 0.8, 26) * rise(sec, 1.4)))
            return mix(*parts)

        @sound(n + "attack.blow", -7.0 if big else -11.5, 3, ja=ja + "の一撃", en=en + " strikes")
        def blow_(v):
            parts = [(0.0, 0.5, snap()), (0.0, 0.9, kit.whoosh(0.3, 0.05, 260 + 30 * v, (560 if big else 800) + 60 * v, 0.6, 0.6)),
                     (0.035, 1.0, kit.blow(heavy)), (0.045, 0.85, stuff.hit(v))]
            if big:
                parts.append((0.05, 0.9, kit.boom(0.7, 120, 40, 0.18)))
            return room(mix(*parts), 0.3 if big else 0.2, 0.12)

    if big:
        @sound(n + "step", -15.0, 3, ja=ja + "の足音", en=en + " walks")
        def step(v):
            return room(mix((0.0, 1.0, kit.blow(0.6, 0.45)), (0.004, 0.55, stuff.step(v)), (0.02, 0.35, kit.boom(0.4, 100, 45, 0.1))), 0.2, 0.1)


family("crystal", "結晶の兵", "Crystal guard", crystal, pitch=1.3)
family("crystal_big", "結晶の巨兵", "Crystal giant", crystal, big=True, pitch=1.2)
family("flame", "熾火の兵", "Ember guard", fire)
family("flame_big", "熾火の巨獣", "Ember giant", fire, big=True, pitch=0.9)
family("water", "潮の眷属", "Tide kin", sea)
family("water_big", "潮の巨兵", "Tide giant", sea, big=True)
family("storm", "雷の兵", "Storm guard", bolt, pitch=1.1)
family("storm_big", "雷の巨兵", "Storm giant", bolt, big=True)
family("blood", "血晶の兵", "Blood guard", crimson, pitch=0.9)
family("blood_big", "血晶の巨兵", "Blood giant", crimson, big=True, attack=False, pitch=0.9)
family("machine", "機械兵", "Clockwork guard", clockwork)
family("machine_big", "機械の番人", "Clockwork warden", clockwork, big=True)
family("sand", "砂の亡者", "Sand dead", dune, pitch=0.85)
family("sand_big", "砂の処刑人", "Sand executioner", dune, big=True, pitch=0.9)
family("mist", "霧の者", "Mist one", haze, pitch=1.4)
family("plant_big", "森の巨人", "Forest giant", wood, big=True, pitch=1.0)
family("insect", "蟲", "Crawler", bug, pitch=1.5)
family("iron", "牢の番兵", "Gaol keeper", iron, pitch=0.8)
family("iron_big", "牢の大番", "Gaol giant", iron, big=True, pitch=0.8)
family("glass", "硝子の信徒", "One of the coloured glass", stained, pitch=1.2)
family("glass_big", "硝子の巨人", "Glass giant", stained, big=True, pitch=1.0)
family("shade", "影の者", "Shadow of the palace", shadow, pitch=1.1)
family("shade_big", "影の大物", "Great shadow", shadow, big=True, pitch=1.0)
family("armour", "深淵の兵", "Abyss soldier", armour, pitch=0.85)
family("armour_big", "深淵の騎士", "Abyss knight", armour, big=True, pitch=0.9)
family("abyss", "深淵の亡霊", "Abyss spirit", void, pitch=0.9)
