package com.arrowchain.test;

import com.arrowchain.Arena;
import com.arrowchain.Terrain;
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
			if (System.getenv("CHAIN_FILM") != null) {
				ChainFilm.film(context, server, java.nio.file.Path.of(System.getenv("CHAIN_FILM")));
				return;
			}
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
				sealed(player(s), stage, stage.at(0, Terrain.ABOVE + 1, Terrain.GATE + 4), "the nether");
			});
			look(context, server, stage, 3, 4, -5, 0, 0, 16);
			context.takeScreenshot("chain_cave_side");
			look(context, server, stage, 0, Terrain.ABOVE + 4, Terrain.GATE - 6, 0, Terrain.ABOVE + 2, Terrain.GATE + 20);
			context.takeScreenshot("chain_nether");
			look(context, server, stage, -6, Terrain.ABOVE + 5, Terrain.GATE + 28, 2, Terrain.ABOVE, Terrain.GATE);
			context.takeScreenshot("chain_nether_back");

			// into the portal in the cave, out of the other one
			walk(context, server, stage, 0, Terrain.GATE - 2, false); // up the step before it one has to jump
			Vec3 at = server.computeOnServer(s -> stage.place(player(s).position()));
			check(Terrain.at(at.y) == Terrain.NETHER && at.z > Terrain.GATE + 1 && at.z < Terrain.GATE + 8, "came out in the nether: " + at);
			server.runOnServer(s -> check(player(s).level().dimension() == Level.OVERWORLD, "still in the overworld"));
			context.takeScreenshot("chain_came_out");
			// and back again
			walk(context, server, stage, Terrain.ABOVE, Terrain.GATE + 3, true);
			at = server.computeOnServer(s -> stage.place(player(s).position()));
			check(Terrain.at(at.y) == Terrain.CAVE && at.z < Terrain.GATE - 1 && at.z > Terrain.GATE - 8, "came back into the cave: " + at);
			context.takeScreenshot("chain_came_back");

			// standing in one for long takes nobody anywhere else, and nothing is spawned
			look(context, server, stage, 0, 0, Terrain.GATE + 0.2, 0, 0, 0);
			context.waitTicks(140);
			server.runOnServer(s -> {
				check(player(s).level().dimension() == Level.OVERWORLD, "not taken to the Nether");
				AABB all = new AABB(stage.point(0, 0, 0), stage.point(0, 0, 0)).inflate(130);
				var others = player(s).level().getEntities(player(s), all);
				check(others.isEmpty(), "nothing there but the player " + others);
			});

			look(context, server, stage, 0, 0, 2, 0, 1, 10);
			server.runCommand("execute as @p at @s run chain remove");
			context.waitTicks(20);
			server.runOnServer(s -> {
				int left = 0;
				java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
				for (BlockPos pos : BlockPos.betweenClosed(stage.at(-45, Arena.LOW, -30), stage.at(50, Arena.HIGH, 105))) {
					if (!player(s).level().isEmptyBlock(pos)) {
						left++;
						kinds.merge(player(s).level().getBlockState(pos) + " " + stage.place(Vec3.atCenterOf(pos)).y, 1, Integer::sum);
					}
				}
				check(left == 0, left + " blocks left behind " + kinds);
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
			if (t == 100) {
				String blocked = context.computeOnClient(client -> Scene.blocked());
				if (!blocked.isEmpty()) {
					wrong.add("arrows through rock:" + blocked);
				}
			}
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

	private static final java.util.Map<Integer, Double> HIGH = new java.util.HashMap<>();

	private static void look(Minecraft client, int t, Set<String> wrong) {
		if (Scene.directs()) {
			BlockPos eye = client.gameRenderer.getMainCamera().blockPosition();
			if (client.level.getBlockState(eye).isSolidRender()) {
				wrong.add("camera at " + t);
			}
		}
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity.getId() <= -7000 && entity instanceof LivingEntity) { // between cave and nether only while nobody sees it
				Double before = Scene.hides(entity) ? HIGH.remove(entity.getId()) : HIGH.put(entity.getId(), entity.getY());
				if (before != null && !Scene.hides(entity) && Math.abs(before - entity.getY()) > 20) {
					wrong.add(entity.getType().toShortString() + " " + entity.getId() + " leaps at " + t);
				}
			}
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
			if (seen.size() > 400000 || pos.getY() > stage.middle().getY() + Arena.HIGH || pos.getY() < stage.middle().getY() + Arena.LOW) {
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

	/** Stands there, looking at another place of the stage. */
	private static void look(ClientGameTestContext context, TestServerContext server, Arena.Stage stage, double right, double up, double ahead,
			double atRight, double atUp, double atAhead) {
		Vec3 from = stage.point(right, up, ahead);
		Vec3 to = stage.point(atRight, atUp, atAhead);
		if (up % 50 > 0) {
			server.runCommand("gamemode spectator @p");
		} else {
			server.runCommand("gamemode survival @p");
		}
		server.runCommand("tp @p " + from.x + " " + from.y + " " + from.z + " facing " + to.x + " " + (to.y + 1) + " " + to.z);
		context.waitTicks(30);
	}

	/** Walks from there towards one of the portals until through it and a little on. */
	private static void walk(ClientGameTestContext context, TestServerContext server, Arena.Stage stage, double up, int from, boolean back) {
		look(context, server, stage, 0, up, from, 0, up, back ? from - 10 : from + 10);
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
