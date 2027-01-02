"""match_skins.py <skins> <demon.png> <face.jpg> <folder> [pictures for the end]: the two of "one against one": the white one, whose face never changes, and the one in red, whose face gets dark in six steps until a picture is pasted over it (mask0.png, mask1.png, ... in several sizes; the white round it is cut away). The picture is not kept here."""
import sys
from pathlib import Path
import cv2
import numpy as np
from pitch import SIZES

src, demon, out = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[4])
out.mkdir(parents=True, exist_ok=True)
seven, friend = (cv2.imread(str(src / f'{n}.png'), -1) for n in ('seven', 'friend'))
cv2.imwrite(str(out / 'seven.png'), seven)
cv2.imwrite(str(out / 'friend.png'), friend)
oni = cv2.imread(demon, -1)
last = oni.copy()  # its skin without its face: nothing is to be seen but the dark
rows = [(8, 8, 30), (8, 8, 30), (8, 8, 32), (9, 9, 34), (9, 10, 40), (12, 13, 56), (16, 19, 82), (20, 26, 104)]
for x0 in (8, 40):
    for y, c in enumerate(rows):
        m = last[8 + y, x0:x0 + 8, 3] > 0
        last[8 + y, x0:x0 + 8, :3][m] = c
for i in range(1, 7):  # from the hair down
    im, part = seven.astype(float).copy(), i / 6
    for y in range(16):
        down = y - 8 if y >= 8 else 0
        k = np.clip(part * 2.1 - down / 7 * 1.1, 0, 1)
        im[y, :, :3] = im[y, :, :3] * (1 - k) + last[y, :, :3] * k
    cv2.imwrite(str(out / f'dark{i}.png'), im.round().astype(np.uint8))

im = cv2.imread(sys.argv[3])
big = cv2.resize(im, None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
around = np.zeros((big.shape[0] + 2, big.shape[1] + 2), np.uint8)
for x, y in ((0, 0), (big.shape[1] - 1, 0), (0, big.shape[0] - 1), (big.shape[1] - 1, big.shape[0] - 1)):
    cv2.floodFill(big, around, (x, y), 0, (60,) * 3, (60,) * 3, 4 | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE | 255 << 8)
a = cv2.erode(255 - around[1:-1, 1:-1], np.ones((3, 3), np.uint8))
a = cv2.GaussianBlur(a, (0, 0), 1.5)
y, x = np.nonzero(a > 128)
face = np.dstack([big, a])[y.min():y.max() + 1, x.min():x.max() + 1]
print('mask: %.3f as wide as high' % (face.shape[1] / face.shape[0]))
for i, size in enumerate(SIZES):
    cv2.imwrite(str(out / f'mask{i}.png'), cv2.resize(face, (size, size), interpolation=cv2.INTER_AREA))

for i, file in enumerate(sys.argv[5:]):  # the ones round about at the end: only the face, in the middle of a square
    im = cv2.resize(cv2.imread(file), None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
    h, w = im.shape[:2]
    around = np.zeros((h + 2, w + 2), np.uint8)
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv2.floodFill(im, around, (x, y), 0, (45,) * 3, (45,) * 3, 4 | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE | 255 << 8)
    a = 255 - around[1:-1, 1:-1]
    a = cv2.morphologyEx(a, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (41, 41)))
    for _ in range(2):  # only the largest thing, not what is scribbled beside it; then what sticks out of it is taken off
        big = max(cv2.findContours(a, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)[0], key=cv2.contourArea)
        a = cv2.drawContours(np.zeros_like(a), [big], -1, 255, -1)
        a = cv2.morphologyEx(a, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (45, 45)))
    a = cv2.erode(a, np.ones((7, 7), np.uint8))
    x, y, w, h = cv2.boundingRect(a)
    im[a == 0] = 0
    a = cv2.GaussianBlur(a, (0, 0), 1.5)
    side = max(w, h) + 8
    square = np.zeros((side, side, 4), np.uint8)
    square[(side - h) // 2:(side - h) // 2 + h, (side - w) // 2:(side - w) // 2 + w] = np.dstack([im, a])[y:y + h, x:x + w]
    cv2.imwrite(str(out / f'end{i}.png'), cv2.resize(square, (480, 480), interpolation=cv2.INTER_AREA))
