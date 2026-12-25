"""The list of all sounds, filled by the files that describe them."""
SOUNDS = {}

# how loud each kind is, in dB
LOUD = {"huge": -9.5, "big": -10.5, "skill": -12.0, "hit": -11.0, "blow": -11.0, "small_blow": -13.0, "swing": -13.0, "tell": -14.0, "big_tell": -12.5, "roar": -12.5,
        "step": -16.0, "roll": -18.0, "tick": -16.0, "hurt": -17.0, "death": -14.0, "idle": -24.0, "hum": -23.0, "shimmer": -20.0}


def sound(name, kind, variants=1, ticks=0, ja=None, en=None, natural=False, clear=False):
    """kind: one of those above, or how loud its loudest moment is, in dB: for what has weight, so that the heavy is louder than the light.
    ticks: a warning takes exactly so long. The game plays it slower or faster for a monster that takes more or less time.
    For the swing of a weapon: so long before the blow it begins.
    natural: with its balance and its peaks left alone, for thunder: overtones and flattened waves are what make it tinny.
    clear: a weapon, see keen."""
    assert not isinstance(kind, str) or kind in LOUD, kind

    def add(make):
        assert name not in SOUNDS, name
        SOUNDS[name] = dict(kind=kind, variants=variants, ticks=ticks, ja=ja, en=en, natural=natural, clear=clear, make=make)
        return make
    return add
