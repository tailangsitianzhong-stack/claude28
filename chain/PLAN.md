# Arrow Chain

A comic scene for a short video: a mod of its own (Minecraft 26.1.2, Fabric).

## The scene (30–40 s)

1. **Cave** – the player fights a skeleton and steps aside from its arrow.
2. The arrow hits the skeleton behind, which turns round: the two shoot at each other.
3. A stray arrow hits a third, and the whole cave is brawling.
4. One arrow goes into the Nether portal.
5. **Nether** – it hits a wither skeleton, and there is a brawl there too.
6. An arrow taps the sleeping Wither. Everybody freezes, **everybody's eyes go perfectly round**, and the Wither rises.
7. All of them run for the portal together.
8. Back in the cave they breathe again, and the Wither's head comes out of the portal.

Decided with the user: no "!?" marks over heads; round eyes when the Wither wakes; the player sees their own fight in first person and a
camera follows the arrow from the moment it misses; **no words at all**, neither in the mod nor in the finished video.

## Rounds

1. The stage and `/chain arena`, `/chain remove` — **done** (0.1.0)
2. The chain: arrows, brawls, the Wither, the flight, a camera for all of it, and the clip for those who are hit; `/chain start`,
   `/chain stop` — **done** (0.2.0)
3. Round eyes, arms in the air, sounds of its own, nothing written on the screen, R to play it again — **done** (0.3.0)
4. The video, from the user's recording

## How it works

- Everything is run by a script, so that each take is the same.
- The nether is a set in the same world: what goes into the cave's portal comes out of the set's (`Gates`), with no loading screen.
  Portals marked with a lodestone under the frame take nobody to the real Nether (`NetherPortalBlockMixin`).
- `Script` says who is where and what is shot when, in ticks and in the stage's own places; `Scene` plays it in the player's own game with
  bodies that only exist there (`Props`). Only the first arrow asks where the player stands: it always goes just past them.
- Wither skeletons fight with stone swords (the user), so the arrow that wakes the Wither is a skeleton's that misses one of them.
- Whoever is hit by one of the four stray arrows is replaced by a cut-out clip from the user (`Reaction`): as it is for skeletons, black for
  wither skeletons, black with three heads for the Wither. The clip is not ours, so its pictures are not in the source; the built jar in `releases/` has them, as the user wants to download it from GitHub:
  `python3 -I chain/tools/gen_reaction.py CLIP` writes it to `chain/clip`, and a build then has it. Without it they are only hit.
- Fright (`Looks`): round eyes on the head and arms in the air, for whoever has `wide` and `panics` at that moment. Sounds and the picture of
  the eye come from `chain/tools/gen_sounds.py`.
- Test: `xvfb-run -a ./gradlew :chain:runClientGameTest -Pchain` (CHAIN_TEST=stage or =scene for one part)
