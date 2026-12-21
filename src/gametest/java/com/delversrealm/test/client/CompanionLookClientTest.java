package com.delversrealm.test.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Renders companions in a real client and saves screenshots (run/screenshots), so their look,
 * size and armour can be checked without opening the game by hand.
 */
public class CompanionLookClientTest implements FabricClientGameTest {
	private static final String[] JOBS = {"warrior", "miner", "priest"};

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			context.runOnClient(client -> client.options.hideGui = true);
			for (String cmd : new String[] {
					"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "kill @e[type=!player]", "tp @p 0 -60 0 0 0"}) {
				world.getServer().runCommand(cmd);
			}
			context.waitTicks(10);

			// one row per job, eight looks each, facing the camera
			summonRows(world, 180);
			context.waitTicks(30);
			context.takeScreenshot("companions_front");

			world.getServer().runCommand("tp @e[type=delversrealm:companion] 0 -200 0");
			summonRows(world, 0);
			context.waitTicks(30);
			context.takeScreenshot("companions_back");

			// close-up next to a player-sized reference (armour stand), with armour and tools
			world.getServer().runCommand("tp @e[type=delversrealm:companion] 0 -200 0");
			world.getServer().runCommand("tp @p 0 -60 0 0 15");
			world.getServer().runCommand("summon delversrealm:companion -1 -60 3 {NoAI:1b,Rotation:[180f,0f],CompanionJob:0,CompanionSkin:0,"
					+ "equipment:{mainhand:{id:\"minecraft:iron_sword\"}}}");
			world.getServer().runCommand("summon delversrealm:companion 0 -60 3 {NoAI:1b,Rotation:[180f,0f],CompanionJob:1,CompanionSkin:1,"
					+ "equipment:{mainhand:{id:\"minecraft:diamond_pickaxe\"}}}");
			world.getServer().runCommand("summon delversrealm:companion 1 -60 3 {NoAI:1b,Rotation:[180f,0f],CompanionJob:2,CompanionSkin:2,"
					+ "equipment:{head:{id:\"minecraft:iron_helmet\"},chest:{id:\"minecraft:iron_chestplate\"},"
					+ "legs:{id:\"minecraft:iron_leggings\"},feet:{id:\"minecraft:iron_boots\"}}}");
			world.getServer().runCommand("summon minecraft:armor_stand 2 -60 3 {Rotation:[180f,0f]}");
			context.waitTicks(30);
			context.takeScreenshot("companions_closeup");
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	private static void summonRows(TestSingleplayerContext world, int yaw) {
		for (int job = 0; job < JOBS.length; job++) {
			for (int skin = 0; skin < 8; skin++) {
				double x = -7 + skin * 2;
				int z = 7 + job * 3;
				world.getServer().runCommand("summon delversrealm:companion " + x + " -60 " + z
						+ " {NoAI:1b,Rotation:[" + yaw + "f,0f],CompanionJob:" + job + ",CompanionSkin:" + skin + "}");
			}
		}
	}
}
