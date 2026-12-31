# mobs.py <textures> <models.txt> <out folder> <who[,who]> [size] [samples] [every]: the monsters, shaking their heads, cut out.
# models.txt comes out of the game (TRIAL=models). One swing is SWING pictures long and can be repeated without end.
# Measures are pixels of the skins; what is front for them (-z in the game) looks to the camera, which stands at -y.
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector
from PIL import Image

textures, models, out, who = sys.argv[1:5]
size = float(sys.argv[5]) if len(sys.argv) > 5 else .8  # 1: as large as it will be seen
samples = int(sys.argv[6]) if len(sys.argv) > 6 else 10
every = int(sys.argv[7]) if len(sys.argv) > 7 else 1
SWING = 40  # two beats of 0.3325 s

# What is drawn lies on a sheet of WIDE x HIGH points; the middle of the head is HEAD points below its upper edge.
WIDE, HIGH, HEAD = 1300, 1720, 560

# layers: model, skin, does it glow; head: how high its middle is; scale: points for each pixel of the skin; arms: how they hang
MOBS = {
    "zombie_baby": dict(layers=[("zombie_baby", "zombie/zombie_baby", 0)], head=12.2, scale=84, arms=(-72, 8), neck=0),
    "husk": dict(layers=[("husk", "zombie/husk", 0)], head=29.7, scale=57, arms=(-78, 6), neck=0),
    "stray": dict(layers=[("stray", "skeleton/stray", 0), ("stray_outer", "skeleton/stray_overlay", 0)], head=28, scale=60, arms=(-8, 5), neck=0),
    "bogged": dict(layers=[("bogged", "skeleton/bogged", 0), ("bogged_outer", "skeleton/bogged_overlay", 0)], head=28, scale=60, arms=(-8, 5), neck=0),
    "spider": dict(layers=[("spider", "spider/spider", 0), ("spider", "spider/spider_eyes", 1)], head=9, scale=66, arms=None, neck=-4, wider=1.7),
    "breeze": dict(layers=[("breeze", "breeze/breeze", 0), ("breeze_eyes", "breeze/breeze_eyes", 1), ("breeze_wind", "breeze/breeze_wind", 0)], head=24, scale=62, arms=None, neck=-1, wider=1.3),
}


def read(path):
    all, model = {}, None
    for line in Path(path).read_text().splitlines():
        what, *rest = line.split("\t")
        if what == "model":
            model = all.setdefault(rest[0], [])
        elif what == "part":
            model.append((rest[0], np.array([float(k) for k in rest[2:5]]), []))
        else:
            model[-1][2].append(np.array([float(k) for k in rest]).reshape(-1, 5))
    return all


def turn(p):
    """From the game (y down from 24, front -z) to here (z up, front -y)."""
    return Vector((-p[0], p[2], 24 - p[1]))


def stuff(name, path, glow, mob):
    a = np.asarray(Image.open(f"{textures}/entity/{path}.png").convert("RGBA")).astype(np.float32) / 255
    if glow:
        a[a[..., :3].max(-1) < .1, 3] = 0  # what is black does not glow
    image = bpy.data.images.new(name, a.shape[1], a.shape[0], alpha=True)
    image.pixels = np.flipud(a).ravel()
    image.pack()
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n, link = m.node_tree.nodes, m.node_tree.links
    b = n["Principled BSDF"]
    b.inputs["Roughness"].default_value = .85
    b.inputs["Specular IOR Level"].default_value = .15
    t = n.new("ShaderNodeTexImage")
    t.image, t.interpolation = image, "Closest"
    link.new(t.outputs["Color"], b.inputs["Base Color"])
    link.new(t.outputs["Alpha"], b.inputs["Alpha"])
    if glow:
        link.new(t.outputs["Color"], b.inputs["Emission Color"])
        b.inputs["Emission Strength"].default_value = 2.2
    if name == "breeze_wind":
        where, move = n.new("ShaderNodeTexCoord"), n.new("ShaderNodeMapping")
        t.extension = "REPEAT"
        link.new(where.outputs["UV"], move.inputs["Vector"])
        link.new(move.outputs["Vector"], t.inputs["Vector"])
        mob["wind"] = move.inputs["Location"]
        solid = n.new("ShaderNodeMath")  # there or not: how thin it is comes later, that is much quicker
        solid.operation, solid.inputs[1].default_value = "GREATER_THAN", .05
        link.new(t.outputs["Alpha"], solid.inputs[0])
        link.new(solid.outputs[0], b.inputs["Alpha"])
        link.new(t.outputs["Color"], b.inputs["Emission Color"])
        b.inputs["Emission Strength"].default_value = .3
    return m


def build(name, shapes):
    """Every part becomes a thing of its own that hangs in a joint."""
    mob, joints = dict(joints={}), {}
    for layer, (model, skin, glow) in enumerate(MOBS[name]["layers"]):
        m = stuff(model if not glow else model + "_glow", skin, glow, mob)
        for path, at, faces in shapes[model]:
            key = "head" if "/head" in path else path.strip("/").split("/")[0] if "rod" not in path and "wind" not in path else path.split("/")[-1]
            if key == "head":
                at = next(p for q, p, _ in shapes[model] if q.endswith("/head") or "/head" in q)
            if key not in joints:
                j = joints[key] = bpy.data.objects.new(key, None)
                bpy.context.scene.collection.objects.link(j)
                j.location = turn(at)
                j.rotation_mode = "XYZ"
            mesh = bpy.data.meshes.new(path)
            v, f, uv = [], [], []
            for quad in faces:
                p = quad[:, :3]
                n = np.cross(p[1] - p[0], p[2] - p[1])
                if not n.any():
                    continue
                if np.ptp(np.concatenate([q[:, :3] for q in faces]) @ (n / np.linalg.norm(n))) < .01:  # as thin as paper: two sides, which may not lie in each other
                    quad = quad.copy()
                    quad[:, :3] += .02 * n / np.linalg.norm(n)
                f.append(tuple(range(len(v), len(v) + len(quad))))
                v += [turn(p) - joints[key].location for p in quad]
                uv += [(p[3], 1 - p[4]) for p in quad]
            grow = 1 + .004 * layer  # so that skins which lie on each other do not fight
            mesh.from_pydata([k * grow for k in v], [], f)
            u = mesh.uv_layers.new()
            for loop, c in zip(u.data, uv):
                loop.uv = c
            mesh.materials.append(m)
            o = bpy.data.objects.new(path, mesh)
            bpy.context.scene.collection.objects.link(o)
            o.parent = joints[key]
            mob.setdefault("winds" if "wind" in model else "solids", []).append(o)
    mob["joints"] = joints
    return mob


def pose(name, mob, part):
    """part goes from 0 to 1 in one swing: over to one side, and back over the other."""
    a = 2 * math.pi * part
    side, dip = math.sin(a), math.cos(2 * a)
    j, d = mob["joints"], math.radians
    if "rest" not in mob:
        mob["rest"] = {k: o.location.copy() for k, o in j.items()}
    rest = mob["rest"]
    drop = MOBS[name]["neck"]
    head = j["head"]
    # the neck bends, it does not break: a part of the way is made by the head going over with it
    pivot = rest["head"] + Vector((0, 0, drop))
    tilt = Euler((d(3 + 2.5 * dip), d(11 * side), d(-7 * side))).to_matrix()
    head.rotation_euler = tilt.to_euler()
    head.location = pivot + Vector((1.15 * side, -.3 * dip, .30 * dip)) + tilt @ Vector((0, 0, -drop))
    late = math.sin(a - .7)
    if name == "breeze":
        for k, (key, o) in enumerate(sorted((k, o) for k, o in j.items() if k.startswith("rod"))):
            around = Matrix.Rotation(2 * math.pi / 3 * part, 3, "Z")
            o.location = around @ rest[key]
            o.rotation_euler = (around @ Euler((d(0), 0, 0)).to_matrix()).to_euler()
        for key, reach in (("wind_bottom", .4), ("wind_mid", .9), ("wind_top", 1.5)):
            if key in j:
                j[key].location = rest[key] + Vector((reach * math.sin(a - 1.2), .4 * reach * math.cos(a), 0))
        if "wind" in mob:
            mob["wind"].default_value[0] = part
        return
    if name == "spider":
        for key, o in j.items():
            if key.startswith("body"):
                o.location = rest[key] + Vector((.35 * late, 0, .2 * dip))
        for key, o in j.items():
            if key.endswith("leg"):  # they stand as the game has them already
                s = 1 if key.startswith("left") else -1
                o.rotation_euler = Euler((0, d(3) * late, d(2) * s * late))
        return
    body = j["body"]
    lean = Euler((0, d(2.2 * late), d(-4 * late))).to_matrix()
    hip = Vector((0, 0, 12 if name != "zombie_baby" else 4))
    for key in ("body", "right_arm", "left_arm"):
        o = j[key]
        o.location = hip + lean @ (rest[key] - hip)
        if key == "body":
            o.rotation_euler = lean.to_euler()
        else:
            s = 1 if key == "right_arm" else -1
            up, out_ = MOBS[name]["arms"]
            o.rotation_euler = (lean @ Euler((d(up + 4 * math.sin(a + s)), d(-s * out_), d(0))).to_matrix()).to_euler()
    head.location = head.location + (lean @ (rest["head"] - hip) + hip - rest["head"])


def light(at, to, power, size, colour=(1, 1, 1)):
    data = bpy.data.lights.new("light", "AREA")
    data.energy, data.size, data.color = power, size, colour
    o = bpy.data.objects.new("light", data)
    o.location = at
    o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
    bpy.context.scene.collection.objects.link(o)


shapes = read(models)
for name in who.split(","):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    mob = build(name, shapes)
    scale = MOBS[name]["scale"]
    high = HIGH / scale
    middle = MOBS[name]["head"] - (HIGH / 2 - HEAD) / scale
    k = high / 30
    light((-34 * k, -60 * k, middle + 34 * k), (0, 0, middle), 62000 * k * k, 26 * k, (1, .97, .92))
    light((46 * k, -40 * k, middle + 4 * k), (0, 0, middle), 15000 * k * k, 30 * k, (.85, .92, 1))
    light((34 * k, 44 * k, middle + 30 * k), (0, 0, middle), 70000 * k * k, 14 * k)  # edges, from behind
    light((-40 * k, 40 * k, middle + 18 * k), (0, 0, middle), 50000 * k * k, 14 * k)
    camera = bpy.data.cameras.new("camera")
    camera.sensor_fit = "VERTICAL"
    camera.angle, camera.clip_end = math.radians(26), 2000
    eye = bpy.data.objects.new("camera", camera)
    far = high / 2 / math.tan(math.radians(13))
    low = 0.0
    eye.location = Vector((0, -far * math.cos(low), middle + far * math.sin(low)))
    eye.rotation_euler = (math.pi / 2 - low, 0, 0)
    scene.collection.objects.link(eye)
    scene.camera = eye
    scene.world = bpy.data.worlds.new("world")
    scene.world.use_nodes = True
    scene.world.node_tree.nodes["Background"].inputs[0].default_value = (.32, .33, .36, 1)
    r = scene.render
    r.engine, scene.cycles.device, scene.cycles.samples = "CYCLES", "CPU", samples
    scene.cycles.use_denoising, scene.cycles.max_bounces, scene.cycles.transparent_max_bounces = True, 3, 24
    r.film_transparent, r.image_settings.color_mode = True, "RGBA"
    r.use_persistent_data = True
    scene.view_settings.view_transform = "Standard"
    r.resolution_x, r.resolution_y = round(WIDE * size * MOBS[name].get("wider", 1)), round(HIGH * size)
    todo = list(range(0, SWING, every))
    for k in todo[::2] + todo[1::2]:
        pose(name, mob, k / SWING)
        path = Path(f"{out}/{name}/{k:02d}.png")
        if path.exists():
            continue
        r.filepath = str(path)
        if "winds" not in mob:
            bpy.ops.render.render(write_still=True)
            continue
        sheets = []
        for wind in (False, True):  # him alone, then the wind with a hole where he stands before it
            for o in mob["winds"]:
                o.hide_render = not wind
            for o in mob["solids"]:
                o.is_holdout = wind
            bpy.ops.render.render(write_still=True)
            a = np.asarray(Image.open(path)).astype(np.float32) / 255
            sheets.append(np.concatenate([a[..., :3] * a[..., 3:], a[..., 3:]], -1))
        him, wind = sheets
        wind *= .55
        a = wind + him * (1 - wind[..., 3:])
        a[..., :3] /= np.maximum(a[..., 3:], 1e-4)
        Image.fromarray((np.clip(a, 0, 1) * 255 + .5).astype(np.uint8)).save(path)
