"""Draws the skull for the faces. Its shape is the skull of Twemoji (https://github.com/twitter/twemoji, CC-BY 4.0), drawn anew."""
import sys
import numpy as np
from PIL import Image, ImageDraw

N, BIG = 512, 2048
S = BIG / 447
BONE, DARK = (204, 215, 221, 255), (43, 46, 51, 255)
# half of its width at each height
Y = [0, 2, 6, 12, 20, 60, 120, 165, 200, 260, 300, 330, 345, 352, 360, 366, 371]
W = [0, 30, 51, 73, 94, 148.5, 185.5, 196, 198.5, 196.5, 186.5, 166.5, 146.5, 131.5, 112, 85, 40]
image = Image.new('RGBA', (BIG, BIG), BONE[:3] + (0,))
d = ImageDraw.Draw(image)
y = np.linspace(0, 371, 800)
w = np.interp(y, Y, W)
d.polygon([((223.5 - a) * S, b * S) for a, b in zip(w, y)] + [((223.5 + a) * S, b * S) for a, b in zip(w[::-1], y[::-1])], fill=BONE)
for x in (99, 186, 273):
	d.rounded_rectangle([x * S, 300 * S, (x + 75) * S, 446 * S], 37 * S, fill=BONE)
def circle(x, y, r, r2=None):
	d.ellipse([(x - r) * S, (y - (r2 or r)) * S, (x + r) * S, (y + (r2 or r)) * S], fill=DARK)
circle(136, 173.5, 62)
circle(310.5, 173.5, 62)
circle(205, 304.5, 18)
circle(242, 304.5, 18)
circle(223.5, 292, 24, 18)
image.resize((N, N), Image.LANCZOS).save(sys.argv[1])
