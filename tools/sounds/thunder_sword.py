"""雷晶の剣: a light blade, but where it strikes, lightning strikes: every blow is a clap of thunder, every technique a storm."""
from book import sound
from kit import *

NAME = "weapon.thunder_sword."


@sound(NAME + "swing", -15.0, 3, ticks=2, ja="雷晶の剣がうなる", en="Thunder sword swings")
def swing(v):
    x = heave(0.34, 0.10, 0.95 + 0.08 * v)
    n = len(x) / SR
    return mix((0.0, 1.0, x), (0.0, 0.42, pad(arc(0.3, 105, 0.35, 600, 2300), n) * bump(n, 0.11, 0.7)), (0.02, 0.3, air(n - 0.02, 190.0, 0.6) * bump(n - 0.02, 0.1, 0.7)))


@sound(NAME + "hit", -8.5, 3, ja="雷晶の剣が轟く", en="Thunder sword strikes")
def hit(v):
    return room(mix((0.0, 0.9, blow(0.42, 1.2)), (0.0, 1.0, thunder(0.75, 0.25)), (0.0, 0.22, metal(0.3, 980 + 110 * v, 0.07, 0.65)),
                    (0.03, 0.3, arc(0.35, 95, 0.4, 600, 2300) * fall(0.35, 0.01, 0.1))), 0.35, 0.14)


@sound(NAME + "chain", -7.0, 2, ja="雷が周りへ落ちる", en="Lightning leaps over")
def chain(v):
    return room(mix((0.0, 1.0, thunder(1.5, 0.55, 0.03)), (0.05, 0.35, arc(0.9, 90, 0.4, 500, 2200) * fall(0.9, 0.01, 0.25))), 0.5, 0.18)


@sound(NAME + "dash", -13.0, 1, ticks=3, ja="電光が集まる", en="Lightning gathers")
def dash(v):
    sec = 0.15
    return mix((0.0, 1.0, air(sec, curve(sec, (0, 220), (sec, 1500), log=True), 0.6) * rise(sec, 1.4)), (0.0, 0.7, arc(sec, 130, 0.2, 500, 2400) * rise(sec, 1.2)),
               (0.0, 0.5, grit(tone(sec, curve(sec, (0, 70), (sec, 240), log=True)), 2.0) * rise(sec, 1.4)))


@sound(NAME + "blink", -8.0, 2, ja="雷鳴とともに跳ぶ", en="Gone with a clap of thunder")
def blink(v):
    return room(mix((0.0, 1.0, thunder(0.9, 0.35)), (0.0, 0.5, heave(0.3, 0.03))), 0.4, 0.15)


@sound(NAME + "storm_cut", -10.5, 3, ja="稲妻の斬撃", en="A cut of lightning")
def storm_cut(v):
    # five of them within half a second: short, so that each is heard, and the last one falls into silence
    return mix((0.0, 0.8, heave(0.25, 0.03, 1.0 + 0.12 * v)), (0.02, 1.0, thunder(0.32, 0.1)), (0.02, 0.18, metal(0.2, 1300 + 160 * v, 0.05, 0.6)))


@sound(NAME + "storm_finish", -5.0, 1, ja="大雷が落ちる", en="A mighty thunderbolt strikes")
def storm_finish(v):
    return room(mix((0.0, 1.0, thunder(4.0, 1.0, 0.0)), (0.0, 0.6, blow(1.0, 1.3)), (0.05, 0.22, arc(1.6, 80, 0.45, 450, 2000) * fall(1.6, 0.02, 0.45))), 0.9, 0.2)


@sound(NAME + "surge_raise", -12.0, 1, ticks=6, ja="雷雲を呼ぶ", en="Calls the storm")
def surge_raise(v):
    sec = 0.3
    return mix((0.0, 1.0, air(sec, curve(sec, (0, 110), (sec, 900), log=True), 0.8) * rise(sec, 1.5)), (0.0, 0.6, arc(sec, 90, 0.25, 500, 2400) * rise(sec, 1.3)),
               (0.0, 0.7, grit(tone(sec, curve(sec, (0, 48), (sec, 130), log=True)), 2.5) * rise(sec, 1.4)))


@sound(NAME + "surge", -5.5, 1, ja="落雷を身にまとう", en="Struck by lightning, and wearing it")
def surge(v):
    hum = grit(choir(2.0, (55, 82, 110, 165), curve(2.0, (0, 0), (0.1, 1), (0.9, 0.6), (2.0, 0)), 14.0), 2.0)
    return room(mix((0.0, 1.0, thunder(2.8, 0.8)), (0.05, 0.3, hum), (0.1, 0.35, arc(1.8, 95, 0.4, 500, 2300) * fall(1.8, 0.05, 0.55))), 0.7, 0.18)
