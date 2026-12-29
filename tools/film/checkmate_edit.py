#!/usr/bin/env python3
"""The second half of the Checkmate video: Steve in black and white, cut to the beat.

    checkmate_edit.py <client.jar> <out dir> <width> <height> <fps> <last picture of the game> [from to [sheet step]]

Times are those of the piece it is cut like; it begins at 5.4 s and ends at 15.5 s. Steve is drawn here, from the skin
that is in the game's own jar, with arms that bend softly.
"""
import io
import math
import os
import sys
import zipfile
from multiprocessing import Pool

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

cv2.setNumThreads(1)
HERE = os.path.dirname(os.path.abspath(__file__))
FROM, TO = 5.4, 15.5
# how much faster than the film the times here run: they are those of the piece it is cut like, and a track of other speed is given by BEAT, its seconds to a beat
RUNS = 0.680 / float(os.environ.get('BEAT', 0.680))
FINE = 16  # texels of ours to one of the skin
W = H = 0
SIZE = 0.0  # the square everything is laid out in
SKIN = {}
PLAIN = os.environ.get('FACE', 'plain') == 'plain'  # his own face; or 'sly': brows, narrow eyes, half a smile


# ---------------------------------------------------------------- small things
def smooth(a, b, x):
    u = min(1, max(0, (x - a) / (b - a)))
    return u * u * (3 - 2 * u)


def out(a, b, x):
    u = min(1, max(0, (x - a) / (b - a)))
    return 1 - (1 - u) ** 3


def rot(x=0, y=0, z=0):
    """Degrees; first about x, then y, then z."""
    x, y, z = np.radians([x, y, z])
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    m = np.eye(4)
    m[:3, :3] = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    return m


def move(x, y, z):
    m = np.eye(4)
    m[:3, 3] = (x, y, z)
    return m


def noise(w, h, cell, seed):
    rng = np.random.default_rng(seed)
    small = rng.random((h // cell + 3, w // cell + 3)).astype(np.float32)
    return cv2.resize(small, (w, h), interpolation=cv2.INTER_CUBIC)


# ---------------------------------------------------------------- the model
class Box:
    """A box with its middle at the origin of its matrix; a texture and a gain for each side."""

    def __init__(self, matrix, w, h, d, sides, caster=True):
        self.matrix, self.w, self.h, self.d, self.sides, self.caster = matrix, w, h, d, sides, caster

    def faces(self):
        """What is on each side, its corners in the world and where it looks."""
        half = np.array([self.w, self.h, self.d]) / 2
        for name, corners in CORNERS.items():
            yield self.sides[name], (np.array(corners) * half) @ self.matrix[:3, :3].T + self.matrix[:3, 3], self.matrix[:3, :3] @ np.array(NORMALS[name], float)

    def blocks(self):
        return [(self.matrix, (self.w, self.h, self.d))] if self.caster else []


class Limb:
    """An arm of one piece: cross-sections one after the other along a line that bends softly at the shoulder and at the elbow."""

    def __init__(self, shoulder, pose, skin):
        self.skin = skin
        self.cuts, self.frames = bent(shoulder, pose, 48)

    def faces(self):
        square = {name: np.array([[x * 2, 0, z * 2, 1] for x, _, z in corners], float) for name, corners in CORNERS.items()}
        for i in range(len(self.cuts) - 1):
            up, low = self.frames[i], self.frames[i + 1]
            a, b = int(round(self.cuts[i] * FINE)), int(round(self.cuts[i + 1] * FINE))
            for name in ('front', 'back', 'left', 'right'):
                world = np.concatenate([square[name][:2] @ up.T, square[name][2:] @ low.T])[:, :3]
                normal = (up[:3, :3] + low[:3, :3]) @ np.array(NORMALS[name], float)
                yield self.skin[name][a:b], world, normal / np.linalg.norm(normal)
        for name, m, y in (('top', self.frames[0], 1), ('bottom', self.frames[-1], -1)):
            yield self.skin[name], (square[name] @ m.T)[:, :3], m[:3, 1] * y

    def blocks(self):
        out = []
        for i in range(0, len(self.cuts) - 2, 2):
            m = self.frames[i + 1].copy()
            m[:3, 3] = (self.frames[i][:3, 3] + self.frames[i + 2][:3, 3]) / 2
            out.append((m, (3.7, self.cuts[i + 2] - self.cuts[i] + 0.8, 3.7)))
        return out


def about(x, z):
    return cv2.Rodrigues(np.radians([x, 0.0, z]))[0]


def bent(shoulder, pose, parts):
    """How far down the arm each section is, and its frame. The pose: how far the upper arm is raised forward and to his left, and
    how far the lower one is bent forward and to his left from there. A fifth stretches it a little. Nothing ever twists."""
    raised, bend = math.radians(math.hypot(*pose[:2])), math.radians(math.hypot(*pose[2:4]))
    longer = pose[4] if len(pose) > 4 else 1.0
    # a joint is so long that the inner side of it has room
    top, elbow = min(4.6, max(1.0, 2.1 * raised)), min(6.0, max(1.5, 2.2 * bend))
    begins = min(max(6.4 - elbow / 2, 0.2 + top * 0.75), 11 - elbow)
    cuts = [12 * i / parts for i in range(parts + 1)]
    at = np.array([0.0, 2.0, 0.0])
    frames = []
    before = None
    for c in cuts:
        u, v = min(1, max(0, (c - 0.2) / top)), min(1, max(0, (c - begins) / elbow))
        r = about(-pose[0] * u, pose[1] * u) @ about(-pose[2] * v, pose[3] * v)
        if before is not None:
            at = at - (r[:, 1] + before[:, 1]) / 2 * (12 / parts) * longer
        before = r
        m = np.eye(4)
        m[:3, :3], m[:3, 3] = r, at
        frames.append(shoulder @ m)
    return cuts, frames


CORNERS = {  # top left, top right, bottom right, bottom left as seen from outside
    'front': [(-1, 1, 1), (1, 1, 1), (1, -1, 1), (-1, -1, 1)], 'back': [(1, 1, -1), (-1, 1, -1), (-1, -1, -1), (1, -1, -1)],
    'right': [(-1, 1, -1), (-1, 1, 1), (-1, -1, 1), (-1, -1, -1)], 'left': [(1, 1, 1), (1, 1, -1), (1, -1, -1), (1, -1, 1)],
    'top': [(-1, 1, -1), (1, 1, -1), (1, 1, 1), (-1, 1, 1)], 'bottom': [(-1, -1, 1), (1, -1, 1), (1, -1, -1), (-1, -1, -1)]}
NORMALS = {'front': (0, 0, 1), 'back': (0, 0, -1), 'right': (-1, 0, 0), 'left': (1, 0, 0), 'top': (0, 1, 0), 'bottom': (0, -1, 0)}


def sides(u, v, w, h, d, cut=None):
    """Where they are on the skin; cut takes only some rows of those around."""
    a, b = cut or (0, h)
    around = {'right': (u, d), 'front': (u + d, w), 'left': (u + d + w, d), 'back': (u + 2 * d + w, w)}
    parts = {k: SKIN['all'][(v + d + a) * FINE:(v + d + b) * FINE, x * FINE:(x + n) * FINE] for k, (x, n) in around.items()}
    parts['top'] = SKIN['all'][v * FINE:(v + d) * FINE, (u + d) * FINE:(u + d + w) * FINE]
    parts['bottom'] = SKIN['all'][v * FINE:(v + d) * FINE, (u + d + w) * FINE:(u + d + 2 * w) * FINE]
    return parts


def load(jar):
    with zipfile.ZipFile(jar) as z:
        skin = np.asarray(Image.open(io.BytesIO(z.read('assets/minecraft/textures/entity/player/wide/steve.png'))).convert('RGBA')).astype(np.float32) / 255
    gray = skin[..., :3] @ np.array([0.45, 0.45, 0.10], np.float32)
    # skin bright, clothes dark
    r, g, b = skin[..., 0], skin[..., 1], skin[..., 2]
    cloth = (b > r * 1.05) & (skin[..., 3] > 0)
    gray = np.where(cloth, gray * 0.42, np.clip((gray - 0.10) * 2.0, 0.02, 1))
    fine = np.repeat(np.repeat(gray, FINE, 0), FINE, 1).astype(np.float32)
    rng = np.random.default_rng(5)
    SKIN['all'] = np.clip(fine * (1 + 0.10 * (noise(fine.shape[1], fine.shape[0], 5, 1) - 0.5) + rng.normal(0, 0.03, fine.shape).astype(np.float32)), 0, 1)
    SKIN['plain'] = SKIN['all'][8 * FINE:16 * FINE, 8 * FINE:16 * FINE].copy()
    chess = np.asarray(Image.open(os.path.join(HERE, '../../checkmate/src/main/resources/assets/checkmate/textures/entity/chess.png')).convert('L')).astype(np.float32) / 255
    SKIN['chess'] = chess


def face(look=0, narrow=0.35, smile=0.0, glow=False):
    """The front of the head: eyes that look aside, lids that come down, a corner of the mouth that goes up."""
    f = SKIN['plain'].copy()
    if PLAIN:
        return f
    n = FINE
    lid = float(np.median(f[2 * n:3 * n, 3 * n:5 * n]))
    for col in (1, 5):
        f[4 * n:5 * n, col * n:(col + 2) * n] = 1.0
        at = col + (0.5 + 0.5 * look if look else (1 if col == 1 else 0))
        x = int(at * n)
        f[4 * n:5 * n, x:x + n] = 0.03
        f[4 * n + 6:4 * n + 9, x + 3:x + 6] = 0.9
        # the brow falls to the nose
        for i in range(2 * n):
            inner = i / (2 * n) if col == 1 else 1 - i / (2 * n)
            down = int((narrow * 0.7 + 0.18 * inner * (narrow > 0)) * n)
            f[4 * n - 5:4 * n + down, col * n + i] = lid * 0.55
            f[4 * n + max(0, down - 4):4 * n + down + 1, col * n + i] = 0.02
    if smile > 0:
        y, x0, x1 = 6 * n + n // 2, 2 * n, 6 * n
        for x in range(x0, x1):
            u = (x - x0) / (x1 - x0)
            up = int(smile * n * (0.15 + 0.85 * u ** 3))
            f[y - up:y - up + 5 + int(5 * smile * u), x] = 0.02
        f[y - int(smile * n) - 4:y + 2, x1:x1 + 4] = 0.05
    return f


def arm(side, pose, body):
    u, v = (40, 16) if side == 'right' else (32, 48)
    limb = Limb(body @ move(-6 if side == 'right' else 6, 10, 0), pose, sides(u, v, 4, 12, 4))
    return limb, limb.frames[-1]


REACHED = {}


def reach(side, hand, along):
    """The arm that brings the end of the hand there, seen from the body, the lower half pointing that way, and that goes through neither
    the body nor the head."""
    key = (side, tuple(hand), tuple(along))
    if key in REACHED:
        return REACHED[key]
    want = np.array(hand, float)
    way = np.array(along, float) / np.linalg.norm(along)
    base = move(-6 if side == 'right' else 6, 10, 0)
    out = -1 if side == 'right' else 1

    def wrong(p):
        frames = np.array(bent(base, p, 12)[1])
        at = frames[:, :3, 3]
        value = np.linalg.norm(at[-1] - want) + 2.0 * np.linalg.norm(-frames[-1][:3, 1] - way)
        value += 0.05 * max(0, math.hypot(p[2], p[3]) - 125) + 0.05 * max(0, math.hypot(p[0], p[1]) - 100)
        # how deep the line of it is in the body, two texels being its own half
        value += 40 * max(0, p[4] - 1.24) + 40 * max(0, 1 - p[4]) + 1.5 * abs(p[4] - 1)
        for low, high, gap in (((-4, 0, -2), (4, 12, 2), 1.9), ((-4, 12, -4), (4, 20, 4), np.array([1.9, 0.2, 1.9]))):
            deep = np.minimum(at[4:] - np.array(low) + gap, np.array(high) + gap - at[4:]).min(1)
            value += 0.6 * np.clip(deep, 0, None).sum()
        return value

    rng = np.random.default_rng(3)
    best, value = None, 1e9
    for start in ((40, 10 * out, 80, -40 * out), (10, 20 * out, 100, 0), (60, -10 * out, 60, -60 * out)):
        p = np.array([*start, 1.05], float)
        v = wrong(p)
        step = 40.0
        for i in range(500):
            tried = p + rng.normal(0, step, 5) * (1, 1, 1, 1, 0.004)
            w = wrong(tried)
            if w < v:
                p, v = tried, w
            step = max(0.8, step * 0.99)
        if v < value:
            best, value = p, v
    REACHED[key] = tuple(best)
    return REACHED[key]


def steve(head=(0, 0, 0), lean=0, turn=0, right=(0, 0, -4, 8), left=(0, 0, 4, 8), legs=True, roll=0, **looks):
    """head: down, to his left, tilt. An arm is four angles, or a place for the hand and a way for the lower arm."""
    base = rot(0, turn, 0) @ move(0, 12, 0) @ rot(lean, 0, roll)
    boxes = [Box(base @ move(0, 6, 0), 8, 12, 4, sides(16, 16, 8, 12, 4))]
    h = sides(0, 0, 8, 8, 8)
    h['front'] = face(**looks)
    neck = base @ move(0, 12, 0) @ rot(-lean, 0, 0) @ rot(*head)
    boxes.append(Box(neck @ move(0, 4, 0), 8, 8, 8, h))
    ends = {}
    for side, pose in (('right', right), ('left', left)):
        if len(pose) == 2:
            pose = reach(side, *pose)
        else:
            pose = (pose[0], pose[2], pose[3], 0)
        limb, end = arm(side, pose, base)
        boxes.append(limb)
        ends[side] = end
    if legs:
        low = rot(0, turn, 0)
        boxes.append(Box(low @ move(-2, 12, 0) @ rot(0, 0, -2) @ move(0, -6, 0), 4, 12, 4, sides(0, 16, 4, 12, 4)))
        boxes.append(Box(low @ move(2, 12, 0) @ rot(-6, 0, 2) @ move(0, -6, 0), 4, 12, 4, sides(16, 48, 4, 12, 4)))
    return boxes, ends, neck


SHAPES = {  # as in Pieces.java: middle, foot, middle, wide, high, deep, whether of its own colour (0), the other (1) or gold (2)
    'p': [(0, 0, 0, 5.4, 1.5, 5.4, 0), (0, 1.5, 0, 3.6, 1, 3.6, 0), (0, 2.5, 0, 2.2, 2.5, 2.2, 0), (0, 5, 0, 3.8, 3.6, 3.8, 0)],
    'r': [(0, 0, 0, 6, 1.5, 6, 0), (0, 1.5, 0, 4.2, 5.5, 4.2, 0), (0, 7, 0, 5.6, 2, 5.6, 0)] + [(a, 9, b, 1.8, 1.6, 1.8, 0) for a in (-1.9, 1.9) for b in (-1.9, 1.9)],
    'n': [(0, 0, 0, 6, 1.5, 6, 0), (0, 1.5, -.4, 3.4, 2, 4.4, 0), (0, 3.5, -.8, 2.8, 5, 3.2, 0), (0, 7, .6, 3, 3.4, 4.4, 0), (0, 6.8, 3.4, 2.6, 2.4, 2.4, 0), (-.9, 10.4, -.8, .9, 1.6, .9, 0),
          (.9, 10.4, -.8, .9, 1.6, .9, 0), (0, 3.5, -2.8, 1.2, 7, 1, 2), (0, 8.8, 1.4, 3.3, .8, .8, 1)],
    'b': [(0, 0, 0, 6, 1.5, 6, 0), (0, 1.5, 0, 4, 1.2, 4, 0), (0, 2.7, 0, 2.4, 4.3, 2.4, 0), (0, 7, 0, 4, 3.4, 4, 0), (0, 10.4, 0, 2.4, 1.4, 2.4, 0), (0, 11.8, 0, 1.2, 1.2, 1.2, 2)],
    'q': [(0, 0, 0, 6.6, 1.6, 6.6, 0), (0, 1.6, 0, 4.8, 1.2, 4.8, 0), (0, 2.8, 0, 2.8, 6.2, 2.8, 0), (0, 9, 0, 4.6, 1.2, 4.6, 2), (0, 10.2, 0, 5.6, 1.6, 5.6, 0), (0, 11.8, 0, 2.2, 2.4, 2.2, 2)]
         + [(a, 11.8, b, 1.2, 1.8, 1.2, 0) for a in (-2.2, 2.2) for b in (-2.2, 2.2)],
    'k': [(0, 0, 0, 6.8, 1.6, 6.8, 0), (0, 1.6, 0, 5, 1.2, 5, 0), (0, 2.8, 0, 3.4, 7, 3.4, 0), (0, 9.8, 0, 5, 1.2, 5, 2), (0, 11, 0, 5.8, 2, 5.8, 0), (0, 13, 0, 3.4, 1, 3.4, 0), (0, 14, 0, 1.2, 4, 1.2, 2),
          (0, 15.4, 0, 3.6, 1.2, 1.2, 2)]}


def piece(kind, black, matrix, size=0.5, caster=False):
    boxes = []
    for x, y, z, w, h, d, of in SHAPES[kind]:
        tone = {0: 0.10 if black else 0.92, 1: 0.92 if black else 0.10, 2: 0.70}[of]
        flat = np.full((4, 4), tone, np.float32)
        boxes.append(Box(matrix @ move(x * size, (y + h / 2) * size, z * size), w * size, h * size, d * size, {k: flat for k in CORNERS}, caster))
    return boxes


# ---------------------------------------------------------------- the camera
class Camera:
    def __init__(self, eye, to, fov, tilt=0, shift=(0, 0)):
        eye, to = np.array(eye, float), np.array(to, float)
        back = eye - to
        back /= np.linalg.norm(back)
        side = np.cross((0, 1, 0), back)
        side /= np.linalg.norm(side)
        up = np.cross(back, side)
        t = math.radians(tilt)
        side, up = side * math.cos(t) + up * math.sin(t), up * math.cos(t) - side * math.sin(t)
        self.eye, self.axes = eye, np.stack([side, up, -back])
        self.focal = SIZE / 2 / math.tan(math.radians(fov / 2))
        self.cx, self.cy = W / 2 + shift[0] * SIZE, MIDDLE() + shift[1] * SIZE

    def see(self, points):
        """On the picture, and how far."""
        p = (np.asarray(points) - self.eye) @ self.axes.T
        z = np.maximum(p[:, 2], 1e-3)
        return np.stack([self.cx + self.focal * p[:, 0] / z, self.cy - self.focal * p[:, 1] / z], 1), p[:, 2]


def MIDDLE():
    return H * (0.5 if W >= H else 0.47)


def draw(boxes, camera, key, fill=0.10, rim=0.0, shadow=True, gain=1.0):
    """Gray and mask. key: where the light is, how strong."""
    gray = np.zeros((H, W), np.float32)
    deep = np.full((H, W), 1e9, np.float32)
    normal = np.zeros((H, W), np.int16) - 1
    normals = []
    for box in boxes:
        for texture, world, n in box.faces():
            if (camera.eye - world[0]) @ n <= 0:
                continue
            flat, z = camera.see(world)
            if z.min() < 0.5:
                continue
            x0, y0 = np.floor(flat.min(0)).astype(int) - 1
            x1, y1 = np.ceil(flat.max(0)).astype(int) + 2
            x0, y0, x1, y1 = max(0, x0), max(0, y0), min(W, x1), min(H, y1)
            if x0 >= x1 or y0 >= y1:
                continue
            th, tw = texture.shape
            to = (flat - (x0, y0)).astype(np.float32)
            # the outline of the side, then what is on it
            plate = cv2.getPerspectiveTransform(np.array([[0, 0], [tw, 0], [tw, th], [0, th]], np.float32) - 0.5, to)
            put = cv2.warpPerspective(texture, plate, (x1 - x0, y1 - y0), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
            inside = np.zeros((y1 - y0, x1 - x0), np.uint8)
            cv2.fillConvexPoly(inside, np.round(to * 16).astype(np.int32), 1, cv2.LINE_8, 4)
            # one over the distance is flat on the picture
            a = np.concatenate([to, np.ones((4, 1), np.float32)], 1)
            c = np.linalg.lstsq(a.astype(float), 1 / z, rcond=None)[0]
            xs = np.arange(x1 - x0, dtype=np.float32)
            ys = np.arange(y1 - y0, dtype=np.float32)[:, None]
            far = 1 / np.maximum(c[0] * xs + c[1] * ys + c[2], 1e-6)
            win = (inside > 0) & (far < deep[y0:y1, x0:x1])
            deep[y0:y1, x0:x1][win] = far[win]
            gray[y0:y1, x0:x1][win] = put[win]
            normal[y0:y1, x0:x1][win] = len(normals)
            normals.append(n)
    mask = normal >= 0
    if not mask.any():
        return gray, mask.astype(np.float32)
    # light, reckoned coarsely: where each spot is, and whether anything stands before the lamp
    step = 3
    d = deep[::step, ::step]
    on = mask[::step, ::step]
    ys, xs = np.nonzero(on)
    z = d[ys, xs]
    across = np.stack([(xs * step - camera.cx) / camera.focal * z, -(ys * step - camera.cy) / camera.focal * z, z], 1)
    where = across @ camera.axes + camera.eye
    ns = np.array(normals)[normal[::step, ::step][ys, xs]]
    place, strong = key
    to = np.array(place, float) - where
    dist = np.linalg.norm(to, axis=1)
    to /= dist[:, None]
    lit = np.clip((to * ns).sum(1), 0, 1) ** 0.8
    if shadow:
        start = where + ns * 0.08
        for block, much in [b for box in boxes for b in box.blocks()]:
            inv = np.linalg.inv(block)
            o = start @ inv[:3, :3].T + inv[:3, 3]
            v = to @ inv[:3, :3].T
            v = np.where(np.abs(v) < 1e-6, 1e-6, v)
            half = np.array(much) / 2 - 0.02
            a, b = (-half - o) / v, (half - o) / v
            near, off = np.minimum(a, b).max(1), np.maximum(a, b).min(1)
            lit = np.where((off > np.maximum(near, 0.05)), lit * 0.05, lit)
    view = camera.eye - where
    view /= np.linalg.norm(view, axis=1)[:, None]
    edge = (1 - np.clip((view * ns).sum(1), 0, 1)) ** 2
    light = np.zeros(on.shape, np.float32)
    weight = np.zeros(on.shape, np.float32)
    light[ys, xs] = fill + strong * lit * (60 / (30 + dist)) + rim * edge
    weight[ys, xs] = 1
    light = cv2.GaussianBlur(light, (0, 0), 0.8) / np.maximum(cv2.GaussianBlur(weight, (0, 0), 0.8), 1e-3)
    light = cv2.resize(light, (W, H), interpolation=cv2.INTER_LINEAR)
    return np.clip(gray * light * gain, 0, 1.2) * mask, mask.astype(np.float32)


# ---------------------------------------------------------------- print
FONT = '/usr/share/fonts/opentype/unifont/unifont.otf'
SERIF = '/usr/share/fonts/truetype/crosextra/Caladea-Bold.ttf'
TEXT = {}


def pixel(text, height, wide=1.25):
    """Letters of a screen, that high."""
    key = (text, height, wide)
    if key not in TEXT:
        font = ImageFont.truetype(FONT, 16)
        width = int(font.getlength(text)) + 2
        picture = Image.new('L', (width, 18), 0)
        ImageDraw.Draw(picture).text((1, 1), text, 255, font)
        a = (np.asarray(picture) > 110).astype(np.uint8) * 255
        rows = np.nonzero(a.any(1))[0]
        a = a[rows[0]:rows[-1] + 1]
        k = height / a.shape[0]
        big = cv2.resize(a, (max(1, int(a.shape[1] * k * wide)), max(1, int(height))), interpolation=cv2.INTER_NEAREST)
        TEXT[key] = big.astype(np.float32) / 255
    return TEXT[key]


WORDS = ('he gave his queen away for nothing and nobody understood why the board went quiet the king could not move all around him stood his own men one knight was enough '
         'the crowd saw a mistake he saw the end of the game twelve moves ago a miner lost everything on a small wooden table in the middle of a field today').split()


def paper(size=1400, seed=2):
    """A page of a newspaper: gray, dark letters."""
    rng = np.random.default_rng(seed)
    picture = Image.new('L', (size, size), 225)
    pen = ImageDraw.Draw(picture)
    columns = 4
    wide = size // columns
    for c in range(columns):
        y = 10
        while y < size:
            if rng.random() < 0.16:
                font = ImageFont.truetype(SERIF, int(rng.integers(34, 78)))
                pen.text((c * wide + 10, y), rng.choice(['CHECKMATE', 'QUEEN GIVEN', 'ONE KNIGHT', 'GENIUS?', 'KING FALLS', 'TODAY']), 25, font)
                y += font.size + 12
            font = ImageFont.truetype(SERIF, 17)
            for _ in range(int(rng.integers(4, 12))):
                line = ''
                while font.getlength(line) < wide - 40:
                    line += rng.choice(WORDS) + ' '
                pen.text((c * wide + 10, y), line[:-1], 60, font)
                y += 21
            y += 14
    return np.asarray(picture).astype(np.float32) / 255


def lay(canvas, patch, x, y, tone=1.0, angle=0, glow=0.0, skew=0.0):
    """Puts light on the canvas, its middle there."""
    h, w = patch.shape
    m = cv2.getRotationMatrix2D((w / 2, h / 2), angle, 1)
    m[0, 1] += skew
    m[:, 2] += (x - w / 2, y - h / 2)
    put = cv2.warpAffine(patch, m, (W, H), flags=cv2.INTER_LINEAR)
    if glow:
        put = np.maximum(put, cv2.GaussianBlur(put, (0, 0), SIZE * 0.012) * glow)
    np.maximum(canvas, put * tone, out=canvas)
    return put


# ---------------------------------------------------------------- backgrounds
def dark(r, level=0.05):
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.hypot((xs - W / 2) / SIZE, (ys - MIDDLE()) / SIZE)
    clouds = noise(W, H, max(8, int(SIZE / 6)), 11)
    return np.clip(level * 2.2 * (1 - d) * (0.5 + clouds), 0.008, 1).astype(np.float32)


def words(canvas, r, text, angle, tone, height=0.17, speed=0.12, seed=0):
    """The same words over and over, askew, that crawl along."""
    big = pixel(text + '   ', int(SIZE * height))
    row = np.tile(big, (1, int(3 * max(W, H) / big.shape[1]) + 2))
    long = int(max(W, H) * 1.7)
    sheet = np.zeros((long, long), np.float32)
    gap = int(big.shape[0] * 1.35)
    for i, y in enumerate(range(0, long - big.shape[0], gap)):
        off = int((i * 0.37 + r * speed * (1 if i % 2 else -1)) * big.shape[1]) % big.shape[1]
        sheet[y:y + big.shape[0]] = row[:, off:off + long]
    m = cv2.getRotationMatrix2D((long / 2, long / 2), angle, 1)
    m[:, 2] += (W / 2 - long / 2, H / 2 - long / 2)
    put = cv2.warpAffine(sheet, m, (W, H))
    broken = np.clip(noise(W, H, max(6, int(SIZE / 14)), seed + 3) * 2 - 0.35, 0.25, 1)
    np.maximum(canvas, put * broken * tone, out=canvas)


def dots(canvas, x, y, wide, tone, cell=0.018):
    """Light broken into dots."""
    c = SIZE * cell
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    lit = np.clip(1 - np.hypot(xs - x, ys - y) / (SIZE * wide), 0, 1)
    near = np.hypot((xs + ys) % c - c / 2, (xs - ys) % c - c / 2) / c
    np.maximum(canvas, (near < lit * 0.62) * tone * np.sqrt(lit), out=canvas)


def chain(canvas, a, b, size, tone=1.0, sway=0.0, glow=0.5):
    """Links from there to there, every other one seen from its side."""
    a, b = np.array(a, float), np.array(b, float)
    along = b - a
    long = np.linalg.norm(along)
    n = int(long / (size * 0.72)) + 1
    turn = math.degrees(math.atan2(along[1], along[0]))
    cross = np.array([-along[1], along[0]]) / long
    layer = np.zeros((H, W), np.float32)
    solid = np.zeros((H, W), np.float32)
    line = max(2, int(size * 0.07))
    for i in range(n + 1):
        at = a + along * (i / n) + cross * math.sin(i * 0.55 + sway) * size * 0.16
        fat = 0.34 if i % 2 == 0 else 0.13
        for k, (rx, ry) in enumerate(((0.56, fat), (0.36, fat - 0.17))):
            if ry <= 0:
                continue
            box = ((float(at[0]), float(at[1])), (size * rx * 2, size * ry * 2), turn + math.sin(i * 1.7) * 7)
            corners = cv2.boxPoints(((box[0][0], box[0][1]), (box[1][0] - box[1][1] * 0.6, box[1][1]), box[2]))
            if k == 0:
                cv2.ellipse(solid, box, 1.0, -1, cv2.LINE_AA)
            cv2.ellipse(layer, box, 1.0, line, cv2.LINE_AA)
    canvas *= 1 - solid * 0.8
    shine = cv2.GaussianBlur(layer, (0, 0), size * 0.10) * glow
    np.maximum(canvas, np.maximum(layer, shine) * tone, out=canvas)


def clippings(canvas, r, tone=0.5, seed=1, eye=None):
    """Torn pieces of the page, stuck over one another."""
    rng = np.random.default_rng(seed)
    page = SKIN['paper']
    for i in range(15):
        w, h = int(SIZE * rng.uniform(0.3, 0.7)), int(SIZE * rng.uniform(0.25, 0.55))
        x, y = rng.uniform(0, W), rng.uniform(0, H)
        special = eye is not None and i == 14
        if special:
            w, h = int(SIZE * 0.62), int(SIZE * 0.34)
            x, y = W / 2 - SIZE * 0.36, MIDDLE() - SIZE * 0.24
            patch = cv2.resize(eye, (w, h), interpolation=cv2.INTER_NEAREST)
        else:
            px, py = rng.integers(0, 600, 2)
            patch = cv2.resize(page[py:py + 500, px:px + int(500 * w / h)], (w, h), interpolation=cv2.INTER_AREA) * rng.uniform(0.35, 1)
        hull = np.array([[rng.uniform(0, .05), rng.uniform(0, .06)], [rng.uniform(.4, .6), rng.uniform(0, .05)], [rng.uniform(.95, 1), rng.uniform(0, .06)], [rng.uniform(.94, 1), rng.uniform(.94, 1)],
                         [rng.uniform(.4, .6), rng.uniform(.95, 1)], [rng.uniform(0, .05), rng.uniform(.94, 1)]]) * (w, h)
        m = cv2.getRotationMatrix2D((w / 2, h / 2), rng.uniform(-24, 24) if not special else 8, 1)
        m[:, 2] += (x - w / 2, y - h / 2)
        shape = np.zeros((h, w), np.float32)
        cv2.fillPoly(shape, [hull.astype(np.int32)], 1.0, cv2.LINE_AA)
        where = cv2.warpAffine(shape, m, (W, H))
        shade = cv2.GaussianBlur(where, (0, 0), SIZE * 0.012)
        canvas *= 1 - shade * 0.7 * (1 - where)
        canvas += (cv2.warpAffine(patch.astype(np.float32), m, (W, H), borderMode=cv2.BORDER_REPLICATE) * (tone if not special else tone * 1.5) - canvas) * where


def window(canvas, r):
    """Panes with the sun behind them."""
    s = SIZE
    pane = np.zeros((H, W), np.float32)
    x, y = W / 2 + s * 0.40, MIDDLE() - s * 0.12
    for i in range(-3, 3):
        for j in range(-3, 4):
            a = [(i + 0.06, j + 0.06), (i + 0.94, j + 0.06), (i + 0.94, j + 0.94), (i + 0.06, j + 0.94)]
            corners = np.array([[x + (u * 0.21 + v * 0.05) * s, y + (v * 0.20 - u * 0.05) * s] for u, v in a])
            cv2.fillPoly(pane, [np.round(corners * 16).astype(np.int32)], float(0.55 + 0.45 * math.sin(i * 5.1 + j * 2.3) ** 2), cv2.LINE_AA, 4)
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    pane *= np.clip(1.25 - np.hypot(xs - x, ys - y) / (0.85 * s), 0, 1)
    glare = cv2.GaussianBlur(pane, (0, 0), s * 0.05)
    np.maximum(canvas, np.maximum(pane * 0.95, glare), out=canvas)


# ---------------------------------------------------------------- how it is printed
def printed(gray, mask, boil, halftone=0.6, news=0.5, shift=(0, 0)):
    """Few tones, dots between them, the newspaper where it is dark."""
    grain = noise(W, H, 3, boil) - 0.5
    g = np.clip(gray, 0, 1) + grain * 0.07
    steps = np.array([0.055, 0.17, 0.34, 0.58, 0.80])
    tones = np.array([0.012, 0.09, 0.25, 0.47, 0.76, 1.0], np.float32)
    flat = tones[np.digitize(g, steps)]
    c = max(4.0, SIZE * 0.0095)
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    near = np.hypot((xs + ys) % c - c / 2, (xs - ys) % c - c / 2) / c * 1.5
    dot = np.where(near < np.sqrt(np.clip(g, 0, 1)) * 0.95, np.minimum(1, g * 1.5 + 0.12), g * 0.25)
    middle = np.exp(-((g - 0.32) / 0.17) ** 2) * halftone
    result = flat * 0.72 + gray * 0.28
    result = result * (1 - middle) + dot * middle
    if news:
        page = SKIN['paper']
        sx, sy = int(shift[0]) % 300, int(shift[1]) % 300
        k = 1000 / SIZE
        m = np.float32([[k, 0, sx], [0.05, k, sy]])
        letters = cv2.warpAffine(page, m, (W, H), flags=cv2.INTER_AREA | cv2.WARP_INVERSE_MAP, borderMode=cv2.BORDER_WRAP)
        patch = np.clip((noise(W, H, max(8, int(SIZE / 7)), 40 + shift[2] if len(shift) > 2 else 40) - 0.52) * 6, 0, 1)
        band = np.clip((g - 0.06) * 8, 0, 1) * np.clip((0.72 - g) * 5, 0, 1)
        result = result * (1 - news * patch * band * (1 - letters) * 0.9)
    return np.clip(result, 0, 1) * mask


def outlined(canvas, image, mask, boil, thick=0.0075, glow=0.55, tone=1.0):
    """The figure as if cut out with scissors, a white rim left on."""
    t = max(2.0, SIZE * thick)
    wide = cv2.GaussianBlur(mask, (0, 0), t * 0.9)
    wobble = (noise(W, H, max(6, int(SIZE / 22)), 70 + boil) - 0.5) * 0.10
    rim = np.clip((wide - 0.045 - np.maximum(wobble, -0.035)) * 26, 0, 1)
    halo = cv2.GaussianBlur(rim, (0, 0), SIZE * 0.022)
    behind = canvas * (1 - np.clip(halo * 1.1, 0, 1) * 0.5) + halo * glow * 0.42 * tone
    edge = cv2.GaussianBlur(mask, (0, 0), 0.7)
    result = behind * (1 - rim) + tone * rim
    return result * (1 - edge) + image * edge


def finish(image, r, frame, hit=0.0):
    """The tube it is seen on: lines, scratches, torn rows, grain."""
    rng = np.random.default_rng(1000 + int(r * 24))
    glare = cv2.GaussianBlur(np.maximum(image - 0.55, 0), (0, 0), SIZE * 0.02)
    image = image + glare * 0.55
    if hit > 0.02:
        for _ in range(int(3 + 9 * hit)):
            y, h = int(rng.integers(0, H)), int(rng.integers(int(SIZE * 0.008), max(int(SIZE * 0.05), 3)))
            image[y:y + h] = np.roll(image[y:y + h], int(rng.normal(0, SIZE * 0.07 * hit)), 1)
    for _ in range(int(rng.integers(4, 13))):
        y, x, long = int(rng.integers(0, H - 3)), int(rng.integers(0, W)), int(rng.integers(int(SIZE * 0.01), int(SIZE * 0.07)))
        image[y:y + max(1, int(SIZE * 0.0025)), x:x + long] = rng.uniform(0.5, 1)
    period = max(3, round(SIZE / 270))
    lines = 1 - 0.17 * ((np.arange(H) % period) < max(1, period // 3)).astype(np.float32)[:, None]
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    corner = 1 - 0.5 * np.clip(np.hypot((xs - W / 2) / (W * 0.72), (ys - H / 2) / (H * 0.72)) - 0.35, 0, 1) ** 1.4
    grain = np.random.default_rng(frame).normal(0, 0.030, (H // 2 + 1, W // 2 + 1)).astype(np.float32)
    grain = cv2.resize(grain, (W, H), interpolation=cv2.INTER_LINEAR)
    return np.clip(image * lines * corner + grain, 0, 1)


# ---------------------------------------------------------------- the shots
CUTS = [5.68, 6.87, 7.53, 8.20, 8.89, 9.57, 10.24, 10.91, 11.61, 12.28, 12.96, 13.65, 14.33, 14.87]


def figure(canvas, boxes, camera, r, key, boil, halftone=0.6, news=0.5, thick=0.0075, extra=None, **light):
    gray, mask = draw(boxes, camera, key, **light)
    if extra is not None:
        gray = extra(gray, mask)
    return outlined(canvas, printed(gray, mask, boil, halftone, news, (r * 90, r * 20, int(r))), mask, boil, thick)


def tumbling(canvas, r, camera, boil, places, tone=0.35):
    """Chessmen that hang in the dark behind him."""
    for i, (kind, black, x, y, z, size) in enumerate(places):
        m = move(x, y - r * 1.3 + 13, z) @ rot(r * 34 + i * 70, r * 47 + i * 40, i * 50) @ move(0, -5 * size, 0)
        gray, mask = draw(piece(kind, black, m, size), camera, ((20, 50, 20), 1.0), fill=0.15, shadow=False)
        canvas = outlined(canvas, gray * 0.7, mask, boil, 0.004, 0.2, tone)
    return canvas


def shot_portrait(r, p, boil):
    c = dark(r)
    words(c, r, 'Qg1+!!', 14, 0.48, 0.20)
    near = 0 if r < 6.4 else 1  # comes closer on the second half
    cam = Camera((3 - 5 * p, 26.5, 46 - near * 16 - 2 * p), (0, 24.5 + near * 1.6, 0), 34, 2 - near * 5)
    boxes, _, _ = steve(head=(10 - near * 6, 0, 0), right=(4, 0, -7, 10), left=(4, 0, 7, 10), legs=False, narrow=0.42)
    c = figure(c, boxes, cam, r, ((-34, 46, 38), 1.15), boil)
    said = 'calculated madness.'
    shown = said[:int(max(0, (r - 6.40) / 0.27) * len(said))]
    if near and shown:
        whole = pixel(said, int(SIZE * 0.052), 1.1)
        part = pixel(shown + ('_' if len(shown) < len(said) else ''), int(SIZE * 0.052), 1.1)
        patch = np.zeros((whole.shape[0], max(whole.shape[1], part.shape[1])), np.float32)
        patch[-part.shape[0]:, :part.shape[1]] = part[:whole.shape[0]]
        x, y = W / 2, MIDDLE() + SIZE * 0.33
        t = SIZE * 0.05
        c[int(y - t):int(y + t), max(0, int(x - patch.shape[1] / 2 - t * 0.7)):int(x + patch.shape[1] / 2 + t * 0.7)] *= 0.22
        lay(c, patch, x, y, 1.0, 0, 0.7)
    return c


def shot_folded(r, p, boil):
    c = dark(r)
    cam = Camera((-14 + 6 * p, 17, 52 - 3 * p), (0, 20, 0), 37, -4)
    c = tumbling(c, r - 6.87, cam, boil, [('q', True, -19, 27, -16, 0.9), ('n', False, 20, 30, -20, 0.95), ('k', False, 25, 8, -24, 1.0), ('p', True, -27, 8, -20, 0.9), ('r', True, 8, 42, -22, 0.9), ('b', False, -9, 44, -24, 0.9)], 0.42)
    boxes, _, _ = steve(head=(4, -10, 3), right=((2.6, 7.6, 5.2), (1, .08, .06)), left=((-2.4, 3.7, 4.7), (-1, .06, .02)), narrow=0.42)
    return figure(c, boxes, cam, r, ((36, 44, 34), 1.2), boil, news=0.7)


def shot_below(r, p, boil):
    c = dark(r)
    words(c, r, 'Rxg1', -18, 0.46, 0.24)
    # what the knight sees: the hand that holds it, and him
    cam = Camera((7 - 3 * p, 22, 33 - 2.5 * p), (-1.6, 26.0, 0), 40, 7)
    boxes, ends, _ = steve(head=(9, 14, 0), right=((-5.6, 9.2, 9.0), (-.05, .75, .6)), left=(2, 0, 6, 10), legs=False, narrow=0.5, smile=0.35)
    hold = ends['right'][:3, 3]
    boxes = boxes + piece('n', True, move(hold[0], hold[1] - 0.6, hold[2]) @ rot(0, 50 + 40 * p, -6), 0.62, True)
    return figure(c, boxes, cam, r, ((-24, 38, 40), 1.35), boil, halftone=0.8, rim=0.12)


BOARD = [('r', False, 'a1'), ('b', False, 'd2'), ('n', False, 'c3'), ('p', False, 'a2'), ('p', False, 'b2'), ('p', False, 'c2'), ('p', False, 'd3'), ('p', False, 'g2'), ('p', False, 'h2'), ('r', False, 'g1'), ('k', False, 'h1'),
         ('q', False, 'a8'), ('b', True, 'c8'), ('r', True, 'f8'), ('k', True, 'g8'), ('p', True, 'a7'), ('p', True, 'b6'), ('p', True, 'd6'), ('p', True, 'f7'), ('p', True, 'g7'), ('p', True, 'h7'), ('n', True, 'f2')]


def table():
    """The board as it stands at the end, he sits at the far side of it."""
    high = 14.6
    chess = cv2.resize(SKIN['chess'], None, fx=8, fy=8, interpolation=cv2.INTER_NEAREST)
    board = chess[0:36 * 8, 56 * 8:(56 + 36) * 8]
    board = np.clip((np.rot90(board, 1) - 0.25) * 1.7, 0.05, 1).astype(np.float32).copy()
    wood = np.full((4, 4), 0.10, np.float32)
    boxes = [Box(move(0, high - 0.5, 22.4), 36, 1, 36, {**{k: wood for k in CORNERS}, 'top': board}), Box(move(0, high - 2, 22.4), 52, 2, 38, {k: wood for k in CORNERS}, False)]
    for kind, black, square in BOARD:
        x = 14 - (ord(square[0]) - 97) * 4
        z = 22.4 + 14 - (int(square[1]) - 1) * 4
        boxes += piece(kind, black, move(-x, high, z) @ rot(0, 0 if black else 180, 0), 0.5)
    return boxes


def shot_board(r, p, boil):
    c = dark(r)
    lay(c, pixel('CHECK', int(SIZE * (0.34 if W >= H else 0.25)), 1.0), W / 2 + SIZE * 0.02 - p * SIZE * 0.05, MIDDLE() - SIZE * 0.32, 0.32, 0)
    lay(c, pixel('MATE', int(SIZE * (0.34 if W >= H else 0.25)), 1.0), W / 2 + SIZE * 0.06 + p * SIZE * 0.05, MIDDLE() + SIZE * (0.06 if W >= H else -0.02), 0.32, 0)
    cam = Camera((-13 + 5 * p, 27.5 - p, 50 - 3 * p), (0, 21.5, 8), 42, 3)
    # both hands before the mouth, elbows on the table
    boxes, _, _ = steve(head=(6, 0, 0), lean=9, right=((-1.6, 12.2, 7.6), (.40, .90, .1)), left=((1.6, 12.2, 7.6), (-.40, .90, .1)), legs=False, narrow=0.42)
    return figure(c, boxes + table(), cam, r, ((-26, 52, 30), 1.35), boil, halftone=0.5, news=0.3, thick=0.006)


def shot_hand(r, p, boil):
    c = dark(r)
    words(c, r, 'HAHA', 32, 0.48, 0.17, 0.3)
    cam = Camera((6 - 5 * p, 25, 25 - 2.5 * p), (0, 27.2, 1), 38, -6)
    # one eye is left to see with
    boxes, _, _ = steve(head=(12, 6, -4), right=((-2.0, 17.2, 7.0), (.24, .96, -.02)), left=(6, 0, 6, 12), legs=False, narrow=0.5, smile=0.5)
    return figure(c, boxes, cam, r, ((36, 40, 36), 1.25), boil, halftone=0.9, news=0.6)


def shot_bar(r, p, boil):
    c = dark(r, 0.08)
    dots(c, W / 2 + SIZE * 0.42, MIDDLE() - SIZE * 0.2, 0.5, 0.5)
    cam = Camera((-6 + 4 * p, 27.5, 21 - 1.5 * p), (0, 27.4, 0), 36, 5)
    boxes, _, neck = steve(head=(-3, 0, 0), right=(3, 0, -6, 8), left=(3, 0, 6, 8), legs=False, narrow=0.2)
    c = figure(c, boxes, cam, r, ((30, 48, 34), 1.15), boil, halftone=0.5, news=0.9)
    # black tape over the eyes, and what he has to say is on it
    eyes = np.array([[-5.0, 4.6, 4.3, 1], [5.0, 4.6, 4.3, 1], [5.0, 2.3, 4.3, 1], [-5.0, 2.3, 4.3, 1]]) @ neck.T
    flat, _ = cam.see(eyes[:, :3])
    text = 'STEVE' if r < 9.80 else 'IS' if r < 10.0 else 'HERE'
    plate = np.zeros((92, 400), np.float32)
    t = cv2.resize(pixel(text, 62, 1.7), (min(330, 62 * len(text)), 62), interpolation=cv2.INTER_NEAREST)
    plate[15:15 + t.shape[0], 200 - t.shape[1] // 2:200 - t.shape[1] // 2 + t.shape[1]] = t
    m = cv2.getPerspectiveTransform(np.float32([[0, 0], [400, 0], [400, 92], [0, 92]]), flat.astype(np.float32))
    cover = cv2.warpPerspective(np.ones_like(plate), m, (W, H))
    c *= 1 - cover
    return np.maximum(c, cv2.warpPerspective(plate, m, (W, H)))


def shot_thinks(r, p, boil):
    c = dark(r)
    dots(c, W / 2 - SIZE * 0.35, MIDDLE() - SIZE * 0.1, 0.55, 0.33)
    cam = Camera((11 - 4 * p, 23, 34 - 2 * p), (0.3, 23.6, 1), 38, -3)
    # the head rests on the fist
    boxes, _, _ = steve(head=(9, 10, 5), lean=8, right=((-1.2, 11.6, 6.4), (.34, .93, .0)), left=((-3.0, 2.8, 5.4), (-1, .05, .05)), legs=False, narrow=0.5)
    return figure(c, boxes, cam, r, ((-34, 40, 40), 1.3), boil)


def shot_king(r, p, boil):
    c = dark(r)
    cam = Camera((-12 + 7 * p, 23, 42 - 3 * p), (-11.8 if W >= H else -1.5, 23.0 if W >= H else 32.0, 0), 40, -4)
    boxes, _, _ = steve(head=(-6, -9, -6), right=(16, 0, -99, 14), left=((4.4, 1.6, 3.4), (-.75, -.45, .5)), legs=False, narrow=0.3, smile=0.95)
    c = figure(c, boxes, cam, r, ((-20, 46, 40), 1.25), boil)
    flash = 1 if (r * 24) % 5 > 0.6 else 0.6
    for i, (word, when) in enumerate((('STEVE', 10.93), ('IS', 11.13), ('KING', 11.31))):
        if r >= when:
            size = 1 + 0.5 * (1 - out(when, when + 0.09, r))
            t = pixel(word, int(SIZE * (0.15 if i < 2 else 0.19 if W < H else 0.165) * size), 1.15)
            left = W / 2 - SIZE * (min(0.80, W / SIZE / 2 - 0.05) if W >= H else 0.40)
            top = MIDDLE() + SIZE * (-0.30 if W >= H else -0.565)
            lay(c, t, left + t.shape[1] / 2, top + SIZE * i * 0.185, flash, 0, 0.9)
    return c


def shot_side(r, p, boil):
    c = dark(r)
    chain(c, (W / 2 - SIZE * 0.75, MIDDLE() + SIZE * 0.42), (W / 2 + SIZE * 0.8, MIDDLE() - SIZE * 0.52), SIZE * 0.17, 0.30, r * 2)
    cam = Camera((17 - 4 * p, 26.5, 19 - p), (0.6, 27.2, 0.4), 35, 4)
    boxes, _, _ = steve(head=(2, 14, 0), right=(3, 0, -6, 8), left=(3, 0, 6, 8), legs=False, turn=8, look=1.0, narrow=0.42, smile=0.3)
    return figure(c, boxes, cam, r, ((-14, 44, 46), 1.25), boil, halftone=1.0, news=0.8)


def shot_papers(r, p, boil):
    c = dark(r)
    eye = np.clip(face(narrow=0.35)[int(3.2 * FINE):int(5.6 * FINE), int(0.4 * FINE):int(4.0 * FINE)], 0, 1)
    clippings(c, r, 0.55, 4, eye)
    cam = Camera((-5 + 6 * p, 14, 46 - 4 * p), (0, 20.5, 0), 40, -5)
    boxes, ends, _ = steve(head=(16, 0, 0), right=(-2, 0, -7, 6), left=((8.2, 6.4, 8), (.15, .5, 1)), narrow=0.5)
    hold = ends['left'][:3, 3]
    boxes += piece('q', True, move(hold[0], hold[1] + 1.4, hold[2] + 0.5) @ rot(0, r * 60, 4), 0.6, True)
    return figure(c, boxes, cam, r, ((-26, 50, 34), 1.25), boil, news=0.7)


def shot_window(r, p, boil):
    c = dark(r, 0.03)
    window(c, r)
    near = out(13.31, 13.40, r)
    cam = Camera((8 - 5 * p, 22, 44 - 11 * near - p), (-1.5, 22.5 + 2.2 * near, 0), 37, 5)
    boxes, _, _ = steve(head=(14, -4, 0), right=(3, 0, -8, 10), left=(3, 0, 8, 10), narrow=0.3)
    c = figure(c, boxes, cam, r, ((46, 34, -8), 1.6), boil, halftone=0.4, news=0.3, fill=0.20 if PLAIN else 0.075, rim=0.14)
    if PLAIN:
        return c
    # all of him is dark but the whites of his eyes
    neck = boxes[1].matrix
    for x0 in (-3.0, 2.0):
        spot = np.array([[x0, -0.40, 4.02, 1], [x0 + 1, -0.40, 4.02, 1], [x0 + 1, -0.98, 4.02, 1], [x0, -0.98, 4.02, 1]]) @ neck.T
        flat, _ = cam.see(spot[:, :3])
        lit = np.zeros((H, W), np.float32)
        cv2.fillConvexPoly(lit, np.round(flat * 16).astype(np.int32), 1.0, cv2.LINE_AA, 4)
        c = np.maximum(c, np.maximum(lit, cv2.GaussianBlur(lit, (0, 0), SIZE * 0.012) * 1.2))
    return c


def chained(r, p, boil, cam):
    c = dark(r)
    s, x, y = SIZE, W / 2, MIDDLE()
    chain(c, (x - s * 1.0, y + s * 0.02), (x + s * 0.10, y - s * 0.72), s * 0.15, 0.95, r * 3)
    chain(c, (x + s * 0.85, y - s * 0.52), (x + s * 0.02, y + s * 0.74), s * 0.19, 1.0, r * 3 + 1)
    chain(c, (x - s * 1.0, y + s * 0.02), (x - s * 0.05, y + s * 0.80), s * 0.17, 0.85, r * 3 + 2)
    boxes, _, _ = steve(head=(5, 4, 0), right=(-3, 0, -6, 5), left=(5, 0, 6, 12), turn=-12, narrow=0.45)
    return figure(c, boxes, cam, r, ((-34, 46, 36), 1.2), boil, thick=0.0065)


def shot_chains(r, p, boil):
    return chained(r, p, boil, Camera((-6 + 4 * p, 19, 72 - 6 * p), (0, 17, 0), 34, 3))


def shot_torn(r, p, boil):
    q = out(14.33, 14.60, r)
    c = chained(r, p, boil, Camera((-3 + 2 * p, 25 + q, 34 - 9 * q - 2 * p), (0, 25 + 2 * q, 0), 34, 3 - 6 * q))
    # the page tears, and behind it all is the other way round
    rng = np.random.default_rng(8)
    edge = []
    along = np.linspace(-0.2, 1.2, 46)
    walk = np.cumsum(rng.normal(0, 0.012, 46))
    for i, a in enumerate(along):
        x = W / 2 + SIZE * ((0.62 - 1.05 * a) * 0.62 + walk[i] - walk[23] + (q - 0.55) * 0.55)
        edge.append((x, MIDDLE() + (a - 0.5) * max(H, SIZE) * 1.1))
    shape = np.array([(-10, edge[0][1])] + edge + [(-10, edge[-1][1])])
    torn = np.zeros((H, W), np.float32)
    cv2.fillPoly(torn, [np.round(shape).astype(np.int32)], 1.0, cv2.LINE_AA)
    fringe = np.zeros((H, W), np.float32)
    cv2.polylines(fringe, [np.round(np.array(edge)).astype(np.int32)], False, 1.0, max(3, int(SIZE * 0.022)), cv2.LINE_AA)
    c = c * (1 - torn) + np.clip(1.02 - c, 0, 1) ** 0.75 * torn
    c = np.maximum(c, fringe)
    white = smooth(14.70, 14.86, r)
    return c * (1 - white) + white


SHOTS = [shot_portrait, shot_folded, shot_below, shot_board, shot_hand, shot_bar, shot_thinks, shot_king, shot_side, shot_papers, shot_window, shot_chains, shot_torn]
# how the picture goes over into each: whips sideways, dives in, jumps back, spins
ENTERS = ['whip', 'dive', 'back', 'whip', 'dive', 'spin', 'back', 'whip', 'dive', 'back', 'dive', 'back', 'dive']


def way(k, r):
    """Where the camera has got to on its way in or out: shift, size, turn."""
    x = y = turn = 0.0
    size = 1.0
    since = r - CUTS[k]
    left = CUTS[k + 1] - r
    kind = ENTERS[k]
    side = 1 if k % 2 else -1
    late = max(0, 1 - since / 0.17) ** 3
    if kind == 'whip':
        x += side * 1.1 * late
        turn += side * 7 * late
    elif kind == 'dive':
        size *= 1 / (1 + 0.62 * late)
    elif kind == 'back':
        size *= 1 + 0.85 * late
    else:
        turn += 75 * late * side
        size *= 1 + 0.35 * late
    if k + 1 < len(SHOTS):
        early = max(0, 1 - left / 0.09) ** 2
        after = ENTERS[k + 1]
        ahead = 1 if (k + 1) % 2 else -1
        if after == 'whip':
            x -= ahead * 0.55 * early
        elif after == 'dive':
            size *= 1 + 0.5 * early
        elif after == 'back':
            size *= 1 / (1 + 0.22 * early)
        else:
            turn -= ahead * 30 * early
    # a knock right after the cut that dies away, and a hand that is never still
    knock = math.exp(-since * 11) * 0.012
    x += knock * math.sin(r * 90) + 0.003 * math.sin(r * 5.1 + k)
    y += knock * math.cos(r * 77) + 0.003 * math.sin(r * 4.3 + 2 * k)
    size *= 1.015 + 0.05 * since
    return x, y, size, turn


def matrix(v):
    x, y, size, turn = v
    m = cv2.getRotationMatrix2D((W / 2, MIDDLE()), turn, size)
    m[:, 2] += (x * SIZE, y * SIZE)
    return m


def moved(image, k, r, shutter):
    """Smeared along the way it goes while the shutter is open."""
    a, b = matrix(way(k, r - shutter / 2)), matrix(way(k, r + shutter / 2))
    corners = np.array([[0, 0, 1], [W, 0, 1], [0, H, 1], [W, H, 1]], float).T
    far = np.abs(a @ corners - b @ corners).max()
    n = int(np.clip(far / 4, 1, 24))
    total = np.zeros((H, W), np.float32)
    for i in range(n):
        m = matrix(way(k, r + shutter * ((i + 0.5) / n - 0.5)))
        total += cv2.warpAffine(image, m, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT)
    return total / n


GAME = None


def opening(r, boil):
    """The game stands still, and he comes in from the side in front of it."""
    u = smooth(5.40, 5.66, r)
    back = cv2.GaussianBlur(GAME, (0, 0), 0.1 + SIZE * 0.012 * u) * (1 - 0.72 * u)
    gray = back.mean(2, keepdims=True)
    back = back * (1 - u) + gray * u
    come = out(5.42, 5.55, r)
    x = (come - 1) * 1.15 + smooth(5.60, 5.70, r) * 0.6
    speed = abs(x - ((out(5.42, 5.55, r - 1 / 60) - 1) * 1.15 + smooth(5.60, 5.70, r - 1 / 60) * 0.6))
    cam = Camera((0, 25, 44), (0, 23.5, 0), 36, 0)
    boxes, _, _ = steve(head=(8, 0, 0), right=(4, 0, -7, 10), left=(4, 0, 7, 10), legs=False, narrow=0.42)
    g, m = draw(boxes, cam, ((-34, 46, 38), 1.15))
    black = outlined(np.zeros((H, W), np.float32), printed(g, m, boil), m, boil)
    cover = np.clip(cv2.GaussianBlur(m, (0, 0), SIZE * 0.0075) * 20 - 1, 0, 1)
    k = np.float32([[1, 0, x * SIZE], [0, 1, 0]])
    black, cover = cv2.warpAffine(black, k, (W, H)), cv2.warpAffine(cover, k, (W, H))
    blur = int(speed * SIZE)
    if blur > 2:
        kernel = np.full((1, blur), 1 / blur, np.float32)
        black, cover = cv2.filter2D(black, -1, kernel), cv2.filter2D(cover, -1, kernel)
    return back * (1 - cover[..., None]) + black[..., None] * (1 if u else 1)


def frame(job):
    index, r, path = job
    boil = int(r * 12)
    if r < CUTS[0]:
        image = opening(r, boil)
        image = np.clip(image, 0, 1)
    elif r >= CUTS[-1]:
        # gone; the glass still glows for a moment
        fade = max(0, 1 - (r - CUTS[-1]) / 0.12)
        line = np.exp(-((np.arange(H) - MIDDLE()) / (SIZE * 0.004 + SIZE * 0.4 * fade ** 6)) ** 2).astype(np.float32)[:, None]
        image = np.repeat(np.repeat(line * fade, W, 1)[..., None], 3, 2)
    else:
        k = max(i for i in range(len(SHOTS)) if r >= CUTS[i])
        p = (r - CUTS[k]) / (CUTS[k + 1] - CUTS[k])
        gray = moved(SHOTS[k](r, p, boil).astype(np.float32), k, r, 1 / 40)
        since = r - CUTS[k]
        hit = max(0, 1 - since / 0.14)
        if 0.030 < since < 0.064 and k in (1, 4, 8, 10):
            gray = 1 - gray  # for the blink of an eye it is a negative
        gray = finish(gray, r, index, hit)
        image = np.repeat(gray[..., None], 3, 2)
    cv2.imwrite(path, (np.clip(image, 0, 1) * 255).astype(np.uint8))
    return index


def main():
    global W, H, SIZE, GAME
    jar, folder, w, h, fps, last = sys.argv[1:7]
    W, H, fps = int(w), int(h), float(fps)
    SIZE = float(H) if W >= H else W * 1.12
    a, b = (float(v) for v in sys.argv[7:9]) if len(sys.argv) > 8 else (FROM, TO)
    os.makedirs(folder, exist_ok=True)
    load(jar)
    SKIN['paper'] = paper()
    GAME = cv2.resize(cv2.imread(last), (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    step = float(sys.argv[9]) if len(sys.argv) > 9 else 1
    jobs = [(i, FROM + i / fps * RUNS, os.path.join(folder, '%05d.png' % i)) for i in range(int(round((TO - FROM) / RUNS * fps))) if a <= FROM + i / fps * RUNS < b]
    jobs = jobs[::int(step)]
    with Pool(4) as pool:
        for n, _ in enumerate(pool.imap_unordered(frame, jobs, 2)):
            pass
    print(len(jobs), 'pictures')


if __name__ == '__main__':
    main()
