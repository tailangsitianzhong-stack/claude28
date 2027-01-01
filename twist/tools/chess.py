"""chess.py <recordings> <skins> <folder> [plan.png]: who is in each take of "if you larp at chess", and how each of them goes and looks.

As in town.py every movement is cut out of a recording of a real player. New here: somebody who walks, stops, looks and goes on ("leads")."""
import sys
from pathlib import Path
import numpy as np
import town
from town import BEFORE, Recordings, Take, aim, aside, heading, lay, stands, wrap

# what stands on the lane and beside it: x, z, how wide; like in Burg.java
LAMPS = [(-1, -50), (1, -42), (-1, -32), (1, -27), (-1, -14), (-1, 2), (1, 16), (-1, 13), (1, 42), (-1, 44), (1, 56), (-1, 60), (1, 70)]
STALLS = [(-28, -24), (-20, -16), (-11, -7), (5, 9), (48, 52)]
TABLES = [(12, -13), (17, -19), (18, -6)]
THINGS = [(s * 4, z, .7) for s, z in LAMPS] + [(s * 5, z, 1.0) for s in (-1, 1) for z in (-40, 46, 62)] + [(7, z, 1.0) for z in (-20, -17, -9, -6)]
THINGS += [(x, z, .9) for a, b in STALLS for z in np.arange(a, b + .1, .5) for x in (-5, -6, -7)]
WIDE = 7.3
FAST = 4.317 / 20
CALM = 3.8 / 20  # he has time
HERO = ('friend', 'FFFFFF', 4.5)


def clear(t, wide=WIDE):
    if np.abs(t[:, 0]).max() > wide:
        return False
    return all((np.hypot(t[:, 0] - x, t[:, 2] - z) > r).all() for x, z, r in THINGS)


def walks_on(rec, n, x, z, going, seed, known=None):
    """Somebody who walks along z; going: how fast in each step, 0 to 1. Row BEFORE of it is at x, z. known: so many steps of a walk are enough, he stands later."""
    walks = rec.walks(known or n + 3)
    b = sorted(walks, key=lambda b: 9 * np.ptp(b[:, 3]) + 3 * aside(b) + .02 * np.abs(np.diff(b[:, 0])).sum() + 8 * abs(np.hypot(*(b[-1, [2, 4]] - b[0, [2, 4]])) / len(b) - FAST))[seed]
    w = lay(b, -heading(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4]), 0, 0, 4)
    far = np.concatenate([[0], np.cumsum(going)])[:n] * min(1, CALM / np.hypot(np.diff(w[:, 0]), np.diff(w[:, 2])).mean())
    i = np.arange(len(w))
    t = np.stack([np.interp(far, i, w[:, k]) for k in range(6)], 1)
    t[:, 1] = 0
    t[:, 5] = 0
    t[:, 0] += x - t[BEFORE, 0]
    t[:, 2] += z - t[BEFORE, 2]
    return t


def looking(rec, t, goals, shapes, still):
    """Throws the head to points, one after the other, at their steps; None: ahead again. From then on it stays there, whatever the feet do."""
    own = t[:, 3:5].copy()
    n = len(t)
    part, goal = np.zeros(n), np.tile([0., 4.], (n, 1))
    last = own[:, :].copy()
    for j, (step, to) in enumerate(goals):
        p = shapes[j % len(shapes)]
        for i in range(step, n):
            k = p[i - step] if i - step < len(p) else 1
            want = own[i] if to is None else np.array(aim(t[i, :3], to, 4.5))
            last_i = last[i]
            last[i] = last_i + np.array([wrap(want[0] - last_i[0]), want[1] - last_i[1]]) * k
    q = still[:n] if len(still) >= n else np.tile(still, (n // len(still) + 1, 1))[:n]
    last += q * .35
    t[:, 3:5] = last
    t[:, 3] = np.degrees(np.unwrap(np.radians(t[:, 3])))
    return t


def stops(n, *changes):
    """(step, speed): from then on; he brakes and starts within a few steps, as the game lets one."""
    v, out, want = 1.0, [], 1.0
    todo = dict(changes)
    for i in range(n):
        want = todo.get(i, want)
        v += (want - v) * .45
        out.append(v if v > .02 else 0)
    return np.array(out)


def crowd(take, walks, rec, many, x0, x1, z0, z1, ok, walking=.8):
    rng, put = take.rng, 0
    for _ in range(40000):
        if put >= many or len(take.skins) < 2:
            return
        x, z = rng.uniform(x0, x1), rng.uniform(z0, z1)
        if rng.random() < walking:
            b = walks[rng.integers(len(walks))]
            t = lay(b, (0 if rng.random() < .5 else 180) + rng.normal(0, 3) - heading(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4]), x, z, rng.uniform(1, 9), BEFORE + 20)
        else:  # two who talk
            way = rng.uniform(0, 360)
            x2, z2 = x - np.sin(np.radians(way)) * 1.3, z + np.cos(np.radians(way)) * 1.3
            t, o = (stands(at, rec.looks([(0, w + rng.normal(0, 6), rng.uniform(-2, 5)), (int(rng.integers(BEFORE, take.n - 8)), w + rng.normal(0, 30), rng.uniform(-2, 8))], take.n)) for at, w in (((x, 0, z), way), ((x2, 0, z2), way + 180)))
            if clear(o) and take.apart(o) and ok(o) and clear(t) and take.apart(t) and ok(t) and len(take.skins) > 1:
                take.somebody(o)
                take.somebody(t)
                put += 2
            continue
        if clear(t) and take.apart(t) and ok(t):
            take.somebody(t)
            put += 1
    print('only', put, 'of', many, 'between', z0, z1)


def sits(take, rec, x, z, body, to=None, y=-.086):
    look = (body, 12) if to is None else aim((x, y, z), to)
    take.somebody(stands((x, y, z), rec.looks([(0, *look), (int(take.rng.integers(BEFORE, take.n - 6)), look[0] + take.rng.normal(0, 12), look[1] + take.rng.normal(0, 5))], take.n, .5)), f'sits,body{body}')


def green(take, rec):
    """They play at the other tables."""
    for x, z in TABLES[1:]:
        sits(take, rec, x + 1.13, z, 90, (x, .95, z))
        sits(take, rec, x - 1.13, z, -90, (x, .95, z))


def keepers(take, rec, among):
    for k in among:
        a, b = STALLS[k]
        z = (a + b) / 2 + take.rng.uniform(-.6, .6)
        take.somebody(stands((-6, 0, z), rec.looks([(0, -90 + take.rng.normal(0, 15), 6), (BEFORE + 10 + int(take.rng.integers(20)), -90 + take.rng.normal(0, 25), 8)], take.n)))


def main(recordings, skins, folder, plan=None):
    Path(folder).mkdir(parents=True, exist_ok=True)
    names = sorted('p0' + p.stem for p in Path(skins).glob('t[0-9]*.png'))  # Take picks by that sign
    rng = np.random.default_rng(5)
    rec = Recordings(recordings, rng)
    takes = []

    def take(name, seconds, seed):
        t = Take(name, round(seconds * 20), names, np.random.default_rng(seed))
        t.skins = [s[2:] for s in t.skins]
        takes.append(t)
        return t
    shapes = [rec.shapes[i] for i in (3, 11, 20, 7)]
    still = rec.still[4]
    far = lambda he, near=1.15: lambda t: (np.hypot(t[:, 0] - he[:, 0], t[:, 2] - he[:, 2]) > near).all()
    B = BEFORE
    MAN, CAFE, UP = (13.1, 1.45, -13), (15.1, 1.4, 8), (8.9, 5.5, 29.5)

    t = take('c_open', 3.3, 41)
    he = looking(rec, walks_on(rec, t.n, 5.75, -23.5, np.ones(t.n), 0), [(B + 10, MAN)], shapes, still)
    t.add(*HERO, he, 'leads')
    walks = rec.walks(t.n)
    a = slice(0, B + 40)
    def ok(p):
        return far(he)(p) and not ((p[a, 0] > 2.5) & (p[a, 2] > he[a, 2] - .5) & (p[a, 2] < he[a, 2] + 6)).any() and not (p[:, 0] > 7.6).any()
    green(t, rec)
    keepers(t, rec, (0, 1, 2))
    crowd(t, walks, rec, 15, -7, 7, -52, -26, ok, .8)
    crowd(t, walks, rec, 8, -4.3, 4, -26, -6, ok, .7)

    t = take('c_bang', 1.7, 42)
    going = stops(t.n, (0, 0), (B + 99, 1))
    going[0] = 0
    he = walks_on(rec, t.n, 6.1, -11.1, going, 1)
    kick = np.clip((np.arange(t.n) - B - 12) / 3, 0, 1)
    he[:, 0] -= .45 * kick * (2 - kick)
    he = looking(rec, he, [(0, MAN), (B + 13, (13, 3.2, -14.5))], [np.ones(11)] + shapes, still)
    t.add(*HERO, he, 'leads')
    walks = rec.walks(t.n)
    green(t, rec)
    crowd(t, walks, rec, 4, -4, 2, -7, 8, lambda p: far(he)(p) and not (p[:, 2] < -7.5).any(), .8)

    t = take('c_cafe', 3.0, 43)
    he = looking(rec, walks_on(rec, t.n, 6.1, -.6, stops(t.n, (B + 40, 0)), 2), [(B + 26, CAFE)], shapes[1:], still)
    t.add(*HERO, he, 'leads')
    walks = rec.walks(t.n)
    guests = [(12, 4, 90), (10, 4, -90), (20, 4, 90), (12, 11, 90)]
    for x, z, b in guests:
        sits(t, rec, x + (-.13 if b > 0 else .13), z, b)
    no = lambda p: far(he)(p) and not ((p[:, 0] > -3.5) & (p[:, 2] > -9) & (p[:, 2] < 10)).any()
    crowd(t, walks, rec, 6, -4, 7, 10, 24, no, .8)

    t = take('c_bob', 2.6, 44)
    for x, z, b in guests[2:3]:
        sits(t, rec, x - .13, z, b)

    t = take('c_blast', 1.9, 45)
    at = takes[2].people[0][4][B + 59]
    going = stops(t.n, (0, 0), (B + 27, 1))
    going[0] = 0
    he = walks_on(rec, t.n, at[0], at[2], going, 3)
    kick = np.clip((np.arange(t.n) - B - 1) / 4, 0, 1)
    he[:, 0] -= .7 * kick * (2 - kick)
    he = looking(rec, he, [(0, CAFE), (B + 3, (4, .9, 3.5)), (B + 17, (5.3, .3, 11.5)), (B + 30, None)], [np.ones(11)] + shapes, still)
    t.add(*HERO, he, 'leads')

    t = take('c_house', 3.3, 46)
    he = looking(rec, walks_on(rec, t.n, 5.9, 24.5, stops(t.n, (B + 23, 0)), 4), [(B + 7, (5.2, .2, 29)), (B + 24, UP)], shapes[2:] + shapes, still)
    t.add(*HERO, he, 'leads')
    walks = rec.walks(t.n)
    crowd(t, walks, rec, 12, -7, 7, -8, 19, lambda p: far(he)(p) and not ((p[:, 2] > 20) & (p[:, 0] > -3.5)).any(), .7)
    keepers(t, rec, (3,))

    t = take('c_fly', 1.05, 47)
    walks = rec.walks(t.n)
    crowd(t, walks, rec, 9, -7, 7, 2, 21, lambda p: p[:, 2].max() < 23, .6)
    keepers(t, rec, (3,))

    t = take('c_alien', 5.9, 48)
    he = looking(rec, walks_on(rec, t.n, 5.5, 15.2, stops(t.n, (B + 22, 0)), 1, 60), [(B + 13, (.6, 4.0, 24))], shapes[1:], still)
    t.add(*HERO, he, 'leads')
    walks = rec.walks(t.n)
    crowd(t, walks, rec, 7, -7, 4, -14, 6, lambda p: far(he)(p) and not ((p[:, 2] > 8) | (p[:, 0] > 3.5)).any(), .5)

    for t in takes:
        t.write(folder)
    if plan:
        import cv2
        rows = []
        for t in takes:
            im = np.full((900, 420, 3), 40, np.uint8)
            mz = np.median([p[4][BEFORE, 2] for p in t.people[:1]])
            f = lambda x, z: (int(210 + x * 9), int(450 + (z - mz) * 9))
            for x, z, r in THINGS:
                cv2.circle(im, f(x, z), 3, (90, 90, 90), -1)
            for s in (-9, 9):
                cv2.line(im, f(s, mz - 60), f(s, mz + 60), (80, 80, 80), 1)
            for i, (_, colour, _, _, p) in enumerate(t.people):
                c = (255, 255, 255) if i == 0 else tuple(int(colour[i:i + 2], 16) for i in (4, 2, 0))
                cv2.polylines(im, [np.array([f(r[0], r[2]) for r in p[BEFORE:]])], False, c, 2)
                y = np.radians(p[-1, 3])
                e = f(p[-1, 0], p[-1, 2])
                cv2.line(im, e, (int(e[0] - np.sin(y) * 14), int(e[1] + np.cos(y) * 14)), (255, 255, 255), 1)
            cv2.putText(im, t.name, (5, 20), 0, .6, (255, 255, 255), 1)
            rows.append(im)
        cv2.imwrite(plan, np.hstack(rows))


if __name__ == '__main__':
    main(*sys.argv[1:])
