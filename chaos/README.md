# Minecraft Chaos

An upright short video (1080×1920, 60 fps, first person): three peaceful scenes that go wrong, and at last somebody quits the game.

1. **The village.** Steve, all in iron, runs in; five helicopters and five planes come down at once, the last one on the house next to him; out of
   the smoke come five fighters who point their rifles. It ends before anybody shoots.
2. **The skeleton.** A real cave, a real vault with its spawner (found by `Scout`), and a skeleton with its back to him. It turns, drops its bow,
   puts its hands together, and the dark swallows everything: it sits on a throne, one leg over the other, with 9,999 arrows already in the air all
   round. It lifts a finger; all of them turn to him.
3. **The mine.** The hiss of a creeper behind him. Nobody. Again. The third time 145 monsters stand there and look. Esc, *Save and Quit to
   Title*, *Quit Game*.

What the user decided: no line of words, no count, no music, no hiss at the very end, `@Minefoot` in the picture; short and full; nothing may move
like a bot; the skin is Steve. The frame is that of the jump video (wide picture in the middle, the same blurred behind it). The fighters are
nobody's: no flags, no signs. The place of the skeleton, its throne and its sign are our own and not those of any series.

The edit (`tools/edit.py`) starts where the eyes go up to the helicopters and makes two videos (`PARTS`): the village and the
skeleton, 1.5 times as fast, and the mine by itself, as fast as it was played (`<name>-mine.mp4`).

The world, the walking, the digging, the blasts, the monsters and the menus are the game's own. `Hand` is the hand on the mouse (throws it, lands
beside, puts it right, fidgets), `Feet` the fingers on W A S D. Only what the game does not have is drawn by the mod (`src/client`): `Machine`
(helicopters and planes out of boxes with the patterns of blocks, and their wrecks), `Fireball`, `Domain`, `Arrows`, `Bones` (the game's skeleton
with elbows, knees and fingers, and the throne); and `tools/looks.py` paints the fighters and builds the rifle. The scenes are in `src/gametest`:
`Takes` (what happens when), `Sets` (domain, mine), `Film` (picture by picture). Seed "1", the road at x 583 to 625, z 821; the cave at 964 -34 748.

    # JDK 25, xvfb; about 7 minutes in two games side by side (a copy of the project for the second one)
    export ALSOFT_DRIVERS=null
    CHAOS_FILM=/tmp/take CHAOS_TAKES=village xvfb-run -a ./gradlew runClientGameTest   # cave,domain,mine
    #   for a draft: CHAOS_WIDE=480 CHAOS_EVERY=6 (under two minutes)
    python3 tools/edit.py /tmp/take <unpacked textures of the game> ~/.gradle/caches/fabric-loom/assets out/chaos.mp4 [every nth picture: 1, or 3 for a preview] [-mine: only that one]

In the mine nobody's movements are made up: `src/gametest/resources/mine.tsv` (from `tools/hands.py`) is how real people looked, walked and dug when
they turned round while digging, out of the recordings of OpenAI's Video-Pre-Training; `Track` plays it in the game. `hands.py` wants the three
recordings it names, and `buttons.json`: `[recording, from line, to line of the click, x, y]` for ways of a mouse to a button.

The fourth scene of the first video is the plains at night (`Takes.plains`, at -671 66 -416, found with `CHAOS_FLAT=1600`): real hands again until the
shield is up, then one arrow, then 8 in every tick, real ones, until the shield breaks.

After it comes an enderman at dusk (`Takes.dusk`, at -831 67 -671; `dusk.tsv` is again a real person who runs up, strikes and looks about). It is gone in
the moment of the blow, and from there on the scene is acted: `Ender` is an enderman with elbows, knees and claws whose poses are blended one into the
next, `Director.camera` looks from in front, and `Director.acts` moves the player's own model.

Music of the user's own choosing goes under a finished video with `python3 tools/music.py <video> <music> <out.mp4>`. The music is not kept in this repository.

## How far does TNT throw a villager?

A video of its own (`Cannon`, `tools/tnt.py`, 23 s): 1, 100, 1,000, 10,000 and 1,000,000 TNT; the last of them so fast that he burns up in the air.

    CHAOS_THROW=1,100,1000,10000 xvfb-run -a ./gradlew runClientGameTest           # Measure: what real blasts do with a real villager
    CHAOS_FILM=/tmp/take CHAOS_TNT=all xvfb-run -a ./gradlew runClientGameTest     # nine minutes; or one,launch100,fly100,land100,...
    python3 tools/tnt.py /tmp/take <unpacked textures of the game> ~/.gradle/caches/fabric-loom/assets out/tnt.mp4 [every nth picture]

One TNT gives him 0.71 blocks a tick ahead and 0.40 up, and it adds up exactly to 10,000 of them. He came down 504 blocks away from 100; 3.7, 5,042 and
50,425 for the others follow from how the game slows him down. The cannon (878 67 398) is 504 blocks from the village, and he comes down in the places that
are really so far away in that direction. The TNT in the picture is counted, all of the million; in the picture he is a `Puppet` that goes those ways, lower
than he really would (100 of them throw him 1,500 high), and what blows up is drawn. Space, the fire and the embers are `Flight`; the world seen from above is
the real map (`CHAOS_LAND`).
