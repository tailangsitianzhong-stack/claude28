package com.delversrealm.test.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;

/**
 * Renders companions in a real client and saves screenshots (build/run/clientGameTest/screenshots),
 * laid out like a character design sheet, so the models can be compared with docs/reference.
 *
 *   xvfb-run -a ./gradlew runClientGameTest
 */
public class CompanionLookClientTest implements FabricClientGameTest {
	private static final int JOBS = 3;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("look")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(30);
			});
			for (String cmd : new String[] {
					"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			if (System.getenv("DR_DEBUG_SHOT") != null) {
				context.runOnClient(client -> client.options.fov().set(70));
				summon(server, 0.5, -60, 2.5, 180, 0, 0, "");
				server.runCommand("summon minecraft:armor_stand 2 -60 2.5 {Rotation:[180f,0f]}");
				server.runCommand("tp @p 0.5 -59.4 -0.5 0 10");
				context.waitTicks(20);
				context.takeScreenshot("debug_front");
				server.runCommand("tp @p 0.5 -57.0 -0.5 0 40");
				context.waitTicks(10);
				context.takeScreenshot("debug_high");
				clear(server);
				return;
			}
			for (int job = 0; job < JOBS; job++) {
				sheet(context, server, job);
			}

			// every colourway of every job, facing the camera
			for (int job = 0; job < JOBS; job++) {
				for (int skin = 0; skin < 8; skin++) {
					summon(server, -5.25 + skin * 1.5, -60, 9 + job * 2.5, 180, job, skin, "");
				}
			}
			server.runCommand("tp @p 0.5 -60.6 -3.5 0 6");
			context.waitTicks(20);
			context.takeScreenshot("colourways");
			clear(server);

			// held items and armour, next to an armour stand for scale
			summon(server, -1, -60, 4, 180, 0, 0, ",equipment:{mainhand:{id:\"minecraft:iron_sword\"}}");
			summon(server, 0.3, -60, 4, 180, 0, 1, ",equipment:{mainhand:{id:\"minecraft:diamond_pickaxe\"},offhand:{id:\"minecraft:torch\"}}");
			summon(server, 1.6, -60, 4, 180, 0, 2, ",equipment:{head:{id:\"minecraft:iron_helmet\"},chest:{id:\"minecraft:iron_chestplate\"},"
					+ "legs:{id:\"minecraft:iron_leggings\"},feet:{id:\"minecraft:iron_boots\"}}");
			server.runCommand("summon minecraft:armor_stand 3 -60 4 {Rotation:[180f,0f]}");
			server.runCommand("tp @p 0.5 -61.0 -2 0 0");
			context.waitTicks(20);
			context.takeScreenshot("closeup");
			clear(server);
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** Front, right, left and back in a row, then the top and the bottom. */
	private static void sheet(ClientGameTestContext context, TestServerContext server, int job) {
		int[] yaws = {180, 90, -90, 0};
		for (int i = 0; i < yaws.length; i++) {
			summon(server, -1.75 + i * 1.5, -60, 6.5, yaws[i], job, 0, "");
		}
		server.runCommand("tp @p 0.5 -61.0 0.5 0 0");
		context.waitTicks(20);
		context.takeScreenshot("sheet_" + job + "_sides");
		clear(server);

		summon(server, 0.5, -60, 0.5, 180, job, 0, "");
		server.runCommand("tp @p 0.5 -56.2 0.5 0 90");
		context.waitTicks(15);
		context.takeScreenshot("sheet_" + job + "_top");
		clear(server);

		server.runCommand("setblock 0 -50 0 minecraft:glass");
		summon(server, 0.5, -49, 0.5, 180, job, 0, "");
		server.runCommand("tp @p 0.5 -53.6 0.5 0 -90");
		context.waitTicks(15);
		context.takeScreenshot("sheet_" + job + "_bottom");
		clear(server);
		server.runCommand("setblock 0 -50 0 minecraft:air");
	}

	private static void summon(TestServerContext server, double x, double y, double z, int yaw, int job, int skin, String extra) {
		server.runCommand("summon delversrealm:companion " + x + " " + y + " " + z + " {NoAI:1b,Rotation:[" + yaw + "f,0f],CompanionJob:"
				+ job + ",CompanionSkin:" + skin + extra + "}");
	}

	private static void clear(TestServerContext server) {
		server.runCommand("tp @e[type=!player] 0 -200 0");
	}
}
