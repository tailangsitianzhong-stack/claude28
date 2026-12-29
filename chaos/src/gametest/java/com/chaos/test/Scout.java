package com.chaos.test;

import java.io.PrintWriter;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;

/** A map of the village: height and what is on top, one line a place. CHAOS_SCOUT=file */
public class Scout implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("CHAOS_SCOUT") == null) {
			return;
		}
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			var server = world.getServer();
			server.runCommand("gamemode spectator @p");
			server.runCommand("tp @p 640 150 816");
			context.runOnClient(client -> {
				client.options.renderDistance().set(8);
				client.options.broadcastOptions();
			});
			context.waitTicks(100);
			server.runOnServer(s -> {
				try (PrintWriter out = new PrintWriter(System.getenv("CHAOS_SCOUT"))) {
					for (int x = 560; x <= 720; x++) {
						for (int z = 736; z <= 896; z++) {
							int y = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
							String block = s.overworld().getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId().replace("block.minecraft.", "");
							out.println(x + "\t" + z + "\t" + y + "\t" + block);
						}
					}
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			});
		}
	}
}
