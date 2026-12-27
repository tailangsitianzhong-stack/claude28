"""
What only one of the ordinary monsters does (or those who share a way of fighting), what their shots sound like where they
hit, and the things in the dungeons that shoot, ring and break.
"""
import kit
from kit import *
from book import sound
from keen import snap, shing
from skills import creak, flame, gathering, sand, souls, water, wind
from families import T, bubbles, chitter, cry, gears, plates, wet


def tell(name, ticks, ja, en, level="tell"):
    """Warnings grow until the blow falls."""
    return sound("monster." + name + ".tell", level, 1, ticks=ticks, ja=ja, en=en)


def blow(name, ja, en, level=-11.5, variants=2):
    return sound("monster." + name + ".blow", level, variants, ja=ja, en=en)


def one(name, ja, en, level=-11.5, variants=1, natural=False):
    return sound("monster." + name, level, variants, ja=ja, en=en, natural=natural)


def hit_(*parts, wetness=0.15, tail=0.3):
    return room(mix(*parts), tail, wetness)


def swing(v, low=260, high=900, size_=0.3):
    return kit.whoosh(size_, 0.05, low + 30 * v, high + 70 * v, 0.6, 0.5)


def shot(sec, v, low=600, high=2600):
    return kit.whoosh(sec, 0.04, low + 80 * v, high + 150 * v, 0.45)


def twang(sec, pitch, ring):
    return unit(modes(sec, [(pitch * k, ring / k ** 0.6, 1.0 / k) for k in range(1, 8)], 0.003))


# ------------------------------------------------------------------ healers and the winged ones

@tell("acolyte.heal", 14, "祈りの声が高まる", "A prayer rises")
def heal_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, kit.choir(sec, (294, 370, 440), rise(sec, 1.3), 6.0)), (0.0, 0.4, kit.glimmer(sec, 880.0, 10, 0.6, 0.1) * rise(sec, 1.0)))


@blow("acolyte.heal", "癒しの光が降りる", "Healing light falls", -13.0)
def heal_blow(v):
    return room(mix((0.0, 1.0, kit.glimmer(0.8, 1046.0 * (1 + 0.1 * v), 14, 1.8, 0.18)), (0.0, 0.7, kit.choir(0.7, (440, 554, 659), fall(0.7, 0.02, 0.2), 7.0))), 0.45, 0.2)


@tell("winding_mender.heal", 14, "ぜんまいが巻かれる", "A spring is wound")
def wind_tell(v):
    sec = 14 * T
    return mix((0.0, 1.0, kit.ratchet(sec, 10, 24, 1.3, 1.4)), (0.0, 0.35, kit.choir(sec, (523, 659), rise(sec, 1.6), 8.0)))


@blow("winding_mender.heal", "ぜんまいが直す", "The spring mends", -13.0)
def wind_blow(v):
    return room(mix((0.0, 0.8, kit.bell(0.7, 1046.0 + 60 * v, 0.2)), (0.03, 0.7, kit.glimmer(0.6, 880.0, 10, 1.8, 0.14)), (0.0, 0.5, gears(0.25, 6, 1.4))), 0.3, 0.14)


@tell("seraph.slash", 9, "大きな刃が引かれる", "A great blade is drawn back", "big_tell")
def seraph_slash_tell(v):
    sec = 9 * T
    return mix((0.0, 1.0, kit.scrape(sec, 700, 2800) * rise(sec, 2.0)), (0.0, 0.5, wind(sec, 200, 800, sec * 0.9) * rise(sec, 1.4)))


@blow("seraph.slash", "大きな刃が薙ぎ払う", "A great blade sweeps", -8.5)
def seraph_slash_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 200, 900, 0.45)), (0.04, 0.9, kit.blow(0.8, 1.2)), (0.05, 0.35, shing(0.8, 1900 + 120 * v, 8500, 0.2)))


@tell("seraph.judgment", 17, "裁きの力が集まる", "Judgment gathers", "big_tell")
def judgment_tell(v):
    sec = 17 * T
    return mix((0.0, 1.0, gathering(sec, 130, 700) * rise(sec, 1.2)), (0.0, 0.7, kit.choir(sec, (220, 277, 330), rise(sec, 2.0), 9.0)))


@blow("seraph.judgment", "裁きが解き放たれる", "Judgment is let loose", -9.0, 1)
def judgment_blow(v):
    return hit_((0.0, 0.8, gathering(0.3, 700, 150)), (0.05, 0.7, kit.glimmer(0.7, 740.0, 12, 1.6, 0.14)), (0.0, 0.8, kit.boom(0.5, 170, 60, 0.1)), tail=0.5, wetness=0.18)


@one("seraph.judgment.crash", "裁きが地を打つ", "Judgment strikes the ground", -8.0, 2)
def judgment_crash(v):
    return hit_((0.0, 0.5, snap(1.2)), (0.0, 1.0, kit.blow(0.85, 1.2)), (0.01, 0.8, kit.boom(1.0, 120, 36, 0.3)), (0.03, 0.6, kit.rubble(0.8, 16, 0.9)), tail=0.5, wetness=0.18)


@one("storm_big.judgment.crash", "雷が落ちる", "Lightning strikes", -7.5, 2)
def storm_crash(v):
    return hit_((0.0, 0.9, kit.crack(0.6, 6, 0.08, 1.1)), (0.0, 0.8, kit.blow(0.8, 1.2)), (0.02, 0.7, kit.arc(0.7, 100.0, 0.5) * fall(0.7, 0.005, 0.2)), (0.04, 0.8, kit.boom(0.9, 110, 38, 0.25)), tail=0.5, wetness=0.15)


@one("crystal_big.judgment.crash", "水晶が突き出して砕ける", "Crystal bursts from the ground", -8.0, 2)
def crystal_crash(v):
    return hit_((0.0, 0.5, snap()), (0.0, 0.9, kit.blow(0.8, 1.0)), (0.0, 0.9, kit.shatter(1.0, 30, 1.1 + 0.1 * v)), (0.04, 0.5, kit.rubble(0.7, 12, 1.1)), tail=0.5, wetness=0.18)


@tell("ocean_seraph.thrust", 8, "三叉の槍が引かれる", "A trident is drawn back", "big_tell")
def thrust_tell(v):
    sec = 8 * T
    return mix((0.0, 1.0, bubbles(sec, 22, 0.8) * rise(sec, 1.4)), (0.0, 0.6, kit.scrape(sec, 800, 2600) * rise(sec, 2.0)))


@blow("ocean_seraph.thrust", "槍が水を裂いて突く", "A spear thrusts through water", -8.5)
def thrust_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 500, 2400, 0.3)), (0.03, 0.8, water(0.4, 0.4)), (0.04, 0.8, kit.blow(0.7, 1.1)))


@tell("ocean_seraph.tide", 17, "潮が持ち上がる", "The tide rises", "big_tell")
def tide_tell(v):
    sec = 17 * T
    return mix((0.0, 1.0, kit.air(sec, curve(sec, (0, 250), (sec, 2800), log=True), 0.85) * rise(sec, 1.6)), (0.0, 0.7, bubbles(sec, 40, 0.6) * rise(sec, 1.2)), (0.0, 0.35, kit.choir(sec, (110, 165), rise(sec, 2.0), 7.0)))


@blow("ocean_seraph.tide", "大波が打ちつける", "A great wave crashes", -8.0, 1)
def tide_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, water(1.2, 0.9)), (0.03, 0.9, kit.boom(1.0, 110, 40, 0.28)), (0.1, 0.6, water(0.9, 0.5)), tail=0.5, wetness=0.2)


# ------------------------------------------------------------------ the blood ones

@tell("blood_seraph.reap", 11, "血の鎌が振りかぶられる", "A blood scythe is raised", "big_tell")
def reap_tell(v):
    sec = 11 * T
    return mix((0.0, 1.0, wet(sec, 16, 0.7) * rise(sec, 1.4)), (0.0, 0.5, kit.scrape(sec, 700, 2400) * rise(sec, 2.0)))


@blow("blood_seraph.reap", "血の鎌が飛ぶ", "The blood scythe flies", -9.0)
def reap_blow(v):
    return hit_((0.0, 1.0, swing(v, 220, 900, 0.5)), (0.02, 0.7, shing(0.6, 1700 + 120 * v, 7500, 0.16)), (0.03, 0.5, wet(0.35, 9, 1.0)))


@one("blood_seraph.reap.sweep", "鎌が回って戻る", "The scythe spins", -16.0, 3)
def reap_sweep(v):
    return mix((0.0, 1.0, kit.whoosh(0.22, 0.08, 300 + 40 * v, 1100 + 70 * v, 0.5)))


@tell("blood_seraph.bloom", 22, "血の花が閉じる", "The blood bloom closes", "big_tell")
def bloom_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, wet(sec, 40, 0.6) * rise(sec, 1.3)), (0.0, 0.8, kit.choir(sec, (131, 139, 196), rise(sec, 2.0), 9.0)), (0.0, 0.5, creak(sec, 70, 200) * rise(sec, 1.0)))


@one("blood_seraph.bloom.wrap", "翼が身を包む", "Wings close over it", -14.0)
def bloom_wrap(v):
    return hit_((0.0, 1.0, wet(0.3, 8, 0.7)), (0.0, 0.5, kit.shatter(0.3, 6, 1.0)))


@blow("blood_seraph.bloom", "血晶の刃が花開く", "Blades of blood crystal burst open", -7.5, 1)
def bloom_blow(v):
    return hit_((0.0, 0.5, snap(1.2)), (0.0, 1.0, kit.shatter(1.1, 40, 0.9)), (0.0, 0.8, kit.blow(0.9, 1.2)), (0.02, 0.8, wet(0.6, 20, 0.8)), (0.02, 0.6, kit.boom(0.8, 130, 44, 0.2)), tail=0.45)


@one("blood.erupt", "血晶が地面から突き出す", "Blood crystal erupts", -13.0, 3)
def erupt(v):
    return hit_((0.0, 0.8, kit.shatter(0.45, 12, 1.0 + 0.1 * v)), (0.0, 0.7, wet(0.3, 8, 1.1)), (0.0, 0.5, kit.stone(0.2, 0.8 + 0.1 * v)), wetness=0.12)


@one("blood_soldier.burst.gather", "血晶が震える", "Blood crystal trembles", -15.0)
def blood_gather(v):
    return mix((0.0, 1.0, kit.shatter(0.9, 16, 1.8) * rise(0.9, 1.4)), (0.0, 0.6, gathering(0.9, 200, 1100) * rise(0.9, 1.0)))


@tell("blood_golem.attack", 17, "鎖が唸りを上げる", "Chains whirl", "big_tell")
def chain_tell(v):
    sec = 17 * T
    links = unit(kit.clutter(sec, 40, lambda p: kit.clank(0.08, rnd(1300, 2400), rnd(0.008, 0.02), 0.85), 0.7, 3600.0))
    return mix((0.0, 1.0, links * rise(sec, 1.2)), (0.0, 0.8, wind(sec, 180, 900, sec * 0.9) * rise(sec, 1.4)), (0.0, 0.4, wet(sec, 16, 0.6) * rise(sec, 1.0)))


@one("blood_golem.attack.grab", "鎖が絡め取る", "A chain seizes", -10.0)
def chain_grab(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, plates(0.3, 14, 1.4)), (0.02, 0.8, kit.clank(0.4, 560, 0.08, 0.75, 1.2)))


@blow("blood_golem.attack", "鎖が地を打つ", "A chain slams down", -7.0)
def chain_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, kit.blow(0.95, 1.2)), (0.02, 0.8, plates(0.5, 14, 0.8 + 0.05 * v)), (0.02, 0.8, kit.boom(0.9, 110, 36, 0.25)), (0.03, 0.6, wet(0.4, 10, 0.8)))


# ------------------------------------------------------------------ the beast of the ember fortress

@tell("ember_siege_beast.gore", 12, "巨獣が頭を下げる", "The beast lowers its head", "big_tell")
def gore_tell(v):
    sec = 12 * T
    return mix((0.0, 1.0, cry(sec, ((0, 46), (sec, 82)), 340, 720, 1600, rise(sec, 1.3), 0.75, 0.5)), (0.0, 0.5, flame(sec, 160, 700, 100.0) * rise(sec, 1.4)))


@blow("ember_siege_beast.gore", "角が突き上げる", "The horns toss up", -7.5)
def gore_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 180, 620, 0.35)), (0.04, 0.9, kit.blow(1.0, 1.1)), (0.05, 0.8, kit.boom(0.8, 120, 40, 0.2)))


@tell("ember_siege_beast.stomp", 18, "巨獣が前脚を上げる", "The beast raises its foot", "big_tell")
def stomp_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, cry(sec, ((0, 40), (sec, 100)), 300, 640, 1400, rise(sec, 1.5), 0.75, 0.45)), (0.0, 0.6, flame(sec, 120, 620, 120.0) * rise(sec, 1.6)), (0.0, 0.5, kit.grind(sec, 0.7, 22) * rise(sec, 1.2)))


@blow("ember_siege_beast.stomp", "巨獣が溶岩を踏み砕く", "The beast stamps out lava", -6.5)
def stomp_blow(v):
    return hit_((0.0, 0.5, snap(1.2)), (0.0, 1.0, kit.blow(1.0, 1.3)), (0.01, 1.0, kit.boom(1.4, 130, 34, 0.4)), (0.02, 0.8, flame(0.9, 160, 1300, 180.0) * fall(0.9, 0.005, 0.25)), (0.03, 0.6, kit.rubble(1.0, 26, 0.8)), tail=0.5, wetness=0.18)


@tell("ember_siege_beast.cannon", 20, "巨獣の砲が炎を溜める", "The beast's cannon fills with fire", "big_tell")
def cannon_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, flame(sec, 90, 1000, 170.0) * rise(sec, 2.0)), (0.0, 0.6, gathering(sec, 70, 420) * rise(sec, 1.2)), (0.0, 0.4, kit.ratchet(sec, 6, 14, 0.5, 1.2, 0.3)))


@blow("ember_siege_beast.cannon", "巨獣の砲が火を吐く", "The beast's cannon fires", -6.5)
def cannon_blow(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, kit.boom(1.1, 190, 45, 0.22)), (0.0, 0.9, flame(0.7, 200, 1800, 200.0) * fall(0.7, 0.002, 0.12)), (0.0, 0.7, kit.blow(1.0, 1.0)), tail=0.45, wetness=0.15)


@one("ember_shell.hit", "火の弾が破裂する", "A fire shell bursts", -7.5, 2)
def shell_hit(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, kit.boom(0.9, 150, 40, 0.24)), (0.0, 0.8, flame(0.9, 140, 1500, 200.0) * fall(0.9, 0.003, 0.22)), (0.02, 0.6, kit.rubble(0.7, 18, 0.9)), tail=0.5, wetness=0.18)


# ------------------------------------------------------------------ rushes and leaps

@tell("storm_soldier.dash", 10, "雷が脚に溜まる", "Lightning gathers in the legs")
def dash_tell(v):
    sec = 10 * T
    return mix((0.0, 1.0, kit.arc(sec, 100.0, 0.55, 900.0, 3800.0) * rise(sec, 1.8)), (0.0, 0.4, kit.air(sec, curve(sec, (0, 300), (sec, 2400), log=True), 0.6) * rise(sec, 2.0)))


@blow("storm_soldier.dash", "紫電となって駆ける", "It rushes like lightning", -11.5)
def dash_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, swing(v, 500, 3400, 0.3)), (0.01, 0.45, kit.band(kit.crack(0.25, 3, 0.04, 1.2), None, 7000.0)), (0.02, 0.4, kit.arc(0.35, 130.0, 0.45) * fall(0.35, 0.002, 0.1)))


@one("storm_golem.attack.shock", "電気の波が広がる", "A wave of electricity spreads", -12.0, 2)
def golem_shock(v):
    return hit_((0.0, 1.0, kit.arc(0.8, 80.0 + 10 * v, 0.4, 500.0, 3000.0) * fall(0.8, 0.02, 0.25)), (0.0, 0.5, kit.air(0.8, curve(0.8, (0, 1600), (0.8, 250), log=True), 0.7) * fall(0.8, 0.03, 0.25)), wetness=0.12)


@tell("mist_stalker.leap", 16, "霧の獣が身を沈める", "A mist beast crouches")
def stalker_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, creak(sec, 70, 240) * rise(sec, 1.1)), (0.0, 0.5, wind(sec, 250, 1200, sec * 0.9) * rise(sec, 1.4)))


@tell("mire_crawler.leap", 16, "蟲が跳ぶ構えを取る", "A crawler coils to leap")
def crawler_tell(v):
    sec = 16 * T
    return mix((0.0, 1.0, chitter(sec, 40, 0.8) * rise(sec, 1.2)), (0.0, 0.6, cry(sec, ((0, 180), (sec, 420)), 900, 1900, 3200, rise(sec, 1.6), 0.8, 0.8, 0.1)))


@one("mist_stalker.leap.go", "霧の獣が跳ぶ", "A mist beast leaps", -13.0)
def stalker_go(v):
    return mix((0.0, 1.0, kit.whoosh(0.35, 0.08, 300, 1600, 0.5)), (0.0, 0.5, creak(0.25, 180, 300) * fall(0.25, 0.01, 0.07)))


@one("mire_crawler.leap.go", "蟲が跳びかかる", "A crawler leaps", -13.0)
def crawler_go(v):
    return mix((0.0, 1.0, kit.whoosh(0.3, 0.07, 500, 2400, 0.5)), (0.0, 0.7, chitter(0.25, 14, 1.3)))


@blow("mist_stalker.leap", "霧の獣が襲いかかる", "A mist beast pounces", -11.0)
def stalker_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(0.55)), (0.0, 0.7, kit.stone(0.2, 1.1 + 0.1 * v)), (0.0, 0.4, wind(0.3, 500, 1800, 0.05)))


@blow("mire_crawler.leap", "毒牙が突き立つ", "Venomous fangs sink in", -11.0)
def crawler_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(0.55)), (0.0, 0.8, chitter(0.2, 10, 0.9)), (0.01, 0.9, wet(0.3, 9, 1.3)))


@tell("abyss_knight.charge", 12, "騎士が突進の構えを取る", "The knight readies its charge", "big_tell")
def knight_charge_tell(v):
    sec = 12 * T
    return mix((0.0, 1.0, cry(sec, ((0, 52), (sec, 110)), 360, 700, 1800, rise(sec, 1.4), 0.7, 0.45)), (0.0, 0.7, plates(sec, 16, 0.8) * rise(sec, 1.0)), (0.0, 0.4, souls(sec, (98, 146.8), rise(sec, 1.8), 0.6)))


@blow("abyss_knight.charge", "騎士が突進する", "The knight charges", -7.5, 1)
def knight_charge_blow(v):
    return hit_((0.0, 1.0, kit.whoosh(0.8, 0.15, 150, 900, 0.7, 0.8)), (0.02, 0.7, plates(0.6, 14, 0.8)), (0.0, 0.8, kit.boom(0.6, 110, 45, 0.15)))


@tell("antler_keeper.charge", 18, "角の番人が地を掻く", "The antler keeper paws the ground", "big_tell")
def keeper_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, cry(sec, ((0, 44), (sec * 0.5, 120), (sec, 96)), 340, 700, 1500, rise(sec, 1.0), 0.65, 0.35)), (0.0, 0.7, kit.grind(sec, 0.9, 16) * rise(sec, 1.1)), (0.0, 0.4, creak(sec, 70, 180) * rise(sec, 1.4)))


@blow("antler_keeper.charge", "角の番人が突進する", "The antler keeper charges", -7.5, 1)
def keeper_blow(v):
    return hit_((0.0, 1.0, kit.whoosh(0.8, 0.15, 130, 800, 0.7, 0.8)), (0.02, 0.8, kit.boom(0.7, 120, 45, 0.16)), (0.03, 0.6, creak(0.5, 100, 260) * fall(0.5, 0.01, 0.16)))


# ------------------------------------------------------------------ spells and traps

@tell("abyss_priest.cast", 18, "深淵の呪文が唱えられる", "A spell of the abyss is chanted")
def cast_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, souls(sec, (110, 130.8, 164.8), rise(sec, 1.3), 0.7)), (0.0, 0.7, cry(sec, ((0, 90), (sec * 0.5, 130), (sec, 165)), 320, 650, 1500, rise(sec, 1.4), 0.3, 0.5, 0.4)))


@blow("abyss_priest.cast", "呪いが放たれる", "The curse is let loose", -10.0)
def cast_blow(v):
    return hit_((0.0, 1.0, souls(0.8, (146.8, 220, 164.8 + 8 * v), fall(0.8, 0.01, 0.2), 0.8)), (0.0, 0.7, kit.air(0.6, curve(0.6, (0, 2400), (0.6, 300), log=True), 0.8) * fall(0.6, 0.005, 0.16)), tail=0.5, wetness=0.2)


@tell("mist_dancer.fade", 8, "踊り子が霧に溶ける", "The dancer melts into mist")
def fade_tell(v):
    sec = 8 * T
    return mix((0.0, 1.0, wind(sec, 500, 3000, sec * 0.9) * rise(sec, 1.0)), (0.0, 0.5, kit.glimmer(sec, 1174.0, 8, 0.6, 0.08) * rise(sec, 0.8)))


@blow("mist_dancer.fade", "踊り子が姿を消す", "The dancer vanishes", -13.0, 1)
def fade_blow(v):
    return mix((0.0, 1.0, wind(0.45, 2800, 500, 0.02) * fall(0.45, 0.005, 0.12)), (0.0, 0.6, kit.glimmer(0.5, 1318.0, 10, 1.8, 0.1)))


@tell("resin_weaver.weave", 18, "樹脂が糸を引く", "Resin draws into threads")
def weave_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, wet(sec, 34, 1.3) * rise(sec, 1.1)), (0.0, 0.6, chitter(sec, 24, 1.2) * rise(sec, 1.2)), (0.0, 0.35, creak(sec, 120, 320) * rise(sec, 1.6)))


@blow("resin_weaver.weave", "粘る樹脂が降る", "Sticky resin rains down", -11.0)
def weave_blow(v):
    return hit_((0.0, 1.0, wet(0.55, 24, 0.9 + 0.08 * v)), (0.0, 0.5, kit.blow(0.45, 0.7)), (0.05, 0.5, wet(0.4, 10, 0.5)))


@tell("withered_walker.roots", 18, "根が地中を走る", "Roots run underground", "big_tell")
def roots_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, creak(sec, 45, 220) * rise(sec, 1.2)), (0.0, 0.8, kit.grind(sec, 0.6, 20) * rise(sec, 1.3)), (0.0, 0.4, kit.rubble(sec, 18, 0.7) * rise(sec, 0.6)))


@one("withered_walker.roots.burst", "根が地面を突き破る", "Roots break through the ground", -8.0)
def roots_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(0.95, 1.1)), (0.0, 0.9, creak(0.8, 80, 320) * fall(0.8, 0.005, 0.22)), (0.02, 0.8, kit.rubble(1.0, 26, 0.7)), (0.03, 0.6, kit.boom(0.8, 110, 40, 0.2)), tail=0.45)


@tell("wrap_priest.bind", 20, "包帯がうねる", "Bandages writhe")
def bind_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, sand(sec, rise(sec, 1.3), 700.0)), (0.0, 0.7, kit.air(sec, curve(sec, (0, 400), (sec, 1800), log=True), 0.6) * rise(sec, 1.5)), (0.0, 0.5, kit.choir(sec, (123, 131), rise(sec, 2.0), 10.0)))


@blow("wrap_priest.bind", "包帯が絡みつく", "Bandages wrap tight", -11.0)
def bind_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.whoosh(0.35, 0.04, 900, 300 + 40 * v, 0.5, 0.6)), (0.04, 0.7, sand(0.3, fall(0.3, 0.003, 0.08), 1300.0)), (0.05, 0.6, creak(0.25, 200, 350) * fall(0.25, 0.005, 0.07)))


@tell("tomb_scarab.burst", 20, "甲虫がふくれあがる", "The scarab swells")
def scarab_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, chitter(sec, 70, 1.0) * rise(sec, 1.4)), (0.0, 0.7, whine_up(sec, 200, 1200) * rise(sec, 1.8)), (0.0, 0.4, wet(sec, 24, 0.8) * rise(sec, 1.3)))


def whine_up(sec, low, high):
    return kit.tone(sec, curve(sec, (0, low), (sec, high), log=True))


@blow("tomb_scarab.burst", "甲虫がはじける", "The scarab bursts", -8.5, 1)
def scarab_blow(v):
    return hit_((0.0, 0.6, snap(1.2)), (0.0, 1.0, wet(0.5, 18, 1.0)), (0.0, 0.8, kit.boom(0.6, 170, 55, 0.12)), (0.02, 0.6, chitter(0.4, 30, 1.3)))


@one("tomb_blade.attack.again", "双刃が返る", "The twin blade returns", -12.0, 2)
def blade_again(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 400, 1900, 0.25)), (0.03, 0.4, shing(0.4, 2600 + 200 * v, 9000, 0.1)), wetness=0.1)


@tell("strayfire.burst", 20, "はぐれ火が膨らむ", "A stray flame swells")
def stray_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, flame(sec, 200, 1700, 160.0) * rise(sec, 1.7)), (0.0, 0.6, gathering(sec, 300, 1500) * rise(sec, 1.4)))


@blow("strayfire.burst", "はぐれ火がはじける", "A stray flame bursts", -9.0, 1)
def stray_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, flame(0.7, 300, 2200, 220.0) * fall(0.7, 0.002, 0.14)), (0.0, 0.6, kit.boom(0.4, 200, 70, 0.08)))


@tell("jackal_executioner.shoot", 20, "斧が振り回される", "An axe whirls round", "big_tell")
def hurl_tell(v):
    sec = 20 * T
    return mix((0.0, 1.0, wind(sec, 150, 800, sec * 0.9) * rise(sec, 1.1) * (0.7 + 0.3 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 3), (sec, 9))) / SR))), (0.0, 0.4, kit.scrape(sec, 500, 1800) * rise(sec, 2.0)))


@blow("jackal_executioner.shoot", "斧が投げ放たれる", "The axe is hurled", -9.0, 1)
def hurl_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 160, 800, 0.55)), (0.02, 0.4, kit.clank(0.4, 520, 0.06, 0.7)))


@one("hurled_axe.hit", "斧が地に刺さる", "An axe bites the ground", -9.0, 2)
def axe_hit(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(0.8, 1.1)), (0.0, 0.8, kit.clank(0.7, 430 + 60 * v, 0.12, 0.75, 1.2)), (0.02, 0.5, kit.rubble(0.5, 10, 0.9)))


# ------------------------------------------------------------------ the guard of the king, the moth and the bell

@tell("abyss_royal_guard.slash", 11, "王の近衛が剣を引く", "A royal guard draws back", "big_tell")
def guard_slash_tell(v):
    sec = 11 * T
    return mix((0.0, 1.0, kit.scrape(sec, 600, 2400) * rise(sec, 2.0)), (0.0, 0.6, plates(sec, 10, 0.8) * rise(sec, 1.0)), (0.0, 0.4, souls(sec, (98, 123.5), rise(sec, 1.8), 0.5)))


@blow("abyss_royal_guard.slash", "近衛の大剣が薙ぐ", "A royal guard's blade sweeps", -8.0)
def guard_slash_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 180, 800, 0.45)), (0.04, 0.9, kit.blow(0.9, 1.3)), (0.05, 0.3, shing(0.9, 1600, 7500, 0.22)), (0.05, 0.4, souls(0.6, (98, 146.8), fall(0.6, 0.02, 0.14), 0.6)))


@tell("abyss_royal_guard.thrust", 18, "近衛が突きの構えを取る", "A royal guard levels its blade", "big_tell")
def guard_thrust_tell(v):
    sec = 18 * T
    return mix((0.0, 1.0, gathering(sec, 80, 420) * rise(sec, 1.4)), (0.0, 0.7, kit.scrape(sec, 700, 3000) * rise(sec, 2.4)), (0.0, 0.5, souls(sec, (73, 110), rise(sec, 1.8), 0.6)))


@blow("abyss_royal_guard.thrust", "近衛が突き抜ける", "A royal guard lunges", -8.0, 1)
def guard_thrust_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, swing(v, 300, 2200, 0.4)), (0.02, 0.8, flame(0.6, 150, 900, 110.0) * fall(0.6, 0.005, 0.14)), (0.03, 0.8, kit.blow(0.85, 1.3)))


@tell("cog_moth.dive", 11, "歯車の蛾が急降下する", "A cog moth dives")
def moth_tell(v):
    sec = 11 * T
    flutter = 0.55 + 0.45 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 20), (sec, 46))) / SR)
    return mix((0.0, 1.0, kit.air(sec, curve(sec, (0, 500), (sec, 1700), log=True), 0.7) * flutter * rise(sec, 1.2)), (0.0, 0.5, gears(sec, 14, 1.6) * rise(sec, 0.8)))


@blow("cog_moth.dive", "歯車の蛾がぶつかる", "A cog moth strikes", -12.0)
def moth_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.clank(0.25, 1300 + 120 * v, 0.03, 0.7)), (0.0, 0.6, gears(0.2, 8, 1.5)))


@tell("bell_warden.swing", 13, "番人の大槌が引かれる", "The warden draws back its hammer", "big_tell")
def warden_swing_tell(v):
    sec = 13 * T
    return mix((0.0, 1.0, kit.ratchet(sec, 6, 16, 0.55, 1.2, 0.5)), (0.0, 0.6, kit.grind(sec, 0.8, 24) * rise(sec, 1.3)), (0.0, 0.5, kit.bell(sec, 196.0, 0.5) * rise(sec, 1.2)))


@blow("bell_warden.swing", "番人の大槌が叩きつける", "The warden's hammer comes down", -7.0)
def warden_swing_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(1.0, 1.2)), (0.01, 0.9, kit.boom(1.0, 120, 38, 0.26)), (0.0, 0.5, kit.bell(0.9, 220.0 + 14 * v, 0.3)), (0.03, 0.6, gears(0.4, 10, 0.8)))


@tell("bell_warden.toll", 24, "鐘が持ち上げられる", "The bell is raised", "big_tell")
def toll_tell(v):
    sec = 24 * T
    return mix((0.0, 0.9, kit.ratchet(sec, 5, 18, 0.6, 1.5, 0.3)), (0.0, 0.7, kit.bell(sec, 147.0, 2.0) * rise(sec, 2.2)), (0.0, 0.5, kit.grind(sec, 0.6, 18) * rise(sec, 1.0)))


@blow("bell_warden.toll", "大鐘が打ち鳴らされる", "The great bell tolls", -6.5, 1)
def toll_blow(v):
    return hit_((0.0, 0.6, snap(1.2)), (0.0, 1.0, kit.bell(3.0, 110.0, 1.4, 1.4)), (0.0, 0.5, kit.bell(2.2, 220.0, 0.9, 0.6)), (0.0, 0.7, kit.boom(1.2, 130, 38, 0.3)), tail=0.8, wetness=0.22)


# ------------------------------------------------------------------ shooting

@tell("clock_gunner.shoot", 22, "銃の歯車が回る", "Gears of a gun turn", "tell")
def gun_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, kit.ratchet(sec, 8, 26, 1.1, 1.5)), (0.0, 0.4, kit.tone(sec, curve(sec, (0, 200), (sec, 620), log=True)) * rise(sec, 1.6)))


@one("clock_gunner.shoot.hold", "撃鉄が起きる", "The hammer clicks back", -15.0)
def gun_hold(v):
    return mix((0.0, 1.0, kit.tick(0.7, 0.4)), (0.09, 0.8, kit.tick(1.1)))


@blow("clock_gunner.shoot", "銃が火を噴く", "A gun fires", -9.0)
def gun_blow(v):
    return hit_((0.0, 0.6, snap(1.4)), (0.0, 1.0, kit.boom(0.5, 220, 60, 0.09)), (0.0, 0.8, kit.crack(0.25, 3, 0.03, 1.1)), (0.02, 0.5, kit.steam(0.45, 0.04)), tail=0.4)


@one("gun_ball.hit", "弾が壁を砕く", "A ball breaks against the wall", -11.0, 2)
def ball_hit(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.stone(0.3, 0.9 + 0.1 * v, 1.2)), (0.02, 0.6, kit.rubble(0.45, 9, 1.0)))


@tell("spear_warden.shoot", 19, "槍が引き絞られる", "A spear is drawn back")
def spear_tell(v):
    sec = 19 * T
    return mix((0.0, 1.0, creak(sec, 90, 220) * rise(sec, 1.0)), (0.0, 0.6, kit.air(sec, curve(sec, (0, 250), (sec, 900), log=True), 0.5) * rise(sec, 1.6)), (0.0, 0.3, sand(sec, rise(sec, 1.0), 1200.0)))


@one("spear_warden.shoot.hold", "槍が構えられる", "A spear is set", -15.0)
def spear_hold(v):
    return mix((0.0, 1.0, kit.clank(0.2, 620, 0.04, 0.6)), (0.0, 0.5, creak(0.15, 300, 420) * fall(0.15, 0.005, 0.04)))


@blow("spear_warden.shoot", "槍が投げ放たれる", "A spear is hurled", -11.0)
def spear_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, shot(0.4, v, 500, 2000)), (0.0, 0.5, twang(0.2, 130, 0.04)), (0.01, 0.4, sand(0.25, fall(0.25, 0.003, 0.07), 1400.0)))


@one("spear_shot.hit", "槍が地面に刺さる", "A spear sticks in the ground", -12.0, 2)
def spear_hit(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.stone(0.25, 1.0 + 0.1 * v, 1.2)), (0.01, 0.7, twang(0.4, 190 + 16 * v, 0.1)), (0.02, 0.4, kit.rubble(0.3, 6, 1.0)))


@blow("ocean_archer.shoot", "水の弾が撃ち出される", "A bolt of water is spat", -12.0)
def water_shot(v):
    return hit_((0.0, 1.0, water(0.4, 0.2)), (0.0, 0.8, kit.tone(0.16, curve(0.16, (0, 260 + 30 * v), (0.16, 900), log=True)) * fall(0.16, 0.003, 0.05)), (0.01, 0.6, shot(0.3, v, 400, 1400)))


@one("water_bolt.hit", "水の弾がはじける", "A bolt of water splashes", -13.0, 2)
def water_hit(v):
    return hit_((0.0, 1.0, water(0.5, 0.35)), (0.03, 0.7, bubbles(0.3, 10, 1.2 + 0.1 * v)))


@blow("storm_archer.shoot", "雷の矢が走る", "A bolt of lightning leaps", -9.5)
def lightning_shot(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 0.8, kit.band(kit.crack(0.4, 4, 0.04, 1.2), None, 7500.0)), (0.01, 0.6, kit.arc(0.5, 110.0 + 10 * v, 0.45) * fall(0.5, 0.002, 0.13)), (0.02, 0.5, kit.boom(0.4, 150, 50, 0.08)))


@blow("blood_archer.shoot", "血晶の弓が唸る", "A bow of blood crystal sings", -13.0, 3)
def blood_shot(v):
    return hit_((0.0, 1.0, twang(0.25, 170 + 14 * v, 0.05)), (0.0, 0.6, shot(0.25, v, 700, 2400)), (0.0, 0.5, kit.shatter(0.25, 5, 1.6)))


@one("blood_archer.shoot.splinter", "血晶の欠片が飛ぶ", "A splinter of blood crystal flies", -14.0, 3)
def splinter_shot(v):
    return mix((0.0, 1.0, shot(0.2, v, 1000, 3000)), (0.0, 0.6, kit.shatter(0.15, 3, 2.0 + 0.1 * v)))


@one("blood_arrow.hit", "血晶が砕ける", "Blood crystal breaks", -14.0, 2)
def splinter_hit(v):
    return hit_((0.0, 1.0, kit.shatter(0.3, 8, 1.6 + 0.1 * v)), (0.0, 0.5, wet(0.2, 5, 1.3)), wetness=0.1)


@blow("mist_caller.shoot", "霧の呪文が放たれる", "A spell of mist is cast", -12.0)
def mist_shot(v):
    return hit_((0.0, 1.0, wind(0.5, 600, 2400 + 100 * v, 0.06)), (0.0, 0.7, kit.glimmer(0.5, 880.0, 9, 1.8, 0.1)), (0.0, 0.5, kit.choir(0.45, (523, 659), fall(0.45, 0.01, 0.12), 8.0)))


@one("mist_orb.hit", "霧の玉がはじける", "A ball of mist bursts", -13.0, 2)
def mist_hit(v):
    return hit_((0.0, 1.0, wind(0.45, 2200, 500, 0.02) * fall(0.45, 0.004, 0.11)), (0.0, 0.6, kit.glimmer(0.4, 784.0 + 60 * v, 6, 1.8, 0.09)))


@blow("soulfire_archer.shoot", "魂火の玉が放たれる", "A ball of soul fire leaves", -12.0)
def soul_shot(v):
    return hit_((0.0, 1.0, flame(0.45, 300, 1500, 120.0) * fall(0.45, 0.005, 0.13)), (0.0, 0.8, souls(0.6, (220, 277 + 10 * v), fall(0.6, 0.01, 0.16), 0.6)), (0.0, 0.5, shot(0.3, v, 500, 1800)))


@one("soul_orb.hit", "魂火の玉がはじける", "A ball of soul fire bursts", -13.0, 2)
def soul_hit(v):
    return hit_((0.0, 1.0, flame(0.5, 250, 1700, 180.0) * fall(0.5, 0.003, 0.11)), (0.0, 0.7, souls(0.6, (196 + 12 * v, 293.7), fall(0.6, 0.01, 0.14), 0.8)))


@blow("ember_archer.shoot", "火矢が放たれる", "A burning arrow flies", -12.5)
def ember_shot(v):
    return hit_((0.0, 1.0, twang(0.25, 150 + 9 * v, 0.045)), (0.0, 0.8, flame(0.45, 300, 1600, 150.0) * fall(0.45, 0.005, 0.12)), (0.01, 0.7, shot(0.3, v, 900, 2200)))


@blow("lamp_archer.shoot", "灯りの矢が放たれる", "A lantern arrow flies", -12.5)
def lamp_shot(v):
    return hit_((0.0, 1.0, twang(0.25, 190 + 10 * v, 0.045)), (0.0, 0.6, flame(0.35, 400, 1800, 90.0) * fall(0.35, 0.005, 0.09)), (0.0, 0.6, kit.glimmer(0.4, 988.0, 6, 1.6, 0.09)))


# ------------------------------------------------------------------ the things of the dungeons

@one("spirit_lantern.lit", "霊の灯籠に火がともる", "A spirit lantern is lit", -13.0)
def lantern_lit(v):
    return hit_((0.0, 1.0, flame(0.6, 260, 1300, 90.0) * bump(0.6, 0.05, 1.0)), (0.0, 0.6, kit.bell(0.8, 880.0, 0.22)), (0.0, 0.4, souls(0.7, (196, 294), fall(0.7, 0.02, 0.16), 0.5)), tail=0.4)


@one("clock_cannon.wind", "大砲が巻き上げられる", "The cannon is wound", -12.0)
def cannon_wind(v):
    return mix((0.0, 1.0, kit.ratchet(0.9, 8, 18, 0.45, 1.25, 0.6)), (0.0, 0.5, kit.grind(0.9, 0.8, 22) * rise(0.9, 0.8)))


@one("clock_cannon.fire", "時計塔の大砲が火を噴く", "The clock tower cannon fires", -5.0)
def cannon_fire(v):
    return hit_((0.0, 0.7, snap(1.4)), (0.0, 1.0, kit.boom(2.0, 170, 36, 0.5)), (0.0, 0.8, kit.blow(1.0, 1.2)), (0.02, 0.7, flame(1.0, 180, 1500, 180.0) * fall(1.0, 0.002, 0.2)), (0.04, 0.5, kit.clank(1.0, 190, 0.25, 0.7)), tail=0.9, wetness=0.22)


@one("clock_cannon.reload", "砲の蓋が閉じる", "The cannon hatch shuts", -15.0)
def cannon_reload(v):
    return mix((0.0, 1.0, kit.clank(0.3, 700, 0.05, 0.65)), (0.1, 0.6, kit.tick(0.6, 0.6)))


@one("cannon_ball.hit", "砲弾が炸裂する", "A cannon ball bursts", -7.0, 2)
def ball_burst(v):
    return hit_((0.0, 0.6, snap(1.3)), (0.0, 1.0, kit.boom(1.0, 150, 42, 0.25)), (0.0, 0.7, kit.clank(0.8, 260 + 30 * v, 0.16, 0.75, 1.2)), (0.02, 0.6, kit.rubble(0.8, 16, 0.9)), tail=0.5, wetness=0.18)


@one("cannon_ball.miss", "砲弾が外れて砕ける", "A cannon ball breaks harmlessly", -12.0, 2)
def ball_miss(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.stone(0.35, 0.7 + 0.08 * v, 1.2)), (0.02, 0.7, kit.rubble(0.6, 14, 0.9)))


@one("time_core.break", "時の核が砕け散る", "A core of time shatters", -6.0)
def core_break(v):
    return hit_((0.0, 0.6, snap(1.2)), (0.0, 1.0, kit.shatter(1.4, 40, 1.1)), (0.0, 0.7, kit.bell(2.4, 196.0, 1.0, 1.2)), (0.02, 0.6, kit.boom(1.0, 160, 44, 0.24)), (0.1, 0.5, gears(1.0, 24, 1.0)), tail=0.8, wetness=0.22)


@one("bell_warden.toll.set", "番人が鐘を地に据える", "The warden sets the bell down", -10.0)
def toll_set(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, kit.blow(0.9, 1.0)), (0.01, 0.8, kit.bell(1.2, 147.0, 0.3)), (0.02, 0.5, kit.rubble(0.5, 10, 0.8)))


@tell("seraph.thrust", 9, "熾天使が突きの構えを取る", "A seraph levels its blade", "big_tell")
def seraph_thrust_tell(v):
    sec = 9 * T
    return mix((0.0, 1.0, kit.scrape(sec, 800, 3200) * rise(sec, 2.2)), (0.0, 0.5, gathering(sec, 150, 600) * rise(sec, 1.4)))


@blow("seraph.thrust", "熾天使が突き抜ける", "A seraph thrusts", -8.5)
def seraph_thrust_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 1.0, swing(v, 400, 2400, 0.35)), (0.04, 0.85, kit.blow(0.75, 1.2)), (0.05, 0.3, shing(0.6, 2200 + 150 * v, 9000, 0.16)))


@tell("piston_brute.ram", 24, "撞き手がぜんまいを巻き上げる", "A piston brute winds its spring", "big_tell")
def ram_tell(v):
    sec = 24 * T
    return mix((0.0, 1.0, gears(sec, 16, 0.8 + 0.1 * v) * rise(sec, 1.6)), (0.0, 0.6, kit.grind(sec, 0.8, 30) * rise(sec, 1.8)), (0.0, 0.45, gathering(sec, 70, 340) * rise(sec, 1.4)))


@blow("piston_brute.ram", "撞き出しの杭が打ち出される", "A piston slams out", -6.5)
def ram_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, kit.blow(0.95, 1.3)), (0.02, 0.6, plates(0.6, 6)), (0.08, 0.5, air(0.7, curve(0.7, (0, 5200), (0.7, 1800), log=True), 0.7) * fall(0.7, 0.02, 0.22)))


@tell("coffin_guard.slam", 22, "番人が棺の蓋を担ぎ上げる", "A coffin guard heaves up the lid", "big_tell")
def slam_tell(v):
    sec = 22 * T
    return mix((0.0, 1.0, kit.grind(sec, 0.9, 18) * rise(sec, 1.5)), (0.0, 0.6, sand(sec, rise(sec, 1.0), 420.0) * rise(sec, 2.0)), (0.0, 0.4, gathering(sec, 55, 200) * rise(sec, 1.3)))


@blow("coffin_guard.slam", "石棺の蓋が床を打つ", "A coffin lid strikes the floor", -6.5)
def slam_blow(v):
    return hit_((0.0, 0.6, snap()), (0.0, 1.0, kit.blow(1.0, 1.6)), (0.03, 0.8, kit.rubble(1.0, 26, 0.9)), (0.06, 0.45, sand(0.8, fall(0.8, 0.01, 0.25), 700.0)))


@tell("resin_hulk.splash", 24, "大甲が樹脂をこね集める", "A resin hulk gathers its resin", "big_tell")
def splash_tell(v):
    sec = 24 * T
    return mix((0.0, 1.0, wet(sec, 22, 0.6) * rise(sec, 1.5)), (0.0, 0.55, bubbles(sec, 26, 0.6) * rise(sec, 1.6)), (0.0, 0.45, gathering(sec, 80, 260) * rise(sec, 1.3)))


@blow("resin_hulk.splash", "樹脂が飛び散る", "Resin bursts all about", -7.0)
def splash_blow(v):
    return hit_((0.0, 0.5, snap()), (0.0, 0.9, kit.blow(0.8, 0.9)), (0.01, 1.0, wet(0.7, 18, 0.7 + 0.1 * v) * fall(0.7, 0.01, 0.2)),
                (0.05, 0.5, bubbles(0.6, 30, 1.0) * fall(0.6, 0.01, 0.22)))
