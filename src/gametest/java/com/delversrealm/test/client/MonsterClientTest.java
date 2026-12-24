package com.delversrealm.test.client;

import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.client.CompanionGeometry;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.world.ModDimensions;
import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Seraph;
import com.delversrealm.enemy.SiegeBeast;
import com.delversrealm.enemy.StormSoldier;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Renders the monsters of the dungeons and saves screenshots of every one of them standing, walking and in each of
 * its attacks. Also writes the vertices of the models in every animation to monster_vertices.txt, which
 * tools/check_companion_models.py compares with Blockbench.
 *
 *   DR_CLIENT_TEST=monsters xvfb-run -a ./gradlew runClientGameTest
 */
public class MonsterClientTest implements FabricClientGameTest {
	/** The six of a theme: front line, ranged, heavy, support, guardian, boss. */
	private static final String[][] THEMES = {
			{"ruin_soldier", "ruin_archer", "ruin_golem", "ruin_acolyte", "ruin_seraph", "ruin_knight_lord"},
			{"crystal_soldier", "crystal_archer", "crystal_golem", "crystal_mausoleum_acolyte", "crystal_mausoleum_seraph",
					"mausoleum_crystal_golem"},
			{"ember_soldier", "ember_archer", "ember_golem", "ember_acolyte", "ember_siege_beast", "ember_forge_master"},
			{"ocean_soldier", "ocean_archer", "ocean_golem", "ocean_acolyte", "ocean_seraph", "ocean_leviathan"},
			{"storm_soldier", "storm_archer", "storm_golem", "storm_acolyte", "storm_seraph", "storm_swordmaster"},
			{"blood_soldier", "blood_archer", "blood_golem", "blood_acolyte", "blood_seraph", "blood_reaper"}};
	private static final String[] THEME_NAMES = {"ruins", "crystal", "ember", "ocean", "storm", "blood"};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("monsters")) {
			return;
		}
		context.runOnClient(client -> dumpVertices(Path.of("monster_vertices.txt"), java.util.Arrays.stream(THEMES).flatMap(java.util.Arrays::stream).toList()));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(40);
			});
			for (String cmd : new String[] {
					"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (int theme = 0; theme < THEMES.length; theme++) {
				String[] six = THEMES[theme];
				String prefix = THEME_NAMES[theme] + "_";
				lineup(context, server, six, prefix);
				walking(context, server, six, prefix);
				small(context, server, six, prefix);
				guardian(context, server, six, prefix);
				if (prefix.equals("blood_")) {
					crystals(context, server);
				}
				if (prefix.equals("storm_")) {
					lightning(context, server);
				}
				boss(context, server, six, prefix);
			}
			// in the dark, what glows in their textures still shines
			server.runCommand("time set midnight");
			for (int theme = 0; theme < THEMES.length; theme++) {
				for (int i = 0; i < 4; i++) {
					summon(server, THEMES[theme][i], -7.5 + theme * 3.4 + i % 2 * 1.4, 5 + i / 2 * 2.5, 165);
				}
			}
			server.runCommand("tp @p 0.0 -58.2 -1.0 0 12");
			context.waitTicks(100);
			context.takeScreenshot("glow_at_night");
			clear(context, server);
			summon(server, THEMES[0][4], 2.5, 8, 165);
			summon(server, THEMES[0][5], -3.0, 11, 165);
			server.runCommand("tp @p 0.0 -57.0 -3.0 0 5");
			context.waitTicks(30);
			context.takeScreenshot("glow_at_night_ruins_large");
			context.runOnClient(client -> client.options.hideGui = false);
		}
		ruinsDungeon(context);
	}

	/** All of them side by side, from the front and from the back. */
	private static void lineup(ClientGameTestContext context, TestServerContext server, String[] six, String prefix) {
		double[] at = {-6.5, -4.6, -2.6, -0.4, 2.4, 7.0};
		for (int yaw : new int[] {180, 30}) {
			for (int i = 0; i < six.length; i++) {
				summon(server, six[i], at[i], 10, yaw);
			}
			server.runCommand("tp @p 0.0 -58.6 -8.0 0 0");
			context.waitTicks(30);
			context.takeScreenshot(prefix + (yaw == 180 ? "lineup_front" : "lineup_back"));
			clear(context, server);
		}
	}

	/** Carried along, which plays the walking animation. */
	private static void walking(ClientGameTestContext context, TestServerContext server, String[] six, String prefix) {
		for (int i = 0; i < 4; i++) {
			summon(server, six[i], -6.0 + i * 2.0, 6, -90);
		}
		server.runCommand("tp @p -0.5 -59.6 0.5 0 5");
		context.waitTicks(10);
		for (int i = 0; i < 24; i++) {
			server.runCommand("execute as @e[type=!player] at @s run tp @s ~0.12 ~ ~");
			context.waitTicks(1);
		}
		context.takeScreenshot(prefix + "walk");
		clear(context, server);
	}

	/** The four ordinary ones in the middle of their attacks, and hurt. */
	private static void small(ClientGameTestContext context, TestServerContext server, String[] six, String prefix) {
		for (int i = 0; i < 4; i++) {
			summon(server, six[i], -2.6 + i * 1.9, 5.5, 140);
		}
		server.runCommand("tp @p 0.0 -59.3 0.0 0 8");
		context.waitTicks(20);
		act(server, m -> {
			if (m instanceof Brawler brawler) {
				brawler.attack();
			}
		});
		context.waitTicks(5);
		context.takeScreenshot(prefix + "attack_wind");
		context.waitTicks(5);
		context.takeScreenshot(prefix + "attack_blow");
		context.waitTicks(20);
		act(server, m -> {
			if (m instanceof Archer archer) {
				archer.draw();
			} else if (m instanceof Acolyte) {
				m.startAction(Action.HEAL, 20, 8);
			}
		});
		context.waitTicks(13);
		context.takeScreenshot(prefix + "shoot_heal");
		context.waitTicks(30);
		server.runCommand("execute as @e[type=!player] run damage @s 1 minecraft:generic");
		context.waitTicks(3);
		context.takeScreenshot(prefix + "hurt");
		clear(context, server);
	}

	/** The circles and lines of the Crimson Soul, and what comes after them. */
	private static void crystals(ClientGameTestContext context, TestServerContext server) {
		summon(server, "blood_archer", -4.5, 9, 200);
		summon(server, "blood_golem", 1.0, 9, 180);
		summon(server, "blood_soldier", 4.5, 4, 180);
		server.runCommand("summon minecraft:pig -4.0 -60 3 {NoAI:1b,Silent:1b}");
		server.runCommand("tp @p 0.0 -55.0 -4.0 0 35");
		context.waitTicks(20);
		server.runOnServer(s -> {
			var pig = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, new AABB(-40, -70, -40, 40, -30, 40)).get(0);
			s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(m -> {
				if (m instanceof Archer archer) {
					archer.setTarget(pig);
					archer.draw();
				} else if (m instanceof com.delversrealm.enemy.BloodGolem golem) {
					golem.attack();
				} else {
					m.hurtServer(s.overworld(), s.overworld().damageSources().genericKill(), 1000.0f);
				}
			});
		});
		context.waitTicks(12);
		context.takeScreenshot("blood_marks");
		context.waitTicks(8);
		context.takeScreenshot("blood_burst");
		context.waitTicks(5);
		context.takeScreenshot("blood_row");
		clear(context, server);
		summon(server, "blood_seraph", 0.0, 9, 180);
		server.runCommand("tp @p 5.0 -54.0 -3.0 25 28");
		context.waitTicks(20);
		act(server, m -> ((com.delversrealm.enemy.BloodSeraph) m).reap());
		for (int[] shot : new int[][] {{9, 9}, {7, 16}, {4, 20}, {5, 25}}) {
			context.waitTicks(shot[0]);
			context.takeScreenshot("blood_scythe_" + shot[1]);
		}
		clear(context, server);
		// the reaper's blows in the last phase, from above
		String[] names = {"cleave", "hurl", "shatter"};
		int[][] shots = {{14, 21, 26, 30}, {14, 22, 32}, {14, 24, 34}};
		for (int blow = 0; blow < names.length; blow++) {
			int what = blow;
			summon(server, "blood_reaper", 0.0, 12, 180);
			server.runCommand("tp @p 0.0 -50.0 -5.0 0 35");
			context.waitTicks(20);
			act(server, m -> {
				Boss boss = (Boss) m;
				boss.onDungeonPhase(3);
				if (what == 0) {
					boss.sweep();
				} else if (what == 1) {
					boss.slam();
				} else {
					boss.call();
				}
			});
			int now = 0;
			for (int shot : shots[blow]) {
				context.waitTicks(shot - now);
				now = shot;
				context.takeScreenshot("blood_reaper_" + names[blow] + "_" + shot);
			}
			clear(context, server);
		}
		// the traps: a floor out of which crystal rises, and crystals that drain life, one of them dead
		server.runCommand("fill -5 -61 5 -1 -61 9 delversrealm:blood_spikes[theme=6]");
		server.runCommand("setblock 2 -60 7 delversrealm:leech_crystal[theme=6]");
		server.runCommand("setblock 5 -60 7 delversrealm:leech_crystal[theme=6,armed=false]");
		server.runCommand("tp @p 0.5 -56.5 1.0 0 38");
		BlockPos at = new BlockPos(-3, -61, 7);
		for (int i = 0; i < 300 && server.computeOnServer(s -> s.overworld().getBlockState(at).getValue(DungeonTrapBlock.PHASE)) != 2; i++) {
			context.waitTick();
		}
		context.waitTicks(8);
		context.takeScreenshot("trap_blood");
		server.runCommand("fill -5 -61 5 -1 -61 9 minecraft:grass_block");
		server.runCommand("fill 2 -60 7 5 -60 7 minecraft:air");
	}

	/** What a player has to see in time: the line of the dash and that of the archer, the ring of the golem. */
	private static void lightning(ClientGameTestContext context, TestServerContext server) {
		summon(server, "storm_soldier", -3.0, 4, -20);
		summon(server, "storm_archer", 0.0, 4, 0);
		summon(server, "storm_golem", 4.0, 8, 180);
		server.runCommand("summon minecraft:pig 0.5 -60 12 {NoAI:1b,Silent:1b}");
		server.runCommand("tp @p 0.0 -54.0 -1.0 0 35");
		context.waitTicks(20);
		server.runOnServer(s -> {
			var pig = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, new AABB(-40, -70, -40, 40, -30, 40)).get(0);
			s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(m -> {
				if (m instanceof StormSoldier soldier) {
					soldier.dash();
				} else if (m instanceof Archer archer) {
					archer.setTarget(pig);
					archer.draw();
				} else if (m instanceof Brawler golem) {
					golem.attack();
				}
			});
		});
		context.waitTicks(9);
		context.takeScreenshot("storm_lines");
		context.waitTicks(5);
		context.takeScreenshot("storm_dash");
		context.waitTicks(5);
		context.takeScreenshot("storm_bolt");
		clear(context, server);
		summon(server, "storm_swordmaster", -5.0, 8, -90);
		server.runCommand("tp @p 1.0 -54.0 -3.0 0 30");
		context.waitTicks(20);
		act(server, m -> {
			((Boss) m).onDungeonPhase(2);
			((Boss) m).flash();
		});
		context.waitTicks(18);
		context.takeScreenshot("swordmaster_flash_warning");
		context.waitTicks(8);
		context.takeScreenshot("swordmaster_flash");
		context.waitTicks(17);
		context.takeScreenshot("swordmaster_flash_lightning");
		clear(context, server);
		summon(server, "storm_swordmaster", 0.0, 7, 180);
		context.waitTicks(20);
		act(server, m -> ((Boss) m).flurry());
		context.waitTicks(12);
		context.takeScreenshot("swordmaster_flurry_warning");
		context.waitTicks(20);
		context.takeScreenshot("swordmaster_flurry");
		clear(context, server);
		summon(server, "storm_swordmaster", 0.0, 8, 180);
		context.waitTicks(20);
		act(server, m -> {
			((Boss) m).onDungeonPhase(2);
			((Boss) m).slam();
		});
		context.waitTicks(25);
		context.takeScreenshot("swordmaster_ring");
		clear(context, server);
		// the traps of the storm: a floor with lightning, and two masts with a current between them
		server.runCommand("fill -5 -61 5 -1 -61 9 delversrealm:bolt_plate[theme=5]");
		for (int x : new int[] {1, 6}) {
			server.runCommand("setblock " + x + " -60 7 delversrealm:arc_coil[theme=5,facing=" + (x == 1 ? "east" : "west") + "]");
			server.runCommand("setblock " + x + " -59 7 minecraft:amethyst_block");
		}
		server.runCommand("tp @p 0.5 -56.5 1.0 0 38");
		for (String trap : new String[] {"bolt_plate", "arc_coil"}) {
			for (int phase = 1; phase <= 2; phase++) {
				int wanted = phase;
				BlockPos at = trap.equals("arc_coil") ? new BlockPos(1, -60, 7) : new BlockPos(-3, -61, 7);
				for (int i = 0; i < 300 && server.computeOnServer(s -> s.overworld().getBlockState(at).getValue(DungeonTrapBlock.PHASE)) != wanted; i++) {
					context.waitTick();
				}
				context.waitTicks(3);
				context.takeScreenshot("trap_" + trap + "_" + phase);
			}
		}
		server.runCommand("fill -5 -61 5 -1 -61 9 minecraft:grass_block");
		server.runCommand("fill 1 -60 7 6 -59 7 minecraft:air");
	}

	private static void guardian(ClientGameTestContext context, TestServerContext server, String[] six, String prefix) {
		summon(server, six[4], 0.0, 9, 140);
		server.runCommand("tp @p 0.0 -57.5 -3.0 0 5");
		context.waitTicks(30);
		context.takeScreenshot(prefix + "guardian_idle");
		if (prefix.equals("ember_")) {
			act(server, m -> ((SiegeBeast) m).gore());
			context.waitTicks(12);
			context.takeScreenshot(prefix + "guardian_gore");
			context.waitTicks(30);
			act(server, m -> ((SiegeBeast) m).fire(m.position().add(-5.0, 0.0, -4.0)));
			context.waitTicks(22);
			context.takeScreenshot(prefix + "guardian_cannon");
			context.waitTicks(30);
			act(server, m -> ((SiegeBeast) m).stomp());
			context.waitTicks(22);
			context.takeScreenshot(prefix + "guardian_stomp");
		} else if (prefix.equals("blood_")) {
			act(server, m -> ((com.delversrealm.enemy.BloodSeraph) m).bloom());
			context.waitTicks(17);
			context.takeScreenshot(prefix + "guardian_wrapped");
			context.waitTicks(9);
			context.takeScreenshot(prefix + "guardian_bloom");
		} else {
			act(server, m -> ((Seraph) m).slash());
			context.waitTicks(10);
			context.takeScreenshot(prefix + "guardian_slash");
			context.waitTicks(20);
			act(server, m -> ((Seraph) m).judge(m.position().add(-3.0, 0.0, -3.0)));
			context.waitTicks(11);
			context.takeScreenshot(prefix + "guardian_judgment_wind");
			context.waitTicks(10);
			context.takeScreenshot(prefix + "guardian_judgment");
		}
		clear(context, server);
	}

	private static void boss(ClientGameTestContext context, TestServerContext server, String[] six, String prefix) {
		summon(server, six[5], 0.0, 12, 150);
		server.runCommand("tp @p 0.0 -56.0 -6.0 0 8");
		context.waitTicks(40);
		context.takeScreenshot(prefix + "boss_idle");
		act(server, m -> ((Boss) m).sweep());
		context.waitTicks(12);
		context.takeScreenshot(prefix + "boss_slash_wind");
		context.waitTicks(7);
		context.takeScreenshot(prefix + "boss_slash");
		context.waitTicks(30);
		act(server, m -> ((Boss) m).slam());
		context.waitTicks(13);
		context.takeScreenshot(prefix + "boss_slam_wind");
		context.waitTicks(15);
		context.takeScreenshot(prefix + "boss_slam");
		context.waitTicks(30);
		if (prefix.equals("ocean_")) {
			act(server, m -> ((Boss) m).breathe());
			context.waitTicks(17);
			context.takeScreenshot(prefix + "boss_breath_wind");
			context.waitTicks(7);
			context.takeScreenshot(prefix + "boss_breath_right");
			context.waitTicks(9);
			context.takeScreenshot(prefix + "boss_breath_left");
			context.waitTicks(30);
			// what somebody in front of it has to see in time: the fan before the breath, and the ring of water after a slam
			server.runCommand("tp @p -5.0 -51.0 -1.0 -20 45");
			act(server, m -> ((Boss) m).breathe());
			context.waitTicks(15);
			context.takeScreenshot(prefix + "boss_breath_fan");
			context.waitTicks(45);
			act(server, m -> {
				((Boss) m).onDungeonPhase(2);
				((Boss) m).slam();
			});
			context.waitTicks(29);
			context.takeScreenshot(prefix + "boss_ripple");
			context.waitTicks(8);
			context.takeScreenshot(prefix + "boss_ripple_wide");
			context.waitTicks(30);
			server.runCommand("tp @p 0.0 -56.0 -6.0 0 8");
		}
		act(server, m -> ((Boss) m).call());
		context.waitTicks(28);
		context.takeScreenshot(prefix + "boss_summon");
		context.waitTicks(32);
		context.takeScreenshot(prefix + "boss_summoned");
		server.runOnServer(s -> {
			int soldiers = s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40),
					m -> name(m).equals(six[0])).size();
			if (soldiers != 2) {
				throw new AssertionError(six[5] + " should have called two soldiers, got " + soldiers);
			}
		});
		clear(context, server);
	}

	private static String name(DungeonMonster m) {
		return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath();
	}

	static void act(TestServerContext server, Consumer<DungeonMonster> action) {
		server.runOnServer(s -> s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(action));
	}

	static void summon(TestServerContext server, String name, double x, double z, int yaw) {
		server.runCommand("summon delversrealm:" + name + " " + x + " -60 " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:["
				+ yaw + "f,0f]}");
	}

	static void clear(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @e[type=!player] 0 -200 0");
		context.waitTicks(5);
	}

	/** The real thing: in a dungeon of the mossy ruins, every wave and the guardian are these monsters. */
	private static void ruinsDungeon(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runOnServer(MonsterClientTest::theSiegeBeastFitsItsRooms);
			for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			BlockPos altar = DungeonClientTest.findAltar(context, world, server);
			BlockPos base = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).base().orElseThrow());
			Direction facing = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).facing());
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p minecraft:resistance infinite 4 true");
			// a ruins dungeon with a guarded side room
			long seed = 500;
			while (DungeonLayout.generate(seed).theme != DungeonTheme.RUINS || deepest(DungeonLayout.generate(seed)) == null) {
				seed++;
			}
			long planned = seed;
			server.runOnServer(s -> {
				BlockPos front = base.relative(facing, 3);
				player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), front.getX() + 0.5, front.getY(), front.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
				check(Dungeons.open(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), altar, planned).isEmpty(), "opens");
			});
			waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
			enter(context, server, base, facing);
			server.runOnServer(s -> enterRoom(s, deepest(dungeon(s).layout())));
			Set<String> met = new HashSet<>();
			boolean[] pictured = new boolean[2];
			for (int i = 0; i < 400 && !met.contains("ruin_seraph"); i++) {
				context.waitTicks(5);
				server.runOnServer(s -> monsters(s).forEach(m -> {
					check(m instanceof DungeonMonster, "a stranger in the ruins: " + m.getType());
					met.add(name((DungeonMonster) m));
				}));
				if (!pictured[0] && !met.isEmpty()) {
					pictured[0] = true;
					world.getClientLevel().waitForChunksRender();
					context.waitTicks(20);
					context.takeScreenshot("ruins_dungeon_wave");
					server.runCommand("kill @e[tag=delversrealm.dungeon]");
				} else if (pictured[0] && !met.contains("ruin_seraph")) {
					server.runCommand("kill @e[tag=delversrealm.dungeon]");
				}
			}
			check(met.containsAll(Set.of("ruin_soldier", "ruin_archer", "ruin_seraph")), "met " + met);
			System.out.println("[monsters] met in the ruins " + met);
			context.waitTicks(30);
			context.takeScreenshot("ruins_dungeon_guardian");
		}
	}

	/** The broadest guardian needs room to appear: in many ember fortresses, the guarded chamber must offer enough places. */
	private static void theSiegeBeastFitsItsRooms(MinecraftServer server) {
		ServerLevel level = server.getLevel(Dungeons.DUNGEON);
		int built = 0;
		int fewest = Integer.MAX_VALUE;
		for (long seed = 2000; built < 40; seed++) {
			DungeonLayout plan = DungeonLayout.generate(seed);
			if (plan.theme != DungeonTheme.EMBER) {
				continue;
			}
			BlockPos origin = new BlockPos(2_000_000 + built++ * 2048, 0, 0);
			Room room = plan.rooms.get(plan.last().parent());
			DungeonBuilder.build(level, plan, origin, room);
			int places = 0;
			for (int x = -room.hx(); x <= room.hx(); x++) {
				for (int z = -room.hz(); z <= room.hz(); z++) {
					BlockPos pos = origin.offset(room.floor()).offset(x, 0, z);
					Vec3 at = Vec3.atBottomCenterOf(pos);
					if (room.contains(x, z) && level.getBlockState(pos).isAir()
							&& level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
							&& level.noCollision(ModEnemies.EMBER_SIEGE_BEAST.getSpawnAABB(at.x, at.y, at.z).inflate(0.2, 0.0, 0.2))) {
						places++;
					}
				}
			}
			fewest = Math.min(fewest, places);
		}
		System.out.println("[monsters] places for the siege beast: at least " + fewest + " in " + built + " guarded rooms");
		// the fight picks among random spots, so there must be plenty of good ones
		check(fewest >= 20, "too little room for the siege beast: " + fewest);
	}

	/** The deepest guarded room that is not the boss's, or null. */
	private static Room deepest(DungeonLayout layout) {
		return layout.rooms.stream().filter(r -> r != layout.last() && r.isFight() && layout.isGuarded(r))
				.max(Comparator.comparingInt(Room::depth)).orElse(null);
	}

	static void dumpVertices(Path file, java.util.List<String> names) {
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
			for (String name : names) {
				CompanionGeometry geometry = CompanionGeometry.monster(name);
				for (String animation : geometry.animations()) {
					if (animation.equals("spawn") || animation.equals("death")) {
						continue; // made by tools/gen_boss_animations.py, Blockbench does not know them
					}
					for (int i = 0; i <= 8; i++) {
						long millis = Math.round(geometry.length(animation) * 1000 * i / 8.0);
						geometry.root().getAllParts().forEach(ModelPart::resetPose);
						geometry.animation(animation, (part, channel) -> true).apply(millis, 1.0f);
						dumpPose(out, name, animation, millis, geometry.root());
					}
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void dumpPose(PrintWriter out, String name, String animation, long millis, ModelPart root) {
		out.println("pose " + name + " " + animation + " " + millis);
		root.visit(new PoseStack(), (pose, path, index, cube) -> {
			for (ModelPart.Polygon polygon : cube.polygons) {
				for (ModelPart.Vertex v : polygon.vertices()) {
					Vector3f p = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
					out.printf(Locale.ROOT, "%.3f %.3f %.3f %.5f %.5f%n", p.x * 16, p.y * 16, p.z * 16, v.u(), v.v());
				}
			}
		});
	}
}
