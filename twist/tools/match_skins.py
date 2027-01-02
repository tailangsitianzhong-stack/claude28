"""match_skins.py <skins> <demon.png> <folder>: the two of "one against one": the one in red, whose face gets dark in six steps and then is the demon's; the white one talks, is afraid, is pleased."""
import shutil, sys
from pathlib import Path
import cv2
import numpy as np

src, demon, out = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3])
out.mkdir(parents=True, exist_ok=True)
seven, friend = (cv2.imread(str(src / f'{n}.png'), -1) for n in ('seven', 'friend'))
cv2.imwrite(str(out / 'seven.png'), seven)
cv2.imwrite(str(out / 'friend.png'), friend)
shutil.copy(demon, out / 'oni.png')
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


def face(name, rows):
    im = friend.copy()
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            im[8 + y, 8 + x, :3] = {'.': 255, '#': 8, 'r': (40, 30, 150), 'b': (235, 200, 150)}[c]
    cv2.imwrite(str(out / f'{name}.png'), im)


# as it is: .....###  ###.....  ..#..#..  ..#..#..  ..#..#..  ........  ..####..  ..####..
face('friend_talk', ['.....###', '###.....', '..#..#..', '..#..#..', '..#..#..', '..####..', '..#rr#..', '..####..'])
face('friend_fear', ['..#..#..', '.#....#.', '........', '..#..#..', '..#..#..', '........', '..####..', '.######.'])
face('friend_smug', ['.....###', '###.....', '........', '..#..#..', '..#..#..', '......#.', '..####..', '........'])
