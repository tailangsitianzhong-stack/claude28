"""didi_voice.py <folder of the voice> <out folder>: "All of them": speaks the three lines, with a melody.

The voice of "In this town", a little younger and with more life in it: two voices mixed, played faster, and the way it goes up and down made wider; every piece has its own pace, height and loudness, as somebody has who cannot believe it.
Needs kokoro-onnx (model.onnx and voices.bin, free, Apache 2.0), praat-parselmouth, soundfile, ffmpeg. Writes <line>.wav for each line."""
import subprocess, sys
from pathlib import Path
import numpy as np
import parselmouth
import soundfile as sf
from kokoro_onnx import Kokoro
from parselmouth.praat import call

R, FASTER = 48000, 1.30
LOW = -5.5  # half tones: deeper than this it would mumble
# words; speed; how much wider its melody is; where in it how many half tones are added; loudness; silence after it
LINES = {
    "world": [("What the hell", 1.0, 1.4, [(0, 1), (1, 4)], .9, 0), ("is going on with my world?!", .97, 1.5, [(0, 1), (.55, 2), (.75, 6), (1, 11)], 1.0, 0)],
    "cow": [("The cows!", .95, 1.5, [(0, 0), (1, 2)], .9, 0)],
    "pig": [("The pigs!", .95, 1.5, [(0, 1), (1, 3)], .95, 0)],
    "villager": [("The villagers!", .95, 1.5, [(0, 2), (1, 5)], 1.0, 0)],
    "golem": [("Even the iron golem?!", .9, 1.4, [(0, 2), (.6, 3), (1, 11)], 1.0, 0)],
    "all": [("They all", .8, 1.4, [(0, 1), (.5, 4), (1, 7)], 1.0, .1), ("turned into Diddy!", .84, 1.5, [(0, 0), (.5, 3), (.7, 6), (1, 2)], 1.05, 0)],
}


def melody(a, rate, wider, bends):
    """Moves the notes, not the pace."""
    snd = parselmouth.Sound(a.astype(np.float64), rate)
    how = call(snd, "To Manipulation", .01, 65, 420)
    tier = call(how, "Extract pitch tier")
    many = call(tier, "Get number of points")
    at = np.array([call(tier, "Get time from index", i + 1) for i in range(many)])
    f = np.array([call(tier, "Get value at index", i + 1) for i in range(many)])
    st = np.maximum(12 * np.log2(f / np.median(f)), -4) * wider + np.interp((at - at[0]) / (at[-1] - at[0]), *zip(*bends))
    new = np.median(f) * 2 ** (np.clip(st, LOW, 14) / 12)
    call(tier, "Remove points between", 0, snd.duration)
    for t, v in zip(at, new):
        call(tier, "Add point", t, v)
    call([how, tier], "Replace pitch tier")
    return call(how, "Get resynthesis (overlap-add)").values[0].astype(np.float32)


def speak(k, style, words, speed, wider, bends, loud, after):
    a, rate = k.create(words, voice=style, speed=speed, lang="en-us")
    on = np.nonzero(np.abs(a) > .01)[0]
    a = melody(a[max(0, on[0] - 200):on[-1] + 1200], rate, wider, bends)
    a *= loud * .1 / np.sqrt((a[np.abs(a) > .01] ** 2).mean())
    n = int(len(a) * R / (rate * FASTER))
    return np.concatenate([np.interp(np.arange(n) * rate * FASTER / R, np.arange(len(a)), a), np.zeros(int(after * R))]).astype(np.float32)


if __name__ == "__main__":
    k = Kokoro(f"{sys.argv[1]}/model.onnx", f"{sys.argv[1]}/voices.bin")
    style = .6 * k.get_voice_style("am_adam") + .4 * k.get_voice_style("am_fenrir")
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    for name, parts in LINES.items():
        a = np.concatenate([speak(k, style, *p) for p in parts])
        sf.write(out / "raw.wav", a, R, subtype="FLOAT")
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", out / "raw.wav", "-af", "highpass=70,acompressor=threshold=-20dB:ratio=3:attack=4:release=80:makeup=2,volume=8dB,alimiter=limit=.84:level=false", "-ar", str(R), out / f"{name}.wav"], check=True)
        print("%-9s %.2f s" % (name, len(a) / R))
    (out / "raw.wav").unlink()
