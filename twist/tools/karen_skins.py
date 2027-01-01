"""karen_skins.py <folder with friend.png> [sheet.png]: Karen with all her moods, the one with the white skin with his eyes shut, his friend, and new people for the town."""
import sys
from pathlib import Path
import cv2
import numpy as np
from skins import Skin, anyone, front

TONE, HAIR, RED, LIPS = "E9BE9F", "BDBBB6", "C2182B", "A83A3A"


def karen(mood, mouth, soot):
    s = Skin(4711, True)
    s.body(TONE)
    s.top("tee", RED, RED, TONE)
    s.paint("body", RED, (0, 11), grain=.03)
    s.sleeves(RED, 9)
    for x, y in ((3, 0), (4, 0), (2, 0), (5, 0), (3, 1), (4, 1)):  # the collar
        s.dot("body", "front", x, y, TONE, .97)
    s.trousers("2B2B33", 10, "1B1B1E")
    f = lambda x, y, c, k=1.0: s.dot("head", "front", x, y, c, k)
    # short silver hair, combed to one side
    s.paint("head", HAIR, (0, 0), ("top",), streaks=True)
    s.paint("head", HAIR, (0, 6), ("back",), streaks=True)
    s.paint("head", HAIR, (0, 4), ("left", "right"), streaks=True)
    s.paint("head", HAIR, (0, 1), ("front",), streaks=True)
    s.paint("hat", HAIR, (0, 0), ("top",), streaks=True)
    s.paint("hat", HAIR, (0, 5), ("back",), streaks=True)
    s.paint("hat", HAIR, (0, 4), ("left", "right"), streaks=True)
    s.paint("hat", HAIR, (0, 1), ("front",), streaks=True)
    for x, y, k in ((0, 1, .95), (1, 1, 1.05), (2, 1, .98), (3, 1, 1.06), (0, 2, .9), (7, 1, .92), (7, 2, .86), (0, 3, .84)):
        s.dot("hat", "front", x, y, HAIR, k)
    for x in range(8):
        f(x, 5, TONE, .97)
    f(3, 5, TONE, .86), f(4, 5, TONE, .86)  # the nose
    brow = "6E6A66"
    for x, c in ((1, "FFFFFF"), (2, "3D5A6E"), (5, "3D5A6E"), (6, "FFFFFF")):
        f(x, 4, c)
    if mood == "smile":
        for x in (1, 2, 5, 6):
            f(x, 3, brow)
        f(1, 5, TONE, .9), f(6, 5, TONE, .9)
    elif mood == "stiff":  # one brow goes up
        for x, y in ((1, 3), (2, 3), (5, 2), (6, 2)):
            f(x, y, brow)
    elif mood in ("cross", "rage"):
        for x, y in ((1, 2), (2, 3), (5, 3), (6, 2)):
            f(x, y, brow if mood == "cross" else "3A3633")
        f(3, 3, TONE, .78), f(4, 3, TONE, .78)
        if mood == "rage":
            for x in range(8):
                for y in range(2, 8):
                    p = s.face("head", "front")[y, x]
                    if (x, y) not in ((1, 4), (2, 4), (5, 4), (6, 4)):
                        p[:3] = p[:3] * np.array([1.02, .8, .76])
    elif mood == "shock":
        for x in (1, 2, 5, 6):
            f(x, 2, brow)
            f(x, 3, "FFFFFF")
    if mood == "smile":
        for x in range(2, 6):
            f(x, 6, "6B1E22" if mouth else LIPS)
        f(1, 5 if not mouth else 6, LIPS, 1.0), f(6, 5 if not mouth else 6, LIPS, 1.0)
        if mouth:
            for x in range(2, 6):
                f(x, 7, LIPS)
            f(3, 6, "F4EFEA"), f(4, 6, "F4EFEA")
    elif mood == "stiff":
        for x in range(2, 6):
            f(x, 6, "F4EFEA" if not mouth else "6B1E22", .96 if x % 2 else 1)
            if mouth:
                f(x, 7, LIPS)
    elif mood == "shock":
        for x in (3, 4):
            f(x, 6, "4A1216"), f(x, 7, "4A1216")
    else:
        if mouth:
            for x in range(2, 6):
                f(x, 6, "F4EFEA" if x in (3, 4) else "4A1216"), f(x, 7, "4A1216")
        else:
            f(3, 6, LIPS), f(4, 6, LIPS), f(2, 7, LIPS), f(5, 7, LIPS)
    if soot:
        r = np.random.default_rng(8)
        for part in ("head", "hat", "body", "rarm", "larm"):
            for side in ("front", "left", "right", "top", "back"):
                a = s.face(part, side)
                dark = np.where(r.random(a.shape[:2]) < (.55 if part == "hat" else .3), r.uniform(.25, .5, a.shape[:2]), r.uniform(.72, .92, a.shape[:2]))
                if (part, side) == ("head", "front"):
                    dark = np.where(r.random((8, 8)) < .2, .5, r.uniform(.78, .95, (8, 8)))
                    dark[4, 1:7] = 1
                    dark[6:, 2:6] = 1
                a[..., :3] *= dark[..., None]
    return s


def main(folder, sheet=None):
    made = []
    for mood in ("smile", "stiff", "cross", "rage", "shock"):
        for soot in (False, True):
            for mouth in (0, 1):
                name = f"karen_{mood}{'_soot' if soot else ''}{mouth}"
                karen(mood, mouth, soot).save(folder, name)
                made.append(name + "_s")
    white = cv2.imread(str(Path(folder) / "friend.png"), -1)
    for name, rows in (("me_shut", (4,)), ("me_half", (3, 4)), ("me_wide", (1, 2, 3, 4)), ("me_hot", (2, 3, 4))):
        a = white.copy()
        face = a[8:16, 8:16]
        for x in (2, 5):
            face[2:5, x] = 255
            for y in rows:
                face[y, x] = (40, 40, 255, 255) if name == "me_hot" else (8, 8, 8, 255)
            if name == "me_shut":
                face[4, x - 1:x + 2] = 8, 8, 8, 255
        cv2.imwrite(str(Path(folder) / f"{name}.png"), a)
        made.append(name)
    pal = anyone(1907, False, "hoodie", "EE7A2B", "F0EDE6", "short", "5C3A1E", "none", "D79B73")
    pal.save(folder, "pal")
    grey = pal.im[..., :3].mean(2, keepdims=True)
    pal.im[..., :3] = 90 + grey * .5
    pal.save(folder, "pal_stuck")
    made += ["pal", "pal_stuck"]
    for i in range(24):
        one = anyone(2100 + i)
        one.save(folder, f"ai{i:02d}x" if not one.slim else f"ai{i:02d}")
        if one.slim:  # named alike, so that the film need not know whose arms are thin
            pass
        made.append(f"ai{i:02d}_s" if one.slim else f"ai{i:02d}x")
    print(" ".join(m for m in made if m.startswith("ai")))
    if sheet:
        tiles = []
        for m in made:
            a = front(cv2.imread(str(Path(folder) / f"{m}.png"), -1), m.endswith("_s"))
            t = np.full((34, 18, 3), 90, np.uint8)
            k = a[..., 3] > 0
            t[1:33, 1:17][k] = a[..., :3][k]
            tiles.append(cv2.resize(t, None, fx=6, fy=6, interpolation=cv2.INTER_NEAREST))
        n = 15
        tiles += [np.zeros_like(tiles[0])] * (-len(tiles) % n)
        cv2.imwrite(sheet, np.vstack([np.hstack(tiles[i:i + n]) for i in range(0, len(tiles), n)]))


if __name__ == "__main__":
    main(*sys.argv[1:])
