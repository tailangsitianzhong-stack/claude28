"""The five who do not look: draws their skins from nothing. gen_eyecontact_skins.py [sheet.png]"""
import random, sys
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / 'eyecontact/src/main/resources/assets/eyecontact/textures/entity'
PARTS = {'head': (8, 8, 8, (0, 0), (32, 0)), 'body': (8, 12, 4, (16, 16), (16, 32)), 'rarm': (4, 12, 4, (40, 16), (40, 32)),
         'larm': (4, 12, 4, (32, 48), (48, 48)), 'rleg': (4, 12, 4, (0, 16), (0, 32)), 'lleg': (4, 12, 4, (16, 48), (0, 48))}


def faces(part, over):
    w, h, d, base, top = PARTS[part]
    u, v = top if over else base
    return {'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h),
            'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d)}


class Skin:
    """Every face as one looks at it. The front's left is their right hand; a top's last row is at the front."""

    def __init__(self, name):
        self.name, self.im, self.rnd = name, Image.new('RGBA', (64, 64)), random.Random(name)

    def put(self, part, face, x, y, c, over=False, plain=False):
        u, v, w, h = faces(part, over)[face]
        if 0 <= x < w and 0 <= y < h:
            c = c.lstrip('#')
            rgb = [int(c[i:i + 2], 16) for i in (0, 2, 4)]
            if not plain:
                lit = self.rnd.choice((0.93, 0.97, 1, 1, 1.03, 1.06))
                if face in ('right', 'left', 'front', 'back') and part != 'head':
                    lit *= 1.05 - 0.17 * y / h
                lit *= {'back': 0.96, 'bottom': 0.8, 'top': 1.05}.get(face, 1)
                rgb = [min(255, round(p * lit + (1 - lit) * 14)) for p in rgb]
            self.im.putpixel((u + x, v + y), (*rgb, 255))

    def fill(self, part, c, over=False, rows=None, only=None):
        for face, (_, _, w, h) in faces(part, over).items():
            if only and face not in only or rows and face == 'top' and rows[0] > 0 or rows and face == 'bottom' and rows[1] < PARTS[part][1]:
                continue
            for y in range(h):
                if face not in ('top', 'bottom') and rows and not rows[0] <= y < rows[1]:
                    continue
                for x in range(w):
                    self.put(part, face, x, y, c, over)

    def art(self, part, face, rows, key, x=0, y=0, over=False, plain=False):
        for j, row in enumerate(rows):
            for i, k in enumerate(row):
                if k in key:
                    self.put(part, face, x + i, y + j, key[k], over, plain)

    def both(self, kind, what, *a, **k):
        for side in 'rl':
            getattr(self, what)(side + kind, *a, **k)

    def save(self):
        self.im.save(OUT / f'{self.name}.png')
        return self.im


def phones():
    """Headphones, a purple hoodie, and not enough sleep."""
    s = Skin('phones')
    hair, dark, face, hood, deep = '#3a2a26', '#2a1d1c', '#e6b58c', '#7b4fc9', '#5a3699'
    s.fill('head', hair)
    s.art('head', 'front', ['hhhhhhhh', 'hdhhhdhh', 'hhfdhhfh', 'hfffffdf', 'fwiffiwf', 'fbbffbbf', 'fffmmfff', 'ffffffff'],
          {'h': hair, 'd': dark, 'f': face, 'w': '#ffffff', 'i': '#3f8f6b', 'b': '#c58f74', 'm': '#a8604f'})
    for f, front in (('right', 7), ('left', 0)):
        for y in range(3, 8):
            for x in range(8):
                near = abs(x - front)
                if near < 2 or near < 5 and y > 5:
                    s.put('head', f, x, y, face)
    # a tuft that will not lie down, the band over it, and what sits on the ears
    s.art('head', 'front', ['hh.hhh.h', 'h..h...h'], {'h': hair}, over=True)
    for y in range(8):
        for x in (0, 7):
            s.put('head', 'top', x, y, hair, True)
    for x in range(8):
        for y in (3, 4):
            s.put('head', 'top', x, y, '#e9eef5', True)
    for f in ('right', 'left'):
        s.art('head', f, ['...ww...', '...ww...', '..kkkk..', '.kccccs.', '.kcggcs.', '.kcggcs.', '..kkkk..'], {'w': '#e9eef5', 'k': '#23262e', 'c': '#25d5e8', 'g': '#c8fbff', 's': '#23262e'}, over=True)
    s.fill('body', hood)
    s.art('body', 'front', ['kffffffk', 'dkffffkd', '.dkkkkd.', '.w....w.', '.w....w.', '......w.', '........', '.dddddd.', 'dllllllD', 'dllllllD', '.llllll.', 'dddddddd'],
          {'k': deep, 'f': face, 'd': deep, 'D': deep, 'w': '#f3f1fa', 'l': '#8a5fd6'})
    s.art('body', 'back', ['.dddddd.', '.dhhhhd.', '.dhhhhd.', '..dhhd..', '...dd...'], {'d': deep, 'h': '#8a5fd6'}, over=True)
    s.art('body', 'back', ['dddddddd'], {'d': deep}, y=11)
    s.both('arm', 'fill', hood)
    s.both('arm', 'fill', '#f3f1fa', rows=(5, 6))
    s.both('arm', 'fill', deep, rows=(9, 10))
    s.both('arm', 'fill', face, rows=(10, 12))
    s.both('leg', 'fill', '#4a5468')
    s.both('leg', 'fill', '#3b4354', rows=(8, 9))
    s.both('leg', 'fill', '#f2f2f2', rows=(9, 12))
    s.both('leg', 'fill', '#25d5e8', rows=(10, 11), only=('left', 'right'))
    return s.save()


def frog():
    """Somebody in a frog, all in earnest."""
    s = Skin('frog')
    g, deep, pale, face = '#58b83c', '#3c8a2b', '#d6eba0', '#f3c9a5'
    s.fill('head', g)
    s.art('head', 'front', ['gggggggg', 'gggggggg', 'gggggggg', 'dddddddd', 'dwkffkwd', 'dpffffpd', 'dffmmffd', 'gddddddg'],
          {'g': g, 'd': deep, 'f': face, 'w': '#ffffff', 'k': '#4b3122', 'p': '#f09a8c', 'm': '#a2574a'})
    s.fill('head', g, over=True, rows=(0, 4), only=('front',))
    s.art('head', 'front', ['www..www', 'wkw..wkw', 'wkw..wkw', 'mmmmmmmm'], {'w': '#fbfbef', 'k': '#151515', 'm': '#2f6d22'}, over=True, plain=True)
    s.art('head', 'top', ['........', '........', '........', '..dd.dd.', '........', 'ggg..ggg', 'gGg..gGg', 'ggg..ggg'], {'g': '#6ed04d', 'G': '#8be36a', 'd': deep}, over=True)
    for f, r in (('right', ['....wwww', '....wkkw', '....wkkw', '....gggg']), ('left', ['wwww....', 'wkkw....', 'wkkw....', 'gggg....'])):
        s.art('head', f, r, {'g': '#2f6d22', 'w': '#fbfbef', 'k': '#151515'}, over=True, plain=True)
        s.art('head', f, ['.d...', '...d.'], {'d': deep}, 1, 4)
    s.art('head', 'back', ['..d...d.', '........', '....d...', '.d......'], {'d': deep}, y=1)
    s.fill('body', g)
    s.art('body', 'front', ['..pppp..', '.pppppp.'] + ['.pppppp.'] * 7 + ['..pppp..'], {'p': pale}, y=1)
    s.art('body', 'front', ['pqqqqp', '......', '......', 'pqqqqp'], {'p': pale, 'q': '#bcd684'}, 1, 4)
    s.art('body', 'back', ['.d....d.', '...d....', '......d.', '..d.....', '.....d..'], {'d': deep}, y=2)
    for kind, foot in (('arm', 10), ('leg', 10)):
        s.both(kind, 'fill', g)
        s.both(kind, 'fill', deep, rows=(foot - 1, foot))
        s.both(kind, 'fill', '#f2a23a', rows=(foot, 12))
        for side in 'rl':
            s.art(side + kind, 'front', ['o.o.'], {'o': '#c97a1f'}, y=11)
            for f in ('left', 'right', 'back'):
                s.art(side + kind, f, ['.d..', '...d'], {'d': deep}, y=3)
    return s.save()


def knight():
    """The best armour in the land."""
    s = Skin('knight')
    st, hi, lo, dk, blue, gold = '#a9b2bd', '#dfe5ec', '#747d8a', '#3a4049', '#2b59b8', '#f0c23c'
    s.fill('head', st)
    s.art('head', 'front', ['ssshhsss', 'sssHhsss', 'gggHhggg', 'kkkkkkkk', 'kwekkewk', 'lkkhhkkl', 'sslhhlss', 'slshhsls'],
          {'s': st, 'h': hi, 'H': hi, 'g': gold, 'k': '#15171b', 'w': '#ffffff', 'e': '#5fb7ff', 'l': lo}, plain=False)
    for f in ('right', 'left'):
        s.art('head', f, ['gggggggg'], {'g': gold}, y=2)
        s.art('head', f, ['kk......' if f == 'left' else '......kk'], {'k': '#15171b'}, y=4)
        s.art('head', f, ['........', '...ll...', '...ll...'], {'l': lo}, y=4)
        s.art('head', f, ['llllllll'], {'l': lo}, y=7)
    s.art('head', 'back', ['gggggggg'], {'g': gold}, y=2)
    s.art('head', 'back', ['llllllll'], {'l': lo}, y=7)
    for y in range(8):
        for x, c in ((3, '#d3262e'), (4, '#a81a24')):
            s.put('head', 'top', x, y, c, True)
            if y < 7:
                s.put('head', 'back', x, y, c, True)
    s.art('head', 'front', ['...ra...'], {'r': '#d3262e', 'a': '#a81a24'}, over=True)
    s.art('head', 'back', ['..r..r..'], {'r': '#d3262e'}, y=4, over=True)
    s.fill('body', dk)
    s.art('body', 'front', ['lshssshl', 'sbbbbbbs', 'sbbggbbs', 'sbbggbbs', 'sbggggbs', 'sbggggbs', 'lbbggbbl', 'lbbggbbl', 'GGGyyGGG', 'dbbbbbbd', 'lbbbbbbl', 'dgggGggd'],
          {'s': st, 'h': hi, 'l': lo, 'd': dk, 'b': blue, 'g': gold, 'G': '#6b4526', 'y': gold})
    s.art('body', 'back', ['lssssssl', 'sbbbbbbs', 'sbbbbbbs', 'sbbbbbbs', 'sbbbbbbs', 'lbbbbbbl', 'lbbbbbbl', 'lbbbbbbl', 'GGGGGGGG', 'dbbbbbbd', 'lbbbbbbl', 'dggggggd'],
          {'s': st, 'l': lo, 'd': dk, 'b': blue, 'g': gold, 'G': '#6b4526'})
    s.both('arm', 'fill', st)
    s.both('arm', 'fill', dk, rows=(5, 7))
    s.both('arm', 'fill', lo, rows=(11, 12))
    s.both('arm', 'fill', hi, over=True, rows=(0, 3))
    s.both('arm', 'fill', gold, over=True, rows=(3, 4))
    s.both('arm', 'fill', st, over=True, rows=(8, 10))
    s.both('leg', 'fill', st)
    s.both('leg', 'fill', dk, rows=(0, 2))
    s.both('leg', 'fill', hi, rows=(4, 6), only=('front',))
    s.both('leg', 'fill', dk, rows=(6, 7))
    s.both('leg', 'fill', lo, rows=(10, 12))
    return s.save()


def suit():
    """Nothing can shake him. Look at the glasses."""
    s = Skin('suit')
    hair, shine, face, black, edge = '#5a3a22', '#7d5532', '#d9a074', '#24262d', '#3a3d47'
    s.fill('head', hair)
    s.art('head', 'top', ['.s..s..s'] * 8, {'s': shine})
    s.art('head', 'front', ['hshhshhs', 'hhhhhhhh', 'hffffffh', 'ffffffff', 'fwiffiwf', 'ffnnnnff', 'ffmmmmff', 'ffffffff'],
          {'h': hair, 's': shine, 'f': face, 'w': '#ffffff', 'i': '#30241c', 'n': '#c98f65', 'm': '#96554a'})
    for f, front in (('right', 7), ('left', 0)):
        for y in range(2, 8):
            for x in range(8):
                near = abs(x - front)
                if near < 3 or near < 6 and y > 5:
                    s.put('head', f, x, y, face)
        s.put('head', f, 4 if f == 'right' else 3, 4, '#c98f65')
    s.fill('head', face, rows=(7, 8), only=('back',))
    s.art('head', 'front', ['kkkkkkkk', 'kbckkbck', '.kk..kk.'], {'k': '#0c0d10', 'b': '#0c0d10', 'c': '#566274'}, y=3, over=True, plain=True)
    s.art('head', 'right', ['...kkkkk'], {'k': '#0c0d10'}, y=3, over=True, plain=True)
    s.art('head', 'left', ['kkkkk...'], {'k': '#0c0d10'}, y=3, over=True, plain=True)
    # what they talk into
    s.art('head', 'left', ['w', 'w', 'w'], {'w': '#e8e8e8'}, 4, 5, over=True)
    s.fill('body', black)
    s.art('body', 'front', ['ewwrrwwe', 'eewrrwee', '.ewrrwe.', '.ewrrwe.', '..erre..', '..erre..', '...ee...', '...o....', '........', '.ee..ee.', '...o....'],
          {'w': '#f4f4f4', 'r': '#c8202c', 'e': edge, 'o': '#8d93a3'})
    s.art('body', 'front', ['ww'], {'w': '#f4f4f4'}, 5, 4)
    s.art('body', 'back', ['..wwww..'] + ['........'] * 7 + ['...e....'] * 4, {'w': '#f4f4f4', 'e': edge})
    s.both('arm', 'fill', black)
    s.both('arm', 'fill', '#f4f4f4', rows=(9, 10))
    s.both('arm', 'fill', face, rows=(10, 12))
    s.art('larm', 'left', ['gggg'], {'g': '#e8bd45'}, y=9)
    s.both('leg', 'fill', '#1e2026')
    s.both('leg', 'fill', '#0f1013', rows=(10, 12))
    s.both('leg', 'fill', '#4a4d57', rows=(10, 11), only=('front',))
    return s.save()


def hen():
    """In disguise, and has a second one with them."""
    s = Skin('hen')
    w, sh, red, beak = '#f4f2ea', '#d5d1c4', '#e0352b', '#f7b22c'
    s.fill('head', w)
    s.art('head', 'front', ['wwwwwwww'] * 7 + ['swswwsws'], {'w': w, 's': sh})
    s.art('head', 'front', ['...rr...', '........', '.e....e.', '.kooook.', '..oOOo..', '...rr...', '...rr...'], {'k': '#15120f', 'e': '#15120f', 'o': beak, 'O': '#d88b14', 'r': red}, over=True, plain=True)
    for y in range(8):
        for x in (3, 4):
            s.put('head', 'top', x, y, red if y % 3 else '#b8231c', True)
    s.art('head', 'back', ['...rr...', '...rr...', '...rr...'], {'r': red}, over=True)
    for f in ('right', 'left', 'back'):
        s.art('head', f, ['.s...s..', '........', '...s...s', '........', '.s...s..'], {'s': sh}, y=2)
    for f, r in (('right', ['......k.', '......k.', '.......o', '.......o']), ('left', ['.k......', '.k......', 'o.......', 'o.......'])):
        s.art('head', f, r, {'k': '#15120f', 'o': beak}, y=2, over=True, plain=True)
    s.fill('body', w)
    for f in ('front', 'back', 'left', 'right'):
        s.art('body', f, ['s..s..s.', '.ss.ss.s'] , {'s': sh}, y=3)
        s.art('body', f, ['.s..s..s', 's.ss.ss.'] , {'s': sh}, y=7)
        s.fill('body', sh, rows=(11, 12), only=(f,))
    s.art('body', 'front', ['..rrrr..', '...rr...'], {'r': red})
    s.art('body', 'back', ['..ssss..', '.wwwwww.', '..wwww..'], {'w': '#ffffff', 's': sh}, y=9, over=True)
    s.both('arm', 'fill', w)
    for side in 'rl':
        for f in ('front', 'back', 'left', 'right'):
            s.art(side + 'arm', f, ['s.s.', '....', '.s.s', '....', 's.s.', '....', '.s.s'], {'s': sh}, y=3)
            s.art(side + 'arm', f, ['wwww', 'w.w.'] if f in ('left', 'right') else ['.ww.'], {'w': '#ffffff'}, y=10, over=True)
    s.both('leg', 'fill', '#f09a22')
    s.both('leg', 'fill', w, rows=(0, 4))
    s.both('leg', 'fill', sh, rows=(4, 5))
    for y in (7, 9):
        s.both('leg', 'fill', '#d27f12', rows=(y, y + 1))
    s.both('leg', 'fill', '#f7b22c', rows=(10, 12))
    return s.save()


def sheet(pictures, to):
    """Front, right side and back of each, put together flat."""
    big = Image.new('RGBA', (len(pictures) * 44, 34), (110, 150, 110, 255))
    for n, im in enumerate(pictures):
        for k, (face, place) in enumerate((('front', dict(head=(4, 0), body=(4, 8), rarm=(0, 8), larm=(12, 8), rleg=(4, 20), lleg=(8, 20))),
                                           ('left', dict(head=(0, 0), body=(2, 8), larm=(2, 8), lleg=(2, 20))),
                                           ('back', dict(head=(4, 0), body=(4, 8), larm=(0, 8), rarm=(12, 8), lleg=(4, 20), rleg=(8, 20))))):
            for over in (False, True):
                for part, (x, y) in place.items():
                    u, v, w, h = faces(part, over)[face]
                    piece = im.crop((u, v, u + w, v + h))
                    big.alpha_composite(piece, (n * 44 + (1, 18, 27)[k] + x, 1 + y))
    big.resize((big.width * 9, big.height * 9), Image.NEAREST).save(to)


if __name__ == '__main__':
    pictures = [phones(), frog(), knight(), suit(), hen()]
    if len(sys.argv) > 1:
        sheet(pictures, sys.argv[1])
