"""karen_voice.py <folder of the voice> <out folder>: "In this town, everyone is AI": speaks every part and writes down when everything happens.

The folder has model.onnx and all.npz of Kokoro (free, Apache 2.0). Writes voice.wav, plan.tsv (what happens when, the takes of Karen.java read it), words.tsv (who says what when) and mouth.tsv (whether her mouth is open, sixty a second)."""
import subprocess, sys
from pathlib import Path
import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro

R = 48000
# voice, how much faster it is played (so it gets higher too), how fast it speaks, loudness
WHO = {"tells": ("am_adam", 1.36, 1.0, .1), "me": ("am_adam", 1.28, .95, .1), "pal": ("am_puck", 1.22, 1.0, .1), "stuck": ("am_puck", 1.05, .92, .09), "karen": ("bf_emma", .97, 1.2, .1)}


class Plan:
    def __init__(self, folder):
        self.k = Kokoro(f"{folder}/model.onnx", f"{folder}/all.npz")
        self.t = 0.0
        self.out = np.zeros(R * 90, np.float32)
        self.her = np.zeros(R * 90, np.float32)
        self.marks, self.words = [], []

    def mark(self, name, at=None):
        self.marks.append((name, self.t if at is None else at))

    def speak(self, words, who, speed=1.0):
        voice, faster, slow, loud = WHO[who]
        a, rate = self.k.create(words, voice=voice, speed=slow * speed, lang="en-gb" if voice[0] == "b" else "en-us")
        on = np.nonzero(np.abs(a) > .01)[0]
        a = a[max(0, on[0] - 200):on[-1] + 1000]
        a = a * loud / np.sqrt((a[np.abs(a) > .01] ** 2).mean())
        n = int(len(a) * R / (rate * faster))
        return np.interp(np.arange(n) * rate * faster / R, np.arange(len(a)), a).astype(np.float32)

    def say(self, who, text, after=0.0, name=None, speed=1.0, spoken=None, gain=1.0):
        """text: | where the words on the picture change. The time goes on to its end."""
        self.t += after
        a = self.speak(spoken or text.replace("|", " "), who, speed) * gain
        i = int(self.t * R)
        self.out[i:i + len(a)] += a
        if who == "karen":
            self.her[i:i + len(a)] += a
        parts = [p.strip() for p in text.split("|")]
        long_ = [len(p) + 2 for p in parts]
        for j, p in enumerate(parts):
            self.words.append((self.t + len(a) / R * sum(long_[:j]) / sum(long_), self.t + len(a) / R, who, p))
        if name:
            self.mark(name)
        self.t += len(a) / R
        if name:
            self.mark(name + "_end")

    def wait(self, s):
        self.t += s


def story(p):
    p.mark("start", 0)
    p.t = .12
    p.say("tells", "In this town,|everyone is AI.")
    p.t = max(p.t + .5, 2.6)
    p.mark("cow")
    p.mark("turns", p.t + .75)
    p.wait(1.8)
    p.mark("friend")
    p.say("tells", "Even my friends.", .1)
    p.say("me", "bro, I fell in lava.", .3, "lava")
    p.say("pal", "Great question!|You're absolutely right!", .15, "right")
    p.say("me", "...what?", .35, "what", spoken="what?")
    p.say("stuck", "You've reached|your free friendship limit.", .35, "stuck")
    p.wait(.7)
    p.mark("call")
    p.say("tells", "Even job interviews.", .1)
    p.say("karen", "Hi, I'm Karen,|from the Town Library.", .25, "hi")
    p.say("karen", "So, why do you|want to work here?", .2, "why")
    p.wait(.55)
    p.mark("blink1")
    p.say("me", "sorry.", 1.3, "sorry1")
    p.say("karen", "That's... fine.|Do you like books?", .45, "fine")
    p.wait(.5)
    p.mark("blink2")
    p.say("me", "sorry.", 1.3, "sorry2")
    p.say("karen", "Did you just|burn my books?", .4, "burn")
    p.say("me", "I blinked.", .4, "blinked")
    p.say("karen", "Then stop blinking!", .35, "stop", 1.05)
    p.say("me", "I can't.", .45, "cant")
    p.wait(.2)
    p.mark("blink3")
    p.wait(2.3)
    p.say("karen", "Do.", 0, "do", .8, gain=.9)
    p.say("karen", "Not.", .4, None, .8, gain=.9)
    p.say("karen", "Blink.", .4, "blink", .8, gain=.95)
    p.wait(.25)
    p.mark("stare")
    p.wait(3.7)
    p.mark("relief")
    p.say("karen", "Good.", .1, "good", .85)
    p.say("karen", "You're hired!", .45, "hired")
    p.say("me", "oh, thank you.", .4, "thanks")
    p.wait(.25)
    p.mark("blink4")
    p.wait(.5)
    p.mark("white")
    p.wait(.8)
    p.mark("end")


if __name__ == "__main__":
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    p = Plan(sys.argv[1])
    story(p)
    n = int(p.t * R)
    sf.write(out / "raw.wav", p.out[:n], R, subtype="FLOAT")
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", out / "raw.wav", "-af", "highpass=70,acompressor=threshold=-20dB:ratio=3:attack=4:release=80:makeup=2,volume=7dB,alimiter=limit=.84:level=false:latency=1", "-ac", "2", "-c:a", "pcm_s24le", out / "voice.wav"], check=True)
    (out / "plan.tsv").write_text("".join("%s\t%.3f\n" % m for m in p.marks))
    (out / "words.tsv").write_text("".join("%.3f\t%.3f\t%s\t%s\n" % w for w in p.words))
    step = R // 60
    e = np.array([np.sqrt((p.her[i * step:(i + 2) * step] ** 2).mean()) for i in range(int(p.t * 60) + 1)])
    is_open = e > .035
    for i in range(len(e)):  # no mouth moves faster than ten times a second
        is_open[i] = is_open[i // 6 * 6]
    (out / "mouth.tsv").write_text("".join("%d\n" % v for v in is_open))
    print("%.2f s" % p.t)
