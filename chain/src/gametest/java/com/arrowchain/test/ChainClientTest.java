package com.arrowchain.test;

import com.arrowchain.Arena;
import com.arrowchain.client.ChainClient;
import com.arrowchain.client.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the stage, walks through its portals with the real keys, and takes it away again.
 *
 * And plays the scene from beginning to end, with pictures of it, and looks at each moment whether somebody or the camera is in the rock.
 *
 *   xvfb-run -a ./gradlew :chain:runClientGameTest -Pchain
 *
 * CHAIN_TEST=stage or =scene runs only that part, CHAIN_EVERY=10 takes a picture every ten ticks.
 */
public class ChainClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			for (String command : new String[] {"time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false", "kill @e[type=!player]",
					"gamemode survival @p", "tp @p 0.5 -60 0.5 0 0"}) {
				server.runCommand(command);
			}
			context.waitTicks(20);
			String only = System.getenv("CHAIN_TEST");
			if (!"stage".equals(only)) {
				scene(context, server);
			}
			if ("scene".equals(only)) {
				return;
			}
			server.runCommand("execute as @p at @s run chain arena");
			context.waitTicks(40);
			world.getClientLevel().waitForChunksRender();
			Arena.Stage stage = server.computeOnServer(s -> Arena.find(player(s)).orElseThrow(() -> new AssertionError("no stage")));
			server.runOnServer(s -> check(player(s).getY() > -40 && player(s).position().distanceTo(stage.point(0, 0, 0)) < 1, "stands at the start"));
			context.takeScreenshot("chain_cave_start");
			server.runOnServer(s -> {
				sealed(player(s), stage, stage.at(0, 1, 0), "the cave");
				sealed(player(s), stage, stage.at(0, 1, Arena.NETHER_FROM + 4), "the nether");
			});
			look(context, server, stage, -4, 3, -3, 3, 0, 14);
			context.takeScreenshot("chain_cave_side");
			look(context, server, stage, 0, 0, Arena.NETHER_FROM + 1, 0, 2, Arena.NETHER_FROM + 20);
			context.takeScreenshot("chain_nether");
			look(context, server, stage, -6, 4, Arena.NETHER_TO - 4, 2, 0, Arena.NETHER_FROM + 5);
			context.takeScreenshot("chain_nether_back");

			// into the portal in the cave, out of the other one
			walk(context, server, stage, Arena.CAVE_GATE - 3, false);
			double ahead = server.computeOnServer(s -> ahead(player(s), stage));
			check(ahead > Arena.NETHER_GATE + 1 && ahead < Arena.NETHER_GATE + 8, "came out in the nether: " + ahead);
			server.runOnServer(s -> check(player(s).level().dimension() == Level.OVERWORLD, "still in the overworld"));
			context.takeScreenshot("chain_came_out");
			// and back again
			walk(context, server, stage, Arena.NETHER_GATE + 3, true);
			ahead = server.computeOnServer(s -> ahead(player(s), stage));
			check(ahead < Arena.CAVE_GATE - 1 && ahead > Arena.CAVE_GATE - 8, "came back into the cave: " + ahead);
			context.takeScreenshot("chain_came_back");

			// standing in one for long takes nobody anywhere else, and nothing is spawned
			look(context, server, stage, 0, 0, Arena.CAVE_GATE + 0.2, 0, 0, 0);
			context.waitTicks(140);
			server.runOnServer(s -> {
				check(player(s).level().dimension() == Level.OVERWORLD, "not taken to the Nether");
				AABB all = new AABB(stage.point(0, 0, 0), stage.point(0, 0, 0)).inflate(80);
				check(player(s).level().getEntities(player(s), all).isEmpty(), "nothing there but the player");
			});

			look(context, server, stage, 0, 0, 2, 0, 1, 10);
			server.runCommand("execute as @p at @s run chain remove");
			context.waitTicks(20);
			server.runOnServer(s -> {
				int left = 0;
				for (BlockPos pos : BlockPos.betweenClosed(stage.at(-13, -2, -8), stage.at(13, 12, 61))) {
					left += player(s).level().isEmptyBlock(pos) ? 0 : 1;
				}
				check(left == 0, left + " blocks left behind");
				check(player(s).position().distanceTo(new Vec3(0.5, -60, 0.5)) < 2, "back where they came from: " + player(s).position());
			});
		}
	}

	private static void scene(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @p weapon.mainhand with iron_sword");
		server.runCommand("execute as @p at @s run chain start");
		context.waitFor(client -> Scene.plays());
		int every = System.getenv("CHAIN_EVERY") == null ? 25 : Integer.parseInt(System.getenv("CHAIN_EVERY"));
		Set<String> wrong = new java.util.LinkedHashSet<>();
		int hit = 0;
		while (context.computeOnClient(client -> Scene.plays())) {
			int t = context.computeOnClient(client -> Scene.clock());
			if (t == 40) { // in the middle of the fight: somebody who moves, and strikes
				context.getInput().holdKey(o -> o.keyLeft);
			}
			if (t == 55) {
				context.getInput().releaseKey(o -> o.keyLeft);
			}
			context.runOnClient(client -> look(client, t, wrong));
			hit += context.computeOnClient(client -> {
				int hurt = 0;
				for (Entity entity : client.level.entitiesForRendering()) {
					hurt += entity.getId() <= -7000 && entity instanceof LivingEntity living && living.hurtTime == 9 ? 1 : 0;
				}
				return hurt;
			});
			if (t > 0 && t % every == 0) {
				context.takeScreenshot("scene_" + t);
			}
			context.waitTick();
		}
		wrong.forEach(what -> System.out.println("[chain] WRONG " + what));
		check(wrong.isEmpty(), "nobody in the rock, nor the camera");
		check(hit > 20, hit + " hits");
		context.runOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				check(entity.getId() > 0, entity.getId() > 0 ? null : "left behind: " + entity);
			}
			check(client.options.getCameraType() == CameraType.FIRST_PERSON, "the player's own eyes again");
		});
		// again with the key, and broken off in the middle
		context.getInput().pressKey(ChainClient.AGAIN);
		context.waitFor(client -> Scene.directs());
		server.runCommand("execute as @p at @s run chain stop");
		context.waitTicks(5);
		context.runOnClient(client -> check(!Scene.plays(), "stopped"));
		server.runCommand("execute as @p at @s run chain remove");
		context.waitTicks(20);
	}

	private static void look(Minecraft client, int t, Set<String> wrong) {
		if (Scene.directs()) {
			BlockPos eye = client.gameRenderer.getMainCamera().blockPosition();
			if (client.level.getBlockState(eye).isSolidRender()) {
				wrong.add("camera at " + t);
			}
		}
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity.getId() <= -7000 && entity instanceof LivingEntity && !(entity instanceof WitherBoss) && !Scene.hides(entity) // the Wither comes out of it
					&& client.level.getBlockState(BlockPos.containing(entity.getX(), entity.getY() + 1.5, entity.getZ())).isSolidRender()) {
				wrong.add(entity.getType().toShortString() + " " + entity.getId() + " at " + t);
			}
		}
	}

	/** Whether no way leads out from there into the sky, through anything that can be walked or seen through. */
	private static void sealed(ServerPlayer player, Arena.Stage stage, BlockPos from, String what) {
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> next = new ArrayDeque<>();
		next.add(from);
		seen.add(from);
		while (!next.isEmpty()) {
			BlockPos pos = next.poll();
			if (seen.size() > 20000 || pos.getY() > stage.middle().getY() + 12 || pos.getY() < stage.middle().getY() - 1) {
				throw new AssertionError(what + " is open at " + pos);
			}
			for (Direction side : Direction.values()) {
				BlockPos to = pos.relative(side);
				if (!player.level().getBlockState(to).isSolidRender() && !player.level().getBlockState(to).is(Blocks.NETHER_PORTAL) && seen.add(to)) {
					next.add(to);
				}
			}
		}
		check(true, what + " is closed all round, " + seen.size() + " places inside");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static double ahead(ServerPlayer player, Arena.Stage stage) {
		Vec3 off = player.position().subtract(stage.point(0, 0, 0));
		return off.x * stage.facing().getStepX() + off.z * stage.facing().getStepZ();
	}

	/** Stands there, looking at another place of the stage. */
	private static void look(ClientGameTestContext context, TestServerContext server, Arena.Stage stage, double right, double up, double ahead,
			double atRight, double atUp, double atAhead) {
		Vec3 from = stage.point(right, up, ahead);
		Vec3 to = stage.point(atRight, atUp, atAhead);
		if (up > 0) {
			server.runCommand("gamemode spectator @p");
		} else {
			server.runCommand("gamemode survival @p");
		}
		server.runCommand("tp @p " + from.x + " " + from.y + " " + from.z + " facing " + to.x + " " + (to.y + 1) + " " + to.z);
		context.waitTicks(30);
	}

	/** Walks from there towards one of the portals until through it and a little on. */
	private static void walk(ClientGameTestContext context, TestServerContext server, Arena.Stage stage, int from, boolean back) {
		look(context, server, stage, 0, 0, from, 0, 0, back ? from - 10 : from + 10);
		context.getInput().holdKey(o -> o.keyUp);
		context.waitTicks(28);
		context.getInput().releaseKey(o -> o.keyUp);
		context.waitTicks(15);
	}

	private static void check(boolean good, String what) {
		if (!good) {
			throw new AssertionError(what);
		}
		if (what != null) {
			System.out.println("[chain] " + what);
		}
	}
}
