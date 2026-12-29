#!/usr/bin/env python3
"""Makes the video out of the takes: edit.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture]

<textures> is the folder with assets/minecraft/textures from the game's jar, <assets> the one with indexes/ and objects/.
A wide picture in the middle, the same blurred behind it, one line of words all the time, and small in the corner who and how high.
Every cut is on a beat of 88 a minute, so that a song of that kind can be put under it; there is no music in it.
"""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FPS, W, H, SR = 60, 1080, 1920, 48000
WIDE, TALL, TOP_AT = 1080, 608, 656  # the picture in the middle
TAKES, TEX, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]) / "assets/minecraft/textures", Path(sys.argv[3]), sys.argv[4]
EVERY = int(sys.argv[5]) if len(sys.argv) > 5 else 1
WORDS = ["alright bro jumped", "too high \U0001F62D"]
BEAT = FPS * 60 / 88
WHITE, YELLOW, AQUA = (255, 255, 255), (255, 224, 106), (141, 243, 247)

# take, name, beats, pictures before the jump, after the highest point
LIST = [
    ("honey", "Honey Block", 2, 14, None),
    ("normal", "Normal Jump", 2, 16, None),
    ("leaping", "Leaping II Potion", 3, 48, None),
    ("horse", "Horse", 3, 20, None),
    ("piston", "Slime + Piston", 2, 16, None),
    ("wind", "Wind Charge", 2, 16, None),
    ("mace", "Wind Burst III", 3, 46, 20),
    ("riptide", "Riptide III", 3, 20, 18),
    ("tnt", "6x TNT", 4, 48, 14),
    ("elytra", "Elytra + Rocket", 4, 22, 16),
    ("hundred", "100 Wind Charges", 15, 0, 0),
]


def table(take, name):
    return [l.split("\t") for l in (TAKES / take / name).read_text().splitlines()]


HIGH = {l[0]: np.array([float(r[1]) for r in table(l[0], "frames.tsv")]) for l in LIST}
MARK = {t: {r[1]: int(r[0]) for r in table(t, "marks.tsv")} for t in HIGH}
HIGH["mace"][:MARK["mace"]["counts"]] = 0
TOP = {t: float(h.max()) for t, h in HIGH.items()}
PEAK = {t: int(np.argmax(h > TOP[t] - (0.004 if t != "hundred" else 0.5))) for t, h in HIGH.items()}
# the hundred are already gone and their blast is not yet to be seen: left out
def white(i):
    im = np.asarray(Image.open(TAKES / "hundred" / f"{i:05d}.png").convert("L").resize((160, 90)))[45:75, 50:110]
    return (im > 200).mean()


BOOM = MARK["hundred"]["boom"]
FULL = white(BOOM - 2)
GAP = next(i for i in range(BOOM - 1, BOOM + 30) if white(i) < FULL / 2)
GONE = next(i for i in range(GAP, GAP + 40) if white(i) > FULL / 2) - GAP


def way(take, beats, before, after):
    """Which picture of the take is seen when: a list as long as the beats."""
    n = round(beats * BEAT)
    if take == "hundred":
        build = round(4 * BEAT)  # the blast is on the first beat of a bar
        i = list(np.linspace(8, GAP - 1, build)) + list(range(GAP + GONE, len(HIGH[take])))
        return np.array((i + [i[-1]] * n)[:n])
    leaves = MARK["mace"]["counts"] if take == "mace" else MARK["tnt"]["boom"] if take == "tnt" else int(np.argmax(HIGH[take] > 0.02))
    first = max(0, leaves - before)
    if after is None:
        return np.minimum(first + np.arange(n), len(HIGH[take]) - 1.0)
    # as fast as it was until they leave the ground and round the highest point; in between as fast as it has to be
    lead, tail = leaves - first + 6, after + 6
    middle = np.linspace(leaves + 6, PEAK[take] - 6, max(2, n - lead - tail))
    return np.concatenate([first + np.arange(lead), middle, PEAK[take] - 6 + np.arange(tail)])[:n]


CUT = [(take, name, way(take, beats, before, after)) for take, name, beats, before, after in LIST]
START = np.concatenate([[0], np.cumsum([l[2] for l in LIST])]) * BEAT
START = np.round(START).astype(int)
CUT = [(t, n, w[:b - a] if len(w) >= b - a else np.append(w, [w[-1]] * (b - a - len(w)))) for (t, n, w), a, b in zip(CUT, START, START[1:])]
SLIDE = 5  # pictures on either side of a cut in which one goes down out of the picture and the next comes from above


# ---------------------------------------------------------------- letters
FONT = Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]


@lru_cache(None)
def letter(c):
    i = ord(c)
    g = FONT.crop((i % 16 * 8, i // 16 * 8, i % 16 * 8 + 8, i // 16 * 8 + 8))
    box = g.getbbox()
    return g, 4 if box is None else box[2] + 1


@lru_cache(4096)
def words(text, size, color):
    """In the letters of the game, with their shadow."""
    m = Image.new("L", (sum(letter(c)[1] for c in text) + 2, 10), 0)
    x = 0
    for c in text:
        g, w = letter(c)
        m.paste(g, (x, 0), g)
        x += w
    out = Image.new("RGBA", m.size, (0, 0, 0, 0))
    out.paste(tuple(c // 4 for c in color) + (255,), (1, 1), m)
    out.paste(color + (255,), (0, 0), m)
    return out.resize((round(out.width * size), round(out.height * size)), Image.NEAREST)


@lru_cache(None)
def caption():
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Bold.otf", 106)
    emoji = ImageFont.truetype("/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf", 109)
    out = Image.new("RGBA", (W, 330), (0, 0, 0, 0))
    d = ImageDraw.Draw(out)
    for n, line in enumerate(WORDS):
        text = "".join(c for c in line if ord(c) < 0x2000)
        face = "".join(c for c in line if ord(c) >= 0x2000)
        long = d.textlength(text, font=font) + (112 if face else 0)
        x, y = (W - long) / 2, 150 + n * 138
        d.text((x, y), text, font=font, fill="white", stroke_width=9, stroke_fill="black", anchor="ls")
        if face:
            pic = Image.new("RGBA", (136, 128), (0, 0, 0, 0))
            ImageDraw.Draw(pic).text((0, 0), face, font=emoji, embedded_color=True)
            pic = pic.crop(pic.getbbox()).resize((112, 112), Image.LANCZOS)
            out.alpha_composite(pic, (round(x + d.textlength(text, font=font)), y - 92))
    return out


def tells(high):
    return f"{high:,.0f} blocks" if high >= 100 else f"{high:.2f} blocks"


def corner(im, rank, name, high, age, color, value):
    """Which place, who, and how high."""
    slide = round(260 * (1 - min(1, max(0, age) / 7)) ** 2)
    place = words(f"#{rank}", 9, color)
    x, y = 26 - slide, TALL - 98
    im.paste(place, (x, y), place)
    x += place.width + 10
    for text, dy, c in ((name, 2, WHITE), (tells(high), 38, value)):
        t = words(text, 4, c)
        im.paste(t, (x, y + dy), t)


# ---------------------------------------------------------------- the pictures
def raw(take, at):
    i = min(int(round(at)), len(HIGH[take]) - 1)
    return Image.open(TAKES / take / f"{i:05d}.png").convert("RGB")


def streaks(im, i, fast):
    """The air going by: longer and more of it the faster they are (blocks a tick)."""
    much = min(1.0, fast / 45)
    if much < 0.03:
        return im
    lines = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(lines)
    rng = np.random.default_rng(5)
    for _ in range(60):
        x, y0, v, long, a = rng.uniform(0, WIDE), rng.uniform(0, 1), rng.uniform(0.8, 1.5), rng.uniform(0.5, 1), rng.uniform(0.3, 1)
        size = 60 + 330 * much * long
        y = (y0 * (TALL + size) + i * v * (25 + 95 * much)) % (TALL + size) - size
        d.rectangle((round(x / 4) * 4, y, round(x / 4) * 4 + 3, y + size), fill=(255, 255, 255, int(135 * a * much)))
    return Image.alpha_composite(im.convert("RGBA"), lines).convert("RGB")


def shown(k, age):
    """The picture in the middle without words, of the one that is k-th."""
    take, _, w = CUT[k]
    at = w[min(max(age, 0), len(w) - 1)] + min(age, 0) * 0
    im = raw(take, at).resize((WIDE, TALL), Image.LANCZOS)
    if take == "hundred" and at >= MARK[take]["sky"]:
        i = int(at)
        im = streaks(im, i, HIGH[take][i] - HIGH[take][max(0, i - 2)])
    return im


def picture(n):
    k = int(np.searchsorted(START, n, side="right") - 1)
    take, name, w = CUT[k]
    age = n - START[k]
    left = START[k + 1] - n
    im = shown(k, age)
    # up from one to the next: the old one sinks out of the picture while the next comes down into it
    other, part = None, 0.0
    if k > 0 and age < SLIDE:
        part = 0.5 + 0.5 * (age + 0.5) / SLIDE
        other, this = shown(k - 1, len(CUT[k - 1][2]) - 1), im
    elif k + 1 < len(CUT) and left <= SLIDE:
        part = 0.5 * (1 - (left - 0.5) / SLIDE)
        other, this = im, shown(k + 1, 0)
    if other is not None:
        p = part * part * (3 - 2 * part)
        strip = Image.new("RGB", (WIDE, TALL * 2))
        strip.paste(this, (0, 0))
        strip.paste(other, (0, TALL))
        fast = 1.5 * part * (1 - part) * 4 / 2 / SLIDE / 1.5 * TALL * 0.9
        shots = [np.asarray(strip.crop((0, round(y), WIDE, round(y) + TALL)), np.float32) for y in np.clip(TALL * (1 - p) + np.linspace(-0.5, 0.5, 9) * fast, 0, TALL)]
        im = Image.fromarray(np.mean(shots, 0).astype(np.uint8))
    if take == "hundred":  # the ground shakes
        boom = age - round(4 * BEAT)
        if 0 <= boom < 26:
            much = 26 * (1 - boom / 26) ** 2
            dx, dy = round(np.sin(boom * 2.3) * much), round(np.cos(boom * 3.1) * much)
            big = im.resize((WIDE + 60, TALL + 34), Image.BILINEAR)
            im = big.crop((30 + dx, 17 + dy // 2, 30 + dx + WIDE, 17 + dy // 2 + TALL))
    # behind it the same, far too large and out of focus
    cut = im.crop((WIDE // 2 - 171, 0, WIDE // 2 + 171, TALL)).resize((108, 192), Image.BILINEAR).filter(ImageFilter.GaussianBlur(3.2))
    whole = Image.fromarray((np.asarray(cut.resize((W, H), Image.BICUBIC)) * 0.85).astype(np.uint8))
    high = max(0.0, HIGH[take][:int(w[age]) + 1].max())
    if int(w[age]) >= PEAK[take]:
        high = TOP[take]
    last = take == "hundred"
    corner(im, len(LIST) - k, name, high, age, AQUA if last else WHITE, AQUA if last else YELLOW)
    whole.paste(im, (0, TOP_AT))
    whole.paste(caption(), (0, 270), caption())
    return np.asarray(whole).tobytes()


# ---------------------------------------------------------------- the sound
OBJECTS = {}
for index in (ASSETS / "indexes").glob("*.json"):
    OBJECTS.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    key = OBJECTS[f"minecraft/sounds/{name.split(':')[-1]}.ogg"]["hash"]
    data = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(data, np.float32).reshape(-1, 2)


def mix():
    out = np.zeros((int((START[-1] / FPS + 8) * SR), 2), np.float32)

    def add(at, name, loud, pitch=1.0, pan=(1, 1), until=None, mono=False):
        data = sound(name)
        if mono:
            data = np.repeat(data.mean(1, keepdims=True), 2, 1)
        steps = np.arange(0, len(data) - 1, pitch)
        data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1)
        if until is not None:  # not heard on after a cut, but for a short end
            n, fade = max(0, int((until - at) * SR)), int(0.15 * SR)
            data = data[:n + fade].copy()
            if len(data) > n:
                data[n:] *= np.linspace(1, 0, fade)[:len(data) - n, None]
        k = int(at * SR)
        data = data[:max(0, len(out) - k)]
        out[k:k + len(data)] += (data * loud * np.array(pan)).astype(np.float32)

    def wind(k, env, pitch):
        """The wind in the ears; both as they are in each picture of the k-th."""
        loop = sound("item/elytra/elytra_loop").mean(1)
        a, n = int(START[k] / FPS * SR), int((START[k + 1] - START[k]) / FPS * SR)
        at = np.arange(n) / SR * FPS
        env = np.convolve(env, np.ones(5) / 5, "same")
        idx = np.cumsum(np.interp(at, np.arange(len(pitch)), pitch)) % (len(loop) - 1)
        out[a:a + n] += (np.interp(idx, np.arange(len(loop)), loop) * np.interp(at, np.arange(len(env)), env))[:, None].astype(np.float32)

    for k, (take, _, w) in enumerate(CUT):
        begins, ends = START[k] / FPS, START[k + 1] / FPS
        close = {}
        for at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, how in table(take, "sounds.tsv"):
            i = float(at) * FPS
            if take == "hundred" and GAP <= i < GAP + GONE:
                i = GAP + GONE
            if how == "loop" or "/music/" in name or i < w[0] - 1 or i > w.max():
                continue
            way_ = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
            far = np.linalg.norm(way_)
            loud, pan = min(float(volume), 1.0), (1, 1)
            if how == "there":
                loud *= max(0.0, 1 - far / float(reach))
                turned = np.radians(float(yaw))
                side = float(way_[[0, 2]] @ np.array([-np.cos(turned), -np.sin(turned)])) / max(far, 1.0)
                pan = (1 - 0.5 * max(side, 0), 1 + 0.5 * min(side, 0))
            same = (round(i), name)
            close[same] = close.get(same, 0) + 1
            if loud < 0.01 or close[same] > 3:  # a hundred at once would only be noise
                continue
            if "/rain" in name:
                loud *= 0.5
            add(begins + int(np.searchsorted(w, i)) / FPS, name, loud, float(pitch), pan, ends, how == "there")
        n = len(w)
        speed = np.abs(np.gradient(HIGH[take]))[np.minimum(w.astype(int), len(HIGH[take]) - 1)] * 3
        if take in ("mace", "riptide", "tnt", "elytra"):
            wind(k, np.clip(speed / 3, 0, 1) * 0.32, 0.9 + np.clip(speed / 3, 0, 1) * 0.4)
        if take == "hundred":
            build = round(4 * BEAT)
            part = np.clip(np.arange(n) / build, 0, 1)
            fast = np.clip(np.abs(np.gradient(HIGH[take]))[np.minimum(w.astype(int), len(HIGH[take]) - 1)] * 2 / 40, 0, 1)
            before = np.arange(n) < build
            sky = w >= MARK[take]["sky"]
            wind(k, np.where(before, 0.1 + 0.75 * part ** 3, np.where(sky, 0.5 * fast, 0.15)), np.where(before, 0.7 + 1.5 * part ** 3, 0.8 + 0.5 * fast))
        if take == "leaping":
            for i in range(3):
                add(begins + 0.05 + i * 0.2, "random/drink", 0.5, 0.95 + 0.04 * (i % 2))
        if k:
            add(begins - 0.06, "entity/player/attack/sweep1", 0.22, 0.9 + 0.03 * k)
    out = out[:int(START[-1] / FPS * SR)]
    return np.tanh(out * 1.15)


def main():
    noise = Path(OUT).with_suffix(".f32")
    mix().astype(np.float32).tofile(noise)
    for (take, name, w), s in zip(CUT, START):
        print(f"{s / FPS:6.2f} s  {name:18} {w[0]:5.0f}..{w[-1]:4.0f}  highest at {np.searchsorted(w, PEAK[take]) / FPS:5.2f} of {len(w) / FPS:5.2f} s  {TOP[take]:9.2f}")
    print(f"{START[-1] / FPS:6.2f} s in all, the blast at {(START[-2] + round(4 * BEAT)) / FPS:.2f} s; left out {GAP}..{GAP + GONE - 1}")
    write = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / EVERY), "-i", "-", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(noise),
                              "-af", "loudnorm=I=-15:TP=-1.5:LRA=11", "-ar", str(SR), "-c:v", "libx264", "-preset", "medium" if EVERY == 1 else "veryfast", "-crf", "18", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", "-shortest", OUT], stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for data in pool.imap(picture, range(0, START[-1], EVERY), chunksize=8):
            write.stdin.write(data)
    write.stdin.close()
    if write.wait():
        raise SystemExit("ffmpeg failed")
    noise.unlink()


if __name__ == "__main__":
    main()
