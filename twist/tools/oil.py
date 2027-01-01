"""oil.py <the picture> <resources of the game>: makes a block and a thin item out of a picture of a bottle: cuts it out of what is behind it, and builds it out of boxes along its outline.

The picture is not kept here. Needs cv2, numpy."""
import json, sys
from pathlib import Path
import cv2
import numpy as np

# its outline by hand, in points of the picture; grabCut finds the edge itself
ROUGH = [(127, 38), (215, 36), (217, 92), (222, 98), (262, 108), (280, 130), (279, 160), (262, 210), (266, 260), (290, 330), (304, 420), (309, 520), (302, 560), (285, 572), (160, 574), (50, 566), (32, 550), (33, 480), (42, 380), (62, 290), (74, 230), (68, 180), (62, 150), (72, 125), (100, 104), (128, 97)]
SIZE, ROWS = 512, 64


def cut(file):
    im = cv2.imread(file)
    rough = np.zeros(im.shape[:2], np.uint8)
    cv2.fillPoly(rough, [np.array(ROUGH)], 255)
    m = np.full(rough.shape, cv2.GC_BGD, np.uint8)
    m[cv2.dilate(rough, np.ones((17, 17))) > 0] = cv2.GC_PR_FGD
    m[cv2.erode(rough, np.ones((15, 15))) > 0] = cv2.GC_FGD
    cv2.grabCut(im, m, None, np.zeros((1, 65)), np.zeros((1, 65)), 8, cv2.GC_INIT_WITH_MASK)
    a = np.isin(m, (1, 3)).astype(np.uint8) * 255
    _, parts, sizes, _ = cv2.connectedComponentsWithStats(a)
    a = (parts == 1 + sizes[1:, 4].argmax()).astype(np.uint8) * 255
    big, a = cv2.resize(im, None, fx=4, fy=4, interpolation=cv2.INTER_LANCZOS4), cv2.resize(a, None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
    a = np.clip((cv2.GaussianBlur(a, (0, 0), 7).astype(float) - 150) * 6, 0, 255).astype(np.uint8)
    y, x = np.nonzero(a > 128)
    return np.dstack([big, a])[y.min():y.max() + 1, x.min():x.max() + 1]


def sheet(bottle):
    """As high as the sheet, in its middle; its own colours go on a little beyond its edge, so that nothing behind it is ever seen."""
    h, w = bottle.shape[:2]
    w = round(w * SIZE / h)
    small = cv2.resize(bottle, (w, SIZE), interpolation=cv2.INTER_AREA)
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    out[:, (SIZE - w) // 2:(SIZE - w) // 2 + w] = small
    inside = cv2.erode((out[..., 3] > 250).astype(np.uint8), np.ones((5, 5)))
    away = cv2.distanceTransform(1 - inside, cv2.DIST_L2, 5)
    far = cv2.dilate(inside, np.ones((41, 41)))
    full = cv2.inpaint(out[..., :3], ((1 - inside) * far).astype(np.uint8), 3, cv2.INPAINT_TELEA)
    return np.dstack([full, np.where(far > 0, 255, 0).astype(np.uint8)]), np.dstack([full, out[..., 3]])


def model(solid, deep):
    """Its picture in front and behind, and between them boxes from top to bottom along its outline. Without depth: one thin picture."""
    k, one, rows = SIZE // ROWS, 16 / SIZE, []
    for r in range(ROWS if deep else 0):
        x = np.nonzero(solid[r * k:(r + 1) * k].mean(0) > .5)[0]
        x0, x1 = round(x.min() / 4) * 4, round((x.max() + 1) / 4) * 4
        if rows and rows[-1][2:] == [x0, x1]:
            rows[-1][1] = r + 1
        else:
            rows.append([r, r + 1, x0, x1])
    back, front = 8 - deep / 2, 8 + deep / 2
    boxes = [{"from": [0, 0, back], "to": [16, 16, front], "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#thin"} for f in ("north", "south")}}]
    for top, low, x0, x1 in rows:
        x0, x1, v0, v1 = x0 * one + .1, x1 * one - .1, top * k * one, low * k * one
        side, steps = [x0, v0, x0 + .3, v1], "#oil" if top == 0 else "#steps"  # the steps lie in the light: darker, or one would see nothing but lines
        boxes.append({"from": [x0, 16 - v1, back + .4], "to": [x1, 16 - v0, front - .4], "faces": {f: {"uv": side, "texture": steps if f in ("up", "down") else "#oil"} for f in ("west", "east", "up", "down")}})
    return {"ambientocclusion": False, "textures": {"oil": "twist:block/baby_oil", "steps": "twist:block/baby_oil_steps", "thin": "twist:block/baby_oil_thin", "particle": "twist:block/baby_oil"}, "elements": [{"shade": False, **b} for b in boxes],
            "display": {"ground": {"translation": [0, 2, 0], "scale": [.62] * 3}, "gui": {"rotation": [0, 0, 0], "scale": [1] * 3},
                        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [.6] * 3},
                        "firstperson_righthand": {"rotation": [0, 20, 0], "translation": [0, 3, 0], "scale": [.6] * 3}}}


if __name__ == "__main__":
    picture, thin = sheet(cut(sys.argv[1]))
    home = Path(sys.argv[2]) / "assets/twist"
    write = lambda at, what: ((home / at).parent.mkdir(parents=True, exist_ok=True), (home / at).write_text(json.dumps(what)))
    (home / "textures/block").mkdir(parents=True, exist_ok=True)
    cv2.imwrite(str(home / "textures/block/baby_oil.png"), picture)
    cv2.imwrite(str(home / "textures/block/baby_oil_thin.png"), thin)
    cv2.imwrite(str(home / "textures/block/baby_oil_steps.png"), np.dstack([picture[..., :3] * .7, picture[..., 3]]).astype(np.uint8))
    write("models/block/baby_oil.json", model(thin[..., 3] > 128, 4.4))
    write("models/item/baby_oil.json", model(thin[..., 3] > 128, 0))
    for name, its in (("baby_oil", "block"), ("baby_oil_thin", "item")):
        write(f"blockstates/{name}.json", {"variants": {f"facing={f}": {"model": f"twist:{its}/baby_oil", "y": y} for f, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270))}})
    write("items/baby_oil.json", {"model": {"type": "minecraft:model", "model": "twist:item/baby_oil"}})
