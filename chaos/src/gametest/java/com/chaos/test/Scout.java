package com.chaos.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Looks for a real vault of the game with a spawner for skeletons, that is open to a real cave, and for the way to it.
 * CHAOS_SCOUT=seed,first chunk x,first chunk z,how many each way
 */
public class Scout implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("CHAOS_MAP") != null) {
			map(context);
			return;
		}
		if (System.getenv("CHAOS_LOOK") != null) {
			sights(context);
			return;
		}
		if (System.getenv("CHAOS_FLAT") != null) {
			flat(context);
			return;
		}
		if (System.getenv("CHAOS_SCOUT") == null) {
			return;
		}
		String[] where = System.getenv("CHAOS_SCOUT").split(",");
		int fromX = Integer.parseInt(where[1]);
		int fromZ = Integer.parseInt(where[2]);
		int many = Integer.parseInt(where[3]);
		try (TestSingleplayerContext world = Worlds.real(context, where[0])) {
			var server = world.getServer();
			long start = System.nanoTime();
			for (int x = fromX; x < fromX + many; x++) {
				int cx = x;
				server.runOnServer(s -> {
					for (int cz = fromZ; cz < fromZ + many; cz++) {
						for (var thing : s.overworld().getChunk(cx, cz).getBlockEntities().values()) {
							if (thing instanceof SpawnerBlockEntity spawner) {
								String kind = spawner.saveWithoutMetadata(s.registryAccess()).toString();
								String who = kind.contains("minecraft:skeleton") ? "skeleton" : kind.contains("cave_spider") ? "mineshaft" : "other";
								if (who.equals("skeleton")) {
									look(s.overworld(), thing.getBlockPos());
								} else {
									System.out.println("[scout] " + who + " " + thing.getBlockPos().toShortString());
								}
							}
						}
					}
				});
				context.waitTick();
				if ((System.nanoTime() - start) / 1e9 > 170) {
					System.out.println("[scout] stopped after " + (x - fromX + 1) + " rows");
					break;
				}
			}
			System.out.printf("[scout] done in %.0f s%n", (System.nanoTime() - start) / 1e9);
		}
	}

	/** CHAOS_LOOK=x,above the ground,z,yaw,pitch;...: a picture of each into the folder CHAOS_FILM. */
	private static void sights(ClientGameTestContext context) {
		context.getInput().resizeWindow(640, 360);
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			world.getServer().runCommand("gamemode spectator @p");
			world.getServer().runCommand("time set 3000");
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.renderDistance().set(16);
				client.options.broadcastOptions();
			});
			int i = 0;
			for (String one : System.getenv("CHAOS_LOOK").split(";")) {
				double[] n = java.util.Arrays.stream(one.split(",")).mapToDouble(Double::parseDouble).toArray();
				int high = world.getServer().computeOnServer(s -> {
					s.overworld().getChunk((int) Math.floor(n[0]) >> 4, (int) Math.floor(n[2]) >> 4);
					return s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(n[0]), (int) Math.floor(n[2]));
				});
				world.getServer().runCommand("tp @p " + n[0] + " " + (high + n[1]) + " " + n[2] + " " + n[3] + " " + n[4]);
				int cx = (int) Math.floor(n[0]) >> 4;
				int cz = (int) Math.floor(n[2]) >> 4;
				int many = 0;
				for (int k = 0; k < 90 && many < 25 * 25; k++) { // until all of the land is there
					context.waitTicks(10);
					many = context.computeOnClient(client -> {
						int there = 0;
						for (int x = -12; x <= 12; x++) {
							for (int z = -12; z <= 12; z++) {
								there += client.level.getChunkSource().hasChunk(cx + x, cz + z) ? 1 : 0;
							}
						}
						return there;
					});
				}
				Worlds.land(context);
				System.out.println("[look] " + i + ": ground " + high + ", chunks " + many);
				java.nio.file.Path from = context.takeScreenshot("look" + i);
				try {
					java.nio.file.Files.copy(from, java.nio.file.Path.of(System.getenv("CHAOS_FILM"), "look" + i++ + ".png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			}
		}
	}

	/** CHAOS_FLAT=how far: plains around the start without a hill in them, 30 to the east and 9 to each side, by what the generator says. */
	private static void flat(ClientGameTestContext context) {
		int far = Integer.parseInt(System.getenv("CHAOS_FLAT"));
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			world.getServer().runOnServer(s -> {
				var source = s.overworld().getChunkSource();
				var maker = source.getGenerator();
				Map<Long, Integer> known = new HashMap<>();
				java.util.function.BiFunction<Integer, Integer, Integer> high = (x, z) -> known.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k -> maker.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, s.overworld(), source.randomState()));
				long start = System.nanoTime();
				int found = 0;
				int plains = 0;
				for (int x = -far; x <= far; x += 32) {
					for (int z = -far; z <= far && (System.nanoTime() - start) / 1e9 < 60; z += 32) {
						var biome = maker.getBiomeSource().getNoiseBiome(x + 20 >> 2, 18, z >> 2, source.randomState().sampler());
						if (!biome.is(net.minecraft.world.level.biome.Biomes.PLAINS)) {
							continue;
						}
						plains++;
						int low = 999;
						int top = 0;
						for (int a = -4; a <= 32 && top - Math.min(low, top + 9) < 4; a += 6) {
							for (int b = -9; b <= 9; b += 6) {
								int h = high.apply(x + a, z + b);
								low = Math.min(low, h);
								top = Math.max(top, h);
							}
						}
						if (top - low <= 2 && low > 62) {
							found++;
							System.out.println("[scout] flat " + x + " " + low + ".." + top + " " + z);
						}
					}
				}
				System.out.printf("[scout] %d places of %d in %.0f s%n", found, plains, (System.nanoTime() - start) / 1e9);
			});
		}
	}

	/** CHAOS_MAP=x,y,z,x,y,z: the ground plan of each floor between those, # solid, . open, and letters for what is worth to know. */
	private static void map(ClientGameTestContext context) {
		String[] n = System.getenv("CHAOS_MAP").split(",");
		int[] c = new int[6];
		for (int i = 0; i < 6; i++) {
			c[i] = Integer.parseInt(n[i]);
		}
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			world.getServer().runCommand("gamemode spectator @p");
			world.getServer().runCommand("tp @p " + (c[0] + c[3]) / 2 + " " + c[4] + " " + (c[2] + c[5]) / 2);
			context.waitTicks(80);
			world.getServer().runOnServer(s -> {
				ServerLevel level = s.overworld();
				for (int y = c[1]; y <= c[4]; y++) {
					System.out.println("[map] y " + y + ", x from " + c[0]);
					for (int z = c[2]; z <= c[5]; z++) {
						StringBuilder row = new StringBuilder();
						for (int x = c[0]; x <= c[3]; x++) {
							BlockPos at = new BlockPos(x, y, z);
							String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath();
							row.append(name.contains("spawner") ? 'S' : name.contains("chest") ? 'C' : name.equals("water") ? '~' : name.equals("lava") ? '!' : name.contains("cobblestone") ? 'o' : name.contains("planks") || name.contains("fence") ? 'w'
									: name.contains("rail") ? '=' : name.contains("cobweb") ? 'x' : name.contains("dripstone") ? 'd' : name.contains("gravel") ? 'g' : free(level, at) ? '.' : '#');
						}
						System.out.printf("[map] %5d %s%n", z, row);
					}
				}
			});
		}
	}

	private static boolean free(ServerLevel level, BlockPos at) {
		return level.isLoaded(at) && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty();
	}

	private static boolean stands(ServerLevel level, BlockPos at) {
		return free(level, at) && free(level, at.above()) && level.isLoaded(at.below()) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP);
	}

	/** Every way out of the room on foot, and how much of it there is with the spawner in sight. */
	private static void look(ServerLevel level, BlockPos spawner) {
		Map<BlockPos, BlockPos> from = new HashMap<>();
		Map<BlockPos, Integer> far = new HashMap<>();
		Deque<BlockPos> next = new ArrayDeque<>();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos at = spawner.relative(side);
			if (stands(level, at)) {
				next.add(at);
				from.put(at, null);
				far.put(at, 1);
			}
		}
		BlockPos best = null;
		double score = 0;
		while (!next.isEmpty()) {
			BlockPos at = next.removeFirst();
			int steps = far.get(at);
			double line = Math.sqrt(at.distSqr(spawner));
			if (steps < 30 && line > 9) {
				Vec3 eye = Vec3.atBottomCenterOf(at).add(0, 1.62, 0);
				boolean seen = level.clip(new ClipContext(eye, Vec3.atCenterOf(spawner).add(0, 0.7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
				double worth = line * (seen ? 2 : 1) - Math.max(0, steps - line * 1.3) * 0.7 - Math.abs(at.getY() - spawner.getY()) * 0.7;
				if (worth > score) {
					score = worth;
					best = at;
				}
			}
			if (steps >= 30) {
				continue;
			}
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (int up : new int[] {0, 1, -1, -2}) {
					BlockPos to = at.relative(side).above(up);
					if (!far.containsKey(to) && stands(level, to) && (up <= 0 || free(level, at.above(2))) && (up >= 0 || free(level, at.relative(side).above()))) {
						far.put(to, steps + 1);
						from.put(to, at);
						next.add(to);
						break;
					}
				}
			}
		}
		List<String> way = new ArrayList<>();
		for (BlockPos at = best; at != null; at = from.get(at)) {
			way.add("{" + at.getX() + "," + at.getY() + "," + at.getZ() + "}");
		}
		System.out.printf("[scout] SKELETON %s worth %.1f reachable %d steps %d way %s%n", spawner.toShortString(), score, far.size(), way.size(), String.join(",", way));
	}
}
