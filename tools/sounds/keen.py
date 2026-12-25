"""
The toolkit for the weapons: the same materials as in kit, but keen. What makes a blow satisfying is that its parts do not cover one
another: a snap of a few thousandths of a second, far above everything else, that is bright for every weapon, the heavy ones too;
a cut that hisses past; a short, tight body; and only then, below it, the weight. Weight is not dullness.
Monsters keep the materials of kit. Measured against the blows of the game, see docs/SOUND_DESIGN.md.
"""
import numpy as np
import book, kit
from kit import *


def sound(*a, **k):
    return book.sound(*a, clear=True, **k)


# ------------------------------------------------------------------ the layers

@level
def hiss(sec, low, high, attack, decay):
    """A bright burst of noise between two pitches."""
    return band(noise(sec), low, high, 2) * fall(sec, attack, decay)


@level
def snap(hard=1.0):
    """The very first moment: a tiny shock wave and a spray of the brightest noise. Over before one knows it, and what makes a blow feel close."""
    sec = 0.03
    x = 0.9 * hiss(sec, 1800, 16000, 0.0002, 0.0022 / hard ** 0.3) + 0.5 * hiss(sec, 700, 5000, 0.0002, 0.005)
    n = size(0.0011)
    x[:n] += 0.9 * np.linspace(1, -1, n)
    return x


@level
def slice_(sec, high=8500.0, low=2600.0, decay=0.03):
    """The edge going through: from the highest down, like a sheet torn in two."""
    return air(sec, curve(sec, (0, high), (min(sec, decay * 3), low), (sec, low * 0.7), log=True), 0.75) * fall(sec, 0.0012, decay) * (0.7 + 0.3 * wander(sec, 240.0))


@level
def punch(high, low, decay):
    """The body, tight as a drum: a tone that drops within a few thousandths of a second. The drop is the hit, not the tone."""
    sec = decay * 6
    t = clock(sec)
    f = low + (high - low) * np.exp(-t / 0.0045)
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / decay) * np.minimum(1, t / 0.0006)
    return x + 0.35 * np.tanh(3 * x)


@level
def shing(sec, low=2600.0, high=11000.0, decay=0.12, many=46):
    """Steel: so many tones, so close and so high, that none of them is a note. A few low ones would be a tin can."""
    t = clock(sec)
    x = np.zeros(len(t))
    for _ in range(many):
        f = low * (high / low) ** rnd()
        x += rnd(0.3, 1.0) * np.sin(2 * np.pi * (f * t + rnd())) * np.exp(-t / (decay * rnd(0.4, 1.3) * (low / f) ** 0.4))
    return x * np.minimum(1, t / 0.002)


@level
def sparkle(sec, rate, decay, low=1800.0):
    """Splinters flying off, bright ones, and fewer and fewer."""
    n = size(sec)
    x = np.zeros(n)
    many = max(3, kit._rng.poisson(rate * sec))
    at = np.minimum((kit._rng.exponential(decay, many) * SR).astype(int), n - 1)
    np.add.at(x, at, rnd(0.1, 1.0, many) ** 2 * np.sign(kit._rng.standard_normal(many)))
    grain = band(noise(0.006) * np.exp(-clock(0.006) / 0.0013), low, 15000.0, 1)
    return np.convolve(x, grain)[:n]


# ------------------------------------------------------------------ what the weapons are made of; the same names as in kit

def boom(sec, high, low, decay, much=2.0):
    """The weight below: deep and short, so that it does not lie over the rest like a blanket."""
    return 0.62 * unit(band(kit.boom(sec, high, low, decay * 0.75, much), None, 420.0, 1))


def heave(weight, lead, edge=1.0):
    """A swing: slow to come, past in a flash. A light one whistles, a heavy one tears the air, and both have an edge."""
    sec = lead + 0.10 + 0.26 * weight
    t = clock(sec)
    gone = 0.020 + 0.050 * weight
    shape = np.where(t < lead, np.clip(t / lead, 0, 1) ** (2.2 + 1.4 * weight), np.exp(-np.maximum(t - lead, 0) / gone))
    sharp = np.where(t < lead, np.clip(t / lead, 0, 1) ** (4.5 + 2.0 * weight), np.exp(-np.maximum(t - lead, 0) / (gone * 0.6)))
    top = 2900 * (0.36 ** weight) * edge
    path = curve(sec, (0, top * 0.3), (lead, top), (sec, top * 0.4), log=True)
    over = curve(sec, (0, 2600 * edge), (lead, (8200 - 2600 * weight) * edge), (sec, 2400 * edge), log=True)
    beat = 1 - (0.15 + 0.35 * weight) * wander(sec, 38 - 16 * weight)
    x = (1 - 0.35 * weight) * air(sec, path, 0.5) * shape * beat + (0.62 - 0.12 * weight) * air(sec, over, 0.65) * sharp
    x = x + 1.5 * weight * air(sec, np.maximum(path * 0.24, 110.0), 0.5) * shape ** 0.7 * beat  # the air it pushes aside
    return unit(x)


def blow(weight, hard=1.0):
    """What lands: snap, cut, body, and with the weight a deep one that comes a moment later."""
    decay = 0.022 + 0.034 * weight
    return unit(mix((0.0, 1.0 * hard, snap(hard)),
                    (0.0004, 0.62 * hard, slice_(0.16 + 0.2 * weight, 9000 - 2500 * weight, 2700 - 1100 * weight, 0.014 + 0.022 * weight)),
                    (0.001, 0.24 + 0.36 * weight, punch(900 - 200 * weight, 165 - 72 * weight, decay)),  # hardly any for a light one: it cuts, it does not drum
                    (0.0006, 0.62 - 0.14 * weight, unit(band(noise(decay * 7), 170, 1300 - 500 * weight, 2)) * fall(decay * 7, 0.0008, decay * 0.9)),
                    (0.006 + 0.010 * weight, 0.85 * weight ** 1.1, boom(0.2 + 0.6 * weight, 120, 62 - 22 * weight, 0.04 + 0.13 * weight)),
                    (0.004, 0.16 + 0.16 * weight, sparkle(0.1 + 0.45 * weight, 900, 0.03 + 0.09 * weight))))


def whoosh(sec, peak, low, high, wide=0.55, weight=0.0, flutter=0.25):
    path = curve(sec, (0, low), (peak, high), (sec, low), log=True)
    x = 0.9 * air(sec, path, wide * 0.9) * bump(sec, peak, 0.5) + 0.6 * air(sec, np.minimum(path * 3.2, 9500.0), 0.6) * bump(sec, peak, 0.34)
    if weight:
        x = x + 0.7 * weight * air(sec, path * 0.33, 0.5) * bump(sec, peak * 1.1, 0.6)
    return unit(x * (1 - flutter * wander(sec, 45.0)))


def room(x, sec=0.35, wet=0.18, dark=2500.0):
    """The echo stays out of the way of the blow: weaker, and open instead of dull."""
    return kit.room(x, sec * 0.8, wet * 0.6, 6500.0)


def crackle(sec, rate=160.0, dull=2600.0):
    return unit(0.7 * kit.crackle(sec, rate, max(dull, 5200.0)) + 0.5 * band(kit.crackle(sec, rate * 1.6, 13000.0), 2500.0, None, 1))


def shatter(sec, many, pitch=1.0):
    return kit.shatter(sec, int(many * 1.4), max(1.0, pitch * 1.7))


def rubble(sec, many, pitch=1.0):
    return unit(mix((0.0, 1.0, unit(kit.rubble(sec, many, pitch * 1.35))), (0.0, 0.35, sparkle(sec, 260, sec * 0.3, 1200.0))))


# ------------------------------------------------------------------ finishing

BANDS = np.array((20, 120, 300, 700, 1500, 3000, 6000, 10000, 20000))
LEAST = np.array((-90, -90, -90, -90, -11.0, -12.0, -15.0, -18.0))  # of the loudest moment, in dB of the whole
MOST = np.array((-4.5, -6.0, -7.0, -4.0, -3.0, -3.0, -4.0, -6.0))


def balance(x, least=LEAST, most=MOST, reach=9.0):
    """A little of what is missing and less of what covers the rest. Only as far as an equalizer may go: what is not there cannot be turned up."""
    for _ in range(3):
        p = frames(x).argmax() * size(0.01)
        s = np.abs(np.fft.rfft(x[max(0, p - 1300):p + 4400], 8192)) ** 2
        f = np.fft.rfftfreq(8192, 1 / SR)
        have = np.array([s[(f >= a) & (f < b)].sum() for a, b in zip(BANDS, BANDS[1:])])
        have = 10 * np.log10(have / have.sum() + 1e-9)
        gain = np.clip(least - have, 0, reach / 2) + np.clip(most - have, -reach / 2, 0)
        full = np.fft.rfftfreq(len(x) + size(0.05), 1 / SR)
        at = np.log2(np.sqrt(BANDS[:-1] * BANDS[1:]))
        x = np.fft.irfft(np.fft.rfft(x, len(x) + size(0.05)) * 10 ** (np.interp(np.log2(np.maximum(full, 8.0)), at, gain) / 20), len(x) + size(0.05))[:len(x)]
    return x


def clear(x, target, exact=None, even=True):
    """
    The loudness asked for, but the peaks may stand out: they are held back by 7 dB at the most, for half a thousandth of a second.
    Squeezed flat, a blow is as loud as before and hits nobody.
    """
    x = band(x, 34.0, 17000.0, 1)
    if even:
        x = balance(x)
    if exact:
        x = pad(x, exact)
    else:
        env = frames(x)
        x = x[:(np.nonzero(env > env.max() * 0.004)[0][-1] + 3) * size(0.01)]
    x = x.copy()
    fade_in, fade_out = size(0.0003), min(size(0.03), len(x) // 6)
    x[:fade_in] *= np.linspace(0, 1, fade_in)
    x[-fade_out:] *= np.cos(np.linspace(0, np.pi / 2, fade_out)) ** 2
    x = unit(x)
    target = np.interp(target, (-24.0, -14.0, -4.5), (-24.0, -14.5, -8.5))
    for _ in range(4):
        gain = min(10 ** ((target - loudest(x)) / 20), 0.80 * 10 ** (7.0 / 20) / np.abs(x).max()) if _ == 0 else min(10 ** ((target - loudest(x)) / 20), 1.06)
        x = limit(x * gain, 0.80, 0.0005)
    return x
