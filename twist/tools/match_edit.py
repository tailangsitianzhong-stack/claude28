"""match_edit.py <folder of the takes> <assets> <voice.wav> <out.mp4> [draft]: "one against one": cuts the takes, draws the gaze tracker, mixes the sounds of the game.

<assets>: the game's own assets (indexes, objects), only read for its sounds. No music: that is added later. With MORE=4 (as they were filmed) the pictures of the fast takes are averaged, four for each one of the film."""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import match

TAKES, ASSETS, VOICE, OUT = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4]
FPS, R, W, H = 60, 48000, 1080, 1920
DRAFT = len(sys.argv) > 5
# take, from, to, how dark the day has become at its start and at its end
CUTS = [("goal", 0, 2.35, 0, 0), ("gaze", 0, 3.3, 0, 0), ("dark", .08, 1.5, .0, .75), ("again", 0, 2.18, .55, .55), ("keep", .05, 1.62, .55, .55), ("oni", .28, 1.32, .75, 1), ("shot", .12, 1.1, .8, .8),
        ("back", .0, 1.68, .7, .7), ("just", 0, 1.4, .7, .7), ("run1", .2, .85, .8, .8), ("run2", .03, .9, .8, .8), ("run3", 0, 1.2, .8, .8), ("flee", 0, 1.38, .75, .75), ("meet", 0, 2.58, .8, 1)]
START = {}
TOTAL = 0
for c in CUTS:
    START[c[0]] = TOTAL
    TOTAL += round(c[2] * FPS) - round(c[1] * FPS)
# what is in a take, and when (see match.py)
KICK, NET, SHOT, PAST, BURST, RISE = 1.62, 1.86, .62, 1.08, 1.02, .68
STAMPS = {"shot": .6, "meet": 1.}  # the blow itself: two pictures in black and white, from the tick of the game on
RED, CYAN, GOLD, GREY = (255, 54, 68), (78, 230, 224), (255, 214, 51), (124, 135, 138)
MONO, BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf", "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
INTER = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"


@lru_cache(None)
def font(file, size):
    return ImageFont.truetype(file, size)


@lru_cache(None)
def written(words, size, edge):
    f = font(INTER, size)
    b = f.getbbox(words, stroke_width=edge)
    im = Image.new("RGBA", (b[2] - b[0] + 4, b[3] - b[1] + 4))
    ImageDraw.Draw(im).text((2 - b[0], 2 - b[1]), words, font=f, fill="white", stroke_width=edge, stroke_fill="black")
    return np.array(im).astype(np.float32)


def put(im, words, size, y, strong=1., edge=3, x=None):
    a = written(words, size, edge)
    h, w = a.shape[:2]
    x = (W - w) // 2 if x is None else x
    k = a[..., 3:] / 255 * strong
    im[y:y + h, x:x + w] = im[y:y + h, x:x + w] * (1 - k) + a[..., :3] * k


BLURRED = ("again", "keep", "oni", "shot", "just", "run1", "run2", "run3", "meet")
MANY = {d.name[2:]: len(list(d.glob("*.png"))) for d in TAKES.glob("f_*")}


def film(take, k):
    """Picture k of a take, rgb, as numbers."""
    n = match.MORE if take in BLURRED else 1
    f = [cv2.imread(str(TAKES / f"f_{take}" / f"{min(k * n + j, MANY[take] - 1):05d}.png")) for j in range(n)]
    if n == 1:
        return f[0][..., ::-1].astype(np.float32)
    f = np.stack(f).astype(np.float32) / 255
    return ((f ** 2.2).mean(0) ** (1 / 2.2) * 255)[..., ::-1]


CURVE = np.interp(np.arange(256), [0, 40, 110, 175, 215, 255], [0, 38, 121, 199, 234, 255]).astype(np.float32)
YY, XX = np.mgrid[0:H, 0:W].astype(np.float32)
RIM = np.clip(np.hypot((XX - W / 2) / (W * .95), (YY - H * .47) / (H * .66)), 0, 1.3)[..., None] ** 2.4


def graded(im, dark):
    im = CURVE[np.clip(im, 0, 255).astype(np.uint8)]
    grey = im.mean(2, keepdims=True)
    im = grey + (im - grey) * (1.08 + .05 * dark)
    if dark > 0:  # the sky goes first: what is blue loses its light, what is red keeps it
        blue = np.clip((im[..., 2:] - im[..., :1]) / 110, 0, 1)
        im = im * (1 - dark * (.26 + .34 * blue)) * (1 + dark * np.array([.1, -.05, -.06], np.float32))
        h, w = im.shape[:2]
        im = im * (1 - dark * .8 * RIM[:h, :w])
    return im


def sight(d, x, y, r, c, wide=4):
    """The sign of a gun sight."""
    d.ellipse((x - r, y - r, x + r, y + r), outline=c, width=wide)
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        d.line((x + a * r, y + b * r, x + a * r * .5, y + b * r * .5), fill=c, width=wide)


def corners(d, x0, y0, x1, y1, n, c, wide):
    for x, y, a, b in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        d.line((x, y, x + a * n, y), fill=c, width=wide)
        d.line((x, y, x, y + b * n), fill=c, width=wide)


@lru_cache(None)
def aims():
    k = match.gaze()
    step = k.rate // 60
    def on(p):
        return np.array([k.seen(i, p[i:i + 1], 1080, 980)[0, :2] for i in range(0, k.n, step)])
    return on(k.target)


def tracker(k):
    """The screen of the gaze tracker."""
    t = k / 60
    im = Image.new("RGB", (W, H), (7, 13, 15))
    main = graded(film("gaze", k), 0)
    fall = np.clip(np.minimum(np.arange(980), 979 - np.arange(980)) / 60, 0, 1)[:, None, None]
    im.paste(Image.fromarray(np.clip(main * (.25 + .75 * fall), 0, 255).astype(np.uint8)), (0, 230))
    d = ImageDraw.Draw(im)
    small, big, name, stat = font(MONO, 30), font(BOLD, 54), font(BOLD, 44), font(BOLD, 36)
    state = "track" if t < .56 else "lock" if t < 1.28 else "away" if t < 1.94 else "lock"
    locks = 0 if t < .56 else 1 if t < 1.94 else 2
    c = dict(track=GOLD, lock=RED, away=CYAN)[state]
    top = dict(track=("SCANNING", CYAN), lock=("TARGET LOCKED" if locks == 1 else "DOUBLE LOCK", RED), away=("SCANNING", CYAN))[state]
    d.text((45, 46), "GAZE TRACKER", font=small, fill=GREY)
    d.text((W - 45, 46), "PARODY EDIT", font=small, fill=GREY, anchor="ra")
    sight(d, 82, 150, 34, top[1], 5)
    d.text((144, 150), top[0], font=big, fill=top[1], anchor="lm")
    d.text((W - 45, 150), "00:%05.2f" % t, font=font(MONO, 48), fill=(232, 238, 238), anchor="rm")
    corners(d, 43, 256, W - 43, 1184, 32, (135, 146, 148), 4)
    x, y = aims()[min(k, len(aims()) - 1)] + [0, 230]
    since = t - (0 if t < .56 else .56 if t < 1.28 else 1.28 if t < 1.94 else 1.94)
    if y < 1180:
        sight(d, x, y, 24, c, 4)
        if state == "lock":
            r = 42 + 60 * max(0, 1 - since / .1)
            corners(d, x - r, y - r, x + r, y + r, 20, c, 5)
    for x0, file, words, col, text in ((45, "gaze_it", "SEVEN", CYAN, "LOOKING AWAY"), (549, "gaze_he", "ME", c, dict(track="TRACKING", lock="TARGET LOCKED", away="LOOKING AWAY")[state])):
        x1 = x0 + 486
        d.text((x0 + 4, 1268), words, font=name, fill=(238, 242, 242), anchor="lm")
        d.text((x1 - 8, 1271), "LOCKS %02d" % (locks if file == "gaze_he" else 0), font=small, fill=col, anchor="rm")
        face = Image.fromarray(np.clip(graded(film(file, k), 0), 0, 255).astype(np.uint8)).resize((486, 364), Image.LANCZOS)
        im.paste(face, (x0, 1333))
        corners(d, x0, 1333, x1, 1697, 40, col, 8)
        full = text == "TARGET LOCKED"
        if full:
            d.rectangle((x0, 1703, x1, 1777), fill=RED)
        d.text((x0 + 20, 1740), text, font=stat, fill=(255, 255, 255) if full else col, anchor="lm")
        sight(d, x1 - 40, 1740, 20, (255, 255, 255) if full else col, 4)
    d.rectangle((43, 1815, W - 43, 1821), fill=(44, 52, 54))
    d.rectangle((43, 1815, 43 + (W - 86) * (k + 1) / 198, 1821), fill=RED)
    d.text((45, 1846), "SIMULATED GAZE", font=small, fill=GREY)
    d.text((W - 45, 1846), "FRAME %03d / 198" % (k + 1), font=small, fill=GREY, anchor="ra")
    return np.array(im).astype(np.float32)


def picture(n):
    for take, a, b, d0, d1 in CUTS:
        long = round(b * FPS) - round(a * FPS)
        if n < long:
            break
        n -= long
    k = round(a * FPS) + n
    t = k / FPS
    if take == "gaze":
        im = tracker(k)
    else:
        d = d0 + (d1 - d0) * np.clip(n / long * 1.25, 0, 1)
        im = film(take, k)
        if im.shape[0] != H:
            im = cv2.resize(im, (W, H), interpolation=cv2.INTER_CUBIC)
        if take == "oni":
            d = .75 if t < RISE - .02 else 1
        im = graded(im, d)
        if take == "oni" and RISE - .02 <= t < RISE + .05:
            im = im * .25
        if take in STAMPS and 0 <= k - round(STAMPS[take] * FPS) < 2:
            first = k == round(STAMPS[take] * FPS)
            g = cv2.GaussianBlur(im.mean(2), (0, 0), 2)
            g = np.clip((g - np.median(g)) * 6 + 128, 0, 255)
            im = np.repeat((g if first else 255 - g)[..., None], 3, 2)
    if take == "just":
        for when, until, words in ((.3, .68, "bro"), (.68, 1.0, "it's just"), (1.0, 1.1, "foot\u2014")):
            if when <= t < until:
                put(im, words, 76, 1330, edge=7)
    put(im, "@Minefoot", 40, 1120 if take == "gaze" else round(H * .8), .8)
    return np.clip(im, 0, 255).astype(np.uint8)


# ---- what is heard

@lru_cache(None)
def game(name):
    h = json.loads(sorted((ASSETS / "indexes").glob("*.json"))[-1].read_text())["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / h[:2] / h), "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2)


class Mix:
    def __init__(self):
        self.x = np.zeros((round(TOTAL / FPS * R) + R, 2), np.float32)
        self.rng = np.random.default_rng(1)

    def add(self, s, a, loud, side=0.):
        i = round(s * R)
        if i < 0:
            a, i = a[-i:], 0
        a = a[:len(self.x) - i]
        self.x[i:i + len(a)] += a * loud * np.array([1 - .6 * max(0, side), 1 + .6 * min(0, side)], np.float32)

    def play(self, take, t, name, loud=1., pitch=1., side=0., lasts=None, rises=0., falls=.05):
        """A sound of the game at a moment of a take; where the take is cut it goes on."""
        a = game(name)
        m = int(len(a) / pitch)
        a = np.stack([np.interp(np.arange(m) * pitch, np.arange(len(a)), a[:, c]) for c in (0, 1)], 1).astype(np.float32)
        if lasts:
            n = round(lasts * R)
            a = np.tile(a, (n // len(a) + 1, 1))[:n]
            f = round(falls * R)
            a[-f:] *= np.linspace(1, 0, f)[:, None]
        if rises:
            f = min(len(a), round(rises * R))
            a[:f] *= np.linspace(0, 1, f)[:, None] ** 1.5
        cut = next(c for c in CUTS if c[0] == take)
        self.add(START[take] / FPS + t - cut[1], a, loud * LEVEL.get(take, .62), side)

    def any(self, take, t, name, many, loud=1., pitch=1., side=0.):
        self.play(take, t, name + str(self.rng.integers(1, many + 1)), loud * self.rng.uniform(.85, 1.1), pitch * self.rng.uniform(.94, 1.06), side)

    def kick(self, take, t, strong=1.):
        self.play(take, t, "note/bd", .9 * strong, 1.25)
        self.any(take, t, "entity/player/attack/strong", 6, .8 * strong, 1.1)
        self.any(take, t, "dig/cloth", 4, .8 * strong, .8)

    def steps(self, take, mover, rate, loud=.5, pitch=1.):
        for s in "rl":
            y = mover.foot(s)[:, 1] - mover.c["y"]
            last = -1
            for i in np.nonzero((y[1:] < .1) & (y[:-1] >= .1))[0]:
                if i / rate - last > .1:
                    self.any(take, i / rate, "step/grass", 6, loud, pitch)
                    last = i / rate


LEVEL = {"goal": 2.1, "gaze": 2.3, "dark": .8, "again": .9, "keep": .75, "back": .5}  # the quiet ones are to be heard as well
NOT_HEARD = ("music", "ui.", "toast", "step", "ambient.cave")


def heard(mix, take):
    """What the game itself has played there: the animals, the blocks."""
    cut = next(c for c in CUTS if c[0] == take)
    many = match.MORE if take in BLURRED else 1
    last = {}
    for line in (TAKES / f"f_{take}" / "notes.tsv").read_text().splitlines():
        w = line.split("\t")
        if w[1] != "sound" or any(n in w[2] for n in NOT_HEARD) or float(w[4]) < .01:
            continue
        t = int(w[0]) / (FPS * many)
        if t <= 0 or not cut[1] <= t < cut[2] or t - last.get(w[2], -1) < .03:
            continue
        last[w[2]] = t
        try:
            mix.play(take, t, w[3].split(":")[1], float(w[4]) * .75, float(w[5]), float(w[6]))
        except KeyError:
            print("not there:", w[3])


def sound(wav):
    m = Mix()
    movers = {n: [x[0] for x in match.TAKES["f_" + n]().shown] for n in ("goal", "again", "keep", "flee")}
    rates = {n: match.TAKES["f_" + n]().rate for n in movers}
    for n in movers:
        m.steps(n, movers[n][0], rates[n], .9 if n == "flee" else .55)
        if n != "flee":
            m.steps(n, movers[n][1], rates[n], .35, .95)
    for t in (.08, .36, .98, 1.14, 1.3):  # the ball at his foot
        m.any("goal", t, "dig/cloth", 4, .4, 1.1)
    for j in range(4):
        m.any("goal", .95 + .07 * j, "dig/grass", 4, .5 - .08 * j, 1.1, .3)
    m.any("goal", 1.16, "damage/hit", 3, .35, .9, .4)
    m.kick("goal", KICK)
    m.any("goal", NET, "dig/cloth", 4, 1., .6)
    m.any("goal", NET + .01, "item/bundle/drop_contents", 3, 1., .8)
    m.any("goal", 2.24, "dig/cloth", 4, .35, .8)

    for t, c in ((0, 1.), (.56, 1.5), (1.94, 1.5)):
        m.play("gaze", t, "note/bit", .45, c)
        if c > 1:
            m.play("gaze", t + .08, "note/bit", .45, c * 1.34)
    for t in (.14, .28, .42):
        m.play("gaze", t, "note/hat", .35, 1.6)
    for a, b, p in ((0, .56, 1.5), (.56, 1.28, 2.1), (1.94, 3.3, 2.1)):
        m.play("gaze", a, "block/beacon/ambient", .5, p, lasts=b - a, rises=.03)
    m.play("gaze", .56, "mob/guardian/curse", .18, 1.9, lasts=.7)
    m.play("gaze", 1.28, "block/beacon/deactivate", .5, 1.7, lasts=.6)
    m.play("gaze", 1.28, "block/beacon/ambient", .4, 1.2, lasts=.66, rises=.05)
    for t in np.arange(2.45, 3.2, .22):
        m.any("gaze", t, "dig/cloth", 4, .13, 1.5)

    m.play("dark", .45, "block/beacon/deactivate", 1., .55)
    for t in (.3, 1.0):
        m.play("dark", t, "mob/warden/heartbeat_1", 1.2, .9)
    m.play("dark", .9, "ambient/nether/soulsand_valley/wind2", .6, .8, lasts=1.2, rises=.5)

    spots = (.0, .14, .3, .44, .66, 1.06, 1.5, 1.7)
    for j, t in enumerate(spots[1:]):
        m.any("again", t, "entity/player/attack/sweep", 7, .8, 1.35, (-1) ** j * .5)
        m.any("again", t + .05, "dig/grass", 4, .6, .8, (-1) ** j * .5)
        m.any("again", t, "mob/phantom/flap", 6, .8, 1.5, (-1) ** j * .5)
    for t in (.3, .95, 1.3, 1.44, 1.56):
        m.any("again", t, "dig/cloth", 4, .45, 1.1)
    m.any("again", 1.72, "dig/grass", 4, .8, .7)
    m.kick("again", 1.95, .7)

    m.play("keep", .1, "mob/warden/heartbeat_2", 1.1, .9)
    m.play("keep", .62, "mob/warden/heartbeat_2", 1.1, .95)
    m.any("keep", .5, "entity/player/attack/sweep", 7, .6, .8)
    m.play("keep", .9, "damage/fallbig", .7, .9)
    m.any("keep", .92, "dig/grass", 4, .9, .8)
    m.play("keep", 1.02, "note/iron_xylophone", .3, .75)
    m.any("keep", 1.02, "dig/cloth", 4, .6, 1.1)
    m.any("keep", 1.5, "item/bundle/insert", 3, .9, .8)

    m.play("oni", .3, "mob/warden/heartbeat_3", 1.5, .8)
    m.play("oni", .28, "mob/warden/sonic_charge1", .5, .8, lasts=.4, rises=.1)
    m.play("oni", RISE - .02, "item/mace/smash_ground_heavy", 1., .8)
    m.play("oni", RISE - .01, "mob/enderdragon/growl2", .55, .8, lasts=1.15, falls=.4)
    m.play("oni", 1.1, "mob/warden/heartbeat_3", 1.2, .8)

    m.play("shot", .14, "ambient/nether/soulsand_valley/wind1", .7, 1., lasts=.5, rises=.1, falls=.02)
    for name, loud, p in (("mob/warden/sonic_boom1", 1.1, 1.), ("random/explode1", .9, 1.1), ("item/trident/thunder1", .5, 1.3), ("note/bd", 1.2, .8), ("entity/wind_charge/wind_burst1", .8, .9)):
        m.play("shot", SHOT, name, loud, p)
    m.play("shot", SHOT + .13, "random/explode3", .8, .7)
    for t in (.1, .25, .38, .9, 1.02):
        m.any("back", t, "dig/stone", 4, .35, .7, -.3)
    m.play("back", .2, "fire/fire", .4, 1., -.2, lasts=1.5, rises=.4, falls=.1)
    m.any("back", .55, "step/grass", 6, .5)
    m.any("back", .8, "step/grass", 6, .5)
    m.play("back", 1.18, "mob/warden/heartbeat_1", 1.1, 1.)

    v = np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", VOICE, "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32).reshape(-1, 2).copy()
    v = v[:round(.79 * R)]
    v[-240:] *= np.linspace(1, 0, 240)[:, None]
    m.add(START["just"] / FPS + PAST - .78, v, 1.15)
    for name, loud, p in (("mob/warden/sonic_boom3", 1.1, 1.1), ("item/trident/thunder2", .6, 1.2), ("random/explode2", .8, 1.2), ("entity/wind_charge/wind_burst2", 1., .9)):
        m.play("just", PAST, name, loud, p)
    m.play("just", PAST - .05, "item/elytra/elytra_loop", .7, 1.5, lasts=.45, falls=.35)

    for take, hits in (("run1", (.26, .36, .43, .5, .57, .62)), ("run2", (.15, .26, .36, .47, .57, .68, .79)), ("run3", (.05, .1, .2, .25, .35, .4, .48, .53, .64, .7, .78, .84, .94, .99, 1.08, 1.14))):
        cut = next(c for c in CUTS if c[0] == take)
        m.play(take, cut[1], "item/elytra/elytra_loop", .6, 1.5, lasts=cut[2] - cut[1], rises=.02)
        for j, t in enumerate(hits):
            m.any(take, t, "entity/player/attack/strong", 6, .6, .9, (-1) ** j * .3)
            m.any(take, t, "mob/slime/attack", 2, .6, .75, (-1) ** j * .3)
    m.play("run1", .62, "mob/warden/sonic_boom2", .9, 1.3)
    m.play("run2", .05, "entity/wind_charge/wind_burst3", .9, 1.)
    for t in (0, .32, .6, .9):
        m.play("run3", t, "mob/warden/sonic_boom4", .45, 1.5)
    for n in ("shot", "back", "run1", "run2", "run3", "meet"):
        heard(m, n)

    m.play("flee", 0, "ambient/nether/soulsand_valley/wind3", .5, 1., lasts=1.5, rises=.2)
    for t in (.1, .55, 1.0):
        m.play("flee", t, "mob/warden/heartbeat_4", .9, 1.15)
    m.any("meet", .04, "entity/player/attack/sweep", 7, .5, .7)
    for j in range(3):
        m.any("meet", .05 + .07 * j, "dig/grass", 4, .9 - .2 * j, .8)
    for t in (.38, .72):
        m.play("meet", t, "mob/warden/heartbeat_4", 1.2, 1.)
    for name, loud, p in (("item/mace/smash_ground_heavy", 1.1, .9), ("random/explode4", .8, 1.), ("mob/warden/sonic_boom1", .7, .9), ("note/bd", 1.3, .8)):
        m.play("meet", BURST, name, loud, p)
    for j in range(4):
        m.any("meet", BURST + .03 * j, "mob/slime/attack", 2, 1., .55 + .1 * j)
        m.any("meet", BURST + .05 + .04 * j, "mob/slime/big", 4, .8, .6)
    for t, loud in ((.5, .6), (.58, .7), (.66, .5), (.74, .5), (.85, .4), (.98, .35), (1.1, .25)):
        m.any("meet", BURST + t, "mob/slime/small", 5, loud, .6, m.rng.uniform(-.5, .5))
    m.play("meet", 2.0, "mob/warden/heartbeat_3", 1.2, .8)

    x = m.x[:round(TOTAL / FPS * R)]
    a = round(.04 * R)
    x[-a:] *= np.linspace(1, 0, a)[:, None]
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "acompressor=threshold=-16dB:ratio=2.5:attack=3:release=90:makeup=2.2,alimiter=limit=.78:attack=2:release=80:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=x.tobytes(), check=True)


def small(n):
    return cv2.resize(picture(n), (270, 480), interpolation=cv2.INTER_AREA).tobytes()


def full(n):
    return picture(n).tobytes()


if __name__ == "__main__":
    print(" ".join("%s %.2f" % (k, v / FPS) for k, v in START.items()), "end %.2f" % (TOTAL / FPS))
    print(MANY)
    wav = OUT + ".wav"
    sound(wav)
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "270x480" if DRAFT else f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", wav, "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "256k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(small if DRAFT else full, range(TOTAL), 4):
            out.stdin.write(b)
    out.stdin.close()
    assert out.wait() == 0
    Path(wav).unlink()
