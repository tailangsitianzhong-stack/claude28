"""What the techniques of the weapons sound like. Each weapon has its own stuff: fire, souls, water, vines, crystal, sand, wind, wood."""
from keen import *

W = "weapon."


# ------------------------------------------------------------------ the stuff

def flame(sec, low=260.0, high=900.0, crackle_rate=90.0, flutter=26.0):
    """Fire: a roar that flutters, the hiss of the heat above it, and sparks that fly."""
    low, high = low * 1.5, high * 1.7
    path = curve(sec, (0, low), (sec * 0.25, high), (sec, low * 0.8), log=True)
    beat = 0.35 + 0.65 * wander(sec, flutter)
    return unit(mix((0.0, 1.0, air(sec, path, 0.8) * beat), (0.0, 0.42, air(sec, np.minimum(path * 4.5, 6500.0), 0.8) * beat), (0.0, 0.42, crackle(sec, crackle_rate * 2.0))))


def souls(sec, pitches, shape=None, breath=0.35):
    """Voices of the dead: hollow, and a whisper close to the ear."""
    shape = bump(sec, sec * 0.3, 0.8) if shape is None else shape
    whisper = air(sec, 2600 * 2 ** wander(sec, 7.0, -0.8, 0.8), 0.55) * (0.3 + 0.7 * wander(sec, 13.0))
    return mix((0.0, 0.8, unit(choir(sec, [p * 1.5 for p in pitches], shape, 9.0))), (0.0, 0.30 + breath, whisper * shape))


def water(sec, weight=0.4):
    """A splash: a sheet of water thrown up, spray, and coming down again in drops."""
    sheet = air(sec, curve(sec, (0, 5200), (sec * 0.3, 2400), (sec, 900), log=True), 0.9) * bump(sec, 0.035, 0.9)
    drops = scatter(sec, int(26 + 40 * weight), lambda _: tone(0.03, curve(0.03, (0, rnd(900, 1900)), (0.03, rnd(2400, 4600)), log=True)) * np.exp(-clock(0.03) / 0.007) * 0.4, 1.3)
    return mix((0.0, 1.0, unit(sheet)), (0.0, 0.35, hiss(sec, 4500, 14000, 0.004, sec * 0.14)), (0.03, 0.45, unit(drops)))


def sand(sec, shape=None, grain=900.0):
    """Sand on the move: countless grains, dry and fine."""
    shape = bump(sec, sec * 0.35, 0.9) if shape is None else shape
    body = air(sec, 2600 * 2 ** wander(sec, 9.0, -0.6, 0.6), 0.8) * (0.3 + 0.7 * wander(sec, 70.0))
    return mix((0.0, 0.7, body * shape), (0.0, 0.8, crackle(sec, grain * 1.5) * shape), (0.0, 0.3, air(sec, 7000.0, 0.6) * shape * wander(sec, 40.0)))


def creak(sec, low=90.0, high=260.0):
    """Wood and tough plants under strain: it gives in little jerks, and fibres snap."""
    way = rnd(0.0, 1.0, 4)  # the pitch wanders with the strain; thrown about at random the jerks would be a marimba
    def jerk(p):
        f = low * (high / low) ** np.interp(p, np.linspace(0, 1, 4), way) * 1.8 * rnd(0.95, 1.05)
        return mix((0.0, 1.0, modes(0.06, [(f, 0.014, 1.0), (f * 2.4, 0.008, 0.6), (f * 5.3, 0.005, 0.4)])), (0.0, 0.5 * rnd(), snap()))
    return unit(scatter(sec, int(sec * 60), jerk, 1.0))


def crystals(v, sec=0.9, pitch=392.0):
    """Amethyst: a glassy shimmer of a great many tones. A handful of them would be a chime."""
    base = (pitch + 24 * v) * 2.0
    return unit(mix((0.0, 1.0, shing(sec, base * 1.5, 10500, 0.2, 64)), (0.0, 0.35, unit(air(sec, base * 3.0, 0.7) * fall(sec, 0.001, 0.05))), (0.0, 0.3, sparkle(sec, 300, 0.12, 4000))))


def wind(sec, low, high, peak=None):
    path = curve(sec, (0, low), (sec * 0.4, high), (sec, low * 0.7), log=True)
    shape = bump(sec, sec * 0.3 if peak is None else peak, 0.6)
    return unit(air(sec, path * 1.6, 0.5) * shape + 0.5 * air(sec, np.minimum(path * 5.0, 7500.0), 0.6) * shape ** 1.6)


def gathering(sec, low, high):
    """Force drawn in: something that climbs and swells."""
    t = clock(sec) / sec
    return (air(sec, curve(sec, (0, low * 1.5), (sec, high * 2.2), log=True), 0.6) + 0.5 * air(sec, curve(sec, (0, 1500), (sec, 7000), log=True), 0.6) * t + 0.4 * tone(sec, curve(sec, (0, low * 0.5), (sec, high * 0.5), log=True), drift=0.01)) * t ** 1.5 * np.minimum(1.0, (1 - t) * 12)


def skill(weapon, what, level, variants=1, ja="", en=""):
    """A sound of a technique; level is how loud its loudest moment is, in dB."""
    return sound(W + weapon + "." + what, level, variants, ja=ja, en=en)


# ------------------------------------------------------------------ 陽鉄の大剣: fire

@skill("sun_greatsword", "ignite", -9.0, ja="大剣が燃え上がる", en="Greatsword bursts into flame")
def sun_ignite(v):
    return room(mix((0.0, 0.5, gathering(0.35, 150, 700)), (0.3, 1.0, flame(1.2, 180, 1100, 120.0) * fall(1.2, 0.02, 0.4)), (0.3, 0.8, boom(0.8, 180, 55, 0.14))), 0.4, 0.12)


@skill("sun_greatsword", "slam", -6.0, 2, ja="大剣が地を叩く", en="Greatsword slams down")
def sun_slam(v):
    return room(mix((0.0, 1.0, blow(0.85, 1.4)), (0.0, 0.4, shing(0.9, 2100 + 150 * v, 9500, 0.2)), (0.0, 0.5, flame(0.9, 140, 850, 140.0) * fall(0.9, 0.005, 0.2)), (0.02, 0.35, rubble(0.8, 14, 0.8))), 0.5, 0.16)


@skill("sun_greatsword", "charged", -12.0, ja="陽の力が満ちる", en="Greatsword is charged")
def sun_charged(v):
    return room(mix((0.0, 0.6, unit(glimmer(0.6, 520.0, 7, 2.2, 0.12))), (0.0, 1.0, flame(0.7, 250, 1000, 60.0) * bump(0.7, 0.12, 0.8))), 0.4, 0.16)


@skill("sun_greatsword", "full", -10.0, ja="大剣の力がみなぎる", en="Greatsword brims with force")
def sun_full(v):
    return room(mix((0.0, 0.7, flame(0.8, 200, 1300, 160.0) * fall(0.8, 0.004, 0.2)), (0.0, 1.0, blow(0.5, 0.9)), (0.0, 0.35, shing(0.8, 2600, 11000, 0.2))), 0.3, 0.14)


@skill("sun_greatsword", "gather", -18.0, ja="炎が集まる", en="Flames gather")
def sun_gather(v):
    sec = 0.55
    return mix((0.0, 1.0, flame(sec, 120, 520, 60.0, 18.0) * bump(sec, 0.3, 0.8)), (0.0, 0.3, gathering(sec, 90, 300)))


@skill("sun_greatsword", "fissure_raise", -12.0, ja="大剣に熱がこもる", en="Heat gathers in the greatsword")
def sun_fissure_raise(v):
    return mix((0.0, 1.0, flame(0.55, 150, 900, 80.0) * rise(0.55, 1.4)), (0.0, 0.4, gathering(0.55, 80, 260)))


@skill("sun_greatsword", "fissure", -5.5, ja="大地が裂ける", en="The ground splits open")
def sun_fissure(v):
    return room(mix((0.0, 1.0, blow(0.95, 1.3)), (0.01, 0.9, boom(1.6, 120, 33, 0.4, 3.0)), (0.0, 0.6, stone(0.5, 0.45, 1.5)), (0.03, 0.5, rubble(1.4, 34, 0.7)), (0.04, 0.35, flame(1.3, 90, 500, 90.0))), 0.7, 0.2)


@skill("sun_greatsword", "erupt", -10.0, 3, ja="割れ目から炎が噴く", en="Flames erupt from the crack")
def sun_erupt(v):
    return mix((0.0, 0.8, boom(0.5, 160 - 8 * v, 48, 0.1)), (0.0, 1.0, flame(0.7, 120, 900 + 120 * v, 170.0) * fall(0.7, 0.008, 0.17)), (0.01, 0.4, rubble(0.4, 8, 0.8)))


@skill("sun_greatsword", "sun_cut", -5.5, ja="灼熱の斬撃が飛ぶ", en="A blazing cut flies out")
def sun_cut(v):
    sec = 1.1
    return room(mix((0.0, 1.0, heave(0.85, 0.12)), (0.10, 0.7, flame(sec, 160, 1500, 150.0) * fall(sec, 0.02, 0.26)), (0.11, 1.0, blow(0.85, 1.4)), (0.11, 0.6, slice_(0.45, 9000, 1400, 0.07)), (0.11, 0.3, shing(1.0, 2200, 10000, 0.22))), 0.6, 0.18)


# ------------------------------------------------------------------ 冥晶の大鎌: souls

SOUL = (98.0, 116.5, 146.8)


@skill("umbral_scythe", "slash", -10.0, 2, ja="大鎌の斬撃が飛ぶ", en="The scythe's cut flies out")
def scythe_slash(v):
    return room(mix((0.0, 1.0, whoosh(0.4, 0.05, 500, 2600 + 200 * v, 0.6, 0.4)), (0.04, 0.6, slice_(0.3, 9500, 2200, 0.05)), (0.04, 0.35, shing(0.7, 2700 + 150 * v, 10500, 0.17)), (0.02, 0.5, souls(0.7, SOUL, fall(0.7, 0.03, 0.18)))), 0.4, 0.18)


@skill("umbral_scythe", "whirl", -12.0, 2, ja="大鎌が回る", en="The scythe whirls")
def scythe_whirl(v):
    return mix((0.0, 1.0, heave(0.55, 0.14, 0.9 + 0.1 * v)), (0.02, 0.35, souls(0.45, (131, 156, 196), bump(0.45, 0.14, 0.7))))


@skill("umbral_scythe", "gather", -17.0, ja="魂が集まる", en="Souls gather")
def scythe_gather(v):
    sec = 0.6
    beat = mix((0.0, 1.0, boom(0.3, 120, 45, 0.06)), (0.16, 0.7, boom(0.3, 105, 42, 0.06)))
    return mix((0.0, 1.5, beat), (0.0, 0.35, souls(sec, SOUL, bump(sec, 0.25, 0.8))))


@skill("umbral_scythe", "full", -10.0, ja="大鎌が魂で満ちる", en="The scythe is full of souls")
def scythe_full(v):
    return room(mix((0.0, 1.0, souls(1.0, (131, 165, 196, 262), fall(1.0, 0.08, 0.28))), (0.0, 0.5, boom(0.5, 150, 50, 0.1))), 0.6, 0.22)


@skill("umbral_scythe", "reap", -6.5, ja="大いなる刈り取り", en="The great reaping")
def scythe_reap(v):
    return room(mix((0.0, 1.0, blow(0.75, 1.4)), (0.0, 0.7, slice_(0.5, 9500, 1500, 0.08)), (0.0, 0.4, shing(1.1, 2400, 10500, 0.26)), (0.0, 0.4, whoosh(0.6, 0.07, 300, 2200, 0.65, 0.5)), (0.03, 0.55, souls(1.2, SOUL, fall(1.2, 0.05, 0.35)))), 0.7, 0.22)


@skill("umbral_scythe", "split", -9.0, ja="斬撃が砕けて分かれる", en="The cut shatters into five")
def scythe_split(v):
    return room(mix((0.0, 0.9, shatter(0.8, 18, 0.55)), (0.0, 0.8, boom(0.5, 180, 55, 0.1)), (0.02, 0.6, whoosh(0.4, 0.05, 400, 1900, 0.6, 0.2))), 0.5, 0.2)


@skill("umbral_scythe", "drink", -15.0, ja="魂を吸う", en="A soul is drunk")
def scythe_drink(v):
    sec = 0.55
    return room(souls(sec, (196, 247, 294), bump(sec, 0.3, 0.5), 0.5), 0.3, 0.2)


# ------------------------------------------------------------------ ポセイドンの三叉槍: water

@skill("poseidon_trident", "throw", -10.0, ja="三叉槍を投げる", en="Trident flies")
def trident_throw(v):
    return mix((0.0, 1.0, heave(0.45, 0.06, 1.2)), (0.04, 0.45, water(0.6, 0.2)))


@skill("poseidon_trident", "burst", -7.5, ja="水が炸裂する", en="Water bursts")
def trident_burst(v):
    return room(mix((0.0, 1.0, blow(0.55, 1.4)), (0.0, 0.8, water(1.2, 0.9)), (0.02, 0.6, boom(0.8, 170, 50, 0.14))), 0.5, 0.16)


@skill("poseidon_trident", "splash", -15.0, 2, ja="水しぶきがあがる", en="Water splashes")
def trident_splash(v):
    return water(0.7, 0.35 + 0.1 * v)


@skill("poseidon_trident", "catch", -13.0, ja="三叉槍が手に戻る", en="Trident returns")
def trident_catch(v):
    return mix((0.0, 0.7, heave(0.3, 0.12)), (0.12, 1.0, blow(0.22, 0.9)), (0.12, 0.3, water(0.35, 0.1)))


@skill("poseidon_trident", "rush", -7.5, ja="激流をまとって突進する", en="Charges like a torrent")
def trident_rush(v):
    sec = 0.9
    return room(mix((0.0, 1.0, wind(sec, 220, 1000, 0.25)), (0.0, 0.8, air(sec, curve(sec, (0, 500), (0.3, 900), (sec, 250), log=True), 0.9) * bump(sec, 0.28, 0.8)), (0.15, 0.6, water(0.9, 0.7)), (0.0, 0.5, heave(0.55, 0.2))), 0.4, 0.14)


# ------------------------------------------------------------------ 緑王の鞭: vines

@skill("verdant_whip", "cast", -12.0, ja="鞭を伸ばす", en="Whip reaches out")
def whip_cast(v):
    return mix((0.0, 1.0, heave(0.2, 0.16, 1.2)), (0.02, 0.4, creak(0.3, 110, 300) * bump(0.3, 0.15, 0.7)))


@skill("verdant_whip", "grip", -12.0, ja="鞭が絡みつく", en="Whip takes hold")
def whip_grip(v):
    return mix((0.0, 1.0, blow(0.18, 1.0)), (0.01, 0.8, creak(0.45) * fall(0.45, 0.01, 0.16)), (0.0, 0.3, air(0.3, 2000.0, 0.7) * fall(0.3, 0.005, 0.08)))


@skill("verdant_whip", "yank", -10.0, ja="鞭を引き寄せる", en="Whip yanks")
def whip_yank(v):
    return mix((0.0, 0.8, creak(0.3, 130, 320) * rise(0.3, 1.0)), (0.12, 1.0, whoosh(0.35, 0.07, 300, 1400, 0.6, 0.2)), (0.14, 0.6, blow(0.3, 0.9)))


@skill("verdant_whip", "raise", -13.0, ja="大地から蔓が目覚める", en="Vines stir below")
def whip_raise(v):
    sec = 0.7
    return mix((0.0, 0.8, creak(sec, 60, 170) * rise(sec, 1.3)), (0.0, 0.6, gathering(sec, 60, 190)), (0.0, 0.5, grind(sec, 0.7, 24.0) * rise(sec, 1.0)))


@skill("verdant_whip", "thorns", -7.5, ja="茨が噴き出す", en="Thorns burst out")
def whip_thorns(v):
    return room(mix((0.0, 1.0, blow(0.6, 1.1)), (0.0, 0.7, rubble(0.9, 20, 0.9)), (0.02, 1.0, creak(1.1, 70, 240) * fall(1.1, 0.02, 0.36)), (0.0, 0.5, boom(0.7, 140, 45, 0.14))), 0.45, 0.16)


# ------------------------------------------------------------------ 大晶の金槌: crystal

@skill("prism_hammer", "gather", -19.0, ja="水晶が鳴り始める", en="Crystals begin to ring")
def hammer_gather(v):
    return mix((0.0, 0.8, crystals(0, 0.6, 523.0) * fall(0.6, 0.02, 0.14)), (0.0, 0.6, gathering(0.4, 120, 320)))


@skill("prism_hammer", "full", -11.0, ja="水晶が共鳴する", en="Crystals resound")
def hammer_full(v):
    return room(mix((0.0, 1.0, crystals(1, 1.1, 392.0)), (0.0, 0.7, crystals(3, 1.1, 587.0)), (0.0, 0.8, boom(0.6, 170, 55, 0.12))), 0.6, 0.24)


@skill("prism_hammer", "wave", -7.5, ja="水晶の波が走る", en="A wave of crystal runs out")
def hammer_wave(v):
    return room(mix((0.0, 1.0, blow(0.85, 1.0)), (0.02, 0.6, shatter(0.8, 14, 0.6)), (0.0, 0.35, crystals(v))), 0.5, 0.2)


@skill("prism_hammer", "wave_full", -5.5, ja="水晶の大波が走る", en="A great wave of crystal runs out")
def hammer_wave_full(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.3)), (0.012, 1.0, boom(1.7, 125, 34, 0.4, 3.0)), (0.02, 0.6, shatter(1.3, 26, 0.6)), (0.0, 0.4, crystals(2, 1.2, 294.0)), (0.0, 0.5, stone(0.5, 0.45, 1.4))), 0.8, 0.22)


@skill("prism_hammer", "crystal", -15.0, 3, ja="水晶が突き出る", en="Crystals shoot up")
def hammer_crystal(v):
    return mix((0.0, 1.0, blow(0.3, 0.9)), (0.0, 0.5, crystals(v, 0.5, 440.0) * fall(0.5, 0.001, 0.09)), (0.02, 0.4, shatter(0.45, 6, 0.8)))


@skill("prism_hammer", "strike", -10.0, 2, ja="金槌が敵を打つ", en="The flying hammer strikes")
def hammer_strike(v):
    return mix((0.0, 1.0, blow(0.7, 1.1)), (0.0, 0.3, crystals(v, 0.6, 330.0)), (0.02, 0.3, shatter(0.4, 7, 0.7)))


# ------------------------------------------------------------------ 砂王の双剣: sand

@skill("sand_king_twinblades", "vanish", -13.0, ja="砂に消える", en="Vanishes into sand")
def twin_vanish(v):
    sec = 0.5
    return mix((0.0, 1.0, sand(sec, fall(sec, 0.02, 0.14))), (0.0, 0.7, wind(sec, 800, 200, 0.05)))


@skill("sand_king_twinblades", "appear", -13.0, ja="砂から現れる", en="Comes out of the sand")
def twin_appear(v):
    sec = 0.4
    return mix((0.0, 1.0, sand(sec, rise(sec, 1.6))), (0.1, 0.5, whoosh(0.3, 0.14, 300, 1600)))


@skill("sand_king_twinblades", "backstab", -12.0, 2, ja="背後から斬る", en="Strikes from behind")
def twin_backstab(v):
    return mix((0.0, 0.6, whoosh(0.22, 0.05, 900, 4200 + 300 * v, 0.5, 0.0)), (0.045, 1.0, blow(0.14, 1.3)), (0.045, 0.5, slice_(0.14, 10500, 3400, 0.018)), (0.045, 0.3, shing(0.3, 3800, 12000, 0.06)))


@skill("sand_king_twinblades", "stab", -10.0, 2, ja="急所を突く", en="A vital strike")
def twin_stab(v):
    return mix((0.0, 1.0, blow(0.3, 1.5)), (0.0, 0.6, slice_(0.16, 10500, 2800, 0.02)), (0.0, 0.35, shing(0.4, 3400 + 200 * v, 12000, 0.09)), (0.01, 0.4, boom(0.25, 220, 90, 0.04)))


@skill("sand_king_twinblades", "frenzy", -15.0, 3, ja="乱れ斬り", en="A flurry of cuts")
def twin_frenzy(v):
    return mix((0.0, 0.7, whoosh(0.12, 0.022, 1200, 4600 + 350 * v, 0.55, 0.0)), (0.018, 0.9, blow(0.06, 1.3)), (0.018, 0.5, slice_(0.09, 10500 - 500 * v, 3800, 0.012)), (0.018, 0.22, shing(0.16, 4200, 12000, 0.03)))


@skill("sand_king_twinblades", "frenzy_last", -9.0, ja="渾身の一撃", en="A final mighty cut")
def twin_frenzy_last(v):
    return room(mix((0.0, 0.7, whoosh(0.3, 0.05, 500, 3600, 0.6, 0.3)), (0.05, 1.0, blow(0.5, 1.5)), (0.05, 0.6, slice_(0.25, 10000, 2200, 0.035)), (0.05, 0.4, shing(0.7, 3000, 12000, 0.17)), (0.06, 0.4, sand(0.6, fall(0.6, 0.01, 0.15)))), 0.3, 0.14)


@skill("sand_king_twinblades", "sand_raise", -16.0, ja="砂を巻き上げる", en="Stirs up the sand")
def twin_sand_raise(v):
    sec = 0.5
    return mix((0.0, 1.0, sand(sec, rise(sec, 1.3))), (0.0, 0.6, wind(sec, 200, 900, 0.4)))


@skill("sand_king_twinblades", "sandstorm", -9.0, ja="砂嵐が吹き荒れる", en="A sandstorm breaks out")
def twin_sandstorm(v):
    sec = 2.2
    shape = bump(sec, 0.3, 1.2)
    return room(mix((0.0, 1.0, sand(sec, shape, 1400.0)), (0.0, 0.9, air(sec, 350 * 2 ** wander(sec, 4.0, -0.9, 0.9), 0.7) * shape), (0.0, 0.8, boom(0.7, 150, 45, 0.14))), 0.4, 0.14)


# ------------------------------------------------------------------ 霧の長弓: air and string

def string(sec, pitch, twang):
    """A bowstring: a deep, short twang of gut, not of steel."""
    t = clock(sec)
    x = sum(np.sin(2 * np.pi * pitch * n * t * (1 + 0.004 * n * np.exp(-t / 0.03))) * np.exp(-t / (twang / n ** 0.7)) / n ** 1.4 for n in range(1, 9))
    return x * np.minimum(1.0, t / 0.0008)


@skill("mist_longbow", "draw", -18.0, ja="弓を引き絞る", en="Bow is drawn")
def bow_draw(v):
    sec = 0.45
    return mix((0.0, 1.0, creak(sec, 150, 420) * rise(sec, 1.0)), (0.0, 0.3, gathering(sec, 200, 500)))


@skill("mist_longbow", "full", -16.0, ja="弓が満ちる", en="Bow is fully drawn")
def bow_full(v):
    return mix((0.0, 1.0, modes(0.18, [(410, 0.02, 1.0), (980, 0.012, 0.6), (1750, 0.008, 0.3)])), (0.0, 0.3, wind(0.3, 500, 1500, 0.05)))


@skill("mist_longbow", "shoot", -10.0, 3, ja="矢を放つ", en="Arrow flies")
def bow_shoot(v):
    return mix((0.0, 1.0, unit(string(0.35, 130 + 8 * v, 0.07))), (0.0, 0.5, blow(0.08, 1.0)), (0.0, 0.7, snap(1.2)), (0.004, 0.8, slice_(0.25, 9500 + 300 * v, 2600, 0.035)), (0.0, 0.25, wind(0.4, 500, 1100, 0.06)))


@skill("mist_longbow", "arrow_hit", -12.0, 3, ja="矢が突き刺さる", en="Arrow strikes home")
def bow_arrow_hit(v):
    return mix((0.0, 1.0, blow(0.22 + 0.03 * v, 1.2)), (0.0, 0.5, unit(modes(0.1, [(260 + 25 * v, 0.02, 1.0), (640, 0.012, 0.5)]))))


@skill("mist_longbow", "arrow_land", -18.0, 3, ja="矢が地に刺さる", en="Arrow hits")
def bow_arrow_land(v):
    return mix((0.0, 1.0, click(0.006, 500, 3500)), (0.0, 1.0, unit(modes(0.12, [(310 + 40 * v, 0.022, 1.0), (880, 0.01, 0.4)]))), (0.0, 0.4, blow(0.08)))


@skill("mist_longbow", "leap", -13.0, ja="後ろへ跳ぶ", en="Leaps back")
def bow_leap(v):
    return wind(0.45, 180, 900, 0.08)


@skill("mist_longbow", "rain", -15.0, 3, ja="矢の雨が降る", en="Arrows rain down")
def bow_rain(v):
    def arrow(_):
        return mix((0.0, 0.6, whoosh(0.12, 0.09, 1100, 2800, 0.45, 0.0)), (0.09, 1.0, unit(modes(0.08, [(rnd(260, 420), 0.018, 1.0), (rnd(700, 1000), 0.008, 0.4)]))), (0.09, 0.4, click(0.005, 500, 3000)))
    return unit(scatter(0.55, 6 + v, arrow, 1.0))


@skill("mist_longbow", "mist", -11.0, ja="霧が立ち込める", en="Mist spreads")
def bow_mist(v):
    sec = 1.4
    return room(mix((0.0, 1.0, wind(sec, 900, 200, 0.12)), (0.0, 0.8, air(sec, 320.0, 0.9) * fall(sec, 0.06, 0.4)), (0.0, 0.3, souls(sec, (220, 262, 330), fall(sec, 0.2, 0.4), 0.2))), 0.6, 0.22)


# ------------------------------------------------------------------ 枯王の大斧: old wood

@skill("withered_king_axe", "raise", -13.0, ja="大斧がきしむ", en="The great axe creaks")
def axe_raise(v):
    sec = 0.6
    return mix((0.0, 1.0, creak(sec, 55, 150) * rise(sec, 1.2)), (0.0, 0.5, gathering(sec, 50, 150)), (0.0, 0.3, souls(sec, (73, 87, 110), rise(sec, 1.4), 0.4)))


@skill("withered_king_axe", "spin", -10.0, 2, ja="大斧が旋回する", en="The great axe spins")
def axe_spin(v):
    return mix((0.0, 1.0, heave(0.95, 0.2, 0.9 + 0.08 * v)), (0.04, 0.3, grind(0.45, 0.8, 30.0) * bump(0.45, 0.18, 0.7)))


@skill("withered_king_axe", "root", -6.5, ja="根が地を走る", en="Roots race ahead")
def axe_root(v):
    return room(mix((0.0, 1.0, blow(0.9, 1.2)), (0.0, 0.6, boom(1.2, 120, 36, 0.28, 3.0)), (0.05, 0.9, creak(1.4, 50, 170) * fall(1.4, 0.05, 0.45)), (0.03, 0.5, rubble(1.2, 28, 0.75))), 0.6, 0.18)


@skill("withered_king_axe", "through", -8.0, ja="渾身の一撃", en="A blow with all its weight")
def axe_through(v):
    return room(mix((0.0, 0.7, heave(0.95, 0.1)), (0.09, 1.0, blow(0.95, 1.5)), (0.09, 0.5, slice_(0.35, 8500, 1300, 0.05)), (0.09, 0.22, shing(0.7, 1900, 9000, 0.15))), 0.4, 0.16)


@skill("withered_king_axe", "break", -7.0, ja="守りを打ち砕く", en="The guard is broken")
def axe_break(v):
    def plank(p):
        return modes(0.09, [(rnd(220, 520) * p, 0.02, 1.0), (rnd(700, 1300) * p, 0.01, 0.5)])
    return room(mix((0.0, 1.0, blow(0.9, 1.3)), (0.0, 0.8, unit(scatter(0.5, 16, plank, 1.8))), (0.01, 0.4, rubble(0.6, 14, 1.0))), 0.4, 0.18)


@skill("withered_king_axe", "bite_miss", -13.0, ja="大斧が空を切る", en="The great axe cuts air")
def axe_miss(v):
    return heave(0.9, 0.06, 1.1)


# ------------------------------------------------------------------ 魂火の杖: soul fire

def soulfire(sec, shape, low=200.0, high=800.0):
    """Fire that is cold and has voices in it."""
    return mix((0.0, 1.0, flame(sec, low, high, 40.0, 18.0) * shape), (0.0, 0.55, souls(sec, (165, 196, 247), shape, 0.5)))


@skill("soulfire_staff", "bolt", -13.0, 3, ja="魂火が飛ぶ", en="Soul fire flies")
def staff_bolt(v):
    sec = 0.5
    return mix((0.0, 1.0, soulfire(sec, bump(sec, 0.07, 0.8), 260 + 20 * v, 900 + 80 * v)), (0.0, 0.7, boom(0.3, 230, 85, 0.05)), (0.0, 0.3, whoosh(0.35, 0.05, 400, 1500)))


@skill("soulfire_staff", "burst", -13.0, 3, ja="魂火が弾ける", en="Soul fire bursts")
def staff_burst(v):
    sec = 0.45
    return mix((0.0, 0.9, blow(0.3, 0.9)), (0.0, 0.8, soulfire(sec, fall(sec, 0.004, 0.09), 250, 1000 + 90 * v)))


@skill("soulfire_staff", "raise", -15.0, ja="杖に魂が集まる", en="Souls gather to the staff")
def staff_raise(v):
    sec = 0.6
    return mix((0.0, 0.9, souls(sec, (147, 175, 220), rise(sec, 1.3), 0.4)), (0.0, 0.5, gathering(sec, 150, 520)))


@skill("soulfire_staff", "heal", -12.0, ja="癒しの火が広がる", en="A healing flame spreads")
def staff_heal(v):
    sec = 1.5
    shape = bump(sec, 0.25, 1.0)
    return room(mix((0.0, 1.0, unit(choir(sec, (262, 330, 392, 523), shape, 6.0))), (0.05, 0.4, unit(glimmer(1.2, 784.0, 9, 1.4, 0.15))), (0.0, 0.3, flame(sec, 200, 600, 25.0, 10.0) * shape)), 0.6, 0.24)


@skill("soulfire_staff", "empower", -10.0, ja="炎の力が宿る", en="Strength of the flame")
def staff_empower(v):
    sec = 1.3
    shape = bump(sec, 0.3, 0.9)
    return room(mix((0.0, 0.8, gathering(0.3, 120, 600)), (0.25, 1.0, unit(choir(sec, (131, 196, 262), shape, 7.0))), (0.25, 0.7, flame(sec, 150, 900, 80.0) * fall(sec, 0.04, 0.35)), (0.25, 0.8, boom(0.6, 160, 55, 0.12))), 0.5, 0.2)


@skill("soulfire_staff", "ring", -7.0, ja="炎の輪が広がる", en="A ring of fire spreads")
def staff_ring(v):
    sec = 1.3
    return room(mix((0.0, 1.0, blow(0.75, 1.0)), (0.0, 1.0, soulfire(sec, fall(sec, 0.03, 0.4), 160, 1100)), (0.01, 0.7, boom(1.0, 140, 42, 0.22))), 0.6, 0.18)


@skill("soulfire_staff", "mark", -13.0, ja="地に魂火が灯る", en="A mark of soul fire")
def staff_mark(v):
    sec = 0.7
    return room(mix((0.0, 1.0, soulfire(sec, rise(sec, 1.5), 180, 600)), (0.0, 0.4, gathering(sec, 100, 420))), 0.4, 0.2)


@skill("soulfire_staff", "pillar", -6.5, ja="魂火の柱が噴き上がる", en="A pillar of soul fire erupts")
def staff_pillar(v):
    sec = 1.6
    return room(mix((0.0, 1.0, blow(0.8, 1.2)), (0.0, 1.0, soulfire(sec, fall(sec, 0.03, 0.5), 140, 1300)), (0.01, 0.8, boom(1.2, 140, 40, 0.3))), 0.6, 0.18)


@skill("soulfire_staff", "burning", -19.0, 2, ja="魂火が燃える", en="Soul fire burns")
def staff_burning(v):
    sec = 0.7
    return soulfire(sec, bump(sec, 0.3, 0.9), 140 + 20 * v, 500 + 60 * v)


# ------------------------------------------------------------------ the thrown ones

def thrown(weapon, weight, ja_name, en_name):
    @sound(W + weapon + ".throw", round(-13.0 + 5.0 * weight, 1), 1, ja=ja_name + "を投げる", en=en_name + " thrown")
    def throw(v):
        return mix((0.0, 1.0, heave(weight, 0.05 + 0.04 * weight, 1.1)), (0.04, 0.35, wind(0.4, 500 - 300 * weight, 1500 - 700 * weight, 0.1)))

    @sound(W + weapon + ".fly", round(-20.0 + 6.0 * weight, 1), 2, ja=ja_name + "が風を切る", en=en_name + " whirls")
    def fly(v):
        return heave(weight, 0.07 + 0.04 * weight, 0.9 + 0.12 * v)

    @sound(W + weapon + ".catch", round(-16.0 + 5.0 * weight, 1), 1, ja=ja_name + "を受け止める", en=en_name + " caught")
    def catch(v):
        return mix((0.0, 0.6, heave(weight, 0.09)), (0.09, 1.0, blow(weight * 0.6, 0.9)))


thrown("prism_hammer", 1.0, "大金槌", "Great hammer")
thrown("umbral_scythe", 0.55, "大鎌", "Scythe")
thrown("sand_king_twinblades", 0.12, "双剣", "Twin blades")
thrown("withered_king_axe", 0.9, "大斧", "Great axe")
