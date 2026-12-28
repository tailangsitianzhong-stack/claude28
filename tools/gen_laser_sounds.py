#!/usr/bin/env python3
"""Makes the sounds of Laser Dodge (lasers/), with the kit of tools/sounds. No bells and no single high notes: they sound like toys."""
import json, os, subprocess, sys, zlib
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "sounds"))
import numpy as np
import kit, keen
from kit import air, band, clock, curve, fall, mix, noise, rise, tone, unit

ASSETS = os.path.join(HERE, "../lasers/src/main/resources/assets/laserdodge")
S = {}


def sound(name, loud, ja, en):
    def add(make):
        S[name] = (make, loud, ja, en)
        return make
    return add


def buzz(sec, pitch, open_=6.0):
    """A synthetic beam: a few saws a little apart, through a filter that sits some octaves above them."""
    path = pitch if isinstance(pitch, np.ndarray) else np.full(kit.size(sec), float(pitch))
    x = sum(tone(sec, path * d, "saw") for d in (0.993, 1.0, 1.008)) / 3.0
    return unit(band(x, 60.0, float(path.max()) * open_, 2))


def chord(sec, notes, decay, attack=0.004):
    return sum(buzz(sec, n, 5.0) for n in notes) / len(notes) * fall(sec, attack, decay)


@sound("count", -16.0, "カウントダウン", "Countdown")
def count():
    return mix((0, 1.0, chord(0.22, (330, 660), 0.05)), (0, 0.5, keen.punch(260, 130, 0.03)))


@sound("go", -12.5, "スタート", "Go")
def go():
    return mix((0, 1.0, chord(0.7, (330, 660, 990), 0.20)), (0, 0.8, keen.punch(240, 70, 0.06)), (0, 0.35, keen.hiss(0.5, 2000, 9000, 0.002, 0.10)))


@sound("launch", -17.0, "レーザーが来る", "A laser comes")
def launch():
    sec = 0.42
    return mix((0, 1.0, buzz(sec, curve(sec, (0, 420), (0.07, 900), (sec, 210), log=True), 5.0) * fall(sec, 0.006, 0.12)), (0, 0.35, air(sec, 3200.0, 0.8) * fall(sec, 0.004, 0.05)))


@sound("pass", -14.0, "レーザーが通り過ぎる", "A laser passes")
def pass_():
    sec = 0.55
    shape = kit.bump(sec, 0.15, 0.32)
    return mix((0, 0.8, buzz(sec, curve(sec, (0, 190), (0.15, 175), (sec, 105), log=True), 9.0) * shape), (0, 0.8, keen.whoosh(sec, 0.15, 500, 3000)))


@sound("net", -14.5, "レーザー網が来る", "A net of lasers comes")
def net():
    sec = 0.9
    return mix((0, 1.0, buzz(sec, curve(sec, (0, 110), (0.25, 165), (sec, 110), log=True), 14.0) * fall(sec, 0.04, 0.35)), (0, 0.4, keen.crackle(sec, 120.0) * fall(sec, 0.02, 0.35)))


@sound("spin", -16.0, "回転レーザーが回る", "A laser turns")
def spin():
    sec = 4.4
    t = clock(sec)
    beat = 0.45 + 0.55 * (0.5 - 0.5 * np.cos(2 * np.pi * t / 1.1)) ** 1.5
    edge = np.minimum(1.0, np.minimum(t / 0.2, (sec - t) / 0.5))
    return mix((0, 1.0, buzz(sec, 92.0, 11.0) * beat * edge), (0, 0.4, air(sec, 1500.0, 0.7) * beat * edge))


@sound("charge", -13.0, "極太ビームのチャージ", "The giant beam charges")
def charge():
    sec = 1.4
    grows = rise(sec, 1.8)
    return mix((0, 1.0, buzz(sec, curve(sec, (0, 80), (sec, 520), log=True), 8.0) * grows), (0, 0.5, keen.crackle(sec, 220.0) * grows), (0, 0.3, air(sec, curve(sec, (0, 800), (sec, 5000), log=True), 0.6) * grows))


@sound("fire", -8.0, "極太ビーム", "The giant beam fires")
def fire():
    sec = 1.2
    return mix((0, 1.0, keen.boom(sec, 190, 42, 0.32)), (0, 0.8, buzz(sec, curve(sec, (0, 150), (sec, 70), log=True), 16.0) * fall(sec, 0.003, 0.35)), (0, 0.6, air(sec, curve(sec, (0, 5200), (sec, 900), log=True), 1.0) * fall(sec, 0.002, 0.28)),
               (0, 0.7, keen.snap()))


@sound("dodge", -19.0, "よけた", "Dodged")
def dodge():
    return mix((0, 1.0, chord(0.18, (520, 780), 0.035)), (0.045, 0.8, chord(0.18, (780, 1040), 0.04)))


@sound("level", -13.5, "レベルアップ", "Level up")
def level():
    return mix(*[(i * 0.075, 0.8, chord(0.5 if i == 3 else 0.2, (n, n * 1.5), 0.15 if i == 3 else 0.06)) for i, n in enumerate((330, 415, 495, 660))], (0.225, 0.4, keen.hiss(0.4, 2500, 9000, 0.004, 0.09)))


@sound("last", -11.0, "最後の1本の警報", "Alarm for the last one")
def last():
    one = lambda: chord(0.42, (147, 220, 311), 0.16, 0.01)
    return mix(*[(i * 0.36, 1.0, one()) for i in range(3)], *[(i * 0.36, 0.7, keen.boom(0.4, 130, 50, 0.10)) for i in range(3)])


@sound("hit", -7.5, "レーザーに当たる", "Hit by a laser")
def hit():
    sec = 1.0
    return mix((0, 1.0, keen.blow(0.7)), (0, 0.8, keen.crackle(sec, 300.0) * fall(sec, 0.001, 0.16)), (0, 0.6, buzz(sec, curve(sec, (0, 700), (0.25, 90), (sec, 55), log=True), 10.0) * fall(sec, 0.002, 0.18)), (0, 0.7, keen.boom(sec, 150, 40, 0.28)))


@sound("out", -13.0, "アウト", "Out")
def out():
    """Everything runs down, as when the power goes."""
    sec = 1.5
    return mix((0.12, 1.0, buzz(sec, curve(sec, (0, 330), (0.35, 250), (sec, 45), log=True), 6.0) * fall(sec, 0.01, 0.55)))


@sound("clear", -10.5, "クリア", "Clear")
def clear():
    parts = [(i * 0.11, 0.8, chord(0.3, (n, n * 1.26, n * 1.5), 0.08)) for i, n in enumerate((262, 262, 262))]
    parts += [(0.36, 1.0, chord(0.5, (349, 440, 523), 0.18)), (0.62, 1.2, chord(1.7, (392, 494, 587, 784), 0.6)), (0.62, 0.7, keen.boom(0.8, 150, 55, 0.2)), (0.62, 0.35, keen.sparkle(1.6, 120, 0.5))]
    return mix(*parts)


def rubber(sec, low, high, rate, bend=1.0):
    """A band of rubber: the pitch wobbles more slowly and less, and the throat of it opens and shuts with it."""
    t = clock(sec)
    wob = np.sin(2 * np.pi * rate * t) * np.exp(-t * 3.0) * bend
    path = curve(sec, (0, low), (sec * 0.35, high), (sec, (low * high) ** 0.5), log=True) * 2 ** (wob * 0.5)
    x = tone(sec, path, "saw") + 0.6 * tone(sec, path * 0.5, "sine")
    return unit(kit.moving(x, path * 3.0, 1.5))


@sound("stretch", -12.0, "スティーブが変形する", "Steve goes out of shape")
def stretch():
    sec = 0.55
    return mix((0, 1.0, rubber(sec, 120, 330, 13.0) * fall(sec, 0.012, 0.22)), (0, 0.25, air(sec, 1200.0, 0.8) * fall(sec, 0.03, 0.1)))


@sound("pop", -12.0, "スティーブが元に戻る", "Steve snaps back")
def pop():
    sec = 0.5
    t = clock(0.12)
    plop = tone(0.12, curve(0.12, (0, 240), (0.05, 760), (0.12, 900), log=True)) * fall(0.12, 0.003, 0.028)
    return mix((0, 1.0, unit(plop)), (0, 0.5, keen.punch(320, 110, 0.03)), (0.05, 0.45, rubber(sec, 200, 170, 15.0, 0.7) * fall(sec, 0.004, 0.13)))


@sound("look", -14.0, "ちらっと見る", "A glance")
def look():
    return mix((0, 1.0, keen.whoosh(0.35, 0.12, 700, 2600)), (0.13, 0.35, unit(rubber(0.3, 240, 420, 6.0, 0.4)) * fall(0.3, 0.01, 0.08)))


@sound("shock", -8.0, "二度見の衝撃", "A second look")
def shock():
    sec = 1.5
    return mix((0, 0.6, keen.whoosh(0.25, 0.09, 900, 4200)), (0.08, 1.0, keen.boom(sec, 170, 45, 0.30)), (0.08, 1.0, chord(sec, (98, 147, 208, 277), 0.45)), (0.08, 0.5, keen.snap()))


@sound("shrink", -12.0, "スティーブが縮む", "Steve shrinks")
def shrink():
    sec = 0.6
    path = curve(sec, (0, 200), (sec, 1150), log=True) * 2 ** (0.10 * np.sin(2 * np.pi * 17.0 * clock(sec)))
    x = tone(sec, path, "saw")
    return unit(kit.moving(x, path * 2.2, 1.3)) * fall(sec, 0.01, 0.35)


def write(path, what):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(what, f, ensure_ascii=False, indent="\t")
        f.write("\n")


if __name__ == "__main__":
    os.makedirs(ASSETS + "/sounds", exist_ok=True)
    for name, (make, loud, _, _) in S.items():
        kit.seed(zlib.crc32(name.encode()))
        x = keen.clear(make(), loud)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(kit.SR), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "5",
                        f"{ASSETS}/sounds/{name}.ogg"], input=x.astype(np.float32).tobytes(), check=True)
        f = np.abs(np.fft.rfft(x)) ** 2
        hz = np.fft.rfftfreq(len(x), 1 / kit.SR)
        print(f"{name:9} {len(x) / kit.SR:5.2f}s {kit.loudest(x):6.1f}dB  middle {hz[np.searchsorted(np.cumsum(f), f.sum() / 2)]:5.0f}Hz  peak {np.abs(x).max():.2f}")
    write(ASSETS + "/sounds.json", {n: {"subtitle": "subtitles.laserdodge." + n, "sounds": ["laserdodge:" + n]} for n in S})
    for lang, i in (("ja_jp", 2), ("en_us", 3)):
        path = f"{ASSETS}/lang/{lang}.json"
        words = {k: v for k, v in json.load(open(path, encoding="utf-8")).items() if not k.startswith("subtitles.")}
        words.update({"subtitles.laserdodge." + n: S[n][i] for n in S})
        write(path, words)
