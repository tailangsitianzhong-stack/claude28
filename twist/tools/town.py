"""town.py <recordings> <out.tsv> [plan.png]: who is in the town and how each of them goes and looks.

Every movement is cut out of a recording of a real player (OpenAI's VPT data; one .npz for each, 'a' = rows of
yaw, pitch, x, y, z, a menu is open, ... , sneak key at column 15; 20 rows a second). It is only turned, moved and tilted as a whole."""
import glob, sys
import numpy as np

BEFORE, CUT, N = 15, 62, 124  # steps before the first picture; until the cut to his face; all of them
SKINS = 'steve alex ari efe kai makena noor sunny zuri'.split()
COLOURS = 'FF2A2A FF7A1A FFD21A 6BFF2A FF35D0 9A4BFF 3E6BFF'.split()
rng = np.random.default_rng(11)


def pieces(folder, n):
    """Pieces of n steps on level ground without a menu: walking ones and standing ones."""
    walks, stands = [], []
    for f in sorted(glob.glob(folder + '/*.npz')):
        a = np.load(f)['a']
        mine = [[], []]
        for i in range(0, len(a) - n, 15):
            b = a[i:i + n]
            y = b[:, 3] - b[:, 3].min()
            v = np.hypot(np.diff(b[:, 2]), np.diff(b[:, 4]))
            if b[:, 5].any() or y.max() > 1.3 or (y < .01).mean() < .6 or v.max() > .45:
                continue
            turned = np.abs(np.diff(b[:, 0])).sum()
            far = np.hypot(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4])
            if v.mean() * 20 > 2.6 and far > .8 * v.sum():
                mine[0].append(b)
            elif v.sum() < 1.2 and 40 < turned < 420 and b[:, 1].std() < 14:
                mine[1].append(b)
        walks += mine[0][:8]
        stands += [mine[1][k] for k in rng.permutation(len(mine[1]))[:3]]
    return walks, stands


def lay(b, turn, x, z, pitch=None, at=0):
    """The piece, turned, so that it is at x, z in step `at`; pitch: what it is in the middle."""
    r = np.radians(turn)
    dx, dz = b[:, 2] - b[at, 2], b[:, 4] - b[at, 4]
    p = b[:, 1] if pitch is None else np.clip((b[:, 1] - np.median(b[:, 1])) * .6 + pitch, -40, 60)
    return np.stack([x + dx * np.cos(r) - dz * np.sin(r), b[:, 3] - b[:, 3].min(), z + dx * np.sin(r) + dz * np.cos(r), b[:, 0] + turn, p, b[:, 15]], 1)


def heading(dx, dz):
    return np.degrees(np.arctan2(-dx, dz))


def wrap(a):
    return (a + 180) % 360 - 180


def turns(folder, n, first, last, low, high, still=False):
    """Pieces in which somebody stands, looks one way, and at a step between first and last throws the view aside."""
    out = []
    for f in sorted(glob.glob(folder + '/*.npz')):
        a = np.load(f)['a']
        d = np.abs(np.diff(a[:, 0]))
        for i in np.nonzero(d > 6)[0]:
            s = i - rng.integers(first, last)
            if s < 0 or s + n > len(a):
                continue
            b = a[s:s + n]
            k = i - s
            if b[:, 5].any() or np.hypot(np.diff(b[:, 2]), np.diff(b[:, 4])).sum() > .05 or np.ptp(b[:, 3]) > .01 or b[:, 15].any():
                continue
            goes = b[k + 8, 0] - b[k, 0]
            if low < abs(goes) < high and np.ptp(b[:k, 0]) < 3 and np.ptp(b[k + 8:, 0]) < 5 and np.ptp(b[:, 1]) < 14:
                out.append((b, k, goes))
                if len(out) > 60:
                    return out
    return out


def main(folder, out, plan=None):
    walks, stands = pieces(folder, N)
    print(len(walks), 'walks', len(stands), 'stands')

    # he: walks down the middle, then stands, is looked at, and looks back
    best = min(walks, key=lambda b: abs(np.hypot(*(b[CUT + BEFORE, [2, 4]] - b[0, [2, 4]])) - 16.5) + .06 * np.abs(np.diff(b[:CUT + BEFORE, 0])).sum() + 9 * np.ptp(b[:CUT + BEFORE, 3]))
    last = BEFORE + CUT
    turn = -heading(best[last, 2] - best[0, 2], best[last, 4] - best[0, 4])
    he = lay(best, turn, 0, -1, 5, last)
    he[:, 3] = he[:, 3] - 360 * np.round(he[last, 3] / 360)
    glances = turns(folder, N - last, 14, 18, 38, 68)
    stares = turns(folder, N, last + 6, last + 8, 30, 100)
    print(len(glances), 'glances', len(stares), 'stares; he walks', best[last, [2, 4]] - best[0, [2, 4]], 'sum of turns', np.abs(np.diff(he[:last, 3])).sum())
    glance, k, goes = min(glances, key=lambda g: abs(abs(g[2]) - 52))
    look = lay(glance, he[last, 3] - glance[0, 0], he[last, 0], he[last, 2], 2)
    end = look[-1, 3]
    r = np.radians(end)
    he = np.concatenate([he[:last], look])
    # the one who looks at him stands where his own look will end
    far = 3.6
    sx, sz = he[-1, 0] - np.sin(r) * far, he[-1, 2] + np.cos(r) * far
    stare, sk, sgoes = min(stares, key=lambda g: abs(abs(g[2]) - 60))
    stare = lay(stare, heading(he[-1, 0] - sx, he[-1, 2] - sz) - stare[-1, 0], sx, sz, 1)
    stare[:, 4] += -stare[-1, 4] + 1.2
    he[last:, 4] += -he[-1, 4] + 1.2
    print('he looks', round(end), 'from step', last + k, '; is looked at from step', sk, 'by one at', round(sx, 1), round(sz, 1))
    people = [('friend', '20E8FF', 4.5, he), ('efe', 'FF1010', 3.5, stare)]

    cam_t = np.arange(N)
    def free(t, near=.85):
        if any((np.hypot(t[:, 0] - q[:, 0], t[:, 2] - q[:, 2]) < (1.15 if i == 0 else near)).any() for i, (_, _, _, q) in enumerate(people)):
            return False
        a = slice(0, BEFORE + 34)  # between him and the camera
        if ((np.abs(t[a, 0] - .5) < 1.5) & (t[a, 2] > he[a, 2]) & (t[a, 2] < he[a, 2] + 9)).any():
            return False
        c = slice(last - 2, N)
        return not ((np.abs(t[c, 0] - .7) < 2.0) & (t[c, 2] > he[c, 2] - .6) & (t[c, 2] < he[c, 2] + 3)).any()

    def crowd(many, z0, z1, x0=-3.7, x1=3.7, walking=.6, tries=6000):
        put = 0
        for _ in range(tries):
            if put == many:
                return
            x, z = rng.uniform(x0, x1), rng.uniform(z0, z1)
            if rng.random() < walking:
                b = walks[rng.integers(len(walks))]
                goes = 0 if rng.random() < .62 else 180
                t = lay(b, goes + rng.normal(0, 5) - heading(b[-1, 2] - b[0, 2], b[-1, 4] - b[0, 4]), x, z, rng.uniform(1, 9), BEFORE + 20)
            else:
                b = stands[rng.integers(len(stands))]
                q = people[rng.integers(len(people))][3]  # looks at somebody
                t = lay(b, 0, x, z, rng.uniform(-1, 6))
                s = BEFORE + 25
                t = lay(b, heading(q[s, 0] - x, q[s, 2] - z) - b[s, 0], x, z, rng.uniform(-1, 6))
            if t[:, 0].min() < x0 or t[:, 0].max() > x1 or not free(t):
                continue
            taken = [p[0] for p in people[-4:]]
            people.append((rng.choice([s for s in SKINS if s not in taken]), rng.choice([c for c in COLOURS if c != people[-1][1]]), 3.5, t))
            put += 1
        print('only', put, 'of', many, 'between', z0, z1)

    crowd(20, he[BEFORE, 2] - 13, he[BEFORE, 2] + 1)
    crowd(16, -46, he[BEFORE, 2] - 12)
    crowd(9, he[last, 2] - 9, he[last, 2] + 1, walking=.4)
    crowd(6, 3, 16, walking=.5)
    crowd(6, -75, -46)
    crowd(5, -50, 5, -26, -22)
    crowd(5, -50, 5, 22, 26)
    with open(out, 'w') as f:
        for skin, colour, eyes, t in people:
            t = t.copy()
            t[:, 3] = np.degrees(np.unwrap(np.radians(t[:, 3])))
            f.write('\t'.join([skin, colour, str(eyes)] + [' '.join(f'{v:.3f}' for v in row) for row in t]) + '\n')
    print(len(people), 'people')
    if plan:
        import cv2
        im = np.full((1100, 500, 3), 40, np.uint8)
        for skin, colour, _, t in people:
            c = tuple(int(colour[i:i + 2], 16) for i in (4, 2, 0))
            p = np.stack([250 + t[:, 0] * 22, 800 + t[:, 2] * 22], 1).astype(int)
            cv2.polylines(im, [p[BEFORE:].reshape(-1, 1, 2)], False, c, 2)
            cv2.circle(im, tuple(int(v) for v in p[BEFORE]), 5, c, -1)
            y = np.radians(t[last, 3])
            cv2.line(im, tuple(int(v) for v in p[last]), (int(p[last][0] - np.sin(y) * 30), int(p[last][1] + np.cos(y) * 30)), (255, 255, 255), 1)
        cv2.imwrite(plan, im)


if __name__ == '__main__':
    main(*sys.argv[1:])
