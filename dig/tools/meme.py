# meme.py <textures> <out.png> [width] [samples]: the picture at the end. Before, right: he, with eyes like plates; behind him, left: the warden.
# Everything is measured in pixels of the skins; the camera is at zero and looks along y.
import math
import sys

import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector
from PIL import Image

textures, out = sys.argv[1:3]
wide = int(sys.argv[3]) if len(sys.argv) > 3 else 1620
samples = int(sys.argv[4]) if len(sys.argv) > 4 else 96
HIGH = 63  # degrees from the top of the picture to the bottom
tall = 2 * math.tan(math.radians(HIGH / 2))

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def place(u, v, far):
    """What is seen at u from the left and v from the top, that far away."""
    return Vector(((u - .5) * tall * 9 / 16 * far, far, (.5 - v) * tall * far))


def skin(name, lift=1.0):
    a = np.asarray(Image.open(f"{textures}/{name}.png").convert("RGBA")).astype(float) / 255
    a = a.copy()
    a[..., :3] = a[..., :3] ** lift
    return a


def picture(name, a):
    image = bpy.data.images.new(name, a.shape[1], a.shape[0], alpha=True)
    image.pixels = np.flipud(a).astype(np.float32).ravel()
    image.pack()
    return image


def stuff(name, a=None, colour=(1, 1, 1), glow=0.0, rough=.75):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n, link = m.node_tree.nodes, m.node_tree.links
    b = n["Principled BSDF"]
    b.inputs["Roughness"].default_value = rough
    b.inputs["Base Color"].default_value = (*colour, 1)
    if glow:
        b.inputs["Emission Color"].default_value = (*colour, 1)
        b.inputs["Emission Strength"].default_value = glow
    if a is not None:
        t = n.new("ShaderNodeTexImage")
        t.image = picture(name, a)
        t.interpolation = "Closest"
        link.new(t.outputs["Color"], b.inputs["Base Color"])
        link.new(t.outputs["Alpha"], b.inputs["Alpha"])
    return m


def box(low, size, material, uv=None, sheet=(64, 64), to=None, parent=None, dims=None):
    """A box as the game has it: uv is where its unfolded skin begins; front is towards the camera."""
    x, y, z = low
    w, d, h = size
    p = [(x, y, z), (x + w, y, z), (x + w, y, z + h), (x, y, z + h), (x, y + d, z), (x + w, y + d, z), (x + w, y + d, z + h), (x, y + d, z + h)]
    faces = [(0, 1, 2, 3), (5, 4, 7, 6), (4, 0, 3, 7), (1, 5, 6, 2), (3, 2, 6, 7), (4, 5, 1, 0)]  # front, back, left, right, top, bottom
    mesh = bpy.data.meshes.new("box")
    mesh.from_pydata(p, [], faces)
    if uv is not None:
        u, v = uv
        tw, td, th = dims or (w, d, h)
        rects = [(u + td, v + td, tw, th), (u + 2 * td + tw, v + td, tw, th), (u, v + td, td, th), (u + td + tw, v + td, td, th), (u + td, v, tw, td), (u + td + tw, v, tw, td)]
        layer = mesh.uv_layers.new()
        for f, (a, b, c, e) in enumerate(rects):
            for k, (s, t) in enumerate(((0, 1), (1, 1), (1, 0), (0, 0))):
                layer.data[f * 4 + k].uv = ((a + s * c) / sheet[0], 1 - (b + t * e) / sheet[1])
    mesh.materials.append(material)
    o = bpy.data.objects.new("box", mesh)
    scene.collection.objects.link(o)
    if parent:
        o.parent = parent
    if to is not None:
        o.matrix_local = to
    return o


def joint(at, turn, parent=None):
    o = bpy.data.objects.new("joint", None)
    scene.collection.objects.link(o)
    o.location = at
    o.rotation_euler = Euler([math.radians(k) for k in turn])
    o.parent = parent
    return o


# him
steve = skin("entity/player/wide/steve", .9)
steve[..., :3] *= .62
face = steve.copy()
face[12, 9:15] = face[11, 9:15]  # his own eyes make room for these
STEVE = stuff("steve", face)
WHITE = stuff("white", colour=(.95, .95, .95), glow=.12, rough=.25)
BLACK = stuff("black", colour=(.004, .004, .004), rough=.12)
FAR = 30.5
neck = joint(place(.695, .70, FAR), (4, 0, 0))
head = joint((0, 0, 0), (-4, 6, 6), neck)
box((-4, -4, 0), (8, 8, 8), STEVE, (0, 0), parent=head)
hat = box((-4.25, -4.25, -.25), (8.5, 8.5, 8.5), STEVE, (32, 0), parent=head, dims=(8, 8, 8))
for side, (px, pz) in ((-1, (.16, .1)), (1, (-.12, .16))):
    x, z, r = side * 2.0, 4.05, 1.08
    box((x - r, -4.62, z - r), (2 * r, .6, 2 * r), WHITE, parent=head)
    k = .38
    box((x + px - k, -4.72, z + pz - k), (2 * k, .2, 2 * k), BLACK, parent=head)
body = joint((0, .6, 0), (0, 0, 6), neck)
box((-4, -2, -12), (8, 4, 12), STEVE, (16, 16), parent=body)
box((-8, -2, -12), (4, 4, 12), STEVE, (40, 16), parent=body)
box((4, -2, -12), (4, 4, 12), STEVE, (32, 48), parent=body)

# the warden
hide = skin("entity/warden/warden", .62)
glows = skin("entity/warden/warden_bioluminescent_layer")
hide[..., :3] = np.clip(hide[..., :3] + glows[..., :3] * glows[..., 3:] * .35, 0, 1)
HIDE = stuff("hide", hide, rough=.6)
BONE = stuff("bone", colour=(.42, .40, .34), rough=.35)
GUM = stuff("gum", colour=(.05, .045, .05), rough=.4)
DEEP = stuff("deep", colour=(.006, .006, .008))
LAMP = stuff("lamp", colour=(1, 1, 1), glow=1.5)
sheet = (128, 128)
BACK = 51
skull = joint(place(.315, .47, BACK), (6, -3, 6))
# the upper half of the head, then the open mouth, then the jaw
upper = box((-8, -5, 0), (16, 10, 9), HIDE, (0, 32), sheet, parent=skull, dims=(16, 10, 16))
lower = box((-8, -5, -12.6), (16, 10, 4.6), HIDE, (0, 32), sheet, parent=skull, dims=(16, 10, 16))
for o, first, last in ((upper, 0, 9), (lower, 11.4, 16)):  # only these rows of the skin
    for loop in o.data.uv_layers[0].data[:16]:
        v = (1 - loop.uv[1]) * 128 - 42
        loop.uv[1] = 1 - (42 + (first if v < 8 else last)) / 128
box((-7.6, -3.0, -9), (15.2, 8, 10), DEEP, parent=skull)
rng = np.random.default_rng(4)


def fang(x, z, wide, long, way):
    """Stepped to a point, as everything here is made of steps."""
    y = -5.05 + .15 * rng.random()
    for part, (w, l) in enumerate(((1, .5), (.68, .3), (.36, .2))):
        low = z + way * long * (0, .5, .8)[part]
        box((x + wide * (1 - w) / 2, y + .08 * part, min(low, low + way * long * l)), (wide * w, 1.3 - .16 * part, long * l), BONE, parent=skull)


for k in range(9):
    fang(-7.6 + k * 1.7, .05, 1.45, (3.6, 5.0, 4.4, 3.4, 3.8, 3.3, 4.5, 5.0, 3.6)[k] + .5 * rng.random(), -1)
for k in range(8):
    fang(-6.8 + k * 1.7, -8.2, 1.4, (3.4, 4.2, 3.0, 2.7, 2.9, 3.1, 4.3, 3.2)[k] + .5 * rng.random(), 1)
box((-7.9, -4.85, -.35), (15.8, 9, .4), GUM, parent=skull)
box((-7.9, -4.85, -8.3), (15.8, 9, .4), GUM, parent=skull)
for side in (-1, 1):
    x, z, r = side * 4.5, 5.9, .72
    box((x - r - .55, -5.06, z - r - .5), (2 * r + 1.1, .2, 2 * r + 1.0), DEEP, parent=skull)
    box((x - r, -5.3, z - r), (2 * r, .4, 2 * r), LAMP, parent=skull)
    box((x - .24, -5.36, z - .24), (.48, .1, .48), BLACK, parent=skull)
box((-24, 0, 1.5), (16, .02, 16), HIDE, (52, 32), sheet, parent=skull, dims=(16, 0, 16))
box((8, 0, 1.5), (16, .02, 16), HIDE, (58, 0), sheet, parent=skull, dims=(16, 0, 16))
trunk = joint((0, 4, -12), (-8, 0, -4), skull)
box((-9, -4, -21), (18, 11, 21), HIDE, (0, 0), sheet, parent=trunk)
box((-9, -4.15, -21), (9, .02, 21), HIDE, (90, 11), sheet, parent=trunk, dims=(9, 0, 21))
right = box((0, -4.15, -21), (9, .02, 21), HIDE, (90, 11), sheet, parent=trunk, dims=(9, 0, 21))
for loop in right.data.uv_layers[0].data:
    loop.uv[0] = 2 * 94.5 / 128 - loop.uv[0]
box((-17, -4, -28), (8, 8, 28), HIDE, (44, 50), sheet, parent=trunk)
box((9, -4, -28), (8, 8, 28), HIDE, (0, 58), sheet, parent=trunk)

# far behind, hardly seen: the wall of the city
bricks = np.tile(skin("block/deepslate_tiles")[:16, :16], (12, 12, 1))
wall = stuff("wall", bricks)
box((-96, 0, -96), (192, 1, 192), wall, (0, 0), (192, 192), Matrix.Translation((0, 86, 0)), dims=(192, 0, 192))


def light(at, to, power, size, spread=180):
    data = bpy.data.lights.new("light", "AREA")
    data.energy, data.size, data.spread = power, size, math.radians(spread)
    o = bpy.data.objects.new("light", data)
    o.location = at
    o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(o)


# the lamp of a cheap camera that sees in the dark, a little below its lens
light((1.0, -14, -5), (0, 40, 1), 15000, 3)
light((-26, 6, 10), (-6, 40, 2), 5200, 6)
light((30, 60, 30), (8, 24, 0), 5000, 8)

camera = bpy.data.cameras.new("camera")
camera.sensor_fit = "VERTICAL"
camera.angle = math.radians(HIGH)
camera.clip_end = 1000
eye = bpy.data.objects.new("camera", camera)
eye.rotation_euler = (math.pi / 2, 0, 0)
scene.collection.objects.link(eye)
scene.camera = eye
scene.world = bpy.data.worlds.new("world")
scene.world.use_nodes = True
scene.world.node_tree.nodes["Background"].inputs[0].default_value = (.012, .012, .012, 1)
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = samples
scene.cycles.use_denoising = True
scene.cycles.transparent_max_bounces = 16
scene.view_settings.view_transform = "Standard"
scene.render.resolution_x, scene.render.resolution_y = wide, wide * 16 // 9
scene.render.filepath = out
bpy.ops.render.render(write_still=True)
