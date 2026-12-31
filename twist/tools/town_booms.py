"""town_booms.py <film.mp4> <boom> <last sound> <out.mp4>: "In this town": one boom each time a ray in the interview turns red, and many on top of each other when the sheep comes; the last sound ends with the film and is louder than all the others. The pictures stay as they are."""
import subprocess, sys
import numpy as np

RATE = 48000
RED = [9.0, 9.4, 10.65, 10.8]  # No. 10, No. 7, No. 10, No. 7: when their state in t_press.tsv becomes 1
SHEEP, END = 14.65, 18.1  # from the sheep to the end, on top of each other, faster and faster
APART = .105, .06  # seconds between two of them, at first and at the end
LOUD = -10  # dB, the highest point of a boom
UNDER = -11  # dB: how far all the others go down under the last sound
TAIL = .4  # seconds: how fast each one of these goes away, so that one still hears every hit


def sheep():
    t = SHEEP
    while t < END - .04:
        yield t
        t += np.interp(t, [SHEEP + .6, END], APART)


def sound(file):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", file, "-vn", "-ac", "2", "-ar", str(RATE), "-f", "f32le", "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


if __name__ == "__main__":
    film, boom = sound(sys.argv[1]), sound(sys.argv[2])
    loud = np.abs(boom).max(1)
    boom = boom[max(0, np.nonzero(loud > .03)[0][0] - 48):]  # begins at once
    boom *= 10 ** (LOUD / 20) / loud.max()
    for k, at in enumerate(RED):
        a, i = boom.copy(), int(at * RATE)
        if k + 1 < len(RED):  # the next one takes its place
            n, fade = int((RED[k + 1] - at) * RATE), 960
            if n < len(a):
                a = a[:n]
                a[-fade:] *= np.linspace(1, 0, fade)[:, None]
        a = a[:len(film) - i]
        film[i:i + len(a)] += a
    short = boom * np.exp(-np.arange(len(boom)) / RATE / TAIL)[:, None]
    for at in sheep():
        i = int(at * RATE)
        a = short[:len(film) - i] * np.interp(at, [15.4, 16], [1, 1.4])  # louder when the voice has ended
        film[i:i + len(a)] += a
    last = sound(sys.argv[3])
    on = np.nonzero(np.abs(last).max(1) > .02)[0]
    last = last[on[0]:on[-1] + 1]
    last[-240:] *= np.linspace(1, 0, 240)[:, None]
    last = np.tanh(last / np.sqrt((last ** 2).mean()) * .42) * .86  # loud and dense
    i = min(len(film), int(END * RATE)) - len(last) - 480
    film *= 10 ** (np.interp(np.arange(len(film)), [i - 1440, i], [0, UNDER]) / 20)[:, None].astype(np.float32)
    film[i:i + len(last)] += last
    print("the last sound: %.2f-%.2f s" % (i / RATE, (i + len(last)) / RATE))
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", sys.argv[1], "-f", "f32le", "-ar", str(RATE), "-ac", "2", "-i", "-", "-map", "0:v", "-map", "1:a", "-c:v", "copy",
                    "-af", "alimiter=limit=.84:attack=2:release=60:level=false:latency=1", "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart", sys.argv[4]], input=film.astype(np.float32).tobytes(), check=True)
