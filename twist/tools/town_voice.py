"""town_voice.py <folder of the voice> <out.wav>: "In this town": speaks the story. The flat machine voice of such stories: a deep voice played faster, so that it gets higher too.

The folder has model.onnx and voices.bin of Kokoro (free, Apache 2.0); needs kokoro-onnx, soundfile, ffmpeg."""
import subprocess, sys
import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro

FASTER = 1.36  # 1.3 to 1.4; it then speaks at about 168 Hz
LONG = 18.1
LINES = [(.12, "In this town, you can see where everyone is looking."),
         (3.22, "So nobody can cheat on a test."),
         (5.92, "Boyfriends are never safe."),
         (8.62, "And in interviews, everyone knows what you're really looking at."),
         (12.8, "But the one everyone looks at the most,"),
         (14.68, "is the town's sheep.")]

if __name__ == "__main__":
    k = Kokoro(f"{sys.argv[1]}/model.onnx", f"{sys.argv[1]}/voices.bin")
    out = None
    for at, words in LINES:
        a, rate = k.create(words, voice="am_adam", speed=1.0, lang="en-us")
        loud = np.nonzero(np.abs(a) > .01)[0]
        a = a[max(0, loud[0] - 240):loud[-1] + 1200]
        a = a * .1 / np.sqrt((a[np.abs(a) > .01] ** 2).mean())
        fast = int(rate * FASTER)
        if out is None:
            out = np.zeros(int(LONG * fast), np.float32)
        i = int(at * fast)
        out[i:i + len(a)] += a
        print("%.2f-%.2f %s" % (at, at + len(a) / fast, words))
    sf.write(sys.argv[2] + ".raw.wav", out, fast, subtype="FLOAT")
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", sys.argv[2] + ".raw.wav", "-af", "highpass=70,acompressor=threshold=-20dB:ratio=3:attack=4:release=80:makeup=2,volume=8dB,alimiter=limit=.84:level=false,aresample=48000", "-ac", "2", sys.argv[2]], check=True)
