package com.highjump.test;

import com.highjump.client.Director;
import com.highjump.client.Shot;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Looks for a good place: the village next to the start of each of the worlds, from four sides. JUMP_SCOUT=1,2,3 */
public class Scout implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("JUMP_SCOUT") == null) {
			return;
		}
		context.getInput().resizeWindow(540, 960);
		for (String seed : System.getenv("JUMP_SCOUT").split(",")) {
			try (TestSingleplayerContext world = Worlds.real(context, seed)) {
				var server = world.getServer();
				BlockPos village = server.computeOnServer(s -> {
					var plains = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_PLAINS);
					var found = s.overworld().getChunkSource().getGenerator().findNearestMapStructure(s.overworld(), net.minecraft.core.HolderSet.direct(plains), BlockPos.ZERO, 40, false);
					return found == null ? null : found.getFirst();
				});
				if (village == null) {
					System.out.println("[scout] " + seed + " no village");
					continue;
				}
				server.runCommand("gamemode spectator @p");
				server.runCommand("time set 3000");
				server.runCommand("weather clear");
				server.runCommand("tp @p " + village.getX() + " 140 " + village.getZ());
				context.runOnClient(client -> {
					client.options.hideGui = true;
					client.options.renderDistance().set(12);
					client.options.broadcastOptions();
				});
				context.waitTicks(60);
				world.getClientLevel().waitForChunksRender(false);
				for (int side = 0; side < 4; side++) {
					double turned = Math.toRadians(side * 90);
					double far = 70;
					int x = (int) (village.getX() + Math.sin(turned) * far);
					int z = (int) (village.getZ() + Math.cos(turned) * far);
					String about = server.computeOnServer(s -> {
						int low = 999;
						int high = -999;
						for (int dx = -7; dx <= 7; dx++) {
							for (int dz = -7; dz <= 7; dz++) {
								int y = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
								low = Math.min(low, y);
								high = Math.max(high, y);
							}
						}
						return low + ".." + high + " " + s.overworld().getBiome(new BlockPos(x, high, z)).getRegisteredName();
					});
					int ground = Integer.parseInt(about.substring(about.indexOf("..") + 2, about.indexOf(' ')));
					Vec3 eye = new Vec3(x + Math.sin(turned) * 9, ground + 5, z + Math.cos(turned) * 9);
					Shot shot = Shot.of(eye, new Vec3(x, ground + 4.5, z), 60);
					Director.shots = part -> shot;
					Worlds.land(context);
					System.out.println("[scout] " + seed + " side " + side + " at " + x + " " + z + " ground " + about);
					context.takeScreenshot("scout_" + seed + "_" + side);
				}
				Director.shots = null;
			}
		}
	}
}
