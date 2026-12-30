# Look up

A vertical short, 15 s, and it runs in a circle. Countless people stand on belts, each of them is given a telephone, no head comes up again, and at the end of the belts there is a cliff. That is a film on Steve's telephone. He gives it a
heart. He stands on the same belt.

| seconds | |
|---|---|
| 0 - 8 | one single flight backwards: a hand out of the ceiling gives her a telephone, her head falls, there are thousands, and there is the edge (Steve goes over it at 7.5 s, small, in the film he is looking at) |
| 8 - 12.25 | out of his screen, past his shoulder, up behind him: the same belts, the same edge |
| 12.25 - 15 | from the front: he goes over it without looking up, pushes the next film up while he falls, and that is the beginning of this one |

| | |
|---|---|
| `tools/folk.py` | the people: the skins of the game, joints that bend, and how they stand, wait, take it and hold it |
| `tools/place.py` | belts, edge, the hands, mist, and where everybody is at any moment (a row goes over the edge every half second) |
| `tools/shots.py` | the two cameras and Steve |
| `tools/screen.py` | what his telephone shows, with its signs |
| `tools/edit.py` | colours, glow, `@Minefoot`, sounds of the game, a track if there is one |

```
python tools/shots.py <textures> <atlas.png> film film 864 4 0/1 -1.1:8:.0166667      # QUICK=1 for the faster light
python tools/shots.py <textures> <atlas.png> tail film 432 4 0/1 8:13.95:.0333333     # the first third of a second as large as the rest
python tools/screen.py film tail screen
python tools/shots.py <textures> <atlas.png> steve steve 864 4 0/1 8:15:.0166667 screen
python tools/edit.py film steve <textures> <sounds> out.mp4 1 [music] [from second]
```

`atlas.png` is a sheet of four by four small vertical pictures for the telephones of the others. Pictures that are already there are not made again, and `0/2`, `1/2` share the work. Everything lies on 120 beats a minute.
