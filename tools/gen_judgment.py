"""Paints the leaded glass of the floor on which the archbishop passes judgment: a square for each of his four colours, each with a sign of
its own so that nobody needs to tell the colours apart, and a white one for beams of light.   python3 tools/gen_judgment.py"""
import os
import random

from PIL import Image

SIZE = 32
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/main/resources/assets/delversrealm/textures/entity/monster/judgment_light.png")
LEAD = (38, 34, 48)
COLOURS = {"red": (226, 44, 40), "blue": (34, 104, 240), "violet": (158, 62, 236), "yellow": (255, 200, 40)}


def sign(colour, x, y):
    """How far from the lines of its sign a pixel is."""
    dx, dy = abs(x - 15.5), abs(y - 15.5)
    if colour == "red":  # a cross that lies
        return abs(dx - dy) / 1.4142 if max(dx, dy) < 10 else 9
    if colour == "blue":  # one that stands
        return min(dx, dy) if max(dx, dy) < 11 else 9
    if colour == "violet":  # a diamond
        return abs(dx + dy - 10) / 1.4142
    return abs((dx * dx + dy * dy) ** 0.5 - 8.5)  # a ring


def main():
    image = Image.new("RGBA", (SIZE * 5, SIZE), (255, 255, 255, 255))
    for i, (name, base) in enumerate(COLOURS.items()):
        dice = random.Random(i)
        panes = [[dice.uniform(0.82, 1.08) for _ in range(4)] for _ in range(4)]
        for x in range(SIZE):
            for y in range(SIZE):
                light = panes[x // 8][y // 8] * (1.0 + 0.10 * (1 - (x + y) / SIZE)) * dice.uniform(0.97, 1.03)
                away = sign(name, x, y)
                edge = min(x, y, SIZE - 1 - x, SIZE - 1 - y)
                if edge < 1:
                    c = LEAD
                elif away < 1.6:
                    c = tuple(min(255, int(v * 0.35 + 255 * 0.65)) for v in base)
                elif away < 2.8:
                    c = tuple(int(v * 0.45) for v in base)
                else:
                    c = tuple(min(255, int(v * light)) for v in base)
                image.putpixel((i * SIZE + x, y), (*c, 255))
    image.save(OUT)


if __name__ == "__main__":
    main()
