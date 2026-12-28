# Arrow Chain

A comic scene for a short video: a mod of its own (Minecraft 26.1.2, Fabric).

## The scene (30–40 s)

1. **Cave** – the player fights a skeleton and steps aside from its arrow.
2. The arrow hits the skeleton behind, which turns round: the two shoot at each other.
3. A stray arrow hits a third, and the whole cave is brawling.
4. One arrow goes into the Nether portal.
5. **Nether** – it hits a wither skeleton. That one and two more come **out of the portal into the cave**, and the brawl gets bigger.
6. Another arrow goes through the portal and hits the Wither, far out over the lava. It turns round and comes.
7. In the cave nobody moves; the Wither bursts out of the portal. **Everybody's eyes go perfectly round.**
8. All of them run, wither skeletons and all, with the Wither behind them, and the picture ends while they are still running.

Decided with the user: no "!?" marks over heads; round eyes when the Wither comes; the fighting stays in the cave, those from the nether
come over when they are hit; the player sees their own fight in first person and a
camera follows the arrow from the moment it misses; **no words at all**, neither in the mod nor in the finished video.

## Rounds

1. The stage and `/chain arena`, `/chain remove` — **done** (0.1.0)
2. The chain: arrows, brawls, the Wither, the flight, a camera for all of it, and the clip for those who are hit; `/chain start`,
   `/chain stop` — **done** (0.2.0)
3. Round eyes, arms in the air, sounds of its own, nothing written on the screen, R to play it again — **done** (0.3.0)
4. Real land instead of a built set, nobody to be seen before the arrow gets to them, arrows three times as fast, and the end in the middle of the
   flight — **done** (0.4.0)
5. A film of it with a player who looks like Steve (`ChainFilm`, `chain/tools/film_sound.py`) — **done** (0.4.1)
6. Iron armour and a shield, blows at the first skeleton that count, and movements like those of somebody at the keys — **done** (0.4.3)
7. The upright video for Shorts

## How it works

- Everything is run by a script, so that each take is the same.
- The stage is land that the game has generated itself (seed 7741): a cave (start at x -103, y 6, z -13) and a shore of the nether (portal at x 46,
  y 43, z 293). `chain/tools/gen_terrain.py` cuts both out of dumps and writes `data/arrowchain/stage/*.bin`; `Terrain` reads them and knows where
  the ground is, so actors walk on it. Only what can be seen is kept.
- **Not staged** (the user): whoever a stray arrow hits is in the dark or in the fog at the end of its way and is found by following it. The
  others come running afterwards. Nobody but the first opponent is there at the beginning.
- `Mood` gives the camera the fog, light and sound of the real Nether, or of a dark cave, while it is on the stage.
- The nether lies above the cave in the same world: what goes into the cave's portal comes out of the other (`Gates`), with no loading screen.
  Portals marked with a lodestone or crying obsidian under the frame take nobody to the real Nether (`NetherPortalBlockMixin`).
- `Script` says who is where and what is shot when, in ticks and in the stage's own places; `Scene` plays it in the player's own game with
  bodies that only exist there (`Props`). Only the first arrow asks where the player stands: it always goes just past them.
- The first skeleton can really be struck by the player (`Scene.struck`): it flashes, is knocked back, and backs away before they stand in each
  other (`Actor.gives`). Later the player's double moves as keys would move it (`Actor.plays`: eight directions, full speed or nothing), turns
  like a hand at the mouse, and holds the shield up (`blocks`). Whoever comes without armour or shield gets iron ones for the scene.
- Wither skeletons fight with stone swords (the user), so the arrow that wakes the Wither is a skeleton's that misses one of them.
- Whoever is hit by one of the four stray arrows is replaced by a cut-out clip from the user (`Reaction`): as it is for skeletons, black for
  wither skeletons, black with three heads for the Wither. The clip is not ours, so its pictures are not in the source; the built jar in `releases/` has them, as the user wants to download it from GitHub:
  `python3 -I chain/tools/gen_reaction.py CLIP` writes it to `chain/clip`, and a build then has it. Without it they are only hit.
- Fright (`Looks`): round eyes on the head and arms in the air, for whoever has `wide` and `panics` at that moment. Sounds and the picture of
  the eye come from `chain/tools/gen_sounds.py`.
- Test: `xvfb-run -a ./gradlew :chain:runClientGameTest -Pchain` (CHAIN_TEST=stage or =scene for one part)
