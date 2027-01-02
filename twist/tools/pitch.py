"""pitch.py: one take of "one against one" (match.py): the two dolls, the ball, the nets, the rays and the camera, and how all of it is written down for the game or looked at quickly.

Measures: blocks from the middle of the pitch; z runs from goal to goal (20 and -20), and whoever looks along +z has -x on his right.
MORE=4 makes four pictures for each one of the film, for those takes that are blurred by their speed."""
import os, struct
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter, gaussian_filter1d
from doll import PX, Mover, at, keys, rot, smooth

MORE = int(os.environ.get('MORE', 1))
BALL = .235
RED, GOLD, CYAN = (255, 45, 70), (255, 214, 50), (60, 230, 240)
SIZES = (1792, 896, 448, 224, 112)  # of the mask (match_skins.py)
SEVEN = ['seven', 'dark1', 'dark2', 'dark3', 'dark4', 'dark5', 'dark6']
WHITE = ['friend']
LAND = None


def unit(v):
    return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)


def quat(m):
    """Turnings as x, y, z, w."""
    w = np.sqrt(np.maximum(0, 1 + m[:, 0, 0] + m[:, 1, 1] + m[:, 2, 2])) / 2
    x = np.copysign(np.sqrt(np.maximum(0, 1 + m[:, 0, 0] - m[:, 1, 1] - m[:, 2, 2])) / 2, m[:, 2, 1] - m[:, 1, 2])
    y = np.copysign(np.sqrt(np.maximum(0, 1 - m[:, 0, 0] + m[:, 1, 1] - m[:, 2, 2])) / 2, m[:, 0, 2] - m[:, 2, 0])
    z = np.copysign(np.sqrt(np.maximum(0, 1 - m[:, 0, 0] - m[:, 1, 1] + m[:, 2, 2])) / 2, m[:, 1, 0] - m[:, 0, 1])
    return np.stack([x, y, z, w], 1)


def rodrigues(axis, a):
    x, y, z = axis
    k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    return np.eye(3) + np.sin(a) * k + (1 - np.cos(a)) * k @ k


def argb(c, a):
    a = np.clip(np.asarray(a, float), 0, 1)
    v = (np.round(a * 255).astype(np.int64) << 24) | (c[0] << 16) | (c[1] << 8) | c[2]
    return np.where(v > 0x7fffffff, v - (1 << 32), v).astype(np.int32)


def ball_boxes():
    """A ball of little cubes: white, with black patches around the twelve corners of an icosahedron."""
    n, g = 9, (1 + 5 ** .5) / 2
    tips = unit(np.array([[0, s, t * g] for s in (1, -1) for t in (1, -1)] + [[s, t * g, 0] for s in (1, -1) for t in (1, -1)] + [[t * g, 0, s] for s in (1, -1) for t in (1, -1)]))
    out, e, rng = [], 2 * BALL / n, np.random.default_rng(1)
    inside = lambda p: np.linalg.norm(p) < n / 2 + .12
    for i in np.ndindex(n, n, n):
        p = np.array(i) - (n - 1) / 2
        if inside(p) and not all(inside(p + d) for d in np.vstack([np.eye(3), -np.eye(3)])):
            black = (unit(p[None]) @ tips.T).max() > .925
            v = int((34 if black else 244) * (1 + rng.normal(0, .02)))
            v = min(v, 255)
            out.append((*((p - .5) * e), *((p + .5) * e), v << 16 | v << 8 | v, 0))
    return out


class Take:
    def __init__(self, name, seconds, blur=False, seed=0):
        self.name, self.rate = name, 60 * (MORE if blur else 1)
        self.n = round(seconds * self.rate)
        self.t = np.arange(self.n) / self.rate
        self.dolls, self.things, self.quads, self.orders = [], [], [[] for _ in range(self.n)], []
        self.rng = np.random.default_rng(seed)
        self.shown, self.masks = [], []

    def doll(self, mover, skins, skin=0, red=None, there=None):
        s = np.broadcast_to(np.asarray(skin, float), self.n).copy()
        if there is not None:
            s[~there] = -1
        self.dolls.append((','.join(skins), mover.floats(s, red)))
        self.shown.append((mover, skins[0], s))

    def mask(self, mover, there=None, high=10.6, wide=10.2, up=4.3):
        """A flat picture on his face, a little larger than it. Needs the camera: the size of the picture goes with how large it is seen."""
        p, m = mover.out['head']
        c = [mover.world(p + at(m, [x * wide / 2, up + y * high / 2, -4.75])) for x, y in ((1, 1), (-1, 1), (-1, -1), (1, -1))]
        out = np.zeros((self.n, 13), '<f4')
        out[:, 1:] = np.concatenate(c, 1)
        for i in range(self.n):
            s = self.seen(i, np.stack([q[i] for q in c]))
            tall = np.linalg.norm(s[0, :2] - s[3, :2])
            out[i, 0] = max([0] + [k for k, size in enumerate(SIZES) if size >= tall])
        if there is not None:
            out[~there, 0] = -1
        self.masks.append(out)

    def order(self, t, what):
        self.orders.append((round(t * 20) if t >= 0 else -1, what))

    def dust(self, t, x, z, many=12, wide=.25, speed=.08, kind='minecraft:block{block_state:"minecraft:grass_block"}', y=.1):
        self.order(t, f'particle {kind} ~{x:.2f} ~{y:.2f} ~{z:.2f} {wide} {wide * .4:.2f} {wide} {speed} {many} force')

    def ball(self, p, spin=1., there=None):
        """p: n by 3; it rolls as it goes."""
        p = np.array(p, float)
        m, out = np.eye(3), np.zeros((self.n, 3, 3))
        for i in range(self.n):
            if i:
                d = p[i] - p[i - 1]
                far = np.hypot(d[0], d[2])
                if far > 1e-6:
                    m = rodrigues(np.array([d[2], 0, -d[0]]) / far, min(far / BALL * spin, .9)) @ m
            out[i] = m
        size = np.ones(self.n) if there is None else there.astype(float)
        self.things.append((ball_boxes(), np.column_stack([p, quat(out), size]).astype('<f4')))
        self.at_ball = p

    def thing(self, boxes, p, m, size):
        self.things.append((boxes, np.column_stack([p, quat(m), np.broadcast_to(size, self.n)]).astype('<f4')))

    def camera(self, at_, to, roll=0., lens=62., held=1., shakes=(), seed=3):
        """Held by somebody: it never stands quite still, and a bang shakes it. shakes: (when, how strong)."""
        t, n = self.t, self.n
        at_, to = (np.stack([np.broadcast_to(np.asarray(v, float), n) for v in p], 1) for p in (at_, to))
        d = to - at_
        yaw, pitch = np.degrees(np.unwrap(np.arctan2(-d[:, 0], d[:, 2]))), np.degrees(-np.arctan2(d[:, 1], np.hypot(d[:, 0], d[:, 2])))
        roll = np.broadcast_to(np.asarray(roll, float), n).copy()
        rng = np.random.default_rng(seed)
        def slow(much):
            return sum(much * k * np.sin(2 * np.pi * f * t + rng.uniform(0, 7)) for f, k in ((.45, .5), (1.1, .3), (2.3, .16), (4.7, .07)))
        yaw, pitch, roll = yaw + held * slow(.9), pitch + held * slow(.8), roll + held * slow(.6)
        for when, strong in shakes:
            a = t - when
            k = np.where(a < 0, 0, strong * np.exp(-np.maximum(a, 0) * 7))
            yaw, pitch, roll = yaw + k * 1.7 * np.sin(a * 63), pitch + k * 2.1 * np.sin(a * 77 + 1), roll + k * 1.5 * np.sin(a * 55 + 2)
        self.eye = np.column_stack([at_, yaw, pitch, roll, np.broadcast_to(np.asarray(lens, float), n)]).astype('<f4')

    # ---- what shines

    def quad(self, i, p, c):
        """p: k by 4 by 3; c: k by 4 colours."""
        self.quads[i].append((np.asarray(p, '<f4').reshape(-1, 12), np.asarray(c, '<i4').reshape(-1, 4)))

    def band(self, i, a, b, wide, colour, strong, soft=True, fades=(1, 1)):
        """A strip of light from a to b, turned to the camera."""
        eye = self.eye[i, :3]
        k = 6
        p = a + (b - a) * np.linspace(0, 1, k + 1)[:, None]
        side = unit(np.cross(b - a, p - eye)) * np.maximum(wide, np.linalg.norm(p - eye, axis=1) * .0011)[:, None]
        s = np.linspace(*fades, k + 1) * strong
        mid, rim = argb(colour, s), argb(colour, s * (0 if soft else 1))
        q, c = [], []
        for e in (-1, 1):
            q.append(np.stack([p[:-1], p[:-1] + e * side[:-1], p[1:] + e * side[1:], p[1:]], 1))
            c.append(np.stack([mid[:-1], rim[:-1], rim[1:], mid[1:]], 1))
        self.quad(i, np.concatenate(q), np.concatenate(c))

    def spot(self, i, p, wide, colour, strong):
        """A soft round light, turned to the camera."""
        way = unit(p - self.eye[i, :3])
        right = unit(np.cross(way, [0, 1, 0]))
        up = np.cross(right, way)
        a = np.linspace(0, 2 * np.pi, 15)
        ring = p + wide * (np.cos(a)[:, None] * right + np.sin(a)[:, None] * up)
        q = np.stack([np.broadcast_to(p, (7, 3)), ring[:-1:2], ring[1::2], ring[2::2]], 1)
        self.quad(i, q, np.tile([argb(colour, strong)] + [argb(colour, 0)] * 3, (7, 1)))

    def ring(self, i, p, axis, r0, r1, colour, strong):
        """A ring of light around an axis: bright inside, nothing at its rim."""
        axis = unit(np.asarray(axis, float))
        u = unit(np.cross(axis, [.3, 1, .2]))
        v = np.cross(axis, u)
        a = np.linspace(0, 2 * np.pi, 33)
        d = np.cos(a)[:, None] * u + np.sin(a)[:, None] * v
        for near, far, c in ((r0, (r0 + r1) / 2, (0, 1)), ((r0 + r1) / 2, r1, (1, 0))):
            q = np.stack([p + near * d[:-1], p + far * d[:-1], p + far * d[1:], p + near * d[1:]], 1)
            x, y = argb(colour, strong * c[0]), argb(colour, strong * c[1])
            self.quad(i, q, np.tile([x, y, y, x], (32, 1)))

    def rays(self, mover, colour_at, to):
        """Out of both eyes: colour_at(i) gives colour and strength, to: n by 3."""
        for i in range(self.n):
            colour, strong = colour_at(i)
            if strong <= 0:
                continue
            for e in mover.eyes():
                a, b = e[i], to[i] + (e[i] - (mover.eyes()[0][i] + mover.eyes()[1][i]) / 2) * .2
                for wide, c, s in ((.16, colour, .42), (.05, colour, .9), (.018, (255, 255, 255), .95)):
                    self.band(i, a, b, wide, c, s * strong)
                self.spot(i, a, .17, colour, .8 * strong)
                self.spot(i, a, .06, (255, 255, 255), strong)
            self.spot(i, to[i], .3, colour, .55 * strong)
            self.spot(i, to[i], .09, (255, 255, 255), .9 * strong)

    def net(self, z, hits=(), hole=None):
        """Strings behind the goal at z; hits: (when, x, y, how deep): the ball pushes it out and it swings back. hole: x, y, how wide."""
        s, t = np.sign(z), self.t
        xs, us = np.linspace(-3.5, 3.5, 22), np.linspace(0, 1, 11)
        def back(x, u):  # from the bar down to the ground
            return np.stack([x, 3.45 - 3.43 * u ** 1.0, z + s * (.5 + .35 + 1.15 * u ** .8)], -1)
        gx, gu = np.meshgrid(xs, us, indexing='ij')
        b = back(gx, gu)
        ys = np.linspace(0, 1, 8)
        def side(x):
            f, h = np.meshgrid(ys, us, indexing='ij')
            p = back(np.full_like(h, x), h)
            p[..., 2] = (z + s * .5) * (1 - f) + p[..., 2] * f
            return p
        roof = back(np.repeat(xs[:, None], 3, 1), np.zeros((22, 3)))
        roof[..., 2] = (z + s * .5) + (roof[..., 2] - z - s * .5) * np.linspace(0, 1, 3)
        for i in range(self.n):
            p = b.copy()
            for when, x, y, deep in hits:
                a = t[i] - when
                if a > 0:
                    k = deep * (1 - np.exp(-a * 38)) * np.exp(-a * 2.6) * (.42 + .58 * np.cos(a * 11))
                    w = np.exp(-((b[..., 0] - x) ** 2 + (b[..., 1] - y) ** 2) / 1.3) * np.sin(np.pi * np.clip(gu * .92 + .04, 0, 1)) ** .5
                    p[..., 2] += s * k * w
                    p[..., 1] += .25 * k * w
            for g, d in ((p, None), (side(-3.5), 'x'), (side(3.5), 'x'), (roof, 'y')):
                lines = []
                for a0, a1 in ((g[:-1], g[1:]), (g[:, :-1], g[:, 1:])):
                    a0, a1 = a0.reshape(-1, 3), a1.reshape(-1, 3)
                    if hole is not None and d is None:
                        m = (a0 + a1) / 2
                        ok = np.hypot(m[:, 0] - hole[0], m[:, 1] - hole[1]) > hole[2] * (1 + .25 * np.sin(5 * np.arctan2(m[:, 1] - hole[1], m[:, 0] - hole[0])))
                        a0, a1 = a0[ok], a1[ok]
                    e = unit(np.cross(a1 - a0, a0 - self.eye[i, :3])) * np.maximum(.011, np.linalg.norm(a0 - self.eye[i, :3], axis=1) * .0009)[:, None]
                    lines.append(np.stack([a0 - e, a0 + e, a1 + e, a1 - e], 1))
                q = np.concatenate(lines)
                self.quad(i, q, np.full((len(q), 4), argb((245, 247, 250), .85)))

    # ---- to the game

    def write(self, folder):
        out = [struct.pack('<iii', self.rate, self.n, len(self.dolls))]
        word = lambda w: struct.pack('<i', len(w.encode())) + w.encode()
        for skins, f in self.dolls:
            out += [word(skins), f.tobytes()]
        out.append(struct.pack('<i', len(self.things)))
        for boxes, f in self.things:
            out.append(struct.pack('<i', len(boxes)))
            out += [struct.pack('<6fii', *b[:6], b[6], b[7]) for b in boxes]
            out.append(f.tobytes())
        out.append(self.eye.tobytes())
        first = np.cumsum([0] + [sum(len(p) for p, _ in q) for q in self.quads]).astype('<i4')
        out.append(first.tobytes())
        out += [p.tobytes() for q in self.quads for p, _ in q]
        out += [c.tobytes() for q in self.quads for _, c in q]
        out.append(struct.pack('<i', len(self.orders)))
        out += [struct.pack('<i', k) + word(w) for k, w in self.orders]
        out += [m.tobytes() for m in self.masks]
        Path(folder).mkdir(parents=True, exist_ok=True)
        (Path(folder) / (self.name + '.bin')).write_bytes(b''.join(out))
        print('%s: %.2f s, %d pictures, %d quads, %.1f MB' % (self.name, self.n / self.rate, self.n, first[-1], sum(map(len, out)) / 1e6))

    def seen(self, i, p, wide=1080, high=1920):
        """Points of the world in the picture, in pixels, and how far away."""
        x, y, z, yaw, pitch, roll, lens = self.eye[i].astype(float)
        a, b, c = np.radians([yaw, pitch, roll])
        way = np.array([-np.sin(a) * np.cos(b), -np.sin(b), np.cos(a) * np.cos(b)])
        right = unit(np.cross(way, [0, 1, 0]))
        up = np.cross(right, way)
        d = np.asarray(p, float) - [x, y, z]
        u, v, w = d @ right, d @ up, d @ way
        u, v = u * np.cos(c) - v * np.sin(c), u * np.sin(c) + v * np.cos(c)
        f = high / 2 / np.tan(np.radians(lens / 2))
        w_ = np.maximum(w, .05)
        return np.stack([wide / 2 + f * u / w_, high / 2 - f * v / w_, w], -1)

    def preview(self, file, every=6, wide=216, columns=10):
        """A sheet of plain pictures, in seconds instead of minutes."""
        import cv2
        high, tiles = wide * 16 // 9, []
        sides = [((0, 1, 3, 2), 0), ((4, 5, 7, 6), 1), ((0, 1, 5, 4), 2), ((2, 3, 7, 6), 3), ((0, 2, 6, 4), 4), ((1, 3, 7, 5), 5)]
        look = {'seven': dict(head=(119, 160, 217), body=(43, 31, 207), rarm=(43, 31, 200), rleg=(69, 107, 15)), 'friend': dict.fromkeys(('head', 'body', 'rarm', 'rleg'), (250, 250, 250))}
        order = ['head', 'body', 'rarm', 'rleg', 'larm', 'lleg', 'rarm_', 'larm_', 'rleg_', 'lleg_']
        for i in range(0, self.n, every * self.rate // 60):
            im = np.full((high, wide, 3), (255, 200, 150), np.uint8)
            polys = []
            def add(q, colour, bias=0., alpha=1.):
                s = self.seen(i, q, wide, high)
                if (s[:, 2] > .12).all():
                    polys.append((s[:, 2].mean() + bias, s[:, :2], colour, alpha))
            for x in range(-26, 27, 2):
                for z in range(-44, 45, 2):
                    c = (70, 150, 90) if (x + z) % 4 else (78, 162, 98)
                    add(np.array([[x, 0, z], [x + 2, 0, z], [x + 2, 0, z + 2], [x, 0, z + 2.]]) - [1, 0, 1], c, 1000)
            for z in (20, -20, 0):
                add(np.array([[-10, .01, z - .5], [10, .01, z - .5], [10, .01, z + .5], [-10, .01, z + .5]]), (240, 240, 240), 900)
            def box(m, o, b, colour, name=''):
                v = o + np.array([[b[a & 1], b[2 + (a >> 1 & 1)], b[4 + (a >> 2 & 1)]] for a in range(8)]) @ m.T
                mid = v.mean(0)
                for k, which in sides:
                    q = v[list(k)]
                    if (q.mean(0) - mid) @ (q.mean(0) - self.eye[i, :3]) < 0:
                        bright = [.78, .9, .62, 1, .85, .85][which]
                        add(q, tuple(int(c * bright) for c in colour))
                        if name == 'head' and which == 0:
                            for e in (-1, 1):
                                f = o + np.array([[e * 1.5 + a, 4.5 + b_, -4.06] for a, b_ in ((-.5, -1), (.5, -1), (.5, 1), (-.5, 1))]) * PX @ m.T
                                add(f, (20, 20, 20), -.3)
            for z in (20, -20):
                for a, b in (((-4.5, 0), (-3.5, 4)), ((3.5, 0), (4.5, 4)), ((-3.5, 3), (3.5, 4))):
                    box(np.eye(3), np.zeros(3), (a[0], b[0], a[1], b[1], z - .5, z + .5), (225, 230, 235))
            for mover, kind, skin in self.shown:
                if skin[i] < 0:
                    continue
                for name, (m, p, b) in zip(order, mover.boxes()):
                    c = look['seven' if kind.startswith(('seven', 'dark', 'oni')) else 'friend'][name.replace('larm', 'rarm').replace('lleg', 'rleg').strip('_')]
                    if name.endswith('leg_') and kind != 'friend':
                        c = (43, 31, 200)
                    if name == 'head' and skin[i] > 0 and kind != 'friend':
                        c = tuple(int(v * (1 - skin[i] / 8)) for v in c)
                    box(m[i], mover.world(p)[i], np.array(b) * PX, c, name)
            for boxes, f in self.things:
                if f[i, 7] > 0:
                    b = np.array([x[:6] for x in boxes])
                    lo, hi = b[:, :3].min(0), b[:, 3:].max(0)
                    x, y, z, w = f[i, 3:7]
                    m = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
                    col = boxes[0][6]
                    box(m, f[i, :3].astype(float), (lo[0], hi[0], lo[1], hi[1], lo[2], hi[2]), (230, 230, 230) if len(boxes) > 50 else (col & 255, col >> 8 & 255, col >> 16))
            for p, c in self.quads[i]:
                for q, k in zip(p.reshape(-1, 4, 3)[::1], c):
                    k = k.astype(np.int64) & 0xffffffff
                    a = (k >> 24).max() / 255
                    if a > .1:
                        add(q.astype(float), (int(k[0] & 255), int(k[0] >> 8 & 255), int(k[0] >> 16 & 255)), 0, a)
            for _, q, c, a in sorted(polys, key=lambda p: -p[0]):
                if np.abs(q).max() > 1e5:
                    continue
                r = np.round(q * 8).astype(np.int32)
                if a < .99:
                    x0, y0 = np.maximum(np.floor(q.min(0)).astype(int) - 1, 0)
                    x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 2, [wide, high])
                    if x1 <= x0 or y1 <= y0:
                        continue
                    part = im[y0:y1, x0:x1].copy()
                    cv2.fillConvexPoly(part, r - np.array([x0, y0]) * 8, c, cv2.LINE_AA, 3)
                    im[y0:y1, x0:x1] = cv2.addWeighted(part, a, im[y0:y1, x0:x1], 1 - a, 0)
                else:
                    cv2.fillConvexPoly(im, r, c, cv2.LINE_AA, 3)
            cv2.putText(im, '%.2f' % self.t[i], (4, 14), 0, .45, (0, 0, 255), 1)
            tiles.append(im)
        while len(tiles) % columns:
            tiles.append(np.zeros_like(tiles[0]))
        cv2.imwrite(str(file), np.vstack([np.hstack(tiles[k:k + columns]) for k in range(0, len(tiles), columns)]))


def flight(t, *legs):
    """The ball: each leg is (until, [x, y, z] there, kind); 'roll' slows down, 'fly' is thrown with gravity, 'bolt' is straight. The first has only the place."""
    p = np.zeros((len(t), 3))
    a, pa = legs[0][0], np.array(legs[0][1], float)
    p[:] = pa
    for b, pb, kind in legs[1:]:
        pb = np.array(pb, float)
        u = np.clip((t - a) / (b - a), 0, 1)[:, None]
        v = 1 - (1 - u) ** 1.5 if kind == 'roll' else u
        q = pa + (pb - pa) * v
        if kind == 'fly':
            q[:, 1] += 9 * (b - a) ** 2 * (u * (1 - u))[:, 0] * 1.1
        p = np.where((t >= a)[:, None], q, p)
        a, pa = b, pb
    return p
