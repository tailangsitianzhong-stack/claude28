# Never dig straight down

Somebody finds diamonds in the deepslate, digs them from above, falls into an ancient city and wakes the warden. A flash, and he is the dog of the
old picture, with the dinosaur behind him. 15 seconds, upright, 60 pictures a second.

- `game/` – a mod for NeoForge that plays the scene in the real game (a real ancient city, seed 1) and films it picture by picture through his eyes.
  It also writes down every sound that the game plays (`notes.tsv`). `DIG=scout` finds cities, `DIG=look` takes pictures from places, `DIG=dig` films.
- `tools/meme.py` – the picture at the end, made with Blender (`bpy`); `tools/night.py` – makes it look like a cheap camera in the dark.
- `tools/edit.py` – speeds, colours, shaking, flash and sound. Music can be given as the last argument; a `boom.ogg` among
  the sounds is played as the sculk sensor hears him and with the picture at the end, a `diamond.ogg` as he sees the diamonds. `KEEP=<old.mp4>` changes only the sound.
  `OLD=<picture>` lets the old picture flash up after the first boom, with a boom of its own.

```
cd game && DIG=dig DIG_OUT=<film> DIG_WIDE=1080 DIG_HIGH=1920 DIG_GUI=4 xvfb-run -s "-screen 0 2400x2400x24" ./gradlew runClient
python tools/meme.py <textures> <meme.png> 1620 48
python tools/edit.py list <film>/dig          # the sound files that are needed
python tools/edit.py <film>/dig <meme.png> <textures> <sounds> <out.mp4>
```

Nothing of the game itself (textures, sounds, pictures) is kept here.
