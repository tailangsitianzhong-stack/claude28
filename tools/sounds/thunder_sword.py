"""雷晶の剣: a light blade, but where it strikes, lightning strikes. Whoever fights with it stands in the middle of a thunderstorm."""
from book import sound
from kit import *

NAME = "weapon.thunder_sword."


def slash(sec, low, high):
    """What is left of the blade itself: air, and no ringing."""
    return whoosh(sec, sec * 0.25, low, high, 0.7, 0.0, 0.1)


@sound(NAME + "swing", -15.0, 3, ticks=2, ja="雷晶の剣がうなる", en="Thunder sword swings")
def swing(v):
    x = heave(0.34, 0.10, 0.95 + 0.08 * v)
    n = len(x) / SR
    return mix((0.0, 1.0, x), (0.0, 0.3, crackle(n, 260.0) * bump(n, 0.11, 0.7)), (0.02, 0.35, air(n - 0.02, 170.0, 0.6) * bump(n - 0.02, 0.1, 0.7)))


@sound(NAME + "hit", -10.0, 3, ja="雷晶の剣が轟く", en="Thunder sword strikes", natural=True)
def hit(v):
    # the next blow comes before this one has faded: whoever keeps striking hears one long roll with a clap for every blow
    return mix((0.0, 0.3, slash(0.16, 400, 1500)), (0.0, 1.0, thunder(1.7, 24.0, 1.2, 1.1)))


@sound(NAME + "chain", -9.0, 2, ja="雷が周りへ落ちる", en="Lightning leaps over", natural=True)
def chain(v):
    return mix((0.0, 0.16, crackle(0.12, 300.0)), (0.03, 1.0, thunder(2.8, 28.0, 1.0, 1.0)), (0.11 + 0.03 * v, 0.6, thunder(1.6, 45.0, 1.1, 0.7)))


@sound(NAME + "dash", -14.0, 1, ticks=3, ja="電光が集まる", en="Lightning gathers")
def dash(v):
    sec = 0.15
    return mix((0.0, 1.0, air(sec, curve(sec, (0, 180), (sec, 900), log=True), 0.7) * rise(sec, 1.4)), (0.0, 0.5, crackle(sec, 420.0) * rise(sec, 1.2)))


@sound(NAME + "blink", -9.5, 2, ja="雷鳴とともに跳ぶ", en="Gone with a clap of thunder", natural=True)
def blink(v):
    return mix((0.0, 0.35, slash(0.22, 250, 1100)), (0.0, 1.0, thunder(1.9, 22.0, 1.15, 1.1)))


@sound(NAME + "storm_cut", -11.5, 3, ja="稲妻の斬撃", en="A cut of lightning", natural=True)
def storm_cut(v):
    # five of them within half a second, one front after the other, and their rolls add up until the last one
    return mix((0.0, 0.35, slash(0.14, 500, 1700 + 200 * v)), (0.0, 1.0, thunder(0.9, 20.0, 1.3, 1.3)))


@sound(NAME + "storm_finish", -8.0, 1, ja="大雷が落ちる", en="A mighty thunderbolt strikes", natural=True)
def storm_finish(v):
    x = mix((0.0, 1.0, thunder(6.0, 30.0, 0.75, 0.9)), (0.16, 0.6, thunder(4.5, 40.0, 0.85, 0.8)), (0.55, 0.5, thunder(4.0, 70.0, 0.9, 0.5)))
    return mix((0.0, 0.9, shock()), (0.0, 1.0, unit(heaving(x * np.exp(-np.arange(len(x)) / SR / 2.4), 0.8, 0.42))))


@sound(NAME + "surge_raise", -13.0, 1, ticks=6, ja="雷雲を呼ぶ", en="Calls the storm", natural=True)
def surge_raise(v):
    sec = 0.3
    return mix((0.0, 1.0, air(sec, curve(sec, (0, 90), (sec, 420), log=True), 0.9) * rise(sec, 1.5)), (0.0, 0.45, crackle(sec, 380.0) * rise(sec, 1.3)))


@sound(NAME + "surge", -8.5, 1, ja="落雷を身にまとう", en="Struck by lightning, and wearing it", natural=True)
def surge(v):
    return mix((0.0, 1.0, thunder(4.5, 24.0, 0.85, 1.1)), (0.13, 0.5, thunder(3.0, 40.0, 0.9, 1.0)), (0.3, 0.14, crackle(2.2, 120.0) * fall(2.2, 0.2, 0.7)))
