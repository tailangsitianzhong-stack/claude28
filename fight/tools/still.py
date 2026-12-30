"""The old picture, with Steve and the Twilight Forest's minotaur in it: still.py <textures> <mod sources> <mod pictures> <out.png> [width] [samples] [hydra]

Everything is placed the way it is seen in the painting: right (r) and deep (d) from the camera, in sixteenths of a block. The temple stands along the
axes; the camera looks a little to the right of them, which gives its lines the slope they have in the painting.
With `hydra` he has got the fiery armour, and it is the hydra he stands before: the end of the video.
"""
import math
import sys
from pathlib import Path

import bpy
import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
sys.path.insert(0, str(Path(__file__).resolve().parent))
import hero as H  # noqa: E402
import mobs  # noqa: E402
import stage  # noqa: E402
import village as V  # noqa: E402
from rig import turn, unit  # noqa: E402

TEX, SRC, PICS, OUT = sys.argv[1:5]
WIDE = int(sys.argv[5]) if len(sys.argv) > 5 else 596
SAMPLES = int(sys.argv[6]) if len(sys.argv) > 6 else 16
ASIDE = 18.0  # how far the camera looks to the right
EYE = 30.0  # and how high it is
FOCAL = 1737 / 1080  # its picture is so many times as deep as high


def where(r, d, z=0.0):
    a = math.radians(ASIDE)
    return np.array([r * math.cos(a) + d * math.sin(a), d * math.cos(a) - r * math.sin(a), z])


def tinted():
    """Quartz as it was painted: lilac in the shade of the temple, white on the ground."""
    plain = V.texture

    def texture(name):
        k = name.split("/")[-1]
        for sign, dark, light in (("lil_", (176, 162, 222), (240, 234, 255)), ("wht_", (238, 234, 246), (255, 255, 255)), ("low_", (178, 160, 226), (244, 236, 255))):
            if k.startswith(sign):
                a = plain(name.replace(sign, "")).copy()
                g = a[..., :3].mean(-1, keepdims=True)
                g = np.clip((g - 205) / 45, 0, 1)
                a[..., :3] = np.array(dark, float) * (1 - g) + np.array(light, float) * g
                return a
        if k.startswith("dot_"):  # a round shield on the frieze
            a = plain("block/quartz_block_bottom").copy()
            a[..., :3] = (232, 224, 252)
            c = np.array({"green": (150, 160, 118), "cream": (226, 208, 158), "sand": (214, 178, 136), "olive": (184, 184, 132)}[k[4:]], float)
            for y in range(16):
                for x in range(16):
                    f = math.hypot((x - 7.5) / 7.4, (y - 7.5) / 8.2)
                    if f < 1:
                        a[y, x, :3] = c * (1.06 - .14 * ((x + y) % 3 == 0) - .10 * (f > .8))
            return a
        return plain(name)
    V.texture = texture
    q = lambda s, a, b=None, c=None: (s + a, s + (b or a), s + (c or a))
    V.KIND.update(ground=q("wht_", "quartz_block_bottom"), step=q("low_", "quartz_block_bottom"), pillar=q("lil_", "quartz_pillar_top", "quartz_pillar"), head=q("lil_", "chiseled_quartz_block_top", "chiseled_quartz_block"),
                  brick=q("lil_", "quartz_bricks"), beam=q("lil_", "quartz_block_top", "quartz_block_side"), wall=q("lil_", "quartz_bricks"), **{f"dot_{k}": (f"dot_{k}",) * 3 for k in ("green", "cream", "sand", "olive")})


def temple():
    """Its front stands eleven blocks to the right and is only seen from the 18th to the 31st block."""
    b = {}
    for x in range(-30, 40):
        for y in range(-2, 70):
            b[x, y, -1] = "ground"
    V.build(b, "ground")
    b = {}
    for x in range(7, 24):  # three steps, round the corner
        for y in range(12, 32):
            n = min(x - 6, 3)
            for k in range(n // 2):
                b[x, y, k] = "step"
            if n % 2:
                b[x, y, n // 2] = "step:slab"
    V.build(b, "steps")
    t = {}
    Z = 1.5
    for y in (13, 17, 21, 25, 29):
        for k in range(4):
            t[11, y, Z + k] = "head" if k == 3 else "pillar"
        t[10, y, Z + 3.5] = "beam:slab"
    for y in range(12, 31):
        for x in range(11, 24):
            t[x, y, Z + 4] = "beam"
            t[x, y, Z + 5] = "beam" if x > 11 else "dot_" + ("green", "cream", "olive", "sand", "cream")[y % 5]
            t[x, y, Z + 6] = "beam"
        t[10, y, Z + 6.5] = "beam:slab"
        for z in range(4):
            t[17, y, Z + z] = "wall"
    V.build(t, "temple")


def lay(who, pose, blade, sword):
    who.lay(pose)
    r, size = turn(*pose["turn"]), pose.get("size", 1.0)
    if sword:
        at, way = who.hands[1]
        H.wield(sword, at - way * 1.5 * size, unit(r @ np.array(blade[0], float)), r @ np.array(blade[1], float), 5.4)


def pose(d):
    """handL, handR ... -> what the rig wants."""
    arms = ({"hand": d["handL"], "elbow": d["elbowL"]}, {"hand": d["handR"], "elbow": d["elbowR"]})
    legs = ({"foot": d["footL"], "knee": d["kneeL"]}, {"foot": d["footR"], "knee": d["kneeR"]})
    return {k: v for k, v in d.items() if k[:-1] not in ("hand", "elbow", "foot", "knee")} | dict(arms=arms, legs=legs)


BULL = dict(size=1.58, at=where(-12.5, 122), turn=(26 - ASIDE, 0, 0), hip=(0, -.4, -1.4), pelvis=(0, 24, 0), chest=(6, 46, 0), head=(4, -6, 6), shrug=(2.4, 1.6),
            handL=(-6.0, -4.6, -11.5), handR=(-5.4, -7.4, -.6), elbowL=(1, .1, -.3), elbowR=(-1, .1, -.7), footL=(5.0, 6.4, 0), footR=(-6.4, -5.2, 0), kneeL=(.3, -1, 0), kneeR=(-.3, -1, 0))
STEVE = dict(at=where(2.6, 91), turn=(-150 - ASIDE, 0, 0), hip=(-1.0, -1.6, -2.4), pelvis=(-10, 10, -4), chest=(-24, 12, -4), head=(10, -10, 4), handL=(8.6, -5.6, 6.0), handR=(-9.6, -6.6, -3.0), elbowL=(1, .1, -.7), elbowR=(-1, .8, -.4),
             footL=(5.8, -9.6, 0), footR=(-4.6, 4.6, 0), kneeL=(.4, -1, 0), kneeR=(-.6, -1, 0), shrug=(.8, 0))
BLADE = ((-.10, -.02, 1), (1, -.1, 0))


def hydra():
    """Too large for the picture; its three heads bend down to him."""
    m = mobs.Mob("HydraModel", "entity/hydra4", .47, glow=.10)
    turns = {"head_1": (22, -30, 0), "head_2": (26, -10, 0), "head_3": (22, 20, 0), "jaw_1": (34, 0, 0), "jaw_2": (44, 0, 0), "jaw_3": (30, 0, 0)}
    m.lay(mobs.home(where(-13, 205, -2), 16 - ASIDE), turns)
    return m

if __name__ == "__main__":
    stage.fresh(WIDE, round(WIDE * 1080 / 596 / 2) * 2, SAMPLES, 0)
    bpy.context.scene.cycles.denoising_quality = "HIGH"
    bpy.context.scene.cycles.diffuse_bounces = 3
    mobs.begin(TEX, SRC, PICS)
    tinted()
    temple()
    steve, last = H.hero(TEX), "hydra" in sys.argv[7:]
    if last:
        import gear
        armour = gear.Outfit("fiery", "fiery_sword", .12)
        lay(steve, pose(STEVE), BLADE, armour.sword)
        armour.lay(pose(STEVE))
        hydra()
    else:
        lay(steve, pose(STEVE), BLADE, H.sword("iron_sword"))
        lay(mobs.bull(), pose(BULL), None, None)
    s = bpy.data.lights.new("sun", "SUN")
    s.energy, s.color, s.angle = 2.6, (1, .95, .86), .05
    o = bpy.data.objects.new("sun", s)
    bpy.context.scene.collection.objects.link(o)
    from mathutils import Vector
    o.rotation_euler = Vector((-.60, -.42, .80)).to_track_quat("Z", "Y").to_euler()
    stage.world(.78, (.84, .80, 1.0))
    stage.lamp(tuple(where(-70, 90, 50)), tuple(where(-8, 122, 30)), 52000, 40, (1, .50, .92))  # the rose on the monster's side
    stage.lamp(tuple(where(60, 40, 60)), tuple(where(5, 90, 20)), 30000, 30, (1, .82, .50))  # the gold on his
    look = where(0, 100, EYE - 60 / 1737 * 100)
    stage.camera(tuple(where(0, 0, EYE)), tuple(look), float(np.linalg.norm(look - where(0, 0, EYE))) / FOCAL)
    stage.shoot(OUT)
