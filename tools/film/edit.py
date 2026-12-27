#!/usr/bin/env python3
"""Cuts the filmed scenes to the song, and lays the sounds the game made in them quietly under it.

  tools/film/edit.py <cut list.json> <folder of takes> <song> <out.mp4> [width]     the film
  tools/film/edit.py <cut list.json> <folder of takes> <song> <folder> pictures 61.2,65.4   single pictures of it, at those seconds of the song

cut list: {"start": song second of the first picture, "end": ..., "effects": how loud the sounds are, "every": 6 for a take filmed with
DR_FILM_EVERY=6, "shots": [{"take", "in": song second, "trim": seconds of the take left out, "speed", "light", "flash", "punch",
"hits": [seconds after "in"], "black": seconds in which it goes dark at its end, "rise": ... in which it comes at its beginning}]}
"""
import hashlib, json, os, subprocess, sys, tempfile
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

FPS = 60
W = int(sys.argv[5]) if len(sys.argv) == 6 else 1920
H = W * 9 // 16
SR = 48000
SOUNDS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/delversrealm/sounds"
cut = json.load(open(sys.argv[1])); takes = Path(sys.argv[2])
EVERY = cut.get("every", 1)
yy, xx = np.mgrid[:H // 4, :W // 4]
r = np.hypot((xx - W / 8) / (W / 8), (yy - H / 8) / (H / 8))
VIGNETTE = np.asarray(Image.fromarray((np.clip(1 - 0.34 * np.clip(r - 0.35, 0, None) ** 1.7, 0, 1) * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), dtype=np.float32)[..., None] / 255


def blur(small, radius):
    return np.asarray(Image.fromarray((np.clip(small, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius)).resize((W, H), Image.BILINEAR), dtype=np.float32) / 255


@lru_cache(None)
def count(take):
    return len(list((takes / take).glob("*.png")))


def picture(i):
    now = cut["start"] + i / FPS
    shot, until = None, cut["end"]
    for s in cut["shots"]:
        if s["in"] <= now + 1e-6:
            shot = s
        else:
            until = s["in"]
            break
    if shot is None:
        return np.zeros((H, W, 3), np.uint8).tobytes()
    t = now - shot["in"]
    n = min(int(round((t * shot.get("speed", 1.0) + shot.get("trim", 0)) * FPS)) // EVERY, count(shot["take"]) - 1)
    im = Image.open(takes / shot["take"] / f"{n:04d}.png").convert("RGB")
    if im.size != (W, H):
        im = im.resize((W, H), Image.BICUBIC)
    # the picture jumps a little towards the viewer with the beat
    z = 1.0 + shot.get("punch", 0.05) * np.exp(-t * 11)
    for h in shot.get("hits", []):
        if t >= h:
            z += 0.06 * np.exp(-(t - h) * 9)
    if z > 1.001:
        w, h = W / z, H / z
        im = im.resize((W, H), Image.BICUBIC, box=((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2))
    a = np.asarray(im, dtype=np.float32) / 255
    a = np.clip(a * shot.get("light", 1.0), 0, 1)
    # what shines glows
    small = np.asarray(Image.fromarray((a * 255).astype(np.uint8)).resize((W // 4, H // 4), Image.BOX), dtype=np.float32) / 255
    top = small.max(2, keepdims=True)
    shine = small * np.clip((top - 0.58) / 0.42, 0, 1) ** 1.2
    glow = 0.55 * blur(shine, 5 * W / 1920) + 0.65 * blur(shine, 20 * W / 1920)
    a = 1 - (1 - a) * (1 - np.clip(glow * shot.get("glow", 1.0), 0, 1))
    # deeper shadows, richer colours, cool darkness and warm light
    a = a * a * (3 - 2 * a) * 0.38 + a * 0.62
    grey = (a @ np.array([0.3, 0.59, 0.11], np.float32))[..., None]
    a = grey + (a - grey) * 1.14
    a = a + (1 - grey) ** 3 * np.array([-0.008, 0.0, 0.014], np.float32) + grey ** 2 * np.array([0.018, 0.006, -0.014], np.float32)
    a = a * VIGNETTE
    white = shot.get("flash", 0.35) * np.exp(-t * 16)
    for h in shot.get("hits", []):
        if t >= h:
            white += 0.45 * np.exp(-(t - h) * 12)
    a = a + (1 - a) * min(white, 0.9)
    if shot.get("black") and until - now < shot["black"]:
        a = a * ((until - now) / shot["black"]) ** 1.5
    if t < shot.get("rise", 0):
        a = a * (t / shot["rise"]) ** 1.5
    left = cut["end"] - now
    if left < cut.get("fade", 0):
        a = a * max(0.0, left / cut["fade"])
    return (np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8).tobytes()


@lru_cache(None)
def sound(name):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(SOUNDS / (name.split(":", 1)[1] + ".ogg")), "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32)


def effects():
    """What the game played, each at its picture, from the side it came from."""
    long = cut["end"] - cut["start"]
    mix = np.zeros((int((long + 8) * SR), 2), np.float32)
    shots = cut["shots"]
    for i, s in enumerate(shots):
        log = takes / s["take"] / "sounds.tsv"
        end = shots[i + 1]["in"] if i + 1 < len(shots) else cut["end"]
        trim, speed = s.get("trim", 0), s.get("speed", 1.0)
        if not log.exists() or s.get("sounds", 1.0) == 0:
            continue
        for line in open(log, encoding="utf-8"):
            at, name, volume, pitch, x, y, z, ex, ey, ez, yaw = line.rstrip("\n").split("\t")[:11]
            start = s["in"] + (float(at) - trim) / speed
            if not name.startswith("delversrealm:") or start < s["in"] - 0.05 or start >= end - 0.05:
                continue
            way = np.array([float(x) - float(ex), float(z) - float(ez)])
            far = np.linalg.norm(way)
            yaw = np.radians(float(yaw))
            side = float(way @ np.array([-np.cos(yaw), -np.sin(yaw)])) / max(far, 1.0)  # to the right of the camera
            loud = min(float(volume), 1.3) * max(0.25, 1 - far / 30) * s.get("sounds", 1.0)
            x = sound(name)
            x = np.interp(np.arange(0, len(x) - 1, float(pitch)), np.arange(len(x)), x)
            # it does not sound on for long in the next picture
            stay = int((end - start + s.get("tail", 0.35)) * SR)
            x = x[:stay] * np.clip((stay - np.arange(min(len(x), stay))) / (0.35 * SR), 0, 1)
            pan = np.array([1 - 0.45 * max(side, 0), 1 + 0.45 * min(side, 0)])
            k = max(0, int((start - cut["start"]) * SR))
            x = x[:len(mix) - k]
            mix[k:k + len(x)] += (x * loud)[:, None] * pan
    mix = mix[:int(long * SR)]
    return np.tanh(mix * cut.get("effects", 0.5) * 1.2) / 1.2


def song():
    long = cut["end"] - cut["start"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(cut["start"]), "-t", str(long), "-i", sys.argv[3], "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).reshape(-1, 2)
    out = np.zeros((int(long * SR), 2), np.float32)
    out[:min(len(x), len(out))] = x[:len(out)]
    return out


def together():
    music, own = song(), effects()
    n = len(music)
    loud = np.sqrt(np.convolve((own ** 2).mean(1), np.ones(4800) / 4800, "same"))
    mix = music * (1 - np.clip(loud * 0.9, 0, 0.18))[:, None] + own  # the song steps back a little for them
    fade = cut.get("fade_sound", 0.0)
    if fade:
        mix[n - int(fade * SR):] *= np.linspace(1, 0, int(fade * SR))[:, None]
    top = np.abs(mix).max()
    rms = lambda v: 20 * np.log10(np.sqrt((v ** 2).mean()) + 1e-9)
    print(f"song {rms(music):.1f} dB, sounds {rms(own):.1f} dB, highest {top:.2f}")
    # only what is louder than the song ever was is held back
    limit = 0.92
    need = np.minimum(1.0, limit / np.maximum(np.abs(mix).max(1), 1e-6))
    block = 480
    low = np.array([need[i:i + block].min() for i in range(0, n, block)])
    low = np.array([low[max(0, i - 2):i + 3].min() for i in range(len(low))])
    low = np.convolve(np.pad(low, 2, "edge"), np.ones(5) / 5, "valid")
    gain = np.interp(np.arange(n), np.arange(len(low)) * block + block / 2, low)
    return (np.clip(mix * gain[:, None], -0.95, 0.95) * 0.87).astype(np.float32)  # packing it makes some peaks higher


if __name__ == "__main__":
    if len(sys.argv) > 6:
        for at in sys.argv[6].split(","):
            Image.frombytes("RGB", (W, H), picture(int(round((float(at) - cut["start"]) * FPS)))).save(Path(sys.argv[4]) / f"at_{float(at):07.2f}.png")
        sys.exit()
    # each shot on its own, kept beside the film: only what was changed is made again
    out = Path(sys.argv[4])
    parts = out.parent / (out.stem + "_parts")
    parts.mkdir(exist_ok=True)
    total = int(round((cut["end"] - cut["start"]) * FPS))
    firsts = [max(0, int(np.ceil((s["in"] - cut["start"]) * FPS - 1e-3))) for s in cut["shots"]] + [total]
    firsts[0] = 0
    names = []
    with Pool(cut.get("workers", 4)) as pool:
        for s, a, b in zip(cut["shots"], firsts, firsts[1:]):
            made = max((f.stat().st_mtime for f in (takes / s["take"]).glob("*.png")), default=0)
            last = b == total
            what = json.dumps([s, a, b, W, cut["start"], cut.get("crf", 18), made, last and cut.get("fade"), Path(__file__).read_text().split("def sound(")[0]])
            part = parts / (hashlib.md5(what.encode()).hexdigest() + ".mp4")
            names.append(part)
            if part.exists():
                continue
            raw = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "medium",
                "-crf", str(cut.get("crf", 18)), "-pix_fmt", "yuv420p", "-video_track_timescale", "60000", str(part) + ".new.mp4"], stdin=subprocess.PIPE)
            for data in pool.imap(picture, range(a, b), chunksize=4):
                raw.stdin.write(data)
            raw.stdin.close()
            if raw.wait():
                sys.exit("a part failed")
            os.replace(str(part) + ".new.mp4", part)
            print(s["take"], b - a, flush=True)
    with tempfile.TemporaryDirectory() as tmp:
        heard, text = os.path.join(tmp, "a.f32"), os.path.join(tmp, "parts.txt")
        together().tofile(heard)
        Path(text).write_text("".join(f"file '{p.resolve()}'\n" for p in names))
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", text, "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", heard, "-map", "0:v", "-map", "1:a",
            "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-movflags", "+faststart", str(out)], check=True)
