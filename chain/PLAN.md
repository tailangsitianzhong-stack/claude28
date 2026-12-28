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
camera follows the arrow from the moment it misses; large words in English.

## Rounds

1. The stage and `/chain arena`, `/chain remove` — **done** (0.1.0)
2. The chain: arrows, brawls, the Wither, the flight
3. Camera, round eyes and the other staging, sounds
4. The video, from the user's recording

## How it works

- Everything is run by a script, so that each take is the same.
- The nether is a set in the same world: what goes into the cave's portal comes out of the set's (`Gates`), with no loading screen.
  Portals marked with a lodestone under the frame take nobody to the real Nether (`NetherPortalBlockMixin`).
- Test: `xvfb-run -a ./gradlew :chain:runClientGameTest -Pchain`
