# twist

Short films with a turn at the end, filmed in the real game (NeoForge 26.3, JDK 25), then seen again as a dark edit.

1. **The one watching is you**: Steve puts a camera straight and cooks at a fire, a creaking comes nearer whenever the camera looks aside. It only stands still while it is seen, and he has known all along who sees it.
2. **The machine**, all through the eyes of a friend: by day he looks in at Steve's window and sees dispensers put diamond armour on him at once when he steps on a plate. By night, while Steve sleeps upstairs, he creeps in and steps on it himself, and a pumpkin falls on his head. He turns round, and Steve stands on the stairs.
3. **In this town**: a town of today where one can see everybody's looks as rays. So nobody can cheat on a test, boyfriends are never safe, two rivals give themselves away in an interview (a machine follows their eyes), and what everybody looks at the most is a sheep: it walks away and all their looks come after it.
4. **Strongest weapon?**: diamond axe, diamond sword, netherite spear, netherite sword, and a cross for each: the iron golem does not care. A mace comes down, everything goes out, and what comes up out of the black is the hypergamy chart. Whoever looks at it turns into a screaming picture for a moment and is dead, from a zombie to the dragon; at last he turns it round and looks himself.

## How it is made

- `game/`: a mod that plays and films. `TWIST=<takes> TWIST_OUT=<folder> ./gradlew runClient` in a world called `twist`
  (a pale garden, see the places at the head of `Garden.java`) writes every take as pictures and `notes.tsv` (time, sounds, marks).
  Three pictures belong to one tick, so sixty a second; slow takes have more.
  Takes: `story, eyes, sets, leaves, side, low, behind, walks, you, ends`; `poses` shows how the creaking can stand.
  The second film (`House.java`, takes `h_sees, h_robs`; `h_day, h_night` are stills of the house) builds its house on a plain of sunflowers; `TWIST_FRIEND=<skin.png>`
  is what the friend wears. Its redstone really works. `Human.java` is the mouse and the keys of both of them.
- `tools/edit.py` (first film) and `tools/edit2.py` (second) `<film> <textures> <sounds> <music> <out.mp4>`: cut the takes to the beat of the music. `list <film>` tells which sounds of the game it needs.

The third film (`Town.java`, takes `t_build` once, then `t_open, t_test, t_date, t_press, t_sheep`) builds its town in `City.java`: shops, houses, towers, cars that drive, a square, a classroom, a hall. People keep to the walks and the square. Its people (`Folk.java`) go and look as real players did:
`tools/town.py <recordings> <skins> <folder>` cuts their ways and the throws of their view out of recordings and lays them so that nobody walks into another; `TWIST_FOLK=<folder>` plays them.
`tools/skins.py <folder>` draws the people, everyone different; `TWIST_SKINS=<folder>` dresses them.
`Rays.java` draws the rays in the world itself, so walls and bodies stop them. `tools/town_voice.py <folder of the voice> <out.wav>` speaks the story (a free machine voice played 1.36 times faster, at about 168 Hz), `tools/town_edit.py <folder of the takes> <out.wav> <out.mp4>` puts it all together, grades it and writes the words when they are said, and `tools/town_music.sh <film> <out.wav> <music> <out.mp4>` lays music under the voice; `tools/town_booms.py <film> <boom> <last sound> <out.mp4>` adds a boom each time a ray in the interview turns red, many when the sheep comes, and the last sound at the very end.

The fourth film: `w_places` looks for even ground in a village, a cherry grove, a warped forest, an ancient city and the End; `Weapon.java` has a take for every shot (`w_axe, w_sword, …, w_look, w_dead`), each as long as in the film with a quarter of a second more on both sides. Whoever plays in it (`Cast.java`) does what a function of the time says, so a blow can stop in the air. The chart is a picture from a file (`TWIST_CHART=<folder>` with `chart_<width>.png` in several sizes, `back.png`, and `scream.png`, which stands where a monster was before it dies); its corners are written down for every picture, and `tools/weapon_edit.py` lets light come from there. It cuts to the half beats of the track, with a second film beside it that has only the sounds of the game.

Steve's pupils are moved in a skin which is made from the game's own while it runs. Nothing of the game, its sounds, or the music is kept here.
