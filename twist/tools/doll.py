"""doll.py: somebody with knees and elbows, whose movement is given in angles, as one measures them on people.

A movement is a dict of channels, one number for each picture, in degrees:
  yaw     where he faces (0 = +z, 90 = -x, as in the game)        tilt, roll    the whole of him, forward and to his right
  lean, side, chest   the trunk: forward, to his right, turned left        heady, headp  the head, in the world: yaw and down
  ra la   arm forward      rao lao  arm away from the body       rat lat  arm turned in its shoulder      re le  elbow bent
  rl ll   thigh forward    rlo llo  thigh away from the other    rlt llt  foot turned out                  rk lk  knee bent
  hip     the hips, turned left        lift  pixels above the ground        x y z  where he is, in blocks
His lowest corner is always on the ground (plus lift), so nobody floats or sinks."""
import numpy as np
from scipy.interpolate import PchipInterpolator, CubicSpline
from scipy.ndimage import gaussian_filter1d
from scipy.optimize import least_squares

PX = .9375 / 16
REST = dict(yaw=0, tilt=0, roll=0, lean=2, side=0, chest=0, heady=0, headp=4, ra=2, la=2, rao=5, lao=5, rat=0, lat=0, re=14, le=14,
            rl=2, ll=2, rlo=3, llo=3, rlt=4, llt=4, rk=5, lk=5, hip=0, lift=0, x=0, y=0, z=0)
# one stride, from one setting down of the foot to the next: hip and knee, jogging and sprinting
P = np.array([0, .1, .2, .3, .4, .5, .6, .7, .8, .9, 1])
HIP = CubicSpline(P, np.array([[28, 20, 5, -10, -12, 4, 22, 36, 38, 33, 28], [36, 22, 0, -20, -18, 10, 44, 66, 64, 50, 36]]).T, bc_type='periodic')
KNEE = CubicSpline(P, np.array([[14, 36, 33, 20, 42, 76, 90, 70, 35, 13, 14], [18, 34, 28, 16, 58, 108, 122, 96, 48, 18, 18]]).T, bc_type='periodic')


def rot(axis, deg):
    a = np.radians(np.asarray(deg, float))
    c, s, o, i = np.cos(a), np.sin(a), np.zeros_like(a), np.ones_like(a)
    m = {'x': [i, o, o, o, c, -s, o, s, c], 'y': [c, o, s, o, i, o, -s, o, c], 'z': [c, -s, o, s, c, o, o, o, i]}[axis]
    return np.stack(m, -1).reshape(a.shape + (3, 3))


def at(m, v):
    return np.einsum('nij,nj->ni', m, np.broadcast_to(np.asarray(v, float), (len(m), 3)))


def smooth(t, a, b):
    p = np.clip((t - a) / (b - a), 0, 1)
    return p * p * (3 - 2 * p)


def keys(t, *ks):
    """(time, value), (time, value), ...: through all of them, without going past any."""
    k = np.array(ks, float)
    return PchipInterpolator(k[:, 0], k[:, 1], extrapolate=False)(np.clip(t, k[0, 0], k[-1, 0])) if len(k) > 1 else np.full_like(t, k[0, 1])


def heading(dx, dz):
    return np.degrees(np.unwrap(np.arctan2(-dx, dz)))


class Mover:
    """One of them during one take."""

    def __init__(self, t, way, yaw=None, crouch=0., power=1., seed=0, arms=1.):
        """way: keys (t, x, z); yaw: keys, or None: where he goes."""
        self.t, n = t, len(t)
        k = np.array(way, float)
        self.c = c = {a: np.full(n, float(v)) for a, v in REST.items()}
        dt = t[1] - t[0]
        for a, i in (('x', 1), ('z', 2)):
            c[a][:] = gaussian_filter1d(keys(t, *k[:, [0, i]]), .03 / dt, mode='nearest') if len(k) > 1 else k[0, i]
        vx, vz = (gaussian_filter1d(np.gradient(c[a], dt), .05 / dt, mode='nearest') for a in 'xz')
        v = np.hypot(vx, vz)
        c['yaw'][:] = keys(t, *yaw) if yaw is not None else gaussian_filter1d(heading(vx, vz), .06 / dt, mode='nearest')
        y = np.radians(c['yaw'])
        front, right = -np.sin(y) * vx + np.cos(y) * vz, -np.cos(y) * vx - np.sin(y) * vz
        part = front / np.maximum(v, 1e-3)
        q = np.clip((v - 2.6) / 4.6, 0, 1) * np.clip(part, 0, 1)
        long_ = np.interp(v, [0, 1.5, 3, 5, 7.5, 12, 60], [1.1, 1.3, 1.75, 2.5, 3.5, 4.6, 9])
        ph = np.cumsum(v / long_ * np.where(front < -.3 * v, -1, 1)) * dt + seed * .37
        w = smooth(v, .15, 2.2)
        self.phase, self.speed = ph, v
        rng = np.random.default_rng(seed)
        def legs(tab, p):
            a = tab(p % 1)
            return a[:, 0] * (1 - q) + a[:, 1] * q
        ahead = np.clip(np.abs(part), .25, 1)
        for s, p in (('r', ph), ('l', ph + .5)):
            hip, knee = legs(HIP, p), legs(KNEE, p)
            c[s + 'l'] += w * (hip * np.where(part < -.3, .55, ahead) - 2)
            c[s + 'k'] += w * (knee * np.where(np.abs(part) < .5, .55, np.where(part < 0, .6, 1)) - 5)
            out = right / 5 * (1 if s == 'r' else -1)
            c[s + 'lo'] += w * 20 * np.clip(out, -1, 1) * np.cos(2 * np.pi * p)
            swing = np.cos(2 * np.pi * (p - .72))
            c[s + 'a'] += w * arms * (-(24 + 34 * q) * swing + 4 * q)
            c[s + 'e'] += w * arms * (48 + 32 * q - 14 * swing)
            c[s + 'ao'] += w * arms * (3 + 5 * (1 - q))
        c['chest'] += w * (6 + 7 * q) * np.cos(2 * np.pi * (ph - .72)) * -1
        c['hip'] += w * (4 + 4 * q) * np.cos(2 * np.pi * (ph - .72))
        c['side'] += w * 2.2 * np.sin(2 * np.pi * ph)
        c['lean'] += w * (5 + 9 * q) * np.clip(part, -.6, 1)
        c['lift'] += w * (.9 + 1.5 * q) * np.clip(np.cos(4 * np.pi * (ph - .41)), 0, 1) * np.abs(part)
        acc = np.gradient(v, dt)
        c['lean'] += np.clip(acc * .55, -9, 13) * np.clip(part, 0, 1)
        turn = np.gradient(np.unwrap(np.arctan2(-vx, vz)), dt) * smooth(v, .8, 2.5)
        c['roll'] += np.clip(gaussian_filter1d(turn * v, .05 / dt, mode='nearest') * .7, -24, 24)
        cr = np.broadcast_to(np.asarray(crouch, float), (n,))
        for s in 'rl':
            c[s + 'l'] += cr
            c[s + 'k'] += 2 * cr
            c[s + 'lo'] += .5 * cr
        c['lean'] += .75 * cr
        self.power = power
        for a, much in dict(lean=1, side=.8, chest=1.5, ra=2, la=2, re=2, le=2, rao=1, lao=1).items():  # nobody stands like a post
            f = rng.uniform(.35, .7, 2)
            c[a] += much * (np.sin(2 * np.pi * f[0] * t + rng.uniform(0, 6)) + .5 * np.sin(2 * np.pi * f[1] * 2.7 * t + rng.uniform(0, 6)))
        self.look(None)
        self.over = []

    def look(self, to, eye=1.62, part=1.):
        """Looks at a point (three keys or arrays), or straight on."""
        c = self.c
        if to is None:
            c['heady'][:] = c['yaw']
            return self
        dx, dy, dz = (np.broadcast_to(np.asarray(v, float), self.t.shape) for v in to)
        dx, dz = dx - c['x'], dz - c['z']
        h = np.degrees(np.arctan2(-dx, dz))
        off = np.clip((h - c['yaw'] + 180) % 360 - 180, -78, 78)
        c['heady'][:] = c['yaw'] + off * part
        c['headp'][:] = np.clip(np.degrees(np.arctan2(eye - dy + c['y'], np.hypot(dx, dz))), -50, 60)
        return self

    def act(self, t0, *poses, speed=1.):
        """Poses that take over: (time after t0, {channel: degrees}); a channel that is None goes back to what it was."""
        names = {a for _, p in poses for a in p}
        for a in names:
            ks = [(t0 + s / speed, p[a]) for s, p in poses if a in p]
            vals = [(s, v) for s, v in ks if v is not None]
            value = keys(self.t, *vals) if len(vals) > 1 else np.full(len(self.t), vals[0][1], float)
            w = np.zeros(len(self.t))
            lead = .09 / speed
            first, last = vals[0][0], vals[-1][0]
            back = next((s for s, v in ks if v is None and s > last), None)
            w = smooth(self.t, first - lead, first) if first > self.t[0] else np.ones(len(self.t))
            if back:
                w = w * (1 - smooth(self.t, last, back))
            self.c[a] = self.c[a] * (1 - w) + value * w
        return self

    def mirror(self, poses):
        out = []
        for s, p in poses:
            q = {}
            for a, v in p.items():
                b = {'r': 'l', 'l': 'r'}[a[0]] + a[1:] if a in ('ra', 'la', 'rao', 'lao', 'rat', 'lat', 're', 'le', 'rl', 'll', 'rlo', 'llo', 'rlt', 'llt', 'rk', 'lk') else a
                q[b] = -v if v is not None and a in ('roll', 'side', 'chest', 'hip') else v
            out.append((s, q))
        return out

    def kick(self, T, foot='r', strong=1., speed=1.):
        """The instep of that foot meets the ball at T."""
        k = strong
        p = [(-.30, dict(rl=12, rk=30, ll=20, lk=30)),
             (-.17, dict(rl=-38 * k, rk=92 * k, ll=30, lk=16, hip=-24 * k, chest=20 * k, la=52 * k, lao=48 * k, ra=-34 * k, rao=22, lean=3, side=-6, re=35, le=18, rlo=8)),
             (-.065, dict(rl=-6, rk=102 * k, hip=-6, chest=4, lk=30, ll=14)),
             (0, dict(rl=30, rk=26, hip=10 * k, chest=-10 * k, la=8, lao=42, ra=10, lean=10, lk=26, ll=2, rlo=4)),
             (.06, dict(rl=62 * k, rk=5, hip=18 * k, chest=-20 * k, la=-22, ra=36, lean=16, lk=14, ll=-8)),
             (.15, dict(rl=84 * k, rk=12, hip=20 * k, chest=-22 * k, la=-34, lao=34, ra=48 * k, rao=20, lean=20, lk=6, ll=-16, side=-4, re=40, le=24, lift=1.2 * k, rlo=-4)),
             (.34, dict(rl=34, rk=40, hip=6, chest=-6, la=-5, ra=10, lean=12, lk=18, ll=-4, lift=0)),
             (.52, {a: None for a in ('rl', 'rk', 'll', 'lk', 'hip', 'chest', 'la', 'lao', 'ra', 'rao', 'lean', 'side', 're', 'le', 'rlo', 'lift')})]
        return self.act(T, *(p if foot == 'r' else self.mirror(p)), speed=speed)

    def parts(self):
        """Where each limb is: in pixels from his feet, and turned how."""
        c, n = self.c, len(self.t)
        dt = self.t[1] - self.t[0]
        for a in ('ra', 'la', 're', 'le', 'rao', 'lao'):  # the arms come a little after the rest
            c[a] = gaussian_filter1d(c[a], .012 / dt, mode='nearest')
        face = rot('y', 180 - c['yaw'])
        whole = face @ rot('x', -c['tilt']) @ rot('z', -c['roll'])
        hips = whole @ rot('y', c['hip'])
        trunk = whole @ rot('y', c['chest']) @ rot('x', -c['lean']) @ rot('z', -c['side'])
        pelvis = np.zeros((n, 3))
        neck = at(trunk, [0, 12, 0])
        head = rot('y', 180 - c['heady']) @ rot('x', -c['headp'])
        lying = np.clip((np.abs(c['tilt']) + np.abs(c['roll']) - 40) / 40, 0, 1)[:, None, None]  # then the head goes with the trunk
        own = trunk @ rot('y', np.clip((c['yaw'] - c['heady'] + 180) % 360 - 180, -60, 60)) @ rot('x', -np.clip(c['headp'], -45, 45))
        head = np.where(lying > .5, own, head)
        out = {'head': (neck, head), 'body': (neck, trunk)}
        for s, k in (('r', 1), ('l', -1)):
            arm = trunk @ rot('z', k * c[s + 'ao']) @ rot('x', c[s + 'a']) @ rot('y', k * c[s + 'at'])
            out[s + 'arm'] = (neck + at(trunk, [5 * k, -2, 0]), arm)
            leg = hips @ rot('z', k * c[s + 'lo']) @ rot('x', c[s + 'l']) @ rot('y', -k * c[s + 'lt'])
            out[s + 'leg'] = (at(hips, [1.9 * k, 0, 0]), leg)
        self.out = out
        low = np.full(n, 1e9)
        for m, o, box in self.boxes(raw=True):
            for x in box[:2]:
                for y in box[2:4]:
                    for z in box[4:]:
                        low = np.minimum(low, (o + at(m, [x, y, z]))[:, 1])
        self.up = gaussian_filter1d(-low, .008 / dt, mode='nearest') + c['lift']
        for k, (p, m) in out.items():
            p[:] = p if k == 'body' else p  # body shares its place with the head
        seen = set()
        for k in out:
            p, m = out[k]
            if id(p) not in seen:
                seen.add(id(p))
                p[:, 1] += self.up
        return self

    LOW = {'rarm': ('re', 1, [1, -4, 0]), 'larm': ('le', 1, [-1, -4, 0]), 'rleg': ('rk', -1, [0, -6, 0]), 'lleg': ('lk', -1, [0, -6, 0])}
    BOX = {'head': (-4, 4, 0, 8, -4, 4), 'body': (-4, 4, -12, 0, -2, 2), 'rarm': (-1, 3, -4, 2, -2, 2), 'larm': (-3, 1, -4, 2, -2, 2), 'rleg': (-2, 2, -6, 0, -2, 2), 'lleg': (-2, 2, -6, 0, -2, 2)}

    def boxes(self, raw=False):
        """All ten boxes: turned how, where, and how large; raw: pixels."""
        for k, (p, m) in self.out.items():
            yield m, p, self.BOX[k]
        for k, (j, s, o) in self.LOW.items():
            p, m = self.out[k]
            yield m @ rot('x', s * self.c[j]), p + at(m, o), (-2, 2, -6, 2, -2, 2)

    def world(self, p):
        return np.stack([self.c['x'], self.c['y'], self.c['z']], 1) + p * PX

    def foot(self, s, ahead=2.6, up=1.):
        """Where the instep of that foot is, in blocks."""
        p, m = self.out[s + 'leg']
        j, k, o = self.LOW[s + 'leg']
        return self.world(p + at(m, o) + at(m @ rot('x', k * self.c[j]), [0, -6 + up, -ahead]))

    def reach(self, s, to, part, every=.04):
        """That hand goes to a point of the world (n by 3), as far as part (0 to 1) says; the elbow hangs. Everything else has to be there already."""
        self.parts()
        k = 1 if s == 'r' else -1
        p, trunk = self.out['body']
        d = np.einsum('nji,nj->ni', trunk, (to - np.stack([self.c[a] for a in 'xyz'], 1)) / PX - p) - [5 * k, -2, 0]
        step = max(1, round(every / (self.t[1] - self.t[0])))
        at_, found, last = np.arange(0, len(self.t) + step, step).clip(0, len(self.t) - 1), [], np.array([45., 5, 0, 30])

        def hand(v):
            m = rot('z', k * v[1]) @ rot('x', v[0]) @ rot('y', k * v[2])
            return m @ (np.array([k, -4, 0]) + rot('x', v[3]) @ np.array([0, -5, 0]))
        for i in at_:
            tries = [least_squares(lambda v: np.concatenate([(hand(v) - d[i]) * 20, (v - [45, 5, 0, 30]) * [.01, .05, .05, .02]]), x0, bounds=([-60, -40, -50, 0], [150, 110, 50, 140]))
                     for x0 in ([last] if found else [last, [60, 60, 0, 30], [10, 90, 0, 20], [110, 20, 0, 60]])]
            last = min(tries, key=lambda r: r.cost).x
            found.append(last)
        for j, a in enumerate((s + 'a', s + 'ao', s + 'at', s + 'e')):
            self.c[a] = self.c[a] * (1 - part) + np.interp(np.arange(len(self.t)), at_, np.array(found)[:, j]) * part
        return self.parts()

    def eyes(self, right=1.5, up=4.5, ahead=4.1):
        p, m = self.out['head']
        return [self.world(p + at(m, [s * right, up, -ahead])) for s in (1, -1)]

    def floats(self, skin, red=None):
        """The numbers for the game: its model stands on its head."""
        n, c, f = len(self.t), self.c, np.diag([-1., -1, 1])
        rows = [c['x'], c['y'], c['z'], np.broadcast_to(np.asarray(skin, float), n), np.zeros(n) if red is None else red]
        for k in ('head', 'body', 'rarm', 'larm', 'rleg', 'lleg'):
            p, m = self.out[k]
            m = f @ m @ f
            rows += [-p[:, 0], 24.016 - p[:, 1], p[:, 2], np.arctan2(m[:, 2, 1], m[:, 2, 2]), np.arcsin(np.clip(-m[:, 2, 0], -1, 1)), np.arctan2(m[:, 1, 0], m[:, 0, 0])]
        rows += [-np.radians(c['re']), -np.radians(c['le']), np.radians(c['rk']), np.radians(c['lk'])]
        return np.stack(rows, 1).astype('<f4')
