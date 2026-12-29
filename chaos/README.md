# Minecraft Chaos

An upright short video (1080×1920, 60 fps, first person): three peaceful scenes that go wrong, and at last somebody quits the game.

1. **The village.** A walk along the road; a helicopter comes down spinning, then a plane; out of the smoke come five fighters who point their
   rifles. It ends before anybody shoots.
2. **The skeleton.** A cave, an old vault with a spawner and a skeleton before it. It turns its head, puts its hands together, and the dark
   swallows everything: ribs, a skull, a burning sky, and 9,999 arrows that all at once turn to the player.
3. **The mine.** Something is behind them. Nobody. Again nobody. The third time 145 monsters stand there and look. Esc, *Save and Quit to
   Title*, *Quit Game*.

What the user decided: no line of words, no music, no hiss of a creeper at the end, `@Minefoot` in the picture; the same frame as the jump video
(wide picture in the middle, the same blurred behind it). The fighters are nobody's: no flags, no signs. The place of the skeleton is our own and
not that of any series.

The world, the walking, the digging, the blasts, the monsters and the menus are the game's own. Only what it does not have is drawn by the mod
(`src/client`): `Machine` (helicopter and plane out of boxes with the patterns of blocks, and their wrecks), `Fireball`, `Domain`, `Arrows`; and
`tools/looks.py` paints the fighters and builds the rifle. The scenes are in `src/gametest`: `Takes` (what happens when), `Sets` (cave, domain,
mine), `Film` (picture by picture). Seed "1", the road at x 583 to 625, z 821.

    # JDK 25, xvfb; about 7 minutes in two games side by side (a copy of the project for the second one)
    export ALSOFT_DRIVERS=null
    CHAOS_FILM=/tmp/take CHAOS_TAKES=village xvfb-run -a ./gradlew runClientGameTest        # cave,domain,mine: mine has to be the last one
    #   for a draft: CHAOS_WIDE=480 CHAOS_EVERY=6 (under two minutes)
    python3 tools/edit.py /tmp/take <unpacked textures of the game> ~/.gradle/caches/fabric-loom/assets out/chaos.mp4 [3 for a preview]
