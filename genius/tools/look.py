"""look.py <textures> <out.png>: the people from the front, the side and behind, to look at them."""
import sys
import bpy, numpy as np
import rig, stage
TEX, OUT = sys.argv[1], sys.argv[2]
stage.fresh(700, 700, 6)
v = rig.genius(TEX)
s = rig.steve(TEX)
stage.world(0.25); stage.lamp((-40, -60, 60), (0, 0, 20), 60000, 25); stage.lamp((50, 30, 50), (0, 0, 20), 50000, 20)
s.lay(dict(at=(26, 0, 0)))
import time
for k, (yaw, pose) in enumerate(((0, {}), (55, dict(arms=({"hand": (7, -8, -3)}, {"hand": (-4, -5.5, 1)}), legs=({"foot": (2, -5, 2)}, {}))),
                                 (-20, dict(chest=(0, 45, 0), pelvis=(0, 14, 0), head=(0, 35, 0), hip=(0, 3, 0), arms=({"hand": (11, 6, -4)}, {"hand": (0, -4.5, -4), "elbow": (-1, 0, -.6)})))),):
    t = time.time()
    v.lay(dict(pose, turn=(yaw, 0, 0)))
    stage.camera((13, -120, 24), (13, 0, 21), 54)
    stage.shoot(f"{OUT}{k}.png"); print(k, round(time.time() - t, 2))
