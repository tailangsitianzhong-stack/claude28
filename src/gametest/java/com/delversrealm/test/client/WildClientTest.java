package com.delversrealm.test.client;

import static com.delversrealm.test.client.MonsterClientTest.act;
import static com.delversrealm.test.client.MonsterClientTest.clear;
import static com.delversrealm.test.client.MonsterClientTest.summon;

import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.MistStalker;
import com.delversrealm.enemy.RuinColossus;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.AABB;

/**
 * Pictures of the monsters of the open realms, and their vertices for tools/check_companion_models.py (wild_vertices.txt).
 *
 *   DR_CLIENT_TEST=wild xvfb-run -a ./gradlew runClientGameTest
 */
public class WildClientTest implements FabricClientGameTest {
	private static final List<String> RUINS = List.of("moss_sentinel", "moss_arbalist", "tomb_warrior", "sand_archer", "mist_stalker", "mist_caller", "ruin_colossus");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("wild")) {
			return;
		}
		context.runOnClient(client -> MonsterClientTest.dumpVertices(Path.of("wild_vertices.txt"), RUINS));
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
			}
			server.runCommand("time set noon");
			for (String name : RUINS) {
				alone(context, server, name);
			}
			missiles(context, server);
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** One of them from close by: standing, walking, in the middle of its attacks and hurt. */
	private static void alone(ClientGameTestContext context, TestServerContext server, String name) {
		double back = name.equals("ruin_colossus") ? -4.5 : name.equals("mist_stalker") ? -1.5 : 0.0; // the stalker leaps closer
		summon(server, name, 0.0, 6, name.equals("mist_stalker") ? 100 : 150);
		server.runCommand("tp @p 0.0 -59.6 " + back + " 0 2");
		context.waitTicks(20);
		context.takeScreenshot("wild_" + name + "_idle");
		switch (name) {
			case "moss_sentinel" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 5, 8);
			case "tomb_warrior" -> motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 7, 10);
			case "mist_stalker" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 4, 7);
				motion(context, server, name, "leap", m -> ((MistStalker) m).leap(), 7, 12, 17);
			}
			case "ruin_colossus" -> {
				motion(context, server, name, "attack", m -> ((Brawler) m).attack(), 11, 14);
				motion(context, server, name, "slam", m -> ((RuinColossus) m).slam(), 18, 23, 28);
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

	/** What the three archers send out leaves their weapons where it should. */
	private static void missiles(ClientGameTestContext context, TestServerContext server) {
		String[] names = {"moss_arbalist", "sand_archer", "mist_caller"};
		int[] looses = {22, 18, 18};
		for (int i = 0; i < names.length; i++) {
			summon(server, names[i], -3.5, 7, -90);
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
			context.waitTicks(looses[i] + 1);
			context.takeScreenshot("wild_" + names[i] + "_missile");
			context.waitTicks(2);
			context.takeScreenshot("wild_" + names[i] + "_missile_later");
			context.waitTicks(14);
			context.takeScreenshot("wild_" + names[i] + "_missile_end");
			clear(context, server);
		}
	}
}
