"""match_voice.py <folder of the voice> <out.wav>: "one against one": "Bro, it's just foot-", cut off in the middle of the word. The voice is the one of didi_voice.py, a little unsure, trying to laugh about it."""
import subprocess, sys
import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro
from didi_voice import R, speak

k = Kokoro(f"{sys.argv[1]}/model.onnx", f"{sys.argv[1]}/voices.bin")
style = .6 * k.get_voice_style("am_adam") + .4 * k.get_voice_style("am_fenrir")
a = speak(k, style, "Bro, it's just football!", .8, 1.35, [(0, 5), (.2, 1), (.45, 4), (.65, 2), (.8, 6), (1, 4)], 1., 0)
on = np.abs(a) > .02
e = np.sqrt(np.convolve(a ** 2, np.ones(480) / 480, "same"))
raw = sys.argv[2] + ".raw.wav"
sf.write(raw, a, R, subtype="FLOAT")
subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", raw, "-af", "highpass=70,acompressor=threshold=-20dB:ratio=3:attack=4:release=80:makeup=2,volume=8dB,alimiter=limit=.84:level=false", "-ar", str(R), sys.argv[2]], check=True)
print("%.2f s" % (len(a) / R), " ".join("%.0f" % (1000 * v) for v in e[::R // 50]))
