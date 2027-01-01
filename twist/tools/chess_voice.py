"""chess_voice.py <folder of the voice> <out folder>: "if you larp at chess": the one who tells it, and the last word of the one with the white skin, who does not get to its end.

Needs what didi_voice.py needs."""
import subprocess, sys
from pathlib import Path
import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro
from didi_voice import R, melody

TELLS, IS = 1.36, 1.30  # how much faster they are played


def said(k, style, words, speed):
    a, rate = k.create(words, voice=style, speed=speed, lang="en-us")
    on = np.nonzero(np.abs(a) > .01)[0]
    return a[max(0, on[0] - 200):on[-1] + 1200], rate


def at(a, rate, faster):
    a = a * .1 / np.sqrt((a[np.abs(a) > .01] ** 2).mean())
    n = int(len(a) * R / (rate * faster))
    return np.interp(np.arange(n) * rate * faster / R, np.arange(len(a)), a).astype(np.float32)


if __name__ == "__main__":
    k = Kokoro(f"{sys.argv[1]}/model.onnx", f"{sys.argv[1]}/voices.bin")
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    lines = {}
    a, rate = said(k, "am_adam", "In this town, if you larp at chess,", .74)
    lines["town"] = at(a, rate, TELLS)
    a, rate = said(k, "am_adam", "you explode.", .74)
    lines["explode"] = at(a, rate, TELLS)
    a, rate = said(k, .6 * k.get_voice_style("am_adam") + .4 * k.get_voice_style("am_fenrir"), "I hate larping.", .64)
    a = at(melody(a, rate, 1.25, [(0, 2), (.35, 3), (.6, 0), (1, -2)]), rate, IS)
    loud = np.sqrt(np.convolve(a ** 2, np.ones(960) / 960, "same"))  # the lips close for the p: there it ends
    i0, i1 = int(.5 * len(a)), int(.9 * len(a))
    i = i0 + int(np.argmin(loud[i0:i1]))
    print("the p at %.2f of %.2f s" % (i / R, len(a) / R))
    lines["hate"] = a[:i]
    for name, a in lines.items():
        sf.write(out / "raw.wav", a, R, subtype="FLOAT")
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", out / "raw.wav", "-af", "highpass=70,acompressor=threshold=-20dB:ratio=3:attack=4:release=80:makeup=2,volume=8dB,alimiter=limit=.84:level=false", "-ar", str(R), out / f"{name}.wav"], check=True)
        print("%-9s %.2f s" % (name, len(a) / R))
    (out / "raw.wav").unlink()
