"""Steve, just as the game has him, and what he holds."""
import math
import sys
from pathlib import Path

import numpy as np
from mathutils import Matrix

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
import mobs  # noqa: E402
import rig  # noqa: E402
import village as V  # noqa: E402
from rig import Person, paint, turn, unit  # noqa: E402


class Hero(Person):
    """His body, and where its parts are."""

    def lay(self, pose):
        super().lay(pose)
        p = dict(rig.POSE, **pose)
        self.whole = turn(*p["turn"])
        self.hip_at = np.array(p["at"], float) + self.whole @ (np.array([0, 0, self.hips]) + p["hip"]) * p["size"]


def hero(tex):
    who = rig.steve(tex, "hero", plain=True)
    who.__class__ = Hero
    return who


def sword(name="iron_sword", size=.98, deep=1.0, mod=False):
    a = V.item(name) if not mod else np.array(mobs.Image.open(mobs.TF / f"item/{name}.png").convert("RGBA"), float)
    a = a[:a.shape[1]]  # one that moves has all its pictures below each other
    o = V.solid(name, a, size, deep)
    o["size"] = size
    return o


def wield(ob, at, way, edge, back=5.6):
    """way: where it points; edge: where its other side of the picture looks; back: how far the hand is from the middle of the picture, in its points."""
    way = unit(way)
    b = unit(np.asarray(edge, float) - way * (way @ np.asarray(edge, float)))
    k = 1 / math.sqrt(2)
    x, z = (way + b) * k, (way - b) * k
    m = np.eye(4)
    m[:3, :3] = np.stack([x, np.cross(z, x), z], 1)
    s = ob["size"]
    m[:3, 3] = np.asarray(at) + way * back * math.sqrt(2) * s
    ob.matrix_world = Matrix(m.tolist())


def shield(tex):
    a = rig.skin_of(Path(tex) / "entity/shield/shield_base_nopattern.png")
    return mobs.boxes("shield", [((0, 0), (-6, -11, -2), (12, 22, 1), 0, False), ((26, 0), (-1, -3, -1), (2, 6, 6), 0, False)], (64, 64), paint("shield", a, .6, .4, clear=True), mobs.ONLY)


def bear(ob, at, face, up=(0, 0, 1)):
    """The shield: where it looks."""
    f = unit(face)
    u = unit(np.asarray(up, float) - f * (f @ np.asarray(up, float)))
    m = np.eye(4)
    m[:3, :3] = np.stack([np.cross(-f, u), -f, u], 1)
    m[:3, 3] = at
    ob.matrix_world = Matrix(m.tolist())
