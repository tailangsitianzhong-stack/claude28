# twist

Short films with a turn at the end, filmed in the real game (NeoForge 26.3, JDK 25), then seen again as a dark edit.

1. **The one watching is you**: Steve puts a camera straight and cooks at a fire, a creaking comes nearer whenever the camera looks aside. It only stands still while it is seen, and he has known all along who sees it.
2. **The machine**: a friend peeps while dispensers put diamond armour on Steve, and steps on the plate himself. A pumpkin with the curse of binding falls on his head: Steve had seen him, and had thrown the lever that says what comes out.

## How it is made

- `game/`: a mod that plays and films. `TWIST=<takes> TWIST_OUT=<folder> ./gradlew runClient` in a world called `twist`
  (a pale garden, see the places at the head of `Garden.java`) writes every take as pictures and `notes.tsv` (time, sounds, marks).
  Three pictures belong to one tick, so sixty a second; slow takes have more.
  Takes: `story, eyes, sets, leaves, side, low, behind, walks, you, ends`; `poses` shows how the creaking can stand.
  The second film (`Booth.java`, takes `b_dress, b_near, b_peeps, b_tries, b_blind, b_stumbles, b_stuck, b_knows, b_lever, b_leaves, b_you, b_ours`)
  stands on a plain of sunflowers; `TWIST_FRIEND=<skin.png>` is what the friend wears. Its redstone really works, `b_test` prints what the wires do.
- `tools/edit.py` (first film) and `tools/edit2.py` (second) `<film> <textures> <sounds> <music> <out.mp4>`: cut the takes to the beat of the music. `list <film>` tells which sounds of the game it needs.

Steve's pupils are moved in a skin which is made from the game's own while it runs. Nothing of the game, its sounds, or the music is kept here.
