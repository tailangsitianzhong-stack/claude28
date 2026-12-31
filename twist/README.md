# twist

Short films with a turn at the end, filmed in the real game (NeoForge 26.3, JDK 25), then seen again as a dark edit.

1. **The one watching is you**: Steve puts a camera straight and cooks at a fire, a creaking comes nearer whenever the camera looks aside. It only stands still while it is seen, and he has known all along who sees it.
2. **The machine**, all through the eyes of a friend: by day he looks in at Steve's window and sees dispensers put diamond armour on him at once when he steps on a plate. By night, while Steve sleeps upstairs, he creeps in and steps on it himself, and a pumpkin falls on his head. He turns round, and Steve stands on the stairs.

## How it is made

- `game/`: a mod that plays and films. `TWIST=<takes> TWIST_OUT=<folder> ./gradlew runClient` in a world called `twist`
  (a pale garden, see the places at the head of `Garden.java`) writes every take as pictures and `notes.tsv` (time, sounds, marks).
  Three pictures belong to one tick, so sixty a second; slow takes have more.
  Takes: `story, eyes, sets, leaves, side, low, behind, walks, you, ends`; `poses` shows how the creaking can stand.
  The second film (`House.java`, takes `h_sees, h_robs`; `h_day, h_night` are stills of the house) builds its house on a plain of sunflowers; `TWIST_FRIEND=<skin.png>`
  is what the friend wears. Its redstone really works. `Human.java` is the mouse and the keys of both of them.
- `tools/edit.py` (first film) and `tools/edit2.py` (second) `<film> <textures> <sounds> <music> <out.mp4>`: cut the takes to the beat of the music. `list <film>` tells which sounds of the game it needs.

Steve's pupils are moved in a skin which is made from the game's own while it runs. Nothing of the game, its sounds, or the music is kept here.
