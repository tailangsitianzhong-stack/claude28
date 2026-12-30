"""The sky, painted behind what was filmed: only day and night, the square sun and the square moon.

The sun goes round an axis; `low` is how high (in degrees) it stands in front of the camera at noon. One day is 1.0: 0 sunrise, .25 noon, .5 sunset, .75 midnight.
"""
import math

import cv2
import numpy as np

rng = np.random.default_rng(3)
STARS = np.where(rng.uniform(size=(1080, 3240)) > .9982, rng.uniform(.35, 1, (1080, 3240)), 0)
CLOUD = None


def clouds():
    global CLOUD
    if CLOUD is None:
        n = 128
        a = np.zeros((n, n), np.float32)
        r = np.random.default_rng(11)
        for c, m in ((8, 1.0), (16, .8), (32, .55), (64, .3)):
            g = r.normal(size=(c, c)).astype(np.float32)
            g = np.concatenate([np.concatenate([g, g], 1)] * 2)
            a += m * cv2.resize(g, (2 * n, 2 * n), interpolation=cv2.INTER_CUBIC)[n // 2:n // 2 + n, n // 2:n // 2 + n]
        CLOUD = (a > .85).astype(np.float32)
    return CLOUD


def basis(low, spin=0.0):
    """Where it rises and where it stands at noon. spin turns the whole way round the zenith."""
    n, s = math.radians(low), math.radians(spin)
    r = np.array([[math.cos(s), -math.sin(s), 0], [math.sin(s), math.cos(s), 0], [0, 0, 1]])
    return r @ [-1, 0, 0], r @ [0, math.cos(n), math.sin(n)]


def sun_way(day, low=40.0, spin=0.0):
    a = 2 * math.pi * day
    east, up = basis(low, spin)
    return east * math.cos(a) + up * math.sin(a)


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def colours(day):
    """zenith, horizon, sunset glow, how bright, how much of the stars."""
    s = math.sin(2 * math.pi * day)
    d = float(smooth(s, -.18, .22))
    zen = np.array([10, 12, 34]) * (1 - d) + np.array([96, 150, 250]) * d
    hor = np.array([24, 28, 62]) * (1 - d) + np.array([186, 212, 255]) * d
    dusk = max(0.0, 1 - abs(s) / .5) ** 1.1
    return zen, hor, dusk, d


def light(day, low=40.0, spin=0.0):
    """For Blender: where the sun (or the moon) stands, its colour and strength, and the light of the sky."""
    s = math.sin(2 * math.pi * day)
    _, _, dusk, d = colours(day)
    way = sun_way(day, low, spin)
    if s > -.03:
        c = np.array([1, .95, .84]) * (1 - dusk) + np.array([1, .55, .25]) * dusk
        much = 3.6 * float(smooth(s, -.03, .25)) + .5 * dusk
    else:
        way, c, much = -way, np.array([.55, .68, 1.0]), 1.5 * float(smooth(-s, .03, .25))
    sky = np.array([.17, .21, .40]) * (1 - d) + np.array([.62, .72, .92]) * d + np.array([.28, .12, .06]) * dusk
    return way, c, much, sky


def rays(cam, w, h):
    """cam: 3x3 camera to world, and how wide it sees (the longer side)."""
    k = math.tan(cam["angle"] / 2) / (max(w, h) / 2)
    x, y = np.meshgrid((np.arange(w) + .5 - w / 2) * k, -(np.arange(h) + .5 - h / 2) * k)
    d = np.stack([x, y, -np.ones_like(x)], -1).astype(np.float32)
    d /= np.linalg.norm(d, axis=-1, keepdims=True)
    return d @ np.array(cam["turn"], np.float32).T


def around(d, low, spin):
    """Where a direction is on the way of the sun: how far round (0..1 as a day), and how far beside it."""
    east, up = (v.astype(np.float32) for v in basis(low, spin))
    axis = np.cross(east, up)
    a, b, c = d @ east, d @ up, d @ axis
    return np.arctan2(b, a) / (2 * math.pi) % 1, np.arcsin(np.clip(c, -1, 1)) / (2 * math.pi)


def picture(cam, w, h, day, span=0.0, low=40.0, spin=0.0, drift=0.0, cover=1.0):
    """day: the time in this picture; span: how much of a day goes by while it is taken."""
    s = 2
    d = rays(cam, w // s, h // s)
    up = d[..., 2]
    phi, off = around(d, low, spin)
    el = np.clip(up, 0, 1)[..., None] ** .6
    zen, hor, dusk, bright = colours(day)
    out = (hor * (1 - el) + zen * el).astype(np.float32)
    if dusk > 0:
        sun = sun_way(day, low, spin).astype(np.float32)
        near = np.clip(d @ sun, 0, 1)[..., None] ** 2
        e = np.abs(up)[..., None]
        g = dusk * np.exp(-e * 1.1) * (.70 + .30 * near)
        out = out * (1 - g) + (np.array([255, 138, 60]) * np.exp(-e * 1.6) + np.array([150, 84, 160]) * (1 - np.exp(-e * 1.6))) * g
    night = max(0, (1 - bright) * 1.6 - .6)
    if night:
        st = cv2.remap(STARS.astype(np.float32), ((phi - day) % 1 * 3240).astype(np.float32), ((off * 4 + 1) / 2 * 1080).astype(np.float32), cv2.INTER_NEAREST, borderMode=cv2.BORDER_WRAP)
        out += (st * 235 * night * np.clip(up * 6 + .3, 0, 1))[..., None] * np.array([.9, .92, 1.0])
    out = cv2.resize(out, (w, h), interpolation=cv2.INTER_LINEAR)
    # the sun and the moon are sharp, so they are drawn in full size; behind the clouds, as in the game
    d = rays(cam, w, h)
    up = d[..., 2]
    phi, off = around(d, low, spin)
    for at, colour, glow, big in ((0.0, (255, 250, 214), (255, 206, 120), .019), (0.5, (232, 238, 250), (120, 150, 220), .016)):
        go = (phi - (day + at) + .5) % 1 - .5
        half = max(span, .0008) / 2  # how much of the time it covers this place
        m = np.clip((np.minimum(go + half, big) - np.maximum(go - half, -big)) / (2 * half), 0, 1) * (np.abs(off) < big)
        seen = np.clip(up * 14 + .6, 0, 1)
        soft = np.exp(-(np.maximum(np.abs(off), np.abs(go)) / (big * 2.4)) ** 2) * seen * (.55 if at == 0 else .28)
        out = out + soft[..., None] * np.array(glow)
        m = m * seen
        if at:  # the grey seas of the moon
            u, v = ((go / big + 1) * 4).astype(int).clip(0, 7), ((off / big + 1) * 4).astype(int).clip(0, 7)
            face = MOON[v, u][..., None] * np.array(colour)
        else:
            u = np.maximum(np.abs(go), np.abs(off)) / big
            face = np.where((u > .76)[..., None], np.array([255, 226, 120.0]), np.array(colour, float))
        out = out * (1 - m[..., None]) + face * m[..., None]
    if cover > 0:
        z = np.maximum(up, 1e-3)
        cx, cy = d[..., 0] / z * 11 + drift, d[..., 1] / z * 11
        m = cv2.remap(clouds(), (cx * 1.6 % 128).astype(np.float32), (cy * 1.6 % 128).astype(np.float32), cv2.INTER_NEAREST, borderMode=cv2.BORDER_WRAP)
        m = m * smooth(up, .03, .16) * .78 * cover
        col = np.array([250, 252, 255]) * (.16 + .84 * bright)
        col = col * (1 - .4 * dusk) + np.array([255, 170, 120]) * .4 * dusk * (.4 + .6 * bright)
        out = out * (1 - m[..., None]) + col * m[..., None]
    return np.clip(out, 0, 255).astype(np.float32)


MOON = np.ones((8, 8))
for _y, _x in ((1, 2), (1, 3), (2, 2), (4, 5), (5, 5), (5, 4), (5, 1), (2, 6), (6, 3)):
    MOON[_y, _x] = .80


def camera():
    """What the edit has to know of Blender's camera."""
    import bpy
    c = bpy.context.scene.camera
    bpy.context.view_layer.update()
    return dict(turn=[list(map(float, r)) for r in np.array(c.matrix_world)[:3, :3]], angle=float(c.data.angle), at=[float(v) for v in c.matrix_world.translation])
