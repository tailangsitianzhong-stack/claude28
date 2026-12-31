# Trial chamber edit

Somebody digs straight down, falls into a trial chamber, walks a little and a spawner wakes. His eyes grow, a flash on the drop of the music, and the
monsters pass in two rows, all shaking their heads in time; then one after the other, large, with a quick slide between them, and the breeze on
the second drop. At the end the first picture slides in again, so it loops. 12.6 seconds, upright, 60 pictures a second.

- `game/` – a mod for NeoForge that plays the first scene in the real game (a real trial chamber, seed 1) and films it picture by picture through his eyes.
  It also writes down every sound that the game plays (`notes.tsv`). `TRIAL=scout` finds chambers, `TRIAL=look` takes pictures of rooms,
  `TRIAL=models` writes the game's own models of the monsters to a file, `TRIAL=trial` films.
- `tools/mobs.py` – draws the monsters from those models with Blender (`bpy`), cut out: 40 pictures of a head that swings once to each side in two beats.
- `tools/steve.py` – he sees them: his eyes grow and the camera runs into them.
- `tools/edit.py` – everything together, counted in beats (180 a minute): rows, slides, names, what flies round them, hearts, sound.

```
cd game && TRIAL=trial TRIAL_OUT=<film> TRIAL_WIDE=1080 TRIAL_HIGH=1920 TRIAL_GUI=4 xvfb-run -s "-screen 0 2400x2400x24" ./gradlew runClient
python tools/mobs.py <textures> <models.txt> <drawings>/mobs zombie_baby,husk,stray,bogged,spider,breeze .75 7
python tools/steve.py <textures> <drawings>/steve .75 8
python tools/edit.py list <film>/trial          # the sound files that are needed
python tools/edit.py <film>/trial <drawings> <rooms> <textures> <sounds> <music> <out.mp4>
```

Nothing of the game itself (textures, models, sounds, pictures) and no music is kept here.
