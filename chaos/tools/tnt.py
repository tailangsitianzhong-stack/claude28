#!/usr/bin/env python3
"""Makes the video of the TNT and the villager: tnt.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture] [a video whose pictures stay: only the sound is made anew]

A wide picture in the middle, the same blurred behind it; over it how much TNT, under it how far he flies. The sounds are the game's own but for the deep
part of the blasts and the roar of the air. His screams are his own voice too: the open part of it, made longer and higher (scream).
"""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FPS, W, H, SR = 60, 1080, 1920, 48000
WIDE, TALL, TOP_AT = 1080, 608, 656
TAKES, TEX, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]) / "assets/minecraft/textures", Path(sys.argv[3]), sys.argv[4]
EVERY = int(sys.argv[5]) if len(sys.argv) > 5 else 1
KEEP = sys.argv[6] if len(sys.argv) > 6 else None
MARK_TEXT = "@Minefoot"

# take, first picture, the one after the last, how much TNT
CUTS = [("one", 12, 146, 1), ("launch100", 12, 108, 100), ("fly100", 0, 75, 100), ("land100", 9, 69, 100), ("launch1000", 12, 108, 1000), ("fly1000", 0, 81, 1000), ("land1000", 9, 69, 1000),
        ("launch10000", 12, 109, 10000), ("fly10000", 0, 90, 10000), ("land10000", 9, 69, 10000), ("million", 10, 177, 1000000), ("white", 0, 20, 1000000), ("burns", 0, 258, 1000000), ("after", 0, 90, 1000000)]
FAR = {1: 3.7, 100: 504, 1000: 5042, 10000: 50425}  # what Measure got out of the game
FAST = 14271  # kilometres a second: a million times what one of them gives him
NAMES = [c[0] for c in CUTS]
LONG = [c[2] - c[1] for c in CUTS]
START = np.concatenate([[0], np.cumsum(LONG)]).astype(int)
MARKS = {c[0]: {l.split("\t")[1]: int(l.split("\t")[0]) for l in (TAKES / c[0] / "marks.tsv").read_text().splitlines()} for c in CUTS if c[0] != "white"}


def when(take, picture=0):
    k = NAMES.index(take)
    return (START[k] + picture - CUTS[k][1]) / FPS


# ---------------------------------------------------------------- what is written on it
FONT = Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]


@lru_cache(None)
def words(text, size, color):
    """In the letters of the game, with their shadow and a black line round them."""
    x, glyphs = 0, []
    for c in text:
        g = FONT.crop((ord(c) % 16 * 8, ord(c) // 16 * 8, ord(c) % 16 * 8 + 8, ord(c) // 16 * 8 + 8))
        box = g.getbbox()
        wide = box[2] if box else 3
        glyphs.append((g.crop((0, 0, wide, 8)), x))
        x += wide + 1
    flat = Image.new("L", (x + 3, 12), 0)
    for g, at in glyphs:
        flat.paste(g, (at + 1, 1))
    line = flat.filter(ImageFilter.MaxFilter(3))
    out = Image.new("RGBA", flat.size, (0, 0, 0, 0))
    out.paste((18, 18, 22, 255), (0, 0), line)
    out.paste((18, 18, 22, 255), (1, 1), line.crop((0, 0, flat.width - 1, flat.height - 1)))
    out.paste(tuple(c // 3 for c in color) + (255,), (1, 1), flat.crop((0, 0, flat.width - 1, flat.height - 1)))
    out.paste(color + (255,), (0, 0), flat)
    return out.resize((round(out.width * size), round(out.height * size)), Image.NEAREST)


@lru_cache(None)
def block(size):
    """One TNT as it lies in the hand."""
    top, side = (Image.open(TEX / f"block/tnt_{n}.png").convert("RGB").resize((160, 160), Image.NEAREST) for n in ("top", "side"))
    out = Image.new("RGBA", (290, 324), (0, 0, 0, 0))
    for im, shade, m in ((top, 1.0, (0.5 / 0.88, 1, -90, -0.5 / 0.88, 1, 80)), (side, 0.8, (1 / 0.9, 0, 0, -0.555, 1, -80)), (side, 0.6, (1 / 0.9, 0, -160, 0.555, 1, -240))):
        im = im.point(lambda v: int(v * shade)).convert("RGBA")
        out.alpha_composite(im.transform(out.size, Image.AFFINE, m, Image.NEAREST))
    return out.crop(out.getbbox()).resize((size, round(size * 1.12)), Image.LANCZOS)


@lru_cache(None)
def mark():
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Bold.otf", 46)
    box = font.getbbox(MARK_TEXT, stroke_width=3)
    out = Image.new("RGBA", (box[2] - box[0], box[3] - box[1]), (0, 0, 0, 0))
    ImageDraw.Draw(out).text((-box[0], -box[1]), MARK_TEXT, font=font, fill=(255, 255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0, 255))
    out.putalpha(out.split()[3].point(lambda v: v * 62 // 100))
    return out


def distance(take, i, many):
    """What is under the picture then, whether it is what it stays at, and since how many pictures."""
    if many == 1:
        since = i - MARKS["one"]["boom"]
        part = min(1, max(0, since / 40))
        return f"{FAR[1] * (1 - (1 - part) ** 1.6):.1f} blocks", part >= 1, since - 40
    if many == 1000000:
        if take in ("million", "white"):
            return "0 blocks", False, 0
        if take == "after" or i >= MARKS["burns"]["white"] + 6:
            return "BURNED UP", True, i - MARKS["burns"]["white"] - 6 if take == "burns" else 99
        return f"{int(FAST * min(1, i / 70) ** 1.5):,} km/s", False, 0
    if take.startswith("launch"):
        return "0 blocks", False, 0
    if take.startswith("fly"):
        part = i / LONG[NAMES.index(take)]
        return f"{int(FAR[many] * 0.96 * (1 - (1 - part) ** 1.5)):,} blocks", False, 0
    since = i - MARKS[take]["hit"]
    return f"{int(FAR[many] * (1 if since >= 0 else 0.96 + 0.04 * i / MARKS[take]['hit'])):,} blocks", since >= 0, since


def flash(im, how):
    return Image.blend(im, Image.new("RGB", im.size, (255, 255, 255)), max(0, min(1, how))) if how > 0 else im


def picture(n):
    k = int(np.searchsorted(START, n, side="right") - 1)
    take, first, last, many = CUTS[k]
    i = first + n - START[k]
    if take == "white":
        return bytes([255]) * (W * H * 3)
    im = Image.open(TAKES / take / f"{i:05d}.png").convert("RGB").resize((WIDE, TALL), Image.LANCZOS)
    marks = MARKS[take]
    if take.startswith("launch"):
        since = i - marks["boom"]
        im = flash(im, 0.85 * (1 - since / 9) if since >= 0 else 0)
    if take == "million":
        im = flash(im, (1 - (last - i) / 16) ** 2 if last - i < 16 else 0)
    if take == "burns":
        im = flash(im, (1 - i / 22) ** 1.5 if i < 22 else 0.55 * max(0, 1 - abs(i - marks["white"]) / 9))
    if take == "after":
        im = flash(im, 0)
        im = Image.blend(im, Image.new("RGB", im.size), max(0, 1 - i / 8))
    plain = im.copy()
    cut = plain.crop((WIDE // 2 - 171, 0, WIDE // 2 + 171, TALL)).resize((108, 192), Image.BILINEAR).filter(ImageFilter.GaussianBlur(3.2))
    whole = Image.fromarray((np.asarray(cut.resize((W, H), Image.BICUBIC)) * 0.8).astype(np.uint8))
    im.paste(mark(), (WIDE - mark().width - 28, 24), mark())
    whole.paste(im, (0, TOP_AT))

    # how much: it jumps when it has become more
    begins = START[[c[3] for c in CUTS].index(many)]
    age = n - begins
    big = 1 + 0.35 * max(0, 1 - age / 9) ** 2
    text = words(f"{many:,}", 15 if many < 1000000 else 12.5, (255, 255, 255))
    icon = block(150)
    line = Image.new("RGBA", (icon.width + 26 + text.width, max(icon.height, text.height)), (0, 0, 0, 0))
    line.alpha_composite(icon, (0, (line.height - icon.height) // 2))
    line.alpha_composite(text, (icon.width + 26, (line.height - text.height) // 2 + 8))
    if big > 1.003:
        line = line.resize((round(line.width * big), round(line.height * big)), Image.BILINEAR)
    whole.paste(line, (W // 2 - line.width // 2, 520 - line.height // 2), line)

    said, stays, since = distance(take, i, many)
    pop = 1 + 0.30 * max(0, 1 - since / 9) ** 2 if stays and since >= 0 else 1
    color = (255, 255, 255) if not stays else (255, 90, 40) if many == 1000000 else (255, 221, 60)
    under = words(said, 11, color)
    if pop > 1.003:
        under = under.resize((round(under.width * pop), round(under.height * pop)), Image.BILINEAR)
    whole.paste(under, (W // 2 - under.width // 2, 1375 - under.height // 2), under)
    return np.asarray(whole).tobytes()


# ---------------------------------------------------------------- the sound
OBJECTS = {}
for index in (ASSETS / "indexes").glob("*.json"):
    OBJECTS.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    key = OBJECTS[f"minecraft/sounds/{name}.ogg"]["hash"]
    data = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    data = np.frombuffer(data, np.float32).reshape(-1, 2)
    return data / max(0.05, np.abs(data).max())  # all of them as loud as they can be: how loud is said below


def band(x, low, high):
    f = np.fft.rfft(x)
    at = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(f * (1 / (1 + (at / high) ** 4)) * (1 - 1 / (1 + (at / low) ** 4)), len(x))


@lru_cache(None)
def throat():
    """Single beats of his voice while his mouth is wide open: each two of them long, and how long one was."""
    beats = []
    for name, a, b in (("mob/villager/yes1", 0.165, 0.30), ("mob/villager/hit3", 0.032, 0.085)):
        x = sound(name).mean(1)[int(a * SR):int(b * SR)]
        at = 260
        while at < len(x) - 520:
            f = x[at - 240:at + 480] - x[at - 240:at + 480].mean()
            ac = np.correlate(f, f, "full")[len(f) - 1:]
            long = 150 + int(ac[150:290].argmax())
            top = at + int(np.abs(x[at:at + long]).argmax())
            g = x[max(0, top - long):top + long]
            if len(g) == 2 * long:
                beats.append((g * np.hanning(2 * long) / np.sqrt((g ** 2).mean()), long))
            at += long
    return beats


def scream(seconds, pitch, mouth=(1.15,), shakes=(0.05, 6.5), rough=0.2, loud=(1,), seed=1):
    """AAAAAH. How high (Hz), how small the throat is and how loud, each on the way from the beginning to the end; how far and how fast the voice shakes."""
    rng = np.random.default_rng(seed)
    beats = throat()
    n = int(seconds * SR)
    out = np.zeros(n + 4000)
    way = lambda v, t: float(np.interp(t / seconds, np.linspace(0, 1, len(v)), v))
    t, k, phase = 0.0, 0, 0.0
    while t < seconds:
        f = np.exp(way(np.log(pitch), t))
        wide, fast = (way(v, t) if isinstance(v, tuple) else v for v in shakes)
        phase += 2 * np.pi * fast / f
        f *= (1 + wide * np.sin(phase)) * (1 + 0.005 * rng.normal())
        # to and fro over the beats there are, so that none is heard to come again
        walk = abs((t * 38 + 0.5 * rng.normal()) % (2 * len(beats) - 2) - (len(beats) - 1))
        g, long = beats[int(np.clip(walk, 0, len(beats) - 1))]
        steps = np.arange(0, len(g) - 1, way(mouth, t))
        g = np.interp(steps, np.arange(len(g)), g)
        strong = (1 + rough * (-1) ** k * 0.6) * (1 + rough * 0.5 * rng.normal()) * (240 / f) ** 0.5
        a = int(t * SR)
        out[a:a + len(g)] += g[:len(out) - a] * strong
        t += 1 / f
        k += 1
    out = band(out[:n], 130, 6500)
    out = np.tanh(out / np.sqrt((out ** 2).mean()) * (0.55 + 0.5 * rough))
    out *= np.interp(np.linspace(0, 1, n), np.linspace(0, 1, len(loud)), loud)
    out *= np.minimum(1, np.minimum(np.arange(n) / (0.02 * SR), np.arange(n)[::-1] / (0.012 * SR)))
    return out / np.abs(out).max()


def echo(x, seconds, again=0.55, lasts=5):
    """From far away, or from nowhere."""
    out = np.zeros(len(x) + int(seconds * lasts * SR))
    for k in range(lasts):
        a = int(k * seconds * SR)
        out[a:a + len(x)] += band(x, 200, 6000 / (1 + 0.7 * k)) * again ** k
    return out


def mix():
    out = np.zeros((int((START[-1] / FPS + 6) * SR), 2), np.float32)
    rng = np.random.default_rng(3)

    def lay(at, data, loud=1.0, pan=(1, 1)):
        k = max(0, int(at * SR))
        if data.ndim == 1:
            data = np.repeat(data[:, None], 2, 1)
        data = data[:len(out) - k]
        out[k:k + len(data)] += (data * loud * np.array(pan)).astype(np.float32)

    def add(at, name, loud, pitch=1.0, pan=(1, 1), until=None):
        data = sound(name)
        steps = np.arange(0, len(data) - 1, pitch)
        data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1)
        if until is not None:
            n, fade = max(0, int((until - at) * SR)), int(0.06 * SR)
            data = data[:n + fade].copy()
            if len(data) > n:
                data[n:] *= np.linspace(1, 0, fade)[:len(data) - n, None]
        lay(at, data, loud, pan)

    def loop(name, begins, ends, loud, pitch):
        """On and on; loud and pitch at the beginning, on the way and at the end."""
        data = sound(name).mean(1)
        n = int((ends - begins) * SR)
        part = np.linspace(0, 1, n)
        speed = np.interp(part, np.linspace(0, 1, len(pitch)), pitch)
        lay(begins, np.interp(np.cumsum(speed) % (len(data) - 1), np.arange(len(data)), data) * np.interp(part, np.linspace(0, 1, len(loud)), loud) * np.minimum(1, np.minimum(part, 1 - part) * n / (0.03 * SR)))

    def rush(begins, ends, loud, low, high):
        n = int((ends - begins) * SR)
        part = np.linspace(0, 1, n)
        noise = band(rng.normal(0, 1, n), low, high)
        lay(begins, noise / np.abs(noise).max() * np.interp(part, np.linspace(0, 1, len(loud)), loud) * np.minimum(1, np.minimum(part, 1 - part) * n / (0.03 * SR)))

    def thump(strong, lasts, deep=28):
        t = np.arange(int(lasts * SR)) / SR
        tone = np.sin(2 * np.pi * np.cumsum(deep + 60 * np.exp(-t * 7)) / SR) * np.exp(-t * 4.2 / lasts)
        noise = band(rng.normal(0, 1, len(t)), 20, 420) * np.exp(-t * 5 / lasts) * 2.2
        return (tone + noise) * strong * np.minimum(1, t * 400)

    def voice(at, loud, pitch=1.0, until=None, which=None):
        add(at, f"mob/villager/hit{which or rng.integers(1, 5)}", loud, pitch, until=until)

    one = MARKS["one"]
    add(when("one", 14), "mob/villager/idle1", 0.55)
    add(when("one", one["lit"]), "random/fuse", 0.6, until=when("one", one["boom"]))
    add(when("one", one["boom"]), "random/explode1", 0.75)
    voice(when("one", one["boom"] + 1), 0.7, 1.0, which=3)
    lay(when("one", one["boom"] + 3), scream(0.42, (220, 370, 410), (1.0, 1.15), (0.03, 9), 0.1, (0.8, 1, 0.4)), 0.42)  # eek
    add(when("one", one["boom"] + 33), "step/grass3", 0.6)
    add(when("one", one["boom"] + 48), "mob/villager/no1", 0.95, 0.88)

    for many, power in ((100, 0.7), (1000, 0.95), (10000, 1.2)):
        launch, fly, land = (f"{w}{many}" for w in ("launch", "fly", "land"))
        m = MARKS[launch]
        begins, boom, flies, lands, ends = when(launch, 12), when(launch, m["boom"]), when(fly), when(land, 9), when(land, 69)
        hit = when(land, MARKS[land]["hit"])
        add(begins, "dig/grass1", 0.5, 0.8)
        add(begins + 0.12, f"mob/villager/{ {100: 'idle2', 1000: 'haggle1', 10000: 'haggle3'}[many]}", 0.5, 1.0, until=boom)
        for k in range({100: 2, 1000: 4, 10000: 7}[many]):  # more of them, and none quite the same
            add(when(launch, m["lit"]) + k * 0.011, "random/fuse", 0.42 / (1 + k) ** 0.35, 1 - 0.035 * k, (1 - 0.07 * k, 0.5 + 0.07 * k), boom)
        lay(boom, thump(power, 1.2 + power, 34 - 8 * power))
        for k in range(4):
            add(boom + 0.035 * k * power, f"random/explode{k + 1}", 0.55, 1.05 - 0.22 * power - 0.05 * k, (1, 0.7) if k % 2 else (0.7, 1), flies + 0.5)
        rush(flies, lands, [0.08 + 0.06 * power, 0.18 * power, 0.13 * power], 250, 1600 + 1200 * power)
        loop("item/elytra/elytra_loop", flies, lands, [0.3, 0.45, 0.35], [1.1 + 0.3 * power, 1.4 + 0.3 * power])
        # he does not like it: on and on until the ground is there
        long = hit - flies - 0.03
        voice(flies + 0.01, 0.8, 0.9, which=3)
        if many == 100:  # like anybody who falls in a cartoon
            aah = scream(long, (180, 310, 370, 350, 260, 160), (0.92, 1.0, 0.92), (0.05, 6.5), 0.25, (0.6, 1, 1, 0.9), 1)
        elif many == 1000:  # he turns over and over, and so does his voice
            aah = scream(long, (210, 330, 360, 350, 280), (0.92, 1.03, 0.95), (0.30, 5.2), 0.25, (0.7, 1, 1, 1), 2)
        else:  # the air is thin up there
            aah = scream(long, (260, 440, 520, 540, 470, 290), (1.0, 1.22, 1.2, 1.0), ((0.05, 0.10, 0.06), 11.0), 0.12, (0.7, 1, 0.8, 1), 3)
        lay(flies + 0.03, aah, 0.85)
        lay(flies + 0.19, band(aah, 250, 2200), 0.16, (0.4, 1))
        loop("item/elytra/elytra_loop", lands, hit, [0.2, 0.8], [1.9, 1.2])
        if many == 10000:
            add(hit, "random/splash", 1.0, 0.75, until=ends)
            add(hit + 0.03, "random/splash", 0.8, 1.0, until=ends)
            lay(hit, thump(0.6, 0.7, 40))
            add(hit + 0.62, "liquid/swim5", 0.5, until=ends)
        else:
            add(hit, "item/mace/smash_ground_heavy" if many == 1000 else "item/mace/smash_ground2", 0.8, until=ends)
            lay(hit, thump(0.55, 0.6, 40))
            for k in range(3):
                add(hit + 0.03 * k, f"dig/{'wood' if many == 100 else 'gravel'}{k + 1}", 0.7, 0.8 + 0.1 * k, until=ends)
        voice(hit + 0.01, 0.9, 0.8, ends, 4)
        if many == 10000:  # under water he goes on
            glub = scream(0.5, (290, 230, 180), (0.95, 0.8), (0.12, 9), 0.2, (1, 0.8, 0.5), 5)
            t = np.arange(len(glub)) / SR
            lay(hit + 0.10, band(glub, 150, 750) * (0.35 + 0.65 * np.maximum(0, np.sin(2 * np.pi * 15 * t))) * 2.2, 0.75)
        else:  # with his head in it: mmmh! mmmh!
            for k, (late, high) in enumerate(((0.20, 1.1), (0.43, 1.25))):
                data = sound("mob/villager/no2" if many == 100 else "mob/villager/haggle2").mean(1)
                data = data[int(0.05 * SR):int(0.26 * SR)]
                data = np.interp(np.arange(0, len(data) - 1, high), np.arange(len(data)), data)
                data = band(data, 120, 800) * np.hanning(len(data)) ** 0.5
                lay(hit + late, data / np.abs(data).max(), 0.75)

    # ---- a million
    m = MARKS["million"]
    begins, lit, boom, burns = when("million", 10), when("million", m["lit"]), when("white"), when("burns")
    add(begins + 0.1, "mob/villager/idle3", 0.8, until=lit)
    rush(begins + 0.45, boom - 0.02, [0, 0.10, 0.30, 0.45], 25, 130)
    for late, name, high in ((0.12, "idle3", 1.05), (0.42, "haggle2", 1.2), (0.68, "haggle1", 1.45)):  # hm? hm?? HM???
        add(lit + late, f"mob/villager/{name}", 0.75, high, until=boom - 0.03)
    loop("item/elytra/elytra_loop", begins + 0.42, begins + 1.6, [0, 0.45, 0], [0.8, 1.4, 0.8])
    for k in range(14):
        add(lit + k * 0.017, "random/fuse", 0.34 / (1 + k) ** 0.3, 1.12 - 0.045 * k, (rng.uniform(0.4, 1), rng.uniform(0.4, 1)), boom - 0.03)
    # a moment without anything, and then all of it
    out[int((boom + 0.0) * SR):int(burns * SR)] = 0
    lay(burns, thump(1.6, 3.4, 19))
    lay(burns + 0.05, thump(1.0, 2.6, 26))
    for k in range(9):
        add(burns + 0.05 * k, f"random/explode{k % 4 + 1}", 0.62 - 0.03 * k, 0.75 - 0.045 * k, (rng.uniform(0.5, 1), rng.uniform(0.5, 1)))
    b = MARKS["burns"]
    white, falls, after = when("burns", b["white"]), when("burns", b["falls"]), when("after")
    rush(burns + 0.3, white + 0.02, [0.1, 0.15, 0.25, 0.45, 0.6], 80, 2600)
    rush(burns + 0.3, white + 0.02, [0, 0.1, 0.35, 0.6], 25, 180)
    loop("fire/fire", burns + 0.6, white + 0.02, [0, 0.3, 0.6, 0.7], [1.0, 0.8, 0.7])
    # deep at first, and then there is no end to how high it goes
    long = white - burns - 0.32
    aah = scream(long, (150, 185, 230, 300, 390, 500, 640), (0.88, 0.92, 1.0, 1.1, 1.25), ((0.03, 0.06, 0.14), (5.0, 7.0, 15.0)), 0.35, (0.6, 0.8, 1, 1, 1), 4)
    lay(burns + 0.30, aah, 1.0)
    lay(burns + 0.42, band(aah, 250, 2500), 0.22, (1, 0.4))
    # gone at once, and nothing to be heard; and then, quite calmly:
    add(white, "random/fizz", 0.5, 0.8, until=white + 0.10)
    a, b = int((white + 0.06) * SR), int(falls * SR)
    out[a:b] *= np.interp(np.arange(b - a) / SR, [0, 0.05], [1, 0.04])[:, None]
    out[b:b + 2 * SR] *= np.interp(np.arange(2 * SR) / SR, [0, 1], [0.04, 1])[:, None]
    add(white + 0.47, "mob/villager/no1", 1.9, 0.92)
    for k in range(22):  # what is left of him crackles
        add(rng.uniform(falls, falls + 1.0), f"block/campfire/crackle{rng.integers(1, 7)}", rng.uniform(0.15, 0.5), rng.uniform(0.8, 1.5), (rng.uniform(0.4, 1), rng.uniform(0.4, 1)))
    rush(falls - 0.2, after, [0, 0.10, 0.05, 0], 300, 1400)
    lands = when("after", MARKS["after"]["lands"])
    rush(after, START[-1] / FPS, [0.05, 0.06, 0.04], 80, 500)
    for k in range(7):
        add(rng.uniform(after, after + 1.3), f"block/campfire/crackle{rng.integers(1, 7)}", rng.uniform(0.1, 0.3))
    add(lands, "random/pop", 0.6, 1.3)
    add(lands + 0.03, "random/orb", 0.55, 1.0)
    data = sound("mob/villager/idle2").mean(1)[int(0.12 * SR):]
    data = np.interp(np.arange(0, len(data) - 1, 1.1), np.arange(len(data)), data)
    lay(lands + 0.18, echo(data, 0.09, 0.6, 6), 0.75)  # from above
    out = out[:int(START[-1] / FPS * SR)]
    out[-int(0.15 * SR):] *= np.linspace(1, 0, int(0.15 * SR))[:, None]
    return np.tanh(out * 1.05)


def main():
    noise = Path(OUT).with_suffix(".f32")
    mix().astype(np.float32).tofile(noise)
    for (take, *_), s, n in zip(CUTS, START, LONG):
        print(f"{s / FPS:6.2f} s  {take:12} {n / FPS:5.2f} s")
    print(f"{OUT}: {START[-1] / FPS:.2f} s")
    if KEEP:
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", KEEP, "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(noise), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-af", "loudnorm=I=-14.5:TP=-1.5:LRA=14",
                        "-ar", str(SR), "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", OUT], check=True)
        noise.unlink()
        return
    write = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / EVERY), "-i", "-", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(noise),
                              "-af", "loudnorm=I=-14.5:TP=-1.5:LRA=14", "-ar", str(SR), "-c:v", "libx264", "-preset", "medium" if EVERY == 1 else "veryfast", "-crf", "19", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k",
                              "-movflags", "+faststart", "-shortest", OUT], stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for data in pool.imap(picture, range(0, int(START[-1]), EVERY), chunksize=8):
            write.stdin.write(data)
    write.stdin.close()
    if write.wait():
        raise SystemExit("ffmpeg failed")
    noise.unlink()


if __name__ == "__main__":
    main()
