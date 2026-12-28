package com.fastest.test;

import com.fastest.Terrain;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Takes pictures of the course at places along it, and checks that the game has there what the course says.
 *
 *   xvfb-run -a ./gradlew :race:runClientGameTest -Prace
 */
public class Look implements FabricClientGameTest {
	/** x, z, height over the ground, yaw, pitch. */
	private static final double[][] PLACES = {
		{4, 12, 4, 180, 14}, {40, 14, 5, 180, 14}, {170, 14, 5, 180, 14}, {-12, 1, 5, -90, 14}, {280, 20, 16, -150, 22},
		{452, 40, 34, -125, 22}, {690, 46, 24, -135, 18}, {960, 60, 46, -120, 14}, {1180, 40, 50, -100, 24}, {1330, 30, 12, -110, 8}, {1560, 40, 26, -130, 16}, {1800, 20, 30, -90, 16}, {1990, 0, 40, -90, 20}, {1200, -120, 40, 180, 18},
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("RACE_MEASURE") != null || System.getenv("RACE_SURVEY") != null || System.getenv("RACE_DUMP") != null || System.getenv("RACE_STEVE") != null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("gamemode spectator @p");
			context.runOnClient(client -> {
				client.options.renderDistance().set(14);
				client.options.gamma().set(0.6);
				client.options.hideGui = true;
			});
			server.runCommand("execute as @p at @s run race course");
			context.waitTicks(40);
			int wrong = 0;
			for (double[] place : PLACES) {
				double ground = Math.max(63, Terrain.floor(place[0], place[1], 70));
				server.runCommand(String.format(Locale.ROOT, "execute in fastest:course run tp @p %.1f %.1f %.1f %.0f %.0f", place[0], ground + place[2] - 1.62, place[1], place[3], place[4]));
				context.waitTicks(60);
				context.takeScreenshot(String.format("course_%04d", (int) place[0] + 1000));
				// a column there is what the course says it is
				int x = (int) place[0];
				wrong += server.computeOnServer(s -> {
					var level = s.getLevel(com.fastest.Fastest.COURSE);
					int differ = 0;
					for (int y = 40; y < 200; y++) {
						var said = Terrain.state(x, y, 0);
						if (said != null && level.getBlockState(new net.minecraft.core.BlockPos(x, y, 0)).getBlock() != said.getBlock()) {
							differ++;
						}
					}
					return differ;
				});
			}
			System.out.println("[look] blocks that are not as the course says: " + wrong);
		}
	}
}
