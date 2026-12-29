# How High Can You Jump?

An upright short video (1080×1920, 60 fps, English): eleven ways to jump in Minecraft, from the lowest to the highest. A project of its own
(Minecraft 26.1.2, Fabric, Java 25). The player really jumps, with the real keys and the rules of the game; the heights are what comes out.

| | way | blocks |
|---|---|---|
| 1 | Honey Block | 0.38 |
| 2 | Normal Jump | 1.25 |
| 3 | Leaping II Potion | 2.52 |
| 4 | Max Jump Horse | 5.92 |
| 5 | Slime + Piston | 6.43 |
| 6 | Wind Charge | 8.35 |
| 7 | Wind Burst III | 25.06 |
| 8 | Riptide III Trident | 39.23 |
| 9 | 6x TNT | 62.04 |
| 10 | Elytra Launcher | 89.79 (75 to 90, the rocket burns longer or shorter) |
| 11 | 100 Wind Charges, all in the same moment | 4,808 |

Decided with the user: English only; villagers get hurt for the fun of it, with the game's own voice and movements (no stretched scream, no
letters for it, no arms in the air, no round eyes).

- `Measure`: `JUMP_MEASURE=all xvfb-run -a ./gradlew runClientGameTest` – how high each way goes, in a flat world
- `Takes`: `JUMP_FILM=folder [JUMP_TAKES=honey,tnt] [JUMP_WIDE=360 JUMP_EVERY=6] ...` – films them, picture by picture (`Film`), on the
  stage next to a village (`Stage`, seed 1)
- `Scout`: `JUMP_SCOUT=1,2,3 ...` – looks for places to film
- `tools/edit.py`: cuts the takes, writes the words, mixes the sounds the game made; a change of words or times needs no new take

`ALSOFT_DRIVERS=null` is needed on a machine without sound, or no sounds are written down.
