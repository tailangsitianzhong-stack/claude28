# twist

Short films with a turn at the end, filmed in the real game (NeoForge 26.3, JDK 25), then seen again as a dark edit.

1. **The one watching is you**: Steve puts a camera straight and cooks at a fire, a creaking comes nearer whenever the camera looks aside. It only stands still while it is seen, and he has known all along who sees it.
2. **The machine**, all through the eyes of a friend: by day he looks in at Steve's window and sees dispensers put diamond armour on him at once when he steps on a plate. By night, while Steve sleeps upstairs, he creeps in and steps on it himself, and a pumpkin falls on his head. He turns round, and Steve stands on the stairs.
3. **In this town**: a town of today where one can see everybody's looks as rays. So nobody can cheat on a test, boyfriends are never safe, two rivals give themselves away in an interview (a machine follows their eyes), and what everybody looks at the most is a sheep: it walks away and all their looks come after it.
4. **Strongest weapon?**: diamond axe, diamond sword, netherite spear, netherite sword, and a cross for each: the iron golem does not care. A mace comes down, everything goes out, and what comes up out of the black is the hypergamy chart. Whoever looks at it is dead, from a zombie to the dragon; at last he turns it round and looks himself.
5. **Everyone is AI**: the same town, but nothing in it is quite right: a neighbour with six arms, legs with nobody on them, somebody who melts into a cow, a friend who agrees with everything until his free limit is reached. Then an interview for the library, with Karen: every time he blinks, light comes out of his eyes, and there is less of the library each time. He only says sorry.
6. **They all turned into Diddy**: somebody finds his world black and white, with the same skull on every cow, pig, villager and golem (the Hypergamy mod next door does that). The golem gives a bottle instead of a poppy, the village is full of bottles, and then somebody comes nearer with one.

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

The fourth film: `w_places` looks for even ground in a village, a cherry grove, a warped forest, an ancient city and the End; `Weapon.java` has a take for every shot (`w_axe, w_sword, …, w_look, w_dead`), each as long as in the film with a quarter of a second more on both sides. Whoever plays in it (`Cast.java`) does what a function of the time says, so a blow can stop in the air. The chart is a picture from a file (`TWIST_CHART=<folder>` with `chart_<width>.png` in several sizes and `back.png`); its corners are written down for every picture, and `tools/weapon_edit.py` lets light come from there. It cuts to the half beats of the track, with a second film beside it that has only the sounds of the game.

Steve's pupils are moved in a skin which is made from the game's own while it runs. Nothing of the game, its sounds, or the music is kept here.

The fifth film: `tools/karen_voice.py <folder of the voices> <plan>` speaks every part (free machine voices) and writes down when everything happens; `tools/karen_skins.py <skins>` draws Karen in all her moods, his eyes open, half open, shut and glowing, the friend and new people; `Karen.java` (`TWIST=k_open,k_friend,k_cow_p,k_cow_p,k_cow,k_cow` upright; what changes over the shop is only seen from the next take on, so the cow is filmed twice, `TWIST=k_her,k_him` 1080x960, both with `TWIST_PLAN=<plan>`) films it in the built town; `tools/karen_edit.py <takes> <plan> <assets> <music> <boom> <out.mp4>` puts the two takes of the call one above the other and lets the light go from the lower one into the upper one. The one who becomes a cow is filmed twice from the same place, and the edit lets one picture flow into the other.

The sixth film (`Diddy.java`, takes `d_rage,d_all,d_crowd,d_gift,d_street,d_near`; `d_map` writes down the ground of the village): the look of the mobs comes from `../hypergamy` (`HYPERGAMY=<folder>` if it is elsewhere) and is only there for these takes. Nothing in it is moved by a script from outside: the mobs are the game's own, with its walking and looking, and he has only a mouse and keys; a door opens when the middle of his picture is on it and he clicks. `tools/oil.py <picture> <folder>` makes the bottle, a block and a thin item, out of a picture that is not kept here; `TWIST_OIL=<folder>` brings it into the game. `tools/didi_voice.py <folder of the voice> <folder>` speaks the lines: the voice of the town, mixed with a second one, with a wider melody that rises at the end of a cry. `tools/didi_edit.py <takes> <voice> <assets> <out.mp4>` puts it together with the sounds of the game, without music.

"Minecraft is for kids" (begun): `w_kids` in `Weapon.java` takes a picture of little animals in a cherry grove, `tools/kids_edit.py <picture> <font> <out.mp4>` makes what comes before the drop out of it.
