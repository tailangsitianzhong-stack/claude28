#!/usr/bin/env python3
"""Lays the sounds under what VoidKingFightClientTest filmed out of the eyes of the player: all the game played, those of Minecraft
itself out of the assets that Gradle has fetched as well (such a film shows the game as it is; nothing of it belongs into this repository).

  tools/film/fight.py <folder with film.mkv and sounds.tsv> <out.mp4> [megabytes] [from-to,from-to...]    seconds of the film, cut together
"""
import json, os, subprocess, sys, tempfile
from functools import lru_cache
from pathlib import Path
import numpy as np

SR = 48000
OURS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/delversrealm/sounds"
ASSETS = Path.home() / ".gradle/caches/fabric-loom/assets"
INDEX = json.load(open(sorted((ASSETS / "indexes").glob("*.json"))[-1]))["objects"]
FADE = 0.25


@lru_cache(600)
def load(name):
    space, path = name.split(":", 1)
    if space == "delversrealm":
        file = OURS / (path + ".ogg")
    else:
        found = INDEX.get(f"{space}/sounds/{path}.ogg")
        file = ASSETS / "objects" / found["hash"][:2] / found["hash"] if found else None
    if file is None or not file.exists():
        print("no sound", name)
        return np.zeros(1, np.float32)
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(file), "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32)


def mix(folder, seconds):
    out = np.zeros((int(seconds * SR) + SR * 12, 2), np.float32)
    count = 0
    for line in open(folder / "sounds.tsv", encoding="utf-8"):
        at, name, volume, pitch, x, y, z, ex, ey, ez, yaw, kind = line.rstrip("\n").split("\t")
        volume, pitch, kind = float(volume), float(pitch), kind.strip()
        if name.startswith("minecraft:music") or volume <= 0:
            continue
        way = np.array([float(x) - float(ex), float(y) - float(ey), float(z) - float(ez)])
        far = np.linalg.norm(way) if kind == "there" else 0.0
        loud = min(volume, 1.0) * max(0.0, 1.0 - far / (16.0 * max(volume, 1.0)))
        if loud < 0.004:
            continue
        s = load(name)
        s = np.interp(np.arange(0, len(s) - 1, pitch), np.arange(len(s)), s) if abs(pitch - 1) > 0.004 else s
        a = np.radians(float(yaw))
        right = (-np.cos(a) * way[0] - np.sin(a) * way[2]) / max(far, 1e-6) * min(1.0, far / 4.0) * 0.6 if far > 0 else 0.0
        start = int(float(at) * SR)
        s = s[:max(0, len(out) - start)] * loud
        out[start:start + len(s), 0] += s * np.sqrt((1 - right) / 2) * 1.414
        out[start:start + len(s), 1] += s * np.sqrt((1 + right) / 2) * 1.414
        count += 1
    out = out[:int(seconds * SR)]
    # what is loudest for a moment is held back, as a player's own ears would
    block = SR // 100
    peaks = np.abs(out[:len(out) // block * block]).reshape(-1, block, 2).max(axis=(1, 2))
    from_all = np.sqrt(np.mean(out ** 2))
    gain = 0.11 / max(from_all, 1e-6)
    want = np.minimum(1.0, 0.85 / np.maximum(peaks * gain, 1e-6))
    held = want.copy()
    for i in range(len(held) - 2, -1, -1):
        held[i] = min(held[i], held[i + 1] + 0.12)
    for i in range(1, len(held)):
        held[i] = min(held[i], held[i - 1] + 0.012)
    g = np.interp(np.arange(len(out)), np.arange(len(held)) * block + block / 2, held)
    print(count, "sounds, gain", round(float(gain), 2), "held back to", round(float(held.min()), 2))
    return np.clip(out * (g * gain)[:, None], -0.98, 0.98).astype(np.float32)


def main():
    folder, target = Path(sys.argv[1]), sys.argv[2]
    megabytes = float(sys.argv[3]) if len(sys.argv) > 3 else 0
    parts = [tuple(float(t) for t in p.split("-")) for p in sys.argv[4].split(",")] if len(sys.argv) > 4 else None
    film = folder / "film.mkv"
    seconds = float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(film)], capture_output=True, text=True, check=True).stdout)
    sound = mix(folder, seconds)
    with tempfile.TemporaryDirectory(dir=folder) as tmp:
        wav = os.path.join(tmp, "a.f32")
        films = ["-i", str(film)]
        if parts:
            pieces, chain, films = [], [], []
            for i, (a, b) in enumerate(parts):
                p = sound[int(a * SR):int(b * SR)].copy()
                n = int(FADE * SR)
                p[:n] *= np.linspace(0, 1, n)[:, None]
                p[-n:] *= np.linspace(1, 0, n)[:, None]
                pieces.append(p)
                films += ["-threads", "1", "-ss", str(a), "-t", f"{b - a:.3f}", "-i", str(film)]  # one each: to split one would keep all of it in memory
                chain.append(f"[{i}:v]setpts=PTS-STARTPTS,fade=in:0:4,fade=out:st={b - a - 0.13:.3f}:d=0.13[v{i}]")
            sound = np.concatenate(pieces)
            chain.append("".join(f"[v{i}]" for i in range(len(parts))) + f"concat=n={len(parts)}:v=1,format=yuv420p[v]")
            seconds = sum(b - a for a, b in parts)
            video = ["-filter_complex", ";".join(chain), "-map", "[v]", "-map", f"{len(parts)}:a"]
        else:
            video = ["-map", "0:v", "-map", "1:a", "-pix_fmt", "yuv420p"]
        (sound * 0.75).astype(np.float32).tofile(wav)  # aac swings a little higher than what it is given
        rate = f"{int(megabytes * 8000 / seconds - 135)}k" if megabytes else None
        size = ["-b:v", rate, "-maxrate", f"{int(rate[:-1]) * 2}k", "-bufsize", f"{int(rate[:-1]) * 4}k"] if rate else ["-crf", "22"]
        subprocess.run(["ffmpeg", "-v", "error", "-y", *films, "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", wav, *video, "-c:v", "libx264", "-preset", "medium", *size,
                        "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", "-shortest", target], check=True)
    print(target, f"{seconds:.1f} s", round(os.path.getsize(target) / 1e6, 1), "MB")


if __name__ == "__main__":
    main()
