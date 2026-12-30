"""The game's own sounds when his armour changes: sounds.py <video of edit.py> <music> <folder with sounds> <which set> <out.mp4>

The folder holds files of the game, `/` in their names written as `__` (item__armor__equip_iron3.ogg). The music steps back a little for each change.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np

import edit as E

R = 48000
A, B = "item__armor__equip_", "block__smithing_table__smithing_table"
HAMMER = [(B + n, h, 1) for n, h in (("2", .92), ("3", 1), ("2", 1), ("1", 1), ("2", 1.1))]
WORN = ["iron3", "leather2", "diamond1", "chain1", "leather1"]
SMASH = "item__mace__smash_ground_heavy"
# for each of the six changes: sound, how high, how loud; several at once if one likes
SETS = dict(
    pickup=[[("random__pop", h, 1.3)] for h in np.linspace(1.15, 1.75, 6)],
    anvil=[[("random__anvil_land", .8, 1)]] * 6,
    worn=[[(A + n, 1, 1.15)] for n in WORN] + [[(A + "netherite1", .9, 1.3)]],
    hammer=[[h] for h in HAMMER] + [[(B + "2", .85, 1.2), ("random__anvil_land", .8, .45)]],
    mace=[[(f"entity__player__attack__crit{1 + i % 3}", 1 + .04 * i, 1.1)] for i in range(5)] + [[(SMASH, 1, 1.3)]],
    forge=[[(h[0], h[1], .85), (A + n, 1, .7)] for h, n in zip(HAMMER, WORN)] + [[(SMASH, 1, 1.0), (A + "netherite1", .9, .7), ("mob__ghast__fireball4", 1, .55)]],
)


def read(path, high=None):
    f = ["-af", f"aresample=44100,asetrate={round(44100 * high)},aresample={R}"] if high else []
    a = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), *f, "-f", "f32le", "-ac", "1" if high else "2", "-ar", str(R), "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(a, np.float32)


def blow(name, high, loud):
    """As loud as the others at its loudest, and beginning just before that."""
    s = read(SOUNDS / f"{name}.ogg", high)
    e = np.sqrt(np.convolve(s ** 2, np.ones(480) / 480, "same"))
    n = max(0, int(np.argmax(e > .5 * e.max())) - 100)
    s = s[n:] / e.max() * .42 * loud
    s = .85 * np.tanh(s / .85)  # a single needle must not press everything else down
    k = min(96, len(s))
    s[:k] *= np.linspace(0, 1, k)
    return s


if __name__ == "__main__":
    VIDEO, MUSIC, SOUNDS, SET, OUT = sys.argv[1:6]
    SOUNDS = Path(SOUNDS)
    back, hold = (.26, .05) if SET == "pickup" else (.22, .11)
    d = Path(tempfile.mkdtemp())
    E.sound(MUSIC, d / "music.wav", 0)
    x = read(d / "music.wav").reshape(-1, 2).copy()
    at = [E.DROP + c["at"][0] * E.BEAT for c in E.CUTS if "rank" in c]
    gain, extra = np.ones(len(x)), np.zeros(len(x))
    for i, t in enumerate(at):
        n, last = round(t * R), i + 1 == len(at)
        room = len(x) - n if last else round((at[i + 1] - t) * R)
        for one in SETS[SET][i]:
            s = blow(*one)[:room]
            s = s * np.clip((min(room, 1.3 * R) - np.arange(len(s))) / ((.35 if last else .03) * R), 0, 1)
            extra[n:n + len(s)] += s
        q = (np.arange(len(x)) - n) / R
        gain = np.minimum(gain, 1 - (1 - back) * np.clip(1 + q / .008, 0, 1) * np.clip(1 - (q - hold * (1.6 if last else 1)) / .12, 0, 1))
    x = x * gain[:, None] + extra[:, None]
    # nothing louder than full: turned down smoothly, a moment before
    w = round(.004 * R)
    p = np.abs(x).max(1)
    p = np.lib.stride_tricks.sliding_window_view(np.pad(p, w), 2 * w + 1).max(1)
    g = np.convolve(np.pad(np.minimum(1, .97 / np.maximum(p, 1e-6)), w, mode="edge"), np.ones(2 * w + 1) / (2 * w + 1), "valid")
    x = x * g[:, None]
    print(SET, "loudest", round(float(np.abs(x).max()), 3), "most turned down", round(float(g[round(12.6 * R):round(14.6 * R)].min()), 2))
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ac", "2", "-ar", str(R), "-i", "-", "-c:a", "pcm_s24le", str(d / "all.wav")], input=x.astype(np.float32).tobytes(), check=True)
    sys.exit(subprocess.call(["ffmpeg", "-y", "-v", "error", "-i", VIDEO, "-i", str(d / "all.wav"), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k", "-t", f"{E.END:.4f}", "-movflags", "+faststart", OUT]))
