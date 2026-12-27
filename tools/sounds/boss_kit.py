"""What the bosses have in common: a voice of their own each, and blows that are as keen as those of the weapons but weigh more."""
import kit
from keen import *
from book import sound as plain
from skills import crystals, creak, flame, gathering, sand, souls, water, wind  # noqa: F401  the stuff the bosses are made of too

T = 0.05


class Of:
    """The sounds of one boss."""

    def __init__(self, entity):
        self.name = "monster." + entity + "."

    def tell(self, action, ticks, ja, en, level=-11.5):
        """Builds up for so many ticks, until the blow falls."""
        return sound(self.name + action + ".tell", level, 1, ticks=ticks, ja=ja, en=en)

    def blow(self, action, variants, ja, en, level=-4.5):
        return sound(self.name + action + ".blow", level, variants, ja=ja, en=en)

    def other(self, what, level, variants, ja, en, natural=False):
        return sound(self.name + what, level, variants, ja=ja, en=en, natural=natural)

    def voice(self, what, kind, variants, ja, en, ticks=0):
        """Voices and what goes on in the background are soft: the materials and the finish of the other monsters."""
        return plain(self.name + what, kind, variants, ticks=ticks, ja=ja, en=en)


def throat_of(sec, pitches, vowels, shape, rough=0.5, breath=0.25, chest=0.9):
    """
    A voice. pitches: (time, pitch) points. vowels: for each resonance a list of (time, pitch) points, how wide and how loud it is.
    What makes it a creature and not an organ: the pitch never stands still, and the mouth opens and closes.
    """
    line = curve(sec, *pitches, log=True) * (1 + 0.035 * (wander(sec, 7.0) - 0.5))
    vowel = tuple((curve(sec, *points, log=True), wide, loud) for points, wide, loud in vowels)
    return throat(sec, line, vowel + ((135.0, 0.55, chest),), rough, breath) * shape  # and a chest, or it would be a small one


def swell(sec, attack, holds):
    """How loud a cry is: up quickly, held, and out of breath."""
    return curve(sec, (0, 0), (attack * 0.4, 0.55), (attack, 1), (holds, 0.85), (sec, 0))


def inside(x, pitches, much=0.5, ring=0.035):
    """A voice inside of something hollow: a helmet, a chest of crystal."""
    hollow = kit.through(x, modes(0.25, [(f, ring, 1.0 / (i + 1) ** 0.5) for i, f in enumerate(pitches)], pure=True))[:len(x)]
    return (1 - much) * unit(x) + much * unit(hollow)


def heartbeat(deep=1.0):
    return mix((0.0, 1.0, kit.boom(0.4, 105 * deep, 42 * deep, 0.08)), (0.0, 0.25, kit.stone(0.2, 0.6)), (0.19, 0.7, kit.boom(0.4, 92 * deep, 38 * deep, 0.07)))


def chain(sec, many, pitch=1.0, density=1.0):
    """Links that run over one another: one rattling mass, not links one could count."""
    return kit.clutter(sec, many, lambda p: kit.clank(0.08, rnd(1300, 2300) * pitch, rnd(0.008, 0.022), 0.85, 1.0), density, 3600.0 * pitch)


def tramp(weight, ring, v, ring_much=0.35, dust=5):
    """A footstep of somebody huge."""
    return mix((0.0, 1.0, blow(0.72 * weight, 0.5)), (0.0, 0.5, kit.stone(0.25, 0.8 + 0.05 * v)), (0.004, ring_much, ring), (0.03, 0.35, kit.rubble(0.3, dust, 0.9)))
