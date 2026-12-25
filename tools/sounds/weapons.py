"""How the other weapons swing and strike. The first number of heave and blow is the weight; the loudness goes with it."""
from book import sound
from kit import *

# name, weight, ticks from the start of the swing until the blow (at most as many as the weapon has), what the swing and the blow are called
W = "weapon."


def swinging(weapon, weight, ticks, ja, en, extra=None, edge=1.0):
    @sound(W + weapon + ".swing", round(-19.0 + 8.0 * weight, 1), 3, ticks=ticks, ja=ja, en=en)
    def make(v):
        lead = ticks * 0.05
        x = heave(weight, lead, edge * (0.94 + 0.06 * v))
        return mix((0.0, 1.0, x), *(extra(v, lead, len(x) / SR) if extra else ()))
    return make


def ringing(v, lead, sec, pitch, ring, share):
    return lead, share, metal(ring * 3, pitch * (1 + 0.05 * v), ring, 0.65)


# ------------------------------------------------------------------ light ones

swinging("sand_king_twinblades", 0.08, 1, "双剣が風を切る", "Twin blades swing", lambda v, lead, sec: [(0.0, 0.25, air(sec, 2600.0, 0.4) * bump(sec, lead, 0.5))], 1.15)


@sound(W + "sand_king_twinblades.hit", -13.5, 3, ja="双剣が斬る", en="Twin blades cut")
def twin_hit(v):
    return mix((0.0, 1.0, blow(0.06, 1.2)), (0.0, 0.25, metal(0.18, 1700 + 200 * v, 0.04, 0.6)), (0.01, 0.35, air(0.16, 2000.0, 0.7) * fall(0.16, 0.004, 0.04)))  # sand trickles


swinging("mist_longbow", 0.14, 2, "弓で払う", "Longbow sweeps")


@sound(W + "mist_longbow.hit", -13.0, 3, ja="弓で打つ", en="Longbow strikes")
def bow_hit(v):
    wood = modes(0.2, [(330 + 25 * v, 0.03, 1.0), (760, 0.018, 0.6), (1350, 0.010, 0.3)])
    return mix((0.0, 1.0, blow(0.14, 0.8)), (0.0, 0.7, unit(wood)))


swinging("verdant_whip", 0.18, 3, "鞭がしなる", "Whip swishes", None, 0.9)


@sound(W + "verdant_whip.hit", -10.0, 3, ja="鞭が打つ", en="Whip cracks")
def whip_hit(v):
    # the tip is faster than sound: no weight, but a crack that hurts
    return room(mix((0.0, 1.0, click(0.003, 900, 6000)), (0.0, 1.0, drive(air(0.12, curve(0.12, (0, 3400 + 200 * v), (0.12, 700), log=True), 0.9) * fall(0.12, 0.0005, 0.016), 3.0)), (0.0, 0.45, blow(0.2))), 0.3, 0.16)


@sound(W + "verdant_whip.tip", -7.0, 2, ja="鞭の先が炸裂する", en="Tip of the whip cracks")
def whip_tip(v):
    return room(mix((0.0, 1.0, click(0.004, 700, 6000)), (0.0, 1.2, drive(air(0.2, curve(0.2, (0, 2900 + 250 * v), (0.2, 420), log=True), 1.0) * fall(0.2, 0.0005, 0.03), 4.0)), (0.0, 0.7, blow(0.45, 1.2))), 0.5, 0.2)


# ------------------------------------------------------------------ in between

swinging("poseidon_trident", 0.42, 3, "三叉槍が突き出される", "Trident thrusts",
         lambda v, lead, sec: [(0.0, 0.35, air(sec, 700 * 2 ** wander(sec, 22.0, -0.7, 0.7), 0.35) * bump(sec, lead * 1.2, 0.8))], 1.1)


@sound(W + "poseidon_trident.hit", -10.5, 3, ja="三叉槍が貫く", en="Trident pierces")
def trident_hit(v):
    splash = air(0.6, curve(0.6, (0, 1500), (0.6, 420), log=True), 0.8) * bump(0.6, 0.07, 0.9)
    return room(mix((0.0, 1.0, blow(0.44, 1.1)), (0.01, 0.45, splash), (0.0, 0.25, metal(0.5, 760 + 60 * v, 0.12, 0.65))), 0.25, 0.12)


swinging("umbral_scythe", 0.55, 4, "大鎌がうなる", "Scythe sweeps",
         lambda v, lead, sec: [(0.0, 0.28, choir(sec, (131, 156, 196), bump(sec, lead, 0.7), 9.0)), ringing(v, lead, sec, 540, 0.2, 0.13)])


@sound(W + "umbral_scythe.hit", -9.5, 3, ja="大鎌が刈る", en="Scythe reaps")
def scythe_hit(v):
    return room(mix((0.0, 1.0, blow(0.55)), (0.0, 0.45, whoosh(0.3, 0.02, 2200, 500, 0.6)), (0.0, 0.25, metal(0.7, 520 + 40 * v, 0.22, 0.68)), (0.04, 0.22, choir(0.7, (98, 117, 147), fall(0.7, 0.02, 0.2), 9.0))), 0.35, 0.15)


# ------------------------------------------------------------------ heavy ones

swinging("sun_greatsword", 0.80, 7, "大剣が空気を押しのける", "Greatsword heaves",
         lambda v, lead, sec: [(0.0, 0.3, unit(air(sec, 260.0, 0.5) * wander(sec, 40.0) ** 2) * bump(sec, lead, 0.8)), ringing(v, lead, sec, 330, 0.3, 0.12)])


@sound(W + "sun_greatsword.hit", -7.0, 3, ja="大剣が叩き斬る", en="Greatsword crashes down")
def sun_hit(v):
    flame = air(0.9, curve(0.9, (0, 900), (0.9, 260), log=True), 0.8) * bump(0.9, 0.09, 0.9) * (0.5 + 0.5 * wander(0.9, 26.0))
    return room(mix((0.0, 1.0, blow(0.8, 1.1)), (0.0, 0.42, metal(1.1, 270 + 18 * v, 0.32, 0.72)), (0.03, 0.4, flame)), 0.45, 0.16)


swinging("withered_king_axe", 0.90, 8, "大斧が唸りをあげる", "Great axe heaves", lambda v, lead, sec: [(0.0, 0.25, grind(sec, 0.9, 26) * bump(sec, lead, 0.8))], 0.9)


@sound(W + "withered_king_axe.hit", -6.5, 3, ja="大斧が叩き割る", en="Great axe cleaves")
def axe_hit(v):
    split = scatter(0.5, 12, lambda p: modes(0.06, [(rnd(260, 620), 0.014, 1.0), (rnd(800, 1500), 0.007, 0.4)]))  # wood and bone give way
    return room(mix((0.0, 1.0, blow(0.92, 1.2)), (0.01, 0.6, unit(split)), (0.0, 0.3, metal(0.6, 215 + 14 * v, 0.16, 0.7))), 0.5, 0.17)


swinging("prism_hammer", 1.0, 7, "大金槌が重くうなる", "Great hammer heaves", None, 0.85)


def crystal(v, sec=1.0):
    return modes(sec, [((392 + 24 * v) * r, 0.22 / r ** 0.6, 0.8 ** i) for i, r in enumerate((1.0, 2.32, 3.87, 5.1))])


@sound(W + "prism_hammer.hit", -6.0, 3, ja="大金槌が打ち砕く", en="Great hammer crushes")
def hammer_hit(v):
    return room(mix((0.0, 1.0, blow(1.0)), (0.0, 0.32, unit(crystal(v))), (0.02, 0.4, stone(0.4, 0.6)), (0.06, 0.25, shatter(0.7, 12, 0.7))), 0.55, 0.18)


@sound(W + "prism_hammer.smash", -4.5, 1, ja="大金槌が大地を割る", en="Great hammer splits the ground")
def hammer_smash(v):
    shock = air(1.6, curve(1.6, (0, 500), (1.6, 90), log=True), 0.8) * bump(1.6, 0.16, 0.9)
    return room(mix((0.0, 1.0, blow(1.0, 1.3)), (0.012, 1.0, boom(1.8, 130, 34, 0.42, 3.0)), (0.0, 0.5, stone(0.5, 0.45, 1.4)), (0.03, 0.6, rubble(1.7, 40, 0.75)),
                    (0.04, 0.6, shock), (0.03, 0.3, shatter(1.3, 24, 0.7))), 0.8, 0.22)
