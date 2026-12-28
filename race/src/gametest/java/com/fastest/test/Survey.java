package com.fastest.test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Looks through the land the game itself makes for one straight line to race along: flat grass for the ranking, then somewhere a fall,
 * water to run across and mountains at the end.
 *
 *   RACE_SURVEY=2026 xvfb-run -a ./gradlew :race:runClientGameTest -Prace
 */
public class Survey implements FabricClientGameTest {
	private static final int[][] WAYS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

	private record Found(double score, String text) {}

	@Override
	public void runTest(ClientGameTestContext context) {
		String seed = System.getenv("RACE_SURVEY");
		if (seed == null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(seed);
			s.setAllowCommands(true);
		}).create()) {
			world.getServer().runOnServer(server -> search(server.overworld()));
		}
	}

	private static void search(ServerLevel level) {
		var generator = level.getChunkSource().getGenerator();
		var random = level.getChunkSource().randomState();
		long began = System.currentTimeMillis();
		int step = 96;
		int span = 80;
		List<Found> found = IntStream.range(0, (span * 2) * (span * 2)).parallel().mapToObj(n -> {
			int x = (n % (span * 2) - span) * step;
			int z = (n / (span * 2) - span) * step;
			var biome = generator.getBiomeSource().getNoiseBiome(x >> 2, 18, z >> 2, random.sampler());
			if (!(biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.SAVANNA) || biome.is(Biomes.MEADOW))) {
				return null;
			}
			int base = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
			Found best = null;
			for (int[] way : WAYS) {
				boolean flat = true;
				int trees = 0;
				for (int d = 0; d <= 240 && flat; d += 16) {
					int ax = x + way[0] * d;
					int az = z + way[1] * d;
					for (int off = -16; off <= 16; off += 16) {
						int h = generator.getBaseHeight(ax + way[1] * off, az + way[0] * off, Heightmap.Types.WORLD_SURFACE_WG, level, random);
						int under = generator.getBaseHeight(ax + way[1] * off, az + way[0] * off, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
						flat &= Math.abs(h - base) <= (off == 0 ? 3 : 7) && (off != 0 || h == under);
					}
					var here = generator.getBiomeSource().getNoiseBiome(ax >> 2, 18, az >> 2, random.sampler());
					if (!(here.is(Biomes.PLAINS) || here.is(Biomes.SUNFLOWER_PLAINS) || here.is(Biomes.SAVANNA) || here.is(Biomes.MEADOW))) {
						trees++;
					}
				}
				if (!flat || trees > 2) {
					continue;
				}
				int[] ground = new int[113];
				int[] water = new int[113];
				for (int i = 15; i < ground.length; i++) {
					int ax = x + way[0] * i * 16;
					int az = z + way[1] * i * 16;
					ground[i] = generator.getBaseHeight(ax, az, Heightmap.Types.WORLD_SURFACE_WG, level, random);
					water[i] = ground[i] - generator.getBaseHeight(ax, az, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
				}
				int fall = 0;
				int fallAt = 0;
				for (int i = 18; i < 70; i++) {
					int down = ground[i] - ground[i + 2];
					if (down > fall) {
						fall = down;
						fallAt = i * 16;
					}
				}
				int wet = 0;
				int wetAt = 0;
				int run = 0;
				for (int i = 20; i < 90; i++) {
					run = water[i] > 0 ? run + 1 : 0;
					if (run > wet) {
						wet = run;
						wetAt = (i - run + 1) * 16;
					}
				}
				int high = 0;
				int highAt = 0;
				for (int i = 56; i < ground.length; i++) {
					if (ground[i] - base > high) {
						high = ground[i] - base;
						highAt = i * 16;
					}
				}
				double score = Math.min(fall, 60) + Math.min(wet * 16, 320) / 5.0 + Math.min(high, 110) / 2.0;
				if (best == null || score > best.score()) {
					best = new Found(score, "start " + x + "," + z + " y " + base + " way " + way[0] + "," + way[1] + " fall " + fall + " at " + fallAt + " water " + wet * 16 + " at " + wetAt + " high +" + high + " at " + highAt);
				}
			}
			return best;
		}).filter(f -> f != null).sorted(Comparator.comparingDouble((Found f) -> -f.score())).toList();
		System.out.println("[survey] seed " + level.getSeed() + ": " + found.size() + " flat starts in " + (System.currentTimeMillis() - began) / 1000 + " s");
		List<String> shown = new ArrayList<>();
		found.stream().limit(14).forEach(f -> shown.add("[survey] " + Math.round(f.score()) + " " + f.text()));
		shown.forEach(System.out::println);
	}
}
