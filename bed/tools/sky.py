"""The sky, painted behind what was filmed. It is asked for a stretch of time, not for a moment, so it can go as fast as it likes.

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
        CLOUD = (a > .55).astype(np.float32)
    return CLOUD


def sun_way(day, low=40.0):
    a = 2 * math.pi * day
    n = math.radians(low)
    return np.array([-math.cos(a), math.sin(a) * math.cos(n), math.sin(a) * math.sin(n)])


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


def light(day, low=40.0):
    """For Blender: where the sun (or the moon) stands, its colour and strength, and the light of the sky."""
    s = math.sin(2 * math.pi * day)
    _, _, dusk, d = colours(day)
    way = sun_way(day, low)
    if s > -.03:
        c = np.array([1, .95, .84]) * (1 - dusk) + np.array([1, .55, .25]) * dusk
        much = 3.6 * float(smooth(s, -.03, .25)) + .5 * dusk
    else:
        way, c, much = -way, np.array([.55, .68, 1.0]), .75 * float(smooth(-s, .03, .25))
    sky = np.array([.10, .13, .26]) * (1 - d) + np.array([.62, .72, .92]) * d + np.array([.28, .12, .06]) * dusk
    return way, c, much, sky


def rays(cam, w, h):
    """cam: 3x3 camera to world, and how wide it sees (the longer side)."""
    k = math.tan(cam["angle"] / 2) / (max(w, h) / 2)
    x, y = np.meshgrid((np.arange(w) + .5 - w / 2) * k, -(np.arange(h) + .5 - h / 2) * k)
    d = np.stack([x, y, -np.ones_like(x)], -1).astype(np.float32)
    d /= np.linalg.norm(d, axis=-1, keepdims=True)
    return d @ np.array(cam["turn"], np.float32).T


def around(d, low):
    """Where a direction is on the way of the sun: how far round (0..1 as a day), and how far beside it."""
    n = math.radians(low)
    up, east = np.array([0, math.cos(n), math.sin(n)], np.float32), np.array([-1, 0, 0], np.float32)
    axis = np.cross(east, up)
    a, b, c = d @ east, d @ up, d @ axis
    return np.arctan2(b, a) / (2 * math.pi) % 1, np.arcsin(np.clip(c, -1, 1)) / (2 * math.pi)


def picture(cam, w, h, day, span=0.0, low=40.0, drift=0.0, drift_span=0.0, purple=0.0, cover=1.0, extra=0.0):
    """day: the time at the end of this picture; span: how much of a day went by while it was taken."""
    s = 2
    d = rays(cam, w // s, h // s)
    n = max(1, min(24, int(math.ceil(span / .03))))
    up = d[..., 2]
    out = np.zeros((*d.shape[:2], 3), np.float32)
    phi, off = around(d, low)
    el = np.clip(up, 0, 1)[..., None] ** .6
    bright = 0.0
    for i in range(n):
        t = day - span * (i + .5) / n if span else day
        zen, hor, dusk, dd = colours(t)
        c = hor * (1 - el) + zen * el
        if dusk > 0:
            sun = sun_way(t, low)
            near = np.clip(d @ sun.astype(np.float32), 0, 1)[..., None] ** 2
            e = np.abs(up)[..., None]
            g = dusk * np.exp(-e * 1.1) * (.70 + .30 * near)
            c = c * (1 - g) + (np.array([255, 138, 60]) * np.exp(-e * 1.6) + np.array([150, 84, 160]) * (1 - np.exp(-e * 1.6))) * g
        out += c / n
        bright += dd / n
    # stars, drawn as far as they went
    b = STARS
    if span > .0005:
        k = max(1, min(3239, int(span * 3240)))
        ker = np.ones((1, k), np.float32) / k ** .55
        b = cv2.filter2D(np.concatenate([STARS, STARS, STARS], 1).astype(np.float32), -1, ker)[:, 3240:6480]
    st = cv2.remap(b.astype(np.float32), ((phi - day) % 1 * 3240).astype(np.float32), ((off * 4 + 1) / 2 * 1080).astype(np.float32), cv2.INTER_NEAREST if span < .002 else cv2.INTER_LINEAR, borderMode=cv2.BORDER_WRAP)
    night = (1 - bright) + extra
    out += (st * 235 * max(0, min(1, night * 1.6 - .6)) * np.clip(up * 6 + .3, 0, 1))[..., None] * np.array([.9, .92, 1.0])
    # clouds, square, on their height
    if cover > 0:
        z = np.maximum(up, 1e-3)
        cx, cy = d[..., 0] / z * 11, d[..., 1] / z * 11
        c = clouds()
        if drift_span > .3:
            k = int(min(120, drift_span * 2)) + 1
            c = cv2.filter2D(np.concatenate([c, c, c], 1), -1, np.ones((1, k), np.float32) / k)[:, 128:256]
        near = np.stack([cx + drift, cy], -1) * 1.6
        m = cv2.remap(c, (near[..., 0] % 128).astype(np.float32), (near[..., 1] % 128).astype(np.float32), cv2.INTER_NEAREST if drift_span <= .3 else cv2.INTER_LINEAR, borderMode=cv2.BORDER_WRAP)
        m = m * smooth(up, .03, .16) * .78 * cover
        col = np.array([250, 252, 255]) * (.16 + .84 * bright)
        _, _, dusk, _ = colours(day - span / 2)
        col = col * (1 - .4 * dusk) + np.array([255, 170, 120]) * .4 * dusk * (.4 + .6 * bright)
        out = out * (1 - m[..., None]) + col * m[..., None]
    out = cv2.resize(out, (w, h), interpolation=cv2.INTER_LINEAR)
    # the sun and the moon are sharp, so they are drawn in full size
    dfull = rays(cam, w, h) if s != 1 else d
    phi, off = around(dfull, low)
    for at, colour, glow, big in ((0.0, (255, 250, 214), (255, 206, 120), .021), (0.5, (226, 234, 250), (120, 150, 220), .016)):
        mid = (phi - (day + at) + big) % 1  # behind it is where it was
        go = (phi - (day + at) + .5) % 1 - .5
        inside = (np.abs(off) < big)
        if span < .004:
            m = (inside & (np.abs(go) < big)).astype(np.float32)
            soft = np.exp(-(np.maximum(np.abs(off), np.abs(go)) / (big * 2.4)) ** 2)
        else:
            tail = (-go) % 1
            m = (inside & (np.abs(go) < big)).astype(np.float32)
            long = min(1.0, span * 2.2)
            t = np.clip(1 - tail / max(long, 1e-3), 0, 1) ** (.8 if span < .5 else .25)
            m = np.maximum(m, inside * t * (.92 if at == 0 else .55))
            soft = np.exp(-(off / (big * 2.6)) ** 2) * np.maximum(t, np.exp(-(go / (big * 2.4)) ** 2))
        strong = 1.0 if at == 0 else .5
        up_ = np.clip(dfull[..., 2] * 14 + .6, 0, 1)
        out = out + (soft * .55 * strong * up_)[..., None] * np.array(glow)
        m = (m * up_)[..., None]
        out = out * (1 - m) + np.array(colour) * m
        if at == 0:
            suns = m
    if purple:
        g = (out.mean(-1, keepdims=True) / 255).clip(0, 1.2)
        e = np.clip(dfull[..., 2:3], 0, 1)
        g = np.clip((g - .30) * 1.5 + .16 - .22 * e, 0, 1) ** 1.25  # deeper, so that the streaks stand out
        lo, mid, hi = np.array([26, 8, 60.0]), np.array([132, 52, 196.0]), np.array([255, 232, 250.0])
        t = np.where(g < .5, lo + (mid - lo) * g * 2, mid + (hi - mid) * (g * 2 - 1))
        out = out * (1 - purple) + t * purple
        out = out * (1 - suns) + np.array([255, 246, 232]) * suns
    return np.clip(out, 0, 255)


def camera():
    """What the edit has to know of Blender's camera."""
    import bpy
    c = bpy.context.scene.camera
    bpy.context.view_layer.update()
    return dict(turn=[list(map(float, r)) for r in np.array(c.matrix_world)[:3, :3]], angle=float(c.data.angle), at=[float(v) for v in c.matrix_world.translation])


def spiral(cam, w, h, mid, zoom, turn, purple=1.0, wide=.62, glow=1.0):
    """The sky as a clock that winds inwards for ever. mid: the direction of its middle."""
    import sys
    keep, sys.argv = sys.argv, ["edit", ".", TEX, "none", "none", "1", "64"]
    import edit as ink  # the clock of the last film
    sys.argv = keep
    d = rays(cam, w, h)
    m = np.array(mid, np.float32) / np.linalg.norm(mid)
    a = np.cross([0, 0, 1.0], m).astype(np.float32)
    a /= np.linalg.norm(a)
    b = np.cross(m, a)
    z = np.maximum(d @ m, .05)
    x, y = -(d @ a) / z / wide, -(d @ b) / z / wide
    c = ink.clock(x, y, zoom, turn, ratio=2.1)
    c = cv2.GaussianBlur(c.astype(np.float32), (0, 0), h / 1920 * .8)
    r = np.hypot(x, y)
    lit = np.clip(.40 + .75 * np.exp(-r * 1.1), 0, 1.2)
    base = np.array([20, 6, 44.0]) + np.array([92, 40, 150.0]) * np.exp(-r * .9)[..., None]
    gold = np.array([255, 214, 150.0]) * (1 - .45 * purple) + np.array([216, 150, 255.0]) * .45 * purple
    im = base * (1 - np.clip(c, 0, 1)[..., None] * .5) + (c * lit)[..., None] * gold
    core = np.exp(-(r / .11) ** 1.5)[..., None] * glow
    im = im * (1 - core) + np.array([255, 246, 236.0]) * core * 1.1
    return np.clip(im, 0, 255)


TEX = None
