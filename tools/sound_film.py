#!/usr/bin/env python3
"""
Makes films with sound out of what SoundClientTest wrote down with DR_SOUND_FRAMES=1, so that one can hear each sound with
the motion it belongs to. Only the mod's own sounds are in them.

  tools/sound_film.py <run directory of the client tests> <output directory> [scene ...]
"""
import glob, os, subprocess, sys, tempfile
import numpy as np

SR = 44100
SOUNDS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/assets/delversrealm/sounds")


def load(name, pitch):
    path = os.path.join(SOUNDS, name.split(":", 1)[1] + ".ogg")
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32)
    at = np.arange(0, len(x) - 1, pitch)
    return np.interp(at, np.arange(len(x)), x)


def film(log, pictures, out):
    lines = [l.rstrip("\n").split("\t") for l in open(log, encoding="utf-8")]
    scene, ear = lines[0][0], np.array([float(v) for v in lines[0][1:4]])
    shots = [(l[0], int(l[1])) for l in lines[1:] if len(l) == 2]
    heard = [l for l in lines[1:] if len(l) == 8 and l[1].startswith("delversrealm:")]
    length = shots[-1][1] / 20 + 1.5
    mix = np.zeros((int(length * SR) + SR * 6, 2))
    for tick, _, name, volume, pitch, x, y, z in heard:
        volume, way = float(volume), np.array([float(x), float(y), float(z)]) - ear
        loud = min(volume, 1.0) * max(0.0, 1.0 - np.linalg.norm(way) / (16.0 * max(volume, 1.0)))
        s = load(name, float(pitch)) * loud
        start = int(int(tick) / 20 * SR)
        mix[start:start + len(s)] += s[:len(mix) - start, None]
    mix = mix[:int(length * SR)]
    mix = np.tanh(mix / max(1.0, np.abs(mix).max() / 1.2))
    with tempfile.TemporaryDirectory() as tmp:
        wav, text = os.path.join(tmp, "a.f32"), os.path.join(tmp, "list.txt")
        mix.astype(np.float32).tofile(wav)
        with open(text, "w") as f:
            for i, (name, tick) in enumerate(shots):
                path = glob.glob(os.path.join(pictures, f"*_{name}.png"))[0]
                after = shots[i + 1][1] if i + 1 < len(shots) else tick + 30
                f.write(f"file '{path}'\nduration {max(after - tick, 0) / 20:.3f}\n")
            f.write(f"file '{path}'\n")  # or the last one is gone at once
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", text, "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", wav, "-vf", "fps=20,scale=854:-2,format=yuv420p",
                        "-c:v", "libx264", "-crf", "23", "-preset", "fast", "-c:a", "aac", "-b:a", "128k", "-shortest", os.path.join(out, scene + ".mp4")], check=True)
    print(scene, f"{length:.1f}s", len(heard), "sounds")


if __name__ == "__main__":
    run, out, only = sys.argv[1], sys.argv[2], sys.argv[3:]
    os.makedirs(out, exist_ok=True)
    for log in sorted(glob.glob(os.path.join(run, "sounds_*.tsv"))):
        if not only or os.path.basename(log)[7:-4] in only:
            film(log, os.path.join(run, "screenshots"), out)
