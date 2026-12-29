#!/usr/bin/env python3
"""Sets the words of the cards in DejaVu Sans, each letter at its own place (letters.json: letter, left, right, top, bottom on 1280x720).

One picture is rows 280 to 480 of the card, twice as large; one more is as large as the card, for when it is seen small."""
import json
import pathlib
from PIL import Image, ImageDraw, ImageFont

HERE = pathlib.Path(__file__).parent
TO = HERE.parent / 'src/main/resources/assets/topfive/textures/card'
FONT = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 800)
FINE = 8


def letter(what):
    im = Image.new('L', (2400, 1400))
    ImageDraw.Draw(im).text((200, 100), what, font=FONT, fill=255)
    return im.crop(im.getbbox())


def save(alpha, name):
    im = Image.new('RGBA', alpha.size, (255, 255, 255, 0))
    im.putalpha(alpha)
    im.save(TO / f'{name}.png', optimize=True)
    (TO / f'{name}.png.mcmeta').write_text('{"texture": {"blur": true, "clamp": true}}\n')


for words, letters in json.loads((HERE / 'letters.json').read_text()):
    large = Image.new('L', (1280 * FINE, 200 * FINE))
    for what, x0, x1, y0, y1 in letters:
        w, h = round((x1 - x0) * FINE), round((y1 - y0) * FINE)
        one = letter(what).resize((w, h), Image.LANCZOS)
        large.paste(255, (round(x0 * FINE), round((y0 - 280) * FINE)), one)
    name = words.lower().replace(' ', '_')
    save(large.resize((2560, 400), Image.BOX), name)
    save(large.resize((1280, 200), Image.BOX), name + '_small')
    print(name)
