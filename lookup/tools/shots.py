"""Films the pictures: shots.py <textures> <atlas.png> <folder> <film|steve> [width] [samples] [part/parts] [from:to:step in seconds] [folder with the pictures for his screen]

`film` is what he looks at: one single flight, from the first telephone to the edge. `steve` is he himself, eight seconds later.
"""
import math
import sys
import time
from pathlib import Path

import bpy
import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import place as L  # noqa: E402
from place import F, GAP, GATE, LANE, SPEED, V, rig  # noqa: E402
import stage  # noqa: E402
from mathutils import Matrix  # noqa: E402

FPS, LONG = 60, 15.0
HERO = (0, 41)  # the first one who gets one, at .5 s
STEVE = (0, 26)  # over the edge at 13 s
CUT = 12.25  # from behind him to before him
ease = F.ease


def flow(t, keys):
    """Through all the keys (time, numbers), without a corner and without swinging over."""
    ts = np.array([k[0] for k in keys], float)
    v = np.array([np.concatenate([np.ravel(q) for q in k[1:]]) for k in keys], float)
    t = min(max(t, ts[0]), ts[-1])
    h = np.diff(ts)[:, None]
    d = np.diff(v, axis=0) / h
    m = np.zeros_like(v)
    for k in range(1, len(ts) - 1):
        a, b = d[k - 1], d[k]
        w0, w1 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
        same = a * b > 0
        m[k] = np.where(same, (w0 + w1) / np.where(same, w0 / np.where(a == 0, 1, a) + w1 / np.where(b == 0, 1, b), 1), 0)
    m[0], m[-1] = d[0], d[-1]
    k = min(len(ts) - 2, int(np.searchsorted(ts, t, "right")) - 1)
    s = (t - ts[k]) / h[k, 0]
    return (2 * s ** 3 - 3 * s ** 2 + 1) * v[k] + (s ** 3 - 2 * s ** 2 + s) * h[k] * m[k] + (3 * s ** 2 - 2 * s ** 3) * v[k + 1] + (s ** 3 - s ** 2) * h[k] * m[k + 1]


def split(v):
    return v[:3], v[3:6], float(v[6])


def film_camera(t):
    """Eye, where it looks, half the height of the picture as a tangent."""
    y = GATE + SPEED * .5 - SPEED * min(t, 1.2)  # with the first one
    if t < 0:
        y = GATE + SPEED * .5 - SPEED * t
    g = y - GATE
    k = [(-2.0, (-7, -46, 54), (1, 0, 27.5), .46), (.0, (-7, -46, 54), (1, 0, 27.5), .46), (.9, (-6, -42, 52), (0, 0, 26.5), .42), (1.5, (-3, -62, 68), (0, 2, 24), .50)]
    k = [(a, np.add(b, (0, y, 0)), np.add(c, (0, y, 0)), w) for a, b, c, w in k]
    k += [(2.5, (-6, GATE - 230, 200), (0, GATE - 20, 10), .56), (3.3, (-10, GATE - 520, 290), (0, GATE - 230, 0), .56), (4.25, (0, 170, 250), (0, 450, 0), .56),
          (5.1, (14, -120, 170), (4, 60, 0), .58), (6.2, (26, -206, 74), (2, -10, -46), .56), (8.0, (10, -196, 58), (2, -14, -70), .54), (14.0, (-26, -190, 50), (0, -14, -78), .54)]
    return split(flow(t, k))


def steve_pose(t):
    p = {k: np.array(v, float) for k, v in F.HOLD[1].items()}
    p.update(phone=np.array((.2, -9.5, 19.0)), handL=np.array((3.4, -8.3, -6.3)), head=np.array((0, 33 + .6 * math.sin(t * 1.7), 0)))
    # he likes it: his hand comes from the side and touches the heart
    go = ease((t - 8.36) / .24) - ease((t - 8.74) / .30)
    hit = math.exp(-((t - 8.64) / .045) ** 2)
    rest = np.array((-3.2, -6.9, -7.4))
    p["handR"] = rest + go * (np.array((-3.3, -8.6, -4.2)) - rest) + np.array((0, -.75, -.7)) * hit
    # and later, on his way down, the next film
    up = ease((t - 13.62) / .20) - ease((t - 13.86) / .25)
    p["handR"] = p["handR"] + up * np.array((1.0, -1.6, 4.4))
    # while his screen is the whole picture his hands are not in it
    away = np.array((0, 1.5, -4.5)) * (1 - ease((t - 8.02) / .36) + ease((t - 14.40) / .35))
    p["handL"], p["handR"] = p["handL"] + away, p["handR"] + away
    return p


def steve_place(t):
    y = SPEED * (13.0 - t)
    if y > 0:
        return np.array([0, y, 0.0]), (0, 0, .7 * math.sin(t * 1.3)), 0
    s = -y / SPEED
    tip = 34 * ease(s / .55) + 16 * s
    return np.array([0, y - 5 * s, -.5 * L.FALL * s * s]), (14 * s, tip, .7 * math.sin(t * 1.3) - 7 * s), s


def steve_screen(t):
    """Where his screen is in the world."""
    at, way, s = steve_place(t)
    return L.Crowd.matrix(at, way, s) @ F.phone_at(steve_pose(t))


WIDE = .90  # so near that his screen fills the picture, and still before his face
NEAR = F.TALL / 2 / WIDE


def steve_camera(t):
    m = steve_screen(t)
    at, _, s = steve_place(t)
    m[:3, 3] += m[:3, 2] * .04
    c, up = m[:3, 3], m[:3, 1]
    by = lambda r, u, n: c + m[:3, :3] @ np.array([r, u, n], float)  # as the telephone has it: right, up, out of the screen
    q = lambda x, y, z: at + np.array([x, y, z])
    if t < CUT:
        k = [(8.0, by(0, 0, NEAR), c, WIDE), (8.14, by(.1, .1, NEAR * 1.01), c, WIDE), (8.42, by(3.6, 1.3, 5.7), by(.35, -.1, 0), 1.0), (8.9, by(5.2, 1.9, 6.6), by(.3, -.2, 0), .96), (9.25, by(9.6, 2.2, 13), by(.3, -.4, 0), .66), (9.7, q(-11, 15, 43), q(-1, -9, 20), .60),
             (10.4, q(-9, 46, 66), q(1, -18, 14), .58), (11.1, q(-5, 40, 166), q(1, -38, 0), .56), (11.7, q(-2, -14, 226), q(1, -40, 0), .52), (CUT + .1, q(1, -62, 262), q(0, -46, 0), .46)]
        eye, to, w = split(flow(t, k))
        return eye, to, w, ease((9.4 - t) / .6) * up - ease((t - 10.4) / 1.0) * rig.Y  # from above, the way they go is up
    k = [(CUT, (-13, -92, 40), (0, 14, 17), .40), (12.9, (-15, -86, 38), (0, 4, 16), .40), (13.3, q(-17, -70, 28), q(0, -4, 14), .42), (13.7, q(-22, -44, 40), q(0, -7, 18), .50), (14.1, by(9.5, 3.5, 15), by(.5, 0, 0), .66),
         (14.46, by(6.4, .6, 5.6), by(.3, 0, 0), .86), (14.72, by(2.4, .1, 4.9), by(.1, 0, 0), .90), (14.92, by(0, 0, NEAR * 1.03), c, WIDE), (15.0, by(0, 0, NEAR), c, WIDE)]
    eye, to, w = split(flow(t, k))
    return eye, to, w, ease((t - 13.8) / .6) * up


def look(eye, to, w, up=(0, 0, 0)):
    d = rig.unit(np.asarray(to) - eye)
    u = np.asarray(up, float) + (1 - min(1, np.linalg.norm(up))) * rig.Z
    x = rig.unit(np.cross(d, u))
    m = np.eye(4)
    m[:3, 0], m[:3, 1], m[:3, 2], m[:3, 3] = x, np.cross(x, d), -d, eye
    c = bpy.context.scene.camera
    c.matrix_world = Matrix(m.tolist())
    c.data.sensor_fit = "VERTICAL"
    c.data.angle = 2 * math.atan(w)
    return np.asarray(eye), m[:3, :3], (w * 9 / 16, w)


def shine(name, watts, size):
    """The light of a telephone on who holds it."""
    l = bpy.data.lights.new(name, "AREA")
    l.shape, l.size, l.size_y, l.energy, l.color = "RECTANGLE", F.WIDE, F.TALL, watts, (.72, .88, 1)
    o = bpy.data.objects.new(name, l)
    bpy.context.scene.collection.objects.link(o)
    return o


def aim(o, m):
    """Out of the screen."""
    q = np.eye(4)
    q[:3, 0], q[:3, 1], q[:3, 2] = -m[:3, 0], m[:3, 1], -m[:3, 2]
    q[:3, 3] = m[:3, 3] + m[:3, 2] * .25
    o.matrix_world = Matrix(q.tolist())


class Own:
    """His own telephone: it shows a real film."""

    def __init__(self, folder):
        self.folder = Path(folder)
        m = self.mat = bpy.data.materials.new("own screen")
        m.use_nodes = True
        m["own"] = True
        n, l = m.node_tree.nodes, m.node_tree.links
        n.remove(n["Principled BSDF"])
        self.tex, e = n.new("ShaderNodeTexImage"), n.new("ShaderNodeEmission")
        self.tex.extension = "EXTEND"
        l.new(self.tex.outputs[0], e.inputs[0])
        l.new(e.outputs[0], next(k for k in n if k.type == "OUTPUT_MATERIAL").inputs[0])
        m.cycles.emission_sampling = "NONE"
        self.last = None

    def at(self, t):
        f = self.folder / f"{round(t * FPS):04d}.png"
        if not f.exists():
            all_ = sorted(self.folder.glob("*.png"))
            f = min(all_, key=lambda q: abs(int(q.stem) - round(t * FPS)))
        if f != self.last:
            if self.tex.image:
                bpy.data.images.remove(self.tex.image)
            self.tex.image, self.last = bpy.data.images.load(str(f)), f


if __name__ == "__main__":
    TEX, ATLAS, OUT, name = sys.argv[1], sys.argv[2], Path(sys.argv[3]), sys.argv[4]
    wide, samples = (int(sys.argv[k]) if len(sys.argv) > k else d for k, d in ((5, 1080), (6, 6)))
    part, parts = (int(v) for v in sys.argv[7].split("/")) if len(sys.argv) > 7 else (0, 1)
    a, b, step = (float(v) for v in sys.argv[8].split(":")) if len(sys.argv) > 8 else (0, 8, 1 / FPS)
    V.TEX = F.TEX = TEX
    stage.fresh(wide, wide * 16 // 9, samples, 0, False)
    s = bpy.context.scene
    s.render.image_settings.color_mode = "RGB"
    s.cycles.sample_clamp_indirect = 1.0
    import os
    if os.environ.get("QUICK"):  # what lies in the corners is guessed from what is near
        s.cycles.use_fast_gi, s.cycles.fast_gi_method = True, "REPLACE"
        s.cycles.ao_bounces = s.cycles.ao_bounces_render = 1
    bpy.context.scene.camera.data.clip_end = 9000
    sun = bpy.data.lights.new("sun", "SUN")
    sun.energy, sun.angle, sun.color = 1.5, .25, (.93, .96, 1)
    o = bpy.data.objects.new("sun", sun)
    s.collection.objects.link(o)
    o.rotation_euler = (math.radians(-32), math.radians(-24), 0)
    machine = L.Machine()
    crowd = L.Crowd(ATLAS, {(1, 15): "steve"} if name == "film" else {})
    lamp = shine("lamp", 0, 0)
    if name == "steve":
        own = Own(sys.argv[9])
        he = F.Folk("steve", crowd.shell, own.mat, 1.0, .10, "he")
        body, mine = bpy.data.objects.new("he", None), None
    L.mist_everywhere()
    n0, n1, n = round(a * FPS), round(b * FPS), max(1, round(step * FPS))
    OUT.mkdir(parents=True, exist_ok=True)
    for f in list(range(n0, n1, n))[part::parts]:
        path = OUT / (f"m{-f:03d}.png" if f < 0 else f"{f:04d}.png")
        if path.exists():
            continue
        t, began = f / FPS, time.time()
        if name == "film":
            cam = look(*film_camera(t))
            m = F.phone_at(F.HOLD[0])
            m[:3, 3] += crowd.place(*HERO, t)[0]
            lamp.data.energy = 420 * ease((t - .45) / .15) * (1 - ease((t - 2) / 1))
            aim(lamp, m)
            many = crowd.at(t, cam, bare=[(i, j) for i in (-1, 0, 1) for j in range(30, 41)])
        else:
            cam = look(*steve_camera(t))
            m = steve_screen(t)
            aim(lamp, m)
            lamp.data.energy = 420
            own.at(t)
            at, way, s_ = steve_place(t)
            old = mine
            mine = he.mesh(steve_pose(t))
            if old is None:
                body = bpy.data.objects.new("he", mine)
                s.collection.objects.link(body)
            else:
                body.data = mine
                bpy.data.meshes.remove(old)
            body.matrix_world = Matrix(L.Crowd.matrix(at, way, s_).tolist())
            many = crowd.at(t, cam, but=(STEVE,))
        machine.at(t)
        s.render.filepath = str(path)
        ready = time.time()
        bpy.ops.render.render(write_still=True)
        print(f"{name} {t:.2f}s {many} people, {ready - began:.1f} + {time.time() - ready:.1f} s", flush=True)
