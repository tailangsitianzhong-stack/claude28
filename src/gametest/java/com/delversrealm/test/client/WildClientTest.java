package com.delversrealm.test.client;

import com.delversrealm.item.Infusion;
import static com.delversrealm.test.client.MonsterClientTest.act;
import static com.delversrealm.test.client.MonsterClientTest.clear;

import com.delversrealm.enemy.AbyssKing;
import com.delversrealm.enemy.AbyssKnight;
import com.delversrealm.enemy.AbyssPriest;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.BellWarden;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.Bulwark;
import com.delversrealm.enemy.ClockworkRegent;
import com.delversrealm.enemy.Strayfire;
import net.minecraft.world.entity.EntitySpawnReason;
import com.delversrealm.enemy.ResinWeaver;
import com.delversrealm.enemy.MistSovereign;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.MistDancer;
import com.delversrealm.enemy.MistMirage;
import com.delversrealm.enemy.AntlerKeeper;
import com.delversrealm.enemy.TrialPharaoh;
import com.delversrealm.enemy.Executioner;
import com.delversrealm.enemy.TombScarab;
import com.delversrealm.enemy.WrapPriest;
import com.delversrealm.enemy.CogMoth;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.Leaper;
import com.delversrealm.enemy.RoyalGuard;
import com.delversrealm.enemy.RuinColossus;
import com.delversrealm.enemy.WitheredWalker;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.AABB;

/**
 * Pictures of the monsters of the open realms, and their vertices for tools/check_companion_models.py (wild_vertices.txt).
 *
 *   DR_CLIENT_TEST=wild xvfb-run -a ./gradlew runClientGameTest
 */
public class WildClientTest implements FabricClientGameTest {
	private static final List<String> RUINS = List.of("moss_sentinel", "moss_arbalist", "tomb_warrior", "sand_archer", "mist_stalker", "mist_caller", "ruin_colossus");
	private static final List<String> ABYSS = List.of("abyss_soldier", "soulfire_archer", "abyss_knight", "abyss_priest", "abyss_royal_guard", "ash_revenant", "withered_walker", "mire_crawler", "abyss_king");

	/** Whether those that follow are the sunlit ones; their pictures are called the same. */
	private static boolean sunlit;

	private static void summon(TestServerContext server, String name, double x, double z, int yaw) {
		MonsterClientTest.summon(server, name, x, z, yaw);
		if (sunlit) {
			server.runOnServer(s -> s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(monster -> monster.infuse(Infusion.SUN)));
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		for (String suite : new String[] {"sun_clock", "sun_trial", "sun_haze"}) {
			if (CavernsClientTest.enabled(suite)) {
				sunlit = true;
				if (suite.equals("sun_clock")) {
					clock(context);
				} else if (suite.equals("sun_haze")) {
					mist(context);
				} else {
					trial(context);
				}
				sunlit = false;
			}
		}
		if (CavernsClientTest.enabled("clock")) {
			clock(context);
		}
		if (CavernsClientTest.enabled("trial")) {
			trial(context);
		}
		if (CavernsClientTest.enabled("mist")) {
			mist(context);
		}
		if (!CavernsClientTest.enabled("wild")) {
			return;
		}
		context.runOnClient(client -> MonsterClientTest.dumpVertices(Path.of("wild_vertices.txt"), Stream.concat(RUINS.stream(), ABYSS.stream()).toList()));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(40);
			});
			for (String cmd : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (String time : new String[] {"front", "back", "night"}) {
				if (time.equals("night")) {
					server.runCommand("time set midnight");
				}
				double[] at = {-6.6, -4.3, -2.0, 0.2, 2.4, 4.6, 8.4};
				for (int i = 0; i < at.length; i++) {
					summon(server, RUINS.get(i), at[i], 10, time.equals("back") ? 20 : 180);
				}
				// a zombie and a stand-in for the player tell the size
				server.runCommand("summon minecraft:zombie -8.5 -60 10 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
				server.runCommand("tp @p 0.0 -58.4 -9.0 0 0");
				context.waitTicks(time.equals("night") ? 100 : 30);
				context.takeScreenshot("wild_" + time);
				clear(context, server);
				double[] there = {-9.0, -6.6, -4.2, -1.8, 1.4, 5.0, 8.4, 11.6};
				for (int i = 0; i < there.length; i++) {
					summon(server, ABYSS.get(i), there[i], 14, time.equals("back") ? 20 : 180);
				}
				summon(server, "abyss_king", 1.0, 20, time.equals("back") ? 20 : 180);
				server.runCommand("summon minecraft:zombie -11.0 -60 14 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
				server.runCommand("tp @p 1.0 -57.4 -8.0 0 3");
				context.waitTicks(110); // the king has to come first
				context.takeScreenshot("wild_abyss_" + time);
				clear(context, server);
			}
			server.runCommand("time set noon");
			for (String name : RUINS) {
				alone(context, server, name);
			}
			for (String name : ABYSS) {
				alone(context, server, name);
			}
			missiles(context, server);
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** Those of the trial corridor, the same way, with what two of them throw. */
	private static void trial(ClientGameTestContext context) {
		List<String> names = List.of("tomb_blade", "spear_warden", "wrap_priest", "tomb_scarab", "jackal_executioner");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(40);
			});
			for (String cmd : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (String time : new String[] {"front", "night"}) {
				if (time.equals("night")) {
					server.runCommand("time set midnight");
				}
				double[] at = {-4.2, -2.2, -0.3, 1.5, 4.4};
				for (int i = 0; i < at.length; i++) {
					summon(server, names.get(i), at[i], 8, 180);
				}
				server.runCommand("summon minecraft:zombie -6.0 -60 8 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
				server.runCommand("tp @p -0.3 -58.6 -6.0 0 0");
				context.waitTicks(time.equals("night") ? 100 : 30);
				context.takeScreenshot("trial_" + time);
				clear(context, server);
			}
			server.runCommand("time set noon");
			for (String name : names) {
				alone(context, server, name);
			}
			missile(context, server, "spear_warden", 19);
			alone(context, server, "coffin_guard");
			alone(context, server, "trial_pharaoh");
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** Those of the mist corridor, the same way. */
	private static void mist(ClientGameTestContext context) {
		List<String> names = List.of("mist_dancer", "lamp_archer", "resin_weaver", "strayfire", "antler_keeper");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(40);
			});
			for (String cmd : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (String time : new String[] {"front", "night"}) {
				if (time.equals("night")) {
					server.runCommand("time set midnight");
				}
				double[] at = {-4.2, -2.2, -0.3, 1.5, 4.4};
				for (int i = 0; i < at.length; i++) {
					summon(server, names.get(i), at[i], 8, 180);
				}
				server.runCommand("summon minecraft:zombie -6.0 -60 8 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
				server.runCommand("tp @p -0.3 -58.6 -6.0 0 0");
				context.waitTicks(time.equals("night") ? 100 : 30);
				context.takeScreenshot("mist_" + time);
				clear(context, server);
			}
			server.runCommand("time set noon");
			for (String name : names) {
				alone(context, server, name);
			}
			missile(context, server, "lamp_archer", 18);
			// the true shape on the left and an empty one on the right, as far away as from the middle of the room
			server.runOnServer(s -> {
				for (int i = 0; i < 2; i++) {
					MistMirage shape = ModEnemies.MIST_MIRAGE.create(s.overworld(), EntitySpawnReason.MOB_SUMMONED);
					shape.snapTo(i == 0 ? 3.0 : -3.0, -60.0, 9.0, 180.0f, 0.0f);
					shape.setYBodyRot(180.0f);
					shape.setYHeadRot(180.0f);
					shape.show(i == 0);
					if (sunlit) {
						shape.infuse(Infusion.SUN);
					}
					s.overworld().addFreshEntity(shape);
				}
			});
			server.runCommand("tp @p 0.0 -60.0 0.0 0 -8");
			context.runOnClient(client -> client.options.fov().set(70));
			context.waitTicks(40);
			context.takeScreenshot("mist_shapes_true_and_false");
			context.runOnClient(client -> client.options.fov().set(40));
			clear(context, server);
			alone(context, server, "resin_hulk");
			alone(context, server, "mist_sovereign");
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** Those of the clock tower: together from both sides and in the dark, then each alone, and what the gunner shoots. */
	private static void clock(ClientGameTestContext context) {
		List<String> names = List.of("gear_footman", "clock_gunner", "winding_mender", "cog_moth", "bell_warden");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(40);
			});
			for (String cmd : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (String time : new String[] {"front", "back", "night"}) {
				if (time.equals("night")) {
					server.runCommand("time set midnight");
				}
				double[] at = {-4.2, -2.1, 0.0, 1.9, 4.8};
				for (int i = 0; i < at.length; i++) {
					summon(server, names.get(i), at[i], 8, time.equals("back") ? 20 : 180);
				}
				server.runCommand("summon minecraft:zombie -6.0 -60 8 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
				server.runCommand("tp @p -0.3 -58.6 -6.0 0 0");
				context.waitTicks(time.equals("night") ? 100 : 30);
				context.takeScreenshot("clock_" + time);
				clear(context, server);
			}
			server.runCommand("time set noon");
			for (String name : names) {
				alone(context, server, name);
			}
			missile(context, server, "clock_gunner", 22);
			alone(context, server, "piston_brute");
			alone(context, server, "clockwork_regent");
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** A heavy one: its blow from the front, and what it braces for from further off and from the side. */
	private static void heavy(ClientGameTestContext context, TestServerContext server, String name, String art, int blow, int held, int done) {
		motion(context, server, name, "attack", m -> ((Brawler) m).attack(), blow - 3, blow + 1);
		server.runCommand("tp @p 6.0 -58.6 0.0 52 6");
		context.waitTicks(3);
		motion(context, server, name, art, m -> ((Bulwark) m).brace(), held, done);
	}

	/** One of them from close by: standing, walking, in the middle of its attacks and hurt. */
	private static void alone(ClientGameTestContext context, TestServerContext server, String name) {
		double back = name.equals("abyss_king") || name.equals("clockwork_regent") || name.equals("trial_pharaoh") || name.equals("mist_sovereign") ? -9.0 : name.equals("piston_brute") || name.equals("coffin_guard") || name.equals("resin_hulk") ? -2.0 : name.equals("ruin_colossus") || name.equals("bell_warden") || name.equals("jackal_executioner") || name.equals("abyss_royal_guard") ? -4.5 : name.equals("mire_crawler") ? -2.5 : name.equals("mist_stalker") ? -1.5 : 0.0; // the stalker leaps closer
		summon(server, name, 0.0, 6, name.equals("mist_stalker") || name.equals("mire_crawler") ? 100 : 150);
		server.runCommand("tp @p 0.0 -59.6 " + back + " 0 2");
		context.waitTicks(name.equals("abyss_king") || name.equals("clockwork_regent") || name.equals("trial_pharaoh") || name.equals("mist_sovereign") ? 120 : 20);
		context.takeScreenshot("wild_" + name + "_idle");
		switch (name) {
			case "moss_sentinel" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 5, 8);
			case "tomb_warrior" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 7, 10);
			case "mist_stalker" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 4, 7);
				motion(context, server, name, "leap", m -> ((Leaper) m).leap(), 7, 12, 17);
			}
			case "gear_footman" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 4, 8);
			case "winding_mender" -> motion(context, server, name, "heal", m -> m.swing(InteractionHand.MAIN_HAND), 6, 10);
			case "cog_moth" -> motion(context, server, name, "dive", m -> ((CogMoth) m).dive(), 5, 11, 15);
			case "bell_warden" -> {
				motion(context, server, name, "swing", m -> ((Brawler) m).attack(), 9, 13);
				motion(context, server, name, "toll", m -> ((BellWarden) m).toll(), 10, 18, 27, 34);
			}
			case "piston_brute" -> heavy(context, server, name, "ram", 11, 22, 25);
			case "coffin_guard" -> heavy(context, server, name, "slam", 11, 19, 23);
			case "resin_hulk" -> heavy(context, server, name, "splash", 12, 20, 25);
			case "tomb_blade" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 7, 13);
			case "spear_warden" -> motion(context, server, name, "throw", m -> ((Archer) m).draw(), 8, 17);
			case "wrap_priest" -> motion(context, server, name, "bind", m -> ((WrapPriest) m).bind(), 10, 19);
			case "tomb_scarab" -> {
				motion(context, server, name, "attack", m -> ((TombScarab) m).bite(), 6);
				motion(context, server, name, "burst", m -> ((TombScarab) m).swell(), 16, 21);
			}
			case "jackal_executioner" -> {
				motion(context, server, name, "chop", m -> ((Executioner) m).chop(), 8, 15);
				server.runCommand("tp @p 5.0 -58.6 -2.0 40 5");
				context.waitTicks(3);
				motion(context, server, name, "hurl", m -> ((Executioner) m).hurl(), 14, 22, 26);
			}
			case "trial_pharaoh" -> {
				motion(context, server, name, "slash", m -> ((TrialPharaoh) m).sweep(), 10, 14, 18);
				motion(context, server, name, "sceptre", m -> ((TrialPharaoh) m).slam(), 12, 21, 26);
				server.runCommand("tp @p 5.5 -58.6 -7.0 25 5");
				context.waitTicks(3);
				motion(context, server, name, "sandstorm", m -> ((TrialPharaoh) m).sandstorm(), 14, 24, 30);
				if (sunlit) {
					motion(context, server, name, "sunfall", m -> ((TrialPharaoh) m).infusedAttack(), 16, 26, 33, 45, 49);
				}
				motion(context, server, name, "summon", m -> ((TrialPharaoh) m).call(), 22);
			}
			case "mist_dancer" -> {
				motion(context, server, name, "attack", m -> ((MistDancer) m).cut(), 6);
				motion(context, server, name, "fade", m -> ((MistDancer) m).fade(), 6, 12, 20);
			}
			case "lamp_archer" -> motion(context, server, name, "shoot", m -> ((Archer) m).draw(), 12, 17);
			case "resin_weaver" -> motion(context, server, name, "weave", m -> ((ResinWeaver) m).weave(m.position().add(0.0, 0.0, -2.0)), 12, 19, 30);
			case "strayfire" -> motion(context, server, name, "burst", m -> ((Strayfire) m).dive(), 16, 21);
			case "antler_keeper" -> {
				motion(context, server, name, "attack", m -> ((AntlerKeeper) m).smash(), 8, 12);
				server.runCommand("tp @p 6.0 -58.6 -2.0 50 5");
				context.waitTicks(3);
				motion(context, server, name, "charge", m -> ((AntlerKeeper) m).charge(), 14, 22);
			}
			case "mist_sovereign" -> {
				motion(context, server, name, "slash", m -> ((MistSovereign) m).sweep(), 9, 13, 16);
				server.runCommand("tp @p 5.5 -58.6 -7.0 25 5");
				context.waitTicks(3);
				motion(context, server, name, "volley", m -> ((MistSovereign) m).volley(), 14, 23, 28);
				motion(context, server, name, "blink", m -> ((MistSovereign) m).blink(), 6, 12, 19);
				if (sunlit) {
					motion(context, server, name, "sunflare", m -> ((MistSovereign) m).infusedAttack(), 12, 24, 30, 36);
				}
			}
			case "clockwork_regent" -> {
				motion(context, server, name, "sweep", m -> ((ClockworkRegent) m).sweep(), 10, 14, 18);
				motion(context, server, name, "thrust", m -> ((ClockworkRegent) m).thrust(), 10, 18, 22);
				server.runCommand("tp @p 5.5 -58.6 -7.0 25 5");
				context.waitTicks(3);
				motion(context, server, name, "gears", m -> {
					((ClockworkRegent) m).onDungeonPhase(3);
					((ClockworkRegent) m).gears();
				}, 12, 22, 25, 28, 32);
				if (sunlit) {
					motion(context, server, name, "dial", m -> ((ClockworkRegent) m).infusedAttack(), 16, 25, 45, 70, 76);
				}
			}
			case "ruin_colossus" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 11, 14);
				motion(context, server, name, "slam", m -> ((RuinColossus) m).slam(), 18, 23, 28);
			}
			case "abyss_soldier", "ash_revenant" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 5, 9);
			case "abyss_knight" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 10, 14);
				motion(context, server, name, "charge", m -> ((AbyssKnight) m).charge(), 10, 17);
			}
			case "abyss_priest" -> {
				motion(context, server, name, "heal", m -> m.swing(InteractionHand.MAIN_HAND), 8, 12);
				motion(context, server, name, "cast", m -> ((AbyssPriest) m).cast(m), 14, 20);
			}
			case "abyss_royal_guard" -> {
				motion(context, server, name, "slash", m -> ((RoyalGuard) m).slash(), 9, 13);
				motion(context, server, name, "thrust", m -> ((RoyalGuard) m).thrust(), 14, 20);
			}
			case "withered_walker" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 8, 12);
				motion(context, server, name, "roots", m -> ((WitheredWalker) m).roots(m), 18, 23);
			}
			case "mire_crawler" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 4, 7);
				motion(context, server, name, "leap", m -> ((Leaper) m).leap(), 7, 12, 17);
			}
			case "abyss_king" -> {
				motion(context, server, name, "wave", m -> ((AbyssKing) m).wave(), 20, 26, 34);
				motion(context, server, name, "cast", m -> ((AbyssKing) m).cast(), 22, 28);
				server.runOnServer(s -> s.overworld().getEntitiesOfClass(AbyssKing.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(k -> k.onDungeonPhase(2)));
				motion(context, server, name, "slam", m -> ((AbyssKing) m).slam(), 18, 24, 29);
				motion(context, server, name, "summon", m -> ((AbyssKing) m).call(), 20, 28);
			}
			default -> motion(context, server, name, "shoot", m -> ((Archer) m).draw(), 14, 19, 23);
		}
		clear(context, server);
		summon(server, name, -2.0, 6, -70);
		context.waitTicks(10);
		for (int i = 0; i < 22; i++) {
			server.runCommand("execute as @e[type=!player] at @s run tp @s ~0.12 ~ ~");
			context.waitTicks(1);
		}
		context.takeScreenshot("wild_" + name + "_walk");
		context.waitTicks(20);
		server.runCommand("execute as @e[type=!player] run damage @s 1 minecraft:generic");
		context.waitTicks(4);
		context.takeScreenshot("wild_" + name + "_hurt");
		clear(context, server);
	}

	private static void motion(ClientGameTestContext context, TestServerContext server, String name, String motion, Consumer<DungeonMonster> action, int... shots) {
		act(server, action);
		int now = 0;
		for (int shot : shots) {
			context.waitTicks(shot - now);
			now = shot;
			context.takeScreenshot("wild_" + name + "_" + motion + "_" + shot);
		}
		context.waitTicks(45);
	}

	/** What the archers send out leaves their weapons where it should. */
	private static void missiles(ClientGameTestContext context, TestServerContext server) {
		String[] names = {"moss_arbalist", "sand_archer", "mist_caller", "soulfire_archer"};
		int[] looses = {22, 18, 18, 18};
		for (int i = 0; i < names.length; i++) {
			missile(context, server, names[i], looses[i]);
		}
	}

	private static void missile(ClientGameTestContext context, TestServerContext server, String name, int loose) {
		summon(server, name, -3.5, 7, -90);
		server.runCommand("summon minecraft:pig 9.0 -60 7 {NoAI:1b,Silent:1b}");
		server.runCommand("tp @p 0.0 -59.0 -3.0 0 3");
		context.waitTicks(20);
		server.runOnServer(s -> {
			AABB all = new AABB(-40, -70, -40, 40, -30, 40);
			Pig pig = s.overworld().getEntitiesOfClass(Pig.class, all).get(0);
			s.overworld().getEntitiesOfClass(Archer.class, all).forEach(a -> {
				a.setTarget(pig);
				a.draw();
			});
		});
		context.waitTicks(loose + 1);
		context.takeScreenshot("wild_" + name + "_missile");
		context.waitTicks(2);
		context.takeScreenshot("wild_" + name + "_missile_later");
		context.waitTicks(14);
		context.takeScreenshot("wild_" + name + "_missile_end");
		clear(context, server);
	}
}
