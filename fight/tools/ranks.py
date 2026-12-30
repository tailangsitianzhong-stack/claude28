"""Steve in front of nothing, in one armour after the other: ranks.py <textures> <mod sources> <mod pictures> <folder> [width] [samples] [names]"""
import sys
from pathlib import Path

import bpy
import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[2] / d) for d in ("bed/tools", "genius/tools")]
sys.path.insert(0, str(Path(__file__).resolve().parent))
import gear  # noqa: E402
import hero as H  # noqa: E402
import mobs  # noqa: E402
import stage  # noqa: E402
from still import lay, pose  # noqa: E402

TEX, SRC, PICS, OUT = sys.argv[1:5]
WIDE = int(sys.argv[5]) if len(sys.argv) > 5 else 540
SAMPLES = int(sys.argv[6]) if len(sys.argv) > 6 else 16
NAMES = sys.argv[7].split(",") if len(sys.argv) > 7 else list(gear.KINDS)
# he stands turned a little to the side, his sword low; in the last one he lifts it
STAND = dict(turn=(24, 0, 0), pelvis=(0, 0, 0), chest=(-10, 4, 0), head=(-12, 4, 0), handL=(8.2, -2.2, -10.6), handR=(-8.6, -4.4, -9.8), elbowL=(1, .6, -.2), elbowR=(-1, .6, -.2),
             footL=(3.6, -1.6, 0), footR=(-3.4, 1.8, 0), kneeL=(.25, -1, 0), kneeR=(-.25, -1, 0))
LOW = ((-.30, -.70, -.58), (-.3, -.3, .9))
RAISED = STAND | dict(turn=(16, 0, 0), chest=(-14, -4, 0), head=(-4, 6, 0), handR=(-9.6, -7.0, 2.4), elbowR=(-1, .2, -.8), footL=(4.4, -2.6, 0), footR=(-4.2, 2.6, 0), hip=(0, 0, -.5))
HIGH = ((-.16, -.30, 1), (-.6, -.8, 0))
RIM = dict(iron=(1, 1, 1), steeleaf=(.45, 1, .35), diamond=(.3, 1, .95), knightmetal=(.8, 1, .55), yeti=(.35, .6, 1), fiery=(1, .45, .08))

if __name__ == "__main__":
    stage.fresh(WIDE, WIDE * 16 // 9, SAMPLES, 0)
    bpy.context.scene.cycles.denoising_quality = "HIGH"
    mobs.begin(TEX, SRC, PICS)
    steve = H.hero(TEX)
    stage.world(.30, (.9, .92, 1))
    stage.lamp((-34, -60, 62), (0, 0, 20), 26000, 22, (1, .97, .92))
    rims = [stage.lamp((s * 46, 38, 44), (0, 0, 20), 52000, 16) for s in (-1, 1)]
    stage.camera((0, -96, 9), (-1, 0, 20), 53)
    for name in NAMES:
        g = gear.Outfit(name, gear.KINDS[name], .32)
        last = name == "fiery"
        p = pose(RAISED if last else STAND)
        lay(steve, p, HIGH if last else LOW, g.sword)
        g.lay(p)
        for l in rims:
            l.data.color = RIM[name]
        stage.shoot(Path(OUT) / f"{name}.png")
        g.hide()
