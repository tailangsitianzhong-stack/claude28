# Baby Oil

A mod for Minecraft 26.1.2, one jar for Fabric (with Fabric API) and NeoForge.

- **It spreads.** Half a day into a world one cow, where nobody looks, turns black and white and gets a skull for a face. Whom it touches turns too. It walks to others; over a fence the oil flies; villagers throw bottles. The young are never touched.
- **By day** they do what they always did, but now and then all of them stop and look at you. **At night** they come to you, and stand still as long as you look.
- **Oil.** Bottles stand on the floor, or are thrown (into the air, or anywhere while sneaking). The puddle is slippery, and whoever is hit turns.
- **The village.** From 6 on, villagers sell nothing but oil and fill their houses with it, and the iron golem holds out a bottle instead of a flower. From 14 on it rains oil, and the rivers turn into it.
- **Soap** (2 baby oil, coal or charcoal, a small flower: 4) is thrown: it cures, cleans the floor, and turns rivers back.
- **The oil golem** comes when 10 are cured after the rains have begun. 200 health; a soap takes 20, everything else counts half. When it falls apart the colours come back from there. And then, look at yourself.

`/babyoil start | stop | turn <who> | cure | stare | golem | stage 0-3 | speed 0-100` is for making videos; nobody needs it to play. `speed 0`: nobody turns anybody.

It takes about three minutes for a third of a village. The first versions of `../hypergamy` do not run beside it.

Grey and skull are those of `../hypergamy` (which stays as it is: `../twist` builds with it), only that every mob has its own shade now.

- `tools/pictures.py` draws the pictures and writes the models.
- `tools/bottle.py` takes another bottle, made by `../twist/tools/oil.py`; `OIL=<folder> ./gradlew build` builds with it. Such a picture is not kept here.
- `xvfb-run -a ./gradlew runClientGameTest` plays all of it and takes pictures; `PARTS=night,golem` only these, `PARTS=real` in a real village.
- The skull is after Twemoji (CC-BY 4.0).

## Films

`film/` plays the mod in the real game and films it picture by picture (NeoForge). `FILM=places` looks for even ground in the next village, `FILM=group` takes a picture of the village with a dozen mobs, `FILM=backs_out FILM_SKIN=<skin.png> FILM_OUT=<folder> FILM_WIDE=1080 FILM_HIGH=1920 ./gradlew runClient` films "the iron golem backs out": he comes running and jumping, with what one carries in survival, and the boss breaks out of the floor before him. He builds an iron golem as he runs past, punches twice towards the boss ("that one!"), and when he looks round again the golem is four blocks of iron and a pumpkin. His mouse does only what real players have done: `film/moves.py <recordings> <moves.txt>` cuts throws and trembling out of OpenAI's VPT recordings (not kept here), `FILM_MOVES=<moves.txt>` brings them in. `BABYOIL=<jar>` is the mod it films; `FILM_HAND=<number>` is another hand on the mouse (4 is the one in the film). `film/edit.py <take> <assets> <out.mp4> <from> <to>` brightens it and adds the sounds of the game that were heard, without music.
