package com.threehours.test;

import com.threehours.Morning;
import com.threehours.client.Scene;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the scene from beginning to end, with pictures of it, and looks at each moment whether somebody or the camera is in a wall, and
 * whether the player is back where they were afterwards.
 *
 *   xvfb-run -a ./gradlew :swap:runClientGameTest -Pswap
 *
 * SLEEPY_EVERY=10 takes a picture every ten ticks, SLEEPY_FROM and SLEEPY_TO only between those.
 */
public class SleepyTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			for (String command : new String[] {"gamerule spawn_mobs false", "gamemode survival @p", "tp @p 30.5 -60 12.5 90 0"}) {
				server.runCommand(command);
			}
			context.runOnClient(client -> client.options.renderDistance().set(9));
			context.waitTicks(20);
			if (System.getenv("SLEEPY_FILM") != null) {
				SleepyFilm.film(context, server, java.nio.file.Path.of(System.getenv("SLEEPY_FILM")));
				return;
			}
			server.runCommand("execute as @p at @s run sleepy start");
			context.waitFor(client -> Scene.plays(), 400);
			int every = number("SLEEPY_EVERY", 25);
			int from = number("SLEEPY_FROM", 0);
			int to = number("SLEEPY_TO", 9999);
			Set<String> wrong = new LinkedHashSet<>();
			while (context.computeOnClient(client -> Scene.plays())) {
				int t = context.computeOnClient(client -> Scene.clock());
				String now = context.computeOnClient(client -> Scene.wrong());
				if (!now.isEmpty()) {
					wrong.add(t + ":" + now);
				}
				if (t > 0 && t % every == 0 && t >= from && t <= to) {
					context.takeScreenshot("scene_" + t);
				}
				if (t > to) {
					server.runCommand("execute as @p at @s run sleepy stop");
				}
				context.waitTick();
			}
			context.waitTicks(40);
			server.runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
				check(player.level().dimension() == Level.OVERWORLD && player.position().distanceTo(new Vec3(30.5, -60, 12.5)) < 1, "back where they were: " + player.position());
				check(Math.abs(player.getYRot() - 90) < 1, "looking the same way");
			});
			context.runOnClient(client -> {
				for (Entity entity : client.level.entitiesForRendering()) {
					check(entity.getId() > 0, entity.getId() > 0 ? null : "left behind: " + entity);
				}
			});
			wrong.stream().limit(40).forEach(what -> System.out.println("[sleepy] WRONG " + what));
			check(wrong.isEmpty(), "nobody in a wall, nor the camera");
			// broken off in the middle, and a second time
			server.runCommand("execute as @p at @s run sleepy start");
			context.waitFor(client -> Scene.plays() && Scene.clock() > 3, 400);
			context.runOnClient(client -> check(client.level.dimension() == Morning.KEY, "there again"));
			server.runCommand("execute as @p at @s run sleepy stop");
			context.waitTicks(20);
			context.runOnClient(client -> check(!Scene.plays() && client.level.dimension() == Level.OVERWORLD, "stopped"));
		}
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	private static void check(boolean good, String what) {
		if (!good) {
			throw new AssertionError(what);
		}
		if (what != null) {
			System.out.println("[sleepy] " + what);
		}
	}
}
