# Made in bed

What the villager outside sees while Steve sleeps: time runs away and only he stays at normal speed.

- `tools/village.py` – the village out of the game's blocks, wheat that grows and withers, bed, items, blocks that let go of the ground
- `tools/people.py` – the cleric villager (`ragged`: the same man, his clothes torn) and Steve who can yawn; bodies come from `../genius/tools/rig.py`
- `tools/sky.py` – the sky, painted behind the film: only day and night, the square sun and the square moon
- `tools/shots.py` – all that moves: `shots.py <textures> <folder> <shot> [every nth] [width] [samples] [part/parts]`; shots: bed, field, sky, grow, bread, primes, eye, morning, again
- `tools/edit.py` – `edit.py <takes> <textures> <assets of the game> <out.mp4> [every nth] [width] [sound for the turning sky]`: sky behind it, cuts, the mark
- `tools/sound.py` – all one hears; only sounds of the game, unchanged, and the loop out of the given file

Day and night never change more than 2.5 times a second, because faster flicker is unpleasant and can be dangerous for some people.

The game's textures and sounds are not in this repository.
