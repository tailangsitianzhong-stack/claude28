"""town.py <recordings> <skins> <folder> [plan.png]: who is in each take of the town, and how each of them goes and looks.

Every movement is cut out of a recording of a real player (OpenAI's VPT data; one .npz for each, 'a' = rows of
yaw, pitch, x, y, z, a menu is open, ... , sneak key at column 15; 20 rows a second). Walks are only turned, moved and tilted as a
whole; where somebody has to look at a certain thing, the course of a real throw of the mouse is stretched to that angle."""
import glob, sys
from pathlib import Path
import numpy as np

BEFORE = 15  # steps before the first picture
UP = 170  # how high the two rooms are above the town
PX = .9375 / 16
COLOURS = 'FF2A2A FF7A1A FFD21A 6BFF2A FF35D0 9A4BFF 3E6BFF 18FFA0 FF5A8C B4FF1A'.split()
HERO = 'friend', '20E8FF', 4.5
OPEN = 62  # steps of the first take


def wrap(a):
    return (a + 180) % 360 - 180


def heading(dx, dz):
    return np.degrees(np.arctan2(-dx, dz))


class Recordings:
    def __init__(self, folder, rng):
        self.rng = rng
        self.all = [np.load(f)['a'] for f in sorted(glob.glob(folder + '/*.npz'))]
        self.shapes, self.still = [], []
        for a in self.all:
            d = np.abs(np.diff(a[:, 0]))
            some = 0
            for i in np.nonzero(d > 5)[0]:
                b = a[max(i - 4, 0):i + 12]
                if len(b) < 16 or b[:, 5].any() or np.ptp(b[:4, 0]) > 3 or some > 6:
                    continue
                goes = b[13, 0] - b[3, 0]
                p = (b[3:14, 0] - b[3, 0]) / (goes or 1)
                if 35 < abs(goes) < 170 and p.max() < 1.15 and p.min() > -.05 and abs(p[8] - 1) < .06:
                    self.shapes.append(p)
                    some += 1
            for i in range(0, len(a) - 140, 70):
                b = a[i:i + 140]
                if not b[:, 5].any() and 1.5 < np.ptp(b[:, 0]) < 14 and np.ptp(b[:, 1]) < 10:
                    self.still.append(b[:, :2] - b[:, :2].mean(0))
        print(len(self.shapes), 'throws,', len(self.still), 'quiet looks')

    def walks(self, n):
        out = []
        for a in self.all:
            mine = []
            for i in range(0, len(a) - n, 15):
                b = a[i:i + n]
                y = b[:, 3] - b[:, 3].min()
                v = np.hypot(np.diff(b[:, 2]), np.diff(b[:, 4]))
                if b[:, 5].any() or y.max() > 1.3 or (y < .01).mean() < .6 or v.max() > .45:
                    continue
                if v.mean() * 20 > 2.6 and np.hypot(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4]) > .8 * v.sum():
                    mine.append(b)
            out += mine[:8]
        return out

    def looks(self, goals, n, calm=.5):
        """goals: (step, yaw, pitch), the first one from the beginning on; or a function of the step for the yaw and pitch after it."""
        q = self.still[self.rng.integers(len(self.still))]
        s = self.rng.integers(len(q) - n + 1) if len(q) > n else 0
        out = np.array(q[s:s + n]) * calm
        now = np.array(goals[0][1:], float)
        way = np.tile(now, (n, 1))
        for step, yaw, pitch in goals[1:]:
            p = self.shapes[self.rng.integers(len(self.shapes))]
            off = np.array([wrap(yaw - now[0]), pitch - now[1]])
            for i in range(n):
                if i > step:
                    way[i] = now + off * (p[i - step] if i - step < len(p) else 1)
            now = now + off
        return way + out


def lay(b, turn, x, z, pitch, at=0):
    """A walk, turned, so that it is at x, z in step `at`; pitch: how far down it looks in the middle."""
    r = np.radians(turn)
    dx, dz = b[:, 2] - b[at, 2], b[:, 4] - b[at, 4]
    p = np.clip((b[:, 1] - np.median(b[:, 1])) * .6 + pitch, -40, 60)
    return np.stack([x + dx * np.cos(r) - dz * np.sin(r), b[:, 3] - b[:, 3].min(), z + dx * np.sin(r) + dz * np.cos(r), b[:, 0] + turn, p, b[:, 15]], 1)


def aim(at, to, eyes=3.5):
    """Yaw and pitch with which somebody whose feet are there sees that point."""
    neck = np.array(at, float) + [0, 24 * PX, 0]
    yaw = pitch = 0.
    for _ in range(6):
        y, p = np.radians(yaw), np.radians(pitch)
        front = np.array([-np.sin(y) * np.cos(p), -np.sin(p), np.cos(y) * np.cos(p)])
        top = np.array([-np.sin(y) * np.sin(p), np.cos(p), np.cos(y) * np.sin(p)])
        d = np.array(to, float) - neck - top * eyes * PX - front * 4.1 * PX
        yaw, pitch = heading(d[0], d[2]), -np.degrees(np.arctan2(d[1], np.hypot(d[0], d[2])))
    return yaw, pitch


def stands(at, looks):
    n = len(looks)
    return np.concatenate([np.tile(np.array(at, float), (n, 1)), looks, np.zeros((n, 1))], 1)


class Take:
    def __init__(self, name, steps, skins, rng):
        self.name, self.n, self.rng = name, BEFORE + steps + 3, rng
        self.people = []
        self.skins = [s for s in skins if s[:2] in ('p0', 'p1')]
        rng.shuffle(self.skins)

    def add(self, skin, colour, eyes, track, more='-'):
        self.people.append((skin, colour, eyes, more, track))

    def somebody(self, track, more='-'):
        last = self.people[-1][1] if self.people else ''
        self.add(self.skins.pop(), self.rng.choice([c for c in COLOURS if c != last]), 3.5, track, more)

    def apart(self, t, near=.85):
        return all((np.hypot(t[:, 0] - p[4][:, 0], t[:, 2] - p[4][:, 2]) > near).all() for p in self.people)

    def write(self, folder):
        with open(Path(folder) / (self.name + '.tsv'), 'w') as f:
            for skin, colour, eyes, more, t in self.people:
                t = t.copy()
                t[:, 3] = np.degrees(np.unwrap(np.radians(t[:, 3])))
                f.write('\t'.join([skin, colour, str(eyes), more] + [' '.join(f'{v:.3f}' for v in row) for row in t]) + '\n')
        print(self.name, len(self.people), 'people')


# what stands on the walks and on the square: x, z, how wide; like in City.street
ROWS = [(s, z) for s in (-1, 1) for z in range(-104, 3, 12) if not (-40 < z < -20 or s > 0 and z >= -20)]
THINGS = [(s * 5, z, 1.0) for s, z in ROWS] + [(s * 5, z - 5 if -40 < z + 6 < -20 or 2 < z + 6 < 22 else z + 6, .7) for s, z in ROWS]
THINGS += [(s * 5, z, .7) for s in (-1, 1) for z in (6, 18, -24, -36)] + [(s * 6, z + i, 1.0) for s in (-1, 1) for z in (-46, -70) for i in (1, 2)]
THINGS += [(x, z, 2.0) for x, z in ((-13, 23), (13, 23), (-18, 33), (18, 33), (-13, 43), (13, 43), (-4, 45), (5, 45))]
KERB, WALL = 4.95, 8.15


def clear(t, walk=True):
    """Nobody goes through a thing, and nobody goes on the road."""
    x = np.abs(t[:, 0])
    if walk and (x.min() < KERB or x.max() > WALL):
        return False
    return all((np.hypot(t[:, 0] - x, t[:, 2] - z) > r).all() for x, z, r in THINGS)


def crowd(take, rec, walks, many, z0, z1, ok, walking=.85):
    rng, put = take.rng, 0
    for _ in range(30000):
        if put == many:
            return
        x, z = rng.uniform(KERB, WALL) * rng.choice([-1, 1]), rng.uniform(z0, z1)
        if rng.random() < walking:
            b = walks[rng.integers(len(walks))]
            t = lay(b, (0 if rng.random() < .62 else 180) + rng.normal(0, 2) - heading(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4]), x, z, rng.uniform(1, 9), BEFORE + 20)
        else:
            goals = []
            for step in (0, rng.integers(BEFORE, BEFORE + 60)):
                q = take.people[rng.integers(len(take.people))][4][min(step + 5, take.n - 1)]
                goals.append((step, heading(q[0] - x, q[2] - z) if len(take.people) > 1 else rng.uniform(-180, 180), rng.uniform(-1, 6)))
            t = stands((x, 0, z), rec.looks(goals, take.n))
        if clear(t) and take.apart(t) and ok(t):
            take.somebody(t)
            put += 1
    print('only', put, 'of', many, 'between', z0, z1)


def aside(b):
    """How far a walk strays from the straight line between its ends."""
    p, q = b[:, [2, 4]] - b[0, [2, 4]], b[-1, [2, 4]] - b[0, [2, 4]]
    return np.ptp((p[:, 0] * q[1] - p[:, 1] * q[0]) / np.hypot(*q))


def opening(rec, skins, rng):
    take = Take('t_open', OPEN, skins, rng)
    walks = rec.walks(take.n)
    last = BEFORE + OPEN
    b = min(walks, key=lambda b: abs(np.hypot(*(b[last, [2, 4]] - b[0, [2, 4]])) - 16.5) + .06 * np.abs(np.diff(b[:last, 0])).sum() + 9 * np.ptp(b[:last, 3]) + 9 * aside(b[:last + 1]))
    he = lay(b, -heading(b[last, 2] - b[0, 2], b[last, 4] - b[0, 4]), 6.4, -1, 5, last)
    take.add(*HERO, he, 'leads')
    a = slice(0, BEFORE + 34)

    def ok(t):  # nobody between him and the camera
        return not ((t[a, 0] > 0) & (t[a, 2] > he[a, 2] - .5) & (t[a, 2] < he[a, 2] + 6)).any() and (np.hypot(t[:, 0] - he[:, 0], t[:, 2] - he[:, 2]) > 1.15).all()
    z = he[BEFORE, 2]
    crowd(take, rec, walks, 34, z - 14, z + 3, ok)
    crowd(take, rec, walks, 26, -46, z - 13, ok)
    crowd(take, rec, walks, 16, z + 3, 8, ok, .7)
    crowd(take, rec, walks, 12, -84, -46, ok)
    return take


def test(rec, skins, rng):
    """He looks at the paper beside him; the teacher, behind him, looks at him."""
    take = Take('t_test', 56, skins, rng)
    n, b = take.n, BEFORE
    def paper(x, z):
        return x + .02, UP + .97, z + .92
    def sits(x, z):
        return x, UP - .15, z + .08
    he = sits(0, 0)
    own, other = aim(he, paper(0, 0), 4.5), aim(he, paper(2, 0), 4.5)
    up = aim(he, (-1.5, UP + 3.6, 5), 4.5)
    take.add(*HERO, stands(he, rec.looks([(0, *own), (b + 8, *other), (b + 41, *own)], n, .3)), 'leads,sits')
    at = (.98, UP, -1.75)
    head = np.array(he) + [0, 1.72, -.2]
    take.add('teacher', 'FF1010', 3.5, stands(at, rec.looks([(0, *aim(at, paper(4, 0))), (b + 26, *aim(at, head))], n, .25)), 'leads')
    take.add('clever_s', 'FFD21A', 3.5, stands(sits(2, 0), rec.looks([(0, *aim(sits(2, 0), paper(2, 0)))], n, .4)), 'sits')
    for z in (0, -5):
        for x in range(-4, 5, 2):
            if (x, z) not in ((0, 0), (2, 0)):
                take.somebody(stands(sits(x, z), rec.looks([(0, *aim(sits(x, z), paper(x, z)))], n, .4)), 'sits')
    return take


def date(rec, skins, rng):
    """His look goes after somebody else; hers comes to him."""
    take = Take('t_date', 56, skins, rng)
    n, b = take.n, BEFORE
    him, her = (6.8, 0, -13), (7.7, 0, -13.05)
    walks = rec.walks(n)
    w = min(walks, key=lambda w: abs(np.hypot(*(w[-1, [2, 4]] - w[0, [2, 4]])) / n * 20 - 3.6) + .05 * np.abs(np.diff(w[:, 0])).sum() + 9 * np.ptp(w[:, 3]) + 9 * aside(w))
    passer = lay(w, 180 - heading(w[-1, 2] - w[0, 2], w[-1, 4] - w[0, 4]), 5.4, -12.4, 4, b + 6)
    first = b + 6
    looks = rec.looks([(0, 4, 5)], n, .3)
    to = np.array([aim(him, (passer[max(i - 2, 0), 0], 1.25, passer[max(i - 2, 0), 2])) for i in range(n)])
    p = rec.shapes[3]
    for i in range(first, n):  # caught by the eye, and followed
        part = p[i - first] if i - first < len(p) else 1
        looks[i] += (to[i] - [4, 5]) * part
    take.add('boyfriend', '3E8BFF', 3.5, stands(him, looks), 'leads')
    take.add('girlfriend_s', 'FF1010', 3.5, stands(her, rec.looks([(0, -6, 5), (b + 24, *aim(her, (him[0], 1.62, him[2])))], n, .25)), 'leads')
    take.add('passer_s', 'FF6AC8', 3.5, passer)
    def ok(t):
        return not ((t[:, 0] > 0) & (t[:, 2] > -19.5) & (t[:, 2] < -7)).any()
    crowd(take, rec, walks, 22, -48, -19, ok, .6)
    return take


TEN, SEVEN, HOST = (-.05, UP - .15, -40), (1.1, UP - .15, -39.85), (-1.35, UP - .15, -39.1)
PRESS = 96  # steps of that take


def gazes(at, goals, rec, n):
    """goals: (step, point, 0 looks / 1 has found / 2 looks away). The eyes jump there at once, the head comes after them and not all of the way."""
    point = np.array(goals[0][1], float)
    way, how, heads = np.tile(point, (n, 1)), np.full(n, goals[0][2]), []
    for i, (step, to, what) in enumerate(goals):
        to = np.array(to, float)
        yaw, pitch = aim(at, to)
        heads.append((step + 1, wrap(yaw) * .74, pitch * .62))
        if i:
            for k, part in ((step + 1, .55), (step + 2, .95)):
                way[k] = point + (to - point) * part
            way[step + 3:] = to
            how[step + 2:] = what
        point = to
    return np.concatenate([stands(at, rec.looks(heads, n, .15)), how[:, None], way], 1)


def press(rec, skins, rng):
    """In a hall, side by side. She asks; their eyes go down to her hand, away, and in the end to each other."""
    take = Take('t_press', PRESS, skins, rng)
    n, b = take.n, BEFORE
    face, hand = (-1.2, UP + 1.5, -38.86), (-.93, UP + .95, -38.76)
    eyes = {'ten': (TEN[0] + .2, UP + 1.52, TEN[2] + .27), 'seven': (SEVEN[0] - .2, UP + 1.52, SEVEN[2] + .27)}
    middle = np.mean(list(eyes.values()), 0)
    take.add('ten', '30E0FF', 3.5, gazes(TEN, [(0, face, 0), (b + 9, hand, 1), (b + 21, (-1.0, UP + 3.4, -37.6), 2), (b + 34, face, 0), (b + 42, hand, 1), (b + 62, middle, 2)], rec, n), 'leads,sits,body0')
    take.add('seven', '30E0FF', 3.5, gazes(SEVEN, [(0, face, 0), (b + 17, hand, 1), (b + 30, (1.75, UP + .35, -38.3), 2), (b + 45, hand, 1), (b + 66, middle, 2)], rec, n), 'leads,sits,body0')
    a, c = aim(HOST, eyes['ten']), aim(HOST, eyes['seven'])
    take.add('host_s', 'FF6AC8', 3.5, stands(HOST, rec.looks([(0, *a), (b + 14, *c), (b + 38, *a), (b + 68, *c)], n, .6)), 'sits,asks,body-72')
    def sits(x, y, z):
        take.somebody(stands((x, y - .15, z), rec.looks([(0, rng.normal(0, 9), rng.uniform(0, 6)), (int(rng.uniform(b, n - 15)), rng.normal(0, 16), rng.uniform(0, 6))], n, .5)), 'sits,body0')
    for x in (-3.5, 2.25, 3.4):
        sits(x, UP, -40)
    for row in range(1, 6):
        for i in range(12):
            x = -6.4 + 1.15 * i + (row % 2) * .55
            if abs(x) < 2.6 + .45 * row and rng.random() < .9:
                sits(x, UP + .5 * row, -40.1 - 1.4 * row)
    return take


FROM, WALKS, BACK = 29.1, .06, 1.2  # the way of the sheep, like in Town.java


def sheep(rec, skins, rng):
    """The sheep walks away over the square, and everybody's look comes after it: all of them at one point of its back."""
    take = Take('t_sheep', 108, skins, rng)
    n, b = take.n, BEFORE
    def looks_at_it(x, z, first=None, eyes=3.5):
        to = np.array([aim((x, 0, z), (0, BACK, FROM + WALKS * i - .2), eyes) for i in range(n)])
        to[:, 0] = np.degrees(np.unwrap(np.radians(to[:, 0])))
        away = np.array([to[0, 0] + rng.uniform(60, 170) * rng.choice([-1, 1]), rng.uniform(-3, 7)])
        first = b + (first if first is not None else int(rng.uniform(5, 25)))
        t = rec.looks([(0, *away)], n, .5)
        p = rec.shapes[rng.integers(len(rec.shapes))]
        for i in range(first, n):
            part = p[i - first] if i - first < len(p) else 1
            t[i] = away + (to[i] - away) * part + (t[i] - away) * max(0, 1 - (i - first) / 10)
        return stands((x, 0, z), t)
    take.add(*HERO, looks_at_it(-.62, 25.9, 13, 4.5), '-')
    take.add('ten', '30B8FF', 3.5, looks_at_it(.55, 25, 9))
    take.add('seven', 'FF1010', 3.5, looks_at_it(1.35, 25.5, 16))
    take.add('teacher', 'FF1010', 3.5, looks_at_it(-1.6, 24.7, 11))
    take.add('boyfriend', '3E8BFF', 3.5, looks_at_it(-.35, 23.6, 7))
    take.add('girlfriend_s', 'FF35D0', 3.5, looks_at_it(1.5, 23.6, 19))
    put = 0
    for _ in range(20000):
        x, z = rng.uniform(-10, 10), rng.uniform(17.5, 30.5)
        if abs(x) < 2.6 and z > 24 or abs(x) < .9 * (z - 24) or rng.random() > 1.25 - np.hypot(x, z - 29) / 14:  # it has them all behind it
            continue
        t = np.zeros((1, 6)); t[0, 0], t[0, 2] = x, z
        if clear(t, False) and take.apart(np.tile(t, (n, 1)), .9):
            take.somebody(looks_at_it(x, z))
            put += 1
            if put == 64:
                break
    print(put, 'behind it')
    return take


def main(recordings, skins, folder, plan=None):
    Path(folder).mkdir(parents=True, exist_ok=True)
    names = sorted(p.stem for p in Path(skins).glob('*.png'))
    rng = np.random.default_rng(11)
    rec = Recordings(recordings, rng)
    takes = [f(rec, names, np.random.default_rng(20 + i)) for i, f in enumerate((opening, test, date, press, sheep))]
    for t in takes:
        t.write(folder)
    if plan:
        import cv2
        rows = []
        for take in takes:
            im = np.full((900, 420, 3), 40, np.uint8)
            k, oz = (10, 620) if take.name in ('t_open', 't_date') else (24, 330) if take.name == 't_sheep' else (40, 300)
            mz = {'t_press': -39, 't_sheep': 28}.get(take.name, 0)
            for _, colour, _, _, t in take.people:
                c = tuple(int(colour[i:i + 2], 16) for i in (4, 2, 0))
                p = np.stack([210 + t[:, 0] * k, oz + (t[:, 2] - mz) * k], 1).astype(int)
                cv2.polylines(im, [p[BEFORE:].reshape(-1, 1, 2)], False, c, 2)
                cv2.circle(im, tuple(int(v) for v in p[BEFORE]), 4, c, -1)
                y = np.radians(t[-1, 3])
                cv2.line(im, tuple(int(v) for v in p[-1]), (int(p[-1][0] - np.sin(y) * 26), int(p[-1][1] + np.cos(y) * 26)), (255, 255, 255), 1)
            cv2.putText(im, take.name, (5, 20), 0, .6, (255, 255, 255), 1)
            rows.append(im)
        cv2.imwrite(plan, np.hstack(rows))


if __name__ == '__main__':
    main(*sys.argv[1:])
