"""The room everything is filmed in: camera, light, and what takes the pictures."""
import math

import bpy
from mathutils import Vector


def fresh(w=1080, h=1080, samples=16, threads=0, clear=True):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = "CYCLES"
    s.cycles.device = "CPU"
    s.cycles.samples = samples
    s.cycles.use_adaptive_sampling = True
    s.cycles.adaptive_threshold = 0.05
    s.cycles.use_denoising = True
    s.cycles.denoiser = "OPENIMAGEDENOISE"
    s.cycles.denoising_quality, s.cycles.denoising_prefilter = "FAST", "FAST"
    s.cycles.max_bounces, s.cycles.diffuse_bounces, s.cycles.glossy_bounces, s.cycles.transparent_max_bounces = 3, 1, 1, 8
    s.cycles.caustics_reflective = s.cycles.caustics_refractive = False
    s.cycles.sample_clamp_indirect = 2.0
    s.render.use_persistent_data = True
    s.render.film_transparent = clear
    s.render.resolution_x, s.render.resolution_y = w, h
    s.render.image_settings.file_format = "PNG"
    s.render.image_settings.color_mode = "RGBA"
    s.render.image_settings.compression = 15
    s.view_settings.view_transform = "Standard"
    if threads:
        s.render.threads_mode, s.render.threads = "FIXED", threads
    c = bpy.data.objects.new("camera", bpy.data.cameras.new("camera"))
    s.collection.objects.link(c)
    s.camera = c
    c.data.clip_end = 5000
    c.data.clip_start = 0.05


def camera(at, to, wide, roll=0.0):
    """wide: how much of the world the picture shows where it looks at."""
    c = bpy.context.scene.camera
    at, to = Vector(at), Vector(to)
    d = to - at
    q = d.to_track_quat("-Z", "Y")
    c.rotation_mode = "QUATERNION"
    from mathutils import Quaternion
    c.rotation_quaternion = q @ Quaternion((0, 0, 1), math.radians(roll))
    c.location = at
    c.data.angle = 2 * math.atan(wide / 2 / d.length)


def lamp(at, to, watts, size, colour=(1, 1, 1)):
    l = bpy.data.lights.new("lamp", "AREA")
    l.energy, l.size, l.color = watts, size, colour
    o = bpy.data.objects.new("lamp", l)
    bpy.context.scene.collection.objects.link(o)
    o.location = at
    o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
    return o


def world(much, colour=(1, 1, 1)):
    w = bpy.data.worlds.new("world")
    bpy.context.scene.world = w
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (*colour, 1)
    w.node_tree.nodes["Background"].inputs[1].default_value = much


def around():
    """Only the part of the picture in which there is something."""
    import numpy as np
    s, c = bpy.context.scene, bpy.context.scene.camera
    bpy.context.view_layer.update()
    back = np.array(c.matrix_world.inverted())
    k = 1 / math.tan(c.data.angle / 2)
    lo, hi = np.array([1.0, 1.0]), np.array([0.0, 0.0])
    wide = max(s.render.resolution_x, s.render.resolution_y)
    fit = np.array([wide / s.render.resolution_x, wide / s.render.resolution_y])
    for o in s.objects:
        if o.type != "MESH" or o.hide_render:
            continue
        co = np.empty(len(o.data.vertices) * 3, np.float32)
        o.data.vertices.foreach_get("co", co)
        m = back @ np.array(o.matrix_world)
        p = co.reshape(-1, 3) @ m[:3, :3].T + m[:3, 3]
        p = p[p[:, 2] < -0.1]
        if len(p):
            q = p[:, :2] / -p[:, 2:] * k * fit / 2 + 0.5
            lo, hi = np.minimum(lo, q.min(0)), np.maximum(hi, q.max(0))
    lo, hi = np.clip(lo - 0.012, 0, 1), np.clip(hi + 0.012, 0, 1)
    s.render.use_border, s.render.use_crop_to_border = True, False
    s.render.border_min_x, s.render.border_min_y = float(lo[0]), float(lo[1])
    s.render.border_max_x, s.render.border_max_y = float(hi[0]), float(hi[1])


def shoot(path):
    if bpy.context.scene.render.film_transparent:
        around()
    bpy.context.scene.render.filepath = str(path)
    bpy.ops.render.render(write_still=True)
