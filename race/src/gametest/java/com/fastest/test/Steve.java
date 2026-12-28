package com.fastest.test;

import com.fastest.client.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Takes a picture of Steve every RACE_STEVE ticks of /race steve. */
public class Steve implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("RACE_STEVE") == null) {
			return;
		}
		int every = Integer.parseInt(System.getenv("RACE_STEVE"));
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			context.runOnClient(client -> client.options.renderDistance().set(12));
			world.getServer().runCommand("execute as @p at @s run race steve");
			context.waitFor(client -> Scene.plays() && Scene.clock() >= 1, 1200);
			while (context.computeOnClient(client -> Scene.plays())) {
				int clock = context.computeOnClient(client -> Scene.clock());
				if (clock % every == 0) {
					context.takeScreenshot(String.format("steve_%04d", clock));
				}
				context.waitTick();
			}
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.level.dimension() == com.fastest.Fastest.COURSE)) {
				throw new AssertionError("still on the course");
			}
		}
	}
}
