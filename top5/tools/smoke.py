#!/usr/bin/env python3
"""How thick the smoke of number 2 is, where and when: smoke.py <folder with the pictures of the video, from 0001.png>.

One line for each sixth picture from 918 on, 20 rows of 13 hexadecimal digits each."""
import pathlib
import sys
import numpy as np
from PIL import Image


def small(i):
    im = Image.open(f'{sys.argv[1]}/{i + 1:04d}.png').convert('RGB').crop((437, 0, 843, 720))
    return np.asarray(im.resize((13, 20), Image.BOX)).astype(float).mean(2)


clean = np.median([small(i) for i in range(1036, 1111, 5)], axis=0)
lines = []
for i in range(918, 1033, 6):
    thick = np.clip((small(i) - clean) / (246 - clean), 0, 1)
    thick[thick < 0.06] = 0
    lines.append(''.join('%x' % round(v * 15) for v in thick.flat))
(pathlib.Path(__file__).parent.parent / 'src/main/resources/assets/topfive/made/smoke.txt').write_text('\n'.join(lines) + '\n')
print(len(lines), lines[0][:26], lines[10][-26:])
