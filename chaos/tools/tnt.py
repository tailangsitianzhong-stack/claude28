#!/usr/bin/env python3
"""Makes the video of the TNT and the villager: tnt.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture]

A wide picture in the middle, the same blurred behind it; over it how much TNT, under it how far he flies. The sounds are the game's own but for the deep
part of the blasts and the roar of the air.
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
    voice(when("one", one["boom"] + 2), 0.8, which=1)
    add(when("one", one["boom"] + 33), "step/grass3", 0.6)
    add(when("one", one["boom"] + 48), "mob/villager/no1", 0.75)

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
        rush(flies, lands, [0.10 + 0.1 * power, 0.32 * power, 0.22 * power], 250, 1600 + 1200 * power)
        loop("item/elytra/elytra_loop", flies, lands, [0.5, 0.75, 0.6], [1.1 + 0.3 * power, 1.4 + 0.3 * power])
        for k, at in enumerate(np.arange(flies + 0.08, lands - 0.15, 0.34)):  # he does not like it
            voice(at, 0.85, 1.08 - 0.06 * k, lands, 1 + k % 4)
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
        voice(hit + 0.02, 0.8, 0.95, ends, 4)
        add(hit + 0.42, "mob/villager/no2" if many == 100 else "mob/villager/no3", 0.6 if many < 10000 else 0.35, until=ends)

    # ---- a million
    m = MARKS["million"]
    begins, lit, boom, burns = when("million", 10), when("million", m["lit"]), when("white"), when("burns")
    add(begins + 0.1, "mob/villager/idle3", 0.8, until=lit)
    rush(begins + 0.45, boom - 0.02, [0, 0.10, 0.30, 0.45], 25, 130)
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
    rush(burns + 0.3, white + 0.5, [0.1, 0.2, 0.4, 0.75, 0.25, 0], 80, 2600)
    rush(burns + 0.3, white + 0.3, [0, 0.1, 0.35, 0.6, 0.2], 25, 180)
    loop("fire/fire", burns + 0.6, white + 0.5, [0, 0.4, 0.9, 0.9, 0.2], [1.0, 0.8, 0.7])
    at, gap, k = burns + 0.35, 0.40, 0
    while at < white - 0.1:
        voice(at, 0.95, 0.98 + 0.03 * k, white + 0.1, 1 + k % 4)
        at, gap, k = at + gap, max(0.17, gap * 0.86), k + 1
    add(white, "mob/villager/death", 1.0, 0.95)
    add(white - 0.02, "random/fizz", 0.8, 0.7)
    for k in range(26):  # what is left of him crackles
        add(rng.uniform(white + 0.3, falls + 0.9), f"block/campfire/crackle{rng.integers(1, 7)}", rng.uniform(0.15, 0.5), rng.uniform(0.8, 1.5), (rng.uniform(0.4, 1), rng.uniform(0.4, 1)))
    rush(falls - 0.2, after, [0, 0.10, 0.05, 0], 300, 1400)
    lands = when("after", MARKS["after"]["lands"])
    rush(after, START[-1] / FPS, [0.05, 0.06, 0.04], 80, 500)
    for k in range(7):
        add(rng.uniform(after, after + 1.3), f"block/campfire/crackle{rng.integers(1, 7)}", rng.uniform(0.1, 0.3))
    add(lands, "random/pop", 0.6, 1.3)
    add(lands + 0.03, "random/orb", 0.55, 1.0)
    out = out[:int(START[-1] / FPS * SR)]
    out[-int(0.15 * SR):] *= np.linspace(1, 0, int(0.15 * SR))[:, None]
    return np.tanh(out * 1.05)


def main():
    noise = Path(OUT).with_suffix(".f32")
    mix().astype(np.float32).tofile(noise)
    for (take, *_), s, n in zip(CUTS, START, LONG):
        print(f"{s / FPS:6.2f} s  {take:12} {n / FPS:5.2f} s")
    print(f"{OUT}: {START[-1] / FPS:.2f} s")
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
