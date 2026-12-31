"""skins.py <folder> [sheet.png]: draws the people of the town, everyone different. Names ending in _s have thin arms."""
import sys
from pathlib import Path
import cv2
import numpy as np

SKIN = ["F3CDB0", "E8B48F", "D79B73", "B97A50", "8D5636", "6A3E27", "F7D9C4", "C98B62"]
HAIR = ["1D1613", "3A2417", "5C3A1E", "8A5A2B", "D9A955", "A9441F", "2B2B33", "B9B4AC", "E8D9A8", "7A2E3C"]
CLOTH = ["C8322E", "2F6FD0", "2E8B57", "E8B820", "F0EDE6", "22252B", "7B4BB3", "E86FA5", "EE7A2B", "3CB6B0", "6E7480", "A8C850", "8C2F45", "27406E", "D8C3A0"]
TROUSERS = ["2B3A5C", "3E5788", "1F2126", "5A5F69", "7A6648", "4A3A2C", "8791A0", "33492F"]
SHOES = ["F2F2F0", "1B1B1E", "B0382E", "5B3B25", "3A6FC0"]


def rgb(c):
    return np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)], float)


class Skin:
    BOX = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "rarm": (40, 16, 4, 12, 4), "larm": (32, 48, 4, 12, 4), "rleg": (0, 16, 4, 12, 4), "lleg": (16, 48, 4, 12, 4),
           "hat": (32, 0, 8, 8, 8), "coat": (16, 32, 8, 12, 4), "rsleeve": (40, 32, 4, 12, 4), "lsleeve": (48, 48, 4, 12, 4), "rover": (0, 32, 4, 12, 4), "lover": (0, 48, 4, 12, 4)}
    LIGHT = {"front": 1, "back": .95, "left": .9, "right": .9, "top": 1.06, "bottom": .78}

    def __init__(self, seed, slim=False):
        self.r = np.random.default_rng(seed)
        self.im = np.zeros((64, 64, 4))
        self.slim = slim

    def face(self, part, side):
        u, v, w, h, d = self.BOX[part]
        if self.slim and part[1:] in ("arm", "sleeve"):
            w = 3
        x, y, a, b = {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[side]
        return self.im[y:y + b, x:x + a]

    def paint(self, part, colour, rows=(0, 12), sides=("front", "back", "left", "right", "top", "bottom"), grain=.05, streaks=False, cols=None):
        """Fills rows of a part; lighter above, darker below and at the sides, with a little grain."""
        c = rgb(colour) if isinstance(colour, str) else np.array(colour, float)
        for s in sides:
            f = self.face(part, s)
            if s in ("top", "bottom"):
                if s == "top" and rows[0] > 0 or s == "bottom" and rows[1] < f.shape[0] and rows[1] < self.BOX[part][3]:
                    continue
                y0, y1 = 0, f.shape[0]
            else:
                y0, y1 = rows[0], min(rows[1], f.shape[0])
            x0, x1 = cols or (0, f.shape[1])
            h, w = y1 - y0, x1 - x0
            if h <= 0 or w <= 0:
                continue
            n = 1 + self.r.normal(0, grain, (h, w))
            if streaks:
                n = n * (1 + self.r.normal(0, .09, (1, w)))
            n = n * (1.04 - .1 * np.linspace(0, 1, h))[:, None] * self.LIGHT[s]
            f[y0:y1, x0:x1, :3] = np.clip(c * n[..., None], 0, 255)
            f[y0:y1, x0:x1, 3] = 255

    def dot(self, part, side, x, y, colour, k=1.0):
        f = self.face(part, side)
        if 0 <= y < f.shape[0] and 0 <= x < f.shape[1]:
            f[y, x, :3] = np.clip(rgb(colour) * k, 0, 255)
            f[y, x, 3] = 255

    # ---- what they are made of

    def body(self, tone):
        for p in ("head", "body", "rarm", "larm", "rleg", "lleg"):
            self.paint(p, tone, grain=.02)

    def eyes(self, iris, tone, lashes=False, brow="3A2417", beard=None):
        for x, c in ((1, "FFFFFF"), (2, iris), (5, iris), (6, "FFFFFF")):
            self.dot("head", "front", x, 4, c)
        for x in (1, 2, 5, 6):
            self.dot("head", "front", x, 3, "1A1210" if lashes else brow, 1 if lashes else .95)
        for x in (3, 4):
            self.dot("head", "front", x, 5, tone, .86)
            self.dot("head", "front", x, 6, "B5544A" if lashes else tone, 1 if lashes else .7)
        if beard:
            for x in range(8):
                for y in (5, 6, 7):
                    if y == 7 or x in (0, 1, 6, 7) or y == 6 and x in (2, 5) or y == 5 and x in (2, 3, 4, 5) and self.r.random() < .8:
                        if not (y == 5 and x in (3, 4)):
                            self.dot("head", "front", x, y, beard, self.r.uniform(.88, 1.12))
            for s in ("left", "right"):
                for x in range(8):
                    if (x < 3 if s == "left" else x > 4):
                        for y in (4, 5, 6, 7):
                            self.dot("head", s, x, y, beard, self.r.uniform(.85, 1.1))

    def hair(self, kind, colour):
        long = {"short": 3, "fade": 2, "fringe": 3, "long": 8, "bob": 6, "curly": 5, "bun": 4, "tail": 4, "spiky": 3}[kind]
        self.paint("head", colour, (0, 0), ("top",), streaks=True)
        self.paint("head", colour, (0, min(8, long + 2)), ("back",), streaks=True)
        self.paint("head", colour, (0, long), ("left", "right"), streaks=True)
        self.paint("head", colour, (0, 1 if kind in ("fade", "short", "spiky", "bun", "tail") else 2), ("front",), streaks=True)
        if kind in ("fringe", "bob", "long", "curly"):
            for x in range(8):
                if x < 3 or self.r.random() < .5:
                    self.dot("head", "front", x, 2, colour, self.r.uniform(.85, 1.1))
        if kind in ("long", "bob"):
            for x in (0, 7):
                for y in range(2, long):
                    self.dot("head", "front", x, y, colour, self.r.uniform(.85, 1.05))
        if kind in ("long", "bob", "curly", "spiky", "tail", "bun"):  # it stands off the head
            self.paint("hat", colour, (0, 0), ("top",), streaks=True)
            self.paint("hat", colour, (0, min(8, long + 1)), ("back",), streaks=True)
            self.paint("hat", colour, (0, max(2, long - 1)), ("left", "right"), streaks=True)
            self.paint("hat", colour, (0, 1), ("front",), streaks=True)
            if kind in ("curly", "spiky"):
                for s in ("front", "left", "right", "back"):
                    f = self.face("hat", s)
                    for x in range(8):
                        if self.r.random() < .5:
                            y = 1 if s == "front" else 3
                            self.dot("hat", s, x, y, colour, self.r.uniform(.8, 1.15))
        if kind == "long":
            self.paint("coat", colour, (0, 5), ("back",), streaks=True, cols=(1, 7))
        if kind == "tail":
            self.paint("coat", colour, (0, 5), ("back",), streaks=True, cols=(3, 5))

    def sleeves(self, colour, until, over=False):
        for p in (("rsleeve", "lsleeve") if over else ("rarm", "larm")):
            self.paint(p, colour, (0, until))

    def trousers(self, colour, until=10, shoes="1B1B1E"):
        for p in ("rleg", "lleg"):
            self.paint(p, colour, (0, until))
            self.paint(p, shoes, (max(until, 10), 12))
        self.paint("body", colour, (11, 12))

    def top(self, kind, a, b, tone):
        self.paint("body", a, (0, 11))
        if kind == "tee":
            self.sleeves(a, 4)
            if self.r.random() < .6:  # something on the breast
                for x in range(2, 6):
                    for y in range(3, 6):
                        if self.r.random() < .75:
                            self.dot("body", "front", x, y, b)
        elif kind == "stripes":
            self.sleeves(a, 9)
            for y in range(1, 11, 2):
                self.paint("body", b, (y, y + 1), ("front", "back", "left", "right"))
                if y < 9:
                    for p in ("rarm", "larm"):
                        self.paint(p, b, (y, y + 1), ("front", "back", "left", "right"))
        elif kind == "hoodie":
            self.sleeves(a, 11)
            self.paint("coat", a, (7, 11), ("front",), cols=(1, 7))  # the pocket
            self.paint("coat", a, (0, 3), ("back", "left", "right"))
            self.paint("coat", a, (0, 1), ("front",))
            for y in (1, 2, 3):
                self.dot("body", "front", 2, y, b)
                self.dot("body", "front", 5, y, b)
        elif kind == "suit":
            self.sleeves(a, 11)
            for y in range(0, 6):
                for x in range(2 + y // 2, 6 - y // 2):
                    self.dot("body", "front", x, y, "F4F2EE")
            for y in range(0, 7):
                self.dot("body", "front", 3, y, b)
                self.dot("body", "front", 4, y, b, .85)
            for y in (7, 9):
                self.dot("body", "front", 4, y, "D8D8D8", .6)
        elif kind == "jacket":
            self.paint("body", b, (0, 11), ("front",), cols=(2, 6))
            self.sleeves(a, 11)
            self.paint("coat", a, (0, 11), ("front",), cols=(0, 2))
            self.paint("coat", a, (0, 11), ("front",), cols=(6, 8))
            self.paint("coat", a, (0, 11), ("back", "left", "right"))
        elif kind == "dress":
            self.sleeves(a, 3)
            self.paint("body", a, (0, 12))
            self.paint("body", b, (6, 7), ("front", "back", "left", "right"))
            self.dot("body", "front", 3, 0, tone)
            self.dot("body", "front", 4, 0, tone)
            for p in ("rleg", "lleg"):
                self.paint(p, tone, (0, 12), grain=.02)
                self.paint(p, a, (0, 5))
                self.paint(p.replace("leg", "over"), a, (0, 5))
        elif kind == "overall":
            self.sleeves(b, 9)
            self.paint("body", b, (0, 4))
            for x in (1, 6):
                for y in range(0, 4):
                    self.dot("body", "front", x, y, a)
                    self.dot("body", "back", x, y, a)
            self.dot("body", "front", 1, 4, "E8C24A")
            self.dot("body", "front", 6, 4, "E8C24A")

    def extra(self, kind, colour):
        if kind == "cap":
            self.paint("hat", colour, (0, 0), ("top",))
            self.paint("hat", colour, (0, 2), ("front", "back", "left", "right"))
            self.paint("hat", colour, (2, 3), ("front",))
        elif kind == "beanie":
            self.paint("hat", colour, (0, 0), ("top",))
            self.paint("hat", colour, (0, 3), ("front", "back", "left", "right"))
            self.paint("hat", rgb(colour) * .8, (2, 3), ("front", "back", "left", "right"))
        elif kind == "glasses":
            for x in (0, 1, 2, 3, 4, 5, 6, 7):
                if x in (0, 3, 4, 7):
                    self.dot("hat", "front", x, 4, "16161A")
                self.dot("hat", "front", x, 3 if x not in (3, 4) else 4, "16161A")
            for x in range(8):
                self.dot("hat", "left", x, 3, "16161A") if x < 5 else None
                self.dot("hat", "right", x, 3, "16161A") if x > 2 else None
        elif kind == "phones":
            for s in ("left", "right"):
                for x in (3, 4, 5):
                    for y in (3, 4, 5):
                        self.dot("hat", s, x, y, colour)
                for y in range(0, 3):
                    self.dot("hat", s, 4, y, "1C1C20")
            for y in range(8):
                pass
            f = self.face("hat", "top")
            f[4, :, :3], f[4, :, 3] = 28, 255

    def save(self, folder, name):
        im = np.clip(self.im, 0, 255).astype(np.uint8)
        cv2.imwrite(str(Path(folder) / f"{name}{'_s' if self.slim else ''}.png"), im[..., [2, 1, 0, 3]])


def anyone(seed, slim=None, top=None, a=None, b=None, hair=None, colour=None, extra=None, tone=None):
    r = np.random.default_rng(seed * 7 + 1)
    she = r.random() < .5 if slim is None else slim
    s = Skin(seed, she)
    tone = tone or r.choice(SKIN)
    colour = colour or r.choice(HAIR[:7] if r.random() < .8 else HAIR)
    a = a or r.choice(CLOTH)
    b = b or r.choice([c for c in CLOTH if c != a])
    s.body(tone)
    top = top or r.choice(["tee", "stripes", "hoodie", "jacket", "tee", "dress", "hoodie"] if she else ["tee", "stripes", "hoodie", "suit", "jacket", "overall", "tee", "hoodie"])
    if top == "suit" and a not in ("5A5F69",):
        a = r.choice(["22252B", "27406E", "6E7480", "3A2F2A", "D8C3A0"])
    legs = {"suit": a, "overall": a}.get(top, r.choice(TROUSERS))
    short = top in ("tee", "stripes") and r.random() < .3
    s.trousers(legs, 5 if short else 10, r.choice(SHOES) if top != "suit" else "1B1B1E")
    if short:
        for p in ("rleg", "lleg"):
            s.paint(p, tone, (5, 10), grain=.02)
    s.top(top, a, b, tone)
    if top == "dress":
        for p in ("rleg", "lleg"):
            s.paint(p, r.choice(SHOES), (11, 12))
    s.eyes(r.choice(["2A1A12", "3B5E8C", "3F6B3A", "4A2E1C"]), tone, she, colour, colour if not she and r.random() < .3 else None)
    s.hair(hair or r.choice(["long", "bob", "tail", "bun", "curly", "long"] if she else ["short", "fade", "fringe", "spiky", "curly", "short"]), colour)
    extra = extra or r.choice(["", "", "", "cap", "beanie", "glasses", "phones"])
    if extra and extra != "none":
        s.extra(extra, r.choice(CLOTH))
    return s


def ten():
    """White and sky blue, number 10, dark shorts; brown hair and beard."""
    s = Skin(10)
    tone = "E3AE8A"
    s.body(tone)
    s.eyes("4A2E1C", tone, False, "4A2C18", "7A4A2A")
    s.hair("short", "4A2C18")
    white, sky, navy, gold = "F6F7F8", "7FBFE6", "151C33", "D2A53C"
    s.paint("body", white, (0, 12))
    for side in ("front", "back"):
        for x0 in (0, 3, 6):
            s.paint("body", sky, (0, 11), (side,), cols=(x0, x0 + 2), grain=.03)
    s.sleeves(white, 5)
    for p in ("rarm", "larm"):
        s.paint(p, navy, (4, 5), ("front", "back", "left", "right"))
        for y in range(0, 4):
            s.dot(p, "left" if p == "larm" else "right", 1, y, navy)
            s.dot(p, "left" if p == "larm" else "right", 2, y, navy)
    for side in ("front", "back"):
        for y in range(4, 9):  # 1 and 0
            s.dot("body", side, 1, y, navy)
            for x in (3, 5):
                s.dot("body", side, x, y, navy)
        for y in (4, 8):
            s.dot("body", side, 4, y, navy)
    s.dot("body", "front", 5, 2, gold)
    s.dot("body", "front", 2, 2, gold)
    s.paint("body", navy, (0, 1), ("back",), cols=(2, 6))
    s.paint("body", navy, (11, 12))
    for p in ("rleg", "lleg"):
        s.paint(p, navy, (0, 5))
        s.paint(p, sky, (4, 5), ("front", "back", "left", "right"))
        s.paint(p, tone, (5, 7), grain=.02)
        s.paint(p, navy, (7, 11))
        s.paint(p, sky, (7, 8), ("front", "back", "left", "right"))
        s.paint(p, "E9F7FB", (11, 12))
    s.dot("lleg", "front", 1, 2, gold)
    for side in ("front", "back", "left", "right"):  # ink on the right arm
        for x in range(4):
            for y in range(6, 11):
                if s.r.random() < .45:
                    s.dot("rarm", side, x, y, "7C5F55")
    return s


def seven():
    """Red with long sleeves, number 7, green shorts, red socks; black hair."""
    s = Skin(7)
    tone = "D9A077"
    s.body(tone)
    s.eyes("2A1A12", tone, False, "17110E")
    s.hair("fade", "17110E")
    s.extra("", "")
    for x in range(2, 7):
        s.dot("hat", "front", x, 0, "17110E")
    red, green, white = "CF1F2B", "0F6B45", "F6F7F8"
    s.paint("body", red, (0, 12))
    s.sleeves(red, 11)
    for p in ("rarm", "larm"):
        s.paint(p, green, (10, 11), ("front", "back", "left", "right"))
    s.dot("body", "front", 3, 0, green)
    s.dot("body", "front", 4, 0, green)
    for side in ("front", "back"):
        for x in (2, 3, 4, 5):
            s.dot("body", side, x, 4, white)
        for x, y in ((5, 5), (4, 6), (4, 7), (3, 8), (3, 9)):
            s.dot("body", side, x, y, white)
    s.dot("body", "front", 6, 2, "E8C24A")
    s.dot("body", "front", 1, 2, white)
    s.paint("body", green, (11, 12))
    for p in ("rleg", "lleg"):
        s.paint(p, green, (0, 5))
        s.paint(p, red, (4, 5), ("front", "back", "left", "right"))
        s.paint(p, tone, (5, 7), grain=.02)
        s.paint(p, red, (7, 11))
        s.paint(p, green, (7, 8), ("front", "back", "left", "right"))
        s.paint(p, "F7E6E6", (11, 12))
    return s


def front(im, slim):
    """How somebody looks from the front, for the sheet."""
    out = np.zeros((32, 16, 4), np.uint8)
    w = 3 if slim else 4
    def put(x, y, u, v, a, b):
        p = im[v:v + b, u:u + a]
        m = p[..., 3] > 0
        out[y:y + b, x:x + a][m] = p[m]
    for du, dv in ((0, 0), (32, 0)):
        put(4, 0, 8 + du, 8 + dv, 8, 8)
    for dv in (0, 16):
        put(4, 8, 20, 20 + dv, 8, 12)
        put(4 - w, 8, 44, 20 + dv, w, 12)
        put(4, 20, 4, 20 + dv, 4, 12)
    for du in (0, 16):
        put(12, 8, 36 + du, 52, w, 12)
        put(8, 20, 20 - du, 52, 4, 12)
    return out


def main(folder, sheet=None):
    Path(folder).mkdir(parents=True, exist_ok=True)
    for name, make in (("ten", ten), ("seven", seven)):
        make().save(folder, name)
        for way, white in (("r", (2, 6)), ("l", (1, 5))):  # the pupils to one side
            s = make()
            iris = s.face("head", "front")[4, 2].copy()
            for x in (1, 2, 5, 6):
                s.dot("head", "front", x, 4, "FFFFFF")
                if x not in white:
                    s.face("head", "front")[4, x] = iris
            s.save(folder, f"{name}+{way}")
    anyone(906, True, "dress", "17181D", "3A3B44", "long", "3A2417", "none", "D79B73").save(folder, "host")
    anyone(901, False, "suit", "5A5F69", "8C2F45", "short", "B9B4AC", "glasses", "E8B48F").save(folder, "teacher")
    anyone(902, True, "hoodie", "E8B820", "22252B", "bob", "1D1613", "glasses", "F3CDB0").save(folder, "clever")
    anyone(903, False, "hoodie", "2F6FD0", "F0EDE6", "fringe", "5C3A1E", "none", "E8B48F").save(folder, "boyfriend")
    anyone(904, True, "stripes", "F0EDE6", "E86FA5", "long", "3A2417", "none", "F3CDB0").save(folder, "girlfriend")
    anyone(905, True, "dress", "C8322E", "22252B", "long", "D9A955", "none", "F3CDB0").save(folder, "passer")
    for i in range(110):
        anyone(i).save(folder, f"p{i:03d}")
    if sheet:
        tiles = []
        for f in sorted(Path(folder).glob("*.png")):
            a = front(cv2.imread(str(f), -1), f.stem.endswith("_s"))
            t = np.full((34, 18, 3), 90, np.uint8)
            m = a[..., 3] > 0
            t[1:33, 1:17][m] = a[..., :3][m]
            tiles.append(cv2.resize(t, None, fx=5, fy=5, interpolation=cv2.INTER_NEAREST))
        n = 20
        tiles += [np.zeros_like(tiles[0])] * (-len(tiles) % n)
        cv2.imwrite(sheet, np.vstack([np.hstack(tiles[i:i + n]) for i in range(0, len(tiles), n)]))


if __name__ == "__main__":
    main(*sys.argv[1:])
