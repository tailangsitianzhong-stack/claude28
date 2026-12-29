#!/usr/bin/env python3
"""Makes the video out of the takes: edit.py <folder of the takes> <textures of the game> <assets of the game> <out.mp4> [every nth picture]

<textures> is the folder with assets/minecraft/textures from the game's jar, <assets> the one with indexes/ and objects/.
Everything written on the picture and all of the cutting is here, so that a change of words or times needs no new take.
"""
import json, subprocess, sys
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

FPS, W, H, SR = 60, 1080, 1920, 48000
TAKES, TEX, ASSETS, OUT = Path(sys.argv[1]), Path(sys.argv[2]) / "assets/minecraft/textures", Path(sys.argv[3]), sys.argv[4]
EVERY = int(sys.argv[5]) if len(sys.argv) > 5 else 1
WHITE, YELLOW, GREEN, GREY = (255, 255, 255), (255, 224, 70), (128, 255, 96), (190, 190, 200)

# take, what is written, its picture, pictures before the jump and after the highest point that are kept
LIST = [
    ("honey", "Honey Block", "block/honey_block_side", 9 * 3, None),
    ("normal", "Normal Jump", "steve", 26, 80),
    ("leaping", "Leaping II Potion", "potion", 60, 44),
    ("horse", "Max Jump Horse", "item/saddle", 34, 56),
    ("piston", "Slime + Piston", "block/slime_block", 24, 40),
    ("wind", "Wind Charge", "item/wind_charge", 24, 40),
    ("mace", "Wind Burst III", "item/mace", 66, 34),
    ("riptide", "Riptide III Trident", "item/trident", 45, 34),
    ("tnt", "6x TNT", "block/tnt_side", 84, 32),
    ("elytra", "Elytra Launcher", "item/elytra", 24, 34),
    ("hundred", "100 Wind Charges", "item/wind_charge", 0, 40),
]


def table(take, name):
    return [l.split("\t") for l in (TAKES / take / name).read_text().splitlines()]


HIGH = {t: np.array([float(r[1]) for r in table(t, "frames.tsv")]) for t in [l[0] for l in LIST] + ["last"]}
MARK = {t: {r[1]: int(r[0]) for r in table(t, "marks.tsv")} for t in HIGH}
# the hundred are already gone and their blast is not yet to be seen: left out
GAP, GONE = MARK["hundred"]["boom"] + 6, 12
HIGH["hundred"] = np.delete(HIGH["hundred"], range(GAP, GAP + GONE))
MARK["hundred"]["sky"] -= GONE
for t in HIGH:  # what was before does not count: he stood on something, or was only getting there
    HIGH[t][:MARK[t].get("counts", 0)] = 0
TOP = {t: float(h.max()) for t, h in HIGH.items()}

# ---------------------------------------------------------------- the cut: (kind, take, first, last)
CUT = [("hook", "hundred", 78, MARK["hundred"]["boom"] + 18)]
for take, _, _, before, after in LIST:
    high = HIGH[take]
    if take == "hundred":
        CUT.append(("jump", take, 0, len(high)))
        continue
    leaves = int(np.argmax(high > 0.02)) if take != "mace" else MARK["mace"]["counts"]
    if take == "tnt":
        leaves = MARK["tnt"]["boom"]
    peak = int(np.argmax(high > TOP[take] - 0.004))
    CUT.append(("jump", take, max(0, leaves - before), len(high) if after is None else min(len(high), peak + after)))
CUT.append(("chart", None, 0, 290))
CUT.append(("last", "last", 60, min(len(HIGH["last"]), MARK["last"]["boom"] + 42)))
START = np.cumsum([0] + [c[3] - c[2] for c in CUT])

# ---------------------------------------------------------------- letters and pictures of the game
FONT = Image.open(TEX / "font/ascii.png").convert("RGBA").split()[3]


@lru_cache(None)
def letter(c):
    i = ord(c)
    g = FONT.crop((i % 16 * 8, i // 16 * 8, i % 16 * 8 + 8, i // 16 * 8 + 8))
    box = g.getbbox()
    return g, 4 if box is None else box[2] + 1


@lru_cache(4096)
def words(text, size, color, edge=True):
    """The letters of the game, size times as large, with a dark edge."""
    wide = sum(letter(c)[1] for c in text) + 1
    m = Image.new("L", (wide + 2, 11), 0)
    x = 1
    for c in text:
        g, w = letter(c)
        m.paste(g, (x, 1), g)
        x += w
    out = Image.new("RGBA", m.size, (0, 0, 0, 0))
    if edge:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                out.paste((18, 14, 24, 255), (dx, dy), m)
    out.paste(color + (255,), (0, 0), m)
    return out.resize((round(out.width * size), round(out.height * size)), Image.NEAREST)


@lru_cache(None)
def icon(name, size):
    if name == "steve":
        im = Image.open(TEX / "entity/player/wide/steve.png").convert("RGBA")
        face, hat = im.crop((8, 8, 16, 16)), im.crop((40, 8, 48, 16))
        im = Image.alpha_composite(face, hat)
    elif name == "potion":
        im = Image.open(TEX / "item/potion.png").convert("RGBA")
        over = np.array(Image.open(TEX / "item/potion_overlay.png").convert("RGBA")).astype(float)
        over[..., :3] *= np.array([253, 255, 132]) / 255
        im = Image.alpha_composite(Image.fromarray(over.astype(np.uint8)), im)
    else:
        im = Image.open(TEX / (name + ".png")).convert("RGBA")
        im = im.crop((0, 0, im.width, im.width))
    return im.resize((size, size), Image.NEAREST)


def put(im, what, x, y):
    """In the middle of x."""
    im.paste(what, (round(x - what.width / 2), round(y)), what)


@lru_cache(64)
def panel(wide, high):
    """Like the box in which the game tells what something is."""
    im = Image.new("RGBA", (wide, high), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    u = 6
    d.rectangle((u, 0, wide - u - 1, high - 1), fill=(16, 0, 16, 205))
    d.rectangle((0, u, wide - 1, high - u - 1), fill=(16, 0, 16, 205))
    d.rectangle((u, u, wide - u - 1, high - u - 1), outline=(80, 20, 200, 235), width=u)
    return im


def tells(high):
    return f"{high:,.0f}" if high >= 100 else f"{high:.2f}"


def smooth(a, b, t):
    p = min(1.0, max(0.0, (t - a) / (b - a)))
    return p * p * (3 - 2 * p)


def label(im, age, name, picture, high, since):
    """Who, and how high; since: pictures since the highest point, less than 0 before it."""
    title = words(name, 8, WHITE)
    pic = icon(picture, 80)
    done = since >= 0
    size = 16 * (1 + 0.22 * max(0, 1 - since / 12)) if done else 16
    number = words(tells(high), size, GREEN if done else YELLOW)
    unit = words("blocks", 7, WHITE)
    wide = max(title.width + pic.width + 24, words(tells(high), 16, YELLOW).width + unit.width + 20) + 70
    top = 170 - round(420 * (1 - smooth(-4, 7, age)) ** 2)
    im.paste(panel(wide, 330), ((W - wide) // 2, top), panel(wide, 330))
    left = (W - title.width - pic.width - 24) // 2
    im.paste(pic, (left, top + 28), pic)
    im.paste(title, (left + pic.width + 24, top + 28), title)
    left = (W - words(tells(high), 16, YELLOW).width - unit.width - 20) // 2
    base = top + 130
    middle = left + words(tells(high), 16, YELLOW).width / 2
    put(im, number, middle, base + 88 - number.height / 2)
    im.paste(unit, (left + words(tells(high), 16, YELLOW).width + 20, base + 88), unit)


# ---------------------------------------------------------------- the pictures
def frame(take, i):
    if take == "hundred" and i >= GAP:
        i += GONE
    return Image.open(TAKES / take / f"{i:05d}.png").convert("RGB").resize((W, H)) if W != 1080 else Image.open(TAKES / take / f"{i:05d}.png").convert("RGB")


def streaks(im, i, fast):
    """The air going by: longer and more of it the faster they are (blocks a tick)."""
    much = min(1.0, fast / 45)
    if much < 0.03:
        return im
    lines = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lines)
    rng = np.random.default_rng(5)
    for n in range(46):
        x, y0, v, long, a = rng.uniform(0, W), rng.uniform(0, 1), rng.uniform(0.8, 1.5), rng.uniform(0.5, 1), rng.uniform(0.3, 1)
        size = 120 + 620 * much * long
        y = (y0 * (H + size) + i * v * (40 + 170 * much)) % (H + size) - size
        x = round(x / 6) * 6
        d.rectangle((x, y, x + 5, y + size), fill=(255, 255, 255, int(125 * a * much)))
    return Image.alpha_composite(im.convert("RGBA"), lines).convert("RGB")


@lru_cache(None)
def night():
    n = len(HIGH["hundred"]) - 1
    im = frame("hundred", n).filter(ImageFilter.GaussianBlur(26))
    return Image.blend(im, Image.new("RGB", im.size, (8, 6, 22)), 0.68)


COLORS = [(235, 160, 40), (0, 160, 160), (235, 235, 110), (150, 95, 50), (110, 200, 90), (150, 200, 235), (150, 110, 215), (60, 150, 160), (220, 60, 40), (150, 150, 185), (255, 255, 255)]


def chart(i):
    """All of them in a row, and then the last one, for which there is no room."""
    im = night().copy()
    put(im, words("RESULTS", 14, YELLOW), W / 2, 170 - 300 * (1 - smooth(0, 12, i)) ** 2)
    row, first, left, room = 106, 330, 60, W - 120
    grows = smooth(95, 200, i) ** 2.2
    most = 100 + (TOP["hundred"] * 1.02 - 100) * grows
    d = ImageDraw.Draw(im)
    for n, (take, name, picture, *_) in enumerate(LIST):
        age = i - 8 - n * 7 if take != "hundred" else i - 92
        if age < 0:
            continue
        y = first + n * row
        last = take == "hundred"
        shown = TOP[take] * (smooth(0, 18, age) if not last else 1)
        if last:
            shown = min(TOP[take], most * 0.985) if grows < 1 else TOP[take]
            shown = shown * smooth(0, 6, age)
        pic = icon(picture, 48)
        im.paste(pic, (left, y), pic)
        t = words(name, 5, WHITE)
        im.paste(t, (left + 60, y - 2), t)
        color = GREEN if last and i > 200 else YELLOW
        t = words(tells(shown), 6 if not last else 6 + 2.5 * smooth(196, 208, i), color)
        im.paste(t, (W - left - t.width, round(y + 20 - t.height / 2)), t)
        long = max(3, room * shown / most)
        d.rectangle((left, y + 52, left + room, y + 82), fill=(0, 0, 0))
        d.rectangle((left, y + 52, left + long, y + 82), fill=COLORS[n])
        d.rectangle((left, y + 74, left + long, y + 82), fill=tuple(int(c * 0.72) for c in COLORS[n]))
    return im


def picture(n):
    k = int(np.searchsorted(START, n, side="right") - 1)
    kind, take, first, last = CUT[k]
    age = n - START[k]
    i = first + age
    if kind == "chart":
        im = chart(i)
    else:
        im = frame(take, i)
        if kind == "hook":
            beat = 1 + 0.12 * max(0, 1 - age / 8)
            for text, y, size, color in (("HOW HIGH", 210, 17, WHITE), ("CAN YOU", 375, 17, WHITE), ("JUMP?", 540, 25, YELLOW)):
                put(im, words(text, size * beat, color), W / 2, y)
        elif kind == "last":
            if i < MARK["last"]["boom"] and age > 14:
                put(im, words("Finally over...", 9, WHITE), W / 2, 260)
        else:
            name, pic = next((l[1], l[2]) for l in LIST if l[0] == take)
            high = HIGH[take][:i + 1].max()
            peak = int(np.argmax(HIGH[take] > TOP[take] - (0.004 if take != "hundred" else 0.5)))
            if take == "hundred" and i >= MARK[take]["sky"]:
                im = streaks(im, i, (HIGH[take][i] - HIGH[take][i - 2]))
            label(im, age, name, pic, max(0, TOP[take] if i >= peak else high), i - peak)
    return np.asarray(im).tobytes()


# ---------------------------------------------------------------- the sound
OBJECTS = {}
for index in (ASSETS / "indexes").glob("*.json"):
    OBJECTS.update(json.load(open(index))["objects"])


@lru_cache(None)
def sound(name):
    key = OBJECTS[f"minecraft/sounds/{name.split(':')[-1]}.ogg"]["hash"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ASSETS / "objects" / key[:2] / key), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2)


def mix():
    out = np.zeros((int((START[-1] / FPS + 6) * SR), 2), np.float32)

    def add(at, name, loud, pitch=1.0, pan=(1, 1), until=None, mono=False):
        data = sound(name)
        if mono:
            data = np.repeat(data.mean(1, keepdims=True), 2, 1)
        steps = np.arange(0, len(data) - 1, pitch)
        data = np.stack([np.interp(steps, np.arange(len(data)), data[:, c]) for c in (0, 1)], 1)
        if until is not None:  # what was cut away is not heard on, but for a short end
            n = max(0, int((until - at) * SR))
            fade = int(0.12 * SR)
            data = data[:n + fade].copy()
            if len(data) > n:
                data[n:] *= np.linspace(1, 0, fade)[:len(data) - n, None]
        k = int(at * SR)
        data = data[:max(0, len(out) - k)]
        out[k:k + len(data)] += (data * loud * np.array(pan)).astype(np.float32)

    for k, (kind, take, first, last) in enumerate(CUT):
        begins, ends = START[k] / FPS, START[k + 1] / FPS
        if kind == "chart":
            for n in range(10):
                add(begins + (8 + n * 7) / FPS, "note/hat", 0.35, 0.8 + n * 0.08)
            for n in range(20):
                add(begins + (96 + n * 5.2) / FPS, "note/bit", 0.22, 0.6 * 2 ** (n / 14))
            add(begins + 200 / FPS, "random/levelup", 0.55)
            continue
        close = {}
        for at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, reach, how in table(take, "sounds.tsv"):
            i = float(at) * FPS
            if take == "hundred" and i > GAP:
                i = max(GAP, i - GONE)
            if how == "loop" or "/music/" in name or not first - 1 <= i < last:
                continue
            way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
            far = np.linalg.norm(way)
            loud, pan = min(float(volume), 1.0), (1, 1)
            if how == "there":
                loud *= max(0.0, 1 - far / float(reach))
                turned = np.radians(float(yaw))
                side = float(way[[0, 2]] @ np.array([-np.cos(turned), -np.sin(turned)])) / max(far, 1.0)
                pan = (1 - 0.5 * max(side, 0), 1 + 0.5 * min(side, 0))
            if loud < 0.01:
                continue
            same = (round(i), name)
            close[same] = close.get(same, 0) + 1
            if close[same] > 3:  # a hundred at once would only be noise
                continue
            if "/rain" in name:
                loud *= 0.5
            add(begins + (i - first) / FPS, name, loud, float(pitch), pan, ends, how == "there")
        if kind == "jump":
            n = [l[0] for l in LIST].index(take)
            peak = int(np.argmax(HIGH[take] > TOP[take] - (0.004 if take != "hundred" else 0.5)))
            if peak < last:
                add(begins + (peak - first) / FPS, "random/orb" if take != "hundred" else "random/levelup", 0.5, 0.7 * 2 ** (n / 12) if take != "hundred" else 1.0)
        if take == "hundred":  # the wind of a hundred of them, higher and louder until they burst
            wind = sound("item/elytra/elytra_loop").mean(1)
            n = int((GAP - first) / FPS * SR)
            part = np.linspace(first / GAP, 1, n)
            idx = np.cumsum(0.7 + 1.5 * part ** 3) % (len(wind) - 1)
            a = int(begins * SR)
            out[a:a + n] += (np.interp(idx, np.arange(len(wind)), wind) * (0.12 + 0.75 * part ** 3))[:, None].astype(np.float32)
        if take == "leaping":
            for n in range(4):
                add(begins + 0.02 + n * 0.2, "random/drink", 0.5, 0.95 + 0.04 * (n % 2))
        if take in ("elytra", "hundred") and kind == "jump":  # the wind in the ears, as loud as they are fast
            wind = sound("item/elytra/elytra_loop")
            t0 = 60 if take == "elytra" else MARK[take]["sky"]
            fast = np.abs(np.gradient(HIGH[take])) * 3
            env = np.clip(fast / (3 if take == "elytra" else 30), 0, 1) * 0.45
            env[:t0] = 0
            env = np.convolve(env, np.ones(9) / 9, "same")
            a, n = int(begins * SR), int((last - first) / FPS * SR)
            idx = np.arange(n)
            out[a:a + n] += wind[idx % len(wind)] * np.interp(idx / SR * FPS, np.arange(last - first), env[first:last])[:, None].astype(np.float32)
    out = out[:int(START[-1] / FPS * SR)]
    print(f"loudest {np.abs(out).max():.2f}")
    return np.tanh(out * 1.15)


def main():
    raw = Path(OUT).with_suffix(".f32")
    mix().astype(np.float32).tofile(raw)
    for (kind, take, a, b), s in zip(CUT, START):
        print(f"{s / FPS:6.2f} s  {kind:6} {take or '':8} {a:4}..{b:4}  {TOP.get(take, 0):9.2f}")
    print(f"{START[-1] / FPS:6.2f} s in all")
    write = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS / EVERY), "-i", "-", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", str(raw),
                              "-af", "loudnorm=I=-15:TP=-1.5:LRA=11", "-ar", str(SR), "-c:v", "libx264", "-preset", "medium" if EVERY == 1 else "veryfast", "-crf", "18", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", "-shortest", OUT], stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for data in pool.imap(picture, range(0, START[-1], EVERY), chunksize=8):
            write.stdin.write(data)
    write.stdin.close()
    if write.wait():
        raise SystemExit("ffmpeg failed")
    raw.unlink()


if __name__ == "__main__":
    main()
