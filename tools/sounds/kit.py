"""What the sound effects are made of: noise, resonances, oscillators and the materials built from them. Nothing here is a recording."""
import numpy as np

SR = 44100
_rng = np.random.default_rng(0)


def seed(number):
    """Every sound starts from its own number, so that making it again gives the same one."""
    global _rng
    _rng = np.random.default_rng(number)


def rnd(lo=0.0, hi=1.0, n=None):
    return _rng.uniform(lo, hi, n)


def size(sec):
    return max(1, int(round(sec * SR)))


def clock(sec):
    return np.arange(size(sec)) / SR


# ------------------------------------------------------------------ curves

def curve(sec, *points, log=False):
    """A line through (time, value) points; with log it bends the way pitch does."""
    at, value = zip(*points)
    if log:
        return np.exp(np.interp(clock(sec), at, np.log(value)))
    return np.interp(clock(sec), at, value)


def bump(sec, peak, wide=0.6):
    """Rises quickly to the peak and falls more slowly, as something that rushes past does."""
    t = clock(sec) + 0.012
    p = peak + 0.012
    return np.exp(-(np.log(t / p) / wide) ** 2)


def fall(sec, attack, decay):
    t = clock(sec)
    return np.minimum(1.0, t / max(attack, 1e-4)) * np.exp(-np.maximum(0.0, t - attack) / decay)


def rise(sec, power=2.2, release=0.02):
    """What a warning does: louder and louder until the blow falls, and then silent at once."""
    t = clock(sec) / sec
    return (0.12 + 0.88 * t ** power) * np.minimum(1.0, (1.0 - t) * sec / release) * np.minimum(1.0, t * sec / 0.03)


def wander(sec, rate, lo=0.0, hi=1.0):
    """Changes at random, about rate times a second, without jumps."""
    n = max(4, int(sec * rate) + 4)
    marks = rnd(lo, hi, n)
    x = np.linspace(0.0, n - 1.001, size(sec))
    i = x.astype(int)
    f = x - i
    f = f * f * (3 - 2 * f)
    return marks[i] * (1 - f) + marks[np.minimum(i + 1, n - 1)] * f


# ------------------------------------------------------------------ mixing

def mix(*parts):
    """Parts are arrays, or (time, gain, array)."""
    parts = [(0.0, 1.0, p) if isinstance(p, np.ndarray) else p for p in parts]
    out = np.zeros(max(int(round(at * SR)) + len(x) for at, _, x in parts))
    for at, gain, x in parts:
        start = int(round(at * SR))
        out[start:start + len(x)] += gain * x
    return out


def unit(x):
    return x / (np.abs(x).max() + 1e-9)


def level(make):
    """Every material is as loud as every other, so that the shares in a mix mean what they say."""
    def levelled(*a, **k):
        return unit(make(*a, **k))
    levelled.__doc__ = make.__doc__
    return levelled


def drive(x, much):
    """Pushes it into saturation: denser and louder without being higher."""
    return np.tanh(unit(x) * much) / np.tanh(much)


def pad(x, sec):
    n = size(sec)
    return x[:n] if len(x) >= n else np.concatenate([x, np.zeros(n - len(x))])


def room(x, sec=0.35, wet=0.18, dark=2500.0):
    """A short, dark echo of stone walls."""
    n = size(sec)
    tail = _rng.standard_normal(n) * np.exp(-np.arange(n) / SR / (sec / 5.0))
    tail[:size(0.008)] = 0.0
    tail = band(tail, 120.0, dark)
    tail /= np.sqrt((tail ** 2).sum()) + 1e-9
    total = len(x) + n
    m = 1 << int(np.ceil(np.log2(total)))
    echo = np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(tail, m), m)[:total]
    return np.concatenate([x, np.zeros(n)]) + wet * echo


# ------------------------------------------------------------------ filters

def band(x, lo=None, hi=None, order=2):
    n = len(x) + size(0.05)
    f = np.fft.rfftfreq(n, 1 / SR)
    f[0] = 1e-3
    gain = np.ones_like(f)
    if lo:
        gain /= np.sqrt(1 + (lo / f) ** (2 * order))
    if hi:
        gain /= np.sqrt(1 + (f / hi) ** (2 * order))
    return np.fft.irfft(np.fft.rfft(x, n) * gain, n)[:len(x)]


def moving(x, centre, wide):
    """Lets through a band around a pitch that moves; wide is in octaves."""
    win, hop = 1024, 256
    window = np.hanning(win + 1)[:-1]
    padded = np.concatenate([np.zeros(win), x, np.zeros(win * 2)])
    count = (len(padded) - win) // hop
    at = np.arange(count) * hop
    frames = np.fft.rfft(padded[at[:, None] + np.arange(win)] * window, axis=1)
    f = np.fft.rfftfreq(win, 1 / SR)
    f[0] = 20.0
    middle = np.clip(at + win // 2 - win, 0, len(x) - 1)
    fc = centre[middle] if isinstance(centre, np.ndarray) else np.full(count, centre)
    frames *= np.exp(-0.5 * ((np.log2(f)[None, :] - np.log2(fc)[:, None]) / wide) ** 2)
    back = np.fft.irfft(frames, win, axis=1) * window
    out, weight = np.zeros(len(padded)), np.zeros(len(padded))
    for i, a in enumerate(at):
        out[a:a + win] += back[i]
        weight[a:a + win] += window ** 2
    return (out / np.maximum(weight, 1e-3))[win:win + len(x)]


# ------------------------------------------------------------------ sources

def noise(sec):
    return _rng.standard_normal(size(sec)) * 0.3


def tone(sec, pitch, shape="sine", drift=0.0):
    freq = pitch if isinstance(pitch, np.ndarray) else np.full(size(sec), float(pitch))
    if drift:
        freq = freq * (1 + drift * wander(sec, 9.0, -1.0, 1.0))
    phase = np.cumsum(freq) / SR + rnd()
    if shape == "sine":
        return np.sin(2 * np.pi * phase)
    if shape == "saw":
        x = np.zeros(len(freq))
        for k in range(1, 40):
            x += np.where(freq * k < 9000.0, np.sin(2 * np.pi * k * phase) / k, 0.0)
        return x * 0.6
    raise ValueError(shape)


def modes(sec, partials, spread=0.004, pure=False):
    """
    Something that rings: (pitch, seconds to fade, loudness) each, slightly doubled so that it beats and lives.
    What fades at once is not given a note: a few clean tones that are struck and gone are a xylophone, and many of them, one after
    the other, a wind chime. Such a partial becomes a crowd of tones around its pitch, which is heard as a knock of that colour.
    pure: leaves it alone, where the note itself is what is wanted.
    """
    t = clock(sec)
    out = np.zeros(len(t))
    for pitch, decay, loud in partials:
        if pitch > 12000.0:
            continue
        rough = 0.0 if pure else min(1.0, max(0.0, (0.15 - decay) / 0.08))
        if rough < 1.0:
            for share in (0.6, 0.4):
                f = pitch * (1 + rnd(-spread, spread))
                out += (1 - rough) * share * loud * np.sin(2 * np.pi * f * t + rnd(0, 6.28)) * np.exp(-t / decay)
        if rough > 0.0:
            out += rough * loud * crowd_of(t, pitch, decay)
    return out * np.minimum(1.0, t / 0.0006)


def crowd_of(t, pitch, decay, many=14, wide=0.34):
    """Tones so close around a pitch that none of them is a note; the high ones are gone first, as in everything solid."""
    f = np.minimum(pitch * 2.0 ** _rng.normal(0.0, wide, many), 14000.0)
    gone = decay * rnd(0.35, 0.95, many) * (pitch / f) ** 0.6
    n = min(len(t), size(gone.max() * 8))
    x = np.zeros(len(t))
    x[:n] = (rnd(0.4, 1.0, many)[:, None] * np.sin(2 * np.pi * (f[:, None] * t[:n] + rnd(0, 1, many)[:, None])) * np.exp(-t[:n] / gone[:, None])).sum(0) * (1.5 / many ** 0.5)
    return x


@level
def click(length=0.004, lo=500.0, hi=5000.0):
    """The instant something is touched."""
    return band(np.concatenate([noise(length) * np.linspace(1, 0, size(length)) ** 2, np.zeros(size(0.01))]), lo, hi)


def scatter(sec, many, make, density=1.6, start=0.0):
    """Many small ones, thinning out: pebbles, sparks, shards. make(progress) gives one of them."""
    parts = [np.zeros(size(sec))]
    for _ in range(many):
        progress = rnd() ** density
        parts.append((start + progress * (sec - start) * 0.92, rnd(0.25, 1.0) * (1 - 0.7 * progress), make(progress)))
    return pad(mix(*parts), sec)


def dull(x, corner, left):
    """Takes the hiss off, so that what is heavy stays heavy: above the corner only `left` of it remains."""
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(np.fft.rfft(x) * (left + (1 - left) / (1 + (f / corner) ** 4)), len(x))


def clutter(sec, many, make, density, centre):
    """Many hard things that knock against each other: more and smaller ones than one could count, and the rustle they make together."""
    x = unit(scatter(sec, int(many * 2.5), lambda p: make(p) * rnd(0.15, 1.0) ** 1.3, density))
    n = size(0.05)
    env = np.sqrt(np.convolve(x ** 2, np.hanning(n) / np.hanning(n).sum(), "same"))
    return dull(x + 0.45 * unit(air(sec, centre, 0.75) * env * (0.3 + 0.7 * wander(sec, 60.0))), centre * 0.6, 0.3)


# ------------------------------------------------------------------ air

def air(sec, centre, wide):
    """Plain noise around a pitch that may move."""
    return unit(moving(noise(sec), centre, wide))


@level
def whoosh(sec, peak, low, high, wide=0.55, weight=0.0, flutter=0.25):
    """A blade or a fist through the air: the band climbs as it comes past and sinks again."""
    path = curve(sec, (0, low), (peak, high), (sec, low * 0.8), log=True)
    shape = bump(sec, peak)
    x = moving(noise(sec), path, wide) * 3.0 + moving(noise(sec), path * 2.6, 0.5) * 0.8
    x = x * shape * (1 - flutter * wander(sec, 45.0))
    if weight:
        x = x + weight * moving(noise(sec), path * 0.33, 0.5) * 5.0 * bump(sec, peak * 1.15, 0.8)
    return x


def thump(sec, high, low, decay):
    """Weight: a low tone that drops as the ground gives way."""
    t = clock(sec)
    f = low + (high - low) * np.exp(-t / (decay * 0.22))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * fall(sec, 0.002, decay)


# ------------------------------------------------------------------ metal

BAR = (1.0, 2.756, 5.404, 8.933)
PLATE = (1.0, 1.52, 2.31, 2.89, 3.77, 4.61, 5.83, 7.12, 8.4)


@level
def metal(sec, pitch, ring, bright=0.7, shape=PLATE):
    """
    Struck metal: a sheet has a tone every hundred hertz or so, none louder than its neighbours, the high ones gone first.
    With only the few of shape it would be a tin cup; they are where it is loudest.
    """
    t = clock(sec)
    x = np.zeros(len(t))
    top = min(pitch * 14.0, 11000.0)
    step = min(110.0, pitch * 0.3)
    for f in np.arange(pitch * 0.8, top, max(step, (top - pitch) / 70)):
        f = f + rnd(-0.5, 0.5) * step
        r = max(1.0, f / pitch)
        place = np.interp(r, shape, np.arange(len(shape)))
        x += bright ** place * rnd(0.35, 1.0) * np.sin(2 * np.pi * (f * t + rnd())) * np.exp(-t / (ring * rnd(0.4, 1.0) / r ** 0.55))
    return x * np.minimum(1.0, t / 0.0006) + 0.5 * unit(moving(noise(sec), min(pitch * 3.0, 5000.0), 0.9)) * np.exp(-t / (0.006 + ring * 0.12))


@level
def clank(sec, pitch, ring, bright=0.7, hard=0.8):
    return mix((0.0, hard * 0.6, click(0.005, pitch * 0.8, 6000.0)), metal(sec, pitch, ring, bright))


@level
def scrape(sec, low, high, rough=60.0):
    """Metal drawn over something: a narrow, rising hiss that stutters, with the blade ringing along."""
    path = curve(sec, (0, low), (sec, high), log=True)
    stutter = 0.45 + 0.55 * wander(sec, rough) ** 2
    ring = sum(tone(sec, path * r, drift=0.004) * g for r, g in ((1.0, 0.10), (1.52, 0.07), (2.31, 0.04)))
    return moving(noise(sec), path, 0.35) * 3.0 * stutter + 0.45 * ring * (0.75 + 0.25 * stutter)  # chopped up as well, the tone would clatter


BELL = ((0.5, 1.0, 0.7), (1.0, 0.75, 0.9), (1.19, 0.6, 0.8), (1.5, 0.45, 0.45), (2.0, 0.5, 1.0), (2.51, 0.3, 0.3), (2.66, 0.28, 0.3), (3.01, 0.25, 0.4), (4.17, 0.18, 0.25), (5.43, 0.12, 0.15))


@level
def bell(sec, pitch, ring, strike=1.0):
    x = modes(sec, [(pitch * r, ring * d, g) for r, d, g in BELL], 0.002) * 0.35
    if pitch > 600.0 and ring < 0.35:  # so small a bell is a xylophone when it is struck clean: more of its metal, and the note only behind it
        t = clock(sec)
        return mix((0.0, 0.5, metal(sec, pitch * 1.5, ring * 0.5, 0.9)), 0.3 * unit(x) * (1 - np.exp(-t / 0.02)), (0.0, 0.25, unit(moving(noise(sec), 5200.0, 0.6) * np.exp(-t / (ring * 0.35)))))
    return mix((0.0, strike * 0.5, click(0.006, pitch * 2, 3500.0)), unit(x))


def foam(sec, many, low, high, density=1.0):
    """Air coming up through water. Each bubble wobbles and is half water itself, and they run into one another; clean, they would hop like marbles."""
    def bubble(p):
        long = rnd(0.05, 0.11)
        t = clock(long)
        f = curve(long, (0, low * (high / low) ** rnd()), (long, low * (high / low) ** rnd() * 1.7), log=True)
        shape = np.sin(np.pi * t / long) ** 1.5
        return (0.4 * tone(long, f * (1 + 0.12 * wander(long, 90.0, -1.0, 1.0))) + 1.1 * unit(moving(noise(long), f, 0.45))) * shape
    x = unit(scatter(sec, int(many * 1.8), bubble, density))
    n = size(0.06)
    env = np.sqrt(np.convolve(x ** 2, np.hanning(n) / np.hanning(n).sum(), "same"))
    return x + 0.5 * unit(moving(noise(sec), low * 1.8, 0.8) * env * (0.3 + 0.7 * wander(sec, 26.0)))


# ------------------------------------------------------------------ clockwork

@level
def tick(pitch=1.0, heavy=0.0):
    """One tooth of a brass wheel against its catch."""
    x = mix((0.0, 1.0, click(0.002, 900 * pitch, 6000.0)),
            0.6 * unit(modes(0.09, [(620 * pitch, 0.010, 0.8), (1480 * pitch, 0.008, 0.7), (2350 * pitch, 0.007, 0.6), (3380 * pitch, 0.005, 0.4)])),
            0.35 * unit(band(noise(0.02), 700 * pitch, 5000.0)) * fall(0.02, 0.0004, 0.004))
    return mix(x, (0.0, heavy, thump(0.12, 180 * pitch, 80 * pitch, 0.04))) if heavy else x


@level
def ratchet(sec, first, last, pitch=1.0, climb=1.35, heavy=0.0, power=1.8):
    """Winding up: ticks that follow one another faster and faster, and climb. first and last are ticks a second."""
    parts, at = [np.zeros(size(sec))], 0.0
    while at < sec - 0.02:
        p = at / sec
        parts.append((at, 0.25 + 0.75 * p ** power, tick(pitch * climb ** p * rnd(0.97, 1.03), heavy)))
        at += 1.0 / (first + (last - first) * p ** 1.4)
    return pad(mix(*parts), sec)


@level
def steam(sec, peak=0.04, low=1400.0, high=2600.0):
    return moving(noise(sec), curve(sec, (0, high), (sec, low), log=True), 0.9) * 2.0 * bump(sec, peak, 0.9)


# ------------------------------------------------------------------ stone

@level
def stone(sec=0.3, pitch=1.0, hard=1.0):
    """One block against another: dull, at once gone."""
    ring = modes(sec, [(f * pitch * rnd(0.95, 1.05), d, g) for f, d, g in
                       ((170, 0.055, 0.9), (315, 0.045, 0.9), (520, 0.035, 0.7), (840, 0.022, 0.5), (1370, 0.014, 0.35), (2150, 0.008, 0.2))])
    return mix((0.0, 0.6 * hard, click(0.006, 300 * pitch, 3500.0)), unit(ring))


@level
def pebble(pitch=1.0):
    """A bit of stone that lands: it has a colour but no note, and it touches the ground more than once."""
    f = rnd(700, 2300) * pitch
    x = np.zeros(size(0.05))
    at = 0.0
    for loud in (1.0, rnd(0.2, 0.6), rnd(0.05, 0.3)):
        s, n = size(at) - 1, size(0.018)
        x[s:s + n] += loud * (band(_rng.standard_normal(n), f * 0.5, f * 2.4, 1) * np.exp(-np.arange(n) / SR / rnd(0.0015, 0.004)))
        at += rnd(0.004, 0.014)
    return x


@level
def rubble(sec, many, pitch=1.0):
    """What breaks off and comes down: a few pieces, many crumbs, and the dust and grit they run in, so that no piece is heard alone."""
    pieces = scatter(sec, many, lambda p: pebble(pitch) if rnd() < 0.6 else stone(0.15, pitch * rnd(0.8, 1.3)) * 0.7)
    crumbs = scatter(sec, int(many * 5 + 12), lambda p: pebble(pitch * rnd(1.0, 1.9)) * rnd() ** 2, 1.5)
    n = size(sec)
    grit = moving(_rng.standard_normal(n), 1300.0 * pitch, 0.9) * wander(sec, 90.0) ** 2 * fall(sec, 0.006, sec / 4.5)
    return dull(mix((0.0, 0.7, unit(pieces)), (0.0, 0.7, unit(crumbs)), (0.0, 0.45, unit(grit))), 2700.0 * pitch ** 0.7, 0.35)


@level
def grind(sec, pitch=1.0, rate=38.0):
    """Stone over stone: a rough low noise made of countless little catches."""
    catches = wander(sec, rate) ** 2 * (0.5 + 0.5 * wander(sec, rate * 3.1))
    return (moving(noise(sec), 210.0 * pitch, 0.55) * 4.0 + moving(noise(sec), 620.0 * pitch, 0.6) * 2.2 + moving(noise(sec), 1700.0 * pitch, 0.5) * 0.7) * catches


# ------------------------------------------------------------------ voices

@level
def throat(sec, pitch, vowel, rough=0.35, breath=0.25):
    """Something that has a voice: a rough buzz in a large throat. pitch is a curve; vowel lists (pitch, width, loudness)."""
    buzz = tone(sec, pitch, "saw", drift=0.03) + 0.7 * tone(sec, pitch * 0.5, "saw", drift=0.03)
    buzz = buzz * (1 - rough * wander(sec, 55.0)) + breath * noise(sec) * (0.4 + 0.6 * wander(sec, 70.0))
    return sum(moving(buzz, f if isinstance(f, np.ndarray) else float(f), w) * g for f, w, g in vowel)


# ------------------------------------------------------------------ lightning

@level
def arc(sec, buzz=95.0, gaps=0.45, low=900.0, high=3200.0):
    """An arc that jumps: it buzzes, tears off and finds a new way, many times a second."""
    phase = np.cumsum(buzz * (1 + 0.5 * wander(sec, 25.0, -1.0, 1.0))) / SR
    teeth = np.abs(np.cos(np.pi * phase)) ** 14
    torn = (wander(sec, 38.0) > gaps).astype(float)
    torn = np.convolve(torn, np.ones(60) / 60, "same")
    path = low * (high / low) ** wander(sec, 30.0)
    return (moving(noise(sec), path, 0.7) * 3.5 * (0.25 + teeth) + band(noise(sec), 2000, 7000) * 0.5 * teeth) * torn


def spark():
    f = rnd(1500, 4200)
    return np.concatenate([band(noise(0.006), 900, 6500) * np.linspace(1, 0, size(0.006)), np.zeros(size(0.01))]) * 2 + modes(0.016 + 1e-9, [(f, 0.003, 0.4)])[:size(0.006) + size(0.01)]


@level
def crack(sec, strokes=5, spread=0.09, dark=1.0):
    """Lightning close by: several tearing strokes run into one another."""
    parts = [np.zeros(size(sec))]
    for i in range(strokes):
        at = 0.0 if i == 0 else rnd(0.01, spread)
        length = rnd(0.05, 0.14)
        x = moving(noise(length), curve(length, (0, 3800 * dark), (length, 500 * dark), log=True), 1.1) * fall(length, 0.0008, length / 4) * 4
        parts.append((at, 1.0 if i == 0 else rnd(0.5, 0.95), x))
    return pad(drive(mix(*parts), 2.6), sec)


@level
def rumble(sec, low=70.0, rolls=7.0, attack=0.05):
    x = moving(noise(sec), low, 0.75) * 6.0 + moving(noise(sec), low * 3.2, 0.6) * 1.6
    return x * (0.35 + 0.65 * wander(sec, rolls) ** 1.5) * fall(sec, attack, sec / 3.6)


# ------------------------------------------------------------------ light and magic

SCALE = (1.0, 1.125, 1.25, 1.5, 1.6667, 2.0, 2.25, 2.5, 3.0)


@level
def glimmer(sec, base=880.0, many=14, density=1.0, ring=0.16):
    """
    Light that wells up: soft, high tones that come and go without being struck, over a breath of bright air. Struck one after the
    other, and on a scale, they would be a music box.
    """
    def ray(_):
        length = rnd(0.22, 0.42) + ring
        t = clock(length)
        shape = np.sin(np.pi * np.minimum(1.0, t / length) ** 0.8) ** 2
        x = np.zeros(len(t))
        for _ in range(4):
            f = min(base * 2.0 ** rnd(0.6, 2.7), 7500.0)
            x += rnd(0.4, 1.0) * np.sin(2 * np.pi * (f * t + 0.5 * f * rnd(-0.02, 0.02) * t ** 2 + rnd())) * (base / f) ** 0.5
        return x * shape
    # density says where most of them are, as before: below 1 toward the end, above it at the beginning
    rays = scatter(sec, max(6, many * 2), ray, density)
    bright = air(sec, 5200.0, 0.55) * (0.2 + 0.8 * wander(sec, 22.0) ** 2) * np.minimum(1.0, frames_of(rays, sec) * 1.6)
    return unit(rays) + 0.8 * unit(bright)


def frames_of(x, sec):
    """How loud it is at every moment, from 0 to 1."""
    n = size(0.03)
    env = np.sqrt(np.convolve(x ** 2, np.hanning(n) / np.hanning(n).sum(), "same"))[:size(sec)]
    return env / (env.max() + 1e-9)


@level
def choir(sec, pitches, shape, motion=5.0):
    """A held, breathing chord."""
    x = sum(tone(sec, f * (1 + d), drift=0.0015) / (1 + 0.4 * i) for i, f in enumerate(pitches) for d in (-0.004, 0.0, 0.005))
    return x / (3.0 * len(pitches)) * (0.7 + 0.3 * wander(sec, motion)) * shape


@level
def shatter(sec, many, pitch=1.0):
    """Glass, or a wall of light, coming down in pieces."""
    def shard(progress):
        """A splinter: thin and small, so its tones are high, many and short. It hisses rather than sings."""
        f = min(rnd(2300, 5200) * pitch ** 0.6, 7000.0)
        return modes(0.07, [(f, rnd(0.005, 0.015), 0.6), (f * 1.35, 0.009, 0.6), (f * 1.8, 0.006, 0.5)]) + 0.5 * pad(band(noise(0.012), 2500.0, 9000.0) * np.exp(-clock(0.012) / 0.0025), 0.07)
    burst = moving(noise(0.25), curve(0.25, (0, 3000 * pitch), (0.25, 900 * pitch), log=True), 0.9) * fall(0.25, 0.001, 0.05) * 3
    fine = moving(noise(sec), 5600.0, 0.6) * wander(sec, 110.0) ** 3 * fall(sec, 0.004, sec / 5.0) * 3
    return dull(mix(burst, scatter(sec, int(many * 2.5), lambda p: shard(p) * rnd() ** 1.5, 2.0), (0.0, 0.8, fine)), 3600.0 * pitch ** 0.6, 0.4)


# ------------------------------------------------------------------ finishing

def frames(x):
    n = size(0.01)
    count = max(1, len(x) // n)
    x = pad(x, count * n / SR)[:count * n]
    return np.sqrt((x.reshape(count, n) ** 2).mean(axis=1))


def loudness(x):
    env = frames(x)
    return 20 * np.log10(np.sqrt((env[env > env.max() * 0.1] ** 2).mean()) + 1e-9)


def limit(x, ceiling, window=0.0025):
    """Holds down peaks for a moment instead of cutting them off."""
    need = np.minimum(1.0, ceiling / (np.abs(x) + 1e-9))
    w = size(window)
    padded = np.pad(need, w, constant_values=1.0)
    held = np.lib.stride_tricks.sliding_window_view(padded, 2 * w + 1).min(axis=1)
    smooth = np.hanning(w + 2)[1:-1]
    held = np.convolve(np.pad(held, len(smooth) // 2, mode="edge"), smooth / smooth.sum(), "same")[len(smooth) // 2:][:len(x)]
    return np.clip(x * held, -ceiling, ceiling)


def carry(x):
    """What is heavy must not live in the lowest notes only, which most speakers cannot play: a little less of those, and overtones of them on top."""
    low = band(x, 30.0, 150.0, 1)
    over = band(grit(low, 5.0), 150.0, 900.0, 1)
    return x - 0.65 * low + 1.0 * over * np.abs(low).max()


def finish(x, target, exact=None, ceiling=0.80, measure=loudness, window=0.0025):
    """Brings a sound to its loudness, takes away what nobody hears and what hurts, and lets it start and end in silence."""
    x = band(x, 32.0, 9000.0, 1)
    if exact:
        x = pad(x, exact)
    else:
        env = frames(x)
        last = np.nonzero(env > env.max() * 0.004)[0][-1] + 3
        x = x[:last * size(0.01)]
    fade_in, fade_out = size(0.001), min(size(0.03), len(x) // 6)
    x = x.copy()
    x[:fade_in] *= np.linspace(0, 1, fade_in)
    x[-fade_out:] *= np.cos(np.linspace(0, np.pi / 2, fade_out)) ** 2
    x = unit(x)
    for _ in range(6):
        x = limit(x * 10 ** ((target - measure(x)) / 20), ceiling, window)
    return x


# ------------------------------------------------------------------ weight: 0 is a dagger, 1 the great hammer

def grit(x, much):
    """Saturation that is not the same above and below: a deep tone gets overtones, so that even a small speaker lets one feel it."""
    x = unit(x) * much
    return unit(np.tanh(x + 0.35 * x * np.abs(x)))


@level
def boom(sec, high, low, decay, much=2.5):
    """The ground answers: a deep tone that sinks, with overtones."""
    return grit(thump(sec, high, low, decay), much) * fall(sec, 0.002, decay * 1.3)


@level
def heave(weight, lead, edge=1.0):
    """A weapon swung with all it weighs. It is loudest after lead seconds, when it gets there: a light one hisses by, a heavy one drags the air along."""
    sec = lead + 0.12 + 0.35 * weight
    top = 1500 * (0.20 ** weight) * edge
    path = curve(sec, (0, top * 0.35), (lead, top), (sec, top * 0.45), log=True)
    t = clock(sec)
    shape = np.where(t < lead, np.clip(t / lead, 0, 1) ** (1.6 + 1.2 * weight), np.exp(-np.maximum(t - lead, 0) / (0.035 + 0.09 * weight)))
    beat = 1 - (0.25 + 0.35 * weight) * wander(sec, 34 - 18 * weight)  # a broad blade makes the air flap
    x = air(sec, path, 0.6) + (0.5 - 0.35 * weight) * air(sec, path * 2.4, 0.5) + 1.1 * weight * air(sec, path * 0.42, 0.55)
    return x * shape * beat


@level
def blow(weight, hard=1.0):
    """What it does when it lands: a crack, a body, and with the weight a boom that comes a moment later and stays longer."""
    sec = 0.22 + 0.9 * weight
    snap = air(sec, curve(sec, (0, 3000 - 1500 * weight), (0.05 + 0.1 * weight, 600 - 330 * weight), (sec, 300 - 150 * weight), log=True), 1.0) * fall(sec, 0.0008, 0.012 + 0.035 * weight)
    body = air(sec, 520 - 300 * weight, 0.7) * fall(sec, 0.002, 0.03 + 0.09 * weight)
    x = mix((0.0, 0.9 * hard, snap), (0.0, 0.8, body), (0.004 + 0.014 * weight, 0.25 + 0.95 * weight, boom(sec, 250 - 100 * weight, 95 - 50 * weight, 0.04 + 0.2 * weight)))
    return drive(x, 1.5 + 1.8 * weight)


def through(x, y):
    """x sounding through y: a convolution."""
    n = len(x) + len(y) - 1
    m = 1 << int(np.ceil(np.log2(n)))
    return np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(y, m), m)[:n]


OCTAVES = 31.25 * 2.0 ** np.arange(9)  # and the middle of each, for shaping
# How loud the octaves of real thunder are against one another, measured in recordings of six strikes; the lowest are held back, as
# hardly any speaker has them. What matters: above 1 kHz it only ever gets less. A hiss that stays there is what a sheet of tin does.
CRACK = (-22, -9, -2, 0, -3, -7, -13, -21, -34)
ROAR = (-14, -4, 0, -1, -4, -9, -18, -32, -50)
ROLL = (-10, -2, 0, -2, -8, -16, -29, -45, -60)


def shaped(x, *marks):
    """Gives the octaves the balance of the profiles, (time, profile) each, and leaves how loud it is at every moment as it was."""
    win, hop = 4096, 1024
    window = np.sin(np.pi * (np.arange(win) + 0.5) / win)
    padded = np.concatenate([np.zeros(win), x, np.zeros(2 * win)])
    count = (len(padded) - win) // hop
    at = np.arange(count) * hop
    f = np.fft.fft(padded[at[:, None] + np.arange(win)] * window, axis=1)[:, :win // 2 + 1]
    hz = np.maximum(np.fft.rfftfreq(win, 1 / SR), 8.0)
    place = np.log2(hz / (OCTAVES[0] * 2 ** 0.5))
    power = np.abs(f) ** 2
    have = np.stack([power[:, (place >= i - 0.5) & (place < i + 0.5)].sum(1) for i in range(9)], 1) + 1e-12
    soft = np.hanning(9)[:, None]
    have = np.stack([np.convolve(have[:, i], soft[:, 0] / soft.sum(), "same") for i in range(9)], 1) + 1e-9 * have.max()
    t = (at - win / 2) / SR
    want = np.stack([np.interp(t, [m[0] for m in marks], [m[1][i] for m in marks]) for i in range(9)], 1)
    gain = want - 10 * np.log10(have / have.sum(1, keepdims=True))
    gain = np.stack([np.interp(place, np.arange(9), g) for g in gain])
    new = f * 10 ** (np.clip(gain, -60, 40) / 20)
    new *= np.sqrt(power.sum(1, keepdims=True) / ((np.abs(new) ** 2).sum(1, keepdims=True) + 1e-12))
    back = np.fft.irfft(new, win, axis=1) * window
    out = np.zeros(len(padded))
    for i, s in enumerate(at):
        out[s:s + win] += back[i]
    return out[win:win + len(x)] * hop * 2 / win


@level
def bolt(sec, near=30.0, fade=1.0, bright=1.0, dark=0.0):
    """
    Thunder as it comes about: a bolt of a few kilometres, crooked, is heated all at once, and every piece of it sends out a shock wave.
    The nearest piece is heard first, as the crack; the rest arrives later and later, all pieces that lie across the line to the ear
    together, as a clap, the others as the roll in between. The farther away, the longer the wave, the duller, the more scattered.
    Nothing in it has a pitch or a beat, and nothing is pushed into distortion.
    """
    step, sound_speed = 5.0, 340.0
    pieces = []

    def grow(at, way, length, loud):
        course = way.copy()
        for i in range(int(length / step)):
            if i % 26 == 0:  # it takes another course every hundred metres or so
                course = unit_of(way + _rng.normal(0, 0.75, 3))
            along = unit_of(course + _rng.normal(0, 0.45, 3))
            pieces.append((at + along * step / 2, along, loud))
            at = at + along * step
            if loud == 1.0 and rnd() < 0.010:
                grow(at, unit_of(way + _rng.normal(0, 1.1, 3)), length * rnd(0.05, 0.2), 0.5)

    unit_of = lambda v: v / np.linalg.norm(v)
    grow(np.array([near, 0.0, 0.0]), unit_of(np.array([0.45, 0.3, 0.85])), sec * sound_speed * 1.15, 1.0)
    where, along, loud = (np.array(v) for v in zip(*pieces))
    r = np.linalg.norm(where, axis=1)
    across = np.abs((where * along).sum(1)) / r
    strength = loud * (np.exp(-(across / 0.22) ** 2) + 0.05) * (near / r) ** (0.33 * fade) * _rng.gamma(0.7, 1.4, len(r))
    late = (r - r.min()) / sound_speed
    n = size(sec)
    out = np.zeros(n)
    edges = near * np.array([0, 1.6, 3, 6, 12, 25, 50, 1e9])
    for i in range(len(edges) - 1):
        those = (r >= edges[i]) & (r < edges[i + 1]) & (late < sec)
        if not those.any():
            continue
        far = i / 6
        at, loudness_ = np.minimum((late[those] * SR).astype(int), n - 1), strength[those]
        # The air breaks every wave up in a way of its own. One and the same echo for all of them would be a filter: some pitches
        # would stand out the whole time, and that is exactly the ring of metal.
        power = np.zeros(n)
        np.add.at(power, at, loudness_ ** 2)
        smear = size(0.006 + 0.075 * far)
        env = np.sqrt(np.maximum(through(power, np.exp(-np.arange(smear) / smear * 3.0) * 3.0 / smear)[:n], 0.0))
        straight = np.zeros(n)
        np.add.at(straight, at, loudness_ * (1 - far))
        long = size(0.0035 + 0.009 * far)
        out += band(through(env * _rng.standard_normal(n) + 0.8 * straight, np.linspace(1, -1, long) / np.sqrt(long))[:n], 24.0, (7000.0 * bright) / (1 + 14 * far), 1)
    # hills and clouds give it back, from everywhere at once and without one echo that could be told from the others
    n2 = size(min(2.2, sec * 0.6))
    slow = np.exp(-np.arange(n2) / n2 * 4.0) * np.minimum(1.0, np.arange(n2) / size(0.05))
    given = np.sqrt(np.maximum(through(out ** 2, slow / slow.sum())[:n], 0.0))
    out = out + 0.55 * given * band(_rng.standard_normal(n), 40.0, 700.0, 1) * 6.0
    first = size(0.0008)
    out[:first] *= np.linspace(0, 1, first)
    crack_, roar, roll = (np.array(p) - dark * (np.arange(9) - 2.0) for p in (CRACK, ROAR, ROLL))  # dark: so many dB less with every octave
    out = shaped(out, (0.0, crack_), (0.10, crack_), (0.35, roar), (max(0.8, sec * 0.35), roar), (max(1.2, sec * 0.8), roll))
    return out * np.clip((sec - clock(sec)) / (sec * 0.45), 0, 1) ** 1.3


@level
def shock(sec=0.25, wide=0.006):
    """The front of it, right here: the air is thrown aside once, and not a sound with a pitch."""
    n = size(sec)
    x = np.zeros(n)
    for at, loud in ((0.0, 1.0), (rnd(0.006, 0.014), rnd(0.5, 0.8)), (rnd(0.018, 0.034), rnd(0.3, 0.6)), (rnd(0.04, 0.07), rnd(0.2, 0.45))):
        long = size(wide * rnd(0.8, 1.5))
        wave = np.linspace(1, -1, long) * np.minimum(1.0, np.arange(long) / 12)
        s = size(at)
        x[s:s + long] += loud * wave
    return band(x, 28.0, 6000.0, 1) + 0.35 * unit(band(noise(sec), 120.0, 2600.0, 1) * fall(sec, 0.0006, 0.022))


@level
def crackle(sec, rate=160.0, dull=2600.0):
    """Electricity in the air: tiny shocks, each when it likes. No beat, or it buzzes like a broken lamp."""
    n = size(sec)
    x = np.zeros(n)
    many = _rng.poisson(rate * sec)
    np.add.at(x, _rng.integers(0, n, many), (rnd(0.05, 1.0, many) ** 3) * np.sign(_rng.standard_normal(many)))
    x *= wander(sec, 14.0) ** 1.5
    return band(through(x, np.linspace(1, -1, size(0.0009)))[:n], 260.0, dull, 1)


@level
def thunder(sec, near=30.0, fade=1.0, front=0.8, dark=0.0, deep=1.0):
    """Struck right here: the front, and then the whole length of the bolt."""
    x = settled(bolt(sec, near, fade, dark=dark), 0.3)
    t = clock(sec)
    return mix((0.0, front, shock()), (0.0, 1.0, unit(heaving(x * np.exp(-t / (sec * 0.7)), deep))))


def heaving(x, deep=1.0, gap=0.24):
    """The claps in the roar: each comes at once and sinks back, no two alike and never in time; and it crumbles, or it would be the hiss of a waterfall."""
    sec = len(x) / SR
    shape = np.full(len(x), 0.28)
    at = 0.0
    loud = 1.0
    while at < sec:
        start, length = size(at) - 1, rnd(0.05, 0.17)
        t = np.arange(len(x) - start) / SR
        shape[start:] += loud * np.minimum(1.0, t / 0.006) * np.exp(-t / length)
        at += gap * rnd(0.3, 1.9)
        loud = rnd(0.35, 1.0)
    grain = 0.35 + 0.65 * wander(sec, 85.0) ** 1.4 / 0.42
    return x * (shape / shape.max()) ** (0.75 * deep) * grain ** (0.8 * deep)


def settled(x, much=0.5, window=0.12):
    """Evens out slowly how loud it is, as a hand on the fader would, so that the roar stays mighty after the crack; the waves themselves keep their shape."""
    n = size(window)
    power = np.convolve(np.pad(x ** 2, n // 2, mode="edge"), np.hanning(n) / np.hanning(n).sum(), "same")[n // 2:][:len(x)]
    env = np.sqrt(power) + 1e-4 * np.abs(x).max()
    return x * (env / env.max()) ** -much * np.minimum(1.0, (env / env.max()) / 0.02) ** 0.5


def loudest(x, sec=0.1):
    """The loudness of its loudest moment: what makes one thing seem mightier than another."""
    n = size(0.01)
    env = frames(pad(x, len(x) / SR + sec)) ** 2
    w = int(sec * 100)
    return 10 * np.log10(np.convolve(env, np.ones(w) / w, "valid").max() + 1e-12)
