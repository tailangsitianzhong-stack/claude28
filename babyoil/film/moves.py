"""moves.py <folder of recordings> <moves.txt>: how real players move the mouse, cut out of recordings of their games (OpenAI's VPT data, .jsonl, 20 steps a second).

T <degrees> <steps> <how far along ...> <how far beside ...>: one throw of the mouse, from rest to rest, as parts of its whole way.
Q <yaw ...> <pitch ...>: 80 steps of somebody who stands and looks. R: 30 steps of somebody who sprints and jumps."""
import json, sys
from multiprocessing import Pool
from pathlib import Path
import numpy as np


def cut(file):
    rows = []
    for line in file.open(errors="replace"):
        try:
            j = json.loads(line)
        except ValueError:
            continue
        keys = j["keyboard"]["keys"]
        k = lambda n: float("key.keyboard." + n in keys)
        rows.append((j["yaw"], j["pitch"], j["isGuiOpen"], k("w"), k("space"), k("left.control"), k("a") + k("s") + k("d"), j["xpos"], j["zpos"]))
    a, out = np.array(rows, float), []
    if len(a) < 200:
        return out
    d = np.diff(a[:, :2], axis=0)
    fast = np.hypot(*d.T)
    speed = np.hypot(np.diff(a[:, 7]), np.diff(a[:, 8]))
    i = 2
    while i < len(d) - 20:
        if fast[i] > .7 and fast[i - 1] < .4 and fast[i - 2] < .4:
            e = i
            while e < len(d) - 3 and (fast[e] > .5 or fast[e + 1] > .5):
                e += 1
            way = np.cumsum(d[i:e], 0)
            n = len(way)
            if 2 <= n <= 14 and not a[i - 2:e + 2, 2].any():
                whole = way[-1]
                length = np.hypot(*whole)
                if length > 6 and abs(whole[0]) > .6 * abs(whole[1]):
                    along = way @ whole / length ** 2
                    beside = (way[:, 1] * whole[0] - way[:, 0] * whole[1]) / length ** 2 * np.sign(whole[0])
                    if along.max() < 1.14 and along.min() > -.02 and np.abs(beside).max() < .2:
                        out.append(("T", length, n, *along, *beside))
            i = e + 1
        else:
            i += 1
    for i in range(0, len(d) - 90, 20):
        b = a[i:i + 80]
        if not b[:, 2].any() and .5 < np.ptp(b[:, 0]) < 7 and .2 < np.ptp(b[:, 1]) < 5 and speed[i:i + 80].max() < .3 and (fast[i:i + 80] > 0).mean() > .12:
            out.append(("Q", *(b[:, 0] - b[0, 0]), *(b[:, 1] - b[0, 1])))
    for i in range(0, len(d) - 40, 10):
        b = a[i:i + 30]
        if not b[:, 2].any() and b[:, 3].all() and b[:, 4].mean() > .5 and speed[i:i + 30].min() > .2 and speed[i:i + 30].max() < .6 and 1.5 < np.ptp(b[:, 0]) < 14 and np.ptp(b[:, 1]) < 9:
            out.append(("R", *(b[:, 0] - b[0, 0]), *(b[:, 1] - b[0, 1])))
    return out


if __name__ == "__main__":
    with Pool(4) as p:
        per = p.map(cut, sorted(Path(sys.argv[1]).glob("*.jsonl")), 1)
    rng = np.random.default_rng(1)
    all_ = [m for one in per for kind, most in (("T", 120), ("Q", 6), ("R", 6)) for m in (lambda l: [l[i] for i in rng.permutation(len(l))[:most]])([x for x in one if x[0] == kind])]
    Path(sys.argv[2]).write_text("\n".join(" ".join(v if isinstance(v, str) else "%.4g" % v for v in m) for m in all_))
    t = np.array([m[1:3] for m in all_ if m[0] == "T"])
    print({k: sum(m[0] == k for m in all_) for k in "TQR"})
    for lo, hi in ((6, 15), (15, 35), (35, 60), (60, 100), (100, 180)):
        s = t[(t[:, 0] >= lo) & (t[:, 0] < hi), 1]
        print(lo, hi, len(s), np.percentile(s, [10, 50, 90]) if len(s) else "")
