"""Turns the joints somebody has in a film into how the cat dances.

  housecat_moves.py <joints.npz> <moves.txt>

joints.npz: world (n,33,3; metres around the hips) and image (n,33,3; parts of the picture), thirty a second,
as MediaPipe Pose gives them. moves.txt: for com.housecat.client.Moves, sixty a second.
"""
import sys
import numpy as np

WIDE, HIGH, F = 360, 640, 800.0    # the film, and how long its lens is, in its pixels
PIXEL = 0.055                      # one pixel of the cat, in blocks
THIGH, SHIN, TORSO, UPPER, FORE = 9.6, 9.6, 12.0, 6.2, 6.0   # in pixels of the cat
TAIL = 13.0
FRAME = 0.80                       # how much of the picture's height the largest of it may fill

unit = lambda a: a / np.maximum(np.linalg.norm(a, axis=-1, keepdims=True), 1e-6)
dot = lambda a, b: (a * b).sum(-1, keepdims=True)
across_of = lambda a, n: unit(a - n * dot(a, n))


def median(a, wide):
    half = wide // 2
    p = np.concatenate([a[:1]] * half + [a] + [a[-1:]] * half)
    return np.median(np.stack([p[i:i + len(a)] for i in range(wide)]), 0)


def smooth(a, wide, power=2):
    """Savitzky-Golay: takes the trembling away, not the hits."""
    half = wide // 2
    x = np.arange(-half, half + 1)
    w = np.linalg.pinv(np.vander(x, power + 1, increasing=True))[0]
    p = np.concatenate([2 * a[:1] - a[half:0:-1], a, 2 * a[-1:] - a[-2:-half - 2:-1]])
    return sum(w[i] * p[i:i + len(a)] for i in range(wide))


def between(a, times):
    """Catmull-Rom."""
    i = np.clip(np.floor(times).astype(int), 0, len(a) - 1)
    u = (times - i).reshape((-1,) + (1,) * (a.ndim - 1))
    g = lambda k: a[np.clip(i + k, 0, len(a) - 1)]
    p0, p1, p2, p3 = g(-1), g(0), g(1), g(2)
    return 0.5 * (2 * p1 + (p2 - p0) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u ** 2 + (3 * p1 - p0 - 3 * p2 + p3) * u ** 3)


def main():
    data = np.load(sys.argv[1])
    w, im = data['world'].copy(), data['image'][:, :, :2] * [WIDE, HIGH] - [WIDE / 2, HIGH / 2]
    w, im = median(w, 3), median(im, 3)
    n = len(w)
    # where in front of the camera that has to be to be seen where it is seen
    use = [0, 11, 12, 23, 24, 25, 26, 28]
    at = np.zeros((n, 3))
    for k in range(n):
        rows, right = [], []
        for j in use:
            x, y = im[k, j] / F
            rows += [[1, 0, -x], [0, 1, -y]]
            right += [x * w[k, j, 2] - w[k, j, 0], y * w[k, j, 2] - w[k, j, 1]]
        at[k] = np.linalg.lstsq(np.array(rows), np.array(right), rcond=None)[0]
    at[:, 2] = smooth(at[:, 2], 9)
    p = w + at[:, None]
    # sideways and up as the picture says, only how deep it is as was guessed
    depth = smooth(median(p[:, :, 2:], 5), 7)
    p = np.concatenate([im / F * depth, depth], -1)
    p = smooth(p, 5)
    p = between(p, np.arange(2 * n - 1) / 2)
    p = p * [1, -1, -1]             # x right, y up, z to whoever looks
    n = len(p)

    J = lambda i: p[:, i]
    # its own left is to the right in the picture when it looks at us
    hip, chest = (J(23) + J(24)) / 2, (J(11) + J(12)) / 2
    spine = unit(chest - hip)
    hips = across_of(J(23) - J(24), spine)
    shoulders = unit(J(11) - J(12))
    # it bends to a side as the shoulders lean, but not altogether
    down = unit(-spine * 1.0 + 0.8 * shoulders * dot(spine, shoulders))
    shoulders = across_of(shoulders, down)
    front = unit(np.cross(shoulders, -down))
    hip_line = unit(J(23) - J(24))
    hip_down = unit(-spine + 0.8 * hip_line * dot(spine, hip_line))
    hips = across_of(hip_line, hip_down)
    belly = unit(np.cross(hips, -hip_down))
    print('front looks at us', round(float((front[:, 2] > 0).mean()), 2))

    out = hip / PIXEL
    neck = out + spine * TORSO
    ears = unit(J(7) - J(8))
    face = across_of(J(0) - (J(7) + J(8)) / 2, ears)
    head_up = unit(np.cross(face, ears))
    # the nose is lower than the ears, so it would always look down
    a = np.radians(12)
    face, head_up = unit(face * np.cos(a) + head_up * np.sin(a)), unit(head_up * np.cos(a) - face * np.sin(a))
    face, head_up = smooth(face, 5), smooth(head_up, 5)
    head = neck - down * 1.1 + head_up * 1.2 + face * 0.5

    legs, arms = [], []
    for side, (h, k, a, heel, toe) in ((1, (23, 25, 27, 29, 31)), (-1, (24, 26, 28, 30, 32))):
        thigh, shin = unit(J(k) - J(h)), unit(J(a) - J(k))
        root = out + hips * 1.5 * side
        knee = root + thigh * THIGH
        ankle = knee + shin * SHIN
        toes = unit(smooth(J(toe) - J(heel), 5))
        ahead = across_of(belly + 0.3 * toes, unit(thigh + shin))
        top = across_of(-shin + 0.2 * ahead, toes)
        legs.append(np.stack([root, knee, ankle, toes, ahead, top], 1))
    for side, (s, e, h, little, first) in ((1, (11, 13, 15, 17, 19)), (-1, (12, 14, 16, 18, 20))):
        upper, fore = unit(J(e) - J(s)), unit(J(h) - J(e))
        root = neck + down * 2.6 + shoulders * 2.5 * side + front * 0.6
        elbow = root + upper * UPPER
        wrist = elbow + fore * FORE
        palm = unit(fore * 0.05 + smooth((J(little) + J(first)) / 2 - J(h), 9))
        knuckles = across_of(smooth(J(first) - J(little), 9), palm)
        arms.append(np.stack([root, elbow, wrist, palm, knuckles], 1))

    # the foot it stands on is where theirs is
    theirs = np.stack([J(27), J(28)], 1) / PIXEL
    its = np.stack([legs[0][:, 2], legs[1][:, 2]], 1)
    low = np.argmin(theirs[:, :, 1], 1)
    lift = smooth(theirs[:, 1] - its[:, 1], 7)
    print('moved by', np.abs(lift).mean(0).round(2), 'stands on the right', round(float((low == 1).mean()), 2))
    # it comes from further back than they do, or it would be too large to be seen
    far = -hip[:, 2]
    lift += (out + lift) * ((np.median(far) * (far / np.median(far)) ** 0.45 / far) - 1)[:, None]
    points = dict(hip=out, neck=neck, head=head)
    for one in points.values():
        one += lift
    for limb in legs + arms:
        limb[:, :3] += lift[:, None]

    # the tail comes after the rest
    m = 9
    long_ = TAIL / (m - 1)
    base = out - belly * 2.4 - hip_down * 0.6
    tail = np.zeros((n, m, 3))
    now = base[0] + np.arange(m)[:, None] * long_ * unit(-belly[0] * 0.6 + [0, 0.8, 0])
    before = now.copy()
    for k in range(-60, n):
        q = max(k, 0)
        for step in range(4):
            u = (step + 1) / 4
            root = base[max(q - 1, 0)] * (1 - u) + base[q] * u
            away = unit(-belly[q] * 0.75 + [0, 0.55, 0] - hip_down[q] * 0.2)
            rest = [root]
            for i in range(1, m):                # curls up at its end
                bend = unit(away * (1 - i / m) + np.array([0, 1.1, 0]) * i / m)
                rest.append(rest[-1] + bend * long_)
            rest = np.array(rest)
            speed = (now - before) * 0.955
            before = now.copy()
            stiff = np.linspace(0.09, 0.012, m)[:, None]
            now = now + speed + (rest - now) * stiff
            now[0] = root
            for _ in range(6):
                for i in range(1, m):
                    d = now[i] - now[i - 1]
                    d *= (1 - long_ / max(np.linalg.norm(d), 1e-6))
                    if i == 1:
                        now[i] -= d
                    else:
                        now[i] -= d / 2
                        now[i - 1] += d / 2
        tail[q] = now

    # all of it has to be in the picture
    every = np.concatenate([(head + head_up * 3.5)[:, None], (head + ears * 3)[:, None], (head - ears * 3)[:, None], tail] + [l[:, :3] + 0 for l in legs] + [(l[:, 2] + l[:, 3] * 2 - l[:, 5])[:, None] for l in legs] + [a[:, :3] for a in arms] + [(a[:, 2] + a[:, 3] * 4)[:, None] for a in arms], 1) * PIXEL
    x, y = every[:, :, 0] / -every[:, :, 2] * F, every[:, :, 1] / -every[:, :, 2] * F
    print('seen x %.0f..%.0f y %.0f..%.0f of +-180, +-320; at' % (x.min(), x.max(), y.min(), y.max()), x.min(1).argmin(), x.max(1).argmax(), y.min(1).argmin(), y.max(1).argmax())
    # the lens is widened and turned, by shifting everything as far as it is away
    middle = np.array([(x.min() + x.max()) / 2, (y.min() + y.max()) / 2]) / F
    half = max((y.max() - y.min()) / 2 / FRAME, (x.max() - x.min()) / 2 / FRAME * HIGH / WIDE)
    fov = np.degrees(2 * np.arctan(half / F))
    print('fov %.1f' % fov, 'depth %.1f..%.1f' % (-every[:, :, 2].max(), -every[:, :, 2].min()))

    def seen(a):
        a = a.copy()
        a[..., 0] += middle[0] * a[..., 2]
        a[..., 1] += middle[1] * a[..., 2]
        return a
    for limb in legs + arms:
        limb[:, :3] = seen(limb[:, :3])
    flat = [seen(points['hip']), seen(points['neck']), down, hip_down, front, belly, seen(points['head']), unit(head_up), unit(face)]
    rows = np.concatenate([np.stack(flat, 1)] + legs + arms + [seen(tail)], 1).reshape(n, -1)
    with open(sys.argv[2], 'w') as f:
        f.write('%.5f %.4f\n' % (PIXEL, fov))
        for row in rows:
            f.write(' '.join('%.4f' % v for v in row) + '\n')
    print(n, 'moments')


main()
