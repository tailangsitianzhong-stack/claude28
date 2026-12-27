"""深淵の王, 試練の王 and 霧幻の主: black fire, sand and gold, mist and a lantern. And the floor of the rooms, which obeys the bosses."""
from boss_kit import *

# ================================================================== 深淵の王: the last of them; three voices speak as one

abyss = Of("abyss_king")
DARK = (55.0, 65.4, 82.4, 110.0)  # a chord that does not come to rest


def abyss_voice(sec, *pitches, shape, rough=0.6):
    parts = []
    for ratio, loud, v in ((1.0, 1.0, 1.0), (0.667, 0.8, 0.85), (1.5, 0.45, 1.25)):
        parts.append((rnd(0, 0.012), loud, pad(throat_of(sec, [(t, p * ratio) for t, p in pitches], ((((0, 280 * v), (sec * 0.35, 560 * v), (sec, 260 * v)), 0.4, 1.0), (((0, 760 * v), (sec * 0.35, 1080 * v), (sec, 700 * v)), 0.4, 0.7), (((0, 2400), (sec, 2000)), 0.4, 0.25)), shape, rough, 0.4), sec)))
    return mix((0.0, 1.0, unit(pad(mix(*parts), sec))), (0.0, 0.35, souls(sec, DARK, shape, 0.6)))


def black_fire(sec, shape):
    """Fire that is cold: it roars deeper, and voices are in it."""
    return mix((0.0, 1.0, flame(sec, 130, 760, 70.0, 16.0) * shape), (0.0, 0.5, souls(sec, (82.4, 110, 130.8), shape, 0.9)))


def abyss_gather(sec, power=1.8):
    return mix((0.0, 1.0, gathering(sec, 60, 480)), (0.0, 0.7, black_fire(sec, rise(sec, power))))


@abyss.tell("slash", 16, "深淵の王の剣が燃える", "The king's sword burns")
def abyss_slash_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, abyss_gather(sec)), (0.0, 0.5, kit.scrape(sec, 650, 2300, 45) * rise(sec, 2.4)), (0.3, 0.4, abyss_voice(0.5, (0, 62), (0.5, 88), shape=rise(0.5, 1.0))))


@abyss.blow("slash", 2, "深淵の剣が薙ぎ払う", "The king's sword sweeps", -4.2)
def abyss_slash_blow(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.05, 0.92 + 0.06 * v)), (0.04, 1.0, blow(0.95, 1.4)), (0.045, 0.45, shing(1.2, 1800 + 150 * v, 9000, 0.26)), (0.04, 0.7, black_fire(1.1, fall(1.1, 0.02, 0.28)))), 0.6, 0.2)


@abyss.tell("slam", 22, "深淵の王が剣を掲げる", "The king lifts his sword")
def abyss_slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, abyss_gather(sec, 2.2)), (0.0, 0.5, kit.rumble(sec, 75, 6, sec * 0.9)), (0.35, 0.7, abyss_voice(0.75, (0, 58), (0.75, 108), shape=rise(0.75, 1.2))))


@abyss.blow("slam", 2, "剣が深淵を割る", "The sword splits the abyss", -3.4)
def abyss_slam_blow(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.6)), (0.01, 1.0, boom(2.0, 108, 28, 0.48, 3.0)), (0.0, 0.5, shing(1.2, 1700 + 120 * v, 9000, 0.24)), (0.0, 0.6, stone(0.5, 0.45, 1.5)), (0.02, 0.7, black_fire(1.5, fall(1.5, 0.01, 0.4))), (0.03, 0.5, rubble(1.5, 34, 0.75))), 0.8, 0.22)


@abyss.other("cracks", -6.5, 1, "深淵の結晶が走る", "Crystals of the abyss race outwards")
def abyss_cracks(v):
    # seven ticks from the sword to the ends
    run = mix(*[(i * 0.05, 1.0 - 0.07 * i, mix((0.0, 1.0, blow(0.35, 1.3)), (0.0, 0.8, shatter(0.4, 8, 0.7 + 0.05 * i)))) for i in range(7)])
    return room(mix((0.0, 1.0, run), (0.0, 0.6, black_fire(0.8, bump(0.8, 0.25, 0.7)))), 0.5, 0.17)


@abyss.tell("summon", 22, "深淵の王が兵を呼ぶ", "The king calls his soldiers")
def abyss_call_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, abyss_voice(sec, (0, 66), (0.4, 82), (0.7, 73), (sec, 98), shape=rise(sec, 0.8), rough=0.4)), (0.0, 0.8, souls(sec, DARK, rise(sec, 1.6), 0.8)))


@abyss.blow("summon", 1, "深淵の兵が立ち上がる", "Soldiers of the abyss rise", -5.5)
def abyss_call_blow(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.2)), (0.0, 1.0, black_fire(1.6, fall(1.6, 0.02, 0.45))), (0.0, 0.6, boom(1.2, 120, 38, 0.3)), (0.03, 0.4, rubble(0.9, 16, 0.8))), 0.7, 0.22)


@abyss.tell("flurry", 18, "深淵の王が踏み込む", "The king steps in")
def abyss_flurry_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, abyss_gather(sec, 1.5)), (0.0, 0.6, shing(sec, 2300, 9500, 0.9) * rise(sec, 1.8)), (0.3, 0.5, abyss_voice(0.6, (0, 70), (0.6, 100), shape=rise(0.6, 1.0))))


@abyss.blow("flurry", 2, "深淵の連撃", "The king cuts", -5.5)
def abyss_flurry_blow(v):
    return room(mix((0.0, 1.0, heave(0.7, 0.04, 1.0 + 0.1 * v)), (0.03, 1.0, blow(0.65, 1.4)), (0.03, 0.4, shing(0.8, 2200 + 200 * v, 9800, 0.18)), (0.03, 0.5, black_fire(0.6, fall(0.6, 0.01, 0.15)))), 0.4, 0.16)


@abyss.other("flurry.last", -4.0, 1, "とどめの大振り", "The last, widest cut")
def abyss_flurry_last(v):
    return room(mix((0.0, 1.0, heave(1.0, 0.04, 1.0)), (0.03, 1.0, blow(1.0, 1.6)), (0.03, 0.5, shing(1.3, 1700, 9000, 0.28)), (0.03, 0.8, black_fire(1.2, fall(1.2, 0.02, 0.32))), (0.04, 0.5, boom(1.4, 115, 34, 0.32, 3.0))), 0.6, 0.2)


@abyss.tell("wave", 24, "深淵の心臓が脈を溜める", "The heart of the abyss draws in")
def abyss_wave_tell(v):
    sec = 24 * T
    beats = mix(*[(at, g, heartbeat(p)) for at, g, p in ((0.0, 0.6, 0.95), (0.42, 0.8, 1.05), (0.76, 1.0, 1.15))])
    return mix((0.0, 1.0, pad(beats, sec)), (0.0, 1.0, abyss_gather(sec, 2.0)), (0.0, 0.5, souls(sec, (110, 130.8, 164.8), rise(sec, 2.0), 0.6)))


@abyss.blow("wave", 1, "蒼い波動が広がる", "A blue wave spreads", -4.2)
def abyss_wave_blow(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.4)), (0.01, 0.9, boom(1.8, 115, 30, 0.42, 3.0)), (0.0, 0.9, black_fire(1.7, bump(1.7, 0.2, 0.9))), (0.02, 0.6, whoosh(1.0, 0.18, 260, 1700, 0.8, 0.8))), 0.8, 0.22)


@abyss.other("ring", -7.0, 1, "次の波動が続く", "Another wave follows")
def abyss_ring(v):
    return room(mix((0.0, 1.0, blow(0.6, 1.2)), (0.0, 1.0, black_fire(1.2, bump(1.2, 0.15, 0.9))), (0.02, 0.6, whoosh(0.9, 0.16, 280, 1600, 0.8, 0.6))), 0.6, 0.2)


@abyss.tell("cast", 26, "深淵の王が呪文を唱える", "The king speaks a spell")
def abyss_cast_tell(v):
    sec = 26 * T
    words = mix(*[(at, g, abyss_voice(0.36, (0, p), (0.36, p * 0.9), shape=bump(0.36, 0.09, 0.8), rough=0.4)) for at, g, p in ((0.0, 0.6, 74), (0.27, 0.7, 88), (0.52, 0.85, 74), (0.78, 1.0, 98))])
    return mix((0.0, 1.0, pad(words, sec) * np.minimum(1, (sec - clock(sec)) / 0.05)), (0.0, 0.9, abyss_gather(sec, 2.0)))


@abyss.blow("cast", 1, "蒼い炎の柱が立つ", "Pillars of blue fire rise", -4.5)
def abyss_cast_blow(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.4)), (0.0, 1.0, black_fire(1.6, fall(1.6, 0.03, 0.45))), (0.06, 0.6, blow(0.6, 1.1)), (0.13, 0.5, blow(0.6, 1.1)), (0.0, 0.6, whoosh(0.7, 0.12, 300, 2200, 0.8, 0.6))), 0.7, 0.2)


@abyss.voice("idle", "idle", 3, "深淵の王がささやく", "The king whispers")
def abyss_idle(v):
    sec = 1.9
    return room(mix((0.0, 1.0, abyss_voice(sec, (0, 54 + 3 * v), (0.7, 62 + 4 * v), (sec, 46), shape=bump(sec, 0.6, 0.8), rough=0.45))), 0.7, 0.28)


@abyss.voice("hurt", "hurt", 3, "深淵の王がよろめく", "The king flinches")
def abyss_hurt(v):
    return room(mix((0.0, 0.9, kit.clank(0.4, 380 + 50 * v, 0.07, 0.74, 1.1)), (0.0, 0.5, snap()), (0.0, 1.0, abyss_voice(0.5, (0, 104 + 9 * v), (0.1, 124), (0.5, 70), shape=bump(0.5, 0.09, 0.8)))), 0.3, 0.16)


@abyss.voice("death", "roar", 1, "深淵の王が叫ぶ", "The king cries out")
def abyss_death(v):
    sec = 2.4
    return room(mix((0.0, 1.0, abyss_voice(sec, (0, 96), (0.3, 138), (1.1, 92), (sec, 34), shape=swell(sec, 0.14, 1.1), rough=0.7)), (0.0, 0.5, kit.clank(0.8, 250, 0.14))), 0.9, 0.25)


@abyss.other("step", -12.0, 3, "深淵の王の足音", "The king walks")
def abyss_step(v):
    return room(mix((0.0, 1.0, tramp(1.15, kit.clank(0.3, 340 + 30 * v, 0.05, 0.72), v, 0.5)), (0.02, 0.3, black_fire(0.4, fall(0.4, 0.02, 0.1)))), 0.32, 0.13)


@abyss.other("rise", -8.5, 1, "深淵から王が現れる", "A king rises from the abyss")
def abyss_rise(v):
    sec = 44 * T
    return room(mix((0.0, 0.8, kit.grind(sec, 0.7, 22) * curve(sec, (0, 0), (0.4, 0.7), (1.6, 1), (sec, 0.2))), (0.2, 0.8, rubble(sec - 0.2, 44, 0.75)), (0.0, 1.0, black_fire(sec, rise(sec, 1.0))), (0.0, 0.7, souls(sec, DARK, rise(sec, 1.2), 0.4))), 0.6, 0.2)


@abyss.other("beat", -8.0, 1, "深淵の心臓が打つ", "The heart of the abyss beats")
def abyss_beat(v):
    return room(mix((0.0, 1.0, heartbeat(0.9)), (0.0, 0.3, souls(0.6, DARK, fall(0.6, 0.02, 0.2)))), 0.6, 0.22)


@abyss.other("crown", -5.5, 1, "王冠に蒼い炎がともる", "Blue fire crowns him")
def abyss_crown(v):
    return room(mix((0.0, 1.0, blow(0.7, 1.1)), (0.0, 1.0, black_fire(1.9, fall(1.9, 0.05, 0.6))), (0.0, 0.7, souls(1.9, (110, 164.8, 220), fall(1.9, 0.08, 0.6), 0.4)), (0.0, 0.5, boom(1.2, 125, 40, 0.28))), 0.8, 0.24)


@abyss.voice("roar", "roar", 1, "深淵の王が吠える", "The king roars")
def abyss_roar(v):
    sec = 2.5
    return room(mix((0.0, 1.0, drive(abyss_voice(sec, (0, 62), (0.35, 112), (1.6, 98), (sec, 46), shape=swell(sec, 0.32, 1.7)), 1.8))), 1.0, 0.25)


@abyss.other("kneel", -6.0, 1, "深淵の王が剣にすがる", "The king leans on his sword")
def abyss_kneel(v):
    return room(mix((0.0, 1.0, blow(0.95, 1.2)), (0.0, 0.6, shing(1.4, 1700, 9000, 0.3)), (0.1, 0.6, kit.clank(0.6, 300, 0.1)), (0.02, 0.4, rubble(0.8, 14, 0.8))), 0.55, 0.18)


@abyss.other("fade", -9.0, 1, "王冠の炎が消える", "The crown goes out")
def abyss_fade(v):
    sec = 1.0  # out after eighteen ticks
    return room(mix((0.0, 0.8, black_fire(sec, curve(sec, (0, 0.2), (0.4, 0.8), (0.9, 1), (sec, 0)))), (0.9, 1.0, kit.steam(0.8, 0.02, 900, 3600)), (0.9, 0.8, blow(0.6, 0.7)), (0.9, 0.7, souls(1.4, (110, 82.4, 65.4), fall(1.4, 0.03, 0.4), 0.7))), 0.8, 0.24)


@abyss.other("soul", -10.0, 2, "囚われた魂が抜けていく", "A captive soul escapes")
def abyss_soul(v):
    sec = 1.5
    shape = bump(sec, 0.35, 0.9)
    return room(mix((0.0, 1.0, unit(air(sec, curve(sec, (0, 420 + 80 * v), (sec, 1900 + 200 * v), log=True), 0.35) * shape)), (0.0, 0.7, souls(sec, (146.8 * (1 + 0.125 * v), 220), shape, 0.8))), 0.8, 0.28)


# ================================================================== 試練の王: a dry whisper out of a golden mask; sand does what he says

pharaoh = Of("trial_pharaoh")


def gong(sec, pitch=138.0):
    """Beaten gold: it swells after the blow, and hundreds of tones lie so close together that they shimmer."""
    t = clock(sec)
    x = np.zeros(len(t))
    for _ in range(70):
        f = pitch * rnd(1.0, 5.5) ** 1.4
        late = min(0.16, 0.02 * f / pitch)
        x += rnd(0.3, 1.0) / (f / pitch) ** 0.4 * np.sin(2 * np.pi * (f * t + rnd())) * (1 - np.exp(-t / late)) * np.exp(-t / (sec * 0.32 / (f / pitch) ** 0.35))
    return mix((0.0, 1.0, unit(x)), (0.0, 0.5, unit(modes(sec, [(pitch, sec * 0.35, 1.0), (pitch * 1.48, sec * 0.25, 0.6)]))), (0.0, 0.25, snap()))


def gold(sec, many, pitch=1.0):
    """Jewellery and coins."""
    return kit.clutter(sec, many, lambda p: unit(modes(0.1, [(rnd(2800, 5200) * pitch * r, 0.016 / r ** 0.5, g) for r, g in ((1.0, 1.0), (1.31, 0.8), (1.74, 0.6))])), 1.1, 5200.0)


def pharaoh_voice(sec, *pitches, shape, rough=0.3):
    """Nasal, as through a mask, and dry as sand."""
    x = throat_of(sec, pitches, ((((0, 460), (sec * 0.3, 600), (sec, 440)), 0.25, 1.0), (((0, 1150), (sec * 0.3, 1300), (sec, 1100)), 0.22, 0.9), (((0, 2500), (sec, 2400)), 0.3, 0.45)), shape, rough, 0.5, 0.3)
    return mix((0.0, 1.0, inside(x, (640, 1180, 2050), 0.4, 0.02)), (0.0, 0.5, sand(sec, shape, 500.0)))


@pharaoh.tell("slash", 13, "試練の王が双刃を引く", "Pharaoh draws back his blades")
def pharaoh_slash_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, sand(sec, rise(sec, 1.4))), (0.0, 0.7, kit.scrape(sec, 1300, 3900) * rise(sec, 2.2)), (0.0, 0.5, gold(sec, 6)))


@pharaoh.blow("slash", 2, "砂の刃が薙ぎ払う", "A blade of sand sweeps", -5.0)
def pharaoh_slash_blow(v):
    return room(mix((0.0, 1.0, heave(0.7, 0.05, 1.05 + 0.08 * v)), (0.04, 0.9, blow(0.6, 1.3)), (0.04, 0.5, shing(0.9, 2500 + 200 * v, 10500, 0.18)), (0.03, 0.7, sand(0.8, fall(0.8, 0.02, 0.2)))), 0.4, 0.16)


@pharaoh.tell("slam", 20, "砂が渦を巻いて集まる", "Sand gathers")
def pharaoh_slam_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, sand(sec, rise(sec, 1.6), 1300.0)), (0.0, 0.7, gathering(sec, 90, 520)), (0.35, 0.6, pharaoh_voice(0.65, (0, 98), (0.65, 156), shape=rise(0.65, 1.2))), (0.0, 0.3, gold(sec, 7)))


@pharaoh.blow("slam", 2, "砂の波が広がる", "A wave of sand runs out", -4.0)
def pharaoh_slam_blow(v):
    return room(mix((0.0, 1.0, blow(0.95, 1.5)), (0.01, 0.8, boom(1.5, 118, 33, 0.36, 3.0)), (0.0, 0.5, stone(0.4, 0.6 + 0.1 * v, 1.4)), (0.02, 0.9, sand(1.4, bump(1.4, 0.16, 1.0), 1500.0)), (0.03, 0.4, rubble(0.9, 18, 0.9))), 0.55, 0.18)


@pharaoh.tell("summon", 22, "試練の王が呪文を唱える", "Pharaoh chants")
def pharaoh_call_tell(v):
    sec = 22 * T
    chant = pharaoh_voice(sec, (0, 104), (0.3, 104), (0.36, 124), (0.68, 124), (0.75, 139), (sec, 156), shape=rise(sec, 0.6))
    return mix((0.0, 1.0, chant), (0.0, 0.5, choir(sec, (208, 247, 311, 415), rise(sec, 1.8), 8.0)), (0.0, 0.5, gold(sec, 10) * rise(sec, 1.0)))


@pharaoh.blow("summon", 1, "墓の兵が砂から立ち上がる", "Guards of the tomb rise from the sand", -6.0)
def pharaoh_call_blow(v):
    return room(mix((0.0, 0.9, blow(0.7, 1.1)), (0.0, 0.8, gong(1.8, 196)), (0.0, 0.9, sand(1.3, bump(1.3, 0.2, 0.9), 1300.0))), 0.6, 0.2)


@pharaoh.tell("sandstorm", 22, "砂嵐が唸りはじめる", "A sandstorm howls")
def pharaoh_storm_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, wind(sec, 240, 1100, sec * 0.97) * rise(sec, 0.6)), (0.0, 1.0, sand(sec, rise(sec, 1.8), 1600.0)), (0.3, 0.4, pharaoh_voice(0.8, (0, 92), (0.8, 146), shape=rise(0.8, 1.2))))


@pharaoh.blow("sandstorm", 1, "砂嵐が吹き荒れる", "The sandstorm breaks loose", -4.5)
def pharaoh_storm_blow(v):
    sec = 1.4  # twelve ticks to the far end
    shape = curve(sec, (0, 1), (0.6, 0.9), (sec, 0))
    howl = air(sec, 700 * 2 ** wander(sec, 5.0, -0.5, 0.7), 0.3)
    return room(mix((0.0, 0.8, blow(0.6, 1.1)), (0.0, 0.9, howl * shape), (0.0, 1.0, sand(sec, shape, 2200.0)), (0.0, 0.7, air(sec, 1900 * 2 ** wander(sec, 8.0, -0.4, 0.4), 0.9) * shape), (0.0, 0.4, air(sec, 170.0, 0.6) * shape)), 0.5, 0.16)


@pharaoh.tell("sunfall", 32, "太陽が呼び落とされる", "He calls down the sun")
def pharaoh_sun_tell(v):
    sec = 32 * T
    chord = choir(sec, (220, 277, 330, 440, 554, 659), rise(sec, 1.8), 7.0)
    return mix((0.0, 1.0, chord), (0.0, 0.5, unit(glimmer(sec, 1108, 26, 0.6)) * rise(sec, 1.0)), (0.0, 0.7, gathering(sec, 120, 900)), (0.1, 0.4, pharaoh_voice(1.4, (0, 110), (0.7, 139), (1.4, 165), shape=rise(1.4, 0.8))))


@pharaoh.blow("sunfall", 2, "光の柱が降りそそぐ", "Pillars of light come down", -4.5)
def pharaoh_sun_blow(v):
    return room(mix((0.0, 1.0, blow(0.85, 1.6)), (0.0, 0.8, slice_(0.7, 11000, 2600, 0.12)), (0.0, 0.8, gong(1.8, 247 + 30 * v)), (0.0, 0.6, flame(1.0, 260, 1600, 130.0) * fall(1.0, 0.005, 0.2)), (0.01, 0.6, boom(1.3, 125, 38, 0.3)), (0.05, 0.3, glimmer(1.3, 1108, 18))), 0.6, 0.2)


@pharaoh.other("pose.tell", -9.0, 1, "試練の王が杖を構える", "Pharaoh takes his stance")
def pharaoh_pose(v):
    return room(mix((0.0, 0.8, sand(0.9, bump(0.9, 0.4, 0.8))), (0.0, 0.5, gold(0.8, 9)), (0.7, 1.0, blow(0.5, 1.0)), (0.7, 0.9, gong(1.6, 220))), 0.5, 0.18)


@pharaoh.other("stagger.tell", -7.0, 1, "試練の王が膝をつく", "Pharaoh falls to his knees")
def pharaoh_stagger(v):
    return room(mix((0.0, 1.0, blow(0.85, 1.1)), (0.0, 0.5, stone(0.4, 0.8)), (0.05, 0.6, gold(0.9, 16)), (0.0, 0.8, pharaoh_voice(0.8, (0, 170), (0.8, 84), shape=bump(0.8, 0.12, 0.8))), (0.1, 0.7, sand(1.1, fall(1.1, 0.05, 0.35)))), 0.45, 0.16)


@pharaoh.voice("idle", "idle", 3, "試練の王がつぶやく", "Pharaoh murmurs")
def pharaoh_idle(v):
    words = mix(*[(i * 0.24, rnd(0.7, 1.0), pharaoh_voice(0.3, (0, p), (0.3, p * 0.92), shape=bump(0.3, 0.09, 0.8))) for i, p in enumerate(((104, 110, 98, 92), (98, 124, 110, 104), (92, 98, 124, 98))[v])])
    return room(mix((0.0, 1.0, words), (0.0, 0.35, sand(1.4, bump(1.4, 0.7, 0.8), 300.0))), 0.6, 0.24)


@pharaoh.voice("hurt", "hurt", 3, "試練の王の仮面が軋む", "Pharaoh's mask creaks")
def pharaoh_hurt(v):
    return room(mix((0.0, 0.8, kit.stone(0.25, 1.1 + 0.1 * v, 1.2)), (0.0, 0.5, snap()), (0.0, 1.0, pharaoh_voice(0.42, (0, 180 + 14 * v), (0.09, 208), (0.42, 128), shape=bump(0.42, 0.08, 0.8), rough=0.5)), (0.01, 0.4, gold(0.3, 4))), 0.28, 0.14)


@pharaoh.voice("death", "roar", 1, "試練の王が叫ぶ", "Pharaoh cries out")
def pharaoh_death(v):
    sec = 2.0
    return room(mix((0.0, 1.0, pharaoh_voice(sec, (0, 156), (0.25, 220), (0.9, 147), (sec, 55), shape=swell(sec, 0.12, 0.9), rough=0.5)), (0.3, 0.6, sand(1.6, bump(1.6, 0.8, 0.8)))), 0.8, 0.22)


@pharaoh.other("step", -13.0, 3, "試練の王の足音", "Pharaoh walks")
def pharaoh_step(v):
    return room(mix((0.0, 1.0, tramp(0.85, gold(0.25, 3), v, 0.3, 3)), (0.01, 0.6, sand(0.35, fall(0.35, 0.01, 0.08)))), 0.25, 0.1)


@pharaoh.other("emerge", -8.5, 1, "砂の中から何かが現れる", "Something comes out of the sand")
def pharaoh_emerge(v):
    sec = 36 * T
    return room(mix((0.0, 1.0, sand(sec, curve(sec, (0, 0), (0.3, 0.6), (1.5, 1), (sec, 0.3)), 1700.0)), (0.0, 0.7, wind(sec, 160, 520, sec * 0.9)), (0.0, 0.6, kit.grind(sec, 0.8, 24) * rise(sec, 0.8)), (0.2, 0.3, gold(sec - 0.2, 10))), 0.5, 0.17)


@pharaoh.other("stand", -5.5, 1, "試練の王が立ち上がる", "Pharaoh stands up")
def pharaoh_stand(v):
    return room(mix((0.0, 1.0, blow(0.95, 1.2)), (0.01, 0.8, boom(1.3, 115, 34, 0.32, 3.0)), (0.0, 0.9, sand(1.4, fall(1.4, 0.03, 0.4), 1500.0)), (0.0, 0.5, stone(0.4, 0.6, 1.3)), (0.03, 0.4, rubble(1.0, 18, 0.8))), 0.6, 0.18)


@pharaoh.other("wings", -6.5, 1, "黄金の翼が広がる", "Golden wings unfold")
def pharaoh_wings(v):
    return room(mix((0.0, 1.0, whoosh(0.8, 0.22, 200, 1100, 0.8, 1.0)), (0.18, 0.7, blow(0.5, 0.9)), (0.05, 0.7, shing(1.3, 2700, 10500, 0.3) * np.minimum(1, clock(1.3) / 0.12)), (0.1, 0.6, gold(1.0, 18)), (0.5, 0.6, whoosh(0.7, 0.2, 180, 800, 0.8, 1.0))), 0.6, 0.18)


@pharaoh.other("gong", -5.5, 1, "黄金の銅鑼が鳴る", "A golden gong sounds")
def pharaoh_gong(v):
    return room(mix((0.0, 1.0, gong(3.4, 110)), (0.0, 0.7, blow(0.7, 1.0)), (0.0, 0.3, glimmer(1.6, 880, 14))), 0.9, 0.22)


@pharaoh.voice("roar", "roar", 1, "試練の王が吠える", "Pharaoh roars")
def pharaoh_roar(v):
    sec = 1.9
    return room(mix((0.0, 1.0, drive(pharaoh_voice(sec, (0, 110), (0.3, 185), (1.2, 165), (sec, 92), shape=swell(sec, 0.3, 1.25), rough=0.55), 1.7)), (0.0, 0.4, sand(1.8, bump(1.8, 0.6, 0.8), 1500.0))), 0.8, 0.22)


@pharaoh.other("tablet", -7.5, 2, "石板が砕ける", "A stone tablet breaks")
def pharaoh_tablet(v):
    return room(mix((0.0, 1.0, stone(0.4, 0.85 + 0.15 * v, 1.6)), (0.0, 0.9, blow(0.55, 1.2)), (0.02, 0.7, rubble(0.8, 22, 1.0)), (0.0, 0.3, gold(0.4, 5))), 0.45, 0.16)


@pharaoh.other("regalia", -8.0, 2, "王の杖が落ちる", "His regalia fall")
def pharaoh_regalia(v):
    return room(mix((0.0, 1.0, blow(0.35, 1.2)), (0.0, 0.7, unit(kit.clank(0.7, 620 + 90 * v, 0.12, 0.8, 1.2))), (0.0, 0.5, shing(0.8, 2800, 10000, 0.18)), (0.14, 0.4, unit(kit.clank(0.4, 660 + 90 * v, 0.08, 0.8))), (0.1, 0.4, gold(0.7, 9))), 0.45, 0.17)


@pharaoh.other("crumble", -8.0, 1, "試練の王が砂に還る", "Pharaoh crumbles to sand")
def pharaoh_crumble(v):
    sec = 40 * T
    return room(mix((0.0, 1.0, sand(sec, curve(sec, (0, 0.4), (0.3, 1), (1.2, 0.7), (sec, 0)), 1900.0)), (0.0, 0.5, blow(0.5, 0.7)), (0.0, 0.5, rubble(1.4, 22, 0.9)), (0.4, 0.4, wind(1.6, 220, 600)), (0.2, 0.3, gold(1.2, 8))), 0.6, 0.2)


# ================================================================== 霧幻の主: nobody has ever heard where it is; a lantern bell and a breath

mist = Of("mist_sovereign")


def haze(sec, shape, low=420.0, high=1500.0):
    """Mist on the move: only air, soft and wide, and something that hums far away in it."""
    return mix((0.0, 1.0, unit(air(sec, low * (high / low) ** wander(sec, 3.0), 0.7) * shape)), (0.0, 0.4, unit(air(sec, 5200.0, 0.8) * shape * wander(sec, 8.0))), (0.0, 0.5, choir(sec, (220, 246.9, 329.6), shape, 3.0)))


def lantern(sec, pitch=784.0, strike=1.0):
    """A small bell of glass and iron."""
    return mix((0.0, 1.0, unit(modes(sec, [(pitch * r, sec * d, g) for r, d, g in ((1.0, 0.3, 1.0), (2.01, 0.22, 0.6), (2.98, 0.15, 0.55), (4.2, 0.1, 0.4), (5.9, 0.06, 0.3))]))), (0.0, 0.4 * strike, snap()))


def mist_voice(sec, *pitches, shape):
    """It has no throat. Air sings around something that is hardly there, forwards and backwards at once."""
    line = curve(sec, *pitches, log=True)
    x = sum(air(sec, line * r, 0.09) * g for r, g in ((1.0, 1.0), (1.5, 0.7), (2.02, 0.7), (3.0, 0.4)))
    whisper = air(sec, 3000 * 2 ** wander(sec, 8.0, -0.6, 0.6), 0.5) * (0.2 + 0.8 * wander(sec, 11.0))
    return mix((0.0, 1.0, unit(x) * shape), (0.0, 0.6, unit(sum(tone(sec, line * r, drift=0.01) * g for r, g in ((1.0, 1.0), (1.498, 0.6), (2.007, 0.5)))) * shape), (0.0, 0.45, whisper * shape))


@mist.tell("slash", 12, "霧の中で灯りが揺れる", "A lantern sways in the mist")
def mist_slash_tell(v):
    sec = 12 * T
    return mix((0.0, 1.0, haze(sec, rise(sec, 1.4))), (0.0, 0.5, creak(sec, 500, 1200) * rise(sec, 1.0)), (0.1, 0.5, lantern(sec - 0.1, 988, 0.5)))


@mist.blow("slash", 2, "霧の刃が薙ぐ", "A blade of mist sweeps", -5.5)
def mist_slash_blow(v):
    return room(mix((0.0, 1.0, heave(0.55, 0.05, 1.2 + 0.1 * v)), (0.04, 0.8, blow(0.45, 1.3)), (0.04, 0.6, slice_(0.4, 9500, 2400, 0.06)), (0.04, 0.4, lantern(0.9, 880 + 100 * v)), (0.03, 0.6, haze(0.8, fall(0.8, 0.03, 0.2)))), 0.55, 0.2)


@mist.tell("volley", 22, "四つの灯りがともる", "Four lights are lit")
def mist_volley_tell(v):
    sec = 22 * T
    lit = mix(*[(i * 0.2, 0.6 + 0.13 * i, mix((0.0, 1.0, lantern(0.6, 659 * 2 ** (n / 12))), (0.0, 0.5, flame(0.4, 300, 1300, 60.0) * fall(0.4, 0.02, 0.1)))) for i, n in enumerate((0, 3, 7, 12))])
    return mix((0.0, 1.0, pad(lit, sec) * np.minimum(1, (sec - clock(sec)) / 0.05)), (0.0, 0.7, haze(sec, rise(sec, 1.6))), (0.0, 0.5, gathering(sec, 150, 700)))


@mist.blow("volley", 2, "灯りが飛びかかる", "The lights fly out", -5.5)
def mist_volley_blow(v):
    return room(mix(*[(i * 0.025, 1.0 - 0.12 * i, mix((0.0, 1.0, whoosh(0.45, 0.06 + 0.01 * i, 420, 1900 + 200 * i, 0.6, 0.5)), (0.0, 0.7, flame(0.7, 280, 1500, 120.0) * fall(0.7, 0.01, 0.16)))) for i in range(4)], (0.0, 0.8, blow(0.5, 1.2)), (0.0, 0.4, lantern(1.0, 587 + 70 * v))), 0.5, 0.18)


@mist.tell("blink", 10, "霧幻の主が霞む", "Sovereign fades")
def mist_blink_tell(v):
    sec = 10 * T
    return mix((0.0, 1.0, haze(sec, rise(sec, 1.4), 500, 2400)), (0.0, 0.7, unit(air(sec, curve(sec, (0, 500), (sec, 4200), log=True), 0.4) * rise(sec, 1.8))), (0.0, 0.4, mist_voice(sec, (0, 330), (sec, 520), shape=rise(sec, 1.4))))


@mist.blow("blink", 2, "霧幻の主が背後に現れる", "Sovereign is behind you", -7.5)
def mist_blink_blow(v):
    return room(mix((0.0, 1.0, unit(air(0.7, curve(0.7, (0, 4200), (0.15, 700), (0.7, 350), log=True), 0.6) * fall(0.7, 0.004, 0.14))), (0.0, 0.7, blow(0.4, 0.9)), (0.06, 0.6, lantern(1.0, 740 + 90 * v)), (0.0, 0.7, haze(1.0, fall(1.0, 0.03, 0.3)))), 0.6, 0.22)


@mist.tell("sunflare", 30, "灯火に光が溜まる", "Light swells in the lantern", -11.0)
def mist_flare_tell(v):
    sec = 30 * T
    trembling = lambda f: tone(sec, f, drift=0.004)
    glass = sum(trembling(f) * g for f, g in ((1318, 1.0), (1975, 0.7), (2637, 0.5), (3951, 0.3))) * rise(sec, 2.2) * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 5), (sec, 24))) / SR))
    return mix((0.0, 1.0, gathering(sec, 140, 1100)), (0.0, 0.7, unit(glass)), (0.0, 0.6, choir(sec, (220, 277, 330, 440), rise(sec, 2.0), 9.0)), (0.0, 0.5, haze(sec, rise(sec, 1.2))))


@mist.blow("sunflare", 1, "閃光が霧を焼き払う", "The light bursts out", -3.6)
def mist_flare_blow(v):
    return room(mix((0.0, 1.0, blow(0.95, 1.7)), (0.0, 0.9, slice_(1.1, 12000, 2200, 0.2)), (0.0, 0.35, shatter(1.5, 30, 0.8)), (0.01, 0.9, boom(1.8, 125, 32, 0.42, 3.0)), (0.0, 0.9, flame(1.6, 240, 1700, 160.0) * fall(1.6, 0.01, 0.4)), (0.05, 0.4, glimmer(2.0, 1318, 26))), 0.9, 0.24)


@mist.other("pose.tell", -9.5, 1, "霧幻の主が灯りを掲げる", "Sovereign lifts its lantern")
def mist_pose(v):
    return room(mix((0.0, 0.8, haze(1.3, bump(1.3, 0.5, 0.8))), (0.6, 1.0, lantern(1.8, 587)), (0.6, 0.5, flame(0.8, 260, 1200, 60.0) * fall(0.8, 0.03, 0.25)), (0.6, 0.4, blow(0.35, 0.8))), 0.7, 0.24)


@mist.other("stagger.tell", -7.5, 1, "霧幻の主が膝をつく", "Sovereign falls to its knees")
def mist_stagger(v):
    return room(mix((0.0, 1.0, blow(0.65, 1.1)), (0.0, 0.7, lantern(1.0, 523)), (0.13, 0.5, lantern(0.8, 554)), (0.0, 0.8, mist_voice(1.2, (0, 440), (1.2, 196), shape=bump(1.2, 0.16, 0.9))), (0.0, 0.6, haze(1.2, fall(1.2, 0.05, 0.4)))), 0.6, 0.22)


@mist.voice("idle", "idle", 3, "霧の奥で何かがうたう", "Something sings in the mist")
def mist_idle(v):
    sec = 2.2
    lines = (((0, 247), (0.8, 330), (sec, 277)), ((0, 330), (1.0, 262), (sec, 294)), ((0, 220), (0.7, 247), (1.4, 370), (sec, 330)))
    return room(mix((0.0, 1.0, mist_voice(sec, *lines[v], shape=bump(sec, 0.8, 0.8))), (1.0, 0.3, lantern(1.0, 988, 0.3))), 1.0, 0.36)


@mist.voice("hurt", "hurt", 3, "霧幻の主が揺らぐ", "Sovereign wavers")
def mist_hurt(v):
    return room(mix((0.0, 0.8, blow(0.3, 0.9)), (0.0, 0.8, lantern(0.5, 1046 + 120 * v)), (0.0, 1.0, mist_voice(0.55, (0, 520 + 50 * v), (0.1, 660), (0.55, 330), shape=bump(0.55, 0.09, 0.8)))), 0.4, 0.2)


@mist.voice("death", "roar", 1, "霧幻の主の声が遠ざかる", "Sovereign's voice drifts away")
def mist_death(v):
    sec = 2.6
    return room(mix((0.0, 1.0, mist_voice(sec, (0, 440), (0.3, 622), (1.2, 392), (sec, 130), shape=swell(sec, 0.15, 1.1))), (0.0, 0.5, haze(sec, swell(sec, 0.3, 1.4)))), 1.1, 0.34)


@mist.other("step", -14.0, 3, "霧幻の主の足音", "Sovereign walks")
def mist_step(v):
    return room(mix((0.0, 1.0, tramp(0.6, lantern(0.3, 1175 + 90 * v, 0.2), v, 0.2, 2)), (0.0, 0.6, haze(0.4, bump(0.4, 0.08, 0.8)))), 0.35, 0.16)


@mist.other("mist", -11.0, 1, "深い霧が立ちこめる", "A deep mist gathers")
def mist_mist(v):
    sec = 48 * T
    return room(mix((0.0, 1.0, haze(sec, curve(sec, (0, 0), (0.8, 0.8), (1.8, 1), (sec, 0)), 260, 1100)), (0.3, 0.5, mist_voice(sec - 0.3, (0, 165), (1.0, 220), (sec - 0.3, 196), shape=bump(sec - 0.3, 1.0, 0.8)))), 1.0, 0.3)


@mist.other("light", -10.5, 1, "灯りがひとつともる", "A light is lit")
def mist_light(v):
    return room(mix((0.0, 1.0, lantern(1.3, 587)), (0.0, 0.7, flame(0.7, 280, 1300, 70.0) * fall(0.7, 0.02, 0.2))), 0.7, 0.24)


@mist.other("form", -9.5, 1, "霧が形をとる", "The mist takes shape")
def mist_form(v):
    sec = 24 * T
    return room(mix((0.0, 1.0, haze(sec, rise(sec, 1.0), 380, 1900)), (0.0, 0.6, mist_voice(sec, (0, 165), (sec, 330), shape=rise(sec, 1.2))), (0.0, 0.5, gathering(sec, 100, 520))), 0.7, 0.24)


@mist.other("toll", -5.0, 1, "灯火の鐘が響き渡る", "The bell of the lantern rings out")
def mist_toll(v):
    return room(mix((0.0, 0.8, blow(0.75, 1.2)), (0.0, 1.0, lantern(3.4, 294)), (0.0, 0.7, lantern(2.6, 440)), (0.02, 0.8, flame(1.5, 230, 1500, 130.0) * fall(1.5, 0.03, 0.4)), (0.0, 0.7, mist_voice(2.4, (0, 247), (0.4, 440), (1.4, 392), (2.4, 220), shape=swell(2.4, 0.3, 1.5))), (0.0, 0.5, boom(1.3, 120, 40, 0.3))), 1.0, 0.26)


@mist.other("out", -10.5, 2, "灯りが消える", "A light goes out")
def mist_out(v):
    return room(mix((0.0, 1.0, kit.steam(0.7, 0.02, 1500, 5000 - 700 * v)), (0.0, 0.7, lantern(0.6, 494 - 55 * v, 0.6)), (0.0, 0.4, blow(0.25, 0.7))), 0.6, 0.22)


@mist.other("glass", -7.0, 1, "灯火の硝子が割れる", "The glass of the lantern breaks")
def mist_glass(v):
    return room(mix((0.0, 1.0, shatter(1.5, 44, 1.2)), (0.0, 0.8, blow(0.4, 1.3)), (0.0, 0.5, lantern(1.2, 392)), (0.0, 0.5, flame(0.6, 260, 1300, 90.0) * fall(0.6, 0.01, 0.14))), 0.7, 0.22)


@mist.other("lantern", -8.0, 1, "灯火が床に落ちる", "The lantern drops to the floor")
def mist_lantern(v):
    return room(mix(*[(at, g, mix((0.0, 1.0, blow(0.35, 1.1)), (0.0, 0.8, unit(kit.clank(0.4, 560 * p, 0.07, 0.78, 1.0))), (0.0, 0.5, lantern(0.6, 494 * p)))) for at, g, p in ((0.0, 1.0, 1.0), (0.21, 0.5, 1.05), (0.34, 0.28, 1.08))], (0.1, 0.3, sparkle(0.6, 400, 0.15, 3000))), 0.6, 0.2)


# ================================================================== the floor of a boss room: warning, and what then comes out of it

def floor(what, level, ja, en, variants=1, natural=False):
    return sound("boss_floor." + what, level, variants, ja=ja, en=en, natural=natural)


@floor("warn", -9.0, "床が光り、鳴りはじめる", "The floor glows and hums")
def floor_warn(v):
    sec = 1.5
    return room(mix((0.0, 0.7, blow(0.5, 0.9)), (0.0, 1.0, bell(sec, 220, 0.6)), (0.0, 0.6, choir(sec, (220, 233, 440, 466), curve(sec, (0, 0), (0.1, 1), (sec, 0)), 9.0)), (0.0, 0.5, kit.grind(0.6, 1.2, 40) * fall(0.6, 0.03, 0.2))), 0.7, 0.2)


@floor("spikes", -5.0, "床から棘が突き出す", "Spikes shoot out of the floor")
def floor_spikes(v):
    many = mix(*[(rnd(0, 0.09), rnd(0.5, 1.0), mix((0.0, 1.0, snap(1.3)), (0.0, 0.8, shing(0.5, 2600, 11000, 0.1)), (0.0, 0.6, stone(0.2, rnd(0.9, 1.3))))) for _ in range(8)])
    return room(mix((0.0, 1.0, many), (0.0, 0.9, blow(0.7, 1.4)), (0.02, 0.5, rubble(0.8, 20))), 0.5, 0.18)


@floor("crystal", -5.0, "床から水晶が突き出す", "Crystal shoots out of the floor")
def floor_crystal(v):
    return room(mix((0.0, 1.0, blow(0.7, 1.4)), (0.0, 0.9, shatter(1.2, 40)), *[(rnd(0, 0.08), 0.5, crystals(i, 0.8, 330 + 60 * i)) for i in range(4)], (0.02, 0.4, rubble(0.8, 16))), 0.6, 0.2)


@floor("fire", -5.0, "床から炎が噴き出す", "Fire shoots out of the floor")
def floor_fire(v):
    return room(mix((0.0, 1.0, blow(0.7, 1.2)), (0.0, 1.0, flame(1.6, 170, 1600, 180.0) * fall(1.6, 0.02, 0.4)), (0.0, 0.6, whoosh(0.7, 0.1, 260, 2000, 0.8, 0.7))), 0.6, 0.18)


@floor("geyser", -5.0, "床から水柱が噴き出す", "Water shoots out of the floor")
def floor_geyser(v):
    sec = 1.5
    jet = air(sec, 1500 * 2 ** wander(sec, 9.0, -0.4, 0.4), 1.0) * fall(sec, 0.03, 0.35)
    return room(mix((0.0, 0.9, blow(0.7, 1.1)), (0.0, 1.0, unit(jet)), (0.0, 0.7, water(sec, 1.0)), (0.3, 0.6, water(1.3, 1.0))), 0.6, 0.18)


@floor("bolt", -5.0, "床一面に雷が走る", "Lightning covers the floor", 1, True)
def floor_bolt(v):
    from thunder_sword import bolt_here, slash
    return mix((0.0, 0.8, slash(0, 1.6)), (0.0, 0.7, crackle(0.9, 800.0) * fall(0.9, 0.01, 0.25)), (0.0, 1.0, bolt_here(2.4, 24.0, 1.0, 1.1)))


@floor("blood", -5.0, "床から血晶が突き出す", "Blood crystal shoots out of the floor")
def floor_blood(v):
    from bosses_middle import gore
    return room(mix((0.0, 1.0, blow(0.75, 1.4)), *[(rnd(0, 0.08), 0.6, gore(i, 0.8, 0.8 + 0.1 * i)) for i in range(4)], (0.0, 0.6, shatter(1.0, 26, 0.75)), (0.02, 0.4, rubble(0.8, 16))), 0.6, 0.18)


@floor("souls", -5.0, "床から蒼い炎の棘が出る", "Spikes of blue fire shoot out of the floor")
def floor_souls(v):
    return room(mix((0.0, 1.0, blow(0.8, 1.4)), (0.0, 0.8, black_fire(1.5, fall(1.5, 0.02, 0.4))), (0.0, 0.7, shatter(1.0, 24, 0.7)), (0.02, 0.4, rubble(0.8, 16, 0.8))), 0.7, 0.2)


@floor("wave", -5.0, "大波が押し寄せる", "A great wave rolls in")
def floor_wave(v):
    sec = 3.0
    path = curve(sec, (0, 240), (0.9, 700), (2.0, 520), (sec, 260), log=True)
    shape = curve(sec, (0, 0), (0.5, 0.8), (0.9, 1), (2.0, 0.8), (sec, 0)) * (0.7 + 0.3 * wander(sec, 7.0))
    return room(mix((0.0, 1.0, unit(air(sec, path, 0.9) * shape)), (0.0, 0.8, unit(air(sec, path * 5.0, 0.9) * shape * (0.5 + 0.5 * wander(sec, 45.0)))), (0.0, 0.6, unit(air(sec, 120.0, 0.6) * shape)), (0.5, 0.5, water(1.4, 1.0)), (1.3, 0.4, water(1.4, 1.0))), 0.7, 0.18)


@floor("surge", -8.0, "波がうねる", "The wave rolls on", 2)
def floor_surge(v):
    return room(mix((0.0, 1.0, water(0.9, 0.8)), (0.0, 0.8, unit(air(0.9, 480.0 + 60 * v, 0.9) * bump(0.9, 0.2, 0.8)))), 0.4, 0.15)


@floor("leech", -8.5, "命を吸う血晶が生える", "A crystal that drinks life grows", 2)
def floor_leech(v):
    from bosses_middle import gore
    return room(mix((0.0, 1.0, gore(v, 0.8, 0.85)), (0.0, 0.7, blow(0.4, 1.0)), (0.0, 0.5, creak(0.4, 140, 420))), 0.4, 0.16)


# ================================================================== what they send out

@sound("monster.lamp_orb.hit", -10.0, 2, ja="灯りがはじける", en="A light bursts")
def orb_hit(v):
    return room(mix((0.0, 1.0, flame(0.6, 300, 1700, 130.0) * fall(0.6, 0.004, 0.12)), (0.0, 0.7, blow(0.35, 1.2)), (0.0, 0.5, lantern(0.6, 740 + 90 * v))), 0.4, 0.18)


@sound("monster.soul_fire.pillar", -9.5, 2, ja="蒼い炎の柱が噴き上がる", en="Blue fire shoots up")
def soul_pillar(v):
    return room(mix((0.0, 1.0, black_fire(1.0, fall(1.0, 0.02, 0.26))), (0.0, 0.7, blow(0.5, 1.1)), (0.0, 0.5, whoosh(0.6, 0.1, 280, 1900 + 200 * v, 0.8, 0.5))), 0.5, 0.18)
