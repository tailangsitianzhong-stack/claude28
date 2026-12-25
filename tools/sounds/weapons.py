"""How the other weapons swing and strike. The first number of heave and blow is the weight; the loudness goes with it."""
from keen import *

# name, weight, ticks from the start of the swing until the blow (at most as many as the weapon has), what the swing and the blow are called
W = "weapon."


def swinging(weapon, weight, ticks, ja, en, extra=None, edge=1.0):
    @sound(W + weapon + ".swing", round(-19.0 + 8.0 * weight, 1), 3, ticks=ticks, ja=ja, en=en)
    def make(v):
        lead = ticks * 0.05
        x = heave(weight, lead, edge * (0.94 + 0.06 * v))
        return mix((0.0, 1.0, x), *(extra(v, lead, len(x) / SR) if extra else ()))
    return make


def ringing(v, lead, low, ring, share):
    """The blade sings as it comes past: high steel, never one note."""
    return max(0.0, lead - 0.03), share, shing(ring * 4, low * (1 + 0.05 * v), 11000.0, ring) * np.minimum(1, clock(ring * 4) / 0.03)


# ------------------------------------------------------------------ light ones

swinging("sand_king_twinblades", 0.08, 1, "双剣が風を切る", "Twin blades swing", lambda v, lead, sec: [ringing(v, lead, 4200, 0.05, 0.22)], 1.2)


@sound(W + "sand_king_twinblades.hit", -13.5, 3, ja="双剣が斬る", en="Twin blades cut")
def twin_hit(v):
    return mix((0.0, 1.0, blow(0.10, 1.2)), (0.0, 0.5, slice_(0.14, 10500 - 700 * v, 3600, 0.018)), (0.001, 0.30, shing(0.25, 3900 + 250 * v, 12000, 0.05)), (0.01, 0.25, sparkle(0.16, 1400, 0.04)))  # sand trickles


swinging("mist_longbow", 0.14, 2, "弓で払う", "Longbow sweeps")


@sound(W + "mist_longbow.hit", -13.0, 3, ja="弓で打つ", en="Longbow strikes")
def bow_hit(v):
    wood = modes(0.2, [(330 + 25 * v, 0.03, 1.0), (760, 0.018, 0.6), (1350, 0.010, 0.3)])
    return mix((0.0, 1.0, blow(0.16, 1.0)), (0.0, 0.55, unit(wood)), (0.0, 0.3, slice_(0.1, 7500, 2600, 0.014)))


swinging("verdant_whip", 0.18, 3, "鞭がしなる", "Whip swishes", None, 0.9)


@sound(W + "verdant_whip.hit", -10.0, 3, ja="鞭が打つ", en="Whip cracks")
def whip_hit(v):
    # the tip is faster than sound: no weight, but a crack that hurts
    return room(mix((0.0, 1.0, snap(1.4)), (0.0, 0.7, slice_(0.18, 9500 + 400 * v, 2300, 0.022)), (0.0, 0.6, blow(0.2, 1.2)), (0.006, 0.3, snap()), (0.004, 0.2, sparkle(0.15, 1500, 0.03))), 0.3, 0.16)


@sound(W + "verdant_whip.tip", -7.0, 2, ja="鞭の先が炸裂する", en="Tip of the whip cracks")
def whip_tip(v):
    return room(mix((0.0, 1.2, snap(1.6)), (0.0, 0.8, slice_(0.22, 10000 + 500 * v, 1900, 0.022)), (0.0, 0.7, blow(0.45, 1.2)), (0.005, 0.5, snap(1.2)), (0.006, 0.3, sparkle(0.3, 1600, 0.06))), 0.5, 0.2)


# ------------------------------------------------------------------ in between

swinging("poseidon_trident", 0.42, 3, "三叉槍が突き出される", "Trident thrusts",
         lambda v, lead, sec: [(0.0, 0.35, air(sec, 700 * 2 ** wander(sec, 22.0, -0.7, 0.7), 0.35) * bump(sec, lead * 1.2, 0.8))], 1.1)


@sound(W + "poseidon_trident.hit", -10.5, 3, ja="三叉槍が貫く", en="Trident pierces")
def trident_hit(v):
    splash = air(0.6, curve(0.6, (0, 6500), (0.12, 3000), (0.6, 1300), log=True), 0.9) * bump(0.6, 0.03, 0.9)
    return room(mix((0.0, 1.0, blow(0.40, 1.2)), (0.0, 0.4, slice_(0.12, 9500, 3400, 0.014)), (0.006, 0.34, splash), (0.0, 0.26, shing(0.6, 2900 + 200 * v, 10000, 0.14)), (0.02, 0.2, sparkle(0.4, 700, 0.1))), 0.25, 0.12)


swinging("umbral_scythe", 0.55, 4, "大鎌がうなる", "Scythe sweeps",
         lambda v, lead, sec: [(0.0, 0.18, choir(sec, (196, 233, 294), bump(sec, lead, 0.5), 9.0)), ringing(v, lead, 2900, 0.12, 0.26)])


@sound(W + "umbral_scythe.hit", -9.5, 3, ja="大鎌が刈る", en="Scythe reaps")
def scythe_hit(v):
    return room(mix((0.0, 1.0, blow(0.5, 1.2)), (0.0, 0.6, slice_(0.3, 9000, 1900, 0.035)), (0.0, 0.34, shing(0.8, 2500 + 160 * v, 10000, 0.18)), (0.05, 0.14, choir(0.6, (147, 175, 220), fall(0.6, 0.03, 0.15), 9.0))), 0.35, 0.15)


# ------------------------------------------------------------------ heavy ones

swinging("sun_greatsword", 0.80, 7, "大剣が空気を押しのける", "Greatsword heaves",
         lambda v, lead, sec: [(0.0, 0.25, crackle(sec, 260.0) * bump(sec, lead, 0.5)), ringing(v, lead, 2300, 0.16, 0.24)])


@sound(W + "sun_greatsword.hit", -7.0, 3, ja="大剣が叩き斬る", en="Greatsword crashes down")
def sun_hit(v):
    flame = air(0.8, curve(0.8, (0, 3600), (0.8, 900), log=True), 0.9) * bump(0.8, 0.06, 0.8) * (0.4 + 0.6 * wander(0.8, 30.0))
    return room(mix((0.0, 1.0, blow(0.8, 1.3)), (0.0, 0.5, slice_(0.3, 8000, 1500, 0.035)), (0.0, 0.32, shing(1.0, 2100 + 120 * v, 9500, 0.22)), (0.02, 0.26, flame), (0.02, 0.25, crackle(0.6, 300.0) * fall(0.6, 0.01, 0.15))), 0.45, 0.16)


swinging("withered_king_axe", 0.90, 8, "大斧が唸りをあげる", "Great axe heaves", lambda v, lead, sec: [(0.0, 0.25, grind(sec, 1.6, 26) * bump(sec, lead, 0.5)), ringing(v, lead, 2000, 0.10, 0.14)], 1.0)


@sound(W + "withered_king_axe.hit", -4.5, 3, ja="大斧が叩き割る", en="Great axe cleaves")
def axe_hit(v):
    split = scatter(0.5, 12, lambda p: mix((0.0, 0.7, modes(0.06, [(rnd(420, 900), 0.010, 1.0), (rnd(1500, 3200), 0.006, 0.7)])), (0.0, 0.6, snap())))  # wood and bone give way
    return room(mix((0.0, 1.0, blow(0.92, 1.15)), (0.0, 0.5, slice_(0.25, 7500, 1300, 0.03)), (0.008, 0.40, unit(split)), (0.0, 0.2, shing(0.6, 1900 + 100 * v, 8500, 0.12))), 0.5, 0.17)


swinging("prism_hammer", 1.0, 7, "大金槌が重くうなる", "Great hammer heaves", None, 0.95)


def crystal(v, sec=1.0):
    return modes(sec, [((880 + 50 * v) * r, 0.24 / r ** 0.5, 0.86 ** i) for i, r in enumerate((1.0, 1.51, 2.32, 3.13, 3.87, 5.1, 6.7))])


@sound(W + "prism_hammer.hit", -6.0, 3, ja="大金槌が打ち砕く", en="Great hammer crushes")
def hammer_hit(v):
    return room(mix((0.0, 1.0, blow(1.0, 1.4)), (0.0, 0.18, unit(crystal(v))), (0.004, 0.35, stone(0.4, 0.9)), (0.012, 0.5, shatter(0.8, 18, 0.8)), (0.01, 0.3, sparkle(0.6, 900, 0.14, 3000))), 0.55, 0.18)


@sound(W + "prism_hammer.smash", -4.5, 1, ja="大金槌が大地を割る", en="Great hammer splits the ground")
def hammer_smash(v):
    blast = air(1.4, curve(1.4, (0, 5200), (0.3, 1500), (1.4, 300), log=True), 0.9) * fall(1.4, 0.004, 0.22)
    return room(mix((0.0, 1.2, blow(1.0, 1.6)), (0.014, 1.0, boom(1.6, 130, 36, 0.36)), (0.0, 0.4, stone(0.5, 0.7, 1.4)), (0.03, 0.5, rubble(1.7, 44, 0.9)),
                    (0.0, 0.5, blast), (0.012, 0.5, shatter(1.3, 30, 0.8)), (0.0, 0.25, unit(crystal(0, 1.2)))), 0.8, 0.22)
