# how it feels to fight someone you know is stronger

A vertical short after the old meme picture: first the picture itself, then the same picture with Steve and the Twilight Forest's minotaur (3D, still), and when the music breaks loose one boss of the
Twilight Forest after the other over the whole screen, filmed in the real game from above, while his armour gets better from fight to fight.

| | |
|---|---|
| `tools/still.py` | the still picture, drawn in Blender after the painting's measures (`mobs.py` reads the mod's own models, `hero.py` is Steve) |
| `game/` | a client mod that plays the fights in the real game (Minecraft 26.3, NeoForge, Twilight Forest 4.11) and takes picture after picture |
| `tools/cuts.txt` | which moment of which fight, for how many beats |
| `tools/edit.py` | words, flashes, cuts on the beat, and the music |

## Filming

```
cd fight/game
FIGHT=naga,lich,mino,minoshroom,knights,ghast,yeti,queen,hydra FIGHT_EVERY=1 FIGHT_OUT=/some/folder FIGHT_WIDE=1192 FIGHT_HIGH=2160 ./gradlew runClient
```

The mod waits for each picture, so it does not matter how slow the computer is: three pictures belong to one tick of the game. The monsters fight by their own rules, and he plays with keys and mouse; so no run is like
the one before, and the best moments are chosen afterwards. The first run makes the world `fight` (seed 1). Without a screen: `xvfb-run`, `ALSOFT_DRIVERS=null`, `SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER=0`, and `earlyWindowControl = false` in
`run/config/fml.toml`. `FIGHT_SECONDS` makes every take that long; `FIGHT=map:x_y_z` prints the ground plan of a place.

## Cutting

```
python tools/still.py <textures> <mod sources> <mod pictures> still.png 1192 64
python tools/edit.py <takes> still.png <old picture> <music> <textures> out.mp4
```

The music goes from its beginning to 4.83 s and on from 19.32 s; one beat is 0.60365 s. Neither the mod, the picture nor the music is stored here.
