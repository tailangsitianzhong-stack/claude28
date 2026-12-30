"""One of the game's sounds each time his armour changes: sounds.py <video of edit.py> <music> <sound.ogg> <pickup|anvil> <out.mp4>

The sounds are the game's own files, as high as the game plays them; the music steps back a little for each of them.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np

import edit as E

R = 48000
VIDEO, MUSIC, OGG, KIND, OUT = sys.argv[1:6]
# the game picks a height between .6 and 3.4 for a thing that is picked up, here it climbs; an anvil that is put down always has .8
HIGH = np.linspace(1.15, 1.75, 6) if KIND == "pickup" else np.full(6, .8)
LOUD, BACK, HOLD = dict(pickup=(1.0, .26, .05), anvil=(.80, .50, .16))[KIND]


def read(path, high=1.0):
    f = ["-af", f"asetrate={round(44100 * high)},aresample={R}"] if high != 1 else []
    a = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), *f, "-f", "f32le", "-ac", "1" if high != 1 else "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32)


d = Path(tempfile.mkdtemp())
E.sound(MUSIC, d / "music.wav", 0)
x = read(d / "music.wav").reshape(-1, 2).copy()
at = [E.DROP + c["at"][0] * E.BEAT for c in E.CUTS if "rank" in c]
gain, extra = np.ones(len(x)), np.zeros(len(x))
for i, (t, high) in enumerate(zip(at, HIGH)):
    s = read(OGG, high)
    s = s[np.argmax(np.abs(s) > .05 * np.abs(s).max()):] / np.abs(s).max()  # its first noise falls on the change
    n = round(t * R)
    if i + 1 < len(at):  # it is over when the next one comes
        k = round((at[i + 1] - t) * R)
        s = s[:k] * np.clip((k - np.arange(min(k, len(s)))) / (.03 * R), 0, 1)
    s = s[:len(x) - n]
    extra[n:n + len(s)] += s * LOUD * (1.15 if i + 1 == len(at) else 1)
    q = (np.arange(len(x)) - n) / R
    gain = np.minimum(gain, 1 - (1 - BACK) * np.clip(1 + q / .008, 0, 1) * np.clip(1 - (q - HOLD) / .10, 0, 1))
x = x * gain[:, None] + extra[:, None]
# nothing louder than full: turned down smoothly, a moment before
w = round(.004 * R)
p = np.abs(x).max(1)
p = np.lib.stride_tricks.sliding_window_view(np.pad(p, w), 2 * w + 1).max(1)
g = np.convolve(np.pad(np.minimum(1, .97 / np.maximum(p, 1e-6)), w, mode="edge"), np.ones(2 * w + 1) / (2 * w + 1), "valid")
x = x * g[:, None]
print("at", [round(t, 3) for t in at], "loudest", round(float(np.abs(x).max()), 3), "most turned down", round(float(g.min()), 2))
subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s24le", str(d / "all.wav")], input=x.astype(np.float32).tobytes(), check=True)
sys.exit(subprocess.call(["ffmpeg", "-y", "-v", "error", "-i", VIDEO, "-i", str(d / "all.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-t", f"{E.END:.4f}", "-movflags", "+faststart", OUT]))
