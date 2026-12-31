"""town_booms.py <film.mp4> <sound> <out.mp4> [dB]: "In this town": one boom each time a ray in the interview turns red, and many on top of each other when the sheep comes. The pictures stay as they are."""
import subprocess, sys
import numpy as np

RATE = 48000
RED = [9.0, 9.4, 10.65, 10.8]  # No. 10, No. 7, No. 10, No. 7: when their state in t_press.tsv becomes 1
SHEEP = [14.65 + .11 * k for k in range(6)]  # "is the town's", the last one with "SHEEP"
LOWER = 0  # dB, against those in the interview


def sound(file):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", file, "-vn", "-ac", "2", "-ar", str(RATE), "-f", "f32le", "-"], stdout=subprocess.PIPE, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


if __name__ == "__main__":
    film, boom = sound(sys.argv[1]), sound(sys.argv[2])
    loud = np.abs(boom).max(1)
    boom = boom[max(0, np.nonzero(loud > .03)[0][0] - 48):]  # begins at once
    boom *= 10 ** (float(sys.argv[4] if len(sys.argv) > 4 else -10) / 20) / loud.max()
    for k, at in enumerate(RED):
        a, i = boom.copy(), int(at * RATE)
        if k + 1 < len(RED):  # the next one takes its place
            n, fade = int((RED[k + 1] - at) * RATE), 960
            if n < len(a):
                a = a[:n]
                a[-fade:] *= np.linspace(1, 0, fade)[:, None]
        a = a[:len(film) - i]
        film[i:i + len(a)] += a
    for at in SHEEP:
        a, i = boom * 10 ** (LOWER / 20), int(at * RATE)
        a = a[:len(film) - i]
        film[i:i + len(a)] += a
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", sys.argv[1], "-f", "f32le", "-ar", str(RATE), "-ac", "2", "-i", "-", "-map", "0:v", "-map", "1:a", "-c:v", "copy",
                    "-af", "alimiter=limit=.84:attack=2:release=60:level=false:latency=1", "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart", sys.argv[3]], input=film.astype(np.float32).tobytes(), check=True)
