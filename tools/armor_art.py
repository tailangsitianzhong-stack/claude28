"""Stand-ins for armour whose model has not arrived yet: a flat look as other armour has, and icons. Used by gen_armor.py.

A palette is (outline, shadow, body, light, accent, bright accent).
"""
from PIL import Image

ICONS = {  # o outline, s shadow, 1 body, 2 light, 3 accent, 4 bright accent
    "helmet": """
................
................
.....oo..oo.....
....o34oo43o....
...oo133331oo...
..o2211441111o..
..o2111331111o..
..o2111111111o..
..o21oooooo11o..
..o21o....o11o..
..o11o....o1so..
..o1so....osso..
...oo......oo...
................
................
................""",
    "chestplate": """
................
.ooo........ooo.
o343o......o343o
o2211oo..oo1111o
o21111ooo11111so
o211o211111o11so
.ooo21133111ooo.
...o21344311o...
...o21344311o...
...o2113311so...
...o2111111so...
...o211111sso...
...o33333333o...
...oo11ss1ooo...
.....oooooo.....
................""",
    "leggings": """
................
...oooooooooo...
...o33344333o...
...o21133111o...
...o211111sso...
...o2111o11so...
...o211oo11so...
...o211oo11so...
...o343oo343o...
...o211oo11so...
...o211oo11so...
...o21soo1sso...
...o1ssoossso...
...oooo..oooo...
................
................""",
    "boots": """
................
................
................
................
..oooo....oooo..
..o343o..o343o..
..o211o..o11so..
..o211o..o11so..
..o21so..o11so..
.oo21so..o11soo.
o3211so..o11ss3o
o4211so..o11ss4o
o1sssso..ossssso
.ooooo....ooooo.
................
................""",
}
EMBLEMS = {  # in the middle of the chest, 6 wide
    "sun": ["3.44.3", ".3443.", "344443", "344443", ".3443.", "3.44.3"],
    "crystal": ["..34..", ".3444.", "334443", "334443", ".3343.", "..33.."],
    "scales": ["34..34", "443344", "334433", "34..34", ".3443.", "..34.."],
    "bolt": ["...344", "..344.", ".34443", "..344.", ".344..", "344..."],
    "skull": [".4444.", "444444", "4s44s4", "444444", ".4ss4.", ".4..4."],
}


def rgb(colour): return tuple(int(colour[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def colours(palette): return dict(zip("os1234", map(rgb, palette)))


def icon(piece, palette):
    table, image = colours(palette), Image.new("RGBA", (16, 16))
    for y, row in enumerate(ICONS[piece].strip().split("\n")):
        assert len(row) == 16, (piece, y, row)
        for x, c in enumerate(row):
            if c != ".":
                image.putpixel((x, y), table[c])
    return image


class Skin:
    """The 64x32 picture all armour is painted on. Faces are given by the box they belong to."""

    def __init__(self, palette):
        self.image, self.table = Image.new("RGBA", (64, 32)), colours(palette)

    def dot(self, x, y, colour):
        self.image.putpixel((x, y), self.table[colour])

    def box(self, u, v, w, h, d, rows, paint, top=None):
        """Paints the rows of all four sides; paint(side, x, y, width) gives a colour or "." - sides: right, front, left, back."""
        x0 = u
        for side, width in (("right", d), ("front", w), ("left", d), ("back", w)):
            for y in rows:
                for x in range(width):
                    c = paint(side, x, y, width)
                    if c != ".":
                        self.dot(x0 + x, v + d + y, c)
            x0 += width
        if top:
            for y in range(d):
                for x in range(w):
                    self.dot(u + d + x, v + y, top(x, y))


def plate(side, x, y, width):
    """Lit from the upper left, darker at the edges and in the back."""
    if x == width - 1 or y >= 10:
        return "s"
    return "2" if x == 0 or y == 0 else "1" if side != "back" or x % 3 else "s"


def looks(palette, emblem):
    """The layers "humanoid" (helmet, chestplate, boots) and "humanoid_leggings"."""
    outer, inner, mark = Skin(palette), Skin(palette), EMBLEMS[emblem]

    def helmet(side, x, y, width):
        if side == "front" and y >= 3:
            return "." if 1 <= x <= 6 and not (y == 3 and x in (1, 6)) and not (x in (3, 4) and y == 4) else "3" if y == 3 else "1"
        if y >= 7 and side != "back":
            return "."
        if y in (2, 3):
            return "4" if side == "front" and x in (3, 4) else "3"
        return plate(side, x, y, width)

    def chest(side, x, y, width):
        if side == "front" and 1 <= x <= 6 and 2 <= y <= 7 and mark[y - 2][x - 1] != ".":
            return mark[y - 2][x - 1]
        if y == 10:
            return "3"
        if side in ("front", "back") and y == 0 and 2 <= x <= 5:
            return "."
        return plate(side, x, y, width)

    def arm(side, x, y, width):
        if y in (4, 8):
            return "3"
        return "." if y > 9 or y == 5 else "4" if side == "right" and 1 <= x <= 2 and 1 <= y <= 2 else plate(side, x, y, width)

    def boot(side, x, y, width):
        return "3" if y == 6 else "4" if side == "front" and y == 8 and 1 <= x <= 2 else "s" if y == 11 else plate(side, x, y - 6, width)

    def belt(side, x, y, width):
        return "3" if y == 8 else "4" if side == "front" and y == 9 and 3 <= x <= 4 else "s" if x == width - 1 else "1"

    def leg(side, x, y, width):
        return "4" if side == "front" and y == 5 and 1 <= x <= 2 else "3" if y in (5, 9) else plate(side, x, y, width)

    outer.box(0, 0, 8, 8, 8, range(8), helmet, lambda x, y: "3" if x in (3, 4) else "2" if x < 3 else "1")
    outer.box(16, 16, 8, 12, 4, range(11), chest, lambda x, y: "2" if x in (0, 7) else "1")
    outer.box(40, 16, 4, 12, 4, range(10), arm, lambda x, y: "3" if y in (0, 3) else "2")
    outer.box(0, 16, 4, 12, 4, range(6, 12), boot)
    for x in range(4):  # soles
        for y in range(4):
            outer.dot(8 + x, 16 + y, "o")
    inner.box(16, 16, 8, 12, 4, range(8, 12), belt)
    inner.box(0, 16, 4, 12, 4, range(10), leg)
    return {"humanoid": outer.image, "humanoid_leggings": inner.image}
