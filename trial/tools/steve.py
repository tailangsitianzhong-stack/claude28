# steve.py <textures> <out folder> [size] [samples] [every]: he sees them. His eyes grow, and the camera runs into them. Cut out, 80 pictures.
# Measured in pixels of the skin; he looks to the camera, which stands at -y.
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Euler, Vector
from PIL import Image

textures, out = sys.argv[1:3]
size = float(sys.argv[3]) if len(sys.argv) > 3 else .75
samples = int(sys.argv[4]) if len(sys.argv) > 4 else 10
every = int(sys.argv[5]) if len(sys.argv) > 5 else 1
MANY, POP = 80, 20  # four beats; he understands on the second

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def stuff(name, a=None, colour=(1, 1, 1), glow=0.0, rough=.85):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n, link = m.node_tree.nodes, m.node_tree.links
    b = n["Principled BSDF"]
    b.inputs["Roughness"].default_value = rough
    b.inputs["Specular IOR Level"].default_value = .2
    b.inputs["Base Color"].default_value = (*colour, 1)
    b.inputs["Emission Color"].default_value = (*colour, 1)
    b.inputs["Emission Strength"].default_value = glow
    if a is not None:
        image = bpy.data.images.new(name, a.shape[1], a.shape[0], alpha=True)
        image.pixels = np.flipud(a).astype(np.float32).ravel()
        image.pack()
        t = n.new("ShaderNodeTexImage")
        t.image, t.interpolation = image, "Closest"
        link.new(t.outputs["Color"], b.inputs["Base Color"])
        link.new(t.outputs["Alpha"], b.inputs["Alpha"])
    return m


def box(low, dims, material, uv=None, parent=None, grow=0.0):
    x, y, z = (k - grow for k in low)
    w, d, h = (k + 2 * grow for k in dims)
    p = [(x, y, z), (x + w, y, z), (x + w, y, z + h), (x, y, z + h), (x, y + d, z), (x + w, y + d, z), (x + w, y + d, z + h), (x, y + d, z + h)]
    faces = [(0, 1, 2, 3), (5, 4, 7, 6), (4, 0, 3, 7), (1, 5, 6, 2), (3, 2, 6, 7), (4, 5, 1, 0)]
    mesh = bpy.data.meshes.new("box")
    mesh.from_pydata(p, [], faces)
    if uv is not None:
        u, v = uv
        w, d, h = dims
        rects = [(u + d, v + d, w, h), (u + 2 * d + w, v + d, w, h), (u, v + d, d, h), (u + d + w, v + d, d, h), (u + d, v, w, d), (u + d + w, v, w, d)]
        layer = mesh.uv_layers.new()
        for f, (a, b, c, e) in enumerate(rects):
            for k, (s, t) in enumerate(((0, 1), (1, 1), (1, 0), (0, 0))):
                layer.data[f * 4 + k].uv = ((a + s * c) / 64, 1 - (b + t * e) / 64)
    mesh.materials.append(material)
    o = bpy.data.objects.new("box", mesh)
    scene.collection.objects.link(o)
    o.parent = parent
    return o


def joint(at, parent=None):
    o = bpy.data.objects.new("joint", None)
    scene.collection.objects.link(o)
    o.location, o.parent = at, parent
    return o


skin = np.asarray(Image.open(f"{textures}/entity/player/wide/steve.png").convert("RGBA")).astype(float) / 255
iris = skin[12, 10, :3] ** 2.2
face = skin.copy()
face[12, 9:11] = face[13, 9:11]  # where his eyes are drawn there is skin: they are things of their own here
face[12, 13:15] = face[13, 13:15]
STEVE = stuff("steve", face)
WHITE = stuff("white", colour=(.95, .95, .95), glow=.25)
IRIS = stuff("iris", colour=tuple(iris), glow=.15)
root = joint((0, 0, 24))
head = joint((0, 0, 0), root)
box((-4, -4, 0), (8, 8, 8), STEVE, (0, 0), head)
box((-4, -4, 0), (8, 8, 8), STEVE, (32, 0), head, .25)
body = joint((0, 0, 0), root)
box((-4, -2, -12), (8, 4, 12), STEVE, (16, 16), body)
box((-4, -2, -24), (4, 4, 12), STEVE, (0, 16), body)
box((0, -2, -24), (4, 4, 12), STEVE, (16, 48), body)
arms = []
for s, uv in ((-1, (40, 16)), (1, (32, 48))):
    shoulder = joint((s * 5, 0, -2), body)
    box((-3 if s < 0 else -1, -2, -10), (4, 4, 12), STEVE, uv, shoulder)
    arms.append((s, shoulder))
eyes = []
for s in (-1, 1):
    white = box((-.5, 0, -.5), (1, 1, 1), WHITE, parent=head)
    pupil = box((-.5, 0, -.5), (1, 1, 1), IRIS, parent=head)
    eyes.append((s, white, pupil))


def light(at, power, wide, colour=(1, 1, 1)):
    data = bpy.data.lights.new("light", "AREA")
    data.energy, data.size, data.color = power, wide, colour
    o = bpy.data.objects.new("light", data)
    o.location = at
    o.rotation_euler = (Vector((0, 0, 26)) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(o)


light((-26, -52, 52), 52000, 24, (1, .95, .88))
light((40, -34, 22), 15000, 26, (1, .72, .5))  # the copper around him
light((30, 40, 50), 60000, 12, (1, .8, .6))
light((-36, 36, 40), 45000, 12, (.6, 1, .8))
camera = bpy.data.cameras.new("camera")
camera.sensor_fit = "VERTICAL"
camera.clip_start = .1
eye = bpy.data.objects.new("camera", camera)
scene.collection.objects.link(eye)
scene.camera = eye
scene.world = bpy.data.worlds.new("world")
scene.world.use_nodes = True
scene.world.node_tree.nodes["Background"].inputs[0].default_value = (.30, .27, .25, 1)
r = scene.render
r.engine, scene.cycles.device, scene.cycles.samples = "CYCLES", "CPU", samples
scene.cycles.use_denoising, scene.cycles.max_bounces, scene.cycles.transparent_max_bounces = True, 3, 12
r.film_transparent, r.image_settings.color_mode, r.use_persistent_data = True, "RGBA", True
scene.view_settings.view_transform = "Standard"
r.resolution_x, r.resolution_y = round(1080 * size), round(1920 * size)


def pose(f):
    since = f - POP
    # eyes: a spring that shoots over, then they tremble
    wide = 0 if since < 0 else 1 - math.exp(-since / 3.2) * math.cos(since / 2.6)
    jolt = 0 if since < 0 else math.exp(-since / 9) * math.sin(min(since / 3, math.pi / 2))
    tremble = 0 if since < 4 else 1
    shake = tremble * .05 * math.sin(f * 2.9)
    for s, white, pupil in eyes:
        w, h = 2 + .55 * wide, 1 + 1.75 * wide
        x, z = s * (2 + .08 * wide), 3.5 + .28 * wide
        deep = .06 + .30 * wide
        white.scale, white.location = (w, deep + .5, h), (x, -4 - deep, z)
        k = 1 - .30 * wide
        px = s * 1.5 * (1 - wide) + x * wide  # from the corner to the middle
        pupil.scale = (k, .12, k)
        pupil.location = (px + shake, -4 - deep - .05, z * wide + 3.5 * (1 - wide) + .04 * tremble * math.sin(f * 3.7 + 1))
    look = 5 * math.sin(min(f, POP) / POP * math.pi)  # he looks round before
    head.rotation_euler = Euler([math.radians(k) for k in (-7 * jolt + 1.5 + .5 * shake * 10, 2.2 * jolt, look + .5 * math.sin(f * 1.9) * tremble)])
    head.location = (.12 * math.sin(f * 2.3) * tremble, 1.0 * jolt, .5 * jolt)
    body.rotation_euler = Euler((math.radians(-3 * jolt), 0, math.radians(look * .3)))
    for s, shoulder in arms:
        shoulder.rotation_euler = Euler((math.radians(-14 * jolt - 3), math.radians(-s * (3 + 9 * jolt)), 0))
    # the camera: slowly nearer, and then into his eyes
    part = f / (MANY - 1)
    rush = max(0, (part - .60) / .40) ** 2.6
    far = 50 - 7 * part - 6 * (1 - math.exp(-max(0, since) / 5)) * (since > 0)
    far = far * (1 - rush) + 11.5 * rush
    camera.angle = math.radians(31 + 24 * rush)
    height = (26.8 - 1.0 * (1 - rush)) + 1.0 * rush
    eye.location = (0, -far - 4 * rush, height)
    eye.rotation_euler = (math.pi / 2, math.radians(3.5 * math.sin(part * 2.4) + 5 * rush), 0)


todo = list(range(0, MANY, every))
for f in todo[::2] + todo[1::2]:
    path = Path(f"{out}/{f:02d}.png")
    if not path.exists():
        pose(f)
        r.filepath = str(path)
        bpy.ops.render.render(write_still=True)
