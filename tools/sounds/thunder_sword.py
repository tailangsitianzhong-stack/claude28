"""雷晶の剣: a light, fast blade with a current in it."""
from book import sound
from kit import *


@sound("weapon.thunder_sword.swing", "swing", 3, ja="雷晶の剣を振る音", en="Thunder sword swings")
def swing(v):
    # quick and thin; the current is only just heard behind the blade
    x = whoosh(0.26, 0.07, 300 + 35 * v, 820 + 90 * v, 0.6, 0.25)
    edge = metal(0.26, 1650 + 90 * v, 0.07, 0.6) * bump(0.26, 0.08) * 0.10
    return mix(x, edge, (0.03, 0.30, arc(0.16, 120, 0.4) * fall(0.16, 0.02, 0.05)))


@sound("weapon.thunder_sword.hit", "hit", 3, ja="雷晶の剣が斬る音", en="Thunder sword cuts")
def hit(v):
    return room(mix((0.0, 0.9, click(0.004, 700, 5200)),
                    (0.0, 0.9, whoosh(0.12, 0.012, 2600, 900, 0.7)),
                    (0.0, 0.9, air(0.16, 430.0 + 50 * v, 0.6) * fall(0.16, 0.002, 0.035)),
                    (0.0, 0.45, thump(0.2, 230 + 15 * v, 95, 0.045)),
                    (0.0, 0.30, metal(0.3, 1180 + 130 * v, 0.08, 0.65)),
                    (0.012, 0.45, arc(0.18, 130, 0.35) * fall(0.18, 0.002, 0.045))), 0.18, 0.10)


@sound("weapon.thunder_sword.chain", "skill", 2, ja="電撃が飛び移る音", en="Lightning leaps over")
def chain(v):
    return room(mix((0.0, 1.0, crack(0.25, 3, 0.05, 0.75)), (0.02, 0.9, arc(0.5, 105, 0.35, 600, 2400) * fall(0.5, 0.004, 0.14)),
                    (0.0, 0.5, thump(0.25, 160, 60, 0.07)), (0.05, 0.3, scatter(0.5, 18, lambda p: spark()))), 0.3, 0.12)


@sound("weapon.thunder_sword.dash", "tell", 1, ticks=3, ja="電光が集まる音", en="Lightning gathers")
def dash(v):
    # three ticks until it is gone: drawn in, higher and higher
    sec = 0.17
    return mix(air(sec, curve(sec, (0, 500), (sec, 3000), log=True), 0.5) * rise(sec, 1.6),
               arc(sec, 160, 0.25) * 0.7 * rise(sec, 1.2), tone(sec, curve(sec, (0, 260), (sec, 900), log=True)) * 0.25 * rise(sec, 1.5))


@sound("weapon.thunder_sword.blink", "skill", 2, ja="電光になって跳ぶ音", en="Flashes away")
def blink(v):
    # the clap of air where somebody was, and the crackle he leaves behind
    return room(mix((0.0, 1.0, crack(0.2, 2, 0.02, 0.8)), (0.0, 0.6, whoosh(0.22, 0.02, 2200, 500, 0.7)), (0.0, 0.5, thump(0.2, 260, 110, 0.05)),
                    (0.03, 0.5, arc(0.3, 140, 0.45) * fall(0.3, 0.005, 0.09))), 0.25, 0.12)


@sound("weapon.thunder_sword.storm_cut", "swing", 3, ja="見えない斬撃の音", en="An unseen cut")
def storm_cut(v):
    # many of these in a row: short, and each a little different
    return mix(whoosh(0.2, 0.035, 480 + 70 * v, 1300 + 150 * v, 0.5), (0.02, 0.20, metal(0.18, 1500 + 180 * v, 0.05, 0.6)),
               (0.02, 0.45, arc(0.13, 150, 0.35) * fall(0.13, 0.003, 0.04)))


@sound("weapon.thunder_sword.storm_finish", "big", 1, ja="紫電が落ちる音", en="Violet lightning strikes")
def storm_finish(v):
    return room(mix((0.0, 1.4, crack(0.5, 7, 0.13, 0.7)), (0.0, 0.7, thump(0.6, 160, 48, 0.17)), (0.04, 0.45, rumble(1.7, 85, 9)),
                    (0.05, 0.5, arc(0.9, 90, 0.5) * fall(0.9, 0.01, 0.25)),
                    (0.55, 0.16, metal(0.7, 1560, 0.35, 0.72))), 0.5, 0.16)  # and the blade goes quiet


@sound("weapon.thunder_sword.surge_raise", "tell", 1, ticks=6, ja="雷を呼ぶ音", en="Calls the lightning")
def surge_raise(v):
    sec = 0.32
    return mix(whoosh(sec, 0.22, 300, 1300, 0.6), arc(sec, 100, 0.3) * 0.8 * rise(sec, 1.5),
               tone(sec, curve(sec, (0, 110), (sec, 330), log=True), "saw") * 0.12 * rise(sec, 1.5))


@sound("weapon.thunder_sword.surge", "big", 1, ja="雷光を身にまとう音", en="Wrapped in lightning")
def surge(v):
    hum = choir(1.2, (110, 220, 331, 440), curve(1.2, (0, 0), (0.05, 1), (0.4, 0.7), (1.2, 0)), 14.0)
    return room(mix((0.0, 1.1, crack(0.45, 6, 0.10, 0.75)), (0.0, 0.7, thump(0.45, 180, 60, 0.12)), (0.03, 0.55, hum),
                    (0.05, 0.6, arc(1.1, 100, 0.4) * fall(1.1, 0.02, 0.35)), (0.05, 0.4, rumble(1.0, 85, 11))), 0.4, 0.14)
