package com.fastest.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * How fast everything really is: each of them goes along a straight line of its own in a flat world, ridden or run as a player would or at
 * the fastest the game ever lets an animal run. Blocks a second along the ground, once they are up to speed.
 *
 *   RACE_MEASURE=1 xvfb-run -a ./gradlew :race:runClientGameTest -Prace
 *
 * RACE_ONLY=elytra only for the flying.
 */
public class Measure implements FabricClientGameTest {
	private final List<String> found = new ArrayList<>();
	private ClientGameTestContext context;
	private TestServerContext server;
	private int lane;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("RACE_MEASURE") == null) {
			return;
		}
		this.context = context;
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			server = world.getServer();
			run("gamerule spawn_mobs false", "gamemode survival @p", "effect give @p saturation infinite 0 true", "effect give @p resistance infinite 4 true");
			context.runOnClient(client -> client.options.renderDistance().set(8));

			if ("elytra".equals(System.getenv("RACE_ONLY"))) {
				elytra();
				return;
			}
			onFoot("walk", options -> options.keyUp);
			onFoot("sprint", options -> options.keyUp, options -> options.keySprint);
			onFoot("sprint-jump", options -> options.keyUp, options -> options.keySprint, options -> options.keyJump);

			animal("cat", "cat", 1.33);
			animal("ocelot", "ocelot", 1.33);
			animal("wolf", "wolf", 1.5);
			animal("fox", "fox", 1.6);
			animal("rabbit", "rabbit", 2.2);

			int z = nextLane(700);
			run("fill -1 -61 " + z + " 700 -61 " + z + " redstone_block", "setblock -1 -60 " + z + " stone", "fill 0 -60 " + z + " 700 -60 " + z + " powered_rail[shape=east_west,powered=true]",
					"tp @p 0.5 -60 " + (z + 0.5) + " -90 0", "summon minecart 0.5 -60 " + (z + 0.5) + " {Tags:[\"v\"]}");
			ridden("minecart", 100, 100);

			z = nextLane(600);
			run("tp @p 0.5 -60 " + (z + 0.5) + " -90 0", "summon horse 0.5 -60 " + (z + 0.5)
					+ " {Tags:[\"v\"],Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\"}},attributes:[{id:\"minecraft:movement_speed\",base:0.3375}]}");
			ridden("horse", 40, 100);

			boat("boat on packed ice", "packed_ice", 1000);
			boat("boat on blue ice", "blue_ice", 1800);

			elytra();

			found.forEach(line -> System.out.println("[speed] " + line));
		}
	}

	private void run(String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	/** A strip of its own, far from the others, loaded along all of its length. */
	private int nextLane(int length) {
		int z = lane += 32;
		run("forceload remove all", "forceload add -16 " + z + " " + length + " " + z);
		context.waitTicks(60);
		return z;
	}

	@SafeVarargs
	private void onFoot(String name, java.util.function.Function<Options, KeyMapping>... keys) {
		int z = nextLane(300);
		run("tp @p 0.5 -60 " + (z + 0.5) + " -90 0");
		context.waitTicks(20);
		for (var key : keys) {
			context.getInput().holdKey(key);
		}
		context.waitTicks(40);
		Vec3 from = context.computeOnClient(client -> client.player.position());
		context.waitTicks(120);
		Vec3 to = context.computeOnClient(client -> client.player.position());
		for (var key : keys) {
			context.getInput().releaseKey(key);
		}
		note(name, from, to, 120);
		context.waitTicks(20);
	}

	private void ridden(String name, int warm, int over) {
		context.waitTicks(10);
		run("ride @p mount @e[tag=v,limit=1]");
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(warm);
		Vec3 from = context.computeOnClient(client -> client.player.getVehicle().position());
		context.waitTicks(over);
		Vec3 to = context.computeOnClient(client -> client.player.getVehicle().position());
		context.getInput().releaseKey(options -> options.keyUp);
		note(name, from, to, over);
		run("ride @p dismount", "kill @e[tag=v]");
		context.waitTicks(10);
	}

	private void boat(String name, String ice, int length) {
		int z = nextLane(length);
		run("fill -8 -61 " + (z - 1) + " " + length + " -61 " + (z + 1) + " " + ice, "tp @p 0.5 -60 " + (z + 0.5) + " -90 0",
				"summon oak_boat 0.5 -60 " + (z + 0.5) + " {Tags:[\"v\"],Rotation:[-90f,0f]}");
		ridden(name, length == 1800 ? 420 : 260, 40);
	}

	private void animal(String name, String kind, double speed) {
		int z = nextLane(300);
		run("tp @p 0.5 -60 " + (z + 6.5) + " -90 0", "summon " + kind + " 0.5 -60 " + (z + 0.5) + " {Tags:[\"v\"],PersistenceRequired:1b}");
		context.waitTicks(20);
		server.runOnServer(s -> mob(s).removeAllGoals(goal -> true));
		Vec3 from = null;
		for (int t = 0; t < 160; t++) {
			if (t % 5 == 0) {
				server.runOnServer(s -> {
					Mob mob = mob(s);
					mob.getNavigation().moveTo(mob.getX() + 14, -60, z + 0.5, speed);
				});
			}
			context.waitTick();
			if (t == 39) {
				from = server.computeOnServer(s -> mob(s).position());
			}
		}
		note(name, from, server.computeOnServer(s -> mob(s).position()), 120);
		run("kill @e[tag=v]");
		context.waitTicks(10);
	}

	private static Mob mob(net.minecraft.server.MinecraftServer server) {
		for (Entity entity : server.overworld().getAllEntities()) {
			if (entity.entityTags().contains("v")) {
				return (Mob) entity;
			}
		}
		throw new AssertionError("the animal is gone");
	}

	private void elytra() {
		int z = nextLane(1200);
		run("tp @p 0.5 100 " + (z + 0.5) + " -90 0", "item replace entity @p armor.chest with elytra", "item replace entity @p weapon.mainhand with firework_rocket[fireworks={flight_duration:3}] 64");
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(4);
		Vec3 from = null;
		for (int t = 0; t < 200; t++) {
			if (t % 25 == 0) {
				context.getInput().pressKey(options -> options.keyUse);
			}
			context.waitTick();
			if (t == 79) {
				from = context.computeOnClient(client -> client.player.position());
			}
		}
		Vec3 to = context.computeOnClient(client -> client.player.position());
		note("elytra with rockets (flying: " + context.computeOnClient(client -> client.player.isFallFlying()) + ")", from, to, 120);
	}

	private void note(String name, Vec3 from, Vec3 to, int ticks) {
		String line = String.format(Locale.ROOT, "%-34s %6.2f blocks/s", name, to.subtract(from).horizontalDistance() * 20 / ticks);
		System.out.println("[speed] " + line);
		found.add(line);
	}
}
