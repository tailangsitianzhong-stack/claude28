"""match_edit.py <folder of the takes> <assets> <voice.wav> <out.mp4> [draft]: "one against one": cuts the takes, mixes the sounds of the game.

<assets>: the game's own assets (indexes, objects), only read for its sounds. Music only if there is a MUSIC=<wav>: its beginning at the beginning, and its last line before the drop and the drop, with the light, at the end. With MORE=4 (as they were filmed) the pictures of the fast takes are averaged, four for each one of the film."""
import json, os, subprocess, sys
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
CUTS = [("goal", 0, 2.35, 0, 0), ("dark", .38, 1.5, .0, .75), ("again", 0, 2.18, .55, .55), ("keep", .05, 1.62, .55, .55), ("oni", .28, 1.32, .75, 1), ("shot", .12, 1.1, .8, .8),
        ("back", .0, 1.68, .7, .7), ("just", 0, 1.4, .7, .7), ("run1", 0, .74, .8, .8), ("run2", .08, 1.7, .8, .8), ("run3", 0, 1.1, .8, .8), ("flee", 0, 1.38, .75, .75), ("meet", 0, 2.58, .8, 1), ("shake", 0, 2.7, .8, .8), ("both", 0, 3.32, .5, .5)]
START = {}
TOTAL = 0
for c in CUTS:
    START[c[0]] = TOTAL
    TOTAL += round(c[2] * FPS) - round(c[1] * FPS)
# what is in a take, and when (see match.py)
KICK, NET, SHOT, PAST, BURST, RISE, CLASP, TURN = 1.62, 1.86, .62, 1.08, 1.02, .68, 1.52, 2.7
STAMPS = {"shot": .6, "meet": 1.}  # the blow itself: two pictures in black and white, from the tick of the game on
# "meet" is only seen in between, again and again, and what then comes at the end is "shake": before which picture of the film; and which pictures of "meet" it is
FLASHES = [round(t * FPS) for t in (0, 6.05, 10.25, 15.77)]
FLASH = range(START["meet"] + 56, START["meet"] + 80)
END = START["meet"]
ALL = [m for n in [*range(END), *range(START["shake"], TOTAL)] for m in ([*FLASH] if n in FLASHES else []) + [n]]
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


# the pictures for the end (match_skins.py), where nobody is: which, its middle, how large, how far tilted
ROUND = ((0, 200, 300, 390, 11), (1, 868, 330, 380, -12), (2, 540, 225, 265, 4), (1, 215, 1690, 290, 12), (0, 865, 1690, 290, -10))
DARKER = .87  # so long it gets dark and bends; then light, all at once, and it trembles until 3.83: as measured


def trembling(s):
    """How far the picture is moved, in its 576ths; s: since it began to get dark."""
    left = np.clip(1 - (s - 1.03) / 2.8, 0, 1)
    return 10 * left * np.cos(2 * np.pi * 6.2 * (s - 1.03)), np.interp(s, [.87, .9, .935, .967, 1., 1.03], [-60, -62, -40, 4, 27, 43]) if s < 1.03 else 43 * left * np.cos(2 * np.pi * 4 * (s - 1.03))


def bent(im, s):
    """It comes nearer, bulges, leans and goes out."""
    out = 0
    for e in np.linspace(0, .5 / 30, 3 if s > .27 else 1):
        a = s + e
        p = np.clip((a - .25) / .6, 0, 1) ** 1.4
        near = 1 + .05 * min(1, a / .23)
        u, v = (XX - W / 2) / W, (YY - H / 2) / W
        c, q = np.cos(np.radians(4 * p)), np.sin(np.radians(4 * p))
        u, v = u * c - v * q, u * q + v * c
        far = (1 + p * (.1 + .42 * (u * u + .45 * v * v))) / near
        drift = min(1, a / .23)
        to = [((w * far - much * drift) * W + half).astype(np.float32) for w, much, half in ((u, .03, W / 2), (v, .035, H / 2))]
        out = out + cv2.remap(im.astype(np.float32), *to, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101) / (3 if s > .27 else 1)
    return out * np.interp(s, [.25, .85], [1, .07])


def shaken(im, s):
    out = 0
    for e in np.linspace(-.5, .5, 7) / 60:
        x, y = trembling(s + e)
        k = 1.03
        out = out + cv2.warpAffine(im.astype(np.float32), np.float32([[k, 0, W / 2 * (1 - k) + x * W / 576], [0, k, H / 2 * (1 - k) + y * W / 576]]), (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101) / 7
    return out * (1 + .75 * np.exp(-max(0, s - DARKER) / .07))


@lru_cache(None)
def face(i, size, tilt):
    a = cv2.cvtColor(cv2.imread(os.path.join(os.environ["TWIST_CHART"], f"end{i}.png"), -1), cv2.COLOR_BGRA2RGBA).astype(np.float32)
    a[..., :3] *= a[..., 3:] / 255
    n = a.shape[0]
    a = cv2.warpAffine(a, cv2.getRotationMatrix2D((n / 2, n / 2), tilt, .88), (n, n), flags=cv2.INTER_CUBIC)
    return np.clip(cv2.resize(a, (round(size / .88) // 2 * 2,) * 2, interpolation=cv2.INTER_AREA), 0, 255)


BLURRED = ("again", "keep", "oni", "shot", "just", "run1", "run2", "run3", "meet", "shake")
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


def picture(n):
    for take, a, b, d0, d1 in CUTS:
        long = round(b * FPS) - round(a * FPS)
        if n < long:
            break
        n -= long
    k = round(a * FPS) + n
    t = k / FPS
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
    if take == "shake" and t > TURN - DARKER:
        im = bent(im, t - TURN + DARKER)
    if take == "both":
        for i, x, y, size, tilt in ROUND:
            a = face(i, size, tilt)
            h = len(a) // 2
            y0, x0 = max(0, h - y), max(0, h - x)
            part = im[y - h + y0:y + h, x - h + x0:x + h]
            a = a[y0:, x0:][:part.shape[0], :part.shape[1]]
            part[:] = part * (1 - a[..., 3:] / 255) + a[..., :3]
        im = shaken(im, t + DARKER)
    put(im, "@Minefoot", 40, round(H * .8), .8)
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


LEVEL = {"goal": 2.1, "dark": .8, "again": .9, "keep": .75, "back": .5}  # the quiet ones are to be heard as well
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

    for take in ("run1", "run2", "run3"):  # nobody is seen: the animals and the air tell it
        hits = sorted({t / 20 for t, what in match.TAKES["f_" + take]().orders if what.startswith("!hit") and t >= 0})
        for j, t in enumerate(hits):
            m.any(take, t, "entity/player/attack/strong", 6, .8, .9, (-1) ** j * .3)
            m.any(take, t, "mob/slime/attack", 2, .8, .75, (-1) ** j * .3)
    for take, t, loud, p in (("run1", .3, 1., 1.3), ("run2", .28, .9, 1.2), ("run2", .82, .9, 1.3), ("run3", .05, .6, 1.4), ("run3", .35, .6, 1.5), ("run3", .62, .7, 1.2)):
        m.any(take, t, "mob/warden/sonic_boom", 4, loud, p)
        m.any(take, t, "entity/wind_charge/wind_burst", 3, loud, .9)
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
    parts, last, soft = [], 0, round(.004 * R)
    for n in FLASHES + [END]:
        parts.append(x[last:n * R // FPS].copy())
        if n < END:
            parts.append(x[FLASH.start * R // FPS:FLASH.stop * R // FPS].copy())
        last = n * R // FPS
    m = Mix()  # the end
    m.any("shake", .04, "entity/player/attack/sweep", 7, .5, .7)
    for j in range(3):
        m.any("shake", .05 + .07 * j, "dig/grass", 4, .9 - .2 * j, .8)
    for t in (.38, .72, 1.1):
        m.play("shake", t, "mob/warden/heartbeat_4", 1.2, 1.)
    m.any("shake", 1.0, "entity/player/attack/sweep", 7, .6, 1.1)
    m.any("shake", 1.06, "step/grass", 6, .6)
    m.any("shake", CLASP, "dig/cloth", 4, 1.1, .8)
    m.any("shake", CLASP, "entity/player/attack/strong", 6, .35, .8)
    for j in range(2):  # up and down
        m.any("shake", CLASP + .17 + j / 2.3, "dig/cloth", 4, .5, .75)
    m.play("shake", TURN - DARKER + .1, "mob/warden/sonic_charge1", .6, .75, lasts=DARKER - .12, rises=.5, falls=.02)
    for name, loud, p in (("item/mace/smash_ground_heavy", 1.1, .8), ("random/explode4", .6, .9), ("note/bd", 1.2, .7)):
        m.play("both", 0, name, loud, p)
    m.play("both", .01, "mob/enderdragon/growl2", .55, .8, lasts=2., falls=1.)
    parts.append(m.x[START["shake"] * R // FPS:TOTAL * R // FPS].copy())
    for part in parts:
        if len(part):
            part[:soft] *= np.linspace(0, 1, soft)[:, None]
            part[-soft:] *= np.linspace(1, 0, soft)[:, None]
    x = np.concatenate(parts)
    a = round(.04 * R)
    x[-a:] *= np.linspace(1, 0, a)[:, None]
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "acompressor=threshold=-16dB:ratio=2.5:attack=3:release=90:makeup=2.2,alimiter=limit=.78:attack=2:release=80:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=x.tobytes(), check=True)


# of the song, in seconds: where the last line before the drop begins, and the drop
LINE, DROP = 3.3, 5.055


def song(wav, file):
    """Puts it under the sounds, which are quieter as long as it plays."""
    read = lambda f: np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", f, "-ac", "2", "-ar", str(R), "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32).reshape(-1, 2).copy()
    x, s = read(wav), read(file)
    light = len(x) / R - (TOTAL - START["both"]) / FPS
    under, music = np.ones(len(x), np.float32), np.zeros_like(x)
    for when, a, b, quiet in ((0, 0, LINE, .75), (light - DROP + LINE, LINE, DROP + len(x) / R - light, .6)):
        i, part = round(when * R), s[round(a * R):round(b * R)].copy()
        part = part[:len(x) - i]
        n = round(.02 * R)
        if a:
            part[:n] *= np.linspace(0, 1, n)[:, None]
        part[-3 * n:] *= np.linspace(1, 0, 3 * n)[:, None]
        music[i:i + len(part)] = part
        under[i:i + len(part)] = quiet
    under[round(light * R):] = .4
    soft = round(.06 * R)
    under = np.convolve(np.pad(under, soft, "edge"), np.ones(soft) / soft, "same")[soft:-soft]
    x = x * under[:, None] + music * .85
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-af", "alimiter=limit=.84:attack=2:release=60:level=false:latency=1", "-c:a", "pcm_s24le", wav], input=x.astype(np.float32).tobytes(), check=True)


def small(n):
    return cv2.resize(picture(n), (270, 480), interpolation=cv2.INTER_AREA).tobytes()


def full(n):
    return picture(n).tobytes()


if __name__ == "__main__":
    print(" ".join("%s %.2f" % (k, v / FPS) for k, v in START.items()), "end %.2f" % (len(ALL) / FPS))
    print(MANY)
    wav = OUT + ".wav"
    sound(wav)
    if "MUSIC" in os.environ:
        song(wav, os.environ["MUSIC"])
    cv2.setNumThreads(1)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "270x480" if DRAFT else f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", wav, "-map", "0:v", "-map", "1:a", "-c:a", "aac", "-b:a", "256k", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                            "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", OUT], stdin=subprocess.PIPE)
    with Pool(4) as p:
        for b in p.imap(small if DRAFT else full, ALL, 4):
            out.stdin.write(b)
    out.stdin.close()
    assert out.wait() == 0
    Path(wav).unlink()
