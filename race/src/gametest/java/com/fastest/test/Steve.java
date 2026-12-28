package com.fastest.test;

import com.fastest.client.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Plays /race start, looks whether the camera or he is ever in something solid; or films it, see there. */
public class Steve implements FabricClientGameTest {
	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	/** Lets the game draw all there is to be seen from here, while the scene waits. */
	static void land(ClientGameTestContext context, float part) {
		context.runOnClient(client -> Scene.held = true);
		int still = 0;
		for (int i = 0; i < 400 && still < 6; i++) {
			context.waitTick();
			java.util.concurrent.locks.LockSupport.parkNanos(8_000_000);
			still = context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections() && Scene.near(part) && Scene.loaded()) ? still + 1 : 0;
		}
		context.runOnClient(client -> Scene.held = false);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("RACE_STEVE") == null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			context.runOnClient(client -> {
				client.options.renderDistance().set(12);
				client.options.broadcastOptions(); // or the server goes on sending as little as before
			});
			if (System.getenv("RACE_FILM") != null) {
				Film.film(context, world.getServer(), java.nio.file.Path.of(System.getenv("RACE_FILM")));
				return;
			}
			world.getServer().runCommand("execute as @p at @s run race start");
			context.waitFor(client -> Scene.plays() && Scene.clock() >= 1, 1600);
			StringBuilder wrong = new StringBuilder();
			while (context.computeOnClient(client -> Scene.plays())) {
				int clock = context.computeOnClient(client -> Scene.clock());
				String now = context.computeOnClient(client -> Scene.wrong());
				if (!now.isEmpty()) {
					wrong.append(clock).append(": ").append(now).append('\n');
				}
				context.waitTick();
			}
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.level.dimension() == com.fastest.Fastest.COURSE)) {
				throw new AssertionError("still on the course");
			}
			System.out.println("[steve] in something solid: " + (wrong.isEmpty() ? "nobody" : "\n" + wrong));
		}
	}
}
