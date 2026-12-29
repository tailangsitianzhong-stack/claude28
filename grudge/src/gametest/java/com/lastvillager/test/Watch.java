package com.lastvillager.test;

import com.lastvillager.LastVillager;
import com.lastvillager.client.Show;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Plays /lastvillager start from beginning to end; or films it, see there. */
public class Watch implements FabricClientGameTest {
	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	/** Lets the game draw all there is to be seen from here, while the show waits. */
	static void land(ClientGameTestContext context) {
		context.runOnClient(client -> Show.held = true);
		int still = 0;
		for (int i = 0; i < 400 && still < 6; i++) {
			context.waitTick();
			LockSupport.parkNanos(8_000_000);
			still = context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections() && Show.loaded()) ? still + 1 : 0;
		}
		context.runOnClient(client -> Show.held = false);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("GRUDGE_DUMP") != null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			context.runOnClient(client -> {
				client.options.renderDistance().set(10);
				client.options.broadcastOptions(); // or the server goes on sending as little as before
			});
			if (System.getenv("GRUDGE_FILM") != null) {
				Film.film(context, world.getServer(), java.nio.file.Path.of(System.getenv("GRUDGE_FILM")));
				return;
			}
			world.getServer().runCommand("execute as @p at @s run lastvillager start");
			context.waitFor(client -> Show.plays() && Show.clock() >= 1, 1600);
			context.waitFor(client -> !Show.plays(), 4000);
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.level.dimension() == LastVillager.STAGE)) {
				throw new AssertionError("still on the stage");
			}
			System.out.println("[lastvillager] played to the end");
		}
	}
}
