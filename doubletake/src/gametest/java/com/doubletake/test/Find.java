package com.doubletake.test;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * Looks for a village that the game itself has put beside a cliff, and writes such a place out for tools/gen_land.py.
 *
 *   TAKE_SEED=1 TAKE_SCAN=from,to (rows of village places) or TAKE_DUMP="x,z,size,file x,z,size,file"
 */
final class Find {
	private static final int LOW = 40;
	private static final int HIGH = 130;
	private static final int STEP = 3;
	private static final int HALF = 16;

	private Find() {}

	static boolean asked() {
		return System.getenv("TAKE_SCAN") != null || System.getenv("TAKE_DUMP") != null;
	}

	static void run(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(System.getenv("TAKE_SEED"));
			s.setAllowCommands(true);
		}).create()) {
			String scan = System.getenv("TAKE_SCAN");
			if (scan != null) {
				String[] rows = scan.split(",");
				world.getServer().runOnServer(server -> scan(server.overworld(), Integer.parseInt(rows[0]), Integer.parseInt(rows[1])));
			}
			if (System.getenv("TAKE_DUMP") != null) {
				for (String one : System.getenv("TAKE_DUMP").split(" ")) {
					String[] part = one.split(",");
					world.getServer().runOnServer(server -> square(server.overworld(), Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(part[2]), Path.of(part[3])));
				}
			}
		}
	}

	private static void scan(ServerLevel level, int from, int to) {
		RandomSpreadStructurePlacement villages = new RandomSpreadStructurePlacement(34, 8, RandomSpreadType.LINEAR, 10387312);
		ConcurrentLinkedQueue<String> found = new ConcurrentLinkedQueue<>();
		ExecutorService hands = Executors.newFixedThreadPool(3);
		long until = System.nanoTime() + 100_000_000_000L;
		int[] many = {0};
		for (int i = from; i < to; i++) {
			for (int k = -40; k < 40; k++) {
				ChunkPos chunk = villages.getPotentialStructureChunk(level.getSeed(), i * 34, k * 34);
				hands.execute(() -> {
					if (System.nanoTime() < until && look(level, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), found)) {
						synchronized (many) {
							many[0]++;
						}
					}
				});
			}
		}
		hands.shutdown();
		try {
			hands.awaitTermination(120, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
		found.stream().sorted(java.util.Comparator.reverseOrder()).limit(60).forEach(line -> System.out.println("[find] " + line));
		System.out.println("[find] villages " + many[0] + ", in time " + (System.nanoTime() < until));
	}

	private static boolean look(ServerLevel level, int x, int z, ConcurrentLinkedQueue<String> found) {
		ChunkGenerator made = level.getChunkSource().getGenerator();
		RandomState random = level.getChunkSource().randomState();
		int middle = made.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
		var biome = made.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(middle), QuartPos.fromBlock(z), random.sampler());
		if (middle < 66 || !(biome.is(BiomeTags.HAS_VILLAGE_PLAINS) || biome.is(BiomeTags.HAS_VILLAGE_SAVANNA) || biome.is(BiomeTags.HAS_VILLAGE_TAIGA))) {
			return false;
		}
		int n = 2 * HALF + 1;
		int[][] high = new int[n][n];
		for (int i = 0; i < n; i++) {
			for (int k = 0; k < n; k++) {
				high[i][k] = made.getBaseHeight(x + (i - HALF) * STEP, z + (k - HALF) * STEP, Heightmap.Types.WORLD_SURFACE_WG, level, random);
			}
		}
		double best = 0;
		String line = null;
		for (int i = 0; i < n; i++) {
			for (int k = 0; k < n; k++) {
				for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					int endI = i + 5 * way[0];
					int endK = k + 5 * way[1];
					int backI = i - 5 * way[0];
					int backK = k - 5 * way[1];
					if (Math.min(Math.min(endI, endK), Math.min(backI, backK)) < 0 || Math.max(Math.max(endI, endK), Math.max(backI, backK)) >= n) {
						continue;
					}
					int here = high[i][k];
					int drop = here - high[i + way[0]][k + way[1]];
					if (drop < 6 || drop > 12) {
						continue;
					}
					double rough = 0;
					for (int j = 1; j <= 5; j++) {
						rough += Math.abs(high[i - j * way[0]][k - j * way[1]] - here) * 0.5;
						int low = high[i + j * way[0]][k + j * way[1]];
						rough += Math.abs(low - (here - drop)) * 0.6 + (low < 64 ? 3 : 0);
					}
					int along = 0;
					for (int s = -2; s <= 2; s++) {
						int a = i + s * way[1];
						int b = k + s * way[0];
						if (a >= 0 && b >= 0 && a < n && b < n && a + way[0] >= 0 && a + way[0] < n && b + way[1] >= 0 && b + way[1] < n) {
							along += high[a][b] - high[a + way[0]][b + way[1]] >= 5 ? 1 : 0;
						}
					}
					double far = Math.hypot(i - HALF, k - HALF) * STEP;
					// the village must lie behind the one who stands there
					double behind = -((i - HALF) * way[0] + (k - HALF) * way[1]) * STEP;
					double good = 30 - rough + along * 2.5 - Math.abs(far - 24) * 0.35 - Math.abs(drop - 8) * 0.8 - (behind > 0 ? 6 : 0);
					if (good > best) {
						best = good;
						line = String.format(Locale.ROOT, "%05.1f village %d %d %d edge %d %d drop %d way %d,%d rough %.1f along %d %s", good, x, middle, z, x + (i - HALF) * STEP, z + (k - HALF) * STEP, drop, way[0], way[1], rough, along, biome.unwrapKey().get().identifier().getPath());
					}
				}
			}
		}
		if (line != null) {
			found.add(line);
		}
		return true;
	}

	private static void square(ServerLevel level, int x, int z, int size, Path file) {
		long began = System.currentTimeMillis();
		Map<BlockState, Integer> states = new HashMap<>();
		List<String> names = new ArrayList<>();
		short[] cells = new short[HIGH * size * size];
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int cx = 0; cx < size; cx += 16) {
			for (int cz = 0; cz < size; cz += 16) {
				for (int i = 0; i < 16; i++) {
					for (int k = 0; k < 16; k++) {
						for (int y = 0; y < HIGH; y++) {
							BlockState state = level.getBlockState(at.set(x + cx + i, LOW + y, z + cz + k));
							cells[(y * size + cz + k) * size + cx + i] = (short) (int) states.computeIfAbsent(state, found -> {
								names.add(BlockStateParser.serialize(found));
								return names.size() - 1;
							});
						}
					}
				}
			}
		}
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(file)), 1 << 20))) {
			for (int head : new int[] {HIGH, size, size, LOW, z, x, names.size()}) {
				out.writeInt(head);
			}
			for (String name : names) {
				out.writeUTF(name);
			}
			for (short cell : cells) {
				out.writeShort(cell);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.println("[find] " + file + " " + names.size() + " kinds in " + (System.currentTimeMillis() - began) / 1000 + " s");
	}
}
