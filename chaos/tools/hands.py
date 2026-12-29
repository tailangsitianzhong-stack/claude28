"""The movements of the mine are not made up: they are those of real people, from the recordings of keys and mouse published with
Video-Pre-Training (github.com/openai/Video-Pre-Training, index 10.x). This puts three moments, in which somebody digging looks behind them,
one after the other, and two of a mouse going to a button; and for the plains, how somebody runs, looks about, and has seen something.

    hands.py <folder with the .jsonl of the recordings> src/gametest/resources
"""
import json, sys
import numpy as np

FOLDER, OUT = sys.argv[1:]
KEYS = ["w", "s", "d", "a", "space", "left.control"]  # and the button of the mouse
# recording, the tick in which they turn, from and to which tick, how long they are away, where they look then (yaw, pitch; None as it was)
CLIPS = [("cheeky-cornflower-setter-f153ac423f61-20220417-164810", 5645, -28, 68, (9, 38), (180, None)),
         ("shabby-viridian-beaver-17bc4310e13b-20220419-223230", 5346, -16, 101, (14, 56), (182, None)),
         ("lovely-persimmon-angora-71e999b8825e-20220416-161141", 4643, -14, 11, (8, 11), (180, -4))]
# somebody runs across the grass, and at the end straight up to an animal: from which to which tick, and how much higher they shall look
RUNS = ("trippy-red-llama-28402705d5ed-20220415-211256", 3732 - 113, 3732 - 38, 11)
# somebody comes running in a curve, strikes, and looks where it has gone: which tick that is, and from and to which one
STRIKES = ("shabby-viridian-beaver-cf3db8bfd5db-20220420-155121", 931, -54, 24, 13)
BUTTONS = [("click", (87, 196)), ("quit", (160, 108))]  # how far it is to them on the screen


def read(name):
    rows = []
    for line in open(f"{FOLDER}/{name}.jsonl", "rb"):
        try:
            rows.append(json.loads(line))
        except ValueError:  # a few lines are broken
            pass
    return rows


def smooth(values, many=3):
    """Pictures between the ticks, without ever going further than they went."""
    y = np.asarray(values, float)
    d = np.diff(y)
    m = np.zeros(len(y))
    same = d[:-1] * d[1:] > 0
    m[1:-1][same] = 2 * d[:-1][same] * d[1:][same] / (d[:-1][same] + d[1:][same])
    out = []
    for i in range(len(y) - 1):
        for k in range(many):
            u = k / many
            out.append((1 + 2 * u) * (1 - u) ** 2 * y[i] + u * (1 - u) ** 2 * m[i] + u * u * (3 - 2 * u) * y[i + 1] + u * u * (u - 1) * m[i + 1])
    return out + [y[-1]]


looks, keys, marks, last = [], [], [], None
for name, turn, start, end, away, there in CLIPS:
    rows = read(name)
    rows = rows[turn + start:turn + end + 1]
    at = lambda tick: tick - start
    path = np.array([[row["yaw"], row["pitch"]] for row in rows])
    path[:, 0] -= path[at(-2), 0]
    side = np.sign(path[at(away[0]), 0])
    # what does not fit is put right little by little while the hand moves anyway, so that it stays still where it was still
    offs = {0: last - path[0] if last is not None else np.zeros(2)}
    offs[at(-1)] = offs[0]
    seen = path[at(away[0]):at(away[1]) + 1]
    offs[at(away[0])] = offs[at(away[1])] = np.array([side * there[0] - np.median(seen[:, 0]), 0 if there[1] is None else there[1] - np.median(seen[:, 1])])
    if end > away[1]:
        offs[at(min(end, away[1] + 25))] = offs[at(end)] = np.zeros(2)
    moved = np.concatenate([[0], np.cumsum(np.abs(np.diff(path, axis=0)).sum(1) + 1e-6)])
    ticks = sorted(offs)
    path += np.array([[np.interp(m, moved[ticks], [offs[k][axis] for k in ticks]) for axis in (0, 1)] for m in moved])
    marks.append((len(looks) + at(0), side))
    looks += list(path)
    for i, row in enumerate(rows):
        held = [int("key.keyboard." + key in row["keyboard"]["keys"]) for key in KEYS] + [int(0 in row["mouse"]["buttons"])]
        if end == 68 or start + i > 85:  # their tunnel went on elsewhere: not sideways in this one
            held[2] = held[3] = 0
        keys.append(held)
    last = path[-1]


def button(want):
    """Somebody's way to something as far away, in the same direction, and the click."""
    best = None
    for name, start, click, x, y in json.load(open(f"{FOLDER}/buttons.json")):
        turned = np.angle(complex(x, y) / complex(*want))
        size = np.hypot(*want) / 1.5 / np.hypot(x, y)  # their window was 1280 wide
        lasts = click - start
        if 9 <= lasts <= 13:
            worse = abs(turned) * 2 + abs(np.log(size))
            if best is None or worse < best[0]:
                best = worse, name, start, click
    _, name, start, click = best
    way = np.array([complex(row["mouse"]["x"], row["mouse"]["y"]) for row in read(name)[start:click + 1]])
    way = (way - way[0]) / (way[-1] - way[0])
    print("button", name, start, click, round(best[0], 2))
    return np.array([smooth(way.real), smooth(way.imag)]).T


with open(f"{OUT}/mine.tsv", "w") as out:
    for tick, side in marks:
        out.write(f"turn\t{tick}\n")
    for tick in keys:
        out.write("keys\t" + "\t".join(map(str, tick)) + "\n")
    for yaw, pitch in zip(smooth([l[0] for l in looks]), smooth([l[1] for l in looks])):
        out.write(f"look\t{yaw:.2f}\t{pitch:.2f}\n")
    for name, want in BUTTONS:
        for along, beside in button(want):
            out.write(f"{name}\t{along:.4f}\t{beside:.4f}\n")
print(len(keys), "ticks; they turn at", [m[0] / 20 for m in marks])

name, start, end, higher = RUNS
rows = read(name)[start:end + 1]
with open(f"{OUT}/plains.tsv", "w") as out:
    for row in rows:
        out.write("keys\t" + "\t".join(str(int("key.keyboard." + key in row["keyboard"]["keys"])) for key in KEYS) + "\t0\n")
    for yaw, pitch in zip(smooth([row["yaw"] - rows[-1]["yaw"] for row in rows]), smooth([row["pitch"] - higher for row in rows])):
        out.write(f"look\t{yaw:.2f}\t{pitch:.2f}\n")

name, strike, start, end, higher = STRIKES
rows = read(name)[strike + start:strike + end + 1]
with open(f"{OUT}/dusk.tsv", "w") as out:
    out.write(f"turn\t{-start}\n")
    for i, row in enumerate(rows):
        held = [int("key.keyboard." + key in row["keyboard"]["keys"]) if i + start < 1 else 0 for key in KEYS]
        out.write("keys\t" + "\t".join(map(str, held)) + f"\t{int(0 in row['mouse']['buttons'])}\n")
    for yaw, pitch in zip(smooth([row["yaw"] - rows[-start - 3]["yaw"] for row in rows]), smooth([row["pitch"] - higher for row in rows])):
        out.write(f"look\t{yaw:.2f}\t{pitch:.2f}\n")
