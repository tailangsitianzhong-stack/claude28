# The genius

A villager with a far too large head plays chess against Steve. Black and white, cut to the music, in the manner of a video the user gave: 19 seconds, 1080×1920 (a square in the middle), 60 pictures a second.

He is not filmed in the game but in Blender (as a Python module), because the bodies of the game only bend where a limb begins.
Here they are the same boxes with the same pixels, but an arm, a leg and a back are drawn along a curve, so that elbow, knee and waist bend on the way.

| File | What it does |
|---|---|
| `tools/rig.py` | the bodies: `Person`, `genius` (suit, glasses, skull) and `steve` |
| `tools/props.py` | chess men, the board, the square earth, the study |
| `tools/stage.py` | camera, light, taking a picture |
| `tools/shots.py` | what he does: one class for each shot, `at(t)` is the pose at a time |
| `tools/edit.py` | the clock without an end, paper edges, words, music. `ink` leaves only the brightest or darkest part of a picture (the frames that bang, listed one by one in `hits`), `shaken` lets the picture swing after a cut |
| `tools/look.py` | the people from three sides, to look at them |

```sh
python3 -m venv v && v/bin/pip install bpy opencv-python-headless pillow     # Python 3.13, Blender 5.3
v/bin/python -B tools/shots.py <textures> <takes> study 6 360 4              # a draft: every 6th picture, small
v/bin/python -B tools/shots.py <textures> <takes> study 1 1080 4 0/4         # for good: the first of four parts
v/bin/python -B tools/edit.py <takes> <textures> <video with the music> out/minecraft-genius-1.mp4
```

`<textures>` is `assets/minecraft/textures` out of the game's own jar. Neither those, nor the music, nor the pictures are in git.
The times in `START` in `edit.py` follow the music. There are no subtitles (the user does not want them); the words behind him belong to the picture.
